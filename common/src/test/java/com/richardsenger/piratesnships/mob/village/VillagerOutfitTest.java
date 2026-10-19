package com.richardsenger.piratesnships.mob.village;

import com.richardsenger.piratesnships.trade.stall.StallKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** LIFE1: the outfit follows the role, the role follows the building; every outfit has its painted sheet. */
class VillagerOutfitTest {

    private static final Path TEXTURES = Path.of("src/main/resources/assets/pirates_n_ships/textures/entity");

    @Test
    void theBuildingPicksTheRoleAndSoTheOutfit() {
        assertEquals(List.of(VillageRole.FISHWIFE, VillageRole.FISHERMAN), ResidentPosts.rolesOf("house_fisher"));
        assertEquals(List.of(VillageRole.VILLAGER), ResidentPosts.rolesOf("house_small"));
        assertEquals(List.of(VillageRole.NET_MENDER), ResidentPosts.rolesOf("net_loft"));
        assertEquals(List.of(VillageRole.DOCKHAND, VillageRole.COOPER), ResidentPosts.rolesOf("warehouse"));
        assertEquals(List.of(VillageRole.SHIPWRIGHT), ResidentPosts.rolesOf("slipway"));
        assertEquals(List.of(VillageRole.INNKEEPER, VillageRole.OLD_SALT), ResidentPosts.rolesOf("tavern"));
        assertEquals(List.of(VillageRole.INNKEEPER, VillageRole.SERVING_MAID), ResidentPosts.rolesOf("inn"));
        assertEquals(List.of(VillageRole.WASHERWOMAN), ResidentPosts.rolesOf("street_square_well"));
        assertEquals(List.of(VillageRole.LAMPLIGHTER), ResidentPosts.rolesOf("lighthouse"));
        assertEquals(List.of(VillageRole.VENDOR), ResidentPosts.rolesOf("fish_market"));
        assertEquals(List.of(VillageRole.VENDOR, VillageRole.VENDOR), ResidentPosts.rolesOf("street_square_market"));
        assertTrue(ResidentPosts.rolesOf("dock_head").isEmpty(), "the dock head keeps its harbor master only");
        assertEquals(List.of(VillageRole.CHAPLAIN), ResidentPosts.rolesOf("chapel"));
        assertEquals("villager_fishwife", VillagerOutfit.of(ResidentPosts.rolesOf("house_fisher").get(0)).texture());
    }

    @Test
    void everyRoleLivesSomewhere() {
        Set<VillageRole> placed = new HashSet<>();
        ResidentPosts.RESIDENTS.values().forEach(slots -> slots.forEach(s -> placed.add(s.role())));
        placed.add(VillageRole.CHILD); // the children live in the houses (CHILD_HOMES), not in a slot table
        assertEquals(Set.of(VillageRole.values()), placed);
        assertFalse(ResidentPosts.CHILD_HOMES.isEmpty());
        for (String house : ResidentPosts.CHILD_HOMES.keySet()) assertFalse(ResidentPosts.residentsOf(house).isEmpty(), house);
    }

    @Test
    void stallsSitWithTheirVendors() {
        assertEquals(StallKind.FISH, ResidentPosts.residentsOf("fish_market").get(0).stall());
        assertEquals(StallKind.PROVISIONS, ResidentPosts.residentsOf("street_square_market").get(0).stall());
        assertEquals(StallKind.CHANDLERY, ResidentPosts.residentsOf("street_square_market").get(1).stall());
        assertEquals(StallKind.SHIPWRIGHT, ResidentPosts.residentsOf("shipwright").get(0).stall());
        assertEquals(StallKind.SHIPWRIGHT, VillageRole.SHIPWRIGHT.defaultStall());
    }

    /** STR11: the town buildings' people and stalls. */
    @Test
    void theTownBuildingsHaveTheirPeople() {
        assertEquals(List.of(VillageRole.SMITH), ResidentPosts.rolesOf("smithy"));
        assertEquals(List.of(VillageRole.CLERK), ResidentPosts.rolesOf("customs_house"));
        assertTrue(ResidentPosts.residentsOf("customs_house").get(0).ownSeats(), "the clerk sits at his own desk first");
        assertEquals(List.of(VillageRole.DOCKHAND, VillageRole.COOPER), ResidentPosts.rolesOf("warehouse_large"));
        assertEquals(List.of(VillageRole.VILLAGER, VillageRole.VILLAGER, VillageRole.VILLAGER), ResidentPosts.rolesOf("row_houses"));
        assertEquals(3, ResidentPosts.bedsOf("row_houses").size(), "a bed in each of the row houses");
        assertEquals(List.of(VillageRole.VILLAGER), ResidentPosts.rolesOf("tower_house"));
        assertEquals(StallKind.CHANDLERY, ResidentPosts.residentsOf("chandlery").get(0).stall());
        assertEquals(StallKind.BAKERY, ResidentPosts.residentsOf("bakery").get(0).stall());
        assertEquals(StallKind.GREENGROCER, ResidentPosts.residentsOf("street_square_fountain").get(0).stall());
        assertEquals(StallKind.SPICES, ResidentPosts.residentsOf("street_square_fountain").get(1).stall());
        assertTrue(ResidentPosts.rolesOf("town_hall").isEmpty(), "the town hall has no resident");
        assertFalse(ResidentPosts.seatsOf("town_hall").isEmpty(), "its council chairs are seats");
        assertTrue(VillageRole.SMITH.isExtra() && VillageRole.CLERK.isExtra(), "STR11's roles follow extra_roles");
        assertTrue(VillageNames.mansRole(VillageRole.SMITH));
    }

