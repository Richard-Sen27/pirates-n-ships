package com.richardsenger.piratesnships.world.village;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.datagen.DataContributions;
import com.richardsenger.piratesnships.trade.market.PortKind;
import com.richardsenger.piratesnships.world.structure.PortStructureData;
import com.richardsenger.piratesnships.world.structure.ShoreAnchor;
import net.minecraft.data.PackOutput;

import java.util.Map;

import static com.richardsenger.piratesnships.world.structure.PortStructureData.weights;

/**
 * Datagen of the seafarer village's worldgen files (vanilla formats, raw JSON through {@link PortStructureData}): the
 * structure, its structure set, the template pools, the streets' processor list and the biome tag.
 *
 * <p><b>STR3 (natural layout, design.md §10.1).</b> A street network ({@link #STREETS}: straights, gentle bends, forks,
 * a crossroads, a well square and a market square, ending in one of three turning places), fourteen buildings
 * ({@link #BUILDINGS}: four houses, two taverns, two shipwrights and the warehouse, net loft, fish market, beacon tower,
 * chapel and well; STR11 adds the bakery, the smithy and the tower house at a low weight) and a decoration pool ({@link #DECORATIONS}). The dock head's inland street draws from
 * {@link #STREETHEADS} (no ends, no bends), so every village climbs inland from the shore anchor (WG1). STR12a: the
 * beacon tower hangs from the dock head's shore connector instead ({@link #SHORE_BUILDINGS}), one per village.
 *
 * <p><b>Terrain.</b> Terrain adaptation {@code beard_thin}: the buildings and decorations (rigid, sunk one block onto
 * the surface row) get their ground levelled and the slope round them eased, the streets follow the terrain (terrain
 * matching). Vanilla's beardifier treats every rigid piece alike, so the dock head and the pier would have the sea
 * raised in front of the quay and under the berths: the structure sets {@code unbearded_start} and the port structure
 * takes the dock head (the start) and the pier (rigid, hanging rigidly from the start) out of the beard's reach
 * ({@code PortStructure#unbearded}), as STR2 did for the island's jetty. {@code land_pieces_on_land}: a street that
 * turns out to sea is dropped with what hangs from it ({@code LandFilter}); a street crossing an inlet is laid by the
 * boardwalk processor ({@link VillageKeys#STREET_PROCESSORS}): its cobbled crown and kerbs stay a causeway, its dirt
 * verges become planks.
 *
 * <p><b>Towns (STR11).</b> The structure's {@code town} ({@link TownTier}, {@link #town}) names the town's pools: a town
 * draws its buildings from {@link #TOWN_BUILDINGS} (the town hall, the large warehouse, the chandlery and the row houses
 * besides the village's), its streets from {@link #TOWN_STREETS} (the fountain square, a second square) and its first
 * street from {@link #TOWN_STREETHEADS} (the dock forks, whose side connector hangs the customs house near the dock).
 */
public final class VillageData {

    /** Fixed salt of the structure set's random spread (never change it: it moves every village of existing worlds). */
    public static final int SALT = 584_103_926;
    public static final int SIZE = 7;
    /**
     * How far the jigsaw may place a piece from the dock head (STR3: 64, was 80): with the network's side streets the
     * village spread up to 153 blocks along the beach while it reached 70 inland (aspect 0.45); 64 keeps it within
     * about 130 either way.
     */
    public static final int MAX_DISTANCE_FROM_CENTER = 64;
    public static final int START_HEIGHT = 1;

    /** STR3: vanilla's terrain adaptation for the village; the buildings sit on the slope instead of floating. */
    public static final String TERRAIN_ADAPTATION = "beard_thin";

