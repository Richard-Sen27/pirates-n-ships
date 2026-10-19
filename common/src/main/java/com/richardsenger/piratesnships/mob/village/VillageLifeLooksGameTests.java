package com.richardsenger.piratesnships.mob.village;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.gametest.ConfigOverrides;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.mob.MobContent;
import com.richardsenger.piratesnships.mob.village.ResidentPosts.Post;
import com.richardsenger.piratesnships.world.outpost.GarrisonPosts.PlacedPiece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * LIFE4 in a real server: the new roles stand in their buildings and a village has at most {@code children} children;
 * the chaplain works at the lectern, the fisherman fishes off the pier's end, a child takes no station, is half size
 * and cannot be hired, the midday market visit happens and ends, {@code extra_roles} off places none of the new roles,
 * and the looks survive a save. Village plans come from {@link VillagePlan} over pieces laid out in the test area (the
 * posts only need a floor); the time-of-day tests each run in their own batch, since they set the clock.
 */
public final class VillageLifeLooksGameTests {

    private static final String BATCH = "pirates_n_ships_villagers_life4_";
    private static final String CONFIG_BATCH = "pirates_n_ships_config_villagers_life4_";

    private VillageLifeLooksGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(VillageLifeLooksGameTests.class);
    }

    // ------------------------------------------------------------------ helpers

    private static void floor(GameTestHelper h, int size) {
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        }
    }

    private static PlacedPiece piece(GameTestHelper h, String name, int x, int z) {
        return new PlacedPiece(name, h.absolutePos(new BlockPos(x, 0, z)), Rotation.NONE);
    }

    private static ResourceLocation fakePort(String what) {
        return Constants.id("gametest/villagers_" + what + "_" + UUID.randomUUID().toString().substring(0, 8));
    }

    private static VillageResident spawn(GameTestHelper h, ResourceLocation port, ResidentPlan plan) {
        VillageResident v = Residents.spawn(h.getLevel(), port, plan);
        h.assertTrue(v != null, "the villager of " + plan.slot() + " spawns");
        return v;
    }

    private static ResidentPlan only(GameTestHelper h, List<ResidentPlan> plans, VillageRole role) {
        List<ResidentPlan> of = plans.stream().filter(p -> p.role() == role).toList();
        h.assertValueEqual(of.size(), 1, role + " plans");
        return of.get(0);
    }

    private static void cleanUp(GameTestHelper h, ResourceLocation port) {
        h.getLevel().getEntitiesOfClass(VillageResident.class, new AABB(h.absolutePos(BlockPos.ZERO)).inflate(64))
                .forEach(VillageResident::discard);
        ResidentRegistry.get(h.getLevel().getServer()).remove(port);
    }

    private static void setTime(GameTestHelper h, long time) {
        ServerLevel level = h.getLevel();
        level.setDayTime(time);
        com.richardsenger.piratesnships.crew.upkeep.ShipDayTick.observe(level);
    }

    private static double horizontal(VillageResident v, BlockPos p) {
        double dx = p.getX() + 0.5 - v.getX(), dz = p.getZ() + 0.5 - v.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** A real server player with a mock connection, not in the level (the market tests' pattern). */
    private static ServerPlayer player(GameTestHelper h, String name) {
        var profile = new com.mojang.authlib.GameProfile(UUID.randomUUID(), name);
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        ServerPlayer p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), profile, cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        new net.minecraft.server.network.ServerGamePacketListenerImpl(h.getLevel().getServer(), connection, p, cookie);
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 1, 1))));
        return p;
    }

    /** The pieces of a village with every LIFE4 building (the pier's end lies just outside the area). */
    private static List<PlacedPiece> village(GameTestHelper h) {
        return List.of(piece(h, "chapel", 1, 1), piece(h, "warehouse", 12, 1), piece(h, "house_fisher", 25, 1),
                piece(h, "tavern", 1, 14), piece(h, "inn", 14, 14), piece(h, "street_square_well", 24, 12),
                piece(h, "house_small", 1, 27), piece(h, "house_tall", 10, 27), piece(h, "deco_laundry", 20, 28),
                piece(h, "pier", 31, 28));
    }

    private static final Set<VillageRole> EXTRA = EnumSet.of(VillageRole.CHAPLAIN, VillageRole.COOPER, VillageRole.WASHERWOMAN,
            VillageRole.OLD_SALT, VillageRole.SERVING_MAID, VillageRole.FISHERMAN);

    // ------------------------------------------------------------------ placement

    /**
     * With {@code children} 1 a village gets one child (at a house's doorstep) and each new role once, in its own
     * building, with its own look; the chaplain's dusk seats are the chapel's pews, the washerwoman's second station the
     * laundry line, the fisherman's the pier's end.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_40, batch = CONFIG_BATCH + "placement")
    public static void aVillagePlacesTheNewRolesAndAtMostItsChildren(GameTestHelper h) {
        floor(h, 40);
        ConfigOverrides.during(h, VillagerConfig.CHILDREN, 1);
        ConfigOverrides.during(h, VillagerConfig.EXTRA_ROLES, true);
        List<PlacedPiece> pieces = village(h);
        List<ResidentPlan> plans = VillagePlan.plan(pieces, VillagerConfig.planOptions());
        h.assertValueEqual(plans.stream().filter(p -> p.role().isChild()).count(), 1L, "one child");
        for (VillageRole role : EXTRA) {
            ResidentPlan plan = only(h, plans, role);
            String pieceName = plan.slot().substring(0, plan.slot().indexOf('@'));
            h.assertTrue(ResidentPosts.rolesOf(pieceName).contains(role), role + " lives in " + pieceName);
        }
        ResidentPlan chaplain = only(h, plans, VillageRole.CHAPLAIN);
        PlacedPiece chapel = pieces.get(0);
        h.assertTrue(chaplain.seats().stream().allMatch(s -> ResidentPosts.seatsOf("chapel").stream()
                .anyMatch(local -> VillagePlan.toWorld(chapel, local).equals(s))), "his seats are the pews: " + chaplain.seats());
        PlacedPiece laundry = pieces.get(8);
        h.assertValueEqual(only(h, plans, VillageRole.WASHERWOMAN).station(1), VillagePlan.toWorld(laundry, ResidentPosts.LAUNDRY_POST),
                "the washerwoman's laundry line");
        h.assertValueEqual(only(h, plans, VillageRole.FISHERMAN).station(1), VillagePlan.toWorld(pieces.get(9), ResidentPosts.PIER_END),
                "the fisherman's pier end");
        ResourceLocation port = fakePort("life4_placement");
        List<VillageResident> placed = new ArrayList<>();
        for (ResidentPlan plan : plans) {
            VillageResident v = spawn(h, port, plan);
            placed.add(v);
            h.assertValueEqual(v.role(), plan.role(), "role of " + plan.slot());
            h.assertValueEqual(v.blockPosition(), plan.home().pos(), plan.role() + " on its first station");
            h.assertValueEqual(v.look(), VillagerLooks.choose(plan.slot(), plan.home().pos()), "the look from its slot");
            assertNameMatchesLook(h, v);
        }
        h.assertTrue(placed.stream().filter(v -> v.role().isChild()).count() <= VillagerConfig.CHILDREN.get(), "at most `children`");
        cleanUp(h, port);
        h.succeed();
    }

    /** {@code extra_roles} off: none of the new roles is planned, and a registered one is not filled again. */
    @ModGameTest(template = GameTestTemplates.EMPTY_40, batch = CONFIG_BATCH + "extra_off")
    public static void withExtraRolesOffNoneIsPlaced(GameTestHelper h) {
        floor(h, 40);
        ConfigOverrides.during(h, VillagerConfig.EXTRA_ROLES, false);
        ConfigOverrides.during(h, VillagerConfig.CHILDREN, 0);
        List<ResidentPlan> plans = VillagePlan.plan(village(h), VillagerConfig.planOptions());
        h.assertTrue(plans.stream().noneMatch(p -> p.role().isExtra() || p.role().isChild()), "only LIFE1's roles: " + plans);
        h.assertTrue(plans.stream().anyMatch(p -> p.role() == VillageRole.DOCKHAND), "the dockhand is still there");
        ResidentPlan cooper = VillagePlan.plan(village(h)).stream().filter(p -> p.role() == VillageRole.COOPER).findFirst().orElseThrow();
        h.assertFalse(VillagePlan.allowed(cooper, VillagerConfig.planOptions()), "no cooper moves in again");
        h.succeed();
    }

    // ------------------------------------------------------------------ the new roles' days

    /** At 2000 the chaplain stands beside the lectern facing the pews (north), in the work pose. */
    @ModGameTest(template = GameTestTemplates.EMPTY_24, timeoutTicks = 400, batch = BATCH + "chaplain")
    public static void theChaplainWorksAtTheLectern(GameTestHelper h) {
        floor(h, 24);
        setTime(h, 2000);
        List<ResidentPlan> plans = VillagePlan.plan(List.of(piece(h, "chapel", 2, 2)));
        ResidentPlan plan = plans.stream().filter(p -> p.role() == VillageRole.CHAPLAIN).findFirst().orElseThrow();
        Post lectern = plan.station(0);
        h.assertValueEqual(lectern.pos(), h.absolutePos(new BlockPos(7, 1, 10)), "beside the lectern");
        h.assertValueEqual(lectern.facing(), Direction.NORTH, "facing the pews");
        ResourceLocation port = fakePort("chaplain");
        VillageResident v = spawn(h, port, plan);
        v.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(7, 1, 4))));
        h.succeedWhen(() -> {
            h.assertTrue(v.isWorking(), "at work");
            h.assertTrue(horizontal(v, lectern.pos()) <= 1.5, "at the lectern");
            h.assertTrue(Math.abs(Mth.wrapDegrees(v.getYRot() - Direction.NORTH.toYRot())) < 1, "facing north: " + v.getYRot());
            h.assertValueEqual(v.shownKind(), WorkKind.READ, "reading at the lectern");
            cleanUp(h, port);
        });
    }

    /** At 2000 the fisherman stands at the pier's end facing the sea with a rod in hand, in the work pose. */
    @ModGameTest(template = GameTestTemplates.EMPTY_24, timeoutTicks = 300, batch = BATCH + "fisherman")
    public static void theFishermanHoldsARodOnThePier(GameTestHelper h) {
        floor(h, 24);
        setTime(h, 2000);
        List<ResidentPlan> plans = VillagePlan.plan(List.of(piece(h, "house_fisher", 1, 14), piece(h, "pier", 14, 2)));
        ResidentPlan plan = plans.stream().filter(p -> p.role() == VillageRole.FISHERMAN).findFirst().orElseThrow();
        Post end = plan.station(1);
        // the pier's deck round its end (deck y 5)
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -1; dz <= 2; dz++) h.getLevel().setBlockAndUpdate(end.pos().offset(dx, -1, dz), Blocks.SPRUCE_PLANKS.defaultBlockState());
        }
        ResourceLocation port = fakePort("fisherman");
        VillageResident v = spawn(h, port, plan);
        v.moveTo(end.pos().getX() + 0.5, end.pos().getY(), end.pos().getZ() + 1.5, 0f, 0f);
        h.succeedWhen(() -> {
            h.assertTrue(v.isWorking(), "fishing (the work pose)");
            h.assertTrue(horizontal(v, end.pos()) <= 1.5, "at the pier's end");
            h.assertTrue(v.getMainHandItem().is(Items.FISHING_ROD), "a rod in hand: " + v.getMainHandItem());
            h.assertValueEqual(Direction.fromYRot(v.getYRot()), Direction.NORTH, "facing the sea");
            // LIFE7: the fishing clip, the rod out over the water
            h.assertValueEqual(v.shownKind(), WorkKind.FISH, "the pier end's work kind");
            h.assertValueEqual(v.pose(false), com.richardsenger.piratesnships.crew.npc.CrewPose.WORK_FISH, "the fishing clip");
            cleanUp(h, port);
        });
    }

    // ------------------------------------------------------------------ children

    /**
     * A child is half size, keeps no stall and no market visit, never shows the work pose through its day (morning play,
     * midday by the market) and cannot be hired.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_40, timeoutTicks = 400, batch = BATCH + "child")
    public static void aChildPlaysIsHalfSizeAndCannotBeHired(GameTestHelper h) {
        floor(h, 40);
        setTime(h, 2000);
        List<ResidentPlan> plans = VillagePlan.plan(List.of(piece(h, "house_small", 2, 2), piece(h, "street_square_well", 14, 2),
                piece(h, "street_square_market", 14, 20)), new VillagePlan.Options(true, 2));
        ResidentPlan plan = plans.stream().filter(p -> p.role().isChild()).findFirst().orElseThrow();
        h.assertValueEqual(plans.stream().filter(p -> p.role().isChild()).count(), 1L, "one house, one child");
        h.assertTrue(plan.stall().isEmpty() && plan.market().isEmpty() && plan.seats().isEmpty(), "no stall, no visit, no seat");
        ResourceLocation port = fakePort("child");
        VillageResident v = spawn(h, port, plan);
        float adult = MobContent.VILLAGER.get().getDimensions().height();
        h.assertTrue(Math.abs(v.getBbHeight() - adult * VillageResident.CHILD_SCALE) < 1e-3, "half height: " + v.getBbHeight());
        h.assertTrue(Math.abs(v.getBbWidth() - MobContent.VILLAGER.get().getDimensions().width() * VillageResident.CHILD_SCALE) < 1e-3,
                "half width: " + v.getBbWidth());
        h.assertValueEqual(v.renderScale(), VillageResident.CHILD_SCALE, "drawn at half size");
        ServerPlayer p = player(h, "child_hirer");
        h.assertValueEqual(ResidentInteractions.hire(p, v), ResidentInteractions.Talk.HIRE_REFUSED, "too young, first try");
        h.assertValueEqual(ResidentInteractions.hire(p, v), ResidentInteractions.Talk.HIRE_REFUSED, "too young, second try");
        h.assertTrue(v.isAlive() && !v.isRemoved(), "still in the village");
        h.onEachTick(() -> h.assertFalse(v.isWorking(), "a child never works at a station"));
        h.runAfterDelay(100, () -> setTime(h, 6000));
        h.runAfterDelay(250, () -> {
            h.assertTrue(v.visiting() == null, "no market visit for a child");
            cleanUp(h, port);
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ the market visit

    /** At noon a villager walks to a stall post of the market square, stands there facing the counter, and goes back. */
    @ModGameTest(template = GameTestTemplates.EMPTY_40, timeoutTicks = 900, batch = CONFIG_BATCH + "market_visit")
    public static void theMarketVisitHappensAtNoonAndEnds(GameTestHelper h) {
        floor(h, 40);
        ConfigOverrides.during(h, VillagerConfig.MARKET_VISITS, true);
        ConfigOverrides.during(h, VillagerConfig.MARKET_VISIT_TICKS, 40);
        setTime(h, 6000);
        List<ResidentPlan> plans = VillagePlan.plan(List.of(piece(h, "house_small", 2, 2), piece(h, "street_square_market", 18, 14)));
        ResidentPlan plan = plans.stream().filter(p -> p.role() == VillageRole.VILLAGER).findFirst().orElseThrow();
        h.assertValueEqual(plan.market().size(), 2, "the square's two stall posts");
        ResourceLocation port = fakePort("market");
        VillageResident v = spawn(h, port, plan);
        long today = MarketVisit.day(h.getLevel().getDayTime());
        boolean[] stood = {false};
        h.onEachTick(() -> {
            if (v.visiting() != null) {
                for (Post post : plan.market()) {
                    if (post.pos().equals(v.visiting()) && horizontal(v, post.pos()) <= 1.2
                            && Math.abs(Mth.wrapDegrees(v.getYRot() - post.facing().toYRot())) < 1) stood[0] = true;
                }
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(stood[0], "stood at a stall facing the counter");
            h.assertTrue(v.visiting() == null, "the visit ended");
            h.assertValueEqual(v.marketDay(), today, "no second visit today");
            cleanUp(h, port);
        });
    }

    // ------------------------------------------------------------------ looks

    /** A villager's look and role survive a save; looks are chosen the same way every time. */
    @ModGameTest(template = GameTestTemplates.EMPTY_9, batch = BATCH + "looks")
    public static void looksSurviveSaveAndLoad(GameTestHelper h) {
        floor(h, 9);
        ResourceLocation port = fakePort("looks");
        ResidentPlan plan = ResidentPlan.standalone(VillageRole.COOPER, h.absolutePos(new BlockPos(4, 1, 4)), Direction.NORTH);
        VillageResident v = Residents.spawn(h.getLevel(), port, plan, 2);
        h.assertTrue(v != null, "spawned");
        h.assertValueEqual(v.look(), 2, "look 2");
        h.assertValueEqual(v.textureName(), "villager_cooper_2", "its sheet");
        CompoundTag tag = new CompoundTag();
        v.saveWithoutId(tag);
        VillageResident copy = MobContent.VILLAGER.get().create(h.getLevel());
        h.assertTrue(copy != null, "a fresh villager");
        copy.load(tag);
        h.assertValueEqual(copy.look(), 2, "the look after loading");
        h.assertValueEqual(copy.role(), VillageRole.COOPER, "the role after loading");
        h.assertValueEqual(VillagerLooks.choose(plan.slot(), plan.home().pos()), VillagerLooks.choose(plan.slot(), plan.home().pos()),
                "deterministic");
        copy.discard();
        cleanUp(h, port);
        h.succeed();
    }

    // ------------------------------------------------------------------ LIFE6

    private static void assertNameMatchesLook(GameTestHelper h, VillageResident v) {
        String first = v.getCustomName().getString().split(" ")[0];
        boolean woman = VillagerOutfit.woman(v.role(), v.look());
        h.assertTrue(woman ? VillageNames.WOMEN.contains(first) : VillageNames.MEN.contains(first),
                "LIFE6: " + v.role() + " look " + v.look() + " is " + (woman ? "a woman" : "a man") + ", named " + v.getCustomName().getString());
    }

    /** LIFE6: every role in every look is named by its look. */
    @ModGameTest(template = GameTestTemplates.EMPTY_9, batch = BATCH + "names")
    public static void everyRoleAndLookIsNamedByItsLook(GameTestHelper h) {
        floor(h, 9);
        ResourceLocation port = fakePort("life6_names");
        for (VillageRole role : VillageRole.values()) {
            for (int look = 0; look < VillagerOutfit.LOOKS; look++) {
                ResidentPlan plan = ResidentPlan.standalone(role, h.absolutePos(new BlockPos(4, 1, 4)), Direction.NORTH);
                VillageResident v = Residents.create(h.getLevel(), h.getLevel(), null, plan, net.minecraft.world.entity.MobSpawnType.COMMAND, look);
                h.assertTrue(v != null, "created " + role + " " + look);
                assertNameMatchesLook(h, v);
                v.discard();
            }
        }
        cleanUp(h, port);
        h.succeed();
    }
}
