package com.richardsenger.piratesnships.mob.watch;

import java.util.List;

/**
 * Who of a village's watch stands and who walks by day (MOB7b), pure. The watch is ranked by slot among its living
 * watchmen (0..n-1).
 *
 * <ul>
 *   <li><b>Day rounds on</b> ({@code mobs.village_watch.day_rounds}): {@link #standing} of them stand, half the watch
 *       (at least one, at most one per post), the others walk the round at a stroll. Every shift
 *       ({@code day_shift_ticks}) the duty turns by one: rank {@code r} stands at post {@code (r + shift) mod n} while that
 *       is below the standing count, so each watchman both stands and walks over a day. A lone watchman stands one shift
 *       and walks the next.</li>
 *   <li><b>Day rounds off:</b> one watchman per post stands all day, the first ranks on the first posts; the extra ones
 *       walk.</li>
 * </ul>
 */
public final class WatchDuty {

    /** No post this shift: walk the day round. */
    public static final int WALK = -1;

    private WatchDuty() {
    }

    /** How many of {@code watchmen} stand at the {@code posts} by day. */
    public static int standing(int watchmen, int posts, boolean dayRounds) {
        if (watchmen <= 0 || posts <= 0) return 0;
        if (!dayRounds) return Math.min(watchmen, posts);
        return Math.min(posts, Math.max(1, watchmen / 2));
    }

    /** The post index rank {@code rank} of {@code watchmen} stands at in shift {@code shift}, or {@link #WALK}. */
    public static int dayPost(int rank, int watchmen, int posts, long shift, boolean dayRounds) {
        if (rank < 0 || rank >= watchmen) return WALK;
        int stand = standing(watchmen, posts, dayRounds);
        if (!dayRounds) return rank < stand ? rank : WALK;
        int cycle = Math.max(watchmen, 2);
        int r = (int) Math.floorMod(rank + shift, (long) cycle);
        return r < stand ? r : WALK;
    }

    /** The shift of the world's {@code dayTime} when the duty turns every {@code shiftTicks}. */
    public static long shift(long dayTime, int shiftTicks) {
        return Math.floorDiv(dayTime, Math.max(1, shiftTicks));
    }

    /** {@code slot}'s rank among the living {@code slots} (sorted), or -1 when it is not among them. */
    public static int rank(List<Integer> slots, int slot) {
        int rank = 0;
        boolean found = false;
        for (int s : slots) {
            if (s == slot) found = true;
            else if (s < slot) rank++;
        }
        return found ? rank : -1;
    }

    /** Where rank {@code rank} of {@code watchmen} starts on a round of {@code stops} stops: spread evenly round it. */
    public static int startIndex(int rank, int watchmen, int stops) {
        if (stops <= 0 || watchmen <= 0 || rank < 0) return 0;
        return (int) ((long) rank * stops / watchmen % stops);
    }
}