    /**
     * Weights of the buildings pool (STR3, art/README.md "Natural layout of the village (STR3)"): the four houses make
     * about half of a village, the two taverns, the two shipwrights and the warehouse, net loft, fish market and chapel
     * turn up once or twice. Big pieces only fit where the streets leave room (the jigsaw tries the next one), so a small
     * piece that fits anywhere is drawn more often than its weight says: the well (7 by 7) has half the weight of the
     * rest, so a village has about one rather than three. STR12a: the beacon tower left this pool (and the town's) for
     * {@link #SHORE_BUILDINGS}.
     */
    public static final Map<String, Integer> BUILDINGS = weights(
            "house_small", 6, "house_tall", 4, "house_garden", 4, "house_fisher", 4,
            "tavern", 2, "inn", 2, "shipwright", 2, "slipway", 2,
            "warehouse", 2, "net_loft", 2, "fish_market", 2, "chapel", 2, "well", 1,
            "bakery", 1, "smithy", 1, "tower_house", 1);

    /**
     * STR12a (the human, 2026-10-19: "one is enough and it should be close to the water"): what the dock head's
     * {@code shore_out} draws, beside the quay: the lighthouse, one per village or town. The customs house stays at the
     * town's dock forks ({@link #DOCK_BUILDINGS}): STR11 placed it there, three rows inland of the quay, and the shore
     * connector stands where an 11 by 11 house would reach into the sea.
     */
    public static final Map<String, Integer> SHORE_BUILDINGS = weights("lighthouse", 3);

    /**
     * STR12c (design.md §10.1 "Where the lighthouse stands"): the pools {@code LighthousePlanner} reads (the jigsaw never
     * draws them): the two designs, the shore path with its bends (terrain matching, on the streets' processors) and the
     * three moles. The weights are not read; the planner rolls from its own config.
     */
    public static final Map<String, Integer> LIGHTHOUSES = weights("lighthouse", 1, "lighthouse_stone", 1);
    public static final Map<String, Integer> SHORE_PATHS = weights("shore_path", 1, "shore_path_bend_left", 1,
            "shore_path_bend_right", 1);
    public static final Map<String, Integer> MOLES = weights("mole_8", 1, "mole_11", 1, "mole_14", 1);

    /**
     * STR15 (design.md §10.1 "Harbour fronts"): the pools {@code HarbourPlanner} reads (the jigsaw never draws them): the
     * quay runs and their end cap; the piers a run hangs seaward (the village pier, the stone pier, the small jetty; a
     * village draws the jetty only); the buildings a town's run hangs landward, their doors to the quay. The planner
     * draws the piers and buildings by these weights.
     */
    public static final Map<String, Integer> QUAY_RUNS = weights("quay_run", 4, "quay_crane", 1, "quay_stairs", 1, "quay_end", 1);
    public static final Map<String, Integer> QUAY_PIERS = weights("pier_stone", 3, "pier", 2, "jetty_small", 1);
    public static final Map<String, Integer> QUAY_BUILDINGS = weights("warehouse", 2, "warehouse_large", 2, "chandlery", 1,
            "customs_house", 1, "fish_market", 2, "boathouse", 2);

    /**
     * Weights of the streets pool (STR3): straights are 5 of 16 draws, and a street piece leads on to 1.3 street
     * pieces on average (forks two, the crossroads three, the market square none), so a village of size 7 branches two
     * or three times and never runs in one line; the ends are only the fallback.
     */
    public static final Map<String, Integer> STREETS = weights(
            "street", 4, "street_long", 4, "street_bend_left", 1, "street_bend_right", 1,
            "street_fork_left", 2, "street_fork_right", 2, "street_crossroads", 1,
            "street_square_well", 1, "street_square_market", 1);

    /**
     * STR8 (the human: the streets are "too curly"): what a bend's, a fork's and the crossroads' ways on draw, the
     * straights only, so two turns never follow each other. With it the streets pool moved toward the straights (8 of
     * 17 draws, were 5 of 16; the bends 2 of 17, were 4 of 16).
     */
    public static final Map<String, Integer> STREETS_STRAIGHT = weights("street", 3, "street_long", 2);

    /** STR13: the stair streets (2, 3 and 4 rows up), never drawn by the jigsaw: the planner picks one by its rise. */
    public static final Map<String, Integer> STREETS_STAIRS = weights("street_stairs_2", 1, "street_stairs_3", 1, "street_stairs_4", 1);

