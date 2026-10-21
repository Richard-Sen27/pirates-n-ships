package com.richardsenger.piratesnships.worldsim.lane;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Whether the water at a point connects to the open sea (WG8, design.md §10 "Ports only on water that reaches the sea";
 * pure: no world access), in the two first phases of a lane search ({@link LaneSearch}):
 *
 * <ol>
 *   <li><b>Local</b> (optional, {@link Local}): a flood over the fine lane cells (LANE2's 8-block cells,
 *       {@link TerrainSeaGrid.Rule#ALL}) from the nearest fine sea cell, with the lane search's local budget
 *       ({@code lanes.min_cells}). It settles a small closed water (a lake, a bay behind a sandbar, an enclosed sea:
 *       CLOSED) the way the lanes' local phase would; only a flood that runs out of cells goes on. In the game its
 *       {@code open} never holds ({@link #onNoise}): the smoke seed has seas of ocean biome closed within that budget.</li>
 *   <li><b>Coarse</b>: a breadth-first flood over the coarse cells (64-block height cells, {@link TerrainSeaGrid.Rule#ANY}
 *       at {@code lane_min_depth}: the cells the lanes' coarse survey passes) from the nearest sea cell within
 *       {@code startRadius} cells.</li>
 * </ol>
 *
 * Both use the pathfinder's moves (8 neighbours, never cutting a land corner) and stop at a cell that is open sea
 * ({@code open}: in the game a cell whose centre the {@link BiomePrefilter} calls ocean, the ocean biome all round it).
 *
 * <ul>
 *   <li>{@link Verdict#OPEN}: an open-sea cell was reached (within {@code reach} coarse steps).</li>
 *   <li>{@link Verdict#CLOSED}: the whole water was flooded without one (a lake, a bay closed by a sandbar, a river
 *       mouth under the depth).</li>
 *   <li>{@link Verdict#FAR}: the coarse flood was cut off at {@code reach} steps without one (the water goes on).</li>
 *   <li>{@link Verdict#BUDGET}: the coarse flood expanded {@code budget} cells first: counts as connected, so a huge sea
 *       never rejects a site.</li>
 *   <li>{@link Verdict#NO_WATER}: no sea cell near the point.</li>
 * </ul>
 *
 * Verdicts are kept in {@link Verdicts} caches that threads may share (each with its own grids): an OPEN flood marks
 * every cell it reached open (they all connect to that sea), a CLOSED one every cell closed (it saw the whole water), a
 * BUDGET one every cell it reached (a water larger than the budget), FAR only its start cell.
 */
public final class SeaReach {

    public enum Verdict {
        OPEN, CLOSED, FAR, BUDGET, NO_WATER;

        /** Whether a port may stand on this water. */
        public boolean connected() {
            return this == OPEN || this == BUDGET;
        }
    }

    /**
     * One check: the verdict, the cells it expanded in both phases (0 when cached), whether it came from a cache, and
     * whether the local phase settled it.
     */
    public record Result(Verdict verdict, int expanded, boolean cached, boolean local) {
        public Result(Verdict verdict, int expanded, boolean cached) {
            this(verdict, expanded, cached, false);
        }

        public boolean connected() {
            return verdict.connected();
        }
    }

    /** Verdicts per cell, shared between threads; dropped once it holds {@code maxEntries} cells. */
    public static final class Verdicts {
        private final ConcurrentHashMap<Long, Verdict> map = new ConcurrentHashMap<>();
        private final int maxEntries;

        public Verdicts(int maxEntries) {
            this.maxEntries = Math.max(1, maxEntries);
        }

        Verdict get(long key) {
            return map.get(key);
        }

        void put(long key, Verdict v) {
            if (map.size() >= maxEntries) map.clear();
            map.put(key, v);
        }

        public int size() {
            return map.size();
        }
    }

    /**
     * The local phase: the fine cells, their open sea, the fine cells round the point a flood may start from, the fine
     * cells it may expand, and its cache (null for none; never the coarse phase's).
     */
    public record Local(SeaGrid grid, SeaGrid.CellPredicate open, int startRadius, int budget, Verdicts verdicts) {
    }

    private static final int[] DX = {1, -1, 0, 0, 1, 1, -1, -1};
    private static final int[] DZ = {0, 0, 1, -1, 1, -1, 1, -1};

    private final SeaGrid grid;
    private final SeaGrid.CellPredicate open;
    private final int startRadius;
    private final int reach;
    private final int budget;
    private final Verdicts verdicts;
    private final Local local;

    /**
     * Without a local phase.
     *
     * @param grid        the coarse cells (not thread-safe: one per thread)
     * @param open        whether a sea cell is open sea
     * @param startRadius cells round the point's own cell where the flood may start, the nearest sea cell first
     * @param reach       steps from the start within which open sea must be found
     * @param budget      cells the flood may expand before it counts as connected
     * @param verdicts    the shared cache, or null for none
     */
    public SeaReach(SeaGrid grid, SeaGrid.CellPredicate open, int startRadius, int reach, int budget, Verdicts verdicts) {
        this(grid, open, startRadius, reach, budget, verdicts, null);
    }

    /** As {@link #SeaReach(SeaGrid, SeaGrid.CellPredicate, int, int, int, Verdicts)} with a local phase first (or null). */
    public SeaReach(SeaGrid grid, SeaGrid.CellPredicate open, int startRadius, int reach, int budget, Verdicts verdicts, Local local) {
        this.grid = grid;
        this.open = open;
        this.startRadius = Math.max(0, startRadius);
        this.reach = Math.max(0, reach);
        this.budget = Math.max(1, budget);
        this.verdicts = verdicts;
        this.local = local;
    }

    /**
     * The check on a noise generator's terrain: {@link LaneGrids}' cells over the lanes' noise floor at {@code minDepth}
     * (one probe for both), open sea where the {@link BiomePrefilter} answers sea at a cell's centre; the local phase on
     * the fine cells from within {@code endpointRadius} fine cells with {@code localBudget} cells (0: no local phase), the
     * coarse one from within {@link #startRadius}. Never loads a chunk. Caches are bounded by {@code maxEntries}.
     */
    public static SeaReach onNoise(NoiseBasedChunkGenerator generator, BiomeSource biomes, RandomState random, int minDepth,
                                   int endpointRadius, int localBudget, int reach, int budget, Verdicts verdicts,
                                   Verdicts localVerdicts, int maxEntries) {
        int sea = generator.getSeaLevel();
        BiomePrefilter prefilter = BiomePrefilter.of(biomes, random.sampler(), sea, LaneGrids.PREFILTER_BLOCKS,
                LaneGrids.PREFILTER_RADIUS, maxEntries);
        DepthProbe probe = new DepthProbe(LaneGrids.laneFloor(generator, random, minDepth), prefilter, sea, minDepth, maxEntries);
        TerrainSeaGrid coarse = new TerrainSeaGrid(LaneGrids.COARSE_BLOCKS, probe, TerrainSeaGrid.Rule.ANY, maxEntries);
        Local local = null;
        if (localBudget > 0) {
            TerrainSeaGrid fine = new TerrainSeaGrid(LaneGrids.FINE_BLOCKS, probe, TerrainSeaGrid.Rule.ALL, maxEntries);
            // no open sea in the local phase: the smoke seed has ocean-biome seas closed within the lanes' local budget
            // (enclosed seas); a water passes it only by being larger than the budget, as a lane search would see it
            local = new Local(fine, (cx, cz) -> false, endpointRadius, localBudget, localVerdicts);
        }
        return new SeaReach(coarse, openByBiome(coarse, prefilter), startRadius(endpointRadius), reach, budget, verdicts, local);
    }

    /** Open sea: a cell whose centre the prefilter answers sea (ocean biomes all round it). */
    public static SeaGrid.CellPredicate openByBiome(SeaGrid grid, BiomePrefilter prefilter) {
        return (cx, cz) -> prefilter.hint(grid.centreOf(cx), grid.centreOf(cz)) == DepthProbe.Hint.SEA;
    }

    /**
     * The coarse cells a lane may start from round a berth, as {@link LaneSearch}'s coarse pass reckons them from the
     * fine endpoint radius ({@code endpointRadiusCells} fine cells).
     */
    public static int startRadius(int endpointRadiusCells) {
        return (int) Math.ceil((double) endpointRadiusCells * LaneGrids.FINE_BLOCKS / LaneGrids.COARSE_BLOCKS) + 1;
    }

    public SeaGrid grid() {
        return grid;
    }

    /** Whether the water at block ({@code x}, {@code z}) connects to the open sea. */
    public Result check(int x, int z) {
        int localExpanded = 0;
        if (local != null) {
            Optional<long[]> s = LanePathfinder.nearestSea(local.grid(), local.grid().cellOf(x), local.grid().cellOf(z), local.startRadius());
            if (s.isEmpty()) return new Result(Verdict.NO_WATER, 0, false, true);
            Result r = flood(local.grid(), local.open(), s.get(), Integer.MAX_VALUE, local.budget(), local.verdicts());
            if (r.verdict() == Verdict.OPEN || r.verdict() == Verdict.CLOSED) {
                return new Result(r.verdict(), r.expanded(), r.cached(), true);
            }
            localExpanded = r.expanded();
        }
        Optional<long[]> s = LanePathfinder.nearestSea(grid, grid.cellOf(x), grid.cellOf(z), startRadius);
        if (s.isEmpty()) return new Result(Verdict.NO_WATER, localExpanded, false);
        Result r = flood(grid, open, s.get(), reach, budget, verdicts);
        return new Result(r.verdict(), localExpanded + r.expanded(), r.cached());
    }

    /** {@link #check} at a block position. */
    public Result check(BlockPos pos) {
        return check(pos.getX(), pos.getZ());
    }

    /** A breadth-first flood from {@code seed} on {@code g} (see the class comment). */
    private static Result flood(SeaGrid g, SeaGrid.CellPredicate open, long[] seed, int reach, int budget, Verdicts verdicts) {
        int sx = (int) seed[0], sz = (int) seed[1];
        long start = key(sx, sz);
        if (verdicts != null) {
            Verdict v = verdicts.get(start);
            if (v != null) return new Result(v, 0, true);
        }
        Long2IntOpenHashMap steps = new Long2IntOpenHashMap();
        steps.defaultReturnValue(-1);
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        steps.put(start, 0);
        queue.enqueue(start);
        int expanded = 0;
        boolean cutOff = false;
        Verdict verdict = null;
        while (!queue.isEmpty()) {
            long c = queue.dequeueLong();
            int cx = (int) (c >> 32), cz = (int) c;
            if (open.test(cx, cz)) {
                verdict = Verdict.OPEN;
                break;
            }
            if (verdicts != null && c != start) {
                Verdict known = verdicts.get(c);
                if (known == Verdict.OPEN || known == Verdict.CLOSED || known == Verdict.BUDGET) {
                    verdict = known;
                    break;
                }
            }
            if (expanded >= budget) {
                verdict = Verdict.BUDGET;
                break;
            }
            expanded++;
            int d = steps.get(c);
            if (d >= reach) {
                cutOff = true;
                continue;
            }
            for (int i = 0; i < 8; i++) {
                int nx = cx + DX[i], nz = cz + DZ[i];
                long k = key(nx, nz);
                if (steps.containsKey(k) || !g.isSea(nx, nz)) continue;
                if (i >= 4 && (!g.isSea(nx, cz) || !g.isSea(cx, nz))) continue;
                steps.put(k, d + 1);
                queue.enqueue(k);
            }
        }
        if (verdict == null) verdict = cutOff ? Verdict.FAR : Verdict.CLOSED;
        if (verdicts != null) {
            if (verdict != Verdict.FAR) {
                // every cell the flood reached is on the same water: OPEN (it reaches that sea), CLOSED (a found CLOSED
                // cell, or the whole water flooded) or BUDGET (a water larger than the budget)
                for (long k : steps.keySet()) verdicts.put(k, verdict);
            } else {
                verdicts.put(start, verdict);
            }
        }
        return new Result(verdict, expanded, false);
    }

    static long key(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }
}