    @ParameterizedTest
    @EnumSource(VillageRole.class)
    void everyOutfitHasItsOwnPaintedSheet(VillageRole role) throws IOException {
        VillagerOutfit outfit = VillagerOutfit.of(role);
        assertEquals(role, outfit.role());
        Set<String> sheets = new HashSet<>();
        for (int look = 0; look < VillagerOutfit.LOOKS; look++) {
            Path png = TEXTURES.resolve(outfit.texture(look) + ".png");
            assertTrue(Files.exists(png), "texture " + png);
            assertTrue(sheets.add(Files.readString(png, java.nio.charset.StandardCharsets.ISO_8859_1)), "look " + look + " differs: " + png);
            BufferedImage img = ImageIO.read(png.toFile());
            assertEquals(64, img.getWidth());
            assertEquals(64, img.getHeight());
        }
        assertEquals("sailor", VillagerOutfit.geometry());
    }

    @Test
    void looksNameTheirSheets() {
        assertEquals("villager_fishwife", VillagerOutfit.of(VillageRole.FISHWIFE).texture(0));
        assertEquals("villager_fishwife_2", VillagerOutfit.of(VillageRole.FISHWIFE).texture(2));
        assertEquals("villager_1", VillagerOutfit.of(VillageRole.VILLAGER).texture(1));
        assertEquals("villager_child_1", VillagerOutfit.of(VillageRole.CHILD).texture(1));
        assertEquals("villager_cooper", VillagerOutfit.of(VillageRole.COOPER).texture(VillagerOutfit.LOOKS), "out of range is look 0");
        assertEquals("villager_cooper", VillagerOutfit.of(VillageRole.COOPER).texture(-1));
    }

    @Test
    void theLookIsChosenFromTheSlotAndSpreads() {
        var home = new net.minecraft.core.BlockPos(10, 64, -20);
        assertEquals(VillagerLooks.choose("house_small@0,64,0#0", home), VillagerLooks.choose("house_small@0,64,0#0", home));
        int[] seen = new int[VillagerOutfit.LOOKS];
        for (int i = 0; i < 300; i++) {
            int look = VillagerLooks.choose("house_small@" + i * 17 + ",64," + i * 3 + "#0", home.offset(i * 17, 0, i * 3));
            assertTrue(look >= 0 && look < VillagerOutfit.LOOKS);
            seen[look]++;
        }
        for (int look = 0; look < VillagerOutfit.LOOKS; look++) assertTrue(seen[look] > 50, "look " + look + " is chosen: " + seen[look]);
        assertEquals(0, VillagerLooks.valid(7));
        assertEquals(2, VillagerLooks.valid(2));
    }

    @Test
    void theNewRolesAreMarked() {
        for (VillageRole r : VillageRole.values()) {
            assertEquals(r.isLife1(), !r.isExtra() && !r.isChild(), r + ": LIFE1, extra or child");
        }
        assertTrue(VillageRole.CHILD.isChild() && !VillageRole.CHILD.isExtra());
        assertTrue(VillageRole.FISHERMAN.isExtra());
    }

    @Test
    void outfitsDifferFromRoleToRole() {
        Set<String> textures = new HashSet<>();
        Set<List<String>> layers = new HashSet<>();
        for (VillageRole role : VillageRole.values()) {
            VillagerOutfit o = VillagerOutfit.of(role);
            assertTrue(textures.add(o.texture()), "texture of " + role);
            assertTrue(layers.add(List.of(o.hat(), o.coat(), o.clothing())), "layers of " + role);
            assertFalse(o.clothing().isBlank());
        }
        assertNotEquals(VillageRole.VILLAGER.textureName(), VillageRole.VENDOR.textureName());
        assertEquals("villager", VillageRole.VILLAGER.textureName());
    }

    @Test
    void rolesRoundTripTheirIds() {
        for (VillageRole r : VillageRole.values()) {
            assertEquals(r, VillageRole.byId(r.id()).orElseThrow());
            assertEquals(r, VillageRole.byOrdinal(r.ordinal()));
        }
        assertEquals(VillageRole.VILLAGER, VillageRole.byOrdinal(99));
    }

    @Test
    void namesAreStableAndFishwivesAreWomen() {
        assertEquals(VillageNames.name(VillageRole.DOCKHAND, 42), VillageNames.name(VillageRole.DOCKHAND, 42));
        for (long seed = 0; seed < 50; seed++) {
            String first = VillageNames.name(VillageRole.FISHWIFE, seed).split(" ")[0];
            assertTrue(VillageNames.WOMEN.contains(first), first);
            assertTrue(VillageNames.WOMEN.contains(VillageNames.name(VillageRole.WASHERWOMAN, seed).split(" ")[0]));
            assertTrue(VillageNames.WOMEN.contains(VillageNames.name(VillageRole.SERVING_MAID, seed).split(" ")[0]));
            assertTrue(VillageNames.MEN.contains(VillageNames.name(VillageRole.CHAPLAIN, seed).split(" ")[0]));
            assertTrue(VillageNames.MEN.contains(VillageNames.name(VillageRole.FISHERMAN, seed).split(" ")[0]));
        }
    }
}
