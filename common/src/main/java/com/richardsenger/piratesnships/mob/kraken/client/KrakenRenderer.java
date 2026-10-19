package com.richardsenger.piratesnships.mob.kraken.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.richardsenger.piratesnships.mob.kraken.Kraken;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * GeckoLib renderer of the kraken: the model as it is with a wide shadow. The tentacles reach far beyond the body, so
 * the kraken's culling box is grown by the tentacle reach ({@code Kraken#getBoundingBoxForCulling}); its ten hit-box
 * parts render nothing ({@code NoopRenderer}). KRK2: the elder kraken is drawn at its scale (GeckoLib scales by
 * {@code LivingEntity#getScale}, the {@code SCALE} attribute the variant sets), with its own sheet and extra bones
 * ({@link KrakenModel}), a shadow as much larger, and its eyes glowing ({@code kraken_elder_glowmask.png}, GeckoLib's
 * auto-glowing layer, drawn for the elder only).
 */
public class KrakenRenderer extends GeoEntityRenderer<Kraken> {

    public static final float SHADOW = 2.0f;

    public KrakenRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new KrakenModel());
        this.shadowRadius = SHADOW;
        addRenderLayer(new AutoGlowingGeoLayer<>(this) {
            @Override
            public void render(PoseStack poseStack, Kraken kraken, BakedGeoModel bakedModel, @Nullable RenderType renderType,
                               MultiBufferSource bufferSource, @Nullable VertexConsumer buffer, float partialTick, int packedLight,
                               int packedOverlay) {
                if (kraken.variant().elder()) {
                    super.render(poseStack, kraken, bakedModel, renderType, bufferSource, buffer, partialTick, packedLight, packedOverlay);
                }
            }
        });
    }

    @Override
    protected float getShadowRadius(Kraken kraken) {
        return SHADOW * kraken.getScale();
    }
}
