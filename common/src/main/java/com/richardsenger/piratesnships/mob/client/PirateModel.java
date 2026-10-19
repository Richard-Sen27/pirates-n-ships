package com.richardsenger.piratesnships.mob.client;

import com.richardsenger.piratesnships.mob.entity.Pirate;
import com.richardsenger.piratesnships.mob.pirate.PirateKind;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.data.EntityModelData;

import java.util.EnumMap;
import java.util.Map;

/**
 * MOB4: the pirate on its one geometry ({@code geo/pirate.geo.json}) with its kind's look: the kind's sheet
 * ({@link PirateKind#textureName()}) and only the kind's optional {@code v_} bones shown ({@link PirateKind#bones()}).
 * A pistoleer holding its pistol on a target raises the off arm ({@link PistolArmPose}).
 */
public class PirateModel extends SeafarerModel<Pirate> {

    private static final Map<PirateKind, ResourceLocation> TEXTURES = new EnumMap<>(PirateKind.class);

    static {
        for (PirateKind k : PirateKind.values()) TEXTURES.put(k, entityTexture(k.textureName()));
    }

    public PirateModel() {
        super("pirate");
    }

    /** The sheet of {@code kind}. */
    public static ResourceLocation texture(PirateKind kind) {
        return TEXTURES.get(kind);
    }

    /** Shows {@code kind}'s optional {@code v_} bones and hides the rest (shared with the crew model, MOB6). */
    public static void showBones(software.bernie.geckolib.animation.AnimationProcessor<?> processor, PirateKind kind) {
        for (String name : PirateKind.Bones.ALL) {
            GeoBone bone = processor.getBone(name);
            if (bone != null) bone.setHidden(!kind.bones().contains(name));
        }
    }

    @Override
    public ResourceLocation getTextureResource(Pirate animatable) {
        return texture(animatable.pirateKind());
    }

    @Override
    protected boolean punches(Pirate animatable) {
        return animatable.pirateKind() != PirateKind.MUSKETEER;
    }

    @Override
    public void setCustomAnimations(Pirate animatable, long instanceId, AnimationState<Pirate> animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);
        PirateKind kind = animatable.pirateKind();
        showBones(getAnimationProcessor(), kind);
        if (!animatable.isPistolAiming()) return;
        boolean rightMain = animatable.getMainArm() == HumanoidArm.RIGHT;
        GeoBone arm = getAnimationProcessor().getBone(rightMain ? LEFT_ARM : RIGHT_ARM);
        GeoBone hand = getAnimationProcessor().getBone(rightMain ? LEFT_HAND : RIGHT_HAND);
        EntityModelData data = animationState.getData(DataTickets.ENTITY_MODEL_DATA);
        if (arm == null || data == null) return;
        arm.setRotX(PistolArmPose.armRotX(data.headPitch()));
        arm.setRotY(PistolArmPose.armRotY(data.netHeadYaw()));
        arm.setRotZ(0);
        if (hand != null) hand.setRotX(PistolArmPose.handRotX());
    }
}
