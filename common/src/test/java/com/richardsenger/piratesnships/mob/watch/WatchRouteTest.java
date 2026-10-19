package com.richardsenger.piratesnships.mob.watch;

import com.richardsenger.piratesnships.mob.MobConfig;
import com.richardsenger.piratesnships.mob.sailor.SailorLooks;
import com.richardsenger.piratesnships.mob.watch.WatchRoute.Stop;
import com.richardsenger.piratesnships.world.outpost.GarrisonPosts.PlacedPiece;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The watch's night round, its lamp pauses and its hours (MOB7), and the defaults it relies on. */
class WatchRouteTest {

    private static BlockPos p(int x, int z) {
        return new BlockPos(x, 65, z);
    }

    @Test
    void theRoundGoesToTheNearestStreetNext() {
        List<BlockPos> route = WatchRoute.order(p(0, 0), List.of(p(30, 0), p(10, 0), p(10, 20), p(20, 0)));
        assertEquals(List.of(p(10, 0), p(20, 0), p(30, 0), p(10, 20)), route);
        assertTrue(WatchRoute.order(p(0, 0), List.of()).isEmpty());
    }

    @Test
    void theRoundOverAVillagesStreetsStartsAtTheDockHead() {
        List<PlacedPiece> pieces = List.of(new PlacedPiece("street_long", p(0, 40), Rotation.NONE),
                new PlacedPiece("street", p(0, 12), Rotation.NONE), new PlacedPiece("dock_head", p(0, 0), Rotation.NONE),
                new PlacedPiece("street_crossroads", p(0, 25), Rotation.NONE));
        BlockPos start = WatchPosts.posts(pieces).get(0).pos();
        List<BlockPos> route = WatchRoute.order(start, WatchPosts.waypoints(pieces));
        assertEquals(List.of(new BlockPos(3, 66, 15), new BlockPos(5, 66, 30), new BlockPos(3, 66, 46)), route);
    }

    @Test
    void lampPostsAreVisitedAfterTheirNearestWaypoint() {
        List<BlockPos> route = List.of(p(0, 0), p(20, 0), p(40, 0));
        List<BlockPos> lamps = List.of(p(22, 3), p(41, -5), p(19, 1), p(100, 100));
        List<Stop> stops = WatchRoute.withLamps(route, lamps, WatchRoute.LAMP_RADIUS);
        assertEquals(List.of(new Stop(p(0, 0), false), new Stop(p(20, 0), false), new Stop(p(19, 1), true), new Stop(p(22, 3), true),
                new Stop(p(40, 0), false), new Stop(p(41, -5), true)), stops, "nearest lamp first, the far one left out");
        assertEquals(route.size(), WatchRoute.withLamps(route, List.of(), 8).size(), "no lamps: the waypoints alone");
    }

    @Test
    void theRoundIsALoop() {
        assertEquals(1, WatchRoute.next(0, 3));
        assertEquals(0, WatchRoute.next(2, 3));
        assertEquals(0, WatchRoute.next(0, 0));
    }

    @Test
    void theWatchWalksAtNight() {
        assertFalse(WatchRoute.patrolling(6000, 13000, 23000), "noon");
        assertTrue(WatchRoute.patrolling(13000, 13000, 23000), "dusk");
        assertTrue(WatchRoute.patrolling(18000 + 24000L * 5, 13000, 23000), "midnight of a later day");
        assertFalse(WatchRoute.patrolling(23000, 13000, 23000), "dawn");
        assertTrue(WatchRoute.patrolling(500, 22000, 1000), "across sunrise");
        assertFalse(WatchRoute.patrolling(5000, 22000, 1000));
        assertFalse(WatchRoute.patrolling(5000, 7000, 7000), "equal hours: never");
    }

    @Test
    void defaults() {
        assertFalse(MobConfig.MONSTERS_ATTACK_NPCS.get(), "villages are safe from monsters by default");
        assertTrue(WatchConfig.ENABLED.get());
        assertEquals(2, (int) WatchConfig.COUNT.get());
        assertEquals(4, (int) WatchConfig.TOWN_COUNT.get());
        assertEquals(0.5, (double) WatchConfig.MUSKET_SHARE.get());
        assertEquals(24.0, (double) WatchConfig.DEFEND_RANGE.get());
        assertEquals(13000, (int) WatchConfig.PATROL_FROM.get());
        assertEquals(23000, (int) WatchConfig.PATROL_UNTIL.get());
        assertEquals(3, (int) WatchConfig.RESPAWN_DAYS.get());
        assertTrue(WatchConfig.LANTERN.get());
    }

    @Test
    void theWatchCoatIsALookOfItsOwn() {
        assertEquals("sailor_watch", SailorLooks.texture(SailorLooks.WATCH));
        assertEquals(SailorLooks.WATCH, SailorLooks.ofTexture("sailor_watch").orElseThrow(), "kept through hiring and dismissal");
        assertEquals(SailorLooks.WATCH, SailorLooks.clamp(SailorLooks.WATCH));
        assertTrue(SailorLooks.bones(SailorLooks.WATCH).isEmpty());
        for (int i = 0; i < 200; i++) {
            assertTrue(SailorLooks.roll(net.minecraft.util.RandomSource.create(i), true) < SailorLooks.COUNT, "never rolled");
        }
    }
}
