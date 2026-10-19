package com.richardsenger.piratesnships.mob.pirate;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.richardsenger.piratesnships.mob.client.HumanoidGeoRenderer;
import com.richardsenger.piratesnships.mob.client.PistolArmPose;
import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.server.Bootstrap;
import org.joml.Vector3f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.loading.json.raw.Model;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.loading.object.BakedModelFactory;
import software.bernie.geckolib.loading.object.GeometryTree;
import software.bernie.geckolib.util.RenderUtil;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * MOB4: the pirate's one geometry with its kinds' optional {@code v_} bones (art/README.md, "Pirate kinds (MOB4)"):
 * the rig contract stays (bones, parents, pivots of the crew rig; {@code SeafarerRigTest} checks the contract cubes),
 * every {@code v_} bone exists under its parent with cubes, every kind's bone set is in the geometry, no animation keys
 * a {@code v_} bone, every kind's sheet exists at 64x64, and the pistoleer's aim pose holds the pistol level and forward.
 */
class PirateRigTest {

    private static final Path ASSETS = Path.of("src/main/resources/assets/pirates_n_ships");
    private static final Path GEO = ASSETS.resolve("geo/pirate.geo.json");
    private static final Path RIG = ASSETS.resolve("geo/crew_member.geo.json");
    private static final Path ANIMATIONS = ASSETS.resolve("animations/crew_member.animation.json");

    /** Each optional bone's parent. */
    private static final Map<String, String> PARENTS = Map.of(
            PirateKind.Bones.TRICORNE, "hat", PirateKind.Bones.HEADSCARF, "hat", PirateKind.Bones.BANDANA, "hat",
            PirateKind.Bones.EYEPATCH, "head", PirateKind.Bones.BEARD, "head", PirateKind.Bones.HOOK, "left_arm");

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

    private static float[] floats(com.google.gson.JsonArray a) {
        float[] f = new float[a.size()];
        for (int i = 0; i < f.length; i++) f[i] = a.get(i).getAsFloat();
        return f;
    }

    @Test
    void theRigContractBonesAndPivotsStay() throws IOException {
        Map<String, JsonObject> rig = bones(RIG), pirate = bones(GEO);
        for (String name : rig.keySet()) {
            JsonObject r = rig.get(name), p = pirate.get(name);
            assertTrue(p != null, "contract bone " + name);
            assertEquals(r.has("parent") ? r.get("parent").getAsString() : null, p.has("parent") ? p.get("parent").getAsString() : null, name + " parent");
            assertArrayEquals(floats(r.getAsJsonArray("pivot")), floats(p.getAsJsonArray("pivot")), 1e-4f, name + " pivot");
        }
        for (String name : pirate.keySet()) {
            assertTrue(rig.containsKey(name) || name.startsWith("v_"), "extra bone " + name + " is not an optional v_ bone");
        }
    }

    @Test
    void everyOptionalBoneSitsUnderItsParentWithCubes() throws IOException {
        Map<String, JsonObject> pirate = bones(GEO);
        assertEquals(PirateKind.Bones.ALL.size(), PARENTS.size());
        for (String name : PirateKind.Bones.ALL) {
            JsonObject b = pirate.get(name);
            assertTrue(b != null, name + " missing");
            assertEquals(PARENTS.get(name), b.get("parent").getAsString(), name + " parent");
            assertFalse(b.has("rotation"), name + " carries no rest rotation");
            assertTrue(b.has("cubes") && !b.getAsJsonArray("cubes").isEmpty(), name + " has cubes");
        }
    }

    @ParameterizedTest
    @EnumSource(PirateKind.class)
    void everyKindsBonesAreInTheGeometryAndItsSheetIs64x64(PirateKind kind) throws IOException {
        Map<String, JsonObject> pirate = bones(GEO);
        for (String bone : kind.bones()) assertTrue(pirate.containsKey(bone), kind + " shows " + bone);
        Path sheet = ASSETS.resolve("textures/entity/" + kind.textureName() + ".png");
        assertTrue(Files.isRegularFile(sheet), sheet + " exists");
        BufferedImage img = ImageIO.read(sheet.toFile());
        assertEquals(64, img.getWidth());
        assertEquals(64, img.getHeight());
        assertEquals(0xFF, img.getRGB(12, 12) >>> 24, "face");
    }

    @Test
    void noAnimationKeysAnOptionalBone() throws IOException {
        BakedAnimations anims = KeyFramesAdapter.GEO_GSON.fromJson(read(ANIMATIONS).getAsJsonObject("animations"), BakedAnimations.class);
        for (Animation anim : anims.animations().values()) {
            for (BoneAnimation b : anim.boneAnimations()) {
                assertFalse(b.boneName().startsWith("v_"), anim.name() + " keys " + b.boneName());
            }
        }
    }

