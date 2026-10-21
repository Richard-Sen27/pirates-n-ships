package com.richardsenger.piratesnships.world.structure;

import com.richardsenger.piratesnships.Constants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.EmptyPoolElement;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntBinaryOperator;

/**
 * Road ends that go somewhere (STR20, design.md §10.1 "Streets never over water, road ends that go somewhere"; the human,
 * 2026-10-20: "it just looks unfinished if the roads just end somewhere in the nowhere"). Run by {@code PortStructure}'s
 * plan of a village or town after the levelling, the harbour front and the lighthouse, on the plan's heights and water
 * ({@link RoadEndRules}), never the world.
 *
 * <p><b>The ends.</b> Every way on of a kept street piece with nothing hanging from it, and every turning place
 * ({@link #TERMINATORS}: the jigsaw's fallback when its depth runs out) hanging from one; not the way on of a square, a
 * stair or a road piece. At each end, in jigsaw order, a <b>fade</b> ({@code village/road_fades}, the piece of
 * {@code roads.fade_blocks} rows: the cobbles running into gravel and a dirt path) and a <b>road end</b>
 * ({@code village/road_ends}, drawn in the pool's weighted order from a seed of the village and the end's column) are hung
 * on: each laid on a bed at most a row from the one before and over natural ground within a row of it, dry, overlapping no
 * kept piece, within the reference window, the road end more than {@value RoadEndRules#DOOR_DISTANCE} blocks from every
 * building's door. A turning place they replace is left out ({@link PlanReport.Reason#ROAD_END}). Where the fade does not
 * fit the road end alone is tried; where neither fits the end stays as it was (an inner turning place, a street ending at
 * a building, a square or the water's edge). Both are trail pieces on the streets' processors (the trail bed lays them on
 * the ground, with at most a one-block margin cut or filled, STR17's ground on the margin).
 */
public final class RoadEnds {

    /** The jigsaw's turning places (the village's terminators pool). */
    public static final Set<String> TERMINATORS = Set.of("street_end", "street_end_green", "street_end_loop");
    /** The pools read here (the jigsaw never draws them). */
    static final String FADES = "village/road_fades";
    static final String ENDS = "village/road_ends";
    /** The fade pieces' names: {@code road_fade_<rows>}. */
    public static final String FADE_PREFIX = "road_fade_";
    public static final String END_PREFIX = "road_end_";

    /**
     * What the planner reads: the templates and pools, the plan's water ({@code wet}: any water, the sea, a lake, a pond),
     * the natural surface row of a column ({@code natural}), the fade's length, the village's seed and the reference
     * window round the chunk's middle.
     */
    public record Env(StructureTemplateManager templates, HolderGetter<StructureTemplatePool> pools, LandFilter.Water wet,
                      IntBinaryOperator natural, int fadeBlocks, long seed, int windowX, int windowZ) {
    }

    /** What the planner leaves: {@code keep} and {@code why} grown with the new pieces, the road ends laid, the turning places replaced. */
    public record Applied(boolean[] keep, PlanReport.Reason[] why, int ends, int replaced) {
    }

    /** One end: the connector, the trail it belongs to, the turning place hanging there (-1: none). */
    record End(StructureTemplate.StructureBlockInfo jigsaw, int trail, int terminator) {
    }

    private RoadEnds() {
    }

    /** Whether {@code piece} is a fade or a road end. */
    public static boolean isRoadPiece(StructurePiece piece) {
        return isRoadPiece(ShoreBuildings.name(piece));
    }

    /** Whether a template name ({@code road_fade_8}, {@code road_end_bench}) is a fade's or a road end's. */
    public static boolean isRoadPiece(String templateName) {
        return templateName.startsWith(FADE_PREFIX) || templateName.startsWith(END_PREFIX);
    }

    /** Whether {@code piece} is a road end (not its fade). */
    public static boolean isRoadEnd(StructurePiece piece) {
        return ShoreBuildings.name(piece).startsWith(END_PREFIX);
    }

