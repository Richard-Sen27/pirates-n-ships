package com.richardsenger.piratesnships.mob.kraken;

import java.util.Locale;

/**
 * The kraken's two variants (KRK2, docs/design.md §12): the kraken of K1a and the elder kraken, about 2.2 times its size,
 * rarer, with its own look and drop. Pure; saved by {@link #id()} and synced by ordinal on {@link Kraken}.
 */
public enum KrakenVariant {
    KRAKEN,
    ELDER;

    /** The save and command name: {@code kraken} or {@code elder}. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean elder() {
        return this == ELDER;
    }

    /** The variant named {@code id}, or {@link #KRAKEN} for anything else. */
    public static KrakenVariant byId(String id) {
        for (KrakenVariant v : values()) if (v.id().equals(id)) return v;
        return KRAKEN;
    }

    /** The variant of ordinal {@code i}, clamped. */
    public static KrakenVariant byOrdinal(int i) {
        KrakenVariant[] all = values();
        return all[Math.max(0, Math.min(all.length - 1, i))];
    }
}
