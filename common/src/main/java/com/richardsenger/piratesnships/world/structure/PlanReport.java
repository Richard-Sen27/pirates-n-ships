package com.richardsenger.piratesnships.world.structure;

import com.richardsenger.piratesnships.trade.market.PortKind;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What a port's plan kept and why it dropped the rest (STR9, the human: "for some reason they are A LOT smaller now").
 * {@code PortStructure.plan} fills one per site: the jigsaw's pieces ({@code planned}), the pieces placed
 * ({@code kept}), and per rule the pieces it dropped itself ({@code trail}: {@link TrailLevels}, {@code land}: the land
 * samples of {@link LandFilter}, {@code corners}: a building's corners, {@code wall}: {@link WallRuns}) and the pieces
 * lost because a piece they hang from was dropped ({@code children}); since STR9 also what was saved instead of dropped
 * ({@code ramps}: trail pieces past the old cut limit kept on a ramp, {@code shifted}: buildings moved inland,
 * {@code swapped}: buildings swapped for a smaller one, {@code rerooted}: children hung on again). Logged once per site
 * and kept for the tests ({@link #latest}). Pure.
 */
public final class PlanReport {

    /** Why a piece was dropped. */
    public enum Reason {
        TRAIL, LAND, CORNERS, WALL, CHILD,
        /** STR10: a building whose box overlaps another's after the levelling. */
        OVERLAP,
        /** STR13: kept as a stair piece; the side pieces it has no connector for are lost against it. */
        STAIRS,
        /** STR12a: a lighthouse beside one nearer the sea (a port keeps one). */
        LIGHTHOUSE,
        /** STR20: a street over water that ends it (a lake, a river, the sea's shallows), or a building in a lake. */
        WATER,
        /** STR20: a turning place at the village's edge, replaced by a road end (not counted as dropped). */
        ROAD_END
    }

    private static final Map<PortKind, PlanReport> LATEST = new ConcurrentHashMap<>();

    public final PortKind kind;
    public final int x;
    public final int z;
    public int planned;
    public int kept;
    public int trail;
    public int land;
    public int corners;
    public int wall;
    public int children;
    public int overlap;
    public int lighthouse;
    public int ramps;
    public int shifted;
    public int swapped;
    public int rerooted;
    /** STR13: trail pieces laid as stair pieces. */
    public int stairs;
    /** STR20: pieces left out over water, ponds filled, road ends laid (with their fades) and turning places they replaced. */
    public int water;
    public int ponds;
    public int roadEnds;
    public int replacedEnds;
    /** Children lost, by the reason their dropped ancestor was dropped for (indexed by {@link Reason#ordinal}). */
    public final int[] childrenOf = new int[Reason.values().length];
    /** The pieces dropped for a reason of their own, with how many pieces hung from them (for the tests' logs). */
    public final java.util.List<String> roots = new java.util.ArrayList<>();
    /** STR10: the search's point this plan was made at (null: the chunk's middle, the search off or a direct plan). */
    public @org.jetbrains.annotations.Nullable SiteCandidate site;
    /** STR11: whether the plan is a town ({@code world.village.TownTier}). */
    public boolean town;
    /** STR12c: where the lighthouse went and why ({@link LighthousePlanner}); null when the plan had none to place. */
    public @org.jetbrains.annotations.Nullable LighthousePlanner.Result lighthouseSite;
    /** STR15: the harbour front built ({@link HarbourPlanner}); null when the plan got none. */
    public @org.jetbrains.annotations.Nullable HarbourPlanner.Result harbour;

    public PlanReport(PortKind kind, int x, int z) {
        this.kind = kind;
        this.x = x;
        this.z = z;
    }

    /** Counts one dropped piece. */
    public void drop(Reason reason) {
        switch (reason) {
            case TRAIL -> trail++;
            case LAND -> land++;
            case CORNERS -> corners++;
            case WALL -> wall++;
            case CHILD -> children++;
            case OVERLAP -> overlap++;
            case STAIRS -> {
            }
            case LIGHTHOUSE -> lighthouse++;
            case WATER -> water++;
            case ROAD_END -> replacedEnds++;
        }
    }

    /** Counts one piece lost because an ancestor was dropped for {@code root}. */
    public void child(Reason root) {
        children++;
        childrenOf[root.ordinal()]++;
    }

    public int dropped() {
        return trail + land + corners + wall + children + overlap + lighthouse + water;
    }

    /** Records this report as the latest of its kind (the tests read it after a plan). */
    public PlanReport publish() {
        LATEST.put(kind, this);
        return this;
    }

    /** The latest report of a kind's plan, if one was made in this run. */
    public static Optional<PlanReport> latest(PortKind kind) {
        return Optional.ofNullable(LATEST.get(kind));
    }

    /** The log line: {@code STR9: <kind> at x z: planned N, kept K, dropped: trail T, land L, ...}. */
    public String line() {
        return "STR9: " + kind.getSerializedName() + (town ? " (STR11 town)" : "") + " at " + x + " " + z + ": planned " + planned + ", kept " + kept
                + ", dropped: trail " + trail + " (bed off its ground), land " + land + " (samples over water), corners " + corners
                + " (a building's corner over water), wall " + wall + " (run over water), children of dropped " + children + " (of trail " + childrenOf[0] + ", land " + childrenOf[1]
                + ", corners " + childrenOf[2] + ", wall " + childrenOf[3] + ", stairs " + childrenOf[6] + ", water " + childrenOf[8] + "), overlap " + overlap + " (of " + childrenOf[5] + "), lighthouse " + lighthouse + " (one is kept)"
                + ", water " + water + " (a street over water, a building in a lake)"
                + "; saved: ramps " + ramps + ", shifted " + shifted + ", swapped " + swapped + ", rerooted " + rerooted + ", stairs " + stairs
                + "; STR20 ponds filled " + ponds + ", road ends " + roadEnds + " (turning places replaced " + replacedEnds + ")"
                + (site == null ? "" : "; STR10 site score " + com.richardsenger.piratesnships.core.text.Num.two(site.score())
                        + " offset " + site.dx() + " " + site.dz() + " (sea " + com.richardsenger.piratesnships.core.text.Num.two(site.seaRun())
                        + ", berth " + com.richardsenger.piratesnships.core.text.Num.two(site.berth())
                        + ", land " + com.richardsenger.piratesnships.core.text.Num.two(site.land())
                        + ", flat " + com.richardsenger.piratesnships.core.text.Num.two(site.flat()) + ")")
                + (lighthouseSite == null ? "" : "; STR12c lighthouse " + lighthouseSite)
                + (harbour == null ? "" : "; STR15 " + harbour);
    }

    @Override
    public String toString() {
        return line();
    }
}
