package com.richardsenger.piratesnships.ship.decor.railing;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * Where a bulwark gun port cell sits in its opening (CAN4b): a one-block port, or the lower or upper cell of a port two
 * blocks high (two gun ports facing the same way stacked, where the bulwark or the hull side is two high), whose lid
 * the upper cell carries ({@link BulwarkRules#portHeight}).
 */
public enum PortHeight implements StringRepresentable {
    SINGLE, LOWER, UPPER;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
