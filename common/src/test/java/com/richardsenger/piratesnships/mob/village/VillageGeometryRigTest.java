package com.richardsenger.piratesnships.mob.village;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.richardsenger.piratesnships.mob.client.LookBones;
import com.richardsenger.piratesnships.mob.sailor.SailorLooks;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.loading.json.raw.Model;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.loading.object.BakedModelFactory;
import software.bernie.geckolib.loading.object.GeometryTree;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * LIFE5: the sailor geometry's optional {@code v_} bones for women, elders and children (art/README.md, "Village geometry
 * (LIFE5)"): the rig contract stays, every optional bone sits under its parent with cubes and no rest rotation, every
 * outfit's and look's bone set is in the geometry and painted on its sheet, no animation keys an optional bone or the
 * head, the skirt's leg panels enclose their legs below the hip (they follow the leg rigidly, so the walk cannot push a
 * leg through them), and {@link LookBones} maps every sheet name a crew outfit can carry back to its set.
 */
class VillageGeometryRigTest {

    private static final Path ASSETS = Path.of("src/main/resources/assets/pirates_n_ships");
    private static final Path GEO = ASSETS.resolve("geo/sailor.geo.json");
    private static final Path RIG = ASSETS.resolve("geo/crew_member.geo.json");
    private static final Path ANIMATIONS = ASSETS.resolve("animations/crew_member.animation.json");