    /**
     * The streetheads pool (STR3): what the dock head's inland street draws, the pieces that branch at once and still
     * lead on inland (the forks and the crossroads; no end, no bend, no square), with the streets pool's weights. The
     * dock head has one way inland, so a first piece that did not branch left the village to the luck of one street:
     * with the straights and the well square here as well, one seed in sixteen ran inland in a line (aspect below
     * 0.5) in a scan of 80 seeds; every one of them had started without a branch.
     */
    public static final Map<String, Integer> STREETHEADS = weights(
            "street_fork_left", 2, "street_fork_right", 2, "street_crossroads", 1);

    /** The streets' ends (the fallback once the depth runs out): ST1's turning place, a green, a loop. */
    public static final Map<String, Integer> TERMINATORS = weights("street_end", 1, "street_end_green", 1, "street_end_loop", 1);

    /**
     * STR20 (design.md §10.1 "Streets never over water, road ends that go somewhere"): the fades, one per
     * {@code roads.fade_blocks} (6 to 10 rows from cobbles through gravel to a dirt path), and the road ends
     * {@code RoadEnds} hangs on a street's outer end, drawn by these weights; the jigsaw never draws them.
     */
    public static final Map<String, Integer> ROAD_FADES = weights("road_fade_6", 1, "road_fade_7", 1, "road_fade_8", 1,
            "road_fade_9", 1, "road_fade_10", 1);
    public static final Map<String, Integer> ROAD_ENDS = weights("road_end_signpost", 3, "road_end_field", 2, "road_end_bench", 2,
            "road_end_shrine", 2, "road_end_woodpile", 2, "road_end_cart", 2);

    /** The decoration pool (STR3): barrels and flowers are the most common filler (the small lantern post fits anywhere). */
    public static final Map<String, Integer> DECORATIONS = weights(
            "deco_cart", 2, "deco_barrels", 3, "deco_nets", 2, "deco_rowboat", 1, "deco_flowers", 3,
            "deco_bench_tree", 2, "deco_lantern", 1, "deco_fish_rack", 2, "deco_woodpile", 2, "deco_laundry", 2);

    /**
     * STR11: the town tier ({@link TownTier}): its jigsaw depth, its reach from the dock head (80; the village's 64), and
     * its pools.
     */
    public static final int TOWN_SIZE = 9;
    public static final int TOWN_MAX_DISTANCE_FROM_CENTER = 80;

    /**
     * STR11: the buildings only a town draws (beside the village's), at their weights in {@link #TOWN_BUILDINGS} (STR10b:
     * the town hall 2, was 1: at 1 it missed a test town).
     */
    public static final Map<String, Integer> TOWN_ONLY = weights(
            "town_hall", 2, "warehouse_large", 2, "chandlery", 2, "row_houses", 3);

    /**
     * STR11: the town's buildings pool: the village's pool with the small new pieces (bakery, smithy, tower house) at
     * the weight of a tavern, and the town buildings ({@link #TOWN_ONLY}). The customs house hangs from the dock forks
     * ({@link #DOCK_BUILDINGS}).
     */
    public static final Map<String, Integer> TOWN_BUILDINGS = townBuildings();

    /** STR11: the town's streets: the village's with the fountain square, a second square (STR10b: weight 4, was 2). */
    public static final Map<String, Integer> TOWN_STREETS = townStreets();

    /** STR11: the town's streetheads: the dock forks (the customs house on their side) and the crossroads. */
    public static final Map<String, Integer> TOWN_STREETHEADS = weights(
            "street_fork_dock_left", 2, "street_fork_dock_right", 2, "street_crossroads", 1);

    /** STR11: what a dock fork's side connector draws. */
    public static final Map<String, Integer> DOCK_BUILDINGS = weights("customs_house", 1);

    private static Map<String, Integer> townBuildings() {
        Map<String, Integer> out = new java.util.LinkedHashMap<>(BUILDINGS);
        for (String small : new String[] {"bakery", "smithy", "tower_house"}) out.put(small, 2);
        out.putAll(TOWN_ONLY);
        return java.util.Collections.unmodifiableMap(out);
    }

    private static Map<String, Integer> townStreets() {
        Map<String, Integer> out = new java.util.LinkedHashMap<>(STREETS);
        out.put("street_square_fountain", 4);
        return java.util.Collections.unmodifiableMap(out);
    }

