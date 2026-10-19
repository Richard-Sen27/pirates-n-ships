package com.richardsenger.piratesnships.mob.village;

import com.richardsenger.piratesnships.mob.village.VillageRoutine.Activity;
import com.richardsenger.piratesnships.mob.village.VillageRoutine.Span;
import com.richardsenger.piratesnships.mob.village.VillageRoutine.Step;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** LIFE1: the villagers' schedules (which station at which hour). */
class VillageRoutineTest {

    @ParameterizedTest
    @EnumSource(VillageRole.class)
    void everyScheduleCoversTheDayExactlyOnce(VillageRole role) {
        int total = 0;
        for (Span s : VillageRoutine.spans(role)) total += s.length();
        assertEquals(VillageRoutine.DAY, total, role + ": the spans add up to one day");
        for (int t = 0; t < VillageRoutine.DAY; t += 50) {
            int time = t;
            long covering = VillageRoutine.spans(role).stream().filter(s -> s.contains(time)).count();
            assertEquals(1, covering, role + " at " + t);
        }
    }

    @ParameterizedTest
    @EnumSource(VillageRole.class)
    void everyRoleWorksByDayAndSleepsAtNight(VillageRole role) {
        assertEquals(Activity.SLEEP, VillageRoutine.step(role, 20000).activity(), role + " at 2 am");
        boolean works = VillageRoutine.spans(role).stream().anyMatch(s -> s.step().activity() == Activity.WORK);
        // LIFE4: the old salt sits out his day, a child plays and never works at a station
        assertEquals(role != VillageRole.OLD_SALT && role != VillageRole.CHILD, works, role + " works");
        // no one works at midnight
        assertFalse(VillageRoutine.step(role, 18000).activity() == Activity.WORK && role != VillageRole.INNKEEPER,
                role + " is not at work at midnight");
    }

    @Test
    void theFishwifeGoesFromTheRackToTheStallToBed() {
        VillageRole f = VillageRole.FISHWIFE;
        assertEquals(new Step(Activity.WORK, 0), VillageRoutine.step(f, 1000), "morning at the rack");
        assertEquals(new Step(Activity.WORK, 1), VillageRoutine.step(f, 6000), "noon at the fish market's counter");
        assertEquals(Activity.SIT, VillageRoutine.step(f, 11000).activity(), "dusk on a bench");
        assertEquals(Activity.SLEEP, VillageRoutine.step(f, 14000).activity(), "night in bed");
        assertEquals(Activity.HOME, VillageRoutine.step(f, 23500).activity(), "dawn at home");
    }

    @Test
    void theNewRolesKeepTheirDays() {
        assertEquals(new Step(Activity.WORK, 0), VillageRoutine.step(VillageRole.CHAPLAIN, 2000), "the chaplain at the lectern");
        assertEquals(new Step(Activity.STROLL, 1), VillageRoutine.step(VillageRole.CHAPLAIN, 6000), "the chaplain about the square");
        assertEquals(Activity.SIT, VillageRoutine.step(VillageRole.CHAPLAIN, 11500).activity(), "the chaplain in a pew");
        assertEquals(new Step(Activity.WORK, 1), VillageRoutine.step(VillageRole.FISHERMAN, 2000), "the fisherman on the pier");
        assertEquals(new Step(Activity.WORK, 1), VillageRoutine.step(VillageRole.FISHERMAN, 23500), "out at dawn");
        assertEquals(new Step(Activity.WORK, 0), VillageRoutine.step(VillageRole.FISHERMAN, 8000), "the rack in the yard");
        assertEquals(Activity.SIT, VillageRoutine.step(VillageRole.OLD_SALT, 3000).activity(), "the old salt on his bench");
        assertEquals(Activity.SIT, VillageRoutine.step(VillageRole.OLD_SALT, 16000).activity(), "till night");
        assertEquals(new Step(Activity.WORK, 1), VillageRoutine.step(VillageRole.WASHERWOMAN, 7000), "the laundry line");
        assertEquals(new Step(Activity.WORK, 2), VillageRoutine.step(VillageRole.SERVING_MAID, 9000), "a table");
        assertEquals(new Step(Activity.WORK, 0), VillageRoutine.step(VillageRole.SERVING_MAID, 3000), "the bar");
        assertEquals(new Step(Activity.WORK, 0), VillageRoutine.step(VillageRole.COOPER, 3000), "the barrels");
    }

