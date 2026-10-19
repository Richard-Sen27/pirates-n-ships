package com.richardsenger.piratesnships.worldsim.voyage;

import java.util.List;
import java.util.Locale;
import net.minecraft.resources.ResourceLocation;

/**
 * How an NPC voyage picks its ship from a template list (SHIP4a, design.md §10.4), pure: each listed template weighs
 * by its class, {@link Kind#of} read from its id: a path with "cutter" in it is a {@link Kind#CUTTER}, one with "brig" a
 * {@link Kind#BRIG}, anything else (the sloops, a datapack's own ship) a {@link Kind#SLOOP}. The weights come from the
 * faction's config ({@code world_simulation.navy.*_weight} for patrols, {@code world_simulation.raids.*_weight} for
 * raiders and pirate captains), read when the voyage departs. A template whose weight is 0 is never picked; when every
 * listed template weighs 0 the pick falls back to an even draw over the list (as before SHIP4a), so a config can never
 * leave a faction without ships.
 */
public final class TemplateWeights {

    /** A ship's class for the weights. */
    public enum Kind {
        SLOOP, BRIG, CUTTER;

        /** The class of template {@code id}, by its path. */
        public static Kind of(ResourceLocation id) {
            String path = id.getPath().toLowerCase(Locale.ROOT);
            if (path.contains("cutter")) return CUTTER;
            if (path.contains("brig")) return BRIG;
            return SLOOP;
        }
    }

    /** The weight of each class; negative values count as 0. */
    public record Weights(int sloop, int brig, int cutter) {

        /** The weights before SHIP4a: an even draw. */
        public static final Weights EVEN = new Weights(1, 1, 1);

        public int of(Kind kind) {
            int w = switch (kind) {
                case SLOOP -> sloop;
                case BRIG -> brig;
                case CUTTER -> cutter;
            };
            return Math.max(0, w);
        }

        public int of(ResourceLocation id) {
            return of(Kind.of(id));
        }
    }

    private TemplateWeights() {
    }

    /**
     * The index of the template picked from {@code ids} by {@code weights} with {@code roll} in [0, 1): the templates
     * laid end to end by weight and the roll's point among them; an even draw when no template weighs anything; -1 for
     * an empty list.
     */
    public static int pick(List<ResourceLocation> ids, Weights weights, double roll) {
        if (ids.isEmpty()) return -1;
        double r = Math.min(Math.max(roll, 0.0), Math.nextDown(1.0));
        long total = 0;
        for (ResourceLocation id : ids) total += weights.of(id);
        if (total <= 0) return (int) Math.floor(r * ids.size());
        double at = r * total;
        long sum = 0;
        for (int i = 0; i < ids.size(); i++) {
            int w = weights.of(ids.get(i));
            sum += w;
            if (w > 0 && at < sum) return i;
        }
        // floating point at the very top: the last template with a weight
        for (int i = ids.size() - 1; i >= 0; i--) {
            if (weights.of(ids.get(i)) > 0) return i;
        }
        return ids.size() - 1;
    }

    /** The chance of each template in {@code ids} being picked (for the tests and the docs). */
    public static double[] chances(List<ResourceLocation> ids, Weights weights) {
        double[] out = new double[ids.size()];
        long total = 0;
        for (ResourceLocation id : ids) total += weights.of(id);
        for (int i = 0; i < ids.size(); i++) {
            out[i] = total <= 0 ? 1.0 / ids.size() : (double) weights.of(ids.get(i)) / total;
        }
        return out;
    }
}
