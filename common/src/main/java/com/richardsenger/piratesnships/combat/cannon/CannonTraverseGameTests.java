package com.richardsenger.piratesnships.combat.cannon;

import com.richardsenger.piratesnships.combat.content.CombatContent;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.ship.decor.railing.BulwarkPortBlock;
import com.richardsenger.piratesnships.ship.decor.railing.PortHeight;
import com.richardsenger.piratesnships.ship.decor.railing.RailingContent;
import com.richardsenger.piratesnships.ship.decor.wood.ShipWood;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;

/**
 * The traverse and the line through the gun port in a real server (CAN4b, docs/design.md "Guns on wheels"): a use on
 * the rear's right or left trains the gun that way, the handspike key three steps at once, a sneak-use centres it, and
 * the step is synced; a block beside the muzzle stops the traverse; a raised step whose shot would strike the plank over
 * a one-high port is refused while a two-high port lets the gun reach 20 degrees and its ball fly out; the trained barrel
 * fires along its new line; a gun that comes without data settles its rope by what is in front of it.
 */
public final class CannonTraverseGameTests {

    private CannonTraverseGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(CannonTraverseGameTests.class);
    }

    // ------------------------------------------------------------------ helpers

    private static void floor(GameTestHelper h) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
    }

    private static CannonBlockEntity be(GameTestHelper h, BlockPos abs) {
        if (h.getLevel().getBlockEntity(abs) instanceof CannonBlockEntity be) return be;
        throw new GameTestAssertException("no cannon block entity at " + abs);
    }

    private static BlockState port(Direction facing, PortHeight height) {
        return RailingContent.BULWARK_PORTS.get(ShipWood.OAK).defaultBlockState().setValue(BulwarkPortBlock.FACING, facing)
                .setValue(BulwarkPortBlock.HEIGHT, height);
    }

    /** A use with an empty hand on the rear block at {@code rearRel}, {@code lateral} blocks south of its centre. */
    private static void useRear(GameTestHelper h, Player p, BlockPos rearRel, double lateral, boolean sneak) {
        BlockPos rear = h.absolutePos(rearRel);
        p.setShiftKeyDown(sneak);
        Vec3 at = Vec3.atCenterOf(rear).add(0, 0.2, lateral);
        h.getBlockState(rearRel).useWithoutItem(h.getLevel(), p, new BlockHitResult(at, Direction.UP, rear, false));
        p.setShiftKeyDown(false);
    }

    private static int traverse(GameTestHelper h, BlockPos gun) {
        return be(h, gun).traverseStep();
    }

    // ------------------------------------------------------------------ tests

    /**
     * A gun facing east (its right is south): a use on the rear's south side trains it one step right, the north side
     * one step left; with the handspike key held three steps; sneak-use on the rear centres it. The step goes to clients
     * with the block entity's update tag and the barrel's line turns with it.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_9)
    public static void aGunTrainsByTheSideOfItsRearAndCentres(GameTestHelper h) {
        floor(h);
        ServerLevel level = h.getLevel();
        BlockPos gun = CannonGameTests.cannon(h, new BlockPos(4, 1, 4), Direction.EAST);
        BlockPos rearRel = new BlockPos(3, 1, 4);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        useRear(h, p, rearRel, 0.3, false);
        h.assertTrue(traverse(h, gun) == 1, "the right side did not train it right: " + traverse(h, gun));
        CompoundTag tag = be(h, gun).getUpdateTag(level.registryAccess());
        h.assertTrue(tag.getInt(CannonBlockEntity.TAG_TRAVERSE) == 1, "the traverse is not synced: " + tag);
        Vec3 dir = CannonService.barrel(level, gun).direction();
        h.assertTrue(dir.z > 0.08 && dir.x > 0.9, "the trained barrel points " + dir);
        useRear(h, p, rearRel, -0.3, false);
        useRear(h, p, rearRel, -0.3, false);
        h.assertTrue(traverse(h, gun) == -1, "two pushes on the left side give " + traverse(h, gun));
        HandspikePayload.set(p, true);
        useRear(h, p, rearRel, 0.3, false);
        HandspikePayload.set(p, false);
        h.assertTrue(traverse(h, gun) == 2, "the handspike's three steps right give " + traverse(h, gun));
        useRear(h, p, rearRel, 0.0, true);
        h.assertTrue(traverse(h, gun) == 0, "sneak-use at the rear did not centre it: " + traverse(h, gun));
        h.assertTrue(CannonService.traverse(level, gun, 1, 99).outcome() == CannonService.Outcome.TRAINED_RIGHT
                && traverse(h, gun) == CannonConfig.traverseMaxStep(), "the traverse is not clamped: " + traverse(h, gun));
        h.assertTrue(CannonService.traverse(level, gun, 1, 1).outcome() == CannonService.Outcome.TRAVERSE_LIMIT,
                "trained past its reach");
        h.succeed();
    }

    /** A log ahead and to the right of the muzzle (a mast): the gun trains 15 degrees right, no further; left is free. */
    @ModGameTest(template = GameTestTemplates.EMPTY_9)
    public static void aGunCannotTrainIntoAMastBesideIt(GameTestHelper h) {
        floor(h);
        ServerLevel level = h.getLevel();
        BlockPos gun = CannonGameTests.cannon(h, new BlockPos(4, 1, 4), Direction.EAST);
        h.setBlock(new BlockPos(5, 1, 5), Blocks.OAK_LOG);
        CannonService.Use use = CannonService.traverse(level, gun, 1, 6);
        h.assertTrue(traverse(h, gun) == 3, "trained " + traverse(h, gun) + " steps toward the mast (" + use.outcome() + ")");
        h.assertTrue(CannonService.traverse(level, gun, 1, 1).outcome() == CannonService.Outcome.TRAVERSE_LIMIT
                && traverse(h, gun) == 3, "the barrel swung into the mast");
        CannonService.centre(level, gun);
        CannonService.traverse(level, gun, -1, 6);
        h.assertTrue(traverse(h, gun) == -CannonConfig.traverseMaxStep(), "the free side stopped at " + traverse(h, gun));
        h.succeed();
    }

    /**
     * Behind a one-high gun port with a plank over it, raising the gun stops where its shot would strike the plank
     * ("The shot would hit the hull"), and it still lowers; behind a two-high port it raises to 20 degrees and a ball
     * fired there leaves through the port: it spawns outside the gun's own blocks and flies past the hull side.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_9, timeoutTicks = 40)
    public static void aRaisedShotMustClearThePort(GameTestHelper h) {
        floor(h);
        ServerLevel level = h.getLevel();
        int top = CannonConfig.ELEVATION_STEPS.get() - 1;
        // lane 1: a one-high port under a plank
        h.setBlock(new BlockPos(5, 1, 1), port(Direction.EAST, PortHeight.SINGLE));
        h.setBlock(new BlockPos(5, 2, 1), Blocks.OAK_PLANKS);
        BlockPos low = CannonGameTests.cannon(h, new BlockPos(4, 1, 1), Direction.EAST);
        CannonService.Outcome last = null;
        for (int i = 0; i < top; i++) last = CannonService.aim(level, low, true).outcome();
        int reached = be(h, low).elevationStep();
        h.assertTrue(last == CannonService.Outcome.SHOT_BLOCKED && reached < top,
                "under the plank the gun rose to step " + reached + " (" + last + ")");
        h.assertTrue(CannonService.clear(level, low, Direction.EAST, reached, 0).both(), "the reached step is not clear");
        h.assertTrue(CannonService.aim(level, low, false).outcome() == CannonService.Outcome.AIMED, "it does not lower again");

        // lane 6: a two-high port
        h.setBlock(new BlockPos(5, 1, 6), port(Direction.EAST, PortHeight.LOWER));
        h.setBlock(new BlockPos(5, 2, 6), port(Direction.EAST, PortHeight.UPPER));
        BlockPos tall = CannonGameTests.cannon(h, new BlockPos(4, 1, 6), Direction.EAST);
        h.assertTrue(h.getBlockState(new BlockPos(5, 2, 6)).getValue(BulwarkPortBlock.OPEN), "the tall lid's upper leaf is shut");
        for (int i = 0; i < top; i++) {
            CannonService.Outcome o = CannonService.aim(level, tall, true).outcome();
            h.assertTrue(o == CannonService.Outcome.AIMED, "the tall port refused a step: " + o);
        }
        h.assertTrue(be(h, tall).elevationStep() == top, "the gun stopped at " + be(h, tall).elevationStep());
        Player creative = h.makeMockPlayer(GameType.CREATIVE);
        creative.getAbilities().instabuild = true;
        CannonService.load(level, tall, creative, new ItemStack(Items.GUNPOWDER));
        CannonService.load(level, tall, creative, new ItemStack(CombatContent.CANNONBALL.get()));
        CannonService.Use use = CannonService.fire(level, tall, null);
        h.assertTrue(use.outcome() == CannonService.Outcome.FIRED && use.ball() != null, "did not fire: " + use.outcome());
        CannonballEntity ball = use.ball();
        BlockPos portAbs = h.absolutePos(new BlockPos(5, 1, 6));
        h.assertTrue(ball.getX() > tall.getX() + 1.0, "the ball spawned inside the gun at x " + ball.getX());
        h.succeedWhen(() -> {
            h.assertTrue(ball.getX() > portAbs.getX() + 2.5 && !(ball.isRemoved() && ball.tickCount <= 1),
                    "the ball stopped at x " + ball.getX() + " (port at " + portAbs.getX() + ")");
            h.assertTrue(h.getBlockState(new BlockPos(5, 2, 6)).getBlock() instanceof BulwarkPortBlock, "the port's upper cell broke");
        });
    }

    /** A gun trained two steps right fires along its trained line: the ball drifts south as it flies east. */
    @ModGameTest(template = GameTestTemplates.EMPTY_9, timeoutTicks = 40)
    public static void aTrainedGunFiresAlongItsLine(GameTestHelper h) {
        floor(h);
        ServerLevel level = h.getLevel();
        BlockPos gun = CannonGameTests.cannon(h, new BlockPos(2, 1, 2), Direction.EAST);
        CannonService.traverse(level, gun, 1, 2);
        Player creative = h.makeMockPlayer(GameType.CREATIVE);
        creative.getAbilities().instabuild = true;
        CannonService.load(level, gun, creative, new ItemStack(Items.GUNPOWDER));
        CannonService.load(level, gun, creative, new ItemStack(CombatContent.CANNONBALL.get()));
        CannonballEntity ball = CannonService.fire(level, gun, null).ball();
        h.assertTrue(ball != null, "no ball");
        Vec3 v = ball.getDeltaMovement();
        double deg = Math.toDegrees(Math.atan2(v.z, v.x));
        h.assertTrue(Math.abs(deg - 10.0) < 0.5, "the ball flies " + deg + " degrees off east, not 10");
        ball.discard();
        h.succeed();
    }

    /**
     * Guns that come without data (as a structure places them): the one behind a gun port settles unroped (the port
     * holds its breeching), the one with nothing ahead keeps the old default and stands roped.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_9)
    public static void aStructureGunBehindAPortNeedsNoRope(GameTestHelper h) {
        floor(h);
        h.setBlock(new BlockPos(5, 1, 2), port(Direction.EAST, PortHeight.SINGLE));
        BlockPos ported = CannonGameTests.cannon(h, new BlockPos(4, 1, 2), Direction.EAST);
        BlockPos open = CannonGameTests.cannon(h, new BlockPos(4, 1, 6), Direction.EAST);
        h.assertTrue(be(h, ported).ropePending() && be(h, open).ropePending(), "a gun without data has its rope settled already");
        h.runAfterDelay(2, () -> {
            h.assertFalse(be(h, ported).ropePending() || be(h, ported).roped(), "the ported gun took a rope");
            h.assertTrue(CannonWheels.lashed(h.getLevel(), ported), "the port does not lash the gun");
            h.assertTrue(be(h, open).roped(), "the gun with nothing ahead lost its rope");
            h.succeed();
        });
    }
}
