package com.richardsenger.piratesnships.ship.template;

import com.richardsenger.piratesnships.combat.cannon.CannonRules;
import com.richardsenger.piratesnships.combat.cannon.GunClearance;
import com.richardsenger.piratesnships.ship.decor.railing.BulwarkRules;
import com.richardsenger.piratesnships.ship.decor.railing.PortHeight;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * CAN4b: every gun of every template with guns stands behind a gun port that holds its breeching, and its shot clears
 * the hull through that port at every default elevation (9 steps from -20 to 20 degrees) and every traverse up to 15
 * degrees either way, its barrel too: the committed structures read as cells, a gun port with its open collision
 * ({@link BulwarkRules#portBoxes}, the two-high cells included), every other block a full cube (stricter than the real
 * shapes, stairs and railings among them).
 */
class GunPortClearanceTest {

    private static final double[] ELEVATIONS = {-20, -15, -10, -5, 0, 5, 10, 15, 20};
    private static final double[] TRAVERSES = {-15, -10, -5, 0, 5, 10, 15};
    private static final double COLLISION_TOP = 24;
    private static final double PORT_CLEAR_BLOCKS = 3;

    @BeforeAll
    static void findRoot() {
        Assumptions.assumeTrue(ArmedSloopLayoutTest.shipsRoot() != null, "ship structures not found above the working directory");
    }

    private static String prop(String state, String key) {
        int i = state.indexOf(key + "=");
        if (i < 0) return null;
        int end = i + key.length() + 1;
        while (end < state.length() && state.charAt(end) != ',' && state.charAt(end) != ']') end++;
        return state.substring(i + key.length() + 1, end);
    }

    private static List<AABB> boxes(String state) {
        if (state == null) return List.of();
        List<double[]> px;
        if (state.contains("_bulwark_port[")) {
            Direction facing = Direction.byName(prop(state, "facing"));
            String h = prop(state, "height");
            PortHeight height = h == null ? PortHeight.SINGLE : PortHeight.valueOf(h.toUpperCase(Locale.ROOT));
            px = BulwarkRules.portBoxes(facing, true, true, COLLISION_TOP, height);
        } else {
            px = List.<double[]>of(new double[]{0, 0, 0, 16, 16, 16});
        }
        List<AABB> out = new ArrayList<>();
        for (double[] b : px) out.add(new AABB(b[0] / 16, b[1] / 16, b[2] / 16, b[3] / 16, b[4] / 16, b[5] / 16));
        return out;
    }

    @ParameterizedTest
    @ValueSource(strings = {"navy_sloop_armed", "pirate_sloop_armed", "brig", "navy_brig_armed", "pirate_brig_armed",
            "navy_cutter_armed", "pirate_cutter_armed"})
    void everyGunFiresThroughItsPortAtEveryElevation(String name) throws IOException {
        Map<BlockPos, String> ship = ArmedSloopLayoutTest.blocks(name);
        GunClearance.Cells cells = pos -> boxes(ship.get(pos));
        int guns = 0;
        for (Map.Entry<BlockPos, String> e : ship.entrySet()) {
            String s = e.getValue();
            if (!s.startsWith("pirates_n_ships:cannon[") || !"front".equals(prop(s, "part"))) continue;
            guns++;
            BlockPos master = e.getKey();
            Direction facing = Direction.byName(prop(s, "facing"));
            String ahead = ship.get(master.relative(facing));
            assertTrue(ahead != null && ahead.contains("_bulwark_port[") && facing.getName().equals(prop(ahead, "facing")),
                    name + ": no gun port ahead of the gun at " + master + " (" + ahead + ")");
            assertTrue(ship.get(CannonRules.rearOf(master, facing)) != null, name + ": no rear behind " + master);
            for (double t : TRAVERSES) {
                for (double el : ELEVATIONS) {
                    assertTrue(GunClearance.barrelClear(master, facing, el, t, cells, true),
                            name + ": the barrel of the gun at " + master + " runs into the hull at " + el + " degrees, trained " + t);
                    assertTrue(GunClearance.shotClear(master, facing, el, t, PORT_CLEAR_BLOCKS, cells),
                            name + ": the shot of the gun at " + master + " hits the hull at " + el + " degrees, trained " + t);
                }
            }
        }
        assertFalse(guns == 0, name + " carries no gun");
    }
}
