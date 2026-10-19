package com.richardsenger.piratesnships.almanac.ponder;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * PND6a: a scene that moves its ship makes exactly her cells its section ({@link SetShip}, the twin of
 * {@code art/structures/ponder/_ship.py}'s {@code vessel}): no sea cell rides along (it would leave a hole where it
 * was), and no block of her hull stays behind. Reads the committed schematics.
 */
class SetShipTest {

    /** What the set builds a hull from; nothing else of these is in the three sets. */
    private static final Set<String> HULL = Set.of("dark_oak_planks", "stripped_dark_oak_log", "spruce_planks", "spruce_log",
            "dark_oak_fence", "spruce_trapdoor", "dark_oak_slab");

    @BeforeAll
    static void setUp() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void theAssemblySectionIsTheShip() throws IOException {
        check(AlmanacScenes.SHIP_ASSEMBLY, ShipAssemblyScene.SHIP);
    }

    @Test
    void theMooringSectionIsTheShip() throws IOException {
        check(AlmanacScenes.MOORING, MooringScene.SHIP);
    }

    @Test
    void theCargoSectionIsTheShip() throws IOException {
        check(AlmanacScenes.CARGO_AND_WEIGHT, CargoAndWeightScene.SHIP);
    }

    @Test
    void theProfileIsTheSetsProfile() {
        // _ship.py's profile(11, 3): the bow fines in over three rows, the transom one narrower
        assertEquals(List.of(0, 1, 2, 3, 3, 3, 3, 3, 3, 3, 2), toList(SetShip.standard(6, 1).hw()));
        assertEquals(List.of(0, 1, 2, 2, 2, 2, 2, 2, 1), toList(SetShip.vessel(6, 2, 9, 2, -1, 3, 5).hw()));
    }

    private static List<Integer> toList(int[] a) {
        List<Integer> out = new ArrayList<>();
        for (int i : a) out.add(i);
        return out;
    }

    private static void check(ResourceLocation scene, SetShip ship) throws IOException {
        Map<BlockPos, BlockState> blocks = SceneViewTest.schematic(scene);
        Set<BlockPos> cells = new HashSet<>(ship.positions());
        List<String> wrong = new ArrayList<>();
        for (BlockPos p : cells) {
            BlockState s = blocks.get(p);
            if (s != null && !s.getFluidState().isEmpty() && s.getBlock() == net.minecraft.world.level.block.Blocks.WATER) {
                wrong.add("sea in the ship's section at " + p.toShortString());
            }
        }
        for (Map.Entry<BlockPos, BlockState> e : blocks.entrySet()) {
            String path = BuiltInRegistries.BLOCK.getKey(e.getValue().getBlock()).getPath();
            if (HULL.contains(path) && !cells.contains(e.getKey())) {
                wrong.add(path + " left out of the ship's section at " + e.getKey().toShortString());
            }
        }
        assertTrue(wrong.isEmpty(), scene + ": " + wrong);
    }
}
