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
import com.richardsenger.piratesnships.worldsim.materialize.GunStocking;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The armed sloops (WS4c, TPL2) against the committed starter sloop structure: the only differences are the four guns
 * in the waist (master outboard facing out, rear inboard), a bulwark gun port in front of each muzzle (CAN4b; a bare gap before),
 * the shot locker in the hold on its stand, within the gun crews' supply range (4) of every gun, and (TPL2) the crow's
 * nest on the mast top where the flag was, the flag on an ensign staff on the taffrail, and (SHIP3, in place of RL1's
 * ladder ratlines) the ratline nets' fittings: railing latches on the quarterdeck's side rails and a mast hoop on each
 * side of the mast's top block right under the nest, whose nets (the template's {@code nets}, strung on placement)
 * make one sheet a side, climb into the nest and keep clear of the yards, the square sail's cloth and the jib. TPL3: all three sloops follow the yard rule (the yards one block forward of the
 * mast) and keep a working jib whose head and clew cleats sit above the upper and below the lower yard. Reads the
 * committed {@code .nbt} files ({@code SchemToStructureTest} pins them to their schematics).
 */
class ArmedSloopLayoutTest {

    private static final int SUPPLY_RANGE = 4;
    private static final String CANNON = "pirates_n_ships:cannon";
    private static final BlockPos LOCKER = new BlockPos(4, 3, 14);
    /** The mast column (x, z) and its top block; the nest sits on it. */
    private static final int MAST_X = 4, MAST_Z = 13, MAST_TOP = 19;
    private static final BlockPos NEST = new BlockPos(MAST_X, MAST_TOP + 1, MAST_Z);
    /** The ensign staff on the taffrail rail (2, 8, 27); SHIP5 moved it off the centre line, where the mainsail's tack post stands. */
    private static final BlockPos ENSIGN = new BlockPos(2, 9, 27);
    /** rigging.net_max_length, net_min_pitch and net_max_spread at their defaults (as in BrigLayoutTest). */
    private static final double NET_MAX_LENGTH = 32.0, NET_MIN_PITCH = 30.0, NET_MAX_SPREAD = 6.0;
    /**
     * The square sail: yards along x at z 12, one block forward of the mast (the yard rule, TPL3); SHIP5: the lower at y 9,
     * the upper at y 17, both x 0..8 (TPL3's y 10 and 16, the upper x 1..7).
     */
    private static final int YARD_Z = MAST_Z - 1, LOWER_YARD = 9, UPPER_YARD = 17;
    /** The jib (TPL3): head above the upper yard, clew below the lower yard, both in the yards' column; tack on the bowsprit. */
    private static final BlockPoint JIB_HEAD = new BlockPoint(MAST_X, UPPER_YARD + 1, YARD_Z),
            JIB_CLEW = new BlockPoint(MAST_X, LOWER_YARD - 1, YARD_Z), JIB_TACK = new BlockPoint(MAST_X, 7, 1);
    /** The jib's area: 0.5 x 10 (head to clew) x 11 (clew to tack) since SHIP5; 44 with TPL3's yards, 42 before TPL3. */
    private static final double JIB_AREA = 55.0;
    /** SHIP5: the boomed mainsail abaft the mast: head on its after face, the boom under it, the tack on the taffrail post. */
    private static final BlockPoint MAIN_HEAD = new BlockPoint(MAST_X, UPPER_YARD + 1, MAST_Z + 1),
            MAIN_BOOM = new BlockPoint(MAST_X, 10, MAST_Z + 1), MAIN_TACK = new BlockPoint(MAST_X, 10, 27);
    /** 0.5 x 8 (head to boom) x 13 (boom to tack). */
    private static final double MAIN_AREA = 52.0;
    /** sail_visuals.max_belly and flutter_amplitude at their defaults (SailVisualsConfig). */
    private static final float MAX_BELLY = 0.6f, FLUTTER = 0.15f;

    private static Path root;

    @BeforeAll
    static void findRoot() {
        root = shipsRoot();
        Assumptions.assumeTrue(root != null, "ship structures not found above the working directory");
    }

    /** The checkout above the working directory that holds the ship structures, or null (shared with BrigLayoutTest). */
    static Path shipsRoot() {
        Path r = Path.of("").toAbsolutePath();
        while (r != null && !Files.exists(r.resolve("common/src/main/resources/data/pirates_n_ships/structure/ships"))) {
            r = r.getParent();
        }
        return r;
    }

