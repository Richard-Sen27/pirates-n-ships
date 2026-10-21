package com.richardsenger.piratesnships.world.structure;

import com.richardsenger.piratesnships.ship.assembly.ShipBlockRule;
import com.richardsenger.piratesnships.world.WorldConfig;
import com.richardsenger.piratesnships.world.port.Berth;
import com.richardsenger.piratesnships.world.port.ShipSpot;
import com.richardsenger.piratesnships.world.port.ShipSpots;
import com.richardsenger.piratesnships.world.village.BerthMarkers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Deep berths at new ports (STR7, design.md §10.1): after a port structure is placed in a chunk
 * ({@code PortStructure.afterPlace}) the sea floor round each berth is deepened so the largest shipped ship
 * ({@link ShipSpots#LARGEST_SHIPPED}, draught {@link ShipSpots#LARGEST_DRAUGHT}) lies there with
 * {@code world.ports.berth_depth} blocks of water under her keel.
 *
 * <p><b>The basin</b> of a berth ({@link #basin}) is every mooring {@code ShipSpot} tries there (alongside, on the side
 * away from the pier, centred and slid seaward up to 16 blocks) grown by {@code world.ports.ship_clearance}, so it
 * also reaches under the pier's deck. <b>The carve</b> ({@link #carveColumn}) only touches columns whose sea surface
 * row is not ground (the beach, a sand bar at the surface and every building stay): from the surface down to the
 * draught plus the berth depth, ground and plants (sand, gravel, stone, kelp, seagrass) become water; structure blocks
 * stay, and a pile or a mole standing on the old floor is carried down to the new one with its own block.
 *
 * <p><b>The bowl</b> (STR16, {@link BasinProfile}): only the basins and the fronts are dug to the full depth; round them
 * the floor rises back to the natural one by {@code world.ports.basin_step} rows a block over {@code basin_slope}
 * blocks, and toward the shore (ground at the surface, a pad piece's footprint) at the same rate, so no wall stands
 * round the pit. The new floor gets the nearest sea floor's sand, gravel or clay and the seagrass and kelp of the floor
 * round it ({@link #finish}, {@code basin_floor_finish}); the piles are carried down by {@link PileFootings} after.
 *
 * <p>Worldgen runs this per chunk, so the structure's box is grown by {@link #margin} ({@code PortStructure}'s
 * {@code adjustBoundingBox}) to get the chunks round the berths placed as well. The beard never reaches the basin:
 * the pier, jetty and quay and their extensions are unbearded (STR2–STR4), and the carve runs after the terrain.
 */
public final class BerthBasins {

    private BerthBasins() {
    }

    /** A berth with the side its pier lies on (null when the berth is not on its piece's edge). */
    public record Moored(Berth berth, @Nullable Direction pierSide) {
    }

    /** Blocks below the sea surface that must be water at a berth: the largest draught plus the berth depth. */
    public static int depth() {
        return ShipSpots.LARGEST_DRAUGHT + WorldConfig.PORTS_BERTH_DEPTH.get();
    }

    /**
     * How far beyond the pieces' box a basin may reach: half the largest hull's length, the longest slide, the
     * clearance and a block, and the bowl's slope round it (STR16).
     */
    public static int margin() {
        return (ShipSpots.LARGEST_SHIPPED.length() - 1) / 2 + ShipSpot.BERTH_SLIDES[ShipSpot.BERTH_SLIDES.length - 1]
                + WorldConfig.PORTS_SHIP_CLEARANCE.get() + 2 + WorldConfig.PORTS_BASIN_SLOPE.get();
    }

    /**
     * The columns to deepen round a berth (pure): the union of {@code hull}'s moorings on the side away from the pier
     * (both sides when the pier side is unknown) for every slide, grown by {@code clearance}.
     */
    public static ShipSpot.Rect basin(ShipSpot.Anchor berth, ShipSpot.Hull hull, int clearance) {
        List<Direction> sides = berth.pierSide() == null ? ShipSpot.berthSides(berth) : List.of(ShipSpot.berthSides(berth).get(0));
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (Direction side : sides) {
            for (int slide : ShipSpot.BERTH_SLIDES) {
                ShipSpot.Rect r = ShipSpot.berthFootprint(hull, berth, side, slide);
                minX = Math.min(minX, r.minX());
                minZ = Math.min(minZ, r.minZ());
                maxX = Math.max(maxX, r.maxX());
                maxZ = Math.max(maxZ, r.maxZ());
            }
        }
        return new ShipSpot.Rect(minX, minZ, maxX, maxZ).inflate(clearance);
    }

    /**
     * The side of a berth its pier lies on, from the box of the piece that holds it: the perpendicular neighbour inside
     * the box while the other one is outside (the berth markers stand on the box's edge columns, ST1).
     */
    public static @Nullable Direction pierSide(BoundingBox piece, Berth berth) {
        Direction right = berth.bow().getClockWise();
        Direction left = berth.bow().getCounterClockWise();
        boolean inRight = insideXZ(piece, berth.pos().relative(right));
        boolean inLeft = insideXZ(piece, berth.pos().relative(left));
        return inRight == inLeft ? null : inRight ? right : left;
    }

    private static boolean insideXZ(BoundingBox box, BlockPos p) {
        return p.getX() >= box.minX() && p.getX() <= box.maxX() && p.getZ() >= box.minZ() && p.getZ() <= box.maxZ();
    }

    /** Every berth of the pieces with its pier side. */
    public static List<Moored> berths(List<StructurePiece> pieces, StructureTemplateManager templates) {
        List<Moored> out = new ArrayList<>();
        for (StructurePiece piece : pieces) {
            if (!(piece instanceof PoolElementStructurePiece p)) continue;
            for (Berth b : BerthMarkers.fromJigsaws(p.getElement().getShuffledJigsawBlocks(templates, p.getPosition(), p.getRotation(),
                    RandomSource.create(0L)))) {
                out.add(new Moored(b, pierSide(p.getBoundingBox(), b)));
            }
        }
        return out;
    }

    /** The basins of every berth of the pieces. */
    public static List<ShipSpot.Rect> basins(List<StructurePiece> pieces, StructureTemplateManager templates, int clearance) {
        List<ShipSpot.Rect> out = new ArrayList<>();
        for (Moored m : berths(pieces, templates)) {
            ShipSpot.Anchor anchor = new ShipSpot.Anchor(m.berth().pos().getX(), m.berth().pos().getZ(), m.berth().bow(), true, m.pierSide());
            out.add(basin(anchor, ShipSpots.LARGEST_SHIPPED, clearance));
        }
        return out;
    }

    /**
     * STR10: the water in front of each piece with berths (the pier, jetty or quay, or its last extension section), where
     * arriving ships are put ({@code ShipSpot}'s outward search starts there): from the piece's seaward face (toward its
     * berths' bow) out the largest hull's length plus {@code clearance}, as wide as the piece plus the hull's beam and the
     * clearance either side. Pure.
     */
    public static List<ShipSpot.Rect> fronts(List<StructurePiece> pieces, StructureTemplateManager templates, int clearance) {
        List<ShipSpot.Rect> out = new ArrayList<>();
        ShipSpot.Hull hull = ShipSpots.LARGEST_SHIPPED;
        for (StructurePiece piece : pieces) {
            if (!(piece instanceof PoolElementStructurePiece p)) continue;
            List<Berth> berths = BerthMarkers.fromJigsaws(p.getElement().getShuffledJigsawBlocks(templates, p.getPosition(), p.getRotation(),
                    RandomSource.create(0L)));
            if (berths.isEmpty()) continue;
            out.add(front(p.getBoundingBox(), berths.get(0).bow(), hull, clearance));
        }
        return out;
    }

    /** The front rectangle of a piece's box toward {@code bow} (see {@link #fronts}). */
    public static ShipSpot.Rect front(BoundingBox box, Direction bow, ShipSpot.Hull hull, int clearance) {
        int reach = hull.length() + clearance;
        int side = hull.beam() + clearance;
        return switch (bow) {
            case NORTH -> new ShipSpot.Rect(box.minX() - side, box.minZ() - reach, box.maxX() + side, box.minZ() - 1);
            case SOUTH -> new ShipSpot.Rect(box.minX() - side, box.maxZ() + 1, box.maxX() + side, box.maxZ() + reach);
            case WEST -> new ShipSpot.Rect(box.minX() - reach, box.minZ() - side, box.minX() - 1, box.maxZ() + side);
            default -> new ShipSpot.Rect(box.maxX() + 1, box.minZ() - side, box.maxX() + reach, box.maxZ() + side);
        };
    }

    /** STR16: the configured basin rules with {@code maxCut} ({@code max_basin_cut}). */
    public static BasinProfile.Rules rules(int maxCut) {
        return new BasinProfile.Rules(depth(), WorldConfig.PORTS_BASIN_SLOPE.get(), WorldConfig.PORTS_BASIN_STEP.get(), maxCut);
    }

    /**
     * STR16: whether a piece's footprint counts as shore for the basin's slopes (a pad: the dock head, a building, a
     * shore building, a trail; never the pier, jetty, quay or their extensions, which stand on piles over the basin).
     */
    public static boolean shorePiece(StructurePiece piece) {
        return piece instanceof PoolElementStructurePiece && !PileFootings.applies(piece) && !PierExtensions.isExtension(piece);
    }

    /** How far round a carved column the floor finish looks for the sea floor's material and plants (STR16). */
    public static final int SAMPLE_REACH = 8;

    /**
     * Shapes the harbour basin of {@code pieces} inside {@code chunkBox} (the chunk being placed; STR7, STR10, STR16): the
     * berths' basins ({@link #basins}) and, with {@code withFronts}, the {@link #fronts} are the cores of a bowl
     * ({@link BasinProfile}) that rises to the natural floor round them and toward every shore column; each column is
     * carved ({@link #carveColumn}) down to its bottom, and with {@code world.ports.basin_floor_finish} its new floor gets
     * the local sea floor's material and plants back ({@link #finish}). Returns the columns carved.
     */
    public static int carve(WorldGenLevel level, BoundingBox chunkBox, List<StructurePiece> pieces, StructureTemplateManager templates,
                            boolean withFronts, int maxCut) {
        // a chunk that is not there is never generated for the carve (worldgen always has its own chunk; a direct
        // placement in a loaded level, as /place or a GameTest does, may reach past the loaded area)
        if (!level.hasChunk(chunkBox.minX() >> 4, chunkBox.minZ() >> 4)) return 0;
        List<Moored> berths = berths(pieces, templates);
        if (berths.isEmpty()) return 0;
        int surface = berths.get(0).berth().pos().getY();
        BasinProfile.Rules rules = rules(maxCut);
        int clearance = WorldConfig.PORTS_SHIP_CLEARANCE.get();
        int reach = rules.shaped() ? rules.slope() : 0;
        List<ShipSpot.Rect> berthRects = near(basins(pieces, templates, clearance), chunkBox, reach);
        List<ShipSpot.Rect> frontRects = withFronts ? near(fronts(pieces, templates, clearance), chunkBox, reach) : List.of();
        if (berthRects.isEmpty() && frontRects.isEmpty()) return 0;

        // the shore round the chunk: ground at the surface, or a pad piece's footprint
        int shoreReach = rules.shaped() ? rules.depth() + 1 : 0;
        int x0 = chunkBox.minX(), z0 = chunkBox.minZ();
        int w = chunkBox.maxX() - x0 + 1, h = chunkBox.maxZ() - z0 + 1;
        int[][] shore = null;
        int[][] beach = null;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        if (rules.shaped()) {
            // a pad piece's own blocks in the surface row (the dock head's quay wall, a building's foundation), from its
            // template, so the shore does not depend on which neighbouring chunk was placed first
            List<PoolElementStructurePiece> pads = new ArrayList<>();
            List<java.util.function.Predicate<BlockPos>> cells = new ArrayList<>();
            // and the ground a building's pad may reclaim round it (Terraform, run per chunk before the carve: a
            // neighbouring chunk's pad may not be there yet), its footprint and apron
            List<BoundingBox> reclaimed = new ArrayList<>();
            // STR20: never the cells of a street (the dock head's streets inland and every other; a street never reaches into
            // the shallows)
            List<BoundingBox> streets = new ArrayList<>();
            TerraformRules.Rules padRules = Terraform.rules();
            for (int k = 0; k < pieces.size(); k++) {
                StructurePiece p = pieces.get(k);
                BoundingBox b = p.getBoundingBox();
                if (StreetWater.isTrail(p)) streets.add(b);
                if (!shorePiece(p) || !b.inflatedBy(padRules.outerRing()).intersects(chunkBox.inflatedBy(shoreReach))) continue;
                if (b.minY() <= surface && b.maxY() >= surface) {
                    pads.add((PoolElementStructurePiece) p);
                    cells.add(DoorClearing.templateCells((PoolElementStructurePiece) p, templates));
                }
                if (withFronts && k > 0 && Terraform.padded(pieces, k) && !ShoreBuildings.isShoreBuilding(p)
                        && b.minY() - 1 - padRules.maxFill() <= surface) {
                    reclaimed.add(b.inflatedBy(padRules.outerRing()));
                }
            }
            boolean[][] src = new boolean[w + 2 * shoreReach][h + 2 * shoreReach];
            boolean[][] natural = new boolean[w + 2 * shoreReach][h + 2 * shoreReach];
            for (int i = 0; i < src.length; i++) {
                for (int j = 0; j < src[i].length; j++) {
                    int x = x0 - shoreReach + i, z = z0 - shoreReach + j;
                    boolean pad = false;
                    for (int k = 0; k < pads.size() && !pad; k++) {
                        BoundingBox b = pads.get(k).getBoundingBox();
                        pad = x >= b.minX() && x <= b.maxX() && z >= b.minZ() && z <= b.maxZ() && cells.get(k).test(at.set(x, surface, z));
                    }
                    boolean reclaim = false;
                    for (int k = 0; k < reclaimed.size() && !reclaim; k++) {
                        BoundingBox b = reclaimed.get(k);
                        reclaim = x >= b.minX() && x <= b.maxX() && z >= b.minZ() && z <= b.maxZ();
                    }
                    for (int k = 0; k < streets.size() && reclaim; k++) {
                        BoundingBox b = streets.get(k);
                        if (x >= b.minX() && x <= b.maxX() && z >= b.minZ() && z <= b.maxZ()) reclaim = false;
                    }
                    // or natural ground at the surface (the beach, a bank); outside a pad's reach it is the beach
                    boolean ground = level.hasChunk(x >> 4, z >> 4) && (ShipSpots.isGround(level.getBlockState(at.set(x, surface, z)))
                            || ShipSpots.isGround(level.getBlockState(at.set(x, surface + 1, z))));
                    src[i][j] = pad || reclaim || ground;
                    natural[i][j] = ground && !pad && !reclaim;
                }
            }
            shore = BasinProfile.distanceField(src, shoreReach);
            beach = BasinProfile.distanceField(natural, shoreReach);
        }
        Seabed seabed = WorldConfig.PORTS_BASIN_FLOOR_FINISH.get() ? Seabed.sample(level, chunkBox, surface) : null;
        boolean keepFootings = WorldConfig.STRUCTURE_PILES_TO_FLOOR.get();
        boolean naturalOnly = WorldConfig.PORTS_NATURAL_WATER_ONLY.get();

        int carved = 0;
        for (int i = 0; i < w; i++) {
            for (int j = 0; j < h; j++) {
                int x = x0 + i, z = z0 + j;
                int dBerth = BasinProfile.distance(x, z, berthRects);
                int dFront = BasinProfile.distance(x, z, frontRects);
                int dCore = Math.min(dBerth, dFront);
                // a berth's own basin slopes only toward the natural beach: beside a pad (the dock head, a building on
                // reclaimed ground) the berth keeps its full depth, so a ship still fits there; the front, where arriving
                // ships are put, keeps it right up to the shore (a lagoon's sides are left as steps)
                int[][] field = dBerth == 0 ? beach : shore;
                int e = dFront == 0 || field == null ? BasinProfile.FAR : field[i + shoreReach][j + shoreReach];
                int bottom = BasinProfile.bottom(surface, dCore, e, rules);
                if (bottom == BasinProfile.NONE) continue;
                int cx = x, cz = z;
                ShipSpots.Column column = y -> level.getBlockState(at.set(cx, y, cz));
                // the highest ground row (plants do not count toward the cap), else the highest plant
                int top = Integer.MIN_VALUE;
                int plant = Integer.MIN_VALUE;
                for (int y = surface; y >= bottom; y--) {
                    BlockState s = column.at(y);
                    if (!carvable(s)) continue;
                    if (ShipSpots.isGround(s)) {
                        top = y;
                        break;
                    }
                    if (plant == Integer.MIN_VALUE) plant = y;
                }
                // the cap leaves banks only in front of the pier and on the slopes round the fronts; the berths and the
                // slopes round them are dug whatever lies there
                boolean berthSide = dBerth <= dFront;
                if (!BasinProfile.carves(top != Integer.MIN_VALUE ? top : plant, bottom, berthSide, rules)) continue;
                // STR17: only the natural sea is deepened; a column whose surface is not water (dry beach, a pile on it)
                // stays land
                if (naturalOnly && !naturalSea(column, surface, () -> waterBeside(level, chunkBox, cx, cz, surface))) continue;
                if (!carveColumn(column, (y, s) -> level.setBlock(new BlockPos(cx, y, cz), s, Block.UPDATE_CLIENTS), surface,
                        surface - bottom, keepFootings)) {
                    continue;
                }
                carved++;
                if (seabed != null) finish(level, seabed, x, z, surface, bottom, dCore == 0);
            }
        }
        return carved;
    }

    /**
     * STR17: whether a column is the natural sea a basin may deepen: its surface row holds water (a waterlogged block, a
     * sea plant), or a structure block (a pile, a mole) stands there over water further down or with water beside it
     * ({@code waterBeside}, read only then). Dry land, a snow layer, a plant on the beach or the air of a cut stay land.
     */
    public static boolean naturalSea(ShipSpots.Column column, int surface, java.util.function.BooleanSupplier waterBeside) {
        BlockState s = column.at(surface);
        if (!s.getFluidState().isEmpty()) return true;
        if (!isStructure(s)) return false;
        int y = surface - 1;
        while (y > surface - 64 && isStructure(column.at(y))) y--;
        return !column.at(y).getFluidState().isEmpty() || waterBeside.getAsBoolean();
    }

    /**
     * STR17: whether a side neighbour of ({@code x}, {@code z}) inside the chunk holds water at the surface row (the chunk's
     * own columns only: a neighbouring chunk may or may not be placed yet).
     */
    static boolean waterBeside(WorldGenLevel level, BoundingBox chunk, int x, int z, int surface) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            int nx = x + d.getStepX(), nz = z + d.getStepZ();
            if (nx < chunk.minX() || nx > chunk.maxX() || nz < chunk.minZ() || nz > chunk.maxZ()) continue;
            if (!level.getBlockState(at.set(nx, surface, nz)).getFluidState().isEmpty()) return true;
        }
        return false;
    }

    /** The rects of {@code rects} within {@code reach} of {@code chunk}. */
    private static List<ShipSpot.Rect> near(List<ShipSpot.Rect> rects, BoundingBox chunk, int reach) {
        List<ShipSpot.Rect> out = new ArrayList<>();
        for (ShipSpot.Rect r : rects) {
            if (r.maxX() >= chunk.minX() - reach && r.minX() <= chunk.maxX() + reach && r.maxZ() >= chunk.minZ() - reach
                    && r.minZ() <= chunk.maxZ() + reach) {
                out.add(r);
            }
        }
        return out;
    }

    /** Whether a block is part of a sea floor's loose top: sand, red sand, gravel, clay or mud. */
    public static boolean seabedMaterial(BlockState s) {
        return s.is(Blocks.SAND) || s.is(Blocks.RED_SAND) || s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY) || s.is(Blocks.MUD);
    }

    /** Water over a sea floor: water, a bubble column, seagrass, kelp. */
    public static boolean seaWater(BlockState s) {
        return s.is(Blocks.WATER) || s.is(Blocks.BUBBLE_COLUMN) || s.is(Blocks.SEAGRASS) || s.is(Blocks.TALL_SEAGRASS)
                || s.is(Blocks.KELP) || s.is(Blocks.KELP_PLANT);
    }

    /**
     * STR16: the sea floor round a chunk as it lies before the carve, {@link #SAMPLE_REACH} blocks beyond the chunk: per
     * sea column its floor block when that is a {@link #seabedMaterial}, and the share of sea columns with seagrass and
     * with kelp on their floor.
     */
    record Seabed(int x0, int z0, BlockState[][] material, double seagrass, double kelp) {

        static Seabed sample(WorldGenLevel level, BoundingBox chunk, int surface) {
            int r = SAMPLE_REACH;
            int x0 = chunk.minX() - r, z0 = chunk.minZ() - r;
            int w = chunk.maxX() - chunk.minX() + 1 + 2 * r, h = chunk.maxZ() - chunk.minZ() + 1 + 2 * r;
            BlockState[][] material = new BlockState[w][h];
            int sea = 0, grass = 0, kelp = 0;
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            int min = Math.max(level.getMinBuildHeight(), surface - 48);
            for (int i = 0; i < w; i++) {
                for (int j = 0; j < h; j++) {
                    int x = x0 + i, z = z0 + j;
                    if (!level.hasChunk(x >> 4, z >> 4)) continue;
                    if (!level.getBlockState(at.set(x, surface, z)).is(Blocks.WATER)) continue;
                    int y = surface - 1;
                    while (y >= min && seaWater(level.getBlockState(at.set(x, y, z)))) y--;
                    if (y < min) continue;
                    BlockState floor = level.getBlockState(at.set(x, y, z));
                    if (!NaturalGround.is(floor) || floor.canBeReplaced()) continue;
                    sea++;
                    if (seabedMaterial(floor)) material[i][j] = floor;
                    BlockState on = level.getBlockState(at.set(x, y + 1, z));
                    if (on.is(Blocks.SEAGRASS) || on.is(Blocks.TALL_SEAGRASS)) grass++;
                    else if (on.is(Blocks.KELP) || on.is(Blocks.KELP_PLANT)) kelp++;
                }
            }
            return new Seabed(x0, z0, material, sea == 0 ? 0 : grass / (double) sea, sea == 0 ? 0 : kelp / (double) sea);
        }

        /** The material of the nearest sampled sea column within {@link #SAMPLE_REACH} of {@code (x, z)}, or null. */
        @Nullable BlockState nearest(int x, int z) {
            int ci = x - x0, cj = z - z0;
            BlockState best = null;
            int bestD = Integer.MAX_VALUE;
            for (int i = Math.max(0, ci - SAMPLE_REACH); i <= Math.min(material.length - 1, ci + SAMPLE_REACH); i++) {
                for (int j = Math.max(0, cj - SAMPLE_REACH); j <= Math.min(material[i].length - 1, cj + SAMPLE_REACH); j++) {
                    if (material[i][j] == null) continue;
                    int d = (i - ci) * (i - ci) + (j - cj) * (j - cj);
                    if (d < bestD && d <= SAMPLE_REACH * SAMPLE_REACH) {
                        bestD = d;
                        best = material[i][j];
                    }
                }
            }
            return best;
        }
    }

    /** Rows of water over a floor up to which the finish falls back to sand where no sea floor is near; gravel deeper. */
    public static final int SAND_DEPTH = 4;

    /**
     * STR16: the floor finish of one carved column: its new floor block (the row under {@code bottom}) becomes the nearest
     * sampled sea floor's material (else sand up to {@link #SAND_DEPTH} rows of water, gravel deeper), on a solid block
     * where it would fall; then seagrass or, off the cores ({@code core} false), kelp at the sampled shares.
     */
    static void finish(WorldGenLevel level, Seabed seabed, int x, int z, int surface, int bottom, boolean core) {
        BlockPos floor = new BlockPos(x, bottom - 1, z);
        BlockState old = level.getBlockState(floor);
        if (!NaturalGround.is(old) || old.canBeReplaced()) return;
        BlockState material = seabed.nearest(x, z);
        if (material == null) {
            material = (surface - bottom + 1 <= SAND_DEPTH ? Blocks.SAND : Blocks.GRAVEL).defaultBlockState();
        }
        if (!old.is(material.getBlock())) level.setBlock(floor, material, Block.UPDATE_CLIENTS);
        if (material.getBlock() instanceof FallingBlock && FallingBlock.isFree(level.getBlockState(floor.below()))) {
            BlockState support = material.is(Blocks.RED_SAND) ? Blocks.RED_SANDSTONE.defaultBlockState()
                    : material.is(Blocks.SAND) ? Blocks.SANDSTONE.defaultBlockState() : Blocks.STONE.defaultBlockState();
            level.setBlock(floor.below(), support, Block.UPDATE_CLIENTS);
        }
        // plants, from the column's own seed (the same in every world for the same column)
        RandomSource random = RandomSource.create(Mth.getSeed(x, surface, z));
        double roll = random.nextDouble();
        BlockPos plant = floor.above();
        if (!level.getBlockState(plant).is(Blocks.WATER)) return;
        int water = surface - bottom + 1;
        if (roll < seabed.seagrass()) {
            BlockState grass = Blocks.SEAGRASS.defaultBlockState();
            if (!grass.canSurvive(level, plant)) return;
            if (water >= 3 && random.nextInt(4) == 0 && level.getBlockState(plant.above()).is(Blocks.WATER)) {
                level.setBlock(plant, Blocks.TALL_SEAGRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(plant.above(), Blocks.TALL_SEAGRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER),
                        Block.UPDATE_CLIENTS);
            } else {
                level.setBlock(plant, grass, Block.UPDATE_CLIENTS);
            }
        } else if (!core && roll < seabed.seagrass() + seabed.kelp() && water >= 2) {
            // kelp only on the slopes: a ship's berth and the water in front of the pier stay clear of it
            if (!Blocks.KELP.defaultBlockState().canSurvive(level, plant)) return;
            int height = 1 + random.nextInt(Math.min(6, water - 1));
            for (int k = 0; k < height; k++) {
                BlockPos p = plant.above(k);
                if (!level.getBlockState(p).is(Blocks.WATER)) break;
                boolean top = k == height - 1 || !level.getBlockState(p.above()).is(Blocks.WATER);
                level.setBlock(p, top ? Blocks.KELP.defaultBlockState().setValue(BlockStateProperties.AGE_25, 25)
                        : Blocks.KELP_PLANT.defaultBlockState(), Block.UPDATE_CLIENTS);
                if (top) break;
            }
        }
    }

    /** How many rows of a column's ground {@link #carveColumn} would carve. */
    public static int carvableRows(ShipSpots.Column column, int surface, int depth) {
        int n = 0;
        for (int y = surface; y >= surface - depth; y--) {
            if (carvable(column.at(y))) n++;
        }
        return n;
    }

    /** Writes a block of a column. */
    @FunctionalInterface
    public interface Writer {
        void set(int y, BlockState state);
    }

    /** {@link #carveColumn(ShipSpots.Column, Writer, int, int, boolean)} carrying every structure block down. */
    public static boolean carveColumn(ShipSpots.Column column, Writer writer, int surface, int depth) {
        return carveColumn(column, writer, surface, depth, false);
    }

    /**
     * Carves one column (see the class comment): nothing when its surface row (or the one above) is ground; else every
     * ground or plant block from the surface down to {@code depth} below it becomes water, and a solid structure block
     * left standing on carved water is carried down with its own block to the first block that is not water. With
     * {@code leaveFootings} (STR16, {@code piles_to_floor} on) a pile's footing (a footing block under a pile block) is
     * left for {@link PileFootings}, which carries the pile itself down. True when something changed.
     */
    public static boolean carveColumn(ShipSpots.Column column, Writer writer, int surface, int depth, boolean leaveFootings) {
        if (ShipSpots.isGround(column.at(surface)) || ShipSpots.isGround(column.at(surface + 1))) return false;
        BlockState water = Blocks.WATER.defaultBlockState();
        int floor = surface - depth;
        boolean[] carved = new boolean[depth + 1];
        boolean changed = false;
        for (int y = surface; y >= floor; y--) {
            if (carvable(column.at(y))) {
                writer.set(y, water);
                carved[surface - y] = true;
                changed = true;
            }
        }
        if (!changed) return false;
        // a pile, a footing or a mole that stood on the ground just carved goes down to the new floor (a wale over
        // open water stays where it is: only a block whose own footing was carved away is carried down)
        for (int y = surface; y > floor; y--) {
            if (!carved[surface - y + 1] || !isStructure(column.at(y))) continue;
            BlockState s = column.at(y);
            if (leaveFootings && PileFootings.isFooting(s)) {
                BlockState pile = column.at(y + 1);
                if (!pile.isAir() && !pile.is(Blocks.WATER) && !PileFootings.isFooting(pile)) break;
            }
            for (int d = y - 1; d >= floor - 64 && column.at(d).is(Blocks.WATER); d--) writer.set(d, s);
            break;
        }
        return true;
    }

    /** Ground or a plant of the terrain (sand, stone, ice, kelp, seagrass, coral): carved to water. */
    static boolean carvable(BlockState s) {
        if (s.isAir() || s.is(Blocks.WATER)) return false;
        return s.is(ShipBlockRule.TERRAIN);
    }

    /** A solid block placed by the structure (a pile, a footing, a mole), not terrain. */
    static boolean isStructure(BlockState s) {
        return !s.isAir() && s.getFluidState().isEmpty() && !s.is(ShipBlockRule.TERRAIN) && s.canOcclude();
    }
}
