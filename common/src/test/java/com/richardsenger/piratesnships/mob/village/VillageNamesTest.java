package com.richardsenger.piratesnships.mob.village;

import com.richardsenger.piratesnships.crew.hiring.CandidateKind;
import com.richardsenger.piratesnships.crew.hiring.HiringRules;
import com.richardsenger.piratesnships.mob.pirate.PirateKind;
import com.richardsenger.piratesnships.mob.sailor.SailorLooks;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** LIFE6: names follow the painted look's gender. */
class VillageNamesTest {

    private static String first(String name) {
        return name.split(" ")[0];
    }

    @Test
    void everyRoleAndLookGetsAFirstNameOfItsGender() {
        for (VillageRole role : VillageRole.values()) {
            for (int look = 0; look < VillagerOutfit.LOOKS; look++) {
                boolean woman = VillagerOutfit.woman(role, look);
                for (long seed = 0; seed < 200; seed++) {
                    String f = first(VillageNames.name(seed * 7919L + 13, role, look));
                    assertTrue(woman ? VillageNames.WOMEN.contains(f) : VillageNames.MEN.contains(f), role + " " + look + " " + f);
                }
            }
        }
    }

    @Test
    void theGenderTableCoversTheSheets() {
        for (VillageRole role : VillageRole.values()) {
            for (int look = 0; look < VillagerOutfit.LOOKS; look++) VillagerOutfit.woman(role, look); // total, no throw
        }
        for (VillageRole r : new VillageRole[]{VillageRole.FISHWIFE, VillageRole.VENDOR, VillageRole.WASHERWOMAN, VillageRole.SERVING_MAID}) {
            for (int look = 0; look < VillagerOutfit.LOOKS; look++) assertTrue(VillagerOutfit.woman(r, look), r + " " + look);
        }
        assertTrue(VillagerOutfit.woman(VillageRole.CHILD, 1), "the girl");
        assertFalse(VillagerOutfit.woman(VillageRole.CHILD, 0));
        assertFalse(VillagerOutfit.woman(VillageRole.CHILD, 2));
        for (VillageRole r : new VillageRole[]{VillageRole.VILLAGER, VillageRole.NET_MENDER, VillageRole.DOCKHAND, VillageRole.SHIPWRIGHT,
                VillageRole.INNKEEPER, VillageRole.LAMPLIGHTER, VillageRole.CHAPLAIN, VillageRole.COOPER, VillageRole.OLD_SALT,
                VillageRole.FISHERMAN, VillageRole.SMITH, VillageRole.CLERK}) {
            for (int look = 0; look < VillagerOutfit.LOOKS; look++) assertFalse(VillagerOutfit.woman(r, look), r + " " + look);
        }
    }

    @Test
    void theNamesAreDeterministic() {
        for (VillageRole role : VillageRole.values()) {
            for (int look = 0; look < VillagerOutfit.LOOKS; look++) {
                assertEquals(VillageNames.name(42L, role, look), VillageNames.name(42L, role, look));
            }
        }
    }

    @Test
    void sailorsAndPiratesKnowTheirWomen() {
        assertTrue(SailorLooks.woman(3));
        for (int look = 0; look < 3; look++) assertFalse(SailorLooks.woman(look));
        assertTrue(PirateKind.PISTOLEER.woman());
        for (PirateKind k : PirateKind.values()) assertEquals(k == PirateKind.PISTOLEER, k.woman());
    }

    @Test
    void deskCandidatesAreNamedByTheirLook() {
        for (var c : HiringRules.candidates(CandidateKind.PIRATE, 5L, 20, 10, id -> true)) {
            assertTrue(HiringRules.WOMEN_NAMES.contains(first(c.name())), c.name());
        }
        for (var c : HiringRules.candidates(CandidateKind.SAILOR, 5L, 20, 10)) {
            assertTrue(HiringRules.MEN_NAMES.contains(first(c.name())), c.name());
        }
    }
}
