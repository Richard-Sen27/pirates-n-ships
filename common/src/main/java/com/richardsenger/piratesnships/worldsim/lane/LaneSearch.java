package com.richardsenger.piratesnships.worldsim.lane;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import java.util.Optional;

/**
 * One lane search in up to four phases (LANE2, design.md §13 "Height-aware lanes", pure: no world access), resumable
 * like {@link LanePathfinder.Search}:
 *
 * <ol>
 *   <li>{@link Phase#LOCAL}: the fine search with the smallest budget ({@code params.minCells}, 20 000 cells by default).
 *       Short lanes and ports on a small closed water (a lake, a pond, a bay cut off by a sandbar) end here, before a
 *       coarse pass that would wander up rivers; only a search that runs out of cells goes on, and the terrain it read
 *       stays cached for the next phases.</li>
 *   <li>{@link Phase#COARSE}: A* on the coarse grid (64-block height cells, {@link TerrainSeaGrid.Rule#ANY}) with a fixed
 *       budget of {@code connectedBudget / 16} coarse cells (four times the water of the fine budget, at least
 *       {@value #MIN_COARSE_CELLS}), no land margin and no string pulling. It decides whether the
 *       two ends share a sea and, if so, gives the fine search a corridor: the coarse path's cells widened by
 *       {@code corridorRadius} coarse cells.</li>
 *   <li>{@link Phase#CORRIDOR} (only when the coarse pass found a path): the fine search, limited to the corridor, with
 *       the raised budget {@code connectedBudget}.</li>
 *   <li>{@link Phase#FULL}: the fine search over the whole grid, when the corridor holds no lane (budget
 *       {@code connectedBudget}) or the coarse pass found none (the distance budget of {@code params}). Its verdict
 *       stands: NO_PATH only when every fine cell the start's sea reaches was searched, so "separate seas" is never
 *       said of two ends the fine cells connect.</li>
 * </ol>
 *
 * Without a coarse grid the search is the plain fine search with the distance budget (the biome map before LANE2).
 */
public final class LaneSearch {

    public enum Phase { LOCAL, COARSE, CORRIDOR, FULL }

    /** The coarse pass's budget is {@code connectedBudget / 16} coarse cells, at least this many. */
    static final int MIN_COARSE_CELLS = 2_000;

    private final SeaGrid fine;
    private final SeaGrid coarse;
    private final int fromX, fromZ, toX, toZ;
    private final LanePathfinder.Params params;
    private final int connectedBudget;
    private final int corridorRadius;

    private Phase phase;
    private LanePathfinder.Search search;
    private LanePathfinder.Result coarseResult;
    private LanePathfinder.Result corridorResult;
    private LanePathfinder.Result result;
    private int expandedBefore;

    /**
     * @param coarse          the coarse grid, or null for the fine search alone
     * @param connectedBudget fine cells a search may expand once the coarse pass found the two ends connected
     * @param corridorRadius  coarse cells the corridor reaches beyond the coarse path
     */
    public LaneSearch(SeaGrid fine, SeaGrid coarse, int fromX, int fromZ, int toX, int toZ, LanePathfinder.Params params,
                      int connectedBudget, int corridorRadius) {
        this.fine = fine;
        this.coarse = coarse;
        this.fromX = fromX;
        this.fromZ = fromZ;
        this.toX = toX;
        this.toZ = toZ;
        this.params = params;
        this.connectedBudget = Math.max(1, connectedBudget);
        this.corridorRadius = Math.max(0, corridorRadius);
        if (coarse != null && coarse.cellBlocks() > fine.cellBlocks()) {
            phase = Phase.LOCAL;
            int local = Math.max(1, Math.min(params.minCells(), this.connectedBudget));
            search = new LanePathfinder.Search(fine, fromX, fromZ, toX, toZ, params.withBudget(local));
        } else {
            phase = Phase.FULL;
            search = new LanePathfinder.Search(fine, fromX, fromZ, toX, toZ, params);
        }
    }