    public static boolean isFade(StructurePiece piece) {
        return ShoreBuildings.name(piece).startsWith(FADE_PREFIX);
    }

    /** Lays the road ends of the plan (see the class comment); {@code nodes} grows with the new pieces. */
    public static Applied apply(List<StructurePiece> pieces, List<LandFilter.Node> nodes, boolean[] keep, PlanReport.Reason[] why, Env env) {
        Optional<Holder.Reference<StructureTemplatePool>> fadePool = pool(env.pools(), FADES);
        Optional<Holder.Reference<StructureTemplatePool>> endPool = pool(env.pools(), ENDS);
        if (fadePool.isEmpty() || endPool.isEmpty()) return new Applied(keep, why, 0, 0);
        StructurePoolElement fade = null;
        for (StructurePoolElement e : unique(fadePool.get(), RandomSource.create(0L))) {
            if (StructureLayout.templateName(e.toString()).equals(FADE_PREFIX + env.fadeBlocks())) fade = e;
        }
        List<End> ends = ends(pieces, nodes, keep, env.templates());
        List<BlockPos> doors = doors(pieces, keep);
        int laid = 0;
        int replaced = 0;
        for (End end : ends) {
            List<BoundingBox> kept = new ArrayList<>();
            for (int j = 0; j < pieces.size(); j++) {
                if (keep[j] && j != end.trail() && j != end.terminator()) kept.add(pieces.get(j).getBoundingBox());
            }
            PoolElementStructurePiece parent = (PoolElementStructurePiece) pieces.get(end.trail());
            int row = end.jigsaw().pos().getY() - 1;
            RandomSource random = RandomSource.create(env.seed() ^ PondRule.column(end.jigsaw().pos().getX(), end.jigsaw().pos().getZ()) * 0x9E3779B97F4A7C15L);
            List<StructurePoolElement> choices = unique(endPool.get(), random);
            PoolElementStructurePiece fadePiece = null;
            PoolElementStructurePiece endPiece = null;
            if (fade != null) {
                fadePiece = place(end.jigsaw(), fade, row, parent, kept, env, null);
                if (fadePiece != null) {
                    StructureTemplate.StructureBlockInfo out = outConnector(fadePiece, env.templates());
                    List<BoundingBox> withFade = new ArrayList<>(kept);
                    if (out != null) {
                        for (StructurePoolElement e : choices) {
                            endPiece = place(out, e, out.pos().getY() - 1, fadePiece, withFade, env, doors);
                            if (endPiece != null) break;
                        }
                    }
                    if (endPiece == null) fadePiece = null;
                }
            }
            if (endPiece == null) {
                for (StructurePoolElement e : choices) {
                    endPiece = place(end.jigsaw(), e, row, parent, kept, env, doors);
                    if (endPiece != null) break;
                }
            }
            if (endPiece == null) continue;
            if (end.terminator() >= 0) {
                keep[end.terminator()] = false;
                why[end.terminator()] = PlanReport.Reason.ROAD_END;
                replaced++;
            }
            int from = end.trail();
            if (fadePiece != null) {
                pieces.add(fadePiece);
                nodes.add(new LandFilter.Node(fadePiece.getBoundingBox(), from, true, false));
                from = pieces.size() - 1;
            }
            pieces.add(endPiece);
            nodes.add(new LandFilter.Node(endPiece.getBoundingBox(), from, true, false));
            int n = pieces.size();
            int old = keep.length;
            keep = java.util.Arrays.copyOf(keep, n);
            why = java.util.Arrays.copyOf(why, n);
            for (int k = old; k < n; k++) keep[k] = true;
            laid++;
        }
        if (laid > 0) Constants.LOG.debug("STR20: {} road ends laid ({} turning places replaced) of {} ends", laid, replaced, ends.size());
        return new Applied(keep, why, laid, replaced);
    }