    /** STR11: the smith at the anvil (hammer in hand), then the forge; the clerk at his desk with the ledger. */
    @Test
    void theTownsSmithAndClerkKeepTheirDays() {
        assertEquals(new Step(Activity.WORK, 0), VillageRoutine.step(VillageRole.SMITH, 2000), "the smith at the anvil");
        assertEquals(new Step(Activity.WORK, 1), VillageRoutine.step(VillageRole.SMITH, 7000), "at the forge");
        assertEquals(ResidentTools.Tool.HAMMER, ResidentTools.at(VillageRole.SMITH, VillageRoutine.step(VillageRole.SMITH, 2000)));
        assertEquals(ResidentTools.Tool.NONE, ResidentTools.at(VillageRole.SMITH, VillageRoutine.step(VillageRole.SMITH, 7000)));
        assertEquals(Activity.SIT, VillageRoutine.step(VillageRole.CLERK, 3000).activity(), "the clerk at his desk");
        assertEquals(new Step(Activity.WORK, 0), VillageRoutine.step(VillageRole.CLERK, 6500), "at the ledger shelves");
        assertEquals(ResidentTools.Tool.LEDGER, ResidentTools.at(VillageRole.CLERK, VillageRoutine.step(VillageRole.CLERK, 3000)));
    }

    @Test
    void childrenPlayStandByTheMarketAndSleepAtHome() {
        VillageRole c = VillageRole.CHILD;
        assertEquals(new Step(Activity.STROLL, 1), VillageRoutine.step(c, 2000), "playing about the square");
        assertEquals(new Step(Activity.STAND, 2), VillageRoutine.step(c, 6000), "by the market at midday");
        assertEquals(Activity.SLEEP, VillageRoutine.step(c, 15000).activity());
        for (Span span : VillageRoutine.spans(c)) assertFalse(span.step().activity() == Activity.WORK, "no station");
    }

    @Test
    void theToolsFollowTheStep() {
        assertEquals(ResidentTools.Tool.FISHING_ROD, ResidentTools.at(VillageRole.FISHERMAN, VillageRoutine.step(VillageRole.FISHERMAN, 2000)));
        assertEquals(ResidentTools.Tool.NONE, ResidentTools.at(VillageRole.FISHERMAN, VillageRoutine.step(VillageRole.FISHERMAN, 8000)));
        assertEquals(ResidentTools.Tool.RUM, ResidentTools.at(VillageRole.OLD_SALT, VillageRoutine.step(VillageRole.OLD_SALT, 3000)));
        assertEquals(ResidentTools.Tool.LANTERN, ResidentTools.at(VillageRole.LAMPLIGHTER, VillageRoutine.step(VillageRole.LAMPLIGHTER, 12000)));
        assertEquals(ResidentTools.Tool.NONE, ResidentTools.at(VillageRole.VILLAGER, VillageRoutine.step(VillageRole.VILLAGER, 2000)));
    }

    @Test
    void theDayWrapsAndAnyDayTimeIsAccepted() {
        VillageRole v = VillageRole.VENDOR;
        assertEquals(VillageRoutine.step(v, 3000), VillageRoutine.step(v, 3000 + 24000L * 41));
        assertEquals(VillageRoutine.step(v, 23999), VillageRoutine.step(v, -1));
        assertEquals(0, VillageRoutine.timeOfDay(48000));
        assertEquals(23999, VillageRoutine.timeOfDay(-1));
    }

    @Test
    void theLamplighterWalksTheLampsAtDuskAndAtDawn() {
        VillageRole l = VillageRole.LAMPLIGHTER;
        assertEquals(Activity.LAMP_ROUND, VillageRoutine.step(l, 12000).activity(), "dusk");
        assertEquals(Activity.LAMP_ROUND, VillageRoutine.step(l, 23000).activity(), "dawn");
        assertEquals(Activity.LAMP_ROUND, VillageRoutine.step(l, 500).activity(), "early morning");
        assertEquals(Activity.WORK, VillageRoutine.step(l, 5000).activity(), "day at the beacon tower");
    }

    @Test
    void theInnkeeperKeepsTheBarLate() {
        assertEquals(Activity.WORK, VillageRoutine.step(VillageRole.INNKEEPER, 13000).activity(), "dusk at the bar");
        assertEquals(Activity.WORK, VillageRoutine.step(VillageRole.INNKEEPER, 17500).activity(), "late at the bar");
        assertEquals(Activity.SLEEP, VillageRoutine.step(VillageRole.INNKEEPER, 19000).activity());
    }

    @Test
    void routinesOffMeansStrolling() {
        for (VillageRole role : VillageRole.values()) {
            assertEquals(Activity.WANDER, VillageRoutine.step(role, 1000, false).activity());
        }
        assertEquals(1000, VillageRoutine.startOf(VillageRole.VENDOR, new Step(Activity.WORK, 0)));
        assertEquals(-1, VillageRoutine.startOf(VillageRole.VENDOR, Step.of(Activity.LAMP_ROUND)));
    }
}
