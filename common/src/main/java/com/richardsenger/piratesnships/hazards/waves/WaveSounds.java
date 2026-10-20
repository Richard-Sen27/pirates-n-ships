package com.richardsenger.piratesnships.hazards.waves;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.datagen.LangBuilder;
import com.richardsenger.piratesnships.core.datagen.SoundEntries;
import com.richardsenger.piratesnships.core.registry.ModRegistry;
import com.richardsenger.piratesnships.platform.registry.RegistryEntry;
import java.util.List;
import net.minecraft.sounds.SoundEvent;

/**
 * The shore's sound events (WAV8, docs/design.md §5.4; played on the client by
 * {@code hazards.waves.client.surface.ShoreEffects}). Files from {@code tools/sounds/manifest.json} through
 * {@code tools/convert_sounds.py}:
 * <ul>
 *   <li>{@code shore.lap}: a 32 s seamless loop cut from Pixabay 404144 ("Beach 02", stereogenicstudio);</li>
 *   <li>{@code shore.surf} (a loop of heavy surf) and {@code shore.break} (single breaking waves): marked
 *       {@code pending} in the manifest until the human downloads them. Until their files exist the events are
 *       registered without a {@code sounds.json} entry, so they stay silent: the client checks that an event has
 *       sounds before it plays it. Once converted, list the files in {@link #SURF_SOUNDS} and {@link #BREAK_SOUNDS}.</li>
 * </ul>
 */
public final class WaveSounds {

    public static final RegistryEntry<SoundEvent, SoundEvent> SHORE_LAP = ModRegistry.sound("shore.lap");
    public static final RegistryEntry<SoundEvent, SoundEvent> SHORE_SURF = ModRegistry.sound("shore.surf");
    public static final RegistryEntry<SoundEvent, SoundEvent> SHORE_BREAK = ModRegistry.sound("shore.break");

    static final List<String> LAP_SOUNDS = List.of(Constants.MOD_ID + ":ambient/shore_lap");
    /** Empty until the surf loop is downloaded and converted (see the class comment). */
    static final List<String> SURF_SOUNDS = List.of();
    /** Empty until the breaking waves are downloaded and converted. */
    static final List<String> BREAK_SOUNDS = List.of();

    static final String LAP_SUBTITLE = "subtitles." + Constants.MOD_ID + ".shore.lap";
    static final String SURF_SUBTITLE = "subtitles." + Constants.MOD_ID + ".shore.surf";
    static final String BREAK_SUBTITLE = "subtitles." + Constants.MOD_ID + ".shore.break";

    private WaveSounds() {
    }

    /** Loads the class so the entries above are registered. */
    static void init() {
    }

    /** The {@code sounds.json} entries of the events whose files exist. */
    public static void sounds(SoundEntries s) {
        entry(s, SHORE_LAP, LAP_SUBTITLE, LAP_SOUNDS);
        entry(s, SHORE_SURF, SURF_SUBTITLE, SURF_SOUNDS);
        entry(s, SHORE_BREAK, BREAK_SUBTITLE, BREAK_SOUNDS);
    }

    private static void entry(SoundEntries s, RegistryEntry<SoundEvent, SoundEvent> event, String subtitle, List<String> files) {
        if (files.isEmpty()) {
            return;
        }
        SoundEntries.Event e = s.event(event).subtitle(subtitle);
        for (String f : files) e.sound(SoundEntries.file(f));
    }

    static void lang(LangBuilder lang) {
        lang.add(LAP_SUBTITLE, "Waves lap at the shore")
                .add(SURF_SUBTITLE, "Surf roars")
                .add(BREAK_SUBTITLE, "Wave breaks");
    }
}
