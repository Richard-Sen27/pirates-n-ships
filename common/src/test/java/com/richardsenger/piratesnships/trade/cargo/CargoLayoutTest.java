package com.richardsenger.piratesnships.trade.cargo;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** CARGO3b: the cargo screen's layout keeps every part inside the frame and clear of the others, for 1..3 rows. */
class CargoLayoutTest {

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3})
    void partsStackWithoutOverlap(int rows) {
        assertTrue(CargoLayout.HEADER_Y + CargoLayout.HEADER_H <= CargoLayout.CARGO_PANEL_Y, "header above the cargo panel");
        assertTrue(CargoLayout.cargoSlotY(0) - 1 > CargoLayout.CARGO_PANEL_Y, "first well inside the cargo panel");
        int lastWellBottom = CargoLayout.cargoSlotY(rows - 1) - 1 + CargoLayout.SLOT;
        assertTrue(lastWellBottom <= CargoLayout.weightY(rows), "weight line under the slots");
        assertTrue(CargoLayout.weightY(rows) + 9 <= CargoLayout.cargoPanelBottom(rows), "weight line inside the panel");
        assertTrue(CargoLayout.cargoPanelBottom(rows) < CargoLayout.playerPanelTop(rows), "a gap between the panels");
        assertTrue(CargoLayout.inventoryLabelY(rows) + 9 <= CargoLayout.inventorySlotY(rows, 0) - 1, "label above the inventory");
        assertTrue(CargoLayout.inventorySlotY(rows, 2) - 1 + CargoLayout.SLOT < CargoLayout.hotbarY(rows) - 1, "hotbar apart");
        assertTrue(CargoLayout.hotbarY(rows) - 1 + CargoLayout.SLOT <= CargoLayout.playerPanelBottom(rows), "hotbar inside the panel");
        assertEquals(CargoLayout.playerPanelBottom(rows) + CargoLayout.FRAME, CargoLayout.height(rows), "frame below");
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3})
    void gridIsCentredInsideTheFrame(int rows) {
        int left = CargoLayout.slotX(0) - 1;
        int right = CargoLayout.slotX(8) - 1 + CargoLayout.SLOT;
        assertEquals(left, CargoLayout.WIDTH - right, "as much room left as right");
        assertTrue(left > CargoLayout.FRAME + 1, "wells clear of the wooden frame");
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3})
    void eachRowAddsOneSlotHeight(int rows) {
        assertEquals(CargoLayout.height(1) + (rows - 1) * CargoLayout.SLOT, CargoLayout.height(rows));
    }
}
