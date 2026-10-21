package com.richardsenger.piratesnships.world.structure;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.world.port.ShipSpot;
import com.richardsenger.piratesnships.world.port.ShipSpots;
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
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Puts a village's lighthouse where its roll says (STR12c, design.md §10.1 "Where the lighthouse stands"; the rules in
 * {@link LighthouseSites}). Run by {@code PortStructure.arrange} after the plan's rules (the land rule, the levelling,
 * the overlap rule, {@link PlanRepair#oneLighthouse}), so the pieces it adds are judged here, against the kept pieces,
 * the real sea (a shore building reclaims no water) and the harbour's room:
 *
 * <ul>
 *     <li><b>quay</b>: the jigsaw's tower on the dock head's {@code shore_out} stays (STR12a).</li>
 *     <li><b>shore</b>: 1 to 3 {@code shore_path} pieces hang from that connector, each on land with the sea beside its
 *     wall, turning with a bend where the coast turns ({@link LighthouseSites#turn}), laid as the levelling lays a street
 *     (its bed on the ground under its centre, a row at most from the piece before); the tower at the end, its foundation
 *     on the path's bed row and its corners on land. Fewer paths when the tower does not fit after the last.</li>
 *     <li><b>mole</b>: a {@code mole_<length>} (14, 11 or 8) out to sea from the connector, or from the end of one to
 *     three level shore paths when the berths need the room, its water columns off the berth basins, the ship spot and
 *     the pier's run ({@link LighthouseSites#clear}); the tower on its tip over the water. Else the shore path.</li>
 *     <li><b>headland</b>: the tower alone ({@link LighthouseSites#headland}) on its pad, its door toward the dock head;
 *     {@link HeadlandPath} lays the footpath to the village. Else the shore path.</li>
 * </ul>
 * The shore path falls back to the quay. The tower's design is rolled after the placement ({@link LighthouseSites#design}).
 * The new pieces take the jigsaw tower's slot in the plan (the first of them) and follow at its end, each after the
 * piece it hangs from; nothing the jigsaw placed moves.
 */
public final class LighthousePlanner {

    /** The shore connector's name (the dock head's and the shore path's out, the tower's and the path's in). */
    static final String SHORE_OUT = Constants.MOD_ID + ":shore_out";
    /** The moles' lengths, the longest tried first. */
    static final int[] MOLE_LENGTHS = {14, 11, 8};

    private LighthousePlanner() {
    }

    /** What the planner did, for the plan's report: the roll, where the tower went, its design and the pieces it used. */
    public record Result(LighthouseSites.Placement rolled, LighthouseSites.Placement placed, LighthouseSites.Design design,
                         int paths, int moleLength) {

        @Override
        public String toString() {
            return placed.key() + (placed != rolled ? " (rolled " + rolled.key() + ")" : "") + ", " + design.template()
                    + (paths > 0 ? ", " + paths + " shore path pieces" : "") + (moleLength > 0 ? ", mole " + moleLength : "");
        }
    }

    /** The surface row of a column (the top solid block, as the levelling reads it for a trail). */
    @FunctionalInterface
    public interface Surface {
        int row(int x, int z);
    }

    /**
     * What the planner reads: the templates and pools, the real sea ({@code water}), the plan's heights (the headland)
     * and surface rows (the paths' beds), the sea surface row, the village's roll seed and whether it is a cold shore,
     * the weights and headland limits, the most a path's bed may lie off its ground, and the window the headland must
     * stay in (a centre and a reach).
     */
    public record Env(StructureTemplateManager templates, HolderGetter<StructureTemplatePool> pools, LandFilter.Water water,
                      LighthouseSites.Heights heights, Surface surface, int seaSurface, long seed, boolean cold,
                      LighthouseSites.Weights weights, int headlandSearch, int headlandMinRise, int maxBedOff, int windowX,
                      int windowZ, int windowReach) {
    }

    /** {@code keep} and {@code why} grown with the pieces added, and what was done (null: no lighthouse to place). */
    public record Applied(boolean[] keep, PlanReport.Reason[] why, @Nullable Result result) {
    }

    /**
     * Places the lighthouse of the plan {@code pieces} ({@code nodes}, {@code keep}, {@code why} as the plan has them):
     * the kept lighthouse hung from the start's shore connector is replaced by the rolled placement; a plan without one
     * (the land rule dropped it, a datapack's pools) is left as it is.
     */
    public static Applied apply(List<StructurePiece> pieces, List<LandFilter.Node> nodes, boolean[] keep, PlanReport.Reason[] why, Env env) {
        return apply(pieces, nodes, keep, why, env, null);
    }

    /**
     * As {@link #apply(List, List, boolean[], PlanReport.Reason[], Env)}; STR15: {@code quayEnd}, when the harbour front
     * ({@link HarbourPlanner}) built quays over the dock head's east edge, is the far connector of the east quays: the shore
     * path and the mole start there instead of at the dock head's shore connector, and a tower that falls back to the quay
     * stands there, beyond the quays (the quay placement rolled as such keeps its place at the dock head: the quays were
     * laid beyond it). When nothing fits, nothing changes ({@code PortStructure.arrange} cuts the quays back and tries
     * again).
     */
    public static Applied apply(List<StructurePiece> pieces, List<LandFilter.Node> nodes, boolean[] keep, PlanReport.Reason[] why, Env env,
                                StructureTemplate.@Nullable StructureBlockInfo quayEnd) {
        int t = jigsawTower(pieces, keep);
        if (t < 0 || !(pieces.get(0) instanceof PoolElementStructurePiece start)) return new Applied(keep, why, null);
        PoolElementStructurePiece tower = (PoolElementStructurePiece) pieces.get(t);
        JigsawJunction up = tower.getJunctions().get(0);
        StructureTemplate.StructureBlockInfo dockHead = WallRuns.jigsawAt(start, env.templates(), up.getSourceX(), up.getSourceZ());
        if (dockHead == null) return new Applied(keep, why, null);
        LighthouseSites.Placement rolled = LighthouseSites.roll(env.seed(), env.weights());
        boolean beyondQuays = quayEnd != null && rolled != LighthouseSites.Placement.QUAY;
        StructureTemplate.StructureBlockInfo dock = beyondQuays ? asShoreConnector(quayEnd, dockHead) : dockHead;
        Plan plan = new Plan(pieces, keep, t, env, keepOut(pieces, keep, env.templates()));

        List<LighthouseSites.Placement> order = switch (rolled) {
            case QUAY -> List.of(LighthouseSites.Placement.QUAY);
            case SHORE -> List.of(LighthouseSites.Placement.SHORE, LighthouseSites.Placement.QUAY);
            case MOLE -> List.of(LighthouseSites.Placement.MOLE, LighthouseSites.Placement.SHORE, LighthouseSites.Placement.QUAY);
            case HEADLAND -> List.of(LighthouseSites.Placement.HEADLAND, LighthouseSites.Placement.SHORE, LighthouseSites.Placement.QUAY);
        };
        for (LighthouseSites.Placement placement : order) {
            LighthouseSites.Design design = LighthouseSites.design(env.seed(), placement, env.cold(), env.weights());
            StructurePoolElement element = element(env, VillageKeys.LIGHTHOUSES, design.template());
            if (element == null) return new Applied(keep, why, null);
            Chain chain = switch (placement) {
                case QUAY -> beyondQuays ? plan.quayEnd(dock, element) : plan.quay(tower, element);
                case SHORE -> plan.shore(dock, element);
                case MOLE -> plan.mole(dock, element);
                case HEADLAND -> plan.headland(start, element);
            };
            if (chain == null) continue;
            return commit(pieces, nodes, keep, why, t, chain, new Result(rolled, placement, design, chain.paths, chain.moleLength));
        }
        return new Applied(keep, why, null);
    }

    /**
     * STR15: the harbour front's far quay connector ({@code quay}) read as a shore connector: its cell and way out, with
     * the dock head's shore connector's data (its name and target), so the paths, the mole and the tower attach to it.
     */
    static StructureTemplate.StructureBlockInfo asShoreConnector(StructureTemplate.StructureBlockInfo quay,
                                                                 StructureTemplate.StructureBlockInfo shore) {
        return new StructureTemplate.StructureBlockInfo(quay.pos(), quay.state(), shore.nbt() == null ? null : shore.nbt().copy());
    }

    /** The kept lighthouse hung from the start (its first junction starts in the start's box), or -1. */
    static int jigsawTower(List<StructurePiece> pieces, boolean[] keep) {
        BoundingBox startBox = pieces.get(0).getBoundingBox();
        for (int i = 1; i < pieces.size(); i++) {
            if (!keep[i] || !ShoreBuildings.isLighthouse(ShoreBuildings.name(pieces.get(i)))
                    || !(pieces.get(i) instanceof PoolElementStructurePiece p) || p.getJunctions().isEmpty()) {
                continue;
            }
            JigsawJunction up = p.getJunctions().get(0);
            if (startBox.isInside(new BlockPos(up.getSourceX(), startBox.minY(), up.getSourceZ()))) return i;
        }
        return -1;
    }

    /** The new pieces in hanging order; the first takes the jigsaw tower's slot (its parent is the start or nothing). */
    private record Chain(List<PoolElementStructurePiece> pieces, int paths, int moleLength) {
    }

    private static Applied commit(List<StructurePiece> pieces, List<LandFilter.Node> nodes, boolean[] keep, PlanReport.Reason[] why, int t,
                                  Chain chain, Result result) {
        int n = pieces.size();
        int added = chain.pieces().size() - 1;
        boolean[] k = java.util.Arrays.copyOf(keep, n + added);
        PlanReport.Reason[] w = java.util.Arrays.copyOf(why, n + added);
        pieces.set(t, chain.pieces().get(0));
        nodes.set(t, new LandFilter.Node(chain.pieces().get(0).getBoundingBox(), 0, false, false));
        int parent = t;
        for (int i = 1; i < chain.pieces().size(); i++) {
            pieces.add(chain.pieces().get(i));
            nodes.add(new LandFilter.Node(chain.pieces().get(i).getBoundingBox(), parent, false, false));
            k[pieces.size() - 1] = true;
            parent = pieces.size() - 1;
        }
        return new Applied(k, w, result);
    }

    /**
     * The harbour's room a mole or a headland keeps off: every berth's basin and the ship spot in front of the pier
     * (both {@link BerthBasins}), and the pier's run: its box stretched seaward by the extension sections' reach, with
     * its own basin-wide front, so a pier that grows later still has its berths.
     */
    static List<ShipSpot.Rect> keepOut(List<StructurePiece> pieces, boolean[] keep, StructureTemplateManager templates) {
        List<StructurePiece> kept = new ArrayList<>();
        for (int i = 0; i < pieces.size(); i++) if (keep[i]) kept.add(pieces.get(i));
        int clearance = com.richardsenger.piratesnships.world.WorldConfig.PORTS_SHIP_CLEARANCE.get();
        List<ShipSpot.Rect> out = new ArrayList<>(BerthBasins.basins(kept, templates, clearance));
        out.addAll(BerthBasins.fronts(kept, templates, clearance));
        for (BerthBasins.Moored m : BerthBasins.berths(kept, templates)) {
            StructurePiece pier = null;
            for (StructurePiece p : kept) {
                if (p.getBoundingBox().isInside(m.berth().pos())) pier = p;
            }
            if (pier == null) continue;
            Direction bow = m.berth().bow();
            BoundingBox b = pier.getBoundingBox();
            int reach = SiteSearch.EXTENSION_REACH;
            BoundingBox run = new BoundingBox(b.minX() + Math.min(0, bow.getStepX() * reach), b.minY(), b.minZ() + Math.min(0, bow.getStepZ() * reach),
                    b.maxX() + Math.max(0, bow.getStepX() * reach), b.maxY(), b.maxZ() + Math.max(0, bow.getStepZ() * reach));
            out.add(new ShipSpot.Rect(run.minX(), run.minZ(), run.maxX(), run.maxZ()).inflate(2));
            out.add(BerthBasins.front(run, bow, ShipSpots.LARGEST_SHIPPED, clearance));
        }
        return out;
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

    /**
     * {@code element} hung on {@code from} by a connector that attaches to it, the connector at row {@code y}, with a
     * junction back to {@code from} ({@code parent}: the parent's projection, what the junction records); null when none
     * of its connectors attaches.
     */
    static @Nullable PoolElementStructurePiece attach(StructureTemplate.StructureBlockInfo jigsaw, StructurePoolElement element, int y, int groundLevelDelta,
                                                      StructureTemplatePool.Projection parent, StructureTemplateManager templates) {
        Direction facing = JigsawBlock.getFrontFacing(jigsaw.state());
        BlockPos target = jigsaw.pos().relative(facing);
        for (Rotation rotation : Rotation.values()) {
            for (StructureTemplate.StructureBlockInfo in : element.getShuffledJigsawBlocks(templates, BlockPos.ZERO, rotation, RandomSource.create(0L))) {
                if (!JigsawBlock.canAttach(jigsaw, in)) continue;
                BlockPos position = new BlockPos(target.getX(), y, target.getZ()).subtract(in.pos());
                BoundingBox box = element.getBoundingBox(templates, position, rotation);
                PoolElementStructurePiece piece = new PoolElementStructurePiece(templates, element, position, groundLevelDelta, rotation, box,
                        LiquidSettings.APPLY_WATERLOGGING);
                piece.addJunction(new JigsawJunction(jigsaw.pos().getX(), jigsaw.pos().getY(), jigsaw.pos().getZ(), y - jigsaw.pos().getY(), parent));
                return piece;
            }
        }
        return null;
    }

    /** {@code piece}'s shore connector that leads on ({@code shore_out}), or null. */
    static @Nullable StructureTemplate.StructureBlockInfo shoreOut(PoolElementStructurePiece piece, StructureTemplateManager templates) {
        for (StructureTemplate.StructureBlockInfo info : piece.getElement().getShuffledJigsawBlocks(templates, piece.getPosition(),
                piece.getRotation(), RandomSource.create(0L))) {
            if (info.nbt() != null && SHORE_OUT.equals(info.nbt().getString("name"))) return info;
        }
        return null;
    }

    /** One plan's state while the placements are tried. */
    private static final class Plan {
        private final List<StructurePiece> pieces;
        private final boolean[] keep;
        private final int tower;
        private final Env env;
        private final List<ShipSpot.Rect> keepOut;

        Plan(List<StructurePiece> pieces, boolean[] keep, int tower, Env env, List<ShipSpot.Rect> keepOut) {
            this.pieces = pieces;
            this.keep = keep;
            this.tower = tower;
            this.env = env;
            this.keepOut = keepOut;
        }

        /** Whether {@code box} overlaps no kept piece (but the jigsaw's tower, which goes) nor a piece of {@code chain}. */
        boolean free(BoundingBox box, List<PoolElementStructurePiece> chain) {
            for (int i = 0; i < pieces.size(); i++) {
                if (i == tower || !keep[i]) continue;
                if (pieces.get(i).getBoundingBox().intersects(box)) return false;
            }
            for (PoolElementStructurePiece p : chain) {
                if (p.getBoundingBox().intersects(box)) return false;
            }
            return true;
        }

        // --- quay ---------------------------------------------------------------------------------------------

        @Nullable Chain quay(PoolElementStructurePiece old, StructurePoolElement element) {
            if (old.getElement().toString().equals(element.toString())) return new Chain(List.of(old), 0, 0);
            BoundingBox box = element.getBoundingBox(env.templates(), old.getPosition(), old.getRotation());
            PoolElementStructurePiece swapped = new PoolElementStructurePiece(env.templates(), element, old.getPosition(),
                    old.getGroundLevelDelta(), old.getRotation(), box, LiquidSettings.APPLY_WATERLOGGING);
            for (JigsawJunction j : old.getJunctions()) swapped.addJunction(j);
            if (!free(box, List.of())) return null;
            return new Chain(List.of(swapped), 0, 0);
        }

        /**
         * STR15: the tower at the far end of the harbour front's quays, its foundation on the quay's row, its door toward
         * the quay, its corners on land.
         */
        @Nullable Chain quayEnd(StructureTemplate.StructureBlockInfo end, StructurePoolElement element) {
            PoolElementStructurePiece tower = attach(end, element, end.pos().getY(), 1, StructureTemplatePool.Projection.RIGID, env.templates());
            if (tower == null || !free(tower.getBoundingBox(), List.of()) || !cornersOnLand(tower.getBoundingBox())) return null;
            return new Chain(List.of(tower), 0, 0);
        }

        // --- shore --------------------------------------------------------------------------------------------

        @Nullable Chain shore(StructureTemplate.StructureBlockInfo dock, StructurePoolElement towerElement) {
            List<PoolElementStructurePiece> paths = paths(dock, LighthouseSites.paths(env.seed()), false);
            for (int k = paths.size(); k >= 1; k--) {
                List<PoolElementStructurePiece> prefix = paths.subList(0, k);
                PoolElementStructurePiece last = prefix.get(k - 1);
                StructureTemplate.StructureBlockInfo out = shoreOut(last, env.templates());
                if (out == null) continue;
                // a building on a trail: its foundation on the path's bed row, a row under the connector
                PoolElementStructurePiece tower = attach(out, towerElement, out.pos().getY() - 1, 1,
                        StructureTemplatePool.Projection.TERRAIN_MATCHING, env.templates());
                if (tower == null || !free(tower.getBoundingBox(), prefix) || !cornersOnLand(tower.getBoundingBox())) continue;
                List<PoolElementStructurePiece> chain = new ArrayList<>(prefix);
                chain.add(tower);
                return new Chain(chain, k, 0);
            }
            return null;
        }

        private boolean cornersOnLand(BoundingBox box) {
            return LandFilter.onLand(new LandFilter.Node(box, 0, true, true), env.water());
        }

        /**
         * Up to {@code count} shore path pieces from {@code from} along the coast; {@code level}: each must lie on the
         * row it hangs from (the mole's walkway continues the dock head's paving).
         */
        List<PoolElementStructurePiece> paths(StructureTemplate.StructureBlockInfo from, int count, boolean level) {
            List<PoolElementStructurePiece> out = new ArrayList<>();
            StructurePoolElement straight = element(env, VillageKeys.SHORE_PATHS, "shore_path");
            StructurePoolElement seaward = element(env, VillageKeys.SHORE_PATHS, "shore_path_bend_left");
            StructurePoolElement landward = element(env, VillageKeys.SHORE_PATHS, "shore_path_bend_right");
            if (straight == null || seaward == null || landward == null) return out;
            StructureTemplate.StructureBlockInfo at = from;
            // the dock head's paving row is the first bed row (its connector is on it); a path's connector lies a row above
            // its bed
            int bed = from.pos().getY();
            for (int k = 0; k < count; k++) {
                Direction travel = JigsawBlock.getFrontFacing(at.state());
                Direction sea = travel.getCounterClockWise();
                Candidate s = candidate(at, straight, bed, level, travel, sea, out);
                Candidate l = candidate(at, seaward, bed, level, travel, sea, out);
                Candidate r = candidate(at, landward, bed, level, travel, sea, out);
                LighthouseSites.Turn turn = LighthouseSites.turn(s.onLand, s.coastal, l.onLand, l.coastal, r.onLand, r.coastal);
                Candidate pick = switch (turn) {
                    case STRAIGHT -> s;
                    case SEAWARD -> l;
                    case LANDWARD -> r;
                    case NONE -> null;
                };
                if (pick == null || pick.piece == null) break;
                StructureTemplate.StructureBlockInfo next = shoreOut(pick.piece, env.templates());
                if (next == null) break;
                out.add(pick.piece);
                at = next;
                bed = pick.bed;
            }
            return out;
        }

        private record Candidate(@Nullable PoolElementStructurePiece piece, int bed, boolean onLand, boolean coastal) {
        }

        /** {@code element} hung on {@code at} as a shore path laid on its bed (see {@link #paths}). */
        private Candidate candidate(StructureTemplate.StructureBlockInfo at, StructurePoolElement element, int parentBed, boolean level,
                                    Direction travel, Direction sea, List<PoolElementStructurePiece> chain) {
            // first hung on the parent's row to find where it lies, then set on its bed
            PoolElementStructurePiece probe = attach(at, element, parentBed + 1, 1,
                    StructureTemplatePool.Projection.TERRAIN_MATCHING, env.templates());
            if (probe == null) return new Candidate(null, 0, false, false);
            BoundingBox box = probe.getBoundingBox();
            int natural = env.surface().row((box.minX() + box.maxX()) / 2, (box.minZ() + box.maxZ()) / 2);
            int bed = Math.max(parentBed - TrailLevels.MAX_STEP, Math.min(parentBed + TrailLevels.MAX_STEP, natural));
            boolean fits = Math.abs(bed - natural) <= env.maxBedOff() && (!level || bed == parentBed);
            PoolElementStructurePiece piece = bed == parentBed ? probe : attach(at, element, bed + 1, 1,
                    StructureTemplatePool.Projection.TERRAIN_MATCHING, env.templates());
            if (piece == null) return new Candidate(null, 0, false, false);
            BoundingBox b = piece.getBoundingBox();
            boolean onLand = fits && LighthouseSites.onLand(b.minX(), b.minZ(), b.maxX(), b.maxZ(), env.water()) && free(b, chain);
            boolean coastal = LighthouseSites.coastal(b.minX(), b.minZ(), b.maxX(), b.maxZ(), sea.getStepX(), sea.getStepZ(), env.water());
            return new Candidate(piece, bed, onLand, coastal);
        }

        // --- mole ---------------------------------------------------------------------------------------------

        @Nullable Chain mole(StructureTemplate.StructureBlockInfo dock, StructurePoolElement towerElement) {
            List<PoolElementStructurePiece> paths = paths(dock, LighthouseSites.MAX_PATHS, true);
            for (int k = 0; k <= paths.size(); k++) {
                List<PoolElementStructurePiece> prefix = paths.subList(0, k);
                StructureTemplate.StructureBlockInfo base = k == 0 ? dock : shoreOut(prefix.get(k - 1), env.templates());
                if (base == null) break;
                // the walkway continues the dock head's paving: on the dock head's row, a row under a path's connector
                int y = k == 0 ? base.pos().getY() : base.pos().getY() - 1;
                for (int length : MOLE_LENGTHS) {
                    StructurePoolElement element = element(env, VillageKeys.MOLES, ShoreBuildings.MOLE_PREFIX + length);
                    if (element == null) continue;
                    PoolElementStructurePiece mole = attach(base, element, y,
                            PortStructure.UNBEARDED_GROUND_LEVEL_DELTA, StructureTemplatePool.Projection.RIGID, env.templates());
                    if (mole == null) continue;
                    BoundingBox m = mole.getBoundingBox();
                    if (!free(m, prefix) || !LighthouseSites.clear(m.minX(), m.minZ(), m.maxX(), m.maxZ(), keepOut, env.water())) continue;
                    StructureTemplate.StructureBlockInfo tip = shoreOut(mole, env.templates());
                    if (tip == null) continue;
                    PoolElementStructurePiece tower = attach(tip, towerElement, tip.pos().getY(), 1,
                            StructureTemplatePool.Projection.RIGID, env.templates());
                    if (tower == null) continue;
                    BoundingBox b = tower.getBoundingBox();
                    List<PoolElementStructurePiece> withMole = new ArrayList<>(prefix);
                    withMole.add(mole);
                    if (!free(b, withMole) || !LighthouseSites.clear(b.minX(), b.minZ(), b.maxX(), b.maxZ(), keepOut, env.water())) continue;
                    // the tower stands in the sea: most of its footprint is water
                    if (LighthouseSites.waterColumns(b.minX(), b.minZ(), b.maxX(), b.maxZ(), env.water()) * 2 < b.getXSpan() * b.getZSpan()) continue;
                    withMole.add(tower);
                    return new Chain(withMole, k, length);
                }
            }
            return null;
        }

        // --- headland -----------------------------------------------------------------------------------------

        @Nullable Chain headland(PoolElementStructurePiece start, StructurePoolElement towerElement) {
            BoundingBox dock = start.getBoundingBox();
            int ox = (dock.minX() + dock.maxX()) / 2, oz = (dock.minZ() + dock.maxZ()) / 2;
            int margin = Terraform.rules().outerRing() + 1;
            LighthouseSites.Allowed allowed = (cx, cz) -> {
                if (Math.abs(cx - env.windowX()) > env.windowReach() || Math.abs(cz - env.windowZ()) > env.windowReach()) return false;
                int r = LighthouseSites.HALF + margin;
                BoundingBox pad = new BoundingBox(cx - r, dock.minY() - 64, cz - r, cx + r, dock.maxY() + 128, cz + r);
                if (!free(pad, List.of())) return false;
                for (ShipSpot.Rect rect : keepOut) {
                    if (rect.minX() <= cx + r && rect.maxX() >= cx - r && rect.minZ() <= cz + r && rect.maxZ() >= cz - r) return false;
                }
                return true;
            };
            Optional<LighthouseSites.Headland> site = LighthouseSites.headland(env.heights(), env.seaSurface(), ox, oz, env.headlandSearch(), 2,
                    env.headlandMinRise(), allowed);
            if (site.isEmpty()) return null;
            LighthouseSites.Headland h = site.get();
            // the door (the template's north) toward the dock head
            int dx = ox - h.x(), dz = oz - h.z();
            Direction door = Math.abs(dx) >= Math.abs(dz) ? (dx >= 0 ? Direction.EAST : Direction.WEST) : (dz >= 0 ? Direction.SOUTH : Direction.NORTH);
            Rotation rotation = switch (door) {
                case EAST -> Rotation.CLOCKWISE_90;
                case SOUTH -> Rotation.CLOCKWISE_180;
                case WEST -> Rotation.COUNTERCLOCKWISE_90;
                default -> Rotation.NONE;
            };
            BoundingBox at0 = towerElement.getBoundingBox(env.templates(), new BlockPos(0, h.ground(), 0), rotation);
            BlockPos position = new BlockPos(h.x() - (at0.minX() + at0.maxX()) / 2, h.ground(), h.z() - (at0.minZ() + at0.maxZ()) / 2);
            BoundingBox box = towerElement.getBoundingBox(env.templates(), position, rotation);
            PoolElementStructurePiece tower = new PoolElementStructurePiece(env.templates(), towerElement, position, 1, rotation, box,
                    LiquidSettings.APPLY_WATERLOGGING);
            if (!free(box, List.of())) return null;
            return new Chain(List.of(tower), 0, 0);
        }
    }
}
