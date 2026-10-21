package com.richardsenger.piratesnships.ship.template;

import com.richardsenger.piratesnships.sailing.sail.BlockPoint;
import com.richardsenger.piratesnships.sailing.sail.CleatLookup;
import com.richardsenger.piratesnships.sailing.sail.StayLinker;
import com.richardsenger.piratesnships.sailing.sail.StayRules;
import com.richardsenger.piratesnships.sailing.sail.TriangularSail;
import com.richardsenger.piratesnships.ship.rigging.RatlineNetRules;
import com.richardsenger.piratesnships.worldsim.materialize.GunStocking;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The cutter (SHIP4a, art/schematics/cutter.py) in its committed structures: the armed cutters differ from the plain one
 * only by a gun a side behind an open bulwark port (its crew's place north of the muzzle free), the shot locker in the
 * hold within the gun crews' supply range of both guns and two swivel guns on the taffrail's corner posts in the plain
 * cutter's lanterns' place; every cutter crowns her mast with the crow's nest, flies the flag from an ensign staff aft,
 * climbs to the nest by a fan of three ratline nets a side from the quarterdeck rails (no ladder ratlines), and rigs a
 * boomed mainsail abaft the mast and a jib forward of it from the stays her template names; the nets keep out of both
 * sails' planes; her price counts her blocks. Reads the committed {@code .nbt} files ({@code SchemToStructureTest} pins
 * them to their schematics).
 */
class CutterLayoutTest {

    private static final int SUPPLY_RANGE = 4;
    private static final String CANNON = "pirates_n_ships:cannon";
    private static final String MAST = "minecraft:spruce_log[axis=y]";
    private static final String DECK = "minecraft:spruce_planks";
    private static final int MAST_X = 3, MAST_Z = 8, MAST_TOP = 20;
    private static final BlockPos NEST = new BlockPos(MAST_X, MAST_TOP + 1, MAST_Z);
    private static final BlockPos LOCKER = new BlockPos(3, 3, 10);
    private static final List<BlockPos> SWIVELS = List.of(new BlockPos(1, 9, 19), new BlockPos(5, 9, 19));
    private static final BlockPos ENSIGN = new BlockPos(2, 9, 19);
    /** The mainsail: head and boom on the mast's after face, the tack on the boomkin over the transom (SHIP5). */
    private static final BlockPoint MAIN_HEAD = new BlockPoint(3, 20, 9), BOOM = new BlockPoint(3, 10, 9),
            MAIN_TACK = new BlockPoint(3, 10, 21);
    /** The jib: head and clew on the mast's fore face, the tack on the bowsprit's tip (SHIP5). */
    private static final BlockPoint JIB_HEAD = new BlockPoint(3, 20, 7), JIB_CLEW = new BlockPoint(3, 7, 7),
            JIB_TACK = new BlockPoint(3, 7, 0);
    /** The staysail (SHIP5): head and clew on the mast's port face, the tack on a post on the bow's port bulwark. */
    private static final BlockPoint STAY_HEAD = new BlockPoint(2, 18, 8), STAY_CLEW = new BlockPoint(2, 7, 8),
            STAY_TACK = new BlockPoint(2, 7, 4);
    /** 0.5 x 10 (head to boom) x 12 (boom to tack along the ship); the jib 0.5 x 13 x 7; the staysail 0.5 x 11 x 4. */
    private static final double MAIN_AREA = 60.0, JIB_AREA = 45.5, STAY_AREA = 22.0;
    /** rigging.net_max_length, net_min_pitch and net_max_spread at their defaults (as in BrigLayoutTest). */
    private static final double NET_MAX_LENGTH = 32.0, NET_MIN_PITCH = 30.0, NET_MAX_SPREAD = 6.0;

    @BeforeAll
    static void findRoot() {
        Assumptions.assumeTrue(ArmedSloopLayoutTest.shipsRoot() != null, "ship structures not found above the working directory");
    }

