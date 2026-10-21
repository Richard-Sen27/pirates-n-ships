package com.richardsenger.piratesnships.world.structure;

import org.jetbrains.annotations.Nullable;

/**
 * The wall rule of {@link RetainingWalls} (STR21, design.md §10.1 "Retaining walls, not stone masses"; the human,
 * 2026-10-20: a solid mass of stone bricks beside a house on a hill). Pure: a plan of worked columns and a column's
 * natural top in, the column's work out.
 *
 * <p>A <b>worked</b> column is one a port shaped (a trail's bed, a pad's ring, a door's approach, a ramp; its
 * <b>floor</b> the top it keeps). Every other column outside the pieces' boxes is <b>natural</b>, and only a natural
 * column is ever walled or cut, so a wall never stands inside the worked area and never fills a volume:
 * <ul>
 *     <li><b>Source</b> ({@link #source}): the nearest worked column straight along one of the four sides, at most
 *     {@link Rules#reach()} blocks away, with only natural columns between (a box in between hides it); the nearest
 *     wins, then the lowest floor, then the side's order (north, south, east, west).</li>
 *     <li><b>Wall</b>: the column next to its source (distance 1) holds the face of natural ground over the source's
 *     floor {@code f} when it stands two rows or more over it: wall rows {@code f + 1} up to its natural top, at most
 *     {@code maxRows}. Where the ground goes on above the wall, the column is cut down to the wall's top (the wall's top
 *     row takes the ground's surface: it meets the terrace), up to {@value #MAX_TIERS} tiers; where it does not (the
 *     ground behind is lower), its top row is a slab.</li>
 *     <li><b>Terrace</b>: the next {@code terraceDepth - 1} columns up the slope are cut level with that wall's top and
 *     planted (the surface of the land), then a second wall holds the next {@code maxRows}, and so on: a tier {@code n}
 *     wall stands at distance {@code 1 + n * terraceDepth}, its rows from {@code f + n * maxRows + 1}.</li>
 *     <li><b>Never cut below</b> a column's {@code cutFloor} (a pad's ring column too high for its pad stays too high,
 *     so the pad's own reading of it does not change with the order the chunks are placed in).</li>
 * </ul>
 * A slope never cut has no worked column under it, so it gets nothing; a convex corner whose natural column only touches
 * worked columns diagonally gets nothing either.
 */
public final class RetainingWallRules {

    /** The most walls stacked up a slope (the lowest included). */
    public static final int MAX_TIERS = 3;

    /** The four sides, in the order ties are broken: north, south, east, west. */
    private static final int[][] SIDES = {{0, -1}, {0, 1}, {1, 0}, {-1, 0}};

    private RetainingWallRules() {
    }

    /** {@code world.structures.terraform.wall_max_rows} and {@code terrace_depth}. */
    public record Rules(int maxRows, int terraceDepth) {

        /** How far from a worked column the highest tier's wall stands. */
        public int reach() {
            return 1 + (MAX_TIERS - 1) * terraceDepth;
        }

        /** The highest row over a source's floor any tier reaches. */
        public int height() {
            return MAX_TIERS * maxRows;
        }
    }

    /** What the plan says of the columns round a natural column. */
    public interface Plan {
        /** The floor of a worked column, or {@code null} for a column that is not worked. */
        @Nullable Integer floor(int x, int z);

        /** Whether a column lies inside a piece's box (a worked column may as well). */
        boolean boxed(int x, int z);
    }

    /** A natural column's nearest worked column: {@code distance} blocks along ({@code dx}, {@code dz}), its floor. */
    public record Source(int distance, int floor, int dx, int dz) {

        /** The tier this column belongs to: 0 for the wall next to the worked column. */
        public int tier(Rules rules) {
            return (distance - 1) / rules.terraceDepth();
        }

        /** Whether this column is a tier's wall (else it lies on a terrace between two walls). */
        public boolean wall(Rules rules) {
            return (distance - 1) % rules.terraceDepth() == 0;
        }
    }

    /** How a wall's top row is finished. */
    public enum Cap {
        /** Wall blocks to the top (the natural ground goes on above it). */
        STONE,
        /** The land's surface block (the wall meets a terrace or the hill behind it). */
        SURFACE,
        /** A slab of the wall's stone (the ground behind lies lower). */
        SLAB
    }

    /**
     * A column's work: wall blocks on rows {@code wallFrom} to {@code wallTo} (none when {@code wallFrom > wallTo}), its
     * top row finished as {@code cap}; the natural ground above {@code cutTo} cleared and the new top planted
     * ({@code Integer.MAX_VALUE}: no cut).
     */
    public record Work(int wallFrom, int wallTo, Cap cap, int cutTo) {

        public static final Work NONE = new Work(1, 0, Cap.STONE, Integer.MAX_VALUE);

        public boolean walls() {
            return wallFrom <= wallTo;
        }

        public boolean cuts() {
            return cutTo != Integer.MAX_VALUE;
        }
    }

    /** The nearest worked column of natural column ({@code x}, {@code z}), or {@code null}. */
    public static @Nullable Source source(int x, int z, Plan plan, Rules rules) {
        if (plan.floor(x, z) != null || plan.boxed(x, z)) return null;
        Source best = null;
        for (int[] side : SIDES) {
            for (int k = 1; k <= rules.reach(); k++) {
                if (best != null && k > best.distance()) break;
                int cx = x + side[0] * k, cz = z + side[1] * k;
                Integer f = plan.floor(cx, cz);
                if (f != null) {
                    if (best == null || k < best.distance() || f < best.floor()) best = new Source(k, f, side[0], side[1]);
                    break;
                }
                if (plan.boxed(cx, cz)) break;
            }
        }
        return best;
    }

    /**
     * The work of a natural column whose natural top is {@code top}, given its {@code source}; {@code cutFloor} the row it
     * is never cut to or below ({@code Integer.MIN_VALUE}: free), {@code groundBehind} whether the ground behind the
     * column (away from its source) reaches a row.
     */
    public static Work work(int top, @Nullable Source source, Rules rules, int cutFloor, java.util.function.IntPredicate groundBehind) {
        if (source == null) return Work.NONE;
        int tier = source.tier(rules);
        int base = source.floor() + tier * rules.maxRows();
        if (!source.wall(rules)) {
            // a terrace between this tier's wall and the next: cut level with this tier's top
            int level = base + rules.maxRows();
            if (tier + 1 >= MAX_TIERS || top <= level || level <= cutFloor) return Work.NONE;
            return new Work(1, 0, Cap.SURFACE, level);
        }
        if (top - base < 2) return Work.NONE;
        int wallTo = Math.min(top, base + rules.maxRows());
        if (top > wallTo) {
            boolean terrace = tier + 1 < MAX_TIERS && wallTo > cutFloor;
            return terrace ? new Work(base + 1, wallTo, Cap.SURFACE, wallTo) : new Work(base + 1, wallTo, Cap.STONE, Integer.MAX_VALUE);
        }
        return new Work(base + 1, wallTo, groundBehind.test(wallTo) ? Cap.SURFACE : Cap.SLAB, Integer.MAX_VALUE);
    }
}
