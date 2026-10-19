package com.richardsenger.piratesnships.mob.watch;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.gametest.ConfigOverrides;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.mob.MobConfig;
import com.richardsenger.piratesnships.mob.MobContent;
import com.richardsenger.piratesnships.mob.MobTestSupport;
import com.richardsenger.piratesnships.mob.entity.Pirate;
import com.richardsenger.piratesnships.mob.entity.Sailor;
import com.richardsenger.piratesnships.mob.harbor.HarborMasters;
import com.richardsenger.piratesnships.mob.sailor.SailorArming;
import com.richardsenger.piratesnships.mob.sailor.SailorLooks;
import com.richardsenger.piratesnships.mob.village.ResidentPlan;
import com.richardsenger.piratesnships.mob.village.ResidentRegistry;
import com.richardsenger.piratesnships.mob.village.Residents;
import com.richardsenger.piratesnships.mob.village.VillageResident;
import com.richardsenger.piratesnships.mob.village.VillageRole;
import com.richardsenger.piratesnships.mob.watch.WatchPosts.Post;
import com.richardsenger.piratesnships.world.outpost.GarrisonPosts.PlacedPiece;
import com.richardsenger.piratesnships.worldsim.materialize.VoyageCrew;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * The village watch in a real server (MOB7, docs/design.md §10.1): a laid-out village gets {@code count} watchmen at its
 * posts, armed and in the watch's coat; at night the pair walks the round with lanterns and pauses at a lamp post; a
 * watchman takes on a villager-hunting monster and a pirate beyond an ordinary armed sailor's reach, and a raid's landed
 * pirate without being provoked; a player standing by is left alone; a lost watchman is replaced after
 * {@code respawn_days}; with the watch off none is placed; and with {@code mobs.monsters_attack_npcs} at its default a
 * zombie leaves a villager alone. Tests whose mobs pick targets or that set the clock run in their own batches.
 */
public final class VillageWatchGameTests {

    private static final String BATCH = "pirates_n_ships_village_watch_";
    private static final String CONFIG_BATCH = "pirates_n_ships_config_village_watch_";

