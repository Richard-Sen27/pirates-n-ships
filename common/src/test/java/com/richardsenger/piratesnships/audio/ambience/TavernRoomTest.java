package com.richardsenger.piratesnships.audio.ambience;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** AUD2: the tavern's bounds and the murmur's gain and fade. */
class TavernRoomTest {

    private static final TavernRoom ROOM = new TavernRoom(10, 64, 20, 22, 72, 30);

    @Test
    void boundsCoverTheWholeBlocks() {
        assertTrue(ROOM.contains(10, 64, 20), "the first block's corner");
        assertTrue(ROOM.contains(22.9, 72.9, 30.9), "inside the last block");
        assertFalse(ROOM.contains(23, 65, 25), "past the last block");
        assertFalse(ROOM.contains(9.99, 65, 25));
        assertEquals(0, ROOM.outside(15, 65, 25));
        assertEquals(3, ROOM.outside(26, 65, 25), 1e-9, "three blocks out of the east wall");
        assertEquals(5, ROOM.outside(7, 64, 35), 1e-9, "a corner: 3 west and 4 north");
        assertEquals(16.5, ROOM.centreX(), 1e-9);
        assertEquals(25.5, ROOM.centreZ(), 1e-9);
        assertThrows(IllegalArgumentException.class, () -> new TavernRoom(5, 0, 0, 4, 0, 0));
    }

    @Test
    void fullInsideMuffledByTheDoorSilentFurther() {
        assertEquals(1, TavernRoom.gain(0, 2, 1));
        assertEquals(TavernRoom.MUFFLED, TavernRoom.gain(4, 2, 1));
        assertEquals(TavernRoom.MUFFLED, TavernRoom.gain(TavernRoom.MUFFLE_RANGE, 2, 1));
        assertEquals(0, TavernRoom.gain(TavernRoom.MUFFLE_RANGE + 0.1, 2, 1));
    }

    @Test
    void anEmptyTavernIsQuiet() {
        assertEquals(0, TavernRoom.gain(0, 0, 1));
        assertEquals(0, TavernRoom.gain(0, 1, 2));
        assertEquals(1, TavernRoom.gain(0, 0, 0), "min residents 0 plays even empty");
    }

    @Test
    void fadesOverTheGivenTicks() {
        double v = 0;
        int n = 0;
        while (v < 1) {
            v = TavernRoom.fade(v, 1, 40);
            n++;
        }
        assertEquals(40, n, "two seconds in");
        assertEquals(TavernRoom.MUFFLED, TavernRoom.fade(TavernRoom.MUFFLED + 0.01, TavernRoom.MUFFLED, 40), 1e-9, "never overshoots");
        assertEquals(0.975, TavernRoom.fade(1, 0, 40), 1e-9);
    }

    @Test
    void theVillagesTavernAndInnArePieces() {
        assertTrue(TavernRoom.isTavern("LegacySingle[Left[pirates_n_ships:village/tavern]]"));
        assertTrue(TavernRoom.isTavern("Single[Left[pirates_n_ships:village/inn]]"));
        assertFalse(TavernRoom.isTavern("Single[Left[pirates_n_ships:pirate_island/tavern_hut]]"), "an island's hut has no guests");
        assertFalse(TavernRoom.isTavern("Single[Left[pirates_n_ships:village/tavern_sign]]"));
        assertFalse(TavernRoom.isTavern("Single[Left[pirates_n_ships:village/house_small]]"));
    }
}
