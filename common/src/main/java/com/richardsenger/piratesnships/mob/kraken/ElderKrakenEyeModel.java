package com.richardsenger.piratesnships.mob.kraken;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * The item model of the elder kraken's eye (KRK2), written by datagen: a small 3D eye of unrotated boxes on the item
 * palette sheets (tools/gen_item_palette.py), no Blockbench source. A pale ball of three crossed boxes (bone, with red
 * veins on its sides), a dark red lid ring on the front, a glowing sea-green iris (map_sea, map_sea_dark rim) and a black
 * slit pupil with a glint. Each face samples the middle 2×2 of its 4×4 palette patch.
 */
final class ElderKrakenEyeModel {

    private ElderKrakenEyeModel() {
    }

    /** Palette patch: texture key and the patch's top-left corner (4×4 cells on a 16×16 sheet). */
    private record Patch(String texture, int u, int v) { }

    private static final Patch BONE = new Patch("#0", 0, 12);
    private static final Patch BLACK = new Patch("#0", 4, 12);
    private static final Patch RED = new Patch("#0", 8, 12);
    private static final Patch LID = new Patch("#4", 8, 4);     // flag_red_dark
    private static final Patch IRIS = new Patch("#4", 8, 8);    // map_sea
    private static final Patch IRIS_RIM = new Patch("#4", 12, 8); // map_sea_dark
    private static final Patch GLINT = new Patch("#4", 12, 0);  // flag_white

    static JsonElement json() {
        JsonObject root = new JsonObject();
        root.addProperty("gui_light", "front");
        JsonObject textures = new JsonObject();
        textures.addProperty("0", "pirates_n_ships:item/palette");
        textures.addProperty("4", "pirates_n_ships:item/palette_5");
        textures.addProperty("particle", "pirates_n_ships:item/palette_5");
        root.add("textures", textures);
        JsonArray elements = new JsonArray();
        // the ball: three crossed boxes
        elements.add(box("ball_x", new double[]{3, 4.5, 4.5}, new double[]{13, 11.5, 11.5}, BONE));
        elements.add(box("ball_y", new double[]{4.5, 3, 4.5}, new double[]{11.5, 13, 11.5}, BONE));
        elements.add(box("ball_z", new double[]{4.5, 4.5, 3}, new double[]{11.5, 11.5, 13}, BONE));
        // veins on the sides and the top
        elements.add(box("vein_east", new double[]{12.9, 7, 5.5}, new double[]{13.1, 7.6, 10.5}, RED));
        elements.add(box("vein_west", new double[]{2.9, 8.4, 5}, new double[]{3.1, 9, 10}, RED));
        elements.add(box("vein_up", new double[]{6, 12.9, 5.5}, new double[]{6.6, 13.1, 10.5}, RED));
        // the front: lid ring, iris rim, iris, slit pupil, glint (each a little proud of the one behind)
        elements.add(box("lid", new double[]{4, 4, 12.9}, new double[]{12, 12, 13.2}, LID));
        elements.add(box("iris_rim", new double[]{4.8, 4.8, 13.1}, new double[]{11.2, 11.2, 13.4}, IRIS_RIM));
        elements.add(box("iris", new double[]{5.4, 5.4, 13.3}, new double[]{10.6, 10.6, 13.6}, IRIS));
        elements.add(box("pupil", new double[]{7.4, 5.8, 13.5}, new double[]{8.6, 10.2, 13.8}, BLACK));
        elements.add(box("glint", new double[]{9.2, 9.2, 13.6}, new double[]{9.9, 9.9, 13.85}, GLINT));
        root.add("elements", elements);
        JsonObject display = new JsonObject();
        display.add("gui", transform(new double[]{12, -24, 0}, new double[]{0, 0, 0}, 0.95));
        display.add("ground", transform(new double[]{0, 0, 0}, new double[]{0, 2, 0}, 0.5));
        display.add("fixed", transform(new double[]{0, 180, 0}, new double[]{0, 0, 0}, 0.9));
        display.add("thirdperson_righthand", transform(new double[]{0, 0, 0}, new double[]{0, 2.5, 1.5}, 0.45));
        display.add("thirdperson_lefthand", transform(new double[]{0, 0, 0}, new double[]{0, 2.5, 1.5}, 0.45));
        display.add("firstperson_righthand", transform(new double[]{0, -20, 0}, new double[]{1, 3, 0}, 0.5));
        display.add("firstperson_lefthand", transform(new double[]{0, 20, 0}, new double[]{1, 3, 0}, 0.5));
        display.add("head", transform(new double[]{0, 180, 0}, new double[]{0, 13, 7}, 1.0));
        root.add("display", display);
        return root;
    }

    private static JsonObject box(String name, double[] from, double[] to, Patch patch) {
        JsonObject e = new JsonObject();
        e.addProperty("name", name);
        e.add("from", array(from));
        e.add("to", array(to));
        JsonObject faces = new JsonObject();
        for (String face : new String[]{"north", "east", "south", "west", "up", "down"}) {
            JsonObject f = new JsonObject();
            f.add("uv", array(new double[]{patch.u() + 1, patch.v() + 1, patch.u() + 3, patch.v() + 3}));
            f.addProperty("texture", patch.texture());
            faces.add(face, f);
        }
        e.add("faces", faces);
        return e;
    }

    private static JsonObject transform(double[] rotation, double[] translation, double scale) {
        JsonObject t = new JsonObject();
        t.add("rotation", array(rotation));
        t.add("translation", array(translation));
        t.add("scale", array(new double[]{scale, scale, scale}));
        return t;
    }

    private static JsonArray array(double[] values) {
        JsonArray a = new JsonArray();
        for (double v : values) a.add(v);
        return a;
    }
}
