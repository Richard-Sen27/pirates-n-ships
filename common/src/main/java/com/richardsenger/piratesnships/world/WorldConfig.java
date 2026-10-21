package com.richardsenger.piratesnships.world;

import com.richardsenger.piratesnships.core.config.ConfigSection;
import com.richardsenger.piratesnships.core.config.ConfigValue;
import com.richardsenger.piratesnships.core.config.ModConfigs;
import com.richardsenger.piratesnships.trade.market.PortKind;

import java.util.List;
import java.util.Optional;

/**
 * Server config section {@code world} (docs/design.md §17, group "World"; §9, §10.1): placement of each structure
 * type and natural spawn weights of each mob. Declared ahead of the features by {@code core.settings.SettingsModule}.
 * The seafarer village, pirate island and navy outpost values are read by {@code world.structure.PortStructure} (WG1,
 * WG2, WG3) through {@link #placement}; the outpost's garrison by {@code world.outpost.Garrison}; the pirate spawn
 * weight and island cap by {@code world.island.PirateIslandSpawns}; the wreck values by {@code world.wreck.WreckStructure}
 * (WK1); the {@code spacing} and {@code separation} of all four by {@code world.structure.ConfiguredSpreadPlacement}
 * (WG5) through {@link #spread}; the other structures and spawn weights are not read yet (the navy's spawn weights stay
 * unused: the garrison is placed, navy mobs never spawn naturally).
 */
public final class WorldConfig {

    private static final ConfigSection S = ModConfigs.server("world", "Structure placement and mob spawn weights");

    private static final ConfigSection STRUCTURES = S.section("structures",
            "How far apart and how often each structure type generates");

    /** Placement settings of one structure type. */
    public record StructurePlacement(ConfigValue<Integer> spacing, ConfigValue<Double> frequency) {
    }

    /**
     * Everything {@code PortStructure} reads for one port kind. {@code spacing} and {@code separation} are read by the
     * structure set's placement ({@code pirates_n_ships:configured_spread}, WG5); their defaults are also what datagen
     * writes into the structure set as its fallback.
     */
    public record PortPlacement(ConfigValue<Boolean> enabled, ConfigValue<Double> frequency, ConfigValue<Integer> spacing,
                                ConfigValue<Integer> separation, ConfigValue<Integer> shoreProbeBlocks,
                                ConfigValue<Integer> maxDistanceFromWater, ConfigValue<Integer> maxShoreHeight,
                                ConfigValue<Double> coldFrequency) {
    }

    /** Tooltip of every {@code cold_frequency} (STR8): the cold shores' own structure set. */
    private static String coldNote(String what) {
        return "Chance that " + what + " generate at a possible location on a snowy or frozen shore (snowy beaches, frozen "
                + "seas; biome tag pirates_n_ships:cold_shores), where they are rare; the other shores use frequency. "
                + "0 = never on cold shores; read at placement";
    }

    /**
     * The spacing and separation of one structure set's {@code pirates_n_ships:configured_spread} placement (WG5),
     * named by its config section ({@code name}, the placement's {@code "config"} field).
     */
    public record Spread(String name, ConfigValue<Integer> spacing, ConfigValue<Integer> separation) {
    }

    /** Tooltip tail of every spacing and separation value: the unit and when a change applies. */
    private static final String SPREAD_NOTE = ". In chunks (16 blocks); a change applies to chunks generated afterwards, "
            + "structures already generated stay where they are";

    /**
     * STR6: the loot chests of the port structures' houses, taverns, workshops, barracks and huts (tables
     * {@code pirates_n_ships:chests/<structure>/<kind>}, {@code world.structure.StructureLoot}). Read by
     * {@code world.structure.LootChestProcessor} when a piece is placed (off: the chest generates without its table)
     * and by {@code world.structure.ConfiguredRolls} when a chest is first opened (the rolls scale).
     */
    public static final ConfigValue<Boolean> STRUCTURE_LOOT = STRUCTURES.bool("loot", true,
            "Chests in the houses, taverns, workshops, barracks and huts of new seafarer villages, navy outposts and pirate "
                    + "islands hold loot; off = they generate empty (wrecks and buried treasure keep theirs)");
    public static final ConfigValue<Double> STRUCTURE_LOOT_ROLLS = STRUCTURES.doubleRange("loot_rolls", 1.0, 0.0, 4.0,
            "Scales how many items those chests roll (1 = as the loot tables say, 0.5 = half, 2 = twice; a fraction rounds "
                    + "up or down at random); read when a chest is first opened");

    /**
     * STR8: new ports lay their streets, trails and lanes level ({@code world.structure.TrailLevels} at planning,
     * {@code world.structure.TrailBedProcessor} at placement).
     */
    public static final ConfigValue<Boolean> STRUCTURE_LEVEL_TRAILS = STRUCTURES.bool("level_trails", true,
            "New seafarer villages, pirate islands and navy outposts lay each street, trail and lane piece level, at most one "
                    + "block above or below the piece before it, on a bed cut into or filled up from the ground beside it (off = "
                    + "they follow the ground block by block)");
    /** STR8: read by {@code world.structure.DoorClearing} in {@code PortStructure.afterPlace}. */
    public static final ConfigValue<Boolean> STRUCTURE_CLEAR_DOORS = STRUCTURES.bool("clear_doors", true,
            "When a port structure generates, the ground, plants, snow and decorations standing in the two cells in front of "
                    + "each door (on both sides) are cleared away (off = only what the pieces clear themselves)");
    /** PIER1: read by {@code world.structure.PileFootings} in {@code PortStructure.afterPlace}. */
    public static final ConfigValue<Boolean> STRUCTURE_PILES_TO_FLOOR = STRUCTURES.bool("piles_to_floor", true,
            "When a pier, jetty, quay or one of their extension sections generates, every pile and pillar that ends in open water "
                    + "is carried straight down to the sea floor and stands on its cobblestone footing there (off = they end where the "
                    + "template ends, hanging in the water over deep sea)");
    /** STR8: read by {@code world.structure.PortStructure.plan}. */
    public static final ConfigValue<Boolean> STRUCTURE_PIERS_END_IN_WATER = STRUCTURES.bool("piers_end_in_water", true,
            "A port only generates where its pier, jetty or quay and four blocks beyond its end lie over the sea (another side "
                    + "of the site is tried first); off = the side with the most sea is taken whatever lies under the pier");