    private static final String GROUP = "village";

    private VillageData() {
    }

    public static PortStructureData.Spec spec() {
        return new PortStructureData.Spec(VillageKeys.HAS_SEAFARER_VILLAGE, VillageKeys.START, SIZE, START_HEIGHT,
                MAX_DISTANCE_FROM_CENTER, ShoreAnchor.VILLAGE, PortKind.SEAFARER_VILLAGE, new JsonObject(), TERRAIN_ADAPTATION, true);
    }

    /** The structure's JSON: {@link PortStructureData#structure} with the dock head unbearded (STR3) and the town tier (STR11). */
    static JsonObject structure() {
        JsonObject json = PortStructureData.structure(spec());
        json.addProperty("unbearded_start", true);
        json.add("town", town());
        return PortStructureData.withExtension(json, VillageKeys.PIER_EXTENSION);
    }

    /** STR11: the {@code town} of the structure ({@link TownTier#CODEC}): depth, reach and the pools a town draws instead. */
    static JsonObject town() {
        JsonObject aliases = new JsonObject();
        aliases.addProperty(VillageKeys.BUILDINGS.location().toString(), VillageKeys.TOWN_BUILDINGS.location().toString());
        aliases.addProperty(VillageKeys.STREETS.location().toString(), VillageKeys.TOWN_STREETS.location().toString());
        aliases.addProperty(VillageKeys.STREETHEADS.location().toString(), VillageKeys.TOWN_STREETHEADS.location().toString());
        JsonObject town = new JsonObject();
        town.addProperty("size", TOWN_SIZE);
        town.addProperty("max_distance_from_center", TOWN_MAX_DISTANCE_FROM_CENTER);
        town.add("pool_aliases", aliases);
        return town;
    }

