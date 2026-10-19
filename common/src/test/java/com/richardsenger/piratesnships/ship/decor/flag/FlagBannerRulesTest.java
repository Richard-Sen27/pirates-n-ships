package com.richardsenger.piratesnships.ship.decor.flag;

import com.richardsenger.piratesnships.ship.decor.flag.FlagBannerRules.Result;
import com.richardsenger.piratesnships.ship.decor.flag.FlagBannerRules.Slot;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** FLG4: which grids the {@code flag_banner} recipe takes. */
class FlagBannerRulesTest {

    @Test
    void aFlagAndABannerCustomiseInAnyOrder() {
        assertEquals(Result.CUSTOMISE, FlagBannerRules.match(List.of(Slot.PLAIN_FLAG, Slot.BANNER), true));
        assertEquals(Result.CUSTOMISE, FlagBannerRules.match(List.of(Slot.BANNER, Slot.PLAIN_FLAG), true));
        assertEquals(Result.CUSTOMISE, FlagBannerRules.match(List.of(Slot.CUSTOMISED_FLAG, Slot.BANNER), true),
                "a customised flag takes a new field");
    }

    @Test
    void aCustomisedFlagAloneIsStripped() {
        assertEquals(Result.STRIP, FlagBannerRules.match(List.of(Slot.CUSTOMISED_FLAG), true));
        assertEquals(Result.NONE, FlagBannerRules.match(List.of(Slot.PLAIN_FLAG), true), "a plain flag alone makes nothing");
    }

    @Test
    void anythingElseIsRefused() {
        assertEquals(Result.NONE, FlagBannerRules.match(List.of(), true));
        assertEquals(Result.NONE, FlagBannerRules.match(List.of(Slot.BANNER), true));
        assertEquals(Result.NONE, FlagBannerRules.match(List.of(Slot.PLAIN_FLAG, Slot.BANNER, Slot.BANNER), true), "two banners");
        assertEquals(Result.NONE, FlagBannerRules.match(List.of(Slot.PLAIN_FLAG, Slot.PLAIN_FLAG, Slot.BANNER), true), "two flags");
        assertEquals(Result.NONE, FlagBannerRules.match(List.of(Slot.CUSTOMISED_FLAG, Slot.CUSTOMISED_FLAG), true));
        assertEquals(Result.NONE, FlagBannerRules.match(List.of(Slot.PLAIN_FLAG, Slot.BANNER, Slot.OTHER), true), "an extra item");
        assertEquals(Result.NONE, FlagBannerRules.match(List.of(Slot.CUSTOMISED_FLAG, Slot.OTHER), true));
    }

    @Test
    void nothingMatchesWhileTheRecipeIsOff() {
        assertEquals(Result.NONE, FlagBannerRules.match(List.of(Slot.PLAIN_FLAG, Slot.BANNER), false));
        assertEquals(Result.NONE, FlagBannerRules.match(List.of(Slot.CUSTOMISED_FLAG), false));
    }
}
