package com.richardsenger.piratesnships.almanac.ponder;

import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;

/**
 * The vessel of the Ponder sets (PND6a, art/README.md "Ponder sets (PND6a)") as plain geometry, the twin of
 * {@code art/structures/ponder/_ship.py}'s {@code vessel}: the stem at {@code (cx, bow)}, row {@code i} aft of it
 * {@code hw[i]} to each side, the keel on {@code keel} (none when negative), the floor one narrower on {@code floor},
 * the sides and the hold up to the deck on {@code deck}, the bulwark row over it. A scene that moves her (assembly,
 * mooring, cargo) makes exactly her cells its section ({@link #cells}), never the sea round her; {@code SetShipTest}
 * reads the schematics and keeps the two in step.
 */
record SetShip(int cx, int bow, int[] hw, int keel, int floor, int deck) {

    /** {@code _ship.py}'s {@code profile}: the bow fines in over {@code beam} rows, the transom one narrower. */
    static SetShip vessel(int cx, int bow, int length, int beam, int keel, int floor, int deck) {
        int[] hw = new int[length];
        for (int i = 0; i < length; i++) {
            hw[i] = Math.min(i, beam);
        }
        hw[length - 1] = Math.max(1, beam - 1);
        return new SetShip(cx, bow, hw, keel, floor, deck);
    }

    /** The sets' standard vessel: seven wide, eleven long, keel on y 1, floor y 2, deck y 5 (sea to y 4). */
    static SetShip standard(int cx, int bow) {
        return vessel(cx, bow, 11, 3, 1, 2, 5);
    }

    int stern() {
        return bow + hw.length - 1;
    }

    int rail() {
        return deck + 1;
    }

    int half(int z) {
        int i = z - bow;
        return i >= 0 && i < hw.length ? hw[i] : -1;
    }

    boolean inside(int x, int z) {
        int w = half(z);
        return w >= 0 && Math.abs(x - cx) <= w;
    }

    boolean floorInside(int x, int z) {
        int i = z - bow;
        return i > 0 && i < hw.length - 1 && Math.abs(x - cx) <= hw[i] - 1;
    }

    /**
     * Every cell of the ship: the keel, the floor, every column of the plan from the row over the floor up to the
     * bulwark row (the hold's air included), the stem, the bowsprit, the rudder post and the name boards.
     */
    List<BlockPos> positions() {
        List<BlockPos> out = new ArrayList<>();
        if (keel >= 0) {
            for (int z = bow + 2; z < stern() - 1; z++) {
                out.add(new BlockPos(cx, keel, z));
            }
        }
        for (int z = bow; z <= stern(); z++) {
            int w = half(z);
            for (int x = cx - w; x <= cx + w; x++) {
                if (z == bow || floorInside(x, z)) {
                    out.add(new BlockPos(x, floor, z));
                }
                for (int y = floor + 1; y <= rail(); y++) {
                    out.add(new BlockPos(x, y, z));
                }
            }
        }
        if (bow > 0) {
            out.add(new BlockPos(cx, rail(), bow - 1));
        }
        for (int y = floor + 1; y < deck; y++) {
            out.add(new BlockPos(cx, y, stern() + 1));
        }
        for (int x = cx - 1; x <= cx + 1; x++) {
            out.add(new BlockPos(x, deck, stern() + 1));
        }
        return out;
    }

    /** {@link #positions} as a Ponder selection. */
    Selection cells(SceneBuildingUtil util) {
        Selection out = null;
        for (BlockPos p : positions()) {
            Selection one = util.select().position(p);
            out = out == null ? one : out.add(one);
        }
        return out;
    }
}
