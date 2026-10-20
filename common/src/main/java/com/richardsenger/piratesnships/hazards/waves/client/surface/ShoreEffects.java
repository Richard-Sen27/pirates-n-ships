package com.richardsenger.piratesnships.hazards.waves.client.surface;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.hazard.HazardConfig;
import com.richardsenger.piratesnships.hazards.waves.ClientWaves;
import com.richardsenger.piratesnships.hazards.waves.SeaState;
import com.richardsenger.piratesnships.hazards.waves.WaveField;
import com.richardsenger.piratesnships.platform.event.ClientEvents;
import com.richardsenger.piratesnships.sailing.effects.client.SurfaceFoamParticle;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Waves arriving at the shore (WAV8, docs/design.md §5.4; physical client only): every {@link #SCAN_TICKS} the
 * waterline within {@link #SCAN_RADIUS} blocks of the player is found ({@link ShoreLine} on a {@link ColumnGrid} read
 * from the world); every tick each waterline point within {@link #EFFECT_RADIUS} checks whether a crest arrives there
 * ({@link ShoreRules#event}) and breaks (foam, spray, a splash up a wall, now and then the break sound) or laps (a thin
 * foam line that runs up and back). The shore's sound loops play from the nearest points ({@link ShoreSounds}).
 * Particles only, nothing server-side; independent of the drawn surface, so it also works where the surface is off
 * (the foam then lies at the still level).
 */
public final class ShoreEffects {

    static final int SCAN_TICKS = 40;
    static final int SCAN_RADIUS = 48;
    static final double EFFECT_RADIUS = 32.0;
    /** Fewest ticks between two break sounds. */
    static final int BREAK_SOUND_GAP = 30;
    /** A crest this many times {@code shore_break_min_height} may play the break sound. */
    static final double BREAK_SOUND_CREST = 1.4;

    private static final ResourceLocation FOAM = Constants.id("foam_streak");

    private static List<ShoreLine.Point> points = List.of();
    private static @Nullable ClientLevel scanned;
    private static long nextScan, lastBreakSound;

    private ShoreEffects() {
    }

    static void init() {
        ClientEvents.CLIENT_TICK_END.register(ShoreEffects::tick);
        ClientEvents.CLIENT_DISCONNECT.register(mc -> {
            points = List.of();
            scanned = null;
            ShoreSounds.clear();
        });
    }

    static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null) {
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        boolean sea = SurfaceSupport.dimensionHasSea(level.dimensionType().hasSkyLight(), level.dimensionType().hasCeiling());
        boolean breaks = sea && HazardConfig.SHORE_BREAK.get();
        boolean sounds = sea && HazardConfig.SHORE_SOUNDS.get();
        long t = level.getGameTime();
        if (!breaks && !sounds) {
            points = List.of();
        } else if (level != scanned || t >= nextScan || nextScan - t > SCAN_TICKS) {
            points = scan(level, player.blockPosition(), level.getSeaLevel());
            scanned = level;
            nextScan = t + SCAN_TICKS;
        }
        if (breaks && ClientWaves.hasData() && !points.isEmpty()) {
            crests(mc, level, player, t, sounds);
        }
        ShoreSounds.tick(mc, player, sounds ? points : List.of());
    }

    // ------------------------------------------------------------------ the waterline

    /** The waterline round {@code centre}, read from the loaded chunks. */
    static List<ShoreLine.Point> scan(ClientLevel level, BlockPos centre, int seaLevel) {
        int ring = SurfaceRules.clampObstacleRing(HazardConfig.OBSTACLE_RING.get());
        int m = SurfaceRules.obstacleSpan(ring) + 1;
        int y = SurfaceRules.surfaceBlockY(seaLevel);
        if (y < level.getMinBuildHeight() || y + 2 >= level.getMaxBuildHeight()) {
            return List.of();
        }
        int cx = centre.getX(), cz = centre.getZ(), r = SCAN_RADIUS + m;
        ColumnGrid grid = new ColumnGrid(cx - r, cz - r, 2 * r + 1, null);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        LevelChunk chunk = null;
        for (int z = cz - r; z <= cz + r; z++) {
            for (int x = cx - r; x <= cx + r; x++) {
                if (chunk == null || chunk.getPos().x != x >> 4 || chunk.getPos().z != z >> 4) {
                    chunk = level.getChunkSource().getChunk(x >> 4, z >> 4, false);
                }
                if (chunk == null) {
                    continue; // unknown
                }
                boolean still = chunk.getFluidState(x, y, z).getType() == Fluids.WATER;
                boolean air = chunk.getBlockState(pos.set(x, y + 1, z)).isAir();
                grid.set(x, z, SurfaceRules.isSeaCell(y, seaLevel, still, air) ? 1 : 0);
            }
        }
        return ShoreLine.find(grid, cx - SCAN_RADIUS, cz - SCAN_RADIUS, cx + SCAN_RADIUS + 1, cz + SCAN_RADIUS + 1, ring,
                (x, z) -> isWall(level, pos.set(x, y + 1, z)));
    }

    /** A land column whose block at sea level stands a full block high: a quay wall, a cliff. */
    private static boolean isWall(ClientLevel level, BlockPos p) {
        BlockState state = level.getBlockState(p);
        VoxelShape box = state.getCollisionShape(level, p);
        return !box.isEmpty() && box.max(Direction.Axis.Y) >= 0.99;
    }

    // ------------------------------------------------------------------ crests

    private static void crests(Minecraft mc, ClientLevel level, LocalPlayer player, long t, boolean sounds) {
        double now = t, before = t - 1.0;
        WaveField fNow = ClientWaves.field(now), fBefore = ClientWaves.field(before);
        SeaState state = ClientWaves.state();
        double minBreak = HazardConfig.SHORE_BREAK_MIN_HEIGHT.get();
        double density = HazardConfig.SHORE_BREAK_DENSITY.get();
        if (density <= 0.0) {
            return;
        }
        TextureAtlasSprite foam = sprite(mc);
        RandomSource random = level.random;
        double px = player.getX(), pz = player.getZ(), reach = EFFECT_RADIUS * EFFECT_RADIUS;
        double still = SurfaceRules.stillTop(level.getSeaLevel());
        for (ShoreLine.Point p : points) {
            if (p.distanceSq(px, pz) > reach) {
                continue;
            }
            double x = p.x() + 0.5, z = p.z() + 0.5;
            double hNow = fNow.heightAt(x, z, now), hBefore = fBefore.heightAt(x, z, before);
            ShoreRules.ShoreEvent event = ShoreRules.event(state, hBefore, hNow, minBreak, true);
            if (event == ShoreRules.ShoreEvent.NONE) {
                continue;
            }
            double surface = SeaSurface.surfaceY(x, z, now);
            double y = Double.isNaN(surface) ? still : surface;
            if (event == ShoreRules.ShoreEvent.BREAK) {
                breakAt(mc, level, random, p, y, density, foam);
                if (sounds && hNow >= minBreak * BREAK_SOUND_CREST && t - lastBreakSound >= BREAK_SOUND_GAP && random.nextBoolean()) {
                    lastBreakSound = t;
                    ShoreSounds.playBreak(mc, level, p, y, Math.sqrt(p.distanceSq(px, pz)));
                }
            } else {
                lapAt(mc, level, random, p, y, density, foam);
            }
        }
    }

    private static @Nullable TextureAtlasSprite sprite(Minecraft mc) {
        AbstractTexture texture = mc.getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES);
        return texture instanceof TextureAtlas atlas ? atlas.getSprite(FOAM) : null;
    }

    /** A crest breaks at the waterline point: foam along the shore, spray, a splash up a wall. */
    private static void breakAt(Minecraft mc, ClientLevel level, RandomSource r, ShoreLine.Point p, double y, double density,
                                @Nullable TextureAtlasSprite foam) {
        double alongX = -p.dirZ(), alongZ = p.dirX();
        double edgeX = p.x() + 0.5 + p.dirX() * 0.45, edgeZ = p.z() + 0.5 + p.dirZ() * 0.45;
        int foamCount = count(r, 2.0 * density);
        for (int i = 0; foam != null && i < foamCount; i++) {
            double s = r.nextDouble() - 0.5;
            mc.particleEngine.add(new ShoreFoamParticle(level, edgeX + alongX * s - p.dirX() * 0.3 * r.nextDouble(), y,
                    edgeZ + alongZ * s - p.dirZ() * 0.3 * r.nextDouble(), alongX, alongZ, p.dirX() * 0.02, p.dirZ() * 0.02,
                    1.2 + r.nextDouble() * 0.8, 0.5 + r.nextDouble() * 0.3, 0.8, 30 + r.nextInt(20), foam));
        }
        int spray = count(r, 4.0 * density);
        for (int i = 0; i < spray; i++) {
            double s = r.nextDouble() - 0.5;
            level.addParticle(ParticleTypes.SPLASH, edgeX + alongX * s, y + 0.05, edgeZ + alongZ * s,
                    p.dirX() * 0.06, 0.0, p.dirZ() * 0.06);
        }
        if (r.nextDouble() < 0.4 * density) {
            level.addParticle(ParticleTypes.CLOUD, edgeX, y + 0.2, edgeZ, p.dirX() * 0.02, 0.04 + r.nextDouble() * 0.04, p.dirZ() * 0.02);
        }
        if (p.wall()) { // the crest slams into a quay wall or a cliff and throws water up its face
            double faceX = p.x() + 0.5 + p.dirX() * 0.5, faceZ = p.z() + 0.5 + p.dirZ() * 0.5;
            int up = count(r, 6.0 * density);
            for (int i = 0; i < up; i++) {
                double s = r.nextDouble() - 0.5, h = r.nextDouble() * 1.6;
                level.addParticle(ParticleTypes.SPLASH, faceX + alongX * s - p.dirX() * 0.1, y + h, faceZ + alongZ * s - p.dirZ() * 0.1,
                        -p.dirX() * 0.05, 0.0, -p.dirZ() * 0.05);
                if (i % 3 == 0) {
                    level.addParticle(ParticleTypes.CLOUD, faceX + alongX * s - p.dirX() * 0.2, y + h, faceZ + alongZ * s - p.dirZ() * 0.2,
                            -p.dirX() * 0.03, 0.08 + r.nextDouble() * 0.08, -p.dirZ() * 0.03);
                }
            }
        }
    }

    /** A crest laps at the waterline point: a thin foam line that runs up and back. */
    private static void lapAt(Minecraft mc, ClientLevel level, RandomSource r, ShoreLine.Point p, double y, double density,
                              @Nullable TextureAtlasSprite foam) {
        if (foam == null || r.nextDouble() >= Math.min(1.0, 0.6 * density)) {
            return;
        }
        double alongX = -p.dirZ(), alongZ = p.dirX();
        double s = (r.nextDouble() - 0.5) * 0.6;
        mc.particleEngine.add(new ShoreFoamParticle(level, p.x() + 0.5 + p.dirX() * 0.2 + alongX * s, y,
                p.z() + 0.5 + p.dirZ() * 0.2 + alongZ * s, alongX, alongZ, p.dirX() * 0.012, p.dirZ() * 0.012,
                1.0 + r.nextDouble() * 0.6, 0.22, 0.5, 40, foam));
    }

    /** A whole count with the mean {@code mean} (the fraction decides by chance). */
    private static int count(RandomSource r, double mean) {
        int n = Mth.floor(mean);
        return n + (r.nextDouble() < mean - n ? 1 : 0);
    }

    /**
     * A foam streak lying along the shore that drifts {@code (driftX, driftZ)} per tick up the beach for the first half
     * of its life and back for the second (WAV8), riding the drawn surface ({@link SurfaceFoamParticle}).
     */
    static final class ShoreFoamParticle extends SurfaceFoamParticle {

        ShoreFoamParticle(ClientLevel level, double x, double y, double z, double axisX, double axisZ, double driftX, double driftZ,
                          double length, double width, double alpha, int lifetime, TextureAtlasSprite sprite) {
            super(level, x, y + SurfaceFoamParticle.LIFT, z, axisX, axisZ, 0.0, length, width, alpha, lifetime, sprite);
            this.xd = driftX;
            this.zd = driftZ;
        }

        @Override
        public void tick() {
            if (age == lifetime / 2) {
                xd = -xd;
                zd = -zd;
            }
            super.tick();
        }
    }

    /** Whether the sound event has sounds (the surf and break files may not be downloaded yet: then it stays silent). */
    static boolean hasSounds(Minecraft mc, ResourceLocation event) {
        return mc.getSoundManager().getSoundEvent(event) != null;
    }
}
