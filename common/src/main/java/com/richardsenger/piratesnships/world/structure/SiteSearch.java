package com.richardsenger.piratesnships.world.structure;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Where in its spread cell a port is built (STR10, design.md §10.1 "Port sites by pattern and terraforming"). The
 * spread grid gives the generating chunk; this scores points on a square lattice of {@code step} blocks within
 * {@code radius} of the chunk's middle ({@link SiteScore}) and ranks them, best first. Pure.
 *
 * <p><b>The reference window.</b> Vanilla records a structure start in the chunks within 8 chunks of the generating
 * chunk ({@code ChunkGenerator.createReferences}); a piece beyond them is never placed. A port's pieces lie within
 * {@code max_distance_from_center} of its start, its pier may grow by {@link #EXTENSION_REACH} (two extension sections,
 * STR7), and {@link #MARGIN} keeps half a chunk spare, so the radius is capped at
 * {@code 128 - max_distance_from_center - EXTENSION_REACH - MARGIN} ({@link #radiusCap}): 32 for the village and the
 * island (64), 0 for the outpost (96, which therefore keeps its chunk's middle).
 */
public final class SiteSearch {

    /** Vanilla's reference reach from the generating chunk, in blocks (8 chunks). */
    public static final int WINDOW = 128;
    /** Two extension sections of 12 blocks ({@link PierExtensions#MAX_SECTIONS}). */
    public static final int EXTENSION_REACH = PierExtensions.MAX_SECTIONS * 12;
    /** WG7b: how far an outpost's layout reaches from its start in practice (layout dumps: about 64, plus a piece). */
    public static final int OUTPOST_REACH = 72;
    /** Spare blocks inside the window. */
    public static final int MARGIN = 8;

    private SiteSearch() {
    }

    /** The largest radius a port with this {@code max_distance_from_center} may search. */
    public static int radiusCap(int maxDistanceFromCenter) {
        return Math.max(0, WINDOW - maxDistanceFromCenter - EXTENSION_REACH - MARGIN);
    }

    /**
     * Every lattice point within {@code radius} (a disc, the middle included) scored, best first: by score, then the
     * nearer to the middle, then by offset (x, then z), so the order is the same on every run.
     */
    public static List<SiteCandidate> rank(PortStructure.Terrain terrain, int seaSurface, int cx, int cz, int radius, int step,
                                           SiteScore.Params params) {
        return rank(terrain, seaSurface, cx, cz, radius, step, params, LavaRules.Lava.NONE, 0, SiteScore.OpenSea.ANY);
    }

    /** As {@link #rank(PortStructure.Terrain, int, int, int, int, int, SiteScore.Params)} with WG8's sea check alone. */
    public static List<SiteCandidate> rank(PortStructure.Terrain terrain, int seaSurface, int cx, int cz, int radius, int step,
                                           SiteScore.Params params, SiteScore.OpenSea openSea) {
        return rank(terrain, seaSurface, cx, cz, radius, step, params, LavaRules.Lava.NONE, 0, openSea);
    }

    /** As {@link #rank(PortStructure.Terrain, int, int, int, int, int, SiteScore.Params)} with STR20's lava penalty alone. */
    public static List<SiteCandidate> rank(PortStructure.Terrain terrain, int seaSurface, int cx, int cz, int radius, int step,
                                           SiteScore.Params params, LavaRules.Lava lava, int lavaMargin) {
        return rank(terrain, seaSurface, cx, cz, radius, step, params, lava, lavaMargin, SiteScore.OpenSea.ANY);
    }

    /**
     * As {@link #rank(PortStructure.Terrain, int, int, int, int, int, SiteScore.Params)} with STR20's lava penalty and
     * WG8's sea check.
     */
    public static List<SiteCandidate> rank(PortStructure.Terrain terrain, int seaSurface, int cx, int cz, int radius, int step,
                                           SiteScore.Params params, LavaRules.Lava lava, int lavaMargin, SiteScore.OpenSea openSea) {
        List<SiteCandidate> out = new ArrayList<>();
        int s = Math.max(1, step);
        int n = radius / s;
        for (int i = -n; i <= n; i++) {
            for (int j = -n; j <= n; j++) {
                int dx = i * s;
                int dz = j * s;
                if (dx * dx + dz * dz > radius * radius) continue;
                out.add(SiteScore.score(terrain, seaSurface, cx + dx, cz + dz, dx, dz, params, lava, lavaMargin, openSea));
            }
        }
        out.sort(ORDER);
        return out;
    }

    /** The search's order (see {@link #rank}). */
    public static final Comparator<SiteCandidate> ORDER = Comparator.comparingDouble(SiteCandidate::score).reversed()
            .thenComparingInt(SiteCandidate::distanceSqr).thenComparingInt(SiteCandidate::dx).thenComparingInt(SiteCandidate::dz);

    /**
     * The points to plan, best first: the {@code candidates} best that score at least {@code minScore} (and above 0);
     * none when the best scores less.
     */
    public static List<SiteCandidate> best(List<SiteCandidate> ranked, double minScore, int candidates) {
        List<SiteCandidate> out = new ArrayList<>();
        for (SiteCandidate c : ranked) {
            if (out.size() >= candidates || c.score() < minScore || c.score() <= 0) break;
            out.add(c);
        }
        return out;
    }

    /** {@code terrain} with every column it answered kept (a search reads most columns several times). Not thread safe. */
    public static PortStructure.Terrain cached(PortStructure.Terrain terrain) {
        Map<Long, Integer> memo = new HashMap<>();
        return (x, z) -> memo.computeIfAbsent(((long) x << 32) ^ (z & 0xFFFFFFFFL), k -> terrain.firstFree(x, z));
    }
}
