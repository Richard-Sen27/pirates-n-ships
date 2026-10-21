package com.richardsenger.piratesnships.world.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.mob.captain.IslandCaptains;
import com.richardsenger.piratesnships.trade.market.PortKind;
import com.richardsenger.piratesnships.world.WorldConfig;
import com.richardsenger.piratesnships.world.island.TreasureChests;
import com.richardsenger.piratesnships.world.outpost.Garrison;
import com.richardsenger.piratesnships.world.port.Port;
import com.richardsenger.piratesnships.world.port.PortService;
import com.richardsenger.piratesnships.world.port.TreasureSite;
import com.richardsenger.piratesnships.world.village.HarbourTier;
import com.richardsenger.piratesnships.world.village.ShoreFacing;
import com.richardsenger.piratesnships.world.village.TownTier;
import com.richardsenger.piratesnships.world.village.VillageLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

import java.util.List;
import java.util.Optional;

/**
 * A port structure (design.md §10.1; WG1 for the seafarer village, generalised in WG2 for the pirate island, WG3 for the
 * navy outpost): a vanilla
 * jigsaw layout from {@code start_pool} with three things vanilla's {@code minecraft:jigsaw} cannot do.
 * <ol>
 *     <li><b>Faces the sea.</b> From the chunk's centre it probes the four directions for sea water at sea level
 *     ({@link ShoreFacing}) and rotates the start piece so that its −z side points at the water; the start piece's
 *     {@code shore_anchor} (local x, z on its sea edge) lands on the last land column ({@link ShoreAnchor}). No water
 *     within {@code max_distance_from_water} blocks, a candidate in the water, or ground more than
 *     {@code max_shore_height} above the sea: no structure. These values and the {@code enabled} toggle come from the
 *     config of the {@code port_kind} ({@link WorldConfig#placement}).</li>
 *     <li><b>Height.</b> The start piece's y 0 (paving or sand) sits {@code start_height} (1) above the sea surface,
 *     the topmost water block, which is {@code ChunkGenerator.getSeaLevel() - 1}; no heightmap projection. The pier or
 *     jetty hangs from it rigidly (deck level with the start piece, berths at the sea surface). Streets and paths are
 *     terrain matching (their y 0 on the surface row through vanilla's gravity processor); buildings and huts are
 *     rigid and are sunk by one block when they hang from a terrain-matching piece, so their foundation row replaces
 *     the surface row as well (art/README.md "Structures (ST1)").</li>
 *     <li><b>Port.</b> {@link #afterPlace} records the port of {@code port_kind} with the berths and treasure markers
 *     read from the pieces' templates, binds the harbor desks, buries the treasure chests and (navy outposts, WG3)
 *     places the garrison posts of the chunk being placed ({@link PortService}, {@link TreasureChests},
 *     {@link Garrison}); a pirate island places its named captain (BOS1, {@link IslandCaptains}).</li>
 *     <li><b>Room for ships (STR7).</b> Where the water at the pier's, jetty's or quay's end is shallower than the
 *     largest ship's draught plus {@code world.ports.berth_depth}, up to two extension sections from
 *     {@code extension_pool} are hung from its end ({@link PierExtensions}); {@link #afterPlace} deepens the sea floor
 *     round every berth ({@link BerthBasins}), and {@link #adjustBoundingBox} grows the box so those chunks are
 *     placed.</li>
 *     <li><b>Site and ground (STR10).</b> {@link #findGenerationPoint} scores points round the chunk's middle
 *     ({@link #search}, {@link SiteSearch}, {@link SiteScore}) and plans the best ones first. The ground is shaped in
 *     three layers that divide the work: the <b>beard</b> ({@code beard_thin}, island and outpost; vanilla's, before the
 *     pieces) smooths the slopes round the ground pieces; the <b>pads</b> ({@link Terraform}, in {@link #afterPlace}
 *     before the basins) fill every building's footprint down to the ground (reclaiming water at most
 *     {@code max_fill_depth} deep, which the plan's land rule then counts as land) and cut natural ground out of it; the
 *     <b>aprons</b> round each pad (one block level with the foundation, then {@code apron} rings stepping a block a ring)
 *     join the pad to the terrain the beard left, within {@code max_fill} and {@code max_cut}. Trails lay their own pads
 *     ({@link TrailBedProcessor}); the doors' approaches are cleared last ({@link DoorClearing}). A building keeps its
 *     street's row within {@code max_pad_step} of the ground at its door ({@link TrailLevels}). The harbour basin
 *     reaches in front of the pier ({@link BerthBasins#fronts}), one bowl sloping to the natural floor (STR16, {@link BasinProfile}).</li>
 *     <li><b>Town (STR11).</b> A structure with a {@code town} ({@link TownTier}, the seafarer village) plans a searched
 *     site whose score reaches {@code town_min_score} as a town first: deeper, wider, with the town's pools through
 *     {@link TownTier#lookup}; when the town keeps less than {@code town_min_share} of its pieces the site is planned
 *     as the village ({@link #plan}). STR10b: with {@code town_must_outgrow} the village is planned too and the town is
 *     kept only when it keeps at least as many pieces ({@link TownTier#outgrows}); a building swapped by
 *     {@link PlanRepair} comes from the town's pool through the same aliases.</li>
 *     <li><b>One lighthouse (STR12a).</b> The village's lighthouse hangs from the dock head's shore connector
 *     ({@link ShoreBuildings}): a land building for the plan (corners on land, a pad, never shifted off the quay), and
 *     {@link PlanRepair#oneLighthouse} keeps only the lighthouse nearest the shore anchor.</li>
 * </ol>
 * Terrain adaptation comes from the JSON; the village uses {@code none}, because vanilla's beardifier treats every
 * rigid piece alike and would raise land under the pier (see {@code VillageData}); the pirate island (STR2) and the navy
 * outpost (STR4) use {@code beard_thin} with their rigid chain from the start (jetty; quay, walls and towers) kept out of
 * the beard ({@link #rigidChain}, {@link #unbearded}), so only the ground pieces and the start shape the terrain.
 */
public final class PortStructure extends Structure {

