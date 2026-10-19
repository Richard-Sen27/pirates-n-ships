package com.richardsenger.piratesnships.mob.kraken;

/**
 * The fight numbers of one {@link KrakenVariant} (KRK2, docs/design.md §12), pure: the kraken's come from
 * {@code mobs.kraken} ({@link Base}), the elder's are the kraken's times the {@code mobs.kraken.elder} factors, or the
 * elder's own value where the config gives one ({@link Elder}). {@link KrakenConfig#stats} builds them from the live
 * config.
 *
 * @param scale              size of the body, its hit boxes and its model (the {@code SCALE} attribute)
 * @param maxHealth          base of {@code MAX_HEALTH}
 * @param armour             base of {@code ARMOR}
 * @param reach              blocks a tentacle reaches from its root
 * @param gripForce          m/s² of one grip (as {@code mobs.kraken.grip_force})
 * @param massCap            ship mass up to which a grip pulls with the full force (as {@code hazards.max_ship_mass_effect})
 * @param maxGrips           most tentacles gripping a hull at once
 * @param mastStrikeInterval ticks between two broken mast blocks
 * @param swipeDamage        damage of a deck swipe
 * @param attackDuration     ticks of attacking before it gives up
 * @param retreatFraction    health fraction below which it retreats
 * @param lurkDepth          blocks under the surface its body's bottom keeps while lurking
 */
public record KrakenStats(double scale, double maxHealth, double armour, double reach, double gripForce, double massCap,
                          int maxGrips, int mastStrikeInterval, double swipeDamage, int attackDuration, double retreatFraction,
                          double lurkDepth) {

    /** The kraken's health (K1a). */
    public static final double KRAKEN_HEALTH = 300.0;
    /** The kraken's armour (K1a). */
    public static final double KRAKEN_ARMOUR = 8.0;
    /** The elder lurks this much deeper than the kraken (its body is taller). */
    public static final double ELDER_LURK_FACTOR = 1.5;

    /** The kraken's numbers ({@code mobs.kraken}, {@code hazards.max_ship_mass_effect}, {@link Kraken#LURK_DEPTH}). */
    public record Base(double reach, double gripForce, double massCap, int maxGrips, int mastStrikeInterval, double swipeDamage,
                       int attackDuration, double retreatFraction, double lurkDepth) { }

    /** The elder's settings ({@code mobs.kraken.elder}): factors on the kraken's numbers, or its own values. */
    public record Elder(double scale, double health, double armour, double reachFactor, double gripFactor, double massCapFactor,
                        int maxGrips, double mastStrikeFactor, double swipeDamageFactor, double attackDurationFactor,
                        double retreatFraction) {
        /** The defaults of {@code mobs.kraken.elder} (docs/design.md §12). */
        public static final Elder DEFAULTS = new Elder(2.2, 900.0, 12.0, 2.0, 2.0, 2.5, 6, 0.5, 2.0, 2.0, 0.2);
    }

    /** The numbers of {@code variant}. */
    public static KrakenStats of(KrakenVariant variant, Base b, Elder e) {
        if (variant != KrakenVariant.ELDER) {
            return new KrakenStats(1.0, KRAKEN_HEALTH, KRAKEN_ARMOUR, b.reach(), b.gripForce(), b.massCap(),
                    clampGrips(b.maxGrips()), Math.max(1, b.mastStrikeInterval()), b.swipeDamage(), Math.max(1, b.attackDuration()),
                    b.retreatFraction(), b.lurkDepth());
        }
        return new KrakenStats(e.scale(), e.health(), e.armour(), b.reach() * e.reachFactor(), b.gripForce() * e.gripFactor(),
                b.massCap() * e.massCapFactor(), clampGrips(e.maxGrips()),
                Math.max(1, (int) Math.round(b.mastStrikeInterval() * e.mastStrikeFactor())), b.swipeDamage() * e.swipeDamageFactor(),
                Math.max(1, (int) Math.round(b.attackDuration() * e.attackDurationFactor())), e.retreatFraction(),
                b.lurkDepth() * ELDER_LURK_FACTOR);
    }

    private static int clampGrips(int n) {
        return Math.max(0, Math.min(KrakenTentacles.COUNT, n));
    }
}
