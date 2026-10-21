package com.richardsenger.piratesnships.world.structure;

import com.richardsenger.piratesnships.world.WorldConfig;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Streets never over water (STR20, design.md §10.1 "Streets never over water, road ends that go somewhere"; the human,
 * 2026-10-20: "a village that had a path just through a little lake"). One per plan, on the plan's water map
 * ({@link PondRule.Water}, from the generator's noise), never the world.
 *
 * <ul>
 *     <li>{@link #cut} (after the land rule, before the levelling): a street, trail or lane piece with a sampled column
 *     in a large water body ({@link PondRule}: the sea, a river, a lake) is left out with what hangs from it
 *     ({@link PlanReport.Reason#WATER}), so a street ends before the water (and before the harbour's shallows) instead
 *     of running over it on boards; a building whose footprint or apron stands in a lake above the sea is left out the
 *     same way (the sea's shallows stay the land rule's: a pad may reclaim them, STR10).</li>
 *     <li>{@link #ponds} (last): every pond under a kept land piece's footprint (a building's with its apron) becomes a
 *     {@link GroundFillPiece}. With {@code fill_ponds} off a pond counts as a large body.</li>
 * </ul>
 * Columns are sampled every second block and on the box's edges ({@link RoadEndRules#samples}); a body is classified
 * once and remembered for all its columns.
 */
public final class StreetWater {

    private final PondRule.Water water;
    private final int seaSurface;
    private final int maxColumns;
    private final boolean fillPonds;
    private final Map<Long, PondRule.Body> bodies = new HashMap<>();
    private final Map<Long, Integer> tops = new HashMap<>();

    public StreetWater(PondRule.Water water, int seaSurface, int maxColumns, boolean fillPonds) {
        this.water = water;
        this.seaSurface = seaSurface;
        this.maxColumns = maxColumns;
        this.fillPonds = fillPonds;
    }

    /** With the configured {@code pond_fill_columns} and {@code fill_ponds}. */
    public static StreetWater configured(PondRule.Water water, int seaSurface) {
        return new StreetWater(water, seaSurface, WorldConfig.ROADS_POND_FILL_COLUMNS.get(), WorldConfig.ROADS_FILL_PONDS.get());
    }

    /** The water top of a column (memoised). */
    public int top(int x, int z) {
        return tops.computeIfAbsent(PondRule.column(x, z), k -> water.top(x, z));
    }

    /** The body of water of a column (memoised for all its columns); {@link PondRule.Kind#DRY} when dry. */
    public PondRule.Body body(int x, int z) {
        long key = PondRule.column(x, z);
        PondRule.Body known = bodies.get(key);
        if (known != null) return known;
        PondRule.Body body = PondRule.classify(this::top, x, z, maxColumns, seaSurface);
        if (body.kind() == PondRule.Kind.DRY) {
            bodies.put(key, body);
            return body;
        }
        for (long c : body.columns()) bodies.putIfAbsent(c, body);
        bodies.put(key, body);
        return body;
    }

    /** Whether a column holds any water (the plan's map). */
    public boolean wet(int x, int z) {
        return top(x, z) != PondRule.DRY;
    }

    /** Whether a column holds water that ends a street: a large body, or a pond when ponds are not filled. */
    public boolean blocks(int x, int z) {
        PondRule.Body b = body(x, z);
        return b.kind() == PondRule.Kind.LARGE || b.kind() == PondRule.Kind.POND && !fillPonds;
    }

    private @org.jetbrains.annotations.Nullable PortStructure.Terrain terrain;
    private int reclaimDepth;
    private List<com.richardsenger.piratesnships.world.port.ShipSpot.Rect> harbour = List.of();
    private int harbourReach;

    /**
     * Lets a street keep shallow sea it crosses behind the harbour (a lagoon arm at most {@code depth} deep, STR10's
     * {@code max_fill_depth}): such a column is reclaimed under the street ({@link #ponds}) instead of ending it, unless it
     * lies within {@code reach} of the harbour's basins and fronts ({@code harbour}): a street never runs into the
     * shallows before a berth or a pier (STR14). {@code depth} 0: never.
     */
    public StreetWater reclaiming(PortStructure.Terrain terrain, int depth, List<com.richardsenger.piratesnships.world.port.ShipSpot.Rect> harbour,
                                  int reach) {
        this.terrain = terrain;
        this.reclaimDepth = depth;
        this.harbour = harbour;
        this.harbourReach = reach;
        return this;
    }

    /** Whether a large body's column may be reclaimed under a street (see {@link #reclaiming}). */
    public boolean reclaimable(int x, int z) {
        if (!fillPonds || terrain == null || reclaimDepth <= 0 || !wet(x, z)) return false;
        // the sea (its floor under the sea surface), at most the reclaim depth deep
        int floor = terrain.firstFree(x, z);
        if (floor > seaSurface || seaSurface - floor + 1 > reclaimDepth) return false;
        return harbour.isEmpty() || BasinProfile.distance(x, z, harbour) > harbourReach;
    }

    /** Whether a column under a street ends it: water that {@link #blocks} and that cannot be reclaimed. */
    boolean endsStreet(int x, int z) {
        return wet(x, z) && blocks(x, z) && !reclaimable(x, z);
    }

    /**
     * Leaves out every kept trail piece over water that ends a street and every building in a lake above the sea, with
     * what hangs from them (parents come before their children); returns how many it left out for a reason of its own.
     */
    public int cut(List<StructurePiece> pieces, List<LandFilter.Node> nodes, boolean[] keep, PlanReport.Reason[] why) {
        return cut(pieces, nodes, keep, why, null, false, null);
    }

    /**
     * As {@link #cut(List, List, boolean[], PlanReport.Reason[])}; with {@code resite} a street over water is first
     * swapped for a straight off the water ({@link PlanRepair#swapTrail}, {@code env}'s land rule), counted in {@code report}.
     */
    public int cut(List<StructurePiece> pieces, List<LandFilter.Node> nodes, boolean[] keep, PlanReport.Reason[] why,
                   @org.jetbrains.annotations.Nullable PlanRepair.Env env, boolean resite, @org.jetbrains.annotations.Nullable PlanReport report) {
        int cut = 0;
        for (int i = 1; i < pieces.size(); i++) {
            if (!keep[i]) continue;
            int parent = nodes.get(i).parent();
            if (parent >= 0 && parent < i && !keep[parent]) {
                keep[i] = false;
                why[i] = PlanReport.Reason.CHILD;
                continue;
            }
            StructurePiece piece = pieces.get(i);
            if (!nodes.get(i).land() || ShoreBuildings.isShoreBuilding(piece)) continue;
            boolean trail = isTrail(piece);
            boolean building = nodes.get(i).building();
            if (!trail && !building) continue;
            BoundingBox box = trail ? piece.getBoundingBox() : piece.getBoundingBox().inflatedBy(1, 0, 1);
            if (trail ? anyBlocking(box) : inLake(box)) {
                // a street is first swapped for a straight on the same connector that stays off the water (as the land
                // rule re-sites one, PlanRepair), so the network behind it is not lost to a corner in a lagoon
                if (trail && env != null && resite) {
                    int parentOf = parent;
                    int rerooted = PlanRepair.swapTrail(pieces, nodes, keep, why, i, env, candidate -> !anyBlocking(candidate.getBoundingBox())
                            && PlanRepair.onLand(candidate, parentOf, false, env.water()));
                    if (rerooted >= 0) {
                        why[i] = PlanReport.Reason.WATER;
                        if (report != null) {
                            report.swapped++;
                            report.rerooted += rerooted;
                        }
                        continue;
                    }
                }
                keep[i] = false;
                why[i] = PlanReport.Reason.WATER;
                cut++;
            }
        }
        return cut;
    }

    /**
     * Whether a sampled column of a street's roadway (its box less the one-block verge ring, where the cobbled crown and
     * the kerbs lie) holds water that ends a street. A verge cell at the water's edge is left to the shore (a bank).
     */
    private boolean anyBlocking(BoundingBox box) {
        BoundingBox road = box.getXSpan() > 2 && box.getZSpan() > 2 ? box.inflatedBy(-1, 0, -1) : box;
        for (int x : RoadEndRules.samples(road.minX(), road.maxX())) {
            for (int z : RoadEndRules.samples(road.minZ(), road.maxZ())) {
                if (endsStreet(x, z)) return true;
            }
        }
        return false;
    }

    /** Whether a sampled column of the box lies in a body that ends a street and stands above the sea. */
    private boolean inLake(BoundingBox box) {
        for (int x : RoadEndRules.samples(box.minX(), box.maxX())) {
            for (int z : RoadEndRules.samples(box.minZ(), box.maxZ())) {
                if (!wet(x, z) || !blocks(x, z)) continue;
                if (top(x, z) > seaSurface) return true;
            }
        }
        return false;
    }

    /**
     * The ponds under the kept land pieces (a trail's box, a building's box with its apron), one {@link GroundFillPiece}
     * each, in the order first found; none with {@code fill_ponds} off.
     */
    public List<GroundFillPiece> ponds(List<StructurePiece> pieces, boolean[] keep) {
        if (!fillPonds) return List.of();
        Map<Long, PondRule.Body> found = new LinkedHashMap<>();
        for (int i = 1; i < pieces.size(); i++) {
            if (!keep[i]) continue;
            StructurePiece piece = pieces.get(i);
            boolean trail = isTrail(piece);
            if (!trail && !PortStructure.sinksIntoTerrain(piece) && !HarbourPlanner.isQuayBuilding(piece)) continue;
            BoundingBox box = trail ? piece.getBoundingBox() : piece.getBoundingBox().inflatedBy(1, 0, 1);
            for (int x : RoadEndRules.samples(box.minX(), box.maxX())) {
                for (int z : RoadEndRules.samples(box.minZ(), box.maxZ())) {
                    if (!wet(x, z)) continue;
                    PondRule.Body b = body(x, z);
                    if (b.kind() == PondRule.Kind.POND) found.putIfAbsent(b.columns().get(0), b);
                }
            }
        }
        List<GroundFillPiece> out = new ArrayList<>();
        for (PondRule.Body b : found.values()) out.add(new GroundFillPiece(b.columns(), b.tops()));
        // the shallow sea a kept street crosses behind the harbour, reclaimed under its whole box (verges too), one fill
        // per street so its box is the street's own
        java.util.Set<Long> seen = new java.util.HashSet<>();
        for (int i = 1; i < pieces.size(); i++) {
            if (!keep[i] || !isTrail(pieces.get(i))) continue;
            BoundingBox box = pieces.get(i).getBoundingBox();
            List<Long> cols = new ArrayList<>();
            List<Integer> rows = new ArrayList<>();
            for (int x = box.minX(); x <= box.maxX(); x++) {
                for (int z = box.minZ(); z <= box.maxZ(); z++) {
                    if (!wet(x, z) || !blocks(x, z) || !reclaimable(x, z) || !seen.add(PondRule.column(x, z))) continue;
                    cols.add(PondRule.column(x, z));
                    rows.add(Math.min(top(x, z), seaSurface));
                }
            }
            if (!cols.isEmpty()) out.add(new GroundFillPiece(cols, rows));
        }
        return out;
    }

    static boolean isTrail(StructurePiece piece) {
        return piece instanceof PoolElementStructurePiece p && p.getElement().getProjection() == StructureTemplatePool.Projection.TERRAIN_MATCHING;
    }
}
