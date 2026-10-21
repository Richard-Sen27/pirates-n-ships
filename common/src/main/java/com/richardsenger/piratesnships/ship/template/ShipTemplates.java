package com.richardsenger.piratesnships.ship.template;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.data.DefinitionType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

/**
 * The ship template definitions (server only: the client never needs them). Our defaults are written by datagen;
 * their structures come from {@code art/schematics/} through {@code tools/schem_to_structure.py}.
 */
public final class ShipTemplates {

    public static final DefinitionType<ShipTemplate> TYPE = DefinitionType.create("ship_template", ShipTemplate.CODEC);

    public static final ResourceLocation STARTER_SLOOP_ID = Constants.id("starter_sloop");

    /**
     * The generated sloops' triangular sails, rigged on placement (SHIP5, art/schematics/starter_sloop.py): the jib from the
     * head cleat above the upper yard [4, 18, 12] to the bowsprit cleat [4, 7, 1] (its clew below the lower yard
     * [4, 8, 12], 55 blocks²) and the boomed mainsail from the head cleat on the mast's after face [4, 18, 14] to the tack
     * cleat on the taffrail post [4, 10, 27] (its boom at [4, 10, 14], 52 blocks²). Before SHIP5 no sloop named a stay, so
     * her jib's cleats stood bare and no sloop ever showed a triangular sail.
     */
    public static final List<ShipTemplate.Stay> SLOOP_STAYS = List.of(
            new ShipTemplate.Stay(new BlockPos(4, 18, 12), new BlockPos(4, 7, 1)),
            new ShipTemplate.Stay(new BlockPos(4, 18, 14), new BlockPos(4, 10, 27)));

    /**
     * The basic sloop's jib (SHIP5, art/schematics/starter_sloop_basic_rig.py): head cleat above the upper yard
     * [4, 17, 12], clew below the lower [4, 9, 12], tack on the bowsprit [4, 7, 1], 44 blocks².
     */
    public static final List<ShipTemplate.Stay> SLOOP_BASIC_STAYS = List.of(
            new ShipTemplate.Stay(new BlockPos(4, 17, 12), new BlockPos(4, 7, 1)));

    /**
     * The human's starter sloop (art/schematics/starter_sloop.schem): 9×21×29, bow to the north, helm on the
     * quarterdeck. Waterline row 2: keel (0) and bottom (1) and the lowest hold row under water, the wale (3) above.
     */
    public static final ShipTemplate STARTER_SLOOP = new ShipTemplate(Constants.id("ships/starter_sloop"),
            nameKey(STARTER_SLOOP_ID), Optional.of(new BlockPos(4, 8, 22)), Optional.of(2), Direction.NORTH, 400, true, List.of(),
            ShipTemplates.SLOOP_STAYS);

    public static final ResourceLocation STARTER_SLOOP_BASIC_ID = Constants.id("starter_sloop_basic");

    /**
     * The human's basic starter sloop (art/schematics/starter_sloop_basic.schem): the same 9×21×29 hull and helm as
     * {@link #STARTER_SLOOP}, but less fitted out (no cleats; the yards sit in front of a continuous mast), so it is
     * cheaper. Same hull rows, so the same waterline row 2.
     */
    public static final ShipTemplate STARTER_SLOOP_BASIC = new ShipTemplate(Constants.id("ships/starter_sloop_basic"),
            nameKey(STARTER_SLOOP_BASIC_ID), Optional.of(new BlockPos(4, 8, 22)), Optional.of(2), Direction.NORTH, 300, true, List.of(),
            ShipTemplates.SLOOP_BASIC_STAYS);

    /**
     * The armed sloops' ratline nets (SHIP3, art/schematics/starter_sloop.py): a fan of three strands on each side, from
     * the railing latches on the quarterdeck's side rails (x 0 and 8, y 9, z 19, 21, 23: two apart, so a strand leaving
     * its latch through the north face finds the next cell free) up to the mast hoops under the crow's nest (x 3 and 5,
     * y 19, z 13).
     */
    public static final List<ShipTemplate.Net> SLOOP_NETS = fans(new int[][] {{0, 3}, {8, 5}}, 9, new int[] {19, 21, 23},
            new BlockPos(0, 19, 13));

