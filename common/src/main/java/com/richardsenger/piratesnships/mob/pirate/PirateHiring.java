package com.richardsenger.piratesnships.mob.pirate;

import com.richardsenger.piratesnships.combat.content.CombatContent;
import com.richardsenger.piratesnships.crew.npc.CrewMember;
import com.richardsenger.piratesnships.combat.firearms.FirearmContent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * MOB6: a hired pirate keeps its kind's look and weapon. The Crew tab's island pirate recruits roll a kind by the
 * config weights ({@code mobs.pirate.kinds}); the recruit's outfit is the kind's sheet ({@link PirateKind#textureName()},
 * the crew model reads the geometry and {@code v_} bones from it) and the kind's weapon is in its hand. Crew fight with
 * melee only, so a pistoleer carries its cutlass and no pistol. Dismissal and desertion give a {@code Pirate} of that
 * kind back ({@code crew.upkeep.CrewReplacement}).
 */
public final class PirateHiring {

    private PirateHiring() {
    }

    /** Rolls a kind for a recruit by the config (a cutthroat while kinds are off). */
    public static PirateKind roll(CrewMember crew) {
        return PirateKind.roll(crew.getRandom()::nextDouble, PirateKindConfig.weights(), PirateKindConfig.ENABLED.get());
    }

    /** Dresses {@code crew} as a pirate of {@code kind}: its sheet as the outfit and its melee weapon in the main hand. */
    public static void dress(CrewMember crew, PirateKind kind) {
        crew.setOutfitTexture(kind.textureName());
        Item item = switch (kind.weapon()) {
            case CUTLASS, PISTOL -> CombatContent.CUTLASS.get();
            case SABER -> CombatContent.SABER.get();
            case MUSKET -> CombatContent.MUSKET.get();
        };
        ItemStack stack = new ItemStack(item);
        if (kind.weapon() == PirateKind.Weapon.MUSKET) FirearmContent.setLoaded(stack, true);
        crew.setItemSlot(EquipmentSlot.MAINHAND, stack);
        crew.setDropChance(EquipmentSlot.MAINHAND, 0f);
    }

    /** The kind a crew member's outfit names, if it is a pirate sheet. */
    public static Optional<PirateKind> kindOf(CrewMember crew) {
        return PirateKind.byTexture(crew.outfitTexture());
    }
}
