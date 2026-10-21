package com.richardsenger.piratesnships.mob.seagull;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.datagen.DataContributions;
import com.richardsenger.piratesnships.core.datagen.SoundEntries;
import com.richardsenger.piratesnships.core.registry.ModRegistry;
import com.richardsenger.piratesnships.platform.registry.RegistryEntry;
import net.minecraft.sounds.SoundEvent;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The seagull's sound events (MOB8): {@code seagull.call}, a single cry played from the bird (the four cries cut from
 * the coast recording, AUD2's {@code ambience.seagull_cry} files), and {@code seagull.flock}, the soft near-field
 * layer of a flock around the listener (AUD2's 30 s gull loop, streamed). Both are played on the client
 * ({@code mob.seagull.client.SeagullVoices}) so the player's own gull volume and the ambience mix apply.
 */
public final class SeagullSounds {

    public static final RegistryEntry<SoundEvent, SoundEvent> CALL = ModRegistry.sound("seagull.call");
    public static final RegistryEntry<SoundEvent, SoundEvent> FLOCK = ModRegistry.sound("seagull.flock");

    /** The cries cut from the seagull recording ({@code ambience/seagull_cry_<n>}). */
    public static final int CRIES = 4;
    public static final String CALL_SUBTITLE = "subtitles." + Constants.MOD_ID + ".seagull.call";
    public static final String FLOCK_SUBTITLE = "subtitles." + Constants.MOD_ID + ".seagull.flock";

    private SeagullSounds() {
    }

    /** Loads the class so the entries above are registered. */
    public static void init() {
    }

    public static Map<String, String> subtitles() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put(CALL_SUBTITLE, "Seagull cries");
        m.put(FLOCK_SUBTITLE, "Seagulls call");
        return m;
    }

    public static void gatherData(DataContributions data) {
        data.sounds(SeagullSounds::sounds);
        data.lang(lang -> subtitles().forEach(lang::add));
    }

    static void sounds(SoundEntries s) {
        SoundEntries.Event call = s.event(CALL).subtitle(CALL_SUBTITLE);
        for (int n = 1; n <= CRIES; n++) call.sound(SoundEntries.file(Constants.MOD_ID + ":ambience/seagull_cry_" + n));
        s.event(FLOCK).subtitle(FLOCK_SUBTITLE).sound(SoundEntries.file(Constants.MOD_ID + ":ambience/seagulls").stream());
    }
}