    /**
     * {@code shore_anchor} and {@code port_kind} default to the seafarer village's values, so a WG1 datapack without
     * them still reads as before; datagen always writes them.
     */
    public static final MapCodec<PortStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool),
            Codec.intRange(0, 20).fieldOf("size").forGetter(s -> s.maxDepth),
            Codec.intRange(-16, 16).optionalFieldOf("start_height", 1).forGetter(s -> s.startHeight),
            Codec.intRange(1, 128).fieldOf("max_distance_from_center").forGetter(s -> s.maxDistanceFromCenter),
            ShoreAnchor.CODEC.optionalFieldOf("shore_anchor", ShoreAnchor.VILLAGE).forGetter(s -> s.shoreAnchor),
            PortKind.CODEC.optionalFieldOf("port_kind", PortKind.SEAFARER_VILLAGE).forGetter(s -> s.portKind),
            Codec.BOOL.optionalFieldOf("land_pieces_on_land", false).forGetter(s -> s.landPiecesOnLand),
            Codec.BOOL.optionalFieldOf("unbearded_start", false).forGetter(s -> s.unbeardedStart),
            StructureTemplatePool.CODEC.optionalFieldOf("extension_pool").forGetter(s -> s.extensionPool),
            TagKey.hashedCodec(Registries.BIOME).optionalFieldOf("cold_biomes").forGetter(s -> s.coldBiomes),
            Codec.BOOL.optionalFieldOf("cold", false).forGetter(s -> s.cold),
            TownTier.CODEC.optionalFieldOf("town").forGetter(s -> s.town)
    ).apply(i, PortStructure::new));

    /** Salt of the frequency roll (independent of the layout random); the port kind is mixed in. */
    private static final long FREQUENCY_SALT = 0x5EAFA2E4L;

    private final Holder<StructureTemplatePool> startPool;
    private final int maxDepth;
    private final int startHeight;
    private final int maxDistanceFromCenter;
    private final ShoreAnchor shoreAnchor;
    private final PortKind portKind;
    private final boolean landPiecesOnLand;
    private final boolean unbeardedStart;
    private final Optional<Holder<StructureTemplatePool>> extensionPool;
    private final Optional<TagKey<Biome>> coldBiomes;
    private final boolean cold;
    private final Optional<TownTier> town;
    private volatile boolean warnedUnconfigured;

    public PortStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool, int maxDepth, int startHeight,
                         int maxDistanceFromCenter, ShoreAnchor shoreAnchor, PortKind portKind, boolean landPiecesOnLand) {
        this(settings, startPool, maxDepth, startHeight, maxDistanceFromCenter, shoreAnchor, portKind, landPiecesOnLand, false);
    }

    public PortStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool, int maxDepth, int startHeight,
                         int maxDistanceFromCenter, ShoreAnchor shoreAnchor, PortKind portKind, boolean landPiecesOnLand,
                         boolean unbeardedStart) {
        this(settings, startPool, maxDepth, startHeight, maxDistanceFromCenter, shoreAnchor, portKind, landPiecesOnLand, unbeardedStart,
                Optional.empty());
    }

    public PortStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool, int maxDepth, int startHeight,
                         int maxDistanceFromCenter, ShoreAnchor shoreAnchor, PortKind portKind, boolean landPiecesOnLand,
                         boolean unbeardedStart, Optional<Holder<StructureTemplatePool>> extensionPool) {
        this(settings, startPool, maxDepth, startHeight, maxDistanceFromCenter, shoreAnchor, portKind, landPiecesOnLand, unbeardedStart,
                extensionPool, Optional.empty(), false);
    }

    public PortStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool, int maxDepth, int startHeight,
                         int maxDistanceFromCenter, ShoreAnchor shoreAnchor, PortKind portKind, boolean landPiecesOnLand,
                         boolean unbeardedStart, Optional<Holder<StructureTemplatePool>> extensionPool,
                         Optional<TagKey<Biome>> coldBiomes, boolean cold) {
        this(settings, startPool, maxDepth, startHeight, maxDistanceFromCenter, shoreAnchor, portKind, landPiecesOnLand, unbeardedStart,
                extensionPool, coldBiomes, cold, Optional.empty());
    }

    public PortStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool, int maxDepth, int startHeight,
                         int maxDistanceFromCenter, ShoreAnchor shoreAnchor, PortKind portKind, boolean landPiecesOnLand,
                         boolean unbeardedStart, Optional<Holder<StructureTemplatePool>> extensionPool,
                         Optional<TagKey<Biome>> coldBiomes, boolean cold, Optional<TownTier> town) {
        super(settings);
        this.town = town;
        this.coldBiomes = coldBiomes;
        this.cold = cold;
        this.extensionPool = extensionPool;
        this.startPool = startPool;
        this.maxDepth = maxDepth;
        this.startHeight = startHeight;
        this.maxDistanceFromCenter = maxDistanceFromCenter;
        this.shoreAnchor = shoreAnchor;
        this.portKind = portKind;
        this.landPiecesOnLand = landPiecesOnLand;
        this.unbeardedStart = unbeardedStart;
    }

    /** First free (non-solid, fluids ignored) height of a column: water there iff it is at most the sea surface. */
    @FunctionalInterface
    public interface Terrain {
        int firstFree(int x, int z);
    }

    public int maxDepth() {
        return maxDepth;
    }

    public int startHeight() {
        return startHeight;
    }

    public int maxDistanceFromCenter() {
        return maxDistanceFromCenter;
    }

    public ShoreAnchor shoreAnchor() {
        return shoreAnchor;
    }

    public PortKind portKind() {
        return portKind;
    }

    /** STR2: whether land pieces over open water are dropped after the jigsaw ({@link LandFilter}). */
    public boolean landPiecesOnLand() {
        return landPiecesOnLand;
    }

    /**
     * STR3: whether the start piece is kept out of the beard's reach as well ({@link #unbearded}): the village's dock
     * head stands on the shore at the sea surface, and the beard round it would raise the sea in front of the quay
     * under the pier. The island's camp keeps its beard (it widens the landing).
     */
    public boolean unbeardedStart() {
        return unbeardedStart;
    }

    public Holder<StructureTemplatePool> startPool() {
        return startPool;
    }

    /** STR7: the pool the pier's, jetty's or quay's extension sections come from ({@link PierExtensions}). */
    public Optional<Holder<StructureTemplatePool>> extensionPool() {
        return extensionPool;
    }

    /** STR8: the biomes that make a site cold (the start's, or the sea's in front of it); empty: no biome rule. */
    public Optional<TagKey<Biome>> coldBiomes() {
        return coldBiomes;
    }

    /**
     * STR8: whether this is a kind's cold-shore structure (its own structure set, {@code cold_frequency}): it generates
     * only where {@link #coldBiomes} says the site is cold, the kind's other structure only where it is not.
     */
    public boolean cold() {
        return cold;
    }

    /** STR11: the town tier ({@link TownTier}), or empty for a structure without towns. */
    public Optional<TownTier> town() {
        return town;
    }

    /** The salt of this kind's frequency roll; the village's is WG1's, so existing village worlds roll the same. */
    static long frequencySalt(PortKind kind) {
        return FREQUENCY_SALT ^ ((long) kind.ordinal() << 40);
    }

    /** STR8: the cold structure's roll is independent of the kind's other one (they share the grid). */
    static long frequencySalt(PortKind kind, boolean cold) {
        return cold ? frequencySalt(kind) ^ COLD_SALT : frequencySalt(kind);
    }

    private static final long COLD_SALT = 0xC01DC0A57L;

    /** How far out to sea from the shore edge the cold rule reads the sea's biome. */
    static final int COLD_SEA_PROBE = 16;

    /** STR8: sites the pier rule turned down (each chunk counted once), for the smoke test's log. */
    private static final java.util.Set<Long> REJECTED_SITES = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** This kind's enabled placement config, or empty: toggled off, or a kind without config yet (logged once). */
    private Optional<WorldConfig.PortPlacement> activePlacement() {
        Optional<WorldConfig.PortPlacement> placement = WorldConfig.placement(portKind);
        if (placement.isEmpty() && !warnedUnconfigured) {
            warnedUnconfigured = true;
            Constants.LOG.warn("Port structure of kind {} has no placement config yet and never generates", portKind.getSerializedName());
        }
        return placement.filter(p -> p.enabled().get());
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        Optional<WorldConfig.PortPlacement> placement = activePlacement();
        if (placement.isEmpty()) return Optional.empty();
        double frequency = cold ? placement.get().coldFrequency().get() : placement.get().frequency().get();
        if (frequency < 1.0) {
            WorldgenRandom roll = new WorldgenRandom(new LegacyRandomSource(0L));
            roll.setLargeFeatureSeed(context.seed() ^ frequencySalt(portKind, cold), context.chunkPos().x, context.chunkPos().z);
            if (roll.nextDouble() >= frequency) return Optional.empty();
        }
        ChunkGenerator generator = context.chunkGenerator();
        int seaSurface = generator.getSeaLevel() - 1;
        Terrain terrain = (x, z) -> generator.getFirstFreeHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG,
                context.heightAccessor(), context.randomState());
        BlockPos candidate = new BlockPos(context.chunkPos().getMiddleBlockX(), seaSurface, context.chunkPos().getMiddleBlockZ());
        if (!WorldConfig.SITE_SEARCH_ENABLED.get()) return plan(context, candidate, seaSurface, terrain, maxDepth);
        return search(context, candidate, seaSurface, terrain, maxDepth);
    }

    /**
     * STR10: the port of the chunk whose middle is {@code middle}, at the best point round it ({@link SiteSearch}): the
     * points within {@code world.structures.site_search.radius} (capped, {@link SiteSearch#radiusCap}) are scored on
     * {@code terrain}, the {@code candidates} best with at least {@code min_score} are planned best first, and the first
     * that keeps {@code min_port_share} ({@link #plan}) is the port; none when no point scores enough or none plans.
     * Checks the {@code enabled} toggle, not the frequency roll. GameTests call it with a terrain read from a function.
     */
    public Optional<GenerationStub> search(GenerationContext context, BlockPos middle, int seaSurface, Terrain terrain, int depth) {
        Optional<WorldConfig.PortPlacement> placement = activePlacement();
        if (placement.isEmpty()) return Optional.empty();
        return search(context, middle, seaSurface, terrain, depth, PortSeaReach.of(context));
    }

    /**
     * As {@link #search(GenerationContext, BlockPos, int, Terrain, int)} with WG8's sea check {@code openSea} (the game's
     * is {@link PortSeaReach#of}; GameTests pass one read from their terrain).
     */
    public Optional<GenerationStub> search(GenerationContext context, BlockPos middle, int seaSurface, Terrain terrain, int depth,
                                           SiteScore.OpenSea openSea) {
        Optional<WorldConfig.PortPlacement> placement = activePlacement();
        if (placement.isEmpty()) return Optional.empty();
        Terrain cached = SiteSearch.cached(terrain);
        // STR20: vanilla's surface lava lakes as the plan sees them, so a site with much lava is passed over; WG8: and a
        // side whose water does not reach the open sea scores nothing
        List<SiteCandidate> ranked = rankSites(placement.get(), middle, seaSurface, cached, SurfaceLava.predicted(context, cached),
                openSea);
        // WG7b: vanilla keeps a start only when its biome (read at the stub's position) is one of the structure's; the points
        // whose biome is not are left out first, so the best points that can be built are the ones planned
        List<SiteCandidate> inBiome = ranked.stream().filter(site -> validStartBiome(context, site.x(), seaSurface + STUB_RISE, site.z())).toList();
        List<SiteCandidate> best = SiteSearch.best(inBiome.isEmpty() ? ranked : inBiome, WorldConfig.SITE_SEARCH_MIN_SCORE.get(),
                WorldConfig.SITE_SEARCH_CANDIDATES.get());
        if (best.isEmpty()) {
            if (REJECTED_SITES.add(siteKey(context.chunkPos()))) {
                PortSeaReach reach = PortSeaReach.orNull(openSea);
                if (reach != null && reach.rejected() > 0) {
                    // WG8: the sides that faced natural water stood on water that does not reach the open sea
                    Constants.LOG.info("WG8: {}{} site at {} {} rejected: its best point scores {} (min_score {}), {} sides on water "
                                    + "that does not reach the open sea (last: {}) ({} sites rejected so far)",
                            portKind.getSerializedName(), cold ? " (cold)" : "", middle.getX(), middle.getZ(),
                            com.richardsenger.piratesnships.core.text.Num.two(ranked.isEmpty() ? 0 : ranked.get(0).score()),
                            com.richardsenger.piratesnships.core.text.Num.two(WorldConfig.SITE_SEARCH_MIN_SCORE.get()), reach.rejected(),
                            reach.lastRejection(), REJECTED_SITES.size());
                } else {
                    Constants.LOG.info("STR10: {}{} site at {} {} rejected: its best point scores {} (min_score {})", portKind.getSerializedName(),
                            cold ? " (cold)" : "", middle.getX(), middle.getZ(),
                            com.richardsenger.piratesnships.core.text.Num.two(ranked.isEmpty() ? 0 : ranked.get(0).score()),
                            com.richardsenger.piratesnships.core.text.Num.two(WorldConfig.SITE_SEARCH_MIN_SCORE.get()));
                }
            }
            return Optional.empty();
        }
        for (SiteCandidate site : best) {
            Optional<GenerationStub> stub = plan(context, new BlockPos(site.x(), seaSurface, site.z()), seaSurface, cached, depth, site,
                    openSea);
            if (stub.isPresent() && !validStartBiome(context, stub.get().position().getX(), stub.get().position().getY(),
                    stub.get().position().getZ())) {
                continue;
            }
            if (stub.isPresent()) return stub;
        }
        return Optional.empty();
    }

    /** Blocks the start of a port stands above the sea surface block (the stub's y, where vanilla reads the biome). */
    static final int STUB_RISE = 2;

    /**
     * WG7b: whether the generation's biome rule ({@code context.validBiome()}, vanilla's {@code biomes()::contains}) accepts
     * the biome at ({@code x}, {@code y}, {@code z}), the way vanilla checks a structure start at the stub's position.
     */
    private static boolean validStartBiome(GenerationContext context, int x, int y, int z) {
        var source = context.chunkGenerator().getBiomeSource();
        Holder<Biome> biome = source.getNoiseBiome(net.minecraft.core.QuartPos.fromBlock(x), net.minecraft.core.QuartPos.fromBlock(y),
                net.minecraft.core.QuartPos.fromBlock(z), context.randomState().sampler());
        return context.validBiome().test(biome);
    }

    /** STR10: every point round {@code middle} scored for this kind, best first (also {@code /pirates world site score}). */
    public List<SiteCandidate> rankSites(WorldConfig.PortPlacement config, BlockPos middle, int seaSurface, Terrain terrain) {
        return rankSites(config, middle, seaSurface, terrain, LavaRules.Lava.NONE, SiteScore.OpenSea.ANY);
    }

    /** As {@link #rankSites(WorldConfig.PortPlacement, BlockPos, int, Terrain)}; STR20: with the {@code lava} the score weighs. */
    public List<SiteCandidate> rankSites(WorldConfig.PortPlacement config, BlockPos middle, int seaSurface, Terrain terrain,
                                         LavaRules.Lava lava) {
        return rankSites(config, middle, seaSurface, terrain, lava, SiteScore.OpenSea.ANY);
    }

    /** As {@link #rankSites(WorldConfig.PortPlacement, BlockPos, int, Terrain)} with WG8's sea check. */
    public List<SiteCandidate> rankSites(WorldConfig.PortPlacement config, BlockPos middle, int seaSurface, Terrain terrain,
                                         SiteScore.OpenSea openSea) {
        return rankSites(config, middle, seaSurface, terrain, LavaRules.Lava.NONE, openSea);
    }

    /**
     * As {@link #rankSites(WorldConfig.PortPlacement, BlockPos, int, Terrain)}; STR20: with the {@code lava} the score
     * weighs; WG8: a side whose water fails {@code openSea} scores nothing.
     */
    public List<SiteCandidate> rankSites(WorldConfig.PortPlacement config, BlockPos middle, int seaSurface, Terrain terrain,
                                         LavaRules.Lava lava, SiteScore.OpenSea openSea) {
        // WG7b: the outpost's layout reaches 64 blocks in practice, though it may reach 96: its window is sized to that reach
        int reach = portKind == PortKind.NAVY_OUTPOST ? Math.min(maxDistanceFromCenter, SiteSearch.OUTPOST_REACH) : maxDistanceFromCenter;
        int radius = Math.min(WorldConfig.SITE_SEARCH_RADIUS.get(), SiteSearch.radiusCap(reach));
        return SiteSearch.rank(terrain, seaSurface, middle.getX(), middle.getZ(), radius, WorldConfig.SITE_SEARCH_STEP.get(),
                siteParams(config), lava, SurfaceLava.margin(), openSea);
    }

    /**
     * STR10: this kind's site rules: its shore limits, a run of sea as long as the pier (20), its extensions and the ship
     * clearance, the berth depth, and a footprint box behind the shore of {@code 3/8} of {@code max_distance_from_center}
     * either side and half of it inland.
     */
    public SiteScore.Params siteParams(WorldConfig.PortPlacement config) {
        int fillDepth = WorldConfig.TERRAFORM_ENABLED.get() ? WorldConfig.TERRAFORM_MAX_FILL_DEPTH.get() : 0;
        return new SiteScore.Params(config.maxDistanceFromWater().get(), config.maxShoreHeight().get(),
                PIER_LENGTH + SiteSearch.EXTENSION_REACH + WorldConfig.PORTS_SHIP_CLEARANCE.get(), WorldConfig.PORTS_BERTH_DEPTH.get(),
                maxDistanceFromCenter * 3 / 8, maxDistanceFromCenter / 2, fillDepth, openRun(), BerthBasins.depth(), basinCut());
    }

    /** STR17: the open run a dock head must face ({@code pier_sea_run}), or -1 with {@code natural_water_only} off. */
    static int openRun() {
        return WorldConfig.PORTS_NATURAL_WATER_ONLY.get() ? WorldConfig.PORTS_PIER_SEA_RUN.get() : -1;
    }

    /**
     * STR17: how far a natural floor may lie above the berths' floor ({@code max_basin_cut}); the same with the
     * terraforming off, so switching it off never turns a site down (the rule keeps harbours out of dry land and shelves,
     * the berths' depth stays the carve's and the pier extension's business).
     */
    static int basinCut() {
        return WorldConfig.TERRAFORM_MAX_BASIN_CUT.get();
    }

    /**
     * STR17: whether a planned side keeps its harbour in natural water: the run from its shore's last land column
     * ({@code edge}) toward {@code sea} is open ({@link NaturalWater#openRun}) and every berth of the plan lies over the
     * natural sea (water at the surface: a berth on the beach would be dug out of dry land; the berths at the dock head may
     * be shallow, the carve deepens them). Always with {@code natural_water_only} off.
     */
    static boolean inNaturalWater(List<StructurePiece> pieces, StructureTemplateManager templates, Terrain terrain, int seaSurface,
                                  BlockPos edge, Direction sea) {
        int run = openRun();
        if (run < 0) return true;
        int depth = BerthBasins.depth();
        int cut = basinCut();
        if (!NaturalWater.openRun(terrain, seaSurface, edge.getX(), edge.getZ(), sea, run, depth, cut)) return false;
        for (BerthBasins.Moored m : BerthBasins.berths(pieces, templates)) {
            BlockPos at = m.berth().pos();
            if (NaturalWater.waterRows(terrain.firstFree(at.getX(), at.getZ()), seaSurface) == 0) return false;
        }
        return true;
    }

    /** The village pier's length (its template is 20 long), the base of the sea run a site is scored on. */
    static final int PIER_LENGTH = 20;

    /** This kind's enabled placement config, or empty (for {@code /pirates world site score}). */
    public Optional<WorldConfig.PortPlacement> placementConfig() {
        return activePlacement();
    }

    /**
     * The layout for a port whose site is {@code candidate}, with the sea surface (topmost water block) at
     * {@code seaSurface} and the column heights from {@code terrain}. Checks the {@code enabled} toggle, but not the
     * frequency roll. GameTests call this with a terrain read from real blocks.
     */
    public Optional<GenerationStub> plan(GenerationContext context, BlockPos candidate, int seaSurface, Terrain terrain, int depth) {
        return plan(context, candidate, seaSurface, terrain, depth, null);
    }

    /** As {@link #plan(GenerationContext, BlockPos, int, Terrain, int)}; {@code site}: the search's point, for the log line. */
    public Optional<GenerationStub> plan(GenerationContext context, BlockPos candidate, int seaSurface, Terrain terrain, int depth,
                                         @org.jetbrains.annotations.Nullable SiteCandidate site) {
        return plan(context, candidate, seaSurface, terrain, depth, site, (PondRule.Water) null, PortSeaReach.of(context));
    }

    /**
     * As {@link #plan(GenerationContext, BlockPos, int, Terrain, int, SiteCandidate)}; STR20: {@code water} the plan's water
     * map ({@link PondRule.Water}), null for the generator's ({@link #noiseWater}). GameTests pass their own.
     */
    public Optional<GenerationStub> plan(GenerationContext context, BlockPos candidate, int seaSurface, Terrain terrain, int depth,
                                         @org.jetbrains.annotations.Nullable SiteCandidate site,
                                         @org.jetbrains.annotations.Nullable PondRule.Water water) {
        return plan(context, candidate, seaSurface, terrain, depth, site, water, PortSeaReach.of(context));
    }

    /** As {@link #plan(GenerationContext, BlockPos, int, Terrain, int, SiteCandidate)} with WG8's sea check {@code openSea}. */
    public Optional<GenerationStub> plan(GenerationContext context, BlockPos candidate, int seaSurface, Terrain terrain, int depth,
                                         @org.jetbrains.annotations.Nullable SiteCandidate site, SiteScore.OpenSea openSea) {
        return plan(context, candidate, seaSurface, terrain, depth, site, null, openSea);
    }

    /**
     * The plan with every rule's input: STR20's water map {@code water} ({@link PondRule.Water}, null for the generator's,
     * {@link #noiseWater}) and WG8's sea check {@code openSea} ({@link PortSeaReach#of} in the game, a side whose water
     * fails it is not planned).
     */
    public Optional<GenerationStub> plan(GenerationContext context, BlockPos candidate, int seaSurface, Terrain terrain, int depth,
                                         @org.jetbrains.annotations.Nullable SiteCandidate site,
                                         @org.jetbrains.annotations.Nullable PondRule.Water water, SiteScore.OpenSea openSea) {
        if (water == null) water = noiseWater(context, terrain);
        Optional<WorldConfig.PortPlacement> placement = activePlacement();
        if (placement.isEmpty()) return Optional.empty();
        WorldConfig.PortPlacement config = placement.get();
        // STR11: a good site is planned as a town first (TownTier); a town that keeps too little gives way to the village
        Planned village = null;
        if (town.isPresent() && site != null && WorldConfig.SEAFARER_VILLAGE_TOWNS.get()
                && TownTier.eligible(site.score(), WorldConfig.SEAFARER_VILLAGE_TOWN_MIN_SCORE.get())) {
            // the town's reach shrinks with the site's offset from the chunk's middle, so it stays in vanilla's window
            TownTier tier = town.get().within(SiteSearch.radiusCap(0) - Math.max(Math.abs(site.dx()), Math.abs(site.dz())));
            Planned asTown = planTier(context, candidate, seaSurface, terrain, tier.size(), site, config, tier, water, openSea);
            if (asTown != null) {
                // STR10b: the town is kept only when it keeps at least as many pieces as the village on the same site
                boolean mustOutgrow = WorldConfig.SEAFARER_VILLAGE_TOWN_MUST_OUTGROW.get();
                if (mustOutgrow) village = planTier(context, candidate, seaSurface, terrain, depth, site, config, null, water, openSea);
                if (village == null || TownTier.outgrows(asTown.kept(), village.kept(), mustOutgrow)) {
                    return Optional.of(finish(context, asTown, site, true));
                }
                Constants.LOG.debug("STR10b: {} site at {} {}: the town keeps {} pieces, the village {}, planned as a village",
                        portKind.getSerializedName(), candidate.getX(), candidate.getZ(), asTown.kept(), village.kept());
                return Optional.of(finish(context, village, site, false));
            }
        }
        if (village == null) village = planTier(context, candidate, seaSurface, terrain, depth, site, config, null, water, openSea);
        return village == null ? Optional.empty() : Optional.of(finish(context, village, site, false));
    }

    /** One tier's accepted plan: its stub and its report (null for a plan without one). */
    private record Planned(GenerationStub stub, @org.jetbrains.annotations.Nullable PlanReport report) {

        int kept() {
            return report == null ? 0 : report.kept;
        }
    }

    /** Publishes and logs the chosen plan's report (each chunk once) and returns its stub. */
    private GenerationStub finish(GenerationContext context, Planned planned, @org.jetbrains.annotations.Nullable SiteCandidate site,
                                  boolean asTown) {
        PlanReport report = planned.report();
        if (report != null) {
            report.site = site;
            report.town = asTown;
            report.publish();
            if (LOGGED_SITES.add(siteKey(context.chunkPos()))) Constants.LOG.info(report.line());
        }
        return planned.stub();
    }

    /**
     * The plan of one tier: the village's ({@code tier} null: the start pool as it is, {@code max_distance_from_center},
     * {@code min_port_share}) or the town's ({@link TownTier}: its aliases, reach and {@code town_min_share}; nothing is
     * logged when it falls short, the village is planned next); null when no side keeps enough. Nothing is published:
     * {@link #finish} does that for the plan chosen.
     */
    @org.jetbrains.annotations.Nullable
    private Planned planTier(GenerationContext context, BlockPos candidate, int seaSurface, Terrain terrain, int depth,
                             @org.jetbrains.annotations.Nullable SiteCandidate site, WorldConfig.PortPlacement config,
                             @org.jetbrains.annotations.Nullable TownTier tier, PondRule.Water water, SiteScore.OpenSea openSea) {
        int cx = candidate.getX();
        int cz = candidate.getZ();
        List<ShoreFacing.Shore> shores = ShoreFacing.ranked((dx, dz) -> terrain.firstFree(cx + dx, cz + dz) <= seaSurface,
                config.shoreProbeBlocks().get(), config.maxDistanceFromWater().get());
        if (shores.isEmpty()) return null;
        boolean piersInWater = WorldConfig.STRUCTURE_PIERS_END_IN_WATER.get();
        // STR9: a side where most of the port would be dropped (a spit with a lagoon behind it) gives way to the next
        boolean resite = WorldConfig.STRUCTURE_RESITE_PIECES.get();
        double minShare = tier != null ? WorldConfig.SEAFARER_VILLAGE_TOWN_MIN_SHARE.get()
                : resite ? WorldConfig.STRUCTURE_MIN_PORT_SHARE.get() : 0.0;
        boolean pierRejected = false;
        boolean shelf = false;
        boolean closed = false;
        PlanReport small = null;
        // STR8: the best side first (WG1's choice); a side whose pier would not stand in the sea gives way to the next
        for (ShoreFacing.Shore shore : piersInWater || resite ? shores : shores.subList(0, 1)) {
            Facing result = planFacing(context, candidate, seaSurface, terrain, depth, config, shore, piersInWater, tier, water,
                    openSea);
            if (result.stub() != null) {
                PlanReport report = result.report();
                if (report == null || report.kept >= minShare * report.planned) return new Planned(result.stub(), report);
                if (small == null || report.kept > small.kept) small = report;
                continue;
            }
            pierRejected |= result.pierRejected();
            shelf |= result.shelf();
            closed |= result.closed();
            if (result.stop()) break;
        }
        if (tier != null) {
            if (small != null) Constants.LOG.debug("STR11: {} site at {} {}: the town keeps {} of {} pieces, planned as a village",
                    portKind.getSerializedName(), cx, cz, small.kept, small.planned);
            return null;
        }
        if (small != null && REJECTED_SITES.add(siteKey(context.chunkPos()))) {
            Constants.LOG.info("STR9: {}{} site at {} {} rejected: its best side keeps {} of {} pieces ({} sites rejected so far)",
                    portKind.getSerializedName(), cold ? " (cold)" : "", cx, cz, small.kept, small.planned, REJECTED_SITES.size());
        } else if (pierRejected && REJECTED_SITES.add(siteKey(context.chunkPos()))) {
            Constants.LOG.info("STR8: {}{} site at {} {} rejected: no side puts its pier over the sea ({} sites rejected so far)",
                    portKind.getSerializedName(), cold ? " (cold)" : "", cx, cz, REJECTED_SITES.size());
        } else if (shelf && REJECTED_SITES.add(siteKey(context.chunkPos()))) {
            Constants.LOG.info("STR17: {}{} site at {} {} rejected: no side faces open natural water ({} sites rejected so far)",
                    portKind.getSerializedName(), cold ? " (cold)" : "", cx, cz, REJECTED_SITES.size());
        } else if (closed && REJECTED_SITES.add(siteKey(context.chunkPos()))) {
            PortSeaReach reach = PortSeaReach.orNull(openSea);
            Constants.LOG.info("WG8: {}{} site at {} {} rejected: no side faces water that reaches the open sea (last: {}) ({} sites "
                            + "rejected so far)", portKind.getSerializedName(), cold ? " (cold)" : "", cx, cz,
                    reach == null ? "-" : reach.lastRejection(), REJECTED_SITES.size());
        }
        return null;
    }

    private long siteKey(ChunkPos chunk) {
        return chunk.toLong() * 8 + portKind.ordinal() * 2L + (cold ? 1 : 0);
    }

    /** STR9: sites whose plan report was logged (each chunk once). */
    private static final java.util.Set<Long> LOGGED_SITES = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** The outcome of planning one side: the stub, or why not (the pier on land; {@code stop}: no other side is tried). */
    private record Facing(@org.jetbrains.annotations.Nullable GenerationStub stub, boolean pierRejected, boolean stop,
                          @org.jetbrains.annotations.Nullable PlanReport report, boolean shelf, boolean closed) {
        Facing(@org.jetbrains.annotations.Nullable GenerationStub stub, boolean pierRejected, boolean stop) {
            this(stub, pierRejected, stop, null, false, false);
        }

        Facing(@org.jetbrains.annotations.Nullable GenerationStub stub, boolean pierRejected, boolean stop,
               @org.jetbrains.annotations.Nullable PlanReport report) {
            this(stub, pierRejected, stop, report, false, false);
        }

        /** STR17: the side's harbour would not lie in natural water. */
        static Facing onShelf() {
            return new Facing(null, false, false, null, true, false);
        }

        /** WG8: the side's water does not reach the open sea. */
        static Facing onClosedWater() {
            return new Facing(null, false, false, null, false, true);
        }
    }

    private Facing planFacing(GenerationContext context, BlockPos candidate, int seaSurface, Terrain terrain, int depth,
                              WorldConfig.PortPlacement config, ShoreFacing.Shore shore, boolean piersInWater,
                              @org.jetbrains.annotations.Nullable TownTier tier, PondRule.Water water, SiteScore.OpenSea openSea) {
        Direction sea = shore.sea();
        Rotation rotation = ShoreFacing.rotationFacing(sea);
        BlockPos edge = VillageLayout.seaEdge(candidate, sea, shore.distance());
        BlockPos probe = shoreAnchor.groundProbe(edge, sea);
        int ground = terrain.firstFree(probe.getX(), probe.getZ()) - 1;
        if (ground - seaSurface > config.maxShoreHeight().get()) return new Facing(null, false, false);
        // STR17: the dock head faces pier_sea_run blocks of open natural water, or the side is not planned
        int run = openRun();
        if (run >= 0 && !NaturalWater.openRun(terrain, seaSurface, edge.getX(), edge.getZ(), sea, run, BerthBasins.depth(), basinCut())) {
            return Facing.onShelf();
        }
        // WG8: and its water connects to the open sea, at the point the site search checked for this side
        int[] berth = SiteScore.berthPoint(edge.getX(), edge.getZ(), sea, siteParams(config).seaRun());
        if (!openSea.reaches(berth[0], berth[1])) return Facing.onClosedWater();

        BlockPos origin = shoreAnchor.startOrigin(edge, rotation);
        // addPieces puts the start piece's y 0 at pos.y - groundLevelDelta (1 for single pool elements)
        BlockPos start = new BlockPos(origin.getX(), seaSurface + startHeight + 1, origin.getZ());
        GenerationContext rotated = new GenerationContext(context.registryAccess(), context.chunkGenerator(), context.biomeSource(),
                context.randomState(), context.structureTemplateManager(),
                VillageLayout.randomForRotation(context.seed(), context.chunkPos(), rotation),
                context.seed(), context.chunkPos(), context.heightAccessor(), context.validBiome());
        // STR11: a town draws from the town's pools (TownTier's aliases) and reaches farther
        Optional<GenerationStub> stub = JigsawPlacement.addPieces(rotated, startPool, Optional.empty(), depth, start, false,
                Optional.empty(), tier == null ? maxDistanceFromCenter : tier.maxDistanceFromCenter(),
                tier == null ? PoolAliasLookup.EMPTY : tier.lookup(), DimensionPadding.ZERO, LiquidSettings.APPLY_WATERLOGGING);
        if (stub.isEmpty()) return new Facing(null, false, false);
        // STR8: the cold shores have their own structure; the biome is read where vanilla reads it (the stub's position)
        // and out at sea in front of the shore, before the jigsaw runs
        if (coldBiomes.isPresent() && isCold(context, stub.get().position(), edge.relative(sea, COLD_SEA_PROBE), seaSurface) != cold) {
            return new Facing(null, false, true);
        }
        List<StructurePiece> pieces = new java.util.ArrayList<>(stub.get().getPiecesBuilder().build().pieces());
        StructureTemplateManager templates = context.structureTemplateManager();
        if (piersInWater && !PierExtensions.endsInWater(pieces, templates, terrain, seaSurface)) return new Facing(null, true, false);
        PlanReport report = new PlanReport(portKind, candidate.getX(), candidate.getZ());
        report.planned = pieces.size();
        List<StructurePiece> placed = arrange(context, pieces, seaSurface, terrain, report,
                tier == null ? PoolAliasLookup.EMPTY : tier.lookup(), tier != null, water);
        // STR17: and every berth (the extensions' too) lies over the natural sea
        if (!inNaturalWater(placed, templates, terrain, seaSurface, edge, sea)) return Facing.onShelf();
        BlockPos at = stub.get().position();
        return new Facing(new GenerationStub(at, builder -> placed.forEach(builder::addPiece)), false, false, report);
    }

    /**
     * STR8: whether the site is cold: the biome at the stub's position (where vanilla checks the structure's biomes) or
     * out at sea in front of the shore is in {@link #coldBiomes}.
     */
    private boolean isCold(GenerationContext context, BlockPos at, BlockPos seaward, int seaSurface) {
        TagKey<Biome> tag = coldBiomes.orElseThrow();
        var sampler = context.randomState().sampler();
        var source = context.chunkGenerator().getBiomeSource();
        Holder<Biome> here = source.getNoiseBiome(net.minecraft.core.QuartPos.fromBlock(at.getX()),
                net.minecraft.core.QuartPos.fromBlock(at.getY()), net.minecraft.core.QuartPos.fromBlock(at.getZ()), sampler);
        Holder<Biome> sea = source.getNoiseBiome(net.minecraft.core.QuartPos.fromBlock(seaward.getX()),
                net.minecraft.core.QuartPos.fromBlock(seaSurface), net.minecraft.core.QuartPos.fromBlock(seaward.getZ()), sampler);
        return here.is(tag) || sea.is(tag);
    }

    /**
     * The jigsaw's pieces made into the port (in order): land pieces off the water ({@link LandFilter}, re-sited first
     * since STR9: {@link PlanRepair}), wall runs ended on land ({@link WallRuns}), buildings sunk onto the surface row,
     * trails levelled ({@link TrailLevels}; a trail too far off its ground swapped for a straight before it is dropped),
     * the rigid chain out of the beard's reach, the pier extended (STR7). {@code report} gets the counts.
     */
    private List<StructurePiece> arrange(GenerationContext context, List<StructurePiece> pieces, int seaSurface, Terrain terrain,
                                         PlanReport report, PoolAliasLookup aliases, boolean town, PondRule.Water pondWater) {
        StructureTemplateManager templates = context.structureTemplateManager();
        net.minecraft.core.HolderGetter<StructureTemplatePool> pools = context.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);
        List<LandFilter.Node> nodes = landNodes(pieces);
        LandFilter.Water water = (x, z) -> terrain.firstFree(x, z) <= seaSurface;
        boolean resite = WorldConfig.STRUCTURE_RESITE_PIECES.get();
        // STR10: water a pad can reclaim (at most max_fill_depth deep) counts as land for the land pieces
        int fillDepth = WorldConfig.TERRAFORM_ENABLED.get() ? WorldConfig.TERRAFORM_MAX_FILL_DEPTH.get() : 0;
        LandFilter.Water landWater = fillDepth == 0 ? water : (x, z) -> terrain.firstFree(x, z) <= seaSurface - fillDepth;
        // STR10b: a swapped building comes from the pool the jigsaw drew from (a town's through its aliases)
        PlanRepair.Env env = new PlanRepair.Env(templates, pools, landWater, aliases);
        boolean[] keep = filled(pieces.size());
        PlanReport.Reason[] why = new PlanReport.Reason[pieces.size()];
        if (landPiecesOnLand) PlanRepair.land(pieces, nodes, keep, why, env, resite, report);
        // STR12a: a shore building reclaims no water (its pad leaves the harbour to the berths), so it needs real land
        if (landPiecesOnLand) PlanRepair.shoreOnLand(pieces, nodes, keep, why, water);
        // STR20: a village's streets end before water they would cross (a lake, a river, the harbour's shallows) and its
        // buildings keep out of lakes; ponds under them are filled (below)
        StreetWater streetWater = portKind == PortKind.SEAFARER_VILLAGE ? StreetWater.configured(pondWater, seaSurface) : null;
        if (streetWater != null) {
            // the shallow sea a street crosses behind the harbour is reclaimed under it, never before a berth or a pier
            List<com.richardsenger.piratesnships.world.port.ShipSpot.Rect> harbour = new java.util.ArrayList<>(
                    BerthBasins.basins(pieces, templates, WorldConfig.PORTS_SHIP_CLEARANCE.get()));
            harbour.addAll(BerthBasins.fronts(pieces, templates, WorldConfig.PORTS_SHIP_CLEARANCE.get()));
            streetWater.reclaiming(terrain, fillDepth, harbour, WorldConfig.PORTS_BASIN_SLOPE.get());
            streetWater.cut(pieces, nodes, keep, why, env, resite, report);
        }
        boolean[] chain = rigidChain(pieces, nodes);
        if (landPiecesOnLand) {
            for (WallRuns.Closure closure : WallRuns.closeOnLand(pieces, nodes, keep, chain, water, templates, pools, resite)) {
                for (int wall : closure.walls()) why[wall] = PlanReport.Reason.WALL;
            }
            for (int i = 1; i < pieces.size(); i++) {
                if (!keep[i] && why[i] == null) why[i] = PlanReport.Reason.CHILD;
            }
        }
        for (int i = 1; i < pieces.size(); i++) {
            if (keep[i] && sinksIntoTerrain(pieces.get(i))) pieces.get(i).move(0, -1, 0);
        }
        if (WorldConfig.STRUCTURE_LEVEL_TRAILS.get()) {
            // STR13: the levelling may add stair pieces at the trails' open ends
            Levelled levelled = level(context, pieces, nodes, keep, why, env, resite, landPiecesOnLand, report);
            keep = levelled.keep();
            why = levelled.why();
            chain = java.util.Arrays.copyOf(chain, pieces.size());
        }
        // STR10: the pads need every building on its own ground; the levelling can close the vertical gap the jigsaw left
        // between two buildings one above the other
        if (WorldConfig.TERRAFORM_ENABLED.get()) dropOverlaps(pieces, nodes, keep, why);
        // STR12a: one lighthouse, the one nearest the sea
        BlockPos anchor = anchorOf(pieces.get(0));
        if (anchor != null) PlanRepair.oneLighthouse(pieces, nodes, keep, why, anchor.getX(), anchor.getZ());
        // STR15: the harbour front first (quays on both sides of the dock head, piers, a mole, buildings), then the
        // lighthouse, whose shore path or mole starts at the far end of the east quays
        List<Integer> eastPieces = List.of();
        List<StructureTemplate.StructureBlockInfo> eastEnds = List.of();
        if (portKind == PortKind.SEAFARER_VILLAGE) {
            LighthousePlanner.Env lightEnv = lighthouseEnv(context, seaSurface, terrain, water, templates, pools);
            if (WorldConfig.HARBOUR_ENABLED.get()) {
                // the jigsaw's tower stays by the quay when the roll says so (the east quays start beyond it); else the
                // lighthouse planner moves it and the quays may take its place
                boolean passTower = LighthouseSites.roll(lightEnv.seed(), lightEnv.weights()) == LighthouseSites.Placement.QUAY;
                int tower = LighthousePlanner.jigsawTower(pieces, keep);
                int before = pieces.size();
                HarbourPlanner.Applied harbour = HarbourPlanner.apply(pieces, nodes, keep, why,
                        harbourEnv(context, seaSurface, terrain, water, landWater, templates, pools, town, pieces.get(0),
                                passTower ? -1 : tower, passTower));
                keep = harbour.keep();
                why = harbour.why();
                chain = java.util.Arrays.copyOf(chain, pieces.size());
                report.planned += pieces.size() - before;
                report.harbour = harbour.result();
                eastPieces = harbour.eastPieces();
                eastEnds = harbour.eastEnds();
            }
            // STR12c: the lighthouse where its roll puts it (by the quay, along a shore path, on a mole, on a headland);
            // STR15: from the far end of the east quays, and where its tower does not fit beyond them the quays are cut
            // back a piece at a time (with what hangs from it), down to the dock head's own connector
            int before = pieces.size();
            LighthousePlanner.Applied lit = null;
            for (int k = eastEnds.size(); k >= 0; k--) {
                if (k < eastEnds.size()) dropFrom(nodes, keep, why, eastPieces.get(k));
                lit = LighthousePlanner.apply(pieces, nodes, keep, why, lightEnv, k > 0 ? eastEnds.get(k - 1) : null);
                if (lit.result() != null) break;
            }
            keep = lit.keep();
            why = lit.why();
            chain = java.util.Arrays.copyOf(chain, pieces.size());
            report.planned += pieces.size() - before;
            report.lighthouseSite = lit.result();
            if (report.harbour != null && eastEnds.size() > 0) {
                int cut = 0;
                for (int index : eastPieces) if (!keep[index] && !HarbourPlanner.END.equals(ShoreBuildings.name(pieces.get(index)))) cut++;
                if (cut > 0) report.harbour = report.harbour.cutBack(cut);
            }
        }
        // STR20: every street ending at the village's edge fades into a dirt path and ends at a road end
        if (streetWater != null && WorldConfig.ROADS_ROAD_ENDS.get()) {
            int before = pieces.size();
            ChunkPos chunk = context.chunkPos();
            RoadEnds.Applied roads = RoadEnds.apply(pieces, nodes, keep, why, new RoadEnds.Env(templates, pools,
                    streetWater::wet, (x, z) -> surfaceRow(context, x, z), WorldConfig.ROADS_FADE_BLOCKS.get(),
                    LighthouseSites.seed(context.seed(), chunk.x, chunk.z), chunk.getMiddleBlockX(), chunk.getMiddleBlockZ()));
            keep = roads.keep();
            why = roads.why();
            chain = java.util.Arrays.copyOf(chain, pieces.size());
            report.planned += pieces.size() - before;
            report.roadEnds = roads.ends();
        }
        List<StructurePiece> placed = new java.util.ArrayList<>(pieces.size());
        for (int i = 0; i < pieces.size(); i++) {
            StructurePiece piece = pieces.get(i);
            if (!keep[i]) continue;
            // the rigid chain from the start (STR4: quay, walls, towers; jetty; pier) and, with unbearded_start
            // (STR3), the start itself; unbearded_start also drops the rigid junctions' beard. STR12a: and a shore building
            // beside the start (the beard round the lighthouse raised the shallows beside the pier; its pad shapes its ground)
            boolean shore = unbeardedStart && ShoreBuildings.isShoreBuilding(piece);
            if ((chain[i] || (i == 0 && unbeardedStart) || shore) && piece instanceof PoolElementStructurePiece p
                    && p.getGroundLevelDelta() != UNBEARDED_GROUND_LEVEL_DELTA) {
                piece = unbearded(p, templates, !unbeardedStart);
            }
            placed.add(piece);
        }
        account(report, pieces, nodes, keep, why, water);
        report.kept = placed.size();
        // STR20: the ponds under the kept streets and buildings, filled right after the start (before the trail beds)
        if (streetWater != null) {
            List<GroundFillPiece> ponds = streetWater.ponds(pieces, keep);
            placed.addAll(Math.min(1, placed.size()), ponds);
            report.ponds = ponds.size();
        }
        // STR7: the pier, jetty or quay grows where the water at its end is shallow
        if (extensionPool.isPresent() && WorldConfig.PORTS_PIER_EXTENSION.get()) {
            placed.addAll(PierExtensions.extend(templates, extensionPool.get(), placed, terrain, seaSurface, BerthBasins.depth()));
        }
        return placed;
    }

    /**
     * STR12c: what {@link LighthousePlanner} reads: the real sea ({@code water}), the plan's heights for a headland, the
     * levelling's surface rows for a shore path, the village's roll seed (the world seed and the chunk), the cold shore,
     * {@code world.structures.seafarer_village.lighthouse.*} and the reference window round the chunk's middle.
     */
    private LighthousePlanner.Env lighthouseEnv(GenerationContext context, int seaSurface, Terrain terrain, LandFilter.Water water,
                                                StructureTemplateManager templates,
                                                net.minecraft.core.HolderGetter<StructureTemplatePool> pools) {
        LighthouseSites.Weights weights = new LighthouseSites.Weights(WorldConfig.LIGHTHOUSE_QUAY_WEIGHT.get(),
                WorldConfig.LIGHTHOUSE_SHORE_WEIGHT.get(), WorldConfig.LIGHTHOUSE_MOLE_WEIGHT.get(), WorldConfig.LIGHTHOUSE_HEADLAND_WEIGHT.get(),
                WorldConfig.LIGHTHOUSE_STONE_WEIGHT.get(), WorldConfig.LIGHTHOUSE_STONE_COLD_WEIGHT.get());
        Terrain heights = SiteSearch.cached(terrain);
        ChunkPos chunk = context.chunkPos();
        return new LighthousePlanner.Env(templates, pools, water, heights::firstFree, (x, z) -> surfaceRow(context, x, z), seaSurface,
                LighthouseSites.seed(context.seed(), chunk.x, chunk.z), cold, weights, WorldConfig.LIGHTHOUSE_HEADLAND_SEARCH.get(),
                WorldConfig.LIGHTHOUSE_HEADLAND_MIN_RISE.get(), WorldConfig.STRUCTURE_MAX_TRAIL_STEP_ROWS.get(),
                chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), SiteSearch.radiusCap(0) - LighthouseSites.HALF - 1);
    }

    /**
     * STR15: what {@link HarbourPlanner} reads: the tier ({@link HarbourTier}) from the plan's tier and the shore's straight
     * run past the dock head ({@link SiteScore#shoreRun}), the real and the reclaimable sea, the plan's heights,
     * {@code world.structures.seafarer_village.harbour.*}, STR17's natural-water rule and the reference window.
     */
    private HarbourPlanner.Env harbourEnv(GenerationContext context, int seaSurface, Terrain terrain, LandFilter.Water water,
                                          LandFilter.Water landWater, StructureTemplateManager templates,
                                          net.minecraft.core.HolderGetter<StructureTemplatePool> pools, boolean town, StructurePiece start,
                                          int ignore, boolean passTower) {
        ChunkPos chunk = context.chunkPos();
        long seed = LighthouseSites.seed(context.seed(), chunk.x, chunk.z);
        Terrain heights = SiteSearch.cached(terrain);
        int shoreRun = 0;
        BlockPos anchor = anchorOf(start);
        if (anchor != null && start instanceof PoolElementStructurePiece p) {
            shoreRun = SiteScore.shoreRun(heights, seaSurface, anchor.getX(), anchor.getZ(), p.getRotation().rotate(Direction.NORTH),
                    HARBOUR_SHORE_REACH);
        }
        HarbourTier.Params params = new HarbourTier.Params(WorldConfig.HARBOUR_VILLAGE_QUAY_CHANCE.get(),
                WorldConfig.HARBOUR_VILLAGE_JETTY_CHANCE.get(), WorldConfig.HARBOUR_TOWN_MIN_RUNS.get(), WorldConfig.HARBOUR_TOWN_MAX_RUNS.get(),
                WorldConfig.HARBOUR_TOWN_MIN_PIERS.get(), WorldConfig.HARBOUR_TOWN_MAX_PIERS.get(), WorldConfig.HARBOUR_TOWN_MIN_SEA_RUN.get(),
                WorldConfig.HARBOUR_TOWN_MOLE.get(), WorldConfig.HARBOUR_TOWN_BUILDINGS.get());
        HarbourTier tier = HarbourTier.of(seed, town, shoreRun, params);
        return new HarbourPlanner.Env(templates, pools, water, landWater, heights::firstFree, seaSurface, seed, tier,
                WorldConfig.HARBOUR_MAX_QUAY_DEPTH.get(), WorldConfig.HARBOUR_PIER_SPACING.get(), WorldConfig.TERRAFORM_MAX_CUT.get(),
                openRun(), BerthBasins.depth(), basinCut(), WorldConfig.PORTS_SHIP_CLEARANCE.get(), chunk.getMiddleBlockX(),
                chunk.getMiddleBlockZ(), ignore, passTower);
    }

    /**
     * STR15: drops piece {@code first} of the plan and every piece hanging from it (the quays cut back for the
     * lighthouse's way), as the lighthouse's room ({@link PlanReport.Reason#LIGHTHOUSE}).
     */
    static void dropFrom(List<LandFilter.Node> nodes, boolean[] keep, PlanReport.Reason[] why, int first) {
        boolean[] gone = new boolean[keep.length];
        gone[first] = true;
        for (int j = first + 1; j < keep.length; j++) {
            int p = nodes.get(j).parent();
            if (p >= 0 && p < j && gone[p]) gone[j] = true;
        }
        for (int j = first; j < keep.length; j++) {
            if (gone[j] && keep[j]) {
                keep[j] = false;
                why[j] = PlanReport.Reason.LIGHTHOUSE;
            }
        }
    }

    /** STR15: how far along the shore either way the straight run is measured. */
    static final int HARBOUR_SHORE_REACH = 48;

    /**
     * STR12a: the column of the start piece's shore anchor (its sea edge's anchor, {@link ShoreAnchor}) in the world, or
     * null when the start is not a pool piece. Templates rotate about their origin.
     */
    @org.jetbrains.annotations.Nullable
    public BlockPos anchorOf(StructurePiece start) {
        if (!(start instanceof PoolElementStructurePiece p)) return null;
        return p.getPosition().offset(new BlockPos(shoreAnchor.x(), 0, shoreAnchor.z()).rotate(p.getRotation()));
    }

    /**
     * STR9: counts every dropped piece in {@code report}: by its own reason, or as a child of the reason its nearest
     * dropped (or re-sited) ancestor had.
     */
    static void account(PlanReport report, List<StructurePiece> pieces, List<LandFilter.Node> nodes, boolean[] keep,
                        PlanReport.Reason[] why, LandFilter.Water water) {
        for (int i = 1; i < keep.length; i++) {
            if (keep[i]) continue;
            PlanReport.Reason reason = why[i] == null ? PlanReport.Reason.CHILD : why[i];
            if (reason != PlanReport.Reason.CHILD) {
                report.drop(reason);
                int below = 0;
                boolean[] under = new boolean[keep.length];
                under[i] = true;
                for (int j = i + 1; j < keep.length; j++) {
                    int p = nodes.get(j).parent();
                    if (p >= 0 && p < j && under[p]) {
                        under[j] = true;
                        below++;
                    }
                }
                StructurePiece piece = pieces.get(i);
                String name = piece instanceof PoolElementStructurePiece pe ? StructureLayout.templateName(pe.getElement().toString()) : "?";
                int depth = 0;
                for (int a = nodes.get(i).parent(); a > 0 && depth < 50; a = nodes.get(a).parent()) depth++;
                report.roots.add(reason + " " + name + " depth " + depth + " wet " + LandFilter.wetSamples(piece.getBoundingBox(), water)
                        + (LandFilter.overWaterCentre(piece.getBoundingBox(), water) ? " centre" : "") + " below " + below);
                continue;
            }
            PlanReport.Reason root = PlanReport.Reason.LAND;
            for (int a = nodes.get(i).parent(); a >= 0; a = a < nodes.size() && nodes.get(a).parent() < a ? nodes.get(a).parent() : -1) {
                if (why[a] != null && why[a] != PlanReport.Reason.CHILD) {
                    root = why[a];
                    break;
                }
            }
            report.child(root);
        }
    }

    /**
     * STR10: drops every building or decoration (a rigid piece on a trail) whose box overlaps an earlier kept rigid
     * piece's box, with what hangs from it ({@link PlanReport.Reason#OVERLAP}): a pad would fill the one into the other.
     */
    static void dropOverlaps(List<StructurePiece> pieces, List<LandFilter.Node> nodes, boolean[] keep, PlanReport.Reason[] why) {
        for (int i = 1; i < pieces.size(); i++) {
            if (!keep[i] || !sinksIntoTerrain(pieces.get(i))) continue;
            BoundingBox own = pieces.get(i).getBoundingBox();
            // STR13: and one standing right on top of one or right under one (the upper one's foundation would stand on
            // the other's box, unfilled; a building set lower on a slope to reach its street by steps can come down onto
            // a decoration's box)
            BoundingBox box = new BoundingBox(own.minX(), own.minY() - 1, own.minZ(), own.maxX(), own.maxY() + 1, own.maxZ());
            for (int j = 0; j < i; j++) {
                if (!keep[j] || levelsKind(pieces.get(j)) == TrailLevels.Kind.TRAIL) continue;
                if (pieces.get(j).getBoundingBox().intersects(box)) {
                    keep[i] = false;
                    why[i] = PlanReport.Reason.OVERLAP;
                    break;
                }
            }
        }
        for (int i = 1; i < pieces.size(); i++) {
            int parent = nodes.get(i).parent();
            if (keep[i] && parent >= 0 && parent < i && !keep[parent]) {
                keep[i] = false;
                why[i] = PlanReport.Reason.CHILD;
            }
        }
    }

    private static boolean[] filled(int n) {
        boolean[] out = new boolean[n];
        java.util.Arrays.fill(out, true);
        return out;
    }

    /** STR13: what the levelling leaves: {@code keep} and {@code why}, grown with the stair pieces it added. */
    private record Levelled(boolean[] keep, PlanReport.Reason[] why) {
    }

    /**
     * STR8: lays the trails level ({@link TrailLevels}) from the generator's surface (the heights vanilla's jigsaw read
     * for them): a trail's natural row under its centre, a building's connector row at its joint. Moves the pieces and
     * their junctions; a dropped trail drops what hangs from it ({@code keep}). STR9: the limit is
     * {@code max_trail_step_rows}; with {@code resite} a trail piece beyond it is first swapped for a straight on the same
     * connector ({@link PlanRepair#swapTrail}) whose row would lie within it, and the rows are solved again. STR13 (with
     * {@code hills.stairs}): a trail piece whose ground climbs or falls away from its parent is swapped for a stair piece
     * ({@link TrailStairs#swap}, {@link HillRules#riseFor}), and a stair is hung on a trail's open way on whose ground beyond
     * stands three rows or more off it ({@link TrailStairs#extend}); with {@code hills.terraces} a building stands at most
     * {@link HillRules#MAX_DOOR_STEPS} + 1 rows above its street (its door steps reach it).
     */
    private static Levelled level(GenerationContext context, List<StructurePiece> pieces, List<LandFilter.Node> nodes, boolean[] keep,
                                  PlanReport.Reason[] why, PlanRepair.Env env, boolean resite, boolean landRule, PlanReport report) {
        int maxCut = WorldConfig.STRUCTURE_MAX_TRAIL_STEP_ROWS.get();
        // STR10: a building keeps its street's row within max_pad_step of the ground at its door
        int padStep = WorldConfig.TERRAFORM_ENABLED.get() ? WorldConfig.TERRAFORM_MAX_PAD_STEP.get() : Integer.MAX_VALUE;
        // STR13: and stands at most as high over it as its door steps climb
        int above = WorldConfig.TERRAFORM_ENABLED.get() && WorldConfig.HILLS_TERRACES.get() ? HillRules.MAX_DOOR_STEPS + 1 : Integer.MAX_VALUE;
        int n = pieces.size();
        Integer[] naturals = new Integer[n];
        boolean[] tried = new boolean[n];
        TrailLevels.Result result;
        List<TrailLevels.Node> levels;
        while (true) {
            levels = levelNodes(context, pieces, nodes, keep, naturals);
            result = TrailLevels.solve(levels, maxCut, padStep, above);
            int root = -1;
            for (int i = 1; i < n; i++) {
                int parent = levels.get(i).parent();
                if (keep[i] && result.dropped()[i] && !tried[i] && !(parent >= 0 && result.dropped()[parent])) {
                    root = i;
                    break;
                }
            }
            if (root < 0 || !resite) break;
            tried[root] = true;
            int r = root;
            int parentRow = parentRow(levels, result, r);
            int rerooted = PlanRepair.swapTrail(pieces, nodes, keep, why, r, env, candidate -> {
                if (landRule && !PlanRepair.onLand(candidate, nodes.get(r).parent(), false, env.water())) return false;
                BoundingBox box = candidate.getBoundingBox();
                int natural = surfaceRow(context, (box.minX() + box.maxX()) / 2, (box.minZ() + box.maxZ()) / 2);
                int level = Math.max(parentRow - TrailLevels.MAX_STEP, Math.min(parentRow + TrailLevels.MAX_STEP, natural));
                return Math.abs(level - natural) <= maxCut;
            });
            if (rerooted >= 0) {
                why[r] = PlanReport.Reason.TRAIL;
                naturals[r] = null;
                report.swapped++;
                report.rerooted += rerooted;
            }
        }
        // STR13: a trail climbing (or falling) a hill becomes a stair piece instead of a cutting into it
        if (WorldConfig.HILLS_STAIRS.get()) {
            boolean[] judged = new boolean[n];
            java.util.Set<Long> ends = new java.util.HashSet<>();
            while (true) {
                levels = levelNodes(context, pieces, nodes, keep, naturals);
                result = TrailLevels.solve(levels, maxCut, padStep, above);
                int pick = -1;
                int rise = 0;
                for (int i = 1; i < n && pick < 0; i++) {
                    TrailLevels.Node node = levels.get(i);
                    int p = node.parent();
                    if (!keep[i] || judged[i] || node.kind() != TrailLevels.Kind.TRAIL || node.rise() != 0 || p < 0
                            || result.dropped()[p] || levels.get(p).kind() == TrailLevels.Kind.OTHER) {
                        continue;
                    }
                    judged[i] = true;
                    BlockPos far = WallRuns.farEnd(pieces, nodes, i, env.templates());
                    StructureTemplate.StructureBlockInfo joint = PlanRepair.connector(pieces, nodes, i, env.templates());
                    if (far == null || joint == null) continue;
                    int out = result.out()[p];
                    if (leadsOn(pieces, levels, keep, i, env.templates())) {
                        rise = HillRules.riseFor(node.natural() - out, surfaceRow(context, far.getX(), far.getZ()) - out);
                    } else {
                        // a dead end: the ground just beyond its far side
                        BlockPos beyond = far.relative(net.minecraft.world.level.block.JigsawBlock.getFrontFacing(joint.state()));
                        rise = HillRules.riseForEnd(surfaceRow(context, beyond.getX(), beyond.getZ()) - out);
                    }
                    if (rise != 0) pick = i;
                }
                if (pick >= 0) {
                    int i = pick;
                    int parent = levels.get(i).parent();
                    // a piece the levelling keeps as a ramp may lose its two side pieces to become a stair, one it drops any
                    int maxLoss = result.dropped()[i] ? Integer.MAX_VALUE : HillRules.MAX_STAIR_LOSS;
                    TrailStairs.Swap swap = null;
                    for (int r = Math.abs(rise); r >= HillRules.MIN_RISE && swap == null; r--) {
                        swap = TrailStairs.swap(pieces, nodes, keep, why, i, Integer.signum(rise) * r, env,
                                candidate -> !landRule || PlanRepair.onLand(candidate, parent, false, env.water()), maxLoss);
                    }
                    if (swap == null) continue;
                    why[i] = PlanReport.Reason.STAIRS;
                    report.stairs++;
                    naturals[i] = null;
                    for (int m : swap.moved()) naturals[m] = null;
                    continue;
                }
                // a way on that leads nowhere against (or over the edge of) a hill: a stair hung on it
                PoolElementStructurePiece added = null;
                int addedParent = -1;
                for (int i = 1; i < n && added == null; i++) {
                    if (!keep[i] || result.dropped()[i] || levels.get(i).kind() != TrailLevels.Kind.TRAIL
                            || !(pieces.get(i) instanceof PoolElementStructurePiece trail)) {
                        continue;
                    }
                    for (StructureTemplate.StructureBlockInfo end : openEnds(pieces, levels, keep, i, env.templates())) {
                        if (!ends.add(end.pos().asLong())) continue;
                        BlockPos beyond = end.pos().relative(net.minecraft.world.level.block.JigsawBlock.getFrontFacing(end.state()));
                        int row = end.pos().getY() - 1 + result.delta()[i];
                        int r0 = HillRules.riseForOpenEnd(surfaceRow(context, beyond.getX(), beyond.getZ()) - row);
                        for (int r = Math.abs(r0); r >= HillRules.MIN_RISE && added == null; r--) {
                            int parent = i;
                            added = TrailStairs.extend(pieces, nodes, keep, trail, end, Integer.signum(r0) * r, env,
                                    candidate -> !landRule || PlanRepair.onLand(candidate, parent, false, env.water()));
                        }
                        if (added != null) {
                            addedParent = i;
                            break;
                        }
                    }
                }
                if (added == null) break;
                pieces.add(added);
                nodes.add(new LandFilter.Node(added.getBoundingBox(), addedParent, true, false));
                n = pieces.size();
                keep = java.util.Arrays.copyOf(keep, n);
                keep[n - 1] = true;
                why = java.util.Arrays.copyOf(why, n);
                why[n - 1] = PlanReport.Reason.STAIRS;
                naturals = java.util.Arrays.copyOf(naturals, n);
                judged = java.util.Arrays.copyOf(judged, n);
                judged[n - 1] = true;
                report.stairs++;
                report.planned++;
            }
        }
        for (int i = 0; i < n; i++) {
            if (!keep[i]) continue;
            if (result.dropped()[i]) {
                keep[i] = false;
                int parent = levels.get(i).parent();
                why[i] = parent >= 0 && result.dropped()[parent] ? PlanReport.Reason.CHILD : PlanReport.Reason.TRAIL;
                continue;
            }
            TrailLevels.Node node = levels.get(i);
            if (node.kind() == TrailLevels.Kind.TRAIL
                    && Math.abs(result.levelled(node, i) + Math.abs(node.rise()) / 2 - node.natural()) > TrailLevels.MAX_CUT) {
                report.ramps++;
            }
            int delta = result.delta()[i];
            if (delta == 0) continue;
            StructurePiece piece = pieces.get(i);
            piece.move(0, delta, 0);
            if (piece instanceof PoolElementStructurePiece p) {
                List<JigsawJunction> junctions = p.getJunctions();
                for (int j = 0; j < junctions.size(); j++) {
                    JigsawJunction old = junctions.get(j);
                    junctions.set(j, new JigsawJunction(old.getSourceX(), old.getSourceGroundY() + delta, old.getSourceZ(),
                            old.getDeltaY(), old.getDestProjection()));
                }
            }
        }
        // the pieces whose parent was dropped by an earlier pass are not in the solve's tree
        for (int i = 1; i < n; i++) {
            int parent = nodes.get(i).parent();
            if (keep[i] && parent >= 0 && parent < i && !keep[parent]) {
                keep[i] = false;
                why[i] = PlanReport.Reason.CHILD;
            }
        }
        return new Levelled(keep, why);
    }

    /** STR13: whether trail piece {@code i} has a kept trail piece hanging from it. */
    private static boolean leadsOn(List<StructurePiece> pieces, List<TrailLevels.Node> levels, boolean[] keep, int i, StructureTemplateManager templates) {
        for (int j = i + 1; j < levels.size(); j++) {
            if (keep[j] && levels.get(j).parent() == i && levels.get(j).kind() == TrailLevels.Kind.TRAIL) return true;
        }
        return false;
    }

    /**
     * STR13: the open ways on of trail piece {@code i}: its connectors that lead on to another trail (not a building's, a
     * hut's or a decoration's) with no kept piece hanging from them.
     */
    private static List<StructureTemplate.StructureBlockInfo> openEnds(List<StructurePiece> pieces, List<TrailLevels.Node> levels, boolean[] keep,
                                                                      int i, StructureTemplateManager templates) {
        List<StructureTemplate.StructureBlockInfo> out = new java.util.ArrayList<>();
        PoolElementStructurePiece trail = (PoolElementStructurePiece) pieces.get(i);
        for (StructureTemplate.StructureBlockInfo jigsaw : trail.getElement().getShuffledJigsawBlocks(templates, trail.getPosition(),
                trail.getRotation(), RandomSource.create(0L))) {
            if (!TrailStairs.leadsOnConnector(jigsaw)) continue;
            boolean taken = false;
            for (int j = i + 1; j < pieces.size() && !taken; j++) {
                if (!keep[j] || levels.get(j).parent() != i || !(pieces.get(j) instanceof PoolElementStructurePiece child)
                        || child.getJunctions().isEmpty()) {
                    continue;
                }
                JigsawJunction up = child.getJunctions().get(0);
                taken = up.getSourceX() == jigsaw.pos().getX() && up.getSourceZ() == jigsaw.pos().getZ();
            }
            if (!taken) out.add(jigsaw);
        }
        return out;
    }

    /** The levelled row of piece {@code i}'s parent (the start's or a trail's), or its own planned row. */
    private static int parentRow(List<TrailLevels.Node> levels, TrailLevels.Result result, int i) {
        int parent = levels.get(i).parent();
        if (parent < 0) return levels.get(i).row();
        // STR13: a stair's children hang from its far end
        return result.out()[parent];
    }

    /**
     * STR20: the generator's water map ({@link PondRule.Water}): a column holds water when its topmost block row (the
     * surface heightmap, fluids counted) lies at or above its first free row over solid ground ({@code terrain}); its top
     * is that row. From the noise, so every chunk of the plan agrees.
     */
    static PondRule.Water noiseWater(GenerationContext context, Terrain terrain) {
        return (x, z) -> {
            int top = surfaceRow(context, x, z);
            return top >= terrain.firstFree(x, z) ? top : PondRule.DRY;
        };
    }

    private static int surfaceRow(GenerationContext context, int x, int z) {
        return context.chunkGenerator().getFirstFreeHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(),
                context.randomState()) - 1;
    }

    /** The levelling's view of the pieces (dropped ones hang from nothing); trail naturals are cached in {@code naturals}. */
    private static List<TrailLevels.Node> levelNodes(GenerationContext context, List<StructurePiece> pieces, List<LandFilter.Node> nodes,
                                                     boolean[] keep, Integer[] naturals) {
        List<TrailLevels.Node> levels = new java.util.ArrayList<>(pieces.size());
        for (int i = 0; i < pieces.size(); i++) {
            StructurePiece piece = pieces.get(i);
            BoundingBox box = piece.getBoundingBox();
            int parent = keep[i] ? nodes.get(i).parent() : -1;
            if (i == 0) {
                levels.add(new TrailLevels.Node(TrailLevels.Kind.START, -1, box.minY(), box.minY()));
            } else if (piece instanceof PoolElementStructurePiece p
                    && p.getElement().getProjection() == StructureTemplatePool.Projection.TERRAIN_MATCHING) {
                if (naturals[i] == null) naturals[i] = surfaceRow(context, (box.minX() + box.maxX()) / 2, (box.minZ() + box.maxZ()) / 2);
                // STR13: a stair piece's rise as seen from its parent
                int rise = TrailStairs.signedRise(piece, context.structureTemplateManager());
                levels.add(new TrailLevels.Node(TrailLevels.Kind.TRAIL, parent, box.minY() - 1, naturals[i], rise));
            } else {
                int row = box.minY();
                if (piece instanceof PoolElementStructurePiece p && !p.getJunctions().isEmpty() && parent >= 0
                        && levelsKind(pieces.get(parent)) == TrailLevels.Kind.TRAIL) {
                    if (naturals[i] == null) {
                        JigsawJunction up = p.getJunctions().get(0);
                        naturals[i] = surfaceRow(context, up.getSourceX(), up.getSourceZ());
                    }
                    row = naturals[i];
                }
                levels.add(new TrailLevels.Node(TrailLevels.Kind.OTHER, parent, row, row));
            }
        }
        return levels;
    }

    private static TrailLevels.Kind levelsKind(StructurePiece piece) {
        return piece instanceof PoolElementStructurePiece p
                && p.getElement().getProjection() == StructureTemplatePool.Projection.TERRAIN_MATCHING
                ? TrailLevels.Kind.TRAIL : TrailLevels.Kind.OTHER;
    }

    /**
     * The pieces hanging rigidly from the start through rigid pieces only (STR4): the jetty, the pier, the quay, and
     * the navy outpost's whole wall trace with its towers (a wall hangs from the gate or from the wall before it). They
     * are copied {@link #unbearded}. A land piece (terrain matching, or rigid on a terrain-matching parent) breaks the
     * chain, so the buildings and decorations of the court, the camp and the town keep the beard.
     */
    static boolean[] rigidChain(List<StructurePiece> pieces, List<LandFilter.Node> nodes) {
        boolean[] chain = new boolean[pieces.size()];
        for (int i = 1; i < pieces.size(); i++) {
            LandFilter.Node node = nodes.get(i);
            if (node.land() || !(pieces.get(i) instanceof PoolElementStructurePiece p)
                    || p.getElement().getProjection() != StructureTemplatePool.Projection.RIGID) continue;
            int parent = node.parent();
            chain[i] = parent == 0 || (parent > 0 && parent < i && chain[parent]);
        }
        return chain;
    }

    /**
     * The ground level offset that takes a piece out of the beard's reach: vanilla's {@code Beardifier} levels the
     * terrain toward {@code box.minY() + groundLevelDelta} only within 12 blocks above and below that level, so a level
     * a thousand blocks down leaves the piece's surroundings alone. The offset is used by nothing else once the jigsaw
     * has assembled the pieces (it is saved with the piece).
     */
    public static final int UNBEARDED_GROUND_LEVEL_DELTA = -1000;

    /**
     * {@code piece} with its ground level out of the beard's reach (STR2): a rigid piece hanging rigidly from the start
     * piece is the jetty, the pier or the quay, standing in the water. Vanilla's jigsaw gives such a child the ground
     * level of its parent (the jetty hangs five blocks below the camp's sand, so its ground level comes out six above
     * its foot, one above the sea), and with terrain adaptation the beard would raise a sand bar the length of the
     * jetty (seen in the REL3 smoke world). The copy keeps the element, position, rotation, box and junctions.
     */
    static PoolElementStructurePiece unbearded(PoolElementStructurePiece piece, net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager templates) {
        return unbearded(piece, templates, true);
    }

    /**
     * As {@link #unbearded(PoolElementStructurePiece, net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager)};
     * without {@code keepRigidJunctions} the copy drops its junctions to rigid pieces (STR3, {@code unbearded_start}):
     * vanilla's beardifier also lays ground round every junction, and the one between the dock head and the pier sits on
     * the quay's sea edge, where it would raise the seabed under the pier's landward end. The junctions to
     * terrain-matching pieces (the street) stay; each junction is kept by both of its pieces, so nothing else is lost.
     */
    static PoolElementStructurePiece unbearded(PoolElementStructurePiece piece,
                                               net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager templates,
                                               boolean keepRigidJunctions) {
        PoolElementStructurePiece copy = new PoolElementStructurePiece(templates, piece.getElement(), piece.getPosition(),
                UNBEARDED_GROUND_LEVEL_DELTA, piece.getRotation(), piece.getBoundingBox(), LiquidSettings.APPLY_WATERLOGGING);
        for (JigsawJunction junction : piece.getJunctions()) {
            if (keepRigidJunctions || junction.getDestProjection() != StructureTemplatePool.Projection.RIGID) copy.addJunction(junction);
        }
        return copy;
    }

    /**
     * The pieces as {@link LandFilter} sees them: a piece's parent is the earlier piece that holds the jigsaw its first
     * junction starts from (a child's first junction is the one to its parent); a land piece is terrain matching
     * (a trail) or hangs rigidly from one ({@link #sinksIntoTerrain}: a building or decoration on a trail).
     */
    static List<LandFilter.Node> landNodes(List<StructurePiece> pieces) {
        List<LandFilter.Node> out = new java.util.ArrayList<>(pieces.size());
        for (int i = 0; i < pieces.size(); i++) {
            StructurePiece piece = pieces.get(i);
            int parent = -1;
            boolean land = false;
            if (i > 0 && piece instanceof PoolElementStructurePiece p && !p.getJunctions().isEmpty()) {
                JigsawJunction up = p.getJunctions().get(0);
                for (int j = 0; j < i; j++) {
                    // STR20: a ground fill (a pond) is no piece anything hangs from
                    if (!(pieces.get(j) instanceof PoolElementStructurePiece)) continue;
                    BoundingBox b = pieces.get(j).getBoundingBox();
                    if (up.getSourceX() >= b.minX() && up.getSourceX() <= b.maxX()
                            && up.getSourceZ() >= b.minZ() && up.getSourceZ() <= b.maxZ()) {
                        parent = j;
                        if (up.getSourceGroundY() >= b.minY() - 1 && up.getSourceGroundY() <= b.maxY() + 1) break;
                    }
                }
                land = p.getElement().getProjection() == StructureTemplatePool.Projection.TERRAIN_MATCHING || sinksIntoTerrain(piece)
                        || ShoreBuildings.isShoreBuilding(piece);
            }
            // STR8: a rigid land piece (a building or decoration on a trail) needs its corners on land as well; STR12a: a
            // shore building (the lighthouse on the dock head) too
            out.add(new LandFilter.Node(piece.getBoundingBox(), i == 0 ? -1 : Math.max(parent, 0), land,
                    i > 0 && (sinksIntoTerrain(piece) || ShoreBuildings.isShoreBuilding(piece))));
        }
        return out;
    }

    /**
     * A rigid piece hung from a terrain-matching parent (a building on a street, a hut on a path): vanilla puts its
     * connector on the first free block above the surface, the ST1 convention wants its foundation row on the surface
     * row. A child's first junction is the one to its parent, carrying the parent's projection.
     */
    public static boolean sinksIntoTerrain(StructurePiece piece) {
        if (!(piece instanceof PoolElementStructurePiece p)) return false;
        if (p.getElement().getProjection() != StructureTemplatePool.Projection.RIGID) return false;
        List<JigsawJunction> junctions = p.getJunctions();
        return !junctions.isEmpty() && junctions.get(0).getDestProjection() == StructureTemplatePool.Projection.TERRAIN_MATCHING;
    }

    /**
     * STR7: the box reaches round the berths' basins ({@link BerthBasins#margin}), so worldgen places (and
     * {@link #afterPlace} carves) the chunks of the water beside the pier as well; at least vanilla's 12 for the beard.
     */
    @Override
    public BoundingBox adjustBoundingBox(BoundingBox box) {
        int margin = WorldConfig.PORTS_CARVE_BERTHS.get() ? BerthBasins.margin() : 0;
        // STR20: and round the lava margin, one chunk farther (a lake reaching into it starts up to a chunk away)
        margin = Math.max(margin, SurfaceLava.reach());
        return box.inflatedBy(Math.max(margin, terrainAdaptation() != TerrainAdjustment.NONE ? 12 : 0));
    }

    @Override
    public void afterPlace(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
                           BoundingBox chunkBox, ChunkPos chunkPos, PiecesContainer pieces) {
        if (pieces.isEmpty()) return;
        ServerLevel server = level.getLevel();
        // STR20: surface lava near the port is filled first (this chunk's and its neighbours' lakes)
        SurfaceLava.fill(level, chunkBox, pieces.pieces(), SurfaceLava.margin());
        // STR10: pads under the buildings, before the basins (a basin never digs under reclaimed ground)
        boolean terraform = WorldConfig.TERRAFORM_ENABLED.get();
        if (terraform) Terraform.apply(level, chunkBox, pieces.pieces(), server.getStructureManager(), Terraform.rules());
        // STR7: deep water at the berths (before the port reads its berths: they do not change, the water does)
        if (WorldConfig.PORTS_CARVE_BERTHS.get()) {
            // STR10: and with the terraforming in front of the pier, jetty or quay, where arriving ships are put; STR16:
            // one bowl round both, sloping to the natural floor and the shore, its floor finished
            BerthBasins.carve(level, chunkBox, pieces.pieces(), server.getStructureManager(), terraform,
                    WorldConfig.TERRAFORM_MAX_BASIN_CUT.get());
        }
        // PIER1: the piles and pillars reach the (carved) floor
        if (WorldConfig.STRUCTURE_PILES_TO_FLOOR.get()) PileFootings.extend(level, chunkBox, pieces.pieces());
        // STR12c: the lighthouse's mole stands on the floor, solid; a headland's tower gets its footpath to the village
        MoleFootings.extend(level, chunkBox, pieces.pieces());
        HeadlandPath.lay(level, chunkBox, pieces.pieces());
        Port port = PortService.portOf(server, generator, pieces, portKind);
        PortService.report(server, port);
        PortService.intersection(chunkBox, port.box()).ifPresent(area -> PortService.bindDesks(level, area, port.id()));
        for (TreasureSite site : port.treasures()) {
            if (chunkBox.isInside(site.pos())) TreasureChests.bury(level, site.pos(), random);
        }
        if (portKind == PortKind.NAVY_OUTPOST) Garrison.place(level, chunkBox, pieces);
        if (portKind == PortKind.PIRATE_ISLAND) IslandCaptains.place(level, chunkBox, pieces, port);
        com.richardsenger.piratesnships.mob.harbor.HarborMasters.place(level, chunkBox, pieces, port);
        // LIFE1: the village's people, each in its building
        com.richardsenger.piratesnships.mob.village.Residents.place(level, chunkBox, pieces, port);
        com.richardsenger.piratesnships.mob.watch.Watch.place(level, chunkBox, pieces, port); // MOB7: the village watch
        // STR8: last, so the beard's fill, the surface and every piece of this chunk are in place
        if (WorldConfig.STRUCTURE_CLEAR_DOORS.get()) DoorClearing.clear(level, chunkBox, pieces.pieces(), server.getStructureManager());
        // STR13: a ramp up the slope beyond a trail's open end where no stair fitted, then retaining walls on the cut faces,
        // after the door clearing (a cleared approach stays open)
        if (WorldConfig.HILLS_STAIRS.get() && WorldConfig.STRUCTURE_LEVEL_TRAILS.get()) {
            TrailEnds.cut(level, chunkBox, pieces.pieces(), server.getStructureManager());
        }
        if (WorldConfig.HILLS_RETAINING_WALLS.get()) {
            RetainingWalls.place(level, chunkBox, pieces.pieces(), server.getStructureManager(), portKind, cold);
        }
        // STR9: half slabs on the trails' one-row steps, after the doors (a bottom slab before a door is a step, STR6)
        if (WorldConfig.STRUCTURE_TRAIL_SLABS.get() && WorldConfig.STRUCTURE_LEVEL_TRAILS.get()) {
            TrailSlabs.place(level, chunkBox, pieces.pieces(), server.getStructureManager(), portKind);
        }
        // STR13: steps from the doors of buildings standing above their street down into it
        if (terraform && WorldConfig.HILLS_TERRACES.get()) Terraform.doorSteps(level, chunkBox, pieces.pieces(), server.getStructureManager(), portKind);
    }

    @Override
    public StructureType<?> type() {
        return PortStructures.PORT_STRUCTURE.get();
    }
}