    private static Map<BlockPos, String> blocks(String name) throws IOException {
        return ArmedSloopLayoutTest.blocks(name);
    }

    private static String cannon(String facing, String part) {
        return CANNON + "[facing=" + facing + ",load=empty,part=" + part + "]";
    }

    /** The expected changes from the cutter: new cell -> state (every one a change). */
    private static Map<BlockPos, String> expectedChanges() {
        Map<BlockPos, String> out = new TreeMap<>();
        out.put(new BlockPos(0, 5, 10), "pirates_n_ships:dark_oak_bulwark_port[facing=west,open=true,propped=false,waterlogged=false]");
        out.put(new BlockPos(1, 5, 10), cannon("west", "front"));
        out.put(new BlockPos(2, 5, 10), cannon("west", "rear"));
        out.put(new BlockPos(6, 5, 10), "pirates_n_ships:dark_oak_bulwark_port[facing=east,open=true,propped=false,waterlogged=false]");
        out.put(new BlockPos(5, 5, 10), cannon("east", "front"));
        out.put(new BlockPos(4, 5, 10), cannon("east", "rear"));
        out.put(LOCKER, "minecraft:barrel[facing=up,open=false]");
        out.put(LOCKER.below(), DECK);
        for (BlockPos s : SWIVELS) out.put(s, "pirates_n_ships:swivel_gun");
        return out;
    }

    @ParameterizedTest
    @ValueSource(strings = {"navy_cutter_armed", "pirate_cutter_armed"})
    void onlyTheGunsPortsLockerAndSwivelsDiffer(String name) throws IOException {
        Map<BlockPos, String> base = blocks("cutter");
        Map<BlockPos, String> armed = blocks(name);
        Map<BlockPos, String> expected = expectedChanges();
        Set<BlockPos> all = new HashSet<>(base.keySet());
        all.addAll(armed.keySet());
        List<String> unexpected = new ArrayList<>();
        for (BlockPos p : all) {
            String was = base.get(p), now = armed.get(p);
            if (expected.containsKey(p)) {
                if (!Objects.equals(now, expected.get(p))) unexpected.add(p.toShortString() + ": " + now + ", expected " + expected.get(p));
            } else if (!Objects.equals(was, now)) {
                unexpected.add(p.toShortString() + ": " + was + " -> " + now);
            }
        }
        assertTrue(unexpected.isEmpty(), String.join("\n", unexpected));
        // the ports were bulwark, the swivels took the lanterns' posts, the guns and the locker stand on free cells
        assertEquals("minecraft:dark_oak_planks", base.get(new BlockPos(0, 5, 10)));
        assertEquals("minecraft:dark_oak_planks", base.get(new BlockPos(6, 5, 10)));
        for (BlockPos s : SWIVELS) {
            assertEquals("pirates_n_ships:ship_lantern[face=floor,facing=north]", base.get(s), "the plain cutter's lantern at " + s);
            assertTrue(armed.get(s.below()).startsWith("pirates_n_ships:dark_oak_railing["), "the swivel at " + s + " is not on the taffrail");
        }
        for (BlockPos p : List.of(new BlockPos(1, 5, 10), new BlockPos(2, 5, 10), new BlockPos(4, 5, 10), new BlockPos(5, 5, 10),
                LOCKER, LOCKER.below())) {
            assertEquals(null, base.get(p), "cell " + p + " was not free");
        }
        assertEquals(base.size() + 6, armed.size(), "the armed cutter's block count");
    }