    public static final ResourceLocation NAVY_SLOOP_ARMED_ID = Constants.id("navy_sloop_armed");

    /**
     * The navy patrols' sloop (WS4c, art/schematics/navy_sloop_armed.py): {@link #STARTER_SLOOP} with two cannons a side
     * in the waist, firing through gun ports cut in the bulwark, and a shot locker (barrel) in the hold beside the mast
     * at [4, 3, 14], within the gun crews' supply range of all four guns; TPL2: a crow's nest on the mast top at
     * [4, 20, 13] and the flag on a taffrail staff; SHIP3: mast hoops under the nest and railing latches on the
     * quarterdeck's side rails, the {@link #SLOOP_NETS} strung between them on placement (they replaced RL1's ladder
     * ratlines). Same hull, helm and waterline. Not sold at the shipwright.
     */
    public static final ShipTemplate NAVY_SLOOP_ARMED = new ShipTemplate(Constants.id("ships/navy_sloop_armed"),
            nameKey(NAVY_SLOOP_ARMED_ID), Optional.of(new BlockPos(4, 8, 22)), Optional.of(2), Direction.NORTH, 0, false,
            SLOOP_NETS, SLOOP_STAYS);

    public static final ResourceLocation PIRATE_SLOOP_ARMED_ID = Constants.id("pirate_sloop_armed");

    /** The pirate raiders' sloop (WS4c): the same hull, guns and nets as {@link #NAVY_SLOOP_ARMED}. Not sold at the shipwright. */
    public static final ShipTemplate PIRATE_SLOOP_ARMED = new ShipTemplate(Constants.id("ships/pirate_sloop_armed"),
            nameKey(PIRATE_SLOOP_ARMED_ID), Optional.of(new BlockPos(4, 8, 22)), Optional.of(2), Direction.NORTH, 0, false,
            SLOOP_NETS, SLOOP_STAYS);

    /** The brig's helm on the quarterdeck (SHIP1, art/schematics/brig.py; SHIP2 lowered the quarterdeck to y 9). */
    public static final BlockPos BRIG_HELM = new BlockPos(4, 10, 27);
    /**
     * The brig's waterline row: the keel (0), the bottom (1) and the hold (2..4) under water, the gun ports (6) clear of
     * the sea (SHIP2: with her ballast she settles with about five rows under water, the surface at the gun deck floor
     * (5), BrigTrimGameTests).
     */
    public static final int BRIG_WATERLINE = 4;

    public static final ResourceLocation BRIG_ID = Constants.id("brig");

    /**
     * The brigs' triangular sails, rigged on placement (SHIP5, art/schematics/brig.py): the jib from the head cleat on the
     * fore masthead [4, 23, 10] to the bowsprit cleat [4, 10, 1] (its clew [4, 10, 10], 58.5 blocks²) and the boomed
     * spanker from the head cleat on the main mast's after face [4, 24, 20] to the tack cleat on the taffrail post
     * [4, 12, 30] (its boom at [4, 12, 20], 60 blocks²).
     */
    public static final List<ShipTemplate.Stay> BRIG_STAYS = List.of(
            new ShipTemplate.Stay(new BlockPos(4, 23, 10), new BlockPos(4, 10, 1)),
            new ShipTemplate.Stay(new BlockPos(4, 24, 20), new BlockPos(4, 12, 30)));

    /**
     * The brig (SHIP1, reworked in SHIP2, art/schematics/brig.py): two masts with two square sails each and a jib,
     * 9×28×32, bow to the north; ballast stones in the bottom, a hold three rows deep in three watertight compartments,
     * a lower gun deck with eight guns and four shot lockers, the great cabin aft under a quarterdeck one row over the
     * weather deck. Sold at the shipwright for {@link #BRIG_PRICE} doubloons.
     */
    public static final ShipTemplate BRIG = new ShipTemplate(Constants.id("ships/brig"), nameKey(BRIG_ID),
            Optional.of(BRIG_HELM), Optional.of(BRIG_WATERLINE), Direction.NORTH, ShipOrderMath.brigPrice(), true, List.of(),
            BRIG_STAYS);

