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

    /**
     * LIFE5: the optional {@code v_} bones of the sailor geometry (art/README.md, "Village geometry (LIFE5)"): child
     * bones a sheet shows to give its wearer a shape of its own; every model drawing that geometry shows the sheet's set
     * and hides the rest ({@code mob/client/LookBones}). No animation keys them.
     */
    public static final class Bones {
        /** The skirt's band on {@code waist}; with {@link #SKIRT_RIGHT} and {@link #SKIRT_LEFT} one skirt ({@link #SKIRT}). */
        public static final String SKIRT_BAND = "v_skirt";
        public static final String SKIRT_RIGHT = "v_skirt_right";
        public static final String SKIRT_LEFT = "v_skirt_left";
        public static final String BONNET = "v_bonnet";
        public static final String HEADSCARF = "v_headscarf";
        public static final String CAP_SMALL = "v_cap_small";
        public static final String SHAWL = "v_shawl";
        public static final String APRON_BIB = "v_apron_bib";
        public static final String STOOP = "v_stoop";
        public static final String SMOCK = "v_smock";
        public static final String PIPE = "v_pipe";
        public static final String BEARD_LONG = "v_beard_long";
        public static final String BASKET = "v_basket";

        /** The three bones of a skirt: the band on the waist, a panel with its hem on each leg. */
        public static final java.util.List<String> SKIRT = java.util.List.of(SKIRT_BAND, SKIRT_RIGHT, SKIRT_LEFT);

        /** Every optional bone of the sailor geometry. */
        public static final java.util.List<String> ALL = java.util.List.of(SKIRT_BAND, SKIRT_RIGHT, SKIRT_LEFT, BONNET,
                HEADSCARF, CAP_SMALL, SHAWL, APRON_BIB, STOOP, SMOCK, PIPE, BEARD_LONG, BASKET);

        private Bones() {
        }

        /** A bone set from bone names, {@link #SKIRT} standing for its three bones. */
        static java.util.Set<String> of(Object... parts) {
            java.util.Set<String> set = new java.util.LinkedHashSet<>();
            for (Object p : parts) {
                if (p instanceof java.util.Collection<?> c) c.forEach(b -> set.add((String) b));
                else set.add((String) p);
            }
            return java.util.Collections.unmodifiableSet(set);
        }
    }

    private static final Map<VillageRole, java.util.List<java.util.Set<String>>> BONES = new EnumMap<>(VillageRole.class);

    static {
        // the women: a skirt and a bonnet or scarf; the elders (looks with age lines) a stoop, the bearded ones a long
        // beard; the old salt his pipe; the chaplain, the dockhand plain; the children a small cap and a smock.
        // Must match SF.LIFE5_BONES in art/models/entity/seafarer_skins.js (the sheets paint these bones).
        java.util.Set<String> none = java.util.Set.of(), stoop = Bones.of(Bones.STOOP);
        bones(VillageRole.VILLAGER, none, none, stoop);
        java.util.Set<String> fishwife = Bones.of(Bones.SKIRT, Bones.HEADSCARF, Bones.SHAWL);
        bones(VillageRole.FISHWIFE, fishwife, fishwife, Bones.of(fishwife, Bones.STOOP));
        bones(VillageRole.NET_MENDER, Bones.of(Bones.STOOP, Bones.BEARD_LONG), stoop, none);
        bones(VillageRole.DOCKHAND, none, none, none);
        java.util.Set<String> bib = Bones.of(Bones.APRON_BIB);
        bones(VillageRole.SHIPWRIGHT, bib, bib, Bones.of(Bones.APRON_BIB, Bones.STOOP));
        bones(VillageRole.INNKEEPER, none, none, stoop);
        bones(VillageRole.LAMPLIGHTER, none, none, stoop);
        java.util.Set<String> vendor = Bones.of(Bones.SKIRT, Bones.BONNET, Bones.BASKET);
        bones(VillageRole.VENDOR, vendor, vendor, Bones.of(vendor, Bones.STOOP));
        bones(VillageRole.CHAPLAIN, none, none, none);
        bones(VillageRole.COOPER, none, none, stoop);
        java.util.Set<String> washer = Bones.of(Bones.SKIRT, Bones.HEADSCARF, Bones.APRON_BIB);
        bones(VillageRole.WASHERWOMAN, washer, washer, Bones.of(washer, Bones.STOOP));
        java.util.Set<String> salt = Bones.of(Bones.PIPE, Bones.BEARD_LONG, Bones.STOOP);
        bones(VillageRole.OLD_SALT, salt, salt, Bones.of(Bones.PIPE));
        java.util.Set<String> maid = Bones.of(Bones.SKIRT, Bones.BONNET);
        bones(VillageRole.SERVING_MAID, maid, maid, maid);
        bones(VillageRole.FISHERMAN, none, none, Bones.of(Bones.STOOP, Bones.BEARD_LONG));
        java.util.Set<String> child = Bones.of(Bones.CAP_SMALL, Bones.SMOCK);
        bones(VillageRole.CHILD, child, child, child);
        // STR11's town roles: no optional bones yet (their sheets paint none)
        bones(VillageRole.SMITH, none, none, none);
        bones(VillageRole.CLERK, none, none, none);
    }

    @SafeVarargs
    private static void bones(VillageRole role, java.util.Set<String>... perLook) {
        BONES.put(role, java.util.List.of(perLook));
    }

    /**
     * LIFE5: the optional bones of the sailor geometry this outfit shows in look {@code look} (a look out of range is
     * look 0); empty for a role with no shape of its own.
     */
    public java.util.Set<String> bones(int look) {
        return BONES.get(role).get(look <= 0 || look >= LOOKS ? 0 : look);
    }

    /**
     * LIFE6: whether the villager of {@code role} in look {@code look} is painted as a woman (the sheets of
     * {@code art/models/entity/seafarer_skins.js}; the table is in art/README.md, "Names follow the look (LIFE6)"). Every
     * look of the fishwife, vendor, washerwoman and serving maid, and the child's look 1 (a girl); the rest are men or boys.
     * A look out of range is look 0.
     */
    public static boolean woman(VillageRole role, int look) {
        int l = look <= 0 || look >= LOOKS ? 0 : look;
        return switch (role) {
            case FISHWIFE, VENDOR, WASHERWOMAN, SERVING_MAID -> true;
            case CHILD -> l == 1;
            default -> false;
        };
    }
}
