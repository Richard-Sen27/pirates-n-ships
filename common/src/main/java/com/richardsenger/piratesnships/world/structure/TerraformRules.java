package com.richardsenger.piratesnships.world.structure;

/**
 * The pad rules of {@link Terraform} (STR10, design.md §10.1 "Port sites by pattern and terraforming"). Pure: rows and
 * ring distances in, rows out.
 *
 * <p>A piece's <b>foundation row</b> {@code F} is its box's lowest row (the ST1 convention: the foundation replaces the
 * surface row). A column's <b>ring</b> is its Chebyshev distance from the piece's footprint: 0 inside, 1 the one-block
 * <b>apron</b> round it, 2 to {@code 1 + apron} the <b>steps</b>. Its <b>top</b> is its highest solid block (air, water and
 * plants are not ground).
 * <ul>
 *     <li><b>Fill</b> up to: ring 0 {@code F - 1} (under the foundation), ring 1 {@code F} (level with the foundation, so
 *     a walker steps out of the door onto ground), ring {@code d} {@code F - (d - 1)} (a step down a ring). Ring 0 fills at
 *     most {@code maxFill} rows from the top down (a house always has ground right under its floor); a ring column that
 *     would need more is left alone (no towers of fill on a slope).</li>
 *     <li><b>Cut</b> down to: ring 0 and ring 1 {@code F} (no terrain inside the walls nor against them), ring {@code d}
 *     {@code F + (d - 1)} (a step up a ring), never above the piece's top row; ring 0 always, a ring column whose top is
 *     more than {@code maxCut} above {@code F} is left (a hillside the plan should not have built against).</li>
 *     <li><b>Reclaim</b>: water at most {@code maxFillDepth} deep under a building counts as land in the plan and is filled
 *     at placement; deeper water keeps the old rules.</li>
 *     <li><b>Foreign cells</b> ({@link #fillsForeign}, STR10b): a cell inside another piece's box is never cut; it is
 *     filled only below the foundation, where that piece's template has no block, and only over air or water.</li>
 *     <li><b>Pad target</b> ({@link #padRow}): a building hanging from a street keeps the street's row (so a street's
 *     houses line up) while it lies within {@code maxPadStep} of the ground at its door; beyond it, that far from the
 *     ground.</li>
 * </ul>
 */
public final class TerraformRules {

    /** The configured bounds. */
    public record Rules(int apron, int maxFill, int maxCut, int maxFillDepth) {

        /** The outermost ring a pad touches. */
        public int outerRing() {
            return 1 + apron;
        }
    }

    private TerraformRules() {
    }

    /** The highest top a column of ring {@code ring} is filled to. */
    public static int fillTarget(int ring, int foundation) {
        return ring == 0 ? foundation - 1 : foundation - Math.max(0, ring - 1);
    }

    /** The lowest top a column of ring {@code ring} is cut to. */
    public static int cutTarget(int ring, int foundation) {
        return ring <= 1 ? foundation : foundation + ring - 1;
    }

    /**
     * The rows to fill in a column of {@code ring} whose top is {@code top}: {@code [from, to]} with {@code from > to}
     * meaning none. Ring 0 fills from {@link #fillTarget} down at most {@code maxFill} rows.
     */
    public static int[] fillRows(int ring, int foundation, int top, Rules rules) {
        if (ring > rules.outerRing()) return none();
        int target = fillTarget(ring, foundation);
        int needed = target - top;
        if (needed <= 0) return none();
        if (ring == 0) return new int[] {Math.max(top + 1, target - rules.maxFill() + 1), target};
        if (needed > rules.maxFill()) return none();
        return new int[] {top + 1, target};
    }

    /**
     * The rows to cut in a column of {@code ring} whose top is {@code top} for a piece whose top row is {@code maxY}:
     * {@code [from, to]}, none when {@code from > to}.
     */
    public static int[] cutRows(int ring, int foundation, int top, int maxY, Rules rules) {
        if (ring > rules.outerRing()) return none();
        int target = cutTarget(ring, foundation);
        if (top <= target) return none();
        if (ring > 0 && top - foundation > rules.maxCut()) return none();
        return new int[] {target + 1, Math.min(top, maxY)};
    }

    /**
     * As {@link #cutRows(int, int, int, int, Rules)}; STR13: a ring column standing more than {@code terraceCut} rows above
     * the foundation (and at most {@code maxCut}) is cut level with it, a terrace ({@link HillRules#terraced}), instead of
     * a row a ring. {@code terraceCut} -1: no terraces.
     */
    public static int[] cutRows(int ring, int foundation, int top, int maxY, Rules rules, int terraceCut) {
        if (ring > 0 && ring <= rules.outerRing() && terraceCut >= 0 && HillRules.terraced(top, foundation, terraceCut, rules.maxCut())) {
            return new int[] {foundation + 1, Math.min(top, maxY)};
        }
        return cutRows(ring, foundation, top, maxY, rules);
    }

    /**
     * STR10b: whether a fill cell at row {@code y} that lies in another piece's box (a trail's or a decoration's under a
     * house) may be filled: only below the pad's {@code foundation} row, only where the other piece's template puts no
     * block ({@code otherBlock}), and only where the cell holds air or water ({@code open}). A structure block is never
     * replaced and nothing is cut inside another piece; without this a foundation column over a neighbour's box was left
     * over air.
     */
    public static boolean fillsForeign(int y, int foundation, boolean otherBlock, boolean open) {
        return y < foundation && !otherBlock && open;
    }

    /** Whether water {@code depth} rows deep under a building can be filled (reclaimed). */
    public static boolean reclaimable(int depth, Rules rules) {
        return depth >= 0 && depth <= rules.maxFillDepth();
    }

    /** A building's foundation row: its street's row, at most {@code maxPadStep} from the ground at its door. */
    public static int padRow(int streetRow, int ground, int maxPadStep) {
        return Math.max(ground - maxPadStep, Math.min(ground + maxPadStep, streetRow));
    }

    /** The Chebyshev distance of column ({@code x}, {@code z}) from the footprint (0 inside). */
    public static int ring(int x, int z, int minX, int minZ, int maxX, int maxZ) {
        int dx = x < minX ? minX - x : x > maxX ? x - maxX : 0;
        int dz = z < minZ ? minZ - z : z > maxZ ? z - maxZ : 0;
        return Math.max(dx, dz);
    }

    private static int[] none() {
        return new int[] {1, 0};
    }
}
