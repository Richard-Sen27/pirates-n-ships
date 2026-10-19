package com.richardsenger.piratesnships.worldsim.voyage;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SHIP4a: an NPC voyage's ship drawn by class weights ({@link TemplateWeights}). */
class TemplateWeightsTest {

    private static final ResourceLocation SLOOP = ResourceLocation.parse("pirates_n_ships:navy_sloop_armed");
    private static final ResourceLocation BRIG = ResourceLocation.parse("pirates_n_ships:navy_brig_armed");
    private static final ResourceLocation CUTTER = ResourceLocation.parse("pirates_n_ships:navy_cutter_armed");
    private static final ResourceLocation OTHER = ResourceLocation.parse("example:galleon");
    private static final List<ResourceLocation> NAVY = List.of(SLOOP, BRIG, CUTTER);
    private static final TemplateWeights.Weights DEFAULTS = new TemplateWeights.Weights(2, 2, 1);

    @Test
    void theClassComesFromThePath() {
        assertEquals(TemplateWeights.Kind.SLOOP, TemplateWeights.Kind.of(SLOOP));
        assertEquals(TemplateWeights.Kind.BRIG, TemplateWeights.Kind.of(BRIG));
        assertEquals(TemplateWeights.Kind.CUTTER, TemplateWeights.Kind.of(CUTTER));
        assertEquals(TemplateWeights.Kind.CUTTER, TemplateWeights.Kind.of(ResourceLocation.parse("pirates_n_ships:pirate_cutter_armed")));
        assertEquals(TemplateWeights.Kind.SLOOP, TemplateWeights.Kind.of(OTHER), "a datapack's own ship weighs as a sloop");
    }

    /** The defaults: the sloop and the brig as likely as each other (as before SHIP4a), the cutter half as likely. */
    @Test
    void theDefaultsDrawTheCutterHalfAsOftenAsEachOfTheOthers() {
        assertArrayEquals(new double[] {0.4, 0.4, 0.2}, TemplateWeights.chances(NAVY, DEFAULTS), 1e-12);
        int[] hits = new int[3];
        for (int i = 0; i < 1000; i++) hits[TemplateWeights.pick(NAVY, DEFAULTS, (i + 0.5) / 1000.0)]++;
        assertArrayEquals(new int[] {400, 400, 200}, hits);
    }

    @Test
    void aZeroWeightIsNeverDrawnAndTheOnlyWeightAlways() {
        TemplateWeights.Weights onlyCutter = new TemplateWeights.Weights(0, 0, 1);
        for (int i = 0; i < 100; i++) assertEquals(2, TemplateWeights.pick(NAVY, onlyCutter, i / 100.0));
        assertEquals(2, TemplateWeights.pick(NAVY, onlyCutter, 1.0), "a roll at the top");
        TemplateWeights.Weights noCutter = new TemplateWeights.Weights(1, 1, 0);
        for (int i = 0; i < 100; i++) assertTrue(TemplateWeights.pick(NAVY, noCutter, i / 100.0) < 2);
    }

    @Test
    void allZeroFallsBackToAnEvenDrawAndAnEmptyListToNone() {
        TemplateWeights.Weights none = new TemplateWeights.Weights(0, 0, 0);
        assertArrayEquals(new double[] {1.0 / 3, 1.0 / 3, 1.0 / 3}, TemplateWeights.chances(NAVY, none), 1e-12);
        assertEquals(0, TemplateWeights.pick(NAVY, none, 0.1));
        assertEquals(1, TemplateWeights.pick(NAVY, none, 0.5));
        assertEquals(2, TemplateWeights.pick(NAVY, none, 0.9));
        assertEquals(-1, TemplateWeights.pick(List.of(), DEFAULTS, 0.5));
        assertEquals(0, new TemplateWeights.Weights(-3, 1, 1).of(SLOOP), "a negative weight counts as 0");
    }

    @Test
    void evenWeightsKeepTheOldEvenDraw() {
        List<ResourceLocation> two = List.of(SLOOP, BRIG);
        assertEquals(0, TemplateWeights.pick(two, TemplateWeights.Weights.EVEN, 0.49));
        assertEquals(1, TemplateWeights.pick(two, TemplateWeights.Weights.EVEN, 0.51));
        // a list naming the same class twice weighs each entry on its own
        assertArrayEquals(new double[] {0.4, 0.2, 0.4}, TemplateWeights.chances(List.of(SLOOP, CUTTER, OTHER),
                new TemplateWeights.Weights(2, 0, 1)), 1e-12);
    }
}
