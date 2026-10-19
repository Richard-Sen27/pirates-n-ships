package com.richardsenger.piratesnships.mob.watch;

import com.richardsenger.piratesnships.mob.watch.WatchPosts.Post;
import com.richardsenger.piratesnships.world.outpost.GarrisonPosts.PlacedPiece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The watch's posts and waypoints read off a synthetic village (MOB7). */
class WatchPostsTest {

    private static PlacedPiece piece(String name, int x, int z, Rotation r) {
        return new PlacedPiece(name, new BlockPos(x, 64, z), r);
    }

    @Test
    void theDockHeadComesFirstThenTheSquaresInOrder() {
        List<PlacedPiece> pieces = List.of(piece("street", 100, 120, Rotation.NONE), piece("street_square_market", 140, 140, Rotation.NONE),
                piece("dock_head", 100, 100, Rotation.NONE), piece("house_small", 120, 120, Rotation.NONE),
                piece("street_square_well", 160, 160, Rotation.CLOCKWISE_90));
        List<Post> posts = WatchPosts.posts(pieces);
        assertEquals(3, posts.size(), "dock head and two squares; houses and streets hold no post");
        assertEquals(new Post(new BlockPos(102, 65, 109), Direction.SOUTH), posts.get(0), "the dock head's land side, facing inland");
        assertEquals(new Post(new BlockPos(147, 65, 144), Direction.NORTH), posts.get(1), "the market square's mouth");
        // turned 90° clockwise: local (7, 1, 4) -> (-4, 1, 7); north -> east
        assertEquals(new Post(new BlockPos(156, 65, 167), Direction.EAST), posts.get(2), "the well square, turned with its piece");
    }

    @Test
    void aRotatedDockHeadTurnsItsPost() {
        List<Post> posts = WatchPosts.posts(List.of(piece("dock_head", 0, 0, Rotation.CLOCKWISE_180)));
        assertEquals(new Post(new BlockPos(-2, 65, -9), Direction.NORTH), posts.get(0));
    }

    @Test
    void noDockHeadNoSquareNoPost() {
        assertTrue(WatchPosts.posts(List.of(piece("street", 0, 0, Rotation.NONE), piece("fort_gate", 0, 0, Rotation.NONE))).isEmpty());
        assertTrue(WatchPosts.postFor(List.of(), 0).isEmpty());
    }

    @Test
    void moreWatchmenThanPostsShareThemOneBlockApart() {
        List<Post> posts = List.of(new Post(new BlockPos(0, 1, 0), Direction.SOUTH), new Post(new BlockPos(10, 1, 10), Direction.NORTH));
        assertEquals(posts.get(0), WatchPosts.postFor(posts, 0).orElseThrow());
        assertEquals(posts.get(1), WatchPosts.postFor(posts, 1).orElseThrow());
        // south's clockwise side is west
        assertEquals(new Post(new BlockPos(-1, 1, 0), Direction.SOUTH), WatchPosts.postFor(posts, 2).orElseThrow());
        assertEquals(new Post(new BlockPos(11, 1, 10), Direction.NORTH), WatchPosts.postFor(posts, 3).orElseThrow());
        assertEquals(new Post(new BlockPos(-2, 1, 0), Direction.SOUTH), WatchPosts.postFor(posts, 4).orElseThrow());
    }

    @Test
    void everyStreetPieceHasAWaypointOnItsCrown() {
        for (String name : List.of("street", "street_long", "street_bend_left", "street_bend_right", "street_fork_left",
                "street_fork_right", "street_crossroads", "street_end", "street_end_green", "street_end_loop",
                "street_square_market", "street_square_well")) {
            assertTrue(WatchPosts.waypoint(piece(name, 0, 0, Rotation.NONE)).isPresent(), name);
        }
        assertTrue(WatchPosts.waypoint(piece("dock_head", 0, 0, Rotation.NONE)).isEmpty());
        assertTrue(WatchPosts.waypoint(piece("house_tall", 0, 0, Rotation.NONE)).isEmpty());
        assertEquals(new BlockPos(13, 65, 26), WatchPosts.waypoint(piece("street_long", 10, 20, Rotation.NONE)).orElseThrow());
    }

    @Test
    void aTownHasManyStreets() {
        List<PlacedPiece> village = new ArrayList<>(List.of(piece("dock_head", 0, 0, Rotation.NONE)));
        for (int i = 0; i < WatchPosts.TOWN_STREETS - 1; i++) village.add(piece("street", 0, 10 * i, Rotation.NONE));
        assertFalse(WatchPosts.town(village));
        assertEquals(2, WatchPosts.count(village, 2, 4));
        village.add(piece("street_long", 50, 0, Rotation.NONE));
        assertTrue(WatchPosts.town(village));
        assertEquals(4, WatchPosts.count(village, 2, 4));
    }
}
