package com.richardsenger.piratesnships.mob.sailor;

import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** MOB5: the pure arming and look rolls, and the painted sheets of the looks. */
class SailorArmingTest {

    private static final int N = 20000;
    private static final Path TEXTURES = Path.of("src/main/resources/assets/pirates_n_ships/textures/entity");

    private static Map<SailorArming, Integer> count(java.util.function.Function<RandomSource, SailorArming> roll) {
        RandomSource random = RandomSource.create(42);
        Map<SailorArming, Integer> n = new EnumMap<>(SailorArming.class);
        for (int i = 0; i < N; i++) n.merge(roll.apply(random), 1, Integer::sum);
        return n;
    }

    @Test
    void rollArmsTheConfiguredFraction() {
        Map<SailorArming, Integer> n = count(r -> SailorArming.roll(r, 0.25, 0.3));
        double armed = (N - n.getOrDefault(SailorArming.UNARMED, 0)) / (double) N;
        assertEquals(0.25, armed, 0.02, "armed share");
        double muskets = n.getOrDefault(SailorArming.MUSKET, 0) / (double) (N - n.get(SailorArming.UNARMED));
        assertEquals(0.3, muskets, 0.03, "musket share among the armed");
    }

    @Test
    void rollWithFractionZeroOrOneIsFixed() {
        assertEquals(Map.of(SailorArming.UNARMED, N), count(r -> SailorArming.roll(r, 0.0, 0.5)), "disabled");
        Map<SailorArming, Integer> all = count(r -> SailorArming.roll(r, 1.0, 0.0));
        assertEquals(Map.of(SailorArming.CUTLASS, N), all, "all armed, no muskets");
        assertEquals(Map.of(SailorArming.MUSKET, N), count(r -> SailorArming.roll(r, 1.0, 1.0)), "all muskets");
    }

    @Test
    void weightedFollowsTheWeights() {
        Map<SailorArming, Integer> n = count(r -> SailorArming.weighted(r, 3, 1, 0));
        assertEquals(0, n.getOrDefault(SailorArming.UNARMED, 0), "weight 0 never rolls");
        assertEquals(0.75, n.get(SailorArming.CUTLASS) / (double) N, 0.02);
        assertEquals(Map.of(SailorArming.CUTLASS, N), count(r -> SailorArming.weighted(r, 0, 0, 0)), "all zero: a cutlass");
        assertEquals(Map.of(SailorArming.UNARMED, N), count(r -> SailorArming.weighted(r, 0, 0, 5)));
    }

    @Test
    void codesAndIdsRoundTrip() {
        for (SailorArming a : SailorArming.values()) {
            assertEquals(a, SailorArming.byCode(a.code()));
            assertEquals(a, SailorArming.byId(a.id()).orElseThrow());
        }
        assertEquals(null, SailorArming.byCode(SailorArming.UNSET));
        assertTrue(SailorArming.byId("pistol").isEmpty(), "no pistol before MOB4");
    }

    @Test
    void looksMapToSheetsAndBack() {
        assertEquals("sailor", SailorLooks.texture(0));
        assertEquals("sailor_3", SailorLooks.texture(3));
        assertEquals("sailor", SailorLooks.texture(-1), "unset reads as look 0");
        for (int i = 0; i < SailorLooks.COUNT; i++) assertEquals(i, SailorLooks.ofTexture(SailorLooks.texture(i)).orElseThrow());
        assertTrue(SailorLooks.ofTexture("villager_fishwife").isEmpty());
        assertTrue(SailorLooks.ofTexture("sailor_9").isEmpty());
        assertTrue(SailorLooks.ofTexture("sailor_x").isEmpty());
        RandomSource random = RandomSource.create(7);
        for (int i = 0; i < 100; i++) assertEquals(0, SailorLooks.roll(random, false), "looks off: look 0");
        boolean[] seen = new boolean[SailorLooks.COUNT];
        for (int i = 0; i < 1000; i++) seen[SailorLooks.roll(random, true)] = true;
        for (boolean b : seen) assertTrue(b, "every look is rolled");
    }

    @Test
    void everyLookHasA64x64Sheet() throws IOException {
        for (int i = 0; i < SailorLooks.COUNT; i++) {
            Path png = TEXTURES.resolve(SailorLooks.texture(i) + ".png");
            assertTrue(Files.isRegularFile(png), "missing " + png);
            BufferedImage img = ImageIO.read(png.toFile());
            assertNotNull(img, "unreadable " + png);
            assertEquals(64, img.getWidth(), png + " width");
            assertEquals(64, img.getHeight(), png + " height");
        }
    }
}
