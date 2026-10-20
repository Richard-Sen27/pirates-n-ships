package com.richardsenger.piratesnships.almanac.ponder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Keeps the Ponder scene schematics ({@code assets/pirates_n_ships/ponder/*.nbt}, ALM4) honest: one per scene of
 * {@link AlmanacScenes#ALL} and nothing else, each loads the way Ponder loads it (a gzipped vanilla structure template),
 * the cannon scene has its blocks where {@link CannonLoadingScene} expects them, and every file is exactly what the
 * converter makes from the committed schematic ({@code art/schematics/structures/ponder/}).
 */
class PonderSchematicsTest {

    private static final String MOD = "pirates_n_ships";

    private static Path root;

    @TempDir
    Path tmp;

    @BeforeAll
    static void setUp() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        root = Path.of("").toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("tools/schem_to_structure.py"))) {
            root = root.getParent();
        }
        assertNotNull(root, "repository root (tools/schem_to_structure.py) not found above the working directory");
    }

    private static Path dir() {
        return root.resolve("common/src/main/resources/assets/" + MOD + "/ponder");
    }

    private static CompoundTag schematic(String name) throws IOException {
        // Ponder reads the file gzipped (PonderSceneRegistry.loadSchematic)
        return NbtIo.readCompressed(dir().resolve(name + ".nbt"), NbtAccounter.unlimitedHeap());
    }

    @Test
    void oneSchematicPerScene() throws IOException {
        Set<String> found = new TreeSet<>();
        try (Stream<Path> files = Files.list(dir())) {
            files.forEach(f -> found.add(f.getFileName().toString().replace(".nbt", "")));
        }
        Set<String> expected = new TreeSet<>();
        for (AlmanacScenes.Scene scene : AlmanacScenes.ALL) {
            assertEquals(MOD, scene.schematic().getNamespace());
            expected.add(scene.schematic().getPath());
        }
        assertEquals(expected, found);
    }

    @Test
    void cannonSceneHasItsBlocksWhereTheSceneExpectsThem() throws IOException {
        size(CannonLoadingText.SCENE, 13, 8, 13);
        CompoundTag nbt = schematic(CannonLoadingText.SCENE);
        BlockPos master = CannonLoadingScene.MASTER;
        assertEquals(MOD + ":cannon[facing=west,load=empty,part=front,shot=ball,waterlogged=false]", stateAt(nbt, master));
        assertEquals(MOD + ":cannon[facing=west,load=empty,part=rear,shot=ball,waterlogged=false]", stateAt(nbt, master.east()));
        assertEquals(MOD + ":cargo_barrel", stateAt(nbt, 5, 6, 8));
        assertTrue(stateAt(nbt, 5, 6, 4).startsWith("minecraft:chest["), "the shot chest");
        // PND6b: the gun port in the port bulwark, open in front of the muzzle, the sea beyond it
        assertEquals(MOD + ":dark_oak_bulwark_port[facing=west,open=true,propped=false,waterlogged=false]",
                stateAt(nbt, master.west()));
        assertEquals("minecraft:dark_oak_planks", stateAt(nbt, master.west().below()), "the sheer strake under the port");
        assertEquals(null, stateAt(nbt, master.west(2)), "nothing outboard of the port");
        assertEquals("minecraft:spruce_planks", stateAt(nbt, master.below()), "the deck under the gun");
    }

    /**
     * PND1 on the sets of PND6a: the blocks each ship scene's storyboard works on stand where it expects them (sizes,
     * then positions).
     */
    @Test
    void shipScenesHaveTheirBlocksWhereTheScenesExpectThem() throws IOException {
        size(ShipSceneText.SHIP_ASSEMBLY, 13, 8, 13);
        CompoundTag assembly = schematic(ShipSceneText.SHIP_ASSEMBLY);
        assertTrue(stateAt(assembly, 6, 6, 9).startsWith(MOD + ":helm[facing=south"));
        assertEquals(null, stateAt(assembly, 6, 6, 10), "the helmsman's place behind the helm");
        assertEquals(MOD + ":cargo_barrel", stateAt(assembly, 6, 6, 3));
        assertEquals(null, stateAt(assembly, 6, 3, 6), "the hold is dry");
        assertTrue(stateAt(assembly, 1, 4, 4).startsWith("minecraft:water"), "the sea");

        size(ShipSceneText.SAILS_AND_WINCH, 13, 15, 13);
        CompoundTag sails = schematic(ShipSceneText.SAILS_AND_WINCH);
        int mx = SailsAndWinchScene.MAST_X;
        // PND3, the yard rule: both yards one block forward of the mast (bow north), the mast's column whole
        for (int x = mx - 2; x <= mx + 2; x++) {
            assertTrue(stateAt(sails, x, SailsAndWinchScene.UPPER, SailsAndWinchScene.YARD_Z).startsWith(MOD + ":yard[axis=x,trim=furled"),
                    "upper yard " + x);
            assertTrue(stateAt(sails, x, SailsAndWinchScene.LOWER, SailsAndWinchScene.YARD_Z).startsWith(MOD + ":yard[axis=x"),
                    "lower yard " + x);
        }
        assertEquals(SailsAndWinchScene.MAST_Z - 1, SailsAndWinchScene.YARD_Z, "the column in front of the mast");
        for (int y = 3; y <= 13; y++) {
            assertEquals("minecraft:spruce_log[axis=y]", stateAt(sails, mx, y, SailsAndWinchScene.MAST_Z), "mast " + y);
        }
        for (int y = SailsAndWinchScene.LOWER + 1; y < SailsAndWinchScene.UPPER; y++) {
            assertEquals(null, stateAt(sails, mx, y, SailsAndWinchScene.YARD_Z), "only air between the yards' middles");
        }
        assertNoYardInTheMastColumn(sails, mx, SailsAndWinchScene.MAST_Z);
        assertEquals(MOD + ":sail_winch[facing=south]", stateAt(sails, 4, 6, 7));
        assertEquals(null, stateAt(sails, 4, 6, 8), "the winch's crank side is free");

        size(ShipSceneText.STEERING, 13, 7, 13);
        CompoundTag steering = schematic(ShipSceneText.STEERING);
        assertTrue(stateAt(steering, 6, 6, 8).startsWith(MOD + ":helm[facing=south"));
        assertEquals(null, stateAt(steering, 6, 6, 9), "the helmsman's place");
        assertEquals("minecraft:spruce_planks", stateAt(steering, 6, 5, 9), "the deck under him");
        for (int x = 0; x < 13; x++) {
            for (int z = 0; z < 13; z++) {
                String sea = stateAt(steering, x, 3, z);
                assertTrue(sea == null || !sea.startsWith("minecraft:water"), "the boat lies on the sea, not in it");
            }
        }

        size(ShipSceneText.ANCHOR_AND_CAPSTAN, 13, 8, 13);
        CompoundTag anchor = schematic(ShipSceneText.ANCHOR_AND_CAPSTAN);
        assertTrue(stateAt(anchor, AnchorAndCapstanScene.CAPSTAN).startsWith(MOD + ":capstan"));
        // the hull AnchorAndCapstanScene.HAWSE assumes: x 3..9 on the deck row, nothing beyond it to port (PND3)
        assertEquals("minecraft:dark_oak_planks", stateAt(anchor, 3, 5, 6));
        assertEquals(null, stateAt(anchor, 2, 5, 6), "the chain's top cell is free");
        for (int y = 1; y <= 4; y++) {
            assertTrue(stateAt(anchor, 2, y, 6).startsWith("minecraft:water"), "the chain's column is sea at " + y);
        }
        for (int x = 4; x <= 6; x++) {
            for (int z = 5; z <= 7; z++) {
                if (x != 5 || z != 6) {
                    assertEquals(null, stateAt(anchor, x, 6, z), "room round the capstan at " + x + "," + z);
                }
            }
        }

        size(ShipSceneText.PUMPS_AND_FLOODING, 13, 8, 13);
        CompoundTag pumps = schematic(ShipSceneText.PUMPS_AND_FLOODING);
        assertTrue(stateAt(pumps, 4, 3, 5).startsWith(MOD + ":bilge_pump[facing=south"));
        assertEquals("minecraft:dark_oak_planks", stateAt(pumps, 9, 3, 7), "the plank the breach removes");
        for (int x = 4; x <= 8; x++) {
            for (int z = 5; z <= 7; z++) {
                for (int y = 3; y <= 4; y++) {
                    if (x != 4 || y != 3 || z != 5) {
                        assertEquals(null, stateAt(pumps, x, y, z), "the compartment is dry and clear at " + x + "," + y + "," + z);
                    }
                }
            }
        }

        size(ShipSceneText.HULL_REPAIR, 13, 8, 13);
        CompoundTag repair = schematic(ShipSceneText.HULL_REPAIR);
        assertTrue(stateAt(repair, 9, 3, 7).startsWith("minecraft:water"), "the breach");
        assertEquals("minecraft:dark_oak_planks", stateAt(repair, 9, 3, 6), "its edge");
        assertTrue(stateAt(repair, 6, 3, 6).startsWith("minecraft:water"), "the flood on the compartment's floor row");
        assertEquals(null, stateAt(repair, 6, 4, 6), "above it the compartment is dry");

        size(ShipSceneText.MOORING, 13, 9, 13);
        CompoundTag mooring = schematic(ShipSceneText.MOORING);
        assertTrue(stateAt(mooring, 2, 6, 6).startsWith(MOD + ":mooring_ring[face=floor"), "the quay's ring");
        assertTrue(stateAt(mooring, 6, 6, 6).startsWith(MOD + ":mooring_ring[face=floor"), "the ship's ring");
        assertEquals("minecraft:stone_bricks", stateAt(mooring, 2, 5, 6), "the quay's edge under its ring");
        assertEquals("minecraft:dark_oak_planks", stateAt(mooring, 6, 5, 6), "the deck edge under the ship's ring");
        assertEquals("minecraft:dark_oak_planks", stateAt(mooring, 12, 3, 6), "the ship lies at the east edge");

        // SAIL5 on the set of PND6b: the rig one block forward of the mast, the stay's drop 5 and the tack 4 forward
        size(ShipSceneText.TRIANGULAR_SAILS, 13, 14, 13);
        CompoundTag tri = schematic(ShipSceneText.TRIANGULAR_SAILS);
        int tx = TriangularSailsScene.MAST_X;
        int deck = TriangularSailsScene.DECK;
        int rig = TriangularSailsScene.RIG_Z;
        assertEquals(TriangularSailsScene.MAST_Z - 1, rig, "the column in front of the mast");
        assertEquals(MOD + ":cleat[face=wall,facing=north,trim=furled,waterlogged=false]", stateAt(tri, tx, deck + 6, rig), "the head");
        assertEquals(MOD + ":cleat[face=wall,facing=north,trim=furled,waterlogged=false]", stateAt(tri, tx, deck + 1, rig), "the clew");
        assertEquals(MOD + ":cleat[face=floor,facing=north,trim=furled,waterlogged=false]", stateAt(tri, tx, deck, rig - 4), "the tack");
        assertEquals("minecraft:spruce_planks", stateAt(tri, tx, deck - 1, rig - 4), "the deck under the tack");
        for (int y = 3; y <= deck + 7; y++) {
            assertEquals("minecraft:spruce_log[axis=y]", stateAt(tri, tx, y, TriangularSailsScene.MAST_Z), "mast " + y);
        }
        for (int z = rig - 3; z < rig; z++) {
            for (int y = deck + 1; y <= deck + 5; y++) {
                assertEquals(null, stateAt(tri, tx, y, z), "the sail's plane is clear at y " + y + ", z " + z);
            }
        }
        assertNoYardInTheMastColumn(tri, tx, TriangularSailsScene.MAST_Z);

        size(ShipSceneText.CARGO_AND_WEIGHT, 13, 8, 13);
        CompoundTag cargo = schematic(ShipSceneText.CARGO_AND_WEIGHT);
        for (int[] c : new int[][] {{4, 6, 10}, {8, 6, 10}, {5, 6, 6}, {7, 6, 6}}) {
            assertEquals(MOD + ":cargo_crate[load=0]", stateAt(cargo, c[0], c[1], c[2]));
        }
    }

    /** PND2: the blocks each crew scene's storyboard works on stand where it expects them. */
    @Test
    void crewScenesHaveTheirBlocksWhereTheScenesExpectThem() throws IOException {
        size(CrewSceneText.CREW_ORDERS, 13, 8, 13);
        CompoundTag orders = schematic(CrewSceneText.CREW_ORDERS);
        assertEquals(MOD + ":harbor_desk[facing=east,waterlogged=false]", stateAt(orders, CrewOrdersScene.DESK));
        assertEquals(MOD + ":sail_winch[facing=south]", stateAt(orders, CrewOrdersScene.WINCH));
        assertTrue(stateAt(orders, CrewOrdersScene.CANNON).startsWith(MOD + ":cannon[facing=east,load=empty,part=front"));
        assertTrue(stateAt(orders, CrewOrdersScene.CANNON.west()).startsWith(MOD + ":cannon[facing=east,load=empty,part=rear"));
        assertTrue(stateAt(orders, CrewOrdersScene.CANNON.east()).startsWith(MOD + ":dark_oak_bulwark_port[facing=east"), "its port");
        assertEquals(MOD + ":cargo_barrel", stateAt(orders, CrewOrdersScene.SUPPLY), "the gun's supply");
        assertTrue(stateAt(orders, CrewOrdersScene.HELM).startsWith(MOD + ":helm[facing=south"));
        assertEquals("minecraft:stone_bricks", stateAt(orders, 0, 5, 6), "the quay, level with the deck");
        assertEquals(null, stateAt(orders, BlockPos.containing(CrewOrdersScene.MASTER_SPOT)), "the harbor master's spot behind the desk");
        assertEquals(BlockPos.containing(CrewOrdersScene.WINCH_SPOT), CrewOrdersScene.WINCH.south(), "the hand at the crank");
        for (net.minecraft.world.phys.Vec3 at : new net.minecraft.world.phys.Vec3[]{CrewOrdersScene.RECRUIT_SPOT,
                CrewOrdersScene.WINCH_SPOT, CrewOrdersScene.FREE_SPOT, CrewOrdersScene.GUN_SPOT, CrewOrdersScene.IDLE_SPOT,
                new net.minecraft.world.phys.Vec3(6.5, 6.0, 7.5), new net.minecraft.world.phys.Vec3(7.5, 6.0, 7.5)}) {
            BlockPos c = BlockPos.containing(at);
            assertEquals(null, stateAt(orders, c), "deck spot " + c.getX() + "," + c.getZ() + " is free to stand on");
            assertEquals(null, stateAt(orders, c.above()), "headroom at " + c.getX() + "," + c.getZ());
            assertEquals("minecraft:spruce_planks", stateAt(orders, c.below()), "deck under " + c.getX() + "," + c.getZ());
        }

        size(CrewSceneText.BOARDING, 15, 8, 13);
        CompoundTag boarding = schematic(CrewSceneText.BOARDING);
        assertEquals("minecraft:dark_oak_planks", stateAt(boarding, BoardingScene.GUNWALE), "our deck edge at the gangway");
        assertEquals(null, stateAt(boarding, BoardingScene.GUNWALE.above()), "our gangway gap");
        for (BlockPos cell : BoardingScene.RUN) {
            assertEquals(null, stateAt(boarding, cell), "the plank's cell " + cell + " is free");
            assertEquals(null, stateAt(boarding, cell.below()), "nothing under " + cell + " until she comes alongside");
        }
        // her deck edge at her gangway, hauled three blocks west, ends under the run's tip
        BlockPos tipRail = BoardingScene.RUN.get(1).below().east(BoardingScene.HAUL);
        assertEquals("minecraft:dark_oak_planks", stateAt(boarding, tipRail), "her deck edge before the haul");
        assertEquals(null, stateAt(boarding, tipRail.above()), "her gangway gap");
        assertEquals(null, stateAt(boarding, tipRail.west()), "the open water west of her");
        assertTrue(stateAt(boarding, BoardingScene.THEIR_POLE).startsWith(MOD + ":flagpole[facing=north,flag=jolly_roger"));
        for (int x = 0; x < 15; x++) {
            for (int z = 0; z < 13; z++) {
                String sea = stateAt(boarding, x, 3, z);
                assertTrue(sea == null || !sea.startsWith("minecraft:water"), "the boats lie on the sea, not in it");
            }
        }
        // the boarder's way: free headroom along it
        for (net.minecraft.world.phys.Vec3 at : BoardingScene.BOARDER_PATH) {
            BlockPos feet = BlockPos.containing(at);
            assertEquals(null, stateAt(boarding, feet), "room for the boarder at " + at);
            assertEquals(null, stateAt(boarding, feet.above()), "headroom for the boarder at " + at);
        }

        size(CrewSceneText.FLAGS_AND_ALLEGIANCE, 15, 9, 13);
        CompoundTag flags = schematic(CrewSceneText.FLAGS_AND_ALLEGIANCE);
        assertTrue(stateAt(flags, FlagsAndAllegianceScene.OUR_HEAD).startsWith(MOD + ":flagpole[facing=north,flag=none,part=top"));
        // FLG3: on a pedestal the lowest pole block shows the middle part (the pedestal carries the cleat)
        assertTrue(stateAt(flags, FlagsAndAllegianceScene.OUR_HEAD.below()).startsWith(MOD + ":flagpole[facing=north,flag=none,part=middle"));
        assertEquals(MOD + ":flag_pedestal[pole=true,waterlogged=false]", stateAt(flags, FlagsAndAllegianceScene.PEDESTAL));
        assertEquals(FlagsAndAllegianceScene.PEDESTAL, FlagsAndAllegianceScene.OUR_HEAD.below(2));
        assertTrue(stateAt(flags, FlagsAndAllegianceScene.NAVY_HEAD).startsWith(MOD + ":flagpole[facing=north,flag=navy,part=top"));
        assertEquals("minecraft:spruce_planks", stateAt(flags, 10, 5, 5), "the patrol's deck under her soldier");
        assertEquals(null, stateAt(flags, 10, 6, 5), "room for her soldier");
        assertEquals("minecraft:spruce_planks", stateAt(flags, FlagsAndAllegianceScene.PEDESTAL.below()), "our deck under the pedestal");
        assertTrue(FlagsAndAllegianceScene.NAVY.positions().contains(FlagsAndAllegianceScene.NAVY_HEAD.below()), "her pole's foot is hers");
        for (BlockPos p : FlagsAndAllegianceScene.OURS.positions()) {
            assertTrue(!FlagsAndAllegianceScene.NAVY.positions().contains(p), "the two boats share " + p);
        }

        size(CrewSceneText.CROWS_NEST, 13, 14, 13);
        CompoundTag nest = schematic(CrewSceneText.CROWS_NEST);
        assertEquals(MOD + ":crows_nest[pole=false,waterlogged=false]", stateAt(nest, CrowsNestScene.NEST));
        assertTrue(stateAt(nest, CrowsNestScene.POLE).startsWith(MOD + ":flagpole[facing=north,flag=none,part=top"),
                "FLG3: a one-block pole on a footing shows the top part");
        assertEquals(CrowsNestScene.NEST.above(), CrowsNestScene.POLE);
        for (int y = 3; y < CrowsNestScene.NEST.getY(); y++) {
            assertEquals("minecraft:spruce_log[axis=y]", stateAt(nest, 6, y, 6), "mast " + y);
        }
        assertNoYardInTheMastColumn(nest, 6, 6);
        // PND3: the ratlines on the mast's port side (west), the side the default camera sees, from the bulwark's cap
        assertEquals(MOD + ":ratlines[facing=east,kind=slope,waterlogged=false]", stateAt(nest, 3, 7, 6));
        assertTrue(stateAt(nest, 3, 6, 6).startsWith(MOD + ":dark_oak_bulwark["), "the lowest link rests on the bulwark");
        assertEquals(MOD + ":ratlines[facing=west,kind=wall,waterlogged=false]", stateAt(nest, 5, 12, 6), "the net on the nest");
        BlockPos deckSpot = BlockPos.containing(CrowsNestScene.DECK_SPOT);
        assertEquals(null, stateAt(nest, deckSpot), "the lookout's deck spot is free");
        assertEquals("minecraft:spruce_planks", stateAt(nest, deckSpot.below()), "the deck under him");

        size(CrewSceneText.SHIPS_BELL, 13, 9, 13);
        CompoundTag bell = schematic(CrewSceneText.SHIPS_BELL);
        assertEquals(MOD + ":ships_bell[face=wall,facing=north,ringing=false,waterlogged=false]", stateAt(bell, ShipsBellScene.WALL_BELL));
        assertEquals(MOD + ":ships_bell[face=floor,facing=north,ringing=false,waterlogged=false]", stateAt(bell, ShipsBellScene.POST_BELL));
        assertTrue(stateAt(bell, ShipsBellScene.POST_BELL.below()).startsWith("minecraft:spruce_fence"), "the post");
        assertEquals("minecraft:dark_oak_planks", stateAt(bell, ShipsBellScene.WALL_BELL.south()), "the wall behind the bracket");
        assertEquals(null, stateAt(bell, ShipsBellScene.WALL_BELL.north()), "room in front of the wall bell");
        assertEquals("minecraft:spruce_planks", stateAt(bell, ShipsBellScene.POST_BELL.below(2)), "the deck under the post");

        size(CrewSceneText.GALLEY_AND_PROVISIONS, 13, 8, 13);
        CompoundTag galley = schematic(CrewSceneText.GALLEY_AND_PROVISIONS);
        assertEquals(MOD + ":pantry[facing=west,load=0]", stateAt(galley, GalleyAndProvisionsScene.PANTRY));
        assertEquals(MOD + ":water_barrel[fill=0,load=0]", stateAt(galley, GalleyAndProvisionsScene.BARREL));
        for (BlockPos spot : GalleyAndProvisionsScene.mealSpots()) {
            assertEquals(null, stateAt(galley, spot), "the meal seat " + spot + " is free");
            assertEquals(null, stateAt(galley, spot.above()), "headroom over the meal seat " + spot);
            assertEquals("minecraft:dark_oak_planks", stateAt(galley, spot.below()), "the hold's floor under " + spot);
        }
        assertEquals(2, GalleyAndProvisionsScene.mealSpots().size());
        // the galley is below deck: the deck over it and a dry hold
        assertEquals("minecraft:spruce_planks", stateAt(galley, 5, 5, 6), "the deck over the galley");
        BlockPos from = BlockPos.containing(GalleyAndProvisionsScene.FROM);
        for (int dz = -1; dz <= 1; dz++) {
            assertEquals(null, stateAt(galley, from.offset(0, 0, dz)), "room for the diners at " + from.offset(0, 0, dz));
            assertEquals(null, stateAt(galley, from.offset(0, 1, dz)), "headroom for the diners at " + from.offset(0, 0, dz));
        }

        size(CrewSceneText.HAMMOCKS_AND_REST, 13, 8, 13);
        CompoundTag rest = schematic(CrewSceneText.HAMMOCKS_AND_REST);
        for (BlockPos foot : HammocksAndRestScene.FEET) {
            assertEquals(MOD + ":hammock[facing=east,part=foot,waterlogged=false]", stateAt(rest, foot));
            assertEquals(MOD + ":hammock[facing=east,part=head,waterlogged=false]", stateAt(rest, foot.east()));
            assertTrue(stateAt(rest, foot.west()).startsWith("minecraft:spruce_fence"), "the support west of " + foot);
            assertTrue(stateAt(rest, foot.east(2)).startsWith("minecraft:spruce_fence"), "the support east of " + foot);
            assertEquals(null, stateAt(rest, foot.above()), "room over the hammock at " + foot);
            // the hand waiting beside his hammock, east of the posts
            BlockPos start = BlockPos.containing(HammocksAndRestScene.START_X, foot.getY(), foot.getZ() + 0.5);
            assertEquals(null, stateAt(rest, start), "the hand's place at " + start);
            assertEquals(null, stateAt(rest, start.above()), "headroom at " + start);
        }
        assertTrue(stateAt(rest, HammocksAndRestScene.COT).startsWith(MOD + ":sea_cot[facing=east,occupied=false,part=foot"));
        assertTrue(stateAt(rest, HammocksAndRestScene.COT.east()).startsWith(MOD + ":sea_cot[facing=east,occupied=false,part=head"));

        size(CrewSceneText.SWIVEL_GUN, 13, 8, 13);
        CompoundTag swivel = schematic(CrewSceneText.SWIVEL_GUN);
        assertEquals(MOD + ":swivel_gun[load=empty,piece=yoke,waterlogged=false]", stateAt(swivel, SwivelGunScene.GUN));
        assertTrue(stateAt(swivel, SwivelGunScene.GUN.below()).startsWith("minecraft:spruce_fence"), "the mount");
        assertEquals("minecraft:spruce_planks", stateAt(swivel, SwivelGunScene.GUN.below(2)), "the deck under the post");
        for (int y = SwivelGunScene.GUN.getY() - 1; y <= SwivelGunScene.GUN.getY(); y++) {
            assertEquals(null, stateAt(swivel, SwivelGunScene.GUN.getX(), y, SwivelGunScene.GUN.getZ() + 1),
                    "room for the hand behind the gun at y " + y);
        }

        size(CrewSceneText.OARS, 13, 8, 13); // OAR1, PND6b
        CompoundTag oars = schematic(CrewSceneText.OARS);
        assertEquals(MOD + ":dark_oak_oar_bench[facing=east]", stateAt(oars, OarsScene.BENCH), "the bench, thole pin to starboard");
        assertEquals(MOD + ":dark_oak_oar_bench[facing=east]", stateAt(oars, OarsScene.BENCH.north()), "the row's other bench");
        assertTrue(stateAt(oars, OarsScene.HELM).startsWith(MOD + ":helm[facing=south"), "the helm: bow north");
        for (int z = 4; z <= 8; z++) {
            assertTrue(stateAt(oars, 4, 6, z).startsWith(MOD + ":dark_oak_railing["), "the port railing at z " + z);
            assertTrue(stateAt(oars, 4, 6, z).contains("west=true"), "railed on its outboard edge at z " + z);
        }
        for (net.minecraft.world.phys.Vec3 spot : new net.minecraft.world.phys.Vec3[]{OarsScene.PORT_SPOT, OarsScene.STARBOARD_SPOT, OarsScene.START[0], OarsScene.START[1], OarsScene.START[2]}) {
            String at = stateAt(oars, BlockPos.containing(spot));
            assertTrue(at == null || at.equals("minecraft:air"), "room for a hand at " + spot + ": " + at);
            assertEquals(null, stateAt(oars, BlockPos.containing(spot).above()), "headroom at " + spot);
        }
        assertTrue(stateAt(oars, BlockPos.containing(OarsScene.PORT_SPOT).below()).startsWith("minecraft:spruce_planks"), "the deck");
        assertEquals("minecraft:dark_oak_planks", stateAt(oars, BlockPos.containing(OarsScene.STARBOARD_SPOT).below()),
                "the deck edge at the open side");
        assertEquals(null, stateAt(oars, BlockPos.containing(OarsScene.STARBOARD_SPOT).east()), "nothing outboard of the open side");
    }

    /** PND4: the blocks each new scene's storyboard works on stand where it expects them. */
    @Test
    void pnd4ScenesHaveTheirBlocksWhereTheScenesExpectThem() throws IOException {
        size(ShipSceneText.RATLINE_NETS, 13, 13, 13);
        CompoundTag nets = schematic(ShipSceneText.RATLINE_NETS);
        for (BlockPos plate : RatlineNetsScene.FAN) {
            // RL5: the latch's net end over the rail (the scene sets the railing's latch when it strings the net)
            assertEquals(MOD + ":railing_latch[facing=west,waterlogged=false]", stateAt(nets, plate));
            assertTrue(stateAt(nets, plate.below()).startsWith(MOD + ":dark_oak_bulwark["), "the bulwark's rail under " + plate);
            assertTrue(stateAt(nets, plate.below()).contains("west=true"), "the rail under " + plate + " is railed on the latch's edge");
        }
        assertEquals(MOD + ":mast_hoop[facing=west,waterlogged=false]", stateAt(nets, RatlineNetsScene.HOOP));
        assertEquals("minecraft:spruce_log[axis=y]", stateAt(nets, RatlineNetsScene.HOOP.east()), "the hoop's mast");
        assertEquals(MOD + ":crows_nest[pole=false,waterlogged=false]", stateAt(nets, RatlineNetsScene.NEST));
        assertEquals(RatlineNetsScene.HOOP.east().above(), RatlineNetsScene.NEST, "the nest one block over the hoop (RL3)");
        for (int y = 3; y <= RatlineNetsScene.HOOP.getY(); y++) {
            assertEquals("minecraft:spruce_log[axis=y]", stateAt(nets, 6, y, 6), "mast " + y);
        }
        // the yard rule: a mast in a scene carries its yards one block forward, never in its own column; this rig has none
        assertNoYardInTheMastColumn(nets, 6, 6);
        BlockPos climber = BlockPos.containing(RatlineNetsScene.DECK);
        assertEquals(null, stateAt(nets, climber), "the climber's deck spot");
        assertEquals(null, stateAt(nets, climber.above()), "headroom at the climber's deck spot");
        assertEquals("minecraft:spruce_planks", stateAt(nets, climber.below()), "the deck under the climber");
        // every strand's line runs through free cells (RatlineNetItem refuses a blocked line)
        for (BlockPos plate : RatlineNetsScene.FAN) {
            for (var cell : com.richardsenger.piratesnships.ship.rigging.RatlineNetRules.netCells(
                    RatlineNetsScene.plateRing(plate), RatlineNetsScene.hoopRing())) {
                BlockPos c = new BlockPos(cell.x(), cell.y(), cell.z());
                if (!c.equals(plate) && !c.equals(RatlineNetsScene.HOOP)) {
                    assertEquals(null, stateAt(nets, c), "the net's cell " + c + " from " + plate + " is free");
                }
            }
        }

        size(ShipSceneText.RAILINGS, 13, 9, 15);
        CompoundTag rails = schematic(ShipSceneText.RAILINGS);
        assertTrue(stateAt(rails, RailingsScene.GATE).startsWith(MOD + ":oak_railing_gate[facing=west,hinge=left,open=false"));
        assertEquals(MOD + ":oak_railing_port[facing=west,waterlogged=false]", stateAt(rails, RailingsScene.PORT));
        assertTrue(stateAt(rails, RailingsScene.PORT_GUN).startsWith(MOD + ":cannon[facing=west,load=empty,part=front"));
        assertTrue(stateAt(rails, RailingsScene.PORT_GUN.east()).startsWith(MOD + ":cannon[facing=west,load=empty,part=rear"));
        assertTrue(stateAt(rails, RailingsScene.BOW_GUN).startsWith(MOD + ":cannon[facing=north,load=empty,part=front"));
        assertTrue(stateAt(rails, RailingsScene.BOW_GUN.south()).startsWith(MOD + ":cannon[facing=north,load=empty,part=rear"));
        assertEquals(RailingsScene.GUN_PORT, RailingsScene.BOW_GUN.north(), "the bow gun stands inboard of its gun port");
        assertEquals(RailingsScene.PORT, RailingsScene.PORT_GUN.west(), "the port gun stands inboard of the railing port");
        assertEquals(MOD + ":dark_oak_bulwark_port[facing=north,open=false,propped=false,waterlogged=false]",
                stateAt(rails, RailingsScene.GUN_PORT));
        for (BlockPos p : RailingsScene.BOW_BULWARK) {
            assertTrue(stateAt(rails, p).startsWith(MOD + ":dark_oak_bulwark"), "the bow bulwark at " + p);
        }
        assertEquals("minecraft:spruce_planks", stateAt(rails, RailingsScene.BOW_GUN.below()), "the deck under the bow chaser");
        assertEquals("minecraft:lantern[hanging=false,waterlogged=false]", stateAt(rails, RailingsScene.LANTERN));
        assertTrue(stateAt(rails, RailingsScene.LANTERN.below()).contains("post_nw=true"), "the lantern stands on a post");
        assertEquals(MOD + ":swivel_gun[load=empty,mount=west,piece=yoke,waterlogged=false]", stateAt(rails, RailingsScene.SWIVEL));
        assertTrue(stateAt(rails, RailingsScene.SWIVEL.below()).startsWith(MOD + ":oak_railing["), "the swivel's railing");
        for (BlockPos p : RailingsScene.RUN) {
            assertTrue(stateAt(rails, p).startsWith(MOD + ":oak_railing[") && stateAt(rails, p).contains("west=true"), "run " + p);
        }
        assertEquals(null, stateAt(rails, RailingsScene.GANGWAY), "the gangway's cell is free");
        assertEquals("minecraft:stone_bricks", stateAt(rails, RailingsScene.GANGWAY.west().below()), "the pier under its tip");

        size(ShipSceneText.SHIP_IDENTITY, 13, 9, 13);
        CompoundTag identity = schematic(ShipSceneText.SHIP_IDENTITY);
        assertTrue(stateAt(identity, ShipIdentityScene.HELM).startsWith(MOD + ":helm[facing=south"));
        for (BlockPos b : ShipIdentityScene.BOARDS) {
            assertEquals(MOD + ":nameplate[facing=west,left=false,right=false,waterlogged=false]", stateAt(identity, b));
            assertEquals("minecraft:dark_oak_planks", stateAt(identity, b.east()), "the hull behind the board at " + b);
            assertEquals(null, stateAt(identity, b.west()), "the water's air in front of the board at " + b);
        }
        // the master is the board on the viewer's left (NameBoardRow: facing west, the left is north)
        assertEquals(net.minecraft.core.Direction.NORTH,
                com.richardsenger.piratesnships.ship.decor.NameBoardRow.left(net.minecraft.core.Direction.WEST));
        assertEquals(ShipIdentityScene.BOARDS.get(1).north(), ShipIdentityScene.BOARDS.get(0));
        assertEquals(MOD + ":figurehead_mermaid[facing=north]", stateAt(identity, ShipIdentityScene.FIGUREHEAD));
        assertEquals("minecraft:stripped_dark_oak_log[axis=y]", stateAt(identity, ShipIdentityScene.FIGUREHEAD.south()), "the stem");
        assertTrue(stateAt(identity, 5, 6, 0).startsWith("minecraft:spruce_log"), "the bowsprit over the figurehead");
        assertTrue(stateAt(identity, 11, 6, 6).startsWith(MOD + ":harbor_desk[facing=west"), "the harbor master's desk on the quay");
        assertEquals(null, stateAt(identity, 5, 6, 10), "the helmsman's place");

        size(CrewSceneText.ON_DECK, 13, 9, 13);
        CompoundTag deck = schematic(CrewSceneText.ON_DECK);
        for (BlockPos plate : new BlockPos[]{OnDeckScene.NET_A, OnDeckScene.NET_B}) {
            assertEquals(MOD + ":chainplate[face=floor,facing=north,waterlogged=false]", stateAt(deck, plate));
            assertTrue(stateAt(deck, plate.below()).startsWith(MOD + ":dark_oak_railing["), "the rail under " + plate);
        }
        for (BlockPos cell : OnDeckScene.LEAN_CELLS) {
            assertTrue(stateAt(deck, cell).startsWith(MOD + ":dark_oak_railing[") && stateAt(deck, cell).contains("west=true"),
                    "the leaner's railing at " + cell);
            assertEquals("minecraft:dark_oak_planks", stateAt(deck, cell.below()), "the deck edge under " + cell);
            assertEquals(null, stateAt(deck, cell.above()), "headroom over " + cell);
        }
        assertEquals("minecraft:spruce_planks", stateAt(deck, BlockPos.containing(OnDeckScene.BOAT).below()), "the longboat");
        assertEquals("minecraft:spruce_planks", stateAt(deck, BlockPos.containing(OnDeckScene.DOWN).below()), "the longboat");
        for (net.minecraft.world.phys.Vec3 at : new net.minecraft.world.phys.Vec3[]{OnDeckScene.DECK, OnDeckScene.ABOARD}) {
            assertEquals(null, stateAt(deck, BlockPos.containing(at)), "room on deck at " + at);
            assertEquals(null, stateAt(deck, BlockPos.containing(at).above()), "headroom on deck at " + at);
        }
    }

    /** No yard stands in the mast's own column (the yard rule, design.md §3.4). */
    private static void assertNoYardInTheMastColumn(CompoundTag structure, int mastX, int mastZ) {
        ListTag size = structure.getList("size", Tag.TAG_INT);
        for (int y = 0; y < size.getInt(1); y++) {
            String s = stateAt(structure, mastX, y, mastZ);
            assertTrue(s == null || !s.startsWith(MOD + ":yard["), "a yard in the mast's column at y " + y);
        }
    }

    private static String stateAt(CompoundTag structure, BlockPos pos) {
        return stateAt(structure, pos.getX(), pos.getY(), pos.getZ());
    }

    private static void size(String scene, int x, int y, int z) throws IOException {
        StructureTemplate template = new StructureTemplate();
        template.load(BuiltInRegistries.BLOCK.asLookup(), schematic(scene));
        assertEquals(x, template.getSize().getX(), scene);
        assertEquals(y, template.getSize().getY(), scene);
        assertEquals(z, template.getSize().getZ(), scene);
        // the base plate (y 0) is whole: Ponder fades it in first
        CompoundTag nbt = schematic(scene);
        for (int i = 0; i < x; i++) {
            for (int k = 0; k < z; k++) {
                assertNotNull(stateAt(nbt, i, 0, k), scene + " base plate at " + i + "," + k);
            }
        }
    }

    /** The block state at a template position as {@code name[key=value,...]}, or null for nothing (air). */
    private static String stateAt(CompoundTag structure, int x, int y, int z) {
        ListTag palette = structure.getList("palette", Tag.TAG_COMPOUND);
        ListTag blocks = structure.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag b = blocks.getCompound(i);
            ListTag pos = b.getList("pos", Tag.TAG_INT);
            if (pos.getInt(0) == x && pos.getInt(1) == y && pos.getInt(2) == z) {
                CompoundTag state = palette.getCompound(b.getInt("state"));
                CompoundTag props = state.getCompound("Properties");
                if (props.isEmpty()) return state.getString("Name");
                List<String> pairs = new ArrayList<>();
                for (String key : new TreeSet<>(props.getAllKeys())) pairs.add(key + "=" + props.getString(key));
                return state.getString("Name") + "[" + String.join(",", pairs) + "]";
            }
        }
        return null;
    }

    /** The committed NBT is exactly what the converter makes from the committed schematics. */
    @Test
    void committedSchematicsAreUpToDate() throws Exception {
        Assumptions.assumeTrue(pythonWorks(), "python3 is not available");
        Path out = Files.createDirectories(tmp.resolve("ponder"));
        List<String> cmd = new ArrayList<>(List.of("python3", "-I", root.resolve("tools/schem_to_structure.py").toString(),
                "--out", out.toString()));
        for (AlmanacScenes.Scene scene : AlmanacScenes.ALL) {
            cmd.add(root.resolve("art/schematics/structures/ponder/" + scene.schematic().getPath() + ".schem").toString());
        }
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String log = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertTrue(p.waitFor(60, TimeUnit.SECONDS), "converter timed out");
        assertEquals(0, p.exitValue(), log);
        for (AlmanacScenes.Scene scene : AlmanacScenes.ALL) {
            String name = scene.schematic().getPath() + ".nbt";
            assertArrayEquals(Files.readAllBytes(dir().resolve(name)), Files.readAllBytes(out.resolve(name)),
                    "ponder/" + name + ": rerun python3 tools/build_structures.py ponder/" + scene.schematic().getPath()
                            + " and commit the result");
        }
    }

    private static boolean pythonWorks() {
        try {
            Process p = new ProcessBuilder("python3", "--version").redirectErrorStream(true).start();
            return p.waitFor(20, TimeUnit.SECONDS) && p.exitValue() == 0;
        } catch (IOException | InterruptedException e) {
            return false;
        }
    }
}