    /** STR9: read by {@code world.structure.PortStructure.plan} ({@code world.structure.PlanRepair}, {@code WallRuns}). */
    public static final ConfigValue<Boolean> STRUCTURE_RESITE_PIECES = STRUCTURES.bool("resite_pieces", true,
            "When a building of a new port would stand over water it is moved up to three blocks inland or swapped for a smaller "
                    + "one, a street or trail piece that breaks a rule is swapped for a straight one that keeps what hangs from it, and "
                    + "a wall run over water ends one piece earlier with its tower on land, before anything is left out (off = such "
                    + "pieces are left out with everything hanging from them, as before)");
    /** STR9: read by {@code world.structure.PortStructure.plan}. */
    public static final ConfigValue<Double> STRUCTURE_MIN_PORT_SHARE = STRUCTURES.doubleRange("min_port_share", 0.5, 0.0, 1.0,
            "With resite_pieces on, a new port is planned on each side of its site that faces the sea and takes the first side "
                    + "where it keeps at least this share of its planned buildings, streets and walls (the rest would stand over "
                    + "water, for example on a spit with a lagoon behind it); a site where no side does gets no port. 0 = the first "
                    + "side that fits, however little of it stays");
    /** STR9: read by {@code world.structure.PortStructure.plan} ({@code TrailLevels}) and {@code TrailBedProcessor}. */
    public static final ConfigValue<Integer> STRUCTURE_MAX_TRAIL_STEP_ROWS = STRUCTURES.intRange("max_trail_step_rows", 8, 1, 16,
            "How many blocks a level street, trail or lane piece of a new port may lie above or below the natural ground under "
                    + "it (cut into a slope or banked up) before it is left out; each piece still lies at most one block above or "
                    + "below the piece before it");
    /** STR9: read by {@code world.structure.TrailSlabs} in {@code PortStructure.afterPlace}. */
    public static final ConfigValue<Boolean> STRUCTURE_TRAIL_SLABS = STRUCTURES.bool("trail_slabs", true,
            "Where a level street, trail or lane piece of a new port lies one block above the piece before it, the lower piece's "
                    + "last row gets half slabs so it can be walked up without a jump (off = a full block step)");

    /** STR17: read by {@code world.structure.Terraform} ({@code GroundPalette}, {@code PadGround}) in {@code PortStructure.afterPlace}. */
    public static final ConfigValue<Boolean> STRUCTURE_BIOME_GROUND = STRUCTURES.bool("biome_ground", true,
            "The ground new ports level and fill round their buildings matches the land beside it: grass inland, sand on "
                    + "beaches and in deserts, stone on stony shores, red sand in badlands, under a snow layer where it snows "
                    + "(off = the block the ground had, and sand where water was filled)");

    /**
     * STR20: read by {@code world.structure.SurfaceLava} in {@code PortStructure.afterPlace} and by the site score
     * ({@code world.structure.SiteScore}).
     */
    public static final ConfigValue<Integer> STRUCTURE_LAVA_MARGIN = STRUCTURES.intRange("lava_margin", 12, 0, 24,
            "Lava pools on the surface within this many blocks of a new port are filled with the ground of the land round "
                    + "them before anything can catch fire (lava in caves is left), and a site with much lava nearby is "
                    + "passed over for a better one; 0 = lava is left as it lies");

    private static final ConfigSection SITE_SEARCH = STRUCTURES.section("site_search",
            "Where in its spread cell a new port is built (read at placement)");
    /** STR10: read by {@code world.structure.PortStructure.findGenerationPoint} ({@code world.structure.SiteSearch}). */
    public static final ConfigValue<Boolean> SITE_SEARCH_ENABLED = SITE_SEARCH.bool("enabled", true,
            "A new seafarer village, pirate island or navy outpost scores points round its chunk (sea in front for the pier, deep "
                    + "water at the berths, flat land behind it) and is built at the best that fits (off = only at the chunk's "
                    + "middle, as before)");
    public static final ConfigValue<Integer> SITE_SEARCH_RADIUS = SITE_SEARCH.intRange("radius", 48, 0, 112,
            "How far from its chunk's middle a port's site may move, in blocks; capped per kind so the port stays within the "
                    + "8 chunks vanilla places a structure in");
    public static final ConfigValue<Integer> SITE_SEARCH_STEP = SITE_SEARCH.intRange("step", 8, 2, 32,
            "The spacing of the points scored, in blocks");
    public static final ConfigValue<Double> SITE_SEARCH_MIN_SCORE = SITE_SEARCH.doubleRange("min_score", 0.3, 0.0, 1.0,
            "The lowest score (0 to 1) a site needs; a chunk whose best point scores less gets no port (0 = any point that "
                    + "faces the sea)");
    public static final ConfigValue<Integer> SITE_SEARCH_CANDIDATES = SITE_SEARCH.intRange("candidates", 4, 1, 16,
            "How many of the best points are planned, best first, before the chunk is given up");

