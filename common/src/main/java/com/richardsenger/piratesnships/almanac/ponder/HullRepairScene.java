package com.richardsenger.piratesnships.almanac.ponder;

import com.richardsenger.piratesnships.almanac.ponder.ShipSceneText.Repair;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.ParticleEmitter;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

import static com.richardsenger.piratesnships.almanac.ponder.SceneKit.say;

/**
 * "Patching a breach" (PND1, docs/almanac.md "Scenes"; the hull patch of ship/hull/pump, {@code HullPatchItem},
 * design.md §4.5), on the schematic {@code assets/pirates_n_ships/ponder/hull_repair.nbt}
 * ({@code art/structures/ponder/hull_repair.py}, PND6a: the set of "pumps and flooding", a small vessel of the ship
 * set afloat, holed at [9, 3, 7] in the starboard side of her pump compartment (x 4..8, z 5..7, rows y 3 and 4), flood
 * water on the compartment's floor row). The set opens on the watcher's side while the patch goes in
 * ({@link PumpsAndFloodingScene#cut}) and closes again at the end.
 *
 * <p>The patch sets the game's {@code hull_patch} block into the hole: the inflow stops at once, as in the game (there
 * is no repair time); the flood already inside stays. About 24 seconds.
 */
final class HullRepairScene {

    /** The set is 13 blocks square: the view is scaled to keep it and the text on the screen. */
    static final float SCALE = 0.7f;

    private HullRepairScene() {
    }

    static void program(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title(ShipSceneText.HULL_REPAIR, Repair.TITLE);
        scene.configureBasePlate(0, 0, 13);
        scene.scaleSceneView(SCALE);
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().layersFrom(1), Direction.DOWN);
        scene.idle(20);
        // the set opens on the watcher's side, so the compartment can be seen from the default camera
        SceneKit.Cut open = SceneKit.cutaway(scene, PumpsAndFloodingScene.cut(util));

        BlockPos breach = util.grid().at(9, 3, 7);
        Vec3 hole = util.vector().blockSurface(breach, Direction.WEST);
        ParticleEmitter spray = scene.effects().simpleParticleEmitter(ParticleTypes.SPLASH, util.vector().of(-0.1, 0.05, 0));
        scene.effects().emitParticles(hole, spray, 1.5f, 60);
        scene.overlay().showOutline(PonderPalette.RED, "breach", util.select().position(breach), 60);
        say(scene.overlay().showText(60), Repair.BREACH)
                .colored(PonderPalette.RED)
                .pointAt(hole)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(65);

        say(scene.overlay().showText(50), Repair.RECIPE)
                .independent(10);
        scene.idle(55);

        // the patch goes in from inside, aimed at the edge of the hole
        Vec3 edge = util.vector().blockSurface(util.grid().at(9, 4, 7), Direction.WEST);
        scene.overlay().showControls(edge.add(-0.4, 0.4, 0.3), Pointing.LEFT, 40).rightClick()
                .withItem(SceneKit.item("hull_patch"));
        say(scene.overlay().showText(60), Repair.AIM)
                .pointAt(edge)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(45);
        scene.world().setBlock(breach, SceneKit.block("hull_patch"), true);
        scene.idle(20);
        scene.overlay().showOutline(PonderPalette.GREEN, "breach", util.select().position(breach), 60);
        say(scene.overlay().showText(60), Repair.CLOSED)
                .colored(PonderPalette.GREEN)
                .pointAt(hole)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(65);

        say(scene.overlay().showText(50), Repair.WATER)
                .pointAt(util.vector().topOf(6, 3, 6))
                .placeNearTarget();
        scene.idle(55);
        say(scene.overlay().showText(55), Repair.ONLY)
                .independent(10);
        scene.idle(60);
        say(scene.overlay().showText(60), Repair.SWAP)
                .pointAt(hole)
                .placeNearTarget();
        scene.idle(60);
        // the set closes again
        SceneKit.restore(scene, open);
        scene.markAsFinished();
    }
}