    private static final Map<String, String> PARENTS = Map.ofEntries(
            Map.entry(VillagerOutfit.Bones.SKIRT_BAND, "waist"), Map.entry(VillagerOutfit.Bones.SKIRT_RIGHT, "right_leg"),
            Map.entry(VillagerOutfit.Bones.SKIRT_LEFT, "left_leg"), Map.entry(VillagerOutfit.Bones.BONNET, "hat"),
            Map.entry(VillagerOutfit.Bones.HEADSCARF, "hat"), Map.entry(VillagerOutfit.Bones.CAP_SMALL, "hat"),
            Map.entry(VillagerOutfit.Bones.SHAWL, "body"), Map.entry(VillagerOutfit.Bones.APRON_BIB, "body"),
            Map.entry(VillagerOutfit.Bones.STOOP, "body"), Map.entry(VillagerOutfit.Bones.SMOCK, "body"),
            Map.entry(VillagerOutfit.Bones.PIPE, "head"), Map.entry(VillagerOutfit.Bones.BEARD_LONG, "head"),
            Map.entry(VillagerOutfit.Bones.BASKET, "left_arm"));

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static JsonObject read(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    private static Map<String, JsonObject> bones(Path file) throws IOException {
        Map<String, JsonObject> byName = new HashMap<>();
        for (JsonElement b : read(file).getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
            byName.put(b.getAsJsonObject().get("name").getAsString(), b.getAsJsonObject());
        }
        return byName;
    }

    private static float[] floats(JsonArray a) {
        float[] f = new float[a.size()];
        for (int i = 0; i < f.length; i++) f[i] = a.get(i).getAsFloat();
        return f;
    }

    /** Every sheet with a bone set: texture name to set (villagers in every look, the sailor's looks). */
    private static Map<String, Set<String>> sheets() {
        Map<String, Set<String>> all = new LinkedHashMap<>();
        for (VillageRole role : VillageRole.values()) {
            for (int look = 0; look < VillagerOutfit.LOOKS; look++) {
                all.put(VillagerOutfit.of(role).texture(look), VillagerOutfit.of(role).bones(look));
            }
        }
        for (int look = 0; look < SailorLooks.COUNT; look++) all.put(SailorLooks.texture(look), SailorLooks.bones(look));
        return all;
    }

    @Test
    void theRigContractBonesAndPivotsStay() throws IOException {
        Map<String, JsonObject> rig = bones(RIG), sailor = bones(GEO);
        for (String name : rig.keySet()) {
            JsonObject r = rig.get(name), s = sailor.get(name);
            assertTrue(s != null, "contract bone " + name);
            assertEquals(r.has("parent") ? r.get("parent").getAsString() : null, s.has("parent") ? s.get("parent").getAsString() : null, name + " parent");
            assertArrayEquals(floats(r.getAsJsonArray("pivot")), floats(s.getAsJsonArray("pivot")), 1e-4f, name + " pivot");
        }
        Set<String> optional = new TreeSet<>(sailor.keySet());
        optional.removeAll(rig.keySet());
        assertEquals(new TreeSet<>(VillagerOutfit.Bones.ALL), optional, "the sailor's optional bones are exactly Bones.ALL");
    }

    @Test
    void everyOptionalBoneSitsUnderItsParentWithCubes() throws IOException {
        Map<String, JsonObject> sailor = bones(GEO);
        assertEquals(VillagerOutfit.Bones.ALL.size(), PARENTS.size());
        for (String name : VillagerOutfit.Bones.ALL) {
            JsonObject b = sailor.get(name);
            assertTrue(b != null, name + " missing");
            assertEquals(PARENTS.get(name), b.get("parent").getAsString(), name + " parent");
            assertFalse(b.has("rotation"), name + " carries no rest rotation");
            assertTrue(b.has("cubes") && !b.getAsJsonArray("cubes").isEmpty(), name + " has cubes");
        }
    }

    @Test
    void geckoLibBakesTheOptionalBonesWhereTheyBelong() throws IOException {
        Model model = KeyFramesAdapter.GEO_GSON.fromJson(read(GEO), Model.class);
        BakedGeoModel baked = BakedModelFactory.DEFAULT_FACTORY.constructGeoModel(GeometryTree.fromModel(model));
        for (String name : VillagerOutfit.Bones.ALL) {
            GeoBone bone = baked.getBone(name).orElseThrow();
            assertEquals(PARENTS.get(name), bone.getParent().getName(), name + " baked parent");
        }
    }

    @Test
    void noAnimationKeysAnOptionalBoneOrTheHead() throws IOException {
        BakedAnimations anims = KeyFramesAdapter.GEO_GSON.fromJson(read(ANIMATIONS).getAsJsonObject("animations"), BakedAnimations.class);
        for (Animation anim : anims.animations().values()) {
            for (BoneAnimation b : anim.boneAnimations()) {
                assertFalse(b.boneName().startsWith("v_"), anim.name() + " keys " + b.boneName());
                assertFalse(b.boneName().equals("head"), anim.name() + " keys the head");
            }
        }
    }

    @Test
    void everyOutfitsAndLooksBonesAreInTheGeometry() throws IOException {
        Map<String, JsonObject> sailor = bones(GEO);
        for (Map.Entry<String, Set<String>> e : sheets().entrySet()) {
            for (String bone : e.getValue()) assertTrue(sailor.containsKey(bone), e.getKey() + " shows " + bone);
            boolean skirt = e.getValue().contains(VillagerOutfit.Bones.SKIRT_BAND);
            for (String part : VillagerOutfit.Bones.SKIRT) {
                assertEquals(skirt, e.getValue().contains(part), e.getKey() + ": the skirt's three bones go together");
            }
        }
        // the brief's shapes: the women's skirts and head cloths, the old salt's pipe and beard, the children's cap and
        // smock, the woman sailor's headscarf without a skirt
        for (VillageRole woman : new VillageRole[]{VillageRole.FISHWIFE, VillageRole.VENDOR, VillageRole.WASHERWOMAN, VillageRole.SERVING_MAID}) {
            for (int look = 0; look < VillagerOutfit.LOOKS; look++) {
                Set<String> set = VillagerOutfit.of(woman).bones(look);
                assertTrue(set.containsAll(VillagerOutfit.Bones.SKIRT), woman + " " + look + " skirt");
                assertTrue(set.contains(VillagerOutfit.Bones.BONNET) || set.contains(VillagerOutfit.Bones.HEADSCARF), woman + " " + look + " head cloth");
            }
        }
        assertTrue(VillagerOutfit.of(VillageRole.OLD_SALT).bones(0).containsAll(Set.of(VillagerOutfit.Bones.PIPE, VillagerOutfit.Bones.BEARD_LONG)));
        assertEquals(Set.of(), VillagerOutfit.of(VillageRole.CHAPLAIN).bones(0));
        assertEquals(Set.of(VillagerOutfit.Bones.CAP_SMALL, VillagerOutfit.Bones.SMOCK), VillagerOutfit.of(VillageRole.CHILD).bones(2));
        assertEquals(Set.of(VillagerOutfit.Bones.HEADSCARF), SailorLooks.bones(3));
        assertEquals(Set.of(), SailorLooks.bones(0));
        assertEquals(VillagerOutfit.of(VillageRole.FISHWIFE).bones(0), VillagerOutfit.of(VillageRole.FISHWIFE).bones(7), "out of range is look 0");
    }

    /** The pixel a face samples: the centre of its uv rectangle. */
    private static int sample(BufferedImage img, JsonObject face) {
        float[] at = floats(face.getAsJsonArray("uv")), size = floats(face.getAsJsonArray("uv_size"));
        int x = (int) Math.floor(at[0] + size[0] / 2), y = (int) Math.floor(at[1] + size[1] / 2);
        return img.getRGB(x, y);
    }

    @Test
    void everySheetPaintsTheBonesItShows() throws IOException {
        Map<String, JsonObject> sailor = bones(GEO);
        for (Map.Entry<String, Set<String>> e : sheets().entrySet()) {
            Path file = ASSETS.resolve("textures/entity/" + e.getKey() + ".png");
            assertTrue(Files.isRegularFile(file), file + " exists");
            BufferedImage img = ImageIO.read(file.toFile());
            assertEquals(64, img.getWidth());
            assertEquals(64, img.getHeight());
            for (String bone : e.getValue()) {
                for (JsonElement c : sailor.get(bone).getAsJsonArray("cubes")) {
                    for (Map.Entry<String, JsonElement> face : c.getAsJsonObject().getAsJsonObject("uv").entrySet()) {
                        int argb = sample(img, face.getValue().getAsJsonObject());
                        assertEquals(0xFF, argb >>> 24, e.getKey() + ": " + bone + " " + face.getKey() + " face is unpainted");
                    }
                }
            }
        }
    }

    @Test
    void theSkirtsLegPanelsEncloseTheirLegsBelowTheHip() throws IOException {
        Map<String, JsonObject> sailor = bones(GEO);
        for (String[] side : new String[][]{{VillagerOutfit.Bones.SKIRT_RIGHT, "right_leg"}, {VillagerOutfit.Bones.SKIRT_LEFT, "left_leg"}}) {
            JsonObject panel = sailor.get(side[0]), leg = sailor.get(side[1]);
            float[] p = box(panel, false), l = box(leg, true);
            float hip = floats(leg.getAsJsonArray("pivot"))[1];
            boolean right = side[1].startsWith("right");
            // outer side, front and back (the inner faces of the two panels meet at x 0)
            if (right) assertTrue(p[0] <= l[0] - 0.5f, side[0] + " covers the leg's outer side");
            else assertTrue(p[3] >= l[3] + 0.5f, side[0] + " covers the leg's outer side");
            assertTrue(p[2] <= l[2] - 0.5f && p[5] >= l[5] + 0.5f, side[0] + " covers the leg's front and back");
            assertTrue(p[4] < hip, side[0] + " stays below the hip it turns about");
            assertTrue(p[1] > 0.5f && p[1] < 3f, side[0] + " reaches to the ankle, not the ground");
        }
        float[] band = box(sailor.get(VillagerOutfit.Bones.SKIRT_BAND), false), body = box(sailor.get("body"), true);
        assertTrue(band[0] < body[0] && band[3] > body[3] && band[2] < body[2] && band[5] > body[5], "the band flares round the body");
    }

    /** Bounding box {minX, minY, minZ, maxX, maxY, maxZ} of a bone's cubes (file coordinates); contract cubes only on request. */
    private static float[] box(JsonObject bone, boolean contractOnly) {
        float[] b = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (JsonElement el : bone.getAsJsonArray("cubes")) {
            JsonObject c = el.getAsJsonObject();
            if (contractOnly && (!c.get("uv").isJsonArray() || c.has("inflate"))) continue;
            float[] o = floats(c.getAsJsonArray("origin")), s = floats(c.getAsJsonArray("size"));
            for (int i = 0; i < 3; i++) {
                b[i] = Math.min(b[i], o[i]);
                b[i + 3] = Math.max(b[i + 3], o[i] + s[i]);
            }
        }
        return b;
    }

    @Test
    void lookBonesMapsEverySheetNameBackToItsSet() {
        for (Map.Entry<String, Set<String>> e : sheets().entrySet()) assertEquals(e.getValue(), LookBones.forTexture(e.getKey()), e.getKey());
        for (VillageRole role : VillageRole.values()) {
            assertEquals(VillagerOutfit.of(role).bones(0), LookBones.forTexture(role.id()), "a hired " + role.id() + "'s outfit");
        }
        assertEquals(Set.of(), LookBones.forTexture("harbor_master"));
        assertEquals(Set.of(), LookBones.forTexture(""));
        assertEquals(Set.of(), LookBones.forTexture(null));
        assertEquals(Set.of(), LookBones.forTexture("life5_test_unknown"));
        LookBones.addResolver(name -> "life5_test_hook".equals(name) ? Optional.of(Set.of("v_test")) : Optional.empty());
        assertEquals(Set.of("v_test"), LookBones.forTexture("life5_test_hook"), "another geometry's sheets come in through the hook");
    }
}