    /**
     * The armed brig's ratline nets (SHIP1, SHIP2): a fan of three strands on each side, from the railing latches on the
     * quarterdeck's side rails (x 1 and 7, y 11, z 25..27) up to the mast hoops under the crow's nest (x 3 and 5, y 25,
     * z 19).
     */
    public static final List<ShipTemplate.Net> BRIG_NETS = brigNets();

    public static final ResourceLocation NAVY_BRIG_ARMED_ID = Constants.id("navy_brig_armed");

    /**
     * The navy patrols' brig (SHIP1, art/schematics/navy_brig_armed.py): {@link #BRIG} (with her eight guns and four
     * shot lockers since SHIP2) plus a crow's nest on the main masthead with mast hoops under it, railing latches on the
     * quarterdeck rails and the {@link #BRIG_NETS} strung between them on placement, and two swivel guns on the
     * taffrail. Same hull, helm and waterline. Not sold.
     */
    public static final ShipTemplate NAVY_BRIG_ARMED = new ShipTemplate(Constants.id("ships/navy_brig_armed"),
            nameKey(NAVY_BRIG_ARMED_ID), Optional.of(BRIG_HELM), Optional.of(BRIG_WATERLINE), Direction.NORTH, 0, false,
            BRIG_NETS, BRIG_STAYS);

    public static final ResourceLocation PIRATE_BRIG_ARMED_ID = Constants.id("pirate_brig_armed");

    /** The pirate raiders' brig (SHIP1): the same blocks and nets as {@link #NAVY_BRIG_ARMED}. Not sold. */
    public static final ShipTemplate PIRATE_BRIG_ARMED = new ShipTemplate(Constants.id("ships/pirate_brig_armed"),
            nameKey(PIRATE_BRIG_ARMED_ID), Optional.of(BRIG_HELM), Optional.of(BRIG_WATERLINE), Direction.NORTH, 0, false,
            BRIG_NETS, BRIG_STAYS);

    /** The cutter's helm on the quarterdeck (SHIP4a, art/schematics/cutter.py). */
    public static final BlockPos CUTTER_HELM = new BlockPos(3, 8, 16);
    /**
     * The cutter's waterline row (SHIP4a): the keel (0), the bottom (1) and the lower hold row (2) under water, the wale
     * (3) at the surface; she settles with 3.6 rows under water amidships (3.7 armed), the main deck 0.4 over the water
     * (CutterGameTests).
     */
    public static final int CUTTER_WATERLINE = 3;

    /**
     * The cutter's ratline nets (SHIP4a): a fan of three strands on each side, from the railing latches on the
     * quarterdeck's side rails (x 0 and 6, y 9, z 14, 16, 18: two apart) up to the mast hoops under the crow's nest
     * (x 2 and 4, y 20, z 8).
     */
    public static final List<ShipTemplate.Net> CUTTER_NETS = fans(new int[][] {{0, 2}, {6, 4}}, 9, new int[] {14, 16, 18},
            new BlockPos(0, 20, 8));

    /**
     * The cutter's triangular sails, rigged on placement (SHIP4a, SHIP5): the boomed mainsail from the head cleat on the
     * mast's after face [3, 20, 9] to the tack cleat on the boomkin [3, 10, 21] (its boom at [3, 10, 9], 60 blocks²), the
     * jib from the head cleat on the mast's fore face [3, 20, 7] to the bowsprit's tip [3, 7, 0] (its clew cleat at
     * [3, 7, 7], 45.5 blocks²), and the staysail from the head cleat on the mast's port face [2, 18, 8] to the cleat on the
     * bow's port bulwark post [2, 7, 4] (its clew [2, 7, 8], 22 blocks²).
     */
    public static final List<ShipTemplate.Stay> CUTTER_STAYS = List.of(
            new ShipTemplate.Stay(new BlockPos(3, 20, 9), new BlockPos(3, 10, 21)),
            new ShipTemplate.Stay(new BlockPos(3, 20, 7), new BlockPos(3, 7, 0)),
            new ShipTemplate.Stay(new BlockPos(2, 18, 8), new BlockPos(2, 7, 4)));

