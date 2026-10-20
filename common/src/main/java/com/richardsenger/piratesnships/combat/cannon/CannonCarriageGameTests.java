package com.richardsenger.piratesnships.combat.cannon;

import com.richardsenger.piratesnships.combat.cannon.npc.Gunnery;
import com.richardsenger.piratesnships.combat.cannon.npc.GunneryState;
import com.richardsenger.piratesnships.combat.content.CombatContent;
import com.richardsenger.piratesnships.core.gametest.ConfigOverrides;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.hazards.waves.SeaState;
import com.richardsenger.piratesnships.hazards.waves.SeaStates;
import com.richardsenger.piratesnships.sailing.SailingConfig;
import com.richardsenger.piratesnships.sailing.sail.TriangularSailContent;
import com.richardsenger.piratesnships.ship.decor.railing.BulwarkPortBlock;
import com.richardsenger.piratesnships.ship.decor.railing.RailingContent;
import com.richardsenger.piratesnships.ship.decor.wood.ShipWood;
import com.richardsenger.piratesnships.ship.hull.runtime.DryHullGameTests;
import com.richardsenger.piratesnships.ship.hull.runtime.DryHullGameTests.Fixture;
import com.richardsenger.piratesnships.ship.sable.SableShips;
import com.richardsenger.piratesnships.ship.sable.ShipBody;
import java.util.Collection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The gun on wheels in a real server (CAN4a, docs/design.md "Guns on wheels"): recoil and run-out, the lashing by a
 * gun port, a railing and a rope, a loose gun's rolls (stopping at a block, hurting and pushing a pig, going overboard),
 * the gun port lid shut over a gun and opened again by hand, and, on assembled hulls, a heeled deck rolling a loose gun
 * and a storm shutting the ports that the gunnery opens again. The land tests call {@link CannonWheels#roll} directly
 * (the ticker rolls only aboard a ship).
 */
public final class CannonCarriageGameTests {

    private static final String HEEL_BATCH = "pirates_n_ships_cannon_carriage_heel";
    private static final String STORM_BATCH = "pirates_n_ships_cannon_carriage_storm";

    private CannonCarriageGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(CannonCarriageGameTests.class);
    }

    // ------------------------------------------------------------------ helpers

    private static void floor(GameTestHelper h, int maxX) {
        for (int x = 0; x <= maxX; x++) for (int z = 0; z < 9; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
    }

    /** A gun with its master at {@code rel} facing {@code facing}, its rope taken off (loose unless something holds it). */
    private static BlockPos looseGun(GameTestHelper h, BlockPos rel, Direction facing) {
        BlockPos pos = CannonGameTests.cannon(h, rel, facing);
        be(h, pos).setRoped(false);
        return pos;
    }

    private static CannonBlockEntity be(GameTestHelper h, BlockPos abs) {
        if (h.getLevel().getBlockEntity(abs) instanceof CannonBlockEntity be) return be;
        throw new GameTestAssertException("no cannon block entity at " + abs);
    }

    private static BlockState gunPort(Direction facing) {
        return RailingContent.BULWARK_PORTS.get(ShipWood.OAK).defaultBlockState().setValue(BulwarkPortBlock.FACING, facing);
    }

    private static void load(GameTestHelper h, BlockPos pos) {
        ServerLevel level = h.getLevel();
        level.setBlock(pos, level.getBlockState(pos).setValue(CannonBlock.LOAD, CannonLoad.LOADED), 3);
    }

    private static CannonService.Outcome fire(GameTestHelper h, BlockPos pos) {
        CannonService.Use use = CannonService.fire(h.getLevel(), pos, null);
        if (use.ball() != null) h.getEntities(CannonContent.CANNONBALL.get()).forEach(b -> b.discard());
        return use.outcome();
    }

    private static boolean isGunAt(GameTestHelper h, BlockPos rel, Direction facing) {
        BlockState s = h.getBlockState(rel);
        return CannonBlock.isMaster(s) && s.getValue(CannonBlock.FACING) == facing
                && h.getBlockState(CannonRules.rearOf(rel, facing)).getBlock() instanceof CannonBlock;
    }

    // ------------------------------------------------------------------ recoil and run-out

    /**
     * A shot throws the carriage back: the gun is run in and cannot fire again ("The gun has not run out", even when
     * loaded at once) until {@code cannons.runout_ticks} have passed; then it fires.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_9, timeoutTicks = 200)
    public static void aShotRunsTheGunInAndItFiresAgainOnceRunOut(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = CannonGameTests.cannon(h, new BlockPos(1, 1, 4), Direction.EAST);
        CannonBlockEntity be = be(h, pos);
        h.assertTrue(CannonCarriage.ready(be.runOut(level.getGameTime(), false)), "a new gun is not run out");
        load(h, pos);
        h.assertTrue(fire(h, pos) == CannonService.Outcome.FIRED, "the first shot failed");
        long fired = level.getGameTime();
        h.assertTrue(be.runOut(fired, false) == 0.0, "the gun did not jump back");
        h.assertTrue(be.recoilBlocks() == (float) (double) CannonConfig.RECOIL_BLOCKS.get(), "the drawn recoil is " + be.recoilBlocks());
        h.assertTrue(be.getUpdateTag(level.registryAccess()).contains(CannonBlockEntity.TAG_RUN_OUT_FROM), "the run-out is not synced");
        load(h, pos);
        h.assertTrue(fire(h, pos) == CannonService.Outcome.NOT_RUN_OUT, "fired again before running out");
        int runOut = CannonConfig.RUNOUT_TICKS.get();
        h.runAfterDelay(runOut / 2, () -> {
            double half = be.runOut(level.getGameTime(), false);
            h.assertTrue(half > 0.3 && half < 0.7, "half way the gun stands at " + half);
            h.assertTrue(fire(h, pos) == CannonService.Outcome.NOT_RUN_OUT, "fired half run out");
        });
        h.runAfterDelay(runOut + 1, () -> {
            h.assertTrue(level.getGameTime() - fired >= runOut, "too early");
            h.assertTrue(fire(h, pos) == CannonService.Outcome.FIRED, "the run-out gun did not fire");
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ lashing

    /**
     * Lanes of unroped guns facing east: a gun port ahead lashes one, a railing ahead another, nothing ahead leaves the
     * third loose until a rope used on it lashes it (the rope is taken); sneak-use at its rear casts the rope off and
     * gives it back.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_9)
    public static void aPortARailingOrARopeLashesTheGun(GameTestHelper h) {
        floor(h, 8);
        ServerLevel level = h.getLevel();
        h.setBlock(new BlockPos(5, 1, 1), gunPort(Direction.EAST));
        BlockPos byPort = looseGun(h, new BlockPos(4, 1, 1), Direction.EAST);
        h.setBlock(new BlockPos(5, 1, 4), RailingContent.RAILINGS.get(ShipWood.OAK).defaultBlockState());
        BlockPos byRailing = looseGun(h, new BlockPos(4, 1, 4), Direction.EAST);
        BlockPos free = looseGun(h, new BlockPos(4, 1, 7), Direction.EAST);
        h.assertTrue(CannonWheels.lashed(level, byPort), "the gun port does not hold the breeching");
        h.assertTrue(CannonWheels.lashed(level, byRailing), "the railing does not hold the breeching");
        h.assertFalse(CannonWheels.lashed(level, free), "a gun with nothing ahead is lashed");

        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        ItemStack rope = new ItemStack(TriangularSailContent.ROPE.get(), 2);
        p.setItemInHand(InteractionHand.MAIN_HAND, rope);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(free), Direction.UP, free, false);
        h.getBlockState(new BlockPos(4, 1, 7)).useItemOn(rope, level, p, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(CannonWheels.lashed(level, free) && be(h, free).roped(), "the rope did not lash the gun");
        h.assertTrue(rope.getCount() == 1, "the rope was not taken: " + rope.getCount());
        h.getBlockState(new BlockPos(4, 1, 7)).useItemOn(rope, level, p, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(rope.getCount() == 1, "a second rope went onto a lashed gun");

        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.setShiftKeyDown(true);
        BlockPos rearRel = new BlockPos(3, 1, 7);
        BlockPos rear = h.absolutePos(rearRel);
        h.getBlockState(rearRel).useWithoutItem(level, p, new BlockHitResult(Vec3.atCenterOf(rear), Direction.UP, rear, false));
        h.assertFalse(be(h, free).roped() || CannonWheels.lashed(level, free), "sneak-use at the rear did not cast the rope off");
        int ropes = p.getInventory().countItem(TriangularSailContent.ROPE.get());
        h.assertTrue(ropes == 1, "the rope did not come back: " + ropes);
        h.succeed();
    }

    // ------------------------------------------------------------------ rolling

    /**
     * A loose gun rolls one block at a time along its barrel, both halves together with its block entity's data (the
     * elevation), and stops at the first block in its way.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_9)
    public static void aLooseGunRollsAndStopsAtABlock(GameTestHelper h) {
        floor(h, 8);
        ServerLevel level = h.getLevel();
        BlockPos pos = looseGun(h, new BlockPos(2, 1, 4), Direction.EAST);
        be(h, pos).setElevationStep(4);
        h.setBlock(new BlockPos(6, 1, 4), Blocks.OAK_PLANKS);
        h.assertTrue(CannonWheels.roll(level, pos, 1) == CannonWheels.Roll.MOVED, "the first roll did not move");
        h.assertTrue(isGunAt(h, new BlockPos(3, 1, 4), Direction.EAST), "not one block on: " + h.getBlockState(new BlockPos(3, 1, 4)));
        h.assertTrue(h.getBlockState(new BlockPos(1, 1, 4)).isAir(), "the rear stayed behind");
        BlockPos moved = h.absolutePos(new BlockPos(3, 1, 4));
        h.assertTrue(be(h, moved).elevationStep() == 4 && !be(h, moved).roped(), "the block entity's data did not move along");
        h.assertTrue(CannonWheels.roll(level, moved, 1) == CannonWheels.Roll.MOVED, "the second roll did not move");
        BlockPos twice = h.absolutePos(new BlockPos(4, 1, 4));
        h.assertTrue(CannonWheels.roll(level, twice, 1) == CannonWheels.Roll.MOVED, "the third roll did not move");
        BlockPos stopped = h.absolutePos(new BlockPos(5, 1, 4));
        h.assertTrue(CannonWheels.roll(level, stopped, 1) == CannonWheels.Roll.BLOCKED, "it rolled into the planks");
        h.assertTrue(isGunAt(h, new BlockPos(5, 1, 4), Direction.EAST), "the gun is not whole against the planks");
        h.assertTrue(CannonWheels.roll(level, stopped, -1) == CannonWheels.Roll.MOVED, "it did not roll back");
        h.assertTrue(isGunAt(h, new BlockPos(4, 1, 4), Direction.EAST), "not rolled back one block");
        h.succeed();
    }

    /** A pig standing where a loose gun rolls takes {@code cannons.loose_damage} and is pushed along the roll. */
    @ModGameTest(template = GameTestTemplates.EMPTY_9)
    public static void aRollingGunHurtsAndPushesWhoeverIsInTheWay(GameTestHelper h) {
        floor(h, 8);
        BlockPos pos = looseGun(h, new BlockPos(2, 1, 4), Direction.EAST);
        Pig pig = h.spawnWithNoFreeWill(EntityType.PIG, new Vec3(3.5, 1, 4.5));
        float full = pig.getHealth();
        h.assertTrue(CannonWheels.roll(h.getLevel(), pos, 1) == CannonWheels.Roll.MOVED, "the gun did not roll");
        float expected = full - (float) (double) CannonConfig.LOOSE_DAMAGE.get();
        h.assertTrue(Math.abs(pig.getHealth() - expected) < 0.01f, "the pig has " + pig.getHealth() + ", expected " + expected);
        h.assertTrue(pig.getDeltaMovement().x > 0.1, "the pig was not pushed east: " + pig.getDeltaMovement());
        pig.discard();
        h.succeed();
    }

    /** A loose gun rolling past the edge of what it stands on goes over: both halves gone, the cannon item dropped. */
    @ModGameTest(template = GameTestTemplates.EMPTY_9)
    public static void aLooseGunRollsOverTheEdge(GameTestHelper h) {
        floor(h, 4);
        BlockPos pos = looseGun(h, new BlockPos(4, 1, 4), Direction.EAST);
        h.assertTrue(CannonWheels.roll(h.getLevel(), pos, 1) == CannonWheels.Roll.OVERBOARD, "the gun did not go over the edge");
        h.assertTrue(h.getBlockState(new BlockPos(4, 1, 4)).isAir() && h.getBlockState(new BlockPos(3, 1, 4)).isAir(),
                "a half stayed behind");
        long items = h.getEntities(EntityType.ITEM).stream().map(ItemEntity::getItem)
                .filter(s -> s.is(CannonContent.CANNON.get().asItem())).count();
        h.assertTrue(items == 1, "expected one cannon item, got " + items);
        h.getEntities(EntityType.ITEM).forEach(ItemEntity::discard);
        h.succeed();
    }

    // ------------------------------------------------------------------ the gun port lid

    /**
     * A gun behind a gun port: the port stands open for it; shut by hand the gun is run in and refuses to fire ("The gun
     * port is closed"); opened again the gun runs out and fires once run out.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_9, timeoutTicks = 200)
    public static void aPortShutOverAGunHoldsItInUntilOpened(GameTestHelper h) {
        floor(h, 8);
        ServerLevel level = h.getLevel();
        BlockPos portRel = new BlockPos(5, 1, 4);
        h.setBlock(portRel, gunPort(Direction.EAST));
        BlockPos pos = CannonGameTests.cannon(h, new BlockPos(4, 1, 4), Direction.EAST);
        h.assertTrue(h.getBlockState(portRel).getValue(BulwarkPortBlock.OPEN), "the gun did not open the port");
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        BlockPos port = h.absolutePos(portRel);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(port), Direction.WEST, port, false);
        h.getBlockState(portRel).useWithoutItem(level, p, hit);
        h.assertFalse(h.getBlockState(portRel).getValue(BulwarkPortBlock.OPEN), "the lid did not shut over the gun");
        h.assertTrue(GunPorts.closedAhead(level, pos, Direction.EAST), "the gun does not see the shut lid");
        h.assertTrue(be(h, pos).runOut(level.getGameTime(), true) == 0.0, "the gun is not run in");
        load(h, pos);
        h.assertTrue(fire(h, pos) == CannonService.Outcome.PORT_CLOSED, "fired through a shut lid");
        h.getBlockState(portRel).useWithoutItem(level, p, hit);
        h.assertTrue(h.getBlockState(portRel).getValue(BulwarkPortBlock.OPEN), "the lid did not open again");
        h.assertTrue(fire(h, pos) == CannonService.Outcome.NOT_RUN_OUT, "fired before running out to the port");
        h.runAfterDelay(CannonConfig.RUNOUT_TICKS.get() + 1, () -> {
            h.assertTrue(fire(h, pos) == CannonService.Outcome.FIRED, "the gun did not fire through the opened port");
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ aboard a ship

    /**
     * On a hull resting on a dry basin, heeled 15° with its east side down (forces off, the attitude held every tick), a
     * loose gun facing east rolls to the plank stop at the east rail and stays there; a lashed gun beside it stays put.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_24, timeoutTicks = 200, batch = HEEL_BATCH)
    public static void aHeeledDeckRollsALooseGunToTheRail(GameTestHelper h) {
        ConfigOverrides.during(h, SailingConfig.FORCES_ENABLED, false);
        DryHullGameTests.basin(h, 0, 23, false);
        BlockPos helm = DryHullGameTests.hull(h, 9, false);
        CannonGameTests.cannon(h, new BlockPos(11, 9, 10), Direction.EAST); // rear at x 10
        CannonGameTests.cannon(h, new BlockPos(11, 9, 12), Direction.EAST);
        h.setBlock(new BlockPos(13, 9, 10), Blocks.OAK_PLANKS); // the rail stop
        Fixture f = DryHullGameTests.assemble(h, helm);
        ServerLevel level = h.getLevel();
        ShipBody ship = f.ship();
        BlockPos loose = f.helmPlot().offset(0, 0, -1);
        BlockPos lashed = f.helmPlot().offset(0, 0, 1);
        h.assertTrue(CannonBlock.isMaster(level.getBlockState(loose)) && CannonBlock.isMaster(level.getBlockState(lashed)),
                "the guns are not where expected in the plot");
        ((CannonBlockEntity) level.getBlockEntity(loose)).setRoped(false);
        Quaterniond heel = new Quaterniond().rotateAxis(Math.toRadians(-15), 0, 0, 1); // lowers +x, the east side
        h.onEachTick(() -> {
            if (ship.isRemoved()) return;
            ship.setOrientation(heel);
            Vector3d lin = ship.linearVelocity();
            Vector3d ang = ship.angularVelocity();
            ship.addVelocity(new Vector3d(0, 0, 0), ang.negate(new Vector3d()));
            if (lin.y > 0) ship.addVelocity(new Vector3d(0, -lin.y, 0), new Vector3d());
        });
        BlockPos stop = loose.east();
        h.succeedWhen(() -> {
            h.assertTrue(CannonBlock.isMaster(level.getBlockState(stop)), "the loose gun has not rolled to the rail yet");
            h.assertTrue(level.getBlockState(stop.east()).is(Blocks.OAK_PLANKS), "the stop is gone");
            h.assertTrue(CannonBlock.isMaster(level.getBlockState(lashed)), "the lashed gun moved");
            SableShips.remove(ship);
        });
    }

    /**
     * A storm setting in shuts the gun port in front of the gun on a hull resting on a dry basin: the gun cannot fire;
     * the gunnery engaging opens it again in the storm, and the captain's port order shuts and opens it at will.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_24, timeoutTicks = 200, batch = STORM_BATCH)
    public static void aStormShutsThePortsAndTheCaptainOpensThem(GameTestHelper h) {
        DryHullGameTests.basin(h, 0, 23, false);
        BlockPos helm = DryHullGameTests.hull(h, 9, false);
        h.setBlock(new BlockPos(13, 9, 10), gunPort(Direction.EAST));
        CannonGameTests.cannon(h, new BlockPos(12, 9, 10), Direction.EAST);
        h.assertTrue(h.getBlockState(new BlockPos(13, 9, 10)).getValue(BulwarkPortBlock.OPEN), "the port is not open before the storm");
        Fixture f = DryHullGameTests.assemble(h, helm);
        ServerLevel level = h.getLevel();
        ShipBody ship = f.ship();
        BlockPos gun = f.helmPlot().offset(1, 0, -1);
        BlockPos port = gun.east();
        h.assertTrue(CannonBlock.isMaster(level.getBlockState(gun)) && level.getBlockState(port).getBlock() instanceof BulwarkPortBlock,
                "the gun and its port are not where expected in the plot");
        h.runAfterDelay(5, () -> SeaStates.set(level, SeaState.STORM, null, level.getGameTime() + 400));
        int[] phase = {0};
        h.runAfterDelay(6, () -> h.succeedWhen(() -> {
            if (phase[0] == 0) {
                h.assertFalse(level.getBlockState(port).getValue(BulwarkPortBlock.OPEN), "the storm did not shut the port yet");
                load(h, gun);
                h.assertTrue(fire(h, gun) == CannonService.Outcome.PORT_CLOSED, "fired through the shut port");
                Gunnery.set(level, ship, GunneryState.AT_WILL);
                Gunnery.clear(ship);
                h.assertTrue(level.getBlockState(port).getValue(BulwarkPortBlock.OPEN), "the gunnery did not open the port in the storm");
                h.assertTrue(GunPorts.toggle(level, ship) == GunPorts.Toggle.CLOSED, "the order did not shut the open port");
                h.assertFalse(level.getBlockState(port).getValue(BulwarkPortBlock.OPEN), "the port stands open after the order");
                h.assertTrue(GunPorts.toggle(level, ship) == GunPorts.Toggle.OPENED, "the order did not open the shut port");
                h.assertTrue(level.getBlockState(port).getValue(BulwarkPortBlock.OPEN), "the port stayed shut in the storm");
                phase[0] = 1;
                throw new GameTestAssertException("the crew must leave the opened port alone while the storm lasts");
            }
            h.assertTrue(level.getBlockState(port).getValue(BulwarkPortBlock.OPEN), "the storm shut the port again");
            SeaStates.clear(level);
            SableShips.remove(ship);
        }));
    }
}
