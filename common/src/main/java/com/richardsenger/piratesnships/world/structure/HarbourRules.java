package com.richardsenger.piratesnships.world.structure;

/**
 * The rules of the harbour front (STR15, design.md §10.1 "Harbour fronts"), pure: the plan's heights in, yes or no out.
 * {@link HarbourPlanner} applies them.
 *
 * <ul>
 *     <li><b>A quay run's ground</b> ({@link #runFits}): the run stands at the dock head's paving row ({@code deck}, one
 *     above the sea surface) along the shore. Every column of its footprint is either land at most one row above the
 *     paving (the run's cave air cuts that bank back) or water at most {@code maxQuayDepth} deep (its pillars stand in
 *     the shallows), and the sea comes within {@link #SEA_REACH} blocks of its sea edge (a run that would leave the
 *     water behind, where the coast falls back, is not a quay).</li>
 *     <li><b>Pier spacing</b> ({@link #gap}): the clear water between two piers' decks, measured across the shore; a
 *     new pier keeps at least {@code pier_spacing} from every other.</li>
 * </ul>
 */
public final class HarbourRules {

    /** How far beyond a run's sea edge the sea must come. */
    public static final int SEA_REACH = 3;

    private HarbourRules() {
    }

    /**
     * Whether a run whose footprint is ({@code minX}, {@code minZ})..({@code maxX}, {@code maxZ}) may stand there:
     * {@code heights} gives each column's first free row (water there iff at most {@code seaSurface}), {@code deck} the
     * paving row, ({@code seaX}, {@code seaZ}) the step from its sea edge out to sea, {@code seaEdge} the coordinate of the
     * sea edge along that axis.
     */
    public static boolean runFits(LighthouseSites.Heights heights, int seaSurface, int deck, int maxQuayDepth,
                                  int minX, int minZ, int maxX, int maxZ, int seaX, int seaZ) {
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (!columnFits(heights.firstFree(x, z), seaSurface, deck, maxQuayDepth)) return false;
            }
        }
        // the sea within reach of the sea edge, somewhere along it
        int edgeX0 = seaX > 0 ? maxX : seaX < 0 ? minX : minX;
        int edgeX1 = seaX > 0 ? maxX : seaX < 0 ? minX : maxX;
        int edgeZ0 = seaZ > 0 ? maxZ : seaZ < 0 ? minZ : minZ;
        int edgeZ1 = seaZ > 0 ? maxZ : seaZ < 0 ? minZ : maxZ;
        for (int x = edgeX0; x <= edgeX1; x++) {
            for (int z = edgeZ0; z <= edgeZ1; z++) {
                for (int k = 0; k <= SEA_REACH; k++) {
                    if (heights.firstFree(x + seaX * k, z + seaZ * k) <= seaSurface) return true;
                }
            }
        }
        return false;
    }

    /** One column of a run: land at most a row over the paving, or water at most {@code maxQuayDepth} deep. */
    public static boolean columnFits(int firstFree, int seaSurface, int deck, int maxQuayDepth) {
        if (firstFree > seaSurface) return firstFree - 1 <= deck + 1;
        return seaSurface - firstFree + 1 <= maxQuayDepth;
    }

    /**
     * The clear water between two decks along one axis: the cells strictly between the intervals [{@code a0}, {@code a1}]
     * and [{@code b0}, {@code b1}] (negative when they overlap).
     */
    public static int gap(int a0, int a1, int b0, int b1) {
        return a1 < b0 ? b0 - a1 - 1 : b1 < a0 ? a0 - b1 - 1 : -1;
    }
}
