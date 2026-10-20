package com.richardsenger.piratesnships.worldsim.lane;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.Collection;
import java.util.List;

/**
 * LANE2 on the dedicated-server smoke test's seed 2718281828 (vanilla's overworld noise built in the test, nothing
 * generated): the noise floor against the generator's own heights, the biome prefilter against the terrain, and the
 * height-cell lanes between the ports the biome map called "separate seas". Each test builds its own grids (cold caches),
 * so the times it logs are a first search's.
 */
public final class TerrainLaneGameTests {

    static final String BATCH = "pirates_n_ships_worldsim_terrain_lanes";
    static final long SEED = 2718281828L;

    private TerrainLaneGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(TerrainLaneGameTests.class);
    }

    /** The smoke seed's overworld noise, biome source and random state. */
    record Seed(NoiseBasedChunkGenerator generator, MultiNoiseBiomeSource biomes, RandomState random) {
        static Seed of(MinecraftServer server) {
            var registries = server.registryAccess();
            MultiNoiseBiomeSource biomes = MultiNoiseBiomeSource.createFromPreset(registries
                    .lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD));
            Holder<NoiseGeneratorSettings> noise = registries.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD);
            RandomState random = RandomState.create(noise.value(), registries.lookupOrThrow(Registries.NOISE), SEED);
            return new Seed(new NoiseBasedChunkGenerator(biomes, noise), biomes, random);
        }

        LaneGrids terrain(int minDepth) {
            return LaneGrids.terrain(generator, biomes, random, new LaneGrids.Settings(SEED, true, minDepth, 32, true));
        }

        LaneGrids biomeMap() {
            return LaneGrids.biomes(biomes, random.sampler(), generator.getSeaLevel(), new LaneGrids.Settings(SEED, false, 2, 32, true));
        }
    }

    /**
     * The noise floor matches the generator's {@code OCEAN_FLOOR_WG} heights on columns round the two villages the biome
     * map put on separate seas (x 4900..6900, z 2100..4100, every 64 blocks at noise cell corners): within a block on
     * nearly every column, and the depth verdict (2 blocks of water) the same on nearly every column; the lanes' short
     * scan ({@link LaneGrids#laneFloor}: only the rows that decide) gives the long scan's verdict on every column.
     */
    @ModGameTest(batch = BATCH, timeoutTicks = 400)
    public static void noiseFloorMatchesTheGenerator(GameTestHelper h) {
        Seed seed = Seed.of(h.getLevel().getServer());
        NoiseFloor floor = NoiseFloor.of(seed.generator(), seed.random(), LaneGrids.SCAN_BELOW, LaneGrids.SCAN_ABOVE);
        NoiseFloor lanes = LaneGrids.laneFloor(seed.generator(), seed.random(), 2);
        int sea = seed.generator().getSeaLevel();
        int lo = sea - LaneGrids.SCAN_BELOW, hi = sea + LaneGrids.SCAN_ABOVE;
        int columns = 0, exact = 0, withinOne = 0, verdicts = 0, worst = 0, shortSame = 0;
        long ours = 0, theirs = 0, shortNanos = 0;
        StringBuilder misses = new StringBuilder();
        for (int x = 4900; x <= 6900; x += 64) {
            for (int z = 2100; z <= 4100; z += 64) {
                long t0 = System.nanoTime();
                int a = floor.floor(x, z);
                long t1 = System.nanoTime();
                int b = seed.generator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, h.getLevel(), seed.random());
                long t2 = System.nanoTime();
                int c = lanes.floor(x, z);
                shortNanos += System.nanoTime() - t2;
                if ((sea - c >= 2) == (sea - a >= 2)) shortSame++;
                ours += t1 - t0;
                theirs += t2 - t1;
                int bc = Math.max(lo, Math.min(hi + 1, b));
                int ac = Math.max(lo, Math.min(hi + 1, a));
                columns++;
                int err = Math.abs(ac - bc);
                if (err == 0) exact++;
                if (err <= 1) withinOne++;
                worst = Math.max(worst, err);
                if ((sea - a >= 2) == (sea - b >= 2)) verdicts++;
                else if (misses.length() < 400) misses.append(" (").append(x).append(' ').append(z).append(": ").append(a).append(" vs ").append(b).append(')');
            }
        }
        String line = String.format("LANE2 noise floor: %d columns, %d exact, %d within a block, worst %d, depth verdict same on %d;"
                        + " %d density samples, %.3f ms a column against %.3f ms for the generator; the lanes' scan %d density samples,"
                        + " %.3f ms a column, its verdict the same on %d;%s",
                columns, exact, withinOne, worst, verdicts, floor.densitySamples(), ours / 1e6 / columns, theirs / 1e6 / columns,
                lanes.densitySamples(), shortNanos / 1e6 / columns, shortSame, misses);
        Constants.LOG.info(line);
        h.assertValueEqual(shortSame, columns, "the lanes' scan decides as the long one: " + line);
        h.assertTrue(withinOne >= columns * 0.97, line);
        h.assertTrue(verdicts >= columns * 0.98, line);
        h.succeed();
    }

    /**
     * Where the biome prefilter answers (open ocean on every biome cell round a column), the terrain agrees: over the
     * same area every 16 blocks, no column it calls sea is shallow. The same ring of dry land biomes would not do for
     * land (why the prefilter never answers land): measured and logged, about 2.6 % of those columns are deep water.
     */
    @ModGameTest(batch = BATCH, timeoutTicks = 400)
    public static void prefilterAgreesWithTheTerrain(GameTestHelper h) {
        Seed seed = Seed.of(h.getLevel().getServer());
        NoiseFloor floor = NoiseFloor.of(seed.generator(), seed.random(), LaneGrids.SCAN_BELOW, LaneGrids.SCAN_ABOVE);
        BiomePrefilter prefilter = BiomePrefilter.of(seed.biomes(), seed.random().sampler(), seed.generator().getSeaLevel(),
                LaneGrids.PREFILTER_BLOCKS, LaneGrids.PREFILTER_RADIUS, LaneGrids.MAX_ENTRIES);
        int sea = seed.generator().getSeaLevel();
        int columns = 0, seaHints = 0, landHints = 0, seaWrong = 0, landWrong = 0;
        StringBuilder wrong = new StringBuilder();
        for (int x = 4900; x <= 6900; x += 16) {
            for (int z = 2100; z <= 4100; z += 16) {
                columns++;
                DepthProbe.Hint hint = prefilter.hint(x, z);
                boolean dryRing = hint == DepthProbe.Hint.UNKNOWN && dryRing(seed, x, z);
                if (hint == DepthProbe.Hint.UNKNOWN && !dryRing) continue;
                boolean deep = sea - floor.floor(x, z) >= 2;
                if (hint == DepthProbe.Hint.SEA) {
                    seaHints++;
                    if (!deep) {
                        seaWrong++;
                        if (wrong.length() < 300) wrong.append(" sea@").append(x).append(',').append(z);
                    }
                } else {
                    landHints++;
                    if (deep) {
                        landWrong++;
                        if (wrong.length() < 300) wrong.append(" land@").append(x).append(',').append(z);
                    }
                }
            }
        }
        String line = String.format("LANE2 prefilter: %d columns, %d answered sea (%d shallow); %d ringed by dry land (%d deep);%s",
                columns, seaHints, seaWrong, landHints, landWrong, wrong);
        Constants.LOG.info(line);
        h.assertTrue(seaHints > 100, "the prefilter answers: " + line);
        h.assertValueEqual(seaWrong, 0, "shallow columns called sea: " + line);
        h.assertTrue(landWrong > 0, "a dry ring would close water: " + line);
        h.succeed();
    }

    /** Whether every biome cell within the prefilter's radius of a column is dry land. */
    private static boolean dryRing(Seed seed, int x, int z) {
        int b = LaneGrids.PREFILTER_BLOCKS, r = LaneGrids.PREFILTER_RADIUS, quartY = net.minecraft.core.QuartPos.fromBlock(seed.generator().getSeaLevel());
        int cx = Math.floorDiv(x, b), cz = Math.floorDiv(z, b);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                var biome = seed.biomes().getNoiseBiome(net.minecraft.core.QuartPos.fromBlock((cx + dx) * b + b / 2), quartY,
                        net.minecraft.core.QuartPos.fromBlock((cz + dz) * b + b / 2), seed.random().sampler());
                if (BiomePrefilter.kindOf(biome) != BiomePrefilter.Kind.DRY) return false;
            }
        }
        return true;
    }

    /**
     * WG5's pair: the two villages at (5017, 2200) and (6728, 3933), 2,435 blocks apart, which the biome map called
     * separate seas. The terrain says why (docs/audit/lanes.md, the depth map): the first lies on the big western sea,
     * the second in an inland lake that reaches it only through rivers narrower than a boat or shallower than 2 blocks
     * (only 4-block cells at 1 block of depth join them). On height cells the coarse survey passes the rivers, the
     * corridor holds no lane, and the fine search floods the first village's whole sea within the raised budget: NO_PATH,
     * a true "separate seas".
     */
    @ModGameTest(batch = BATCH, timeoutTicks = 400)
    public static void villagesTheBiomeMapSeparatedAreApartForBoats(GameTestHelper h) {
        Seed seed = Seed.of(h.getLevel().getServer());
        LaneGrids biomeMap = seed.biomeMap();
        LanePathfinder.Result before = Lanes.search(biomeMap, 5017, 2200, 6728, 3933).run();
        LaneGrids grids = seed.terrain(2);
        long t0 = System.nanoTime();
        LaneSearch search = Lanes.search(grids, 5017, 2200, 6728, 3933);
        LanePathfinder.Result r = search.run();
        long ms = (System.nanoTime() - t0) / 1_000_000;
        String line = String.format("LANE2 villages (5017 2200)->(6728 3933): biome map %s after %d cells; height cells %s, coarse %s after %d,"
                        + " corridor %s, %d of %d fine cells, %d cells in all, lane %.0f blocks, %d waypoints, %d samples (%d ms), %d prefiltered (%d ms), %d ms",
                before.status(), before.expanded(), r.status(), search.coarseResult() == null ? "-" : search.coarseResult().status(),
                search.coarseResult() == null ? 0 : search.coarseResult().expanded(),
                search.corridorResult() == null ? "-" : search.corridorResult().status(), r.expanded(), r.budget(), search.totalExpanded(),
                Lane.length(r.waypoints()), r.waypoints().size(), grids.probe().samples(), grids.probe().floorNanos() / 1_000_000,
                grids.probe().prefiltered(), grids.probe().prefilterNanos() / 1_000_000, ms);
        Constants.LOG.info(line);
        h.assertValueEqual(before.status(), LanePathfinder.Status.NO_PATH, "biome map: " + line);
        h.assertValueEqual(coarse(search), "FOUND", "the survey passes the rivers: " + line);
        h.assertValueEqual(r.status(), LanePathfinder.Status.NO_PATH, "the whole sea searched: " + line);
        h.assertTrue(r.expanded() > 100_000 && r.expanded() < r.budget(), "the western sea is big and closed: " + line);
        h.succeed();
    }

    /**
     * A pair of smoke-seed port sites (a village at (1980, 1996) and the water off an outpost at (3612, 964), from the
     * lane audit) the biome map calls separate seas: on height cells the lane is found, every block along it lies on a
     * sea cell, and no column along it (every 2 blocks, the generator's own heights) is dry.
     */
    @ModGameTest(batch = BATCH, timeoutTicks = 400)
    public static void aStraitTheBiomeMapClosedCarriesALane(GameTestHelper h) {
        Seed seed = Seed.of(h.getLevel().getServer());
        int[] a = {1980, 1996}, b = {3612, 964};
        LanePathfinder.Result before = Lanes.search(seed.biomeMap(), a[0], a[1], b[0], b[1]).run();
        LaneGrids grids = seed.terrain(2);
        long t0 = System.nanoTime();
        LaneSearch search = Lanes.search(grids, a[0], a[1], b[0], b[1]);
        LanePathfinder.Result r = search.run();
        long ms = (System.nanoTime() - t0) / 1_000_000;
        int sea = seed.generator().getSeaLevel();
        int columns = 0, dry = 0, shallow = 0;
        for (int i = 1; i < r.waypoints().size(); i++) {
            Lane.Point p = r.waypoints().get(i - 1), q = r.waypoints().get(i);
            double len = Math.max(1e-9, p.distanceTo(q));
            for (double t = 0; t <= len; t += 2.0) {
                int x = (int) Math.floor(p.x() + (q.x() - p.x()) * t / len), z = (int) Math.floor(p.z() + (q.z() - p.z()) * t / len);
                int depth = sea - seed.generator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, h.getLevel(), seed.random());
                columns++;
                if (depth < 1) dry++;
                else if (depth < 2) shallow++;
            }
        }
        String line = String.format("LANE2 strait (%d %d)->(%d %d): biome map %s; height cells %s (coarse %s, phase %s), lane %.0f blocks,"
                        + " %d waypoints, %d cells in all, %d samples, %d ms; along it %d columns, %d dry, %d under 2 blocks",
                a[0], a[1], b[0], b[1], before.status(), r.status(), coarse(search), search.phase(),
                Lane.length(r.waypoints()), r.waypoints().size(), search.totalExpanded(), grids.probe().samples(), ms, columns, dry, shallow);
        Constants.LOG.info(line);
        h.assertValueEqual(before.status(), LanePathfinder.Status.NO_PATH, "biome map: " + line);
        h.assertTrue(r.found(), line);
        assertOnSea(h, grids.fine(), r.waypoints(), line);
        h.assertValueEqual(dry, 0, "dry columns on the lane: " + line);
        h.succeed();
    }

    /**
     * LANE1's pairs on height cells: the seafarer village's berth (1189, 1546) leaves its bay for open water at
     * (5904, 8624), and the pirate island (-3027, 4326) and the navy outpost (-5243, 2439), separate seas on the biome
     * map, get no lane (on height cells the coarse survey passes the rivers and the fine search runs out of its budget).
     */
    @ModGameTest(batch = BATCH, timeoutTicks = 400)
    public static void laneOnePairsOnHeightCells(GameTestHelper h) {
        Seed seed = Seed.of(h.getLevel().getServer());
        LaneGrids grids = seed.terrain(2);
        long t0 = System.nanoTime();
        LaneSearch out = Lanes.search(grids, 1189, 1546, 5904, 8624);
        LanePathfinder.Result r = out.run();
        long t1 = System.nanoTime();
        LaneSearch apart = Lanes.search(grids, -3027, 4326, -5243, 2439);
        LanePathfinder.Result s = apart.run();
        long t2 = System.nanoTime();
        String line = String.format("LANE2 LANE1 pairs: village to open sea %s (coarse %s, phase %s) %.0f blocks, %d cells in all, %d ms;"
                        + " island and outpost %s (coarse %s, phase %s) after %d of %d cells, %d cells in all, %d ms",
                r.status(), coarse(out), out.phase(), Lane.length(r.waypoints()), out.totalExpanded(), (t1 - t0) / 1_000_000,
                s.status(), coarse(apart), apart.phase(), s.expanded(), s.budget(), apart.totalExpanded(), (t2 - t1) / 1_000_000);
        Constants.LOG.info(line);
        h.assertTrue(r.found(), line);
        h.assertTrue(Lane.length(r.waypoints()) > 8000, line);
        h.assertFalse(s.found(), line);
        h.succeed();
    }

    /** The coarse pass's verdict, or "-" when the local phase settled the search. */
    static String coarse(LaneSearch search) {
        return search.coarseResult() == null ? "-" : search.coarseResult().status().name();
    }

    /** Every block along every leg lies in a sea cell of {@code grid}. */
    static void assertOnSea(GameTestHelper h, SeaGrid grid, List<Lane.Point> points, String context) {
        for (int i = 1; i < points.size(); i++) {
            Lane.Point a = points.get(i - 1), b = points.get(i);
            double len = a.distanceTo(b);
            for (double t = 0; t <= len; t += 1.0) {
                double x = a.x() + (b.x() - a.x()) * t / Math.max(1e-9, len);
                double z = a.z() + (b.z() - a.z()) * t / Math.max(1e-9, len);
                int cx = grid.cellOf((int) Math.floor(x)), cz = grid.cellOf((int) Math.floor(z));
                h.assertTrue(grid.isSea(cx, cz), "leg " + i + " crosses land at " + Math.round(x) + " " + Math.round(z) + ": " + context);
            }
        }
    }
}
