package com.richardsenger.piratesnships.ship.decor.client;

import com.richardsenger.piratesnships.platform.event.ClientEvents;
import com.richardsenger.piratesnships.ship.decor.ShipDecor;
import com.richardsenger.piratesnships.law.flag.FlagKind;
import com.richardsenger.piratesnships.ship.decor.flag.FlagField;
import com.richardsenger.piratesnships.ship.decor.flag.FlagItemTint;
import com.richardsenger.piratesnships.ship.decor.flag.Flags;
import com.richardsenger.piratesnships.ship.decor.flag.client.FlagClothRenderer;

/** Client setup of the {@code ship.decor} module (physical client only, from {@code ShipDecorModule.initClient()}). */
public final class ShipDecorClient {

    private ShipDecorClient() {
    }

    public static void init() {
        // The ship's name on the nameplate's board (G8)
        ClientEvents.registerBlockEntityRenderer(ShipDecor.NAMEPLATE_BLOCK_ENTITY, NameplateRenderer::new);
        // The flag cloth at its exact downwind yaw, banner flags in the banner's base colour (FL1)
        ClientEvents.registerBlockEntityRenderer(Flags.FLAGPOLE_BLOCK_ENTITY, FlagClothRenderer::new);
        // FLG4: the faction flag items' cloth, in its own colours or a customised flag's field colour
        for (var flag : Flags.flagItems()) {
            ClientEvents.registerItemColor((stack, tintIndex) -> {
                FlagKind kind = Flags.kindOf(stack);
                return kind == null ? -1 : FlagItemTint.color(kind, FlagField.of(stack), tintIndex);
            }, flag);
        }
        // The ship's bell swinging about its yoke when rung (BELL1)
        ClientEvents.registerAdditionalModel(ShipsBellRenderer.BELL_MODEL);
        ClientEvents.registerAdditionalModel(ShipsBellRenderer.CLAPPER_MODEL);
        ClientEvents.registerBlockEntityRenderer(ShipDecor.SHIPS_BELL_BLOCK_ENTITY, ShipsBellRenderer::new);
    }
}
