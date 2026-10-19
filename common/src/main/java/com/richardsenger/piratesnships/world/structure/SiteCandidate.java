package com.richardsenger.piratesnships.world.structure;

import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

/**
 * One scored point of a port's site search (STR10, {@link SiteSearch}): its column, its offset from the generating
 * chunk's middle, its score (0 to 1, {@link SiteScore}) with the parts it is made of, and the side its best shore faces
 * ({@code null} when no side qualifies, score 0). Pure data.
 */
public record SiteCandidate(int x, int z, int dx, int dz, double score, @Nullable Direction sea, double seaRun, double berth,
                            double land, double flat) {

    /** A point without a usable shore. */
    public static SiteCandidate none(int x, int z, int dx, int dz) {
        return new SiteCandidate(x, z, dx, dz, 0.0, null, 0.0, 0.0, 0.0, 0.0);
    }

    /** The squared distance of the point from the chunk's middle (the tie-break: nearer first). */
    public int distanceSqr() {
        return dx * dx + dz * dz;
    }
}
