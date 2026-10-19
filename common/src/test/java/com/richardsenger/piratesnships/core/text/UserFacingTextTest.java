package com.richardsenger.piratesnships.core.text;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * No internal or dev name in anything a player sees (CFG2, CLAUDE.md Conventions, design.md §17), run from
 * {@code common/}. Scans the config comments and section titles (every string literal of a config declaring source),
 * every value of {@code en_us.json} (item names, messages, tooltips, the config screen, the Almanac's text), the
 * Almanac's sources in {@code docs/almanac/} outside code spans, the literals of every {@code Component.literal(...)}
 * call and the mod's description, and fails on a package id ({@code MOB5}, {@code STR10b}), a dev word (GameTest,
 * playtest, agent, orchestrator, package, TODO, FIXME, "the human") or a Java class name (CamelCase). True game or
 * real-world names that look like one go in {@code src/test/resources/cfg2/allowed_terms.txt} with a reason.
 */
class UserFacingTextTest {

    private static final Path LANG = Path.of("src/generated/resources/assets/pirates_n_ships/lang/en_us.json");
    private static final Path ALLOWED = Path.of("src/test/resources/cfg2/allowed_terms.txt");
    private static final Path ALMANAC = Path.of("../docs/almanac");
    private static final Path PROPERTIES = Path.of("../gradle.properties");
    private static final List<Path> SOURCE_ROOTS = List.of(Path.of("src/main/java"),
            Path.of("../neoforge/src/main/java"), Path.of("../fabric/src/main/java"));
    /** The config wrapper itself: its literals are exception messages for developers. */
    private static final String CONFIG_WRAPPER = "core/config/";

    static final Pattern PACKAGE_ID = Pattern.compile("\\b[A-Z]{1,6}\\d{1,2}[a-z]?\\b");
    static final Pattern DEV_WORD = Pattern.compile(
            "(?i)\\b(game ?tests?|playtest(?:s|ed|ing)?|agents?|orchestrators?|packages?|todo|fixme|the human)\\b");
    static final Pattern CLASS_NAME = Pattern.compile("\\b[A-Z][a-z]+[A-Z][A-Za-z]+\\b");
    private static final Pattern COMPONENT_LITERAL = Pattern.compile("\\bComponent\\.literal\\s*\\(");

    /** The offending terms in one player-visible text, minus the allowed ones. */
    static List<String> offences(String text, Set<String> allowed) {
        List<String> out = new ArrayList<>();
        for (Pattern p : List.of(PACKAGE_ID, DEV_WORD, CLASS_NAME)) {
            Matcher m = p.matcher(text);
            while (m.find()) {
                if (!allowed.contains(m.group())) out.add(m.group());
            }
        }
        return out;
    }

    @Test
    void detectorCatchesInternalNamesAndPassesGameText() {
        Set<String> none = Set.of();
        assertEquals(List.of("MOB3"), offences("MOB3: monsters attack NPCs", none));
        assertEquals(List.of("STR10b", "GR7"), offences("terrain (STR10b) and rope (GR7)", none));
        assertEquals(List.of("GameTest", "GameTest"), offences("checked by a GameTest", none));
        assertEquals(List.of("package", "the human"), offences("work package for the human", none));
        assertEquals(List.of("ShipController"), offences("see ShipController", none));
        assertEquals(List.of(), offences("Hoist the Jolly Roger; Monsters hunt the mod's people at 3 knots", none));
        assertEquals(List.of(), offences("%1$s doubloons, %2$s crew", none));
        assertEquals(List.of(), offences("Off with VulkanMod", Set.of("VulkanMod")));
    }

    @Test
    void javaLiteralScannerSkipsCommentsAndFindsCallArguments() {
        String src = "// MOB1 \"in a comment\"\n/* \"GR2\" */ String a = \"http://x\" + 'c';\n"
                + "x(Component.literal(\"Hi \" + f(\"MOB2\")), \"after\");";
        JavaSource js = JavaSource.parse(src);
        assertEquals(List.of("http://x", "Hi ", "MOB2", "after"), js.literals.stream().map(l -> l.text).toList());
        assertEquals(List.of("Hi ", "MOB2"), js.componentLiterals().stream().map(l -> l.text).toList());
        assertEquals(2, js.literals.get(0).line);
    }

