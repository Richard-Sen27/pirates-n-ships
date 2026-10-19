package com.richardsenger.piratesnships.mob.client;

import com.richardsenger.piratesnships.mob.sailor.SailorLooks;
import com.richardsenger.piratesnships.mob.village.VillageRole;
import com.richardsenger.piratesnships.mob.village.VillagerOutfit;
import software.bernie.geckolib.animation.AnimationProcessor;
import software.bernie.geckolib.cache.object.GeoBone;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/**
 * LIFE5: which optional {@code v_} bones of the sailor geometry a sheet shows (art/README.md, "Village geometry
 * (LIFE5)"). One table for every model that draws that geometry: the villager's ({@link VillagerOutfit#bones}), the
 * sailor's ({@link SailorLooks#bones}) and the crew member in an outfit, who only knows its sheet's name
 * ({@code CrewMember#outfit}: a role id, {@code villager_<role>[_<n>]}, {@code sailor[_<n>]}). The bone sets are shared
 * by every entity drawing the geometry (GeckoLib keeps one baked model per file), so each model sets them every frame,
 * the harbor master and any other sheet without a set hiding them all ({@link #show}).
 *
 * <p>Other geometries' sheets (MOB6: {@code pirate_<kind>}) can add their own lookup through {@link #addResolver}; the
 * table here keeps them out.
 */
public final class LookBones {

    private static final Map<String, Set<String>> BY_TEXTURE = new HashMap<>();
    private static final List<Function<String, Optional<Set<String>>>> RESOLVERS = new CopyOnWriteArrayList<>();

    static {
        for (VillageRole role : VillageRole.values()) {
            VillagerOutfit outfit = VillagerOutfit.of(role);
            for (int look = 0; look < VillagerOutfit.LOOKS; look++) BY_TEXTURE.put(outfit.texture(look), outfit.bones(look));
            BY_TEXTURE.put(role.id(), outfit.bones(0)); // a hired villager's outfit is its role id (LIFE1)
        }
        for (int look = 0; look < SailorLooks.COUNT; look++) BY_TEXTURE.put(SailorLooks.texture(look), SailorLooks.bones(look));
    }

    private LookBones() {
    }

    /**
     * The bones the sheet (or crew outfit) {@code name} shows: a village role id, a villager's or sailor's texture name,
     * or what a registered resolver knows; empty for anything else (the harbor master, the crew's own look).
     */
    public static Set<String> forTexture(String name) {
        if (name == null || name.isEmpty()) return Set.of();
        Set<String> known = BY_TEXTURE.get(name);
        if (known != null) return known;
        for (Function<String, Optional<Set<String>>> r : RESOLVERS) {
            Optional<Set<String>> set = r.apply(name);
            if (set.isPresent()) return set.get();
        }
        return Set.of();
    }

    /** Hook for another geometry's sheets (e.g. MOB6's pirate kinds): consulted for names the table does not know. */
    public static void addResolver(Function<String, Optional<Set<String>>> resolver) {
        RESOLVERS.add(resolver);
    }

    /**
     * Shows the sailor geometry's optional bones in {@code shown} and hides the others on the model the processor holds
     * (bones it does not have are skipped, so this is a no-op on other geometries).
     */
    public static void show(AnimationProcessor<?> processor, Set<String> shown) {
        for (String name : VillagerOutfit.Bones.ALL) {
            GeoBone bone = processor.getBone(name);
            if (bone != null) bone.setHidden(!shown.contains(name));
        }
    }
}
