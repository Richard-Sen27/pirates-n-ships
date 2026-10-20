package com.richardsenger.piratesnships.mob.watch;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.richardsenger.piratesnships.world.outpost.GarrisonPosts;
import com.richardsenger.piratesnships.world.outpost.GarrisonPosts.PlacedPiece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Where the village watch stands and walks (MOB7, MOB7b), pure like {@code HarborMasterPosts}: read off the placed pieces
 * of a seafarer village, in each piece's local coordinates (y 0 the street row, so a watchman stands at y 1; pieces face
 * north, -z) and turned with the piece. The coordinates come from the BuildSpec sources in {@code art/structures/village/}.
 *
 * <ul>
 *   <li><b>Day posts</b> ({@link #POSTS}, MOB7b): beside the way, never on it (the human, 2026-10-19: four watchmen stood
 *       in a row across the dock head's street). The dock head has two flanking its street mouth on the quay's paving,
 *       facing up the street: (0, 1, 9) beside the cargo and (4, 1, 10) beside the lantern post (the street leaves at
 *       {@code streethead_out} (2, 0, 10), its crown x 1..3). Each square has two at its edge facing the square: the well
 *       square west of the well (2, 1, 6) and by the east bench (12, 1, 10), the market under its two awnings beside the
 *       vendors (3, 1, 8) and (11, 1, 7), the town's fountain square behind its benches (3, 1, 11) and (13, 1, 11).
 *       {@link #WAYS} are the walked lines of these pieces (the street's centre line, the ways round the well and the
 *       fountain, round the stalls, the paths to the buildings, the quay's way to the pier and the hut); no post lies
 *       within {@link #WAY_HALF_WIDTH} of one ({@code WatchPostsTest} checks it against the committed templates too). The
 *       lamp posts are no day posts: they are found in the world at night (the lamplighter's scan) and are the patrol's
 *       pauses ({@link WatchRoute#withLamps}).</li>
 *   <li><b>Waypoints</b> ({@link #WAYPOINTS}): one per street piece, on its cobbled crown: the middle of a straight, the
 *       middle of a bend's arc, the trunk of a fork, the crossing, the turning place of an end, the mouth of a square.</li>
 * </ul>
 * One watchman per post at most: {@link #postFor} gives the extra ones no post (they walk, {@link WatchDuty}).
 */
public final class WatchPosts {

    public static final String DOCK_HEAD = "dock_head";
    public static final String MARKET_SQUARE = "street_square_market";
    public static final String WELL_SQUARE = "street_square_well";
    /** STR11: the town's second square. */
    public static final String FOUNTAIN_SQUARE = "street_square_fountain";

    /**
     * A village is a town when it has one of the {@link #TOWN_PIECES} or at least this many street pieces: the village's
     * jigsaw reaches 64 blocks from the dock head, a typical village lays 6..12 street pieces.
     */
    public static final int TOWN_STREETS = 16;
    /** STR11: pieces only a town draws. */
    public static final Set<String> TOWN_PIECES = Set.of(FOUNTAIN_SQUARE, "street_fork_dock_left", "street_fork_dock_right",
            "town_hall", "warehouse_large", "row_houses");

    /** A post: the block a watchman stands in and the way he faces (local or world, by context). */
    public record Post(BlockPos pos, Direction facing) {

        public static final Codec<Post> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Post::pos),
                Direction.CODEC.fieldOf("facing").forGetter(Post::facing)
        ).apply(i, Post::new));
    }

    /** A walked line of a piece (local x, z of its two ends). */
    public record Way(double x0, double z0, double x1, double z1) {

        /** The horizontal distance from the cell (x, z) to this line. */
        public double distance(double x, double z) {
            double dx = x1 - x0, dz = z1 - z0;
            double len = dx * dx + dz * dz;
            double t = len == 0 ? 0 : Math.max(0, Math.min(1, ((x - x0) * dx + (z - z0) * dz) / len));
            return Math.hypot(x - (x0 + t * dx), z - (z0 + t * dz));
        }
    }

    /** A cell within this distance of a {@link Way} is on it: three blocks wide, the street crown's {@code CROWN}. */
    public static final double WAY_HALF_WIDTH = 1.3;

    /** The day posts of each piece that has some, its first post first. */
    public static final Map<String, List<Post>> POSTS = Map.of(
            DOCK_HEAD, List.of(post(0, 9, Direction.SOUTH), post(4, 10, Direction.SOUTH)),
            WELL_SQUARE, List.of(post(2, 6, Direction.EAST), post(12, 10, Direction.WEST)),
            MARKET_SQUARE, List.of(post(3, 8, Direction.EAST), post(11, 7, Direction.WEST)),
            FOUNTAIN_SQUARE, List.of(post(3, 11, Direction.EAST), post(13, 11, Direction.WEST)));

    /** The walked lines of the pieces with posts (local), which their posts keep clear of. */
    public static final Map<String, List<Way>> WAYS = Map.of(
            // the street mouth up the quay, past the barrels to the pier landing, along the hut to its door and the shore
            DOCK_HEAD, List.of(new Way(2, 10, 2, 7), new Way(2, 7, 4, 3), new Way(4, 3, 5, 0), new Way(4, 3, 10, 3)),
            // the street through, round the well both sides, the buildings and decorations at the sides
            WELL_SQUARE, List.of(new Way(7, 0, 7, 14), new Way(5, 5, 5, 11), new Way(9, 5, 9, 11), new Way(0, 8, 14, 8),
                    new Way(0, 12, 5, 12), new Way(9, 4, 14, 4)),
            // the street into the aisle and on to the south building, round the stalls north and south to the side ones,
            // the notice board's front
            MARKET_SQUARE, List.of(new Way(7, 0, 7, 14), new Way(1, 5, 13, 5), new Way(1, 10, 13, 10), new Way(0, 8, 1, 8),
                    new Way(1, 5, 1, 10), new Way(13, 5, 13, 10), new Way(13, 8, 14, 8), new Way(3, 11, 4, 11),
                    new Way(0, 12, 1, 12), new Way(13, 12, 14, 12)),
            // the street through, round the fountain both sides, the stalls' customers, the buildings and decorations
            FOUNTAIN_SQUARE, List.of(new Way(8, 0, 8, 16), new Way(5, 6, 5, 12), new Way(11, 6, 11, 12),
                    new Way(5, 4, 11, 4), new Way(0, 9, 16, 9), new Way(0, 13, 16, 13)));

    /** One waypoint of the round per street piece, local (y 1), on the cobbled crown. */
    public static final Map<String, BlockPos> WAYPOINTS = Map.ofEntries(
            Map.entry("street", new BlockPos(3, 1, 3)),
            Map.entry("street_long", new BlockPos(3, 1, 6)),
            Map.entry("street_bend_left", new BlockPos(5, 1, 5)),
            Map.entry("street_bend_right", new BlockPos(5, 1, 5)),
            Map.entry("street_fork_left", new BlockPos(3, 1, 6)),
            Map.entry("street_fork_right", new BlockPos(7, 1, 6)),
            Map.entry("street_fork_dock_left", new BlockPos(3, 1, 6)),
            Map.entry("street_fork_dock_right", new BlockPos(7, 1, 6)),
            Map.entry("street_crossroads", new BlockPos(5, 1, 5)),
            Map.entry("street_end", new BlockPos(3, 1, 1)),
            Map.entry("street_end_green", new BlockPos(3, 1, 1)),
            Map.entry("street_end_loop", new BlockPos(5, 1, 2)),
            // STR13: the stair streets' lower landing (row 0, z 1; every rise climbs from z 2 on)
            Map.entry("street_stairs_2", new BlockPos(3, 1, 1)),
            Map.entry("street_stairs_3", new BlockPos(3, 1, 1)),
            Map.entry("street_stairs_4", new BlockPos(3, 1, 1)),
            Map.entry(MARKET_SQUARE, new BlockPos(7, 1, 4)),
            Map.entry(WELL_SQUARE, new BlockPos(7, 1, 4)),
            Map.entry(FOUNTAIN_SQUARE, new BlockPos(8, 1, 4)));

    private WatchPosts() {
    }

    private static Post post(int x, int z, Direction facing) {
        return new Post(new BlockPos(x, 1, z), facing);
    }

    /**
     * The day posts of a village made of {@code pieces} (world): the (first) dock head's two first, then the first post
     * of each square in jigsaw order, then their second posts, so a small watch stands at the dock head first.
     */
    public static List<Post> posts(List<PlacedPiece> pieces) {
        List<Post> docks = new ArrayList<>(), first = new ArrayList<>(), second = new ArrayList<>();
        boolean dockSeen = false;
        for (PlacedPiece piece : pieces) {
            List<Post> local = POSTS.get(piece.name());
            if (local == null) continue;
            boolean dock = DOCK_HEAD.equals(piece.name());
            if (dock && dockSeen) continue;
            for (int i = 0; i < local.size(); i++) {
                Post p = local.get(i);
                Post world = new Post(GarrisonPosts.toWorld(piece, p.pos()), piece.rotation().rotate(p.facing()));
                (dock ? docks : i == 0 ? first : second).add(world);
            }
            dockSeen |= dock;
        }
        List<Post> out = new ArrayList<>(docks);
        out.addAll(first);
        out.addAll(second);
        return out;
    }

    /** The post of watchman {@code slot} among {@code posts}: one each; empty beyond them (the extra ones walk). */
    public static Optional<Post> postFor(List<Post> posts, int slot) {
        if (slot < 0 || slot >= posts.size()) return Optional.empty();
        return Optional.of(posts.get(slot));
    }

    /** Whether the local cell (x, z) of a piece called {@code name} lies on one of its {@link #WAYS}. */
    public static boolean onWay(String name, int x, int z) {
        for (Way w : WAYS.getOrDefault(name, List.of())) {
            if (w.distance(x, z) <= WAY_HALF_WIDTH) return true;
        }
        return false;
    }

    /** Whether the world cell {@code pos} lies on a way of one of {@code pieces} ({@link #WAYS}, pieces with posts). */
    public static boolean onWay(List<PlacedPiece> pieces, BlockPos pos) {
        for (PlacedPiece piece : pieces) {
            if (!WAYS.containsKey(piece.name())) continue;
            BlockPos local = pos.subtract(piece.origin()).rotate(inverse(piece.rotation()));
            if (onWay(piece.name(), local.getX(), local.getZ())) return true;
        }
        return false;
    }

    private static Rotation inverse(Rotation r) {
        return switch (r) {
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
            default -> r;
        };
    }

    /** The night round's waypoint of a street piece (world), or empty for any other piece. */
    public static Optional<BlockPos> waypoint(PlacedPiece piece) {
        BlockPos local = WAYPOINTS.get(piece.name());
        return local == null ? Optional.empty() : Optional.of(GarrisonPosts.toWorld(piece, local));
    }

    /** The waypoints of every street piece of {@code pieces} (world), in jigsaw order. */
    public static List<BlockPos> waypoints(List<PlacedPiece> pieces) {
        List<BlockPos> out = new ArrayList<>();
        for (PlacedPiece p : pieces) waypoint(p).ifPresent(out::add);
        return out;
    }

    /**
     * Whether the village made of {@code pieces} counts as a town: one of the {@link #TOWN_PIECES}, or
     * {@link #TOWN_STREETS} street pieces or more.
     */
    public static boolean town(List<PlacedPiece> pieces) {
        for (PlacedPiece p : pieces) {
            if (TOWN_PIECES.contains(p.name())) return true;
        }
        return waypoints(pieces).size() >= TOWN_STREETS;
    }

    /** How many watchmen the village gets: {@code townCount} for a town, else {@code count}. */
    public static int count(List<PlacedPiece> pieces, int count, int townCount) {
        return town(pieces) ? townCount : count;
    }
}
