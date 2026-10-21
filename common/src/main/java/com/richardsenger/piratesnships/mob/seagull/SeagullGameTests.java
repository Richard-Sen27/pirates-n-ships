package com.richardsenger.piratesnships.mob.seagull;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.gametest.ConfigOverrides;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.mob.MobContent;
import com.richardsenger.piratesnships.mob.MobTestSupport;
import com.richardsenger.piratesnships.ship.ShipTestCleanup;
import com.richardsenger.piratesnships.ship.assembly.AssemblyContent;
import com.richardsenger.piratesnships.ship.assembly.AssemblyResult;
import com.richardsenger.piratesnships.ship.sable.SableShips;
import com.richardsenger.piratesnships.ship.sable.ShipBody;
import com.richardsenger.piratesnships.trade.market.Climate;
import com.richardsenger.piratesnships.trade.market.PortKind;
import com.richardsenger.piratesnships.world.port.Port;
import com.richardsenger.piratesnships.world.port.PortRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * The seagull in a real server (MOB8): a flock comes to a port by day and stays over its water, a gull perches on a
 * pile, gulls follow a ship, cries come only from gulls, and no gull comes at night or in a storm (a gull out at
 * night roosts and keeps quiet). Every test sets the level's clock and weather and has gulls fly beyond its cell,
 * so each runs in its own batch (listed in {@code core.gametest.IsolatedTests}) and puts the clock and the weather
 * back. The water is a 48×48 basin: stone floor at y 1, water y 2 to 4, a stone rim at y 2 to 5.
 */
public final class SeagullGameTests {

    private static final int SIZE = 48;
    private static final int WATER_TOP = 4;
    /** The pile: oak logs from the floor to here, two blocks out of the water. */
    private static final BlockPos PILE = new BlockPos(18, 6, 24);

