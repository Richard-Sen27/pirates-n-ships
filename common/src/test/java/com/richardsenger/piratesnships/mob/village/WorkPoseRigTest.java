package com.richardsenger.piratesnships.mob.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.richardsenger.piratesnships.crew.npc.CrewPose;
import com.richardsenger.piratesnships.mob.client.HumanoidGeoRenderer;
import com.richardsenger.piratesnships.mob.village.ResidentPosts.Post;
import com.richardsenger.piratesnships.mob.village.ResidentPosts.Slot;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.renderer.block.model.ItemTransform;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.loading.json.raw.Model;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;
import software.bernie.geckolib.loading.math.MathValue;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.loading.object.BakedModelFactory;
import software.bernie.geckolib.loading.object.GeometryTree;
import software.bernie.geckolib.util.RenderUtil;

/**
 * LIFE7 rig test of the village work clips: every {@link WorkKind} has its clip in the shared
 * {@code crew_member.animation.json}, no clip keys the head, every post of every piece carries a kind, and the poses fit
 * their stations, composed as the game draws them (GL1 rule 5, the pattern of {@code OarRigTest}): GeckoLib's loaded keys
 * (x and y negated) on the baked crew rig, {@link RenderUtil#prepMatrixForBone} down {@code root -> waist -> arm -> hand},
 * {@link HumanoidGeoRenderer.ItemFrame}, the held item's third-person {@link ItemTransform}. The villager stands at the
 * origin facing north (-z, body yaw 180); the station is the next block ahead, so "ahead" is -z and a waist-high
 * surface (a bench, a counter, the anvil) spans 8..24 px ahead with its top at 16 px.
 */
class WorkPoseRigTest {

    private static final Path ASSETS = Path.of("src/main/resources/assets/pirates_n_ships");
    private static final Path RIG = ASSETS.resolve("geo/crew_member.geo.json");
    private static final Path ANIMATIONS = ASSETS.resolve("animations/crew_member.animation.json");
    private static final Path HAMMER = ASSETS.resolve("models/item/carpenters_hammer.json");
    private static final List<String> BONES = List.of("root", "waist", "right_arm", "left_arm", "right_hand", "left_hand");

    /** The hammer's grip end and the centre of its striking face in its item model (px), from {@code carpenters_hammer.json}. */
    private static final Vector3f HAMMER_GRIP = new Vector3f(2.94f, 2.94f, 8f);
    private static final Vector3f HAMMER_FACE = new Vector3f(7.59f, 14.35f, 8f);
    /** Vanilla's {@code item/handheld_rod} third-person right-hand entry, and the rod sprite's butt and tip (px). */
    private static final ItemTransform ROD = new ItemTransform(new Vector3f(0, 90, 55), new Vector3f(0, 4, 2.5f).mul(0.0625f),
            new Vector3f(0.85f, 0.85f, 0.85f));
    private static final Vector3f ROD_BUTT = new Vector3f(2f, 2f, 8f);
    private static final Vector3f ROD_TIP = new Vector3f(14f, 14f, 8f);

