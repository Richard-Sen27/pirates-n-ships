package com.richardsenger.piratesnships.world.structure;

import com.richardsenger.piratesnships.world.WorldConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import org.jetbrains.annotations.Nullable;

/**
 * Pads under a port's buildings (STR10, design.md §10.1 "Port sites by pattern and terraforming"; the rules in
 * {@link TerraformRules}). Run by {@code PortStructure.afterPlace} per chunk, after the beard and the chunk's pieces and
 * before the berths' basins are carved, so the basin never digs under a reclaimed house and the door clearing sees the
 * final ground.
 *
 * <p><b>Which pieces.</b> The start piece and every rigid piece hanging from a trail (a building, a hut, a decoration,
 * {@code PortStructure.sinksIntoTerrain}) and, since STR12a, the shore buildings ({@link ShoreBuildings}); never the pier, jetty, quay or their extensions (their piles reach the floor,
 * PIER1), nor the walls and towers of the outpost's rigid chain. The trails' own pads are {@link TrailBedProcessor}'s
 * (their bed is cut and filled as they are placed).
 *
 * <p><b>Per column</b> (only inside the chunk being placed): the ring 0 (footprint) is filled from under its foundation
 * down to the ground and cut clear of natural ground above it where the template has no block; the apron and the steps
 * round it are filled and cut to the stepped profile. A ring column inside another piece's footprint, or whose top is
 * not natural ground (another structure's block), is left; a footprint cell under the foundation inside another piece's
 * box is filled only where that piece's template has no block (STR10b, {@link TerraformRules#fillsForeign}).
 * Water is filled only under a building (never under the start, whose quay edge stands at the sea) and only where it is
 * at most {@code max_fill_depth} deep: the reclaimed ground the plan counted as land. The fill is natural ground: the column's own top block (grass on soil, sand on sand) on top, its
 * filler (dirt, sandstone) three rows below it, stone (sandstone under sand) deeper.
 */
public final class Terraform {

    /** Rows of filler under a filled top before stone. */
    public static final int FILLER_ROWS = 3;

    private Terraform() {
    }

    /**
     * The configured rules ({@code world.structures.terraform.*}); STR17: the steps capped so the apron and its steps are
     * at most {@code world.ports.apron_width} blocks wide ({@link #apronSteps}).
     */
    public static TerraformRules.Rules rules() {
        return new TerraformRules.Rules(apronSteps(WorldConfig.TERRAFORM_APRON.get(), WorldConfig.PORTS_APRON_WIDTH.get()),
                WorldConfig.TERRAFORM_MAX_FILL.get(), WorldConfig.TERRAFORM_MAX_CUT.get(), WorldConfig.TERRAFORM_MAX_FILL_DEPTH.get());
    }

    /**
     * STR17: the rules of one pad: {@link #rules()}, except a headland lighthouse ({@link HeadlandPath#isHeadlandTower}),
     * whose terraced stone pad keeps every configured step (its footpath leaves the door down the steps; capped, the bluff
     * stood two blocks before the door).
     */
    public static TerraformRules.Rules rules(StructurePiece piece) {
        TerraformRules.Rules capped = rules();
        if (!HeadlandPath.isHeadlandTower(piece)) return capped;
        return new TerraformRules.Rules(WorldConfig.TERRAFORM_APRON.get(), capped.maxFill(), capped.maxCut(), capped.maxFillDepth());
    }

    /**
     * STR17: the step rings round a pad's one-block apron for {@code apron} configured steps and an {@code apronWidth}
     * (the apron and its steps together, at least the apron itself): {@code min(apron, apronWidth - 1)}.
     */
    public static int apronSteps(int apron, int apronWidth) {
        return Math.max(0, Math.min(apron, apronWidth - 1));
    }

    /**
     * STR13: the rows above its foundation a pad's ring column may stand before it is cut level as a terrace
     * ({@code world.structures.hills.terrace_cut}); -1 with {@code terraces} off.
     */
    public static int terraceCut() {
        return WorldConfig.HILLS_TERRACES.get() ? WorldConfig.HILLS_TERRACE_CUT.get() : -1;
    }

