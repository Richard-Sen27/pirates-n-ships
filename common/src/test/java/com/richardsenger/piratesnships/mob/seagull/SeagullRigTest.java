package com.richardsenger.piratesnships.mob.seagull;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.richardsenger.piratesnships.mob.seagull.client.SeagullPose;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.joml.Vector3f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The seagull's rig (MOB8; contract in {@code art/README.md}, "Seagulls (MOB8)"): the files load with GeckoLib's own
 * parsers, the bones have the documented names, parents and pivots, the animations loop or play once as the code
 * expects and never key {@code root}'s rotation or {@code head}'s y rotation; and every sign drawn in the world
 * (art/README.md, "GeckoLib bone rotations in code", rule 5): the model is composed as the renderer draws it
 * ({@code GeoEntityRenderer}'s turn by {@code 180 - bodyYaw}, the baked mirror, {@link RenderUtil#prepMatrixForBone})
 * with the animation file's keyframes applied the way GeckoLib's parser does (x and y negated, radians), for several
 * body yaws. The left wing is on the bird's left, a flap lifts both tips, the perch folds them back along the body, the
 * legs tuck back in flight, the peck lowers and the call raises the bill, and {@link SeagullPose}'s pitch puts a diving
 * gull's bill below its tail.
 */
class SeagullRigTest {

    private static final Path ASSETS = Path.of("src/main/resources/assets/pirates_n_ships");
    private static final Path GEO = ASSETS.resolve("geo/seagull.geo.json");
    private static final Path ANIMATIONS = ASSETS.resolve("animations/seagull.animation.json");

    /** Bone → {parent, pivot x, y, z} (file coordinates: +x is the gull's left). */
    private static final Map<String, Object[]> BONES = new LinkedHashMap<>();

    static {
        BONES.put("root", new Object[]{null, 0f, 0f, 0f});
        BONES.put("body", new Object[]{"root", 0f, 4f, 0f});
        BONES.put("head", new Object[]{"body", 0f, 6f, -2.5f});
        BONES.put("bill", new Object[]{"head", 0f, 6.6f, -5f});
        BONES.put("jaw", new Object[]{"head", 0f, 6.2f, -5f});
        BONES.put("wing_left", new Object[]{"body", 1.5f, 6.4f, -1f});
        BONES.put("wing_left_tip", new Object[]{"wing_left", 6f, 6.4f, -1f});
        BONES.put("wing_right", new Object[]{"body", -1.5f, 6.4f, -1f});
        BONES.put("wing_right_tip", new Object[]{"wing_right", -6f, 6.4f, -1f});
        BONES.put("tail", new Object[]{"body", 0f, 5.5f, 3f});
        BONES.put("leg_left", new Object[]{"body", 1f, 3f, 0.5f});
        BONES.put("leg_right", new Object[]{"body", -1f, 3f, 0.5f});
    }

    private static final float[] YAWS = {0f, 90f, 180f, 270f, 37f};

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static JsonObject read(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    private static BakedGeoModel baked() throws IOException {
        Model model = KeyFramesAdapter.GEO_GSON.fromJson(read(GEO), Model.class);
        return BakedModelFactory.DEFAULT_FACTORY.constructGeoModel(GeometryTree.fromModel(model));
    }

    // ------------------------------------------------------------------ the contract

    @Test
    void geometryAndBothSkins() throws IOException {
        JsonObject json = read(GEO);
        assertEquals("1.12.0", json.get("format_version").getAsString());
        JsonObject desc = json.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonObject("description");
        assertEquals("geometry.seagull", desc.get("identifier").getAsString());
        assertEquals(64, desc.get("texture_width").getAsInt());
        assertEquals(32, desc.get("texture_height").getAsInt());
        for (String skin : List.of("seagull", "seagull_juvenile")) {
            BufferedImage img = ImageIO.read(ASSETS.resolve("textures/entity/" + skin + ".png").toFile());
            assertEquals(64, img.getWidth(), skin);
            assertEquals(32, img.getHeight(), skin);
        }
    }

    @Test
    void bonesHaveTheContractNamesParentsAndPivots() throws IOException {
        JsonArray bones = read(GEO).getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");
        Map<String, JsonObject> byName = new LinkedHashMap<>();
        for (JsonElement b : bones) byName.put(b.getAsJsonObject().get("name").getAsString(), b.getAsJsonObject());
        assertEquals(BONES.keySet(), byName.keySet(), "bone names");
        for (Map.Entry<String, Object[]> e : BONES.entrySet()) {
            JsonObject bone = byName.get(e.getKey());
            assertEquals(e.getValue()[0], bone.has("parent") ? bone.get("parent").getAsString() : null, e.getKey() + " parent");
            JsonArray p = bone.getAsJsonArray("pivot");
            float[] expected = {(float) e.getValue()[1], (float) e.getValue()[2], (float) e.getValue()[3]};
            float[] actual = {p.get(0).getAsFloat(), p.get(1).getAsFloat(), p.get(2).getAsFloat()};
            assertArrayEquals(expected, actual, 1e-4f, e.getKey() + " pivot");
        }
        BakedGeoModel baked = baked();
        for (String name : BONES.keySet()) assertNotNull(baked.getBone(name).orElse(null), "GeckoLib did not bake " + name);
        assertEquals(1, baked.topLevelBones().size(), "one root bone");
    }

    @Test
    void animationsLoopOrPlayOnceAndLeaveTheCodeBonesAlone() throws IOException {
        BakedAnimations baked = KeyFramesAdapter.GEO_GSON.fromJson(read(ANIMATIONS).getAsJsonObject("animations"), BakedAnimations.class);
        assertEquals(Set.of(Seagull.ANIM_FLY, Seagull.ANIM_GLIDE, Seagull.ANIM_PERCH, Seagull.ANIM_PECK, Seagull.ANIM_CALL),
                baked.animations().keySet());
        for (String loop : List.of(Seagull.ANIM_FLY, Seagull.ANIM_GLIDE, Seagull.ANIM_PERCH)) {
            assertEquals(Animation.LoopType.LOOP, baked.getAnimation(loop).loopType(), loop);
        }
        for (String once : List.of(Seagull.ANIM_PECK, Seagull.ANIM_CALL)) {
            assertEquals(Animation.LoopType.PLAY_ONCE, baked.getAnimation(once).loopType(), once);
        }
        JsonObject anims = read(ANIMATIONS).getAsJsonObject("animations");
        for (Map.Entry<String, JsonElement> a : anims.entrySet()) {
            JsonObject bones = a.getValue().getAsJsonObject().getAsJsonObject("bones");
            for (String b : bones.keySet()) assertTrue(BONES.containsKey(b), a.getKey() + " animates unknown bone " + b);
            assertTrue(!bones.has("root") || !bones.getAsJsonObject("root").has("rotation"), a.getKey() + " rotates root");
            if (bones.has("head") && bones.getAsJsonObject("head").has("rotation")) {
                for (Map.Entry<String, JsonElement> k : bones.getAsJsonObject("head").getAsJsonObject("rotation").entrySet()) {
                    assertEquals(0.0, vector(k.getValue())[1], 1e-9, a.getKey() + " turns the head sideways");
                }
            }
        }
    }

    // ------------------------------------------------------------------ composing the drawn model

    private static double[] vector(JsonElement key) {
        JsonArray v = key.isJsonArray() ? key.getAsJsonArray() : key.getAsJsonObject().getAsJsonArray("vector");
        return new double[]{v.get(0).getAsDouble(), v.get(1).getAsDouble(), v.get(2).getAsDouble()};
    }

    /** The channel's value at {@code time}: the last keyframe at or before it (tests use key times). */
    private static double[] at(JsonElement channel, double time) {
        if (channel.isJsonArray() || channel.getAsJsonObject().has("vector")) return vector(channel); // one keyframe
        double[] best = null;
        double bestT = -1;
        for (Map.Entry<String, JsonElement> k : channel.getAsJsonObject().entrySet()) {
            double t = Double.parseDouble(k.getKey());
            if (t <= time + 1e-6 && t > bestT) {
                bestT = t;
                best = vector(k.getValue());
            }
        }
        return best == null ? new double[3] : best;
    }

    /** A freshly baked model posed with {@code anim} at {@code time} (null: rest pose), rotations as GeckoLib parses them. */
    private static BakedGeoModel posed(String anim, double time) throws IOException {
        BakedGeoModel m = baked();
        if (anim == null) return m;
        JsonObject bones = read(ANIMATIONS).getAsJsonObject("animations").getAsJsonObject(anim).getAsJsonObject("bones");
        for (String name : bones.keySet()) {
            JsonObject ch = bones.getAsJsonObject(name);
            GeoBone bone = m.getBone(name).orElseThrow();
            if (ch.has("rotation")) {
                double[] r = at(ch.get("rotation"), time);
                bone.setRotX(bone.getRotX() + (float) Math.toRadians(-r[0]));
                bone.setRotY(bone.getRotY() + (float) Math.toRadians(-r[1]));
                bone.setRotZ(bone.getRotZ() + (float) Math.toRadians(r[2]));
            }
            if (ch.has("position")) {
                double[] p = at(ch.get("position"), time);
                bone.setPosX((float) p[0]);
                bone.setPosY((float) p[1]);
                bone.setPosZ((float) p[2]);
            }
        }
        return m;
    }

    private static List<String> chain(BakedGeoModel m, String bone) {
        List<String> out = new ArrayList<>();
        for (GeoBone b = m.getBone(bone).orElseThrow(); b != null; b = b.getParent()) out.add(0, b.getName());
        return out;
    }

    private static PoseStack pose(BakedGeoModel m, float bodyYaw, String bone) {
        PoseStack pose = new PoseStack();
        pose.mulPose(Axis.YP.rotationDegrees(180f - bodyYaw));
        for (String name : chain(m, bone)) RenderUtil.prepMatrixForBone(pose, m.getBone(name).orElseThrow());
        return pose;
    }

    /** The vertex of {@code bone}'s cubes that maximises {@code pick} (on the baked, unposed vertex), drawn in the world. */
    private static Vector3f vertex(BakedGeoModel m, float bodyYaw, String bone, ToDoubleFunction<Vector3f> pick) {
        PoseStack pose = pose(m, bodyYaw, bone);
        Vector3f best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (GeoCube cube : m.getBone(bone).orElseThrow().getCubes()) {
            pose.pushPose();
            RenderUtil.translateToPivotPoint(pose, cube);
            RenderUtil.rotateMatrixAroundCube(pose, cube);
            RenderUtil.translateAwayFromPivotPoint(pose, cube);
            for (GeoQuad q : cube.quads()) {
                if (q == null) continue;
                for (GeoVertex v : q.vertices()) {
                    double s = pick.applyAsDouble(v.position());
                    if (s > bestScore) {
                        bestScore = s;
                        best = pose.last().pose().transformPosition(new Vector3f(v.position()));
                    }
                }
            }
            pose.popPose();
        }
        return best;
    }

    private static Vector3f pivot(BakedGeoModel m, float bodyYaw, String bone) {
        GeoBone b = m.getBone(bone).orElseThrow();
        return pose(m, bodyYaw, bone).last().pose().transformPosition(new Vector3f(b.getPivotX(), b.getPivotY(), b.getPivotZ()).div(16f));
    }

    /** The outer end of a wing: the tip bone's vertex farthest from the body. */
    private static Vector3f wingTip(BakedGeoModel m, float yaw, String side) {
        return vertex(m, yaw, "wing_" + side + "_tip", v -> Math.abs(v.x()));
    }

    private static Vector3f billTip(BakedGeoModel m, float yaw) {
        return vertex(m, yaw, "bill", v -> -v.z());
    }

    private static Vector3f forward(float yaw) {
        double y = Math.toRadians(yaw);
        return new Vector3f((float) -Math.sin(y), 0, (float) Math.cos(y));
    }

    /** The entity's left in the world (yaw 0 faces south, +z; its left is east, +x). */
    private static Vector3f left(float yaw) {
        double y = Math.toRadians(yaw);
        return new Vector3f((float) Math.cos(y), 0, (float) Math.sin(y));
    }

    // ------------------------------------------------------------------ signs in the world

    @Test
    void theLeftWingIsOnTheLeftAndTheBillInFront() throws IOException {
        BakedGeoModel m = posed(null, 0);
        for (float yaw : YAWS) {
            assertTrue(wingTip(m, yaw, "left").dot(left(yaw)) > 0.5f, "yaw " + yaw + ": the left wing is not on the left");
            assertTrue(wingTip(m, yaw, "right").dot(left(yaw)) < -0.5f, "yaw " + yaw + ": the right wing is not on the right");
            Vector3f tail = vertex(m, yaw, "tail", v -> v.z());
            assertTrue(billTip(m, yaw).dot(forward(yaw)) > tail.dot(forward(yaw)) + 0.4f, "yaw " + yaw + ": the bill is not in front");
        }
    }

    @Test
    void aFlapLiftsBothTipsAndTheDownstrokeLowersThem() throws IOException {
        for (float yaw : YAWS) {
            BakedGeoModel up = posed(Seagull.ANIM_FLY, 0.3), down = posed(Seagull.ANIM_FLY, 0.0);
            for (String side : List.of("left", "right")) {
                float shoulder = pivot(up, yaw, "wing_" + side).y;
                assertTrue(wingTip(up, yaw, side).y > shoulder + 0.2f, "yaw " + yaw + ": the " + side + " tip is not up on the upstroke");
                assertTrue(wingTip(down, yaw, side).y < shoulder - 0.05f, "yaw " + yaw + ": the " + side + " tip is not down on the downstroke");
            }
        }
    }

    @Test
    void thePerchFoldsTheWingsBackAlongTheBody() throws IOException {
        for (float yaw : YAWS) {
            BakedGeoModel m = posed(Seagull.ANIM_PERCH, 0.0);
            for (String side : List.of("left", "right")) {
                Vector3f tip = wingTip(m, yaw, side), shoulder = pivot(m, yaw, "wing_" + side);
                assertTrue(tip.dot(forward(yaw)) < shoulder.dot(forward(yaw)) - 0.35f, "yaw " + yaw + ": the " + side + " tip is not folded back");
                float out = tip.dot(left(yaw)) * (side.equals("left") ? 1 : -1);
                assertTrue(out > -0.1f && out < 0.25f, "yaw " + yaw + ": the folded " + side + " wing sticks out " + out);
            }
            Vector3f tail = vertex(m, yaw, "tail", v -> v.z());
            assertTrue(wingTip(m, yaw, "left").dot(forward(yaw)) < tail.dot(forward(yaw)) + 0.15f, "the folded tips reach the tail");
        }
    }

    @Test
    void theLegsTuckBackInFlight() throws IOException {
        for (float yaw : YAWS) {
            BakedGeoModel rest = posed(null, 0), fly = posed(Seagull.ANIM_FLY, 0.0);
            for (String side : List.of("left", "right")) {
                Vector3f hip = pivot(fly, yaw, "leg_" + side);
                Vector3f foot = vertex(fly, yaw, "leg_" + side, v -> -v.y() + v.z()); // the heel
                Vector3f restFoot = vertex(rest, yaw, "leg_" + side, v -> -v.y() + v.z());
                assertTrue(foot.dot(forward(yaw)) < hip.dot(forward(yaw)) - 0.1f, "yaw " + yaw + ": the " + side + " foot is not tucked back");
                assertTrue(foot.y > restFoot.y + 0.1f, "yaw " + yaw + ": the " + side + " foot did not come up");
            }
        }
    }

    @Test
    void thePeckLowersAndTheCallRaisesAndOpensTheBill() throws IOException {
        for (float yaw : YAWS) {
            float rest = billTip(posed(null, 0), yaw).y;
            assertTrue(billTip(posed(Seagull.ANIM_PECK, 0.15), yaw).y < rest - 0.08f, "yaw " + yaw + ": the peck does not lower the bill");
            BakedGeoModel call = posed(Seagull.ANIM_CALL, 0.2);
            assertTrue(billTip(call, yaw).y > rest + 0.08f, "yaw " + yaw + ": the call does not raise the bill");
            Vector3f upper = billTip(call, yaw), lower = vertex(call, yaw, "jaw", v -> -v.z());
            assertTrue(upper.distance(lower) > 0.08f, "yaw " + yaw + ": the call does not open the bill");
        }
    }

    @Test
    void aDivingGullPointsItsBillDown() throws IOException {
        for (float yaw : YAWS) {
            for (float pitch : new float[]{30f, -30f, 45f}) {
                BakedGeoModel m = posed(Seagull.ANIM_GLIDE, 0.0);
                m.getBone("root").orElseThrow().setRotX(SeagullPose.rootRotX(pitch, true));
                Vector3f bill = billTip(m, yaw), tail = vertex(m, yaw, "tail", v -> v.z());
                String what = "yaw " + yaw + " pitch " + pitch + ": bill " + bill + ", tail " + tail;
                if (pitch > 0) assertTrue(bill.y < tail.y - 0.1f, what + ": diving, the bill is not below the tail");
                else assertTrue(bill.y > tail.y + 0.1f, what + ": climbing, the bill is not above the tail");
            }
        }
        assertEquals(0f, SeagullPose.rootRotX(30f, false), 1e-6f, "perched, the body stays level");
        assertEquals(-Math.toRadians(SeagullPose.BODY_LIMIT), SeagullPose.rootRotX(80f, true), 1e-6, "the pitch is clamped");
    }
}