    /** The result once the search has ended, else null. */
    public LanePathfinder.Result result() {
        return result;
    }

    public boolean done() {
        return result != null;
    }

    /** The phase running now (or the last one). */
    public Phase phase() {
        return phase;
    }

    /** The coarse pass's result, or null (no coarse grid, or not finished). */
    public LanePathfinder.Result coarseResult() {
        return coarseResult;
    }

    /** The corridor search's result, or null (none ran, or not finished). */
    public LanePathfinder.Result corridorResult() {
        return corridorResult;
    }

    /** Cells expanded over every phase so far (coarse cells included). */
    public int totalExpanded() {
        return expandedBefore + (search == null ? 0 : search.expanded());
    }

    /** Runs to the end. */
    public LanePathfinder.Result run() {
        while (result == null) step(Long.MAX_VALUE);
        return result;
    }

    /**
     * Works until the search ends or {@code System.nanoTime()} passes {@code deadlineNanos} ({@code Long.MAX_VALUE}:
     * no deadline). Returns the result if it ended.
     */
    public Optional<LanePathfinder.Result> step(long deadlineNanos) {
        while (result == null) {
            Optional<LanePathfinder.Result> r = deadlineNanos == Long.MAX_VALUE ? Optional.of(search.run()) : search.step(deadlineNanos);
            if (r.isEmpty()) break;
            advance(r.get());
            if (deadlineNanos != Long.MAX_VALUE && System.nanoTime() - deadlineNanos > 0) break;
        }
        return Optional.ofNullable(result);
    }

    private void advance(LanePathfinder.Result r) {
        expandedBefore += search.expanded();
        switch (phase) {
            case LOCAL -> {
                if (r.status() != LanePathfinder.Status.BUDGET) {
                    finish(r);
                } else {
                    phase = Phase.COARSE;
                    int radius = (int) Math.ceil((double) params.endpointRadius() * fine.cellBlocks() / coarse.cellBlocks()) + 1;
                    int coarseBudget = Math.max(MIN_COARSE_CELLS, connectedBudget / 16);
                    LanePathfinder.Params cp = new LanePathfinder.Params(1.0, coarseBudget, radius, 1.0, coarseBudget, 0, -1);
                    search = new LanePathfinder.Search(coarse, fromX, fromZ, toX, toZ, cp);
                }
            }
            case COARSE -> {
                coarseResult = r;
                if (r.found()) {
                    LongOpenHashSet corridor = corridor(search);
                    int cb = coarse.cellBlocks();
                    SeaGrid.CellPredicate inside = (cx, cz) -> corridor.contains(key(
                            Math.floorDiv(fine.centreOf(cx), cb), Math.floorDiv(fine.centreOf(cz), cb)));
                    phase = Phase.CORRIDOR;
                    search = new LanePathfinder.Search(fine, fromX, fromZ, toX, toZ, params.withBudget(connectedBudget), inside);
                } else {
                    startFull(params);
                }
            }
            case CORRIDOR -> {
                corridorResult = r;
                if (r.found() || r.status() == LanePathfinder.Status.NO_START || r.status() == LanePathfinder.Status.NO_END) {
                    finish(r);
                } else {
                    startFull(params.withBudget(connectedBudget));
                }
            }
            case FULL -> finish(r);
        }
    }

    private void finish(LanePathfinder.Result r) {
        result = r;
        search = null;
    }

    private void startFull(LanePathfinder.Params p) {
        phase = Phase.FULL;
        search = new LanePathfinder.Search(fine, fromX, fromZ, toX, toZ, p);
    }

    private LongOpenHashSet corridor(LanePathfinder.Search coarseSearch) {
        LongOpenHashSet set = new LongOpenHashSet();
        for (LanePathfinder.Cell c : coarseSearch.path()) {
            for (int dx = -corridorRadius; dx <= corridorRadius; dx++) {
                for (int dz = -corridorRadius; dz <= corridorRadius; dz++) set.add(key(c.x() + dx, c.z() + dz));
            }
        }
        return set;
    }

    private static long key(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }
}
