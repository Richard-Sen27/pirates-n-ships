package com.richardsenger.piratesnships.mob.village;

import java.util.EnumMap;
import java.util.Map;

/**
 * The outfit of a village role (LIFE1): a hat, a coat and the clothing under it, the three layers of the apparel
 * system's wearer (head, chest, legs and feet; {@code apparel/ApparelContent}), painted onto one skin sheet on the
 * sailor's geometry by {@code art/models/entity/seafarer_skins.js} ({@code SF.villager(role)}, whose part painters
 * carry these names). Pure: the client draws {@link #texture()}.
 *
 * <p>The outfit follows the role, and the role follows the building the villager belongs to
 * ({@link ResidentPosts#rolesOf}); a hired villager keeps it aboard ({@code CrewMember#outfit}).
 *
 * @param hat      the head layer ({@code none}: bare-headed, the cap's cubes are left transparent)
 * @param coat     the chest layer over the shirt ({@code none}: shirt sleeves)
 * @param clothing shirt, breeches or skirt, shoes
 */
public record VillagerOutfit(VillageRole role, String hat, String coat, String clothing) {

    private static final Map<VillageRole, VillagerOutfit> OUTFITS = new EnumMap<>(VillageRole.class);

    static {
        put(VillageRole.VILLAGER, "felt_cap", "brown_waistcoat", "linen_shirt_and_breeches");
        put(VillageRole.FISHWIFE, "head_scarf", "knitted_shawl", "blue_skirt_and_apron");
        put(VillageRole.NET_MENDER, "knitted_cap", "none", "smock_and_rope_belt");
        put(VillageRole.DOCKHAND, "grey_bandana", "none", "rolled_shirt_and_canvas_slops");
        put(VillageRole.SHIPWRIGHT, "leather_cap", "leather_apron", "work_shirt_and_breeches");
        put(VillageRole.INNKEEPER, "none", "red_waistcoat", "bar_apron_and_breeches");
        put(VillageRole.LAMPLIGHTER, "peaked_cap", "long_grey_coat", "dark_breeches");
        put(VillageRole.VENDOR, "straw_hat", "striped_apron", "green_dress");
        // LIFE4
        put(VillageRole.CHAPLAIN, "none", "black_cassock", "white_bands_and_black_breeches");
        put(VillageRole.COOPER, "flat_cap", "leather_waist_apron", "checked_shirt_and_breeches");
        put(VillageRole.WASHERWOMAN, "linen_cap", "none", "grey_skirt_and_apron");
        put(VillageRole.OLD_SALT, "tarred_hat", "pea_jacket", "striped_shirt_and_slops");
        put(VillageRole.SERVING_MAID, "hair_ribbon", "laced_bodice", "white_blouse_and_brown_skirt");
        put(VillageRole.FISHERMAN, "sou_wester", "oilskin_coat", "jersey_and_sea_boots");
        put(VillageRole.CHILD, "small_cap", "none", "linen_smock");
        // STR11
        put(VillageRole.SMITH, "none", "scorched_leather_apron", "sooty_shirt_and_breeches");
        put(VillageRole.CLERK, "none", "green_frock_coat", "waistcoat_stock_and_breeches");
    }

    private static void put(VillageRole role, String hat, String coat, String clothing) {
        OUTFITS.put(role, new VillagerOutfit(role, hat, coat, clothing));
    }

    /** The outfit of {@code role}. */
    public static VillagerOutfit of(VillageRole role) {
        return OUTFITS.get(role);
    }

    /**
     * LIFE4: painted looks per role (skin tone, hair colour and length, beard or age lines, shirt or skirt colour, the
     * outfit's layers the same). Look 0 is LIFE1's sheet.
     */
    public static final int LOOKS = 3;

    /** The skin sheet the outfit is painted on (look 0): {@code textures/entity/<texture>.png}. */
    public String texture() {
        return role.textureName();
    }

    /**
     * The sheet of look {@code look}: {@link #texture()} for 0, else {@code <texture>_<look>}
     * ({@code villager_fishwife_2}, {@code villager_1}); a look out of range is look 0.
     */
    public String texture(int look) {
        return look <= 0 || look >= LOOKS ? texture() : texture() + "_" + look;
    }

    /** The geometry the outfit is drawn on: the sailor's, as for the harbor master ({@code MobKind.geoId}). */
    public static String geometry() {
        return "sailor";
    }
}
