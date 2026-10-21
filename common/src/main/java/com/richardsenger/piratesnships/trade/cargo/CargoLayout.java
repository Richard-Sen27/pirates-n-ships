package com.richardsenger.piratesnships.trade.cargo;

/**
 * Where everything sits on a cargo container's screen (CARGO3b), pure, so the menu's slot positions and the screen's
 * panels come from one place and JUnit can check them. Coordinates are relative to the screen's top left corner;
 * a slot position is where its item is drawn (its well is one pixel larger on every side).
 *
 * <pre>
 *   wooden frame (8)
 *   header plaque with the block's name             y  8..24
 *   cargo panel: rows of nine, then the weight line  y 27..{@link #cargoPanelBottom}
 *   player panel: "Inventory", three rows, hotbar    y {@link #playerPanelTop}..{@link #playerPanelBottom}
 *   wooden frame (8)
 * </pre>
 */
public final class CargoLayout {

    public static final int WIDTH = 188;
    public static final int FRAME = 8;
    public static final int HEADER_Y = 8;
    public static final int HEADER_H = 16;
    public static final int SLOT = 18;
    /** Left edge of the slot grid's first well; items sit one pixel further in. */
    public static final int GRID_X = 13;
    public static final int CARGO_PANEL_Y = 27;
    private static final int PAD = 4;
    private static final int LINE_H = 9;
    private static final int GAP = 3;

    private CargoLayout() {
    }

    /** Item x of column {@code col} (0..8), for the cargo grid and the player's inventory alike. */
    public static int slotX(int col) {
        return GRID_X + 1 + col * SLOT;
    }

    /** Item y of cargo row {@code row}. */
    public static int cargoSlotY(int row) {
        return CARGO_PANEL_Y + PAD + 1 + row * SLOT;
    }

    /** Baseline top of the weight line, under the cargo rows. */
    public static int weightY(int rows) {
        return CARGO_PANEL_Y + PAD + rows * SLOT + GAP;
    }

    public static int cargoPanelBottom(int rows) {
        return weightY(rows) + LINE_H + GAP;
    }

    public static int playerPanelTop(int rows) {
        return cargoPanelBottom(rows) + GAP;
    }

    /** Top of the "Inventory" label. */
    public static int inventoryLabelY(int rows) {
        return playerPanelTop(rows) + PAD;
    }

    /** Item y of the player's main inventory row {@code row} (0..2). */
    public static int inventorySlotY(int rows, int row) {
        return inventoryLabelY(rows) + LINE_H + 2 + row * SLOT;
    }

    /** Item y of the hotbar. */
    public static int hotbarY(int rows) {
        return inventorySlotY(rows, 3) + PAD;
    }

    public static int playerPanelBottom(int rows) {
        return hotbarY(rows) + SLOT - 1 + PAD;
    }

    public static int height(int rows) {
        return playerPanelBottom(rows) + FRAME;
    }
}
