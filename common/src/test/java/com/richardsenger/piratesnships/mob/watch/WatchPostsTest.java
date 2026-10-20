package com.richardsenger.piratesnships.mob.watch;

import com.richardsenger.piratesnships.mob.watch.WatchPosts.Post;
import com.richardsenger.piratesnships.world.outpost.GarrisonPosts.PlacedPiece;
import com.richardsenger.piratesnships.world.structure.StandAloneOps;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The watch's posts and waypoints (MOB7), and since MOB7b posts beside the way, checked against the real pieces. */
class WatchPostsTest {

    private static Path root;

    @BeforeAll
    static void setUp() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        root = StandAloneOps.root();
    }

    private static PlacedPiece piece(String name, int x, int z, Rotation r) {
        return new PlacedPiece(name, new BlockPos(x, 64, z), r);
    }

    /** A committed village piece: its block names and states by local position (mod blocks read as air states). */
    private record Template(int[] size, Map<BlockPos, BlockState> blocks, Map<BlockPos, String> names) {
        BlockState at(BlockPos pos) {
            return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
        }

        boolean air(BlockPos pos) {
            String n = names.getOrDefault(pos, "minecraft:air");
            return n.equals("minecraft:air") || n.equals("minecraft:cave_air");
        }
    }

    private static Template template(String name) throws IOException {
        CompoundTag tag = NbtIo.readCompressed(root.resolve("common/src/main/resources/data/pirates_n_ships/structure/village/"
                + name + ".nbt"), NbtAccounter.unlimitedHeap());
        ListTag sizeTag = tag.getList("size", Tag.TAG_INT);
        int[] size = {sizeTag.getInt(0), sizeTag.getInt(1), sizeTag.getInt(2)};
        ListTag palette = tag.getList("palette", Tag.TAG_COMPOUND);
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        Map<BlockPos, String> names = new HashMap<>();
        for (Tag t : tag.getList("blocks", Tag.TAG_COMPOUND)) {
            CompoundTag b = (CompoundTag) t;
            ListTag p = b.getList("pos", Tag.TAG_INT);
            BlockPos pos = new BlockPos(p.getInt(0), p.getInt(1), p.getInt(2));
            CompoundTag state = palette.getCompound(b.getInt("state"));
            names.put(pos, state.getString("Name"));
            blocks.put(pos, NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), state));
        }
        return new Template(size, blocks, names);
    }

    /**
     * MOB7b: every day post of the real pieces stands on a sturdy floor with two free blocks above, inside its piece, off
     * every walked way of the piece and off the street crown's blocks where a street runs through, and no two posts of a
     * piece are neighbours (no row across a street).
     */
    @Test
    void everyPostStandsBesideTheWayOnFirmGround() throws IOException {
        Set<String> crown = Set.of("minecraft:cobblestone", "minecraft:mossy_cobblestone", "minecraft:andesite");
        for (Map.Entry<String, List<Post>> e : WatchPosts.POSTS.entrySet()) {
            Template t = template(e.getKey());
            assertTrue(WatchPosts.WAYS.containsKey(e.getKey()), e.getKey() + " lists its ways");
            List<Post> posts = e.getValue();
            assertEquals(2, posts.size(), e.getKey() + " has two posts");
            for (Post post : posts) {
                BlockPos p = post.pos();
                String where = e.getKey() + " " + p.toShortString();
                assertTrue(p.getX() >= 0 && p.getX() < t.size()[0] && p.getZ() >= 0 && p.getZ() < t.size()[2] && p.getY() == 1,
                        where + " lies inside the piece on the street row");
                assertFalse(WatchPosts.onWay(e.getKey(), p.getX(), p.getZ()), where + " lies on a walked way");
                for (BlockPos room : List.of(p, p.above())) {
                    assertTrue(t.air(room), where + ": " + room.toShortString() + " is free, found " + t.names().get(room));
                }
                BlockState below = t.at(p.below());
                assertFalse(below.isAir(), where + " has a floor (" + t.names().get(p.below()) + ")");
                assertTrue(below.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP),
                        where + " stands on a sturdy block, found " + t.names().get(p.below()));
                // the street's crown: a crown block within the street's width of the piece's first way (the street)
                WatchPosts.Way street = WatchPosts.WAYS.get(e.getKey()).get(0);
                assertFalse(crown.contains(t.names().get(p.below())) && street.distance(p.getX(), p.getZ()) <= 1.5,
                        where + " stands on the street's crown");
            }
            for (int i = 0; i < posts.size(); i++) {
                for (int j = i + 1; j < posts.size(); j++) {
                    BlockPos a = posts.get(i).pos(), b = posts.get(j).pos();
                    assertTrue(Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getZ() - b.getZ())) >= 3,
                            e.getKey() + ": posts " + a.toShortString() + " and " + b.toShortString() + " stand side by side");
                }
            }
        }
    }

    /** MOB7b: the ways are where people walk: the street mouth of the dock head and the crown of the squares are on them. */
    @Test
    void theStreetMouthAndTheSquaresCrownAreWays() {
        assertTrue(WatchPosts.onWay(WatchPosts.DOCK_HEAD, 2, 9), "the old post on the dock head's street mouth");
        assertTrue(WatchPosts.onWay(WatchPosts.DOCK_HEAD, 1, 10) && WatchPosts.onWay(WatchPosts.DOCK_HEAD, 3, 10), "the mouth is three wide");
        assertTrue(WatchPosts.onWay(WatchPosts.WELL_SQUARE, 7, 4), "the old post at the square's mouth");
        assertTrue(WatchPosts.onWay(WatchPosts.MARKET_SQUARE, 7, 4));
        assertFalse(WatchPosts.onWay("street", 3, 3), "a piece without posts has no ways listed");
    }

    @Test
    void theDockHeadComesFirstThenTheSquaresFirstPostsThenTheirSecond() {
        List<PlacedPiece> pieces = List.of(piece("street", 100, 120, Rotation.NONE), piece("street_square_market", 140, 140, Rotation.NONE),
                piece("dock_head", 100, 100, Rotation.NONE), piece("house_small", 120, 120, Rotation.NONE),
                piece("street_square_well", 160, 160, Rotation.CLOCKWISE_90));
        List<Post> posts = WatchPosts.posts(pieces);
        assertEquals(6, posts.size(), "two each on the dock head and the squares; houses and streets hold none");
        assertEquals(new Post(new BlockPos(100, 65, 109), Direction.SOUTH), posts.get(0), "beside the cargo, facing inland");
        assertEquals(new Post(new BlockPos(104, 65, 110), Direction.SOUTH), posts.get(1), "beside the lantern post");
        assertEquals(new Post(new BlockPos(143, 65, 148), Direction.EAST), posts.get(2), "the market's first");
        // turned 90° clockwise: local (2, 1, 6) -> (-6, 1, 2); east -> south
        assertEquals(new Post(new BlockPos(154, 65, 162), Direction.SOUTH), posts.get(3), "the well square's first, turned");
        assertEquals(new Post(new BlockPos(151, 65, 147), Direction.WEST), posts.get(4), "the market's second");
        assertEquals(new Post(new BlockPos(150, 65, 172), Direction.NORTH), posts.get(5), "the well square's second");
    }

    @Test
    void aRotatedDockHeadTurnsItsPosts() {
        List<Post> posts = WatchPosts.posts(List.of(piece("dock_head", 0, 0, Rotation.CLOCKWISE_180)));
        assertEquals(new Post(new BlockPos(0, 65, -9), Direction.NORTH), posts.get(0));
        assertEquals(new Post(new BlockPos(-4, 65, -10), Direction.NORTH), posts.get(1));
    }

    @Test
    void onWayFollowsTheTurnedPiece() {
        PlacedPiece dock = piece("dock_head", 50, 50, Rotation.CLOCKWISE_90);
        // local (2, 1, 9), the street mouth, turned clockwise: (-9, 1, 2)
        assertTrue(WatchPosts.onWay(List.of(dock), new BlockPos(41, 65, 52)));
        for (Post p : WatchPosts.posts(List.of(dock))) assertFalse(WatchPosts.onWay(List.of(dock), p.pos()), p.toString());
    }

    @Test
    void noDockHeadNoSquareNoPost() {
        assertTrue(WatchPosts.posts(List.of(piece("street", 0, 0, Rotation.NONE), piece("fort_gate", 0, 0, Rotation.NONE))).isEmpty());
        assertTrue(WatchPosts.postFor(List.of(), 0).isEmpty());
    }

    @Test
    void oneWatchmanPerPostTheExtraOnesGetNone() {
        List<Post> posts = List.of(new Post(new BlockPos(0, 1, 0), Direction.SOUTH), new Post(new BlockPos(10, 1, 10), Direction.NORTH));
        assertEquals(posts.get(0), WatchPosts.postFor(posts, 0).orElseThrow());
        assertEquals(posts.get(1), WatchPosts.postFor(posts, 1).orElseThrow());
        assertTrue(WatchPosts.postFor(posts, 2).isEmpty());
        assertTrue(WatchPosts.postFor(posts, -1).isEmpty());
    }

    @Test
    void theExtraOnesStartOnTheRound() {
        List<Post> posts = List.of(new Post(new BlockPos(0, 1, 0), Direction.SOUTH));
        List<BlockPos> route = List.of(new BlockPos(0, 1, 10), new BlockPos(10, 1, 10));
        assertEquals(posts.get(0), Watch.startPost(posts, route, 0).orElseThrow());
        assertEquals(new Post(new BlockPos(0, 1, 10), Direction.EAST), Watch.startPost(posts, route, 1).orElseThrow());
        assertEquals(new Post(new BlockPos(10, 1, 10), Direction.WEST), Watch.startPost(posts, route, 2).orElseThrow());
        assertTrue(Watch.startPost(posts, List.of(), 1).isEmpty(), "no round: no place");
    }

    @Test
    void everyStreetPieceHasAWaypointOnItsCrown() {
        for (String name : List.of("street", "street_long", "street_bend_left", "street_bend_right", "street_fork_left",
                "street_fork_right", "street_fork_dock_left", "street_fork_dock_right", "street_crossroads", "street_end",
                "street_end_green", "street_end_loop", "street_stairs_2", "street_stairs_3", "street_stairs_4", "street_square_market", "street_square_well", "street_square_fountain")) {
            assertTrue(WatchPosts.waypoint(piece(name, 0, 0, Rotation.NONE)).isPresent(), name);
        }
        assertTrue(WatchPosts.waypoint(piece("dock_head", 0, 0, Rotation.NONE)).isEmpty());
        assertTrue(WatchPosts.waypoint(piece("house_tall", 0, 0, Rotation.NONE)).isEmpty());
        assertEquals(new BlockPos(13, 65, 26), WatchPosts.waypoint(piece("street_long", 10, 20, Rotation.NONE)).orElseThrow());
    }

    /** Every street piece of the village's pools has a waypoint on a crown block of its template. */
    @Test
    void everyWaypointLiesOnTheCrown() throws IOException {
        Set<String> crown = Set.of("minecraft:cobblestone", "minecraft:mossy_cobblestone", "minecraft:andesite",
                "minecraft:stone_bricks", "minecraft:jigsaw");
        List<String> problems = new ArrayList<>();
        for (Map.Entry<String, BlockPos> e : WatchPosts.WAYPOINTS.entrySet()) {
            Template t = template(e.getKey());
            String floor = t.names().get(e.getValue().below());
            if (floor == null || !crown.contains(floor)) problems.add(e.getKey() + " " + e.getValue().toShortString() + " on " + floor);
            if (!t.air(e.getValue())) problems.add(e.getKey() + " " + e.getValue().toShortString() + " is not free");
        }
        assertTrue(problems.isEmpty(), problems.toString());
    }

    @Test
    void aTownHasManyStreetsOrATownPiece() {
        List<PlacedPiece> village = new ArrayList<>(List.of(piece("dock_head", 0, 0, Rotation.NONE)));
        for (int i = 0; i < WatchPosts.TOWN_STREETS - 1; i++) village.add(piece("street", 0, 10 * i, Rotation.NONE));
        assertFalse(WatchPosts.town(village));
        assertEquals(2, WatchPosts.count(village, 2, 4));
        village.add(piece("street_long", 50, 0, Rotation.NONE));
        assertTrue(WatchPosts.town(village));
        assertEquals(4, WatchPosts.count(village, 2, 4));
        assertTrue(WatchPosts.town(List.of(piece("dock_head", 0, 0, Rotation.NONE), piece("street_square_fountain", 0, 20, Rotation.NONE))));
    }
}
