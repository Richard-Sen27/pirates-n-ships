package com.richardsenger.piratesnships.trade.client;

import com.richardsenger.piratesnships.core.client.gui.GuiKit;
import com.richardsenger.piratesnships.core.text.Num;
import com.richardsenger.piratesnships.trade.cargo.CargoLayout;
import com.richardsenger.piratesnships.trade.cargo.CargoMenu;
import com.richardsenger.piratesnships.trade.cargo.CargoText;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * The screen of a cargo crate or barrel (CARGO3b) in the mod's style ({@link GuiKit}): a wooden frame, the block's
 * name on the header plaque, a parchment panel with the cargo slots and the weight line ("Weight: 144 of 576"), and a
 * second parchment panel with the player's inventory. A locked tail slot (past the configured slot count, to fill the
 * last row of nine) is drawn as a closed, nailed hatch so it reads as unusable. Positions come from
 * {@link CargoLayout}, the same as the menu's slots.
 */
public class CargoScreen extends AbstractContainerScreen<CargoMenu> {

    // slot wells on parchment: dark rim top left, light rim bottom right, as vanilla's slots
    private static final int WELL_SHADE = 0xFF6B5238;
    private static final int WELL_LIGHT = 0xFFF2E6C8;
    private static final int WELL_FILL = 0xFFB9A17A;
    // the hatch over a locked slot: planks, seams, a batten and nails
    private static final int HATCH_WOOD = 0xFF84593A;
    private static final int HATCH_WOOD_LIGHT = 0xFF9A6C47;
    private static final int HATCH_SEAM = 0xFF4E3320;
    private static final int HATCH_NAIL = 0xFF2C2018;

    private final int rows;

    public CargoScreen(CargoMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.rows = menu.getRowCount();
        this.imageWidth = CargoLayout.WIDTH;
        this.imageHeight = CargoLayout.height(rows);
        this.inventoryLabelX = CargoLayout.GRID_X;
        this.inventoryLabelY = CargoLayout.inventoryLabelY(rows);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        int inner = x + CargoLayout.FRAME;
        int innerW = imageWidth - 2 * CargoLayout.FRAME;
        GuiKit.frame(g, x, y, imageWidth, imageHeight);
        GuiKit.header(g, font, title, inner, y + CargoLayout.HEADER_Y, innerW);
        GuiKit.parchment(g, inner + 1, y + CargoLayout.CARGO_PANEL_Y, innerW - 2,
                CargoLayout.cargoPanelBottom(rows) - CargoLayout.CARGO_PANEL_Y);
        GuiKit.parchment(g, inner + 1, y + CargoLayout.playerPanelTop(rows), innerW - 2,
                CargoLayout.playerPanelBottom(rows) - CargoLayout.playerPanelTop(rows));
        for (Slot slot : menu.slots) {
            int sx = x + slot.x - 1;
            int sy = y + slot.y - 1;
            if (slot.container != menu.getContainer() || !menu.isLocked(slot.getContainerSlot())) well(g, sx, sy);
            else hatch(g, sx, sy);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        // the title is on the header plaque (renderBg)
        int maxW = imageWidth - 2 * CargoLayout.GRID_X;
        GuiKit.ink(g, font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, maxW, GuiKit.INK_DIM);
        int full = menu.fullWeight();
        if (full > 0) {
            int weight = menu.weight();
            Component line = Component.translatable(CargoText.WEIGHT, Num.whole(weight), Num.whole(full));
            GuiKit.ink(g, font, line, CargoLayout.GRID_X, CargoLayout.weightY(rows), maxW, weight > full ? GuiKit.INK_RED : GuiKit.INK);
        }
    }

    /** An empty slot's well on parchment, 18 x 18 at {@code x, y}. */
    private static void well(GuiGraphics g, int x, int y) {
        int s = CargoLayout.SLOT;
        g.fill(x, y, x + s, y + s, WELL_SHADE);
        g.fill(x + 1, y + 1, x + s, y + s, WELL_LIGHT);
        g.fill(x + 1, y + 1, x + s - 1, y + s - 1, WELL_FILL);
    }

    /** A closed hatch over a locked slot: three planks, a batten across, a nail at each end of the batten. */
    private static void hatch(GuiGraphics g, int x, int y) {
        int s = CargoLayout.SLOT;
        g.fill(x, y, x + s, y + s, HATCH_SEAM);
        g.fill(x + 1, y + 1, x + s - 1, y + s - 1, HATCH_WOOD);
        // plank seams and a lighter top edge on each plank
        for (int py : new int[]{y + 1, y + 7, y + 12}) g.fill(x + 1, py, x + s - 1, py + 1, HATCH_WOOD_LIGHT);
        g.fill(x + 1, y + 6, x + s - 1, y + 7, HATCH_SEAM);
        g.fill(x + 1, y + 11, x + s - 1, y + 12, HATCH_SEAM);
        // a batten from top left to bottom right
        for (int i = 2; i < s - 2; i++) g.fill(x + i, y + i - 1, x + i + 1, y + i + 2, HATCH_SEAM);
        g.fill(x + 3, y + 3, x + 5, y + 5, HATCH_NAIL);
        g.fill(x + s - 5, y + s - 5, x + s - 3, y + s - 3, HATCH_NAIL);
    }
}
