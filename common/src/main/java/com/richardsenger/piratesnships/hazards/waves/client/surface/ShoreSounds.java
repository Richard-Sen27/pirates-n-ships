package com.richardsenger.piratesnships.hazards.waves.client.surface;

import com.richardsenger.piratesnships.audio.AmbienceMix;
import com.richardsenger.piratesnships.hazard.HazardConfig;
import com.richardsenger.piratesnships.hazards.waves.ClientWaves;
import com.richardsenger.piratesnships.hazards.waves.SeaState;
import com.richardsenger.piratesnships.hazards.waves.WaveSounds;
import com.richardsenger.piratesnships.platform.registry.RegistryEntry;
import java.util.List;
import java.util.function.ToDoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import org.jetbrains.annotations.Nullable;

/**
 * The shore's sound (WAV8; physical client only): two looping layers, {@code shore.lap} (calm and moderate seas) and
 * {@code shore.surf} (rough and stormy ones), each playing from up to {@code shore_sound_points} of the nearest
 * waterline points within {@link ShoreRules#SOUND_RANGE} blocks ({@link ShoreLine#nearest}, at least
 * {@link #SEPARATION} blocks apart). Each loop glides to its point when the waterline is found again and fades its
 * volume ({@code shore_sound_volume} × the layer's share of the sea state × the distance gain), so a change of point or
 * sea state cross-fades; silent with the player's head under water. A loop that stays silent stops; a layer whose event
 * has no sounds yet (a file still to download) stays silent. The break one-shot ({@code shore.break}) is played by
 * {@link ShoreEffects} on big breaking crests.
 */
final class ShoreSounds {

    static final int MAX_POINTS = 8;
    static final double SEPARATION = 8.0;
    /** Volume change per tick of a loop's fade. */
    static final double FADE_STEP = 0.02;
    /** Ticks a silent loop keeps playing before it stops. */
    static final int STOP_AFTER = 60;
    /** Ticks between two loops of a layer starting, so they don't play in step. */
    static final int START_GAP = 7;

    private static final Layer LAP = new Layer(WaveSounds.SHORE_LAP, ShoreRules::lapWeight, AmbienceMix.Layer.LAP);
    private static final Layer SURF = new Layer(WaveSounds.SHORE_SURF, ShoreRules::surfWeight, AmbienceMix.Layer.SURF);

    private ShoreSounds() {
    }

    static void tick(Minecraft mc, LocalPlayer player, List<ShoreLine.Point> points) {
        int n = Math.max(1, Math.min(MAX_POINTS, HazardConfig.SHORE_SOUND_POINTS.get()));
        List<ShoreLine.Point> picked = points.isEmpty() ? List.of()
                : ShoreLine.nearest(points, player.getX(), player.getZ(), n, ShoreRules.SOUND_RANGE, SEPARATION);
        boolean under = player.isEyeInFluid(FluidTags.WATER);
        double volume = under ? 0.0 : HazardConfig.SHORE_SOUND_VOLUME.get();
        double y = SurfaceRules.stillTop(player.level().getSeaLevel());
        SeaState state = ClientWaves.state();
        LAP.tick(mc, player, picked, y, volume, state);
        SURF.tick(mc, player, picked, y, volume, state);
    }

    /** One break of a big crest at the waterline point, {@code distance} blocks from the player. */
    static void playBreak(Minecraft mc, ClientLevel level, ShoreLine.Point p, double y, double distance) {
        if (!ShoreEffects.hasSounds(mc, WaveSounds.SHORE_BREAK.id()) || mc.player == null || mc.player.isEyeInFluid(FluidTags.WATER)) {
            return;
        }
        double v = AmbienceMix.apply(AmbienceMix.Layer.BREAK, HazardConfig.SHORE_SOUND_VOLUME.get()) * ShoreRules.distanceGain(distance);
        if (v <= 0.01) {
            return;
        }
        level.playLocalSound(p.x() + 0.5, y, p.z() + 0.5, WaveSounds.SHORE_BREAK.get(), SoundSource.AMBIENT, (float) v,
                0.85f + level.random.nextFloat() * 0.25f, false);
    }

    static void clear() {
        LAP.clear();
        SURF.clear();
    }

    /** One looping layer: a loop per point slot. */
    private static final class Layer {
        private final RegistryEntry<SoundEvent, SoundEvent> event;
        private final ToDoubleFunction<SeaState> weight;
        private final AmbienceMix.Layer mix;
        private final Loop[] loops = new Loop[MAX_POINTS];
        private long lastStart = Long.MIN_VALUE;

        Layer(RegistryEntry<SoundEvent, SoundEvent> event, ToDoubleFunction<SeaState> weight, AmbienceMix.Layer mix) {
            this.mix = mix;
            this.event = event;
            this.weight = weight;
        }

        void tick(Minecraft mc, LocalPlayer player, List<ShoreLine.Point> picked, double y, double volume, SeaState state) {
            boolean has = ShoreEffects.hasSounds(mc, event.id());
            double share = weight.applyAsDouble(state) * AmbienceMix.gain(mix);
            long t = player.level().getGameTime();
            for (int i = 0; i < MAX_POINTS; i++) {
                ShoreLine.Point p = i < picked.size() ? picked.get(i) : null;
                double target = p == null || !has ? 0.0
                        : volume * share * ShoreRules.distanceGain(Math.sqrt(p.distanceSq(player.getX(), player.getZ())));
                Loop loop = loops[i];
                if (loop != null && (loop.isStopped() || !mc.getSoundManager().isActive(loop))) { // stopped, or dropped by the engine
                    loop = loops[i] = null;
                }
                if (loop == null) {
                    if (p == null || target <= 0.01 || t - lastStart < START_GAP) {
                        continue;
                    }
                    loop = loops[i] = new Loop(event.get(), p.x() + 0.5, y, p.z() + 0.5);
                    mc.getSoundManager().play(loop);
                    lastStart = t;
                }
                loop.aim(p, y, target);
            }
        }

        void clear() {
            java.util.Arrays.fill(loops, null);
            lastStart = Long.MIN_VALUE;
        }
    }

    /** One loop at a waterline point; glides to a new point and fades to its target volume. */
    static final class Loop extends AbstractTickableSoundInstance {
        private double tx, ty, tz;
        private double target;
        private int silent;

        Loop(SoundEvent event, double x, double y, double z) {
            super(event, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.0f;
            this.attenuation = SoundInstance.Attenuation.NONE; // the volume carries the distance (ShoreRules#distanceGain)
            this.relative = false;
            this.x = tx = x;
            this.y = ty = y;
            this.z = tz = z;
        }

        void aim(@Nullable ShoreLine.Point p, double y, double target) {
            this.target = target;
            if (p != null) {
                tx = p.x() + 0.5;
                ty = y;
                tz = p.z() + 0.5;
            }
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            volume = (float) ShoreRules.approach(volume, target, FADE_STEP);
            x += (tx - x) * 0.1;
            y += (ty - y) * 0.1;
            z += (tz - z) * 0.1;
            if (target <= 0.0 && volume <= 0.001f) {
                if (++silent > STOP_AFTER) {
                    stop();
                }
            } else {
                silent = 0;
            }
        }
    }
}