    private static JsonObject read(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    private static BakedAnimations animations() throws IOException {
        return KeyFramesAdapter.GEO_GSON.fromJson(read(ANIMATIONS).getAsJsonObject("animations"), BakedAnimations.class);
    }

    /** The value of a channel at {@code tick}: exact at a key, linear between keys (the easing only shapes the way). */
    private static float at(List<Keyframe<MathValue>> frames, double tick) {
        double t = 0;
        for (Keyframe<MathValue> k : frames) {
            double end = t + k.length();
            if (tick <= end + 1e-6) {
                double f = k.length() <= 0 ? 1 : Math.max(0, Math.min(1, (tick - t) / k.length()));
                return (float) (k.startValue().get() + (k.endValue().get() - k.startValue().get()) * f);
            }
            t = end;
        }
        return (float) frames.get(frames.size() - 1).endValue().get();
    }

    private static BakedGeoModel posed(String animation, double seconds) throws IOException {
        Model model = KeyFramesAdapter.GEO_GSON.fromJson(read(RIG), Model.class);
        BakedGeoModel baked = BakedModelFactory.DEFAULT_FACTORY.constructGeoModel(GeometryTree.fromModel(model));
        Animation anim = animations().getAnimation(animation);
        assertNotNull(anim, animation);
        double tick = seconds * 20;
        for (BoneAnimation b : anim.boneAnimations()) {
            if (!BONES.contains(b.boneName())) continue;
            GeoBone bone = baked.getBone(b.boneName()).orElseThrow();
            if (!b.rotationKeyFrames().xKeyframes().isEmpty()) {
                bone.setRotX(at(b.rotationKeyFrames().xKeyframes(), tick));
                bone.setRotY(at(b.rotationKeyFrames().yKeyframes(), tick));
                bone.setRotZ(at(b.rotationKeyFrames().zKeyframes(), tick));
            }
            if (!b.positionKeyFrames().xKeyframes().isEmpty()) {
                bone.setPosX(at(b.positionKeyFrames().xKeyframes(), tick));
                bone.setPosY(at(b.positionKeyFrames().yKeyframes(), tick));
                bone.setPosZ(at(b.positionKeyFrames().zKeyframes(), tick));
            }
        }
        return baked;
    }

    /** The pose down to {@code side}'s hand, facing north. */
    private static PoseStack toHand(BakedGeoModel baked, String side) {
        PoseStack pose = new PoseStack();
        pose.mulPose(Axis.YP.rotationDegrees(180f - 180f));
        for (String name : List.of("root", "waist", side + "_arm", side + "_hand")) {
            RenderUtil.prepMatrixForBone(pose, baked.getBone(name).orElseThrow());
        }
        return pose;
    }

    /** Where {@code side}'s hand is (px; y up, ahead = -z). */
    private static Vector3f hand(String animation, double seconds, String side) throws IOException {
        BakedGeoModel baked = posed(animation, seconds);
        GeoBone hand = baked.getBone(side + "_hand").orElseThrow();
        return toHand(baked, side).last().pose()
                .transformPosition(new Vector3f(hand.getPivotX(), hand.getPivotY(), hand.getPivotZ()).div(16f)).mul(16f);
    }

    /** Two points of the item held in the right hand (px), drawn with {@code transform}. */
    private static Vector3f[] held(String animation, double seconds, ItemTransform transform, Vector3f a, Vector3f b) throws IOException {
        BakedGeoModel baked = posed(animation, seconds);
        PoseStack pose = toHand(baked, "right");
        HumanoidGeoRenderer.ItemFrame.apply(pose, baked.getBone("right_hand").orElseThrow());
        transform.apply(false, pose);
        pose.translate(-0.5f, -0.5f, -0.5f);
        return new Vector3f[]{pose.last().pose().transformPosition(new Vector3f(a).div(16f)).mul(16f),
                pose.last().pose().transformPosition(new Vector3f(b).div(16f)).mul(16f)};
    }

    private static ItemTransform hammerTransform() throws IOException {
        JsonObject e = read(HAMMER).getAsJsonObject("display").getAsJsonObject("thirdperson_righthand");
        return new ItemTransform(vec(e.getAsJsonArray("rotation")), vec(e.getAsJsonArray("translation")).mul(0.0625f),
                vec(e.getAsJsonArray("scale")));
    }

    private static Vector3f vec(JsonArray a) {
        return new Vector3f(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat());
    }

    private static double[] samples(String animation, int n) throws IOException {
        float length = (float) animations().getAnimation(animation).length() / 20f;
        double[] t = new double[n + 1];
        for (int i = 0; i <= n; i++) t[i] = length * i / n;
        return t;
    }

    // ------------------------------------------------------------------ the clips exist and keep the rig contract

    @Test
    void everyKindHasALoopingClipThatKeepsToTheRig() throws IOException {
        BakedAnimations baked = animations();
        Set<String> rig = Set.of("root", "waist", "body", "head", "hat", "right_arm", "right_hand", "left_arm", "left_hand",
                "right_leg", "left_leg");
        List<CrewPose> poses = new ArrayList<>();
        for (WorkKind kind : WorkKind.values()) poses.add(kind.pose());
        poses.add(CrewPose.SIT_READ);
        for (CrewPose pose : poses) {
            Animation anim = baked.getAnimation(pose.animation());
            assertNotNull(anim, "missing clip " + pose.animation());
            assertEquals(Animation.LoopType.LOOP, anim.loopType(), pose.animation() + " loops");
            double seconds = anim.length() / 20;
            assertTrue(seconds >= 1.5 && seconds <= 4, pose.animation() + " is 1.5 to 3 s (4 s seated): " + seconds);
            for (BoneAnimation b : anim.boneAnimations()) {
                assertTrue(rig.contains(b.boneName()), pose.animation() + " animates unknown bone " + b.boneName());
                assertFalse(b.boneName().equals("head"), pose.animation() + " keys the head");
            }
        }
        assertEquals("work_bench", WorkKind.BENCH.pose().animation());
        assertEquals(WorkKind.values().length, EnumSet.copyOf(poses.subList(0, WorkKind.values().length)).size(), "one clip per kind");
    }

    @Test
    void noWorkClipTurnsTheHead() throws IOException {
        JsonObject anims = read(ANIMATIONS).getAsJsonObject("animations");
        for (Map.Entry<String, JsonElement> a : anims.entrySet()) {
            if (!a.getKey().startsWith("work") && !a.getKey().equals("sit_read")) continue;
            assertFalse(a.getValue().getAsJsonObject().getAsJsonObject("bones").has("head"), a.getKey() + " keys the head");
        }
    }

    @Test
    void everyPostOfEveryPieceHasAKind() {
        for (Map.Entry<String, List<Slot>> e : ResidentPosts.RESIDENTS.entrySet()) {
            for (Slot slot : e.getValue()) {
                for (Post post : slot.work()) assertNotNull(post.kind(), e.getKey() + " " + slot.role());
            }
        }
        assertEquals(WorkKind.RACK, ResidentPosts.RESIDENTS.get(ResidentPosts.HOUSE_FISHER).get(0).work().get(0).kind(), "fishwife's rack");
        assertEquals(WorkKind.BENCH, ResidentPosts.FISH_MARKET_HELPER.kind(), "fishwife at the counter");
        assertEquals(WorkKind.FISH, ResidentPosts.PIER_END.kind(), "fisherman at the pier's end");
        assertEquals(List.of(WorkKind.HAMMER, WorkKind.FORGE),
                ResidentPosts.RESIDENTS.get(ResidentPosts.SMITHY).get(0).work().stream().map(Post::kind).toList(), "the smith");
        assertEquals(WorkKind.READ, ResidentPosts.RESIDENTS.get(ResidentPosts.CUSTOMS_HOUSE).get(0).work().get(0).kind(), "the clerk");
        assertEquals(WorkKind.POUR, ResidentPosts.RESIDENTS.get(ResidentPosts.TAVERN).get(0).work().get(0).kind(), "the innkeeper");
    }

    // ------------------------------------------------------------------ the poses fit the station

    /** Both hands above a waist-high top a block ahead (16 px) wherever they are over it, and within reach of it. */
    private static void handsOnTheTop(String animation, float minAhead) throws IOException {
        handsOnTheTop(animation, minAhead, 22f);
    }

    private static void handsOnTheTop(String animation, float minAhead, float maxUp) throws IOException {
        for (double t : samples(animation, 8)) {
            for (String side : List.of("right", "left")) {
                Vector3f h = hand(animation, t, side);
                float ahead = -h.z;
                String what = animation + " " + side + " hand at " + t + " s: " + h;
                assertTrue(ahead >= minAhead, what + " reaches the top");
                if (ahead > 8) assertTrue(h.y >= 16f, what + " stays above the top");
                assertTrue(h.y <= maxUp, what + " no higher than the chest");
            }
        }
    }

    @Test
    void benchPourReadAndForgeHandsWorkOnTheTop() throws IOException {
        handsOnTheTop("work_bench", 9);
        handsOnTheTop("work_pour", 9, 23.5f); // the jug lifted over the mug
        handsOnTheTop("work_read", 9);
        handsOnTheTop("work_forge", 8);
    }

    @Test
    void theDockhandReachesTheCrateTopAndLiftsIt() throws IOException {
        Vector3f reach = hand("work_lift", 0, "right"), lifted = hand("work_lift", 1.6, "right");
        assertTrue(-reach.z > 9 && reach.y >= 16f && reach.y < 19f, "reaching to the crate's top: " + reach);
        assertTrue(lifted.y > reach.y + 2, "lifted to the chest: " + lifted);
    }

    @Test
    void theWasherwomanScrubsLowInFront() throws IOException {
        for (double t : samples("work_wash", 4)) {
            Vector3f h = hand("work_wash", t, "right");
            assertTrue(-h.z > 12 && h.y < 20f, "in the tub at " + t + " s: " + h);
        }
    }

    @Test
    void theNetMendersHandsAreAtTheChest() throws IOException {
        for (double t : samples("work_mend", 4)) {
            for (String side : List.of("right", "left")) {
                Vector3f h = hand("work_mend", t, side);
                assertTrue(-h.z > 6 && h.y > 17 && h.y < 24, side + " at " + t + " s: " + h);
            }
        }
    }

    @Test
    void theLamplighterAndTheRackReachUp() throws IOException {
        for (double t : samples("work_lamp", 4)) assertTrue(hand("work_lamp", t, "right").y > 32, "the lamp hand above the head at " + t);
        for (double t : samples("work_rack", 4)) {
            assertTrue(hand("work_rack", t, "right").y > 26 && hand("work_rack", t, "left").y > 26, "both hands at the rails at " + t);
        }
    }

    @Test
    void theSmithsHammerComesDownOntoTheAnvil() throws IOException {
        ItemTransform tr = hammerTransform();
        Vector3f[] raised = held("work_hammer", 0.5, tr, HAMMER_GRIP, HAMMER_FACE);
        Vector3f[] strike = held("work_hammer", 0.8, tr, HAMMER_GRIP, HAMMER_FACE);
        assertTrue(raised[1].y > 32, "raised over the head: " + raised[1]);
        Vector3f face = strike[1];
        assertTrue(-face.z > 9 && -face.z < 22, "the face over the anvil: " + face);
        assertTrue(face.y > 15.5f && face.y < 19.5f, "the face on the anvil's top (16 px): " + face);
    }

    @Test
    void theFishermansRodPointsDownAtTheWater() throws IOException {
        for (double t : samples("work_fish", 4)) {
            Vector3f[] rod = held("work_fish", t, ROD, ROD_BUTT, ROD_TIP);
            Vector3f along = new Vector3f(rod[1]).sub(rod[0]);
            assertTrue(-along.z > 6, "the rod points ahead at " + t + " s: " + rod[0] + " -> " + rod[1]);
            assertTrue(along.y < 0, "the tip lower than the butt at " + t + " s: " + rod[0] + " -> " + rod[1]);
            assertTrue(Math.abs(along.x) < -along.z, "straight out over the water at " + t + " s: " + along);
        }
    }
}
