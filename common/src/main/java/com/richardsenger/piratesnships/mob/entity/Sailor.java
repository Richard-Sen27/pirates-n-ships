package com.richardsenger.piratesnships.mob.entity;

import com.richardsenger.piratesnships.combat.content.CombatContent;
import com.richardsenger.piratesnships.combat.firearms.FirearmContent;
import com.richardsenger.piratesnships.combat.firearms.FirearmKind;
import com.richardsenger.piratesnships.combat.firearms.FirearmService;
import com.richardsenger.piratesnships.combat.firearms.FirearmsConfig;
import com.richardsenger.piratesnships.combat.melee.npc.DuelistSkill;
import com.richardsenger.piratesnships.mob.HostilityRules;
import com.richardsenger.piratesnships.mob.MobConfig;
import com.richardsenger.piratesnships.mob.MobFaction;
import com.richardsenger.piratesnships.mob.MobKind;
import com.richardsenger.piratesnships.mob.MusketAction;
import com.richardsenger.piratesnships.mob.ai.DefenderTargetGoal;
import com.richardsenger.piratesnships.mob.ai.DuelistAttackGoal;
import com.richardsenger.piratesnships.mob.ai.Musketeer;
import com.richardsenger.piratesnships.mob.ai.MusketeerGoal;
import com.richardsenger.piratesnships.mob.ai.VanillaSwordGoal;
import com.richardsenger.piratesnships.mob.sailor.SailorArming;
import com.richardsenger.piratesnships.mob.sailor.SailorConfig;
import com.richardsenger.piratesnships.mob.sailor.SailorDefence;
import com.richardsenger.piratesnships.mob.sailor.SailorHiring;
import com.richardsenger.piratesnships.mob.sailor.SailorLooks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.UUID;

/**
 * Sailor (docs/design.md §9): a neutral seafarer that never attacks unprovoked. Since MOB5 it carries an
 * {@link SailorArming arming} and a {@link SailorLooks look} (synced and saved, rolled once: in {@link #finalizeSpawn}
 * by {@code mobs.sailors.armed_fraction}, or on the first server tick for a sailor that skipped it, which stays
 * unarmed; spawn paths may preset both).
 * <ul>
 *   <li>Unarmed (and every sailor while {@code mobs.sailors.arms_enabled} is off): runs from monsters, from pirates that
 *       are not peaceful and from anything targeting it ({@link HostilityRules#flees}), and panics when hurt.</li>
 *   <li>Armed: no flight and no panic; it defends itself and the people around it ({@link HostilityRules#defends},
 *       {@link DefenderTargetGoal}) with the cutlass ({@link DuelistAttackGoal}, skill {@code mobs.sailors.skill}) or
 *       the musket ({@link MusketeerGoal}, the soldier's drill, ammunition {@code mobs.sailors.infinite_ammo}).</li>
 * </ul>
 * Villagers and harbor masters are sailors too; they stay unarmed and keep their own looks ({@link #canBeArmed}). A
 * plain sailor in a port is hired by sneak-using it twice ({@link SailorHiring}), keeping weapon and look aboard.
 */
public class Sailor extends SeafarerMob implements Musketeer {

    private static final String TAG_ARMING = "pirates_n_ships:arming";
    private static final String TAG_LOOK = "pirates_n_ships:look";
    private static final String TAG_DEFEND = "pirates_n_ships:defend_grudge";
    private static final String TAG_DEFEND_UNTIL = "pirates_n_ships:defend_grudge_until";
    private static final String TAG_RELOAD = "pirates_n_ships:reload";
    private static final String TAG_SHOTS_USED = "pirates_n_ships:shots_used";

