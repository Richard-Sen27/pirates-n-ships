package com.richardsenger.piratesnships.ship.decor.flag;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.richardsenger.piratesnships.law.flag.FlagKind;
import com.richardsenger.piratesnships.ship.decor.flag.FlagItemTint.Part;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * FLG4: the faction flag items' cloth tint. A plain flag looks as before FLG4 (the light patch times the plain tint
 * gives the old palette colour); a customised one takes its field colour; the hand-made models carry the tint
 * indexes on the light patch and nowhere else (run from {@code common/}).
 */
class FlagItemTintTest {

    private static final Path MODELS = Path.of("src/main/resources/assets/pirates_n_ships/models/item");
    private static final Map<FlagKind, String> MODEL = Map.of(FlagKind.MERCHANT, "merchant_flag", FlagKind.NAVY, "navy_flag",
            FlagKind.JOLLY_ROGER, "jolly_roger_flag");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static int times(int a, int b, int shift) {
        return Math.round(((a >> shift) & 0xFF) * ((b >> shift) & 0xFF) / 255f);
    }

    @Test
    void aPlainFlagShowsItsOldPaletteColours() {
        for (FlagKind kind : MODEL.keySet()) {
            for (Part part : Part.values()) {
                int tint = FlagItemTint.plain(kind, part), o = FlagItemTint.original(kind, part);
                for (int shift : new int[]{16, 8, 0}) {
                    int shown = times(FlagItemTint.PATCH, tint, shift);
                    assertTrue(Math.abs(shown - ((o >> shift) & 0xFF)) <= 1, kind + " " + part + ": " + shown + " for " + ((o >> shift) & 0xFF));
                }
            }
        }
    }

    @Test
    void aCustomisedFlagTakesItsFieldColourShadedByPart() {
        FlagField red = new FlagField(DyeColor.RED, BannerPatternLayers.EMPTY);
        int rgb = DyeColor.RED.getTextureDiffuseColor() & 0xFFFFFF;
        assertEquals(0xFF000000 | rgb, FlagItemTint.color(FlagKind.JOLLY_ROGER, red, Part.FIELD.ordinal()));
        int roll = FlagItemTint.color(FlagKind.JOLLY_ROGER, red, Part.ROLL.ordinal()) & 0xFFFFFF;
        assertTrue((roll >> 16) < (rgb >> 16), "the roll is darker than the field");
        assertEquals(FlagItemTint.color(FlagKind.NAVY, red, 0), FlagItemTint.color(FlagKind.MERCHANT, red, 0), "the field, not the kind");
    }

    @Test
    void untintedFacesStayUntinted() {
        assertEquals(-1, FlagItemTint.color(FlagKind.NAVY, null, -1));
        assertEquals(-1, FlagItemTint.color(FlagKind.NAVY, null, Part.values().length));
    }

    @Test
    void theModelsTintTheLightPatchOnly() throws IOException {
        for (Map.Entry<FlagKind, String> e : MODEL.entrySet()) {
            JsonObject model = JsonParser.parseString(Files.readString(MODELS.resolve(e.getValue() + ".json"))).getAsJsonObject();
            assertEquals("pirates_n_ships:item/palette_5", model.getAsJsonObject("textures").get("4").getAsString());
            Set<Integer> indexes = new HashSet<>();
            for (JsonElement el : model.getAsJsonArray("elements")) {
                JsonObject element = el.getAsJsonObject();
                String name = element.get("name").getAsString();
                for (Map.Entry<String, JsonElement> f : element.getAsJsonObject("faces").entrySet()) {
                    JsonObject face = f.getValue().getAsJsonObject();
                    if (!face.has("tintindex")) {
                        assertTrue(!name.startsWith("roll"), e.getValue() + " " + name + ": the roll is cloth");
                        continue;
                    }
                    int index = face.get("tintindex").getAsInt();
                    indexes.add(index);
                    assertEquals("#4", face.get("texture").getAsString(), e.getValue() + " " + name);
                    List<Double> uv = face.getAsJsonArray("uv").asList().stream().map(JsonElement::getAsDouble).toList();
                    assertEquals(List.of(12.5, 0.5, 15.5, 3.5), uv, e.getValue() + " " + name + ": the light patch");
                    assertTrue(name.startsWith("roll") ? index != Part.FIELD.ordinal() : index == Part.FIELD.ordinal(),
                            e.getValue() + " " + name + " " + f.getKey() + ": index " + index);
                }
            }
            assertEquals(Set.of(0, 1, 2), indexes, e.getValue() + ": field, roll and roll ends");
        }
    }
}
