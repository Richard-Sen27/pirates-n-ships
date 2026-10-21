package com.richardsenger.piratesnships.ship.template;

import com.richardsenger.piratesnships.sailing.sail.BlockPoint;
import com.richardsenger.piratesnships.sailing.sail.CleatLookup;
import com.richardsenger.piratesnships.sailing.sail.ClothGeometry;
import com.richardsenger.piratesnships.sailing.sail.SailShape;
import com.richardsenger.piratesnships.sailing.sail.SquareSail;
import com.richardsenger.piratesnships.sailing.sail.StayLinker;
import com.richardsenger.piratesnships.sailing.sail.StayRules;
import com.richardsenger.piratesnships.sailing.sail.TriangularSail;
import com.richardsenger.piratesnships.sailing.sail.YardLinker;
import com.richardsenger.piratesnships.sailing.sail.YardLookup;
import com.richardsenger.piratesnships.sailing.sail.YardRules;
import com.richardsenger.piratesnships.ship.rigging.RatlineNetRules;
import com.richardsenger.piratesnships.worldsim.voyage.VoyageRules;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The merchant cog (SHIP4b, art/schematics/merchant_cog.py) in its committed structure ({@code SchemToStructureTest}
 * pins it to its schematic), in the style of {@link ArmedSloopLayoutTest} and {@link BrigLayoutTest}: the block count
 * the price is made from, SHIP3's fittings aboard, no guns and no ladder ratlines; the cargo containers in the hold and
 * enough of them for a convoy's cargo; the hold closed in two rooms, each with a hatch and a ladder; the ballast low and
 * even; the yard rule, the one square sail and the jib; the ratline nets from the castle's rails to the hoops under the
 * nest with their sheet's cells free and clear of the cloth and the jib.
 */
class MerchantCogLayoutTest {

    private static final String NAME = "merchant_cog";
    private static final String MAST = "minecraft:spruce_log[axis=y]";
    private static final String DECK = "minecraft:spruce_planks";
    private static final String BALLAST = "minecraft:cobbled_deepslate";
    private static final int CX = 5, BEAM = 11, MAST_Z = 12, MAST_TOP = 21, YARD_Z = MAST_Z - 1, LOWER_YARD = 11, UPPER_YARD = 19;
    private static final int BULKHEAD = 14;
    private static final BlockPos NEST = new BlockPos(CX, MAST_TOP + 1, MAST_Z);
    private static final BlockPoint JIB_HEAD = new BlockPoint(CX, UPPER_YARD + 1, YARD_Z), JIB_CLEW = new BlockPoint(CX, LOWER_YARD - 1, YARD_Z),
            JIB_TACK = new BlockPoint(CX, 9, 1);
    /** The jib: 0.5 x 10 (head to clew) x 10 (clew to tack) since SHIP5 (40 before): small beside the sloop's 55. */
    private static final double JIB_AREA = 50.0;
    /** rigging.net_max_length, net_min_pitch and net_max_spread at their defaults (as in BrigLayoutTest). */
    private static final double NET_MAX_LENGTH = 32.0, NET_MIN_PITCH = 30.0, NET_MAX_SPREAD = 6.0;
    private static final float MAX_BELLY = 0.6f, FLUTTER = 0.15f;

    private static Map<BlockPos, String> ship;

    @BeforeAll
    static void load() throws IOException {
        Assumptions.assumeTrue(ArmedSloopLayoutTest.shipsRoot() != null, "ship structures not found above the working directory");
        ship = ArmedSloopLayoutTest.blocks(NAME);
    }

    private static long count(String prefix) {
        return ship.values().stream().filter(s -> s.startsWith(prefix)).count();
    }

    private static String at(int x, int y, int z) {
        return ship.get(new BlockPos(x, y, z));
    }

