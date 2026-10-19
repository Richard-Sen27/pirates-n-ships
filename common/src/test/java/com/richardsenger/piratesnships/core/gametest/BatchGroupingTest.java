package com.richardsenger.piratesnships.core.gametest;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The grouping rule of {@link BatchGrouping} on hand-made inputs (TST2). */
class BatchGroupingTest {

    private static final OverrideScan.Setting DEBUG_ON = new OverrideScan.Setting("a/CoreConfig", "DEBUG", "Z:true");
    private static final OverrideScan.Setting DEBUG_OFF = new OverrideScan.Setting("a/CoreConfig", "DEBUG", "Z:false");
    private static final OverrideScan.Setting TICKS = new OverrideScan.Setting("a/StationConfig", "TICKS", "I:40");

    private static OverrideScan.Result overrides(OverrideScan.Setting... o) {
        return new OverrideScan.Result(Set.of(o), null, null);
    }

    @Test
    void plainTestsJoinTheirModule() {
        BatchGrouping.Decision d = BatchGrouping.decide("pirates_n_ships_trade_x", OverrideScan.Result.NONE, "trade.FooGameTests", "a", "trade");
        assertEquals(BatchGrouping.Kind.MODULE, d.kind());
        assertEquals("pirates_n_ships_group_trade", d.key());
    }

    @Test
    void configTestsAreKeyedByTheirOverrideSet() {
        BatchGrouping.Decision a = BatchGrouping.decide("x", overrides(DEBUG_ON, TICKS), "trade.A", "a", "trade");
        BatchGrouping.Decision b = BatchGrouping.decide("y", overrides(TICKS, DEBUG_ON), "ship.B", "b", "ship");
        BatchGrouping.Decision c = BatchGrouping.decide("x", overrides(DEBUG_OFF, TICKS), "trade.A", "c", "trade");
        BatchGrouping.Decision d = BatchGrouping.decide("x", overrides(DEBUG_ON), "trade.A", "d", "trade");
        assertEquals(BatchGrouping.Kind.CONFIG, a.kind());
        assertEquals(a.key(), b.key(), "the same values set the same way share a batch, across modules");
        assertTrue(!a.key().equals(c.key()), "another value: another batch");
        assertTrue(!a.key().equals(d.key()), "a subset: another batch");
        assertTrue(a.key().startsWith(BatchGrouping.CONFIG_PREFIX + "debug_"), a.key());
    }

    @Test
    void opaqueAndGlobalTestsKeepTheirBatch() {
        BatchGrouping.Decision o = BatchGrouping.decide("mine", new OverrideScan.Result(Set.of(DEBUG_ON), "computed", null), "trade.A", "a", "trade");
        BatchGrouping.Decision g = BatchGrouping.decide("mine", new OverrideScan.Result(Set.of(), null, "calls setDayTime"), "trade.A", "a", "trade");
        assertEquals(BatchGrouping.Kind.DECLARED, o.kind());
        assertEquals("mine", o.key());
        assertEquals(BatchGrouping.Kind.DECLARED, g.kind());
    }

    @Test
    void isolatedClassesAndMethodsKeepTheirBatch() {
        String cls = IsolatedTests.classes().keySet().iterator().next();
        assertEquals(BatchGrouping.Kind.DECLARED, BatchGrouping.decide("own", OverrideScan.Result.NONE, cls, "any", "x").kind());
        String method = IsolatedTests.methods().keySet().iterator().next();
        String[] parts = method.split("#");
        assertEquals(BatchGrouping.Kind.DECLARED, BatchGrouping.decide("own", overrides(DEBUG_ON), parts[0], parts[1], "x").kind());
        assertEquals(BatchGrouping.Kind.MODULE, BatchGrouping.decide("own", OverrideScan.Result.NONE, parts[0], parts[1] + "Not", "x").kind());
    }

    @Test
    void partsAreCutAtTheCap() {
        BatchGrouping.Parts parts = new BatchGrouping.Parts(3);
        String[] names = new String[7];
        for (int i = 0; i < 7; i++) names[i] = parts.assign("k");
        assertEquals("k_0", names[0]);
        assertEquals("k_0", names[2]);
        assertEquals("k_1", names[3]);
        assertEquals("k_2", names[6]);
        assertEquals("j_0", parts.assign("j"));
    }

    @Test
    void moduleIsTheFirstPackageBelowTheRoot() {
        assertEquals("ship", BatchGrouping.module("com.richardsenger.piratesnships.ship.decor.flag"));
        assertEquals("trade", BatchGrouping.module("com.richardsenger.piratesnships.trade"));
        assertEquals("other", BatchGrouping.module("org.example"));
    }
}
