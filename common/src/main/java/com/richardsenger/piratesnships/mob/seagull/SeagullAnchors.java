package com.richardsenger.piratesnships.mob.seagull;

import com.richardsenger.piratesnships.ship.sable.SableShips;
import com.richardsenger.piratesnships.ship.sable.ShipBody;
import com.richardsenger.piratesnships.world.port.Port;
import com.richardsenger.piratesnships.world.port.PortRegistry;
import com.richardsenger.piratesnships.world.wreck.WreckKeys;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The places gulls gather near a point (MOB8): registered ports within {@link SeagullSpawnRules#PORT_RANGE}, ships at
 * sea within {@link SeagullSpawnRules#SHIP_RANGE} and wrecks within {@link SeagullSpawnRules#WRECK_CHUNKS} chunks.
 * Only loaded chunks are read. A port's and a wreck's home is a point of open water near it, at the water's surface.
 */
public final class SeagullAnchors {

    /** Blocks around a port's centre searched for open water to circle over. */
    private static final int WATER_SEARCH = 48;

    private SeagullAnchors() {
    }

    public static List<SeagullAnchor> near(ServerLevel level, Vec3 at) {
        List<SeagullAnchor> out = new ArrayList<>();
        for (Port port : PortRegistry.get(level.getServer()).index().all()) {
            if (!port.dimension().equals(level.dimension())) continue;
            if (outside(port.box(), at.x, at.z) > SeagullSpawnRules.PORT_RANGE) continue;
            SeagullAnchor a = port(level, port);
            if (a != null) out.add(a);
        }
        for (ShipBody ship : SableShips.all(level)) {
            if (ship.isRemoved()) continue;
            Vec3 c = ship.worldBounds().getCenter();
            if (Math.hypot(c.x - at.x, c.z - at.z) > SeagullSpawnRules.SHIP_RANGE) continue;
            if (atSea(level, ship)) out.add(SeagullAnchor.ship(ship.id(), shipHome(ship)));
        }
        out.addAll(wrecks(level, BlockPos.containing(at)));
        return out;
    }

    /** A port's anchor: open water nearest its centre, or null when none is loaded near it. */
    public static @Nullable SeagullAnchor port(ServerLevel level, Port port) {
        BlockPos water = openWater(level, port.centre(), WATER_SEARCH);
        if (water == null) return null;
        return new SeagullAnchor(SeagullAnchor.Kind.PORT, "port:" + port.id(), Vec3.atBottomCenterOf(water), null);
    }

    /** The wrecks whose start lies within {@link SeagullSpawnRules#WRECK_CHUNKS} chunks of {@code at}. */
    static List<SeagullAnchor> wrecks(ServerLevel level, BlockPos at) {
        List<SeagullAnchor> out = new ArrayList<>();
        Structure wreck = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(WreckKeys.WRECK);
        if (wreck == null) return out;
        int cx = at.getX() >> 4, cz = at.getZ() >> 4, r = SeagullSpawnRules.WRECK_CHUNKS;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx + dx, cz + dz);
                if (chunk == null) continue;
                StructureStart start = chunk.getStartForStructure(wreck);
                if (start == null || !start.isValid()) continue;
                BlockPos centre = start.getBoundingBox().getCenter();
                BlockPos water = openWater(level, centre, 16);
                if (water != null) {
                    out.add(new SeagullAnchor(SeagullAnchor.Kind.WRECK, "wreck:" + chunk.getPos().toLong(), Vec3.atBottomCenterOf(water), null));
                }
            }
        }
        return out;
    }

    /** A ship is at sea when there is water right under its hull. */
    public static boolean atSea(ServerLevel level, ShipBody ship) {
        AABB b = ship.worldBounds();
        Vec3 c = b.getCenter();
        for (int dy = -2; dy <= 2; dy++) {
            BlockPos p = BlockPos.containing(c.x, b.minY + dy, c.z);
            if (level.hasChunkAt(p) && level.getFluidState(p).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    /** The point a ship's gulls circle: the ship's centre at its waterline. */
    public static Vec3 shipHome(ShipBody ship) {
        AABB b = ship.worldBounds();
        Vec3 c = b.getCenter();
        return new Vec3(c.x, b.minY + 1, c.z);
    }

    /**
     * The open water column nearest {@code centre} within {@code range} blocks (searched on rings every 4 blocks): its
     * surface block (the water at the top of the column, nothing on it), or null.
     */
    public static @Nullable BlockPos openWater(ServerLevel level, BlockPos centre, int range) {
        for (int r = 0; r <= range; r += 4) {
            int steps = r == 0 ? 1 : Math.max(8, (int) (2 * Math.PI * r / 4));
            for (int i = 0; i < steps; i++) {
                double a = i * 2 * Math.PI / steps;
                int x = centre.getX() + (int) Math.round(Math.cos(a) * r), z = centre.getZ() + (int) Math.round(Math.sin(a) * r);
                if (!level.hasChunk(x >> 4, z >> 4)) continue;
                int top = SeagullPerches.height(level, Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                BlockPos p = new BlockPos(x, top, z);
                if (level.getFluidState(p).is(FluidTags.WATER) && level.getBlockState(p.above()).isAir()) return p.above();
            }
        }
        return null;
    }

    /** Horizontal blocks from (x, z) to the box (0 inside). */
    static double outside(BoundingBox box, double x, double z) {
        double dx = Math.max(Math.max(box.minX() - x, 0), x - (box.maxX() + 1));
        double dz = Math.max(Math.max(box.minZ() - z, 0), z - (box.maxZ() + 1));
        return Math.sqrt(dx * dx + dz * dz);
    }
}
