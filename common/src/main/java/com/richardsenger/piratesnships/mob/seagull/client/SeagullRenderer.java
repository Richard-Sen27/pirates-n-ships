package com.richardsenger.piratesnships.mob.seagull.client;

import com.richardsenger.piratesnships.mob.seagull.Seagull;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** GeckoLib renderer of the seagull (MOB8): the model as it is, with a small shadow. */
public class SeagullRenderer extends GeoEntityRenderer<Seagull> {

    public SeagullRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new SeagullModel());
        this.shadowRadius = 0.2f;
    }
}