    private static final EntityDataAccessor<Byte> DATA_ARMING = SynchedEntityData.defineId(Sailor.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_LOOK = SynchedEntityData.defineId(Sailor.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_MUSKET = SynchedEntityData.defineId(Sailor.class, EntityDataSerializers.INT);

    private static final RawAnimation AIM = RawAnimation.begin().thenPlayAndHold(NavySoldier.ANIM_AIM);
    private static final RawAnimation RELOAD = RawAnimation.begin().thenPlay(NavySoldier.ANIM_RELOAD);
    private static final RawAnimation SHOVE = RawAnimation.begin().thenPlay(NavySoldier.ANIM_SHOVE);

    // no field initialisers below: SeafarerMob's constructor calls equip() before they would run
    /** The arming whose weapon is in hand now (server; null: none put there yet). */
    private @Nullable SailorArming equipped;
    private @Nullable UUID defendGrudge;
    private long defendGrudgeUntil;
    private int reloadLeft;
    private int reloadTotal;
    private int shotsUsed;
    private int shotsFired;
    private int shoveLeft;
    private boolean musketAiming;
    /** Client: what the musket arm controller plays. */
    private @Nullable MusketAction heldAction;
    /** Who was told the fee and until which game time (SailorHiring). Memory only. */
    private @Nullable UUID hireOffer;
    private long hireOfferUntil;

    public Sailor(EntityType<? extends Sailor> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return humanoid(20.0, 0.3, 1.0);
    }

    @Override
    public MobKind kind() {
        return MobKind.SAILOR;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ARMING, SailorArming.UNSET);
        builder.define(DATA_LOOK, SailorLooks.UNSET);
        builder.define(DATA_MUSKET, MusketAction.pack(MusketAction.NONE, MusketAction.RELOAD_ANIMATION_TICKS));
    }

    // --- arming and look ----------------------------------------------------------------------------------------

    /** Only the plain sailor is armed and wears the sailor looks; villagers and harbor masters keep theirs. */
    public boolean canBeArmed() {
        return kind() == MobKind.SAILOR;
    }

    /** The rolled or preset arming, or null before the roll (synced). */
    public @Nullable SailorArming arming() {
        return SailorArming.byCode(entityData.get(DATA_ARMING));
    }

    /** What it fights with now: its arming, unarmed while {@code mobs.sailors.arms_enabled} is off or before the roll. */
    public SailorArming effectiveArming() {
        SailorArming a = arming();
        if (a == null || !canBeArmed() || !SailorConfig.ARMS_ENABLED.get()) return SailorArming.UNARMED;
        return a;
    }

    public boolean isArmed() {
        return effectiveArming().armed();
    }

    /** Server: arms it (or takes the weapon away); the weapon goes into its hand at once. */
    public void setArming(SailorArming arming) {
        entityData.set(DATA_ARMING, canBeArmed() ? arming.code() : SailorArming.UNARMED.code());
        if (!level().isClientSide && canBeArmed()) equip();
    }

    /** The look 0..3, or -1 before the roll (synced). */
    public int look() {
        return entityData.get(DATA_LOOK);
    }

    /** Server: dresses it in look {@code look} (clamped to 0..3; always 0 for a villager or harbor master). */
    public void setLook(int look) {
        entityData.set(DATA_LOOK, (byte) (canBeArmed() ? SailorLooks.clamp(look) : 0));
    }

    /** The texture of its look ({@code sailor}, {@code sailor_<n>}). */
    public String lookTexture() {
        return SailorLooks.texture(Math.max(0, look()));
    }

    /**
     * Rolls what is still unset: {@code natural} (a spawn through {@link #finalizeSpawn}) arms it by
     * {@code mobs.sailors.armed_fraction}; otherwise (the lazy roll of a sailor spawned without it) it stays unarmed.
     */
    public void rollUnset(boolean natural) {
        if (arming() == null) {
            setArming(natural && canBeArmed()
                    ? SailorArming.roll(getRandom(), SailorConfig.ARMED_FRACTION.get(), SailorConfig.MUSKET_SHARE.get())
                    : SailorArming.UNARMED);
        }
        if (look() < 0) setLook(SailorLooks.roll(getRandom(), canBeArmed() && SailorConfig.LOOKS_ENABLED.get()));
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType,
                                                  @Nullable SpawnGroupData groupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, spawnType, groupData);
        rollUnset(true);
        return data;
    }

    /** Puts the effective arming's weapon in hand (on creation, on a roll, when the arming or its toggle changes). */
    @Override
    protected void equip() {
        SailorArming a = effectiveArming();
        if (a == equipped) return;
        equipped = a;
        setItemInHand(InteractionHand.MAIN_HAND, a.weapon());
    }

    /** Musket drill is right-handed (the musket animations hold the gun in the right hand). */
    @Override
    public boolean isLeftHanded() {
        return !getMainHandItem().is(CombatContent.MUSKET.get()) && super.isLeftHanded();
    }

    // --- goals --------------------------------------------------------------------------------------------------

    /** Whether the sailor runs from {@code e} (config read when asked): never while it is armed. */
    public boolean fleesFrom(LivingEntity e) {
        if (isArmed()) return false;
        boolean targetsMe = e instanceof Mob m && m.getTarget() == this;
        return HostilityRules.flees(MobFaction.CIVILIAN, describe(e), targetsMe, !MobConfig.isPeaceful(MobKind.PIRATE));
    }

