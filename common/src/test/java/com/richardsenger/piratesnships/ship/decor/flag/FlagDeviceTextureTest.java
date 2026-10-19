package com.richardsenger.piratesnships.ship.decor.flag;

import com.richardsenger.piratesnships.law.flag.FlagKind;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * FLG4: the device overlays ({@code tools/gen_flag_textures.py}, run from {@code common/}): one per faction flag, the
 * cloth's size, the device opaque and exactly as on the plain cloth, the field, the hoist tape and the edge swatch
 * transparent, so a customised flag's field shows through everywhere but the device.
 */
class FlagDeviceTextureTest {

    private static final Path TEXTURES = Path.of("src/main/resources/assets/pirates_n_ships/textures");
    private static final List<FlagKind> FACTIONS = List.of(FlagKind.MERCHANT, FlagKind.NAVY, FlagKind.JOLLY_ROGER);

    private static BufferedImage read(String sprite) throws IOException {
        Path file = TEXTURES.resolve(sprite.substring(sprite.indexOf(':') + 1) + ".png");
        assertTrue(Files.isRegularFile(file), "missing " + file);
        return ImageIO.read(file.toFile());
    }

    private static int alpha(int argb) {
        return argb >>> 24;
    }

    @Test
    void everyFactionHasADeviceOfTheClothsSize() throws IOException {
        for (FlagKind kind : FACTIONS) {
            BufferedImage device = read(FlagClothModel.deviceTexture(kind).toString());
            assertEquals(FlagClothModel.TEXTURE_WIDTH, device.getWidth(), kind + " width");
            assertEquals(FlagClothModel.TEXTURE_HEIGHT, device.getHeight(), kind + " height");
            assertTrue(device.getColorModel().hasAlpha(), kind + ": the device needs transparency");
        }
    }

    @Test
    void theDeviceIsThePlainClothsDeviceOverATransparentField() throws IOException {
        for (FlagKind kind : FACTIONS) {
            BufferedImage device = read(FlagClothModel.deviceTexture(kind).toString());
            BufferedImage plain = read(FlagClothModel.texture(kind).toString());
            int opaque = 0, field = 0, fieldClear = 0;
            for (int y = 0; y < FlagClothModel.TEXTURE_HEIGHT; y++) {
                for (int x = 0; x < FlagClothModel.TEXTURE_WIDTH; x++) {
                    int d = device.getRGB(x, y), p = plain.getRGB(x, y);
                    boolean inField = x >= FlagBanner.DESIGN_START_COLUMN && x < FlagClothModel.LENGTH;
                    if (!inField) {
                        assertEquals(0, alpha(d), kind + ": the hoist tape and the edge swatch are the field's (" + x + ", " + y + ")");
                        continue;
                    }
                    field++;
                    if (alpha(d) == 0) {
                        fieldClear++;
                        continue;
                    }
                    opaque++;
                    assertEquals(255, alpha(d), kind + ": the device is opaque at (" + x + ", " + y + ")");
                    assertEquals(p, d, kind + ": the device is drawn as on the plain flag at (" + x + ", " + y + ")");
                }
            }
            assertTrue(opaque >= 20, kind + ": the device has only " + opaque + " pixels");
            assertTrue(fieldClear * 2 > field, kind + ": most of the field shows through (" + fieldClear + " of " + field + ")");
            // a field pixel of every plain flag: the upper fly (column 20, row 1) is the field's colour
            assertEquals(0, alpha(device.getRGB(20, 1)), kind + ": the field at (20, 1) is transparent");
            assertEquals(0, alpha(device.getRGB(5, 3)), kind + ": the field at (5, 3) is transparent");
        }
    }
}