    /** Whether piece {@code i} of a port gets a pad (see the class comment). */
    public static boolean padded(List<StructurePiece> pieces, int i) {
        StructurePiece piece = pieces.get(i);
        if (!(piece instanceof PoolElementStructurePiece p) || PileFootings.applies(piece) || PierExtensions.isExtension(piece)) return false;
        if (p.getElement().getProjection() != net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool.Projection.RIGID) {
            return false;
        }
        // STR12a: the lighthouse on the dock head's shore connector stands on its own pad like a building on a street
        // STR12c: but not the tower on a mole's tip, which stands over the water on the mole's footings, nor the mole
        if (ShoreBuildings.isShoreBuilding(piece)) return !ShoreBuildings.onMole(piece, pieces);
        if (ShoreBuildings.isMole(piece)) return false;
        // STR15: a building on the harbour front's quay stands on its own pad like a building on a street
        if (HarbourPlanner.isQuayBuilding(piece)) return true;
        return i == 0 || PortStructure.sinksIntoTerrain(piece);
    }

    /** Shapes the pads of {@code pieces} inside {@code chunkBox}; returns the blocks changed. */
    public static int apply(WorldGenLevel level, BoundingBox chunkBox, List<StructurePiece> pieces, StructureTemplateManager templates,
                            TerraformRules.Rules rules) {
        int changed = 0;
        // STR17: the ground of the land round the port (the biome and the nearest untouched column), one reader per chunk
        PadGround ground = PadGround.enabled()
                ? new PadGround(level, chunkBox, pieces, Math.max(rules.outerRing(), 1 + WorldConfig.TERRAFORM_APRON.get())) : null;
        for (int i = 0; i < pieces.size(); i++) {
            if (!padded(pieces, i)) continue;
            // STR17: a headland tower keeps its full terrace (rules(piece)); every other pad the rules given
            TerraformRules.Rules own = HeadlandPath.isHeadlandTower(pieces.get(i)) ? rules(pieces.get(i)) : rules;
            // STR12a: a shore building stands beside the harbour like the start: it reclaims no water (the berths' room)
            changed += pad(level, chunkBox, (PoolElementStructurePiece) pieces.get(i), pieces, templates, own,
                    i > 0 && !ShoreBuildings.isShoreBuilding(pieces.get(i)), ground);
        }
        return changed;
    }

    /**
     * The pad of one piece inside {@code chunkBox} ({@code pieces}: all of the port's, whose footprints the rings keep
     * out of; {@code reclaim}: whether water under it may be filled); the blocks changed. A footprint cell under the
     * foundation inside another piece's box is filled where that piece's template has no block
     * ({@link TerraformRules#fillsForeign}, STR10b).
     */
    public static int pad(WorldGenLevel level, BoundingBox chunkBox, PoolElementStructurePiece piece, List<StructurePiece> pieces,
                          StructureTemplateManager templates, TerraformRules.Rules rules, boolean reclaim) {
        return pad(level, chunkBox, piece, pieces, templates, rules, reclaim,
                PadGround.enabled() ? new PadGround(level, chunkBox, pieces, rules.outerRing()) : null);
    }