    @Test
    void noInternalNamesInUserFacingText() throws IOException {
        Set<String> allowed = allowed();
        Map<String, String> texts = new LinkedHashMap<>();
        lang(texts);
        almanac(texts);
        java(texts);
        description(texts);
        assertTrue(texts.size() > 3000, "only " + texts.size() + " texts scanned; are the paths right?");
        List<String> problems = new ArrayList<>();
        texts.forEach((where, text) -> {
            List<String> bad = offences(text, allowed);
            if (!bad.isEmpty()) problems.add(where + ": " + String.join(", ", bad) + "  | " + text);
        });
        assertTrue(problems.isEmpty(), problems.size() + " player-visible texts name internal or dev things (package ids, "
                + "dev words, class names). Rewrite them for a player (config comments in the *Config.java sources, then "
                + "./gradlew :neoforge:runData; Almanac text in docs/almanac, then python3 tools/gen_almanac.py), or, for a "
                + "true game or real-world name, add it to " + ALLOWED + " with a reason:\n" + String.join("\n", problems));
    }

    @Test
    void everyAllowedTermHasAReasonAndIsStillUsed() throws IOException {
        Map<String, String> texts = new LinkedHashMap<>();
        lang(texts);
        java(texts);
        String all = String.join("\n", texts.values());
        for (String line : allowedLines()) {
            String[] parts = line.split("\\|", 2);
            assertTrue(parts.length == 2 && !parts[1].isBlank(), "no reason for allowed term: " + line);
            String term = parts[0].strip();
            assertTrue(all.contains(term), "allowed term no longer used, remove it from " + ALLOWED + ": " + term);
            assertTrue(!DEV_WORD.matcher(term).find(), "a dev word cannot be allowed: " + term);
        }
    }

    private static List<String> allowedLines() throws IOException {
        return Files.readAllLines(ALLOWED).stream().map(String::strip)
                .filter(l -> !l.isEmpty() && !l.startsWith("#")).toList();
    }

    private static Set<String> allowed() throws IOException {
        return allowedLines().stream().map(l -> l.split("\\|", 2)[0].strip()).collect(Collectors.toSet());
    }

