package com.richardsenger.piratesnships.world.village;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.gametest.ConfigOverrides;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.ship.template.ShipTemplates;
import com.richardsenger.piratesnships.trade.market.PortKind;
import com.richardsenger.piratesnships.world.WorldConfig;
import com.richardsenger.piratesnships.world.port.Berth;
import com.richardsenger.piratesnships.world.port.Port;
import com.richardsenger.piratesnships.world.port.PortRegistry;
import com.richardsenger.piratesnships.world.port.PortService;
import com.richardsenger.piratesnships.world.port.ShipSpot;
import com.richardsenger.piratesnships.world.port.ShipSpots;
import com.richardsenger.piratesnships.world.structure.BerthBasins;
import com.richardsenger.piratesnships.world.structure.HarbourPlanner;
import com.richardsenger.piratesnships.world.structure.PierExtensions;
import com.richardsenger.piratesnships.world.structure.PlanReport;
import com.richardsenger.piratesnships.world.structure.StructureLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The harbour front (STR15, design.md §10.1 "Harbour fronts"; {@link HarbourPlanner}, {@link HarbourTier}) on
 * {@link VillageLayoutGameTests}' straight test beach (the sea to the north, five rows deep, sand a row over the sea):
 *
 * <ul>
 *     <li>{@link #townsGetHarbourFronts}: {@link #TOWN_SEEDS} and {@link #BUILDING_SEEDS} planned as towns (a site scoring
 *     1): at least four quay runs with runs on both sides of the dock head, two piers, a mole at the end of the quays (the
 *     beach runs straight far beyond {@link #MOLE_SHORE_RUN}), {@link #MIN_TOWN_BUILDINGS} quay buildings (808: three)
 *     with no two of a kind side by side, every run on the dock head's paving row, every berth inside its basin and over
 *     natural water, the piers {@code pier_spacing} apart; of these and {@link #SCAN} at least half the towns have four
 *     quay buildings.</li>
 *     <li>{@link #villagesKeepSmallHarbours}: the village seeds: at most two runs, one pier or a small jetty besides it.</li>
 *     <li>{@link #harbourOffKeepsTheDockHead}: {@code harbour.enabled} off, no harbour front.</li>
 *     <li>{@code townHarbourPlaced<n>}, {@code villageHarbourPlaced<n>}: placed for real and written as
 *     {@code str15_town_<seed>.schem} and {@code str15_village_<seed>.schem}; every berth is water five rows down (its
 *     basin carved), the quay's pillars reach the floor; in the towns, with the moorings of the dock head's pier taken one
 *     by one, the delivery search ({@link ShipSpots}' rules) moors the next ship at a harbour front pier's berth, and a
 *     ship arriving on a lane near that pier is put in the town's port.</li>
 * </ul>
 */
public final class HarbourGameTests {

    /** The town seeds (each a town with its full harbour front on the test beach), placed and dumped. */
    public static final long[] TOWN_SEEDS = {202L, 808L};
    /** The village seeds placed and dumped (one with a run a side, one with a jetty). */
    public static final long[] VILLAGE_SEEDS = {1234L, 5150L};
    /**
     * The town seeds held to {@link #MIN_TOWN_BUILDINGS} quay buildings. 808's west quays end at a square of the jigsaw
     * six blocks behind them, too big to cut back (its streets carry more than {@code HarbourPlanner.MAX_CUT} pieces), so
     * it gets three; 404 stands in for it.
     */
    static final long[] BUILDING_SEEDS = {202L, 404L};
    /** Further town seeds whose harbours are only logged (and counted for the share with four buildings). */
    static final long[] SCAN = {101L, 303L, 505L, 606L, 707L, 909L, 1010L, 3333L};

    /** The quay buildings a placed town has at least. */
    static final int MIN_TOWN_BUILDINGS = 4;
    /** The straight shore a town needs for its mole to be required here. */
    static final int MOLE_SHORE_RUN = 36;

    private HarbourGameTests() {
    }

    /**
     * The harbour front a plan kept (planned with the sea to the north): the quay runs west and east of the dock head, the
     * harbour's piers, its buildings west to east, whether a mole stands at the end of the quays.
     */
    record Front(int west, int east, int piers, List<String> buildings, boolean mole) {

        static Front of(List<StructurePiece> pieces) {
            BoundingBox dock = pieces.get(0).getBoundingBox();
            int west = 0, east = 0, piers = 0;
            boolean mole = false;
            List<StructurePiece> quayBuildings = new ArrayList<>();
            for (StructurePiece p : pieces) {
                String name = com.richardsenger.piratesnships.world.structure.ShoreBuildings.name(p);
                if (HarbourPlanner.isQuayPiece(p) && !HarbourPlanner.END.equals(name)) {
                    if (p.getBoundingBox().maxX() < dock.minX()) west++;
                    else east++;
                }
                if (Set.of("pier_stone", "jetty_small").contains(name) || "pier".equals(name) && !p.getBoundingBox().inflatedBy(1).intersects(dock)) {
                    piers++;
                }
                if (HarbourPlanner.isQuayBuilding(p)) quayBuildings.add(p);
                // a mole beside a quay run
                if (com.richardsenger.piratesnships.world.structure.ShoreBuildings.isMole(p)) {
                    for (StructurePiece q : pieces) {
                        if (HarbourPlanner.isQuayPiece(q) && q.getBoundingBox().inflatedBy(1).intersects(p.getBoundingBox())) mole = true;
                    }
                }
            }
            quayBuildings.sort(java.util.Comparator.comparingInt(b -> b.getBoundingBox().minX()));
            List<String> names = quayBuildings.stream().map(com.richardsenger.piratesnships.world.structure.ShoreBuildings::name).toList();
            return new Front(west, east, piers, names, mole);
        }
    }

    /** No two quay buildings of a kind stand side by side (neighbours along the quay, a dozen blocks apart at most). */
    static void assertNoTwoOfAKind(GameTestHelper helper, List<StructurePiece> pieces, long seed) {
        List<StructurePiece> qb = new ArrayList<>(pieces.stream().filter(HarbourPlanner::isQuayBuilding).toList());
        qb.sort(java.util.Comparator.comparingInt(b -> b.getBoundingBox().minX()));
        for (int i = 1; i < qb.size(); i++) {
            BoundingBox a = qb.get(i - 1).getBoundingBox(), b = qb.get(i).getBoundingBox();
            boolean neighbours = b.minX() - a.maxX() <= 4;
            String na = com.richardsenger.piratesnships.world.structure.ShoreBuildings.name(qb.get(i - 1));
            String nb = com.richardsenger.piratesnships.world.structure.ShoreBuildings.name(qb.get(i));
            helper.assertTrue(!neighbours || !na.equals(nb), "seed " + seed + ": two " + na + " side by side at " + a + " and " + b);
        }
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(HarbourGameTests.class);
    }

    private static int seaY(GameTestHelper helper) {
        return helper.absolutePos(BlockPos.ZERO).getY() + VillageLayoutGameTests.SEA_Y;
    }

    @ModGameTest(timeoutTicks = 600, batch = "pirates_n_ships_harbour_plans")
    public static void townsGetHarbourFronts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int seaY = seaY(helper);
        int towns = 0;
        int withFour = 0;
        for (long seed : SCAN) {
            List<StructurePiece> pieces = VillageLayoutGameTests.planVillage(helper, level, seaY, seed, 1.0);
            PlanReport report = PlanReport.latest(PortKind.SEAFARER_VILLAGE).orElseThrow();
            Front front = Front.of(pieces);
            Constants.LOG.info("STR15 scan town seed {}: town {}, {}; kept {}", seed, report.town, report.harbour, front);
            if (!report.town) continue;
            towns++;
            if (front.buildings().size() >= MIN_TOWN_BUILDINGS) withFour++;
        }
        java.util.Set<Long> seeds = new java.util.LinkedHashSet<>();
        for (long seed : TOWN_SEEDS) seeds.add(seed);
        for (long seed : BUILDING_SEEDS) seeds.add(seed);
        for (long seed : seeds) {
            List<StructurePiece> pieces = VillageLayoutGameTests.planVillage(helper, level, seaY, seed, 1.0);
            PlanReport report = PlanReport.latest(PortKind.SEAFARER_VILLAGE).orElseThrow();
            helper.assertTrue(report.town, "seed " + seed + ": a town");
            HarbourPlanner.Result harbour = report.harbour;
            helper.assertTrue(harbour != null && harbour.tier().town(), "seed " + seed + ": the town's harbour front: " + harbour);
            Constants.LOG.info("STR15 town seed {}: {}", seed, harbour);
            Front front = Front.of(pieces);
            Constants.LOG.info("STR15 town seed {} kept: {}", seed, front);
            helper.assertTrue(front.west() + front.east() >= 4, "seed " + seed + ": at least four quay runs: " + front);
            helper.assertTrue(front.west() > 0 && front.east() > 0, "seed " + seed + ": quays on both sides of the dock head: " + front);
            helper.assertTrue(1 + front.piers() >= 2, "seed " + seed + ": two piers or more: " + front);
            boolean held = java.util.Arrays.stream(BUILDING_SEEDS).anyMatch(b -> b == seed);
            int least = held ? MIN_TOWN_BUILDINGS : MIN_TOWN_BUILDINGS - 1;
            helper.assertTrue(front.buildings().size() >= least, "seed " + seed + ": at least " + least + " buildings facing the harbour: "
                    + front);
            towns++;
            if (front.buildings().size() >= MIN_TOWN_BUILDINGS) withFour++;
            assertNoTwoOfAKind(helper, pieces, seed);
            // the test beach runs straight far beyond MOLE_SHORE_RUN blocks
            helper.assertTrue(front.mole(), "seed " + seed + ": a mole at the end of the quays: " + front);
            assertHarbour(helper, level, pieces, seaY, seed);
        }
        Constants.LOG.info("STR15: {} of {} towns have {} quay buildings or more", withFour, towns, MIN_TOWN_BUILDINGS);
        helper.assertTrue(withFour * 2 >= towns, withFour + " of " + towns + " towns have " + MIN_TOWN_BUILDINGS
                + " quay buildings or more, at least half");
        helper.succeed();
    }

    @ModGameTest(timeoutTicks = 400, batch = "pirates_n_ships_harbour_plans")
    public static void villagesKeepSmallHarbours(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int seaY = seaY(helper);
        int withRuns = 0;
        for (long seed : VillageLayoutGameTests.VILLAGE_SEEDS) {
            List<StructurePiece> pieces = VillageLayoutGameTests.planVillage(helper, level, seaY, seed);
            HarbourPlanner.Result harbour = PlanReport.latest(PortKind.SEAFARER_VILLAGE).orElseThrow().harbour;
            Constants.LOG.info("STR15 village seed {}: {}", seed, harbour);
            StructureLayout layout = StructureLayout.of(pieces);
            helper.assertValueEqual(layout.named("pier").size(), 1, "seed " + seed + ": the dock head's pier only");
            helper.assertTrue(layout.named("pier_stone").isEmpty(), "seed " + seed + ": no stone pier in a village");
            int jetties = layout.named("jetty_small").size();
            helper.assertTrue(jetties <= 1, "seed " + seed + ": one pier, or two with the jetty");
            long runs = pieces.stream().filter(p -> HarbourPlanner.isQuayPiece(p) && !HarbourPlanner.END.equals(
                    com.richardsenger.piratesnships.world.structure.ShoreBuildings.name(p))).count();
            helper.assertTrue(runs <= 2, "seed " + seed + ": at most two quay runs: " + runs);
            helper.assertTrue(pieces.stream().noneMatch(HarbourPlanner::isQuayBuilding), "seed " + seed + ": no quay buildings");
            if (runs > 0) withRuns++;
            assertHarbour(helper, level, pieces, seaY, seed);
        }
        helper.assertTrue(withRuns >= 2, withRuns + " of the village seeds have a quay run");
        helper.succeed();
    }

    /** {@code world.structures.seafarer_village.harbour.enabled} off: the dock head and its pier only (own batch: config). */
    @ModGameTest(timeoutTicks = 200, batch = "pirates_n_ships_config_harbour_off")
    public static void harbourOffKeepsTheDockHead(GameTestHelper helper) {
        ConfigOverrides.during(helper, WorldConfig.HARBOUR_ENABLED, false);
        List<StructurePiece> pieces = VillageLayoutGameTests.planVillage(helper, helper.getLevel(), seaY(helper), TOWN_SEEDS[0], 1.0);
        helper.assertTrue(pieces.stream().noneMatch(p -> HarbourPlanner.isQuayPiece(p) || HarbourPlanner.isQuayBuilding(p)),
                "no quay runs");
        helper.assertTrue(PlanReport.latest(PortKind.SEAFARER_VILLAGE).orElseThrow().harbour == null, "no harbour in the report");
        helper.succeed();
    }

    /**
     * The plan's harbour rules: every quay run on the dock head's paving row (its row 5), every berth inside a basin and
     * over natural water, the harbour front's piers at least {@code pier_spacing} of water from every other deck.
     */
    static void assertHarbour(GameTestHelper helper, ServerLevel level, List<StructurePiece> pieces, int seaY, long seed) {
        int deck = pieces.get(0).getBoundingBox().minY();
        helper.assertValueEqual(deck, seaY + 1, "seed " + seed + ": the dock head's paving a row over the sea");
        for (StructurePiece p : pieces) {
            if (HarbourPlanner.isQuayPiece(p)) {
                helper.assertValueEqual(p.getBoundingBox().minY() + 5, deck, "seed " + seed + ": " + p.getBoundingBox() + " on the quay's row");
            }
        }
        var templates = level.getStructureManager();
        List<com.richardsenger.piratesnships.world.port.ShipSpot.Rect> basins = BerthBasins.basins(pieces, templates,
                WorldConfig.PORTS_SHIP_CLEARANCE.get());
        for (BerthBasins.Moored m : BerthBasins.berths(pieces, templates)) {
            BlockPos b = m.berth().pos();
            helper.assertValueEqual(b.getY(), seaY, "seed " + seed + ": berth " + b.toShortString() + " at the sea surface");
            helper.assertTrue(b.getZ() < VillageLayoutGameTests.PLAN_SHORE_Z, "seed " + seed + ": berth " + b.toShortString() + " over the sea");
            helper.assertTrue(basins.stream().anyMatch(r -> r.contains(b.getX(), b.getZ())), "seed " + seed + ": berth " + b.toShortString()
                    + " in a basin");
        }
        List<BoundingBox> decks = new ArrayList<>();
        for (StructurePiece p : pieces) {
            String name = com.richardsenger.piratesnships.world.structure.ShoreBuildings.name(p);
            if (Set.of("pier", "pier_stone", "jetty_small").contains(name)) decks.add(p.getBoundingBox());
        }
        int spacing = WorldConfig.HARBOUR_PIER_SPACING.get();
        for (int i = 0; i < decks.size(); i++) {
            for (int j = i + 1; j < decks.size(); j++) {
                int gap = com.richardsenger.piratesnships.world.structure.HarbourRules.gap(decks.get(i).minX() + 1, decks.get(i).maxX() - 1,
                        decks.get(j).minX() + 1, decks.get(j).maxX() - 1);
                helper.assertTrue(gap >= spacing, "seed " + seed + ": piers " + decks.get(i) + " and " + decks.get(j) + " " + gap
                        + " apart, at least " + spacing);
            }
        }
    }

    // ------------------------------------------------------------------ placed

    @ModGameTest(template = GameTestTemplates.EMPTY_224_DEEP, timeoutTicks = 600, batch = "pirates_n_ships_harbour_town")
    public static void townHarbourPlaced1(GameTestHelper helper) {
        placeTown(helper, TOWN_SEEDS[0]);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_224_DEEP, timeoutTicks = 600, batch = "pirates_n_ships_harbour_town")
    public static void townHarbourPlaced2(GameTestHelper helper) {
        placeTown(helper, TOWN_SEEDS[1]);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 400, batch = "pirates_n_ships_harbour_village")
    public static void villageHarbourPlaced1(GameTestHelper helper) {
        placeVillage(helper, VILLAGE_SEEDS[0]);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 400, batch = "pirates_n_ships_harbour_village")
    public static void villageHarbourPlaced2(GameTestHelper helper) {
        placeVillage(helper, VILLAGE_SEEDS[1]);
    }

    private static void placeVillage(GameTestHelper helper, long seed) {
        StructureStart start = VillageLayoutGameTests.place(helper, seed, null, VillageLayoutGameTests.SIZE, "str15_village_");
        assertPlaced(helper, start, seed);
        cleanup(helper, start);
        helper.succeed();
    }

    private static void placeTown(GameTestHelper helper, long seed) {
        StructureStart start = VillageLayoutGameTests.place(helper, seed, 1.0, VillageLayoutGameTests.TOWN_ARENA, "str15_town_");
        Port port = assertPlaced(helper, start, seed);
        assertDeliveriesUseTheHarbour(helper, start, port, seed);
        cleanup(helper, start);
        helper.succeed();
    }

    private static Port port(GameTestHelper helper, StructureStart start) {
        return PortRegistry.get(helper.getLevel().getServer()).index()
                .byId(PortService.portId(PortKind.SEAFARER_VILLAGE, PortService.centreOf(new PiecesContainer(start.getPieces()))))
                .orElseThrow();
    }

    /** Every berth water down to five rows (its basin), every quay pillar standing on the floor. */
    private static Port assertPlaced(GameTestHelper helper, StructureStart start, long seed) {
        ServerLevel level = helper.getLevel();
        Port port = port(helper, start);
        for (Berth berth : port.berths()) {
            for (int dy = 0; dy <= 5; dy++) {
                helper.assertTrue(level.getBlockState(berth.pos().below(dy)).is(Blocks.WATER), "seed " + seed + ": berth "
                        + berth.pos().toShortString() + " water " + dy + " rows down");
            }
        }
        int pillars = 0;
        for (StructurePiece p : start.getPieces()) {
            if (!HarbourPlanner.isQuayPiece(p)) continue;
            BoundingBox b = p.getBoundingBox();
            for (int x = b.minX(); x <= b.maxX(); x++) {
                for (int z = b.minZ(); z <= b.maxZ(); z++) {
                    var state = level.getBlockState(new BlockPos(x, b.minY() + 1, z));
                    if (!state.is(Blocks.STONE_BRICKS) && !state.is(Blocks.MOSSY_STONE_BRICKS)) continue;
                    pillars++;
                    // down the pillar and its footing (carried to the floor, PIER1): never water under it
                    int y = b.minY() + 1;
                    while (y > b.minY() - 64 && isPillar(level.getBlockState(new BlockPos(x, y - 1, z)))) y--;
                    helper.assertTrue(level.getBlockState(new BlockPos(x, y - 1, z)).getFluidState().isEmpty(), "seed " + seed
                            + ": the quay pillar at " + x + " " + z + " stands on the floor");
                }
            }
        }
        Constants.LOG.info("STR15 placed seed {}: {} berths, {} quay pillar columns", seed, port.berths().size(), pillars);
        return port;
    }

    private static boolean isPillar(net.minecraft.world.level.block.state.BlockState s) {
        return s.is(Blocks.STONE_BRICKS) || s.is(Blocks.MOSSY_STONE_BRICKS) || s.is(Blocks.COBBLESTONE) || s.is(Blocks.MOSSY_COBBLESTONE);
    }

    /**
     * With the moorings of the dock head's pier (and its sections) taken one by one, the delivery search moors the next
     * ship at a berth of a harbour front pier; a ship arriving on a lane beside that pier is put in the town's port.
     */
    private static void assertDeliveriesUseTheHarbour(GameTestHelper helper, StructureStart start, Port port, long seed) {
        ServerLevel level = helper.getLevel();
        StructureLayout layout = StructureLayout.of(start.getPieces());
        BoundingBox dockPier = VillageLayoutGameTests.dockPier(helper, layout, seed);
        List<BoundingBox> dockChain = new ArrayList<>(List.of(dockPier));
        VillageLayoutGameTests.sectionsOf(layout, dockPier).forEach(p -> dockChain.add(p.box()));
        Set<Integer> dockBerths = new HashSet<>();
        for (int i = 0; i < port.berths().size(); i++) {
            BlockPos b = port.berths().get(i).pos();
            for (BoundingBox box : dockChain) {
                if (box.isInside(new BlockPos(b.getX(), box.minY(), b.getZ()))) dockBerths.add(i);
            }
        }
        helper.assertTrue(dockBerths.size() < port.berths().size(), "seed " + seed + ": berths beyond the dock head's pier");
        ShipSpots.Shape shape = ShipSpots.shape(level, ShipTemplates.STARTER_SLOOP_BASIC_ID).orElseThrow();
        int surface = ShipSpots.surface(port).orElseThrow();
        int depth = WorldConfig.PORTS_BERTH_DEPTH.get();
        List<ShipSpot.Anchor> anchors = ShipSpots.anchors(level, port);
        List<ShipSpot.Rect> taken = new ArrayList<>();
        ShipSpot.Columns columns = (x, z) -> ShipSpots.flags(level, x, z, surface, shape.draught(), depth, shape.above());
        int harbourBerth = -1;
        for (int round = 0; round < 2 * port.berths().size() && harbourBerth < 0; round++) {
            ShipSpot.Search search = ShipSpot.find(columns, anchors, shape.hull(), ShipSpots.rules(),
                    r -> taken.stream().anyMatch(t -> t.minX() <= r.maxX() + 1 && t.maxX() >= r.minX() - 1 && t.minZ() <= r.maxZ() + 1
                            && t.maxZ() >= r.minZ() - 1));
            Optional<ShipSpot.Spot> spot = search.spot();
            helper.assertTrue(spot.isPresent(), "seed " + seed + ": a spot in round " + round + " (" + search.failure() + ")");
            if (!dockBerths.contains(spot.get().anchor())) harbourBerth = spot.get().anchor();
            else taken.add(spot.get().footprint());
        }
        helper.assertTrue(harbourBerth >= 0, "seed " + seed + ": with the dock head's moorings taken a ship moors at another berth");
        Berth berth = port.berths().get(harbourBerth);
        Constants.LOG.info("STR15 town seed {}: {} moorings taken at the dock head's pier, the next ship moors at berth {} {}", seed,
                taken.size(), harbourBerth + 1, berth.pos().toShortString());
        // a ship on a lane beside that pier belongs to the town's port, and finds deep water there
        Optional<Port> near = ShipSpots.portNear(List.of(port), level.dimension(), berth.pos().getX() + 0.5, berth.pos().getZ() - 20.5);
        helper.assertTrue(near.isPresent() && near.get().id().equals(port.id()), "seed " + seed + ": a lane point beside the harbour pier is at the port");
        ShipSpot.Search arrival = ShipSpot.find(columns, List.of(ShipSpot.Anchor.point(berth.pos().getX(), berth.pos().getZ() - 20,
                berth.bow())), shape.hull(), ShipSpots.rules(), r -> false);
        helper.assertTrue(arrival.spot().isPresent(), "seed " + seed + ": an arriving ship finds deep water off the harbour pier ("
                + arrival.failure() + ")");
    }

    private static void cleanup(GameTestHelper helper, StructureStart start) {
        ServerLevel level = helper.getLevel();
        Port port = port(helper, start);
        level.getEntitiesOfClass(com.richardsenger.piratesnships.mob.village.VillageResident.class,
                new net.minecraft.world.phys.AABB(start.getBoundingBox().getCenter()).inflate(160)).forEach(e -> e.discard());
        com.richardsenger.piratesnships.mob.village.ResidentRegistry.get(level.getServer()).remove(port.id());
    }
}