    private static final ConfigSection TERRAFORM = STRUCTURES.section("terraform",
            "How new ports shape the ground under and round their buildings (read at placement)");
    /** STR10: read by {@code world.structure.Terraform} in {@code PortStructure.afterPlace} and by the plan. */
    public static final ConfigValue<Boolean> TERRAFORM_ENABLED = TERRAFORM.bool("enabled", true,
            "The buildings of new ports stand on a pad of natural ground (filled below, cut clear above and one block round "
                    + "them, stepping down to the terrain), a building planned over shallow water stands on reclaimed ground, "
                    + "and the water in front of the pier is deepened for ships (off = the terrain stays as the noise made it)");
    public static final ConfigValue<Integer> TERRAFORM_APRON = TERRAFORM.intRange("apron", 2, 0, 6,
            "How many rings of ground round a building's clear apron step down (or up) to the terrain, one block a ring");
    public static final ConfigValue<Integer> TERRAFORM_MAX_FILL = TERRAFORM.intRange("max_fill", 6, 0, 16,
            "The most rows of ground a pad fills under a building or its apron");
    public static final ConfigValue<Integer> TERRAFORM_MAX_CUT = TERRAFORM.intRange("max_cut", 4, 0, 16,
            "The most rows of terrain the apron round a building cuts away above its floor (a higher hillside is left)");
    public static final ConfigValue<Integer> TERRAFORM_MAX_FILL_DEPTH = TERRAFORM.intRange("max_fill_depth", 4, 0, 8,
            "A building planned over water at most this deep stands on reclaimed ground instead of being left out (0 = never)");
    public static final ConfigValue<Integer> TERRAFORM_MAX_BASIN_CUT = TERRAFORM.intRange("max_basin_cut", 5, 0, 16,
            "The most rows of sea floor dug away in front of a pier, jetty or quay so ships arriving there float (a higher "
                    + "bank is left)");
    public static final ConfigValue<Integer> TERRAFORM_MAX_PAD_STEP = TERRAFORM.intRange("max_pad_step", 4, 0, 16,
            "How far a building's floor may lie above or below the ground at its door to stay level with its street; beyond "
                    + "it the building is set this far from the ground");
    /** STR21: read by {@code world.structure.RetainingWalls} in {@code PortStructure.afterPlace}. */
    public static final ConfigValue<Integer> TERRAFORM_WALL_MAX_ROWS = TERRAFORM.intRange("wall_max_rows", 3, 2, 8,
            "The most blocks a retaining wall stands; a taller cut face is held by a second wall further up the slope, "
                    + "with a planted terrace between them");
    public static final ConfigValue<Integer> TERRAFORM_TERRACE_DEPTH = TERRAFORM.intRange("terrace_depth", 2, 2, 6,
            "How many blocks back from a retaining wall the next wall up the slope stands (the planted terrace between "
                    + "them is one block less)");

    private static final ConfigSection HILLS = STRUCTURES.section("hills",
            "How new ports use the hills they are built on instead of cutting them away (read at placement)");
    /** STR13: read by {@code world.structure.PortStructure.plan} ({@code TrailStairs}). */
    public static final ConfigValue<Boolean> HILLS_STAIRS = HILLS.bool("stairs", true,
            "A street, trail or lane of a new port that climbs a hill becomes a flight of stone steps between retaining walls "
                    + "(two to four blocks up) instead of a cutting into the slope (off = it is cut into the hill, rising a block "
                    + "a piece)");
    /** STR13: read by {@code world.structure.Terraform} in {@code PortStructure.afterPlace}. */
    public static final ConfigValue<Boolean> HILLS_TERRACES = HILLS.bool("terraces", true,
            "The ground uphill of a building of a new port is cut level with its floor and held by a retaining wall, and a "
                    + "building standing above its street gets stone steps down to it (off = the ground steps up a block a ring "
                    + "round the building, no steps)");
    public static final ConfigValue<Integer> HILLS_TERRACE_CUT = HILLS.intRange("terrace_cut", 2, 0, 16,
            "How many blocks the ground round a building may stand above its floor before it is cut level as a terrace");
    /** STR13: read by {@code world.structure.RetainingWalls} in {@code PortStructure.afterPlace}. */
    public static final ConfigValue<Boolean> HILLS_RETAINING_WALLS = HILLS.bool("retaining_walls", true,
            "Where a street's bed or a building's pad is cut more than a block into the ground, the face is built as a wall "
                    + "of the port's stone one block thick against the hill (mossy and hung with vines on mild shores), at most "
                    + "wall_max_rows blocks high with planted terraces above a taller face, instead of bare earth (off = bare "
                    + "earth)");

    private static final ConfigSection ISLAND = STRUCTURES.section("pirate_island", "Placement of pirate islands");