    private static void lang(Map<String, String> texts) throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (Map.Entry<String, JsonElement> e : lang.entrySet()) {
            texts.put("en_us.json " + e.getKey(), e.getValue().getAsString());
        }
    }

    private static void almanac(Map<String, String> texts) throws IOException {
        List<Path> files;
        try (Stream<Path> s = Files.list(ALMANAC)) {
            files = s.filter(p -> p.toString().endsWith(".md")).sorted().toList();
        }
        assertTrue(files.size() > 5, "no Almanac chapters under " + ALMANAC);
        for (Path file : files) {
            List<String> lines = Files.readAllLines(file);
            int start = 0;
            if (!lines.isEmpty() && lines.get(0).strip().equals("---")) {
                for (int i = 1; i < lines.size(); i++) {
                    if (lines.get(i).strip().equals("---")) {
                        start = i + 1;
                        break;
                    }
                }
            }
            for (int i = start; i < lines.size(); i++) {
                String text = lines.get(i).replaceAll("`[^`]*`", " ").replaceAll("\\{[^}]*}", " ");
                if (!text.isBlank()) texts.put(file.getFileName() + ":" + (i + 1), text);
            }
        }
    }

    private static void java(Map<String, String> texts) throws IOException {
        for (Path root : SOURCE_ROOTS) {
            if (!Files.isDirectory(root)) continue;
            List<Path> files;
            try (Stream<Path> s = Files.walk(root)) {
                files = s.filter(p -> p.toString().endsWith(".java")).sorted().toList();
            }
            for (Path file : files) {
                String rel = root.relativize(file).toString().replace('\\', '/');
                if (rel.endsWith("GameTests.java")) continue;
                JavaSource js = JavaSource.parse(Files.readString(file));
                boolean config = !rel.contains(CONFIG_WRAPPER)
                        && (rel.endsWith("Config.java") || js.code.contains("ConfigSection"));
                if (config) {
                    for (Literal l : js.literals) {
                        String line = js.codeLine(l.line);
                        if (line.contains("throw ") || line.contains("LOG")) continue;
                        texts.put(rel + ":" + l.line, l.text);
                    }
                }
                for (Literal l : js.componentLiterals()) texts.put(rel + ":" + l.line + " literal", l.text);
            }
        }
    }

    private static void description(Map<String, String> texts) throws IOException {
        for (String line : Files.readAllLines(PROPERTIES)) {
            if (line.startsWith("description=")) texts.put("gradle.properties description", line.substring(12));
        }
    }

    record Literal(int line, int offset, String text) {
    }

    /**
     * A Java source split into its string literals and its code with comments blanked and literal contents replaced
     * by spaces (offsets kept), so calls can be matched without tripping over text in comments or strings.
     */
    static final class JavaSource {
        final String code;
        final List<Literal> literals;

        private JavaSource(String code, List<Literal> literals) {
            this.code = code;
            this.literals = literals;
        }

        static JavaSource parse(String src) {
            StringBuilder code = new StringBuilder(src.length());
            List<Literal> literals = new ArrayList<>();
            int line = 1;
            int i = 0;
            int n = src.length();
            while (i < n) {
                char c = src.charAt(i);
                char next = i + 1 < n ? src.charAt(i + 1) : '\0';
                if (c == '/' && next == '/') {
                    while (i < n && src.charAt(i) != '\n') {
                        code.append(' ');
                        i++;
                    }
                } else if (c == '/' && next == '*') {
                    int end = src.indexOf("*/", i + 2);
                    end = end < 0 ? n : end + 2;
                    for (; i < end; i++) {
                        char d = src.charAt(i);
                        code.append(d == '\n' ? '\n' : ' ');
                        if (d == '\n') line++;
                    }
                } else if (c == '"' && src.startsWith("\"\"\"", i)) {
                    int end = src.indexOf("\"\"\"", i + 3);
                    end = end < 0 ? n : end + 3;
                    int startLine = line;
                    int start = code.length();
                    StringBuilder text = new StringBuilder();
                    code.append('"');
                    for (int j = i + 3; j < end - 3; j++) text.append(src.charAt(j));
                    for (i = i + 1; i < end - 1; i++) {
                        char d = src.charAt(i);
                        code.append(d == '\n' ? '\n' : ' ');
                        if (d == '\n') line++;
                    }
                    code.append('"');
                    i = end;
                    literals.add(new Literal(startLine, start, text.toString()));
                } else if (c == '"' || c == '\'') {
                    int start = code.length();
                    StringBuilder text = new StringBuilder();
                    code.append(c);
                    i++;
                    while (i < n && src.charAt(i) != c && src.charAt(i) != '\n') {
                        char d = src.charAt(i);
                        if (d == '\\' && i + 1 < n) {
                            text.append(d).append(src.charAt(i + 1));
                            code.append("  ");
                            i += 2;
                        } else {
                            text.append(d);
                            code.append(' ');
                            i++;
                        }
                    }
                    if (i < n && src.charAt(i) == c) {
                        code.append(c);
                        i++;
                    }
                    if (c == '"') literals.add(new Literal(line, start, text.toString()));
                } else {
                    if (c == '\n') line++;
                    code.append(c);
                    i++;
                }
            }
            return new JavaSource(code.toString(), literals);
        }

        String codeLine(int line) {
            String[] lines = code.split("\n", -1);
            return line - 1 < lines.length ? lines[line - 1] : "";
        }

        /** The literals inside the argument list of every {@code Component.literal(...)} call. */
        List<Literal> componentLiterals() {
            List<Literal> out = new ArrayList<>();
            Matcher m = COMPONENT_LITERAL.matcher(code);
            while (m.find()) {
                int open = m.end() - 1;
                int depth = 0;
                int close = code.length();
                for (int j = open; j < code.length(); j++) {
                    char c = code.charAt(j);
                    if (c == '(') depth++;
                    else if (c == ')' && --depth == 0) {
                        close = j;
                        break;
                    }
                }
                for (Literal l : literals) {
                    if (l.offset > open && l.offset < close) out.add(l);
                }
            }
            return out;
        }
    }
}
