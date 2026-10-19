package com.richardsenger.piratesnships.core.gametest;

import com.richardsenger.piratesnships.core.CoreConfig;
import com.richardsenger.piratesnships.station.StationConfig;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The bytecode scan of GameTest methods (TST2): fixtures that never run, and real test classes. */
class OverrideScanTest {

    private static OverrideScan.Result scan(String method) {
        return OverrideScan.scan(ScanFixtures.class, method);
    }

    @Test
    void constantOverridesAreRead() {
        OverrideScan.Result r = scan("constants");
        assertTrue(r.shareable(), r.toString());
        assertEquals(List.of("CoreConfig.DEBUG=Z:true", "StationConfig.TICKS_PER_TRIM_STEP=I:40"), OverrideScan.strings(r));
    }

    @Test
    void theOrderDoesNotMatterButTheValuesDo() {
        assertEquals(scan("constants").overrides(), scan("sameReversed").overrides());
        assertEquals(BatchGrouping.configKey(scan("constants").overrides()), BatchGrouping.configKey(scan("sameReversed").overrides()));
        assertTrue(!BatchGrouping.configKey(scan("constants").overrides()).equals(BatchGrouping.configKey(scan("otherValue").overrides())));
    }

    @Test
    void negativeAndLargeConstants() {
        assertEquals(List.of("StationConfig.TICKS_PER_TRIM_STEP=I:-1", "StationConfig.TICKS_PER_TRIM_STEP=I:100000"),
                OverrideScan.strings(scan("negativeAndBig")));
    }

    @Test
    void helpersOfTheTestClassAreFollowed() {
        assertEquals(List.of("CoreConfig.DEBUG=Z:true"), OverrideScan.strings(scan("viaHelper")));
    }

    @Test
    void whatCannotBeKnownBeforeTheTestRunsIsOpaque() {
        assertNotNull(scan("inLambda").opaque(), "an override in a lambda happens later in the test");
        assertNotNull(scan("computed").opaque(), "a computed value");
        assertNotNull(scan("restoresItself").opaque(), "a test restoring an override itself");
        assertNotNull(scan("writesDirectly").opaque(), "ConfigValue.set");
    }

    @Test
    void levelWideCallsAreGlobal() {
        OverrideScan.Result r = scan("setsTheClock");
        assertEquals("calls setDayTime", r.global());
        assertTrue(!r.shareable());
    }

    @Test
    void aPlainTestOverridesNothing() {
        OverrideScan.Result r = scan("plain");
        assertTrue(r.shareable());
        assertTrue(r.overrides().isEmpty());
    }

    @Test
    void annotationsAreRead() {
        ClassFileScan cls = ClassFileScan.load(getClass().getClassLoader(), ScanFixtures.class.getName().replace('.', '/'));
        assertNotNull(cls);
        var m = cls.methods("constants").get(0);
        assertEquals("pirates_n_ships_config_fixture", m.annotations().get(SuitePlan.MOD_GAME_TEST).get("batch"));
        assertNull(cls.methods("plain").get(0).annotations().get(SuitePlan.MOD_GAME_TEST).get("batch"));
    }

    @Test
    void resolvedOverridesAreTheGamesConfigValues() {
        Set<OverrideScan.Pinned> pinned = OverrideScan.resolve(scan("constants").overrides(), getClass().getClassLoader());
        assertEquals(Set.of(new OverrideScan.Pinned(CoreConfig.DEBUG, true), new OverrideScan.Pinned(StationConfig.TICKS_PER_TRIM_STEP, 40)),
                pinned);
    }

    /** Real test classes are read without loading them (their Sable types are not on the JUnit class path). */
    private OverrideScan.Result real(String path, String method) {
        return OverrideScan.scan(getClass().getClassLoader(), "com/richardsenger/piratesnships/" + path, method);
    }

    @Test
    void realTestClasses() {
        assertEquals(List.of("SailingConfig.KEEL_ENABLED=Z:false"),
                OverrideScan.strings(real("sailing/ship/SailingGameTestsShips", "beamReachWithoutKeelDrifts")));
        assertNotNull(real("sailing/ship/SailingGameTestsShips", "rollingShipSettlesWithDamping").opaque(),
                "damping values come from a record, not constants");
        assertNotNull(real("world/structure/RealCoastGameTests", "smokeSeedPortsKeepTheirPieces").opaque(),
                "applies and restores an override in the middle of the test");
    }
}
