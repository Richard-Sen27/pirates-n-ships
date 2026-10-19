package com.richardsenger.piratesnships.mob.village.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.richardsenger.piratesnships.mob.client.HumanoidGeoRenderer;
import com.richardsenger.piratesnships.mob.village.VillageResident;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.cache.object.BakedGeoModel;

/**
 * The villager's renderer (LIFE4): the humanoid renderer with a per-entity scale, so a child is drawn at
 * {@link VillageResident#CHILD_SCALE} (model, held items and shadow) while the adults keep 1. Its box is halved on the
 * entity ({@code VillageResident#getDefaultDimensions}).
 */
public class VillagerRenderer extends HumanoidGeoRenderer<VillageResident> {

    public VillagerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new VillagerModel());
    }

    @Override
    public void scaleModelForRender(float widthScale, float heightScale, PoseStack poseStack, VillageResident animatable,
                                    BakedGeoModel model, boolean isReRender, float partialTick, int packedLight, int packedOverlay) {
        float s = animatable.renderScale();
        super.scaleModelForRender(widthScale * s, heightScale * s, poseStack, animatable, model, isReRender, partialTick,
                packedLight, packedOverlay);
    }

    @Override
    protected float getShadowRadius(VillageResident entity) {
        return super.getShadowRadius(entity) * entity.renderScale();
    }
}
