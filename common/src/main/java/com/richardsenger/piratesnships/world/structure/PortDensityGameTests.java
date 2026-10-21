package com.richardsenger.piratesnships.world.structure;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.trade.market.PortKind;
import com.richardsenger.piratesnships.world.island.IslandData;
import com.richardsenger.piratesnships.world.outpost.OutpostData;
import com.richardsenger.piratesnships.world.village.VillageData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * WG7: how many ports the smoke seed (2718281828) keeps under WG6's grids (villages 20/7, outposts 28/10, islands 36/14,
 * exclusion zones 8 and 6 chunks) and under WG7's (14/5, 20/7, 26/10, zones 5 and 4), with STR17's natural-water rule on.
 * The candidates are what the game would offer: the potential chunk of every grid cell within {@link #SCAN} blocks of
 * (0, 0), minus the chunks the exclusion zones turn down (our own and vanilla's villages and mansions, from their real
 * placements), minus the chunks whose biome neither the warm nor the cold structure accepts; the frequency roll
 * (0.8 for outposts and islands) is not applied, so both runs count the same candidates. The first {@link #FIRST} per
 * kind, in order of distance from (0, 0), and every one within {@link #WITHIN} blocks (at most {@link #CAP} per kind)
 * are searched as the game does ({@link PortStructure#search}); the numbers go to the log (lines {@code WG7 ...}) and
 * to {@code docs/audit/port-density.md}.
 */
public final class PortDensityGameTests {

    private static final long SEED = RealCoastGameTests.SEED;
    /** The candidates are scanned over this radius round (0, 0), in blocks. */
    static final int SCAN = 9000;
    /** The sites per kind the table counts, as {@code smokeSeedSitesSearch} does. */
    static final int FIRST = 12;
    /** Ports within this radius of (0, 0) are counted as well. */
    static final int WITHIN = 4000;
    /** At most this many sites per kind are searched (one search is seconds under load). */
    static final int CAP = 150;
    /** {@code convoy_max_distance}. */
    static final int CONVOY = 6000;
    static final double SAIL_SPEED = 8.0;

    /** One kind's grid: spacing, separation, salt, and the chunks it keeps clear of each other set. */
    private record Spec(PortKind kind, int spacing, int separation, int salt, int villageZone, int outpostZone) {
    }

    private static final Map<String, List<Spec>> RUNS = new java.util.LinkedHashMap<>();

    static {
        RUNS.put("WG6", List.of(
                new Spec(PortKind.SEAFARER_VILLAGE, 20, 7, VillageData.SALT, 0, 0),
                new Spec(PortKind.NAVY_OUTPOST, 28, 10, OutpostData.SALT, 8, 0),
                new Spec(PortKind.PIRATE_ISLAND, 36, 14, IslandData.SALT, 6, 6)));
        RUNS.put("WG7b", List.of(
                new Spec(PortKind.SEAFARER_VILLAGE, 14, 5, VillageData.SALT, 0, 0),
                new Spec(PortKind.NAVY_OUTPOST, 20, 7, OutpostData.SALT, OutpostData.VILLAGE_EXCLUSION_CHUNKS, 0),
                new Spec(PortKind.PIRATE_ISLAND, 26, 10, IslandData.SALT, IslandData.PORT_EXCLUSION_CHUNKS,
                        IslandData.PORT_EXCLUSION_CHUNKS)));
    }

    private PortDensityGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(PortDensityGameTests.class);
    }

    /** A port that was found: where, how far from (0, 0). */
    private record Found(PortKind kind, BlockPos pos, double distance, long millis) {
    }

    @ModGameTest(timeoutTicks = 6000, batch = "pirates_n_ships_port_density")
    public static void smokeSeedPortDensity(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SeedTerrain seed = SeedTerrain.of(level, SEED);
        int seaSurface = seed.seaSurface;
        Map<String, Map<PortKind, int[]>> firstFound = new java.util.LinkedHashMap<>();
        Map<String, Integer> pairCounts = new java.util.LinkedHashMap<>();
        for (Map.Entry<String, List<Spec>> run : RUNS.entrySet()) {
            String label = run.getKey();
            List<Spec> specs = run.getValue();
            List<Found> all = new ArrayList<>();
            Map<PortKind, int[]> counts = new EnumMap<>(PortKind.class);
            firstFound.put(label, counts);
            for (Spec spec : specs) {
                Candidates c = candidates(level, seed, spec, specs, seaSurface);
                double cells = c.cells;
                double area = Math.PI * SCAN * (double) SCAN / 1_000_000.0;
                Constants.LOG.info("WG7 {} {} grid {}/{}: {} cells in {} blocks, {} after the exclusion zones, {} on a beach; per 1000 x 1000 blocks: "
                                + "{} cells, {} candidates", label, spec.kind.getSerializedName(), spec.spacing, spec.separation,
                        (int) cells, SCAN, c.afterZones, c.beach.size(), format(cells / area), format(c.beach.size() / area));
                List<BlockPos> sites = c.beach;
                int searched = 0;
                int foundFirst = 0;
                int foundWithin = 0;
                int candidatesWithin = 0;
                long totalMs = 0;
                Found nearest = null;
                for (int i = 0; i < sites.size() && i < CAP; i++) {
                    BlockPos site = sites.get(i);
                    double d = Math.sqrt((double) site.getX() * site.getX() + (double) site.getZ() * site.getZ());
                    if (i >= FIRST && d > WITHIN) break;
                    if (d <= WITHIN) candidatesWithin++;
                    long t0 = System.nanoTime();
                    BlockPos at = searchSite(level, seed, spec.kind, site, label + " " + spec.kind.getSerializedName() + " #" + i);
                    long ms = (System.nanoTime() - t0) / 1_000_000;
                    totalMs += ms;
                    searched++;
                    if (at != null) {
                        double dist = Math.sqrt((double) at.getX() * at.getX() + (double) at.getZ() * at.getZ());
                        Found f = new Found(spec.kind, at, dist, ms);
                        all.add(f);
                        if (i < FIRST) foundFirst++;
                        if (dist <= WITHIN) foundWithin++;
                        if (nearest == null || dist < nearest.distance) nearest = f;
                    }
                    Constants.LOG.info("WG7 {} {} #{} at {} {} ({} blocks): {} ({} ms)", label, spec.kind.getSerializedName(), i, site.getX(),
                            site.getZ(), (int) d, at == null ? "no port" : "port at " + at.getX() + " " + at.getZ(), ms);
                }
                counts.put(spec.kind, new int[]{foundFirst, Math.min(FIRST, sites.size()), foundWithin, candidatesWithin});
                Constants.LOG.info("WG7 {} {}: first {}: {} ports of {} sites; within {} blocks: {} ports of {} sites searched (cap {}); "
                                + "nearest port {} blocks ({} s at {} blocks/s); {} ms per search",
                        label, spec.kind.getSerializedName(), FIRST, foundFirst, Math.min(FIRST, sites.size()), WITHIN, foundWithin,
                        candidatesWithin, CAP, nearest == null ? "none" : (int) nearest.distance,
                        nearest == null ? "-" : (int) (nearest.distance / SAIL_SPEED), (int) SAIL_SPEED, searched == 0 ? 0 : totalMs / searched);
            }
            int pairs = 0;
            int near = 0;
            for (int a = 0; a < all.size(); a++) {
                for (int b = a + 1; b < all.size(); b++) {
                    double dx = all.get(a).pos.getX() - all.get(b).pos.getX();
                    double dz = all.get(a).pos.getZ() - all.get(b).pos.getZ();
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d <= CONVOY) pairs++;
                    if (d <= CONVOY / 2.0) near++;
                }
            }
            pairCounts.put(label, pairs);
            Constants.LOG.info("WG7 {}: {} ports found over the three kinds; straight-line pairs within {} blocks: {}, within {}: {}", label,
                    all.size(), CONVOY, pairs, CONVOY / 2, near);
        }
        seed.forget();
        StringBuilder failures = new StringBuilder();
        for (PortKind kind : firstFound.get("WG6").keySet()) {
            int[] before = firstFound.get("WG6").get(kind);
            int[] after = firstFound.get("WG7b").get(kind);
            if (after[2] < before[2]) failures.append(kind.getSerializedName()).append(" keeps fewer ports within ").append(WITHIN)
                    .append(" blocks (").append(after[2]).append(" against ").append(before[2]).append("); ");
        }
        helper.assertTrue(failures.isEmpty(), failures.toString());
        helper.succeed();
    }

    /**
     * The port the game would build for the candidate chunk middle {@code site}: the kind's structures searched as
     * {@code findGenerationPoint} does (WG8's sea check included, as configured), null when none plans or the port ends on
     * a biome vanilla refuses (logged with {@code what}).
     */
    private static BlockPos searchSite(ServerLevel level, SeedTerrain seed, PortKind kind, BlockPos site, String what) {
        PortStructure.Terrain terrain = seed.terrain(level);
        BlockPos at = null;
        for (PortStructure structure : RealCoastGameTests.structures(level, kind)) {
            var found = structure.search(seed.context(level, site, structure.biomes()::contains), site, seed.seaSurface, terrain, structure.maxDepth());
            if (found.isPresent()) {
                at = found.get().position();
                break;
            }
        }
        seed.forget();
        // vanilla reads the structure's biomes where the port starts
        if (at != null && !validBiome(seed, RealCoastGameTests.structures(level, kind), at.getX(), at.getY(), at.getZ())) {
            Constants.LOG.info("WG7 {}: the port at {} {} {} stands in a biome the structure does not accept ({})", what,
                    at.getX(), at.getY(), at.getZ(), seed.biomes.getNoiseBiome(
                            QuartPos.fromBlock(at.getX()), QuartPos.fromBlock(at.getY()), QuartPos.fromBlock(at.getZ()),
                            seed.random.sampler()).unwrapKey().map(k -> k.location().getPath()).orElse("?"));
            at = null;
        }
        return at;
    }

    /** WG8: a port of the WG7b grid on the smoke seed: its kind and its start. */
    public record Site(PortKind kind, BlockPos pos) {
    }

    /** WG8: the WG7b survey within a radius: the ports found and, per kind, {candidates searched, ports found}. */
    public record Survey(List<Site> ports, Map<PortKind, int[]> counts) {
    }

    /**
     * WG8 (the lane audit, {@code LaneAuditGameTests}): every WG7b candidate within {@code within} blocks of (0, 0) on the
     * smoke seed searched as the game does, under the config as it stands (the caller sets {@code sea_connected_only}).
     */
    public static Survey wg7bPorts(ServerLevel level, int within) {
        SeedTerrain seed = SeedTerrain.of(level, SEED);
        List<Spec> specs = RUNS.get("WG7b");
        List<Site> ports = new ArrayList<>();
        Map<PortKind, int[]> counts = new EnumMap<>(PortKind.class);
        for (Spec spec : specs) {
            int[] n = new int[2];
            counts.put(spec.kind, n);
            for (BlockPos site : candidates(level, seed, spec, specs, seed.seaSurface).beach) {
                if ((double) site.getX() * site.getX() + (double) site.getZ() * site.getZ() > (double) within * within) break;
                n[0]++;
                BlockPos at = searchSite(level, seed, spec.kind, site, "WG8 " + spec.kind.getSerializedName());
                if (at == null) continue;
                n[1]++;
                ports.add(new Site(spec.kind, at));
            }
        }
        seed.forget();
        return new Survey(ports, counts);
    }

    /** The candidates of a spec: the beach chunk middles in order of distance, and the counts before the biome filter. */
    private record Candidates(int cells, int afterZones, List<BlockPos> beach) {
    }

    private static Candidates candidates(ServerLevel level, SeedTerrain seed, Spec spec, List<Spec> specs, int seaSurface) {
        SpreadGrid grid = new SpreadGrid(spec.spacing, spec.separation);
        int cellsPerSide = (int) Math.ceil(SCAN / 16.0 / spec.spacing) + 1;
        Spec village = specs.get(0);
        Spec outpost = specs.get(1);
        var structures = RealCoastGameTests.structures(level, spec.kind);
        List<BlockPos> beach = new ArrayList<>();
        int cells = 0;
        int afterZones = 0;
        for (int cx = -cellsPerSide; cx <= cellsPerSide; cx++) {
            for (int cz = -cellsPerSide; cz <= cellsPerSide; cz++) {
                ChunkPos chunk = grid.potentialChunk(SEED, cx * spec.spacing, cz * spec.spacing, spec.salt, RandomSpreadType.LINEAR);
                int mx = chunk.getMiddleBlockX();
                int mz = chunk.getMiddleBlockZ();
                if ((double) mx * mx + (double) mz * mz > (double) SCAN * SCAN) continue;
                cells++;
                if (spec.villageZone > 0 && near(new SpreadGrid(village.spacing, village.separation), village.salt, chunk, spec.villageZone)) continue;
                if (spec.outpostZone > 0 && near(new SpreadGrid(outpost.spacing, outpost.separation), outpost.salt, chunk, spec.outpostZone)) continue;
                if (nearVanilla(level, chunk)) continue;
                afterZones++;
                // the search may move the port up to 32 blocks (24 for the outposts), and vanilla reads the biome where it
                // ends up: a chunk counts when any lattice point of the search disc is a beach
                int reach = spec.kind == PortKind.NAVY_OUTPOST ? SiteSearch.radiusCap(SiteSearch.OUTPOST_REACH) : 32;
                boolean accepted = false;
                for (int dx = -reach; dx <= reach && !accepted; dx += 16) {
                    for (int dz = -reach; dz <= reach && !accepted; dz += 16) {
                        accepted = validBiome(seed, structures, mx + dx, seaSurface, mz + dz);
                    }
                }
                if (accepted) beach.add(new BlockPos(mx, seaSurface, mz));
            }
        }
        beach.sort(Comparator.comparingDouble(p -> (double) p.getX() * p.getX() + (double) p.getZ() * p.getZ()));
        return new Candidates(cells, afterZones, beach);
    }

    /** Whether a placement chunk of {@code grid} lies within {@code radius} chunks (a square, as vanilla) of {@code chunk}. */
    private static boolean near(SpreadGrid grid, int salt, ChunkPos chunk, int radius) {
        int minCell = Math.floorDiv(chunk.x - radius, grid.spacing());
        int maxCell = Math.floorDiv(chunk.x + radius, grid.spacing());
        int minCellZ = Math.floorDiv(chunk.z - radius, grid.spacing());
        int maxCellZ = Math.floorDiv(chunk.z + radius, grid.spacing());
        for (int x = minCell; x <= maxCell; x++) {
            for (int z = minCellZ; z <= maxCellZ; z++) {
                ChunkPos p = grid.potentialChunk(SEED, x * grid.spacing(), z * grid.spacing(), salt, RandomSpreadType.LINEAR);
                if (Math.abs(p.x - chunk.x) <= radius && Math.abs(p.z - chunk.z) <= radius) return true;
            }
        }
        return false;
    }

    /** Vanilla's villages (zone 6 chunks) and woodland mansions (10): their real placements. */
    private static boolean nearVanilla(ServerLevel level, ChunkPos chunk) {
        return nearVanilla(level, chunk, "villages", PortStructureData.VANILLA_VILLAGE_EXCLUSION_CHUNKS)
                || nearVanilla(level, chunk, "woodland_mansions", PortStructureData.MANSION_EXCLUSION_CHUNKS);
    }

    private static boolean nearVanilla(ServerLevel level, ChunkPos chunk, String set, int radius) {
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        var entry = registry.get(ResourceLocation.withDefaultNamespace(set));
        if (entry == null || !(entry.placement() instanceof RandomSpreadStructurePlacement spread)) return false;
        int spacing = spread.spacing();
        for (int x = Math.floorDiv(chunk.x - radius, spacing); x <= Math.floorDiv(chunk.x + radius, spacing); x++) {
            for (int z = Math.floorDiv(chunk.z - radius, spacing); z <= Math.floorDiv(chunk.z + radius, spacing); z++) {
                ChunkPos p = spread.getPotentialStructureChunk(SEED, x * spacing, z * spacing);
                if (Math.abs(p.x - chunk.x) <= radius && Math.abs(p.z - chunk.z) <= radius) return true;
            }
        }
        return false;
    }

    private static boolean validBiome(SeedTerrain seed, List<PortStructure> structures, int x, int y, int z) {
        Holder<Biome> biome = seed.biomes.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z), seed.random.sampler());
        for (Structure structure : structures) {
            if (structure.biomes().contains(biome)) return true;
        }
        return false;
    }

    private static String format(double v) {
        return com.richardsenger.piratesnships.core.text.Num.two(v);
    }
}
