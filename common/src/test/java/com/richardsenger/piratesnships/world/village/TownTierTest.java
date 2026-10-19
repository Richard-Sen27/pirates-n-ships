package com.richardsenger.piratesnships.world.village;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** STR11: the town tier's rule and its JSON (art/README.md "A town tier (STR11)"). */
class TownTierTest {

    @org.junit.jupiter.api.BeforeAll
    static void setUp() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test
    void aTownNeedsTheScoreAndTheShare() {
        assertTrue(TownTier.qualifies(0.6, 70, 100, 0.6, 0.7), "both at the limit");
        assertTrue(TownTier.qualifies(0.9, 45, 50, 0.6, 0.7));
        assertFalse(TownTier.qualifies(0.59, 100, 100, 0.6, 0.7), "a poor site stays a village");
        assertFalse(TownTier.qualifies(0.95, 69, 100, 0.6, 0.7), "a town that keeps too little is planned as a village");
        assertFalse(TownTier.qualifies(1.0, 0, 0, 0.6, 0.7), "nothing planned");
        assertTrue(TownTier.eligible(0.6, 0.6));
        assertFalse(TownTier.eligible(0.3, 0.6));
    }

    @Test
    void theStructureNamesTheTownsPools() {
        JsonObject json = VillageData.town();
        TownTier tier = TownTier.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(VillageData.TOWN_SIZE, tier.size());
        assertTrue(tier.size() > VillageData.SIZE, "a town is deeper than a village");
        assertTrue(tier.maxDistanceFromCenter() > VillageData.MAX_DISTANCE_FROM_CENTER, "and reaches farther");
        assertEquals(Map.of(VillageKeys.BUILDINGS, VillageKeys.TOWN_BUILDINGS, VillageKeys.STREETS, VillageKeys.TOWN_STREETS,
                VillageKeys.STREETHEADS, VillageKeys.TOWN_STREETHEADS), tier.aliases());
        assertEquals(VillageKeys.TOWN_BUILDINGS, tier.lookup().lookup(VillageKeys.BUILDINGS));
        assertEquals(VillageKeys.DECORATIONS, tier.lookup().lookup(VillageKeys.DECORATIONS), "the rest stays");
        assertEquals(tier, TownTier.CODEC.parse(JsonOps.INSTANCE, TownTier.CODEC.encodeStart(JsonOps.INSTANCE, tier).getOrThrow())
                .getOrThrow(), "round trip");
    }

    /** A town planned off the chunk's middle reaches less, so it stays in vanilla's reference window. */
    @Test
    void theReachShrinksWithTheSitesOffset() {
        TownTier tier = TownTier.CODEC.parse(JsonOps.INSTANCE, VillageData.town()).getOrThrow();
        assertEquals(tier, tier.within(96), "room enough: unchanged");
        assertEquals(64, tier.within(64).maxDistanceFromCenter());
        assertEquals(tier.size(), tier.within(64).size(), "the depth stays");
        assertEquals(tier.aliases(), tier.within(64).aliases());
        assertEquals(1, tier.within(-5).maxDistanceFromCenter(), "never below 1");
    }

    @Test
    void townPoolsHoldTheVillagesAndTheTownBuildings() {
        assertTrue(VillageData.TOWN_BUILDINGS.keySet().containsAll(VillageData.BUILDINGS.keySet()), "a town keeps every village building");
        for (String b : VillageData.TOWN_ONLY.keySet()) {
            assertTrue(VillageData.TOWN_BUILDINGS.containsKey(b), b);
            assertFalse(VillageData.BUILDINGS.containsKey(b), b + " is a town's only");
        }
        for (String small : new String[] {"bakery", "smithy", "tower_house"}) {
            assertTrue(VillageData.BUILDINGS.get(small) < VillageData.TOWN_BUILDINGS.get(small), small + ": rarer in a village");
        }
        assertTrue(VillageData.TOWN_STREETS.containsKey("street_square_fountain"));
        assertFalse(VillageData.STREETS.containsKey("street_square_fountain"), "the second square is a town's");
        assertTrue(VillageData.TOWN_STREETS.keySet().containsAll(VillageData.STREETS.keySet()));
        assertEquals(Map.of("customs_house", 1), VillageData.DOCK_BUILDINGS);
        VillageData.TOWN_STREETHEADS.keySet().forEach(k -> assertTrue(k.contains("fork") || k.contains("crossroads"), k));
    }

    /** STR10b: the keep rule, a town no smaller than the village of its site. */
    @Test
    void aTownMustOutgrowItsVillage() {
        assertTrue(TownTier.outgrows(81, 55, true));
        assertTrue(TownTier.outgrows(55, 55, true), "as many is enough");
        assertFalse(TownTier.outgrows(54, 55, true), "a town smaller than its village is planned as the village");
        assertTrue(TownTier.outgrows(30, 55, false), "the rule off");
    }

    /** STR10b: a building swapped in a town comes from the town's pool (the plan's aliases), in a village from its own. */
    @Test
    void aSwapDrawsFromThePlansPool() {
        TownTier tier = TownTier.CODEC.parse(JsonOps.INSTANCE, VillageData.town()).getOrThrow();
        assertEquals(VillageKeys.TOWN_BUILDINGS,
                com.richardsenger.piratesnships.world.structure.PlanRepair.poolKey(VillageKeys.BUILDINGS.location(), tier.lookup()));
        assertEquals(VillageKeys.BUILDINGS, com.richardsenger.piratesnships.world.structure.PlanRepair.poolKey(
                VillageKeys.BUILDINGS.location(), net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup.EMPTY));
        assertEquals(VillageKeys.DOCK_BUILDINGS,
                com.richardsenger.piratesnships.world.structure.PlanRepair.poolKey(VillageKeys.DOCK_BUILDINGS.location(), tier.lookup()));
    }
}
