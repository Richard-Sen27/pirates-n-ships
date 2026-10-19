package com.richardsenger.piratesnships.mob.village;

import com.mojang.serialization.Codec;
import com.richardsenger.piratesnships.trade.stall.StallKind;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Optional;

/**
 * What a villager of a seafarer village does for a living (LIFE1, docs/design.md §10.1 "Village life"): the role picks
 * the outfit ({@link VillagerOutfit}), the workstations of the building it belongs to ({@link ResidentPosts}) and the
 * day it keeps ({@link VillageRoutine}). Pure: no world access.
 *
 * <ul>
 *   <li>{@link #VILLAGER}: the plain villager of a house (the four houses), at home at its bench and in the lanes;</li>
 *   <li>{@link #FISHWIFE}: the fisher's cottage; guts the catch at the drying rack in her yard, then helps at the fish
 *       market;</li>
 *   <li>{@link #NET_MENDER}: the net loft; mends the nets drying under it;</li>
 *   <li>{@link #DOCKHAND}: the warehouse; shifts its crates, then the cargo on the pier;</li>
 *   <li>{@link #SHIPWRIGHT}: the shipwright's shed or the slipway; sells hull patches and the toolkit;</li>
 *   <li>{@link #INNKEEPER}: the tavern or the inn; keeps the bar from mid-morning to late at night;</li>
 *   <li>{@link #LAMPLIGHTER}: the beacon tower; walks the lamp posts with a lantern at dusk and at dawn;</li>
 *   <li>{@link #VENDOR}: a stall of the fish market or the market square; sells and buys its wares.</li>
 * </ul>
 * LIFE4 adds six roles in the existing buildings ({@link #isExtra}, {@code mobs.villagers.extra_roles}) and the
 * children ({@link #CHILD}, {@code mobs.villagers.children}):
 * <ul>
 *   <li>{@link #CHAPLAIN}: the chapel; at the lectern facing the pews, the square at midday, a pew at dusk;</li>
 *   <li>{@link #COOPER}: the warehouse's second resident, at its barrels;</li>
 *   <li>{@link #WASHERWOMAN}: the well square; at the well, then a laundry line if one stands near;</li>
 *   <li>{@link #OLD_SALT}: the tavern; on a tavern bench from morning to night;</li>
 *   <li>{@link #SERVING_MAID}: the inn; between the bar and the tables;</li>
 *   <li>{@link #FISHERMAN}: the fisher's cottage's second resident; the pier's end with a rod, then the yard's rack;</li>
 *   <li>{@link #CHILD}: half size, no station, no stall, never hired: plays about the square, sleeps at home.</li>
 * </ul>
 * STR11 adds two roles of the town buildings (extra roles as well, {@link #isExtra}):
 * <ul>
 *   <li>{@link #SMITH}: the smithy; at the anvil with a hammer, then at the forge;</li>
 *   <li>{@link #CLERK}: the customs house; seated at the desk with a ledger, a turn at the shelves.</li>
 * </ul>
 */
public enum VillageRole implements StringRepresentable {
    VILLAGER,
    FISHWIFE,
    NET_MENDER,
    DOCKHAND,
    SHIPWRIGHT,
    INNKEEPER,
    LAMPLIGHTER,
    VENDOR,
    CHAPLAIN,
    COOPER,
    WASHERWOMAN,
    OLD_SALT,
    SERVING_MAID,
    FISHERMAN,
    CHILD,
    SMITH,
    CLERK;

    public static final Codec<VillageRole> CODEC = StringRepresentable.fromEnum(VillageRole::values);

    /** The role's id: {@code fishwife}, {@code net_mender}, ... (config, commands, lang keys, texture names). */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    @Override
    public String getSerializedName() {
        return id();
    }

    /**
     * The entity texture of the role ({@code textures/entity/<name>.png}, on the sailor's geometry): {@code villager}
     * for the plain villager, {@code villager_<role>} for the others.
     */
    public String textureName() {
        return this == VILLAGER ? "villager" : "villager_" + id();
    }

    /** A role LIFE4 added among the adults ({@code mobs.villagers.extra_roles} off: none of them is placed). */
    public boolean isExtra() {
        return ordinal() >= CHAPLAIN.ordinal() && this != CHILD;
    }

    /** The children: half size, no station, no stall, no market visit, never hired. */
    public boolean isChild() {
        return this == CHILD;
    }

    /** The roles LIFE1 placed. */
    public boolean isLife1() {
        return ordinal() < CHAPLAIN.ordinal();
    }

    /** The stall a villager of this role keeps when the plan gives none ({@code null}: the role keeps no stall). */
    public @Nullable StallKind defaultStall() {
        return this == SHIPWRIGHT ? StallKind.SHIPWRIGHT : null;
    }

    /** The role with the synced id {@code ordinal}; {@link #VILLAGER} for an unknown one. */
    public static VillageRole byOrdinal(int ordinal) {
        VillageRole[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : VILLAGER;
    }

    public static Optional<VillageRole> byId(String id) {
        for (VillageRole r : values()) if (r.id().equals(id)) return Optional.of(r);
        return Optional.empty();
    }
}
