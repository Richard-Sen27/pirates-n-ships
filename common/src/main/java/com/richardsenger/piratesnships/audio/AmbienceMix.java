package com.richardsenger.piratesnships.audio;

import java.util.EnumMap;
import java.util.Map;

/**
 * The relation between the ambience layers (AUD3), pure and in one place. Each layer has a gain that is applied on top
 * of the player's config values ({@code seagull_volume}, {@code tavern_volume}, {@code shore_sound_volume}, ...), which
 * stay the player's knobs; and each layer has the loudness of its recording (LUFS, written down in
 * {@code docs/audit/sounds.md}), so the mix at any moment can be computed in dB and tested: at the waterline the shore
 * lap must read well above the gulls at their loudest.
 * <p>
 * The gull layers ({@link Layer#GULLS}, {@link Layer#CRIES}, {@link Layer#FLOCK}) are meant to be re-pointed later at
 * the sounds of real gull mobs: only their gain and file loudness change here.
 */
public final class AmbienceMix {

    /** The layers of the coast and village mix. */
    public enum Layer {
        /** The gull loop drifting around the listener. */
        GULLS,
        /** The single gull cries between the loop's calls. */
        CRIES,
        /** A near-field flock (gulls close by); no sound plays on it yet, its gain is reserved. */
        FLOCK,
        /** The tavern's chatter inside its room. */
        TAVERN,
        /** The lapping waves at the shore (calm and moderate seas). */
        LAP,
        /** The surf (rough and stormy seas). */
        SURF,
        /** A single breaking crest. */
        BREAK
    }

    private static final Map<Layer, Double> GAIN = new EnumMap<>(Layer.class);
    private static final Map<Layer, Double> FILE_LUFS = new EnumMap<>(Layer.class);

    static {
        // Gains on top of the config values. The recordings are already levelled against each other (below), so the
        // table only trims; 1 leaves a layer as its config says.
        GAIN.put(Layer.GULLS, 1.0);
        GAIN.put(Layer.CRIES, 1.0);
        GAIN.put(Layer.FLOCK, 0.8);
        GAIN.put(Layer.TAVERN, 1.0);
        GAIN.put(Layer.LAP, 1.0);
        GAIN.put(Layer.SURF, 1.0);
        GAIN.put(Layer.BREAK, 1.0);
        // Integrated loudness of the recordings (tools/sounds): the lap at the effects target, the gull loop 6 dB under
        // it, the cries 3 dB under the loop. The surf, break and flock recordings are not measured here.
        FILE_LUFS.put(Layer.GULLS, -22.0);
        FILE_LUFS.put(Layer.CRIES, -25.0);
        FILE_LUFS.put(Layer.TAVERN, -16.1);
        FILE_LUFS.put(Layer.LAP, -16.0);
    }

    private AmbienceMix() {
    }

    /** The layer's gain from the mix table, applied on top of its config value. */
    public static double gain(Layer layer) {
        return GAIN.get(layer);
    }

    /** {@code configured} (the player's value) times the layer's gain. */
    public static double apply(Layer layer, double configured) {
        return configured * gain(layer);
    }

    /** The recording's integrated loudness in LUFS, or {@link Double#NaN} when it is not part of the measured mix. */
    public static double fileLufs(Layer layer) {
        return FILE_LUFS.getOrDefault(layer, Double.NaN);
    }

    /**
     * The level one layer reaches in the mix, in LUFS: the recording's loudness plus the dB of {@code volume} (a linear
     * Minecraft volume, the config values and the situation already multiplied in) times the layer's gain.
     */
    public static double levelDb(Layer layer, double volume) {
        double v = apply(layer, volume);
        return v <= 0 ? Double.NEGATIVE_INFINITY : fileLufs(layer) + 20 * Math.log10(v);
    }
}
