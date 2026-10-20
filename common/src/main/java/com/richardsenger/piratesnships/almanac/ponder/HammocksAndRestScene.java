package com.richardsenger.piratesnships.almanac.ponder;

import com.richardsenger.piratesnships.almanac.ponder.CrewSceneText.Rest;
import com.richardsenger.piratesnships.crew.hammock.HammockSeat;
import com.richardsenger.piratesnships.crew.hammock.SleepAxis;
import com.richardsenger.piratesnships.crew.npc.CrewMember;
import com.richardsenger.piratesnships.station.StationContent;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static com.richardsenger.piratesnships.almanac.ponder.SceneKit.say;

/**
 * "Hammocks and rest" (PND2, docs/almanac.md "Scenes"; crew/hammock and the morale rule of crew/morale, the sea cot of
 * ship/decor, design.md §7.1), on the schematic {@code assets/pirates_n_ships/ponder/hammocks_and_rest.nbt}
 * ({@code art/structures/ponder/hammocks_and_rest.py}, PND6b: a small vessel of the ship set afloat, bow north, deck on
 * y 5; below it the crew's berth between bulkheads, x 4..8, z 5..9, rows y 3 and 4: two hammocks facing east between
 * fence posts, feet at [5, 3, 5] and [5, 3, 7], and a sea cot at [5, 3, 9]).
 *
 * <p>The set opens on the watcher's side ({@link #cut}: the deck over the berth, the forward bulkhead and the port side
 * with the sea beside it, {@link SceneKit#cutaway}) while the action is below, and closes again at the end.
 *
 * <p>A sleeper lies where the hammock seat puts him ({@link HammockSeat#spot}: on the canvas where foot and head meet),
 * turned along the hammock by {@link SleepAxis#yaw}, in the sleep pose the server syncs. Night and dawn are shown by
 * a clock, not by the sky (Ponder has no time of day). About 27 seconds.
 */
final class HammocksAndRestScene {

    static final List<BlockPos> FEET = List.of(new BlockPos(5, 3, 5), new BlockPos(5, 3, 7));
    static final BlockPos COT = new BlockPos(5, 3, 9);
    /** Where the free hands wait at nightfall: east of the posts, beside their hammocks. */
    static final double START_X = 8.5;
    /** The set is 13 blocks square: the view is scaled to keep it and the text on the screen. */
    static final float SCALE = 0.7f;
    static final Direction FACING = Direction.EAST;

    private HammocksAndRestScene() {
    }

    /** Where a crew member lies in the hammock whose foot is at {@code foot}. */
    static Vec3 bunk(BlockPos foot) {
        return HammockSeat.spot(foot, FACING);
    }

    /**
     * What the cutaway opens: the port side from the sea to the bulwark beside the berth and its bulkheads (x 0..3,
     * z 4..10), the forward bulkhead and the fore hold with the deck over them (z 2..4) and the deck with its hatch over the berth (x 4..8,
     * z 5..9).
     */
    static Selection cut(SceneBuildingUtil util) {
        return util.select().fromTo(0, 1, 4, 3, 6, 10)
                .add(util.select().fromTo(4, 3, 2, 8, 6, 4))
                .add(util.select().fromTo(4, 5, 5, 8, 6, 9));
    }