    @Test
    void thePriceCountsTheStructuresBlocks() {
        assertEquals(ShipOrderMath.MERCHANT_COG_BLOCKS, ship.size(), "blocks");
        assertEquals(ShipOrderMath.templatePrice(ShipOrderMath.MERCHANT_COG_BLOCKS, 0), ShipOrderMath.merchantCogPrice());
        assertEquals(ShipOrderMath.merchantCogPrice(), ShipTemplates.MERCHANT_COG.price());
        assertTrue(ShipTemplates.MERCHANT_COG.orderable(), "orderable");
        // 11 wide over all, the beam of the hull itself
        assertEquals(BEAM, ship.keySet().stream().mapToInt(BlockPos::getX).max().orElse(0) + 1);
        assertEquals(0, ship.keySet().stream().mapToInt(BlockPos::getX).min().orElse(-1));
    }

    /** No guns (merchants carry armed sailors, MOB5), no ladder ratlines (SHIP3), one helm where the definition says. */
    @Test
    void noGunsNoLadderRatlinesAndTheHelmOnTheCastle() {
        assertEquals(0, count("pirates_n_ships:cannon") + count("pirates_n_ships:swivel_gun"), "guns aboard");
        assertEquals(0, count("pirates_n_ships:ratlines"), "ladder ratlines aboard");
        assertEquals(1, count("pirates_n_ships:helm"));
        assertEquals("pirates_n_ships:helm[facing=south]", ship.get(ShipTemplates.MERCHANT_COG_HELM));
        assertEquals(DECK, ship.get(ShipTemplates.MERCHANT_COG_HELM.below()), "the helm does not stand on the castle deck");
        assertEquals(null, ship.get(ShipTemplates.MERCHANT_COG_HELM.south()), "no place for the helmsman");
    }

