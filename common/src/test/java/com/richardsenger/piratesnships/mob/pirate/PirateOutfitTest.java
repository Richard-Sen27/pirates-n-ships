package com.richardsenger.piratesnships.mob.pirate;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * MOB6: a hired pirate's outfit is its kind's sheet name. Every kind's name resolves back to the kind (the crew model
 * picks the pirate geometry on that), to a sheet file and to a bone set that exists in {@code geo/pirate.geo.json}.
 */
class PirateOutfitTest {

    private static final Path ASSETS = Path.of("src/main/resources/assets/pirates_n_ships");

    @Test
    void everyKindsOutfitNameResolvesToTheKind() {
        for (PirateKind k : PirateKind.values()) {
            assertEquals(k, PirateKind.byTexture(k.textureName()).orElseThrow(), k + " by its sheet name");
        }
        assertEquals(PirateKind.CUTTHROAT, PirateKind.byTexture("pirate_cutthroat").orElseThrow());
    }

    @Test
    void otherLooksAreNotPirates() {
        for (String name : new String[]{"", "sailor_2", "villager_cooper_1", "dockhand", "pirate_captain", "pirate_nobody", "crew_member"}) {
            assertFalse(PirateKind.byTexture(name).isPresent(), name);
        }
        assertFalse(PirateKind.byTexture(null).isPresent());
    }

    @Test
    void everyKindsSheetExistsAndItsBonesAreInTheGeometry() throws IOException {
        String geo = Files.readString(ASSETS.resolve("geo/pirate.geo.json"), StandardCharsets.UTF_8);
        for (PirateKind k : PirateKind.values()) {
            assertTrue(Files.exists(ASSETS.resolve("textures/entity/" + k.textureName() + ".png")), k + " has its sheet");
            assertFalse(k.bones().isEmpty(), k + " shows at least one bone");
            for (String bone : k.bones()) {
                assertTrue(PirateKind.Bones.ALL.contains(bone), bone + " is an optional bone");
                assertTrue(geo.contains("\"" + bone + "\""), bone + " is in the pirate geometry");
            }
        }
    }
}