    public static final ResourceLocation CUTTER_ID = Constants.id("cutter");

    /**
     * The cutter (SHIP4a, art/schematics/cutter.py): a small, fast single-masted ship, 7×22×21, bow to the north; a
     * boomed mainsail abaft the mast and a jib forward of it, both rigged on placement ({@link #CUTTER_STAYS}); a crow's
     * nest on the masthead with the {@link #CUTTER_NETS}; a cabin aft under a short quarterdeck with the helm. Sold at the
     * shipwright for {@link ShipOrderMath#cutterPrice()} (250) doubloons.
     */
    public static final ShipTemplate CUTTER = new ShipTemplate(Constants.id("ships/cutter"), nameKey(CUTTER_ID),
            Optional.of(CUTTER_HELM), Optional.of(CUTTER_WATERLINE), Direction.NORTH, ShipOrderMath.cutterPrice(), true,
            CUTTER_NETS, CUTTER_STAYS);

    public static final ResourceLocation NAVY_CUTTER_ARMED_ID = Constants.id("navy_cutter_armed");

    /**
     * The navy's small chaser (SHIP4a, art/schematics/navy_cutter_armed.py): {@link #CUTTER} with a carriage cannon a side
     * in the waist behind an open bulwark port, a shot locker in the hold [3, 3, 10] and two swivel guns on the
     * taffrail's corner posts [1|5, 9, 19]. Same hull, helm, waterline, nets and stays. Not sold.
     */
    public static final ShipTemplate NAVY_CUTTER_ARMED = new ShipTemplate(Constants.id("ships/navy_cutter_armed"),
            nameKey(NAVY_CUTTER_ARMED_ID), Optional.of(CUTTER_HELM), Optional.of(CUTTER_WATERLINE), Direction.NORTH, 0, false,
            CUTTER_NETS, CUTTER_STAYS);

    public static final ResourceLocation PIRATE_CUTTER_ARMED_ID = Constants.id("pirate_cutter_armed");

    /** The pirates' small chaser (SHIP4a): the same blocks, nets and stays as {@link #NAVY_CUTTER_ARMED}. Not sold. */
    public static final ShipTemplate PIRATE_CUTTER_ARMED = new ShipTemplate(Constants.id("ships/pirate_cutter_armed"),
            nameKey(PIRATE_CUTTER_ARMED_ID), Optional.of(CUTTER_HELM), Optional.of(CUTTER_WATERLINE), Direction.NORTH, 0, false,
            CUTTER_NETS, CUTTER_STAYS);

    // ------------------------------------------------------------------ the merchant cog (SHIP4b)

    /** The merchant cog's helm on the castle deck (art/schematics/merchant_cog.py). */
    public static final BlockPos MERCHANT_COG_HELM = new BlockPos(5, 10, 21);
    /**
     * The merchant cog's waterline row: the keel (0), the bottom (1) and three of the hold's four rows (2..4) under water,
     * the surface at the hold's top row (5), the main deck (6) clear (MerchantCogGameTests measures it).
     */
    public static final int MERCHANT_COG_WATERLINE = 4;
    /**
     * The merchant cog's ratline nets: a fan of three strands on each side, from the railing latches on the castle's side
     * rails (x 0 and 10, y 11, z 18, 20, 22: two apart) up to the mast hoops under the crow's nest (x 4 and 6, y 21, z 12).
     */
    public static final List<ShipTemplate.Net> MERCHANT_COG_NETS = fans(new int[][] {{0, 4}, {10, 6}}, 11,
            new int[] {18, 20, 22}, new BlockPos(0, 21, 12));

    public static final ResourceLocation MERCHANT_COG_ID = Constants.id("merchant_cog");

