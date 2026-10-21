package com.richardsenger.piratesnships.audio;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.richardsenger.piratesnships.mob.village.ResidentVoice.Voice;
import com.richardsenger.piratesnships.mob.village.ResidentVoice.VoiceSet;
import com.richardsenger.piratesnships.mob.village.ResidentVoice.WorkSound;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * AUD2: every coast, tavern and villager sound event has a subtitle the lang file translates (in the generated
 * {@code sounds.json} once it has a file), has converter rows in {@code tools/sounds/village.json} (the pending voice rows too), and lists
 * exactly the voice and work variants whose {@code .ogg} exists (silent until the human's files arrive). Run from
 * {@code common/}; the event names are built here from the pure enums, not from the registry.
 */
class VillageSoundsResourcesTest {

    private static final String NS = "pirates_n_ships";
    private static final Path SOUNDS_JSON = Path.of("src/generated/resources/assets/" + NS + "/sounds.json");
    private static final Path LANG = Path.of("src/generated/resources/assets/" + NS + "/lang/en_us.json");
    private static final Path SOUNDS = Path.of("src/main/resources/assets/" + NS + "/sounds");
    private static final Path VILLAGE_MANIFEST = Path.of("../tools/sounds/village.json");
    private static final int VARIANTS = 3;
    /** Cries cut from the gull recording ({@code SeagullSounds.CRIES}; that class needs the registry). */
    private static final int CRIES = 4;

    /** Event path to the files its variants would have (empty: fixed files checked elsewhere). */
    private static Map<String, List<String>> events() {
        Map<String, List<String>> m = new LinkedHashMap<>();
        m.put("seagull.flock", List.of()); // MOB8: the gull events moved to the seagull
        m.put("seagull.call", List.of());
        m.put("ambience.tavern", List.of());
        for (VoiceSet set : VoiceSet.values()) {
            for (Voice v : Voice.values()) {
                List<String> files = new ArrayList<>();
                for (int n = 1; n <= VARIANTS; n++) files.add("villager/" + set.id() + "/" + v.id() + "_" + n);
                m.put("villager." + set.id() + "." + v.id(), files);
            }
        }
        for (WorkSound w : WorkSound.values()) {
            List<String> files = new ArrayList<>();
            for (int n = 1; n <= VARIANTS; n++) files.add("villager/work/" + w.id() + "_" + n);
            m.put("villager.work." + w.id(), files);
        }
        return m;
    }

    /** The subtitle key of an event: the voices of both sets share one ({@code villager.voice_a.hum} to {@code villager.hum}). */
    private static String subtitleKey(String event) {
        String path = event.replace("villager.voice_a.", "villager.").replace("villager.voice_b.", "villager.");
        return "subtitles." + NS + "." + path;
    }

    private static JsonObject json(Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }

    private static List<String> files(JsonObject event) {
        List<String> out = new ArrayList<>();
        for (JsonElement s : event.getAsJsonArray("sounds")) {
            out.add(s.isJsonPrimitive() ? s.getAsString() : s.getAsJsonObject().get("name").getAsString());
        }
        return out;
    }

    @Test
    void everyEventHasASubtitleTheLangTranslates() throws IOException {
        JsonObject sounds = json(SOUNDS_JSON), lang = json(LANG);
        for (String event : events().keySet()) {
            String key = subtitleKey(event);
            assertTrue(lang.has(key), "en_us.json misses the subtitle " + key + " of " + event);
            assertTrue(!lang.get(key).getAsString().isBlank(), key + " is blank");
            if (!sounds.has(event)) continue; // a voice without files yet: no entry
            JsonObject e = sounds.getAsJsonObject(event);
            assertTrue(e.has("subtitle"), event + " has no subtitle");
            assertEquals(key, e.get("subtitle").getAsString(), event + " has the wrong subtitle");
        }
        assertEquals("Hammer blows", lang.get("subtitles." + NS + ".villager.work.hammer").getAsString());
        assertEquals("Villager hums", lang.get("subtitles." + NS + ".villager.hum").getAsString());
    }

    @Test
    void noOtherAmbienceOrVillagerEvents() throws IOException {
        Set<String> expected = events().keySet();
        for (String key : json(SOUNDS_JSON).keySet()) {
            if (key.startsWith("villager.") || key.startsWith("ambience.")) {
                assertTrue(expected.contains(key), "sounds.json has an event this test does not know: " + key);
            }
        }
    }

    @Test
    void everyEventHasConverterRows() throws IOException {
        Map<String, Set<String>> rows = new LinkedHashMap<>();
        for (JsonElement e : json(VILLAGE_MANIFEST).getAsJsonArray("sounds")) {
            JsonObject r = e.getAsJsonObject();
            rows.computeIfAbsent(r.get("event").getAsString(), k -> new HashSet<>()).add(r.get("target").getAsString());
        }
        for (Map.Entry<String, List<String>> e : events().entrySet()) {
            assertTrue(rows.containsKey(e.getKey()), "tools/sounds/village.json has no row for " + e.getKey());
            for (String file : e.getValue()) {
                assertTrue(rows.get(e.getKey()).contains(file + ".ogg"), e.getKey() + " has no converter row for " + file);
            }
        }
    }

    @Test
    void voicesListExactlyTheFilesThatExist() throws IOException {
        JsonObject sounds = json(SOUNDS_JSON);
        for (Map.Entry<String, List<String>> e : events().entrySet()) {
            if (e.getValue().isEmpty()) {
                assertTrue(sounds.has(e.getKey()), "sounds.json misses " + e.getKey() + " (run ./gradlew :neoforge:runData)");
                assertTrue(!files(sounds.getAsJsonObject(e.getKey())).isEmpty(), e.getKey() + " plays nothing");
                continue;
            }
            List<String> present = new ArrayList<>();
            for (String f : e.getValue()) if (Files.exists(SOUNDS.resolve(f + ".ogg"))) present.add(NS + ":" + f);
            if (present.isEmpty()) {
                assertTrue(!sounds.has(e.getKey()), e.getKey() + " has no file yet, so no sounds.json entry");
                continue;
            }
            assertTrue(sounds.has(e.getKey()), e.getKey() + " has files but no sounds.json entry (run ./gradlew :neoforge:runData)");
            assertEquals(present, files(sounds.getAsJsonObject(e.getKey())),
                    e.getKey() + ": sounds.json must list the converted variants only (run ./gradlew :neoforge:runData)");
        }
    }

    @Test
    void theLoopsStream() throws IOException {
        JsonObject sounds = json(SOUNDS_JSON);
        for (String loop : List.of("seagull.flock", "ambience.tavern")) {
            for (JsonElement s : sounds.getAsJsonObject(loop).getAsJsonArray("sounds")) {
                assertTrue(s.isJsonObject() && s.getAsJsonObject().get("stream").getAsBoolean(), loop + " must stream: " + s);
            }
        }
        assertEquals(CRIES, files(sounds.getAsJsonObject("seagull.call")).size(), "four cries");
    }
}
