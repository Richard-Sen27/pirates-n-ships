package com.richardsenger.piratesnships.mob.client;

import com.richardsenger.piratesnships.mob.MobKind;
import com.richardsenger.piratesnships.mob.entity.Sailor;
import com.richardsenger.piratesnships.mob.sailor.SailorLooks;
import net.minecraft.resources.ResourceLocation;

/**
 * The plain sailor's model (MOB5): the sailor's geometry with the sheet of its synced look ({@link Sailor#look()}:
 * {@code sailor.png} for look 0 and before the roll, {@code sailor_<n>.png} otherwise, MOB7's {@code sailor_watch.png}
 * for the village watchman). Villagers and harbor masters
 * have their own renderers.
 */
public class SailorModel extends SeafarerModel<Sailor> {

    private static final ResourceLocation[] TEXTURES = new ResourceLocation[SailorLooks.ALL];

    static {
        for (int i = 0; i < SailorLooks.ALL; i++) TEXTURES[i] = entityTexture(SailorLooks.texture(i));
    }

    public SailorModel() {
        super(MobKind.SAILOR.id());
    }

    /** The sheet of {@code look} (-1, before the roll, is look 0). */
    public static ResourceLocation texture(int look) {
        return TEXTURES[SailorLooks.clamp(look)];
    }

    @Override
    public ResourceLocation getTextureResource(Sailor animatable) {
        return texture(animatable.look());
    }

    /** LIFE5: the look's bones (the woman's headscarf). */
    @Override
    protected java.util.Set<String> lookBones(Sailor animatable) {
        return SailorLooks.bones(animatable.look());
    }
}
