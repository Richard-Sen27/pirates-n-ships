package com.richardsenger.piratesnships.trade.cargo;

import com.richardsenger.piratesnships.core.datagen.LangBuilder;

/**
 * Translation keys of the cargo containers and their English text (datagen). The containers' screen title is the
 * block's own name (CARGO3); what is left here are the tooltip lines of old filled crate items and plunder.
 */
public final class CargoText {

    public static final String TOOLTIP = "pirates_n_ships.cargo.tooltip";
    public static final String PLUNDERED_TOOLTIP = "pirates_n_ships.plundered.tooltip";

    private CargoText() {
    }

    public static void lang(LangBuilder lang) {
        lang.add(TOOLTIP, "%s × %s")
                .add(PLUNDERED_TOOLTIP, "Plundered");
    }
}
