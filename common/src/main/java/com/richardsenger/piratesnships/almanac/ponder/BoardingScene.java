package com.richardsenger.piratesnships.almanac.ponder;

import com.richardsenger.piratesnships.almanac.ponder.CrewSceneText.Boarding;
import com.richardsenger.piratesnships.combat.boarding.BoardingContent;
import com.richardsenger.piratesnships.combat.boarding.BoardingPlankBlock;
import com.richardsenger.piratesnships.combat.boarding.PlankRun;
import com.richardsenger.piratesnships.combat.melee.rules.AttackKind;
import com.richardsenger.piratesnships.combat.melee.rules.Phase;
import com.richardsenger.piratesnships.crew.npc.CrewMember;
import com.richardsenger.piratesnships.law.flag.FlagKind;
import com.richardsenger.piratesnships.mob.MeleePose;
import com.richardsenger.piratesnships.mob.MobContent;
import com.richardsenger.piratesnships.mob.entity.Pirate;
import com.richardsenger.piratesnships.station.StationContent;
import com.richardsenger.piratesnships.station.order.WhistleOrder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.ParticleEmitter;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static com.richardsenger.piratesnships.almanac.ponder.SceneKit.say;

/**
 * "Boarding" (PND2, docs/almanac.md "Scenes"; the grappling hook of combat/grapple, the boarding plank of
 * combat/boarding, the swordplay of combat/melee and the capture of worldsim/materialize, design.md §8.3, §8.4), on the
 * schematic {@code assets/pirates_n_ships/ponder/boarding.nbt} ({@code art/structures/ponder/boarding.py}, PND6b: two
 * small boats of the ship set lying on shallow sea, bows north, decks on y 5 with our bulwark on y 6: ours x 1..5 and a
 * pirate boat x 10..14, gangway gaps facing each other at z 6, her Jolly Roger at [12, 6, 9]; her section is her cells
 * exactly, {@link #THEIRS}).
 *
 * <p>The hook is the item on a drawn arc (the game's hook entity needs its thrower), the haul moves the pirate ship's
 * section three blocks west (an element transform, not Sable: in the game both hulls move toward each other). The
 * plank is the real run of {@link BoardingPlankBlock} states from {@link PlankRun}'s rule (BRD4) for this gap: two level cells from
 * the top of our gunwale, the tip on hers. The pirates telegraph their blows through the melee pose the server would
 * sync ({@link SceneSync#melee}); the player is not drawn, only the clicks. BRD3: the whistle's "Board!" sends a hand
 * across the plank ({@link #BOARDER_PATH}: our deck, our gunwale's top, the board, her deck), and he takes the second
 * pirate. About 40 seconds.
 */
final class BoardingScene {

    /**
     * Our deck edge at the gangway gap the plank is laid from, and the run's two cells (deck top to deck top: clicking
     * the top face starts the run one block up and one out).
     */
    static final BlockPos GUNWALE = new BlockPos(5, 5, 6);
    static final List<BlockPos> RUN = List.of(new BlockPos(6, 6, 6), new BlockPos(7, 6, 6));
    /** How far the pirate boat comes in (blocks west). */
    static final int HAUL = 3;
    static final BlockPos THEIR_POLE = new BlockPos(12, 6, 9);
    /** The pirate boat of the set ({@code boarding.py}), lying on the water: her section is her cells exactly. */
    static final SetShip THEIRS = SetShip.vessel(12, 2, 9, 2, -1, 3, 5);
    /** The set is 15 blocks wide: the view is scaled to keep it and the text on the screen. */
    static final float SCALE = 0.65f;
    /**
     * BRD3: the way a boarder walks: from our deck onto the top of our gunwale, along the plank's board (one row up, on the
     * {@link #RUN} cells) and onto her deck beyond its tip. Feet heights: decks 6.0, the board 6.125.
     */
    static final List<Vec3> BOARDER_PATH = List.of(new Vec3(3.5, 6.0, 6.5), new Vec3(5.5, 6.0, 6.5),
            new Vec3(6.5, 6.125, 6.5), new Vec3(7.5, 6.125, 6.5), new Vec3(8.5, 6.0, 6.5));
    /** Where the second boarder steps aside on her deck to take the second pirate. */
    static final Vec3 BOARDER_STAND = new Vec3(9.5, 6.0, 7.0);

    private BoardingScene() {
    }

