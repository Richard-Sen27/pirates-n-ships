package com.richardsenger.piratesnships.audio;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.datagen.DataContributions;
import com.richardsenger.piratesnships.core.datagen.SoundEntries;
import com.richardsenger.piratesnships.core.registry.ModRegistry;
import com.richardsenger.piratesnships.mob.village.ResidentVoice.Voice;
import com.richardsenger.piratesnships.mob.village.ResidentVoice.VoiceSet;
import com.richardsenger.piratesnships.mob.village.ResidentVoice.WorkSound;
import com.richardsenger.piratesnships.platform.registry.RegistryEntry;
import net.minecraft.sounds.SoundEvent;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * AUD2's sound events (docs/design.md, "Coast and village ambience, the villagers' own voices"): the coast's gulls, the
 * tavern's murmur and the seafarer villagers' voices and work sounds. Files from {@code tools/sounds/village.json}.
 *
 * <p>The voice and work files do not exist until the human downloads them ({@code "pending": true} rows): datagen lists
 * only the variants whose {@code .ogg} is on the classpath ({@link #sounds(SoundEntries, Predicate)}) and leaves an event
 * without any out of sounds.json, so every event is registered and silent until its files arrive (the subtitles are in
 * the lang already); a {@code runData} after converting them lists them.
 */
public final class VillageSounds {

    /** Variants per voice and work event ({@code hum_1} .. {@code hum_3}); the manifest has the same rows. */
    public static final int VARIANTS = 3;

    public static final RegistryEntry<SoundEvent, SoundEvent> SEAGULLS = ModRegistry.sound("ambience.seagulls");
    public static final RegistryEntry<SoundEvent, SoundEvent> SEAGULL_CRY = ModRegistry.sound("ambience.seagull_cry");
    public static final RegistryEntry<SoundEvent, SoundEvent> TAVERN = ModRegistry.sound("ambience.tavern");

    /** Cut from the seagull recording ({@code ambience/seagull_cry_<n>}). */
    public static final int SEAGULL_CRIES = 4;

    private static final Map<VoiceSet, Map<Voice, RegistryEntry<SoundEvent, SoundEvent>>> VOICES = new EnumMap<>(VoiceSet.class);
    private static final Map<WorkSound, RegistryEntry<SoundEvent, SoundEvent>> WORK = new EnumMap<>(WorkSound.class);

    static {
        for (VoiceSet set : VoiceSet.values()) {
            Map<Voice, RegistryEntry<SoundEvent, SoundEvent>> m = new EnumMap<>(Voice.class);
            for (Voice v : Voice.values()) m.put(v, ModRegistry.sound(eventPath(set, v)));
            VOICES.put(set, m);
        }
        for (WorkSound w : WorkSound.values()) WORK.put(w, ModRegistry.sound(eventPath(w)));
    }

    private VillageSounds() {
    }

    /** Loads the class so the entries above are registered. Called from {@code AudioModule.registerContent}. */
    public static void init() {
    }

    public static RegistryEntry<SoundEvent, SoundEvent> voice(VoiceSet set, Voice voice) {
        return VOICES.get(set).get(voice);
    }

    public static RegistryEntry<SoundEvent, SoundEvent> work(WorkSound work) {
        return WORK.get(work);
    }

    private static final Map<String, Boolean> HAS_FILES = new java.util.concurrent.ConcurrentHashMap<>();

    /** Whether the voice has at least one converted file in the mod (the server's jar holds the assets too). */
    public static boolean hasFiles(VoiceSet set, Voice voice) {
        return HAS_FILES.computeIfAbsent(eventPath(set, voice), k -> {
            for (int n = 1; n <= VARIANTS; n++) if (fileExists(file(set, voice, n))) return true;
            return false;
        });
    }

    /** Whether the work sound has at least one converted file. */
    public static boolean hasFiles(WorkSound work) {
        return HAS_FILES.computeIfAbsent(eventPath(work), k -> {
            for (int n = 1; n <= VARIANTS; n++) if (fileExists(file(work, n))) return true;
            return false;
        });
    }

    /** {@code villager.voice_a.hum}. */
    public static String eventPath(VoiceSet set, Voice voice) {
        return "villager." + set.id() + "." + voice.id();
    }

    /** {@code villager.work.hammer}. */
    public static String eventPath(WorkSound work) {
        return "villager.work." + work.id();
    }

    /** The sound file of variant {@code n} (1-based) of a voice: {@code pirates_n_ships:villager/voice_a/hum_1}. */
    public static String file(VoiceSet set, Voice voice, int n) {
        return Constants.MOD_ID + ":villager/" + set.id() + "/" + voice.id() + "_" + n;
    }

    /** The sound file of variant {@code n} of a work sound: {@code pirates_n_ships:villager/work/hammer_1}. */
    public static String file(WorkSound work, int n) {
        return Constants.MOD_ID + ":villager/work/" + work.id() + "_" + n;
    }

    // --- subtitles ----------------------------------------------------------------------------------------------

    public static String subtitle(String what) {
        return "subtitles." + Constants.MOD_ID + "." + what;
    }

    /** Subtitle key of a voice, the same for both sets ({@code subtitles.pirates_n_ships.villager.hum}). */
    public static String subtitle(Voice voice) {
        return subtitle("villager." + voice.id());
    }

    public static String subtitle(WorkSound work) {
        return subtitle("villager.work." + work.id());
    }

    /** Every subtitle key with its English text, in a stable order. */
    public static Map<String, String> subtitles() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put(subtitle("ambience.seagulls"), "Seagulls call");
        m.put(subtitle("ambience.seagull_cry"), "Seagull cries");
        m.put(subtitle("ambience.tavern"), "Tavern chatter");
        for (Voice v : Voice.values()) m.put(subtitle(v), v.subtitle());
        for (WorkSound w : WorkSound.values()) m.put(subtitle(w), w.subtitle());
        return m;
    }

    // --- datagen ------------------------------------------------------------------------------------------------

    static void gatherData(DataContributions data) {
        data.sounds(s -> sounds(s, VillageSounds::fileExists));
        data.lang(lang -> subtitles().forEach(lang::add));
    }

    /** Whether {@code name}'s {@code .ogg} is on the classpath (the committed resources while datagen runs). */
    static boolean fileExists(String name) {
        String path = "/assets/" + Constants.MOD_ID + "/sounds/" + name.substring(name.indexOf(':') + 1) + ".ogg";
        return VillageSounds.class.getResource(path) != null;
    }

    /** The sounds.json entries; {@code exists} says which voice and work variants have a file yet. */
    static void sounds(SoundEntries s, Predicate<String> exists) {
        s.event(SEAGULLS).subtitle(subtitle("ambience.seagulls")).sound(SoundEntries.file(Constants.MOD_ID + ":ambience/seagulls").stream());
        SoundEntries.Event cry = s.event(SEAGULL_CRY).subtitle(subtitle("ambience.seagull_cry"));
        for (int n = 1; n <= SEAGULL_CRIES; n++) cry.sound(SoundEntries.file(Constants.MOD_ID + ":ambience/seagull_cry_" + n));
        s.event(TAVERN).subtitle(subtitle("ambience.tavern")).sound(SoundEntries.file(Constants.MOD_ID + ":ambience/tavern").stream());
        for (VoiceSet set : VoiceSet.values()) {
            for (Voice v : Voice.values()) {
                List<String> files = new ArrayList<>();
                for (int n = 1; n <= VARIANTS; n++) if (exists.test(file(set, v, n))) files.add(file(set, v, n));
                entry(s, voice(set, v), subtitle(v), files);
            }
        }
        for (WorkSound w : WorkSound.values()) {
            List<String> files = new ArrayList<>();
            for (int n = 1; n <= VARIANTS; n++) if (exists.test(file(w, n))) files.add(file(w, n));
            entry(s, work(w), subtitle(w), files);
        }
    }

    /**
     * An event's entry with its converted files; none while no file exists yet (a sounds.json entry may not name a
     * missing file and may not be empty): the event is registered and silent, the client skips it without a sound or
     * a subtitle.
     */
    private static void entry(SoundEntries s, RegistryEntry<SoundEvent, SoundEvent> event, String subtitle, List<String> files) {
        if (files.isEmpty()) return;
        SoundEntries.Event e = s.event(event).subtitle(subtitle);
        for (String f : files) e.sound(SoundEntries.file(f));
    }

    /** Every event path of this class (tests). */
    public static List<String> eventPaths() {
        List<String> out = new ArrayList<>(List.of(SEAGULLS.id().getPath(), SEAGULL_CRY.id().getPath(), TAVERN.id().getPath()));
        for (VoiceSet set : VoiceSet.values()) for (Voice v : Voice.values()) out.add(eventPath(set, v));
        for (WorkSound w : WorkSound.values()) out.add(eventPath(w));
        return out;
    }
}
