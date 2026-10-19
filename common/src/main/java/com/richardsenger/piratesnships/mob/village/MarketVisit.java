package com.richardsenger.piratesnships.mob.village;

import com.richardsenger.piratesnships.mob.village.ResidentPosts.Post;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.ToIntFunction;

/**
 * The midday market visit (LIFE4, {@code mobs.villagers.market_visits}), pure: once a day, around noon, every adult
 * resident without a stall walks to a stall post of the market square or the fish market ({@link ResidentPlan#market},
 * the customers' side of a counter, facing it), stands there for {@code market_visit_ticks} and goes back to its
 * routine. At most {@code market_visit_crowd} stand at one post. The goal ({@link ResidentRoutineGoal}) asks
 * {@link #due} and {@link #choose}.
 *
 * <ul>
 *   <li>Each resident starts at its own time in {@link #WINDOW_START}..{@link #WINDOW_START}+{@link #SPREAD} (from its
 *       slot), so the visitors do not all leave at once; a visit not begun by {@link #WINDOW_END} waits for the next
 *       day.</li>
 *   <li>Not while the routine has it in bed, and never for a child, a stall keeper or a resident without market
 *       posts (a village without a market, one spawned by hand).</li>
 * </ul>
 */
public final class MarketVisit {

    public static final int WINDOW_START = 5000;
    /** Ticks over which the start times are spread. */
    public static final int SPREAD = 1000;
    public static final int WINDOW_END = 9000;

    private MarketVisit() {
    }

    /** The day time (0..23999) at which the resident of {@code slot} sets out. */
    public static int startOf(String slot) {
        return WINDOW_START + Math.floorMod(slot.hashCode() * 31 + 7, SPREAD);
    }

    /** Whether {@code plan}'s resident may visit at all. */
    public static boolean visits(ResidentPlan plan) {
        return !plan.role().isChild() && plan.stall().isEmpty() && !plan.market().isEmpty();
    }

    /**
     * Whether the resident of {@code plan} sets out now: day time {@code dayTime}, last visit on day {@code lastDay}
     * (-1 never), its routine step {@code now}.
     */
    public static boolean due(ResidentPlan plan, long dayTime, long lastDay, VillageRoutine.Activity now) {
        if (!visits(plan) || now == VillageRoutine.Activity.SLEEP) return false;
        long day = Math.floorDiv(dayTime, (long) VillageRoutine.DAY);
        if (lastDay >= day) return false;
        int t = VillageRoutine.timeOfDay(dayTime);
        return t >= startOf(plan.slot()) && t < WINDOW_END;
    }

    /** The day number of {@code dayTime} (for the last-visit mark). */
    public static long day(long dayTime) {
        return Math.floorDiv(dayTime, (long) VillageRoutine.DAY);
    }

    /**
     * The post to visit: of {@code posts}, those with fewer than {@code crowd} visitors ({@code visitors}), the nearest
     * to {@code from}; {@code null} when every one is full.
     */
    public static @Nullable Post choose(List<Post> posts, BlockPos from, int crowd, ToIntFunction<Post> visitors) {
        Post best = null;
        double bestD = Double.MAX_VALUE;
        for (Post p : posts) {
            if (visitors.applyAsInt(p) >= crowd) continue;
            double d = p.pos().distSqr(from);
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }
}
