package com.richardsenger.piratesnships.mob.seagull;

/**
 * When the natural spawner adds a flock (MOB8), pure: by day and out of a storm, at an anchor (a port within
 * {@link #PORT_RANGE} blocks, a ship at sea, a wreck) that has fewer than {@code max_per_anchor} gulls, for a player
 * with fewer than {@code max_near_player} gulls around, with {@code spawn_chance_per_minute} spread over the attempts
 * of a minute.
 */
public final class SeagullSpawnRules {

    /** Blocks from a port's bounds within which it is an anchor. */
    public static final int PORT_RANGE = 96;
    /** Blocks from the player within which a ship at sea is an anchor. */
    public static final int SHIP_RANGE = 96;
    /** Chunks around the player searched for wrecks. */
    public static final int WRECK_CHUNKS = 3;
    /** Blocks around the player within which gulls count towards {@code max_near_player}. */
    public static final int NEAR_PLAYER = 128;
    /** Ticks between two spawn attempts per player. */
    public static final int ATTEMPT_TICKS = 20;

    /** The spawn settings ({@code mobs.seagulls.*}). */
    public record Settings(boolean enabled, double chancePerMinute, int maxPerAnchor, int maxNearPlayer) {
    }

    private SeagullSpawnRules() {
    }

    /** The chance of one attempt every {@code attemptTicks} ticks such that a minute's attempts add up to {@code perMinute}. */
    public static double attemptChance(double perMinute, int attemptTicks) {
        if (perMinute <= 0) return 0;
        if (perMinute >= 1) return 1;
        double attempts = 1200.0 / Math.max(1, attemptTicks);
        return 1 - Math.pow(1 - perMinute, 1 / attempts);
    }

    /** How many gulls may still come to an anchor that has {@code atAnchor}, for a player with {@code nearPlayer} around. */
    public static int room(Settings s, int atAnchor, int nearPlayer) {
        if (!s.enabled()) return 0;
        return Math.max(0, Math.min(s.maxPerAnchor() - atAnchor, s.maxNearPlayer() - nearPlayer));
    }

    /**
     * The size of the flock to spawn now (0: none): out of a storm, by day, with room, and when the attempt's uniform
     * {@code roll} falls under the attempt chance; {@code sizeRoll} picks the size.
     */
    public static int spawn(Settings s, long dayTime, float thunder, int atAnchor, int nearPlayer, double roll, double sizeRoll) {
        if (!SeagullTime.active(dayTime, thunder)) return 0;
        int room = room(s, atAnchor, nearPlayer);
        if (room <= 0 || roll >= attemptChance(s.chancePerMinute(), ATTEMPT_TICKS)) return 0;
        return FlockRules.flockSize(sizeRoll, room);
    }
}