    static void program(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title(CrewSceneText.HAMMOCKS_AND_REST, Rest.TITLE);
        scene.configureBasePlate(0, 0, 13);
        scene.scaleSceneView(SCALE);
        scene.showBasePlate();
        scene.idle(10);

        Selection posts = util.select().fromTo(4, 3, 5, 4, 3, 7).add(util.select().fromTo(7, 3, 5, 7, 3, 7));
        Selection hammocks = util.select().fromTo(5, 3, 5, 6, 3, 7);
        Selection cot = util.select().fromTo(COT, COT.east());
        scene.world().showSection(util.select().layersFrom(1).substract(posts).substract(hammocks).substract(cot),
                Direction.DOWN);
        scene.idle(15);
        // the berth is below deck: the set opens on the watcher's side
        SceneKit.Cut open = SceneKit.cutaway(scene, cut(util));
        scene.world().showSection(posts, Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(hammocks, Direction.DOWN);
        scene.idle(10);
        scene.overlay().showOutline(PonderPalette.GREEN, "posts", util.select().position(4, 3, 5)
                .add(util.select().position(7, 3, 5)), 60);
        say(scene.overlay().showText(60), Rest.HANG)
                .pointAt(util.vector().topOf(4, 3, 5))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(65);
        say(scene.overlay().showText(55), Rest.BUNKS)
                .pointAt(util.vector().topOf(5, 3, 7))
                .placeNearTarget();
        scene.idle(60);

        // nightfall: free hands turn in
        List<AtomicReference<CrewMember>> hands = List.of(new AtomicReference<>(), new AtomicReference<>());
        for (int i = 0; i < FEET.size(); i++) {
            AtomicReference<CrewMember> ref = hands.get(i);
            Vec3 start = util.vector().of(START_X, 3.0, 5.5 + 2 * i);
            scene.world().createEntity(level -> {
                CrewMember c = new CrewMember(StationContent.CREW_MEMBER.get(), level);
                SceneKit.place(c, start, SceneKit.yaw(-1, 0));
                ref.set(c);
                return c;
            });
        }
        scene.idle(10);
        scene.overlay().showControls(util.vector().of(6.0, 4.6, 4.5), Pointing.DOWN, 50).withItem(new ItemStack(Items.CLOCK));
        say(scene.overlay().showText(65), Rest.NIGHTFALL)
                .pointAt(util.vector().topOf(6, 3, 5))
                .placeNearTarget()
                .attachKeyFrame();
        for (int i = 0; i < FEET.size(); i++) {
            AtomicReference<CrewMember> ref = hands.get(i);
            SceneKit.walk(scene, ref, util.vector().of(START_X, 3.0, 5.5 + 2 * i), util.vector().of(7.6, 3.0, 5.6 + 2 * i), 15);
        }
        scene.idle(16);
        for (int i = 0; i < FEET.size(); i++) {
            AtomicReference<CrewMember> ref = hands.get(i);
            BlockPos foot = FEET.get(i);
            SceneKit.once(scene, s -> {
                CrewMember c = ref.get();
                if (c != null) {
                    SceneKit.place(c, bunk(foot), SleepAxis.yaw(FACING, null));
                    SceneSync.resting(c, true);
                }
            });
            SceneKit.focus(scene, bunk(foot).add(0, 0.3, 0));
        }
        scene.idle(55);

        // dawn: up again, and the night settles their morale
        scene.overlay().showControls(util.vector().of(6.0, 4.6, 4.5), Pointing.DOWN, 50).withItem(new ItemStack(Items.CLOCK));
        scene.idle(10);
        for (int i = 0; i < FEET.size(); i++) {
            AtomicReference<CrewMember> ref = hands.get(i);
            Vec3 up = util.vector().of(7.6, 3.0, 5.6 + 2 * i);
            SceneKit.once(scene, s -> {
                CrewMember c = ref.get();
                if (c != null) {
                    SceneSync.resting(c, false);
                    SceneKit.place(c, up, SceneKit.yaw(1, 0));
                }
            });
        }
        say(scene.overlay().showText(70), Rest.DAWN)
                .colored(PonderPalette.GREEN)
                .pointAt(util.vector().of(7.6, 4.9, 5.6))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(75);
        say(scene.overlay().showText(60), Rest.DUTY)
                .pointAt(util.vector().of(7.6, 4.9, 7.6))
                .placeNearTarget();
        scene.idle(65);
        hands.forEach(ref -> SceneKit.discard(scene, ref));

        // you sleep there too, and in the sea cot
        scene.overlay().showControls(util.vector().topOf(6, 3, 5), Pointing.DOWN, 40).rightClick();
        say(scene.overlay().showText(60), Rest.PLAYER)
                .pointAt(util.vector().topOf(6, 3, 5))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(65);
        scene.world().showSection(cot, Direction.DOWN);
        scene.idle(10);
        scene.overlay().showControls(util.vector().topOf(COT.east()), Pointing.DOWN, 40).rightClick();
        say(scene.overlay().showText(60), Rest.COT)
                .pointAt(util.vector().topOf(COT))
                .placeNearTarget();
        scene.idle(65);
        SceneKit.restore(scene, open);
        scene.markAsFinished();
    }
}
