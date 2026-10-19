package com.richardsenger.piratesnships.mob.pirate;

import com.richardsenger.piratesnships.combat.content.CombatContent;
import com.richardsenger.piratesnships.combat.firearms.FirearmContent;
import com.richardsenger.piratesnships.core.gametest.ConfigOverrides;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.mob.MobContent;
import com.richardsenger.piratesnships.mob.MobTestSupport;
import com.richardsenger.piratesnships.mob.entity.Pirate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * MOB4: pirate kinds in a real server. Tests whose pirates pick targets run in their own batch. Yaw -90 faces +X.
 */
public final class PirateKindGameTests {

    private PirateKindGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(PirateKindGameTests.class);
    }

    private static void floor(GameTestHelper h, int size) {
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        }
    }

    private static Pirate pirate(GameTestHelper h, PirateKind kind, int x, int z) {
        Pirate p = h.spawn(MobContent.PIRATE.get(), new BlockPos(x, 1, z));
        p.setPirateKind(kind);
        p.setYRot(-90);
        p.setYHeadRot(-90);
        p.yBodyRot = -90;
        return p;
    }

    private static void assertGear(GameTestHelper h, Pirate p, PirateKind kind) {
        h.assertValueEqual(p.pirateKind(), kind, "kind");
        h.assertValueEqual((int) p.getMaxHealth(), PirateKindConfig.health(kind).get(), kind + " max health");
        var main = switch (kind.weapon()) {
            case CUTLASS, PISTOL -> CombatContent.CUTLASS.get();
            case SABER -> CombatContent.SABER.get();
            case MUSKET -> CombatContent.MUSKET.get();
        };
        h.assertTrue(p.getMainHandItem().is(main), kind + " holds " + p.getMainHandItem());
        if (kind == PirateKind.PISTOLEER) h.assertTrue(p.getOffhandItem().is(CombatContent.PISTOL.get()), "pistol in the off hand");
    }

    /** A pirate spawned without finalizeSpawn (as tests and old saves are) has a kind, its gear and health within a tick. */
    @ModGameTest(template = GameTestTemplates.EMPTY_9)
    public static void aSpawnedPirateHasAKindWithinATick(GameTestHelper h) {
        floor(h, 9);
        List<Pirate> pirates = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Pirate p = h.spawnWithNoFreeWill(MobContent.PIRATE.get(), 1 + 2 * i, 1, 4);
            h.assertTrue(!p.hasPirateKind(), "rolled before its first tick");
            pirates.add(p);
        }
        h.runAfterDelay(1, () -> {
            for (Pirate p : pirates) {
                h.assertTrue(p.hasPirateKind(), "no kind after a tick");
                assertGear(h, p, p.pirateKind());
                h.assertValueEqual(p.getHealth(), p.getMaxHealth(), "healed to full on the roll");
            }
            h.succeed();
        });
    }

    /** The kind is saved as {@code pirates_n_ships:kind}; a loaded pirate keeps it, its health and its hands. */
    @ModGameTest(template = GameTestTemplates.EMPTY_9)
    public static void theKindSurvivesSaveAndLoad(GameTestHelper h) {
        floor(h, 9);
        Pirate bosun = h.spawnWithNoFreeWill(MobContent.PIRATE.get(), 2, 1, 2);
        bosun.setPirateKind(PirateKind.BOSUN);
        bosun.setHealth(17f);
        CompoundTag tag = bosun.saveWithoutId(new CompoundTag());
        h.assertValueEqual(tag.getString(PirateKind.TAG), "bosun", "saved kind");
        Pirate loaded = MobContent.PIRATE.get().create(h.getLevel());
        h.assertTrue(loaded != null, "no pirate created");
        loaded.load(tag);
        h.assertValueEqual(loaded.pirateKind(), PirateKind.BOSUN, "loaded kind");
        h.assertValueEqual((int) loaded.getMaxHealth(), 30, "loaded max health");
        h.assertValueEqual(loaded.getHealth(), 17f, "loaded health (no heal on load)");
        h.assertTrue(loaded.getMainHandItem().is(CombatContent.SABER.get()), "loaded saber");
        // a spawn egg's entity data is merged into the new pirate's own save (EntityType#updateCustomEntityTag): a
        // kind there without the applied marker makes a fresh pirate of that kind
        Pirate egg = MobContent.PIRATE.get().create(h.getLevel());
        CompoundTag eggTag = egg.saveWithoutId(new CompoundTag());
        eggTag.putString(PirateKind.TAG, "musketeer");
        egg.load(eggTag);
        h.assertValueEqual(egg.pirateKind(), PirateKind.MUSKETEER, "preset kind");
        h.assertTrue(egg.getMainHandItem().is(CombatContent.MUSKET.get()) && FirearmContent.isLoaded(egg.getMainHandItem()), "preset musket");
        h.succeed();
    }

    /** {@code mobs.pirate.kinds.enabled} off: every new pirate is a cutthroat. */
    @ModGameTest(template = GameTestTemplates.EMPTY_9, batch = "pirates_n_ships_config_mob_pirate_kinds")
    public static void kindsOffMakesEveryPirateACutthroat(GameTestHelper h) {
        ConfigOverrides.during(h, PirateKindConfig.ENABLED, false);
        floor(h, 9);
        List<Pirate> pirates = new ArrayList<>();
        for (int i = 0; i < 8; i++) pirates.add(h.spawnWithNoFreeWill(MobContent.PIRATE.get(), 1 + i % 7, 1, 1 + i / 7 * 3));
        for (int i = 0; i < 20; i++) h.assertValueEqual(pirates.getFirst().rollPirateKind(), PirateKind.CUTTHROAT, "rolled with kinds off");
        h.runAfterDelay(1, () -> {
            for (Pirate p : pirates) h.assertValueEqual(p.pirateKind(), PirateKind.CUTTHROAT, "kind with kinds off");
            h.succeed();
        });
    }

    /** A musketeer shoots at a player 10 blocks away, the navy soldier's way. */
    @ModGameTest(template = GameTestTemplates.EMPTY_24, timeoutTicks = 200, batch = "pirates_n_ships_mob_pirate_musketeer")
    public static void aMusketeerShootsAtTenBlocks(GameTestHelper h) {
        floor(h, 24);
        Pirate musketeer = pirate(h, PirateKind.MUSKETEER, 2, 12);
        Player player = MobTestSupport.playerInLevel(h, new Vec3(12.5, 1, 12.5), 90);
        h.succeedWhen(() -> {
            h.assertTrue(musketeer.getTarget() == player, "musketeer does not target the player");
            h.assertTrue(musketeer.shotsFired() > 0, "musketeer has not fired");
            h.assertValueEqual(musketeer.pistolShotsFired(), 0, "pistol shots");
        });
    }

    /** A pistoleer 8 blocks from a player fires its pistol once, then closes in with the cutlass. */
    @ModGameTest(template = GameTestTemplates.EMPTY_24, timeoutTicks = 300, batch = "pirates_n_ships_mob_pirate_pistoleer")
    public static void aPistoleerFiresOnceThenClosesToMelee(GameTestHelper h) {
        floor(h, 24);
        Pirate pistoleer = pirate(h, PirateKind.PISTOLEER, 4, 12);
        Player player = MobTestSupport.playerInLevel(h, new Vec3(12.5, 1, 12.5), 90);
        // the test watches the pirate, not the player's death (an invulnerable player is no target)
        var maxHealth = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (maxHealth != null) maxHealth.setBaseValue(400);
        player.setHealth(400);
        int[] closeWithOneShot = {0};
        h.onEachTick(() -> {
            if (pistoleer.pistolShotsFired() == 1 && pistoleer.distanceTo(player) < 3.0) closeWithOneShot[0]++;
        });
        h.succeedWhen(() -> {
            h.assertTrue(pistoleer.getTarget() == player, "pistoleer does not target the player");
            h.assertTrue(closeWithOneShot[0] > 0, "not in melee after one shot (shots " + pistoleer.pistolShotsFired()
                    + ", distance " + pistoleer.distanceTo(player) + ")");
            h.assertTrue(pistoleer.getMainHandItem().is(CombatContent.CUTLASS.get()), "cutlass in hand");
        });
    }

    /** A bosun has 30 health and a saber, and duels with the bosun's skill. */
    @ModGameTest(template = GameTestTemplates.EMPTY_9)
    public static void aBosunHas30HealthAndTheSaber(GameTestHelper h) {
        floor(h, 9);
        Pirate bosun = h.spawnWithNoFreeWill(MobContent.PIRATE.get(), 4, 1, 4);
        bosun.setPirateKind(PirateKind.BOSUN);
        h.assertValueEqual(bosun.getMaxHealth(), 30f, "max health");
        h.assertValueEqual(bosun.getHealth(), 30f, "health");
        h.assertTrue(bosun.getMainHandItem().is(CombatContent.SABER.get()), "saber");
        h.assertValueEqual(bosun.duelistSkill(), PirateKindConfig.BOSUN_SKILL.get(), "skill");
        h.assertTrue(!bosun.isLeftHanded(), "the bosun's hook is on the left");
        Pirate deckhand = h.spawnWithNoFreeWill(MobContent.PIRATE.get(), 2, 1, 2);
        deckhand.setPirateKind(PirateKind.DECKHAND);
        h.assertValueEqual(deckhand.getMaxHealth(), 20f, "deckhand max health");
        h.assertValueEqual(deckhand.duelistSkill(), PirateKindConfig.DECKHAND_SKILL.get(), "deckhand skill");
        h.succeed();
    }

    /** {@code /pirates mob spawn pirate bosun 2} spawns two bosuns; {@code spawn pirate} still spawns one pirate. */
    @ModGameTest(template = GameTestTemplates.EMPTY_9, batch = "pirates_n_ships_mob_pirate_command")
    public static void theSpawnCommandTakesAKind(GameTestHelper h) {
        floor(h, 9);
        run(h, "pirates mob spawn pirate bosun 2");
        run(h, "pirates mob spawn pirate");
        h.runAfterDelay(1, () -> {
            List<Pirate> all = h.getEntities(MobContent.PIRATE.get());
            h.assertValueEqual(all.size(), 3, "pirates spawned");
            h.assertValueEqual((int) all.stream().filter(p -> p.pirateKind() == PirateKind.BOSUN).count() >= 2, true, "bosuns");
            for (Pirate p : all) {
                h.assertTrue(p.hasPirateKind(), "kind rolled");
                p.discard();
            }
            h.succeed();
        });
    }

    private static void run(GameTestHelper h, String command) {
        Vec3 pos = h.absoluteVec(new Vec3(4.5, 1, 4.5));
        CommandSourceStack source = h.getLevel().getServer().createCommandSourceStack()
                .withLevel(h.getLevel()).withPosition(pos).withPermission(4).withSuppressedOutput();
        h.getLevel().getServer().getCommands().performPrefixedCommand(source, command);
    }
}