    /**
     * Pirate islands (WG2). {@code spacing} and {@code separation} are read by the structure set
     * {@code pirates_n_ships:pirate_islands} (WG5: 52/20, WG6: 36/14, WG7: 26/10); {@code frequency} is read at placement time.
     */
    public static final StructurePlacement PIRATE_ISLAND = new StructurePlacement(
            ISLAND.intRange("spacing", 26, 2, 4096,
                    "Average distance between two pirate islands (the side of the grid cell in which at most one starts)" + SPREAD_NOTE),
            ISLAND.doubleRange("frequency", 0.8, 0.0, 1.0,
                    "Chance that pirate islands generate at a possible location (0 = never, 1 = always); read at placement"));
    public static final ConfigValue<Boolean> PIRATE_ISLAND_ENABLED = ISLAND.bool("enabled", true,
            "Pirate island camps generate in new chunks (off = no new camps; existing ones stay)");
    public static final ConfigValue<Integer> PIRATE_ISLAND_SEPARATION = ISLAND.intRange("separation", 10, 1, 4095,
            "Minimum distance between two pirate islands; kept below spacing (a larger value counts as spacing - 1)" + SPREAD_NOTE);
    public static final ConfigValue<Integer> PIRATE_ISLAND_SHORE_PROBE = ISLAND.intRange("shore_probe_blocks", 24, 4, 64,
            "How far (blocks) a camp site looks in each direction for the sea; the direction with the most water gets the jetty");
    public static final ConfigValue<Integer> PIRATE_ISLAND_MAX_DISTANCE_FROM_WATER = ISLAND.intRange("max_distance_from_water", 12, 1, 64,
            "A camp site farther than this (blocks) from sea water is skipped");
    public static final ConfigValue<Integer> PIRATE_ISLAND_MAX_SHORE_HEIGHT = ISLAND.intRange("max_shore_height", 4, 0, 32,
            "A camp site whose ground at the camp is more than this many blocks above sea level is skipped "
                    + "(the camp's sand is laid one block above the sea)");
    public static final ConfigValue<Boolean> PIRATE_ISLAND_BURIED_TREASURE = ISLAND.bool("buried_treasure", true,
            "The treasure spot of a new camp gets a buried chest (loot table pirates_n_ships:chests/buried_treasure), "
                    + "recorded on the port as a treasure site; off = the marker stays plain sand");
    public static final ConfigValue<Integer> PIRATE_ISLAND_MAX_PIRATES = ISLAND.intRange("max_pirates", 8, 0, 64,
            "Pirates stop spawning naturally in a camp once this many pirates are within 32 blocks of the spawn spot");

    public static final ConfigValue<Double> PIRATE_ISLAND_COLD_FREQUENCY = ISLAND.doubleRange("cold_frequency", 0.1, 0.0, 1.0,
            coldNote("pirate islands"));

    public static final PortPlacement PIRATE_ISLAND_PLACEMENT = new PortPlacement(PIRATE_ISLAND_ENABLED, PIRATE_ISLAND.frequency(),
            PIRATE_ISLAND.spacing(), PIRATE_ISLAND_SEPARATION, PIRATE_ISLAND_SHORE_PROBE, PIRATE_ISLAND_MAX_DISTANCE_FROM_WATER,
            PIRATE_ISLAND_MAX_SHORE_HEIGHT, PIRATE_ISLAND_COLD_FREQUENCY);

    private static final ConfigSection VILLAGE = STRUCTURES.section("seafarer_village", "Placement of seafarer villages");