    /**
     * The merchant cog's jib, rigged on placement (SHIP5, art/schematics/merchant_cog.py): from the head cleat above the
     * upper yard [5, 20, 11] to the bowsprit cleat [5, 9, 1], its clew below the lower yard [5, 10, 11], 50 blocks².
     */
    public static final List<ShipTemplate.Stay> MERCHANT_COG_STAYS = List.of(
            new ShipTemplate.Stay(new BlockPos(5, 20, 11), new BlockPos(5, 9, 1)));

    /**
     * The merchant cog (SHIP4b, art/schematics/merchant_cog.py): 11×23×26, bow to the north, a beamy, high-sided round
     * hull with ballast in the bottom, a hold four rows deep in two watertight compartments stowed with empty cargo
     * crates and barrels, a forecastle with the capstan, the cabin under a sterncastle with the helm, one mast with one
     * large square sail and a small jib, a crow's nest with the {@link #MERCHANT_COG_NETS}. No guns. Slow by design. The
     * merchant convoys' ship ({@code world_simulation.voyages.merchant_templates}); sold at the shipwright for
     * {@link ShipOrderMath#merchantCogPrice()} doubloons.
     */
    public static final ShipTemplate MERCHANT_COG = new ShipTemplate(Constants.id("ships/merchant_cog"),
            nameKey(MERCHANT_COG_ID), Optional.of(MERCHANT_COG_HELM), Optional.of(MERCHANT_COG_WATERLINE), Direction.NORTH,
            ShipOrderMath.merchantCogPrice(), true, MERCHANT_COG_NETS, MERCHANT_COG_STAYS);

    public static final Map<ResourceLocation, ShipTemplate> DEFAULTS = Map.ofEntries(Map.entry(STARTER_SLOOP_ID, STARTER_SLOOP),
            Map.entry(STARTER_SLOOP_BASIC_ID, STARTER_SLOOP_BASIC), Map.entry(NAVY_SLOOP_ARMED_ID, NAVY_SLOOP_ARMED),
            Map.entry(PIRATE_SLOOP_ARMED_ID, PIRATE_SLOOP_ARMED), Map.entry(BRIG_ID, BRIG),
            Map.entry(NAVY_BRIG_ARMED_ID, NAVY_BRIG_ARMED), Map.entry(PIRATE_BRIG_ARMED_ID, PIRATE_BRIG_ARMED),
            Map.entry(CUTTER_ID, CUTTER), Map.entry(NAVY_CUTTER_ARMED_ID, NAVY_CUTTER_ARMED),
            Map.entry(PIRATE_CUTTER_ARMED_ID, PIRATE_CUTTER_ARMED), Map.entry(MERCHANT_COG_ID, MERCHANT_COG));

    private static List<ShipTemplate.Net> brigNets() {
        return fans(new int[][] {{1, 3}, {7, 5}}, 11, new int[] {25, 26, 27}, new BlockPos(0, 25, 19));
    }

    /**
     * Two fans of nets: for each side {latch x, hoop x} a net from every latch at ({@code latch x}, {@code latchY}, z of
     * {@code latchZs}) to the hoop at ({@code hoop x}, {@code hoop}'s y and z), port side first.
     */
    private static List<ShipTemplate.Net> fans(int[][] sides, int latchY, int[] latchZs, BlockPos hoop) {
        List<ShipTemplate.Net> out = new ArrayList<>();
        for (int[] side : sides) {
            for (int z : latchZs) {
                out.add(new ShipTemplate.Net(new BlockPos(side[0], latchY, z), new BlockPos(side[1], hoop.getY(), hoop.getZ())));
            }
        }
        return List.copyOf(out);
    }

    private ShipTemplates() {
    }

    public static String nameKey(ResourceLocation id) {
        return "ship_template." + id.getNamespace() + "." + id.getPath().replace('/', '.');
    }

    /** Loads the definition type and the shipwright orders' content (the ship receipt, SW1). */
    public static void init() {
        ShipOrderContent.init();
    }
}
