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
    /** The templates that hang from a start piece's shore connector. */
    public static final Set<String> PIECES = Set.of(LIGHTHOUSE);

    private ShoreBuildings() {
    }

    /** The template name of {@code piece} ({@code "?"} for a piece that is not a pool element). */
    public static String name(StructurePiece piece) {
        return piece instanceof PoolElementStructurePiece p ? StructureLayout.templateName(p.getElement().toString()) : "?";
    }

    /**
     * Whether {@code piece} is a shore building: a rigid piece of {@link #PIECES} hung from a rigid parent (the dock head;
     * one hung from a street is an ordinary building, {@code PortStructure.sinksIntoTerrain}).
     */
    public static boolean isShoreBuilding(StructurePiece piece) {
        if (!(piece instanceof PoolElementStructurePiece p) || p.getElement().getProjection() != StructureTemplatePool.Projection.RIGID) {
            return false;
        }
        if (!PIECES.contains(name(piece))) return false;
        return p.getJunctions().isEmpty() || p.getJunctions().get(0).getDestProjection() == StructureTemplatePool.Projection.RIGID;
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
