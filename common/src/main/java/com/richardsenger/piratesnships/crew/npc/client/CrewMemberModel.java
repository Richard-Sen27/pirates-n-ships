package com.richardsenger.piratesnships.crew.npc.client;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.crew.npc.CrewMember;
import com.richardsenger.piratesnships.mob.village.VillageRole;
import com.richardsenger.piratesnships.mob.village.VillagerOutfit;
import com.richardsenger.piratesnships.mob.client.HumanoidGeoModel;
import com.richardsenger.piratesnships.mob.client.LookBones;
import com.richardsenger.piratesnships.mob.client.MeleeTelegraph;
import com.richardsenger.piratesnships.mob.client.PirateModel;
import com.richardsenger.piratesnships.mob.pirate.PirateKind;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * The crew member's GeckoLib model: the humanoid rig ({@code art/README.md}, "Entities") with the crew member's
 * geometry, texture and animations. The head following the look direction is the shared {@link HumanoidGeoModel},
 * which the M3 mobs use with their own textures.
 * <p>
 * Lying in a hammock (ART1d, the {@code sleep} animation) the head does not follow the look: animations may not key
 * the head's x/y rotation (rig contract), so this model holds it here, tilted chin to chest by {@link #SLEEP_HEAD_RAISE}
 * so it rests on the canvas rising towards the hammock's end instead of hanging into it.
 * <p>
 * MEL3: fighting (BRD3) it shows the M3 mobs' procedural sword telegraph from its synced melee pose, and a punch for
 * vanilla's arm swing when it fights bare-handed ({@link MeleeTelegraph}); the body plays idle, walk or sit meanwhile
 * ({@link com.richardsenger.piratesnships.crew.npc.CrewPose#choose}).
 */
public class CrewMemberModel extends HumanoidGeoModel<CrewMember> {

    public static final ResourceLocation GEO = RIG_GEO;
    public static final ResourceLocation TEXTURE = entityTexture("crew_member");
    public static final ResourceLocation ANIMATIONS = RIG_ANIMATIONS;

    /** Degrees the sleeper's head is tilted towards the chest (raised off the canvas). */
    public static final float SLEEP_HEAD_RAISE = 15f;

    /** LIFE1: a hired villager keeps its outfit: the role's texture on the sailor's geometry ({@code VillagerOutfit}). */
    public static final ResourceLocation OUTFIT_GEO = Constants.id("geo/" + VillagerOutfit.geometry() + ".geo.json");

    /** MOB6: a hired pirate keeps its kind's look: the pirate geometry with the kind's {@code v_} bones. */
    public static final ResourceLocation PIRATE_GEO = Constants.id("geo/pirate.geo.json");

    public CrewMemberModel() {
        super(GEO, TEXTURE, ANIMATIONS);
    }

    /**
     * The texture of the outfit {@code outfit} ({@link CrewMember#outfit()}: a village role id, or since MOB5 any texture
     * name of this mod's {@code textures/entity/}, a hired sailor's look), or null for the crew's own look.
     */
    public static ResourceLocation outfitTexture(String outfit) {
        if (outfit == null || outfit.isEmpty()) return null;
        return OUTFIT_TEXTURES.computeIfAbsent(outfit, CrewMemberModel::resolve).orElse(null);
    }

    /** Resolved outfits (render thread; a handful of names). */
    private static final java.util.Map<String, java.util.Optional<ResourceLocation>> OUTFIT_TEXTURES = new java.util.HashMap<>();

    private static java.util.Optional<ResourceLocation> resolve(String outfit) {
        return java.util.Optional.ofNullable(resolveNow(outfit));
    }

    private static ResourceLocation resolveNow(String outfit) {
        java.util.Optional<VillageRole> role = VillageRole.byId(outfit);
        if (role.isPresent()) return entityTexture(VillagerOutfit.of(role.get()).texture());
        String name = CrewMember.outfitTexture(outfit);
        return ResourceLocation.isValidPath(name) ? entityTexture(name) : null;
    }

    /** The geometry of the outfit {@code outfit}: the pirate's for a pirate sheet (MOB6), else the sailor's; null for none. */
    public static ResourceLocation outfitGeo(String outfit) {
        if (outfitTexture(outfit) == null) return null;
        return PirateKind.byTexture(CrewMember.outfitTexture(outfit)).isPresent() ? PIRATE_GEO : OUTFIT_GEO;
    }

    @Override
    public ResourceLocation getModelResource(CrewMember animatable) {
        ResourceLocation geo = outfitGeo(animatable.outfit());
        return geo != null ? geo : super.getModelResource(animatable);
    }

    @Override
    public ResourceLocation getTextureResource(CrewMember animatable) {
        ResourceLocation outfit = outfitTexture(animatable.outfit());
        return outfit != null ? outfit : super.getTextureResource(animatable);
    }

    @Override
    public void setCustomAnimations(CrewMember animatable, long instanceId, AnimationState<CrewMember> animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);
        java.util.Optional<PirateKind> kind = PirateKind.byTexture(animatable.outfitTexture());
        if (kind.isPresent()) {
            // MOB6: a hired pirate draws the pirate geometry; show its kind's v_ bones
            PirateModel.showBones(getAnimationProcessor(), kind.get());
        } else {
            // LIFE5: in an outfit it draws the sailor geometry; show its sheet's optional bones (a hired fishwife's skirt)
            LookBones.show(getAnimationProcessor(), LookBones.forTexture(animatable.outfit()));
        }
        if (animatable.isResting() && !animatable.isWorking()) {
            GeoBone head = getAnimationProcessor().getBone(HEAD);
            if (head != null) {
                // GeckoLib bone space: negative x = chin to chest (a look down, like EntityModelData's flipped pitch)
                head.setRotX(-SLEEP_HEAD_RAISE * Mth.DEG_TO_RAD);
                head.setRotY(0);
            }
            return;
        }
        MeleeTelegraph.apply(getAnimationProcessor(), animatable, animationState.getPartialTick(), true);
    }
}
