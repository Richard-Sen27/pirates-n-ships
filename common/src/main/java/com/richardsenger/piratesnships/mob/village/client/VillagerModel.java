package com.richardsenger.piratesnships.mob.village.client;

import com.richardsenger.piratesnships.mob.client.SeafarerModel;
import com.richardsenger.piratesnships.mob.village.VillageResident;
import com.richardsenger.piratesnships.mob.village.VillageRole;
import com.richardsenger.piratesnships.mob.village.VillagerLooks;
import com.richardsenger.piratesnships.mob.village.VillagerOutfit;
import net.minecraft.resources.ResourceLocation;

import java.util.EnumMap;
import java.util.Map;

/**
 * The villager's model (LIFE1): the sailor's geometry with the texture of its role's outfit ({@link VillagerOutfit}),
 * chosen per entity from its synced role and (LIFE4) its synced look; animations and the procedural poses as every
 * seafarer mob's.
 */
public class VillagerModel extends SeafarerModel<VillageResident> {

    private static final Map<VillageRole, ResourceLocation[]> TEXTURES = new EnumMap<>(VillageRole.class);

    static {
        for (VillageRole role : VillageRole.values()) {
            ResourceLocation[] looks = new ResourceLocation[VillagerOutfit.LOOKS];
            for (int look = 0; look < looks.length; look++) looks[look] = entityTexture(VillagerOutfit.of(role).texture(look));
            TEXTURES.put(role, looks);
        }
    }

    public VillagerModel() {
        super(VillagerOutfit.geometry(), VillageRole.VILLAGER.textureName());
    }

    /** The texture of {@code role}'s outfit, look 0. */
    public static ResourceLocation texture(VillageRole role) {
        return texture(role, 0);
    }

    /** The texture of {@code role}'s outfit in look {@code look}. */
    public static ResourceLocation texture(VillageRole role, int look) {
        return TEXTURES.get(role)[VillagerLooks.valid(look)];
    }

    @Override
    public ResourceLocation getTextureResource(VillageResident animatable) {
        return texture(animatable.role(), animatable.look());
    }

    /** LIFE5: the outfit's bones in its look (skirt, bonnet, stoop, the children's cap and smock, ...). */
    @Override
    protected java.util.Set<String> lookBones(VillageResident animatable) {
        return VillagerOutfit.of(animatable.role()).bones(VillagerLooks.valid(animatable.look()));
    }
}
