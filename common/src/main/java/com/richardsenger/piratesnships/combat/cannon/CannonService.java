package com.richardsenger.piratesnships.combat.cannon;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.combat.content.CombatSounds;
import com.richardsenger.piratesnships.ship.sable.SableShips;
import com.richardsenger.piratesnships.ship.sable.ShipBody;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.List;
import java.util.Locale;

/**
 * Server side of the cannon (docs/design.md §8.2): loading, aiming and firing a cannon block, on land or on a ship.
 * Called by {@link CannonBlock} for players and by {@link CannonStation} for crew. All decisions are in
 * {@link CannonRules}; this class reads and writes the world. Every call takes either half of the two-block cannon and
 * acts on its master (front) block.
 *
 * <p>On a ship the cannon block sits in the ship's plot, so its position, facing and the barrel direction are in the
 * plot (= body) frame. Firing converts the muzzle point to world space with {@link ShipBody#toWorld(Vec3)}, rotates the
 * barrel direction by the ship's orientation, and adds the ship's velocity at the muzzle point
 * ({@link ShipBody#velocityAt}, linear plus angular). The ball itself is an ordinary world entity.
 */
public final class CannonService {

    public static final String KEY_PREFIX = "message." + Constants.MOD_ID + ".cannon.";

    /** What a use of the cannon did. */
    public enum Outcome {
        POWDER_IN, BALL_IN, NEEDS_POWDER_FIRST, ALREADY_POWDERED, ALREADY_LOADED, RELOADING,
        AIMED, FIRED, NOT_LOADED, DISABLED, NOT_A_CANNON, SHOT_DISABLED,
        /** CAN4a, CAN5: the gun has not been run out again since its last shot. */
        NOT_RUN_OUT,
        /** CAN4a: the gun port in front of the gun is shut. */
        PORT_CLOSED,
        /** CAN4a: a rope lashed the gun, it already had one, the rope was cast off, there was none to cast off. */
        LASHED, ALREADY_LASHED, UNLASHED, NOT_LASHED,
        /** CAN4b: trained left or right (the angle), straight out again, or refused. */
        TRAINED_LEFT, TRAINED_RIGHT, CENTRED, TRAVERSE_LIMIT,
        /** CAN4b: an elevation or traverse whose shot would strike the gun's own hull. */
        SHOT_BLOCKED,
        /**
         * CAN5: the player took hold of the gun; the gun is made fast and will not move; it came home, run out; the
         * breeching was cast off; handling is off on the server.
         */
        HOLDING, HELD_FAST, RUN_OUT, BREECHING_OFF, HANDLING_OFF;

        public String key() {
            return KEY_PREFIX + name().toLowerCase(Locale.ROOT);
        }
    }

    /** The outcome, the action-bar message for the user, and the ball when one was fired. */
    public record Use(Outcome outcome, Component message, @Nullable CannonballEntity ball) {
        static Use of(Outcome outcome, Object... args) {
            return new Use(outcome, Component.translatable(outcome.key(), args), null);
        }
    }

    private CannonService() {
    }

    /** The master block of the cannon half at {@code pos}; {@code pos} itself when it is no cannon. */
    public static BlockPos master(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof CannonBlock ? CannonBlock.masterPos(state, pos) : pos;
    }

    private static @Nullable CannonBlockEntity cannon(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof CannonBlock
                && level.getBlockEntity(pos) instanceof CannonBlockEntity be ? be : null;
    }

    private static String seconds(long ticks) {
        return String.format(Locale.ROOT, "%.1f", ticks / 20.0);
    }

    private static String degrees(double deg) {
        return String.format(Locale.ROOT, "%+.0f", deg);
    }

    // ---- loading --------------------------------------------------------------------------------------------------