    /**
     * Seafarer villages. {@code spacing} and {@code separation} are read by the structure set
     * {@code pirates_n_ships:seafarer_villages} (WG5: 30/10, WG6: 20/7, WG7: 14/5); {@code frequency} is read at placement time.
     */
    public static final StructurePlacement SEAFARER_VILLAGE = new StructurePlacement(
            VILLAGE.intRange("spacing", 14, 2, 4096,
                    "Average distance between two seafarer villages (the side of the grid cell in which at most one starts)" + SPREAD_NOTE),
            VILLAGE.doubleRange("frequency", 1.0, 0.0, 1.0,
                    "Chance that seafarer villages generate at a possible location (0 = never, 1 = always); read at placement"));
    public static final ConfigValue<Boolean> SEAFARER_VILLAGE_ENABLED = VILLAGE.bool("enabled", true,
            "Seafarer villages generate in new chunks (off = no new villages; existing ones stay)");
    public static final ConfigValue<Integer> SEAFARER_VILLAGE_SEPARATION = VILLAGE.intRange("separation", 5, 1, 4095,
            "Minimum distance between two seafarer villages; kept below spacing (a larger value counts as spacing - 1)" + SPREAD_NOTE);
    public static final ConfigValue<Integer> SEAFARER_VILLAGE_SHORE_PROBE = VILLAGE.intRange("shore_probe_blocks", 24, 4, 64,
            "How far (blocks) a village site looks in each direction for the sea; the direction with the most water gets the pier");
    public static final ConfigValue<Integer> SEAFARER_VILLAGE_MAX_DISTANCE_FROM_WATER = VILLAGE.intRange("max_distance_from_water", 12, 1, 64,
            "A village site farther than this (blocks) from sea water is skipped");
    public static final ConfigValue<Integer> SEAFARER_VILLAGE_MAX_SHORE_HEIGHT = VILLAGE.intRange("max_shore_height", 4, 0, 32,
            "A village site whose ground at the dock head is more than this many blocks above sea level is skipped "
                    + "(the quay is built one block above the sea)");
    public static final ConfigValue<Double> SEAFARER_VILLAGE_COLD_FREQUENCY = VILLAGE.doubleRange("cold_frequency", 0.1, 0.0, 1.0,
            coldNote("seafarer villages"));
    /** STR11: the town tier ({@code world.village.TownTier}). */
    public static final ConfigValue<Boolean> SEAFARER_VILLAGE_TOWNS = VILLAGE.bool("towns", true,
            "A village on a good site grows into a town: more pieces, a wider reach, the town buildings and a second square "
                    + "(off = every village keeps the village size)");
    public static final ConfigValue<Double> SEAFARER_VILLAGE_TOWN_MIN_SCORE = VILLAGE.doubleRange("town_min_score", 0.6, 0.0, 1.0,
            "The least site score (site_search) a village needs to be planned as a town");
    public static final ConfigValue<Double> SEAFARER_VILLAGE_TOWN_MIN_SHARE = VILLAGE.doubleRange("town_min_share", 0.7, 0.0, 1.0,
            "The least share of its planned pieces a town must keep on its site; a town that keeps less is planned as a village");
    /** STR10b: the keep rule ({@code world.village.TownTier#outgrows}). */
    public static final ConfigValue<Boolean> SEAFARER_VILLAGE_TOWN_MUST_OUTGROW = VILLAGE.bool("town_must_outgrow", true,
            "A town is kept only when it keeps at least as many pieces as the village planned on the same site "
                    + "(off = a town that keeps its share is kept even when smaller)");
    private static final ConfigSection ROADS = VILLAGE.section("roads",
            "The streets of a new village or town where they meet water and where they end (read at placement)");
    /** STR20: read by {@code world.structure.StreetWater} in {@code PortStructure.plan}. */
    public static final ConfigValue<Boolean> ROADS_FILL_PONDS = ROADS.bool("fill_ponds", true,
            "A small pond under a street or a building is filled with the ground of the land round it (off = the street "
                    + "or building over it is left out like over a lake)");
    public static final ConfigValue<Integer> ROADS_POND_FILL_COLUMNS = ROADS.intRange("pond_fill_columns", 48, 1, 256,
            "The largest pond (in water blocks seen from above) that is filled; a larger lake, a river or the sea ends the "
                    + "street before it, and a building that would stand in it is left out");
    /** STR20: read by {@code world.structure.RoadEnds} in {@code PortStructure.plan}. */
    public static final ConfigValue<Boolean> ROADS_ROAD_ENDS = ROADS.bool("road_ends", true,
            "A street that ends at the edge of a village or town runs out from cobbles into gravel and a dirt path and ends "
                    + "at a signpost, a gate before a field, a bench under a tree, a wayside shrine, a woodpile or a turning "
                    + "place with a cart (off = the old turning places)");
    public static final ConfigValue<Integer> ROADS_FADE_BLOCKS = ROADS.intRange("fade_blocks", 8, 6, 10,
            "How many blocks the cobbles take to fade into gravel and a dirt path before a street's end");
    private static final ConfigSection LIGHTHOUSE = VILLAGE.section("lighthouse",
            "Where the lighthouse of a new village stands and which tower it is (read at placement); the four weights are "
                    + "drawn against each other, so with all but quay_weight at 0 every lighthouse stands beside the quay");
    /** STR12c: read by {@code world.structure.LighthousePlanner} in {@code PortStructure.plan}. */
    public static final ConfigValue<Integer> LIGHTHOUSE_QUAY_WEIGHT = LIGHTHOUSE.intRange("quay_weight", 2, 0, 100,
            "How often the lighthouse stands right beside the quay");
    public static final ConfigValue<Integer> LIGHTHOUSE_SHORE_WEIGHT = LIGHTHOUSE.intRange("shore_weight", 3, 0, 100,
            "How often the lighthouse stands at the end of a short cobbled path along the shore, 8 to 24 blocks from the "
                    + "quay");
    public static final ConfigValue<Integer> LIGHTHOUSE_MOLE_WEIGHT = LIGHTHOUSE.intRange("mole_weight", 2, 0, 100,
            "How often the lighthouse stands on the tip of a stone mole reaching into the sea beside the harbour (where "
                    + "the moored ships leave room for one; otherwise along the shore)");
    public static final ConfigValue<Integer> LIGHTHOUSE_HEADLAND_WEIGHT = LIGHTHOUSE.intRange("headland_weight", 3, 0, 100,
            "How often the lighthouse stands on the highest point of the coast near the village with a footpath to it "
                    + "(where the coast has one; otherwise along the shore)");
    public static final ConfigValue<Integer> LIGHTHOUSE_HEADLAND_SEARCH = LIGHTHOUSE.intRange("headland_search", 48, 8, 80,
            "How far (blocks) from the quay a headland for the lighthouse is looked for");
    public static final ConfigValue<Integer> LIGHTHOUSE_HEADLAND_MIN_RISE = LIGHTHOUSE.intRange("headland_min_rise", 3, 1, 32,
            "How many blocks above the sea a headland must rise to carry the lighthouse");
    public static final ConfigValue<Integer> LIGHTHOUSE_STONE_WEIGHT = LIGHTHOUSE.intRange("stone_weight", 30, 0, 100,
            "Chance in a hundred that a lighthouse beside the quay or along the shore is the round stone tower instead of "
                    + "the timber beacon");
    public static final ConfigValue<Integer> LIGHTHOUSE_STONE_COLD_WEIGHT = LIGHTHOUSE.intRange("stone_cold_weight", 75, 0, 100,
            "Chance in a hundred that a lighthouse on a cold shore, on a mole or on a headland is the round stone tower");
    private static final ConfigSection HARBOUR = VILLAGE.section("harbour",
            "The harbour front of a new village or town (read at placement): paved quays along the shore beside the "
                    + "harbor master's quay, more piers, a mole and buildings facing the harbour");
    /** STR15: read by {@code world.structure.HarbourPlanner} through {@code world.village.HarbourTier}. */
    public static final ConfigValue<Boolean> HARBOUR_ENABLED = HARBOUR.bool("enabled", true,
            "New villages and towns get quays along the shore (off = the harbor master's quay and its one pier only)");
    public static final ConfigValue<Double> HARBOUR_VILLAGE_QUAY_CHANCE = HARBOUR.doubleRange("village_quay_chance", 0.5, 0.0, 1.0,
            "Chance that a village gets a stretch of quay on each side of the harbor master's quay");
    public static final ConfigValue<Double> HARBOUR_VILLAGE_JETTY_CHANCE = HARBOUR.doubleRange("village_jetty_chance", 0.3, 0.0, 1.0,
            "Chance that a village gets a small jetty beside its pier, at the end of two stretches of quay on one side");
    public static final ConfigValue<Integer> HARBOUR_TOWN_MIN_RUNS = HARBOUR.intRange("town_min_runs", 3, 0, 8,
            "The fewest stretches of quay (7 blocks each) a town gets on each side of the harbor master's quay");
    public static final ConfigValue<Integer> HARBOUR_TOWN_MAX_RUNS = HARBOUR.intRange("town_max_runs", 5, 0, 8,
            "The most stretches of quay a town gets on each side of the harbor master's quay");
    public static final ConfigValue<Integer> HARBOUR_TOWN_MIN_PIERS = HARBOUR.intRange("town_min_piers", 2, 1, 5,
            "The fewest piers a town aims at, its first pier counted");
    public static final ConfigValue<Integer> HARBOUR_TOWN_MAX_PIERS = HARBOUR.intRange("town_max_piers", 3, 1, 5,
            "The most piers a town aims at, its first pier counted");
    public static final ConfigValue<Integer> HARBOUR_TOWN_MIN_SEA_RUN = HARBOUR.intRange("town_min_sea_run", 24, 0, 96,
            "How many blocks of shore a town's site must run straight along for the town's harbour; a shorter shore "
                    + "keeps the village's harbour");
    public static final ConfigValue<Boolean> HARBOUR_TOWN_MOLE = HARBOUR.bool("town_mole", true,
            "A town gets a stone mole at the end of its quays on the side with fewer piers, when its lighthouse did not "
                    + "bring one");
    public static final ConfigValue<Boolean> HARBOUR_TOWN_BUILDINGS = HARBOUR.bool("town_buildings", true,
            "A town's quays get warehouses, the chandlery, the customs house, the fish market and boathouses facing the "
                    + "harbour where there is room");
    public static final ConfigValue<Integer> HARBOUR_MAX_QUAY_DEPTH = HARBOUR.intRange("max_quay_depth", 6, 1, 16,
            "The deepest water (blocks) a quay is built out over; the quay ends before deeper water");
    public static final ConfigValue<Integer> HARBOUR_PIER_SPACING = HARBOUR.intRange("pier_spacing", 12, 4, 48,
            "The least open water (blocks) between the decks of two piers");
    public static final PortPlacement SEAFARER_VILLAGE_PLACEMENT = new PortPlacement(SEAFARER_VILLAGE_ENABLED,
            SEAFARER_VILLAGE.frequency(), SEAFARER_VILLAGE.spacing(), SEAFARER_VILLAGE_SEPARATION, SEAFARER_VILLAGE_SHORE_PROBE,
            SEAFARER_VILLAGE_MAX_DISTANCE_FROM_WATER, SEAFARER_VILLAGE_MAX_SHORE_HEIGHT, SEAFARER_VILLAGE_COLD_FREQUENCY);

