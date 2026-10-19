package com.richardsenger.piratesnships.mob.watch;

import com.richardsenger.piratesnships.world.outpost.GarrisonPosts;
import com.richardsenger.piratesnships.world.outpost.GarrisonPosts.PlacedPiece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Where the village watch stands and walks (MOB7), pure like {@code HarborMasterPosts}: read off the placed pieces of a
 * seafarer village, in each piece's local coordinates (y 0 the street row, so a watchman stands at y 1; pieces face
 * north, -z) and turned with the piece. The coordinates come from the BuildSpec sources in {@code art/structures/village/}.
 *
 * <ul>
 *   <li><b>Day posts</b> ({@link #posts}): the dock head's land side, where its street leaves inland (the
 *       {@code streethead_out} at (2, 0, 10): he stands at (2, 1, 9) between the quay's cargo and its lantern post,
 *       facing south up the street), then each square in jigsaw order, on the crown at the square's mouth (7, 1, 4),
 *       facing north down the street that comes in (the well's bench and the market's stalls are behind him). The lamp
 *       posts are no day posts: they are found in the world at night (the lamplighter's scan) and are the patrol's
 *       pauses ({@link WatchRoute#withLamps}).</li>
 *   <li><b>Waypoints</b> ({@link #WAYPOINTS}): one per street piece, on its cobbled crown: the middle of a straight, the
 *       middle of a bend's arc, the trunk of a fork, the crossing, the turning place of an end, the mouth of a square.</li>
 * </ul>
 * With more watchmen than posts the extra ones share a post, one block to its right per round ({@link #postFor}).
 */
public final class WatchPosts {

    public static final String DOCK_HEAD = "dock_head";
    public static final String MARKET_SQUARE = "street_square_market";
    public static final String WELL_SQUARE = "street_square_well";

    /**
     * A village is a town when it has at least this many street pieces (until the town plan says so itself): the
     * village's jigsaw reaches 64 blocks from the dock head, a typical village lays 6..12 street pieces.
     */
    public static final int TOWN_STREETS = 16;

    /** A post: the block a watchman stands in and the way he faces (local or world, by context). */
    public record Post(BlockPos pos, Direction facing) {
    }

    public static final Post DOCK_HEAD_POST = new Post(new BlockPos(2, 1, 9), Direction.SOUTH);
    public static final Post SQUARE_POST = new Post(new BlockPos(7, 1, 4), Direction.NORTH);

    /** The pieces with a day post, by name. */
    public static final Map<String, Post> POSTS = Map.of(DOCK_HEAD, DOCK_HEAD_POST, MARKET_SQUARE, SQUARE_POST,
            WELL_SQUARE, SQUARE_POST);

    /** One waypoint of the night round per street piece, local (y 1), on the cobbled crown. */
    public static final Map<String, BlockPos> WAYPOINTS = Map.ofEntries(
            Map.entry("street", new BlockPos(3, 1, 3)),
            Map.entry("street_long", new BlockPos(3, 1, 6)),
            Map.entry("street_bend_left", new BlockPos(5, 1, 5)),
            Map.entry("street_bend_right", new BlockPos(5, 1, 5)),
            Map.entry("street_fork_left", new BlockPos(3, 1, 6)),
            Map.entry("street_fork_right", new BlockPos(7, 1, 6)),
            Map.entry("street_crossroads", new BlockPos(5, 1, 5)),
            Map.entry("street_end", new BlockPos(3, 1, 1)),
            Map.entry("street_end_green", new BlockPos(3, 1, 1)),
            Map.entry("street_end_loop", new BlockPos(5, 1, 2)),
            Map.entry(MARKET_SQUARE, new BlockPos(7, 1, 4)),
            Map.entry(WELL_SQUARE, new BlockPos(7, 1, 4)));

    private WatchPosts() {
    }

    /** The day posts of a village made of {@code pieces} (world): the dock head's first, then the squares in order. */
    public static List<Post> posts(List<PlacedPiece> pieces) {
        List<Post> docks = new ArrayList<>(), squares = new ArrayList<>();
        for (PlacedPiece piece : pieces) {
            Post local = POSTS.get(piece.name());
            if (local == null) continue;
            Post world = new Post(GarrisonPosts.toWorld(piece, local.pos()), piece.rotation().rotate(local.facing()));
            (DOCK_HEAD.equals(piece.name()) ? docks : squares).add(world);
        }
        List<Post> out = new ArrayList<>(docks.isEmpty() ? List.of() : List.of(docks.get(0)));
        out.addAll(squares);
        return out;
    }

    /**
     * The post of watchman {@code slot} among {@code posts}: post {@code slot % n}; a watchman of a later round stands
     * one block further to the post's right per round. Empty without posts.
     */
    public static Optional<Post> postFor(List<Post> posts, int slot) {
        if (posts.isEmpty() || slot < 0) return Optional.empty();
        Post p = posts.get(slot % posts.size());
        int round = slot / posts.size();
        if (round == 0) return Optional.of(p);
        return Optional.of(new Post(p.pos().relative(p.facing().getClockWise(), round), p.facing()));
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

    /** Whether the village made of {@code pieces} counts as a town ({@link #TOWN_STREETS} street pieces or more). */
    public static boolean town(List<PlacedPiece> pieces) {
        return waypoints(pieces).size() >= TOWN_STREETS;
    }

    /** How many watchmen the village gets: {@code townCount} for a town, else {@code count}. */
    public static int count(List<PlacedPiece> pieces, int count, int townCount) {
        return town(pieces) ? townCount : count;
    }
}
