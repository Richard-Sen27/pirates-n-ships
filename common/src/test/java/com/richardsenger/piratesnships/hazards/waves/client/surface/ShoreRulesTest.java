package com.richardsenger.piratesnships.hazards.waves.client.surface;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.richardsenger.piratesnships.hazards.waves.SeaState;
import java.util.List;
import org.junit.jupiter.api.Test;

/** WAV8: run-up, wet sand, break or lap, the waterline and the shore sounds' points and volumes. */
class ShoreRulesTest {

    @Test
    void runupShareFallsWithDistanceAndSlope() {
        assertEquals(1.0, ShoreRules.runupShare(0, 3, 0.0), 1e-12, "flat ground on the waterline: all of it");
        assertEquals(0.75, ShoreRules.runupShare(1, 3, 0.0), 1e-12);
        assertEquals(0.25, ShoreRules.runupShare(3, 3, 0.0), 1e-12, "the last row still gets a little");
        assertEquals(0.0, ShoreRules.runupShare(4, 3, 0.0), "beyond shore_runup_blocks");
        assertEquals(0.5, ShoreRules.runupShare(0, 3, 1.0), 1e-12, "a block of rise halves it");
        assertEquals(1.0, ShoreRules.runupShare(0, 3, -0.5), 1e-12, "ground below the water does not add");
        assertEquals(0.0, ShoreRules.runupShare(0, 0, 0.0), "off");
        double last = 2;
        for (int d = 0; d <= 3; d++) {
            double s = ShoreRules.runupShare(d, 3, 0.11);
            assertTrue(s < last);
            last = s;
        }
    }

    @Test
    void theWashRisesWithTheCrestAndDrainsInTheTrough() {
        // a vertex touching sand (fade 0): the crest washes up, the trough leaves it at the still level
        assertEquals(0.5 * 1.2 * 0.75, ShoreRules.vertexOffset(1.2, 0.0, 0.75, 0.5), 1e-12);
        assertEquals(0.0, ShoreRules.vertexOffset(-1.2, 0.0, 0.75, 0.5), 0.0);
        // in faded water the faded sea wins when it is higher
        assertEquals(1.0 * 0.6, ShoreRules.vertexOffset(1.0, 0.6, 1.0, 0.5), 1e-12);
        assertEquals(-1.0 * 0.6, ShoreRules.vertexOffset(-1.0, 0.6, 1.0, 0.5), 1e-12, "troughs as before");
        // continuous through zero
        assertEquals(0.0, ShoreRules.vertexOffset(0.0, 0.3, 1.0, 0.5), 0.0);
        assertEquals(ShoreRules.vertexOffset(1.0e-9, 0.3, 1.0, 0.5), ShoreRules.vertexOffset(-1.0e-9, 0.3, 1.0, 0.5), 1e-8);
    }

    @Test
    void wetSandFades() {
        assertEquals(1.0, ShoreRules.wetness(0.0, 60), 0.0);
        assertEquals(0.5, ShoreRules.wetness(30.0, 60), 1e-12);
        assertEquals(0.0, ShoreRules.wetness(60.0, 60), 0.0);
        assertEquals(0.0, ShoreRules.wetness(Double.NaN, 60), "never wet");
        assertEquals(0.0, ShoreRules.wetness(5.0, 0), "wet_fade_ticks 0: barely a tick");
        assertEquals(0.0, ShoreRules.whiteShare(0.3, 0.0));
        assertEquals(0.4, ShoreRules.whiteShare(0.3, 0.8), 1e-12);
        assertEquals(0.8, ShoreRules.whiteShare(3.0, 0.8), 1e-12);
    }

    @Test
    void roughAndStormSeasBreakCalmOnesLap() {
        double min = 0.4;
        for (SeaState s : SeaState.values()) {
            boolean rough = s == SeaState.ROUGH || s == SeaState.STORM;
            assertEquals(rough ? ShoreRules.ShoreEvent.BREAK : ShoreRules.ShoreEvent.NONE,
                    ShoreRules.event(s, 0.3, 0.5, min, true), s + ": a crest rising through the break height");
            assertEquals(ShoreRules.ShoreEvent.LAP, ShoreRules.event(s, 0.0, 0.05, min, true), s + ": a crest arriving laps");
            assertEquals(ShoreRules.ShoreEvent.NONE, ShoreRules.event(s, 0.0, 0.05, min, false), "shore_break off");
            assertEquals(ShoreRules.ShoreEvent.NONE, ShoreRules.event(s, 0.5, 0.3, min, true), "a falling wave");
            assertEquals(ShoreRules.ShoreEvent.NONE, ShoreRules.event(s, 0.6, 0.7, min, true), "already up: once per crest");
        }
        assertTrue(ShoreRules.breaks(SeaState.STORM));
        assertFalse(ShoreRules.breaks(SeaState.MODERATE));
    }