    private static final ConfigSection OUTPOST = STRUCTURES.section("navy_outpost", "Placement and garrison of navy outposts");

    /**
     * Navy outposts (WG3). {@code spacing} and {@code separation} are read by the structure set
     * {@code pirates_n_ships:navy_outposts} (WG5: 40/16, WG6: 28/10, WG7: 20/7); {@code frequency} is read at placement time.
     */
    public static final StructurePlacement NAVY_OUTPOST = new StructurePlacement(
            OUTPOST.intRange("spacing", 20, 2, 4096,
                    "Average distance between two navy outposts (the side of the grid cell in which at most one starts)" + SPREAD_NOTE),
            OUTPOST.doubleRange("frequency", 0.8, 0.0, 1.0,
                    "Chance that navy outposts generate at a possible location (0 = never, 1 = always); read at placement"));
    public static final ConfigValue<Boolean> NAVY_OUTPOST_ENABLED = OUTPOST.bool("enabled", true,
            "Navy outposts generate in new chunks (off = no new outposts; existing ones stay)");
    public static final ConfigValue<Integer> NAVY_OUTPOST_SEPARATION = OUTPOST.intRange("separation", 7, 1, 4095,
            "Minimum distance between two navy outposts; kept below spacing (a larger value counts as spacing - 1)" + SPREAD_NOTE);
    public static final ConfigValue<Integer> NAVY_OUTPOST_SHORE_PROBE = OUTPOST.intRange("shore_probe_blocks", 24, 4, 64,
            "How far (blocks) an outpost site looks in each direction for the sea; the direction with the most water gets the quay");
    public static final ConfigValue<Integer> NAVY_OUTPOST_MAX_DISTANCE_FROM_WATER = OUTPOST.intRange("max_distance_from_water", 12, 1, 64,
            "An outpost site farther than this (blocks) from sea water is skipped");
    public static final ConfigValue<Integer> NAVY_OUTPOST_MAX_SHORE_HEIGHT = OUTPOST.intRange("max_shore_height", 4, 0, 32,
            "An outpost site whose ground at the fort gate is more than this many blocks above sea level is skipped "
                    + "(the gate's paving is laid one block above the sea)");
    public static final ConfigValue<Integer> NAVY_OUTPOST_GARRISON_SOLDIERS = OUTPOST.intRange("garrison_soldiers", 6, 0, 16,
            "Navy soldiers placed at their posts (gate, walls, the building) when a new outpost generates; they stand guard "
                    + "and never despawn or respawn. Capped by the posts the outpost's layout has (at least 6). 0 = none");
    public static final ConfigValue<Integer> NAVY_OUTPOST_GARRISON_OFFICERS = OUTPOST.intRange("garrison_officers", 1, 0, 3,
            "Navy officers placed in the fort's court beside the harbor master's office when a new outpost generates "
                    + "(they take turn-ins, fines and ransoms); never despawn or respawn. 0 = none");

