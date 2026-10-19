package com.richardsenger.piratesnships.mob.kraken;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.gametest.ConfigOverrides;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.hazards.HazardsConfig;
import com.richardsenger.piratesnships.mob.MobConfig;
import com.richardsenger.piratesnships.sailing.force.SailTrim;
import com.richardsenger.piratesnships.sailing.ship.SailingGameTestsShips;
import com.richardsenger.piratesnships.sailing.ship.SailingGameTestsShips.Fixture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * GameTests of the elder kraken and of where krakens appear (KRK2, docs/design.md §12), in the 40×40 sailing basin
 * ({@link SailingGameTestsShips#basin}: water from y 2 to 7). Each test has its own batch; config tests run in
 * {@code pirates_n_ships_config_elder_kraken_*} batches.
 */
public final class ElderKrakenGameTests {

    private static final String BATCH = "pirates_n_ships_elder_kraken_";
    private static final String CONFIG_BATCH = "pirates_n_ships_config_elder_kraken_";
    /** The elder's start next to the target ship's starboard side, on the basin floor (its half width is 3.85). */
    private static final Vec3 ELDER_BY_SHIP = new Vec3(33.5, 2.1, 19.5);

    private ElderKrakenGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(ElderKrakenGameTests.class);
    }

    private static void noMastStrikes(GameTestHelper h) {
        GameRules.BooleanValue rule = h.getLevel().getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        boolean before = rule.get();
        rule.set(false, h.getLevel().getServer());
        KrakenTestSupport.onEnd(h, () -> rule.set(before, h.getLevel().getServer()));
    }

    // ------------------------------------------------------------------ the elder

    /**
     * An elder has 900 health, armour 12, scale 2.2 (a 7.7-block body, hit boxes and arms grown with it), and grips a
     * hull with more than the kraken's four tentacles, never more than six; each grip pulls with the elder's force
     * through {@link KrakenShipForces}: twice the kraken's grip force on a ship up to 2.5 times the kraken's mass cap.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_40, timeoutTicks = 260, batch = CONFIG_BATCH + "grips")
    public static void anElderIsHugeAndGripsWithSixArmsHarder(GameTestHelper h) {
        noMastStrikes(h);
        SailingGameTestsShips.basin(h, true);
        Fixture ship = SailingGameTestsShips.assemble(h, SailingGameTestsShips.squareHull(h, 22, 17, SailTrim.FURLED));
        Kraken[] elder = new Kraken[1];
        int[] maxGrips = {0};
        double[] maxForce = {0};
        h.runAfterDelay(10, () -> {
            Kraken e = KrakenTestSupport.kraken(h, ELDER_BY_SHIP, KrakenVariant.ELDER);
            elder[0] = e;
            h.assertTrue(e.variant() == KrakenVariant.ELDER, "not an elder");
            h.assertTrue(e.getMaxHealth() == 900f && e.getHealth() == 900f, "health " + e.getHealth() + "/" + e.getMaxHealth());
            h.assertTrue(e.getArmorValue() == 12, "armour " + e.getArmorValue());
            h.assertTrue(Math.abs(e.getScale() - 2.2f) < 1e-4, "scale " + e.getScale());
            h.assertTrue(e.getLootTable().equals(KrakenContent.ELDER_LOOT), "loot table " + e.getLootTable());
            h.assertTrue(e.getDisplayName().getString().contains("Elder"), "name " + e.getDisplayName().getString());
        });
        h.runAfterDelay(14, () -> {
            Kraken e = elder[0];
            h.assertTrue(Math.abs(e.getBbWidth() - 3.5 * 2.2) < 0.01, "hit box width " + e.getBbWidth());
            KrakenPart eye = e.part(KrakenPart.EYE_LEFT), arm = e.part(0);
            h.assertTrue(eye != null && Math.abs(eye.getBbWidth() - 0.6 * 2.2) < 0.01, "eye hit box " + (eye == null ? null : eye.getBbWidth()));
            h.assertTrue(arm != null && Math.abs(arm.getBbHeight() - 2.5 * 2.2) < 0.01, "arm hit box " + (arm == null ? null : arm.getBbHeight()));
            double ring = Math.hypot(e.anchor(0).x - e.getX(), e.anchor(0).z - e.getZ());
            h.assertTrue(Math.abs(ring - Kraken.ANCHOR_RING * 2.2) < 1e-3, "anchor ring " + ring);
        });
        h.onEachTick(() -> {
            Kraken e = elder[0];
            if (e == null) return;
            maxGrips[0] = Math.max(maxGrips[0], e.gripping());
            for (KrakenShipForces.PointForce f : KrakenShipForces.forces(h.getLevel(), e.getUUID())) {
                maxForce[0] = Math.max(maxForce[0], f.localForce().length());
            }
        });
        h.runAfterDelay(240, () -> {
            Kraken e = elder[0];
            KrakenStats es = e.stats(), ks = KrakenConfig.stats(KrakenVariant.KRAKEN);
            double mass = ship.ship().mass();
            double side = Math.sqrt(1 + Math.pow(KrakenConfig.GRIP_SIDE_FRACTION.get(), 2));
            double expected = KrakenRules.gripNewtons(es.gripForce(), mass, es.massCap()) * side;
            double kraken = KrakenRules.gripNewtons(ks.gripForce(), mass, ks.massCap()) * side;
            Constants.LOG.info("[elder kraken test] mass {}, state {}, grips max {}, force max {} (elder {}, kraken {})",
                    mass, e.state(), maxGrips[0], maxForce[0], expected, kraken);
            h.assertTrue(maxGrips[0] > ks.maxGrips(), "the elder gripped with only " + maxGrips[0] + " tentacles");
            h.assertTrue(maxGrips[0] <= es.maxGrips(), "more grips than the elder's max_grips: " + maxGrips[0]);
            h.assertTrue(Math.abs(maxForce[0] - expected) < 1e-3 * expected, "grip force " + maxForce[0] + ", expected " + expected);
            h.assertTrue(maxForce[0] > 1.9 * kraken, "the elder's grip " + maxForce[0] + " is not twice the kraken's " + kraken);
            h.succeed();
        });
    }

    /** {@code /pirates mob spawn kraken elder} places an elder at full health. */
    @ModGameTest(template = GameTestTemplates.EMPTY_40, timeoutTicks = 40, batch = BATCH + "command")
    public static void theCommandSpawnsAnElder(GameTestHelper h) {
        SailingGameTestsShips.basin(h, true);
        Vec3 at = h.absoluteVec(new Vec3(20.5, 2.1, 20.5));
        ServerLevel level = h.getLevel();
        CommandSourceStack source = level.getServer().createCommandSourceStack().withLevel(level).withPosition(at)
                .withPermission(2).withSuppressedOutput();
        int result;
        try {
            result = level.getServer().getCommands().getDispatcher().execute("pirates mob spawn kraken elder", source);
        } catch (CommandSyntaxException e) {
            throw new AssertionError("command failed to parse: " + e.getMessage());
        }
        List<Kraken> found = level.getEntitiesOfClass(Kraken.class, new AABB(at, at).inflate(4));
        found.forEach(k -> KrakenTestSupport.onEnd(h, k::discard));
        h.assertTrue(result == 1 && found.size() == 1, "expected one elder, command " + result + ", found " + found.size());
        Kraken e = found.get(0);
        h.assertTrue(e.variant() == KrakenVariant.ELDER && e.getHealth() == 900f, "variant " + e.variant() + ", health " + e.getHealth());
        h.succeed();
    }

    /** An elder killed in the water drops its eye, beaks and ink (its own loot table). */
    @ModGameTest(template = GameTestTemplates.EMPTY_40, timeoutTicks = 60, batch = CONFIG_BATCH + "loot")
    public static void theElderDropsItsEye(GameTestHelper h) {
        ConfigOverrides.during(h, MobConfig.DROPS, true);
        SailingGameTestsShips.basin(h, true);
        LootTable table = h.getLevel().getServer().reloadableRegistries().getLootTable(KrakenContent.ELDER_LOOT);
        h.assertTrue(table != LootTable.EMPTY, "the elder kraken loot table is not registered");
        Kraken e = KrakenTestSupport.kraken(h, new Vec3(20.5, 2.1, 20.5), KrakenVariant.ELDER);
        Vec3 at = e.position();
        h.runAfterDelay(2, e::kill);
        h.runAfterDelay(6, () -> {
            List<ItemEntity> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(12));
            drops.forEach(i -> KrakenTestSupport.onEnd(h, i::discard));
            int eyes = 0, beaks = 0, ink = 0;
            for (ItemEntity i : drops) {
                if (i.getItem().is(KrakenContent.ELDER_KRAKEN_EYE.get())) eyes += i.getItem().getCount();
                if (i.getItem().is(KrakenContent.KRAKEN_BEAK.get())) beaks += i.getItem().getCount();
                if (i.getItem().is(KrakenContent.KRAKEN_INK.get())) ink += i.getItem().getCount();
            }
            h.assertTrue(eyes == 1, "eyes dropped: " + eyes);
            h.assertTrue(beaks >= 2 && beaks <= 3, "beaks dropped: " + beaks);
            h.assertTrue(ink >= 6 && ink <= 12, "ink dropped: " + ink);
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ where krakens appear

    /** A test site: the player is in {@code waters}; every column asked for is {@code depth} deep at {@code place}. */
    private static KrakenSpawner.Site site(KrakenRules.Waters waters, Vec3 place, int depth, List<Boolean> deepOnly) {
        return new KrakenSpawner.Site() {
            @Override public KrakenRules.Waters waters(ServerLevel level, Player player) { return waters; }
            @Override public KrakenSpawner.Column column(ServerLevel level, double x, double z, boolean deep, int maxDepth) {
                deepOnly.add(deep);
                return new KrakenSpawner.Column(place.x, place.y + 30, place.z, Math.min(depth, maxDepth));
            }
        };
    }

    /**
     * With the elder's chance at one (and the kraken's at zero) an elder appears for a player in the deep ocean in a
     * column 30 blocks deep, 21 blocks under the surface, but not in one 20 blocks deep; with the elder's chance at
     * zero none appears.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_40, timeoutTicks = 40, batch = CONFIG_BATCH + "spawner")
    public static void theSpawnerPlacesAnElderOnlyInDeepEnoughWater(GameTestHelper h) {
        ConfigOverrides.during(h, HazardsConfig.ELDER_KRAKEN_CHANCE_PER_DAY, 1.0);
        ConfigOverrides.during(h, HazardsConfig.KRAKEN_CHANCE_PER_DAY, 0.0);
        ServerLevel level = h.getLevel();
        Player player = KrakenTestSupport.playerInLevel(h, new Vec3(20.5, 3, 20.5));
        Vec3 place = h.absoluteVec(new Vec3(30.5, 3, 30.5));
        List<Boolean> deepOnly = new ArrayList<>();
        Kraken shallow = KrakenSpawner.trySpawn(level, player, site(KrakenRules.Waters.DEEP_OCEAN, place, 20, deepOnly), level.getRandom());
        if (shallow != null) shallow.discard();
        h.assertTrue(shallow == null, "an elder appeared in 20 blocks of water");
        Kraken elder = KrakenSpawner.trySpawn(level, player, site(KrakenRules.Waters.DEEP_OCEAN, place, 30, deepOnly), level.getRandom());
        h.assertTrue(elder != null, "no elder appeared in 30 blocks of water");
        KrakenTestSupport.onEnd(h, elder::discard);
        h.assertTrue(elder.variant() == KrakenVariant.ELDER, "the spawner placed a " + elder.variant());
        h.assertTrue(Math.abs(elder.getY() - (place.y + 30 - 21)) < 1e-6, "the elder's feet are at " + elder.getY());
        h.assertTrue(!deepOnly.isEmpty() && deepOnly.stream().allMatch(b -> b), "deep-ocean players get deep-ocean columns only");
        Kraken second = KrakenSpawner.trySpawn(level, player, site(KrakenRules.Waters.DEEP_OCEAN, place, 30, deepOnly), level.getRandom());
        if (second != null) second.discard();
        h.assertTrue(second == null, "a second elder appeared within " + HazardsConfig.ELDER_KRAKEN_MIN_SEPARATION.get() + " blocks");
        h.succeed();
    }

    /**
     * A kraken appears for a player in a regular ocean (with the ocean factor at one) in a 20-deep column of any ocean,
     * and none with {@code ocean_spawns} off.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_40, timeoutTicks = 40, batch = CONFIG_BATCH + "ocean")
    public static void aKrakenAppearsInARegularOceanOnlyWithTheToggleOn(GameTestHelper h) {
        ConfigOverrides.during(h, HazardsConfig.ELDER_KRAKEN_CHANCE_PER_DAY, 0.0);
        ConfigOverrides.during(h, HazardsConfig.KRAKEN_CHANCE_PER_DAY, 1.0);
        ConfigOverrides.during(h, HazardsConfig.KRAKEN_OCEAN_CHANCE_FACTOR, 1.0);
        ConfigOverrides.during(h, HazardsConfig.KRAKEN_OCEAN_SPAWNS, false);
        ServerLevel level = h.getLevel();
        Player player = KrakenTestSupport.playerInLevel(h, new Vec3(20.5, 3, 20.5));
        Vec3 place = h.absoluteVec(new Vec3(30.5, 3, 30.5));
        List<Boolean> deepOnly = new ArrayList<>();
        KrakenSpawner.Site ocean = site(KrakenRules.Waters.OCEAN, place, 20, deepOnly);
        Kraken off = KrakenSpawner.trySpawn(level, player, ocean, level.getRandom());
        if (off != null) off.discard();
        h.assertTrue(off == null, "a kraken appeared in a regular ocean with ocean_spawns off");
        ConfigOverrides.during(h, HazardsConfig.KRAKEN_OCEAN_SPAWNS, true);
        Kraken on = KrakenSpawner.trySpawn(level, player, ocean, level.getRandom());
        h.assertTrue(on != null, "no kraken appeared in a regular ocean");
        KrakenTestSupport.onEnd(h, on::discard);
        h.assertTrue(on.variant() == KrakenVariant.KRAKEN, "the spawner placed a " + on.variant());
        h.assertTrue(!deepOnly.isEmpty() && deepOnly.stream().noneMatch(b -> b), "a regular-ocean player gets any ocean column");
        Kraken none = KrakenSpawner.trySpawn(level, player, site(KrakenRules.Waters.NONE, place, 40, deepOnly), level.getRandom());
        if (none != null) none.discard();
        h.assertTrue(none == null, "a kraken appeared away from the sea");
        h.succeed();
    }
}
