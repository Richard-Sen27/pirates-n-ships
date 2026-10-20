package com.richardsenger.piratesnships.mob.village;

import com.richardsenger.piratesnships.trade.stall.StallKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Who lives and works in which piece of the seafarer village (LIFE1), pure like {@code HarborMasterPosts}: per piece
 * name its residents (role, workstations, stall), its beds and its seats, all in the piece's local coordinates (y 0 the
 * foundation row, so a ground floor stands at y 1; pieces face north, -z) and turned with the piece when placed
 * ({@link VillagePlan}). The coordinates are read off the BuildSpec sources in {@code art/structures/village/} (a work
 * post is the free block in front of the bench, rack, crate or counter, facing it).
 *
 * <table>
 *   <caption>Residents per piece</caption>
 *   <tr><th>piece</th><th>role</th><th>stations</th></tr>
 *   <tr><td>{@code house_small}, {@code house_tall}</td><td>villager</td><td>the crafting bench</td></tr>
 *   <tr><td>{@code house_garden}</td><td>villager</td><td>the crafting bench, the kitchen garden</td></tr>
 *   <tr><td>{@code house_fisher}</td><td>fishwife</td><td>the drying rack in the yard (then the fish market's counter)</td></tr>
 *   <tr><td>{@code net_loft}</td><td>net mender</td><td>the two nets drying under the loft</td></tr>
 *   <tr><td>{@code warehouse}</td><td>dockhand</td><td>the crates inside (then the pier's cargo)</td></tr>
 *   <tr><td>{@code shipwright}</td><td>shipwright</td><td>the bench, the grindstone</td></tr>
 *   <tr><td>{@code slipway}</td><td>shipwright</td><td>the bench, the hull on the slip</td></tr>
 *   <tr><td>{@code tavern}, {@code inn}</td><td>innkeeper</td><td>behind the bar</td></tr>
 *   <tr><td>{@code lighthouse}</td><td>lamplighter</td><td>the foot of the tower's ladder (and the lamp posts)</td></tr>
 *   <tr><td>{@code lighthouse_stone}</td><td>lamplighter</td><td>as the timber tower (STR12c)</td></tr>
 *   <tr><td>{@code fish_market}</td><td>vendor (fish)</td><td>behind the counter</td></tr>
 *   <tr><td>{@code street_square_market}</td><td>two vendors (provisions, chandlery)</td><td>behind each stall's counter</td></tr>
 * </table>
 * The well has no resident; the dock head keeps its harbor master ({@code mob.harbor}).
 *
 * <p>LIFE4 adds (the {@code extra_roles}): the chaplain in the {@code chapel} (beside the lectern, facing the pews, which
 * are his dusk seats), the cooper as the warehouse's second resident (its barrels), the washerwoman on the
 * {@code street_square_well} (at the well, then the nearest {@code deco_laundry} line), the old salt as the tavern's
 * second (a tavern seat all day, its second bed), the serving maid as the inn's second (the bar and the two tables, its
 * second bed) and the fisherman as the fisher's cottage's second (the net in the yard, then the pier's end). Children
 * ({@link #CHILD_HOMES}) live in the houses and stand at the doorstep when at home.
 *
 * <p>STR11 adds the town buildings: the {@code warehouse_large} (a dockhand at its crates and a cooper at its barrels,
 * like the warehouse), the {@code chandlery} and the {@code bakery} (a vendor behind the counter, the chandler's and the
 * baker's stall, a bed upstairs or at the back), the {@code smithy} (the smith at the anvil, then the forge), the
 * {@code customs_house} (the clerk: his ledger shelves, his desk chair as his first seat), the {@code row_houses} (three
 * villagers, each at the bench of his own house, his own bed and chair) and the {@code tower_house} (a villager), and the
 * {@code street_square_fountain} (the greengrocer's and the spice seller's stalls, benches round the fountain). The
 * {@code town_hall} has no resident; its council chairs are seats.
 *
 * <p>LIFE7: every work post names its {@link WorkKind} (the clip the villager plays there): the fishwife's rack and the
 * fisherman's rack {@code RACK}, the fish market's counter {@code BENCH}, the pier's end {@code FISH}, the nets
 * {@code MEND}, the crates, the pier's cargo and the kitchen garden {@code LIFT}, the bars {@code POUR}, the lectern
 * and the ledger shelves {@code READ}, the well {@code WASH} and the laundry line {@code RACK}, the anvil
 * {@code HAMMER}, the forge {@code FORGE}, the beacon {@code LAMP}; everything else (benches, counters, stalls, barrels,
 * the shipwright's hull, the maid's tables) {@code BENCH}.
 */
public final class ResidentPosts {

    /**
     * A place to stand (or sit): the block, the way the villager faces there and (LIFE7) what it does there, which picks
     * its work clip ({@link WorkKind#BENCH} where nothing else fits; meaningless for a seat or a market post).
     */
    public record Post(BlockPos pos, Direction facing, WorkKind kind) {
        public Post(BlockPos pos, Direction facing) {
            this(pos, facing, WorkKind.BENCH);
        }

        /** This post with the kind {@code kind}. */
        public Post with(WorkKind kind) {
            return new Post(pos, facing, kind);
        }
    }

    /** A bed: its foot block and its {@code facing} (from the foot to the head). */
    public record Bed(BlockPos foot, Direction facing) {
        public BlockPos head() {
            return foot.relative(facing);
        }
    }

    /**
     * One resident of a piece: its role, its workstations in schedule order, the stall it keeps ({@code null} for
     * none) and whether it sleeps in its own piece's bed of the same index (a house, the tavern) or in the nearest free
     * bed of the village.
     */
    public record Slot(VillageRole role, List<Post> work, @Nullable StallKind stall, boolean ownBed, boolean ownSeats) {
        public Slot(VillageRole role, List<Post> work, @Nullable StallKind stall, boolean ownBed) {
            this(role, work, stall, ownBed, false);
        }
    }

    public static final String HOUSE_SMALL = "house_small";
    public static final String HOUSE_TALL = "house_tall";
    public static final String HOUSE_GARDEN = "house_garden";
    public static final String HOUSE_FISHER = "house_fisher";
    public static final String NET_LOFT = "net_loft";
    public static final String WAREHOUSE = "warehouse";
    public static final String SHIPWRIGHT = "shipwright";
    public static final String SLIPWAY = "slipway";
    public static final String TAVERN = "tavern";
    public static final String INN = "inn";
    public static final String LIGHTHOUSE = "lighthouse";
    /** STR12c: the round stone tower; its floor inside the door is the timber beacon's ([3, 1, 2]). */
    public static final String LIGHTHOUSE_STONE = "lighthouse_stone";
    public static final String FISH_MARKET = "fish_market";
    public static final String MARKET_SQUARE = "street_square_market";
    public static final String WELL_SQUARE = "street_square_well";
    public static final String WELL = "well";
    public static final String PIER = "pier";
    public static final String CHAPEL = "chapel";
    public static final String LAUNDRY = "deco_laundry";
    // STR11
    public static final String TOWN_HALL = "town_hall";
    public static final String WAREHOUSE_LARGE = "warehouse_large";
    public static final String CHANDLERY = "chandlery";
    public static final String BAKERY = "bakery";
    public static final String SMITHY = "smithy";
    public static final String CUSTOMS_HOUSE = "customs_house";
    public static final String ROW_HOUSES = "row_houses";
    public static final String TOWER_HOUSE = "tower_house";
    public static final String FOUNTAIN_SQUARE = "street_square_fountain";

    private static Post post(int x, int y, int z, Direction facing) {
        return new Post(new BlockPos(x, y, z), facing);
    }

    /** LIFE7: a work post where the villager does {@code kind}. */
    private static Post post(int x, int y, int z, Direction facing, WorkKind kind) {
        return new Post(new BlockPos(x, y, z), facing, kind);
    }

    private static Bed bed(int x, int y, int z, Direction facing) {
        return new Bed(new BlockPos(x, y, z), facing);
    }

    private static Slot slot(VillageRole role, @Nullable StallKind stall, boolean ownBed, Post... work) {
        return new Slot(role, List.of(work), stall, ownBed);
    }

    /** LIFE4: a slot whose dusk seats are its own piece's first (the chaplain's pews, the old salt's tavern). */
    private static Slot seated(VillageRole role, boolean ownBed, Post... work) {
        return new Slot(role, List.of(work), null, ownBed, true);
    }

    private static final Direction N = Direction.NORTH, S = Direction.SOUTH, E = Direction.EAST, W = Direction.WEST;
    private static final WorkKind BENCH = WorkKind.BENCH, LIFT = WorkKind.LIFT, MEND = WorkKind.MEND, FISH = WorkKind.FISH,
            POUR = WorkKind.POUR, READ = WorkKind.READ, WASH = WorkKind.WASH, HAMMER = WorkKind.HAMMER, FORGE = WorkKind.FORGE,
            LAMP = WorkKind.LAMP, RACK = WorkKind.RACK;

    /** The residents of each piece. */
    public static final Map<String, List<Slot>> RESIDENTS = Map.ofEntries(
            Map.entry(HOUSE_SMALL, List.of(slot(VillageRole.VILLAGER, null, true, post(2, 1, 2, W)))),
            Map.entry(HOUSE_TALL, List.of(slot(VillageRole.VILLAGER, null, true, post(2, 1, 2, W)))),
            Map.entry(HOUSE_GARDEN, List.of(slot(VillageRole.VILLAGER, null, true, post(4, 1, 2, E), post(4, 1, 11, N, LIFT)))),
            Map.entry(HOUSE_FISHER, List.of(slot(VillageRole.FISHWIFE, null, true, post(9, 1, 4, E, RACK)),
                    slot(VillageRole.FISHERMAN, null, false, post(8, 1, 6, S, RACK)))),
            Map.entry(NET_LOFT, List.of(slot(VillageRole.NET_MENDER, null, false, post(3, 1, 4, E, MEND), post(2, 1, 3, N, MEND)))),
            Map.entry(WAREHOUSE, List.of(slot(VillageRole.DOCKHAND, null, false, post(3, 1, 2, W, LIFT), post(8, 1, 7, E, LIFT)),
                    slot(VillageRole.COOPER, null, false, post(8, 1, 3, E)))),
            Map.entry(SHIPWRIGHT, List.of(slot(VillageRole.SHIPWRIGHT, StallKind.SHIPWRIGHT, false, post(2, 1, 7, S), post(8, 1, 5, S)))),
            Map.entry(SLIPWAY, List.of(slot(VillageRole.SHIPWRIGHT, StallKind.SHIPWRIGHT, false, post(8, 1, 11, E), post(4, 1, 6, E)))),
            Map.entry(TAVERN, List.of(slot(VillageRole.INNKEEPER, null, true, post(6, 1, 7, S, POUR)),
                    seated(VillageRole.OLD_SALT, true, post(6, 1, 4, S)))),
            Map.entry(INN, List.of(slot(VillageRole.INNKEEPER, null, true, post(4, 1, 6, N, POUR)),
                    slot(VillageRole.SERVING_MAID, null, true, post(4, 1, 4, S, POUR), post(5, 1, 3, E), post(1, 1, 3, E)))),
            Map.entry(LIGHTHOUSE, List.of(slot(VillageRole.LAMPLIGHTER, null, false, post(3, 1, 2, S, LAMP)))),
            Map.entry(LIGHTHOUSE_STONE, List.of(slot(VillageRole.LAMPLIGHTER, null, false, post(3, 1, 2, S, LAMP)))),
            Map.entry(FISH_MARKET, List.of(slot(VillageRole.VENDOR, StallKind.FISH, false, post(4, 1, 3, N)))),
            Map.entry(MARKET_SQUARE, List.of(
                    slot(VillageRole.VENDOR, StallKind.PROVISIONS, false, post(4, 1, 7, E)),
                    slot(VillageRole.VENDOR, StallKind.CHANDLERY, false, post(10, 1, 8, W)))),
            Map.entry(CHAPEL, List.of(seated(VillageRole.CHAPLAIN, false, post(5, 1, 8, N, READ)))),
            Map.entry(WELL_SQUARE, List.of(slot(VillageRole.WASHERWOMAN, null, false, post(7, 1, 10, N, WASH)))),
            // STR11
            Map.entry(WAREHOUSE_LARGE, List.of(slot(VillageRole.DOCKHAND, null, false, post(3, 1, 6, W, LIFT), post(3, 1, 4, W, LIFT)),
                    slot(VillageRole.COOPER, null, false, post(9, 1, 9, E), post(9, 1, 5, E)))),
            Map.entry(CHANDLERY, List.of(slot(VillageRole.VENDOR, StallKind.CHANDLERY, true, post(5, 1, 6, N)))),
            Map.entry(BAKERY, List.of(slot(VillageRole.VENDOR, StallKind.BAKERY, true, post(5, 1, 5, N)))),
            Map.entry(SMITHY, List.of(slot(VillageRole.SMITH, null, true, post(7, 1, 4, S, HAMMER), post(10, 1, 6, S, FORGE)))),
            Map.entry(CUSTOMS_HOUSE, List.of(seated(VillageRole.CLERK, true, post(2, 1, 7, S, READ)))),
            Map.entry(ROW_HOUSES, List.of(slot(VillageRole.VILLAGER, null, true, post(3, 1, 3, E)),
                    slot(VillageRole.VILLAGER, null, true, post(8, 1, 3, E)),
                    slot(VillageRole.VILLAGER, null, true, post(13, 1, 3, E)))),
            Map.entry(TOWER_HOUSE, List.of(slot(VillageRole.VILLAGER, null, true, post(2, 1, 2, W)))),
            Map.entry(FOUNTAIN_SQUARE, List.of(
                    slot(VillageRole.VENDOR, StallKind.GREENGROCER, false, post(3, 1, 4, E)),
                    slot(VillageRole.VENDOR, StallKind.SPICES, false, post(13, 1, 4, W)))));

    /** The beds of each piece (foot, foot-to-head facing). */
    public static final Map<String, List<Bed>> BEDS = Map.ofEntries(
            Map.entry(HOUSE_SMALL, List.of(bed(5, 1, 5, S))),
            Map.entry(HOUSE_TALL, List.of(bed(3, 5, 5, S), bed(5, 5, 5, S))),
            Map.entry(HOUSE_GARDEN, List.of(bed(5, 1, 4, S))),
            Map.entry(HOUSE_FISHER, List.of(bed(1, 1, 4, S))),
            Map.entry(TAVERN, List.of(bed(9, 6, 3, N), bed(9, 6, 7, S))),
            Map.entry(INN, List.of(bed(4, 5, 5, S), bed(6, 5, 5, S))),
            // STR11
            Map.entry(CHANDLERY, List.of(bed(7, 5, 6, S))),
            Map.entry(BAKERY, List.of(bed(1, 1, 6, S))),
            Map.entry(SMITHY, List.of(bed(1, 1, 6, S))),
            Map.entry(CUSTOMS_HOUSE, List.of(bed(6, 5, 5, S))),
            Map.entry(ROW_HOUSES, List.of(bed(2, 5, 3, S), bed(7, 5, 3, S), bed(12, 5, 3, S))),
            Map.entry(TOWER_HOUSE, List.of(bed(2, 9, 3, S))));

    /**
     * The seats of each piece (a stair seat, and the way its sitter faces: away from the stair's back): the tavern's and
     * the inn's chairs at their tables, the benches of the squares and the well, the chair of each house.
     */
    public static final Map<String, List<Post>> SEATS = Map.ofEntries(
            Map.entry(TAVERN, List.of(post(2, 1, 3, E), post(4, 1, 3, W), post(6, 1, 3, E), post(8, 1, 3, W),
                    post(5, 1, 5, S), post(8, 1, 5, S), post(1, 1, 8, S))),
            Map.entry(INN, List.of(post(6, 1, 2, N), post(3, 1, 3, W), post(7, 1, 3, W))),
            Map.entry(HOUSE_SMALL, List.of(post(2, 1, 4, W))),
            Map.entry(HOUSE_TALL, List.of(post(2, 1, 4, W))),
            Map.entry(HOUSE_GARDEN, List.of(post(4, 1, 3, E))),
            Map.entry(HOUSE_FISHER, List.of(post(2, 1, 3, W))),
            Map.entry(WELL_SQUARE, List.of(post(7, 1, 5, S), post(4, 1, 8, E), post(10, 1, 8, W))),
            Map.entry(MARKET_SQUARE, List.of(post(10, 1, 12, N), post(11, 1, 12, N))),
            Map.entry(WELL, List.of(post(0, 1, 3, E))),
            Map.entry(CHAPEL, List.of(post(1, 1, 3, S), post(2, 1, 3, S), post(6, 1, 3, S), post(7, 1, 3, S),
                    post(1, 1, 5, S), post(2, 1, 5, S), post(6, 1, 5, S), post(7, 1, 5, S),
                    post(1, 1, 7, S), post(2, 1, 7, S), post(6, 1, 7, S), post(7, 1, 7, S))),
            // STR11: the clerk's desk chair is his first seat (his slot sits in his own piece's seats first)
            Map.entry(TOWN_HALL, List.of(post(4, 5, 5, S), post(6, 5, 5, S), post(8, 5, 5, S), post(4, 5, 7, N), post(6, 5, 7, N),
                    post(8, 5, 7, N), post(9, 5, 6, W), post(9, 1, 8, E), post(9, 1, 9, E))),
            Map.entry(BAKERY, List.of(post(8, 1, 0, N))),
            Map.entry(CUSTOMS_HOUSE, List.of(post(3, 1, 6, N), post(3, 5, 3, W))),
            Map.entry(ROW_HOUSES, List.of(post(1, 1, 4, N), post(6, 1, 4, N), post(11, 1, 4, N))),
            Map.entry(TOWER_HOUSE, List.of(post(2, 1, 4, W))),
            Map.entry(FOUNTAIN_SQUARE, List.of(post(4, 1, 9, E), post(4, 1, 10, E), post(12, 1, 9, W), post(12, 1, 10, W))));

    /** The fishwife's place at the fish market's counter, beside its vendor. */
    public static final Post FISH_MARKET_HELPER = post(2, 1, 3, N, BENCH);

    /** The dockhand's place on the pier: on the deck at its landward end, at the barrels waiting to be loaded. */
    public static final List<Post> PIER_POSTS = List.of(post(2, 6, 16, W, LIFT), post(4, 6, 16, E, LIFT));

    /** LIFE4: the fisherman's place at the pier's seaward end, facing the sea (deck y 5, between the lantern posts). */
    public static final Post PIER_END = post(2, 6, 0, N, FISH);

    /** LIFE4: the washerwoman's place at a laundry line ({@code deco_laundry}), facing the sheets. */
    public static final Post LAUNDRY_POST = post(3, 1, 2, N, RACK);

    /** LIFE4: where the chaplain and the children stroll about a square or the well. */
    public static final Map<String, Post> SQUARE_POSTS = Map.of(
            WELL_SQUARE, post(7, 1, 11, N),
            MARKET_SQUARE, post(7, 1, 10, N),
            WELL, post(3, 1, 1, S),
            FOUNTAIN_SQUARE, post(8, 1, 13, N));

    /**
     * LIFE4: the stall posts of the midday market visit, the customers' side of each counter facing it: the market
     * square's provisions (counter x 5) and chandler (counter x 9), the fish market's counter (z 2) at two places.
     */
    public static final Map<String, List<Post>> MARKET_POSTS = Map.of(
            MARKET_SQUARE, List.of(post(6, 1, 7, W), post(8, 1, 8, E)),
            FISH_MARKET, List.of(post(3, 1, 1, S), post(5, 1, 1, S)),
            // STR11: the fountain square's two stalls, the chandlery's and the bakery's counters
            FOUNTAIN_SQUARE, List.of(post(5, 1, 4, W), post(11, 1, 4, E)),
            CHANDLERY, List.of(post(4, 1, 4, S), post(6, 1, 4, S)),
            BAKERY, List.of(post(4, 1, 3, S), post(6, 1, 3, S)));

    /** LIFE4: where a child stands by the market at midday (out of the visitors' way). */
    public static final Map<String, Post> MARKET_WATCH = Map.of(
            MARKET_SQUARE, post(7, 1, 11, N),
            FISH_MARKET, post(4, 1, 0, S),
            FOUNTAIN_SQUARE, post(6, 1, 6, W));

    /** LIFE4: the houses children live in and the doorstep where a child stands at home (beside the door, outside). */
    public static final Map<String, Post> CHILD_HOMES = Map.of(
            HOUSE_SMALL, post(4, 1, 0, N),
            HOUSE_TALL, post(4, 1, 0, N),
            HOUSE_GARDEN, post(4, 1, 0, N),
            HOUSE_FISHER, post(3, 1, 0, N),
            // STR11
            ROW_HOUSES, post(6, 1, 0, N),
            TOWER_HOUSE, post(4, 1, 0, N));

    /**
     * The free 2×2 spot of the market square for the market notice board (NB2): x 3..4, z 11..12, south of the
     * provisions stall; paved and open above. LIFE1 places nothing there.
     */
    public static final BlockPos NOTICE_BOARD_SPOT_MIN = new BlockPos(3, 1, 11);
    public static final BlockPos NOTICE_BOARD_SPOT_MAX = new BlockPos(4, 3, 12);

    private ResidentPosts() {
    }

    /** The residents of piece {@code name} (none for a piece nobody lives in). */
    public static List<Slot> residentsOf(String name) {
        return RESIDENTS.getOrDefault(name, List.of());
    }

    /** The roles of the residents of piece {@code name}, in slot order: the building picks the outfit. */
    public static List<VillageRole> rolesOf(String name) {
        return residentsOf(name).stream().map(Slot::role).toList();
    }

    public static List<Bed> bedsOf(String name) {
        return BEDS.getOrDefault(name, List.of());
    }

    public static List<Post> seatsOf(String name) {
        return SEATS.getOrDefault(name, List.of());
    }
}