    @Override
    protected void addCombatGoals() {
        goalSelector.addGoal(1, new PanicGoal(this, 1.2) {
            @Override
            public boolean canUse() {
                return !isArmed() && super.canUse();
            }
        });
        goalSelector.addGoal(2, new AvoidEntityGoal<>(this, LivingEntity.class, e -> e != this && fleesFrom(e),
                MobConfig.SAILOR_FLEE_RANGE.get().floatValue(), 0.9, 1.2, e -> true));
        // MOB5: the armed sailor's weapon goals, each only with its weapon
        goalSelector.addGoal(2, new DuelistAttackGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return effectiveArming() == SailorArming.CUTLASS && super.canUse();
            }
        });
        goalSelector.addGoal(3, new VanillaSwordGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return effectiveArming() == SailorArming.CUTLASS && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return effectiveArming() == SailorArming.CUTLASS && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(2, new MusketeerGoal(this, 0.9) {
            @Override
            public boolean canUse() {
                return effectiveArming() == SailorArming.MUSKET && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return effectiveArming() == SailorArming.MUSKET && super.canContinueToUse();
            }
        });
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        targetSelector.addGoal(2, new DefenderTargetGoal(this));
    }

    // --- defence ------------------------------------------------------------------------------------------------

    /** An armed sailor keeps fighting whom it defends against ({@link SailorDefence#keeps}); an unarmed one nobody. */
    @Override
    public boolean keepsTarget(LivingEntity e) {
        if (!isArmed()) return super.keepsTarget(e);
        return e != this && e.isAlive() && !e.isRemoved() && SailorDefence.keeps(this, e);
    }

    @Override
    public boolean hasGrudge(LivingEntity e) {
        return super.hasGrudge(e) || defendGrudge != null && defendGrudge.equals(e.getUUID()) && level().getGameTime() < defendGrudgeUntil;
    }

    /** An armed sailor takes a grudge against whoever hits it (unless the rules say no, e.g. a player while
     * {@code defend_players} is off) and turns on it. */
    @Override
    public boolean takeGrudge(LivingEntity attacker) {
        if (!isArmed()) return super.takeGrudge(attacker);
        if (attacker == this || level().isClientSide) return false;
        if (!HostilityRules.defends(MobFaction.CIVILIAN, describe(attacker), new HostilityRules.Provocation(true, false, false, true),
                SailorConfig.DEFEND_PLAYERS.get())) return false;
        holdGrudge(attacker);
        if (getTarget() == null || !getTarget().isAlive()) setTarget(attacker);
        return true;
    }

    /** Holds a grudge against {@code e} for {@code mobs.grudge_ticks}: its own attacker, or one of its people's. */
    public void holdGrudge(LivingEntity e) {
        defendGrudge = e.getUUID();
        defendGrudgeUntil = level().getGameTime() + MobConfig.GRUDGE_TICKS.get();
    }

    @Override
    public DuelistSkill duelistSkill() {
        return isArmed() ? SailorConfig.SKILL.get() : super.duelistSkill();
    }

    // --- musket (MOB5, the soldier's drill) -------------------------------------------------------------------------

    @Override
    public boolean musketReady() {
        return reloadLeft == 0 && getMainHandItem().is(CombatContent.MUSKET.get()) && FirearmsConfig.ENABLED.get()
                && (SailorConfig.INFINITE_AMMO.get() || shotsUsed < MobConfig.MUSKET_SHOTS.get());
    }

    @Override
    public void fireMusket() {
        if (!(level() instanceof ServerLevel level) || !musketReady()) return;
        ItemStack gun = getMainHandItem();
        FirearmContent.setLoaded(gun, true);
        if (FirearmService.fire(level, this, gun, FirearmKind.MUSKET) == FirearmService.Shot.FIRED) {
            shotsFired++;
            shotsUsed++;
            reloadLeft = MobConfig.MUSKET_RELOAD_TICKS.get();
            reloadTotal = reloadLeft;
        }
    }

    @Override
    public void setMusketAiming(boolean aiming) {
        musketAiming = aiming;
        setAiming(aiming);
    }

    @Override
    public void musketShoved() {
        shoveLeft = MusketAction.SHOVE_TICKS + 1;
    }

    /** Shots fired since it was created or loaded (tests). */
    public int shotsFired() {
        return shotsFired;
    }

    /** What it does with its musket (synced). */
    public MusketAction musketAction() {
        return MusketAction.unpackAction(entityData.get(DATA_MUSKET));
    }

    // --- ticks --------------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        if (!level().isClientSide) {
            if (arming() == null || look() < 0) rollUnset(false); // spawned without finalizeSpawn
            if (canBeArmed()) equip(); // follows a changed arming or arms_enabled (villagers keep what they hold, a lantern)
        }
        super.tick();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (reloadLeft > 0 && --reloadLeft == 0) {
            ItemStack gun = getMainHandItem();
            if (gun.is(CombatContent.MUSKET.get())) FirearmContent.setLoaded(gun, true);
        }
        if (shoveLeft > 0) shoveLeft--;
        if (getMainHandItem().is(CombatContent.MUSKET.get()) || musketAiming) {
            MusketAction action = MusketAction.choose(shoveLeft > 0, reloadLeft > 0, musketAiming);
            entityData.set(DATA_MUSKET, MusketAction.pack(action, reloadTotal > 0 ? reloadTotal : MusketAction.RELOAD_ANIMATION_TICKS));
        }
    }

    // --- hiring -------------------------------------------------------------------------------------------------

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (kind() == MobKind.SAILOR) {
            InteractionResult r = SailorHiring.interact(player, this, hand);
            if (r != InteractionResult.PASS) return r;
        }
        return super.mobInteract(player, hand);
    }

    /** Remembers that {@code player} was told the fee, until game time {@code until}. */
    public void offerSailorHire(Player player, long until) {
        hireOffer = player.getUUID();
        hireOfferUntil = until;
    }

    public boolean hasSailorHireOffer(Player player) {
        return hireOffer != null && hireOffer.equals(player.getUUID()) && level().getGameTime() <= hireOfferUntil;
    }

    public void clearSailorHireOffer() {
        hireOffer = null;
    }

    // --- animation (client) -------------------------------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        super.registerControllers(controllers);
        controllers.add(new AnimationController<>(this, NavySoldier.CONTROLLER_MUSKET, 4, this::musketState)
                .setAnimationSpeedHandler(s -> heldAction == MusketAction.RELOAD
                        ? MusketAction.reloadSpeed(MusketAction.unpackReloadTicks(entityData.get(DATA_MUSKET))) : 1.0));
        controllers.add(new AnimationController<>(this, NavySoldier.CONTROLLER_SHOVE, 2, this::shoveState));
    }

    private PlayState musketState(AnimationState<Sailor> state) {
        heldAction = MusketAction.held(musketAction(), heldAction == null ? MusketAction.NONE : heldAction);
        return switch (heldAction) {
            case AIM -> state.setAndContinue(AIM);
            case RELOAD -> state.setAndContinue(RELOAD);
            default -> {
                state.resetCurrentAnimation();
                yield PlayState.STOP;
            }
        };
    }

    private PlayState shoveState(AnimationState<Sailor> state) {
        if (musketAction() == MusketAction.SHOVE) return state.setAndContinue(SHOVE);
        state.resetCurrentAnimation();
        return PlayState.STOP;
    }

    /** MOB7: a village watchman killed or discarded (hired away) frees his slot of the watch for a new one. */
    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide) com.richardsenger.piratesnships.mob.watch.Watch.onRemoved(this, reason);
        super.remove(reason);
    }

    // --- sounds, persistence ------------------------------------------------------------------------------------

    @Override
    protected SoundEvent ambientSound() {
        return SoundEvents.VILLAGER_AMBIENT;
    }

    @Override
    protected SoundEvent hurtSound() {
        return SoundEvents.VILLAGER_HURT;
    }

    @Override
    protected SoundEvent deathSound() {
        return SoundEvents.VILLAGER_DEATH;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        SailorArming a = arming();
        if (a != null) tag.putString(TAG_ARMING, a.id());
        if (look() >= 0) tag.putInt(TAG_LOOK, look());
        if (defendGrudge != null) {
            tag.putUUID(TAG_DEFEND, defendGrudge);
            tag.putLong(TAG_DEFEND_UNTIL, defendGrudgeUntil);
        }
        if (reloadLeft > 0) tag.putInt(TAG_RELOAD, reloadLeft);
        if (shotsUsed > 0) tag.putInt(TAG_SHOTS_USED, shotsUsed);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains(TAG_ARMING)) {
            SailorArming.byId(tag.getString(TAG_ARMING)).ifPresent(a -> entityData.set(DATA_ARMING, a.code()));
            // the saved hands came with the save; equip() replaces them only if the arming says otherwise
            equipped = SailorArming.ofWeapon(getMainHandItem()) == effectiveArming() ? effectiveArming() : null;
        }
        if (tag.contains(TAG_LOOK)) entityData.set(DATA_LOOK, (byte) SailorLooks.clamp(tag.getInt(TAG_LOOK)));
        defendGrudge = tag.hasUUID(TAG_DEFEND) ? tag.getUUID(TAG_DEFEND) : null;
        defendGrudgeUntil = tag.getLong(TAG_DEFEND_UNTIL);
        reloadLeft = tag.getInt(TAG_RELOAD);
        shotsUsed = tag.getInt(TAG_SHOTS_USED);
    }
}