    /** The plan's ends (see the class comment), in jigsaw order. */
    static List<End> ends(List<StructurePiece> pieces, List<LandFilter.Node> nodes, boolean[] keep, StructureTemplateManager templates) {
        List<End> out = new ArrayList<>();
        for (int i = 1; i < pieces.size(); i++) {
            if (!keep[i] || !(pieces.get(i) instanceof PoolElementStructurePiece trail) || !StreetWater.isTrail(trail)) continue;
            String name = ShoreBuildings.name(trail);
            if (TrailStairs.isStair(trail) || name.contains("square") || isRoadPiece(trail) || TERMINATORS.contains(name)
                    || name.startsWith("shore_path")) {
                continue;
            }
            for (StructureTemplate.StructureBlockInfo jigsaw : trail.getElement().getShuffledJigsawBlocks(templates, trail.getPosition(),
                    trail.getRotation(), RandomSource.create(0L))) {
                if (!TrailStairs.leadsOnConnector(jigsaw) || JigsawBlock.getFrontFacing(jigsaw.state()).getAxis().isVertical()) continue;
                int child = childOn(pieces, nodes, keep, i, jigsaw);
                if (child < 0) {
                    out.add(new End(jigsaw, i, -1));
                } else if (TERMINATORS.contains(ShoreBuildings.name(pieces.get(child))) && !hasChildren(nodes, keep, child)) {
                    out.add(new End(jigsaw, i, child));
                }
            }
        }
        return out;
    }

    /** The kept piece hanging from {@code jigsaw} of piece {@code i} (its first junction starts there), or -1. */
    static int childOn(List<StructurePiece> pieces, List<LandFilter.Node> nodes, boolean[] keep, int i, StructureTemplate.StructureBlockInfo jigsaw) {
        for (int j = i + 1; j < pieces.size(); j++) {
            if (!keep[j] || nodes.get(j).parent() != i || !(pieces.get(j) instanceof PoolElementStructurePiece child)
                    || child.getJunctions().isEmpty()) {
                continue;
            }
            JigsawJunction up = child.getJunctions().get(0);
            if (up.getSourceX() == jigsaw.pos().getX() && up.getSourceZ() == jigsaw.pos().getZ()) return j;
        }
        return -1;
    }

    private static boolean hasChildren(List<LandFilter.Node> nodes, boolean[] keep, int i) {
        for (int j = i + 1; j < nodes.size(); j++) {
            if (keep[j] && nodes.get(j).parent() == i) return true;
        }
        return false;
    }

    /** The kept buildings' doors: each building's connector on its street (its first junction's column). */
    static List<BlockPos> doors(List<StructurePiece> pieces, boolean[] keep) {
        List<BlockPos> out = new ArrayList<>();
        for (int i = 1; i < pieces.size(); i++) {
            if (!keep[i] || !(pieces.get(i) instanceof PoolElementStructurePiece p) || p.getJunctions().isEmpty()) continue;
            if (!PortStructure.sinksIntoTerrain(p) && !HarbourPlanner.isQuayBuilding(p) && !ShoreBuildings.isShoreBuilding(p)) continue;
            JigsawJunction up = p.getJunctions().get(0);
            out.add(new BlockPos(up.getSourceX(), up.getSourceGroundY(), up.getSourceZ()));
        }
        return out;
    }