    public static final ConfigValue<Double> NAVY_OUTPOST_COLD_FREQUENCY = OUTPOST.doubleRange("cold_frequency", 0.1, 0.0, 1.0,
            coldNote("navy outposts"));

    public static final PortPlacement NAVY_OUTPOST_PLACEMENT = new PortPlacement(NAVY_OUTPOST_ENABLED, NAVY_OUTPOST.frequency(),
            NAVY_OUTPOST.spacing(), NAVY_OUTPOST_SEPARATION, NAVY_OUTPOST_SHORE_PROBE, NAVY_OUTPOST_MAX_DISTANCE_FROM_WATER,
            NAVY_OUTPOST_MAX_SHORE_HEIGHT, NAVY_OUTPOST_COLD_FREQUENCY);

    private static final ConfigSection WRECKS = STRUCTURES.section("wreck", "Placement of wrecks on the ocean floor");

    /**
     * Wrecks (WK1). {@code spacing} and {@code separation} are read by the structure set {@code pirates_n_ships:wrecks}
     * (WG5); {@code frequency} and {@code enabled} are read by {@code world.wreck.WreckStructure} at placement time.
     */
    public static final StructurePlacement WRECK = new StructurePlacement(
            WRECKS.intRange("spacing", 24, 2, 4096,
                    "Average distance between two wrecks (the side of the grid cell in which at most one starts)" + SPREAD_NOTE),
            WRECKS.doubleRange("frequency", 1.0, 0.0, 1.0,
                    "Chance that wrecks generate at a possible location (0 = never, 1 = always); read at placement"));
    public static final ConfigValue<Boolean> WRECK_ENABLED = WRECKS.bool("enabled", true,
            "Wrecks generate on the ocean floor of new chunks (off = no new wrecks; existing ones stay)");
    public static final ConfigValue<Integer> WRECK_SEPARATION = WRECKS.intRange("separation", 8, 1, 4095,
            "Minimum distance between two wrecks; kept below spacing (a larger value counts as spacing - 1)" + SPREAD_NOTE);

    private static final ConfigSection PORTS = S.section("ports",
            "Ports in general: their names, where a delivered or arriving ship appears and how deep the berths are");

    public static final ConfigValue<Integer> PORTS_SHIP_CLEARANCE = PORTS.intRange("ship_clearance", 3, 0, 16,
            "Blocks round a ship's footprint that must hold no sand, soil, stone or ice when a ship is delivered or "
                    + "appears at a port (ordered, granted, or an NPC ship leaving or reaching it)");
    public static final ConfigValue<Integer> PORTS_BERTH_DEPTH = PORTS.intRange("berth_depth", 3, 0, 16,
            "Blocks of water a ship needs under her keel at a port; new ports carve their berths this deep (below the "
                    + "draught of the largest shipped ship) and grow their pier where the water is shallower");
    public static final ConfigValue<Integer> PORTS_SHIP_SPOT_SEARCH = PORTS.intRange("ship_spot_search", 64, 0, 256,
            "How far (blocks over the water) a port looks from its berths for deep water when a berth itself is shallow "
                    + "or taken; 0 = the berths only");
    public static final ConfigValue<Boolean> PORTS_PIER_EXTENSION = PORTS.bool("pier_extension", true,
            "New ports lengthen their pier, jetty or quay by up to two sections where the water at its end is shallower "
                    + "than berth_depth (off = the pier keeps its length; ships still find deep water farther out)");
    public static final ConfigValue<Boolean> PORTS_CARVE_BERTHS = PORTS.bool("carve_berths", true,
            "New ports deepen the sea floor beside their berths to berth_depth under the largest ship's keel, over her "
                    + "footprint and clearance (only ground under the sea surface; the beach and the buildings stay)");
    /** STR17: read by {@code world.structure.Terraform#rules}. */
    public static final ConfigValue<Integer> PORTS_APRON_WIDTH = PORTS.intRange("apron_width", 2, 1, 7,
            "How many blocks of levelled ground a new port leaves round each building before the natural ground, the last "
                    + "of them a step up or down to it");
    /** STR17: read by {@code world.structure.SiteScore}, {@code PortStructure.plan} and {@code BerthBasins.carve}. */
    public static final ConfigValue<Boolean> PORTS_NATURAL_WATER_ONLY = PORTS.bool("natural_water_only", true,
            "A new port is only built where its pier, its berths and the water in front of them already lie over the sea, deep "
                    + "enough that at most max_basin_cut rows of sea floor need digging; dry land is never dug out for a harbour "
                    + "(off = the harbour may be dug wherever the sea surface is not ground, as before)");
    public static final ConfigValue<Integer> PORTS_PIER_SEA_RUN = PORTS.intRange("pier_sea_run", 40, 0, 128,
            "With natural_water_only on, how many blocks of open sea a new port's dock head must face from the shore out: "
                    + "the pier's length and room for a ship beyond it (0 = only the berths' water counts)");
    /** WG8: read by {@code world.structure.PortSeaReach} (the site search and {@code PortStructure.plan}). */
    public static final ConfigValue<Boolean> PORTS_SEA_CONNECTED_ONLY = PORTS.bool("sea_connected_only", true,
            "A new port is only built where the water in front of its pier connects to the open sea through water a ship "
                    + "can sail (the depth sea lanes need); ports on lakes and on bays reached only by shallow or narrow "
                    + "rivers are left out (off = any water will do, as before)");
    public static final ConfigValue<Integer> PORTS_SEA_REACH_CELLS = PORTS.intRange("sea_reach_cells", 48, 1, 256,
            "With sea_connected_only on, how far the open sea may lie from a new port, in steps of 64 blocks along the water");
    public static final ConfigValue<Integer> PORTS_SEA_CHECK_BUDGET = PORTS.intRange("sea_check_budget", 4000, 100, 100_000,
            "With sea_connected_only on, how many 64-block patches of water the check may look at for one port before it "
                    + "gives up and lets the port be built (larger = a sure answer on big waters, slower world generation)");
    /** STR16: read by {@code world.structure.BerthBasins} ({@code BasinProfile}) in {@code PortStructure.afterPlace}. */
    public static final ConfigValue<Integer> PORTS_BASIN_SLOPE = PORTS.intRange("basin_slope", 6, 0, 16,
            "Blocks over which a new port's deepened harbour floor rises back to the natural sea floor round the berths, and "
                    + "the beach and the quays slope down into it (0 = straight-sided basins dug to one depth)");
    public static final ConfigValue<Integer> PORTS_BASIN_STEP = PORTS.intRange("basin_step", 1, 1, 4,
            "The most rows the deepened harbour floor drops from one block to the next on its slopes");
    public static final ConfigValue<Boolean> PORTS_BASIN_FLOOR_FINISH = PORTS.bool("basin_floor_finish", true,
            "The deepened harbour floor gets the sand or gravel of the sea floor around it and its seagrass and kelp back "
                    + "(off = the bare ground left by the digging)");

