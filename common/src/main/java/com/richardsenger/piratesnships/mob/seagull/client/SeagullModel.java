package com.richardsenger.piratesnships.mob.seagull.client;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.mob.seagull.Seagull;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

/**
 * GeckoLib model of the seagull (MOB8; rig contract in {@code art/README.md}, "Seagulls (MOB8)"). After the
 * animations ran, {@code root} pitches the bird with its flight ({@link SeagullPose}) and, perched, {@code head}
 * turns with the look ({@link EntityModelData}'s yaw, already in bone space). Animations never key {@code root}'s
 * rotation or {@code head}'s y rotation. The juvenile is a texture on the same geometry.
 */
public class SeagullModel extends GeoModel<Seagull> {

    public static final ResourceLocation GEO = Constants.id("geo/seagull.geo.json");
    public static final ResourceLocation TEXTURE = Constants.id("textures/entity/seagull.png");
    public static final ResourceLocation TEXTURE_JUVENILE = Constants.id("textures/entity/seagull_juvenile.png");
    public static final ResourceLocation ANIMATIONS = Constants.id("animations/seagull.animation.json");

    @Override
    public ResourceLocation getModelResource(Seagull animatable) {
        return GEO;
    }

    @Override
    public ResourceLocation getTextureResource(Seagull animatable) {
        return animatable.isJuvenile() ? TEXTURE_JUVENILE : TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(Seagull animatable) {
        return ANIMATIONS;
    }

    @Override
    public void setCustomAnimations(Seagull animatable, long instanceId, AnimationState<Seagull> state) {
        boolean flying = animatable.isFlying();
        GeoBone root = getAnimationProcessor().getBone("root");
        if (root != null) root.setRotX(SeagullPose.rootRotX(animatable.getViewXRot(state.getPartialTick()), flying));
        GeoBone head = getAnimationProcessor().getBone("head");
        EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
        if (head != null && data != null && !flying) {
            head.setRotY(Mth.clamp(data.netHeadYaw(), -SeagullPose.HEAD_LIMIT, SeagullPose.HEAD_LIMIT) * Mth.DEG_TO_RAD);
        }
    }
}
