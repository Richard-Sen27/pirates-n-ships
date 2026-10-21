package com.richardsenger.piratesnships.ship.template;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.crew.npc.CrewMember;
import com.richardsenger.piratesnships.law.flag.Faction;
import com.richardsenger.piratesnships.mob.entity.Sailor;
import com.richardsenger.piratesnships.sailing.force.SailTrim;
import com.richardsenger.piratesnships.sailing.ship.SailingRuntime;
import com.richardsenger.piratesnships.sailing.ship.SailingRuntimes;
import com.richardsenger.piratesnships.sailing.wind.WindOverride;
import com.richardsenger.piratesnships.sailing.wind.WindSample;
import com.richardsenger.piratesnships.ship.ShipTestCleanup;
import com.richardsenger.piratesnships.ship.assembly.AssemblyResult;
import com.richardsenger.piratesnships.ship.assembly.ShipHelm;
import com.richardsenger.piratesnships.ship.hull.runtime.HullRuntime;
import com.richardsenger.piratesnships.ship.hull.runtime.HullRuntimes;
import com.richardsenger.piratesnships.ship.rigging.RailingLatchBlock;
import com.richardsenger.piratesnships.ship.rigging.RatlineNets;
import com.richardsenger.piratesnships.ship.rigging.RiggingContent;
import com.richardsenger.piratesnships.ship.sable.SableShips;
import com.richardsenger.piratesnships.ship.sable.ShipBody;
import com.richardsenger.piratesnships.station.StationContent;
import com.richardsenger.piratesnships.station.lookout.CrowsNestBlock;
import com.richardsenger.piratesnships.trade.cargo.CargoContainerBlock;
import com.richardsenger.piratesnships.trade.cargo.CargoContainerBlockEntity;
import com.richardsenger.piratesnships.trade.coin.Wallet;
import com.richardsenger.piratesnships.trade.desk.HarborDeskBlockEntity;
import com.richardsenger.piratesnships.trade.desk.HarborDesks;
import com.richardsenger.piratesnships.trade.good.TradeGoods;
import com.richardsenger.piratesnships.trade.market.Climate;
import com.richardsenger.piratesnships.trade.market.PortKind;
import com.richardsenger.piratesnships.trade.net.MarketBackend;
import com.richardsenger.piratesnships.trade.net.OrderPayloads;
import com.richardsenger.piratesnships.world.port.Berth;
import com.richardsenger.piratesnships.world.port.Port;
import com.richardsenger.piratesnships.world.port.PortRegistry;
import com.richardsenger.piratesnships.world.port.PortService;
import com.richardsenger.piratesnships.worldsim.lane.Lane;
import com.richardsenger.piratesnships.worldsim.materialize.Materializer;
import com.richardsenger.piratesnships.worldsim.materialize.VoyageCrew;
import com.richardsenger.piratesnships.worldsim.voyage.Voyage;
import com.richardsenger.piratesnships.worldsim.voyage.VoyageConfig;
import com.richardsenger.piratesnships.worldsim.voyage.VoyageData;
import com.richardsenger.piratesnships.worldsim.voyage.VoyageEnd;
import com.richardsenger.piratesnships.worldsim.voyage.VoyageKind;
import com.richardsenger.piratesnships.worldsim.voyage.Voyages;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The merchant cog (SHIP4b, art/schematics/merchant_cog.py; {@code MerchantCogLayoutTest} for the layout rules) in a
 * world: placed and assembled facing north with her six nets strung, her helm and waterline row where the definition
 * says; afloat upright at her draught (rest roll and pitch within 2°, the keel, the bottom and three hold rows under
 * water) and righting herself from a heel; on a beam reach slower than the starter sloop beside her; a convoy voyage
 * materialised on her with its cargo in her crates and barrels and its armed sailors aboard; the lookout's climb up a
 * net into the nest; every station, hatch and the cabin door reachable on foot from the helm; and ordered at a
 * shipwright and picked up. Every test has its own batch.
 */
