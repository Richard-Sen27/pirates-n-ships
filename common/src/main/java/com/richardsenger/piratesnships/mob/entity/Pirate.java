package com.richardsenger.piratesnships.mob.entity;

import com.richardsenger.piratesnships.combat.content.CombatContent;
import com.richardsenger.piratesnships.combat.firearms.FirearmContent;
import com.richardsenger.piratesnships.combat.firearms.FirearmKind;
import com.richardsenger.piratesnships.combat.firearms.FirearmService;
import com.richardsenger.piratesnships.combat.firearms.FirearmsConfig;
import com.richardsenger.piratesnships.combat.melee.npc.DuelistSkill;
import com.richardsenger.piratesnships.mob.MobConfig;
import com.richardsenger.piratesnships.mob.MobKind;
import com.richardsenger.piratesnships.mob.MusketAction;
import com.richardsenger.piratesnships.mob.ai.DuelistAttackGoal;
import com.richardsenger.piratesnships.mob.ai.GatedGoal;
import com.richardsenger.piratesnships.mob.ai.Musketeer;
import com.richardsenger.piratesnships.mob.ai.MusketeerGoal;
import com.richardsenger.piratesnships.mob.ai.PistoleerGoal;
import com.richardsenger.piratesnships.mob.ai.VanillaSwordGoal;
import com.richardsenger.piratesnships.mob.pirate.PirateKind;
import com.richardsenger.piratesnships.mob.pirate.PirateKindConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * Pirate (docs/design.md §9): hostile to players ({@code mobs.pirates_hostile}) and to the navy. Killing a pirate is
 * no crime. Since MOB4 a pirate has a {@link PirateKind} (synced, saved as {@value PirateKind#TAG}): rolled by the
 * weights of {@code mobs.pirate.kinds} in {@link #finalizeSpawn} for every spawn type, or on its first server tick if
 * nothing set it (a test, an old save, a summon with NBT); a command or spawn egg NBT may preset it. The kind gives:
 * <ul>
 *   <li>the weapon ({@link #equipFor}): the cutlass kinds and the bosun's saber duel through {@link DuelistAttackGoal}
 *       (vanilla melee while skill-based combat is off) with the kind's skill; the musketeer fights like a navy soldier
 *       ({@link MusketeerGoal}, ammunition {@code mobs.pirate.kinds.infinite_ammo}); the pistoleer carries a cutlass
 *       and, in the off hand, a pistol it fires from range ({@link PistoleerGoal}) and reloads once;</li>
 *   <li>max health (the {@code MAX_HEALTH} base, {@code <kind>_health}), healed to full when the kind is set;</li>
 *   <li>a weapon drop ({@link #dropCustomDeathLoot}) and the look (client {@code PirateModel}).</li>
 * </ul>
 * The pirate captain ({@code mob.captain.PirateCaptain}) extends this class and has no kind ({@link #hasKinds}).
 */
public class Pirate extends SeafarerMob implements Musketeer, PistoleerGoal.Pistoleer {

    private static final String TAG_RELOAD = "pirates_n_ships:reload";
    private static final String TAG_SHOTS_USED = "pirates_n_ships:shots_used";
    private static final String TAG_PISTOL_RELOAD = "pirates_n_ships:pistol_reload";
    private static final String TAG_PISTOL_RELOADS = "pirates_n_ships:pistol_reloads";
    /** Written beside the kind once it was applied (gear, health): a kind without it is a preset (spawn egg, summon NBT). */
    private static final String TAG_KIND_APPLIED = "pirates_n_ships:kind_applied";
    /** Reloads a pistoleer has after its first shot. */
    public static final int PISTOL_RELOADS = 1;

    private static final RawAnimation MUSKET_AIM = RawAnimation.begin().thenPlayAndHold(NavySoldier.ANIM_AIM);
    private static final RawAnimation MUSKET_RELOAD = RawAnimation.begin().thenPlay(NavySoldier.ANIM_RELOAD);
    private static final RawAnimation MUSKET_SHOVE = RawAnimation.begin().thenPlay(NavySoldier.ANIM_SHOVE);
    private static final int MUSKET_TRANSITION_TICKS = 4;

    /** The kind's ordinal; -1 until rolled. */
    private static final EntityDataAccessor<Byte> DATA_KIND = SynchedEntityData.defineId(Pirate.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_MUSKET = SynchedEntityData.defineId(Pirate.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_PISTOL_AIM = SynchedEntityData.defineId(Pirate.class, EntityDataSerializers.BOOLEAN);

    // musketeer
    private int reloadLeft;
    private int reloadTotal = MusketAction.RELOAD_ANIMATION_TICKS;
    private int shotsUsed;
    private int shotsFired;
    private int shoveLeft;
    private boolean musketAiming;
    private MusketAction heldAction = MusketAction.NONE;
    // pistoleer
    private int pistolReloadLeft;
    private int pistolReloadsLeft = PISTOL_RELOADS;
    private int pistolShotsFired;

    public Pirate(EntityType<? extends Pirate> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return humanoid(24.0, 0.3, 3.0);
    }

    @Override
    public MobKind kind() {
        return MobKind.PIRATE;
    }

    /** Whether this pirate comes in kinds (not the captain, who has his own look and skill). */
    public boolean hasKinds() {
        return kind() == MobKind.PIRATE;
    }

    // --- kind -------------------------------------------------------------------------------------------------------

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_KIND, (byte) -1);
        builder.define(DATA_MUSKET, MusketAction.pack(MusketAction.NONE, MusketAction.RELOAD_ANIMATION_TICKS));
        builder.define(DATA_PISTOL_AIM, false);
    }

    /** Whether the kind has been rolled or set (always false for the captain). */
    public boolean hasPirateKind() {
        return PirateKind.byOrdinal(entityData.get(DATA_KIND)) != null;
    }

    /** The kind (synced); a pirate not rolled yet, and the captain, count as cutthroats. */
    public PirateKind pirateKind() {
        PirateKind k = PirateKind.byOrdinal(entityData.get(DATA_KIND));
        return k != null ? k : PirateKind.CUTTHROAT;
    }

    /**
     * Makes this pirate a {@code kind}: its weapon in hand (and the pistoleer's pistol in the off hand), loaded, the
     * kind's max health, healed to full, ammunition reset. Ignored on the captain.
     */
    public void setPirateKind(PirateKind kind) {
        if (!hasKinds()) return;
        entityData.set(DATA_KIND, (byte) kind.ordinal());
        if (level().isClientSide) return;
        applyHealth(kind);
        setHealth(getMaxHealth());
        equipFor(kind);
        reloadLeft = 0;
        shotsUsed = 0;
        pistolReloadLeft = 0;
        pistolReloadsLeft = PISTOL_RELOADS;
    }

    /** Rolls a kind by the config ({@code mobs.pirate.kinds}); a cutthroat while kinds are off. */
    public PirateKind rollPirateKind() {
        PirateKind kind = PirateKind.roll(getRandom()::nextDouble, PirateKindConfig.weights(), PirateKindConfig.ENABLED.get());
        setPirateKind(kind);
        return kind;
    }

    private void applyHealth(PirateKind kind) {
        AttributeInstance max = getAttribute(Attributes.MAX_HEALTH);
        if (max != null) max.setBaseValue(PirateKindConfig.health(kind).get());
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType,
                                                  @Nullable SpawnGroupData groupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, spawnType, groupData);
        if (hasKinds() && !hasPirateKind()) rollPirateKind();
        return data;
    }

    /** The lazy roll: a pirate that reached the world without {@link #finalizeSpawn} gets its kind on its first tick. */
    @Override
    public void tick() {
        if (!level().isClientSide && hasKinds() && !hasPirateKind()) rollPirateKind();
        super.tick();
    }

    @Override
    protected void equip() {
        setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CombatContent.CUTLASS.get()));
    }

    /** Puts {@code kind}'s weapons in hand. */
    protected void equipFor(PirateKind kind) {
        Item main = switch (kind.weapon()) {
            case CUTLASS, PISTOL -> CombatContent.CUTLASS.get();
            case SABER -> CombatContent.SABER.get();
            case MUSKET -> CombatContent.MUSKET.get();
        };
        ItemStack stack = new ItemStack(main);
        if (kind.weapon() == PirateKind.Weapon.MUSKET) FirearmContent.setLoaded(stack, true);
        setItemInHand(InteractionHand.MAIN_HAND, stack);
        ItemStack off = ItemStack.EMPTY;
        if (kind.weapon() == PirateKind.Weapon.PISTOL) {
            off = new ItemStack(CombatContent.PISTOL.get());
            FirearmContent.setLoaded(off, true);
        }
        setItemInHand(InteractionHand.OFF_HAND, off);
    }

    /** The kinds with a fixed hand (musket drill, the pistol and the bosun's hook on the left) are right-handed. */
    @Override
    public boolean isLeftHanded() {
        if (hasKinds() && hasPirateKind() && pirateKind() != PirateKind.DECKHAND && pirateKind() != PirateKind.CUTTHROAT) return false;
        return super.isLeftHanded();
    }

    /** The kind's sword skill ({@code mobs.pirate.kinds.*_skill}, {@code mobs.pirate_skill} for cutthroats and pistoleers). */
    @Override
    public DuelistSkill duelistSkill() {
        if (!hasKinds()) return super.duelistSkill();
        DuelistSkill skill = PirateKindConfig.skill(pirateKind());
        return skill != null ? skill : MobConfig.PIRATE_SKILL.get();
    }

    private boolean usesBlade() {
        return !hasKinds() || pirateKind().usesBlade();
    }

    private boolean isKind(PirateKind kind) {
        return hasKinds() && hasPirateKind() && pirateKind() == kind;
    }

    @Override
    protected void addCombatGoals() {
        goalSelector.addGoal(1, new GatedGoal(new PistoleerGoal(this, PirateKindConfig::pistol), () -> isKind(PirateKind.PISTOLEER)));
        goalSelector.addGoal(2, new GatedGoal(new DuelistAttackGoal(this, 1.0), this::usesBlade));
        goalSelector.addGoal(2, new GatedGoal(new MusketeerGoal(this, 0.9), () -> isKind(PirateKind.MUSKETEER)));
        goalSelector.addGoal(3, new GatedGoal(new VanillaSwordGoal(this, 1.0), this::usesBlade));
    }

    // --- musketeer ----------------------------------------------------------------------------------------------

    @Override
    public boolean musketReady() {
        return reloadLeft == 0 && getMainHandItem().is(CombatContent.MUSKET.get()) && FirearmsConfig.ENABLED.get()
                && (PirateKindConfig.INFINITE_AMMO.get() || shotsUsed < MobConfig.MUSKET_SHOTS.get());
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

    /** What the musketeer does with its musket (synced). */
    public MusketAction musketAction() {
        return MusketAction.unpackAction(entityData.get(DATA_MUSKET));
    }

    public int musketReloadTicks() {
        return MusketAction.unpackReloadTicks(entityData.get(DATA_MUSKET));
    }

    /** Musket shots fired since this pirate was created or loaded (tests). */
    public int shotsFired() {
        return shotsFired;
    }

    // --- pistoleer ----------------------------------------------------------------------------------------------

    @Override
    public boolean pistolReady() {
        ItemStack gun = getOffhandItem();
        return pistolReloadLeft == 0 && gun.is(CombatContent.PISTOL.get()) && FirearmContent.isLoaded(gun) && FirearmsConfig.ENABLED.get();
    }

    @Override
    public void firePistol(int aimedTicks) {
        if (!(level() instanceof ServerLevel level) || !pistolReady()) return;
        if (FirearmService.fire(level, this, getOffhandItem(), FirearmKind.PISTOL, aimedTicks) == FirearmService.Shot.FIRED) {
            pistolShotsFired++;
            if (pistolReloadsLeft > 0) {
                pistolReloadsLeft--;
                pistolReloadLeft = PirateKindConfig.PISTOL_RELOAD_TICKS.get();
            }
        }
    }

    @Override
    public void setPistolAiming(boolean aiming) {
        entityData.set(DATA_PISTOL_AIM, aiming);
    }

    /** The pistoleer holds the pistol on a target (synced; the client raises the off arm). */
    public boolean isPistolAiming() {
        return entityData.get(DATA_PISTOL_AIM);
    }

    /** Pistol shots fired since this pirate was created or loaded (tests). */
    public int pistolShotsFired() {
        return pistolShotsFired;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (reloadLeft > 0 && --reloadLeft == 0) {
            ItemStack gun = getMainHandItem();
            if (gun.is(CombatContent.MUSKET.get())) FirearmContent.setLoaded(gun, true);
        }
        if (pistolReloadLeft > 0 && --pistolReloadLeft == 0) {
            ItemStack gun = getOffhandItem();
            if (gun.is(CombatContent.PISTOL.get())) FirearmContent.setLoaded(gun, true);
        }
        if (shoveLeft > 0) shoveLeft--;
        if (isKind(PirateKind.MUSKETEER)) {
            MusketAction action = MusketAction.choose(shoveLeft > 0, reloadLeft > 0, musketAiming);
            entityData.set(DATA_MUSKET, MusketAction.pack(action, reloadTotal));
        }
    }

    // --- loot ---------------------------------------------------------------------------------------------------

    /** MOB4: the musketeer's musket, the pistoleer's pistol or the bosun's saber, at its config chance, on a player kill. */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        if (!hasKinds() || !MobConfig.DROPS.get() || !recentlyHit) return;
        PirateKind kind = pirateKind();
        double chance = PirateKindConfig.weaponDropChance(kind);
        if (chance <= 0 || getRandom().nextDouble() >= chance) return;
        Item weapon = switch (kind.weapon()) {
            case MUSKET -> CombatContent.MUSKET.get();
            case PISTOL -> CombatContent.PISTOL.get();
            case SABER -> CombatContent.SABER.get();
            case CUTLASS -> null;
        };
        if (weapon != null) spawnAtLocation(new ItemStack(weapon));
    }

    // --- animation (client) -------------------------------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        super.registerControllers(controllers);
        if (!hasKinds()) return;
        controllers.add(new AnimationController<>(this, NavySoldier.CONTROLLER_MUSKET, MUSKET_TRANSITION_TICKS, this::musketState)
                .setAnimationSpeedHandler(s -> heldAction == MusketAction.RELOAD ? MusketAction.reloadSpeed(musketReloadTicks()) : 1.0));
        controllers.add(new AnimationController<>(this, NavySoldier.CONTROLLER_SHOVE, 2, this::shoveState));
    }

    private PlayState musketState(AnimationState<Pirate> state) {
        heldAction = MusketAction.held(musketAction(), heldAction);
        return switch (heldAction) {
            case AIM -> state.setAndContinue(MUSKET_AIM);
            case RELOAD -> state.setAndContinue(MUSKET_RELOAD);
            default -> {
                state.resetCurrentAnimation();
                yield PlayState.STOP;
            }
        };
    }

    private PlayState shoveState(AnimationState<Pirate> state) {
        if (musketAction() == MusketAction.SHOVE) return state.setAndContinue(MUSKET_SHOVE);
        state.resetCurrentAnimation();
        return PlayState.STOP;
    }

    // --- sounds, persistence ------------------------------------------------------------------------------------

    @Override
    protected SoundEvent ambientSound() {
        return SoundEvents.PILLAGER_AMBIENT;
    }

    @Override
    protected SoundEvent hurtSound() {
        return SoundEvents.PILLAGER_HURT;
    }

    @Override
    protected SoundEvent deathSound() {
        return SoundEvents.PILLAGER_DEATH;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (hasKinds() && hasPirateKind()) {
            tag.putString(PirateKind.TAG, pirateKind().id());
            tag.putBoolean(TAG_KIND_APPLIED, true);
        }
        if (reloadLeft > 0) tag.putInt(TAG_RELOAD, reloadLeft);
        if (shotsUsed > 0) tag.putInt(TAG_SHOTS_USED, shotsUsed);
        if (pistolReloadLeft > 0) tag.putInt(TAG_PISTOL_RELOAD, pistolReloadLeft);
        tag.putInt(TAG_PISTOL_RELOADS, pistolReloadsLeft);
    }

    /** A saved kind is restored with the saved hands and health (no re-equip, no heal). */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        reloadLeft = tag.getInt(TAG_RELOAD);
        shotsUsed = tag.getInt(TAG_SHOTS_USED);
        pistolReloadLeft = tag.getInt(TAG_PISTOL_RELOAD);
        pistolReloadsLeft = tag.contains(TAG_PISTOL_RELOADS) ? tag.getInt(TAG_PISTOL_RELOADS) : PISTOL_RELOADS;
        if (!hasKinds() || !tag.contains(PirateKind.TAG)) return;
        PirateKind.byId(tag.getString(PirateKind.TAG)).ifPresent(kind -> {
            if (hasPirateKind()) return;
            entityData.set(DATA_KIND, (byte) kind.ordinal());
            boolean fresh = !tag.getBoolean(TAG_KIND_APPLIED); // spawn egg / summon NBT: a new pirate of that kind
            if (fresh && !level().isClientSide) {
                setPirateKind(kind);
            } else {
                applyHealth(kind);
            }
        });
    }
}
