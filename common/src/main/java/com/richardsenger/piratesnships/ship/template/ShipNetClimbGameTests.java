package com.richardsenger.piratesnships.ship.template;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.ship.rigging.RatlineNets;
import com.richardsenger.piratesnships.station.lookout.CrowsNestBlock;
import java.util.Collection;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;

/**
 * SHIP3: every ship template with a crow's nest climbs to it by its ratline nets (RL2), not by ladder ratlines. Each
 * template is placed on land in the test area as the placer places it (its structure, then its {@code nets} strung,
 * {@link ShipTemplatePlacer#stringNets}): every net of the definition is strung, and a mock player at the foot of the
 * aftmost port net (in the latch's cell over the rail) holds forward along the net, is carried up to the hoop under the
 * nest, steps over into the crow's nest without a jump, then walks back out over the hoop until the net catches him and
 * comes down to the rail or the deck (the pattern of {@link BrigGameTests#aPlayerClimbsANetToTheNestAndBackDown}).
 * On land the walk runs through vanilla collision at the test's own coordinates (Sable's plot collision is coarse at
 * high plot indices, ArmedShipGameTests); that the nets stand on an assembled ship is checked there and in
 * {@link BrigGameTests}.
 */
public final class ShipNetClimbGameTests {

    private static final String BATCH = "pirates_n_ships_ship_net_climb_";

