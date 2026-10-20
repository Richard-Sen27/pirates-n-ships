package com.richardsenger.piratesnships.core.gametest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * The whole suite's batches as {@link BatchGrouping} forms them, computed from the compiled test classes without a game
 * (their {@code @ModGameTest} annotations and bytecode, read by {@link ClassFileScan}; no class is loaded).
 */
final class SuitePlan {

    static final String MOD_GAME_TEST = "Lcom/richardsenger/piratesnships/core/gametest/ModGameTest;";
    static final String DEFAULT_BATCH = "pirates_n_ships";
    private static final String ROOT = "com/richardsenger/piratesnships/";

    /** One test: its class below the root, method, declared batch, decision and final batch. */
    record Entry(String className, String method, String declared, BatchGrouping.Decision decision, String batch) {
    }

    private SuitePlan() {
    }

    /** The main classes' directory (where {@link ModGameTests} was compiled to). */
    static Path classesDir() {
        try {
            return Path.of(ModGameTests.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    static List<Entry> plan(int cap) {
        Path dir = classesDir();
        List<Path> files;
        try (Stream<Path> s = Files.walk(dir)) {
            files = s.filter(p -> p.toString().endsWith(".class")).sorted(Comparator.comparing(Path::toString)).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        ClassLoader loader = SuitePlan.class.getClassLoader();
        BatchGrouping.Parts parts = new BatchGrouping.Parts(cap);
        List<Entry> out = new ArrayList<>();
        for (Path file : files) {
            String internal = dir.relativize(file).toString().replace('\\', '/');
            internal = internal.substring(0, internal.length() - ".class".length());
            if (!internal.startsWith(ROOT)) continue;
            ClassFileScan cls;
            try {
                cls = ClassFileScan.read(Files.readAllBytes(file));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            List<ClassFileScan.Method> tests = cls.methods().stream()
                    .filter(m -> m.annotations().containsKey(MOD_GAME_TEST))
                    .sorted(Comparator.comparing(ClassFileScan.Method::name)).toList();
            if (tests.isEmpty()) continue;
            String className = internal.substring(ROOT.length()).replace('/', '.');
            String pkg = internal.substring(0, internal.lastIndexOf('/')).replace('/', '.');
            String module = BatchGrouping.module(pkg);
            for (ClassFileScan.Method m : tests) {
                Object b = m.annotations().get(MOD_GAME_TEST).get("batch");
                String declared = b == null ? DEFAULT_BATCH : (String) b;
                OverrideScan.Result scan = OverrideScan.scan(loader, internal, m.name());
                BatchGrouping.Decision d = BatchGrouping.decide(declared, scan, className, m.name(), module);
                String batch = d.kind() == BatchGrouping.Kind.DECLARED ? declared : parts.assign(d.key());
                out.add(new Entry(className, m.name(), declared, d, batch));
            }
        }
        return out;
    }
}
