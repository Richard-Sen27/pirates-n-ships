package com.richardsenger.piratesnships.mob.sailor;

import com.richardsenger.piratesnships.combat.content.CombatContent;
import com.richardsenger.piratesnships.core.gametest.ConfigOverrides;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.mob.MobCommands;
import com.richardsenger.piratesnships.mob.MobContent;
import com.richardsenger.piratesnships.mob.MobTestSupport;
import com.richardsenger.piratesnships.mob.entity.Pirate;
import com.richardsenger.piratesnships.mob.entity.Sailor;
import com.richardsenger.piratesnships.mob.village.VillageResident;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.List;

/**
 * Armed sailors in a real server (MOB5, docs/design.md §9): the arming and look rolls and their save, the defence of the
 * people around them against pirates and monsters, the civilian stance towards a player standing by, the unarmed flight,
 * the musket and the {@code mobs.sailors.arms_enabled} toggle. Tests whose mobs pick targets run in their own batch.
 */
public final class SailorArmingGameTests {

    private static final String BATCH = "pirates_n_ships_sailor_arming_";
    private static final String CONFIG_BATCH = "pirates_n_ships_config_sailor_arming_";

    private SailorArmingGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(SailorArmingGameTests.class);
    }

    // ------------------------------------------------------------------ helpers

    private static void floor(GameTestHelper h, int size) {
        for (int x = 0; x < size; x++) for (int z = 0; z < size; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
    }

    private static Sailor sailor(GameTestHelper h, int x, int z, SailorArming arming) {
        Sailor s = h.spawn(MobContent.SAILOR.get(), new BlockPos(x, 1, z));
        s.setArming(arming);
        s.setLook(0);
        return s;
    }

    private static Pirate standingPirate(GameTestHelper h, int x, int z) {
        return h.spawnWithNoFreeWill(MobContent.PIRATE.get(), new BlockPos(x, 1, z));
    }

    private static void hit(GameTestHelper h, LivingEntity victim, LivingEntity attacker) {
        victim.hurt(h.getLevel().damageSources().mobAttack(attacker), 1.0f);
    }

    // ------------------------------------------------------------------ rolls and saving

    /**
     * A sailor spawned through {@code finalizeSpawn} (the command) with {@code armed_fraction} 1 is armed with its weapon
     * in hand and wears a look; both survive an NBT round trip. A sailor spawned without it (a test's spawn) is rolled
     * on its first tick: unarmed, with a look.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_9, batch = BATCH + "roll")
    public static void armingAndLookAreRolledAndSaved(GameTestHelper h) {
        ConfigOverrides.during(h, SailorConfig.ARMED_FRACTION, 1.0);
        floor(h, 9);
        MobCommands.spawn(h.getLevel(), MobContent.SAILOR.get(), h.absoluteVec(new Vec3(2.5, 1, 2.5)), 1);
        Sailor plain = h.spawnWithNoFreeWill(MobContent.SAILOR.get(), new BlockPos(6, 1, 6));
        h.assertTrue(plain.arming() == null, "a test spawn is not rolled before its first tick");
        h.runAfterDelay(1, () -> {
            h.assertValueEqual(plain.arming(), SailorArming.UNARMED, "lazy roll arming");
            h.assertTrue(plain.look() >= 0 && plain.look() < SailorLooks.COUNT, "lazy roll look " + plain.look());
            List<Sailor> spawned = h.getLevel().getEntitiesOfClass(Sailor.class, new net.minecraft.world.phys.AABB(h.absolutePos(new BlockPos(2, 1, 2))).inflate(1));
            h.assertValueEqual(spawned.size(), 1, "the spawned sailor");
            Sailor s = spawned.get(0);
            SailorArming a = s.arming();
            h.assertTrue(a != null && a.armed(), "armed by armed_fraction 1: " + a);
            h.assertTrue(SailorArming.ofWeapon(s.getMainHandItem()) == a, "weapon in hand " + s.getMainHandItem());
            h.assertTrue(s.look() >= 0, "a look");
            CompoundTag tag = new CompoundTag();
            s.saveWithoutId(tag);
            Sailor copy = MobContent.SAILOR.get().create(h.getLevel());
            copy.load(tag);
            h.assertValueEqual(copy.arming(), a, "arming after a round trip");
            h.assertValueEqual(copy.look(), s.look(), "look after a round trip");
            h.assertTrue(SailorArming.ofWeapon(copy.getMainHandItem()) == a, "weapon after a round trip " + copy.getMainHandItem());
            copy.discard();
            s.discard();
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ defence

    /** A pirate hits a villager next to an armed sailor: the sailor takes the pirate on. */
    @ModGameTest(template = GameTestTemplates.EMPTY_24, timeoutTicks = 100, batch = BATCH + "villager")
    public static void armedSailorDefendsAVillagerFromAPirate(GameTestHelper h) {
        floor(h, 24);
        Sailor guard = sailor(h, 4, 12, SailorArming.CUTLASS);
        VillageResident villager = h.spawnWithNoFreeWill(MobContent.VILLAGER.get(), new BlockPos(9, 1, 12));
        Pirate pirate = standingPirate(h, 11, 12);
        hit(h, villager, pirate);
        h.succeedWhen(() -> h.assertTrue(guard.getTarget() == pirate, "the sailor does not defend the villager: " + guard.getTarget()));
    }

    /** A pirate hits an unarmed sailor next to an armed one: the armed sailor takes the pirate on. */
    @ModGameTest(template = GameTestTemplates.EMPTY_24, timeoutTicks = 100, batch = BATCH + "sailor")
    public static void armedSailorDefendsAnotherSailor(GameTestHelper h) {
        floor(h, 24);
        Sailor guard = sailor(h, 4, 12, SailorArming.CUTLASS);
        Sailor mate = h.spawnWithNoFreeWill(MobContent.SAILOR.get(), new BlockPos(9, 1, 12));
        Pirate pirate = standingPirate(h, 11, 12);
        hit(h, mate, pirate);
        h.succeedWhen(() -> h.assertTrue(guard.getTarget() == pirate, "the sailor does not defend its mate: " + guard.getTarget()));
    }

    /** A zombie hunting the mod's people comes within range: the armed sailor fights it instead of running. */
    @ModGameTest(template = GameTestTemplates.EMPTY_24, timeoutTicks = 120, batch = BATCH + "zombie")
    public static void armedSailorFightsAZombie(GameTestHelper h) {
        floor(h, 24);
        Sailor guard = sailor(h, 4, 12, SailorArming.CUTLASS);
        Zombie zombie = h.spawn(EntityType.ZOMBIE, new BlockPos(12, 1, 12));
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        h.succeedWhen(() -> {
            h.assertTrue(guard.getTarget() == zombie, "the sailor does not fight the zombie: " + guard.getTarget());
            h.assertTrue(guard.getHealth() < guard.getMaxHealth() || zombie.getHealth() < zombie.getMaxHealth() || guard.distanceTo(zombie) < 3,
                    "they have not closed in");
        });
    }

    /** A player standing by, who did nothing, is left alone; a player who hits the sailor is fought. */
    @ModGameTest(template = GameTestTemplates.EMPTY_24, timeoutTicks = 200, batch = BATCH + "player")
    public static void armedSailorIgnoresAPlayerStandingBy(GameTestHelper h) {
        floor(h, 24);
        Sailor guard = sailor(h, 4, 12, SailorArming.CUTLASS);
        Player player = MobTestSupport.playerInLevel(h, new Vec3(7.5, 1, 12.5), 90);
        h.runAfterDelay(60, () -> {
            h.assertTrue(guard.getTarget() == null, "the sailor targets an innocent player");
            h.assertTrue(player.getHealth() >= player.getMaxHealth(), "the innocent player was hurt");
            guard.hurt(h.getLevel().damageSources().playerAttack(player), 1.0f);
            h.assertTrue(guard.getTarget() == player, "the sailor does not fight back: " + guard.getTarget());
            h.succeed();
        });
    }

    /** {@code defend_players} off: a player who hits an armed sailor is not fought. */
    @ModGameTest(template = GameTestTemplates.EMPTY_9, timeoutTicks = 60, batch = CONFIG_BATCH + "players")
    public static void defendPlayersOffLeavesPlayerAttackersAlone(GameTestHelper h) {
        ConfigOverrides.during(h, SailorConfig.DEFEND_PLAYERS, false);
        floor(h, 9);
        Sailor guard = sailor(h, 2, 4, SailorArming.CUTLASS);
        Player player = MobTestSupport.playerInLevel(h, new Vec3(5.5, 1, 4.5), 90);
        guard.hurt(h.getLevel().damageSources().playerAttack(player), 1.0f);
        h.runAfterDelay(20, () -> {
            h.assertTrue(guard.getTarget() == null, "the sailor fights a player with defend_players off");
            h.succeed();
        });
    }

    /** An unarmed sailor still runs from a pirate, as before MOB5. */
    @ModGameTest(template = GameTestTemplates.EMPTY_24, timeoutTicks = 120, batch = BATCH + "flee")
    public static void unarmedSailorStillFleesAPirate(GameTestHelper h) {
        floor(h, 24);
        Sailor sailor = sailor(h, 10, 12, SailorArming.UNARMED);
        Pirate pirate = standingPirate(h, 13, 12);
        double start = sailor.distanceTo(pirate);
        h.succeedWhen(() -> {
            h.assertTrue(sailor.getMainHandItem().isEmpty(), "an unarmed sailor holds " + sailor.getMainHandItem());
            h.assertTrue(sailor.distanceTo(pirate) > start + 2.0, "the sailor did not run: " + sailor.distanceTo(pirate));
        });
    }

    /** A sailor with a musket fires at a monster standing 10 blocks off (the soldier's test shape). */
    @ModGameTest(template = GameTestTemplates.EMPTY_24, timeoutTicks = 200, batch = BATCH + "musket")
    public static void musketSailorFiresAtAMonster(GameTestHelper h) {
        floor(h, 24);
        Sailor gunner = sailor(h, 4, 12, SailorArming.MUSKET);
        Husk dummy = h.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(14, 1, 12));
        h.succeedWhen(() -> {
            h.assertTrue(gunner.getMainHandItem().is(CombatContent.MUSKET.get()), "no musket in hand");
            h.assertTrue(gunner.getTarget() == dummy, "the sailor does not target the husk: " + gunner.getTarget());
            h.assertTrue(gunner.shotsFired() > 0, "the sailor has not fired");
        });
    }

    /** {@code arms_enabled} off: a sailor with a cutlass arming is unarmed, empty-handed, and runs from a pirate. */
    @ModGameTest(template = GameTestTemplates.EMPTY_24, timeoutTicks = 120, batch = CONFIG_BATCH + "arms")
    public static void armsDisabledMakesEverySailorUnarmed(GameTestHelper h) {
        ConfigOverrides.during(h, SailorConfig.ARMS_ENABLED, false);
        floor(h, 24);
        Sailor sailor = sailor(h, 10, 12, SailorArming.CUTLASS);
        Pirate pirate = standingPirate(h, 13, 12);
        double start = sailor.distanceTo(pirate);
        h.succeedWhen(() -> {
            h.assertValueEqual(sailor.arming(), SailorArming.CUTLASS, "the saved arming stays");
            h.assertValueEqual(sailor.effectiveArming(), SailorArming.UNARMED, "effective arming");
            h.assertTrue(sailor.getMainHandItem().isEmpty(), "holds " + sailor.getMainHandItem());
            h.assertTrue(sailor.getTarget() == null, "targets " + sailor.getTarget());
            h.assertTrue(sailor.distanceTo(pirate) > start + 2.0, "the sailor did not run: " + sailor.distanceTo(pirate));
        });
    }
}