    @Test
    void lapAndSurfCrossFadeWithTheSeaState() {
        assertEquals(1.0, ShoreRules.lapWeight(SeaState.CALM));
        assertEquals(0.0, ShoreRules.surfWeight(SeaState.CALM));
        assertEquals(0.0, ShoreRules.lapWeight(SeaState.STORM));
        assertEquals(1.0, ShoreRules.surfWeight(SeaState.STORM));
        double lastLap = 2, lastSurf = -1;
        for (SeaState s : SeaState.values()) {
            assertTrue(ShoreRules.lapWeight(s) <= lastLap);
            assertTrue(ShoreRules.surfWeight(s) >= lastSurf);
            lastLap = ShoreRules.lapWeight(s);
            lastSurf = ShoreRules.surfWeight(s);
        }
        assertEquals(1.0, ShoreRules.distanceGain(0.0));
        assertEquals(0.25, ShoreRules.distanceGain(24.0), 1e-12);
        assertEquals(0.0, ShoreRules.distanceGain(48.0));
        assertEquals(0.0, ShoreRules.distanceGain(90.0));
        assertEquals(0.3, ShoreRules.approach(0.2, 0.5, 0.1), 1e-12);
        assertEquals(0.5, ShoreRules.approach(0.45, 0.5, 0.1), 0.0);
        assertEquals(0.1, ShoreRules.approach(0.2, 0.0, 0.1), 1e-12);
    }

    @Test
    void theWaterlineRunsAlongTheBeachNotRoundAPost() {
        ColumnGrid g = ObstacleRuleTest.picture(8,
                "~~~~####",
                "~~~~####",
                "~#~~####",
                "~~~~####",
                "~~~~####",
                "~~~~####",
                "~~~~####",
                "~~~~####");
        g.set(7, 7, 0);
        List<ShoreLine.Point> line = ShoreLine.find(g, 0, 0, 8, 8, 2, (x, z) -> z == 5);
        assertEquals(8, line.size(), "one point per row of beach, none round the post: " + line);
        for (ShoreLine.Point p : line) {
            assertEquals(3, p.x());
            assertEquals(1.0, p.dirX(), 1e-12, "toward the land");
            assertEquals(0.0, p.dirZ(), 1e-12);
            assertEquals(p.z() == 5, p.wall());
        }
    }

    @Test
    void aCornerPointsDiagonally() {
        ColumnGrid g = ObstacleRuleTest.picture(8,
                "~~~~~###",
                "~~~~~###",
                "~~~~~###",
                "~~~~~###",
                "~~~~~###",
                "########",
                "########",
                "########");
        List<ShoreLine.Point> line = ShoreLine.find(g, 0, 0, 8, 8, 2, (x, z) -> false);
        ShoreLine.Point corner = line.stream().filter(p -> p.x() == 4 && p.z() == 4).findFirst().orElseThrow();
        // the inner corner: land east (5, 4) and south (4, 5)
        assertEquals(Math.sqrt(0.5), corner.dirX(), 1e-12);
        assertEquals(Math.sqrt(0.5), corner.dirZ(), 1e-12);
    }

    @Test
    void nearestPointsSpreadAlongTheShore() {
        List<ShoreLine.Point> pts = new java.util.ArrayList<>();
        for (int z = -60; z <= 60; z++) {
            pts.add(new ShoreLine.Point(10, z, 1, 0, false));
        }
        List<ShoreLine.Point> picked = ShoreLine.nearest(pts, 0.5, 0.5, 4, 48, 8);
        assertEquals(4, picked.size());
        assertEquals(0, picked.get(0).z(), "the nearest first");
        for (int i = 0; i < picked.size(); i++) {
            for (int j = 0; j < i; j++) {
                assertTrue(Math.abs(picked.get(i).z() - picked.get(j).z()) >= 8, "at least eight blocks apart");
            }
            assertTrue(Math.sqrt(picked.get(i).distanceSq(0.5, 0.5)) <= 48);
        }
        assertTrue(ShoreLine.nearest(pts, 200, 0, 4, 48, 8).isEmpty(), "nothing within 48 blocks");
    }

    @Test
    void wetBandRemembersAndForgets() {
        WetBand wet = new WetBand();
        assertTrue(Double.isNaN(wet.since(1, 2, 100)));
        wet.cover(1, 2, 100);
        wet.cover(-5, 7, 150);
        assertEquals(20.0, wet.since(1, 2, 120), 0.0);
        wet.prune(150, 60);
        assertEquals(2, wet.size());
        wet.prune(200, 60);
        assertEquals(1, wet.size(), "the first is dry again");
        assertEquals(50.0, wet.since(-5, 7, 200), 0.0);
    }
}