    static void program(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title(CrewSceneText.BOARDING, Boarding.TITLE);
        scene.configureBasePlate(0, 0, 15);
        scene.scaleSceneView(SCALE);
        scene.showBasePlate();
        scene.idle(10);

        Selection theirs = THEIRS.cells(util);
        scene.world().showSection(util.select().layersFrom(1).substract(theirs), Direction.DOWN);
        scene.idle(10);
        ElementLink<WorldSectionElement> theirLink = scene.world().showIndependentSection(theirs, Direction.DOWN);
        SceneFlags.fly(scene, THEIR_POLE, FlagKind.JOLLY_ROGER);
        scene.idle(15);

        // the hook flies onto her gunwale
        Vec3 deck = util.vector().of(4.5, 7.4, 6.5);
        Vec3 bite = util.vector().of(10.5, 7.05, 7.5);
        scene.overlay().showControls(util.vector().of(4.5, 6.0, 6.5), Pointing.DOWN, 25).rightClick()
                .withItem(SceneKit.item("grappling_hook"));
        scene.idle(10);
        AtomicReference<ItemEntity> hook = new AtomicReference<>();
        scene.world().createEntity(level -> SceneKit.floatingItem(level, deck, SceneKit.item("grappling_hook"), hook));
        SceneKit.fly(scene, hook, deck, bite, 2.0, 16);
        scene.overlay().showLine(PonderPalette.OUTPUT, deck, bite, 50);
        say(scene.overlay().showText(55), Boarding.HOOK)
                .pointAt(bite)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(60);

        // hauling alongside: she comes in, the hook with her
        Vec3 hauled = bite.add(-HAUL, 0, 0);
        scene.world().moveSection(theirLink, util.vector().of(-HAUL, 0, 0), 60);
        SceneKit.everyTick(scene, 60, (s, t, total) -> {
            ItemEntity e = hook.get();
            if (e != null) {
                Vec3 p = SceneKit.lerp(bite, hauled, (t + 1) / (double) total);
                e.setPos(p.x, p.y, p.z);
            }
        });
        SceneKit.arrow(scene, PonderPalette.WHITE, util.vector().of(13.5, 8.0, 12.0), util.vector().of(10.5, 8.0, 12.0), 60);
        say(scene.overlay().showText(70), Boarding.HAUL)
                .pointAt(util.vector().of(7.5, 6.5, 6.5))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(62);
        scene.overlay().showLine(PonderPalette.OUTPUT, deck, hauled, 300);
        scene.idle(10);

        // the plank, from the top of our gunwale onto hers
        scene.overlay().showControls(util.vector().topOf(GUNWALE), Pointing.DOWN, 30).rightClick()
                .withItem(SceneKit.item("boarding_plank"));
        scene.idle(10);
        for (int i = 0; i < RUN.size(); i++) {
            int segment = i;
            SceneKit.setLater(scene, util.select().position(RUN.get(i)), () -> plank(segment, RUN.size()), false);
            scene.idle(4);
        }
        say(scene.overlay().showText(60), Boarding.PLANK)
                .pointAt(util.vector().topOf(RUN.get(0)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(65);
        scene.overlay().showOutline(PonderPalette.GREEN, "plank", util.select().fromTo(RUN.get(0), RUN.get(1)), 55);
        say(scene.overlay().showText(55), Boarding.LAID)
                .colored(PonderPalette.GREEN)
                .pointAt(util.vector().topOf(RUN.get(1)))
                .placeNearTarget();
        scene.idle(60);

        // her crew turns out
        AtomicReference<Pirate> first = new AtomicReference<>();
        AtomicReference<Pirate> second = new AtomicReference<>();
        Vec3 firstAt = util.vector().of(8.5, 6.0, 5.5);
        Vec3 secondAt = util.vector().of(9.5, 6.0, 7.8);
        scene.world().createEntity(level -> pirate(level, firstAt, first));
        scene.world().createEntity(level -> pirate(level, secondAt, second));
        scene.idle(10);

        // BRD3: "Board!" on the whistle: a hand crosses the plank onto her deck
        AtomicReference<CrewMember> mate = new AtomicReference<>();
        scene.world().createEntity(level -> crew(level, BOARDER_PATH.get(0), mate));
        scene.overlay().showControls(util.vector().of(3.5, 8.4, 6.5), Pointing.DOWN, 20)
                .withItem(new ItemStack(BuiltInRegistries.ITEM.get(WhistleOrder.BOARD.icon().id()))); // ART19: the Board entry's icon is an item
        say(scene.overlay().showText(70), Boarding.BOARD)
                .pointAt(util.vector().of(6.5, 6.4, 6.5))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(8);
        cross(scene, mate, BOARDER_PATH, 6);
        SceneKit.walk(scene, mate, BOARDER_PATH.get(BOARDER_PATH.size() - 1), BOARDER_STAND, 8);
        scene.idle(8);

        // crossing
        SceneKit.path(scene, PonderPalette.WHITE, List.of(util.vector().of(3.5, 6.3, 6.5), util.vector().of(5.5, 6.3, 6.5),
                util.vector().of(7.5, 6.45, 6.5)), 55);
        SceneKit.arrow(scene, PonderPalette.WHITE, util.vector().of(7.5, 6.45, 6.5), util.vector().of(8.4, 6.3, 6.5), 55);
        say(scene.overlay().showText(55), Boarding.CROSS)
                .pointAt(util.vector().of(6.5, 6.4, 6.5))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(60);

        // the fight: her men telegraph, you strike
        say(scene.overlay().showText(110), Boarding.FIGHT)
                .colored(PonderPalette.RED)
                .pointAt(firstAt.add(0, 1.9, 0))
                .placeNearTarget()
                .attachKeyFrame();
        duel(scene, first, firstAt, AttackKind.SLASH);
        duel(scene, first, firstAt, AttackKind.THRUST);
        fall(scene, first, firstAt);
        // the second pirate falls to the boarder beside him: the crew fence by the same rules
        SceneKit.focus(scene, secondAt.add(0, 1.0, 0));
        say(scene.overlay().showText(60), Boarding.CREW_FIGHT)
                .pointAt(BOARDER_STAND.add(0, 1.9, 0))
                .placeNearTarget();
        duelByCrew(scene, second, mate, BOARDER_STAND, secondAt);
        fall(scene, second, secondAt, false);
        scene.idle(10);

        // the prize
        scene.overlay().showOutline(PonderPalette.GREEN, "prize", theirsAfterHaul(util), 70);
        say(scene.overlay().showText(70), Boarding.PRIZE)
                .colored(PonderPalette.GREEN)
                .pointAt(util.vector().of(9.5, 6.2, 5.5))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(75);
        say(scene.overlay().showText(60), Boarding.LAW)
                .pointAt(util.vector().topOf(THEIR_POLE.west(HAUL)))
                .placeNearTarget();
        scene.idle(65);


        // the hulls part: the plank breaks
        SceneKit.discard(scene, hook);
        scene.world().moveSection(theirLink, util.vector().of(2, 0, 0), 30);
        scene.idle(18);
        SceneKit.setLater(scene, util.select().fromTo(RUN.get(0), RUN.get(1)), Blocks.AIR::defaultBlockState, true);
        scene.world().createItemEntity(util.vector().centerOf(RUN.get(0)), util.vector().of(0, 0.1, 0),
                SceneKit.item("boarding_plank"));
        say(scene.overlay().showText(55), Boarding.PART)
                .pointAt(util.vector().centerOf(RUN.get(0)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(60);
        scene.markAsFinished();
    }

    /** Segment {@code segment} of a run of {@code length} going east (a bare cell draws its own flat board, BRD4). */
    static BlockState plank(int segment, int length) {
        return BoardingContent.PLANK.get().segment(Direction.EAST, segment);
    }

    /** Where her hull lies once hauled alongside. */
    private static Selection theirsAfterHaul(SceneBuildingUtil util) {
        return new SetShip(THEIRS.cx() - HAUL, THEIRS.bow(), THEIRS.hw(), THEIRS.keel(), THEIRS.floor(), THEIRS.deck())
                .cells(util);
    }

    private static Pirate pirate(net.minecraft.world.level.Level level, Vec3 at, AtomicReference<Pirate> ref) {
        Pirate p = new Pirate(MobContent.PIRATE.get(), level);
        p.setItemSlot(EquipmentSlot.MAINHAND, SceneKit.item("cutlass"));
        SceneKit.place(p, at, SceneKit.yaw(-1, 0));
        ref.set(p);
        return p;
    }

    /** A hand of ours with a cutlass, at {@code at} facing east (her side). */
    private static CrewMember crew(net.minecraft.world.level.Level level, Vec3 at, AtomicReference<CrewMember> ref) {
        CrewMember c = new CrewMember(StationContent.CREW_MEMBER.get(), level);
        c.setItemSlot(EquipmentSlot.MAINHAND, SceneKit.item("cutlass"));
        SceneKit.place(c, at, SceneKit.yaw(1, 0));
        ref.set(c);
        return c;
    }

    /** Walks {@code ref} along {@code path}, one leg after another, {@code ticksPerLeg} each (the scene waits for it). */
    private static void cross(SceneBuilder scene, AtomicReference<? extends net.minecraft.world.entity.Entity> ref, List<Vec3> path,
                              int ticksPerLeg) {
        for (int i = 0; i + 1 < path.size(); i++) {
            SceneKit.walk(scene, ref, path.get(i), path.get(i + 1), ticksPerLeg);
            scene.idle(ticksPerLeg);
        }
    }

    /** One exchange of a boarder with a pirate: the pirate winds up and swings, the boarder's blow makes him flinch. */
    private static void duelByCrew(SceneBuilder scene, AtomicReference<Pirate> ref, AtomicReference<CrewMember> boarder,
                                   Vec3 boarderAt, Vec3 pirateAt) {
        SceneKit.once(scene, s -> {
            CrewMember c = boarder.get();
            if (c != null) SceneKit.place(c, boarderAt, SceneKit.yaw(pirateAt.x - boarderAt.x, pirateAt.z - boarderAt.z));
            SceneSync.melee(ref.get(), new MeleePose(Phase.WINDUP, AttackKind.SLASH, false, 8));
        });
        scene.idle(8);
        SceneKit.once(scene, s -> SceneSync.melee(ref.get(), new MeleePose(Phase.ACTIVE, AttackKind.SLASH, false, 4)));
        scene.idle(4);
        SceneKit.once(scene, s -> {
            SceneSync.melee(ref.get(), new MeleePose(Phase.RECOVERY, AttackKind.SLASH, false, 10));
            CrewMember c = boarder.get();
            if (c != null) c.swing(InteractionHand.MAIN_HAND);
        });
        scene.idle(6);
        SceneKit.once(scene, s -> {
            if (ref.get() != null) {
                ref.get().hurtDuration = 10;
                ref.get().hurtTime = 10;
            }
        });
        scene.idle(10);
        SceneKit.once(scene, s -> SceneSync.melee(ref.get(), MeleePose.IDLE));
        scene.idle(4);
    }

    /** One exchange: the pirate winds up and swings ({@link MeleePose}), you strike back and he flinches. */
    private static void duel(SceneBuilder scene, AtomicReference<Pirate> ref, Vec3 at, AttackKind attack) {
        SceneKit.once(scene, s -> SceneSync.melee(ref.get(), new MeleePose(Phase.WINDUP, attack, false, 8)));
        scene.idle(8);
        SceneKit.once(scene, s -> SceneSync.melee(ref.get(), new MeleePose(Phase.ACTIVE, attack, false, 4)));
        scene.idle(4);
        SceneKit.once(scene, s -> SceneSync.melee(ref.get(), new MeleePose(Phase.RECOVERY, attack, false, 10)));
        scene.overlay().showControls(at.add(0, 2.3, 0), Pointing.DOWN, 12).leftClick().withItem(SceneKit.item("cutlass"));
        scene.idle(6);
        SceneKit.once(scene, s -> {
            if (ref.get() != null) {
                ref.get().hurtDuration = 10;
                ref.get().hurtTime = 10;
            }
        });
        scene.idle(10);
        SceneKit.once(scene, s -> SceneSync.melee(ref.get(), MeleePose.IDLE));
        scene.idle(4);
    }

    /** The last blow: he goes down. */
    private static void fall(SceneBuilder scene, AtomicReference<Pirate> ref, Vec3 at) {
        fall(scene, ref, at, true);
    }

    /** The last blow, yours ({@code click}, the click shown) or a boarder's: he goes down. */
    private static void fall(SceneBuilder scene, AtomicReference<Pirate> ref, Vec3 at, boolean click) {
        if (click) {
            scene.overlay().showControls(at.add(0, 2.3, 0), Pointing.DOWN, 10).leftClick().withItem(SceneKit.item("cutlass"));
        }
        scene.idle(6);
        ParticleEmitter poof = scene.effects().simpleParticleEmitter(ParticleTypes.POOF, Vec3.ZERO);
        scene.effects().emitParticles(at.add(0, 0.8, 0), poof, 10, 1);
        SceneKit.discard(scene, ref);
        scene.idle(8);
    }
}