    private static final ConfigSection TREASURE_MAPS = S.section("treasure_maps",
            "Treasure maps: blank maps bind to a pirate island's buried treasure and lead the way there");

    public static final ConfigValue<Boolean> TREASURE_MAPS_ENABLED = TREASURE_MAPS.bool("enabled", true,
            "Blank treasure maps bind to a treasure when used and fences sell them (off = blank maps stay blank, fences "
                    + "stop selling them; bound maps keep their picture)");
    public static final ConfigValue<Integer> TREASURE_MAP_SEARCH_RADIUS = TREASURE_MAPS.intRange("search_radius", 2000, 64, 30_000_000,
            "How far (blocks, to the island's centre) a blank map looks for a pirate island with an unfound treasure");

    public static final ConfigValue<Boolean> PORT_NAMES = PORTS.bool("names", true,
            "Ports show their proper names (\"Port Marlow\", \"Fort St. Anne\", \"Bone Cay\") wherever a port is named "
                    + "(off = the readable port id as before, \"Village 1192 1530\"; the names stay stored and commands accept both). "
                    + "Chat and commands follow a change at once, screens after the next join");

    private static final ConfigSection SPAWNS = S.section("spawn_weights",
            "Natural spawn weight of each mob (higher = more common, 0 = never spawns naturally)");

    public static final ConfigValue<Integer> SPAWN_WEIGHT_PIRATE = SPAWNS.intRange("pirate", 10, 0, 1000,
            "Spawn weight of pirates on pirate islands (0 = never spawn naturally)");
    public static final ConfigValue<Integer> SPAWN_WEIGHT_SAILOR = SPAWNS.intRange("sailor", 10, 0, 1000,
            "Spawn weight of sailors in seafarer villages (0 = never spawn naturally)");
    public static final ConfigValue<Integer> SPAWN_WEIGHT_NAVY_SOLDIER = SPAWNS.intRange("navy_soldier", 10, 0, 1000,
            "Spawn weight of navy soldiers at navy outposts (0 = never spawn naturally)");
    public static final ConfigValue<Integer> SPAWN_WEIGHT_NAVY_OFFICER = SPAWNS.intRange("navy_officer", 2, 0, 1000,
            "Spawn weight of navy officers at navy outposts (0 = never spawn naturally)");
    public static final ConfigValue<Integer> SPAWN_WEIGHT_SHARK = SPAWNS.intRange("shark", 4, 0, 1000,
            "Spawn weight of sharks in deep ocean biomes, compared to vanilla ocean mobs such as cod (15) and dolphins (2)");

    private WorldConfig() {
    }

    /** Loads the class so the values above are declared in time. Called from {@code registerConfig()}. */
    public static void init() {
    }

    /** The spread of each structure set, by config section name (WG5). */
    private static final List<Spread> SPREADS = List.of(
            new Spread("seafarer_village", SEAFARER_VILLAGE.spacing(), SEAFARER_VILLAGE_SEPARATION),
            new Spread("pirate_island", PIRATE_ISLAND.spacing(), PIRATE_ISLAND_SEPARATION),
            new Spread("navy_outpost", NAVY_OUTPOST.spacing(), NAVY_OUTPOST_SEPARATION),
            new Spread("wreck", WRECK.spacing(), WRECK_SEPARATION));

    /** The spacing and separation config values that a {@code configured_spread} placement names {@code name}. */
    public static Optional<Spread> spread(String name) {
        for (Spread s : SPREADS) {
            if (s.name().equals(name)) return Optional.of(s);
        }
        return Optional.empty();
    }

    /** Every name {@link #spread} knows. */
    public static List<String> spreadNames() {
        return SPREADS.stream().map(Spread::name).toList();
    }

    /** The placement values of a port kind (all three kinds have a placed structure since WG3). */
    public static Optional<PortPlacement> placement(PortKind kind) {
        return switch (kind) {
            case SEAFARER_VILLAGE -> Optional.of(SEAFARER_VILLAGE_PLACEMENT);
            case PIRATE_ISLAND -> Optional.of(PIRATE_ISLAND_PLACEMENT);
            case NAVY_OUTPOST -> Optional.of(NAVY_OUTPOST_PLACEMENT);
        };
    }
}
