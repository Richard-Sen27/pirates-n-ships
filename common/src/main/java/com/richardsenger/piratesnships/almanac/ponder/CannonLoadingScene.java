package com.richardsenger.piratesnships.almanac.ponder;

import com.richardsenger.piratesnships.almanac.ponder.CannonLoadingText.Line;
import com.richardsenger.piratesnships.combat.cannon.CannonBlock;
import com.richardsenger.piratesnships.combat.cannon.CannonBlockEntity;
import com.richardsenger.piratesnships.combat.cannon.CannonConfig;
import com.richardsenger.piratesnships.combat.cannon.CannonLoad;
import com.richardsenger.piratesnships.combat.cannon.CannonRules;
import com.richardsenger.piratesnships.combat.cannon.ShotKind;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.ParticleEmitter;
import net.createmod.ponder.api.element.TextElementBuilder;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import com.richardsenger.piratesnships.crew.npc.CrewMember;
import com.richardsenger.piratesnships.station.StationContent;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * "Loading and firing the cannon" (ALM4, docs/almanac.md "Scenes"; the cannon of design.md §8.2), on the schematic
 * {@code assets/pirates_n_ships/ponder/cannon_loading.nbt} ({@code art/structures/ponder/cannon_loading.py}, PND6b: a
 * small vessel of the ship set afloat, bow north, deck on y 5; the cannon's master at [4, 6, 6] facing west through
 * the bulwark gun port in her port side, its rear at [5, 6, 6], the powder barrel at [5, 6, 8] and the shot chest at
 * [5, 6, 4], a twin gun to starboard).
 *
 * <p>The cannon steps through its real block states ({@link CannonBlock#LOAD}: empty, powder, loaded, empty again
 * after the shot; {@link CannonBlock#SHOT} ball), so the carriage model shows the rammer once powder is in, exactly as
 * in the game; the aim step tilts the barrel through the block entity's elevation step. The muzzle flash and smoke
 * sit where {@link CannonRules#muzzle} puts the muzzle; CAN4b: a push on the rear trains the gun a step and a sneak-use
 * centres it. CAN5: the shot throws the carriage back on its block entity's offset and a gunner pushes it home, the
 * offset easing back to the port step by step. About 40 seconds (800 ticks).
 */
final class CannonLoadingScene {

    /** The gun's master ({@code cannon_loading.py}): it fires to port, west. */
    static final BlockPos MASTER = new BlockPos(4, 6, 6);
    /** CAN5: the drawn recoil ({@code cannons.recoil_blocks}' default) and the gunner's run-out in scene ticks. */
    static final double RECOIL = 0.6;
    static final int RUN_OUT_TICKS = 60;
    /** The set is 13 blocks square: the view is scaled to keep it and the text on the screen. */
    static final float SCALE = 0.7f;

    private CannonLoadingScene() {
    }

    static void program(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title(CannonLoadingText.SCENE, CannonLoadingText.TITLE);
        scene.configureBasePlate(0, 0, 13);
        scene.scaleSceneView(SCALE);
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().layersFrom(1), Direction.DOWN);
        scene.idle(15);

        BlockPos master = MASTER;
        Selection gun = util.select().fromTo(MASTER.getX(), MASTER.getY(), MASTER.getZ(), MASTER.getX() + 1, MASTER.getY(),
                MASTER.getZ());
        Vec3 gunTop = util.vector().topOf(master);
        Vec3 muzzle = CannonRules.muzzle(master.getX(), master.getY(), master.getZ(),
                CannonRules.muzzleDirection(-1, 0, 0));

        // the gun
        say(scene.overlay().showOutlineWithText(gun, 70), Line.GUN)
                .colored(PonderPalette.WHITE)
                .pointAt(gunTop)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(70);

        // the order
        say(scene.overlay().showText(60), Line.ORDER)
                .independent(10);
        scene.idle(70);

        // powder
        scene.overlay().showControls(gunTop, Pointing.DOWN, 40).rightClick().withItem(new ItemStack(Items.GUNPOWDER));
        scene.idle(10);
        scene.world().modifyBlock(master, s -> s.setValue(CannonBlock.LOAD, CannonLoad.POWDER), false);
        say(scene.overlay().showText(60), Line.POWDER)
                .pointAt(gunTop)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(70);

        // shot
        scene.overlay().showControls(gunTop, Pointing.DOWN, 40).rightClick()
                .withItem(SceneKit.item("cannonball"));
        scene.idle(10);
        scene.world().modifyBlock(master, s -> s.setValue(CannonBlock.LOAD, CannonLoad.LOADED)
                .setValue(CannonBlock.SHOT, ShotKind.BALL), false);
        say(scene.overlay().showText(60), Line.BALL)
                .pointAt(gunTop)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(70);

        // rammed home: the carriage model already shows the rammer since the powder went in
        say(scene.overlay().showOutlineWithText(gun, 60), Line.RAM)
                .colored(PonderPalette.GREEN)
                .pointAt(gunTop)
                .placeNearTarget();
        scene.idle(60);

        // aim: one step up and back to level
        scene.overlay().showControls(gunTop, Pointing.DOWN, 40).rightClick().whileSneaking();
        scene.idle(10);
        stepElevation(scene, master, true);
        say(scene.overlay().showText(60), Line.AIM)
                .pointAt(gunTop)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(45);
        stepElevation(scene, master, false);
        scene.idle(15);

        // traverse (CAN4b): a push on the rear's side trains the gun a step that way, a sneak-use centres it
        Vec3 rearSide = util.vector().of(MASTER.getX() + 1.5, MASTER.getY() + 0.6, MASTER.getZ() + 0.9);
        scene.overlay().showControls(rearSide, Pointing.DOWN, 40).rightClick();
        scene.idle(10);
        stepTraverse(scene, master, -1);
        say(scene.overlay().showText(70), Line.TRAVERSE)
                .pointAt(rearSide)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(50);
        scene.overlay().showControls(rearSide, Pointing.DOWN, 30).rightClick().whileSneaking();
        scene.idle(10);
        stepTraverse(scene, master, 0);
        scene.idle(20);

        // fire
        scene.overlay().showControls(gunTop, Pointing.DOWN, 30).rightClick();
        scene.idle(15);
        fire(scene, util, master, muzzle);
        say(scene.overlay().showText(60), Line.FIRE)
                .pointAt(muzzle)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(70);

        // recoil: the push goes against the barrel, onto the ship
        Vec3 breech = util.vector().centerOf(MASTER.east());
        scene.overlay().showBigLine(PonderPalette.RED, breech, breech.add(2.5, 0, 0), 60);
        say(scene.overlay().showText(60), Line.RECOIL)
                .colored(PonderPalette.RED)
                .pointAt(breech.add(2.5, 0, 0))
                .placeNearTarget();
        scene.idle(60);

        // CAN5: the gun stays back; a gunner behind the trail runs it out to the port again
        AtomicReference<CrewMember> gunner = new AtomicReference<>();
        Vec3 trail = new Vec3(MASTER.getX() + 2.0 + RECOIL + 0.4, MASTER.getY(), MASTER.getZ() + 0.5);
        scene.world().createEntity(level -> {
            CrewMember c = new CrewMember(StationContent.CREW_MEMBER.get(), level);
            SceneKit.place(c, trail, SceneKit.yaw(-1, 0));
            gunner.set(c);
            return c;
        });
        scene.idle(10);
        say(scene.overlay().showText(90), Line.RUN_OUT)
                .pointAt(gunTop)
                .placeNearTarget()
                .attachKeyFrame();
        SceneKit.walk(scene, gunner, trail, trail.add(-RECOIL, 0, 0), RUN_OUT_TICKS);
        SceneKit.everyTick(scene, RUN_OUT_TICKS, (s, t, total) -> {
            double along = -RECOIL * (1.0 - (t + 1) / (double) total);
            SceneKit.editBlockEntity(s, master, tag -> tag.putFloat("offset_along", (float) along));
        });
        scene.idle(RUN_OUT_TICKS + 30);
        scene.markAsFinished();
    }

    /** Sets the window's text to {@code line} (Ponder shared text: explicit lang keys, see {@link CannonLoadingText}). */
    private static TextElementBuilder say(TextElementBuilder window, Line line) {
        return window.sharedText(line.key());
    }

    /** One elevation step up or down on the gun's block entity (the renderer eases the barrel to it). */
    private static void stepElevation(SceneBuilder scene, BlockPos master, boolean up) {
        scene.world().modifyBlockEntity(master, CannonBlockEntity.class, be -> be.setElevationStep(
                CannonRules.stepElevation(be.elevationStep(), CannonConfig.ELEVATION_STEPS.get(), up)));
    }

    /** CAN4b: trains the gun to traverse step {@code step} on its block entity (the renderer turns it there). */
    private static void stepTraverse(SceneBuilder scene, BlockPos master, int step) {
        scene.world().modifyBlockEntity(master, CannonBlockEntity.class, be -> be.setTraverseStep(step));
    }

    /** The shot: the barrel empties, flash, flame and smoke at the muzzle, and the ball leaves to port (west). */
    private static void fire(SceneBuilder scene, SceneBuildingUtil util, BlockPos master, Vec3 muzzle) {
        scene.world().modifyBlock(master, s -> s.setValue(CannonBlock.LOAD, CannonLoad.EMPTY)
                .setValue(CannonBlock.SHOT, ShotKind.BALL), false);
        ParticleEmitter flash = scene.effects().simpleParticleEmitter(ParticleTypes.FLASH, Vec3.ZERO);
        ParticleEmitter flame = scene.effects().simpleParticleEmitter(ParticleTypes.FLAME, util.vector().of(-0.08, 0.02, 0));
        ParticleEmitter blast = scene.effects().simpleParticleEmitter(ParticleTypes.EXPLOSION, Vec3.ZERO);
        ParticleEmitter smoke = scene.effects().particleEmitterWithinBlockSpace(ParticleTypes.LARGE_SMOKE,
                util.vector().of(-0.03, 0.04, 0));
        ParticleEmitter puff = scene.effects().simpleParticleEmitter(ParticleTypes.POOF, util.vector().of(-0.12, 0.01, 0));
        scene.effects().emitParticles(muzzle, flash, 1, 1);
        scene.effects().emitParticles(muzzle, flame, 12, 1);
        scene.effects().emitParticles(muzzle.add(-0.5, 0, 0), blast, 1, 1);
        scene.effects().emitParticles(muzzle, puff, 16, 1);
        scene.effects().emitParticles(muzzle, smoke, 6, 6);
        scene.world().createItemEntity(muzzle, util.vector().of(-0.6, 0.08, 0),
                SceneKit.item("cannonball"));
        // CAN5: the carriage jumps back on its wheels and stays there
        scene.world().modifyBlockEntity(master, CannonBlockEntity.class, be -> be.setOffset(-RECOIL, 0));
    }
}