    /** SHIP3's detail set: every fitting is aboard. */
    @Test
    void shipThreesFittingsAreAboard() {
        Map<String, Integer> least = new java.util.LinkedHashMap<>();
        least.put("pirates_n_ships:ship_lantern", 8);
        least.put("pirates_n_ships:ships_bell", 1);
        least.put("pirates_n_ships:rope_coil", 2);
        least.put("pirates_n_ships:hammock", 4);
        least.put("pirates_n_ships:chart_table", 1);
        least.put("pirates_n_ships:dark_oak_nameplate", 3);
        least.put("pirates_n_ships:figurehead_lion", 1);
        least.put("pirates_n_ships:mooring_ring", 2);
        least.put("pirates_n_ships:dark_oak_railing", 40);
        least.put("minecraft:spruce_trapdoor", 3);
        least.put("pirates_n_ships:pantry", 1);
        least.put("pirates_n_ships:water_barrel", 1);
        least.put("pirates_n_ships:sea_chest", 1);
        least.put("pirates_n_ships:stern_window", 3);
        least.put("pirates_n_ships:capstan", 1);
        least.put("pirates_n_ships:sail_winch", 1);
        least.put("pirates_n_ships:bilge_pump", 2);
        least.put("pirates_n_ships:crows_nest", 1);
        List<String> missing = new ArrayList<>();
        least.forEach((id, n) -> {
            long c = count(id + "[") + ship.values().stream().filter(id::equals).count();
            if (c < n) missing.add(id + ": " + c + " < " + n);
        });
        assertTrue(missing.isEmpty(), String.join("\n", missing));
        // the flag on a two-block ensign staff on the taffrail, open air round its head
        BlockPos foot = new BlockPos(CX, 11, 24);
        assertEquals("pirates_n_ships:flagpole[facing=north,flag=none,part=bottom]", ship.get(foot));
        assertEquals("pirates_n_ships:flagpole[facing=north,flag=none,part=top]", ship.get(foot.above()));
        assertTrue(ship.get(foot.below()).startsWith("pirates_n_ships:dark_oak_railing["), "the staff does not stand on the taffrail");
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx != 0 || dz != 0) assertEquals(null, ship.get(foot.above().offset(dx, 0, dz)), "the flag's cloth runs into a block");
            }
        }
        // every floor lantern stands on a railing post
        ship.forEach((p, s) -> {
            if (s.equals("pirates_n_ships:ship_lantern[face=floor,facing=north]")) {
                String rail = ship.get(p.below());
                assertTrue(rail != null && rail.startsWith("pirates_n_ships:dark_oak_railing[") && rail.matches(".*post_[a-z]{2}=true.*"),
                        "a lantern without a railing under it at " + p);
            }
        });
    }

    /**
     * The hold's cargo containers (y 2..5): crates and barrels along both sides of both rooms, empty in the template; a
     * convoy carries up to {@link VoyageRules#MAX_CARGO_GOODS} goods, one good a container, so each room alone holds a
     * convoy's goods several times over.
     */
    @Test
    void theHoldIsStowedWithCargoContainers() {
        int fore = 0, aft = 0;
        for (Map.Entry<BlockPos, String> e : ship.entrySet()) {
            String s = e.getValue();
            if (!s.equals("pirates_n_ships:cargo_crate") && !s.equals("pirates_n_ships:cargo_barrel")) continue;
            BlockPos p = e.getKey();
            if (p.getY() < 2 || p.getY() > 5) continue;
            assertNotEquals(null, ship.get(p.below()), "a container on nothing at " + p);
            if (p.getZ() < BULKHEAD) fore++;
            else aft++;
        }
        assertTrue(fore >= 3 * VoyageRules.MAX_CARGO_GOODS && aft >= 3 * VoyageRules.MAX_CARGO_GOODS, "containers fore " + fore + ", aft " + aft);
        assertEquals(48, fore + aft, "containers in the hold");
        // the hold's centre lane and its ladders are free
        for (int y = 2; y <= 5; y++) {
            for (int z : new int[] {YARD_Z, BULKHEAD + 1}) {
                assertTrue(at(CX, y, z).startsWith("minecraft:ladder"), "no ladder at " + new BlockPos(CX, y, z));
            }
        }
    }

    /**
     * SH1b on the cog: the hold (y 2..5) is closed below the main deck, no air cell of it reached from outside through air
     * (ladders count as air), and the bulkhead at z 14 cuts it into two rooms, each with one ladder hatch.
     */
    @Test
    void theHoldIsClosedInTwoCompartments() {
        Predicate<BlockPos> open = p -> {
            String s = ship.get(p);
            return s == null || s.startsWith("minecraft:ladder");
        };
        Set<BlockPos> outside = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        BlockPos start = new BlockPos(-1, 0, -1);
        outside.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (n.getX() < -1 || n.getX() > BEAM || n.getY() < 0 || n.getY() > 5 || n.getZ() < -1 || n.getZ() > 27) continue;
                if (open.test(n) && outside.add(n)) queue.add(n);
            }
        }
        List<Set<BlockPos>> rooms = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        for (int y = 2; y <= 5; y++) {
            for (int z = 0; z < 27; z++) {
                for (int x = 1; x < BEAM - 1; x++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (!open.test(p) || outside.contains(p) || !seen.add(p)) continue;
                    Set<BlockPos> room = new HashSet<>(List.of(p));
                    ArrayDeque<BlockPos> q = new ArrayDeque<>(List.of(p));
                    while (!q.isEmpty()) {
                        BlockPos c = q.poll();
                        for (Direction d : Direction.values()) {
                            BlockPos n = c.relative(d);
                            if (n.getY() < 1 || n.getY() > 5) continue;
                            assertTrue(!outside.contains(n), "the hold is open to the sea at " + n);
                            if (open.test(n) && room.add(n)) {
                                seen.add(n);
                                q.add(n);
                            }
                        }
                    }
                    rooms.add(room);
                }
            }
        }
        rooms.sort(Comparator.comparingInt(r -> r.stream().mapToInt(BlockPos::getZ).min().orElse(0)));
        assertEquals(2, rooms.size(), "hold rooms " + rooms.stream().map(Set::size).toList());
        int[][] spans = {{0, BULKHEAD - 1}, {BULKHEAD + 1, 26}};
        for (int i = 0; i < 2; i++) {
            Set<BlockPos> room = rooms.get(i);
            int lo = spans[i][0], hi = spans[i][1];
            assertTrue(room.stream().allMatch(p -> p.getZ() >= lo && p.getZ() <= hi), "hold room " + i + " crosses the bulkhead");
            assertTrue(room.size() > 150, "a small hold room " + i + ": " + room.size());
            assertTrue(room.stream().anyMatch(p -> ship.getOrDefault(p, "").startsWith("minecraft:ladder")
                    && ship.getOrDefault(p.above(), "").startsWith("minecraft:spruce_trapdoor")), "no ladder hatch over hold room " + i);
        }
    }

    /**
     * Ballast stones only in the bottom and beside the keel (y 0 and 1), mirrored across the centre line, and every block
     * has its twin at 10 - x (a few light fittings excepted: the pumps, the cabin's table and pantry, the water barrel, the
     * hold's lanterns), so she has no list of her own.
     */
    @Test
    void theBallastLiesLowAndEven() {
        List<BlockPos> ballast = ship.entrySet().stream().filter(e -> e.getValue().equals(BALLAST)).map(Map.Entry::getKey).toList();
        assertTrue(ballast.size() >= 100, "ballast stones " + ballast.size());
        for (BlockPos b : ballast) {
            assertTrue(b.getY() <= 1, "ballast above the bottom at " + b);
            assertEquals(BALLAST, ship.get(new BlockPos(BEAM - 1 - b.getX(), b.getY(), b.getZ())), "the ballast at " + b + " has no twin");
        }
        Set<String> light = Set.of("pirates_n_ships:bilge_pump", "pirates_n_ships:chart_table", "pirates_n_ships:cargo_barrel",
                "pirates_n_ships:ship_lantern", "pirates_n_ships:pantry", "pirates_n_ships:water_barrel");
        List<String> uneven = new ArrayList<>();
        ship.forEach((p, s) -> {
            if (p.getX() == CX) return;
            String id = s.contains("[") ? s.substring(0, s.indexOf('[')) : s;
            String twin = ship.get(new BlockPos(BEAM - 1 - p.getX(), p.getY(), p.getZ()));
            String twinId = twin == null ? null : twin.contains("[") ? twin.substring(0, twin.indexOf('[')) : twin;
            if (!id.equals(twinId) && !light.contains(id) && (twinId == null || !light.contains(twinId))) uneven.add(p.toShortString() + " " + id + " | " + twinId);
        });
        assertTrue(uneven.isEmpty(), "uneven across the centre line:\n" + String.join("\n", uneven));
    }

    /**
     * The yard rule (PND3, TPL3): the mast runs unbroken from the keelson to its head, both yards stand in the column one
     * block forward of it and make one square sail (F5a), the jib's head and clew cleats sit right above the upper and
     * below the lower yard (F5b) and a rope to the bowsprit cleat makes a jib of {@link #JIB_AREA}.
     */
    @Test
    void theYardsStandForwardOfTheMastAndTheSailsSet() {
        for (int y = 1; y <= MAST_TOP; y++) assertEquals(MAST, at(CX, y, MAST_Z), "the mast is broken at y " + y);
        List<int[]> yards = new ArrayList<>();
        ship.forEach((p, s) -> {
            if (s.startsWith("pirates_n_ships:yard")) {
                assertEquals(YARD_Z, p.getZ(), "a yard off the column forward of the mast at " + p);
                yards.add(new int[] {p.getX(), p.getY(), p.getZ()});
            }
        });
        assertEquals(11 + 11, yards.size(), "yard blocks");
        YardLookup yardCells = (x, y, z) -> {
            String s = at(x, y, z);
            if (s == null) return YardLookup.Cell.AIR;
            if (s.startsWith("pirates_n_ships:yard")) return s.contains("axis=x") ? YardLookup.Cell.YARD_X : YardLookup.Cell.YARD_Z;
            return s.equals(MAST) ? YardLookup.Cell.MAST : YardLookup.Cell.OTHER;
        };
        List<SquareSail> sails = YardLinker.link(yardCells, yards, YardRules.DEFAULTS).sails();
        assertEquals(1, sails.size(), "square sails " + sails);
        SquareSail sail = sails.get(0);
        assertEquals(List.of(UPPER_YARD, LOWER_YARD, CX, YARD_Z), List.of(sail.upper().y(), sail.lower().y(), sail.upper().middleX(), sail.upper().middleZ()));

        CleatLookup cleatCells = (x, y, z) -> {
            String s = at(x, y, z);
            if (s == null) return CleatLookup.Cell.AIR;
            if (s.startsWith("pirates_n_ships:cleat")) return CleatLookup.Cell.CLEAT;
            if (s.startsWith("pirates_n_ships:yard")) return CleatLookup.Cell.YARD;
            return s.equals(MAST) ? CleatLookup.Cell.MAST : CleatLookup.Cell.OTHER;
        };
        assertEquals(3, count("pirates_n_ships:cleat"), "three cleats");
        for (BlockPoint c : List.of(JIB_HEAD, JIB_CLEW)) {
            BlockPos p = new BlockPos(c.x(), c.y(), c.z());
            assertEquals("pirates_n_ships:cleat[face=wall,facing=north]", ship.get(p), "no wall cleat at " + p);
            assertEquals(MAST, ship.get(p.south()), "the cleat at " + p + " is not on the mast");
        }
        BlockPos tack = new BlockPos(JIB_TACK.x(), JIB_TACK.y(), JIB_TACK.z());
        assertEquals("pirates_n_ships:cleat[face=floor,facing=north]", ship.get(tack), "no tack cleat at " + tack);
        assertEquals("minecraft:spruce_log[axis=z]", ship.get(tack.below()), "the tack is not on the bowsprit");
        assertEquals(JIB_CLEW, StayLinker.findClew(cleatCells, JIB_HEAD, JIB_TACK.y()), "the clew search does not pass the yards");
        TriangularSail jib = StayLinker.sail(cleatCells, JIB_HEAD, JIB_TACK, StayRules.DEFAULTS);
        assertNotNull(jib, "no jib between the head and the bowsprit cleat");
        assertEquals(JIB_AREA, jib.area(), 1e-9);
        // SHIP5: the definition rigs it on placement
        assertEquals(List.of(new ShipTemplate.Stay(new BlockPos(JIB_HEAD.x(), JIB_HEAD.y(), JIB_HEAD.z()), tack)),
                ShipTemplates.MERCHANT_COG.stays(), "the cog's stays");
    }

    /**
     * The nets (SHIP3's way): three latches a side on the castle's side rails (each on a railing railed on its edge, the
     * castle deck inboard of it free to stand on, the cell forward of it free), all to one mast hoop on the mast's top
     * block right under the nest; every strand within the default length and pitch; the three make one sheet whose cells
     * are free; the cell over each hoop is free and beside the nest.
     */
    @Test
    void eachNetClimbsFromTheCastleToTheNest() {
        List<ShipTemplate.Net> nets = ShipTemplates.MERCHANT_COG_NETS;
        assertEquals(6, nets.size());
        assertEquals(nets, ShipTemplates.MERCHANT_COG.nets());
        for (ShipTemplate.Net n : nets) {
            String latch = ship.get(n.a());
            assertTrue(String.valueOf(latch).startsWith("pirates_n_ships:railing_latch"), "no latch at " + n.a() + ": " + latch);
            String facing = BrigLayoutTest.facingOf(latch);
            String rail = ship.get(n.a().below());
            assertTrue(rail.startsWith("pirates_n_ships:dark_oak_railing[") && rail.contains(facing + "=true"),
                    "the latch at " + n.a() + " is not on its railing's edge: " + rail);
            BlockPos inboard = facing.equals("west") ? n.a().below().east() : n.a().below().west();
            assertEquals(null, ship.get(inboard), "no deck to stand on beside the net's foot at " + inboard);
            assertEquals(DECK, ship.get(inboard.below()), "no castle deck under " + inboard);
            assertEquals(null, ship.get(n.a().north()), "the cell forward of the latch at " + n.a() + " is taken");
            String hoop = ship.get(n.b());
            assertTrue(String.valueOf(hoop).startsWith("pirates_n_ships:mast_hoop"), "no hoop at " + n.b() + ": " + hoop);
            assertEquals(new BlockPos(CX, MAST_TOP, MAST_Z), BrigLayoutTest.facingOf(hoop).equals("west") ? n.b().east() : n.b().west());
            BlockPos over = n.b().above();
            assertEquals(null, ship.get(over), "the top exit over the hoop is blocked");
            assertEquals(null, ship.get(over.above()), "no head room at the top exit");
            assertEquals(1, over.distManhattan(NEST), "the top exit is not beside the nest");
            RatlineNetRules.Point ra = BrigLayoutTest.latchRing(n.a(), facing);
            RatlineNetRules.Point rb = BrigLayoutTest.hoopRing(n.b(), BrigLayoutTest.facingOf(hoop));
            assertEquals(RatlineNetRules.Verdict.OK, RatlineNetRules.check(ra, rb, NET_MAX_LENGTH, NET_MIN_PITCH), "net " + n);
        }
        Map<Integer, BrigLayoutTest.Side> sides = BrigLayoutTest.sides(ship, nets);
        assertEquals(2, sides.size(), "nets on both sides");
        for (BrigLayoutTest.Side s : sides.values()) {
            boolean[] joinable = new boolean[s.feet().size()];
            java.util.Arrays.fill(joinable, true);
            int[] partner = RatlineNetRules.sheetPartners(s.feet(), s.hubs(), joinable, NET_MAX_SPREAD);
            assertEquals(2, java.util.Arrays.stream(partner).filter(p -> p >= 0).count(), "the three strands do not make one sheet: "
                    + java.util.Arrays.toString(partner));
            List<RatlineNetRules.SheetCell> cells = RatlineNetRules.sheetCells(s.feet(), s.hubs(), s.cells(), partner, s.fittings());
            assertTrue(cells.size() > 20, "a thin sheet: " + cells.size());
            for (RatlineNetRules.SheetCell c : cells) {
                BlockPos p = new BlockPos(c.cell().x(), c.cell().y(), c.cell().z());
                assertEquals(null, ship.get(p), "the net's cell " + p + (c.fill() ? " (fill)" : "") + " is taken by " + ship.get(p));
            }
        }
    }

    /** The nets keep clear of the square sail's cloth (with its belly and flutter) and of the jib's plane x 5. */
    @Test
    void netsKeepClearOfTheClothAndTheJib() {
        int drop = UPPER_YARD - LOWER_YARD;
        ClothGeometry cloth = new ClothGeometry(true, 5.5f, 5.5f, 5.5f, 5.5f, drop);
        float reach = SailShape.cap(drop, MAX_BELLY) * (1f + SailShape.BREATH) + FLUTTER * 1.5f;
        double axisZ = YARD_Z + 0.5;
        for (BrigLayoutTest.Side s : BrigLayoutTest.sides(ship, ShipTemplates.MERCHANT_COG_NETS).values()) {
            for (List<RatlineNetRules.Cell> strand : s.cells()) {
                for (RatlineNetRules.Cell c : strand) {
                    assertNotEquals(CX, c.x(), "a net cell in the jib's plane at " + c);
                    assertTrue(c.z() > YARD_Z, "a net cell in or forward of the yards' plane at " + c);
                }
            }
            RatlineNetRules.Point hub = s.hubs().get(0);
            for (int k = 0; k + 1 < s.feet().size(); k++) {
                for (int i = 0; i <= 20; i++) {
                    for (int j = 0; j <= 20 - i; j++) {
                        double u = i / 20.0, v = j / 20.0, w = 1 - u - v;
                        RatlineNetRules.Point a = s.feet().get(k), b = s.feet().get(k + 1);
                        double y = w * hub.y() + u * a.y() + v * b.y();
                        double z = w * hub.z() + u * a.z() + v * b.z();
                        double depth = (UPPER_YARD + 0.5) - y;
                        if (depth < 0 || depth > drop) continue;
                        double standoff = cloth.clearance((float) depth, drop) + reach * Math.sin(Math.PI * depth / drop);
                        assertTrue(Math.abs(z - axisZ) > standoff, "the net meets the cloth at y " + y + ", z " + z);
                    }
                }
            }
        }
    }
}
