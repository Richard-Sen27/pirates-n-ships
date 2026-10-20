package com.richardsenger.piratesnships.core.gametest;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The grouping over the whole compiled suite (TST2): no shared batch exceeds the cap, every isolated test keeps its
 * declared batch and shares no batch with a test of another class or batch, every {@link IsolatedTests} entry names a
 * real class and test method, and the batch count drops.
 */
class SuitePlanTest {

    private static List<SuitePlan.Entry> plan;

    @BeforeAll
    static void planSuite() {
        plan = SuitePlan.plan(BatchGrouping.DEFAULT_CAP);
    }

    @Test
    void theWholeSuiteIsPlanned() {
        assertTrue(plan.size() > 1000, "found " + plan.size() + " tests in " + SuitePlan.classesDir());
    }

    @Test
    void noSharedBatchExceedsTheCap() {
        Map<String, Integer> sizes = new HashMap<>();
        for (SuitePlan.Entry e : plan) {
            if (e.decision().kind() != BatchGrouping.Kind.DECLARED) sizes.merge(e.batch(), 1, Integer::sum);
        }
        sizes.forEach((batch, n) -> assertTrue(n <= BatchGrouping.DEFAULT_CAP, batch + " holds " + n + " tests"));
    }

    @Test
    void noDeclaredBatchLooksLikeASharedOne() {
        for (SuitePlan.Entry e : plan) {
            assertTrue(!e.declared().startsWith(BatchGrouping.GROUP_PREFIX) && !e.declared().startsWith(BatchGrouping.CONFIG_PREFIX),
                    e.className() + "#" + e.method() + " declares " + e.declared());
        }
    }

    @Test
    void isolatedTestsKeepTheirBatchAndShareItWithNoGroupedTest() {
        Map<String, Set<BatchGrouping.Kind>> kinds = new HashMap<>();
        for (SuitePlan.Entry e : plan) kinds.computeIfAbsent(e.batch(), k -> new HashSet<>()).add(e.decision().kind());
        for (SuitePlan.Entry e : plan) {
            if (IsolatedTests.reason(e.className(), e.method()) == null) continue;
            assertEquals(BatchGrouping.Kind.DECLARED, e.decision().kind(), e.className() + "#" + e.method());
            assertEquals(e.declared(), e.batch());
            assertEquals(Set.of(BatchGrouping.Kind.DECLARED), kinds.get(e.batch()), e.batch() + " mixes kept and grouped tests");
        }
    }

    @Test
    void everyIsolatedEntryNamesARealTest() {
        Set<String> classes = new HashSet<>();
        Set<String> methods = new HashSet<>();
        for (SuitePlan.Entry e : plan) {
            classes.add(e.className());
            methods.add(e.className() + "#" + e.method());
        }
        for (String c : IsolatedTests.classes().keySet()) assertTrue(classes.contains(c), "no test class " + c);
        for (String m : IsolatedTests.methods().keySet()) assertTrue(methods.contains(m), "no test " + m);
    }

    /** TST3: every slow-lane entry names a real test that keeps its declared batch, so its time stays its own. */
    @Test
    void slowTestsAreRealAndKeepTheirBatch() {
        Map<String, SuitePlan.Entry> byName = new HashMap<>();
        for (SuitePlan.Entry e : plan) byName.put(e.className() + "#" + e.method(), e);
        for (String slow : IsolatedTests.slow().keySet()) {
            SuitePlan.Entry e = byName.get(slow);
            assertTrue(e != null, "no test " + slow);
            assertEquals(BatchGrouping.Kind.DECLARED, e.decision().kind(), slow + " shares a batch: " + e.batch());
        }
    }

    @Test
    void configBatchesHoldOneOverrideSet() {
        Map<String, Set<String>> sets = new HashMap<>();
        for (SuitePlan.Entry e : plan) {
            if (e.decision().kind() == BatchGrouping.Kind.CONFIG) sets.computeIfAbsent(e.batch(), k -> new HashSet<>()).add(e.decision().reason());
        }
        sets.forEach((batch, reasons) -> assertEquals(1, reasons.size(), batch + ": " + reasons));
    }

    /** Prints the before/after batch counts (docs/audit/gametest-batches.md quotes them). */
    @Test
    void batchCountDrops() {
        Map<String, Integer> before = new TreeMap<>();
        Map<String, Integer> after = new TreeMap<>();
        Map<BatchGrouping.Kind, Integer> kinds = new TreeMap<>();
        Map<String, Integer> keptReasons = new TreeMap<>();
        for (SuitePlan.Entry e : plan) {
            before.merge(e.declared(), 1, Integer::sum);
            after.merge(e.batch(), 1, Integer::sum);
            kinds.merge(e.decision().kind(), 1, Integer::sum);
            if (e.decision().kind() == BatchGrouping.Kind.DECLARED) {
                String r = e.decision().reason();
                keptReasons.merge(r.startsWith("isolated") ? "isolated" : r.startsWith("overrides config") ? r : r.startsWith("calls") ? "level-wide call" : r, 1, Integer::sum);
            }
        }
        int beforeBatches = vanillaBatches(before);
        int afterBatches = vanillaBatches(after);
        List<String> lines = new ArrayList<>();
        lines.add("tests " + plan.size() + ", batches before " + beforeBatches + ", after " + afterBatches);
        lines.add("tests by kind " + kinds);
        lines.add("kept batches because " + keptReasons);
        System.out.println("TST2 plan: " + String.join("; ", lines));
        // the whole plan for tools/gametest_batches.py --plan (estimates the grouped suite's time from a baseline log)
        StringBuilder csv = new StringBuilder("class,method,declared,batch,kind,reason\n");
        for (SuitePlan.Entry e : plan) {
            csv.append(String.join(",", e.className(), e.method(), e.declared(), e.batch(), e.decision().kind().name(),
                    "\"" + e.decision().reason().replace("\"", "'") + "\"")).append('\n');
        }
        try {
            java.nio.file.Path out = java.nio.file.Path.of("build", "tst2-plan.csv");
            java.nio.file.Files.createDirectories(out.getParent());
            java.nio.file.Files.writeString(out, csv);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        assertTrue(afterBatches < beforeBatches, lines.toString());
    }

    /** Vanilla cuts every batch name into parts of 50. */
    private static int vanillaBatches(Map<String, Integer> sizes) {
        int n = 0;
        for (int size : sizes.values()) n += (size + 49) / 50;
        return n;
    }
}
