package com.richardsenger.piratesnships.mob.sailor;

import com.richardsenger.piratesnships.combat.content.CombatContent;
import com.richardsenger.piratesnships.combat.firearms.FirearmContent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Optional;

/**
 * What a sailor carries (MOB5, docs/design.md §9 "Armed sailors and sailor looks"): nothing (it runs as sailors always
 * did), a cutlass (a duelist through the melee engine) or a musket (the soldier's musket drill). An armed sailor defends
 * itself and the people around it and never attacks unprovoked ({@code HostilityRules#defends}). The rolls are pure; only
 * {@link #weapon()} touches the registries.
 *
 * <p>PISTOL comes once MOB4's pistoleer goal is on main: a fourth constant, its weapon and its goal in {@code Sailor}.
 */
public enum SailorArming {
    UNARMED,
    CUTLASS,
    MUSKET;

    /** Saved and synced as this byte; {@link #UNSET} before the first roll. */
    public static final byte UNSET = -1;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean armed() {
        return this != UNARMED;
    }

    public byte code() {
        return (byte) ordinal();
    }

    /** The arming of a saved or synced byte; {@code null} for {@link #UNSET} or an unknown value. */
    public static @Nullable SailorArming byCode(int code) {
        return code >= 0 && code < values().length ? values()[code] : null;
    }

    public static Optional<SailorArming> byId(String id) {
        for (SailorArming a : values()) if (a.id().equals(id)) return Optional.of(a);
        return Optional.empty();
    }

    /**
     * A natural sailor's arming: armed with the chance {@code armedFraction} ({@code mobs.sailors.armed_fraction}),
     * then a musket with the chance {@code musketShare} ({@code mobs.sailors.musket_share}), else a cutlass.
     */
    public static SailorArming roll(RandomSource random, double armedFraction, double musketShare) {
        if (armedFraction <= 0 || random.nextDouble() >= armedFraction) return UNARMED;
        return random.nextDouble() < musketShare ? MUSKET : CUTLASS;
    }

    /** {@link #roll} with the default musket share. */
    public static SailorArming roll(RandomSource random, double armedFraction) {
        return roll(random, armedFraction, SailorConfig.DEFAULT_MUSKET_SHARE);
    }

    /**
     * An arming by weights (a merchant convoy's fighters: {@code world_simulation.materialize.merchant_*_weight}); all
     * weights zero or less gives {@link #CUTLASS}, a fighter is armed.
     */
    public static SailorArming weighted(RandomSource random, int cutlass, int musket, int unarmed) {
        int c = Math.max(0, cutlass), m = Math.max(0, musket), u = Math.max(0, unarmed);
        int total = c + m + u;
        if (total == 0) return CUTLASS;
        int pick = random.nextInt(total);
        if (pick < c) return CUTLASS;
        if (pick < c + m) return MUSKET;
        return UNARMED;
    }

    /** The weapon this arming puts in the main hand (empty when unarmed). A musket comes loaded. */
    public ItemStack weapon() {
        return switch (this) {
            case UNARMED -> ItemStack.EMPTY;
            case CUTLASS -> new ItemStack(CombatContent.CUTLASS.get());
            case MUSKET -> {
                ItemStack musket = new ItemStack(CombatContent.MUSKET.get());
                FirearmContent.setLoaded(musket, true);
                yield musket;
            }
        };
    }

    /** The arming whose weapon {@code held} is (a crew member's main hand on dismissal); anything else is unarmed. */
    public static SailorArming ofWeapon(ItemStack held) {
        if (held.is(CombatContent.CUTLASS.get())) return CUTLASS;
        if (held.is(CombatContent.MUSKET.get())) return MUSKET;
        return UNARMED;
    }
}