    /** Both guns stand on the waist deck facing outboard behind an open port, their crews' place free, the locker feeds both. */
    @ParameterizedTest
    @ValueSource(strings = {"navy_cutter_armed", "pirate_cutter_armed"})
    void everyGunIsSuppliedAndFiresThroughAPort(String name) throws IOException {
        Map<BlockPos, String> armed = blocks(name);
        List<BlockPos> guns = new ArrayList<>();
        armed.forEach((p, s) -> {
            if (s.startsWith(CANNON) && s.contains("part=front")) guns.add(p);
        });
        guns.sort(BlockPos::compareTo);
        assertEquals(List.of(new BlockPos(1, 5, 10), new BlockPos(5, 5, 10)), guns);
        for (BlockPos g : guns) {
            boolean west = armed.get(g).contains("facing=west");
            BlockPos ahead = west ? g.west() : g.east();
            BlockPos rear = west ? g.east() : g.west();
            assertTrue(armed.get(ahead).contains("bulwark_port[facing=" + (west ? "west" : "east") + ",open=true"), "no open port ahead of " + g);
            assertTrue(armed.get(rear).startsWith(CANNON) && armed.get(rear).contains("part=rear"), "no rear behind " + g);
            assertEquals(DECK, armed.get(g.below()), "gun " + g + " stands on no deck");
            assertEquals(DECK, armed.get(rear.below()), "rear of " + g + " stands on no deck");
            assertEquals(null, armed.get(g.above()), "the barrel of " + g + " runs into a block");
            // the gun crew's place (StationSpot: the muzzle's first free side, north first): free, two high, on the deck
            assertEquals(null, armed.get(g.north()), "the crew's place north of " + g + " is taken");
            assertEquals(null, armed.get(g.north().above()), "no head room at the crew's place of " + g);
            assertEquals(DECK, armed.get(g.north().below()));
        }
        // the centre lane between the two carriages stays open
        assertEquals(null, armed.get(new BlockPos(3, 5, 10)));
        assertEquals(null, armed.get(new BlockPos(3, 6, 10)));
        int[] lockerOf = GunStocking.lockerOf(guns, List.of(LOCKER), SUPPLY_RANGE);
        for (int i = 0; i < guns.size(); i++) assertEquals(0, lockerOf[i], "gun " + guns.get(i) + " is out of reach of the locker");
        assertTrue(armed.get(LOCKER).startsWith("minecraft:barrel") && armed.get(LOCKER.above()) != null, "no barrel under the deck");
    }