    /** pos -> "name[props]" (props sorted) of a committed ship structure (shared with BrigLayoutTest). */
    static Map<BlockPos, String> blocks(String name) throws IOException {
        Path root = shipsRoot();
        CompoundTag s = NbtIo.readCompressed(root.resolve("common/src/main/resources/data/pirates_n_ships/structure/ships/" + name + ".nbt"),
                NbtAccounter.unlimitedHeap());
        ListTag palette = s.getList("palette", Tag.TAG_COMPOUND);
        Map<BlockPos, String> out = new HashMap<>();
        ListTag list = s.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag b = list.getCompound(i);
            ListTag pos = b.getList("pos", Tag.TAG_INT);
            CompoundTag entry = palette.getCompound(b.getInt("state"));
            StringBuilder sb = new StringBuilder(entry.getString("Name"));
            CompoundTag props = entry.getCompound("Properties");
            if (!props.isEmpty()) {
                sb.append('[').append(String.join(",", props.getAllKeys().stream().sorted().map(k -> k + "=" + props.getString(k)).toList())).append(']');
            }
            out.put(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)), sb.toString());
        }
        return out;
    }

    private static String cannon(String facing, String part) {
        return CANNON + "[facing=" + facing + ",load=empty,part=" + part + "]";
    }

    /** CAN4b: the gun port in front of each gun (it was a bare gap in the bulwark). */
    private static String port(String facing) {
        return "pirates_n_ships:dark_oak_bulwark_port[facing=" + facing + ",height=single,open=true,propped=false,shut=false,waterlogged=false]";
    }

    /** The expected changes from the starter sloop: new cell -> state, or null for a removed cell. */
    private static Map<BlockPos, String> expectedChanges() {
        Map<BlockPos, String> out = new TreeMap<>();
        for (int z : new int[] {13, 15}) {
            out.put(new BlockPos(0, 5, z), port("west"));
            out.put(new BlockPos(1, 5, z), cannon("west", "front"));
            out.put(new BlockPos(2, 5, z), cannon("west", "rear"));
            out.put(new BlockPos(8, 5, z), port("east"));
            out.put(new BlockPos(7, 5, z), cannon("east", "front"));
            out.put(new BlockPos(6, 5, z), cannon("east", "rear"));
        }
        out.put(LOCKER, "minecraft:barrel[facing=up,open=false]");
        out.put(LOCKER.below(), "minecraft:spruce_planks");
        // TPL2: the nest where the flag was, the flag on the taffrail; SHIP3: the ratline nets' fittings
        out.put(NEST, "pirates_n_ships:crows_nest");
        out.put(ENSIGN, "pirates_n_ships:flagpole[facing=north,flag=none,part=bottom]");
        out.put(ENSIGN.above(), "pirates_n_ships:flagpole[facing=north,flag=none,part=top]");
        out.put(new BlockPos(MAST_X - 1, MAST_TOP, MAST_Z), "pirates_n_ships:mast_hoop[facing=west,waterlogged=false]");
        out.put(new BlockPos(MAST_X + 1, MAST_TOP, MAST_Z), "pirates_n_ships:mast_hoop[facing=east,waterlogged=false]");
        for (int z : new int[] {19, 21, 23}) {
            out.put(new BlockPos(0, 9, z), "pirates_n_ships:railing_latch[facing=west,waterlogged=false]");
            out.put(new BlockPos(8, 9, z), "pirates_n_ships:railing_latch[facing=east,waterlogged=false]");
        }
        return out;
    }

    @ParameterizedTest
    @ValueSource(strings = {"navy_sloop_armed", "pirate_sloop_armed"})
    void onlyTheGunsPortsLockerNestAndNetFittingsDiffer(String name) throws IOException {
        Map<BlockPos, String> base = blocks("starter_sloop");
        Map<BlockPos, String> armed = blocks(name);
        Map<BlockPos, String> expected = expectedChanges();
        Set<BlockPos> all = new HashSet<>(base.keySet());
        all.addAll(armed.keySet());
        List<String> unexpected = new ArrayList<>();
        for (BlockPos p : all) {
            String was = base.get(p);
            String now = armed.get(p);
            if (expected.containsKey(p)) {
                if (!java.util.Objects.equals(now, expected.get(p))) unexpected.add(p.toShortString() + ": " + now + ", expected " + expected.get(p));
            } else if (!java.util.Objects.equals(was, now)) {
                unexpected.add(p.toShortString() + ": " + was + " -> " + now);
            }
        }
        assertTrue(unexpected.isEmpty(), String.join("\n", unexpected));
        // the gun ports were bulwark, the guns and locker stand on free cells
        for (Map.Entry<BlockPos, String> e : expected.entrySet()) {
            if (e.getValue() == null || e.getValue().contains("_bulwark_port[")) {
                assertEquals("minecraft:dark_oak_planks", base.get(e.getKey()), "gun port at " + e.getKey() + " was no bulwark");
            } else if (e.getKey().equals(NEST)) {
                assertTrue(base.get(NEST).startsWith("pirates_n_ships:flagpole"), "the starter sloop's flag is not at " + NEST);
            } else {
                assertEquals(null, base.get(e.getKey()), "cell " + e.getKey() + " was not free");
            }
        }
    }

    /** Every gun stands on the deck, its muzzle at a gun port, and the locker feeds all of them. */
    @Test
    void everyGunIsSuppliedAndFiresThroughAPort() throws IOException {
        Map<BlockPos, String> armed = blocks("navy_sloop_armed");
        List<BlockPos> guns = new ArrayList<>();
        armed.forEach((p, s) -> {
            if (s.startsWith(CANNON) && s.contains("part=front")) guns.add(p);
        });
        guns.sort(BlockPos::compareTo);
        assertEquals(4, guns.size(), "guns " + guns);
        for (BlockPos g : guns) {
            boolean west = armed.get(g).contains("facing=west");
            BlockPos ahead = west ? g.west() : g.east();
            BlockPos rear = west ? g.east() : g.west();
            assertTrue(armed.get(ahead) != null && armed.get(ahead).startsWith("pirates_n_ships:dark_oak_bulwark_port["),
                    "no gun port ahead of " + g);
            assertTrue(armed.get(rear).startsWith(CANNON) && armed.get(rear).contains("part=rear"), "no rear behind " + g);
            assertNotEquals(null, armed.get(g.below()), "gun " + g + " stands on nothing");
            assertNotEquals(null, armed.get(rear.below()), "rear of " + g + " stands on nothing");
            assertNotEquals(null, armed.get(ahead.below()), "the port of " + g + " is not over the hull side");
            assertEquals(null, armed.get(ahead.above()), "a block over the port of " + g + " stops a raised shot");
            assertEquals(null, armed.get(g.above()), "the barrel of " + g + " runs into a block");
        }
        int[] lockerOf = GunStocking.lockerOf(guns, List.of(LOCKER), SUPPLY_RANGE);
        for (int i = 0; i < guns.size(); i++) {
            assertEquals(0, lockerOf[i], "gun " + guns.get(i) + " is out of reach of the locker");
        }
        // the deck above the locker: a barrel opens under it (a chest would not)
        assertTrue(armed.get(LOCKER.above()) != null && armed.get(LOCKER).startsWith("minecraft:barrel"));
        // symmetric: two guns a side at the same z
        assertEquals(List.of(new BlockPos(1, 5, 13), new BlockPos(1, 5, 15), new BlockPos(7, 5, 13), new BlockPos(7, 5, 15)),
                guns.stream().sorted(java.util.Comparator.<BlockPos>comparingInt(p -> p.getX()).thenComparingInt(p -> p.getZ())).toList());
    }

    /** TPL2: the nest stands on the mast top with nothing above it; the flag flies from the taffrail. */
    @ParameterizedTest
    @ValueSource(strings = {"navy_sloop_armed", "pirate_sloop_armed"})
    void theNestCrownsTheMastAndTheFlagFliesAft(String name) throws IOException {
        Map<BlockPos, String> armed = blocks(name);
        assertEquals("pirates_n_ships:crows_nest", armed.get(NEST));
        assertEquals("minecraft:spruce_log[axis=y]", armed.get(NEST.below()), "the nest does not stand on the mast");
        for (int y = NEST.getY() + 1; y < NEST.getY() + 4; y++) {
            assertEquals(null, armed.get(new BlockPos(NEST.getX(), y, NEST.getZ())), "something above the nest at y " + y);
        }
        assertTrue(armed.get(ENSIGN.below()).startsWith("pirates_n_ships:dark_oak_railing["), "the ensign staff does not stand on the taffrail");
        assertEquals(1, armed.values().stream().filter(s -> s.startsWith("pirates_n_ships:flagpole") && s.contains("part=top")).count(),
                "one flag head");
        assertEquals(2, armed.values().stream().filter(s -> s.startsWith("pirates_n_ships:flagpole")).count(), "one two-block staff");
        // the flag's cloth (one block high, 1.5 blocks out from the pole) has open air round the head
        BlockPos head = ENSIGN.above();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx != 0 || dz != 0) assertEquals(null, armed.get(head.offset(dx, 0, dz)), "the flag's cloth runs into a block");
            }
        }
    }

    /**
     * SHIP3: each side's nets: three latches on the quarterdeck's side rail (each on a railing railed on the latch's
     * edge, the quarterdeck inboard of it free to stand on), all to one mast hoop on the mast's top block right under the
     * nest; every strand within the default length and pitch; the three join pairwise into one sheet (RL4's fan) whose
     * cells are all free in the structure; and the cell over the hoop is free and right beside the nest, so a climber
     * leaves the net at the top (RL3) straight into the nest.
     */
    @ParameterizedTest
    @ValueSource(strings = {"navy_sloop_armed", "pirate_sloop_armed"})
    void eachNetClimbsFromTheQuarterdeckToTheNest(String name) throws IOException {
        Map<BlockPos, String> ship = blocks(name);
        assertEquals(6, ShipTemplates.SLOOP_NETS.size());
        assertEquals(ShipTemplates.SLOOP_NETS, ShipTemplates.NAVY_SLOOP_ARMED.nets());
        assertEquals(ShipTemplates.SLOOP_NETS, ShipTemplates.PIRATE_SLOOP_ARMED.nets());
        for (ShipTemplate.Net n : ShipTemplates.SLOOP_NETS) {
            String latch = ship.get(n.a());
            assertTrue(String.valueOf(latch).startsWith("pirates_n_ships:railing_latch"), "no latch at " + n.a() + ": " + latch);
            String facing = BrigLayoutTest.facingOf(latch);
            String rail = ship.get(n.a().below());
            assertTrue(rail.startsWith("pirates_n_ships:dark_oak_railing[") && rail.contains(facing + "=true"),
                    "the latch at " + n.a() + " is not on its railing's edge: " + rail);
            BlockPos inboard = facing.equals("west") ? n.a().below().east() : n.a().below().west();
            assertEquals(null, ship.get(inboard), "no deck to stand on beside the net's foot at " + inboard);
            assertEquals("minecraft:spruce_planks", ship.get(inboard.below()), "no quarterdeck under " + inboard);
            // the strand leaves its latch's cell toward the bow: the cell there holds no other fitting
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
        Map<Integer, BrigLayoutTest.Side> sides = BrigLayoutTest.sides(ship, ShipTemplates.SLOOP_NETS);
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

    /**
     * SHIP3: the nets keep clear of the square sail and the jib: no net cell in the jib's plane (x 4) or in or forward of
     * the yards' plane (z 12), and every point of each side's sheet (the triangles between its strands, sampled) lies
     * outside the cloth's envelope: the cloth hangs from the upper yard to the lower one in the yards' plane and stands
     * off it to either side by {@link ClothGeometry#clearance} plus the deepest belly and flutter VIS1b draws at the
     * default {@code sail_visuals} values (breathing included).
     */
    @Test
    void netsKeepClearOfTheClothAndTheJib() throws IOException {
        Map<BlockPos, String> armed = blocks("navy_sloop_armed");
        int drop = UPPER_YARD - LOWER_YARD;
        ClothGeometry cloth = new ClothGeometry(true, 4.5f, 4.5f, 4.5f, 4.5f, drop);
        float reach = SailShape.cap(drop, MAX_BELLY) * (1f + SailShape.BREATH) + FLUTTER * 1.5f;
        double axisZ = YARD_Z + 0.5;
        for (BrigLayoutTest.Side s : BrigLayoutTest.sides(armed, ShipTemplates.SLOOP_NETS).values()) {
            for (List<RatlineNetRules.Cell> strand : s.cells()) {
                for (RatlineNetRules.Cell c : strand) {
                    assertNotEquals(MAST_X, c.x(), "a net cell in the jib's plane at " + c);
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
                        double depth = (UPPER_YARD + 0.5) - y; // depth below the upper yard's axis
                        if (depth < 0 || depth > drop) continue;
                        double standoff = cloth.clearance((float) depth, drop) + reach * Math.sin(Math.PI * depth / drop);
                        assertTrue(Math.abs(z - axisZ) > standoff, "the net meets the cloth at y " + y + ", z " + z
                                + " (the cloth reaches " + (axisZ + standoff) + ")");
                    }
                }
            }
        }
    }

    /** SHIP3: the ladder ratlines (RL1) are gone from every sloop; the starter sloop carries no net fittings (no nest). */
    @ParameterizedTest
    @ValueSource(strings = {"starter_sloop", "navy_sloop_armed", "pirate_sloop_armed"})
    void noLadderRatlinesAboard(String name) throws IOException {
        Map<BlockPos, String> ship = blocks(name);
        assertTrue(ship.values().stream().noneMatch(s -> s.startsWith("pirates_n_ships:ratlines")), "ladder ratlines aboard " + name);
        if (name.equals("starter_sloop")) {
            assertTrue(ship.values().stream().noneMatch(s -> s.startsWith("pirates_n_ships:railing_latch")
                    || s.startsWith("pirates_n_ships:mast_hoop") || s.startsWith("pirates_n_ships:crows_nest")), "net fittings aboard");
        }
    }

    /**
     * TPL3, the yard rule: on all three sloops both yards stand in the column one block forward of the mast and make
     * one square sail (F5a: only air between their middles, the jib's cleats outside), and the jib's head and clew
     * cleats sit in that column right above the upper and below the lower yard, so the clew search from the head
     * passes both yards (F5b) and a rope from the head to the bowsprit cleat makes a jib of {@link #JIB_AREA}.
     */
    @ParameterizedTest
    @ValueSource(strings = {"starter_sloop", "navy_sloop_armed", "pirate_sloop_armed"})
    void theYardsStandForwardOfTheMastAndTheJibStillSets(String name) throws IOException {
        Map<BlockPos, String> ship = blocks(name);
        for (int y = 1; y <= MAST_TOP; y++) {
            assertEquals("minecraft:spruce_log[axis=y]", ship.get(new BlockPos(MAST_X, y, MAST_Z)), "the mast is broken at y " + y);
        }
        List<int[]> yards = new ArrayList<>();
        ship.forEach((p, s) -> {
            if (s.startsWith("pirates_n_ships:yard")) {
                assertEquals(YARD_Z, p.getZ(), "a yard off the column forward of the mast at " + p);
                yards.add(new int[] {p.getX(), p.getY(), p.getZ()});
            }
        });
        assertEquals(9 + 9, yards.size(), "yard blocks");
        YardLookup yardCells = (x, y, z) -> {
            String s = ship.get(new BlockPos(x, y, z));
            if (s == null) return YardLookup.Cell.AIR;
            if (s.startsWith("pirates_n_ships:yard")) return s.contains("axis=x") ? YardLookup.Cell.YARD_X : YardLookup.Cell.YARD_Z;
            return s.equals("minecraft:spruce_log[axis=y]") ? YardLookup.Cell.MAST : YardLookup.Cell.OTHER;
        };
        List<SquareSail> sails = YardLinker.link(yardCells, yards, YardRules.DEFAULTS).sails();
        assertEquals(1, sails.size(), "square sails " + sails);
        SquareSail sail = sails.get(0);
        assertEquals(List.of(UPPER_YARD, LOWER_YARD, MAST_X, YARD_Z),
                List.of(sail.upper().y(), sail.lower().y(), sail.upper().middleX(), sail.upper().middleZ()));

        CleatLookup cleatCells = (x, y, z) -> {
            String s = ship.get(new BlockPos(x, y, z));
            if (s == null) return CleatLookup.Cell.AIR;
            if (s.startsWith("pirates_n_ships:cleat")) return CleatLookup.Cell.CLEAT;
            if (s.startsWith("pirates_n_ships:yard")) return CleatLookup.Cell.YARD;
            if (s.startsWith("pirates_n_ships:boom")) return CleatLookup.Cell.BOOM;
            return s.equals("minecraft:spruce_log[axis=y]") ? CleatLookup.Cell.MAST : CleatLookup.Cell.OTHER;
        };
        assertEquals(5, ship.values().stream().filter(s -> s.startsWith("pirates_n_ships:cleat")).count(),
                "five cleats: the jib's three, the mainsail's head and tack");
        for (BlockPoint c : List.of(JIB_HEAD, JIB_CLEW)) {
            BlockPos at = new BlockPos(c.x(), c.y(), c.z());
            assertEquals("pirates_n_ships:cleat[face=wall,facing=north]", ship.get(at), "no wall cleat at " + at);
            assertEquals("minecraft:spruce_log[axis=y]", ship.get(at.south()), "the cleat at " + at + " is not on the mast");
        }
        BlockPos tack = new BlockPos(JIB_TACK.x(), JIB_TACK.y(), JIB_TACK.z());
        assertEquals("pirates_n_ships:cleat[face=floor,facing=north]", ship.get(tack), "no tack cleat at " + tack);
        assertEquals("minecraft:spruce_log[axis=z]", ship.get(tack.below()), "the tack is not on the bowsprit");
        assertEquals(JIB_CLEW, StayLinker.findClew(cleatCells, JIB_HEAD, JIB_TACK.y()), "the clew search does not pass the yards");
        TriangularSail jib = StayLinker.sail(cleatCells, JIB_HEAD, JIB_TACK, StayRules.DEFAULTS);
        assertNotNull(jib, "no jib between the head and the bowsprit cleat");
        assertEquals(JIB_AREA, jib.area(), 1e-9);
        // SHIP5: the boomed mainsail abaft the mast
        BlockPos mainHead = new BlockPos(MAIN_HEAD.x(), MAIN_HEAD.y(), MAIN_HEAD.z());
        assertEquals("pirates_n_ships:cleat[face=wall,facing=south]", ship.get(mainHead), "no head cleat on the mast's after face");
        assertEquals("minecraft:spruce_log[axis=y]", ship.get(mainHead.north()), "the mainsail's head is not on the mast");
        BlockPos mainTack = new BlockPos(MAIN_TACK.x(), MAIN_TACK.y(), MAIN_TACK.z());
        assertEquals("minecraft:stripped_dark_oak_log[axis=y]", ship.get(mainTack.below()), "the mainsail's tack is not on its post");
        TriangularSail main = StayLinker.sail(cleatCells, MAIN_HEAD, MAIN_TACK, StayRules.DEFAULTS);
        assertNotNull(main, "no mainsail between its head and the taffrail cleat");
        assertTrue(main.boomed(), "the mainsail has no boom");
        assertEquals(MAIN_BOOM, main.clew(), "the mainsail's clew is not its boom");
        assertEquals(MAIN_AREA, main.area(), 1e-9);
        // the template definition rigs exactly these two stays
        assertEquals(List.of(new ShipTemplate.Stay(new BlockPos(JIB_HEAD.x(), JIB_HEAD.y(), JIB_HEAD.z()), tack),
                new ShipTemplate.Stay(mainHead, mainTack)), ShipTemplates.SLOOP_STAYS, "the sloops' stays");
    }

    /**
     * SHIP5: the basic sloop (the human's own schematic, patched by art/schematics/starter_sloop_basic_rig.py) keeps her
     * square sail and gets a jib: the head above her upper yard, the clew below her lower one, the tack on the bowsprit,
     * 44 blocks², the stay her definition names.
     */
    @Test
    void theBasicSloopSetsAJib() throws IOException {
        Map<BlockPos, String> ship = blocks("starter_sloop_basic");
        CleatLookup cleatCells = (x, y, z) -> {
            String s = ship.get(new BlockPos(x, y, z));
            if (s == null) return CleatLookup.Cell.AIR;
            if (s.startsWith("pirates_n_ships:cleat")) return CleatLookup.Cell.CLEAT;
            if (s.startsWith("pirates_n_ships:yard")) return CleatLookup.Cell.YARD;
            return s.equals("minecraft:spruce_log[axis=y]") ? CleatLookup.Cell.MAST : CleatLookup.Cell.OTHER;
        };
        ShipTemplate.Stay stay = ShipTemplates.SLOOP_BASIC_STAYS.get(0);
        BlockPoint head = new BlockPoint(stay.head().getX(), stay.head().getY(), stay.head().getZ());
        BlockPoint tack = new BlockPoint(stay.tack().getX(), stay.tack().getY(), stay.tack().getZ());
        TriangularSail jib = StayLinker.sail(cleatCells, head, tack, StayRules.DEFAULTS);
        assertNotNull(jib, "no jib on the basic sloop");
        assertEquals(new BlockPoint(4, 9, 12), jib.clew(), "the basic sloop's clew");
        assertEquals(44.0, jib.area(), 1e-9);
        assertEquals("minecraft:spruce_log[axis=z]", ship.get(stay.tack().below()), "the tack is not on the bowsprit");
    }
}