    public static void gather(DataContributions data) {
        // STR8: the village and the cold shores' village share the placement; both keep away from vanilla's villages
        // and mansions (exclusion_zone, exclusion_zones)
        PortStructureData.writePort(data, VillageKeys.SEAFARER_VILLAGE, VillageKeys.SEAFARER_VILLAGE_COLD, VillageData::structure,
                VillageKeys.SEAFARER_VILLAGES, VillageKeys.SEAFARER_VILLAGES_COLD, "seafarer_village", SALT,
                PortStructureData.vanillaExclusions());
        String terminators = VillageKeys.TERMINATORS.location().toString();
        PortStructureData.pool(data, VillageKeys.START, GROUP, "minecraft:empty", "rigid", weights("dock_head", 1));
        PortStructureData.pool(data, VillageKeys.STREETS, GROUP, terminators, "terrain_matching", VillageKeys.STREET_LEVEL_PROCESSORS,
                STREETS);
        PortStructureData.pool(data, VillageKeys.STREETS_STRAIGHT, GROUP, terminators, "terrain_matching",
                VillageKeys.STREET_LEVEL_PROCESSORS, STREETS_STRAIGHT);
        PortStructureData.pool(data, VillageKeys.STREETHEADS, GROUP, terminators, "terrain_matching", VillageKeys.STREET_LEVEL_PROCESSORS,
                STREETHEADS);
        PortStructureData.pool(data, VillageKeys.STREETS_STAIRS, GROUP, terminators, "terrain_matching",
                VillageKeys.STREET_LEVEL_PROCESSORS, STREETS_STAIRS);
        PortStructureData.pool(data, VillageKeys.BUILDINGS, GROUP, "minecraft:empty", "rigid", BUILDINGS);
        PortStructureData.pool(data, VillageKeys.PIER, GROUP, "minecraft:empty", "rigid", weights("pier", 1));
        PortStructureData.pool(data, VillageKeys.PIER_EXTENSION, GROUP, "minecraft:empty", "rigid", weights("pier_extension", 1));
        // The streets' fallback once the depth runs out. It must not be empty: vanilla skips a connector whose fallback
        // pool is empty (and not minecraft:empty), so an empty terminators pool would stop every street.
        PortStructureData.pool(data, VillageKeys.TERMINATORS, GROUP, "minecraft:empty", "terrain_matching",
                VillageKeys.STREET_LEVEL_PROCESSORS, TERMINATORS);
        PortStructureData.pool(data, VillageKeys.DECORATIONS, GROUP, "minecraft:empty", "rigid", DECORATIONS);
        // STR11: the town's pools (TownTier's aliases) and the dock forks' customs house
        PortStructureData.pool(data, VillageKeys.TOWN_BUILDINGS, GROUP, "minecraft:empty", "rigid", TOWN_BUILDINGS);
        PortStructureData.pool(data, VillageKeys.TOWN_STREETS, GROUP, terminators, "terrain_matching", VillageKeys.STREET_LEVEL_PROCESSORS,
                TOWN_STREETS);
        PortStructureData.pool(data, VillageKeys.TOWN_STREETHEADS, GROUP, terminators, "terrain_matching",
                VillageKeys.STREET_LEVEL_PROCESSORS, TOWN_STREETHEADS);
        PortStructureData.pool(data, VillageKeys.DOCK_BUILDINGS, GROUP, "minecraft:empty", "rigid", DOCK_BUILDINGS);
        // STR12a: the dock head's shore building (the lighthouse)
        PortStructureData.pool(data, VillageKeys.SHORE_BUILDINGS, GROUP, "minecraft:empty", "rigid", SHORE_BUILDINGS);
        // STR12c: the lighthouse planner's pools
        PortStructureData.pool(data, VillageKeys.LIGHTHOUSES, GROUP, "minecraft:empty", "rigid", LIGHTHOUSES);
        PortStructureData.pool(data, VillageKeys.SHORE_PATHS, GROUP, "minecraft:empty", "terrain_matching",
                VillageKeys.STREET_LEVEL_PROCESSORS, SHORE_PATHS);
        PortStructureData.pool(data, VillageKeys.MOLES, GROUP, "minecraft:empty", "rigid", MOLES);
        // STR15: the harbour planner's pools
        PortStructureData.pool(data, VillageKeys.QUAY_RUNS, GROUP, "minecraft:empty", "rigid", QUAY_RUNS);
        PortStructureData.pool(data, VillageKeys.QUAY_PIERS, GROUP, "minecraft:empty", "rigid", QUAY_PIERS);
        PortStructureData.pool(data, VillageKeys.QUAY_BUILDINGS, GROUP, "minecraft:empty", "rigid", QUAY_BUILDINGS);
        // STR20: the road planner's pools (terrain matching, on the streets' processors)
        PortStructureData.pool(data, VillageKeys.ROAD_FADES, GROUP, "minecraft:empty", "terrain_matching",
                VillageKeys.STREET_LEVEL_PROCESSORS, ROAD_FADES);
        PortStructureData.pool(data, VillageKeys.ROAD_ENDS, GROUP, "minecraft:empty", "terrain_matching",
                VillageKeys.STREET_LEVEL_PROCESSORS, ROAD_ENDS);
        // the STR3 list stays: the streets of villages planned before STR8 name it and keep their look
        data.json(PackOutput.Target.DATA_PACK, "worldgen/processor_list", VillageKeys.STREET_PROCESSORS.location(),
                VillageData::streetProcessors);
        PortStructureData.processorList(data, VillageKeys.STREET_LEVEL_PROCESSORS, "connections", "trail_bed", "boardwalk");
        PortStructureData.biomeTag(data, VillageKeys.HAS_SEAFARER_VILLAGE, "#" + PortStructureData.PORT_SHORES.location());
    }

    /**
     * The streets' processor list (STR3): the connections (WG4) and the boardwalk ({@code BoardwalkProcessor}: the
     * dirt verges of a street over water become planks; the cobbled crown and the kerbs stay as a causeway).
     */
    static JsonObject streetProcessors() {
        JsonArray processors = new JsonArray();
        for (String type : new String[] {"connections", "boardwalk"}) {
            JsonObject processor = new JsonObject();
            processor.addProperty("processor_type", Constants.id(type).toString());
            processors.add(processor);
        }
        JsonObject json = new JsonObject();
        json.add("processors", processors);
        return json;
    }
}
