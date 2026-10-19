package com.richardsenger.piratesnships.mob.watch;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Who stands and who walks by day (MOB7b). */
class WatchDutyTest {

    @Test
    void halfTheWatchStandsAtLeastOneAtMostOnePerPost() {
        assertEquals(1, WatchDuty.standing(2, 4, true));
        assertEquals(2, WatchDuty.standing(4, 6, true));
        assertEquals(1, WatchDuty.standing(1, 2, true));
        assertEquals(1, WatchDuty.standing(4, 1, true), "one post: one stands");
        assertEquals(0, WatchDuty.standing(4, 0, true));
        assertEquals(0, WatchDuty.standing(0, 4, true));
        assertEquals(2, WatchDuty.standing(4, 2, false), "rounds off: one per post");
        assertEquals(4, WatchDuty.standing(4, 6, false));
    }

    @Test
    void neverAllStandAndNoPostIsHeldTwice() {
        for (int n = 1; n <= 8; n++) {
            for (int posts = 1; posts <= 8; posts++) {
                for (long shift = 0; shift < 10; shift++) {
                    Set<Integer> held = new HashSet<>();
                    int walking = 0;
                    for (int r = 0; r < n; r++) {
                        int p = WatchDuty.dayPost(r, n, posts, shift, true);
                        if (p == WatchDuty.WALK) walking++;
                        else {
                            assertTrue(p < posts, "a real post");
                            assertTrue(held.add(p), n + " watchmen, " + posts + " posts, shift " + shift + ": post " + p + " twice");
                        }
                    }
                    if (n > 1) assertTrue(walking >= 1, n + " watchmen, " + posts + " posts: all stand");
                }
            }
        }
    }

    @Test
    void everyWatchmanBothStandsAndWalksOverADay() {
        for (int n = 1; n <= 6; n++) {
            for (int r = 0; r < n; r++) {
                boolean stood = false, walked = false;
                for (long shift = 0; shift < 4; shift++) {
                    if (WatchDuty.dayPost(r, n, 6, shift, true) == WatchDuty.WALK) walked = true;
                    else stood = true;
                }
                // a day has four shifts of the default 6000 ticks; up to four watchmen take turns within it
                if (n <= 4) assertTrue(stood && walked, "rank " + r + " of " + n);
            }
        }
    }

    @Test
    void theTownsFourPutTwoOnTheDockHeadAndSwap() {
        List<Integer> shift0 = new ArrayList<>(), shift1 = new ArrayList<>();
        for (int r = 0; r < 4; r++) {
            shift0.add(WatchDuty.dayPost(r, 4, 6, 0, true));
            shift1.add(WatchDuty.dayPost(r, 4, 6, 1, true));
        }
        assertEquals(List.of(0, 1, WatchDuty.WALK, WatchDuty.WALK), shift0, "the dock head's two posts, two walk");
        assertEquals(List.of(1, WatchDuty.WALK, WatchDuty.WALK, 0), shift1, "a shift later the duty has turned");
    }

    @Test
    void withoutDayRoundsEachPostHasItsManAllDay() {
        assertEquals(0, WatchDuty.dayPost(0, 4, 2, 0, false));
        assertEquals(1, WatchDuty.dayPost(1, 4, 2, 3, false));
        assertEquals(WatchDuty.WALK, WatchDuty.dayPost(2, 4, 2, 0, false), "no post left: he walks");
        assertEquals(WatchDuty.WALK, WatchDuty.dayPost(5, 4, 2, 0, false));
    }

    @Test
    void rankCountsTheLivingBelow() {
        assertEquals(0, WatchDuty.rank(List.of(0, 2, 3), 0));
        assertEquals(1, WatchDuty.rank(List.of(0, 2, 3), 2));
        assertEquals(2, WatchDuty.rank(List.of(0, 2, 3), 3));
        assertEquals(-1, WatchDuty.rank(List.of(0, 2, 3), 1));
    }

    @Test
    void shiftsAndStarts() {
        assertEquals(0, WatchDuty.shift(5999, 6000));
        assertEquals(1, WatchDuty.shift(6000, 6000));
        assertEquals(0, WatchDuty.startIndex(0, 4, 10));
        assertEquals(5, WatchDuty.startIndex(2, 4, 10));
        assertEquals(0, WatchDuty.startIndex(1, 2, 0));
    }
}
