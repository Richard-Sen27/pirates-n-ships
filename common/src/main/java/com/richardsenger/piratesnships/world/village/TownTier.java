package com.richardsenger.piratesnships.world.village;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup;

import java.util.Map;

/**
 * The town tier of the seafarer village (STR11, design.md §10.1 "Port sites by pattern and terraforming"): a village on
 * a good site grows into a town. The structure JSON carries it as {@code town} ({@code PortStructure}'s optional field):
 * the town's jigsaw depth ({@code size}, 9 against the village's 7), its reach ({@code max_distance_from_center}, 80
 * against 64) and its pool aliases (vanilla's {@link PoolAliasLookup}: every jigsaw that names a village pool draws from
 * the town's pool instead: the buildings, the streets with the fountain square, the streetheads with the dock forks).
 *
 * <p><b>The rule</b> ({@link #qualifies}): {@code PortStructure.plan} plans a site whose STR10 score ({@code SiteScore})
 * is at least {@code world.structures.seafarer_village.town_min_score} (0.6) as a town first; the town is kept when its
 * plan keeps at least {@code town_min_share} (0.7) of its pieces, otherwise the site is planned as a village (the
 * village's own {@code min_port_share} rule then applies). STR10b: with {@code town_must_outgrow} (on) the village is
 * planned as well and the town is kept only when it keeps at least as many pieces ({@link #outgrows}). {@code towns} off, or a plan without a scored site (the
 * search off, a direct plan): a village. A town is one structure with the village (same structure set, same placement,
 * the same {@code /locate}); the plan's log line ({@code PlanReport}) says {@code town}.
 */
public record TownTier(int size, int maxDistanceFromCenter, Map<ResourceKey<StructureTemplatePool>, ResourceKey<StructureTemplatePool>> aliases) {

    private static final Codec<ResourceKey<StructureTemplatePool>> POOL = ResourceKey.codec(Registries.TEMPLATE_POOL);

    public static final Codec<TownTier> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(0, 20).fieldOf("size").forGetter(TownTier::size),
            Codec.intRange(1, 128).fieldOf("max_distance_from_center").forGetter(TownTier::maxDistanceFromCenter),
            Codec.unboundedMap(POOL, POOL).fieldOf("pool_aliases").forGetter(TownTier::aliases)
    ).apply(i, TownTier::new));

    public TownTier {
        aliases = Map.copyOf(aliases);
    }

    /**
     * This tier with its reach at most {@code reach} (and at least 1): {@code PortStructure} keeps a town planned off the
     * chunk's middle inside vanilla's 8-chunk reference window ({@code SiteSearch.radiusCap(0)} less the site's offset;
     * the village's search radius was capped for the village's reach).
     */
    public TownTier within(int reach) {
        int capped = Math.max(1, Math.min(maxDistanceFromCenter, reach));
        return capped == maxDistanceFromCenter ? this : new TownTier(size, capped, aliases);
    }

    /** The jigsaw's alias lookup of the town: an aliased pool's town pool, every other pool itself. */
    public PoolAliasLookup lookup() {
        return key -> aliases.getOrDefault(key, key);
    }

    /** Whether a site of {@code score} is planned as a town first (the score rule; the toggle is the caller's). */
    public static boolean eligible(double score, double minScore) {
        return score >= minScore;
    }

    /**
     * STR10b, the keep rule (pure): a town plan that keeps {@code townKept} pieces is kept against the village plan of
     * the same site keeping {@code villageKept} when it keeps at least as many, or always when {@code mustOutgrow}
     * ({@code world.structures.seafarer_village.town_must_outgrow}) is off. STR11's scan found five of forty towns
     * smaller than their village (the dock forks' customs house takes the room beside the fork).
     */
    public static boolean outgrows(int townKept, int villageKept, boolean mustOutgrow) {
        return !mustOutgrow || townKept >= villageKept;
    }

    /**
     * The tier rule (pure): a site of {@code score} whose town plan keeps {@code kept} of {@code planned} pieces is a
     * town when the score reaches {@code minScore} and the share {@code minShare}.
     */
    public static boolean qualifies(double score, int kept, int planned, double minScore, double minShare) {
        return eligible(score, minScore) && planned > 0 && kept >= minShare * planned;
    }
}
