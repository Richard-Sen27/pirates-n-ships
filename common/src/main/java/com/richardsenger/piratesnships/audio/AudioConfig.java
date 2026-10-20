package com.richardsenger.piratesnships.audio;

import com.richardsenger.piratesnships.audio.music.MusicSelector;
import com.richardsenger.piratesnships.core.config.ConfigSection;
import com.richardsenger.piratesnships.core.config.ConfigValue;
import com.richardsenger.piratesnships.core.config.ModConfigs;

/**
 * Client config section {@code audio} (docs/design.md §17, group "Audio"; §16), declared by {@link AudioModule}.
 * The music values are read by {@code audio.music.SeaMusic} through {@link #musicSettings()}. {@code ambience_volume}
 * is not read yet: the hull creak is played by the server through vanilla's {@code playSound}, so it follows the
 * player's "Blocks" volume slider; the ambience volume needs client-side sound playback (later).
 */
public final class AudioConfig {

    private static final ConfigSection S = ModConfigs.client("audio", "Sea music and ambience");

    public static final ConfigValue<Boolean> MUSIC_ENABLED = S.bool("music_enabled", true,
            "Play the mod's sea, shanty, battle and harbor music. Off = only vanilla music plays");
    public static final ConfigValue<Double> MUSIC_VOLUME = S.doubleRange("music_volume", 1.0, 0.0, 1.0,
            "Volume of the mod's music, on top of the game's music volume slider (0 to 1)");
    public static final ConfigValue<Boolean> SHANTIES_ABOARD = S.bool("shanties_aboard", true,
            "Aboard a ship the shanties play. Off = the ambient sea music plays aboard too");
    public static final ConfigValue<Integer> MIN_GAP_SECONDS = S.intRange("min_gap_seconds", 120, 0, 3600,
            "Shortest silence between two of the mod's music tracks, in seconds");
    public static final ConfigValue<Integer> MAX_GAP_SECONDS = S.intRange("max_gap_seconds", 300, 0, 3600,
            "Longest silence between two of the mod's music tracks, in seconds (raised to min_gap_seconds if lower)");
    public static final ConfigValue<Double> AMBIENCE_VOLUME = S.doubleRange("ambience_volume", 1.0, 0.0, 1.0,
            "Volume of the mod's sea ambience such as creaking hulls, wind and waves (0 to 1)");

    // AUD2: the coast's gulls and the tavern's murmur (client side; audio.ambience.SeagullRules, TavernRoom)
    private static final ConfigSection AMBIENCE = S.section("ambience", "Seagulls on the coast and the murmur of the tavern");

    public static final ConfigValue<Boolean> SEAGULLS = AMBIENCE.bool("seagulls", true,
            "By day gulls call over the water near ports, around a ship at sea and near wrecks (quiet in rain, silent in "
                    + "storms and at night)");
    public static final ConfigValue<Double> SEAGULL_VOLUME = AMBIENCE.doubleRange("seagull_volume", 0.35, 0.0, 1.0,
            "Volume of the gulls (0 to 1), on top of the ambience volume and the game's ambient slider");
    public static final ConfigValue<Integer> SEAGULL_RANGE = AMBIENCE.intRange("seagull_range", 48, 8,
            com.richardsenger.piratesnships.audio.ambience.SeagullRules.MAX_RANGE,
            "How far from the open sea the gulls are still heard, in blocks");
    public static final ConfigValue<Boolean> TAVERN = AMBIENCE.bool("tavern", true,
            "Inside a village tavern or inn the guests' chatter and laughter play while villagers are in (muffled just "
                    + "outside the door)");
    public static final ConfigValue<Double> TAVERN_VOLUME = AMBIENCE.doubleRange("tavern_volume", 1.0, 0.0, 1.0,
            "Volume of the tavern chatter (0 to 1), on top of the ambience volume and the game's ambient slider");
    public static final ConfigValue<Integer> TAVERN_MIN_RESIDENTS = AMBIENCE.intRange("tavern_min_residents", 1, 0, 16,
            "Villagers that must be inside a tavern for its chatter to play (0 = it plays even when empty)");

    private AudioConfig() {
    }

    /** Loads the class so the values above are declared in time. Called from {@code registerConfig()}. */
    public static void init() {
    }

    /** Current music settings from the client config. */
    public static MusicSelector.Settings musicSettings() {
        return new MusicSelector.Settings(MUSIC_ENABLED.get(), SHANTIES_ABOARD.get(), MIN_GAP_SECONDS.get(), MAX_GAP_SECONDS.get());
    }
}
