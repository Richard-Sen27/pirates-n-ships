package com.richardsenger.piratesnships.hazards.waves.client.surface;

import com.richardsenger.piratesnships.hazards.waves.SeaState;

/**
 * Pure rules of the sea at the shore (WAV8, docs/design.md §5.4 "The surface at obstacles, waves at the shore, the
 * shore's sounds"): how far a crest washes up the beach, how long the sand stays wet, when a crest breaks or laps, and
 * how loud the two shore sound layers are.
 *
 * <h2>Run-up</h2>
 * The surface runs on over the first {@code shore_runup_blocks} rows of sand ({@link SurfaceRules#runupDistance}) as a
 * wash sheet. A vertex of the near ring that touches such a column rises with the crest by {@link #vertexOffset}: the
 * unfaded wave times {@code shore_runup_strength} times {@link #runupShare} (falling off with the distance from the
 * waterline and the rise of the ground), never less than the faded sea; in a trough it drains back to the still level
 * and below the sand. Where a crest covered the sand, a darker wet band fades over {@code wet_fade_ticks}
 * ({@link #wetness}).
 *
 * <h2>Break and lap</h2>
 * Along the waterline, a crest arriving ({@link #event}: the wave rising through a level between two ticks) breaks in a
 * rough or stormy sea when it is at least {@code shore_break_min_height} high (foam, spray, splash-up at walls, the
 * sheet whitened) and laps otherwise (a thin foam line that runs up and back).
 *
 * <h2>Sound</h2>
 * Two loops at the nearest waterline points: the lap ({@link #lapWeight}) in calm and moderate seas, the surf
 * ({@link #surfWeight}) in rough and stormy ones, each fading with the distance ({@link #distanceGain}).
 */
public final class ShoreRules {

    /** The level a crest rises through to lap [blocks above the still level]. */
    public static final double LAP_LEVEL = 0.02;
    /** The sheet is drawn where it stands at least this far above the ground [blocks]. */
    public static final double MIN_SHEET = 0.03;
    /** Wash height at which the sheet of a breaking crest is fully whitened [blocks]. */
    public static final double WHITE_HEIGHT = 0.6;
    /** Farthest a shore sound is heard [blocks]. */
    public static final double SOUND_RANGE = 48.0;

    /** What a crest does when it reaches the waterline. */
    public enum ShoreEvent { NONE, LAP, BREAK }

    /**
     * The run-up of one frame's mesh.
     *
     * @param blocks       {@code shore_runup_blocks} (0: no run-up)
     * @param strength     {@code shore_runup_strength}: share of the open sea's crest that washes up at the waterline
     * @param maxRise      {@code runup_rise}: highest ground above the still level that carries the sheet [blocks]
     * @param wetFadeTicks {@code wet_fade_ticks}
     * @param time         client game time with the partial tick
     * @param whiten       how white a breaking crest's sheet gets (0..1; 0 in calm seas or with {@code shore_break} off)
     */
    public record Runup(int blocks, double strength, double maxRise, int wetFadeTicks, double time, double whiten) {

        public static final Runup OFF = new Runup(0, 0.0, 0.0, 1, 0.0, 0.0);

        public Runup {
            blocks = SurfaceRules.clampRunupBlocks(blocks);
            strength = Math.max(0.0, strength);
            wetFadeTicks = Math.max(1, wetFadeTicks);
            whiten = Math.max(0.0, Math.min(1.0, whiten));
        }

        public boolean on() {
            return blocks > 0 && strength > 0.0;
        }
    }

    private ShoreRules() {
    }

    /**
     * Share of the run-up a vertex {@code distance} blocks from the waterline gets (0: on the waterline) over ground
     * {@code rise} blocks above the still level: falls linearly over {@code blocks + 1} rows and with the slope
     * ({@code 1 / (1 + rise)}); 0 beyond {@code blocks}.
     */
    public static double runupShare(int distance, int blocks, double rise) {
        if (distance < 0 || distance > blocks || blocks <= 0) {
            return 0.0;
        }
        double reach = 1.0 - distance / (double) (blocks + 1);
        return reach / (1.0 + Math.max(0.0, rise));
    }

    /**
     * Height of a run-up vertex above the still level: the faded sea ({@code wave × fade}) plus, while the crest is up,
     * the wash ({@code wave × (strength × share − fade)}, never negative). So in a trough the vertex is the faded sea
     * (the still level on the sand) and on a crest the larger of the two.
     */
    public static double vertexOffset(double wave, double fade, double share, double strength) {
        double faded = wave * fade;
        return wave <= 0.0 ? faded : faded + wave * Math.max(0.0, strength * share - fade);
    }

    /** How wet the sand looks {@code sinceWet} ticks after a crest last covered it: 1 at once, 0 after {@code fadeTicks}. */
    public static double wetness(double sinceWet, int fadeTicks) {
        if (Double.isNaN(sinceWet) || sinceWet < 0.0) {
            return 0.0;
        }
        return Math.max(0.0, 1.0 - sinceWet / Math.max(1, fadeTicks));
    }

    /** Share of white in a sheet that stands {@code wash} blocks above the sand, with {@code whiten} of the frame. */
    public static double whiteShare(double wash, double whiten) {
        return whiten * Math.max(0.0, Math.min(1.0, wash / WHITE_HEIGHT));
    }

    /** Whether crests break at the shore in this sea state (rough and storm). */
    public static boolean breaks(SeaState state) {
        return state.compareTo(SeaState.ROUGH) >= 0;
    }

    /**
     * What the crest at a waterline point does between two ticks: the wave there rose from {@code before} to
     * {@code now} [blocks above the still level]. Nothing with {@code shore_break} off.
     */
    public static ShoreEvent event(SeaState state, double before, double now, double breakMinHeight, boolean enabled) {
        if (!enabled || !(now > before)) {
            return ShoreEvent.NONE;
        }
        if (breaks(state) && before < breakMinHeight && now >= breakMinHeight) {
            return ShoreEvent.BREAK;
        }
        if (before < LAP_LEVEL && now >= LAP_LEVEL) {
            return ShoreEvent.LAP;
        }
        return ShoreEvent.NONE;
    }

    /** Volume share of the lapping loop in this sea state. */
    public static double lapWeight(SeaState state) {
        return switch (state) {
            case CALM, MODERATE -> 1.0;
            case ROUGH -> 0.3;
            case STORM -> 0.0;
        };
    }

    /** Volume share of the surf loop in this sea state. */
    public static double surfWeight(SeaState state) {
        return switch (state) {
            case CALM -> 0.0;
            case MODERATE -> 0.15;
            case ROUGH -> 0.8;
            case STORM -> 1.0;
        };
    }

    /** Loudness share of a shore sound {@code distance} blocks away: 1 next to it, 0 at {@link #SOUND_RANGE}, quadratic. */
    public static double distanceGain(double distance) {
        double f = 1.0 - Math.max(0.0, distance) / SOUND_RANGE;
        return f <= 0.0 ? 0.0 : f * f;
    }

    /** Moves {@code value} toward {@code target} by at most {@code step} (the cross-fade of the shore sounds). */
    public static double approach(double value, double target, double step) {
        return value < target ? Math.min(target, value + step) : Math.max(target, value - step);
    }
}
