package com.richardsenger.piratesnships.world.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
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
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Stair streets, trails and lanes (STR13, {@link HillRules}): the planner ({@code PortStructure.level}) swaps a trail
 * piece whose ground climbs away from its parent for a stair piece of its kind ({@code street_stairs_2..4},
 * {@code path_stairs_2..4}, {@code lane_stairs_2..4}; their pools are read only here, the jigsaw never draws them) hung
 * on the same connector, rising toward its far end (ascending) or turned round so it falls toward it (descending).
 *
 * <ul>
 *     <li>A stair piece's template rises from its {@code *_in} connector (row 0) to its out connector (row
 *     {@code rise}); its bed row ({@code box.minY() - 1}, as every trail's) is its low end. {@link #signedRise} reads
 *     which end hangs from the parent.</li>
 *     <li>The old piece's child on the connector in line with the far end hangs on from the stair's far connector; when
 *     the old piece was longer (a long street), that child and everything below it move back along the axis to the
 *     stair's end, if nothing kept stands in the way. The children on its sides (buildings, decorations) go: the stair has
 *     walls there.</li>
 *     <li>{@link #floors}: the rows the bed processor leaves under each column of a trail piece (its template's solid
 *     column, the bed row in the margin), what the retaining walls ({@link RetainingWalls}) build up from.</li>
 * </ul>
 */
public final class TrailStairs {

    /** Each kind's stairs pool, by the pools' folder. */
    static final Map<String, String> POOLS = Map.of(
            "village", "village/streets_stairs",
            "pirate_island", "pirate_island/paths_stairs",
            "navy_outpost", "navy_outpost/lanes_stairs");

    private static final Pattern NAME = Pattern.compile("_stairs_(\\d)$");
    private static final Map<StructureTemplate, Map<Rotation, Map<Long, Integer>>> FLOORS = new WeakHashMap<>();

    private TrailStairs() {
    }

    /** A stair piece swapped in, and the pieces moved back with the far child. */
    public record Swap(PoolElementStructurePiece stair, List<Integer> moved) {
    }

    /** The rise of a stair piece (from its template's name, {@code *_stairs_<rise>}), 0 for any other piece. */
    public static int rise(StructurePiece piece) {
        if (!(piece instanceof PoolElementStructurePiece p)) return 0;
        return rise(StructureLayout.templateName(p.getElement().toString()));
    }

    /** The rise in a template name ({@code village/street_stairs_3}: 3), 0 when it is not a stair piece. */
    public static int rise(String templateName) {
        Matcher m = NAME.matcher(templateName);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    public static boolean isStair(StructurePiece piece) {
        return rise(piece) > 0;
    }

    /**
     * The stair's rise seen from the parent it hangs from: positive when its low end hangs from the parent's connector
     * (it climbs away), negative when its high end does (it falls away); 0 for any other piece.
     */
    public static int signedRise(StructurePiece piece, StructureTemplateManager templates) {
        int rise = rise(piece);
        if (rise == 0 || !(piece instanceof PoolElementStructurePiece stair) || stair.getJunctions().isEmpty()) return rise;
        StructureTemplate.StructureBlockInfo low = end(stair, templates, true);
        if (low == null) return rise;
        JigsawJunction up = stair.getJunctions().get(0);
        int d = Math.abs(low.pos().getX() - up.getSourceX()) + Math.abs(low.pos().getZ() - up.getSourceZ());
        return d <= 1 ? rise : -rise;
    }

    /** The stair's connector at its low end ({@code low}) or its high end, in world coordinates; null if missing. */
    static @Nullable StructureTemplate.StructureBlockInfo end(PoolElementStructurePiece stair, StructureTemplateManager templates, boolean low) {
        StructureTemplate.StructureBlockInfo best = null;
        for (StructureTemplate.StructureBlockInfo info : stair.getElement().getShuffledJigsawBlocks(templates, stair.getPosition(),
                stair.getRotation(), RandomSource.create(0L))) {
            if (best == null || (low ? info.pos().getY() < best.pos().getY() : info.pos().getY() > best.pos().getY())) best = info;
        }
        return best;
    }

    /** The stairs pool of the kind whose pool {@code jigsaw} draws from. */
    static Optional<Holder.Reference<StructureTemplatePool>> pool(StructureTemplate.StructureBlockInfo jigsaw, HolderGetter<StructureTemplatePool> pools) {
        if (jigsaw.nbt() == null) return Optional.empty();
        ResourceLocation id = ResourceLocation.tryParse(jigsaw.nbt().getString("pool"));
        if (id == null) return Optional.empty();
        String path = id.getPath();
        int slash = path.indexOf('/');
        if (slash < 0) return Optional.empty();
        String stairs = POOLS.get(path.substring(0, slash));
        if (stairs == null) return Optional.empty();
        return pools.get(ResourceKey.create(Registries.TEMPLATE_POOL, ResourceLocation.fromNamespaceAndPath(id.getNamespace(), stairs)));
    }

    /**
     * Swaps trail piece {@code i} for the stair of {@code signedRise} rows (climbing away from its parent when positive)
     * on the same connector, if the kind has one, it is free of the kept pieces and {@code accept}ed; null otherwise.
     * Updates {@code pieces}, {@code nodes} and {@code keep} (the children it cannot carry are dropped, {@code why}
     * {@link PlanReport.Reason#CHILD}).
     */
    public static @Nullable Swap swap(List<StructurePiece> pieces, List<LandFilter.Node> nodes, boolean[] keep, PlanReport.Reason[] why,
                                      int i, int signedRise, PlanRepair.Env env, Predicate<PoolElementStructurePiece> accept) {
        return swap(pieces, nodes, keep, why, i, signedRise, env, accept, Integer.MAX_VALUE);
    }

    /**
     * As {@link #swap(List, List, boolean[], PlanReport.Reason[], int, int, PlanRepair.Env, Predicate)}, but only when the
     * stair loses at most {@code maxLoss} kept pieces (the children it cannot carry with what hangs from them) and carries
     * on the old piece's way on (its child in line with the far end), if it had one.
     */
    public static @Nullable Swap swap(List<StructurePiece> pieces, List<LandFilter.Node> nodes, boolean[] keep, PlanReport.Reason[] why,
                                      int i, int signedRise, PlanRepair.Env env, Predicate<PoolElementStructurePiece> accept, int maxLoss) {
        if (signedRise == 0 || !(pieces.get(i) instanceof PoolElementStructurePiece old) || old.getJunctions().isEmpty()) return null;
        StructureTemplateManager templates = env.templates();
        StructureTemplate.StructureBlockInfo jigsaw = PlanRepair.connector(pieces, nodes, i, templates);
        if (jigsaw == null) return null;
        Optional<Holder.Reference<StructureTemplatePool>> pool = pool(jigsaw, env.pools());
        if (pool.isEmpty()) return null;
        StructurePoolElement element = null;
        for (StructurePoolElement e : PlanRepair.bySize(pool.get(), templates)) {
            if (rise(StructureLayout.templateName(e.toString())) == Math.abs(signedRise)) element = e;
        }
        if (element == null) return null;
        PoolElementStructurePiece stair = attach(jigsaw, element, signedRise > 0, old, templates);
        if (stair == null || !PlanRepair.free(stair.getBoundingBox(), pieces, nodes, keep, i) || !accept.test(stair)) return null;
        StructureTemplate.StructureBlockInfo far = end(stair, templates, signedRise < 0);
        if (far == null) return null;
        Direction ahead = JigsawBlock.getFrontFacing(far.state());
        // the children's fates, before anything changes: the one in line with the far end hangs on (moved back if the old
        // piece was longer, when nothing kept stands in the way), the rest go with what hangs from them
        List<int[]> stay = new ArrayList<>();
        List<Integer> go = new ArrayList<>();
        int lost = 0;
        for (int j = i + 1; j < pieces.size(); j++) {
            if (!keep[j] || nodes.get(j).parent() != i) continue;
            int[] fate = null;
            boolean inLine = false;
            if (pieces.get(j) instanceof PoolElementStructurePiece child && !child.getJunctions().isEmpty()) {
                JigsawJunction up = child.getJunctions().get(0);
                StructureTemplate.StructureBlockInfo theirs = WallRuns.jigsawAt(old, templates, up.getSourceX(), up.getSourceZ());
                if (theirs != null && JigsawBlock.getFrontFacing(theirs.state()) == ahead) {
                    int dx = far.pos().getX() - theirs.pos().getX();
                    int dz = far.pos().getZ() - theirs.pos().getZ();
                    inLine = ahead.getAxis() == Direction.Axis.X ? dz == 0 : dx == 0;
                    if (inLine && (dx == 0 && dz == 0 || shiftable(pieces, nodes, keep, i, j, dx, dz, stair.getBoundingBox()))) {
                        fate = new int[] {j, dx, dz};
                    }
                }
            }
            if (fate != null) {
                stay.add(fate);
                continue;
            }
            // the way on cannot be carried: no stair here
            if (inLine) return null;
            go.add(j);
            lost += subtree(nodes, keep, j).size();
        }
        if (lost > maxLoss) return null;
        stair.addJunction(old.getJunctions().get(0));
        List<Integer> moved = new ArrayList<>();
        for (int[] fate : stay) {
            int j = fate[0];
            int dx = fate[1];
            int dz = fate[2];
            PoolElementStructurePiece child = (PoolElementStructurePiece) pieces.get(j);
            JigsawJunction down = junctionTo(old, child, child.getJunctions().get(0));
            if (dx != 0 || dz != 0) moved.addAll(shift(pieces, nodes, keep, j, dx, dz));
            if (down != null) {
                stair.addJunction(new JigsawJunction(down.getSourceX() + dx, down.getSourceGroundY(), down.getSourceZ() + dz,
                        down.getDeltaY(), down.getDestProjection()));
            }
        }
        for (int j : go) {
            keep[j] = false;
            why[j] = PlanReport.Reason.CHILD;
        }
        pieces.set(i, stair);
        LandFilter.Node node = nodes.get(i);
        nodes.set(i, new LandFilter.Node(stair.getBoundingBox(), node.parent(), node.land(), false));
        for (int j = i + 1; j < pieces.size(); j++) {
            int p = nodes.get(j).parent();
            if (keep[j] && p > i && p < j && !keep[p]) {
                keep[j] = false;
                why[j] = PlanReport.Reason.CHILD;
            }
        }
        return new Swap(stair, moved);
    }

    /**
     * Whether a trail piece's connector leads on to another trail: an out connector that is not a building's, a hut's,
     * a decoration's, nor the pier's, jetty's or quay's.
     */
    public static boolean leadsOnConnector(StructureTemplate.StructureBlockInfo jigsaw) {
        if (jigsaw.nbt() == null) return false;
        String name = jigsaw.nbt().getString("name");
        if (!name.endsWith("_out")) return false;
        for (String other : new String[] {"building", "hut", "deco", "pier", "jetty", "quay", "wall", "gate", "flank", "end_"}) {
            if (name.contains(other)) return false;
        }
        return true;
    }

    /**
     * A stair of {@code signedRise} rows hung on {@code trail}'s open connector {@code end} (climbing away from it when
     * positive), its first junction from that connector; null when the kind has none, it overlaps a kept piece or is not
     * {@code accept}ed. The caller adds it to the pieces.
     */
    public static @Nullable PoolElementStructurePiece extend(List<StructurePiece> pieces, List<LandFilter.Node> nodes, boolean[] keep,
                                                             PoolElementStructurePiece trail, StructureTemplate.StructureBlockInfo end,
                                                             int signedRise, PlanRepair.Env env, Predicate<PoolElementStructurePiece> accept) {
        if (signedRise == 0) return null;
        StructureTemplateManager templates = env.templates();
        Optional<Holder.Reference<StructureTemplatePool>> pool = pool(end, env.pools());
        if (pool.isEmpty()) return null;
        StructurePoolElement element = null;
        for (StructurePoolElement e : PlanRepair.bySize(pool.get(), templates)) {
            if (rise(StructureLayout.templateName(e.toString())) == Math.abs(signedRise)) element = e;
        }
        if (element == null) return null;
        PoolElementStructurePiece stair = attach(end, element, signedRise > 0, trail, templates);
        if (stair == null) return null;
        BoundingBox box = stair.getBoundingBox();
        for (int j = 0; j < pieces.size(); j++) {
            if (keep[j] && pieces.get(j) != trail && pieces.get(j).getBoundingBox().intersects(box)) return null;
        }
        if (!accept.test(stair)) return null;
        stair.addJunction(new JigsawJunction(end.pos().getX(), end.pos().getY(), end.pos().getZ(), 0,
                StructureTemplatePool.Projection.TERRAIN_MATCHING));
        return stair;
    }

    /** The old piece's junction toward {@code child} (it starts at the child's connector cell, in front of {@code up}). */
    private static @Nullable JigsawJunction junctionTo(PoolElementStructurePiece old, StructurePiece child, JigsawJunction up) {
        BoundingBox box = child.getBoundingBox();
        for (JigsawJunction junction : old.getJunctions()) {
            if (Math.abs(junction.getSourceX() - up.getSourceX()) + Math.abs(junction.getSourceZ() - up.getSourceZ()) == 1
                    && box.isInside(new BlockPos(junction.getSourceX(), box.minY(), junction.getSourceZ()))) {
                return junction;
            }
        }
        return null;
    }

    /**
     * {@code element} hung on {@code jigsaw} by its low end ({@code viaLow}) or its high end, facing back at it, its
     * connector on the row the old piece's connector stands on; null when no rotation fits.
     */
    static @Nullable PoolElementStructurePiece attach(StructureTemplate.StructureBlockInfo jigsaw, StructurePoolElement element, boolean viaLow,
                                                      PoolElementStructurePiece old, StructureTemplateManager templates) {
        Direction facing = JigsawBlock.getFrontFacing(jigsaw.state());
        BlockPos target = jigsaw.pos().relative(facing);
        StructureTemplate.StructureBlockInfo oldIn = WallRuns.jigsawAt(old, templates, target.getX(), target.getZ());
        int row = oldIn != null ? oldIn.pos().getY() : target.getY();
        for (Rotation rotation : Rotation.values()) {
            List<StructureTemplate.StructureBlockInfo> ends = element.getShuffledJigsawBlocks(templates, BlockPos.ZERO, rotation,
                    RandomSource.create(0L));
            if (ends.size() < 2) continue;
            int lowY = Integer.MAX_VALUE;
            for (StructureTemplate.StructureBlockInfo e : ends) lowY = Math.min(lowY, e.pos().getY());
            for (StructureTemplate.StructureBlockInfo in : ends) {
                if ((in.pos().getY() == lowY) != viaLow || JigsawBlock.getFrontFacing(in.state()) != facing.getOpposite()) continue;
                BlockPos position = new BlockPos(target.getX() - in.pos().getX(), row - in.pos().getY(), target.getZ() - in.pos().getZ());
                BoundingBox box = element.getBoundingBox(templates, position, rotation);
                return new PoolElementStructurePiece(templates, element, position, old.getGroundLevelDelta(), rotation, box,
                        LiquidSettings.APPLY_WATERLOGGING);
            }
        }
        return null;
    }

    /** Piece {@code j} and its kept descendants, in order. */
    private static List<Integer> subtree(List<LandFilter.Node> nodes, boolean[] keep, int j) {
        List<Integer> out = new ArrayList<>();
        boolean[] below = new boolean[keep.length];
        below[j] = true;
        out.add(j);
        for (int k = j + 1; k < keep.length; k++) {
            int p = nodes.get(k).parent();
            if (p >= 0 && p < k && below[p]) {
                below[k] = true;
                if (keep[k]) out.add(k);
            }
        }
        return out;
    }

    /** Whether piece {@code j}'s subtree moved by ({@code dx}, {@code dz}) overlaps no other kept piece nor the stair. */
    private static boolean shiftable(List<StructurePiece> pieces, List<LandFilter.Node> nodes, boolean[] keep, int self, int j, int dx, int dz,
                                     BoundingBox stair) {
        List<Integer> tree = subtree(nodes, keep, j);
        java.util.Set<Integer> inTree = new java.util.HashSet<>(tree);
        for (int d : tree) {
            BoundingBox moved = pieces.get(d).getBoundingBox().moved(dx, 0, dz);
            if (moved.intersects(stair)) return false;
            for (int k = 0; k < pieces.size(); k++) {
                if (k == self || !keep[k] || inTree.contains(k)) continue;
                // the old piece's other children go with it
                if (nodes.get(k).parent() == self) continue;
                if (pieces.get(k).getBoundingBox().intersects(moved)) return false;
            }
        }
        return true;
    }

    /** Moves piece {@code j}'s subtree and every junction of it (their parents' connectors move along). */
    private static List<Integer> shift(List<StructurePiece> pieces, List<LandFilter.Node> nodes, boolean[] keep, int j, int dx, int dz) {
        List<Integer> tree = subtree(nodes, keep, j);
        for (int d : tree) {
            StructurePiece piece = pieces.get(d);
            piece.move(dx, 0, dz);
            if (piece instanceof PoolElementStructurePiece p) PlanRepair.shiftJunctions(p, 0, dx, dz);
            LandFilter.Node node = nodes.get(d);
            nodes.set(d, new LandFilter.Node(piece.getBoundingBox(), node.parent(), node.land(), node.building()));
        }
        return tree;
    }

    // --- the floors the retaining walls build on ----------------------------------------------------------------

    /**
     * Column ({@link #column}) to floor row of a trail piece as placed: where its template has a block on row 0, the
     * row of the top of its solid column from row 0 up (a stair's step, a paving block, a wall's top), on the bed row
     * {@code box.minY() - 1}; within one block of those, inside the box, the bed row itself (the processor's filled and
     * cut margin).
     */
    public static Map<Long, Integer> floors(PoolElementStructurePiece piece, StructureTemplateManager templates) {
        Map<Long, Integer> out = new HashMap<>();
        StructureTemplate template = DoorClearing.template(piece, templates).orElse(null);
        if (template == null) return out;
        Map<Long, Integer> local;
        synchronized (FLOORS) {
            local = FLOORS.computeIfAbsent(template, t -> new java.util.EnumMap<>(Rotation.class))
                    .computeIfAbsent(piece.getRotation(), r -> localFloors(template, r));
        }
        BlockPos at = piece.getPosition();
        int bed = piece.getBoundingBox().minY() - 1;
        BoundingBox box = piece.getBoundingBox();
        for (Map.Entry<Long, Integer> e : local.entrySet()) {
            int x = (int) (e.getKey() >> 32) + at.getX();
            int z = (int) (long) e.getKey() + at.getZ();
            if (x < box.minX() || x > box.maxX() || z < box.minZ() || z > box.maxZ()) continue;
            out.put(column(x, z), bed + e.getValue());
        }
        return out;
    }

    /** {@link #floors} relative to the piece's position, the floor relative to its bed row. */
    private static Map<Long, Integer> localFloors(StructureTemplate template, Rotation rotation) {
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation);
        CompoundTag saved = template.save(new CompoundTag());
        ListTag palette = saved.getList("palette", Tag.TAG_COMPOUND);
        ListTag blocks = saved.getList("blocks", Tag.TAG_COMPOUND);
        Map<Long, java.util.BitSet> rows = new HashMap<>();
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompound(i);
            String name = palette.getCompound(block.getInt("state")).getString("Name");
            if (name.equals("minecraft:air") || name.equals("minecraft:cave_air") || name.equals("minecraft:structure_void")) continue;
            ListTag pos = block.getList("pos", Tag.TAG_INT);
            BlockPos rel = StructureTemplate.calculateRelativePosition(settings, new BlockPos(pos.getInt(0), 0, pos.getInt(2)));
            rows.computeIfAbsent(column(rel.getX(), rel.getZ()), k -> new java.util.BitSet()).set(pos.getInt(1));
        }
        Map<Long, Integer> out = new HashMap<>();
        for (Map.Entry<Long, java.util.BitSet> e : rows.entrySet()) {
            if (!e.getValue().get(0)) continue;
            int x = (int) (e.getKey() >> 32);
            int z = (int) (long) e.getKey();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    out.putIfAbsent(column(x + dx, z + dz), 0);
                }
            }
        }
        for (Map.Entry<Long, java.util.BitSet> e : rows.entrySet()) {
            if (!e.getValue().get(0)) continue;
            out.put(e.getKey(), e.getValue().nextClearBit(0) - 1);
        }
        return out;
    }

    static long column(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }
}
