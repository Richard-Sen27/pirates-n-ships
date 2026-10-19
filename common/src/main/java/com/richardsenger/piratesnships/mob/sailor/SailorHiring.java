package com.richardsenger.piratesnships.mob.sailor;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.crew.hiring.Candidate;
import com.richardsenger.piratesnships.crew.hiring.CandidateKind;
import com.richardsenger.piratesnships.crew.hiring.Hiring;
import com.richardsenger.piratesnships.crew.hiring.HiringConfig;
import com.richardsenger.piratesnships.crew.hiring.HiringRules;
import com.richardsenger.piratesnships.crew.hiring.HiringText;
import com.richardsenger.piratesnships.crew.npc.CrewMember;
import com.richardsenger.piratesnships.law.brig.BrigService;
import com.richardsenger.piratesnships.mob.entity.Sailor;
import com.richardsenger.piratesnships.world.port.Port;
import com.richardsenger.piratesnships.world.port.PortRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;

import java.util.Optional;

/**
 * Hiring a plain sailor where it stands (MOB5; the villagers' way, LIFE1): in a registered port, sneak-use names the fee
 * ({@code crew.hiring.fee_sailor}); a second sneak-use within {@code mobs.sailors.hire_confirm_ticks} signs it on through
 * the harbor desk's rules ({@link Hiring#hireCandidate}: standing, the player's own ship moored at the port, a free bunk,
 * the fee). The recruit keeps its name, its weapon in hand and its look ({@link CrewMember#setOutfitTexture}); dismissed
 * again it is a sailor with the same look and arming ({@code crew.upkeep.CrewReplacement}). Answers go to the chat, like
 * the villagers'.
 */
public final class SailorHiring {

    public static final String KEY = "message." + Constants.MOD_ID + ".sailor.";
    public static final String HIRE_OFFER = KEY + "hire_offer";
    public static final String NO_PORT = KEY + "no_port";
    public static final String NOT_NOW = KEY + "not_now";

    /** What a sneak-use did (tests). */
    public enum Talk { NOT_A_GESTURE, NOT_NOW, HIRE_OFFER, HIRED, HIRE_REFUSED }

    private SailorHiring() {
    }

    /** From {@code Sailor#mobInteract}: sneak-use in the main hand hires; anything else passes. */
    public static InteractionResult interact(Player player, Sailor sailor, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || !sailor.isAlive() || player.isSpectator()) return InteractionResult.PASS;
        ItemStack held = player.getMainHandItem();
        if (held.is(Items.NAME_TAG) || held.is(Items.LEAD) || held.getItem() instanceof SpawnEggItem) return InteractionResult.PASS;
        if (BrigService.isPrisoner(sailor)) return InteractionResult.PASS;
        // a sword in hand keeps its own sneak-use (the parry)
        if (com.richardsenger.piratesnships.combat.melee.MeleeService.weaponInHand(player).isPresent()) return InteractionResult.PASS;
        if (player.level().isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        hire(sp, sailor);
        return InteractionResult.CONSUME;
    }

    /** {@code player} sneak-uses {@code sailor}: the fee first, the hire on the second within the window. Server side. */
    public static Talk hire(ServerPlayer player, Sailor sailor) {
        String name = sailor.getDisplayName().getString();
        if (!Hiring.enabled()) {
            say(player, Component.translatable(HiringText.result(HiringText.DISABLED), name));
            return Talk.HIRE_REFUSED;
        }
        if (sailor.getTarget() != null || sailor.isOnFire()
                || sailor.getLastHurtByMob() != null && sailor.tickCount - sailor.getLastHurtByMobTimestamp() < 100) {
            say(player, Component.translatable(NOT_NOW, sailor.getDisplayName()).withStyle(ChatFormatting.RED));
            return Talk.NOT_NOW;
        }
        Optional<Port> port = PortRegistry.get(player.server).index().containing(sailor.level().dimension(), sailor.blockPosition());
        if (port.isEmpty()) {
            say(player, Component.translatable(NO_PORT, sailor.getDisplayName()));
            return Talk.HIRE_REFUSED;
        }
        int fee = HiringConfig.fee(CandidateKind.SAILOR);
        if (!sailor.hasSailorHireOffer(player)) {
            sailor.offerSailorHire(player, sailor.level().getGameTime() + SailorConfig.HIRE_CONFIRM_TICKS.get());
            sailor.getLookControl().setLookAt(player);
            say(player, Component.translatable(HIRE_OFFER, sailor.getDisplayName(), fee).withStyle(ChatFormatting.GRAY));
            return Talk.HIRE_OFFER;
        }
        sailor.clearSailorHireOffer();
        Hiring.Result r = hireNow(player, sailor, port.get());
        say(player, r.message());
        return r.done() ? Talk.HIRED : Talk.HIRE_REFUSED;
    }

    /** The candidate {@code sailor} signs on as: its own name, or a sailor's name seeded by its id. */
    public static Candidate candidate(Sailor sailor) {
        int fee = HiringConfig.fee(CandidateKind.SAILOR);
        boolean woman = SailorLooks.woman(sailor.look()); // LIFE6: a woman's name for the woman's look
        String name = sailor.hasCustomName() ? sailor.getCustomName().getString()
                : HiringRules.candidates(CandidateKind.SAILOR, sailor.getUUID().getLeastSignificantBits(), 1, fee, id -> woman).get(0).name();
        return new Candidate(sailor.getUUID(), name, CandidateKind.SAILOR, fee);
    }

    /**
     * Signs {@code sailor} on for {@code player} at {@code port}: the recruit aboard with the sailor's weapon and look,
     * the sailor gone. Server side; the second sneak-use and tests.
     */
    public static Hiring.Result hireNow(ServerPlayer player, Sailor sailor, Port port) {
        Hiring.Result r = Hiring.hireCandidate(player, port, candidate(sailor));
        if (!r.done()) return r;
        CrewMember crew = r.crew();
        if (crew != null) dress(crew, sailor);
        sailor.discard();
        return r;
    }

    /** Gives {@code crew} the look and the weapon of {@code sailor}. */
    public static void dress(CrewMember crew, Sailor sailor) {
        crew.setOutfitTexture(sailor.lookTexture());
        ItemStack weapon = sailor.getMainHandItem();
        if (!weapon.isEmpty()) {
            crew.setItemSlot(EquipmentSlot.MAINHAND, weapon.copy());
            crew.setDropChance(EquipmentSlot.MAINHAND, 0f);
        }
    }

    /**
     * The other way (dismissal, desertion): {@code sailor} takes the look of {@code crew}'s outfit when it is a sailor
     * sheet, and the arming of the weapon in its hand.
     */
    public static void undress(Sailor sailor, CrewMember crew) {
        SailorLooks.ofTexture(crew.outfitTexture()).ifPresent(sailor::setLook);
        sailor.setArming(SailorArming.ofWeapon(crew.getMainHandItem()));
    }

    private static void say(ServerPlayer player, Component message) {
        player.sendSystemMessage(message);
    }
}
