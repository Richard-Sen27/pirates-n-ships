package com.richardsenger.piratesnships.world.structure;

import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;

import java.util.List;
import java.util.Set;

/**
 * The shore buildings (STR12a, design.md §10.1 "One lighthouse, by the water"; the human, 2026-10-19: "a village had
 * multiple 'light towers', which doesn't make any sense. one is enough and it should be close to the water"): a rigid
 * building hung from the start piece's {@code shore_out} beside the quay (the village's lighthouse), not from a trail.
 *
 * <p>The plan treats it as a land building ({@code PortStructure.landNodes}: the corners rule, so a tower over deep water
 * is dropped, never shifted away from the quay), pads it like a building on a street ({@link Terraform#padded}) and
 * keeps one lighthouse per port, the one nearest the sea ({@link PlanRepair#oneLighthouse}). Pure: nothing here reads
 * the world.
 */
public final class ShoreBuildings {

    /** The lighthouse's template (its last path segment, {@link StructureLayout#templateName}). */
    public static final String LIGHTHOUSE = "lighthouse";
    /** STR12c: the round stone tower, the lighthouse's second design. */
    public static final String LIGHTHOUSE_STONE = "lighthouse_stone";
    /** The lighthouse templates (every design). */
    public static final Set<String> LIGHTHOUSES = Set.of(LIGHTHOUSE, LIGHTHOUSE_STONE);
    /** The templates that hang from a start piece's shore connector (or, STR12c, stand where the planner puts them). */
    public static final Set<String> PIECES = LIGHTHOUSES;
    /** STR12c: the stone mole's templates ({@code mole_<length>}). */
    public static final String MOLE_PREFIX = "mole_";

    private ShoreBuildings() {
    }

    /** The template name of {@code piece} ({@code "?"} for a piece that is not a pool element). */
    public static String name(StructurePiece piece) {
        return piece instanceof PoolElementStructurePiece p ? StructureLayout.templateName(p.getElement().toString()) : "?";
    }

    /**
     * Whether {@code piece} is a shore building: a rigid piece of {@link #PIECES}. STR12a counted only one hung from a
     * rigid parent (the dock head); STR12c's tower also stands at the end of a shore path, on a mole's tip or on its own
     * on a headland, and the lighthouse is in no buildings pool any more.
     */
    public static boolean isShoreBuilding(StructurePiece piece) {
        if (!(piece instanceof PoolElementStructurePiece p) || p.getElement().getProjection() != StructureTemplatePool.Projection.RIGID) {
            return false;
        }
        return PIECES.contains(name(piece));
    }

    /** STR12c: whether {@code name} is a lighthouse template (either design). */
    public static boolean isLighthouse(String name) {
        return LIGHTHOUSES.contains(name);
    }

    /** STR12c: whether {@code piece} is a stone mole. */
    public static boolean isMole(StructurePiece piece) {
        return name(piece).startsWith(MOLE_PREFIX);
    }

    /**
     * STR12c: whether shore building {@code piece} stands on a mole's tip: its box touches a mole's box of
     * {@code pieces} and its foundation lies within the mole's rows (it hangs from the mole's tip connector, over the
     * water). Such a tower gets no pad: the mole's footings ({@link MoleFootings}) carry it down to the sea floor.
     */
    public static boolean onMole(StructurePiece piece, List<StructurePiece> pieces) {
        if (!isShoreBuilding(piece)) return false;
        BoundingBox box = piece.getBoundingBox();
        for (StructurePiece other : pieces) {
            if (other == piece || !isMole(other)) continue;
            BoundingBox mole = other.getBoundingBox();
            if (mole.inflatedBy(1).intersects(box) && box.minY() >= mole.minY() && box.minY() <= mole.maxY()) return true;
        }
        return false;
    }

    /**
     * The index of the box nearest the column ({@code x}, {@code z}) (horizontal distance from the column to the box,
     * 0 inside it; the first of equals), or -1 for none.
     */
    public static int nearest(List<BoundingBox> boxes, int x, int z) {
        int best = -1;
        long bestDistance = Long.MAX_VALUE;
        for (int i = 0; i < boxes.size(); i++) {
            BoundingBox b = boxes.get(i);
            long dx = Math.max(0, Math.max(b.minX() - x, x - b.maxX()));
            long dz = Math.max(0, Math.max(b.minZ() - z, z - b.maxZ()));
            long d = dx * dx + dz * dz;
            if (d < bestDistance) {
                best = i;
                bestDistance = d;
            }
        }
        return best;
    }
}
