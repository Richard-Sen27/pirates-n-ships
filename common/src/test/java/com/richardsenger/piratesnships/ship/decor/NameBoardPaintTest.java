package com.richardsenger.piratesnships.ship.decor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NameBoardPaintTest {

    @Test
    void darkOfBlackIsTheSignOutline() {
        assertEquals(0xFFF0EBCC, NameBoardPaint.dark(0xFF000000));
    }

    @Test
    void darkScalesTo40Percent() {
        assertEquals(0xFF666666, NameBoardPaint.dark(0xFFFFFFFF));
    }

    @Test
    void plainPaintUsesTheFixedColour() {
        assertEquals(0xFF2A1A0E, NameBoardPaint.PLAIN.color(0xFF2A1A0E));
        assertTrue(NameBoardPaint.PLAIN.isPlain());
    }
}