    /** The nest stands on the mast top with nothing above it; the flag flies from a two-block ensign staff aft. */
    @ParameterizedTest
    @ValueSource(strings = {"cutter", "navy_cutter_armed", "pirate_cutter_armed"})
    void theNestCrownsTheMastAndTheFlagFliesAft(String name) throws IOException {
        Map<BlockPos, String> ship = blocks(name);
        assertEquals("pirates_n_ships:crows_nest", ship.get(NEST));
        assertEquals(MAST, ship.get(NEST.below()), "the nest does not stand on the mast");
        for (int y = NEST.getY() + 1; y < NEST.getY() + 4; y++) {
            assertEquals(null, ship.get(new BlockPos(NEST.getX(), y, NEST.getZ())), "something above the nest at y " + y);
        }
        for (int y = 1; y <= MAST_TOP; y++) assertEquals(MAST, ship.get(new BlockPos(MAST_X, y, MAST_Z)), "the mast is broken at y " + y);
        assertEquals("pirates_n_ships:flagpole[facing=north,flag=none,part=bottom]", ship.get(ENSIGN));
        assertEquals("pirates_n_ships:flagpole[facing=north,flag=none,part=top]", ship.get(ENSIGN.above()));
        assertTrue(ship.get(ENSIGN.below()).startsWith("pirates_n_ships:dark_oak_railing["), "the ensign staff does not stand on the taffrail");
        assertEquals(2, ship.values().stream().filter(s -> s.startsWith("pirates_n_ships:flagpole")).count(), "one two-block staff");
        BlockPos head = ENSIGN.above();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx != 0 || dz != 0) assertEquals(null, ship.get(head.offset(dx, 0, dz)), "the flag's cloth runs into a block");
            }
        }
    }

    /**
     * Each side's nets (SHIP3's way): three latches on the quarterdeck's side rail (each on a railing railed on the latch's
     * edge, the quarterdeck inboard of it free to stand on, the cell forward of it free), all to one mast hoop on the
     * mast's top block right under the nest; every strand within the default length and pitch; the three join into one
     * sheet whose cells are all free; the cell over the hoop free and beside the nest.
     */
    @ParameterizedTest
    @ValueSource(strings = {"cutter", "navy_cutter_armed", "pirate_cutter_armed"})
    void eachNetClimbsFromTheQuarterdeckToTheNest(String name) throws IOException {
        Map<BlockPos, String> ship = blocks(name);
        assertEquals(6, ShipTemplates.CUTTER_NETS.size());
        for (ShipTemplate t : List.of(ShipTemplates.CUTTER, ShipTemplates.NAVY_CUTTER_ARMED, ShipTemplates.PIRATE_CUTTER_ARMED)) {
            assertEquals(ShipTemplates.CUTTER_NETS, t.nets());
        }
        for (ShipTemplate.Net n : ShipTemplates.CUTTER_NETS) {
            String latch = ship.get(n.a());
            assertTrue(String.valueOf(latch).startsWith("pirates_n_ships:railing_latch"), "no latch at " + n.a() + ": " + latch);
            String facing = BrigLayoutTest.facingOf(latch);
            String rail = ship.get(n.a().below());
            assertTrue(rail.startsWith("pirates_n_ships:dark_oak_railing[") && rail.contains(facing + "=true"),
                    "the latch at " + n.a() + " is not on its railing's edge: " + rail);
            BlockPos inboard = facing.equals("west") ? n.a().below().east() : n.a().below().west();
            assertEquals(null, ship.get(inboard), "no deck to stand on beside the net's foot at " + inboard);
            assertEquals(DECK, ship.get(inboard.below()), "no quarterdeck under " + inboard);
            assertEquals(null, ship.get(n.a().north()), "the cell forward of the latch at " + n.a() + " is taken");
            String hoop = ship.get(n.b());
            assertTrue(String.valueOf(hoop).startsWith("pirates_n_ships:mast_hoop"), "no hoop at " + n.b() + ": " + hoop);
            assertEquals(new BlockPos(MAST_X, MAST_TOP, MAST_Z), BrigLayoutTest.facingOf(hoop).equals("west") ? n.b().east() : n.b().west(),
                    "the hoop at " + n.b() + " is not on the mast's top block");
            BlockPos over = n.b().above();
            assertEquals(null, ship.get(over), "the top exit over the hoop is blocked");
            assertEquals(null, ship.get(over.above()), "no head room at the top exit");
            assertEquals(1, over.distManhattan(NEST), "the top exit is not beside the nest");
            RatlineNetRules.Point ra = BrigLayoutTest.latchRing(n.a(), facing);
            RatlineNetRules.Point rb = BrigLayoutTest.hoopRing(n.b(), BrigLayoutTest.facingOf(hoop));
            assertEquals(RatlineNetRules.Verdict.OK, RatlineNetRules.check(ra, rb, NET_MAX_LENGTH, NET_MIN_PITCH), "net " + n);
        }
        Map<Integer, BrigLayoutTest.Side> sides = BrigLayoutTest.sides(ship, ShipTemplates.CUTTER_NETS);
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
                // out of the sails' plane (x 3): the mainsail abaft the mast and the jib forward of it hang there
                assertNotEquals(MAST_X, p.getX(), "a net cell in the sails' plane at " + p);
            }
        }
    }

    /** SHIP3: no ladder ratlines aboard any cutter. */
    @ParameterizedTest
    @ValueSource(strings = {"cutter", "navy_cutter_armed", "pirate_cutter_armed"})
    void noLadderRatlinesAboard(String name) throws IOException {
        assertTrue(blocks(name).values().stream().noneMatch(s -> s.startsWith("pirates_n_ships:ratlines")), "ladder ratlines aboard " + name);
    }

    private static CleatLookup cleats(Map<BlockPos, String> ship) {
        return (x, y, z) -> {
            String s = ship.get(new BlockPos(x, y, z));
            if (s == null) return CleatLookup.Cell.AIR;
            if (s.startsWith("pirates_n_ships:cleat")) return CleatLookup.Cell.CLEAT;
            if (s.startsWith("pirates_n_ships:boom")) return CleatLookup.Cell.BOOM;
            if (s.startsWith("pirates_n_ships:yard")) return CleatLookup.Cell.YARD;
            return s.equals(MAST) ? CleatLookup.Cell.MAST : CleatLookup.Cell.OTHER;
        };
    }

    /**
     * The two sails by the pure sail rule (F5b, SAIL5) from the stays the template names: the mainsail's clew search from
     * its head down the mast's after face finds the boom (a boomed sail of {@link #MAIN_AREA}); the jib's from its head
     * down the fore face finds the clew cleat over the deck (a plain fore-and-aft sail of {@link #JIB_AREA}); the boom
     * sits on the mast, centred, over the quarterdeck's heads; the tack cleats stand on a post and the bowsprit; there are
     * no yards (a cutter carries no square sail).
     */
    @ParameterizedTest
    @ValueSource(strings = {"cutter", "navy_cutter_armed", "pirate_cutter_armed"})
    void theStaysMakeABoomedMainsailAndAJib(String name) throws IOException {
        Map<BlockPos, String> ship = blocks(name);
        assertEquals(List.of(new ShipTemplate.Stay(pos(MAIN_HEAD), pos(MAIN_TACK)), new ShipTemplate.Stay(pos(JIB_HEAD), pos(JIB_TACK)),
                new ShipTemplate.Stay(pos(STAY_HEAD), pos(STAY_TACK))), ShipTemplates.CUTTER_STAYS);
        for (ShipTemplate t : List.of(ShipTemplates.CUTTER, ShipTemplates.NAVY_CUTTER_ARMED, ShipTemplates.PIRATE_CUTTER_ARMED)) {
            assertEquals(ShipTemplates.CUTTER_STAYS, t.stays());
        }
        assertEquals("pirates_n_ships:cleat[face=wall,facing=south]", ship.get(pos(MAIN_HEAD)));
        assertEquals("pirates_n_ships:boom[facing=south,sheet=4,waterlogged=false]", ship.get(pos(BOOM)));
        assertEquals(MAST, ship.get(pos(BOOM).north()), "the boom is not on the mast");
        assertEquals("pirates_n_ships:cleat[face=floor,facing=north]", ship.get(pos(MAIN_TACK)));
        assertEquals("minecraft:stripped_dark_oak_log[axis=z]", ship.get(pos(MAIN_TACK).below()), "the mainsail's tack is not on the boomkin");
        for (int z = 20; z <= 21; z++) {
            assertEquals("minecraft:stripped_dark_oak_log[axis=z]", ship.get(new BlockPos(3, 9, z)), "the boomkin is broken at z " + z);
        }
        assertEquals("minecraft:stripped_dark_oak_log[axis=y]", ship.get(new BlockPos(3, 9, 19)), "the boomkin does not stand on its post");
        assertEquals("pirates_n_ships:cleat[face=wall,facing=north]", ship.get(pos(JIB_HEAD)));
        assertEquals("pirates_n_ships:cleat[face=wall,facing=north]", ship.get(pos(JIB_CLEW)));
        assertEquals("pirates_n_ships:cleat[face=floor,facing=north]", ship.get(pos(JIB_TACK)));
        assertEquals("minecraft:spruce_log[axis=z]", ship.get(pos(JIB_TACK).below()), "the jib's tack is not on the bowsprit");
        assertEquals("pirates_n_ships:cleat[face=wall,facing=west]", ship.get(pos(STAY_HEAD)));
        assertEquals("pirates_n_ships:cleat[face=wall,facing=west]", ship.get(pos(STAY_CLEW)));
        assertEquals(MAST, ship.get(pos(STAY_HEAD).east()), "the staysail's head is not on the mast");
        assertEquals("pirates_n_ships:cleat[face=floor,facing=north]", ship.get(pos(STAY_TACK)));
        assertEquals("minecraft:stripped_dark_oak_log[axis=y]", ship.get(pos(STAY_TACK).below()), "the staysail's tack is not on its post");
        assertEquals(8, ship.values().stream().filter(s -> s.startsWith("pirates_n_ships:cleat")).count(),
                "eight cleats: three heads, two clews, three tacks");
        assertEquals(1, ship.values().stream().filter(s -> s.startsWith("pirates_n_ships:boom")).count(), "one boom");
        assertTrue(ship.values().stream().noneMatch(s -> s.startsWith("pirates_n_ships:yard")), "a yard aboard");

        CleatLookup cells = cleats(ship);
        TriangularSail main = StayLinker.sail(cells, MAIN_HEAD, MAIN_TACK, StayRules.DEFAULTS);
        assertNotNull(main, "no mainsail between its head and tack");
        assertTrue(main.boomed(), "the mainsail is not boomed");
        assertEquals(BOOM, main.clew());
        assertEquals(MAIN_AREA, main.area(), 1e-9);
        TriangularSail jib = StayLinker.sail(cells, JIB_HEAD, JIB_TACK, StayRules.DEFAULTS);
        assertNotNull(jib, "no jib between its head and the bowsprit cleat");
        assertFalse(jib.boomed(), "the jib is boomed");
        assertEquals(JIB_CLEW, jib.clew());
        assertEquals(JIB_AREA, jib.area(), 1e-9);
        TriangularSail stay = StayLinker.sail(cells, STAY_HEAD, STAY_TACK, StayRules.DEFAULTS);
        assertNotNull(stay, "no staysail between its head and the bow cleat");
        assertEquals(STAY_CLEW, stay.clew());
        assertEquals(STAY_AREA, stay.area(), 1e-9);
        // the boom's foot clears the heads of the crew on the quarterdeck (floor y 7: a head reaches y 9.8)
        assertTrue(BOOM.y() >= 10 && MAIN_TACK.y() >= 9, "the boom swings through the crew's heads");
    }

    /** The price is made from the structure's blocks: 456 at the sloop's price per block, 275 doubloons, no guns (SHIP5). */
    @Test
    void thePriceCountsTheStructuresBlocks() throws IOException {
        Map<BlockPos, String> ship = blocks("cutter");
        assertEquals(ShipOrderMath.CUTTER_BLOCKS, ship.size(), "blocks");
        assertTrue(ship.values().stream().noneMatch(s -> s.startsWith(CANNON) || s.startsWith("pirates_n_ships:swivel")), "guns on the cutter");
        assertEquals(275, ShipOrderMath.cutterPrice());
        assertEquals(275, ShipTemplates.CUTTER.price());
        assertTrue(ShipOrderMath.cutterPrice() < ShipTemplates.STARTER_SLOOP_BASIC.price(), "the cutter is not cheaper than the sloops");
        assertTrue(ShipTemplates.CUTTER.orderable());
        assertFalse(ShipTemplates.NAVY_CUTTER_ARMED.orderable());
        assertFalse(ShipTemplates.PIRATE_CUTTER_ARMED.orderable());
        assertEquals("pirates_n_ships:helm[facing=south]", ship.get(ShipTemplates.CUTTER_HELM));
        // the waterline row is the wale (3), the deck (4) one row over it
        assertEquals("minecraft:stripped_dark_oak_log[axis=z]", ship.get(new BlockPos(0, ShipTemplates.CUTTER_WATERLINE, 12)));
        assertEquals(DECK, ship.get(new BlockPos(3, ShipTemplates.CUTTER_WATERLINE + 1, 11)));
    }

    private static BlockPos pos(BlockPoint p) {
        return new BlockPos(p.x(), p.y(), p.z());
    }
}