    /**
     * {@code element} hung on {@code jigsaw} with its bed on {@code from} or a row off it ({@link RoadEndRules#row}) where
     * the rules allow it, or null. {@code doors} null: no door rule (the fade).
     */
    static @Nullable PoolElementStructurePiece place(StructureTemplate.StructureBlockInfo jigsaw, StructurePoolElement element, int from,
                                                     PoolElementStructurePiece parent, List<BoundingBox> kept, Env env,
                                                     @Nullable List<BlockPos> doors) {
        PoolElementStructurePiece piece = hang(jigsaw, element, from, parent, env.templates());
        if (piece == null) return null;
        BoundingBox box = piece.getBoundingBox();
        if (!inWindow(box, env) || !RoadEndRules.clear(box, kept) || !RoadEndRules.dry(box, env.wet())) return null;
        if (doors != null && !RoadEndRules.awayFromDoors(box, doors)) return null;
        int[] xs = RoadEndRules.samples(box.minX(), box.maxX());
        int[] zs = RoadEndRules.samples(box.minZ(), box.maxZ());
        int[] naturals = new int[xs.length * zs.length];
        int k = 0;
        for (int x : xs) {
            for (int z : zs) naturals[k++] = env.natural().applyAsInt(x, z);
        }
        int row = RoadEndRules.row(from, naturals);
        if (row == RoadEndRules.NONE) return null;
        if (row != from) piece.move(0, row - from, 0);
        piece.addJunction(new JigsawJunction(jigsaw.pos().getX(), jigsaw.pos().getY(), jigsaw.pos().getZ(), row - from,
                StructureTemplatePool.Projection.TERRAIN_MATCHING));
        return piece;
    }

    /** {@code element} hung on {@code jigsaw} (a rotation whose connector attaches), its bed on {@code row}; null if none attaches. */
    static @Nullable PoolElementStructurePiece hang(StructureTemplate.StructureBlockInfo jigsaw, StructurePoolElement element, int row,
                                                    PoolElementStructurePiece parent, StructureTemplateManager templates) {
        Direction facing = JigsawBlock.getFrontFacing(jigsaw.state());
        BlockPos target = jigsaw.pos().relative(facing);
        for (Rotation rotation : Rotation.values()) {
            for (StructureTemplate.StructureBlockInfo in : element.getShuffledJigsawBlocks(templates, BlockPos.ZERO, rotation, RandomSource.create(0L))) {
                if (!JigsawBlock.canAttach(jigsaw, in)) continue;
                BlockPos position = new BlockPos(target.getX() - in.pos().getX(), row + 1 - in.pos().getY(), target.getZ() - in.pos().getZ());
                BoundingBox box = element.getBoundingBox(templates, position, rotation);
                return new PoolElementStructurePiece(templates, element, position, parent.getGroundLevelDelta(), rotation, box,
                        LiquidSettings.APPLY_WATERLOGGING);
            }
        }
        return null;
    }

    /** The fade's connector toward its road end. */
    static @Nullable StructureTemplate.StructureBlockInfo outConnector(PoolElementStructurePiece fade, StructureTemplateManager templates) {
        for (StructureTemplate.StructureBlockInfo info : fade.getElement().getShuffledJigsawBlocks(templates, fade.getPosition(),
                fade.getRotation(), RandomSource.create(0L))) {
            if (info.nbt() != null && info.nbt().getString("name").endsWith("road_end_out")) return info;
        }
        return null;
    }

    static boolean inWindow(BoundingBox box, Env env) {
        int r = HarbourPlanner.WINDOW_REACH;
        return box.minX() >= env.windowX() - r && box.maxX() <= env.windowX() + r && box.minZ() >= env.windowZ() - r
                && box.maxZ() <= env.windowZ() + r;
    }

    static Optional<Holder.Reference<StructureTemplatePool>> pool(HolderGetter<StructureTemplatePool> pools, String path) {
        return pools.get(ResourceKey.create(Registries.TEMPLATE_POOL, Constants.id(path)));
    }

    /** The pool's elements in its weighted shuffled order, each once, no empty element. */
    static List<StructurePoolElement> unique(Holder<StructureTemplatePool> pool, RandomSource random) {
        LinkedHashSet<StructurePoolElement> out = new LinkedHashSet<>(pool.value().getShuffledTemplates(random));
        out.remove(EmptyPoolElement.INSTANCE);
        return new ArrayList<>(out);
    }
}
