package com.richardsenger.piratesnships.world.structure;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.gametest.ConfigOverrides;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.trade.market.PortKind;
import com.richardsenger.piratesnships.world.WorldConfig;
import com.richardsenger.piratesnships.world.island.IslandKeys;
import com.richardsenger.piratesnships.world.outpost.OutpostKeys;
import com.richardsenger.piratesnships.world.village.VillageKeys;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * STR9 on real coastlines (the human, 2026-10-13: "i regenerated the same seed ... they are A LOT smaller now"): the
 * port sites the dedicated-server smoke test's {@code /locate} planned on its seed (2718281828), planned again here
 * through {@link PortStructure#plan} on vanilla's overworld noise with that seed, exactly as
 * {@code findGenerationPoint} does (the chunk's middle, the ocean-floor heights; the frequency roll aside). Each plan's
 * {@link PlanReport} is logged; the test asserts that every kind keeps most of what its jigsaw planned (STR8 kept 33–51
 * percent of the pieces at these sites, the rules that prune most being the land samples of a trail near the start and
 * everything hanging from it).
 */
public final class RealCoastGameTests {

    /** The smoke test's seed ({@code tools/server_smoke.sh}, {@code SMOKE_SEED}). */
    static final long SEED = 2_718_281_828L;

    /** Sites (the chunk middles) per kind, from the smoke run's {@code STR9:} lines after STR8. */
    static final Map<PortKind, int[][]> SITES = new EnumMap<>(PortKind.class);

    static {
        SITES.put(PortKind.SEAFARER_VILLAGE, RealCoastSites.VILLAGES);
        SITES.put(PortKind.PIRATE_ISLAND, RealCoastSites.ISLANDS);
        SITES.put(PortKind.NAVY_OUTPOST, RealCoastSites.OUTPOSTS);
    }

    /**
     * The share of the planned pieces every kind keeps over the sites that get a port (STR8: 0.48 to 0.62 on these sites
     * in this test, 0.39 to 0.56 in the smoke run's log; STR9: 0.69 to 0.76).
     */
    static final double MIN_KEPT = 0.65;

    private RealCoastGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(RealCoastGameTests.class);
    }

    @ModGameTest(timeoutTicks = 6000, batch = "pirates_n_ships_config_world_resite")
    public static void smokeSeedPortsKeepTheirPieces(GameTestHelper helper) {
        // STR17: the chunk middles of the smoke run, planned as they are; the open-water rule would turn about half of them
        // down (the search moves those ports, smokeSeedSitesSearch), which is not what this test measures
        ConfigOverrides.during(helper, WorldConfig.PORTS_NATURAL_WATER_ONLY, false);
        // WG8: the same for the sea check: a third of these sites stand on closed waters, which is not what this test measures
        ConfigOverrides.during(helper, WorldConfig.PORTS_SEA_CONNECTED_ONLY, false);
        ServerLevel level = helper.getLevel();
        // STR8's rules alone (resite_pieces off), then STR9's: the same jigsaw on the same coasts. TST3: both are planned
        // site by site on one cached terrain, so each column's noise is sampled once for the two
        long t0 = System.nanoTime();
        SeedTerrain seed = SeedTerrain.of(level, SEED);
        Map<String, Map<PortKind, PlanReport>> reports = measure(level, seed, "STR8", "STR9");
        Map<PortKind, PlanReport> str8 = reports.get("STR8");
        Map<PortKind, PlanReport> str9 = reports.get("STR9");
        Constants.LOG.info("TST3 real coast: {} plans in {} ms, {}",
                2 * SITES.values().stream().mapToInt(s -> s.length).sum(), (System.nanoTime() - t0) / 1_000_000, seed.generator.stats());
        StringBuilder failures = new StringBuilder();
        for (PortKind kind : SITES.keySet()) {
            PlanReport before = str8.get(kind);
            PlanReport after = str9.get(kind);
            double share = after.planned == 0 ? 0 : (double) after.kept / after.planned;
            double was = before.planned == 0 ? 0 : (double) before.kept / before.planned;
            Constants.LOG.info("STR9 real coast {}: kept {} of {} ({}) after STR8, {} of {} ({}) after STR9", kind.getSerializedName(),
                    before.kept, before.planned, String.format("%.2f", was), after.kept, after.planned, String.format("%.2f", share));
            if (after.x < SITES.get(kind).length / 2) {
                failures.append(kind.getSerializedName()).append(": only ").append(after.x).append(" sites plan; ");
            }
            if (share < MIN_KEPT) failures.append(kind.getSerializedName()).append(" keeps ").append(String.format("%.2f", share)).append("; ");
            // per port: STR9 turns down the sites where most of a port would stand over water, so it has fewer, larger ports
            if (after.kept * before.x < before.kept * after.x) {
                failures.append(kind.getSerializedName()).append(" keeps fewer pieces per port than STR8; ");
            }
        }
        helper.assertTrue(failures.isEmpty(), failures.toString());
        helper.succeed();
    }

    /**
     * TST3: the cached seed terrain ({@link SeedTerrain}, a noise cell sampled at once) answers every column exactly as
     * the noise generator's own {@code getBaseHeight} does, for both heightmaps the planning reads: a 16 by 16 patch at
     * the first village site (a coast) and one at the second island site (negative x and z), cell edges inside both.
     */
    @ModGameTest(timeoutTicks = 600)
    public static void seedTerrainMatchesTheNoise(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SeedTerrain seed = SeedTerrain.of(level, SEED);
        StringBuilder failures = new StringBuilder();
        int checked = 0;
        for (int[] site : new int[][] {RealCoastSites.VILLAGES[0], RealCoastSites.ISLANDS[1]}) {
            for (int x = site[0] - 6; x < site[0] + 10; x++) {
                for (int z = site[1] - 6; z < site[1] + 10; z++) {
                    for (Heightmap.Types type : new Heightmap.Types[] {Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG}) {
                        int cached = seed.generator.getBaseHeight(x, z, type, level, seed.random);
                        int plain = seed.generator.uncachedBaseHeight(x, z, type, level, seed.random);
                        checked++;
                        if (cached != plain && failures.length() < 400) {
                            failures.append(type.getSerializedName()).append(" at ").append(x).append(' ').append(z).append(": ")
                                    .append(cached).append(" not ").append(plain).append("; ");
                        }
                    }
                }
            }
        }
        Constants.LOG.info("TST3 seed terrain: {} columns checked, {}", checked, seed.generator.stats());
        helper.assertTrue(failures.isEmpty(), failures.toString());
        helper.succeed();
    }

    /** STR10: the sites per kind the search is compared on (the search reads a few thousand noise columns per site). */
    static final int SEARCH_SITES = 12;

    /**
     * STR10: the site search ({@link PortStructure#search}) against the chunk's middle alone ({@link PortStructure#plan}) on
     * the smoke seed's first {@value #SEARCH_SITES} sites per kind: the search keeps at least three quarters of the ports
     * (its {@code min_score} turns the worst sites down) and logs each site's score and offset.
     */
    @ModGameTest(timeoutTicks = 6000, batch = "pirates_n_ships_real_coast_search")
    public static void smokeSeedSitesSearch(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // TST3: the chunk's middle and the search read the same columns: one cached terrain per site
        long start = System.nanoTime();
        SeedTerrain seed = SeedTerrain.of(level, SEED);
        int seaSurface = seed.seaSurface;
        StringBuilder failures = new StringBuilder();
        for (Map.Entry<PortKind, int[][]> entry : SITES.entrySet()) {
            PortKind kind = entry.getKey();
            int middle = 0;
            int searched = 0;
            int keptMiddle = 0;
            int keptSearched = 0;
            int[][] sites = entry.getValue();
            for (int s = 0; s < Math.min(SEARCH_SITES, sites.length); s++) {
                BlockPos candidate = new BlockPos(sites[s][0], seaSurface, sites[s][1]);
                Structure.GenerationContext context = seed.context(level, candidate);
                PortStructure.Terrain terrain = seed.terrain(level);
                seed.forget();
                for (PortStructure structure : structures(level, kind)) {
                    var plain = structure.plan(context, candidate, seaSurface, terrain, structure.maxDepth());
                    if (plain.isPresent()) {
                        middle++;
                        keptMiddle += plain.get().getPiecesBuilder().build().pieces().size();
                    }
                    long t0 = System.nanoTime();
                    var found = structure.search(context, candidate, seaSurface, terrain, structure.maxDepth());
                    long ms = (System.nanoTime() - t0) / 1_000_000;
                    if (found.isPresent()) {
                        searched++;
                        keptSearched += found.get().getPiecesBuilder().build().pieces().size();
                        Constants.LOG.info("STR10 real coast {} at {} {} ({} ms): {}", kind.getSerializedName(), sites[s][0], sites[s][1], ms,
                                PlanReport.latest(kind).map(PlanReport::line).orElse("?"));
                    } else {
                        Constants.LOG.info("STR10 real coast {} at {} {} ({} ms): no port", kind.getSerializedName(), sites[s][0], sites[s][1], ms);
                    }
                    if (plain.isPresent() || found.isPresent()) break;
                }
            }
            Constants.LOG.info("STR10 real coast {}: middle {} ports ({} pieces), search {} ports ({} pieces)", kind.getSerializedName(),
                    middle, keptMiddle, searched, keptSearched);
            if (searched * 4 < middle * 3) failures.append(kind.getSerializedName()).append(": search ").append(searched)
                    .append(" ports, middle ").append(middle).append("; ");
        }
        Constants.LOG.info("TST3 real coast search: {} ms, {}", (System.nanoTime() - start) / 1_000_000, seed.generator.stats());
        helper.assertTrue(failures.isEmpty(), failures.toString());
        helper.succeed();
    }

    /**
     * Every site of every kind planned on the seed's noise once per label ({@code STR8}: with STR8's rules alone,
     * {@code resite_pieces} off; any other: as configured); per label and kind the sum of the reports ({@code x}: the
     * sites that plan). TST3: the labels are planned site by site on one cached terrain, forgotten before the next site,
     * so a column's noise is sampled once for every label.
     */
    static Map<String, Map<PortKind, PlanReport>> measure(ServerLevel level, SeedTerrain seed, String... labels) {
        int seaSurface = seed.seaSurface;
        Map<String, Map<PortKind, PlanReport>> out = new java.util.LinkedHashMap<>();
        for (String label : labels) out.put(label, new EnumMap<>(PortKind.class));
        for (Map.Entry<PortKind, int[][]> entry : SITES.entrySet()) {
            PortKind kind = entry.getKey();
            List<PortStructure> structures = structures(level, kind);
            int[] sites = new int[labels.length];
            PlanReport[] sums = new PlanReport[labels.length];
            for (int l = 0; l < labels.length; l++) sums[l] = new PlanReport(kind, 0, 0);
            for (int[] site : entry.getValue()) {
                BlockPos candidate = new BlockPos(site[0], seaSurface, site[1]);
                Structure.GenerationContext context = seed.context(level, candidate);
                PortStructure.Terrain terrain = seed.terrain(level);
                seed.forget();
                for (int l = 0; l < labels.length; l++) {
                    PlanReport report = planSite(structures, context, candidate, seaSurface, terrain, kind, labels[l]);
                    if (report == null) {
                        Constants.LOG.info("{} real coast: {} at {} {}: no port", labels[l], kind.getSerializedName(), site[0], site[1]);
                        continue;
                    }
                    Constants.LOG.info("{} real coast: {} roots {}", labels[l], report.line(), report.roots);
                    sites[l]++;
                    add(sums[l], report);
                }
            }
            for (int l = 0; l < labels.length; l++) {
                PlanReport counted = new PlanReport(kind, sites[l], 0);
                add(counted, sums[l]);
                Constants.LOG.info("{} real coast {}: {} sites; {}", labels[l], kind.getSerializedName(), sites[l], counted.line());
                out.get(labels[l]).put(kind, counted);
            }
        }
        seed.forget();
        return out;
    }

    /** The report of the first of {@code structures} (warm, cold) that plans at {@code candidate}, or null. */
    private static PlanReport planSite(List<PortStructure> structures, Structure.GenerationContext context, BlockPos candidate,
                                       int seaSurface, PortStructure.Terrain terrain, PortKind kind, String label) {
        ConfigOverrides.Handle<Boolean> off = "STR8".equals(label) ? ConfigOverrides.apply(WorldConfig.STRUCTURE_RESITE_PIECES, false) : null;
        try {
            for (PortStructure structure : structures) {
                if (structure.plan(context, candidate, seaSurface, terrain, structure.maxDepth()).isPresent()) {
                    return PlanReport.latest(kind).orElse(null);
                }
            }
            return null;
        } finally {
            if (off != null) off.restore();
        }
    }

    private static void add(PlanReport sum, PlanReport r) {
        sum.planned += r.planned;
        sum.kept += r.kept;
        sum.trail += r.trail;
        sum.land += r.land;
        sum.corners += r.corners;
        sum.wall += r.wall;
        sum.children += r.children;
        for (int i = 0; i < sum.childrenOf.length; i++) sum.childrenOf[i] += r.childrenOf[i];
        sum.ramps += r.ramps;
        sum.shifted += r.shifted;
        sum.swapped += r.swapped;
        sum.rerooted += r.rerooted;
    }

    /** The kind's warm and cold structures (a site plans as the one its biome takes). */
    static List<PortStructure> structures(ServerLevel level, PortKind kind) {
        List<ResourceKey<Structure>> keys = switch (kind) {
            case SEAFARER_VILLAGE -> List.of(VillageKeys.SEAFARER_VILLAGE, VillageKeys.SEAFARER_VILLAGE_COLD);
            case PIRATE_ISLAND -> List.of(IslandKeys.PIRATE_ISLAND, IslandKeys.PIRATE_ISLAND_COLD);
            case NAVY_OUTPOST -> List.of(OutpostKeys.NAVY_OUTPOST, OutpostKeys.NAVY_OUTPOST_COLD);
            default -> List.of();
        };
        return keys.stream().map(k -> PortSiteGameTests.structure(level, k)).toList();
    }
}
