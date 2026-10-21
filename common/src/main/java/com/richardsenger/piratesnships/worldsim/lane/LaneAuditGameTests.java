package com.richardsenger.piratesnships.worldsim.lane;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;

/**
 * LANE2's measurements on the smoke seed (docs/audit/lanes.md), run by hand only: the class registers its tests only
 * when {@value ModGameTests#ONLY_PROPERTY} names it ({@code -Ppirates_n_ships.gametest.only=LaneAuditGameTests}), so
 * the suite never runs them (minutes of one tick's CPU).
 */
public final class LaneAuditGameTests {

    private static final String BATCH = "pirates_n_ships_worldsim_lane_audit";

    private LaneAuditGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return named(LaneAuditGameTests.class) ? ModGameTests.of(LaneAuditGameTests.class) : List.of();
    }

    /** Whether {@value ModGameTests#ONLY_PROPERTY} names {@code testClass} (an unset property names nothing). */
    static boolean named(Class<?> testClass) {
        String only = System.getProperty(ModGameTests.ONLY_PROPERTY);
        return only != null && java.util.Arrays.stream(only.split(",")).anyMatch(s -> s.trim().equalsIgnoreCase(testClass.getSimpleName()));
    }

    private static Path out(GameTestHelper h) throws IOException {
        Path dir = h.getLevel().getServer().getServerDirectory().resolve("lane-audit");
        Files.createDirectories(dir);
        return dir;
    }

    /**
     * A depth map of the two villages' waters (x 4800..7000, z 2000..4200, a pixel per 8 blocks, the fine cells' corner
     * columns): land brown, under 2 blocks of water yellow, deeper ever darker blue; the fine cells that are land in
     * grey dots, the coarse path red, the lane (if any) white.
     */
    // run through LaneMapAuditGameTests
    static void villageDepthMap(GameTestHelper h) {
        try {
            depthMap(h);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static void depthMap(GameTestHelper h) throws IOException {
        depthMap(h, "villages", 4800, 2000, 2200, 4, new int[]{5017, 2200}, new int[]{6728, 3933});
        depthMap(h, "villages_wide", 3400, 600, 5000, 10, new int[]{5017, 2200}, new int[]{6728, 3933});
        h.succeed();
    }

    /**
     * The port sites within 4,000 blocks of spawn that the smoke test planned on this seed (world.structure.RealCoastSites,
     * villages, islands and outposts), each moved to the nearest deep water within 256 blocks as its berth would be.
     */
    private static final int[][] SITES = {
            {424, -440}, {-1192, 200}, {-952, -1192}, {-1480, -1416}, {-1592, 664}, {-536, -1512}, {-184, 1752},
            {184, 1784}, {664, 2024}, {1032, -1864}, {1736, 2072}, {1992, 2008}, {2424, 392}, {3624, 968},
            {2376, 1656}, {1128, 3080},
            {-1416, 712}, {-1640, -2008}, {-1512, 2568}, {2520, -504}, {-2744, 680}, {1368, 2936}, {1176, 3544},
            {3736, -1144}, {4136, 1944},
            {648, -440}, {1400, 1848}, {-776, 2312}, {184, -2136}, {-3064, -808}, {-3480, -264}, {-3528, 2472},
            {-3848, 2744}, {-1528, 4056}};

    /**
     * Every pair of {@link #SITES} 200..6000 blocks apart (the convoy range), searched on the biome map (LANE1's rules)
     * and on height cells, each mode on one warm set of grids as in a running game: lanes found, verdicts, time per
     * search. Writes lanes.csv.
     */
    @ModGameTest(batch = BATCH, timeoutTicks = 2000, required = false)
    public static void smokeSeedPairs(GameTestHelper h) {
        TerrainLaneGameTests.Seed seed = TerrainLaneGameTests.Seed.of(h.getLevel().getServer());
        LaneGrids terrain = seed.terrain(2);
        LaneGrids biomes = seed.biomeMap();
        java.util.List<int[]> sites = new java.util.ArrayList<>();
        for (int[] s : SITES) {
            var cell = LanePathfinder.nearestSea(terrain.fine(), terrain.fine().cellOf(s[0]), terrain.fine().cellOf(s[1]), 32);
            sites.add(cell.map(c -> new int[]{terrain.fine().centreOf((int) c[0]), terrain.fine().centreOf((int) c[1])}).orElse(s));
        }
        StringBuilder csv = new StringBuilder("from_x,from_z,to_x,to_z,straight,biome_status,biome_ms,height_status,height_coarse,height_cells,height_lane,height_ms\n");
        int pairs = 0, biomeFound = 0, heightFound = 0;
        long biomeNanos = 0, heightNanos = 0, heightFoundNanos = 0, worst = 0;
        java.util.Map<String, Integer> verdicts = new java.util.TreeMap<>();
        for (int i = 0; i < sites.size(); i++) {
            for (int j = i + 1; j < sites.size(); j++) {
                int[] a = sites.get(i), b = sites.get(j);
                double d = Math.hypot(a[0] - b[0], a[1] - b[1]);
                if (d < 200 || d > 6000) continue;
                pairs++;
                long t0 = System.nanoTime();
                LanePathfinder.Result rb = Lanes.search(biomes, a[0], a[1], b[0], b[1]).run();
                long t1 = System.nanoTime();
                LaneSearch hs = Lanes.search(terrain, a[0], a[1], b[0], b[1]);
                LanePathfinder.Result rh = hs.run();
                long t2 = System.nanoTime();
                biomeNanos += t1 - t0;
                heightNanos += t2 - t1;
                worst = Math.max(worst, t2 - t1);
                if (rb.found()) biomeFound++;
                if (rh.found()) {
                    heightFound++;
                    heightFoundNanos += t2 - t1;
                }
                String coarse = hs.coarseResult() == null ? "-" : hs.coarseResult().status().name();
                verdicts.merge(rh.status() + " (coarse " + coarse + ")", 1, Integer::sum);
                csv.append(a[0]).append(',').append(a[1]).append(',').append(b[0]).append(',').append(b[1]).append(',')
                        .append(Math.round(d)).append(',').append(rb.status()).append(',').append((t1 - t0) / 1_000_000).append(',')
                        .append(rh.status()).append(',').append(coarse).append(',').append(hs.totalExpanded()).append(',')
                        .append(Math.round(Lane.length(rh.waypoints()))).append(',').append((t2 - t1) / 1_000_000).append('\n');
            }
        }
        String line = String.format("LANE2 audit pairs: %d sites, %d pairs 200..6000 apart; biome map %d lanes (%.0f ms a search);"
                        + " height cells %d lanes (%.0f ms a search, %.0f ms a found lane, worst %d ms); height verdicts %s;"
                        + " %d terrain samples, %d prefiltered",
                sites.size(), pairs, biomeFound, biomeNanos / 1e6 / Math.max(1, pairs), heightFound, heightNanos / 1e6 / Math.max(1, pairs),
                heightFoundNanos / 1e6 / Math.max(1, heightFound), worst / 1_000_000, verdicts, terrain.probe().samples(),
                terrain.probe().prefiltered());
        Constants.LOG.info(line);
        try {
            Files.writeString(out(h).resolve("lanes.csv"), csv);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        h.succeed();
    }

    /**
     * WG8: the ports WG7b's grid builds within 4,000 blocks of spawn on the smoke seed ({@code PortDensityGameTests#wg7bPorts}),
     * searched with {@code sea_connected_only} off and on, and the lanes between them on height cells: per run the ports per
     * kind, how many stand on water that does not reach the open sea (the check at each port's lane endpoint), the pairs
     * 200..6,000 and 200..3,000 blocks apart and their verdicts. Writes wg8_ports.csv and wg8_pairs.csv. Changes config:
     * its own batch.
     */
    @ModGameTest(batch = "pirates_n_ships_config_worldsim_lane_wg8_audit", timeoutTicks = 6000, required = false)
    public static void wg7bPortLanes(GameTestHelper h) {
        net.minecraft.server.level.ServerLevel level = h.getLevel();
        var survey = new java.util.LinkedHashMap<String, com.richardsenger.piratesnships.world.structure.PortDensityGameTests.Survey>();
        long t0 = System.nanoTime();
        var off = com.richardsenger.piratesnships.core.gametest.ConfigOverrides.apply(
                com.richardsenger.piratesnships.world.WorldConfig.PORTS_SEA_CONNECTED_ONLY, false);
        try {
            survey.put("before", com.richardsenger.piratesnships.world.structure.PortDensityGameTests.wg7bPorts(level, 4000));
        } finally {
            off.restore();
        }
        long t1 = System.nanoTime();
        var on = com.richardsenger.piratesnships.core.gametest.ConfigOverrides.apply(
                com.richardsenger.piratesnships.world.WorldConfig.PORTS_SEA_CONNECTED_ONLY, true);
        try {
            survey.put("after", com.richardsenger.piratesnships.world.structure.PortDensityGameTests.wg7bPorts(level, 4000));
        } finally {
            on.restore();
        }
        long t2 = System.nanoTime();
        Constants.LOG.info("WG8 audit: survey without the check {} s, with it {} s", (t1 - t0) / 1_000_000_000, (t2 - t1) / 1_000_000_000);
        TerrainLaneGameTests.Seed seed = TerrainLaneGameTests.Seed.of(h.getLevel().getServer());
        LaneGrids terrain = seed.terrain(2);
        // the game's check (local phase, then the coarse survey)
        SeaReach reach = SeaReach.onNoise(seed.generator(), seed.biomes(), seed.random(), 2, 8, 20_000, 48, 4000,
                new SeaReach.Verdicts(1 << 20), new SeaReach.Verdicts(1 << 20), 1 << 20);
        java.util.Map<String, LanePathfinder.Result> lanes = new java.util.HashMap<>();
        StringBuilder portsCsv = new StringBuilder("run,kind,x,z,end_x,end_z,verdict\n");
        StringBuilder pairsCsv = new StringBuilder("run,from_x,from_z,to_x,to_z,straight,status,coarse,lane\n");
        StringBuilder log = new StringBuilder("WG8 audit:");
        for (var run : survey.entrySet()) {
            var ports = run.getValue().ports();
            java.util.List<int[]> ends = new java.util.ArrayList<>();
            java.util.Map<String, Integer> verdicts = new java.util.TreeMap<>();
            java.util.Map<String, int[]> perKind = new java.util.TreeMap<>();
            for (var p : ports) {
                int x = p.pos().getX(), z = p.pos().getZ();
                var cell = LanePathfinder.nearestSea(terrain.fine(), terrain.fine().cellOf(x), terrain.fine().cellOf(z), 32);
                int[] end = cell.map(c -> new int[]{terrain.fine().centreOf((int) c[0]), terrain.fine().centreOf((int) c[1])}).orElse(new int[]{x, z});
                ends.add(end);
                SeaReach.Verdict v = reach.check(end[0], end[1]).verdict();
                verdicts.merge(v.name(), 1, Integer::sum);
                int[] k = perKind.computeIfAbsent(p.kind().getSerializedName(), s -> new int[2]);
                k[0]++;
                if (!v.connected()) k[1]++;
                portsCsv.append(run.getKey()).append(',').append(p.kind().getSerializedName()).append(',').append(x).append(',').append(z)
                        .append(',').append(end[0]).append(',').append(end[1]).append(',').append(v).append('\n');
            }
            int pairs = 0, near = 0, found = 0, foundNear = 0;
            java.util.Map<String, Integer> status = new java.util.TreeMap<>();
            java.util.Map<String, Integer> statusNear = new java.util.TreeMap<>();
            for (int i = 0; i < ends.size(); i++) {
                for (int j = i + 1; j < ends.size(); j++) {
                    int[] a = ends.get(i), b = ends.get(j);
                    double d = Math.hypot(a[0] - b[0], a[1] - b[1]);
                    if (d < 200 || d > 6000) continue;
                    String key = a[0] + "," + a[1] + "," + b[0] + "," + b[1];
                    String coarse = "-";
                    LanePathfinder.Result r = lanes.get(key);
                    if (r == null) {
                        LaneSearch s = Lanes.search(terrain, a[0], a[1], b[0], b[1]);
                        r = s.run();
                        lanes.put(key, r);
                        coarse = s.coarseResult() == null ? "-" : s.coarseResult().status().name();
                    }
                    pairs++;
                    status.merge(r.status().name(), 1, Integer::sum);
                    if (r.found()) found++;
                    if (d <= 3000) {
                        near++;
                        statusNear.merge(r.status().name(), 1, Integer::sum);
                        if (r.found()) foundNear++;
                    }
                    pairsCsv.append(run.getKey()).append(',').append(key).append(',').append(Math.round(d)).append(',').append(r.status())
                            .append(',').append(coarse).append(',').append(Math.round(Lane.length(r.waypoints()))).append('\n');
                }
            }
            StringBuilder kinds = new StringBuilder();
            run.getValue().counts().forEach((kind, n) -> kinds.append(kind.getSerializedName()).append(' ').append(n[1]).append(" of ")
                    .append(n[0]).append(" candidates; "));
            log.append(String.format("%n  %s: %s%n    port water %s; not reaching the sea by kind (ports, not reaching) %s"
                            + "%n    pairs 200..6000: %d, lanes %d, verdicts %s%n    pairs 200..3000: %d, lanes %d, verdicts %s",
                    run.getKey(), kinds, verdicts, perKind.entrySet().stream().map(e -> e.getKey() + " " + e.getValue()[0] + "/" + e.getValue()[1]).toList(),
                    pairs, found, status, near, foundNear, statusNear));
        }
        log.append(String.format("%n  %d terrain samples, %d prefiltered", terrain.probe().samples(), terrain.probe().prefiltered()));
        Constants.LOG.info(log.toString());
        try {
            Files.writeString(out(h).resolve("wg8_ports.csv"), portsCsv);
            Files.writeString(out(h).resolve("wg8_pairs.csv"), pairsCsv);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        h.succeed();
    }

    /** The two villages under other cell rules, sizes and depths: which of them connect the pair, at what cost. */
    // run through LaneMapAuditGameTests
    static void villageVariants(GameTestHelper h) {
        TerrainLaneGameTests.Seed seed = TerrainLaneGameTests.Seed.of(h.getLevel().getServer());
        int sea = seed.generator().getSeaLevel();
        Object[][] variants = {
                {TerrainSeaGrid.Rule.ALL, 8, 2}, {TerrainSeaGrid.Rule.CENTRE, 8, 2}, {TerrainSeaGrid.Rule.ALL, 8, 1},
                {TerrainSeaGrid.Rule.ALL, 4, 2}, {TerrainSeaGrid.Rule.CENTRE, 4, 1}};
        StringBuilder log = new StringBuilder("LANE2 audit village variants:");
        for (Object[] v : variants) {
            TerrainSeaGrid.Rule rule = (TerrainSeaGrid.Rule) v[0];
            int cell = (Integer) v[1], depth = (Integer) v[2];
            NoiseFloor floor = NoiseFloor.of(seed.generator(), seed.random(), LaneGrids.SCAN_BELOW, LaneGrids.SCAN_ABOVE);
            BiomePrefilter prefilter = BiomePrefilter.of(seed.biomes(), seed.random().sampler(), sea, LaneGrids.PREFILTER_BLOCKS,
                    LaneGrids.PREFILTER_RADIUS, LaneGrids.MAX_ENTRIES);
            DepthProbe probe = new DepthProbe(floor, prefilter, sea, depth, 4_000_000);
            TerrainSeaGrid fine = new TerrainSeaGrid(cell, probe, rule, 4_000_000);
            TerrainSeaGrid coarse = new TerrainSeaGrid(64, probe, TerrainSeaGrid.Rule.ANY, 4_000_000);
            LanePathfinder.Params p = new LanePathfinder.Params(4.0, 1_000_000, 8 * 8 / cell, 6.0, 1_000_000, 0, 1);
            long t0 = System.nanoTime();
            LaneSearch search = new LaneSearch(fine, coarse, 5017, 2200, 6728, 3933, p, 1_000_000, Lanes.CORRIDOR_RADIUS);
            LanePathfinder.Result r = search.run();
            long ms = (System.nanoTime() - t0) / 1_000_000;
            log.append(String.format("%n  %s %d-block cells, depth %d: %s (%s phase), %d fine cells, lane %.0f blocks, %d samples, %d ms",
                    rule, cell, depth, r.status(), search.phase(), r.expanded(), Lane.length(r.waypoints()), probe.samples(), ms));
        }
        Constants.LOG.info(log.toString());
        h.succeed();
    }

    /**
     * Writes {@code name}.png: the region from (x0, z0), {@code size} blocks square, a pixel per {@code step} blocks
     * scaled up 2 times. Land brown, under 2 blocks of water yellow, the fine sea cells the start's flood reaches cyan,
     * the end's green, other water blue; the coarse path red, the lane white.
     */
    static void depthMap(GameTestHelper h, String name, int x0, int z0, int size, int step, int[] from, int[] to) throws IOException {
        TerrainLaneGameTests.Seed seed = TerrainLaneGameTests.Seed.of(h.getLevel().getServer());
        LaneGrids grids = seed.terrain(2);
        SeaGrid fine = grids.fine();
        NoiseFloor floor = NoiseFloor.of(seed.generator(), seed.random(), LaneGrids.SCAN_BELOW, LaneGrids.SCAN_ABOVE);
        int n = size / step;
        int scale = 2;
        BufferedImage img = new BufferedImage(n * scale, n * scale, BufferedImage.TYPE_INT_RGB);
        int sea = seed.generator().getSeaLevel();
        long t0 = System.nanoTime();
        it.unimi.dsi.fastutil.longs.LongOpenHashSet a = flood(fine, from, x0, z0, size);
        it.unimi.dsi.fastutil.longs.LongOpenHashSet b = flood(fine, to, x0, z0, size);
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                int x = x0 + i * step, z = z0 + j * step;
                int depth = sea - floor.floor(x, z);
                long cell = ((long) fine.cellOf(x) << 32) | (fine.cellOf(z) & 0xFFFFFFFFL);
                int rgb;
                if (depth < 1) rgb = 0x8B6B3A;
                else if (depth < 2) rgb = 0xE8D44D;
                else if (a.contains(cell)) rgb = 0x40E0E0;
                else if (b.contains(cell)) rgb = 0x40C040;
                else rgb = Math.max(40, 230 - depth * 12) << 8 | 0xFF;
                fill(img, i, j, scale, rgb);
            }
        }
        long mapMs = (System.nanoTime() - t0) / 1_000_000;
        LaneSearch search = Lanes.search(grids, from[0], from[1], to[0], to[1]);
        LanePathfinder.Result r = search.run();
        String line = "LANE2 audit " + name + " " + n + "x" + n + " in " + mapMs + " ms; search " + r.status() + " coarse "
                + (search.coarseResult() == null ? "-" : search.coarseResult().status());
        if (search.coarseResult() != null && search.coarseResult().found()) {
            draw(img, search.coarseResult().waypoints(), x0, z0, step, scale, 0xFF0000);
        }
        if (r.found()) draw(img, r.waypoints(), x0, z0, step, scale, 0xFFFFFF);
        Path file = out(h).resolve(name + ".png");
        ImageIO.write(img, "png", file.toFile());
        Constants.LOG.info(line + " -> " + file.toAbsolutePath());
    }

    private static void fill(BufferedImage img, int i, int j, int scale, int rgb) {
        for (int u = 0; u < scale; u++) for (int v = 0; v < scale; v++) img.setRGB(i * scale + u, j * scale + v, rgb);
    }

    /** The fine sea cells reachable from {@code start}'s nearest sea cell within the region (8 neighbours, no corner cuts). */
    private static it.unimi.dsi.fastutil.longs.LongOpenHashSet flood(SeaGrid grid, int[] start, int x0, int z0, int size) {
        it.unimi.dsi.fastutil.longs.LongOpenHashSet seen = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        var s = LanePathfinder.nearestSea(grid, grid.cellOf(start[0]), grid.cellOf(start[1]), 8);
        if (s.isEmpty()) return seen;
        int minX = grid.cellOf(x0), maxX = grid.cellOf(x0 + size), minZ = grid.cellOf(z0), maxZ = grid.cellOf(z0 + size);
        java.util.ArrayDeque<long[]> queue = new java.util.ArrayDeque<>();
        queue.add(s.get());
        seen.add((s.get()[0] << 32) | (s.get()[1] & 0xFFFFFFFFL));
        int[] dx = {1, -1, 0, 0, 1, 1, -1, -1}, dz = {0, 0, 1, -1, 1, -1, 1, -1};
        while (!queue.isEmpty()) {
            long[] c = queue.poll();
            for (int d = 0; d < 8; d++) {
                long nx = c[0] + dx[d], nz = c[1] + dz[d];
                if (nx < minX || nx > maxX || nz < minZ || nz > maxZ) continue;
                long k = (nx << 32) | (nz & 0xFFFFFFFFL);
                if (seen.contains(k) || !grid.isSea((int) nx, (int) nz)) continue;
                if (d >= 4 && (!grid.isSea((int) (c[0] + dx[d]), (int) c[1]) || !grid.isSea((int) c[0], (int) (c[1] + dz[d])))) continue;
                seen.add(k);
                queue.add(new long[]{nx, nz});
            }
        }
        return seen;
    }

    private static void draw(BufferedImage img, List<Lane.Point> points, int x0, int z0, int step, int scale, int rgb) {
        for (int k = 1; k < points.size(); k++) {
            Lane.Point a = points.get(k - 1), b = points.get(k);
            double len = Math.max(1, a.distanceTo(b));
            for (double t = 0; t <= len; t += step / 4.0) {
                int px = (int) ((a.x() + (b.x() - a.x()) * t / len - x0) * scale / step);
                int pz = (int) ((a.z() + (b.z() - a.z()) * t / len - z0) * scale / step);
                if (px >= 0 && pz >= 0 && px < img.getWidth() && pz < img.getHeight()) img.setRGB(px, pz, rgb);
            }
        }
    }
}
