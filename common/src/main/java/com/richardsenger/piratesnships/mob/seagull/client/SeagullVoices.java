package com.richardsenger.piratesnships.mob.seagull.client;

import com.richardsenger.piratesnships.audio.AudioConfig;
import com.richardsenger.piratesnships.mob.seagull.Seagull;
import com.richardsenger.piratesnships.mob.seagull.SeagullSounds;
import com.richardsenger.piratesnships.mob.seagull.SeagullVoiceRules;
import com.richardsenger.piratesnships.platform.event.ClientEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The gulls' voices on the client (MOB8; physical client only). A cry ({@code seagull.call}) plays from the gull that
 * made it, when the server bumps its call counter ({@link Seagull#CLIENT_CRY}), at {@link SeagullVoiceRules#cry} of
 * the distance; the flock layer ({@code seagull.flock}) loops at the centre of the calling gulls within
 * {@link SeagullVoiceRules#FLOCK_RANGE} while there are at least {@link SeagullVoiceRules#FLOCK_MIN} of them, faded
 * over {@link #FADE_TICKS}. Both go through the player's gull and ambience volumes and {@link #CRY_MIX} and
 * {@link #FLOCK_MIX}, their place in the ambience mix (the flock layer stays under the shore's lap).
 */
public final class SeagullVoices {

    /** The cries' and the flock layer's level in the ambience mix, relative to a full-volume effect. */
    public static final double CRY_MIX = 0.7, FLOCK_MIX = 0.35;
    public static final int FADE_TICKS = 40;

    private static final RandomSource RANDOM = RandomSource.create();
    private static @Nullable FlockLoop flock;
    private static double flockGain;

    private SeagullVoices() {
    }

    public static void init() {
        Seagull.CLIENT_CRY = SeagullVoices::cry;
        ClientEvents.CLIENT_TICK_END.register(SeagullVoices::tick);
        ClientEvents.CLIENT_DISCONNECT.register(mc -> stopFlock());
    }

    private static double userVolume() {
        return AudioConfig.SEAGULL_VOLUME.get() * AudioConfig.AMBIENCE_VOLUME.get();
    }

    private static void cry(Seagull gull) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;
        double gain = SeagullVoiceRules.cry(player.getEyePosition().distanceTo(gull.position())) * CRY_MIX * userVolume();
        if (gain <= 0.01) return;
        float pitch = (gull.isJuvenile() ? 1.1f : 0.92f) + RANDOM.nextFloat() * 0.2f;
        mc.getSoundManager().play(new SimpleSoundInstance(SeagullSounds.CALL.id(), SoundSource.AMBIENT, (float) gain, pitch, RANDOM,
                false, 0, SoundInstance.Attenuation.NONE, gull.getX(), gull.getY(), gull.getZ(), false));
    }

    private static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            stopFlock();
            return;
        }
        if (mc.isPaused()) return;
        Vec3 eye = player.getEyePosition();
        List<Seagull> near = mc.level.getEntitiesOfClass(Seagull.class, player.getBoundingBox().inflate(SeagullVoiceRules.FLOCK_RANGE),
                g -> g.isAlive() && !g.isQuiet() && g.position().distanceTo(eye) <= SeagullVoiceRules.FLOCK_RANGE);
        double target = SeagullVoiceRules.flock(near.size()) * FLOCK_MIX * userVolume();
        double step = 1.0 / FADE_TICKS;
        flockGain = flockGain < target ? Math.min(target, flockGain + step) : Math.max(target, flockGain - step);
        SoundManager sounds = mc.getSoundManager();
        Vec3 centre = eye;
        if (!near.isEmpty()) {
            double x = 0, y = 0, z = 0;
            for (Seagull g : near) {
                x += g.getX();
                y += g.getY();
                z += g.getZ();
            }
            centre = new Vec3(x / near.size(), y / near.size(), z / near.size());
        }
        if (flockGain > 0 && (flock == null || !sounds.isActive(flock))) {
            flock = new FlockLoop(centre);
            sounds.play(flock);
        }
        if (flock != null) {
            flock.set(centre, (float) flockGain);
            if (flockGain <= 0) stopFlock();
        }
    }

    private static void stopFlock() {
        if (flock != null) flock.finish();
        flock = null;
        flockGain = 0;
    }

    /** The flock layer: a looping, unattenuated sound its owner moves and fades every tick. */
    private static final class FlockLoop extends AbstractTickableSoundInstance {

        FlockLoop(Vec3 at) {
            super(SeagullSounds.FLOCK.get(), SoundSource.AMBIENT, RandomSource.create());
            this.looping = true;
            this.delay = 0;
            this.volume = 0f;
            this.attenuation = Attenuation.NONE;
            set(at, 0f);
        }

        void set(Vec3 at, float gain) {
            this.x = at.x;
            this.y = at.y;
            this.z = at.z;
            this.volume = gain;
        }

        void finish() {
            stop();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
        }
    }
}
