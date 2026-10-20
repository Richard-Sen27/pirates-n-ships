package com.richardsenger.piratesnships.mob.village;

import com.richardsenger.piratesnships.audio.VillageSounds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The seafarer villagers' own voices (AUD2, docs/design.md "Coast and village ambience, the villagers' own voices"):
 * two voice sets, {@link VoiceSet#VOICE_A} for the men and {@link VoiceSet#VOICE_B} for the women, chosen by the
 * painted look (LIFE6's {@link VillagerOutfit#woman}), with a hum, a greeting, a yes, a no, a hurt and a death sound,
 * and a work sound per {@link WorkKind} ({@link WorkSound#of}). They replace every vanilla villager sound a resident
 * made ({@link VillageResident}'s ambient, hurt and death sounds and {@link ResidentInteractions}' answers); the watch
 * and the crew keep their sailor sounds. With {@code mobs.villagers.voices} off the vanilla sounds play again.
 *
 * <p>The choice rules are pure ({@link #set}, {@link #pitch}, {@link WorkSound#of}, {@link #workInterval}); the rest
 * plays sounds from the server, so every nearby player hears the same voice.
 */
public final class ResidentVoice {

    /** A voice set: one recording per event and variant ({@code villager/<id>/<event>_<n>.ogg}). */
    public enum VoiceSet {
        /** The men and boys. */
        VOICE_A,
        /** The women and girls. */
        VOICE_B;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** What a villager says. */
    public enum Voice {
        /** Idle, now and then (the mob's ambient sound). */
        HUM("Villager hums"),
        /** The player talks to it or its stall opens. */
        GREET("Villager greets"),
        /** A hire signed. */
        YES("Villager agrees"),
        /** A refusal: not now, too young, no village, the hire refused. */
        NO("Villager refuses"),
        HURT("Villager hurts"),
        DEATH("Villager dies");

        private final String subtitle;

        Voice(String subtitle) {
            this.subtitle = subtitle;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** The English subtitle (lang). */
        public String subtitle() {
            return subtitle;
        }

        /** The vanilla villager sound this voice replaces (and plays with the voices off). */
        public SoundEvent vanilla() {
            return switch (this) {
                case HUM, GREET -> SoundEvents.VILLAGER_AMBIENT;
                case YES -> SoundEvents.VILLAGER_YES;
                case NO -> SoundEvents.VILLAGER_NO;
                case HURT -> SoundEvents.VILLAGER_HURT;
                case DEATH -> SoundEvents.VILLAGER_DEATH;
            };
        }
    }

    /** The sound of a villager's work, the same for every voice set. */
    public enum WorkSound {
        /** The anvil and the forge. */
        HAMMER("Hammer blows"),
        /** Saw and plane at the bench. */
        SAW("Saw rasps"),
        /** The nets' lines. */
        ROPE("Rope creaks"),
        /** A line cast and a splash. */
        FISHING("Fishing line splashes"),
        /** Behind the bar. */
        POUR("Drink pours"),
        /** The wash tub. */
        WASH("Water sloshes"),
        /** Lighting a lamp. */
        FLINT("Flint strikes");

        private final String subtitle;

        WorkSound(String subtitle) {
            this.subtitle = subtitle;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public String subtitle() {
            return subtitle;
        }

        /**
         * The work sound of {@code kind}: hammer blows at the anvil and the forge, saw and plane at a bench, a rope creak
         * at the nets, line and splash fishing, a pour behind the bar, a slosh at the tub, a flint at the lamps; reading,
         * lifting and the drying rack are quiet (null), as is no kind at all.
         */
        public static @Nullable WorkSound of(@Nullable WorkKind kind) {
            if (kind == null) return null;
            return switch (kind) {
                case HAMMER, FORGE -> HAMMER;
                case BENCH -> SAW;
                case MEND -> ROPE;
                case FISH -> FISHING;
                case POUR -> POUR;
                case WASH -> WASH;
                case LAMP -> FLINT;
                case READ, LIFT, RACK -> null;
            };
        }
    }

    /** Shortest and longest wait between two work sounds of one villager, in ticks. */
    public static final int WORK_MIN_TICKS = 50, WORK_MAX_TICKS = 140;

    /** The last voice event each resident played (tests: the sound event hook). Server only, cleared on removal. */
    private static final Map<UUID, ResourceLocation> LAST = new ConcurrentHashMap<>();

    private ResidentVoice() {
    }

    // --- pure rules ---------------------------------------------------------------------------------------------

    /** The voice set of {@code role} in look {@code look}: the women's for a look painted as a woman, else the men's. */
    public static VoiceSet set(VillageRole role, int look) {
        return VillagerOutfit.woman(role, look) ? VoiceSet.VOICE_B : VoiceSet.VOICE_A;
    }

    /** The pitch of a voice: a child's half an octave up or so, every voice varied a little. */
    public static float pitch(boolean child, RandomSource random) {
        float base = child ? 1.4f : 1.0f;
        return base + (random.nextFloat() - random.nextFloat()) * 0.1f;
    }

    /** The wait until the next work sound, {@link #WORK_MIN_TICKS} to {@link #WORK_MAX_TICKS}. */
    public static int workInterval(RandomSource random) {
        return WORK_MIN_TICKS + random.nextInt(WORK_MAX_TICKS - WORK_MIN_TICKS + 1);
    }

    // --- in the world -------------------------------------------------------------------------------------------

    /** {@code mobs.villagers.voices}. */
    public static boolean enabled() {
        return VillagerConfig.VOICES.get();
    }

    /** {@code mobs.villagers.voice_volume}. */
    public static float volume() {
        return VillagerConfig.VOICE_VOLUME.get().floatValue();
    }

    /** The sound event of {@code voice} for {@code v}: its set's, or vanilla's with the voices off. */
    public static SoundEvent event(VillageResident v, Voice voice) {
        if (!enabled()) return voice.vanilla();
        return VillageSounds.voice(set(v.role(), v.look()), voice).get();
    }

    /**
     * The sound {@code v} actually makes for {@code voice}: {@link #event}, or null while its set has no file for it yet
     * (the event has no sounds.json entry then, and a client would warn about an unknown sound).
     */
    public static @Nullable SoundEvent audible(VillageResident v, Voice voice) {
        if (!enabled()) return voice.vanilla();
        VoiceSet set = set(v.role(), v.look());
        return VillageSounds.hasFiles(set, voice) ? VillageSounds.voice(set, voice).get() : null;
    }

    /**
     * Server: {@code v} says {@code voice}. {@code vanilla} is what played there before (the voices off). With the voices
     * on and no file for it yet it stays silent, though {@link #lastSaid} records the event (tests).
     */
    public static void say(VillageResident v, Voice voice, SoundEvent vanilla) {
        SoundEvent event = enabled() ? event(v, voice) : vanilla;
        if (!enabled() || audible(v, voice) != null) {
            v.playSound(event, enabled() ? volume() : 1.0f, enabled() ? pitch(v.role().isChild(), v.getRandom()) : 1.0f);
        }
        heard(v, event);
    }

    /** Server: {@code v} says {@code voice} (the vanilla equivalent with the voices off). */
    public static void say(VillageResident v, Voice voice) {
        say(v, voice, voice.vanilla());
    }

    /** Remembers that {@code v} made {@code event} (the ambient, hurt and death paths come through here too). */
    static void heard(VillageResident v, SoundEvent event) {
        if (!v.level().isClientSide() && !v.isRemoved()) LAST.put(v.getUUID(), event.getLocation());
    }

    /** The last voice event {@code resident} made since it joined, or null (tests). */
    public static @Nullable ResourceLocation lastSaid(UUID resident) {
        return LAST.get(resident);
    }

    static void forget(UUID resident) {
        LAST.remove(resident);
    }

    /**
     * Server, every tick of a working villager: counts down and plays the station's work sound (none for a quiet kind,
     * nothing with the voices off). Returns the new countdown.
     */
    static int workTick(VillageResident v, int countdown) {
        if (!enabled() || !v.isWorking()) return 0;
        WorkSound sound = WorkSound.of(v.workKind());
        if (sound == null) return 0;
        if (countdown <= 0) return workInterval(v.getRandom()); // just started: the first one after a while
        if (--countdown > 0) return countdown;
        if (VillageSounds.hasFiles(sound)) {
            v.playSound(VillageSounds.work(sound).get(), volume() * 0.8f, 0.9f + v.getRandom().nextFloat() * 0.2f);
        }
        return workInterval(v.getRandom());
    }
}
