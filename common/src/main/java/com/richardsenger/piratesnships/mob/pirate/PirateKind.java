package com.richardsenger.piratesnships.mob.pirate;

import com.richardsenger.piratesnships.combat.melee.npc.DuelistSkill;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.DoubleSupplier;

/**
 * The kinds of pirate (MOB4, docs/design.md §9 "Pirate kinds"): rolled at spawn by weight ({@code mobs.pirate.kinds.*},
 * {@link #roll}), each with its weapon, sword skill, health, loot and look (a sheet {@link #textureName()} and the
 * optional {@code v_} bones of {@code geo/pirate.geo.json} it shows, {@link #bones()}). Pure: no registries, no world.
 * The ids are stable (saved in NBT by {@link #id()}, synced by {@link #ordinal()}); new kinds go at the end.
 */
public enum PirateKind {
    /** The lowest of the crew: a cutlass, a deckhand's skill, 20 health. Headscarf and earring. */
    DECKHAND(Weapon.CUTLASS, DuelistSkill.PIRATE_DECKHAND, 20, 4, Set.of(Bones.HEADSCARF)),
    /** Today's pirate (before MOB4): a cutlass, the pirate's skill ({@code mobs.pirate_skill}), 24. Bandana and eyepatch. */
    CUTTHROAT(Weapon.CUTLASS, DuelistSkill.PIRATE, 24, 4, Set.of(Bones.BANDANA, Bones.EYEPATCH)),
    /** A pistol shot at range (one reload), then the cutlass; the pirate's skill, 24. A woman in a tricorne. */
    PISTOLEER(Weapon.PISTOL, DuelistSkill.PIRATE, 24, 2, Set.of(Bones.TRICORNE)),
    /** A musket, the navy soldier's way (aim, fire, reload, shove); no sword skill, 24. Bandana and beard. */
    MUSKETEER(Weapon.MUSKET, null, 24, 2, Set.of(Bones.BANDANA, Bones.BEARD)),
    /** The ship's bosun: a saber, a bosun's skill, 30. Tricorne, beard and a hook for a left hand. */
    BOSUN(Weapon.SABER, DuelistSkill.PIRATE_BOSUN, 30, 1, Set.of(Bones.TRICORNE, Bones.BEARD, Bones.HOOK));

    /** What a kind carries. A pistoleer also carries a cutlass (main hand) with the pistol in the off hand. */
    public enum Weapon { CUTLASS, PISTOL, MUSKET, SABER }

    /** The optional child bones of {@code geo/pirate.geo.json} ({@code art/README.md}, "Pirate kinds (MOB4)"). */
    public static final class Bones {
        public static final String TRICORNE = "v_tricorne";
        public static final String HEADSCARF = "v_headscarf";
        public static final String BANDANA = "v_bandana";
        public static final String EYEPATCH = "v_eyepatch";
        public static final String BEARD = "v_beard";
        public static final String HOOK = "v_hook";
        /** Every optional bone, in the geometry's order. */
        public static final java.util.List<String> ALL = java.util.List.of(TRICORNE, HEADSCARF, BANDANA, EYEPATCH, BEARD, HOOK);

        private Bones() {
        }
    }

    /** NBT key of a pirate's kind ({@link #id()}). */
    public static final String TAG = "pirates_n_ships:kind";

    private static final PirateKind[] VALUES = values();

    private final Weapon weapon;
    private final @Nullable DuelistSkill skill;
    private final int health;
    private final int defaultWeight;
    private final Set<String> bones;

    PirateKind(Weapon weapon, @Nullable DuelistSkill skill, int health, int defaultWeight, Set<String> bones) {
        this.weapon = weapon;
        this.skill = skill;
        this.health = health;
        this.defaultWeight = defaultWeight;
        this.bones = bones;
    }

    /** Lower-case id: NBT value, command argument and config key prefix ({@code deckhand_weight}). */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Weapon weapon() {
        return weapon;
    }

    /** Whether it fights with a blade through the duelist goals (every kind but the musketeer). */
    public boolean usesBlade() {
        return weapon != Weapon.MUSKET;
    }

    /** Its default sword skill preset ({@code null}: the musketeer, no duelist). */
    public @Nullable DuelistSkill defaultSkill() {
        return skill;
    }

    /** Default max health (the {@code MAX_HEALTH} attribute's base value). */
    public int defaultHealth() {
        return health;
    }

    /** Default roll weight ({@code mobs.pirate.kinds.<id>_weight}). */
    public int defaultWeight() {
        return defaultWeight;
    }

    /** The optional {@code v_} bones this kind shows; every other {@code v_} bone is hidden. */
    public Set<String> bones() {
        return bones;
    }

    /** LIFE6: whether the kind is painted as a woman (the pistoleer); names follow it. */
    public boolean woman() {
        return this == PISTOLEER;
    }

    /** Its sheet: {@code textures/entity/<name>.png}; the cutthroat keeps the pirate's {@code pirate.png}. */
    public String textureName() {
        return this == CUTTHROAT ? "pirate" : "pirate_" + id();
    }

    /**
     * MOB6: the kind whose sheet is {@code texture} (a crew member's outfit: {@code pirate} for the cutthroat,
     * {@code pirate_<id>} for the others; {@code pirate_cutthroat} too). Shared by the crew model (geometry and
     * {@code v_} bones) and {@code CrewReplacement}.
     */
    public static Optional<PirateKind> byTexture(@Nullable String texture) {
        if (texture == null || texture.isEmpty()) return Optional.empty();
        for (PirateKind k : VALUES) if (k.textureName().equals(texture)) return Optional.of(k);
        if (texture.equals("pirate_cutthroat")) return Optional.of(CUTTHROAT);
        return Optional.empty();
    }

    public static Optional<PirateKind> byId(String id) {
        for (PirateKind k : VALUES) if (k.id().equals(id)) return Optional.of(k);
        return Optional.empty();
    }

    /** The kind of a synced ordinal; {@code null} for anything out of range (the "not rolled yet" marker). */
    public static @Nullable PirateKind byOrdinal(int ordinal) {
        return ordinal >= 0 && ordinal < VALUES.length ? VALUES[ordinal] : null;
    }

    /**
     * Rolls a kind by weight: {@code weights[i]} is the weight of {@code values()[i]} (negative counts as zero; a
     * shorter array leaves the rest at zero). All zero: the cutthroat. {@code random} returns a value in [0, 1).
     */
    public static PirateKind roll(DoubleSupplier random, int[] weights) {
        long total = 0;
        for (int i = 0; i < VALUES.length && i < weights.length; i++) total += Math.max(0, weights[i]);
        if (total <= 0) return CUTTHROAT;
        double r = random.getAsDouble() * total;
        long acc = 0;
        PirateKind last = CUTTHROAT;
        for (int i = 0; i < VALUES.length && i < weights.length; i++) {
            int w = Math.max(0, weights[i]);
            if (w == 0) continue;
            acc += w;
            last = VALUES[i];
            if (r < acc) return last;
        }
        return last; // r rounded up to total
    }

    /** Like {@link #roll(DoubleSupplier, int[])}, but every pirate is a cutthroat while kinds are switched off. */
    public static PirateKind roll(DoubleSupplier random, int[] weights, boolean kindsEnabled) {
        return kindsEnabled ? roll(random, weights) : CUTTHROAT;
    }

    /** The default weights, in {@link #values()} order. */
    public static int[] defaultWeights() {
        int[] w = new int[VALUES.length];
        for (int i = 0; i < w.length; i++) w[i] = VALUES[i].defaultWeight;
        return w;
    }
}