    private VillageWatchGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(VillageWatchGameTests.class);
    }

    // ------------------------------------------------------------------ helpers

    private static void floor(GameTestHelper h, int size) {
        for (int x = 0; x < size; x++) for (int z = 0; z < size; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
    }

    private static PlacedPiece piece(GameTestHelper h, String name, int x, int z) {
        return new PlacedPiece(name, h.absolutePos(new BlockPos(x, 0, z)), Rotation.NONE);
    }

    private static ResourceLocation fakePort(String what) {
        return Constants.id("gametest/watch_" + what + "_" + UUID.randomUUID().toString().substring(0, 8));
    }

    private static BoundingBox everywhere(GameTestHelper h) {
        BlockPos o = h.absolutePos(BlockPos.ZERO);
        return new BoundingBox(o.getX() - 64, o.getY() - 16, o.getZ() - 64, o.getX() + 64, o.getY() + 32, o.getZ() + 64);
    }

    /** A registered watchman of {@code port}'s {@code slot} at {@code at} (relative), facing north, with {@code route}. */
    private static Sailor watchman(GameTestHelper h, ResourceLocation port, int slot, BlockPos at, List<BlockPos> route) {
        Sailor w = Watch.spawn(h.getLevel(), port, slot, new Post(h.absolutePos(at), Direction.NORTH), route);
        h.assertTrue(w != null, "watchman " + slot + " of " + port + " spawns");
        return w;
    }

    private static Sailor watchman(GameTestHelper h, ResourceLocation port, BlockPos at, SailorArming arming) {
        Sailor w = watchman(h, port, 0, at, List.of());
        w.setArming(arming);
        return w;
    }

    private static void cleanUp(GameTestHelper h, ResourceLocation port) {
        for (Sailor s : Watch.loaded(h.getLevel(), port)) s.discard();
        WatchRegistry.get(h.getLevel().getServer()).remove(port);
    }

    private static void setTime(GameTestHelper h, long time) {
        ServerLevel level = h.getLevel();
        level.setDayTime(time);
        com.richardsenger.piratesnships.crew.upkeep.ShipDayTick.observe(level);
    }

    private static double horizontal(LivingEntity e, BlockPos p) {
        double dx = p.getX() + 0.5 - e.getX(), dz = p.getZ() + 0.5 - e.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static VillageResident villager(GameTestHelper h, ResourceLocation port, int x, int z) {
        VillageResident v = Residents.spawn(h.getLevel(), port,
                ResidentPlan.standalone(VillageRole.NET_MENDER, h.absolutePos(new BlockPos(x, 1, z)), Direction.NORTH));
        h.assertTrue(v != null, "the villager spawns");
        return v;
    }

    private static Zombie zombie(GameTestHelper h, int x, int z) {
        Zombie zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(x, 1, z));
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET)); // no burning in daylight
        return zombie;
    }

    // ------------------------------------------------------------------ placement

    /**
     * A village of a dock head, two streets and a well square, laid out in the test area: {@code count} (2) watchmen on
     * the dock head's two posts beside its street mouth (MOB7b), each armed with a cutlass or a musket, in the watch's coat,
     * named, persistent, stationary and registered alive with the village's round over its three street waypoints.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_40, batch = BATCH + "placed")
    public static void aPlacedVillageGetsItsWatchAtThePosts(GameTestHelper h) {
        floor(h, 40);
        List<PlacedPiece> pieces = List.of(piece(h, "dock_head", 2, 2), piece(h, "street", 2, 14),
                piece(h, "street_long", 12, 14), piece(h, "street_square_well", 22, 20));
        ResourceLocation port = fakePort("placed");
        int placed = Watch.place(h.getLevel(), everywhere(h), pieces, port);
        h.assertValueEqual(placed, WatchConfig.COUNT.get(), "watchmen placed");
        List<Post> posts = WatchPosts.posts(pieces);
        var watch = WatchRegistry.get(h.getLevel().getServer()).watch(port);
        h.assertValueEqual(watch.size(), 2, "two slots registered");
        for (int slot = 0; slot < 2; slot++) {
            WatchRegistry.Entry e = watch.get(slot);
            h.assertTrue(e != null && e.alive(), "slot " + slot + " registered alive");
            h.assertValueEqual(e.post(), posts.get(slot).pos(), "slot " + slot + " post");
            h.assertValueEqual(e.route().size(), 3, "the round has the three street waypoints");
            Sailor w = (Sailor) h.getLevel().getEntity(e.id());
            h.assertTrue(w != null && Watchman.is(w), "slot " + slot + " is a watchman");
            h.assertValueEqual(w.blockPosition(), posts.get(slot).pos(), "slot " + slot + " stands on his post");
            h.assertTrue(w.arming() == SailorArming.CUTLASS || w.arming() == SailorArming.MUSKET, "armed: " + w.arming());
            h.assertTrue(w.isArmed(), "armed in effect");
            h.assertValueEqual(w.look(), SailorLooks.WATCH, "the watch's coat");
            h.assertValueEqual(w.lookTexture(), "sailor_watch", "the coat's sheet (kept as the crew outfit when hired)");
            h.assertTrue(w.hasCustomName() && w.isPersistenceRequired() && w.isStationary(), "named, persistent, stationary");
        }
        h.assertValueEqual(posts.get(0).pos(), h.absolutePos(new BlockPos(2, 1, 11)), "beside the dock head's street mouth, by the cargo");
        h.assertValueEqual(posts.get(1).pos(), h.absolutePos(new BlockPos(6, 1, 12)), "beside it, by the lantern post");
        h.assertValueEqual(posts.get(2).pos(), h.absolutePos(new BlockPos(24, 1, 26)), "the square's edge");
        for (Post p : posts) h.assertFalse(WatchPosts.onWay(pieces, p.pos()), "a post on the way: " + p);
        h.assertValueEqual(watch.get(0).posts(), posts, "the village's posts are registered for the turns");
        h.assertValueEqual(Watch.place(h.getLevel(), everywhere(h), pieces, port), 0, "a living watch is not doubled");
        cleanUp(h, port);
        h.succeed();
    }

    /** {@code mobs.village_watch.enabled} off: a laid-out village gets no watch, and none respawns. */
    @ModGameTest(template = GameTestTemplates.EMPTY_24, batch = CONFIG_BATCH + "off")
    public static void withTheWatchOffNoneIsPlaced(GameTestHelper h) {
        ConfigOverrides.during(h, WatchConfig.ENABLED, false);
        floor(h, 24);
        ResourceLocation port = fakePort("off");
        List<PlacedPiece> pieces = List.of(piece(h, "dock_head", 2, 2), piece(h, "street", 2, 14));
        // the generation hook asks placesAt first
        h.assertFalse(Watch.placesAt(com.richardsenger.piratesnships.trade.market.PortKind.SEAFARER_VILLAGE), "placesAt with the watch off");
        h.assertTrue(Watch.spawn(h.getLevel(), port, 0, new Post(h.absolutePos(new BlockPos(4, 1, 4)), Direction.NORTH), List.of()) == null,
                "spawn refused with the watch off");
        h.assertTrue(h.getLevel().getEntitiesOfClass(Sailor.class, new AABB(h.absolutePos(BlockPos.ZERO)).inflate(30), Watchman::is).isEmpty(),
                "no watchman in the area");
        h.assertValueEqual(Watch.check(h.getLevel().getServer()), 0, "no respawn with the watch off");
        h.assertValueEqual(Watch.place(h.getLevel(), everywhere(h), pieces, port), 0, "watchmen placed with the watch off");
        WatchRegistry.get(h.getLevel().getServer()).remove(port);
        h.succeed();
    }

    // ------------------------------------------------------------------ the night round

    /**
     * At night (14000) the pair leaves its posts: both carry a lantern in the off hand, the leader walks the round's
     * three waypoints and pauses at the lamp post beside the second one, and the second man keeps close behind him.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_40, timeoutTicks = 1500, batch = BATCH + "night")
    public static void atNightThePairWalksTheRoundWithLanterns(GameTestHelper h) {
        floor(h, 40);
        BlockPos lamp = new BlockPos(32, 2, 22);
        h.setBlock(lamp.below(), Blocks.OAK_FENCE);
        h.setBlock(lamp, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        List<BlockPos> route = List.of(h.absolutePos(new BlockPos(20, 1, 8)), h.absolutePos(new BlockPos(30, 1, 20)),
                h.absolutePos(new BlockPos(18, 1, 32)));
        ResourceLocation port = fakePort("night");
        Sailor leader = watchman(h, port, 0, new BlockPos(6, 1, 6), route);
        Sailor second = watchman(h, port, 1, new BlockPos(8, 1, 6), route);
        setTime(h, 14000);
        boolean[] reached = new boolean[route.size()];
        int[] pausedAtLamp = {0};
        double[] farthestApart = {0};
        h.onEachTick(() -> {
            for (int i = 0; i < route.size(); i++) reached[i] |= horizontal(leader, route.get(i)) <= 2.0;
            if (horizontal(leader, h.absolutePos(lamp)) <= 3.0 && leader.getNavigation().isDone()) pausedAtLamp[0]++;
            if (h.getTick() > 200) farthestApart[0] = Math.max(farthestApart[0], leader.distanceTo(second));
        });
        h.succeedWhen(() -> {
            h.assertTrue(leader.getItemInHand(InteractionHand.OFF_HAND).is(Items.LANTERN), "the leader has no lantern");
            h.assertTrue(second.getItemInHand(InteractionHand.OFF_HAND).is(Items.LANTERN), "the second man has no lantern");
            for (int i = 0; i < route.size(); i++) h.assertTrue(reached[i], "waypoint " + i + " not reached yet");
            h.assertTrue(pausedAtLamp[0] >= 20, "no pause at the lamp post yet: " + pausedAtLamp[0]);
            h.assertTrue(farthestApart[0] < 12.0, "the pair split up: " + farthestApart[0]);
            setTime(h, 1000);
            cleanUp(h, port);
        });
    }

    /** By day (day rounds off: every post keeps its man) a watchman walks back to his post and drops the lantern. */
    @ModGameTest(template = GameTestTemplates.EMPTY_24, timeoutTicks = 400, batch = CONFIG_BATCH + "day")
    public static void byDayTheWatchmanKeepsHisPost(GameTestHelper h) {
        ConfigOverrides.during(h, WatchConfig.DAY_ROUNDS, false);
        floor(h, 24);
        setTime(h, 6000);
        ResourceLocation port = fakePort("day");
        Sailor w = watchman(h, port, 0, new BlockPos(4, 1, 4), List.of(h.absolutePos(new BlockPos(18, 1, 18))));
        w.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.LANTERN));
        w.teleportTo(h.absolutePos(new BlockPos(14, 1, 14)).getX() + 0.5, w.getY(), h.absolutePos(new BlockPos(14, 1, 14)).getZ() + 0.5);
        h.succeedWhen(() -> {
            h.assertTrue(horizontal(w, h.absolutePos(new BlockPos(4, 1, 4))) <= 1.5, "not back at his post: " + w.position());
            h.assertTrue(w.getItemInHand(InteractionHand.OFF_HAND).isEmpty(), "still holds the lantern");
            cleanUp(h, port);
        });
    }

    // ------------------------------------------------------------------ MOB7b: the street kept clear

    /** Places the real template of village piece {@code name} with its origin at local {@code at}; its placed piece. */
    private static PlacedPiece template(GameTestHelper h, String name, BlockPos at) {
        StructureTemplate t = h.getLevel().getStructureManager().get(Constants.id("village/" + name))
                .orElseThrow(() -> new AssertionError("no template village/" + name));
        BlockPos origin = h.absolutePos(at);
        t.placeInWorld(h.getLevel(), origin, origin, new StructurePlaceSettings(), h.getLevel().getRandom(), Block.UPDATE_CLIENTS);
        return new PlacedPiece(name, origin, Rotation.NONE);
    }

    /**
     * A town's watch of four in a village laid from the real pieces (a dock head, a street hanging from its street mouth,
     * a well square after it) at noon, the hour of the screenshot: two stand beside the dock head's street mouth and two
     * walk; no two of them ever stand side by side on the way (the street's crown, the squares' and the quay's walked
     * lines), and within 200 ticks at least one has walked off.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 360, batch = CONFIG_BATCH + "day_town")
    public static void byDayATownsWatchKeepsTheStreetClearAndWalks(GameTestHelper h) {
        ConfigOverrides.during(h, WatchConfig.COUNT, 4);
        for (int x = 0; x < 48; x++) {
            for (int z = 0; z < 48; z++) {
                h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                h.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
            }
        }
        // the dock head's street mouth (2, 0, 10) meets the street's (3, 0, 0), the street's end (3, 0, 6) the square's (7, 0, 0)
        List<PlacedPiece> pieces = List.of(template(h, "dock_head", new BlockPos(8, 1, 2)),
                template(h, "street", new BlockPos(7, 1, 13)), template(h, "street_square_well", new BlockPos(3, 1, 20)));
        ServerLevel level = h.getLevel();
        setTime(h, 6000);
        ResourceLocation port = fakePort("day_town");
        h.assertValueEqual(Watch.place(level, everywhere(h), pieces, port), 4, "watchmen placed");
        List<Sailor> watch = Watch.loaded(level, port);
        h.assertValueEqual(watch.size(), 4, "four watchmen loaded");
        List<Post> posts = WatchPosts.posts(pieces);
        List<Vec3> start = watch.stream().map(Sailor::position).toList();
        h.onEachTick(() -> {
            if (h.getTick() < 40) return;
            for (int i = 0; i < watch.size(); i++) {
                for (int j = i + 1; j < watch.size(); j++) {
                    BlockPos a = watch.get(i).blockPosition(), b = watch.get(j).blockPosition();
                    boolean neighbours = Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getZ() - b.getZ())) <= 1;
                    boolean standing = watch.get(i).getNavigation().isDone() && watch.get(j).getNavigation().isDone();
                    if (neighbours && standing && onWay(level, pieces, a) && onWay(level, pieces, b)) {
                        h.fail("two watchmen stand side by side on the way at " + a.toShortString() + " and " + b.toShortString());
                    }
                }
            }
        });
        h.runAfterDelay(300, () -> {
            double farthest = 0;
            for (int i = 0; i < watch.size(); i++) farthest = Math.max(farthest, watch.get(i).position().distanceTo(start.get(i)));
            h.assertTrue(farthest >= 3.0, "nobody walked: " + farthest);
            int atDock = 0;
            for (Sailor w : watch) {
                if (horizontal(w, posts.get(0).pos()) <= 1.5 || horizontal(w, posts.get(1).pos()) <= 1.5) atDock++;
                h.assertFalse(onWay(level, pieces, w.blockPosition()) && w.getNavigation().isDone()
                                && posts.stream().noneMatch(p -> horizontal(w, p.pos()) <= 1.5) && !walking(w),
                        "a watchman stands on the way at " + w.blockPosition().toShortString());
            }
            h.assertValueEqual(atDock, 2, "two flank the dock head's street mouth");
            h.assertTrue(watch.stream().filter(VillageWatchGameTests::walking).count() == 2, "two walk their day round");
            setTime(h, 1000);
            cleanUp(h, port);
            h.succeed();
        });
    }

    private static boolean onWay(ServerLevel level, List<PlacedPiece> pieces, BlockPos pos) {
        return WatchGoal.way(level, pos) || WatchPosts.onWay(pieces, pos);
    }

    private static boolean walking(Sailor w) {
        for (WrappedGoal g : w.goalSelector.getAvailableGoals()) {
            if (g.getGoal() instanceof WatchGoal goal) return goal.walkingByDay();
        }
        return false;
    }

    /**
     * A player comes up right in front of a standing watchman: he leaves his place within 60 ticks, stepping aside, and
     * once the player has gone he goes back to it.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_24, timeoutTicks = 400, batch = BATCH + "yield")
    public static void aStandingWatchmanStepsAsideForAPlayer(GameTestHelper h) {
        floor(h, 24);
        ResourceLocation port = fakePort("yield");
        BlockPos post = new BlockPos(10, 1, 10);
        Sailor w = watchman(h, port, 0, post, List.of());
        BlockPos postAbs = h.absolutePos(post);
        Player[] player = new Player[1];
        long[] left = {-1};
        h.runAfterDelay(20, () -> {
            h.assertValueEqual(w.blockPosition(), postAbs, "he stands on his post");
            // facing north (-z): the player one block in front of him
            player[0] = MobTestSupport.playerInLevel(h, new Vec3(10.5, 1, 9.3), 180f);
        });
        h.onEachTick(() -> {
            if (player[0] != null && left[0] < 0 && !w.blockPosition().equals(postAbs)) left[0] = h.getTick();
        });
        h.runAfterDelay(80, () -> {
            h.assertTrue(left[0] >= 0, "he did not leave his place for the player within 60 ticks");
            player[0].discard();
        });
        h.succeedWhen(() -> {
            h.assertTrue(h.getTick() > 80, "not yet");
            h.assertTrue(horizontal(w, postAbs) <= 0.8, "not back on his post: " + w.position());
            cleanUp(h, port);
        });
    }

    // ------------------------------------------------------------------ fighting

    /**
     * A zombie hunting the village 18 blocks from a watchman (beyond an armed sailor's 12, within the watch's 24): the
     * watchman takes it on, the ordinary armed sailor beside him does not.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_40, timeoutTicks = 120, batch = BATCH + "zombie")
    public static void aWatchmanTakesOnAZombieFarther(GameTestHelper h) {
        floor(h, 40);
        ResourceLocation port = fakePort("zombie");
        Sailor w = watchman(h, port, new BlockPos(4, 1, 20), SailorArming.CUTLASS);
        Sailor plain = h.spawn(MobContent.SAILOR.get(), new BlockPos(4, 1, 22));
        plain.setArming(SailorArming.CUTLASS);
        plain.setLook(0);
        VillageResident v = villager(h, port, 23, 20);
        Zombie zombie = zombie(h, 22, 20);
        h.succeedWhen(() -> {
            h.assertTrue(w.getTarget() == zombie, "the watchman does not take on the zombie: " + w.getTarget());
            h.assertTrue(plain.getTarget() == null, "the plain sailor reaches 18 blocks: " + plain.getTarget());
            plain.discard();
            v.discard();
            zombie.discard();
            ResidentRegistry.get(h.getLevel().getServer()).remove(port);
            cleanUp(h, port);
        });
    }

    /** A pirate hits a villager 16 blocks off: the watchman fights it (MOB5's rule at the watch's range). */
    @ModGameTest(template = GameTestTemplates.EMPTY_40, timeoutTicks = 120, batch = CONFIG_BATCH + "pirate")
    public static void aPirateAttackingAVillagerIsFought(GameTestHelper h) {
        floor(h, 40);
        ConfigOverrides.during(h, MobConfig.PIRATES_HOSTILE, false); // not hunted on sight: only its blow provokes
        ResourceLocation port = fakePort("pirate");
        Sailor w = watchman(h, port, new BlockPos(4, 1, 20), SailorArming.MUSKET);
        VillageResident v = villager(h, port, 19, 20);
        Pirate pirate = MobTestSupport.cutthroat(h.spawnWithNoFreeWill(MobContent.PIRATE.get(), new BlockPos(20, 1, 20)));
        h.runAfterDelay(30, () -> {
            h.assertTrue(w.getTarget() == null, "with pirates_hostile off the watch waits for a blow: " + w.getTarget());
            v.hurt(h.getLevel().damageSources().mobAttack(pirate), 1.0f);
        });
        h.runAfterDelay(80, () -> {
            h.assertTrue(w.getTarget() == pirate, "the watchman does not fight the pirate: " + w.getTarget());
            v.discard();
            pirate.discard();
            ResidentRegistry.get(h.getLevel().getServer()).remove(port);
            cleanUp(h, port);
            h.succeed();
        });
    }

    /**
     * A raider landed by a pirate raid (a pirate with the voyage fighter tags) within the watch's range, who has hurt
     * nobody yet: the watchman takes him on, since pirates are hostile ({@code mobs.pirates_hostile}).
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_40, timeoutTicks = 120, batch = BATCH + "raider")
    public static void aLandedRaiderIsFought(GameTestHelper h) {
        floor(h, 40);
        ResourceLocation port = fakePort("raider");
        Sailor w = watchman(h, port, new BlockPos(4, 1, 20), SailorArming.CUTLASS);
        Pirate raider = MobTestSupport.cutthroat(h.spawnWithNoFreeWill(MobContent.PIRATE.get(), new BlockPos(24, 1, 20)));
        raider.addTag(VoyageCrew.CREW_TAG);
        raider.addTag(VoyageCrew.FIGHTER_TAG);
        raider.addTag(VoyageCrew.voyageTag(UUID.randomUUID()));
        h.succeedWhen(() -> {
            h.assertTrue(w.getTarget() == raider, "the watchman does not take on the raider: " + w.getTarget());
            raider.discard();
            cleanUp(h, port);
        });
    }

    /** A player standing beside a watchman, who did nothing, is left alone. */
    @ModGameTest(template = GameTestTemplates.EMPTY_24, timeoutTicks = 200, batch = BATCH + "player")
    public static void aPassingPlayerIsIgnored(GameTestHelper h) {
        floor(h, 24);
        ResourceLocation port = fakePort("player");
        Sailor w = watchman(h, port, new BlockPos(4, 1, 12), SailorArming.CUTLASS);
        Player player = MobTestSupport.playerInLevel(h, new Vec3(7.5, 1, 12.5), 90);
        h.runAfterDelay(100, () -> {
            h.assertTrue(w.getTarget() == null, "the watchman targets an innocent player");
            h.assertTrue(player.getHealth() >= player.getMaxHealth(), "the innocent player was hurt");
            cleanUp(h, port);
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ loss and respawn

    /**
     * A watchman killed frees his slot that day; {@code respawn_days} later (the day of loss moved back in the registry,
     * the clock is shared) a new watchman stands on the post with the same round.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_9, timeoutTicks = 200, batch = BATCH + "respawn")
    public static void aDeadWatchmanIsReplaced(GameTestHelper h) {
        floor(h, 9);
        ResourceLocation port = fakePort("respawn");
        List<BlockPos> route = List.of(h.absolutePos(new BlockPos(6, 1, 6)));
        Sailor w = watchman(h, port, 0, new BlockPos(2, 1, 2), route);
        UUID first = w.getUUID();
        w.kill();
        WatchRegistry registry = WatchRegistry.get(h.getLevel().getServer());
        h.succeedWhen(() -> {
            WatchRegistry.Entry e = registry.get(port, 0).orElseThrow();
            h.assertFalse(e.alive(), "the slot is not free yet");
            long today = HarborMasters.today(h.getLevel().getServer());
            h.assertValueEqual(e.diedDay(), today, "lost today");
            h.assertFalse(e.respawnDue(today, WatchConfig.RESPAWN_DAYS.get()), "due at once");
            registry.put(port, 0, e.gone(today - WatchConfig.RESPAWN_DAYS.get()));
            h.assertTrue(Watch.check(h.getLevel().getServer()) >= 1, "nobody was placed");
            WatchRegistry.Entry next = registry.get(port, 0).orElseThrow();
            h.assertTrue(next.alive() && !next.id().equals(first), "a new watchman holds the slot");
            h.assertValueEqual(next.route(), route, "with the same round");
            Sailor nw = (Sailor) h.getLevel().getEntity(next.id());
            h.assertTrue(nw != null && Watchman.is(nw) && nw.blockPosition().equals(h.absolutePos(new BlockPos(2, 1, 2))),
                    "the new watchman stands on the post");
            cleanUp(h, port);
        });
    }

    /** A watchman discarded (as when he is hired away) frees his slot too. */
    @ModGameTest(template = GameTestTemplates.EMPTY_9, batch = BATCH + "hired")
    public static void aDiscardedWatchmanFreesHisSlot(GameTestHelper h) {
        floor(h, 9);
        ResourceLocation port = fakePort("hired");
        Sailor w = watchman(h, port, 0, new BlockPos(2, 1, 2), List.of());
        w.discard();
        h.assertFalse(WatchRegistry.get(h.getLevel().getServer()).get(port, 0).orElseThrow().alive(), "the slot is still held");
        cleanUp(h, port);
        h.succeed();
    }

    // ------------------------------------------------------------------ the villages are safe by default

    /** With {@code mobs.monsters_attack_npcs} at its default (off) a zombie beside a villager never targets it. */
    @ModGameTest(template = GameTestTemplates.EMPTY_9, timeoutTicks = 120, batch = BATCH + "safe")
    public static void byDefaultAZombieLeavesAVillagerAlone(GameTestHelper h) {
        floor(h, 9);
        h.assertFalse(MobConfig.MONSTERS_ATTACK_NPCS.get(), "monsters_attack_npcs is off by default");
        ResourceLocation port = fakePort("safe");
        VillageResident v = villager(h, port, 2, 4);
        Zombie zombie = h.spawn(EntityType.ZOMBIE, new BlockPos(5, 1, 4));
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        h.onEachTick(() -> {
            if (zombie.getTarget() == v) h.fail("the zombie targeted the villager");
        });
        h.runAfterDelay(80, () -> {
            v.discard();
            zombie.discard();
            ResidentRegistry.get(h.getLevel().getServer()).remove(port);
            h.succeed();
        });
    }
}
