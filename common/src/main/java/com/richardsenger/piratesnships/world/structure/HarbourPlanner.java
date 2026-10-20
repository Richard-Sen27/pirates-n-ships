package com.richardsenger.piratesnships.world.structure;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.world.port.Berth;
import com.richardsenger.piratesnships.world.port.ShipSpot;
import com.richardsenger.piratesnships.world.port.ShipSpots;
import com.richardsenger.piratesnships.world.village.BerthMarkers;
import com.richardsenger.piratesnships.world.village.HarbourTier;
import com.richardsenger.piratesnships.world.village.VillageData;
import com.richardsenger.piratesnships.world.village.VillageKeys;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * Builds a village's or town's harbour front (STR15, design.md §10.1 "Harbour fronts"; the counts from
 * {@link HarbourTier}, the ground rules in {@link HarbourRules}). Run by {@code PortStructure.arrange} after the plan's
 * rules and before the lighthouse ({@link LighthousePlanner}), so the quays claim both sides of the dock head and the
 * lighthouse's way (a shore path, a mole, or the tower beside the quay as a fallback) starts at the far end of the east
 * quays ({@link Applied#eastEnds}), the tower standing beyond the harbour. In phases:
 *
 * <ol>
 *     <li><b>Quay runs</b> ({@code quay_run}, 7 along the shore) from the dock head's quay edge on both sides
 *     ({@link #DOCK_SIDES}: its west face and its east face at row z 3, where the dock head's shore connector stands), the
 *     sides taking turns, at the dock head's paving row, rigid and unbearded, their pillars carried to the floor by
 *     {@link PileFootings}, while {@link HarbourRules#runFits} holds and no other piece stands there. The jigsaw's tower on
 *     the shore connector is passed when the lighthouse's roll keeps it by the quay ({@link Env#passTower}), else built over
 *     (the lighthouse planner moves it; {@link Env#ignore}). The dock head carries no jigsaw for this: one more jigsaw
 *     block in its template would change vanilla's jigsaw random and so every village's layout.</li>
 *     <li><b>The mole</b> (a town, {@code town_mole}): STR12c's {@code mole_<length>} at the end of the west quays, its
 *     walkway on the quay's row, out of the dock head's pier's basins and front; the piers come after it and keep off it,
 *     the east side gets the piers first, so the mole's side is the one with fewer.</li>
 *     <li><b>Piers</b> ({@code village/quay_piers}; a village's jetty only) on plain runs, east before west, a town's stone
 *     and timber piers before the jetties, each with {@code pier_spacing} of open water to every other deck, out of every
 *     other pier's front, its basins off the mole, its berths and its run out to sea in natural water (STR17).</li>
 *     <li>A town's runs without a pier become a crane or water stairs; the end caps.</li>
 *     <li><b>Buildings</b> (a town): packed along the land edge of each side's quays, one after another with an alley
 *     between, no two of a kind side by side, one customs house and one chandlery per town, each door on the quay, on land
 *     (reclaimable water counted), unbearded and on a pad ({@link #isQuayBuilding}). The harbour comes first: the jigsaw's
 *     buildings and decorations in the way give way (up to {@link #MAX_DISPLACED}), and so does a short street end in the
 *     way (a street with at most {@link #MAX_CUT} pieces hanging from it, never the dock head's first street), with what
 *     hangs from it.</li>
 * </ol>
 * Every new piece stays within {@link #WINDOW_REACH} of the chunk's middle (vanilla's reference window). The new pieces
 * follow the plan's pieces, each after the piece it hangs from.
 */
public final class HarbourPlanner {

    static final String QUAY_RUN = Constants.MOD_ID + ":quay_run";
    static final String QUAY_PIER_OUT = Constants.MOD_ID + ":quay_pier_out";
    static final String QUAY_BUILDING_OUT = Constants.MOD_ID + ":quay_building_out";
    static final String PIER_IN = Constants.MOD_ID + ":pier_in";
    static final String BUILDING_IN = Constants.MOD_ID + ":building_in";
    /** The start piece the harbour front grows from. */
    public static final String DOCK_HEAD = "dock_head";
    /** The dock head's quay edge connectors: its local cell and the way out (west face, east face, row z 3). */
    static final List<Side> DOCK_SIDES = List.of(new Side(new BlockPos(0, 0, 3), Direction.WEST),
            new Side(new BlockPos(10, 0, 3), Direction.EAST));
    /** The run kinds (plain runs hang the piers). */
    public static final String RUN = "quay_run";
    public static final String CRANE = "quay_crane";
    public static final String STAIRS = "quay_stairs";
    public static final String END = "quay_end";
    /** The quay runs of every kind and the end cap. */
    public static final Set<String> QUAY_PIECES = Set.of(RUN, CRANE, STAIRS, END);
    /** The piers a run hangs. */
    public static final Set<String> PIERS = VillageData.QUAY_PIERS.keySet();
    /** The pieces a pier's deck is measured on for the spacing. */
    static final Set<String> DECKS = Set.of("pier", "pier_stone", "jetty_small", "pier_extension", "jetty", "jetty_extension", "quay",
            "quay_extension");
    /** How many of the plan's buildings and decorations one quay building may take the place of. */
    static final int MAX_DISPLACED = 3;
    /** The most pieces a street cut back for a quay building may carry (itself and what hangs from it). */
    static final int MAX_CUT = 12;
    /** How many streets one quay building may cut back. */
    static final int MAX_CUTS = 2;
    /** The open ground left between two quay buildings (an alley, and the block each pad needs). */
    static final int ALLEY = 1;
    /** The plan's buildings a quay building never takes the place of: the town hall, the customs house at the dock fork. */
    static final Set<String> KEPT = Set.of("town_hall", "customs_house");
    /** How far from the chunk's middle a new piece may reach (vanilla's 8 chunks, less a margin). */
    public static final int WINDOW_REACH = SiteSearch.WINDOW - 8;

    private HarbourPlanner() {
    }

    /** One of the dock head's quay edge connectors, in its template's frame. */
    record Side(BlockPos local, Direction out) {
    }

    /**
     * What the planner reads: the templates and pools, the real sea ({@code water}) and the sea a pad can reclaim
     * ({@code landWater}), the plan's heights, the sea surface row, the village's roll seed, the tier, the config
     * ({@code max_quay_depth}, {@code pier_spacing}, {@code terraform.max_cut}), STR17's natural-water rule
     * ({@code openRun} -1: off), the ship clearance, the chunk's middle; {@code ignore} the plan's index of the jigsaw's
     * lighthouse when the lighthouse planner will move it (-1: none), {@code passTower} whether it stays by the quay (the
     * east quays then start beyond it).
     */
    public record Env(StructureTemplateManager templates, HolderGetter<StructureTemplatePool> pools, LandFilter.Water water,
                      LandFilter.Water landWater, LighthouseSites.Heights heights, int seaSurface, long seed, HarbourTier tier,
                      int maxQuayDepth, int pierSpacing, int maxCut, int openRun, int depth, int basinCut, int clearance,
                      int windowX, int windowZ, int ignore, boolean passTower) {
    }

    /** What was built, for the plan's report. */
    public record Result(HarbourTier tier, int westRuns, int eastRuns, List<String> piers, int moleLength, List<String> buildings,
                         int displaced) {

        public int runs() {
            return westRuns + eastRuns;
        }

        /** This harbour with {@code runs} east runs cut back for the lighthouse's way (their piers and buildings too). */
        public Result cutBack(int runs) {
            return new Result(tier, westRuns, Math.max(0, eastRuns - runs), piers, moleLength, buildings, displaced);
        }

        @Override
        public String toString() {
            return (tier.town() ? "town" : "village") + " harbour, runs " + westRuns + "+" + eastRuns + " (aimed " + tier.westRuns() + "+"
                    + tier.eastRuns() + "), piers " + piers + (moleLength > 0 ? ", mole " + moleLength : "")
                    + (buildings.isEmpty() ? "" : ", buildings " + buildings) + (displaced > 0 ? ", " + displaced + " pieces gave way" : "");
        }
    }

    /**
     * {@code keep} and {@code why} grown with the pieces added, what was built (null: no harbour front), and where the
     * lighthouse's way may start: the plan's indices of the east quays (the runs and the cap, outward from the dock head)
     * and each one's far connector. The lighthouse planner tries the last first and, when its tower does not fit beyond
     * it, the quays are cut back one at a time ({@code PortStructure.arrange}).
     */
    public record Applied(boolean[] keep, PlanReport.Reason[] why, @Nullable Result result, List<Integer> eastPieces,
                          List<StructureTemplate.StructureBlockInfo> eastEnds) {
    }

    /** Whether {@code piece} is one of the harbour front's quay runs or its end cap. */
    public static boolean isQuayPiece(StructurePiece piece) {
        return QUAY_PIECES.contains(ShoreBuildings.name(piece));
    }

    /**
     * Whether {@code piece} is a building the planner put on the quays: a quay building's template, unbearded, with no
     * junction (a building on a street keeps its junction to the street and its ground level).
     */
    public static boolean isQuayBuilding(StructurePiece piece) {
        return piece instanceof PoolElementStructurePiece p && p.getGroundLevelDelta() == PortStructure.UNBEARDED_GROUND_LEVEL_DELTA
                && p.getJunctions().isEmpty() && VillageData.QUAY_BUILDINGS.containsKey(ShoreBuildings.name(piece));
    }

    /** Builds the harbour front of the plan {@code pieces} ({@code nodes}, {@code keep}, {@code why} as the plan has them). */
    public static Applied apply(List<StructurePiece> pieces, List<LandFilter.Node> nodes, boolean[] keep, PlanReport.Reason[] why, Env env) {
        HarbourTier tier = env.tier();
        if (tier.runs() == 0 || !(pieces.get(0) instanceof PoolElementStructurePiece start) || !DOCK_HEAD.equals(ShoreBuildings.name(start))) {
            return new Applied(keep, why, null, List.of(), List.of());
        }
        Plan plan = new Plan(pieces, nodes, keep, why, env, start);
        plan.build();
        int n = pieces.size();
        int added = plan.added.size();
        boolean[] k = java.util.Arrays.copyOf(keep, n + added);
        PlanReport.Reason[] w = java.util.Arrays.copyOf(why, n + added);
        for (int i = 0; i < added; i++) {
            PoolElementStructurePiece piece = plan.added.get(i);
            int parent = plan.parents.get(i);
            pieces.add(piece);
            nodes.add(new LandFilter.Node(piece.getBoundingBox(), parent, false, false));
            k[n + i] = true;
        }
        return new Applied(k, w, plan.result(), List.copyOf(plan.eastPieces), List.copyOf(plan.eastEnds));
    }

    /** The element of {@code pool} whose template is {@code name}, or null (a datapack without it). */
    static @Nullable StructurePoolElement element(Env env, ResourceKey<StructureTemplatePool> pool, String name) {
        Optional<Holder.Reference<StructureTemplatePool>> holder = env.pools().get(pool);
        if (holder.isEmpty()) return null;
        for (StructurePoolElement e : PlanRepair.bySize(holder.get(), env.templates())) {
            if (StructureLayout.templateName(e.toString()).equals(name)) return e;
        }
        return null;
    }

    /** A weighted random order of {@code weights}' names (each name once), from {@code random}. */
    static List<String> order(Map<String, Integer> weights, SplittableRandom random) {
        List<Map.Entry<String, Double>> keyed = new ArrayList<>();
        for (Map.Entry<String, Integer> e : new java.util.TreeMap<>(weights).entrySet()) {
            double u = Math.max(1e-12, random.nextDouble());
            keyed.add(Map.entry(e.getKey(), -Math.log(u) / Math.max(1, e.getValue())));
        }
        keyed.sort(Comparator.comparingDouble(Map.Entry::getValue));
        return keyed.stream().map(Map.Entry::getKey).toList();
    }

    /**
     * {@code element} hung on the cell {@code target} by its connector named {@code in} facing back along {@code out},
     * with {@code rotation}, unbearded; null when it has no such connector.
     */
    static @Nullable PoolElementStructurePiece hang(StructureTemplateManager templates, StructurePoolElement element, String in,
                                                    BlockPos target, Direction out, Rotation rotation) {
        for (StructureTemplate.StructureBlockInfo info : element.getShuffledJigsawBlocks(templates, BlockPos.ZERO, rotation,
                RandomSource.create(0L))) {
            if (info.nbt() == null || !in.equals(info.nbt().getString("name"))) continue;
            if (JigsawBlock.getFrontFacing(info.state()) != out.getOpposite()) continue;
            BlockPos position = target.subtract(info.pos());
            BoundingBox box = element.getBoundingBox(templates, position, rotation);
            return new PoolElementStructurePiece(templates, element, position, PortStructure.UNBEARDED_GROUND_LEVEL_DELTA, rotation, box,
                    LiquidSettings.APPLY_WATERLOGGING);
        }
        return null;
    }

    /** {@code piece}'s connector named {@code name} facing {@code facing} (any facing when null), or null. */
    static StructureTemplate.@Nullable StructureBlockInfo connector(StructureTemplateManager templates, PoolElementStructurePiece piece,
                                                                    String name, @Nullable Direction facing) {
        for (StructureTemplate.StructureBlockInfo info : piece.getElement().getShuffledJigsawBlocks(templates, piece.getPosition(),
                piece.getRotation(), RandomSource.create(0L))) {
            if (info.nbt() == null || !name.equals(info.nbt().getString("name"))) continue;
            if (facing == null || JigsawBlock.getFrontFacing(info.state()) == facing) return info;
        }
        return null;
    }

    /** Whether two boxes share a column. */
    static boolean overlapXZ(BoundingBox a, BoundingBox b) {
        return a.minX() <= b.maxX() && a.maxX() >= b.minX() && a.minZ() <= b.maxZ() && a.maxZ() >= b.minZ();
    }

    /** The box stretched {@code reach} blocks toward {@code dir}. */
    static BoundingBox stretched(BoundingBox b, Direction dir, int reach) {
        return new BoundingBox(b.minX() + Math.min(0, dir.getStepX() * reach), b.minY(), b.minZ() + Math.min(0, dir.getStepZ() * reach),
                b.maxX() + Math.max(0, dir.getStepX() * reach), b.maxY(), b.maxZ() + Math.max(0, dir.getStepZ() * reach));
    }

    /** One plan's state while the harbour front is built. */
    private static final class Plan {
        private final List<StructurePiece> pieces;
        private final boolean[] keep;
        private final List<LandFilter.Node> nodes;
        private final PlanReport.Reason[] why;
        private final Env env;
        private final PoolElementStructurePiece start;
        private final Rotation rotation;
        private final Direction sea;
        private final int deck;
        private final SplittableRandom random;
        final List<PoolElementStructurePiece> added = new ArrayList<>();
        final List<Integer> parents = new ArrayList<>();
        private final int[] runs = new int[2];
        private final List<String> piers = new ArrayList<>();
        private final List<String> buildings = new ArrayList<>();
        private int moleLength;
        private int extraPiers;
        private int displacedCount;
        final List<Integer> eastPieces = new ArrayList<>();
        final List<StructureTemplate.StructureBlockInfo> eastEnds = new ArrayList<>();

        Plan(List<StructurePiece> pieces, List<LandFilter.Node> nodes, boolean[] keep, PlanReport.Reason[] why, Env env,
             PoolElementStructurePiece start) {
            this.pieces = pieces;
            this.nodes = nodes;
            this.keep = keep;
            this.why = why;
            this.env = env;
            this.start = start;
            this.rotation = start.getRotation();
            this.sea = rotation.rotate(Direction.NORTH);
            this.deck = start.getPosition().getY();
            this.random = new SplittableRandom(env.seed() ^ 0x7E5A1C0FL);
            this.extraPiers = env.tier().extraPiers();
        }

        Result result() {
            return new Result(env.tier(), runs[0], runs[1], List.copyOf(piers), moleLength, List.copyOf(buildings), displacedCount);
        }

        private int add(PoolElementStructurePiece piece, int parent) {
            added.add(piece);
            parents.add(parent);
            return pieces.size() + added.size() - 1;
        }

        private PoolElementStructurePiece pieceAt(int index) {
            return index < pieces.size() ? (PoolElementStructurePiece) pieces.get(index) : added.get(index - pieces.size());
        }

        /** Whether the plan's piece {@code i} counts (kept, and not the tower the lighthouse planner moves). */
        private boolean counts(int i) {
            return keep[i] && i != env.ignore();
        }

        /** The kept pieces (but the moved tower) and the added ones. */
        private List<StructurePiece> all() {
            List<StructurePiece> out = new ArrayList<>();
            for (int i = 0; i < pieces.size(); i++) if (counts(i)) out.add(pieces.get(i));
            out.addAll(added);
            return out;
        }

        /** Whether no kept or added piece shares a column with {@code box}. */
        boolean free(BoundingBox box) {
            for (int i = 0; i < pieces.size(); i++) {
                if (counts(i) && overlapXZ(pieces.get(i).getBoundingBox(), box)) return false;
            }
            for (PoolElementStructurePiece p : added) {
                if (overlapXZ(p.getBoundingBox(), box)) return false;
            }
            return true;
        }

        boolean inWindow(BoundingBox box) {
            int r = WINDOW_REACH;
            return box.minX() >= env.windowX() - r && box.maxX() <= env.windowX() + r && box.minZ() >= env.windowZ() - r
                    && box.maxZ() <= env.windowZ() + r;
        }

        /** A side's progress: the connector the next piece hangs from (its cell and the way out), its last piece. */
        private final class Way {
            final int side;
            BlockPos at;
            final Direction out;
            int parent;
            boolean open = true;
            final List<Integer> runIndices = new ArrayList<>();

            Way(int side, BlockPos at, Direction out, int parent) {
                this.side = side;
                this.at = at;
                this.out = out;
                this.parent = parent;
            }
        }

        void build() {
            HarbourTier tier = env.tier();
            List<Way> ways = new ArrayList<>();
            for (int s = 0; s < DOCK_SIDES.size(); s++) {
                Side side = DOCK_SIDES.get(s);
                BlockPos at = start.getPosition().offset(side.local().rotate(rotation));
                Way way = new Way(s, at, rotation.rotate(side.out()), 0);
                ways.add(way);
                way.open = clearStart(way);
            }
            // 1. the runs along the shore, the sides taking turns outward from the dock head
            List<Integer> outward = new ArrayList<>();
            java.util.Map<Integer, Integer> sideOf = new java.util.HashMap<>();
            int most = Math.max(tier.westRuns(), tier.eastRuns());
            for (int k = 0; k < most; k++) {
                for (Way way : ways) {
                    int aimed = way.side == 0 ? tier.westRuns() : tier.eastRuns();
                    if (!way.open || k >= aimed) continue;
                    int index = lay(way);
                    if (index < 0) {
                        way.open = false;
                        continue;
                    }
                    outward.add(index);
                    sideOf.put(index, way.side);
                }
            }
            // 2. the mole at the end of the west quays, before the piers so their fronts do not squeeze it out
            Way west = ways.get(0);
            boolean moled = tier.mole() && !west.runIndices.isEmpty() && mole(west);
            // 3. the piers: the east side first (the mole's side gets fewer), nearest the dock head first; a town's stone
            // and timber piers first, then the small jetties (a jetty fits closer to the next pier and takes a big one's place)
            List<Integer> pierOrder = new ArrayList<>();
            for (int index : outward) if (sideOf.get(index) == 1) pierOrder.add(index);
            for (int index : outward) if (sideOf.get(index) == 0) pierOrder.add(index);
            Set<Integer> withPier = new HashSet<>();
            if (!tier.jettyOnly()) {
                List<String> big = order(java.util.Map.of("pier_stone", VillageData.QUAY_PIERS.get("pier_stone"),
                        "pier", VillageData.QUAY_PIERS.get("pier")), random);
                placePiers(pierOrder, withPier, big);
            }
            placePiers(pierOrder, withPier, List.of("jetty_small"));
            // 4. a town's runs without a pier: now and then a crane or stairs down to the water (the same footprint); the caps
            if (tier.town()) {
                for (int index : outward) {
                    if (withPier.contains(index)) continue;
                    String kind = pickKind();
                    if (!kind.equals(RUN)) swap(index, kind);
                }
            }
            for (Way way : ways) {
                if (way.runIndices.isEmpty() || (way.side == 0 && moled)) continue;
                end(way);
            }
            // the lighthouse's way starts at the far end of the east quays
            Way east = ways.get(1);
            List<Integer> chain = new ArrayList<>(east.runIndices);
            if (!chain.isEmpty() && east.parent != chain.get(chain.size() - 1)) chain.add(east.parent);
            for (int index : chain) {
                StructureTemplate.StructureBlockInfo far = connector(env.templates(), pieceAt(index), QUAY_RUN, east.out);
                if (far == null) break;
                eastPieces.add(index);
                eastEnds.add(far);
            }
            // 5. a town's buildings along the land edge of the quays
            if (tier.buildings()) {
                for (Way way : ways) buildings(way);
            }
        }

        /**
         * Whether the side's first run may start at the dock head's edge; the jigsaw's lighthouse there is passed when it
         * stays by the quay (the runs start beyond its far face) and built over when the lighthouse planner moves it.
         */
        private boolean clearStart(Way way) {
            BlockPos target = way.at.relative(way.out);
            for (int i = 1; i < pieces.size(); i++) {
                if (!keep[i]) continue;
                BoundingBox b = pieces.get(i).getBoundingBox();
                if (!b.isInside(new BlockPos(target.getX(), b.minY(), target.getZ()))) continue;
                if (i == env.ignore()) return true;
                if (env.passTower() && ShoreBuildings.isLighthouse(ShoreBuildings.name(pieces.get(i))) && b.minY() == deck) {
                    BlockPos cell = target;
                    while (b.isInside(new BlockPos(cell.getX(), b.minY(), cell.getZ()))) cell = cell.relative(way.out);
                    way.at = cell.relative(way.out.getOpposite());
                    way.parent = i;
                    return true;
                }
                return false;
            }
            return true;
        }

        /** The next plain run of a side; its index, or -1 when it does not fit (the side ends there). */
        private int lay(Way way) {
            PoolElementStructurePiece run = runPiece(RUN, way.at.relative(way.out), way.out);
            if (run == null) return -1;
            int index = add(run, way.parent);
            StructureTemplate.StructureBlockInfo next = connector(env.templates(), run, QUAY_RUN, way.out);
            way.runIndices.add(index);
            runs[way.side]++;
            way.parent = index;
            if (next == null) way.open = false;
            else way.at = next.pos().immutable();
            return index;
        }

        /** Piers of {@code names} (tried in that order) on the runs of {@code order} without one, while some are aimed at. */
        private void placePiers(List<Integer> order, Set<Integer> withPier, List<String> names) {
            for (int index : order) {
                if (extraPiers <= 0) return;
                if (withPier.contains(index)) continue;
                PoolElementStructurePiece pier = pier(pieceAt(index), names);
                if (pier == null) continue;
                add(pier, index);
                withPier.add(index);
                extraPiers--;
                piers.add(ShoreBuildings.name(pier));
            }
        }

        private String pickKind() {
            int r = random.nextInt(5);
            return r == 0 ? CRANE : r == 1 ? STAIRS : RUN;
        }

        /** The added run {@code index} as a run of {@code kind} (the same footprint and side connectors). */
        private void swap(int index, String kind) {
            StructurePoolElement element = element(env, VillageKeys.QUAY_RUNS, kind);
            if (element == null) return;
            PoolElementStructurePiece old = pieceAt(index);
            BoundingBox box = element.getBoundingBox(env.templates(), old.getPosition(), rotation);
            if (!box.equals(old.getBoundingBox())) return;
            added.set(index - pieces.size(), new PoolElementStructurePiece(env.templates(), element, old.getPosition(),
                    PortStructure.UNBEARDED_GROUND_LEVEL_DELTA, rotation, box, LiquidSettings.APPLY_WATERLOGGING));
        }

        /** A run of {@code kind} hung at {@code target}, or null when it does not fit there. */
        private @Nullable PoolElementStructurePiece runPiece(String kind, BlockPos target, Direction out) {
            StructurePoolElement element = element(env, VillageKeys.QUAY_RUNS, kind);
            if (element == null) return null;
            PoolElementStructurePiece run = hang(env.templates(), element, QUAY_RUN, target, out, rotation);
            if (run == null) return null;
            BoundingBox b = run.getBoundingBox();
            if (!inWindow(b)) return null;
            if (!HarbourRules.runFits(env.heights(), env.seaSurface(), deck, env.maxQuayDepth(), b.minX(), b.minZ(), b.maxX(), b.maxZ(),
                    sea.getStepX(), sea.getStepZ())) {
                return null;
            }
            // the harbour comes first: a building, decoration or short street end of the jigsaw on the shore gives way
            Set<Integer> displaced = displaced(b, kind, false);
            if (displaced == null) return null;
            giveWay(displaced);
            return run;
        }

        /** The end cap of a side, when it fits. */
        private void end(Way way) {
            PoolElementStructurePiece cap = runPiece(END, way.at.relative(way.out), way.out);
            if (cap != null) way.parent = add(cap, way.parent);
            way.open = false;
        }

        // --- piers ----------------------------------------------------------------------------------------------

        /** A pier of {@code names} (in that order) hung from {@code run}'s {@code quay_pier_out}, or null when none fits. */
        private @Nullable PoolElementStructurePiece pier(PoolElementStructurePiece run, List<String> names) {
            StructureTemplate.StructureBlockInfo out = connector(env.templates(), run, QUAY_PIER_OUT, null);
            if (out == null) return null;
            Direction facing = JigsawBlock.getFrontFacing(out.state());
            for (String name : names) {
                StructurePoolElement element = element(env, VillageKeys.QUAY_PIERS, name);
                if (element == null) continue;
                PoolElementStructurePiece pier = hang(env.templates(), element, PIER_IN, out.pos().relative(facing), facing, rotation);
                if (pier != null && pierFits(pier, out.pos(), facing)) return pier;
            }
            return null;
        }

        private boolean pierFits(PoolElementStructurePiece pier, BlockPos root, Direction bow) {
            BoundingBox box = pier.getBoundingBox();
            int reach = PierExtensions.NOT_EXTENDED.contains(ShoreBuildings.name(pier)) ? 0 : SiteSearch.EXTENSION_REACH;
            BoundingBox run = stretched(box, bow, reach);
            if (!free(box) || !inWindow(run)) return false;
            // its berths and the run out to sea in natural water (STR17)
            List<Berth> berths = BerthMarkers.fromJigsaws(pier.getElement().getShuffledJigsawBlocks(env.templates(), pier.getPosition(),
                    pier.getRotation(), RandomSource.create(0L)));
            for (Berth b : berths) {
                if (NaturalWater.waterRows(env.heights().firstFree(b.pos().getX(), b.pos().getZ()), env.seaSurface()) == 0) return false;
            }
            if (env.openRun() >= 0 && !NaturalWater.openRun(env.heights()::firstFree, env.seaSurface(), root.getX(), root.getZ(), bow,
                    env.openRun(), env.depth(), env.basinCut())) {
                return false;
            }
            // its basins off every mole (a moored ship never lies against it)
            List<StructurePiece> self = List.of(pier);
            for (ShipSpot.Rect basin : BerthBasins.basins(self, env.templates(), env.clearance())) {
                for (StructurePiece other : all()) {
                    if (ShoreBuildings.isMole(other) && intersects(basin, other.getBoundingBox())) return false;
                }
            }
            for (StructurePiece other : all()) {
                if (ShoreBuildings.isMole(other) && overlapXZ(run, other.getBoundingBox())) return false;
            }
            Direction.Axis across = bow.getClockWise().getAxis();
            for (StructurePiece other : all()) {
                String name = ShoreBuildings.name(other);
                if (!DECKS.contains(name)) continue;
                BoundingBox o = other.getBoundingBox();
                // the clear water between the decks (the berth columns either side are water)
                int gap = across == Direction.Axis.X ? HarbourRules.gap(box.minX() + 1, box.maxX() - 1, o.minX() + 1, o.maxX() - 1)
                        : HarbourRules.gap(box.minZ() + 1, box.maxZ() - 1, o.minZ() + 1, o.maxZ() - 1);
                if (gap < env.pierSpacing()) return false;
                // never in the water in front of another pier, where the ships arriving there are put
                int otherReach = PierExtensions.NOT_EXTENDED.contains(name) || PierExtensions.isExtension(other) ? 0 : SiteSearch.EXTENSION_REACH;
                BoundingBox otherRun = stretched(o, bow, otherReach);
                ShipSpot.Rect otherFront = BerthBasins.front(otherRun, bow, ShipSpots.LARGEST_SHIPPED, env.clearance());
                if (intersects(otherFront, run)) return false;
            }
            return true;
        }

        private static boolean intersects(ShipSpot.Rect r, BoundingBox b) {
            return r.minX() <= b.maxX() && r.maxX() >= b.minX() && r.minZ() <= b.maxZ() && r.maxZ() >= b.minZ();
        }

        // --- the mole -------------------------------------------------------------------------------------------

        /**
         * STR12c's mole at the end of a side: its landward end beside the last run (the walkway on the quay's row, its
         * shore connector's row on the runs' side connector row), its tip out to sea, the longest that keeps out of the
         * harbour's room and stands mostly in the sea.
         */
        private boolean mole(Way way) {
            List<ShipSpot.Rect> keepOut = keepOut();
            BlockPos target = way.at.relative(way.out);
            for (int length : LighthousePlanner.MOLE_LENGTHS) {
                StructurePoolElement element = element(env, VillageKeys.MOLES, ShoreBuildings.MOLE_PREFIX + length);
                if (element == null) continue;
                // the landward face beside the run: the mole's west face going east (sea on the left), its east face going west
                boolean east = way.out == rotation.rotate(Direction.EAST);
                BlockPos local = new BlockPos(east ? 0 : 4, 3, length - 3);
                BlockPos position = target.subtract(local.rotate(rotation));
                BoundingBox box = element.getBoundingBox(env.templates(), position, rotation);
                if (!inWindow(box)) continue;
                if (!LighthouseSites.clear(box.minX(), box.minZ(), box.maxX(), box.maxZ(), keepOut, env.water())) continue;
                if (LighthouseSites.waterColumns(box.minX(), box.minZ(), box.maxX(), box.maxZ(), env.water()) * 2 < box.getXSpan() * box.getZSpan()) {
                    continue;
                }
                Set<Integer> displaced = displaced(box, "mole", false);
                if (displaced == null) continue;
                giveWay(displaced);
                way.parent = add(new PoolElementStructurePiece(env.templates(), element, position, PortStructure.UNBEARDED_GROUND_LEVEL_DELTA,
                        rotation, box, LiquidSettings.APPLY_WATERLOGGING), way.parent);
                moleLength = length;
                return true;
            }
            return false;
        }

        /** The harbour's room: every berth's basin, the fronts and the piers' runs of the kept and added pieces. */
        private List<ShipSpot.Rect> keepOut() {
            List<StructurePiece> all = all();
            boolean[] every = new boolean[all.size()];
            java.util.Arrays.fill(every, true);
            return LighthousePlanner.keepOut(all, every, env.templates());
        }

        // --- buildings ------------------------------------------------------------------------------------------

        /**
         * The buildings along the land edge of a side's quays: from the dock head outward, a door every column the quay's
         * land edge runs past is tried, the kinds in a weighted order (never the kind just placed), the first that fits is
         * put, and the next is looked for {@link #ALLEY} blocks beyond it.
         */
        private void buildings(Way way) {
            List<Integer> runIdx = way.runIndices;
            if (runIdx.isEmpty()) return;
            StructureTemplate.StructureBlockInfo first = connector(env.templates(), pieceAt(runIdx.get(0)), QUAY_BUILDING_OUT, null);
            if (first == null) return;
            Direction facing = JigsawBlock.getFrontFacing(first.state());
            int span = runIdx.size() * 7;
            String last = null;
            BoundingBox lastBox = null;
            for (int k = -3; k <= span - 4; k++) {
                BlockPos door = first.pos().relative(way.out, k);
                if (lastBox != null && within(lastBox.inflatedBy(ALLEY), door)) continue;
                int parent = runAt(runIdx, door);
                if (parent < 0) continue;
                for (String name : kinds()) {
                    if (name.equals(last) || "chandlery".equals(name) && present(name) || "customs_house".equals(name) && quayCustoms()) continue;
                    PoolElementStructurePiece building = building(name, door.relative(facing), facing);
                    if (building == null) continue;
                    add(building, parent);
                    buildings.add(name);
                    last = name;
                    lastBox = building.getBoundingBox();
                    break;
                }
            }
        }

        /** The kinds in a weighted order; while the town's customs house still stands at its dock fork, it comes first. */
        private List<String> kinds() {
            List<String> out = new ArrayList<>(order(VillageData.QUAY_BUILDINGS, random));
            if (!quayCustoms() && out.remove("customs_house")) out.add(0, "customs_house");
            return out;
        }

        private boolean quayCustoms() {
            for (PoolElementStructurePiece p : added) if ("customs_house".equals(ShoreBuildings.name(p))) return true;
            return false;
        }

        private static boolean within(BoundingBox box, BlockPos p) {
            return p.getX() >= box.minX() && p.getX() <= box.maxX() && p.getZ() >= box.minZ() && p.getZ() <= box.maxZ();
        }

        /** The run whose land edge the door cell lies on, or -1. */
        private int runAt(List<Integer> runIdx, BlockPos door) {
            for (int index : runIdx) {
                BoundingBox b = pieceAt(index).getBoundingBox();
                if (within(b, door)) return index;
            }
            return -1;
        }

        /** The building {@code name} with its door at {@code target} (the cell behind the quay), or null when it does not fit. */
        private @Nullable PoolElementStructurePiece building(String name, BlockPos target, Direction facing) {
            StructurePoolElement element = element(env, VillageKeys.QUAY_BUILDINGS, name);
            if (element == null) return null;
            PoolElementStructurePiece building = hang(env.templates(), element, BUILDING_IN, target, facing, rotation);
            if (building == null) return null;
            BoundingBox box = building.getBoundingBox();
            if (!inWindow(box)) return null;
            if (!LandFilter.onLand(new LandFilter.Node(box, 0, true, true), env.landWater())) return null;
            if (!groundFits(box)) return null;
            Set<Integer> displaced = displaced(box, name);
            if (displaced == null) return null;
            // one customs house per town: the quay's takes the dock fork's place, or there is none
            if (name.equals("customs_house")) {
                for (int i = 0; i < pieces.size(); i++) {
                    if (counts(i) && name.equals(ShoreBuildings.name(pieces.get(i))) && !displaced.contains(i)) return null;
                }
            }
            giveWay(displaced);
            return building;
        }

        /**
         * The plan's pieces a building at {@code box} takes the place of (its box and a block round it clear of every
         * piece but the quay, the block a pad needs, STR10), or null when it does not fit: up to {@link #MAX_DISPLACED}
         * of the jigsaw's buildings and decorations standing on a street there (rigid pieces on a trail with nothing
         * hanging from them; never the town hall, the customs house or the lighthouse), and at most one street with what
         * hangs from it ({@link #MAX_CUT} pieces at most; never the dock head's first street).
         */
        private @Nullable Set<Integer> displaced(BoundingBox box, String name) {
            return displaced(box, name, true);
        }

        /**
         * As {@link #displaced(BoundingBox, String)}; without {@code ringed} only the box itself must be clear (a quay run,
         * the mole: they need no pad).
         */
        private @Nullable Set<Integer> displaced(BoundingBox box, String name, boolean ringed) {
            BoundingBox ring = ringed ? box.inflatedBy(1) : box;
            for (PoolElementStructurePiece p : added) {
                boolean ground = isQuayPiece(p) || ShoreBuildings.isMole(p);
                if (overlapXZ(p.getBoundingBox(), box) || !ground && overlapXZ(p.getBoundingBox(), ring)) return null;
            }
            Set<Integer> out = new java.util.TreeSet<>();
            int leaves = 0;
            int cuts = 0;
            for (int i = 0; i < pieces.size(); i++) {
                if (!counts(i) || out.contains(i)) continue;
                // the block round a pad keeps off other pads; a street or the dock head may run along it
                StructurePiece piece = pieces.get(i);
                boolean flat = i == 0 || TrailSlabs.isTrail(piece);
                if (!overlapXZ(piece.getBoundingBox(), flat ? box : ring)) continue;
                if (leaf(i, name)) {
                    if (++leaves > MAX_DISPLACED) return null;
                    out.add(i);
                    continue;
                }
                List<Integer> subtree = cuttable(i);
                if (subtree == null || ++cuts > MAX_CUTS) return null;
                
                out.addAll(subtree);
            }
            return out;
        }

        /** Takes the pieces of {@code displaced} out of the plan (the harbour front took their place). */
        private void giveWay(Set<Integer> displaced) {
            for (int d : displaced) {
                keep[d] = false;
                why[d] = PlanReport.Reason.OVERLAP;
            }
            displacedCount += displaced.size();
        }

        /** Whether the plan's piece {@code i} is a building or decoration on a street with nothing hanging from it. */
        private boolean leaf(int i, String name) {
            StructurePiece piece = pieces.get(i);
            String own = ShoreBuildings.name(piece);
            // the dock fork's customs house gives way only to the quay's own (it moves to the harbour)
            boolean kept = KEPT.contains(own) && !(own.equals("customs_house") && name.equals("customs_house"));
            if (i == 0 || !PortStructure.sinksIntoTerrain(piece) || ShoreBuildings.isShoreBuilding(piece) || kept) {
                return false;
            }
            for (int j = 0; j < pieces.size(); j++) {
                if (keep[j] && j != i && nodes.get(j).parent() == i) return false;
            }
            return true;
        }

        /**
         * The street piece {@code i} with every kept piece hanging from it, when it may be cut back: a trail not on the
         * dock head, at most {@link #MAX_CUT} pieces, none of them kept on purpose; else null.
         */
        private @Nullable List<Integer> cuttable(int i) {
            if (i == 0 || !TrailSlabs.isTrail(pieces.get(i)) || nodes.get(i).parent() <= 0) return null;
            List<Integer> out = new ArrayList<>(List.of(i));
            for (int j = i + 1; j < pieces.size(); j++) {
                int p = nodes.get(j).parent();
                if (keep[j] && out.contains(p)) {
                    StructurePiece piece = pieces.get(j);
                    if (KEPT.contains(ShoreBuildings.name(piece)) || ShoreBuildings.isShoreBuilding(piece)) return null;
                    out.add(j);
                    if (out.size() > MAX_CUT) return null;
                }
            }
            return out;
        }

        private boolean present(String name) {
            for (StructurePiece p : all()) if (name.equals(ShoreBuildings.name(p))) return true;
            return false;
        }

        /** The ground under a building's corners and middle at most {@code max_cut} rows over its floor. */
        private boolean groundFits(BoundingBox box) {
            int[][] samples = {{box.minX(), box.minZ()}, {box.maxX(), box.minZ()}, {box.minX(), box.maxZ()}, {box.maxX(), box.maxZ()},
                    {(box.minX() + box.maxX()) / 2, (box.minZ() + box.maxZ()) / 2}};
            for (int[] s : samples) {
                if (env.heights().firstFree(s[0], s[1]) - 1 > deck + env.maxCut()) return false;
            }
            return true;
        }
    }
}