    private SeagullGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(SeagullGameTests.class);
    }

    // ------------------------------------------------------------------ fixtures

    private static void basin(GameTestHelper h) {
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                boolean rim = x == 0 || z == 0 || x == SIZE - 1 || z == SIZE - 1;
                for (int y = 2; y <= WATER_TOP + 1; y++) {
                    h.setBlock(new BlockPos(x, y, z), rim ? Blocks.STONE : y <= WATER_TOP ? Blocks.WATER : Blocks.AIR);
                }
            }
        }
        for (int y = 2; y <= PILE.getY(); y++) h.setBlock(new BlockPos(PILE.getX(), y, PILE.getZ()), Blocks.OAK_LOG);
    }

    /** Day, clear weather; the clock and the weather go back when the test ends. */
    private static void day(GameTestHelper h) {
        remember(h);
        clock(h, 1000, false);
    }

    /** Puts the level's clock and weather back as they are now when the test ends. */
    private static void remember(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        long before = level.getDayTime();
        boolean raining = level.isRaining(), thundering = level.isThundering();
        MobTestSupport.atEnd(h, () -> {
            level.setDayTime(before);
            level.setWeatherParameters(raining ? 0 : 6000, raining ? 6000 : 0, raining, thundering);
            level.setRainLevel(raining ? 1f : 0f);
            level.setThunderLevel(thundering ? 1f : 0f);
        });
    }

    private static void clock(GameTestHelper h, long dayTime, boolean storm) {
        ServerLevel level = h.getLevel();
        level.setDayTime(dayTime);
        level.setWeatherParameters(storm ? 0 : 6000, storm ? 6000 : 0, storm, storm);
        level.setRainLevel(storm ? 1f : 0f);
        level.setThunderLevel(storm ? 1f : 0f);
    }

    /** A port registered at the basin's middle, removed again when the test ends. */
    private static Port port(GameTestHelper h) {
        ResourceLocation id = Constants.id("gametest/gulls_" + UUID.randomUUID());
        BlockPos centre = h.absolutePos(new BlockPos(SIZE / 2, WATER_TOP + 1, SIZE / 2));
        Port port = new Port(id, PortKind.SEAFARER_VILLAGE, h.getLevel().dimension(), centre, new BoundingBox(centre),
                Climate.TEMPERATE, List.of());
        PortRegistry registry = PortRegistry.get(h.getLevel().getServer());
        registry.add(port);
        MobTestSupport.atEnd(h, () -> registry.remove(id));
        return port;
    }

    private static void discardGulls(GameTestHelper h, List<Seagull> gulls) {
        MobTestSupport.atEnd(h, () -> gulls.forEach(Seagull::discard));
    }

    // ------------------------------------------------------------------ tests

    /** By day the spawner sends 3 to 8 gulls to a port, and they circle over its water, within the flock's radius. */
    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 400, batch = "pirates_n_ships_seagull_port")
    public static void aFlockComesToAPortAndStaysOverIt(GameTestHelper h) {
        basin(h);
        day(h);
        ConfigOverrides.during(h, SeagullConfig.SPAWN_CHANCE_PER_MINUTE, 1.0);
        Port port = port(h);
        Vec3 player = Vec3.atCenterOf(port.centre()).add(0, 2, 30);
        List<Seagull> flock = SeagullSpawner.attempt(h.getLevel(), player, h.getLevel().getRandom());
        discardGulls(h, flock);
        h.assertTrue(flock.size() >= FlockRules.MIN_FLOCK && flock.size() <= FlockRules.MAX_FLOCK, "a flock of 3 to 8: " + flock.size() + ", anchors "
                + SeagullAnchors.near(h.getLevel(), player) + ", water at the port " + SeagullAnchors.openWater(h.getLevel(), port.centre(), 8)
                + ", surface there " + h.getLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, port.centre().getX(), port.centre().getZ())
                + ", below the centre " + h.getLevel().getBlockState(port.centre().below()));
        SeagullAnchor anchor = flock.get(0).anchor();
        h.assertTrue(anchor != null && anchor.kind() == SeagullAnchor.Kind.PORT && anchor.key().equals("port:" + port.id()),
                "the flock joined the port: " + anchor);
        h.assertValueEqual(SeagullSpawner.count(h.getLevel(), anchor), flock.size(), "gulls counted at the port");
        Vec3 home = anchor.home();
        h.assertTrue(Math.abs(home.y - h.absoluteVec(new Vec3(0, WATER_TOP + 1, 0)).y) < 0.01, "home on the water: " + home + ", port centre " + port.centre() + ", surface there "
                + h.getLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, port.centre().getX(), port.centre().getZ())
                + ", below the centre " + h.getLevel().getBlockState(port.centre().below()) + ", at it " + h.getLevel().getBlockState(port.centre()));
        h.runAfterDelay(300, () -> {
            for (Seagull g : flock) {
                double flat = Math.hypot(g.getX() - home.x, g.getZ() - home.z);
                h.assertTrue(g.isAlive(), "a gull died");
                h.assertTrue(flat <= FlockRules.MAX_DISTANCE + 4, "a gull strayed " + flat + " blocks from the port's water");
                h.assertTrue(g.getY() > home.y + 3, "a gull flies low: " + (g.getY() - home.y));
                h.assertTrue(g.isFlying() && g.state() == Seagull.State.CIRCLE, "a gull is not circling: " + g.state());
            }
            // a second attempt fills the port up to max_per_anchor and no further
            List<Seagull> more = SeagullSpawner.attempt(h.getLevel(), player, h.getLevel().getRandom());
            discardGulls(h, more);
            h.assertTrue(flock.size() + more.size() <= SeagullConfig.MAX_PER_ANCHOR.get(),
                    "more than max_per_anchor: " + flock.size() + " + " + more.size());
            h.succeed();
        });
    }

    /** A gull sent to a pile lands on its top, folds its wings and stays; the pile beats the basin's rim as a perch. */
    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 300, batch = "pirates_n_ships_seagull_perch")
    public static void aGullPerchesOnAPile(GameTestHelper h) {
        basin(h);
        day(h);
        ServerLevel level = h.getLevel();
        BlockPos pile = h.absolutePos(PILE);
        BlockPos rim = h.absolutePos(new BlockPos(0, WATER_TOP + 1, 20));
        double water = h.absoluteVec(new Vec3(0, WATER_TOP + 1, 0)).y;
        PerchRules.Candidate onPile = SeagullPerches.describe(level, pile, SeagullPerches.top(level, pile), 0, water);
        PerchRules.Candidate onRim = SeagullPerches.describe(level, rim, SeagullPerches.top(level, rim), 0, water);
        h.assertTrue(PerchRules.valid(onPile), "the pile is a perch: " + onPile);
        h.assertTrue(onPile.post() && onPile.nearWater(), "the pile is a post by the water: " + onPile);
        h.assertTrue(PerchRules.score(onPile) > PerchRules.score(onRim), "the pile beats the rim: " + onPile + " / " + onRim);
        BlockPos underWater = h.absolutePos(new BlockPos(10, WATER_TOP, 10));
        h.assertTrue(!PerchRules.valid(SeagullPerches.describe(level, underWater, 1, 0, water)), "water is no perch");

        Seagull gull = h.spawn(MobContent.SEAGULL.get(), new Vec3(30, 14, 30));
        gull.setAnchor(SeagullAnchor.free(h.absoluteVec(new Vec3(24, WATER_TOP + 1, 24))));
        gull.approach(new SeagullPerches.Perch(pile, 1.0, null));
        h.runAfterDelay(250, () -> {
            h.assertValueEqual(gull.state(), Seagull.State.PERCHED, "the gull's state");
            Vec3 feet = gull.position();
            h.assertTrue(Math.abs(feet.x - (pile.getX() + 0.5)) < 0.05 && Math.abs(feet.z - (pile.getZ() + 0.5)) < 0.05
                    && Math.abs(feet.y - (pile.getY() + 1)) < 0.05, "the gull stands on the pile: " + h.relativeVec(feet));
            h.assertValueEqual(gull.pose(), Seagull.POSE_PERCH, "wings folded");
            h.succeed();
        });
    }

    /** Gulls joined to a ship go where the ship goes, and count the blocks they follow it. */
    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 400, batch = "pirates_n_ships_seagull_ship")
    public static void gullsFollowAShip(GameTestHelper h) {
        day(h);
        for (int x = 0; x < SIZE; x++) for (int z = 0; z < SIZE; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        BlockPos helm = new BlockPos(8, 3, 24);
        for (int x = 7; x <= 9; x++) for (int z = 23; z <= 25; z++) h.setBlock(new BlockPos(x, 2, z), Blocks.OAK_PLANKS);
        h.setBlock(helm, AssemblyContent.HELM.get());
        AssemblyResult r = ShipTestCleanup.assemble(h, helm);
        h.assertTrue(r.success() && r.shipId() != null, "assembly failed: " + r);
        ShipBody ship = SableShips.byId(h.getLevel(), r.shipId());
        h.assertTrue(ship != null, "no ship");
        Seagull gull = h.spawn(MobContent.SEAGULL.get(), new Vec3(8, 14, 30));
        discardGulls(h, List.of(gull));
        gull.setAnchor(SeagullAnchor.ship(ship.id(), SeagullAnchors.shipHome(ship)));
        BlockPos plotHelm = ship.plotBlocks().stream().filter(p -> ship.level().getBlockState(p).is(AssemblyContent.HELM.get()))
                .findFirst().orElseThrow();
        Vec3[] start = new Vec3[1];
        h.runAfterDelay(10, () -> start[0] = ship.toWorld(Vec3.atCenterOf(plotHelm)));
        // the ship moves 24 blocks east in steps of 2 (12 steps, one every 5 ticks), like a ship sailing slowly
        for (int i = 1; i <= 12; i++) {
            int step = i;
            h.runAfterDelay(20 + 5 * i, () -> ship.placeAt(Vec3.atCenterOf(plotHelm), start[0].add(2 * step, 0, 0), ship.orientation()));
        }
        h.runAfterDelay(320, () -> {
            Vec3 helmNow = ship.toWorld(Vec3.atCenterOf(plotHelm));
            Vec3 home = SeagullAnchors.shipHome(ship);
            h.assertTrue(helmNow.x - start[0].x > 20, "the ship did not move: " + start[0] + " -> " + helmNow);
            double flat = Math.hypot(gull.getX() - home.x, gull.getZ() - home.z);
            h.assertTrue(flat <= FlockRules.MAX_DISTANCE + 4, "the gull did not follow: " + flat + " blocks from the ship");
            h.assertTrue(gull.followed() > 20, "the gull counted " + gull.followed() + " blocks followed");
            h.assertValueEqual(gull.anchor().key(), "ship:" + ship.id(), "still the ship's gull");
            h.succeed();
        });
    }

    /** Every cry the server lets out belongs to a gull, at its place; a gull calls by itself within the interval. */
    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 300, batch = "pirates_n_ships_seagull_cry")
    public static void criesComeOnlyFromGulls(GameTestHelper h) {
        basin(h);
        day(h);
        ConfigOverrides.during(h, SeagullConfig.CALL_INTERVAL_SECONDS, 5);
        Seagull.forgetCries();
        h.runAfterDelay(40, () -> h.assertTrue(Seagull.cries().isEmpty(), "a cry without a gull: " + Seagull.cries()));
        h.runAfterDelay(41, () -> {
            Seagull gull = h.spawn(MobContent.SEAGULL.get(), new Vec3(24, 14, 24));
            discardGulls(h, List.of(gull));
            gull.setAnchor(SeagullAnchor.free(h.absoluteVec(new Vec3(24, WATER_TOP + 1, 24))));
            gull.cry();
            Seagull.Cry first = Seagull.cries().get(Seagull.cries().size() - 1);
            h.assertValueEqual(first.gull(), gull.getUUID(), "the cry's gull");
            h.assertTrue(first.at().distanceTo(gull.position()) < 0.01, "the cry comes from the gull");
            h.runAfterDelay(240, () -> {
                long own = Seagull.cries().stream().filter(c -> c.gull().equals(gull.getUUID())).count();
                h.assertTrue(own >= 2, "the gull did not call by itself: " + own);
                for (Seagull.Cry c : Seagull.cries()) {
                    h.assertTrue(h.getLevel().getEntity(c.gull()) instanceof Seagull, "a cry from something else: " + c);
                }
                h.succeed();
            });
        });
    }

    /** No flock at night or in a storm; a gull out at night flies to a perch and keeps quiet. */
    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 400, batch = "pirates_n_ships_seagull_night")
    public static void noGullsAtNightOrInAStorm(GameTestHelper h) {
        basin(h);
        remember(h);
        ConfigOverrides.during(h, SeagullConfig.SPAWN_CHANCE_PER_MINUTE, 1.0);
        Port port = port(h);
        Vec3 player = Vec3.atCenterOf(port.centre()).add(0, 2, 30);
        clock(h, 18000, false);
        h.assertTrue(SeagullSpawner.attempt(h.getLevel(), player, h.getLevel().getRandom()).isEmpty(), "gulls came at night");
        clock(h, 12500, false);
        h.assertTrue(SeagullSpawner.attempt(h.getLevel(), player, h.getLevel().getRandom()).isEmpty(), "gulls came at dusk");
        clock(h, 1000, true);
        h.assertTrue(SeagullSpawner.attempt(h.getLevel(), player, h.getLevel().getRandom()).isEmpty(), "gulls came in a storm");
        clock(h, 18000, false);
        Seagull.forgetCries();
        Seagull gull = h.spawn(MobContent.SEAGULL.get(), new Vec3(24, 14, 24));
        discardGulls(h, List.of(gull));
        gull.setAnchor(SeagullAnchor.free(h.absoluteVec(new Vec3(24, WATER_TOP + 1, 24))));
        h.runAfterDelay(300, () -> {
            h.assertTrue(gull.isQuiet(), "the gull is not quiet at night");
            h.assertTrue(gull.isAlive() && gull.state() == Seagull.State.PERCHED, "the gull did not roost: " + gull.state() + " at "
                    + h.relativeVec(gull.position()) + ", perch " + (gull.perch() == null ? null : h.relativePos(gull.perch().pos())));
            h.assertValueEqual(gull.perch().pos(), h.absolutePos(PILE), "the gull roosts on the pile");
            h.assertTrue(Seagull.cries().stream().noneMatch(c -> c.gull().equals(gull.getUUID())), "the gull called at night");
            h.succeed();
        });
    }
}