    /**
     * Puts the held gunpowder or shot (a cannonball, chain shot or grapeshot, CAN3) into the cannon. One item is taken
     * unless the player has infinite materials (creative). Refused in the wrong order, when already loaded, during the
     * reload cooldown, or for a shot whose server toggle is off. The shot is kept in {@link CannonBlock#SHOT}.
     */
    public static Use load(ServerLevel level, BlockPos pos, @Nullable Player player, ItemStack stack) {
        pos = master(level, pos);
        CannonBlockEntity be = cannon(level, pos);
        if (be == null) return Use.of(Outcome.NOT_A_CANNON);
        if (!CannonConfig.ENABLED.get()) return Use.of(Outcome.DISABLED);
        CannonRules.Charge charge;
        ShotKind shot = CannonBlock.shotOf(stack);
        if (CannonBlock.isPowder(stack)) {
            charge = CannonRules.Charge.POWDER;
        } else if (shot != null) {
            if (!CannonConfig.allowed(shot)) return Use.of(Outcome.SHOT_DISABLED);
            charge = CannonRules.Charge.BALL;
        } else {
            return status(level, pos, be);
        }
        BlockState state = level.getBlockState(pos);
        CannonLoad load = state.getValue(CannonBlock.LOAD);
        long left = CannonRules.reloadLeft(be.reloadUntil(), level.getGameTime());
        CannonRules.LoadOutcome result = CannonRules.load(load, charge, left > 0);
        if (!result.accepted()) {
            Outcome o = Outcome.valueOf(result.name());
            return o == Outcome.RELOADING ? Use.of(o, seconds(left)) : Use.of(o);
        }
        if (player == null || !player.hasInfiniteMaterials()) {
            stack.shrink(1);
        }
        BlockState next = state.setValue(CannonBlock.LOAD, CannonRules.after(result, load));
        if (result == CannonRules.LoadOutcome.BALL_IN && shot != null) next = next.setValue(CannonBlock.SHOT, shot);
        level.setBlock(pos, next, Block.UPDATE_ALL);
        Vec3 at = worldPoint(level, pos, Vec3.atCenterOf(pos));
        if (result == CannonRules.LoadOutcome.POWDER_IN) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.8f, 1.2f);
        } else {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.8f, 0.6f);
        }
        return Use.of(Outcome.valueOf(result.name()));
    }

    /** What the cannon needs next, for a use that loads or fires nothing. */
    private static Use status(ServerLevel level, BlockPos pos, CannonBlockEntity be) {
        long left = CannonRules.reloadLeft(be.reloadUntil(), level.getGameTime());
        return switch (level.getBlockState(pos).getValue(CannonBlock.LOAD)) {
            case EMPTY -> left > 0 ? Use.of(Outcome.RELOADING, seconds(left)) : Use.of(Outcome.NOT_LOADED);
            case POWDER -> Use.of(Outcome.ALREADY_POWDERED);
            case LOADED -> Use.of(Outcome.ALREADY_LOADED);
        };
    }

    // ---- aiming ---------------------------------------------------------------------------------------------------

    /**
     * One elevation step up or down (clamped); the message names the new elevation. CAN4b: a step whose shot would
     * strike the gun's own hull within {@code cannons.port_clear_blocks}, or whose barrel would run into a block, is
     * refused ("The shot would hit the hull") unless the gun is already so blocked ({@link GunClearance#mayMove}).
     */
    public static Use aim(ServerLevel level, BlockPos pos, boolean up) {
        pos = master(level, pos);
        CannonBlockEntity be = cannon(level, pos);
        if (be == null) return Use.of(Outcome.NOT_A_CANNON);
        if (!CannonConfig.ENABLED.get()) return Use.of(Outcome.DISABLED);
        int step = CannonRules.stepElevation(be.elevationStep(), CannonConfig.ELEVATION_STEPS.get(), up);
        if (step == be.elevationStep()) return Use.of(Outcome.AIMED, degrees(CannonConfig.elevationDegrees(step)));
        Direction facing = level.getBlockState(pos).getValue(CannonBlock.FACING);
        int traverse = be.traverseStep();
        Clear now = clear(level, pos, facing, be.elevationStep(), traverse);
        Clear next = clear(level, pos, facing, step, traverse);
        if (!GunClearance.mayMove(now.barrel(), now.shot(), next.barrel(), next.shot())) return Use.of(Outcome.SHOT_BLOCKED);
        be.setElevationStep(step);
        Vec3 at = worldPoint(level, pos, Vec3.atCenterOf(pos));
        level.playSound(null, at.x, at.y, at.z, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.6f, up ? 1.1f : 0.9f);
        return Use.of(Outcome.AIMED, degrees(CannonConfig.elevationDegrees(step)));
    }

    // ---- traverse (CAN4b) -----------------------------------------------------------------------------------------

    /** Whether the barrel and the shot of a gun aimed at the given steps run free ({@link GunClearance}). */
    public record Clear(boolean barrel, boolean shot) {
        public boolean both() {
            return barrel && shot;
        }
    }

    /** The clearance of the gun at {@code master} aimed at elevation step {@code elevation} and traverse step {@code traverse}. */
    public static Clear clear(ServerLevel level, BlockPos master, Direction facing, int elevation, int traverse) {
        GunClearance.Cells cells = GunClearance.of(level);
        double e = CannonConfig.elevationDegrees(elevation);
        double t = CannonConfig.traverseDegrees(traverse);
        return new Clear(GunClearance.barrelClear(master, facing, e, t, cells, GunClearance.openingAhead(level, master, facing)),
                GunClearance.shotClear(master, facing, e, t, CannonConfig.PORT_CLEAR_BLOCKS.get(), cells));
    }

    /**
     * Trains the gun toward {@code side} (+1 right, −1 left as a gunner behind it sees it) by {@code count} steps of
     * {@code cannons.traverse_step_degrees}, within {@code traverse_max_degrees}; it stops before a step that would swing
     * the barrel into a block beside it ("The gun cannot turn further") or put its shot into the hull ("The shot would hit
     * the hull").
     */
    public static Use traverse(ServerLevel level, BlockPos pos, int side, int count) {
        pos = master(level, pos);
        CannonBlockEntity be = cannon(level, pos);
        if (be == null) return Use.of(Outcome.NOT_A_CANNON);
        if (!CannonConfig.ENABLED.get()) return Use.of(Outcome.DISABLED);
        int max = CannonConfig.traverseMaxStep();
        if (max == 0) return Use.of(Outcome.TRAVERSE_LIMIT);
        BlockPos master = pos;
        Direction facing = level.getBlockState(pos).getValue(CannonBlock.FACING);
        int elevation = be.elevationStep();
        int from = be.traverseStep();
        Outcome[] refusal = {Outcome.TRAVERSE_LIMIT};
        Clear[] at = {clear(level, master, facing, elevation, from)};
        int to = CannonTraverse.push(from, side, count, max, next -> {
            Clear c = clear(level, master, facing, elevation, next);
            if (!GunClearance.mayMove(at[0].barrel(), at[0].shot(), c.barrel(), c.shot())) {
                refusal[0] = c.barrel() || !at[0].barrel() ? Outcome.SHOT_BLOCKED : Outcome.TRAVERSE_LIMIT;
                return false;
            }
            at[0] = c;
            return true;
        });
        if (to == from) return Use.of(refusal[0]);
        be.setTraverseStep(to);
        traverseSound(level, pos);
        return trained(to);
    }

    /** Trains the gun straight out again (a sneak-use on the rear of a trained gun); always allowed. */
    public static Use centre(ServerLevel level, BlockPos pos) {
        pos = master(level, pos);
        CannonBlockEntity be = cannon(level, pos);
        if (be == null) return Use.of(Outcome.NOT_A_CANNON);
        if (!CannonConfig.ENABLED.get()) return Use.of(Outcome.DISABLED);
        if (be.traverseStep() != 0) {
            be.setTraverseStep(0);
            traverseSound(level, pos);
        }
        return Use.of(Outcome.CENTRED);
    }

    /** The message for a gun trained to {@code step}. */
    static Use trained(int step) {
        if (step == 0) return Use.of(Outcome.CENTRED);
        String deg = String.format(Locale.ROOT, "%.0f", Math.abs(CannonConfig.traverseDegrees(step)));
        return Use.of(step > 0 ? Outcome.TRAINED_RIGHT : Outcome.TRAINED_LEFT, deg);
    }

    private static void traverseSound(ServerLevel level, BlockPos pos) {
        Vec3 at = worldPoint(level, pos, Vec3.atCenterOf(pos));
        level.playSound(null, at.x, at.y, at.z, SoundEvents.WOOD_STEP, SoundSource.BLOCKS, 0.8f, 0.7f);
    }

    // ---- firing ---------------------------------------------------------------------------------------------------

    /** Where the ball of the cannon with its master at {@code pos} leaves from and which way, in the block (plot) frame. */
    public record Barrel(Vec3 muzzle, Vec3 direction) {
    }

    public static Barrel barrel(BlockPos pos, Direction facing, double elevationDegrees) {
        return barrel(pos, facing, elevationDegrees, 0.0);
    }

    /** CAN4b: the barrel trained by {@code traverseDegrees} (positive clockwise from above). */
    public static Barrel barrel(BlockPos pos, Direction facing, double elevationDegrees, double traverseDegrees) {
        Vec3 dir = CannonRules.muzzleDirection(facing.getStepX(), facing.getStepZ(), elevationDegrees, traverseDegrees);
        return new Barrel(CannonRules.muzzle(pos.getX(), pos.getY(), pos.getZ(), dir), dir);
    }

    /**
     * RAIL4: where the barrel of the cannon with its master at {@code pos}, aimed along {@code barrel}, runs into a wall
     * it cannot poke through, or null. The line from the barrel's pivot to its muzzle (both in the block or plot frame,
     * so a ship's own bulwark is found in its plot) is clipped against the collision of every
     * {@code #pirates_n_ships:barrel_blocking} block near it, including the part a 1.5-block collision raises into the
     * cell above; the nearest hit wins. A bulwark's collision reaches {@code ship_decor.railing_collision_blocks} (1.5),
     * which the barrel crosses below at every default elevation (12 px at -5 degrees, 22 px at 20, on the bulwark's
     * inboard face), so a gun behind a plain bulwark always fires into it; a railing is not in the tag and keeps RAIL1's
     * rule.
     */
    public static @Nullable BlockHitResult barrelBlocked(BlockGetter level, BlockPos pos, Barrel barrel) {
        Vec3 from = CannonRules.pivot(pos.getX(), pos.getY(), pos.getZ());
        Vec3 to = barrel.muzzle();
        int x0 = Mth.floor(Math.min(from.x, to.x)), x1 = Mth.floor(Math.max(from.x, to.x));
        int y0 = Mth.floor(Math.min(from.y, to.y)) - 1, y1 = Mth.floor(Math.max(from.y, to.y));
        int z0 = Mth.floor(Math.min(from.z, to.z)), z1 = Mth.floor(Math.max(from.z, to.z));
        BlockHitResult best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) {
            BlockState s = level.getBlockState(p);
            if (!s.is(CannonContent.BARREL_BLOCKING)) continue;
            BlockHitResult hit = s.getCollisionShape(level, p).clip(from, to, p);
            if (hit == null) continue;
            double d = hit.getLocation().distanceToSqr(from);
            if (d < bestDistance) {
                bestDistance = d;
                best = new BlockHitResult(hit.getLocation(), hit.getDirection(), p.immutable(), false);
            }
        }
        return best;
    }

    /** The barrel of the cannon at {@code pos} as it is aimed now, in the block (plot) frame. */
    public static @Nullable Barrel barrel(ServerLevel level, BlockPos pos) {
        pos = master(level, pos);
        CannonBlockEntity be = cannon(level, pos);
        if (be == null) return null;
        return barrel(pos, level.getBlockState(pos).getValue(CannonBlock.FACING), CannonConfig.elevationDegrees(be.elevationStep()),
                CannonConfig.traverseDegrees(be.traverseStep()));
    }

    /**
     * Fires a loaded cannon: one {@link CannonballEntity} (CAN3: of the loaded {@link ShotKind}; grapeshot as a cone of
     * pellets, the returned ball is the first) leaves the muzzle in world space with the ship's velocity at the muzzle
     * added, owned by {@code owner} (the firing player, for attribution; null for crew), with the shot sound,
     * smoke and a flash, and a recoil impulse on the carrying ship. The cannon is empty afterwards and the reload
     * cooldown starts. An unloaded cannon only says what it needs.
     */
    public static Use fire(ServerLevel level, BlockPos pos, @Nullable Entity owner) {
        return fire(level, pos, owner, 1.0);
    }

    /**
     * {@link #fire(ServerLevel, BlockPos, Entity)} with the ball's block damage scaled by {@code blockDamageFactor}
     * ({@link CannonRules#scaledBlocks}; WS4a: a crew firing by itself breaks {@code cannons.npc.npc_block_damage_multiplier}
     * times the blocks).
     */
    public static Use fire(ServerLevel level, BlockPos pos, @Nullable Entity owner, double blockDamageFactor) {
        pos = master(level, pos);
        CannonBlockEntity be = cannon(level, pos);
        if (be == null) return Use.of(Outcome.NOT_A_CANNON);
        if (!CannonConfig.ENABLED.get()) return Use.of(Outcome.DISABLED);
        BlockState state = level.getBlockState(pos);
        if (!CannonRules.canFire(state.getValue(CannonBlock.LOAD))) {
            return status(level, pos, be);
        }
        // CAN4a: only a shut lid or a gun not run out holds a loaded gun back, in any weather
        if (GunPorts.closedAhead(level, pos, state.getValue(CannonBlock.FACING))) return Use.of(Outcome.PORT_CLOSED);
        if (CannonConfig.HANDLING.get() && !be.isRunOut()) return Use.of(Outcome.NOT_RUN_OUT); // CAN5
        Barrel local = barrel(pos, state.getValue(CannonBlock.FACING), CannonConfig.elevationDegrees(be.elevationStep()),
                CannonConfig.traverseDegrees(be.traverseStep()));
        ShipBody ship = SableShips.containing(level, pos);
        Vec3 muzzle = local.muzzle();
        Vec3 direction = local.direction();
        Vec3 carrier = Vec3.ZERO;
        if (ship != null) {
            muzzle = ship.toWorld(local.muzzle());
            direction = rotate(ship.orientation(), local.direction());
            carrier = ship.velocityAt(local.muzzle());
        }
        ShotKind kind = state.getValue(CannonBlock.SHOT);
        BlockHitResult blocked = CannonConfig.WALLS_BLOCK_BARREL.get() ? barrelBlocked(level, pos, local) : null;
        CannonballEntity ball = null;
        for (Vec3 dir : shotDirections(level, kind, direction)) {
            Vec3 velocity = CannonRules.ballVelocity(dir, CannonConfig.muzzleVelocity(kind), carrier);
            CannonballEntity b = new CannonballEntity(level, muzzle, velocity, CannonConfig.entityDamage(kind),
                    CannonConfig.BALL_LIFETIME_TICKS.get());
            b.setKind(kind);
            b.setOwner(owner);
            b.setFiringShip(ship == null ? null : ship.id()); // FL2: who fired at whom
            b.setBlockDamageFactor(blockDamageFactor);
            level.addFreshEntity(b);
            if (blocked != null) b.strikeInBarrel(blocked); // RAIL4: fired into a bulwark
            if (ball == null) ball = b;
        }

        level.setBlock(pos, state.setValue(CannonBlock.LOAD, CannonLoad.EMPTY).setValue(CannonBlock.SHOT, ShotKind.BALL),
                Block.UPDATE_ALL);
        be.setReloadUntil(level.getGameTime() + CannonConfig.RELOAD_TICKS.get());
        // CAN4a, CAN5: the carriage jumps back on its wheels where it has room and stays there until it is run out
        Direction facing = state.getValue(CannonBlock.FACING);
        be.recoil(level.getGameTime(), CannonWheels.open(level, CannonRules.rearOf(pos, facing).relative(facing.getOpposite())));

        level.playSound(null, muzzle.x, muzzle.y, muzzle.z, CombatSounds.CANNON_SHOT.get(), SoundSource.BLOCKS,
                4.0f, 0.9f + level.getRandom().nextFloat() * 0.2f);
        smokeAndFlash(level, muzzle, direction);
        double recoil = CannonConfig.RECOIL_IMPULSE.get();
        if (ship != null && recoil > 0) {
            ship.applyImpulseNow(Vec3.atCenterOf(pos), CannonRules.recoilImpulse(local.direction(), recoil));
        }
        com.richardsenger.piratesnships.core.advancement.ModAdvancements.cannonFired(owner, "cannon"); // ADV1
        return new Use(Outcome.FIRED, Component.empty(), ball); // MSG1: the shot is seen and heard
    }

    /**
     * The world directions the shot of {@code kind} leaves along, around the barrel's {@code direction} (CAN3): the ball
     * straight, chain shot turned off by up to {@code cannons.chain_shot.spread_degrees}, grapeshot as a cone of
     * {@code cannons.grapeshot.pellets} pellets ({@link ShotRules#cone}).
     */
    static List<Vec3> shotDirections(ServerLevel level, ShotKind kind, Vec3 direction) {
        return switch (kind) {
            case BALL -> List.of(direction.normalize());
            case CHAIN -> List.of(ShotRules.deviate(direction, CannonConfig.CHAIN_SPREAD_DEGREES.get(),
                    level.getRandom().nextDouble(), level.getRandom().nextDouble()));
            case GRAPE -> ShotRules.cone(direction, CannonConfig.GRAPE_PELLETS.get(), CannonConfig.GRAPE_SPREAD_DEGREES.get(),
                    level.getRandom().nextDouble() * 2.0 * Math.PI);
        };
    }

    /** A big puff of smoke along the shot and a short fire flash at the muzzle. */
    static void smokeAndFlash(ServerLevel level, Vec3 muzzle, Vec3 dir) {
        level.sendParticles(ParticleTypes.FLASH, muzzle.x, muzzle.y, muzzle.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 12, 0.1, 0.1, 0.1, 0.06);
        level.sendParticles(ParticleTypes.EXPLOSION, muzzle.x + dir.x * 0.5, muzzle.y + dir.y * 0.5, muzzle.z + dir.z * 0.5,
                1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 24, 0.3, 0.3, 0.3, 0.05);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, muzzle.x, muzzle.y, muzzle.z, 8, 0.4, 0.2, 0.4, 0.01);
        level.sendParticles(ParticleTypes.POOF, muzzle.x, muzzle.y, muzzle.z, 16, dir.x * 0.4, dir.y * 0.4, dir.z * 0.4, 0.08);
    }

    /** A plot point in world space (unchanged off a ship), for sounds and particles. */
    static Vec3 worldPoint(ServerLevel level, BlockPos pos, Vec3 point) {
        ShipBody ship = SableShips.containing(level, pos);
        return ship == null ? point : ship.toWorld(point);
    }

    static Vec3 rotate(Quaterniond q, Vec3 v) {
        Vector3d r = q.transform(new Vector3d(v.x, v.y, v.z));
        return new Vec3(r.x, r.y, r.z);
    }

    static Vec3 rotateInverse(Quaterniond q, Vec3 v) {
        Vector3d r = q.transformInverse(new Vector3d(v.x, v.y, v.z));
        return new Vec3(r.x, r.y, r.z);
    }
}
