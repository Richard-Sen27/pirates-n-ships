package com.richardsenger.piratesnships.audio.ambience;

import java.util.regex.Pattern;

/**
 * The room of a seafarer village's tavern or inn (AUD2), pure: the piece's block bounds (inclusive), and how loud its
 * murmur is for a listener: full inside while at least {@code tavern_min_residents} villagers are in, muffled
 * ({@link #MUFFLED}) within {@link #MUFFLE_RANGE} blocks outside its walls (by the door), else silent; an empty tavern
 * is quiet.
 */
public record TavernRoom(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {

    /** The gain outside the walls, near the door. */
    public static final double MUFFLED = 0.25;
    /** How far outside the walls the murmur is still heard, in blocks. */
    public static final double MUFFLE_RANGE = 6;
    /** The pieces that are taverns: the village's tavern and inn ({@code pirates_n_ships:village/tavern}). */
    private static final Pattern TAVERN_PIECE = Pattern.compile("pirates_n_ships:village/(tavern|inn)\\b");

    public TavernRoom {
        if (maxX < minX || maxY < minY || maxZ < minZ) throw new IllegalArgumentException("empty room");
    }

    /** Whether the jigsaw element named {@code element} (its {@code toString()}) is a tavern piece. */
    public static boolean isTavern(String element) {
        return TAVERN_PIECE.matcher(element).find();
    }

    /** Whether the point lies inside the room (the blocks' full volume). */
    public boolean contains(double x, double y, double z) {
        return x >= minX && x < maxX + 1 && y >= minY && y < maxY + 1 && z >= minZ && z < maxZ + 1;
    }

    /** How far the point is outside the room, in blocks (0 inside). */
    public double outside(double x, double y, double z) {
        double dx = Math.max(Math.max(minX - x, 0), x - (maxX + 1));
        double dy = Math.max(Math.max(minY - y, 0), y - (maxY + 1));
        double dz = Math.max(Math.max(minZ - z, 0), z - (maxZ + 1));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public double centreX() {
        return (minX + maxX + 1) / 2.0;
    }

    public double centreY() {
        return minY + 1.5; // head height above the floor, not the roof's middle
    }

    public double centreZ() {
        return (minZ + maxZ + 1) / 2.0;
    }

    /** The murmur's gain for a listener {@code outside} blocks out of the room with {@code residents} villagers in. */
    public static double gain(double outside, int residents, int minResidents) {
        if (residents < Math.max(0, minResidents)) return 0;
        if (outside <= 0) return 1;
        return outside <= MUFFLE_RANGE ? MUFFLED : 0;
    }

    /** One step of a fade from {@code current} towards {@code target}, {@code fadeTicks} ticks for the full range. */
    public static double fade(double current, double target, int fadeTicks) {
        double step = 1.0 / Math.max(1, fadeTicks);
        if (current < target) return Math.min(target, current + step);
        return Math.max(target, current - step);
    }
}
