package com.richardsenger.piratesnships.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.richardsenger.piratesnships.audio.AmbienceMix.Layer;
import com.richardsenger.piratesnships.mob.seagull.SeagullVoiceRules;
import org.junit.jupiter.api.Test;

class AmbienceMixTest {

    @Test
    void everyLayerHasAPositiveGain() {
        for (Layer l : Layer.values()) {
            assertTrue(AmbienceMix.gain(l) > 0 && AmbienceMix.gain(l) <= 1.0, l.name());
        }
    }

    @Test
    void applyScalesTheConfiguredValue() {
        assertEquals(0.8 * AmbienceMix.gain(Layer.FLOCK), AmbienceMix.apply(Layer.FLOCK, 0.8), 1e-12);
        assertEquals(0, AmbienceMix.apply(Layer.CRIES, 0), 1e-12);
    }

    @Test
    void recordingsAreLeveledGullLoopSixUnderLapCriesThreeUnderLoop() {
        // MOB8: the gull recording plays as the flock's murmur
        assertEquals(6.0, AmbienceMix.fileLufs(Layer.LAP) - AmbienceMix.fileLufs(Layer.FLOCK), 1e-9);
        assertEquals(3.0, AmbienceMix.fileLufs(Layer.FLOCK) - AmbienceMix.fileLufs(Layer.CRIES), 1e-9);
    }

    @Test
    void atTheWaterlineTheLapIsAtLeastSixDbOverTheLoudestGulls() {
        // the config defaults: gulls at 0.35 (MOB8: a cry right by its gull, a full flock around the listener), the lap
        // at 0.8 with full distance gain
        double gulls = AmbienceMix.levelDb(Layer.FLOCK, 0.35 * SeagullVoiceRules.flock(SeagullVoiceRules.FLOCK_FULL));
        double cries = AmbienceMix.levelDb(Layer.CRIES, 0.35 * SeagullVoiceRules.cry(0));
        double lap = AmbienceMix.levelDb(Layer.LAP, 0.8);
        assertTrue(lap - Math.max(gulls, cries) >= 6.0, "lap " + lap + " gulls " + gulls + " cries " + cries);
    }

    @Test
    void silentLayerHasNoLevel() {
        assertEquals(Double.NEGATIVE_INFINITY, AmbienceMix.levelDb(Layer.LAP, 0));
    }
}