    private ShipNetClimbGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(ShipNetClimbGameTests.class);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 500, batch = BATCH + "navy_sloop")
    public static void aPlayerClimbsTheNavySloopsNetToTheNest(GameTestHelper h) {
        climb(h, ShipTemplates.NAVY_SLOOP_ARMED_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 500, batch = BATCH + "pirate_sloop")
    public static void aPlayerClimbsThePirateSloopsNetToTheNest(GameTestHelper h) {
        climb(h, ShipTemplates.PIRATE_SLOOP_ARMED_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 500, batch = BATCH + "navy_brig")
    public static void aPlayerClimbsTheNavyBrigsNetToTheNest(GameTestHelper h) {
        climb(h, ShipTemplates.NAVY_BRIG_ARMED_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 500, batch = BATCH + "pirate_brig")
    public static void aPlayerClimbsThePirateBrigsNetToTheNest(GameTestHelper h) {
        climb(h, ShipTemplates.PIRATE_BRIG_ARMED_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 500, batch = BATCH + "cutter")
    public static void aPlayerClimbsTheCuttersNetToTheNest(GameTestHelper h) {
        climb(h, ShipTemplates.CUTTER_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 500, batch = BATCH + "navy_cutter")
    public static void aPlayerClimbsTheNavyCuttersNetToTheNest(GameTestHelper h) {
        climb(h, ShipTemplates.NAVY_CUTTER_ARMED_ID);
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_48, timeoutTicks = 500, batch = BATCH + "pirate_cutter")
    public static void aPlayerClimbsThePirateCuttersNetToTheNest(GameTestHelper h) {
        climb(h, ShipTemplates.PIRATE_CUTTER_ARMED_ID);
    }

    /** Places {@code id}'s structure on land at [19, 1, 8] of the test, strings its nets and returns the origin. */
    private static BlockPos onLand(GameTestHelper h, ResourceLocation id) {
        ServerLevel level = h.getLevel();
        ShipTemplate template = ShipTemplates.DEFAULTS.get(id);
        StructureTemplate t = level.getStructureManager().get(template.structure()).orElse(null);
        if (t == null) throw new GameTestAssertException("no " + template.structure() + " structure");
        BlockPos origin = h.absolutePos(new BlockPos(19, 1, 8));
        Vec3i size = t.getSize();
        for (int x = -2; x <= size.getX() + 1; x++) {
            for (int z = -2; z <= size.getZ() + 1; z++) {
                for (int y = 0; y <= size.getY() + 4; y++) {
                    BlockPos p = origin.offset(x, y, z);
                    if (level.getBlockState(p).is(Blocks.BARRIER)) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        t.placeInWorld(level, origin, origin, new StructurePlaceSettings(), level.getRandom(), Block.UPDATE_CLIENTS);
        int strung = ShipTemplatePlacer.stringNets(level, id, template, Rotation.NONE, origin);
        h.assertTrue(strung == template.nets().size(), id + ": " + strung + " of " + template.nets().size() + " nets strung");
        return origin;
    }

    /** The climb of {@code id}'s aftmost port net into the nest and back down (also MerchantCogGameTests, SHIP4b). */
    static void climb(GameTestHelper h, ResourceLocation id) {
        ShipTemplate template = ShipTemplates.DEFAULTS.get(id);
        h.assertTrue(template.nets().size() >= 2, id + " has no nets");
        BlockPos origin = onLand(h, id);
        ServerLevel level = h.getLevel();
        // the aftmost net on the port side (the lowest x), the nest one above the hoop beside it
        ShipTemplate.Net port = template.nets().stream()
                .filter(n -> n.a().getX() == template.nets().stream().mapToInt(m -> m.a().getX()).min().orElseThrow())
                .max(java.util.Comparator.comparingInt(n -> n.a().getZ())).orElseThrow();
        BlockPos latch = origin.offset(port.a());
        BlockPos hoop = origin.offset(port.b());
        BlockPos nest = null;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(hoop.above().relative(d)).getBlock() instanceof CrowsNestBlock) nest = hoop.above().relative(d);
        }
        h.assertTrue(nest != null, id + ": no nest beside the cell over the hoop " + port.b());
        RatlineNets.Net net = RatlineNets.netOf(level, latch);
        h.assertTrue(net != null, id + ": no net at the port latch " + port.a());
        BlockPos theNest = nest;
        float up = (float) Math.toDegrees(Math.atan2(-(net.ringB().x() - net.ringA().x()), net.ringB().z() - net.ringA().z()));
        double footY = port.a().getY();
        Player[] player = {null};
        String[] phase = {"up"};
        boolean[] caught = {false};
        int[] tick = {0};
        double[] highest = {0};
        h.onEachTick(() -> {
            int t = tick[0]++;
            if (t == 5) {
                Player p = h.makeMockPlayer(GameType.SURVIVAL);
                p.moveTo(net.ringA().x() + 0.55, net.ringA().y() + 0.05, net.ringA().z(), up, 0f);
                level.addFreshEntity(p);
                player[0] = p;
            }
            Player p = player[0];
            if (p == null || p.isRemoved()) return;
            p.setJumping(false); // never: the climb is continuous
            highest[0] = Math.max(highest[0], p.getY() - origin.getY());
            if (phase[0].equals("up")) {
                // along the net toward the mast, then off the hoop toward the nest
                p.setYRot(p.getY() < net.ringB().y() ? up
                        : (float) Math.toDegrees(Math.atan2(-(theNest.getX() + 0.5 - p.getX()), theNest.getZ() + 0.5 - p.getZ())));
                p.zza = 1f;
                if (p.blockPosition().equals(theNest) && p.onGround()) phase[0] = "down";
            } else {
                // back out over the hoop (away from the mast) until the net catches him, then let it lower him
                p.setYRot(Direction.WEST.toYRot());
                caught[0] |= p.onClimbable();
                p.zza = caught[0] ? 0f : 1f;
            }
        });
        h.succeedWhen(() -> {
            Player p = player[0];
            if (p == null) throw new GameTestAssertException("not spawned yet");
            Vec3 local = p.position().subtract(Vec3.atLowerCornerOf(origin));
            h.assertTrue(phase[0].equals("down"), id + ": not in the nest yet: at " + local + ", highest " + fmt(highest[0]));
            h.assertTrue(caught[0] && p.onGround() && local.y < footY + 0.6, id + ": not down yet: at " + local + ", caught " + caught[0]);
            Constants.LOG.info("[SHIP3] {}: up the port net into the nest and down again to y {}", id, fmt(local.y));
            p.discard();
        });
    }

    private static String fmt(double d) {
        return String.format(Locale.ROOT, "%.2f", d);
    }
}