public final class MerchantCogGameTests {

    private static final String BATCH = "pirates_n_ships_ship_merchant_cog_";
    private static final ResourceLocation COG = ShipTemplates.MERCHANT_COG_ID;
    private static final BlockPos HELM = ShipTemplates.MERCHANT_COG_HELM;
    /** Water y 2..SURFACE in the 48 basin: deep enough for her five rows of draught and a heel. */
    private static final int SURFACE = 12;
    private static final int SETTLE = 200, MEASURE_FROM = 160, RIGHT_TICKS = 240;
    private static final double MAX_ANGLE = 2.0, HEEL_DEGREES = 12.0;
    /** Her draught: the waterline row 4 at the surface, so 4.5 to 5.25 rows under water (the brig's window). */
    private static final double MIN_ROWS = ShipTemplates.MERCHANT_COG_WATERLINE + 0.5, MAX_ROWS = ShipTemplates.MERCHANT_COG_WATERLINE + 1.25;

    private MerchantCogGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(MerchantCogGameTests.class);
    }

    // ------------------------------------------------------------------ fixtures

    /** A 48 × 48 basin: stone floor at y 1, water y 2..{@code surface}, no barrier ceiling up to y 48. */
    private static void basin(GameTestHelper h, int surface) {
        for (int x = 0; x < 48; x++) {
            for (int z = 0; z < 48; z++) {
                h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                boolean wall = x == 0 || x == 47 || z == 0 || z == 47;
                for (int y = 2; y <= surface + 1; y++) {
                    h.setBlock(new BlockPos(x, y, z), wall ? Blocks.STONE : y <= surface ? Blocks.WATER : Blocks.AIR);
                }
                for (int y = surface + 2; y <= 48; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (h.getBlockState(p).is(Blocks.BARRIER)) h.setBlock(p, Blocks.AIR);
                }
            }
        }
    }

    private static ShipBody cog(GameTestHelper h) {
        basin(h, SURFACE);
        ShipTemplatePlacer.Result r = ShipTemplatePlacer.place(h.getLevel(), COG, h.absolutePos(new BlockPos(24, SURFACE + 1, 44)),
                Direction.NORTH, true, true, null);
        AssemblyResult a = r.assembly();
        if (a == null || a.shipId() == null) throw new GameTestAssertException("the cog not placed and assembled: " + r.outcome() + " " + a);
        ShipTestCleanup.track(h, a.shipId());
        ShipBody ship = SableShips.byId(h.getLevel(), a.shipId());
        if (ship == null) throw new GameTestAssertException("no ship body");
        return ship;
    }

    /** The plot cell of template cell (x, y, z) on a cog placed bow north (assembly only translates). */
    private static BlockPos plot(ShipBody ship, int x, int y, int z) {
        return ShipHelm.steering(ship).offset(new BlockPos(x, y, z).subtract(HELM));
    }

    private static int count(ShipBody ship, ServerLevel level, java.util.function.Predicate<BlockState> what) {
        int n = 0;
        for (BlockPos p : ship.plotBlocks()) if (what.test(level.getBlockState(p))) n++;
        return n;
    }

    private static String fmt(double d) {
        return String.format(Locale.ROOT, "%.2f", d);
    }

    // ------------------------------------------------------------------ placing

    /**
     * Placed and assembled facing north: the waterline row on the surface, every template block and the strung net cells
     * in the ship, the six latches holding a net each, the nest aboard, one square sail.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 200, batch = BATCH + "place")
    public static void theCogPlacesAndAssemblesWithHerNets(GameTestHelper h) {
        basin(h, SURFACE);
        ShipTemplatePlacer.Result r = ShipTemplatePlacer.place(h.getLevel(), COG, h.absolutePos(new BlockPos(24, SURFACE + 1, 44)),
                Direction.NORTH, false, true, null);
        AssemblyResult a = r.assembly();
        if (a != null && a.shipId() != null) ShipTestCleanup.track(h, a.shipId());
        h.assertTrue(r.outcome() == ShipTemplatePlacer.Outcome.PLACED, "outcome " + r.outcome() + " at " + r.where());
        h.assertTrue(r.rotation() == Rotation.NONE, "rotation " + r.rotation());
        h.assertTrue(r.origin().getY() + ShipTemplates.MERCHANT_COG_WATERLINE == r.surfaceY(), "the waterline row is not at the surface");
        h.assertTrue(r.helm().equals(r.origin().offset(HELM)), "helm at " + r.helm());
        h.assertTrue(a != null && a.outcome() == AssemblyResult.Outcome.ASSEMBLED, "assembly " + a);
        ServerLevel level = h.getLevel();
        ShipBody ship = SableShips.byId(level, a.shipId());
        int cells = count(ship, level, s -> s.is(RiggingContent.NET_CELL.get()));
        h.assertTrue(a.count() == r.blocks() + cells, "assembled " + a.count() + " of " + r.blocks() + " blocks and " + cells + " net cells");
        h.assertTrue(r.blocks() == ShipOrderMath.MERCHANT_COG_BLOCKS, "template blocks " + r.blocks());
        h.assertTrue(cells > 40, "net cells " + cells);
        int latches = 0, held = 0;
        for (BlockPos p : ship.plotBlocks()) {
            if (level.getBlockState(p).getBlock() instanceof RailingLatchBlock) {
                latches++;
                if (RatlineNets.netsOf(level, p).size() == 1) held++;
            }
        }
        h.assertTrue(latches == 6 && held == 6, "latches " + latches + ", holding a net " + held);
        h.assertTrue(count(ship, level, s -> s.getBlock() instanceof CrowsNestBlock) == 1, "no nest");
        h.assertTrue(count(ship, level, s -> s.getBlock() instanceof CargoContainerBlock) == 48 + 3, "cargo containers");
        h.runAtTickTime(20, () -> {
            SailingRuntime rt = SailingRuntimes.getOrCreate(ship);
            h.assertTrue(rt != null && rt.sailCount() == 2, "the square sail and the jib " + (rt == null ? "-" : rt.sailPositions()));
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ afloat

    /** Roll and pitch [degrees] from world up in the ship frame (bow north: plot = template axes). */
    private static double[] attitude(ShipBody ship) {
        Vector3d up = ship.localUp();
        return new double[] {Math.toDegrees(Math.atan2(up.x, up.y)), Math.toDegrees(Math.atan2(-up.z, up.y))};
    }

    /** Hull rows under the surface amidships: the water's top face over the bottom of the keel at z 13. */
    private static double submergedRows(GameTestHelper h, ShipBody ship) {
        double water = h.absolutePos(new BlockPos(0, SURFACE, 0)).getY() + 1.0;
        return water - ship.toWorld(Vec3.atLowerCornerOf(plot(ship, 5, 0, 13))).y;
    }

    /**
     * Settled for 200 ticks she floats at her waterline row (4.5 to 5.25 rows under water: the hold's three lower rows
     * under, the main deck clear), within 2 degrees of upright in roll and pitch, dry.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = SETTLE + 40, batch = BATCH + "rest")
    public static void theCogFloatsUprightAtHerDraught(GameTestHelper h) {
        ShipBody ship = cog(h);
        double[] max = {0, 0};
        h.onEachTick(() -> {
            if (h.getTick() < MEASURE_FROM || h.getTick() > SETTLE || ship.isRemoved()) return;
            double[] at = attitude(ship);
            max[0] = Math.max(max[0], Math.abs(at[0]));
            max[1] = Math.max(max[1], Math.abs(at[1]));
        });
        h.runAtTickTime(SETTLE + 1, () -> {
            double rows = submergedRows(h, ship);
            Vector3d com = new Vector3d();
            ship.centerOfMass(com);
            BlockPos keel = plot(ship, 5, 0, 13);
            HullRuntime hull = HullRuntimes.get(h.getLevel(), ship.id());
            int compartments = hull == null ? -1 : hull.simulation().analysis().compartments().size();
            double water = hull == null ? -1 : hull.simulation().totalVolume();
            Constants.LOG.info("[SHIP4b] merchant cog at rest after {} ticks: {} rows under water, |roll| {}°, |pitch| {}°, mass {} kpg, "
                            + "centre of mass {} rows over the keel bottom, {} across, {} along; {} compartments, water {}",
                    SETTLE, fmt(rows), fmt(max[0]), fmt(max[1]), fmt(ship.mass()), fmt(com.y - keel.getY()), fmt(com.x - keel.getX() - 0.5),
                    fmt(com.z - keel.getZ()), compartments, fmt(water));
            h.assertTrue(rows >= MIN_ROWS && rows <= MAX_ROWS, rows + " rows under water, not " + MIN_ROWS + ".." + MAX_ROWS);
            h.assertTrue(max[0] <= MAX_ANGLE && max[1] <= MAX_ANGLE, "not upright: roll " + max[0] + "°, pitch " + max[1] + "°");
            h.assertTrue(compartments >= 2, "compartments " + compartments);
            h.assertTrue(water == 0.0, "water inside: " + water);
            h.succeed();
        });
    }

    /** Heeled 12 degrees by hand after settling, she rights herself to within 2 degrees in 12 s. */
    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = SETTLE / 2 + RIGHT_TICKS + 40, batch = BATCH + "heel")
    public static void theCogRightsHerselfFromAHeel(GameTestHelper h) {
        ShipBody ship = cog(h);
        int heelAt = SETTLE / 2;
        double[] worst = {0};
        StringBuilder trace = new StringBuilder();
        h.onEachTick(() -> {
            long t = h.getTick();
            if (ship.isRemoved()) return;
            if (t == heelAt) ship.setOrientation(new Quaterniond().rotateZ(Math.toRadians(HEEL_DEGREES)).mul(ship.orientation()));
            if (t > heelAt && (t - heelAt) % 20 == 0) trace.append(' ').append(fmt(attitude(ship)[0]));
            if (t >= heelAt + RIGHT_TICKS - 40 && t <= heelAt + RIGHT_TICKS) worst[0] = Math.max(worst[0], Math.abs(attitude(ship)[0]));
        });
        h.runAtTickTime(heelAt + RIGHT_TICKS + 1, () -> {
            Constants.LOG.info("[SHIP4b] merchant cog heeled {}° by hand: roll every 20 ticks [°]:{}; |roll| at most {}° over the last 40 ticks",
                    fmt(HEEL_DEGREES), trace, fmt(worst[0]));
            h.assertTrue(worst[0] <= MAX_ANGLE, "does not right herself: roll " + worst[0] + "°; trace" + trace);
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ speed

    /**
     * Slow by design: the cog and the starter sloop side by side in the 160 basin, both under their square sail with the
     * same moderate wind on the beam (6, from starboard) for 400 ticks; the cog makes way, but less than the sloop (her
     * sail area to displacement is well under the sloop's).
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 600, batch = BATCH + "reach")
    public static void theCogIsSlowerThanTheSloopOnABeamReach(GameTestHelper h) {
        int seaTop = 13;
        for (int x = 0; x < 160; x++) {
            for (int z = 0; z < 160; z++) {
                h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                boolean wall = x == 0 || x == 159 || z == 0 || z == 159;
                for (int y = 2; y <= seaTop + 1; y++) {
                    h.setBlock(new BlockPos(x, y, z), wall ? Blocks.STONE : y <= seaTop ? Blocks.WATER : Blocks.AIR);
                }
            }
        }
        ShipBody[] ships = new ShipBody[2];
        ResourceLocation[] ids = {COG, ShipTemplates.STARTER_SLOOP_ID};
        int[] xs = {40, 110};
        for (int i = 0; i < 2; i++) {
            ShipTemplatePlacer.Result r = ShipTemplatePlacer.place(h.getLevel(), ids[i], h.absolutePos(new BlockPos(xs[i], seaTop + 1, 150)),
                    Direction.NORTH, true, true, null);
            AssemblyResult a = r.assembly();
            if (a == null || a.shipId() == null) throw new GameTestAssertException(ids[i] + " not assembled: " + r.outcome() + " " + a);
            ShipTestCleanup.track(h, a.shipId());
            ships[i] = SableShips.byId(h.getLevel(), a.shipId());
        }
        String dim = h.getLevel().dimension().location().toString();
        int setAt = 60, measureAt = setAt + 400;
        double[] speed = {0, 0};
        h.onEachTick(() -> {
            long t = h.getTick();
            SailingRuntime cog = SailingRuntimes.getOrCreate(ships[0]);
            if (cog == null || ships[0].isRemoved()) return;
            if (t >= setAt && t < measureAt) {
                WindOverride.set(dim, WindSample.normalizeDegrees(cog.headingDegrees(ships[0]) + 90.0), 6.0, h.getLevel().getGameTime() + 40);
            }
            for (int i = 0; i < 2; i++) {
                SailingRuntime rt = SailingRuntimes.getOrCreate(ships[i]);
                if (rt == null) continue;
                if (t == setAt) for (BlockPos p : rt.sailPositions()) SailingRuntimes.setTrim(h.getLevel(), p, SailTrim.FULL);
                if (t == measureAt) speed[i] = rt.shipFrameVelocity(ships[i], new Vector3d()).length();
            }
            if (t == measureAt) WindOverride.clear(dim);
        });
        h.runAtTickTime(measureAt + 1, () -> {
            Constants.LOG.info("[SHIP4b] beam reach in wind 6 after 400 ticks: merchant cog {} blocks/s (mass {} kpg), starter sloop {} blocks/s "
                    + "(mass {} kpg)", fmt(speed[0]), fmt(ships[0].mass()), fmt(speed[1]), fmt(ships[1].mass()));
            h.assertTrue(speed[0] > 0.1, "the cog makes no way: " + speed[0] + " blocks/s");
            h.assertTrue(speed[0] < speed[1], "the cog (" + speed[0] + ") is not slower than the sloop (" + speed[1] + ")");
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ the convoy

    /**
     * A convoy voyage on the cog (the default {@code world_simulation.voyages.merchant_templates}) materialises in the
     * basin's middle: the ship is a merchant cog, the cargo (64 sugar, 32 iron) is in her hold's crates and barrels, one
     * good a container, nothing overflowed, and her armed sailors are aboard.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 200, batch = BATCH + "convoy")
    public static void aConvoyMaterialisesOnTheCogWithItsCargoInTheHold(GameTestHelper h) {
        basin(h, 10);
        h.assertTrue(VoyageConfig.MERCHANT_TEMPLATES.get().equals(List.of(COG.toString())), "merchant templates " + VoyageConfig.MERCHANT_TEMPLATES.get());
        MinecraftServer server = h.getLevel().getServer();
        BlockPos c = h.absolutePos(new BlockPos(24, 10, 24));
        List<Lane.Point> route = List.of(new Lane.Point(c.getX(), c.getZ() + 100), new Lane.Point(c.getX(), c.getZ()),
                new Lane.Point(c.getX(), c.getZ() - 200));
        Map<ResourceLocation, Integer> cargo = new LinkedHashMap<>();
        cargo.put(TradeGoods.SUGAR, 64);
        cargo.put(TradeGoods.IRON, 32);
        ResourceLocation from = Constants.id("gametest/ship4b_" + UUID.randomUUID().toString().substring(0, 8));
        Voyage v = Voyage.depart(UUID.randomUUID(), VoyageKind.CONVOY, Faction.MERCHANTS,
                Voyages.pickTemplate(VoyageConfig.MERCHANT_TEMPLATES.get(), h.getLevel().getRandom()), from, from, route, cargo,
                h.getLevel().getGameTime()).withProgress(100.0);
        VoyageData.get(server).put(v);
        ShipBody[] ship = new ShipBody[1];
        h.runAtTickTime(5, () -> {
            Materializer.Outcome o = Materializer.materialize(server, v.id());
            Voyage m = Voyages.get(server, v.id()).orElseThrow();
            m.shipId().ifPresent(id -> ShipTestCleanup.track(h, id));
            h.assertTrue(o == Materializer.Outcome.SPAWNED, "materialize: " + o);
            h.assertTrue(m.template().equals(COG), "template " + m.template());
            ship[0] = SableShips.byId(h.getLevel(), m.shipId().orElseThrow());
            h.assertTrue(ship[0] != null, "no ship");
        });
        h.runAtTickTime(15, () -> {
            ServerLevel level = h.getLevel();
            Map<String, Integer> held = new LinkedHashMap<>();
            int containers = 0, filled = 0;
            for (BlockEntity be : ship[0].plotBlockEntities()) {
                if (!(be instanceof CargoContainerBlockEntity box)) continue;
                containers++;
                if (box.count() <= 0) continue;
                filled++;
                for (ItemStack s : box.contents()) held.merge(s.getItem().toString(), s.getCount(), Integer::sum);
            }
            int total = held.values().stream().mapToInt(Integer::intValue).sum();
            Constants.LOG.info("[SHIP4b] convoy on the cog: {} containers, {} filled, cargo {}", containers, filled, held);
            h.assertTrue(total == 96 && held.size() == 2 && filled >= 1, "cargo aboard " + held + " in " + filled + " containers");
            List<LivingEntity> fighters = VoyageCrew.alive(level, ship[0], v.id(), VoyageCrew.FIGHTER_TAG);
            h.assertTrue(!fighters.isEmpty() && fighters.stream().allMatch(f -> f instanceof Sailor), "armed sailors " + fighters);
            Voyages.end(server, v.id(), VoyageEnd.CANCELLED);
            VoyageCrew.discard(level, v.id());
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ the lookout's climb and the walks

    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 500, batch = BATCH + "climb")
    public static void aPlayerClimbsTheCogsNetToTheNest(GameTestHelper h) {
        ShipNetClimbGameTests.climb(h, COG);
    }

    /**
     * The pathfinder on the cog's structure placed on land (the world's doubles): from the helmsman's place every station
     * (the winch's hand's place, the capstan on the forecastle, both pumps), the cabin door, the cell over every hatch and
     * the forecastle are reachable on foot (down the castle stairs, up the forecastle step).
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 100, batch = BATCH + "paths")
    public static void everyStationHatchAndTheCabinDoorAreReachableFromTheHelm(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        StructureTemplate t = level.getStructureManager().get(ShipTemplates.MERCHANT_COG.structure()).orElse(null);
        if (t == null) throw new GameTestAssertException("no merchant cog structure");
        BlockPos origin = h.absolutePos(new BlockPos(19, 1, 8));
        Vec3i size = t.getSize();
        for (int x = -2; x <= size.getX() + 1; x++) {
            for (int z = -2; z <= size.getZ() + 1; z++) {
                for (int y = 0; y <= size.getY() + 4; y++) {
                    BlockPos p = origin.offset(x, y, z);
                    if (level.getBlockState(p).is(Blocks.BARRIER)) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        t.placeInWorld(level, origin, origin, new StructurePlaceSettings(), level.getRandom(), Block.UPDATE_CLIENTS);
        CrewMember c = StationContent.CREW_MEMBER.get().create(level);
        if (c == null) throw new GameTestAssertException("no crew member");
        Vec3 at = Vec3.atBottomCenterOf(origin.offset(HELM.south()));
        c.moveTo(at.x, at.y, at.z, 0, 0);
        c.setStationary(true);
        level.addFreshEntity(c);
        Map<String, BlockPos> targets = new LinkedHashMap<>();
        targets.put("winch (port side)", new BlockPos(4, 7, 13));
        targets.put("winch (starboard side)", new BlockPos(6, 7, 13));
        targets.put("capstan", new BlockPos(5, 8, 6));
        targets.put("forecastle", new BlockPos(5, 8, 7));
        targets.put("fore pump", new BlockPos(1, 7, 10));
        targets.put("aft pump", new BlockPos(8, 7, 16));
        targets.put("cabin door (before it)", new BlockPos(5, 7, 16));
        targets.put("cargo hatch", new BlockPos(5, 7, 9));
        targets.put("fore hatch", new BlockPos(5, 7, 11));
        targets.put("aft hatch", new BlockPos(5, 7, 15));
        targets.put("port latch (beside it)", new BlockPos(1, 10, 22));
        targets.put("starboard latch (beside it)", new BlockPos(9, 10, 18));
        h.runAfterDelay(10, () -> {
            c.setOnGround(true);
            List<String> unreachable = new ArrayList<>();
            for (Map.Entry<String, BlockPos> e : targets.entrySet()) {
                c.getNavigation().stop();
                Path p = c.getNavigation().createPath(origin.offset(e.getValue()), 1);
                if (p == null || !p.canReach()) unreachable.add(e.getKey() + " " + e.getValue().toShortString()
                        + (p == null ? " (no path)" : " (ends at " + p.getEndNode().asBlockPos().subtract(origin).toShortString() + ")"));
            }
            c.discard();
            h.assertTrue(unreachable.isEmpty(), "not reachable from the helm: " + unreachable);
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ the shipwright

    /** Water y 2..12 in a 48 basin, a pier along z at x 23..25 (deck y 13); one berth west of it, bow north. */
    private static final int HARBOR_SURFACE = 12;
    private static final BlockPos BERTH = new BlockPos(22, HARBOR_SURFACE, 36);
    private static final BlockPos DESK = new BlockPos(24, 14, 44);

    /**
     * Orderable (SW1): a seafarer village's desk offers the cog at her price (her blocks at the sloop's rate), the logs
     * for her blocks and the wool for her 22 yard blocks (20 before SHIP5); the order takes them, and once an operator finished it she is
     * picked up at the berth, assembled.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 300, batch = BATCH + "order")
    public static void aShipwrightSellsTheCog(GameTestHelper h) {
        basin(h, HARBOR_SURFACE);
        for (int x = 23; x <= 25; x++) {
            for (int z = 1; z < 47; z++) h.setBlock(new BlockPos(x, HARBOR_SURFACE + 1, z), Blocks.SPRUCE_PLANKS);
        }
        ServerLevel level = h.getLevel();
        BoundingBox box = BoundingBox.fromCorners(h.absolutePos(BlockPos.ZERO), h.absolutePos(new BlockPos(47, 40, 47)));
        Port port = new Port(Constants.id("gametest/ship4b_" + UUID.randomUUID().toString().substring(0, 8)), PortKind.SEAFARER_VILLAGE,
                level.dimension(), h.absolutePos(new BlockPos(24, 13, 24)), box, Climate.TEMPERATE,
                List.of(new Berth(h.absolutePos(BERTH), Direction.NORTH)));
        PortService.register(level.getServer(), port);
        h.setBlock(DESK, HarborDesks.HARBOR_DESK.get().defaultBlockState());
        ((HarborDeskBlockEntity) h.getBlockEntity(DESK)).setPort(Optional.of(port.id()));

        var profile = new com.mojang.authlib.GameProfile(UUID.randomUUID(), "cog_order_test");
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        ServerPlayer p = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        new net.minecraft.server.network.ServerGamePacketListenerImpl(level.getServer(), connection, p, cookie);
        p.setPos(Vec3.atCenterOf(h.absolutePos(DESK.north())));
        p.getInventory().clearContent();
        Wallet.give(p, 1000);
        give(p, Items.OAK_LOG, 64);
        give(p, Items.WHITE_WOOL, 32);
        MarketBackend.record(p.getUUID());
        try {
            BlockPos abs = h.absolutePos(DESK);
            h.getBlockState(DESK).useWithoutItem(level, p, new BlockHitResult(Vec3.atCenterOf(abs), Direction.NORTH, abs, false));
            OrderPayloads.OrdersView view = lastOrders(h, p).view().orElseThrow(() -> new AssertionError("no orders tab"));
            OrderPayloads.OrderLine line = view.lines().stream().filter(l -> l.template().equals(COG)).findFirst()
                    .orElseThrow(() -> new AssertionError("the cog is not offered: " + view.lines()));
            int price = ShipOrderMath.merchantCogPrice();
            h.assertValueEqual(line.price(), (long) price, "price");
            h.assertValueEqual(line.logs(), ShipOrderMath.logs(ShipOrderMath.MERCHANT_COG_BLOCKS, 1.0), "logs");
            h.assertValueEqual(line.wool(), 22, "wool for 22 yard blocks");
            MarketBackend.handleOrder(p, new OrderPayloads.PlaceOrder(port.id(), COG));
            OrderPayloads.OrderResult r = lastOrders(h, p).result().orElseThrow(() -> new AssertionError("no order result"));
            h.assertTrue(r.done(), "order refused: " + r);
            h.assertValueEqual(Wallet.count(p), 1000L - price, "coins after the order");
            List<ShipOrder> orders = PortRegistry.get(level.getServer()).index().byId(port.id()).orElseThrow().orders();
            h.assertValueEqual(orders.size(), 1, "orders");
            ItemStack receipt = ItemStack.EMPTY;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                ItemStack s = p.getInventory().getItem(i);
                if (s.is(ShipOrderContent.SHIP_RECEIPT.get())) {
                    p.getInventory().setItem(i, ItemStack.EMPTY);
                    receipt = s;
                }
            }
            h.assertFalse(receipt.isEmpty(), "no receipt");
            p.setItemInHand(InteractionHand.MAIN_HAND, receipt);
            try {
                int done = level.getServer().getCommands().getDispatcher().execute("pirates ship orders finish " + orders.get(0).shortId(),
                        p.createCommandSourceStack().withPermission(2).withSuppressedOutput());
                h.assertTrue(done == 1, "orders finish returned " + done);
            } catch (CommandSyntaxException e) {
                throw new IllegalStateException(e);
            }
            ShipOrders.PickupResult picked = ShipOrders.pickup(p, abs, p.getMainHandItem()).orElseThrow();
            if (picked.ship() != null) ShipTestCleanup.track(h, picked.ship());
            h.assertValueEqual(picked.outcome(), ShipOrders.Pickup.PICKED_UP, "pickup: " + picked.message().getString());
            h.assertTrue(picked.ship() != null && SableShips.byId(level, picked.ship()) != null, "assembled: " + picked.message().getString());
        } finally {
            MarketBackend.close(p);
            MarketBackend.stopRecording(p.getUUID());
            PortRegistry.get(level.getServer()).remove(port.id());
        }
        h.succeed();
    }

    private static void give(ServerPlayer p, Item item, int count) {
        while (count > 0) {
            int n = Math.min(count, 64);
            p.getInventory().placeItemBackInInventory(new ItemStack(item, n));
            count -= n;
        }
    }

    private static OrderPayloads.Orders lastOrders(GameTestHelper h, ServerPlayer p) {
        List<CustomPacketPayload> sent = MarketBackend.record(p.getUUID());
        synchronized (sent) {
            List<OrderPayloads.Orders> orders = sent.stream().filter(OrderPayloads.Orders.class::isInstance).map(OrderPayloads.Orders.class::cast).toList();
            h.assertFalse(orders.isEmpty(), "an orders payload was sent");
            return orders.get(orders.size() - 1);
        }
    }
}
