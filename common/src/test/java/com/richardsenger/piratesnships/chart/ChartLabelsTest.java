package com.richardsenger.piratesnships.chart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.richardsenger.piratesnships.chart.data.CellClass;
import org.junit.jupiter.api.Test;

class ChartLabelsTest {

    @Test
    void lightGroundGetsDarkInkAndCreamHalo() {
        for (CellClass c : new CellClass[] {CellClass.UNKNOWN, CellClass.BEACH, CellClass.SNOW_ICE, CellClass.SHALLOW_WATER}) {
            ChartLabels.Style s = ChartLabels.pick(ChartLabels.ground(c), true);
            assertEquals(ChartLabels.DARK, s.ink(), c.name());
            assertEquals(ChartLabels.CREAM, s.halo(), c.name());
        }
    }

    @Test
    void darkGroundGetsCreamInkAndDarkHalo() {
        ChartLabels.Style s = ChartLabels.pick(0xFF1E3A5A, true);
        assertEquals(ChartLabels.CREAM, s.ink());
        assertEquals(ChartLabels.DARK, s.halo());
        assertEquals(ChartLabels.CREAM, ChartLabels.pick(0xFF000000, true).ink());
    }

    @Test
    void chosenInkReachesTheContrastWheneverAPairCan() {
        for (int v = 0; v < 256; v += 5) {
            int ground = 0xFF000000 | v << 16 | (v * 7 % 256) << 8 | (255 - v);
            ChartLabels.Style s = ChartLabels.pick(ground, true);
            double best = Math.max(ChartLabels.contrast(ChartLabels.DARK, ground), ChartLabels.contrast(ChartLabels.CREAM, ground));
            double got = ChartLabels.contrast(s.ink(), ground);
            assertTrue(got >= Math.min(ChartLabels.MIN_CONTRAST, best) - 1e-9, "ground " + Integer.toHexString(ground));
        }
    }

    @Test
    void midToneUsesTheBetterPairWhenNeitherReaches() {
        int mid = 0xFF7A7A7A;
        ChartLabels.Style s = ChartLabels.pick(mid, true);
        double dark = ChartLabels.contrast(ChartLabels.DARK, mid);
        double cream = ChartLabels.contrast(ChartLabels.CREAM, mid);
        assertEquals(dark >= cream ? ChartLabels.DARK : ChartLabels.CREAM, s.ink());
    }

    @Test
    void haloOffLeavesNoHalo() {
        assertEquals(0, ChartLabels.pick(0xFF1E3A5A, false).halo());
        assertEquals(0, ChartLabels.pick(ChartLabels.ground(CellClass.LAND), false).halo());
    }

    @Test
    void everyGroundHasReadableInk() {
        for (CellClass c : CellClass.values()) {
            int g = ChartLabels.ground(c);
            assertTrue(ChartLabels.contrast(ChartLabels.pick(g, true).ink(), g) >= ChartLabels.MIN_CONTRAST, c.name());
        }
    }
}