    /** As {@link #pad(WorldGenLevel, BoundingBox, PoolElementStructurePiece, List, StructureTemplateManager, TerraformRules.Rules, boolean)}
     *  with the chunk's ground reader ({@code null}: {@code biome_ground} off). */
    static int pad(WorldGenLevel level, BoundingBox chunkBox, PoolElementStructurePiece piece, List<StructurePiece> pieces,
                   StructureTemplateManager templates, TerraformRules.Rules rules, boolean reclaim, @Nullable PadGround ground) {
        int reach = rules.outerRing();
        BoundingBox box = piece.getBoundingBox();
        if (!box.inflatedBy(reach).intersects(chunkBox)) return 0;
        List<BoundingBox> others = new ArrayList<>();
        for (StructurePiece other : pieces) {
            BoundingBox o = other.getBoundingBox();
            if (other != piece && o.minX() <= box.maxX() + reach && o.maxX() >= box.minX() - reach && o.minZ() <= box.maxZ() + reach
                    && o.maxZ() >= box.minZ() - reach) {
                others.add(o);
            }
        }
        Predicate<BlockPos> own = DoorClearing.templateCells(piece, templates);
        java.util.Map<StructurePiece, Predicate<BlockPos>> shapes = new java.util.IdentityHashMap<>();
        Predicate<BlockPos> foreignBlock = pos -> {
            StructurePiece owner = DoorClearing.owner(pos, piece, pieces);
            if (!(owner instanceof PoolElementStructurePiece o)) return owner != null;
            return shapes.computeIfAbsent(owner, k -> DoorClearing.templateCells(o, templates)).test(pos);
        };
        int changed = 0;
        int x0 = Math.max(box.minX() - reach, chunkBox.minX()), x1 = Math.min(box.maxX() + reach, chunkBox.maxX());
        int z0 = Math.max(box.minZ() - reach, chunkBox.minZ()), z1 = Math.min(box.maxZ() + reach, chunkBox.maxZ());
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int ring = TerraformRules.ring(x, z, box.minX(), box.minZ(), box.maxX(), box.maxZ());
                if (ring > 0 && insideAny(others, x, z)) continue;
                changed += column(level, x, z, ring, piece, pieces, own, foreignBlock, reclaim, rules, ground);
            }
        }
        return changed;
    }

    private static boolean insideAny(List<BoundingBox> boxes, int x, int z) {
        for (BoundingBox b : boxes) {
            if (x >= b.minX() && x <= b.maxX() && z >= b.minZ() && z <= b.maxZ()) return true;
        }
        return false;
    }

    /** One column of a pad; the blocks changed. */
    static int column(WorldGenLevel level, int x, int z, int ring, PoolElementStructurePiece piece, List<StructurePiece> pieces,
                      Predicate<BlockPos> own, Predicate<BlockPos> foreignBlock, boolean reclaim, TerraformRules.Rules rules,
                      @Nullable PadGround ground) {
        BoundingBox box = piece.getBoundingBox();
        // a cell of another piece (a trail's bed lies a row under its box) is never cut nor filled
        Predicate<BlockPos> foreign = pos -> DoorClearing.owner(pos, piece, pieces) != null;
        int foundation = box.minY();
        int changed = 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int bottom = Math.max(level.getMinBuildHeight(), foundation - rules.maxFill() - rules.maxFillDepth() - 4);
        // the column's top: the first solid block (not air, not a fluid, not a plant) from the piece's top row down; in
        // the footprint from under the foundation
        if (ring == 0) {
            for (int y = foundation + 1; y <= box.maxY(); y++) {
                at.set(x, y, z);
                if (own.test(at) || foreign.test(at)) continue;
                changed += cut(level, at);
            }
        }
        int start = ring == 0 ? foundation - 1 : box.maxY();
        int top = Integer.MIN_VALUE;
        int water = 0;
        for (int y = start; y >= bottom; y--) {
            BlockState s = level.getBlockState(at.set(x, y, z));
            if (NaturalGround.isFluid(s)) {
                water++;
                continue;
            }
            if (s.isAir() || s.canBeReplaced()) {
                water = 0;
                continue;
            }
            top = y;
            break;
        }
        if (top == Integer.MIN_VALUE) return changed;
        BlockState topState = level.getBlockState(at.set(x, top, z));
        boolean natural = NaturalGround.is(topState);
        if (ring > 0 && !natural) return 0;
        // cut
        if (ring > 0) {
            int[] rows = TerraformRules.cutRows(ring, foundation, top, box.maxY(), rules, terraceCut());
            for (int y = rows[0]; y <= rows[1]; y++) {
                if (!foreign.test(at.set(x, y, z))) changed += cut(level, at);
            }
            if (rows[0] <= rows[1] && ground != null) {
                // STR17: the cut's new top takes the land's ground (a cut meadow stays green, a snowy one white)
                int newTop = rows[0] - 1;
                BlockState now = level.getBlockState(at.set(x, newTop, z));
                if (NaturalGround.is(now) && !now.canBeReplaced() && !foreign.test(at)) {
                    PadGround.Dress dress = ground.dress(x, z, newTop, false);
                    // bare rock stays rock unless the land beside it is rock too
                    if ((!now.is(BlockTags.BASE_STONE_OVERWORLD) || dress.top().is(BlockTags.BASE_STONE_OVERWORLD)) && !now.equals(dress.top())) {
                        level.setBlock(at, dress.top(), Block.UPDATE_CLIENTS);
                    }
                    snow(level, at.set(x, newTop + 1, z), dress, foreign);
                }
            } else if (rows[0] <= rows[1] && topState.is(Blocks.GRASS_BLOCK)) {
                BlockState now = level.getBlockState(at.set(x, rows[0] - 1, z));
                if (now.is(Blocks.DIRT)) level.setBlock(at, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        // fill
        if (water > 0 && !(reclaim && TerraformRules.reclaimable(water, rules))) return changed;
        int[] rows = TerraformRules.fillRows(ring, foundation, top, rules);
        if (rows[0] > rows[1]) return changed;
        int fillTop = TerraformRules.fillTarget(ring, foundation);
        BlockState surface;
        BlockState filler;
        BlockState deep;
        PadGround.Dress dress = null;
        if (ground != null) {
            // STR17: the land's ground whatever the column had (sand over filled water only where the land is sand)
            dress = ground.dress(x, z, fillTop, water > 0);
            surface = dress.top();
            filler = dress.filler();
            deep = dress.deep();
        } else {
            surface = natural ? TrailBedProcessor.surface(topState) : Blocks.DIRT.defaultBlockState();
            if (water > 0 && !surface.is(BlockTags.SAND) && !surface.is(Blocks.GRAVEL)) surface = Blocks.SAND.defaultBlockState();
            filler = TrailBedProcessor.under(surface);
            deep = surface.is(BlockTags.SAND) ? Blocks.SANDSTONE.defaultBlockState() : Blocks.STONE.defaultBlockState();
        }
        for (int y = rows[1]; y >= rows[0]; y--) {
            BlockState here = level.getBlockState(at.set(x, y, z));
            boolean open = here.isAir() || NaturalGround.isFluid(here) || here.canBeReplaced();
            // STR10b: a cell of another piece's box is filled under the foundation where that piece has no block
            if (!open || foreign.test(at) && !TerraformRules.fillsForeign(y, foundation, foreignBlock.test(at), true)) continue;
            BlockState put = y == fillTop ? surface : fillTop - y <= FILLER_ROWS ? filler : deep;
            level.setBlock(at, put, Block.UPDATE_CLIENTS);
            changed++;
        }
        // grass buried under the fill becomes dirt
        if (topState.is(Blocks.GRASS_BLOCK) && rows[0] == top + 1) {
            level.setBlock(at.set(x, top, z), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        // STR17: the snow of a snowy shore on the apron and its steps (never under a building)
        if (dress != null && ring > 0 && level.getBlockState(at.set(x, fillTop, z)).equals(dress.top())) {
            snow(level, at.set(x, fillTop + 1, z), dress, foreign);
        }
        return changed;
    }

    /**
     * STR17: a snow layer at {@code at} when the dressing has one, the cell is air outside every other piece (streets and
     * the buildings' doorways stay clear) and snow can lie there.
     */
    private static void snow(WorldGenLevel level, BlockPos.MutableBlockPos at, PadGround.Dress dress, Predicate<BlockPos> foreign) {
        if (!dress.snow() || foreign.test(at) || !level.getBlockState(at).isAir()) return;
        BlockState layer = Blocks.SNOW.defaultBlockState();
        if (!layer.canSurvive(level, at)) return;
        level.setBlock(at, layer, Block.UPDATE_CLIENTS);
        BlockPos below = at.below();
        BlockState under = level.getBlockState(below);
        if (under.hasProperty(net.minecraft.world.level.block.SnowyDirtBlock.SNOWY)) {
            level.setBlock(below, under.setValue(net.minecraft.world.level.block.SnowyDirtBlock.SNOWY, true), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * STR13: steps from a building's door down into its street ({@link HillRules#doorSteps}): a building on a trail whose
     * foundation stands two to four rows above the trail's row at the joint gets one to three stairs of the set's stone
     * in the trail's cells from the joint inward, each a row lower, solid under them down to the trail's row and two free
     * rows over them. Run by {@code PortStructure.afterPlace} after the door clearing and the slabs. Returns the steps laid.
     */
    public static int doorSteps(WorldGenLevel level, BoundingBox chunk, List<StructurePiece> pieces, StructureTemplateManager templates,
                                com.richardsenger.piratesnships.trade.market.PortKind kind) {
        int laid = 0;
        List<LandFilter.Node> nodes = null;
        for (int i = 1; i < pieces.size(); i++) {
            if (!padded(pieces, i) || !pieces.get(i).getBoundingBox().inflatedBy(HillRules.MAX_DOOR_STEPS + 1).intersects(chunk)) continue;
            if (nodes == null) nodes = PortStructure.landNodes(pieces);
            int p = nodes.get(i).parent();
            if (p < 1 || !TrailSlabs.isTrail(pieces.get(p)) || !(pieces.get(p) instanceof PoolElementStructurePiece street)) continue;
            PoolElementStructurePiece building = (PoolElementStructurePiece) pieces.get(i);
            var up = building.getJunctions().get(0);
            net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo joint =
                    WallRuns.jigsawAt(street, templates, up.getSourceX(), up.getSourceZ());
            if (joint == null) continue;
            int foundation = building.getBoundingBox().minY();
            int steps = HillRules.doorSteps(foundation, joint.pos().getY() - 1);
            if (steps == 0) continue;
            net.minecraft.core.Direction toDoor = net.minecraft.world.level.block.JigsawBlock.getFrontFacing(joint.state());
            if (toDoor.getAxis().isVertical()) continue;
            int streetRow = joint.pos().getY() - 1;
            BlockState stair = stairFor(kind).setValue(net.minecraft.world.level.block.StairBlock.FACING, toDoor);
            BlockState fill = kind == com.richardsenger.piratesnships.trade.market.PortKind.PIRATE_ISLAND
                    ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (int k = 1; k <= steps; k++) {
                BlockPos cell = joint.pos().relative(toDoor.getOpposite(), k - 1);
                if (!street.getBoundingBox().isInside(cell.atY(street.getBoundingBox().minY()))) break;
                if (cell.getX() < chunk.minX() || cell.getX() > chunk.maxX() || cell.getZ() < chunk.minZ() || cell.getZ() > chunk.maxZ()) continue;
                int row = foundation - k;
                for (int y = streetRow + 1; y < row; y++) level.setBlock(at.set(cell.getX(), y, cell.getZ()), fill, Block.UPDATE_CLIENTS);
                level.setBlock(at.set(cell.getX(), row, cell.getZ()), stair, Block.UPDATE_CLIENTS);
                for (int y = row + 1; y <= row + 2; y++) {
                    if (!level.getBlockState(at.set(cell.getX(), y, cell.getZ())).isAir()) {
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
                laid++;
            }
        }
        return laid;
    }

    /** The set's stone stairs (cobblestone on the island, stone bricks elsewhere), bottom half. */
    private static BlockState stairFor(com.richardsenger.piratesnships.trade.market.PortKind kind) {
        return kind == com.richardsenger.piratesnships.trade.market.PortKind.PIRATE_ISLAND
                ? Blocks.COBBLESTONE_STAIRS.defaultBlockState() : Blocks.STONE_BRICK_STAIRS.defaultBlockState();
    }

    /** Clears one natural block (and the upper half of a tall plant on it); 1 if it went. */
    private static int cut(WorldGenLevel level, BlockPos.MutableBlockPos at) {
        BlockState s = level.getBlockState(at);
        if (!NaturalGround.is(s)) return 0;
        level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        BlockPos above = at.above();
        BlockState up = level.getBlockState(above);
        if (up.getBlock() instanceof DoublePlantBlock && up.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER) {
            level.setBlock(above, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        return 1;
    }
}