    private static BakedGeoModel baked() throws IOException {
        Model model = KeyFramesAdapter.GEO_GSON.fromJson(read(GEO), Model.class);
        return BakedModelFactory.DEFAULT_FACTORY.constructGeoModel(GeometryTree.fromModel(model));
    }

    @Test
    void geckoLibBakesTheOptionalBonesWhereTheyBelong() throws IOException {
        BakedGeoModel baked = baked();
        for (String name : PirateKind.Bones.ALL) {
            GeoBone bone = baked.getBone(name).orElseThrow();
            assertEquals(PARENTS.get(name), bone.getParent().getName(), name + " baked parent");
        }
    }

    /** A point of the pistol item model (px): the centre of the named element's box. */
    private static Vector3f pistolPoint(JsonObject model, String element) {
        for (JsonElement e : model.getAsJsonArray("elements")) {
            JsonObject o = e.getAsJsonObject();
            if (element.equals(o.get("name").getAsString())) {
                float[] from = floats(o.getAsJsonArray("from")), to = floats(o.getAsJsonArray("to"));
                return new Vector3f((from[0] + to[0]) / 2, (from[1] + to[1]) / 2, (from[2] + to[2]) / 2);
            }
        }
        throw new AssertionError("pistol has no element " + element);
    }

    /**
     * GL1 rule 5: the pistoleer's aim composed the way the game draws it (the renderer's turn by 180 - body yaw, the
     * baked pirate, {@link RenderUtil#prepMatrixForBone} down root, waist, left arm, left hand, the held-item frame,
     * the pistol's {@code thirdperson_lefthand} display): the pistol lies level, points where the pirate faces, and the
     * hand is held out at shoulder height in front of the chest.
     */
    @Test
    void thePistolAimHoldsThePistolLevelAndForward() throws IOException {
        BakedGeoModel baked = baked();
        GeoBone arm = baked.getBone("left_arm").orElseThrow(), hand = baked.getBone("left_hand").orElseThrow();
        arm.setRotX(PistolArmPose.armRotX(0));
        arm.setRotY(PistolArmPose.armRotY(0));
        hand.setRotX(PistolArmPose.handRotX());
        float bodyYaw = 0f; // Minecraft yaw 0 faces +z
        PoseStack pose = new PoseStack();
        pose.mulPose(Axis.YP.rotationDegrees(180f - bodyYaw));
        for (String name : List.of("root", "waist", "left_arm", "left_hand")) RenderUtil.prepMatrixForBone(pose, baked.getBone(name).orElseThrow());
        // prepMatrixForBone ends translated by -pivot: the hand locator itself is at its pivot in this frame
        Vector3f handAt = pose.last().pose().transformPosition(new Vector3f(hand.getPivotX(), hand.getPivotY(), hand.getPivotZ()).div(16f)).mul(16f);
        HumanoidGeoRenderer.ItemFrame.apply(pose, hand);
        JsonObject pistol = read(ASSETS.resolve("models/item/pistol.json"));
        JsonObject display = pistol.getAsJsonObject("display").getAsJsonObject("thirdperson_lefthand");
        float[] r = floats(display.getAsJsonArray("rotation")), t = floats(display.getAsJsonArray("translation")),
                sc = floats(display.getAsJsonArray("scale"));
        new ItemTransform(new Vector3f(r[0], r[1], r[2]), new Vector3f(t[0], t[1], t[2]).mul(1 / 16f),
                new Vector3f(sc[0], sc[1], sc[2])).apply(true, pose);
        pose.translate(-0.5f, -0.5f, -0.5f);
        Vector3f butt = pose.last().pose().transformPosition(pistolPoint(pistol, "butt_cap").div(16f)).mul(16f);
        Vector3f breech = pose.last().pose().transformPosition(pistolPoint(pistol, "breech_stock").div(16f)).mul(16f);
        Vector3f muzzle = pose.last().pose().transformPosition(pistolPoint(pistol, "muzzle_band").div(16f)).mul(16f);
        Vector3f barrel = new Vector3f(muzzle).sub(breech).normalize();
        // world: the pirate faces +z (yaw 0)
        double pitch = Math.toDegrees(Math.asin(barrel.y));
        double yaw = Math.toDegrees(Math.atan2(barrel.x, barrel.z));
        String what = "hand " + handAt + " butt " + butt + " breech " + breech + " muzzle " + muzzle;
        assertTrue(handAt.z > 8, "the hand is held out in front: " + what);
        assertTrue(handAt.y > 18 && handAt.y < 26, "the hand at shoulder height: " + what);
        assertTrue(Math.abs(pitch) < 30, "the pistol roughly level, pitch " + pitch + ": " + what);
        assertTrue(Math.abs(yaw) < 30, "the pistol points ahead, yaw " + yaw + ": " + what);
        assertTrue(butt.y < breech.y + 1, "the grip hangs below the barrel: " + what);
    }
}
