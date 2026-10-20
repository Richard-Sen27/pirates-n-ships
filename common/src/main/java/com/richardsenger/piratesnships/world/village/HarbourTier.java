package com.richardsenger.piratesnships.world.village;

import java.util.SplittableRandom;

/**
 * How big a settlement's harbour front is (STR15, design.md §10.1 "Harbour fronts"; the human, 2026-10-19: "the overall
 * harbours (especially then for larger settlements, if not even cities) need to be generally larger, not just one pier").
 * Pure: the plan's tier (village or town), the site's straight run of shore ({@code SiteScore.shoreRun}) and the config in,
 * what {@code HarbourPlanner} should try to build out.
 *
 * <ul>
 *     <li><b>Village</b> (and a town whose shore runs straight for less than {@code town_min_sea_run}): each side of the
 *     dock head gets one quay run at {@code village_quay_chance}; at {@code village_jetty_chance} a small jetty as well,
 *     which needs {@code pier_spacing} of water from the dock head's pier, so its side gets two runs (the jetty on the
 *     second) and the other side none. No quay buildings.</li>
 *     <li><b>Town</b>: {@code town_min_runs} to {@code town_max_runs} runs a side, {@code town_min_piers} to
 *     {@code town_max_piers} piers in all (the dock head's counts), a mole on the side with fewer piers when the
 *     lighthouse brought none ({@code town_mole}), and the quay buildings on the land side of the runs.</li>
 * </ul>
 * The counts are what the planner aims at: a run, a pier, the mole or a building that does not fit is left out.
 *
 * @param town       whether this is the town's harbour
 * @param westRuns   the quay runs aimed at on the dock head's west side (the left looking out to sea)
 * @param eastRuns   on its east side
 * @param extraPiers the piers aimed at besides the dock head's
 * @param jettyOnly  whether the extra piers are small jetties only (the village)
 * @param mole       whether a mole is tried at the end of the side with fewer piers
 * @param buildings  whether the runs hang the quay buildings
 */
public record HarbourTier(boolean town, int westRuns, int eastRuns, int extraPiers, boolean jettyOnly, boolean mole, boolean buildings) {

    /** No harbour front: the dock head and its pier only. */
    public static final HarbourTier NONE = new HarbourTier(false, 0, 0, 0, true, false, false);

    /** The salt of the harbour's rolls (independent of the lighthouse's). */
    static final long SALT = 0x4A2B0F5L;

    /** The config the tier reads ({@code world.structures.seafarer_village.harbour.*}). */
    public record Params(double villageQuayChance, double villageJettyChance, int townMinRuns, int townMaxRuns, int townMinPiers,
                         int townMaxPiers, int townMinSeaRun, boolean townMole, boolean townBuildings) {
    }

    /** The defaults of {@link Params} (the config's). */
    public static final Params DEFAULTS = new Params(0.5, 0.3, 3, 5, 2, 3, 24, true, true);

    /**
     * The harbour of a plan: {@code town} the plan's tier, {@code shoreRun} the blocks of shore running straight past the
     * dock head, {@code seed} the village's roll seed.
     */
    public static HarbourTier of(long seed, boolean town, int shoreRun, Params p) {
        SplittableRandom random = new SplittableRandom(seed ^ SALT);
        if (town && shoreRun >= p.townMinSeaRun()) {
            int lo = Math.max(0, Math.min(p.townMinRuns(), p.townMaxRuns()));
            int hi = Math.max(lo, p.townMaxRuns());
            int west = lo + random.nextInt(hi - lo + 1);
            int east = lo + random.nextInt(hi - lo + 1);
            int pLo = Math.max(1, Math.min(p.townMinPiers(), p.townMaxPiers()));
            int pHi = Math.max(pLo, p.townMaxPiers());
            int piers = pLo + random.nextInt(pHi - pLo + 1);
            return new HarbourTier(true, west, east, piers - 1, false, p.townMole(), p.townBuildings());
        }
        boolean west = random.nextDouble() < p.villageQuayChance();
        boolean east = random.nextDouble() < p.villageQuayChance();
        if (random.nextDouble() < p.villageJettyChance()) {
            // the jetty hangs from the second run of its side, the first one with room from the dock head's pier
            boolean onWest = random.nextBoolean();
            return new HarbourTier(false, onWest ? 2 : 0, onWest ? 0 : 2, 1, true, false, false);
        }
        return new HarbourTier(false, west ? 1 : 0, east ? 1 : 0, 0, true, false, false);
    }

    /** The runs aimed at on both sides. */
    public int runs() {
        return westRuns + eastRuns;
    }
}
