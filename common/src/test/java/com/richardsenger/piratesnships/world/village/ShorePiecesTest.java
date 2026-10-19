package com.richardsenger.piratesnships.world.village;

import com.richardsenger.piratesnships.mob.village.ResidentPosts;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STR12a over the committed NBT of the rebuilt pieces (design.md §10.1 "One lighthouse, by the water"): the dock head's
 * fittings (desk, notice board, pier and street connectors) and the lighthouse's and the net loft's residents' cells
 * stay where they were, the lighthouse's lamp is still there, and every ladder of a village piece leads somewhere: the
 * block above its top rung is open, or an open trapdoor of the ladder's facing (vanilla climbs it), never a floor (the
 * net loft's ladder ended under its landing).
 */
class ShorePiecesTest {

    private static final String MOD = "pirates_n_ships";
    private static Path dir;

    @BeforeAll
    static void setUp() {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("tools/schem_to_structure.py"))) root = root.getParent();
        assertNotNull(root, "project root");
        dir = root.resolve("common/src/main/resources/data/" + MOD + "/structure/village");
    }

    /** A block of a piece: its id and properties. */
    private record State(String id, CompoundTag props) {
        String prop(String key) {
            return props.getString(key);
        }
    }

    private static Map<BlockPos, State> blocks(String piece) throws IOException {
        CompoundTag structure = NbtIo.readCompressed(dir.resolve(piece + ".nbt"), NbtAccounter.unlimitedHeap());
        ListTag palette = structure.getList("palette", Tag.TAG_COMPOUND);
        ListTag blocks = structure.getList("blocks", Tag.TAG_COMPOUND);
        Map<BlockPos, State> out = new HashMap<>();
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag b = blocks.getCompound(i);
            CompoundTag state = palette.getCompound(b.getInt("state"));
            ListTag pos = b.getList("pos", Tag.TAG_INT);
            String id = state.getString("Name");
            if (id.equals("minecraft:jigsaw")) id = "jigsaw:" + b.getCompound("nbt").getString("name");
            out.put(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)), new State(id, state.getCompound("Properties")));
        }
        return out;
    }

    private static String id(Map<BlockPos, State> blocks, int x, int y, int z) {
        State s = blocks.get(new BlockPos(x, y, z));
        return s == null ? "minecraft:air" : s.id();
    }

    @Test
    void theDockHeadKeepsItsFittings() throws IOException {
        Map<BlockPos, State> dock = blocks("dock_head");
        assertEquals(MOD + ":harbor_desk", id(dock, 7, 1, 6), "the harbor master's desk");
        assertEquals("north", dock.get(new BlockPos(7, 1, 6)).prop("facing"), "the desk faces the door");
        assertEquals(MOD + ":notice_board", id(dock, 9, 1, 2), "the notice board");
        assertEquals("jigsaw:" + MOD + ":pier_out", id(dock, VillageLayout.DOCK_PIER_X, 0, 0), "the pier's connector (the berths hang from it)");
        assertEquals("jigsaw:" + MOD + ":streethead_out", id(dock, 2, 0, 10), "the inland street's connector");
        assertEquals("jigsaw:" + MOD + ":shore_out", id(dock, 10, 0, 3), "the shore connector");
        // the lighthouse's door opens onto the paving in front of the connector
        assertEquals("minecraft:air", id(dock, 10, 1, 3), "the quay before the lighthouse's door is open");
        // above it only the window's shutter, folded open flat against the hut's wall (south of the way through)
        State shutter = dock.get(new BlockPos(10, 2, 3));
        assertTrue(shutter == null || (shutter.id().endsWith("_trapdoor") && shutter.prop("open").equals("true")
                && shutter.prop("facing").equals("north")), "the quay before the lighthouse's door is open at head height: " + shutter);
    }

    @Test
    void theLighthouseKeepsItsLampAndItsKeeper() throws IOException {
        Map<BlockPos, State> tower = blocks("lighthouse");
        for (ResidentPosts.Slot slot : ResidentPosts.RESIDENTS.get(ResidentPosts.LIGHTHOUSE)) {
            for (ResidentPosts.Post post : slot.work()) assertStandable(tower, post.pos(), "lighthouse post " + post.pos().toShortString());
        }
        assertEquals("minecraft:glowstone", id(tower, 3, 15, 2), "the lantern room's light");
        assertEquals("minecraft:sea_lantern", id(tower, 3, 16, 2), "the lantern room's lamp");
        for (int y = 1; y <= 13; y++) assertEquals("minecraft:ladder", id(tower, 3, y, 4), "the ladder at y " + y);
        assertEquals("minecraft:spruce_trapdoor", id(tower, 3, 14, 4), "the hatch in the gallery floor");
        assertEquals("jigsaw:" + MOD + ":shore_in", id(tower, 3, 0, 0), "the shore connector before the door");
    }

    @Test
    void theNetLoftLadderClimbsThroughAHatch() throws IOException {
        Map<BlockPos, State> loft = blocks("net_loft");
        for (ResidentPosts.Slot slot : ResidentPosts.RESIDENTS.get(ResidentPosts.NET_LOFT)) {
            for (ResidentPosts.Post post : slot.work()) assertStandable(loft, post.pos(), "net loft post " + post.pos().toShortString());
        }
        for (int y = 1; y <= 3; y++) assertEquals("minecraft:ladder", id(loft, 3, y, 0), "the ladder at y " + y);
        State hatch = loft.get(new BlockPos(3, 4, 0));
        assertNotNull(hatch, "the hatch");
        assertEquals("minecraft:spruce_trapdoor", hatch.id(), "the hatch over the ladder");
        assertEquals("true", hatch.prop("open"), "the hatch stands open");
        assertEquals("north", hatch.prop("facing"), "the hatch has the ladder's facing");
        assertEquals("minecraft:spruce_door", id(loft, 3, 5, 1), "the loft door beside the hatch");
    }

    /** STR12a: every ladder of every village piece leads somewhere (see the class comment). */
    @Test
    void everyLadderLeadsSomewhere() throws IOException {
        List<String> stuck = new ArrayList<>();
        try (Stream<Path> files = Files.list(dir)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".nbt")).sorted().toList()) {
                String piece = file.getFileName().toString().replace(".nbt", "");
                Map<BlockPos, State> blocks = blocks(piece);
                blocks.forEach((pos, state) -> {
                    if (!state.id().equals("minecraft:ladder")) return;
                    State above = blocks.get(pos.above());
                    if (above == null || above.id().equals("minecraft:ladder") || above.id().equals("minecraft:air")
                            || above.id().equals("minecraft:cave_air")) return;
                    boolean hatch = above.id().endsWith("_trapdoor") && above.prop("open").equals("true")
                            && above.prop("facing").equals(state.prop("facing"));
                    if (!hatch) stuck.add(piece + " " + pos.toShortString() + " under " + above.id());
                });
            }
        }
        assertTrue(stuck.isEmpty(), "ladders ending under a block: " + stuck);
    }

    /** The post's cell is open (air, a carpet, a pressure plate) and stands on a block. */
    private static void assertStandable(Map<BlockPos, State> blocks, BlockPos pos, String what) {
        String at = id(blocks, pos.getX(), pos.getY(), pos.getZ());
        assertTrue(at.equals("minecraft:air") || at.equals("minecraft:cave_air") || at.endsWith("_carpet"), what + " is open: " + at);
        assertTrue(!id(blocks, pos.getX(), pos.getY() - 1, pos.getZ()).equals("minecraft:air"), what + " stands on a block");
    }
}
