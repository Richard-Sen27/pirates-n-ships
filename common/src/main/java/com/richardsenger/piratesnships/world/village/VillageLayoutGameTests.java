package com.richardsenger.piratesnships.world.village;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.gametest.CoastBuilder;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.mob.harbor.HarborMasterGameTests;
import com.richardsenger.piratesnships.trade.desk.HarborDesks;
import com.richardsenger.piratesnships.trade.market.PortKind;
import com.richardsenger.piratesnships.world.port.Berth;
import com.richardsenger.piratesnships.world.port.Port;
import com.richardsenger.piratesnships.world.port.PortRegistry;
import com.richardsenger.piratesnships.world.port.PortService;
import com.richardsenger.piratesnships.world.structure.DoorAccess;
import com.richardsenger.piratesnships.world.structure.PierExtensions;
import com.richardsenger.piratesnships.world.structure.PortStructure;
import com.richardsenger.piratesnships.world.structure.PlanReport;
import com.richardsenger.piratesnships.world.structure.RegionSchematic;
import com.richardsenger.piratesnships.world.structure.SiteCandidate;
import com.richardsenger.piratesnships.world.WorldConfig;
import com.richardsenger.piratesnships.core.gametest.ConfigOverrides;
import com.richardsenger.piratesnships.mob.village.ResidentPlan;
import com.richardsenger.piratesnships.mob.village.ResidentRegistry;
import com.richardsenger.piratesnships.mob.village.VillagePlan;
import com.richardsenger.piratesnships.mob.village.VillageResident;
import com.richardsenger.piratesnships.mob.village.VillagerConfig;
import com.richardsenger.piratesnships.mob.harbor.HarborMasters;
import com.richardsenger.piratesnships.world.structure.StructureLayout;
import com.richardsenger.piratesnships.world.structure.StructureLayoutGameTests;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The seafarer village's natural layout (STR3, design.md §10.1 "Natural layouts"), with STR2's tools
 * ({@link StructureLayout}, {@link RegionSchematic}, {@link StructureLayoutGameTests#beachGenerator}): the village is
 * generated headless under several seeds through the real jigsaw assembler ({@link PortStructure#plan}) and every
 * instance must not be a line and must be varied.
 *
 * <ul>
 *     <li>{@link #villageLayoutsAreNatural}: six seeds on a straight shore (sea to the north): per instance at least
 *     {@link #MIN_PIECES} pieces, a footprint aspect of at least {@link #MIN_ASPECT}, at least {@link #MIN_VARIANTS}
 *     distinct buildings of the buildings pool, the pier's far end over the water; no two instances with the same piece
 *     sequence. Each instance goes to {@code village-layout-<seed>.txt} ({@code tools/structure_check.py} reads them:
 *     {@code python3 tools/structure_check.py <dir>/village-layout-*.txt}).</li>
 *     <li>{@link #villageBeardSparesTheBerths}: vanilla's beardifier, fed the village's pieces, adds nothing over the
 *     pier's seaward half (the dock head and the pier are out of the beard's reach) and fills the ground beside a
 *     building.</li>
 *     <li>{@code villagePlaced<n>}: three seeds placed for real on a 160 by 160 beach: the pier's far end stands in
 *     water, the streets lie on the sand, the port registers with its two berths (water, open above), the harbor
 *     master stands at the dock head's desk, and the region is written as {@code seafarer_village_<seed>.schem} for
 *     {@code tools/render_generated_structure.py}.</li>
 *     <li>STR11 {@link #townLayoutsAreTowns}: {@link #TOWN_SEEDS} planned on a site scoring 1: each is a town of at least
 *     {@link #MIN_TOWN_PIECES} pieces, {@link #MIN_TOWN_KINDS} distinct buildings, two squares and an aspect of at least
 *     {@link #MIN_ASPECT}; a site under {@code town_min_score} and {@code towns} off give a village.
 *     {@code townPlaced<n>}: three towns placed on a 224 by 224 beach as the villages are, every resident of every
 *     building at its station, written as {@code seafarer_town_<seed>.schem}.</li>
 * </ul>
 * The files go to {@value StructureLayoutGameTests#DIR_PROPERTY} (default {@code structure-layouts} in the run
 * directory).
 */
public final class VillageLayoutGameTests {

    /**
     * The village's layout seeds; {@link #RENDER_SEEDS} of them are placed and dumped. They lie far apart: the layout
     * random comes from the first of {@code seed}, {@code seed + 1}, ... that gives the shore's rotation.
     */
    public static final long[] VILLAGE_SEEDS = {7L, 1234L, 5150L, 27182L, 77777L, 314159L};
    public static final long[] RENDER_SEEDS = {7L, 1234L, 5150L};
    public static final int MIN_PIECES = 10;
    public static final double MIN_ASPECT = 0.5;
    public static final int MIN_VARIANTS = 4;
    /**
     * The most beard allowed over the pier's seaward half: a hundredth of density lifts the noise's ground by a fraction
     * of a block, and the seabed there lies four or more blocks under the sea surface.
     */
    static final double MAX_BEARD_AT_THE_BERTHS = 0.01;
    /** The pier's width and its berth row counted from the far end (art/README.md, "Structures (ST1)": berths at z 9). */
    static final int PIER_WIDTH = 7;
    static final int BERTH_ROW = 9;
    /** The beach the placed tests build: sea surface row, first land row (canonical z), the dock head's site. */
    static final int SEA_Y = 10;
    static final int SHORE_Z = 46;
    static final int SITE_X = 80;
    static final int SITE_Z = SHORE_Z + 9;
    static final int SIZE = 160;
    static final int HEIGHT = 40;
    static final int MARGIN = 8;
    /** Where every village is planned (x, first land row z), so a seed's layout is the same wherever the arena lies. */
    static final int PLAN_X = 8200;
    static final int PLAN_SHORE_Z = 8256;

    /** STR11: the town seeds (planned with a site score of 1), all placed and dumped. */
    /**
     * Chosen from a scan of 40 seeds (art/README.md "A town tier (STR11)"): 202 starts with the crossroads, 3737 and 4040
     * with a dock fork and its customs house. STR10b: 3434 (STR11's dock fork seed) is a village under the keep rule
     * (its town kept fewer pieces than its village) and gave way to 3737. STR12a: the dock head's shore connector takes
     * draws of the jigsaw's random, so every layout changed; a scan of 101 to 6060 by 101 (art/README.md "One lighthouse
     * by the quay (STR12a)") left 3737 and 4040 with one square or no town hall, so the seeds are 202 and 808 (dock forks
     * with the customs house; 808 with a town hall) and 3333 (the crossroads, a town hall).
     */
    public static final long[] TOWN_SEEDS = {202L, 3333L, 808L};
    public static final int MIN_TOWN_PIECES = 40;
    public static final int MIN_TOWN_KINDS = 8;
    /** STR11: the town arena (EMPTY_224_DEEP) and the dock head's site in it. */
    static final int TOWN_ARENA = 224;

    private VillageLayoutGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(VillageLayoutGameTests.class);
    }

    @ModGameTest(timeoutTicks = 200)
    public static void villageLayoutsAreNatural(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int seaY = helper.absolutePos(BlockPos.ZERO).getY() + SEA_Y;
        Set<String> buildings = VillageData.BUILDINGS.keySet();
        Map<String, Long> sequences = new HashMap<>();
        clearDumps("village-layout-");
        for (long seed : VILLAGE_SEEDS) {
            // STR7: the pier's extension sections follow the water, not the layout on land
            StructureLayout layout = StructureLayout.of(PierExtensions.landward(planVillage(helper, level, seaY, seed)));
            BoundingBox pier = dockPier(helper, layout, seed);
            boolean waterEnd = pier.minZ() < PLAN_SHORE_Z;
            write(layout.lines(VillageKeys.SEAFARER_VILLAGE.location().toString(), seed, buildings, waterEnd),
                    "village-layout-" + seed + ".txt");
            Constants.LOG.info("STR3 layout seed {}: {} pieces, {} by {}, aspect {}, variants {}", seed, layout.pieces().size(),
                    layout.bounds().getXSpan(), layout.bounds().getZSpan(), String.format(Locale.ROOT, "%.2f", layout.aspect()),
                    layout.variants(buildings));
            helper.assertTrue(layout.pieces().size() >= MIN_PIECES,
                    "seed " + seed + ": " + layout.pieces().size() + " pieces, at least " + MIN_PIECES);
            helper.assertTrue(layout.aspect() >= MIN_ASPECT, String.format(Locale.ROOT,
                    "seed %d: aspect %.2f (%d by %d), at least %.2f", seed, layout.aspect(), layout.bounds().getXSpan(),
                    layout.bounds().getZSpan(), MIN_ASPECT));
            helper.assertTrue(layout.variants(buildings).size() >= MIN_VARIANTS,
                    "seed " + seed + ": buildings " + layout.variants(buildings) + ", at least " + MIN_VARIANTS + " distinct");
            helper.assertTrue(waterEnd, "seed " + seed + ": the pier's far end (z " + pier.minZ() + ") is over the water (z < "
                    + PLAN_SHORE_Z + ")");
            helper.assertValueEqual(layout.named("dock_head").size(), 1, "seed " + seed + ": one dock head");
            helper.assertTrue(layout.pieces().get(0).name().equals("dock_head"), "seed " + seed + ": the dock head is the start");
            assertOneLighthouse(helper, layout, seed, true, seaY);
            Long same = sequences.put(layout.sequence(), seed);
            helper.assertTrue(same == null, "seeds " + same + " and " + seed + " give the same piece sequence");
        }
        helper.succeed();
    }

    /**
     * The beard ({@code beard_thin}) levels the ground round the buildings but leaves the berths' water alone: vanilla's
     * beardifier, fed the village's pieces the way {@code Beardifier.forStructuresInChunk} feeds them (every rigid pool
     * piece with its ground level, every junction), adds less than {@link #MAX_BEARD_AT_THE_BERTHS} anywhere over the
     * pier's seaward half (its far end and the berth row, from four below the sea surface up to it), because the dock
     * head and the pier are unbearded and keep no rigid junctions; and it fills under the ground row beside a building.
     * Nearer the quay a building on the beach beside the dock head may still reach the pier's landward end (up to about
     * 0.15 one below the sea surface in a scan of 100 seeds, art/README.md "Natural layout of the village (STR3)"), so
     * that part is only logged.
     */
    @ModGameTest(timeoutTicks = 100)
    public static void villageBeardSparesTheBerths(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int seaY = helper.absolutePos(BlockPos.ZERO).getY() + SEA_Y;
        PortStructure village = village(level);
        helper.assertValueEqual(village.terrainAdaptation(), TerrainAdjustment.BEARD_THIN, "terrain adaptation");
        helper.assertTrue(village.unbeardedStart(), "the dock head is unbearded");
        helper.assertTrue(village.landPiecesOnLand(), "land pieces stay on land");
        for (long seed : VILLAGE_SEEDS) {
            List<StructurePiece> pieces = planVillage(helper, level, seaY, seed);
            Beardifier beard = beardOf(pieces, village.terrainAdaptation());
            StructureLayout layout = StructureLayout.of(pieces);
            BoundingBox pier = dockPier(helper, layout, seed);
            // planned with the sea to the north: the pier runs north from the quay, its far end is its minZ row
            helper.assertValueEqual(pier.getXSpan(), PIER_WIDTH, "seed " + seed + ": the pier runs north");
            double seaward = 0;
            double landward = 0;
            for (int x = pier.minX(); x <= pier.maxX(); x++) {
                for (int z = pier.minZ(); z <= pier.maxZ() && z < PLAN_SHORE_Z; z++) {
                    for (int y = seaY - 4; y <= seaY; y++) {
                        double d = beard.compute(new DensityFunction.SinglePointContext(x, y, z));
                        if (z <= pier.minZ() + BERTH_ROW) seaward = Math.max(seaward, d);
                        else landward = Math.max(landward, d);
                    }
                }
            }
            Constants.LOG.info("STR3 beard seed {}: seaward half {}, landward half {}", seed,
                    String.format(Locale.ROOT, "%.5f", seaward), String.format(Locale.ROOT, "%.5f", landward));
            helper.assertTrue(seaward < MAX_BEARD_AT_THE_BERTHS, "seed " + seed + ": no beard at the berths: " + seaward);
            StructureLayout.Piece house = layout.pieces().stream().filter(p -> VillageData.BUILDINGS.containsKey(p.name()))
                    .findFirst().orElse(null);
            helper.assertTrue(house != null, "seed " + seed + ": a building in the village");
            double under = beard.compute(new DensityFunction.SinglePointContext(house.box().minX() - 1, house.box().minY() - 1,
                    house.box().minZ() + 1));
            helper.assertTrue(under > 0.05, "seed " + seed + ": the beard fills the ground beside " + house.name() + ": " + under);
        }
        helper.succeed();
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 400, batch = "pirates_n_ships_village_layout")
    public static void villagePlaced1(GameTestHelper helper) {
        placeVillage(helper, RENDER_SEEDS[0]);
    }

    // ------------------------------------------------------------------ STR11: towns

    /**
     * STR11: on a site scoring 1 every town seed plans a town ({@link PlanReport#town}): at least {@link #MIN_TOWN_PIECES}
     * pieces, {@link #MIN_TOWN_KINDS} distinct buildings of the town's pools, two squares or more, an aspect of at least
     * {@link #MIN_ASPECT}, the pier's far end over the water, a town hall in two of three; and (STR10b, {@code town_must_outgrow}) it
     * keeps at least the pieces of the village of the same seed, or the seed is planned as that village. Each goes to
     * {@code town-layout-<seed>.txt}.
     */
    @ModGameTest(timeoutTicks = 400)
    public static void townLayoutsAreTowns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int seaY = helper.absolutePos(BlockPos.ZERO).getY() + SEA_Y;
        Set<String> buildings = new java.util.HashSet<>(VillageData.TOWN_BUILDINGS.keySet());
        buildings.addAll(VillageData.DOCK_BUILDINGS.keySet());
        clearDumps("town-layout-");
        int townHalls = 0;
        int twoSquares = 0;
        for (long seed : TOWN_SEEDS) {
            int village = PierExtensions.landward(planVillage(helper, level, seaY, seed)).size();
            StructureLayout layout = StructureLayout.of(PierExtensions.landward(planVillage(helper, level, seaY, seed, 1.0)));
            PlanReport report = PlanReport.latest(PortKind.SEAFARER_VILLAGE).orElseThrow();
            // STR10b, the keep rule: a town no smaller than the village of its site, else the village
            if (!report.town) {
                helper.assertValueEqual(layout.pieces().size(), village, "seed " + seed + ": a town smaller than its village gives the village");
                Constants.LOG.info("STR10b town seed {}: planned as the village ({} pieces)", seed, village);
                continue;
            }
            helper.assertTrue(layout.pieces().size() >= village, "seed " + seed + ": the town (" + layout.pieces().size()
                    + ") keeps at least the village's pieces (" + village + ")");
            BoundingBox pier = dockPier(helper, layout, seed);
            boolean waterEnd = pier.minZ() < PLAN_SHORE_Z;
            write(layout.lines(VillageKeys.SEAFARER_VILLAGE.location().toString() + " (town)", seed, buildings, waterEnd),
                    "town-layout-" + seed + ".txt");
            long squares = layout.pieces().stream().filter(p -> p.name().startsWith("street_square")).count();
            boolean hall = !layout.named("town_hall").isEmpty();
            if (hall) townHalls++;
            if (squares >= 2) twoSquares++;
            Constants.LOG.info("STR11 town seed {}: {} pieces (village {}), {} by {}, aspect {}, kinds {}, squares {}, town hall {}", seed,
                    layout.pieces().size(), village, layout.bounds().getXSpan(), layout.bounds().getZSpan(),
                    String.format(Locale.ROOT, "%.2f", layout.aspect()), layout.variants(buildings), squares, hall);
            helper.assertTrue(layout.pieces().size() >= MIN_TOWN_PIECES,
                    "seed " + seed + ": " + layout.pieces().size() + " pieces, at least " + MIN_TOWN_PIECES);
            helper.assertTrue(layout.variants(buildings).size() >= MIN_TOWN_KINDS,
                    "seed " + seed + ": buildings " + layout.variants(buildings) + ", at least " + MIN_TOWN_KINDS + " kinds");
            helper.assertTrue(layout.aspect() >= MIN_ASPECT, String.format(Locale.ROOT, "seed %d: aspect %.2f, at least %.2f", seed,
                    layout.aspect(), MIN_ASPECT));
            helper.assertTrue(waterEnd, "seed " + seed + ": the pier's far end is over the water");
            // a town that starts with a dock fork has its customs house beside it, near the quay
            boolean dockFork = layout.pieces().stream().anyMatch(p -> p.name().startsWith("street_fork_dock"));
            // STR15: or on the harbour front's quay, which takes its place; one customs house either way
            if (dockFork) helper.assertValueEqual(layout.named("customs_house").size(), 1, "seed " + seed + ": the customs house at the dock fork");
            helper.assertTrue(layout.named("customs_house").size() <= 1, "seed " + seed + ": one customs house at most");
            assertOneLighthouse(helper, layout, seed, true, seaY);
        }
        // STR10b: the town hall at weight 2 (it is large and fits in about a quarter of the scanned towns: at least two of
        // the three test towns) and the fountain square at 4 (every test town has two squares)
        helper.assertTrue(townHalls >= TOWN_SEEDS.length - 1, townHalls + " of " + TOWN_SEEDS.length + " towns have a town hall");
        helper.assertTrue(twoSquares >= TOWN_SEEDS.length, twoSquares + " of " + TOWN_SEEDS.length + " towns have two squares");
        helper.succeed();
    }

    // ------------------------------------------------------------------ STR12a: one lighthouse, by the water

    /**
     * STR12a, STR12c: at most one lighthouse (either design), and the one there stands where one of the four placements
     * puts it ({@link LighthouseGameTests#placementOf}): beside the dock head level with the quay, at the end of a shore
     * path on its bed row, on a mole's tip level with the quay, or alone on a headland at least {@code headland_min_rise}
     * above the sea surface {@code seaY}; {@code required}: on the flat test beach a tower always fits.
     */
    static com.richardsenger.piratesnships.world.structure.LighthouseSites.Placement assertOneLighthouse(GameTestHelper helper,
            StructureLayout layout, long seed, boolean required, int seaY) {
        List<StructureLayout.Piece> towers = LighthouseGameTests.towers(layout);
        helper.assertTrue(towers.size() <= 1, "seed " + seed + ": " + towers.size() + " lighthouses, at most one");
        if (required) helper.assertValueEqual(towers.size(), 1, "seed " + seed + ": the village's lighthouse");
        if (towers.isEmpty()) return null;
        com.richardsenger.piratesnships.world.structure.LighthouseSites.Placement placement =
                LighthouseGameTests.placementOf(layout, towers.get(0), seaY);
        helper.assertTrue(placement != null, "seed " + seed + ": the lighthouse " + towers.get(0).box()
                + " stands by the quay, at a shore path's end, on a mole's tip or on a headland");
        return placement;
    }

    /**
     * STR12a, the plan rule ({@code PlanRepair.oneLighthouse}): a village planned with a second lighthouse farther from
     * the shore anchor keeps the one at the quay and drops the other ({@link PlanReport.Reason#LIGHTHOUSE}); a plan whose
     * only lighthouse is the far one keeps it (the rule never puts one back, and never drops the last).
     */
    @ModGameTest(timeoutTicks = 100)
    public static void oneLighthouseNearestTheSea(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int seaY = helper.absolutePos(BlockPos.ZERO).getY() + SEA_Y;
        PortStructure village = village(level);
        long seed = VILLAGE_SEEDS[0];
        List<StructurePiece> pieces = planVillage(helper, level, seaY, seed);
        int at = -1;
        for (int i = 0; i < pieces.size(); i++) {
            if (com.richardsenger.piratesnships.world.structure.ShoreBuildings.isLighthouse(
                    com.richardsenger.piratesnships.world.structure.ShoreBuildings.name(pieces.get(i)))) at = i;
        }
        helper.assertTrue(at > 0, "seed " + seed + ": a lighthouse to copy");
        PoolElementStructurePiece quay = (PoolElementStructurePiece) pieces.get(at);
        PoolElementStructurePiece inland = new PoolElementStructurePiece(level.getStructureManager(), quay.getElement(),
                quay.getPosition().offset(0, 0, 40), quay.getGroundLevelDelta(), quay.getRotation(), quay.getBoundingBox().moved(0, 0, 40),
                net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings.APPLY_WATERLOGGING);
        BlockPos anchor = village.anchorOf(pieces.get(0));
        helper.assertTrue(anchor != null, "the dock head's shore anchor");

        // the copy first (an earlier piece does not win by its place in the plan)
        List<StructurePiece> plan = new ArrayList<>(List.of(pieces.get(0), inland, quay));
        List<com.richardsenger.piratesnships.world.structure.LandFilter.Node> nodes = new ArrayList<>();
        for (int i = 0; i < plan.size(); i++) {
            nodes.add(new com.richardsenger.piratesnships.world.structure.LandFilter.Node(plan.get(i).getBoundingBox(), i == 0 ? -1 : 0,
                    i > 0, i > 0));
        }
        boolean[] keep = {true, true, true};
        PlanReport.Reason[] why = new PlanReport.Reason[3];
        int dropped = com.richardsenger.piratesnships.world.structure.PlanRepair.oneLighthouse(plan, nodes, keep, why, anchor.getX(),
                anchor.getZ());
        helper.assertValueEqual(dropped, 1, "one lighthouse dropped");
        helper.assertTrue(keep[2] && !keep[1], "the lighthouse at the quay stays, the inland one goes");
        helper.assertValueEqual(why[1], PlanReport.Reason.LIGHTHOUSE, "the reason");

        // only the inland one: kept (the rule keeps one, it never moves or adds one)
        List<StructurePiece> alone = new ArrayList<>(List.of(pieces.get(0), inland));
        boolean[] keepAlone = {true, true};
        int none = com.richardsenger.piratesnships.world.structure.PlanRepair.oneLighthouse(alone, nodes.subList(0, 2), keepAlone,
                new PlanReport.Reason[2], anchor.getX(), anchor.getZ());
        helper.assertValueEqual(none, 0, "a single lighthouse is never dropped");
        helper.assertTrue(keepAlone[1], "the single lighthouse stays");

        // and the report line names the rule
        PlanReport report = new PlanReport(PortKind.SEAFARER_VILLAGE, 0, 0);
        report.drop(PlanReport.Reason.LIGHTHOUSE);
        helper.assertTrue(report.dropped() == 1 && report.line().contains("lighthouse 1"), "the report counts it: " + report.line());
        helper.succeed();
    }

    /** STR11: a site under {@code town_min_score} plans the village (the village's own checks hold). */
    @ModGameTest(timeoutTicks = 200)
    public static void aPoorSiteStaysAVillage(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int seaY = helper.absolutePos(BlockPos.ZERO).getY() + SEA_Y;
        double score = WorldConfig.SEAFARER_VILLAGE_TOWN_MIN_SCORE.get() - 0.05;
        for (long seed : TOWN_SEEDS) {
            List<StructurePiece> pieces = planVillage(helper, level, seaY, seed, score);
            helper.assertFalse(PlanReport.latest(PortKind.SEAFARER_VILLAGE).orElseThrow().town, "seed " + seed + ": a village");
            StructureLayout layout = StructureLayout.of(PierExtensions.landward(pieces));
            helper.assertTrue(layout.pieces().size() >= MIN_PIECES, "seed " + seed + ": the village's own size");
            helper.assertTrue(layout.named("street_square_fountain").isEmpty(), "seed " + seed + ": no fountain square in a village");
            for (String townOnly : VillageData.TOWN_ONLY.keySet()) {
                helper.assertTrue(layout.named(townOnly).isEmpty(), "seed " + seed + ": no " + townOnly + " in a village");
            }
        }
        helper.succeed();
    }

    /** STR11: {@code world.structures.seafarer_village.towns} off, a site scoring 1 plans a village (own batch: config). */
    @ModGameTest(timeoutTicks = 200, batch = "pirates_n_ships_config_village_towns")
    public static void townsOffPlansAVillage(GameTestHelper helper) {
        ConfigOverrides.during(helper, WorldConfig.SEAFARER_VILLAGE_TOWNS, false);
        ServerLevel level = helper.getLevel();
        int seaY = helper.absolutePos(BlockPos.ZERO).getY() + SEA_Y;
        List<StructurePiece> pieces = planVillage(helper, level, seaY, TOWN_SEEDS[0], 1.0);
        helper.assertFalse(PlanReport.latest(PortKind.SEAFARER_VILLAGE).orElseThrow().town, "towns off: no town");
        StructureLayout layout = StructureLayout.of(PierExtensions.landward(pieces));
        helper.assertTrue(layout.named("street_square_fountain").isEmpty() && layout.named("town_hall").isEmpty(), "a village's pieces");
        helper.succeed();
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_224_DEEP, timeoutTicks = 600, batch = "pirates_n_ships_town_layout")
    public static void townPlaced1(GameTestHelper helper) {
        placeTown(helper, TOWN_SEEDS[0]);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_224_DEEP, timeoutTicks = 600, batch = "pirates_n_ships_town_layout")
    public static void townPlaced2(GameTestHelper helper) {
        placeTown(helper, TOWN_SEEDS[1]);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_224_DEEP, timeoutTicks = 600, batch = "pirates_n_ships_town_layout")
    public static void townPlaced3(GameTestHelper helper) {
        placeTown(helper, TOWN_SEEDS[2]);
    }

    /**
     * STR11: the town of {@code seed} placed as {@link #placeVillage} places a village (in the 224 arena), and then every
     * resident its buildings list ({@code ResidentPosts}) lives at its station.
     */
    private static void placeTown(GameTestHelper helper, long seed) {
        StructureStart start = place(helper, seed, 1.0, TOWN_ARENA, "seafarer_town_");
        ServerLevel level = helper.getLevel();
        if (VillagerConfig.enabled()) {
            List<ResidentPlan> plans = VillagePlan.plan(HarborMasters.placedPieces(new PiecesContainer(start.getPieces())),
                    VillagerConfig.planOptions());
            Port port = PortRegistry.get(level.getServer()).index()
                    .byId(PortService.portId(PortKind.SEAFARER_VILLAGE, PortService.centreOf(new PiecesContainer(start.getPieces()))))
                    .orElseThrow();
            List<String> missing = new ArrayList<>();
            for (ResidentPlan plan : plans) {
                // the children stand outside at a doorstep, where a neighbour's prop may stand (LIFE4's rule, not the buildings')
                if (plan.role().isChild()) continue;
                boolean alive = ResidentRegistry.get(level.getServer()).get(port.id(), plan.slot()).map(ResidentRegistry.Entry::alive)
                        .orElse(false);
                if (!alive) missing.add(plan.slot() + " (" + plan.role().id() + " at " + plan.home().pos().toShortString() + ")");
            }
            helper.assertTrue(missing.isEmpty(), "seed " + seed + ": " + missing.size() + " of " + plans.size()
                    + " residents not placed: " + missing);
            level.getEntitiesOfClass(VillageResident.class, new net.minecraft.world.phys.AABB(start.getBoundingBox().getCenter()).inflate(160))
                    .forEach(VillageResident::discard);
            ResidentRegistry.get(level.getServer()).remove(port.id());
        }
        helper.succeed();
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 400, batch = "pirates_n_ships_village_layout")
    public static void villagePlaced2(GameTestHelper helper) {
        placeVillage(helper, RENDER_SEEDS[1]);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_160_DEEP, timeoutTicks = 400, batch = "pirates_n_ships_village_layout")
    public static void villagePlaced3(GameTestHelper helper) {
        placeVillage(helper, RENDER_SEEDS[2]);
    }

    /** Builds the beach, places the village of {@code seed} on it, checks the pier, streets, port and harbor master. */
    private static void placeVillage(GameTestHelper helper, long seed) {
        place(helper, seed, null, SIZE, "seafarer_village_");
        helper.succeed();
    }

    /**
     * Builds a beach of {@code size} by {@code size}, places the port of {@code seed} (on a site of {@code score}, null:
     * none) with its dock head in the middle of the shore, checks the pier, streets, port and harbor master and writes
     * the region as {@code <prefix><seed>.schem}; returns the start.
     */
    static StructureStart place(GameTestHelper helper, long seed, Double score, int size, String prefix) {
        long t0 = System.nanoTime();
        ServerLevel level = helper.getLevel();
        PortStructure village = village(level);
        buildBeach(helper, size);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        int seaY = origin.getY() + SEA_Y;
        BlockPos site = new BlockPos(origin.getX() + size / 2, seaY, origin.getZ() + SITE_Z);
        List<StructurePiece> pieces = planVillage(helper, level, seaY, seed, score);
        if (score != null) helper.assertTrue(PlanReport.latest(PortKind.SEAFARER_VILLAGE).orElseThrow().town, "seed " + seed + ": a town");
        int dx = site.getX() - PLAN_X;
        int dz = site.getZ() - (PLAN_SHORE_Z + SITE_Z - SHORE_Z);
        pieces.forEach(piece -> piece.move(dx, 0, dz));
        BoundingBox arena = new BoundingBox(origin.getX(), origin.getY(), origin.getZ(), origin.getX() + size - 1,
                origin.getY() + HEIGHT - 1, origin.getZ() + size - 1);
        for (StructurePiece piece : pieces) {
            BoundingBox b = piece.getBoundingBox();
            helper.assertTrue(b.minX() >= arena.minX() && b.maxX() <= arena.maxX() && b.minZ() >= arena.minZ()
                    && b.maxZ() <= arena.maxZ(), "seed " + seed + ": " + piece + " stays in the arena");
        }
        StructureStart start = new StructureStart(village, new ChunkPos(site), 0, new PiecesContainer(pieces));
        StructureLayout layout = StructureLayout.of(pieces);
        assertOneLighthouse(helper, layout, seed, true, seaY);
        clearCeiling(helper, size);
        place(level, start);
        long placed = System.nanoTime();

        // the pier's far end stands in water
        BoundingBox pier = dockPier(helper, layout, seed);
        int water = 0;
        for (int x = pier.minX(); x <= pier.maxX(); x++) {
            if (level.getBlockState(new BlockPos(x, seaY, pier.minZ())).getFluidState().isSource()) water++;
        }
        helper.assertTrue(water >= 2, "seed " + seed + ": the pier's far end stands in water (" + water + " water columns)");
        helper.assertTrue(level.getBlockState(new BlockPos(pier.minX(), seaY - 2, pier.minZ())).is(Blocks.WATER),
                "seed " + seed + ": water under the pier's far end");

        // the streets lie on the beach: their crown, kerbs and verges replace the sand row
        for (StructureLayout.Piece street : layout.pieces()) {
            if (!street.name().startsWith("street")) continue;
            int bed = 0;
            for (int x = street.box().minX(); x <= street.box().maxX(); x++) {
                for (int z = street.box().minZ(); z <= street.box().maxZ(); z++) {
                    BlockState s = level.getBlockState(new BlockPos(x, seaY + 1, z));
                    if (s.is(Blocks.COBBLESTONE) || s.is(Blocks.STONE_BRICKS) || s.is(Blocks.DIRT_PATH) || s.is(Blocks.ANDESITE)
                            || s.is(Blocks.MOSSY_COBBLESTONE)) bed++;
                }
            }
            helper.assertTrue(bed >= 6, "seed " + seed + ": " + street.name() + " at " + street.box() + " lies on the beach ("
                    + bed + " street blocks)");
        }

        // the port with its two berths, water and open above
        Port port = PortRegistry.get(level.getServer()).index()
                .byId(PortService.portId(PortKind.SEAFARER_VILLAGE, PortService.centreOf(new PiecesContainer(pieces)))).orElse(null);
        helper.assertTrue(port != null, "seed " + seed + ": the port is registered");
        // STR7: the plan's terrain puts the pier's end in four blocks of water (shallower than the depth rule), so the
        // pier runs on by two extension sections with two berths each
        int sections = sectionsOf(layout, pier).size();
        helper.assertValueEqual(sections, PierExtensions.MAX_SECTIONS, "seed " + seed + ": pier extension sections");
        // STR15: two on the dock head's pier and each section, two on every harbour front pier and its sections
        helper.assertValueEqual(port.berths().size(), berthsOf(layout), "seed " + seed + ": berths");
        for (Berth berth : port.berths()) {
            helper.assertTrue(level.getBlockState(berth.pos()).is(Blocks.WATER), "seed " + seed + ": berth " + berth.pos().toShortString()
                    + " is water");
            helper.assertTrue(level.getBlockState(berth.pos().above()).isAir(), "seed " + seed + ": berth " + berth.pos().toShortString()
                    + " is open above");
        }
        // the harbor master at the dock head's desk
        BoundingBox dock = single(helper, layout, "dock_head", seed);
        BlockPos desk = BlockPos.betweenClosedStream(dock).filter(p -> level.getBlockState(p).is(HarborDesks.HARBOR_DESK.get()))
                .map(BlockPos::immutable).findFirst().orElse(null);
        helper.assertTrue(desk != null, "seed " + seed + ": the dock head has a harbor desk");
        HarborMasterGameTests.assertPlacedAtDesk(helper, level, start.getBoundingBox(), desk, port.id());

        BoundingBox b = layout.bounds();
        BoundingBox region = new BoundingBox(b.minX() - MARGIN, Math.max(level.getMinBuildHeight(), b.minY() - MARGIN),
                b.minZ() - MARGIN, b.maxX() + MARGIN, Math.min(level.getMaxBuildHeight() - 1, b.maxY() + MARGIN), b.maxZ() + MARGIN);
        try {
            RegionSchematic.write(level, region, helper.absolutePos(BlockPos.ZERO), dir().resolve(prefix + seed + ".schem"));
        } catch (IOException e) {
            throw new IllegalStateException("could not write the region of seed " + seed, e);
        }
        // STR6: every door can be walked through from both sides (after the dump, so a failure leaves the region to look at)
        List<String> blockedDoors = DoorAccess.blockedDoors(level, start.getBoundingBox());
        helper.assertTrue(blockedDoors.isEmpty(), "seed " + seed + ": " + blockedDoors.size() + " blocked doors: " + blockedDoors);
        Constants.LOG.info("TST3 {}{}: built and placed in {} ms, checked in {} ms", prefix, seed, (placed - t0) / 1_000_000,
                (System.nanoTime() - placed) / 1_000_000);
        return start;
    }

    // --- helpers ----------------------------------------------------------------------------------------------

    /**
     * The village of {@code seed} planned through the real jigsaw assembler at the fixed site ({@link #PLAN_X}, the
     * shore at {@link #PLAN_SHORE_Z}, the sea to the north, the sea surface at {@code seaY}, sand one above it), with
     * the streets' (and the buildings') height from a flat generator at the sand's surface, as on a real beach.
     */
    static List<StructurePiece> planVillage(GameTestHelper helper, ServerLevel level, int seaY, long seed) {
        return planVillage(helper, level, seaY, seed, null);
    }

    /**
     * As {@link #planVillage(GameTestHelper, ServerLevel, int, long)} on a searched site of {@code score} (STR11: the
     * town tier reads it; null plans without a site, a village).
     */
    static List<StructurePiece> planVillage(GameTestHelper helper, ServerLevel level, int seaY, long seed, Double score) {
        return planVillage(helper, level, seaY, seed, score, (x, z) -> z < PLAN_SHORE_Z ? seaY - 4 : seaY + 2);
    }

    /**
     * STR12c: as {@link #planVillage(GameTestHelper, ServerLevel, int, long, Double)} on the plan's {@code terrain} (its
     * columns' first free rows at the plan's site, {@link #PLAN_X} and the shore at {@link #PLAN_SHORE_Z}); the streets'
     * ground stays the flat beach's.
     */
    static List<StructurePiece> planVillage(GameTestHelper helper, ServerLevel level, int seaY, long seed, Double score,
                                            PortStructure.Terrain terrain) {
        return planVillage(helper, level, seaY, seed, score, terrain, null);
    }

    /**
     * STR20: as {@link #planVillage(GameTestHelper, ServerLevel, int, long, Double, PortStructure.Terrain)} with the plan's
     * water map ({@code water}; null: the beach generator's, the sea only).
     */
    static List<StructurePiece> planVillage(GameTestHelper helper, ServerLevel level, int seaY, long seed, Double score,
                                            PortStructure.Terrain terrain,
                                            com.richardsenger.piratesnships.world.structure.PondRule.@org.jetbrains.annotations.Nullable Water water) {
        PortStructure village = village(level);
        BlockPos site = new BlockPos(PLAN_X, seaY, PLAN_SHORE_Z + SITE_Z - SHORE_Z);
        ChunkGenerator beach = StructureLayoutGameTests.beachGenerator(helper, level, seaY + 2);
        Structure.GenerationContext context = new Structure.GenerationContext(level.registryAccess(), beach, beach.getBiomeSource(),
                level.getChunkSource().randomState(), level.getStructureManager(), seed, new ChunkPos(site), level, b -> true);
        SiteCandidate candidate = score == null ? null
                : new SiteCandidate(site.getX(), site.getZ(), 0, 0, score, net.minecraft.core.Direction.NORTH, 1.0, 1.0, 1.0, 1.0);
        Optional<Structure.GenerationStub> stub = village.plan(context, site, seaY, terrain, village.maxDepth(), candidate, water);
        helper.assertTrue(stub.isPresent(), "seed " + seed + ": the shore gives a generation point");
        return new ArrayList<>(stub.get().getPiecesBuilder().build().pieces());
    }

    static PortStructure village(ServerLevel level) {
        Structure s = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(VillageKeys.SEAFARER_VILLAGE);
        if (!(s instanceof PortStructure village)) throw new IllegalStateException("seafarer_village is not loaded: " + s);
        return village;
    }

    /** Vanilla's beardifier over {@code pieces}, as {@code Beardifier.forStructuresInChunk} builds it. */
    static Beardifier beardOf(List<StructurePiece> pieces, TerrainAdjustment adaptation) {
        ObjectArrayList<Beardifier.Rigid> rigids = new ObjectArrayList<>();
        ObjectArrayList<JigsawJunction> junctions = new ObjectArrayList<>();
        for (StructurePiece piece : pieces) {
            if (!(piece instanceof PoolElementStructurePiece p)) continue;
            if (p.getElement().getProjection() == StructureTemplatePool.Projection.RIGID) {
                rigids.add(new Beardifier.Rigid(p.getBoundingBox(), adaptation, p.getGroundLevelDelta()));
            }
            junctions.addAll(p.getJunctions());
        }
        return new Beardifier(rigids.iterator(), junctions.iterator());
    }

    /** STR15: the pieces that carry two berths each (every pier, jetty and extension section of the village set). */
    static final Set<String> BERTHED = Set.of("pier", "pier_extension", "pier_stone", "jetty_small");

    /** STR15: the berths the layout's pieces carry. */
    static int berthsOf(StructureLayout layout) {
        return 2 * (int) layout.pieces().stream().filter(p -> BERTHED.contains(p.name())).count();
    }

    /**
     * STR15: the dock head's pier (the harbour front may add more): the pier whose landward end touches the dock head's
     * box, the one hung from its {@code pier_out}.
     */
    static BoundingBox dockPier(GameTestHelper helper, StructureLayout layout, long seed) {
        BoundingBox dock = single(helper, layout, "dock_head", seed);
        List<StructureLayout.Piece> found = layout.named("pier").stream().filter(p -> p.box().inflatedBy(1).intersects(dock)).toList();
        helper.assertValueEqual(found.size(), 1, "seed " + seed + ": the dock head's pier");
        return found.get(0).box();
    }

    /** STR15: the extension sections in line with {@code pier} along its run (a harbour front pier may carry its own). */
    static List<StructureLayout.Piece> sectionsOf(StructureLayout layout, BoundingBox pier) {
        boolean alongZ = pier.getZSpan() > pier.getXSpan();
        return layout.named("pier_extension").stream().filter(p -> alongZ
                ? p.box().minX() == pier.minX() && p.box().maxX() == pier.maxX()
                : p.box().minZ() == pier.minZ() && p.box().maxZ() == pier.maxZ()).toList();
    }

    private static BoundingBox single(GameTestHelper helper, StructureLayout layout, String name, long seed) {
        List<StructureLayout.Piece> found = layout.named(name);
        helper.assertValueEqual(found.size(), 1, "seed " + seed + ": " + name + " pieces");
        return found.get(0).box();
    }

    /**
     * The test's beach: stone under the sea (rows 1..4), water up to the sea surface, sand up to one above it on the
     * land side of {@link #SHORE_Z}, a stone rim round the sea keeps the water in.
     */
    static void buildBeach(GameTestHelper helper, int size) {
        // TST3: written per chunk section, without a block update each (CoastBuilder)
        long t0 = System.nanoTime();
        int blocks = CoastBuilder.straightBeach(helper, size, SHORE_Z, SEA_Y);
        Constants.LOG.info("TST3 village beach: {} blocks in {} ms", blocks, (System.nanoTime() - t0) / 1_000_000);
    }

    /** Takes away the GameTest's barrier ceiling (vanilla's gravity processor would lay the streets on it). */
    static void clearCeiling(GameTestHelper helper, int size) {
        ServerLevel level = helper.getLevel();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = -1; x <= size; x++) {
            for (int z = -1; z <= size; z++) {
                for (int y = HEIGHT - 1; y <= HEIGHT + 2; y++) {
                    BlockPos pos = helper.absolutePos(new BlockPos(x, y, z));
                    if (level.getBlockState(pos).is(Blocks.BARRIER)) level.setBlock(pos, air, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** Places every chunk of {@code start}, as {@code /place structure} does. */
    static void place(ServerLevel level, StructureStart start) {
        BoundingBox box = start.getBoundingBox();
        ChunkPos min = new ChunkPos(SectionPos.blockToSectionCoord(box.minX()), SectionPos.blockToSectionCoord(box.minZ()));
        ChunkPos max = new ChunkPos(SectionPos.blockToSectionCoord(box.maxX()), SectionPos.blockToSectionCoord(box.maxZ()));
        ChunkPos.rangeClosed(min, max).forEach(chunk -> start.placeInChunk(level, level.structureManager(),
                level.getChunkSource().getGenerator(), level.getRandom(),
                new BoundingBox(chunk.getMinBlockX(), level.getMinBuildHeight(), chunk.getMinBlockZ(),
                        chunk.getMaxBlockX(), level.getMaxBuildHeight(), chunk.getMaxBlockZ()), chunk));
    }

    static Path dir() {
        return Path.of(System.getProperty(StructureLayoutGameTests.DIR_PROPERTY, "structure-layouts"));
    }

    static void clearDumps(String prefix) {
        if (!Files.isDirectory(dir())) return;
        try (var files = Files.list(dir())) {
            for (Path f : files.filter(f -> f.getFileName().toString().startsWith(prefix)).toList()) Files.delete(f);
        } catch (IOException e) {
            throw new IllegalStateException("could not clear " + dir(), e);
        }
    }

    private static void write(List<String> lines, String name) {
        try {
            Files.createDirectories(dir());
            Files.write(dir().resolve(name), lines);
        } catch (IOException e) {
            throw new IllegalStateException("could not write " + name, e);
        }
    }
}
