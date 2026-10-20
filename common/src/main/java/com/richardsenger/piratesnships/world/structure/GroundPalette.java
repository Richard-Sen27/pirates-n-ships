package com.richardsenger.piratesnships.world.structure;

import org.jetbrains.annotations.Nullable;

/**
 * The ground a port's pads, aprons, terraces and reclaimed columns are dressed with (STR17, design.md §10.1 "Ground that
 * matches the biome, piers only in natural water"). Pure: materials and biome traits in, the column's top, filler and
 * deep blocks and whether it gets a snow layer out; {@link Terraform} turns the materials into block states.
 *
 * <p><b>The rule.</b> The nearest untouched natural column within {@link #SAMPLE_REACH} blocks ({@link Sample}) wins: its
 * top block is the column's top (snow over sand on a snowy beach, grass on a meadow, stone on a stony shore), its
 * filler follows the top, and it carries its snow (a snow layer on it, or the biome there snows). Without a sample the
 * biome decides ({@link #byBiome}): beaches, deserts sand; badlands red sand over terracotta; stony shores stone; jungles,
 * swamps and every other land grass over dirt; a snowy biome adds a snow layer (none over a snow block). A reclaimed
 * column (it was water) without a sample is sand (gravel on a stony shore), never grass.
 */
public final class GroundPalette {

    /** How far round a column the nearest natural column is looked for. */
    public static final int SAMPLE_REACH = 8;

    /** The ground materials a pad uses. */
    public enum Material {
        GRASS, DIRT, PODZOL, MYCELIUM, MUD, SAND, RED_SAND, SANDSTONE, RED_SANDSTONE, GRAVEL, CLAY, STONE, SNOW_BLOCK, TERRACOTTA;

        /** Whether this is a falling or loose block (sand, red sand, gravel). */
        public boolean loose() {
            return this == SAND || this == RED_SAND || this == GRAVEL;
        }
    }

    /** The biome's base kind (the land beside a port). */
    public enum Base {
        TEMPERATE, BEACH, STONY_SHORE, LUSH, DESERT, BADLANDS
    }

    /** The biome at a column: its kind and whether it snows there. */
    public record Biome(Base base, boolean snowy) {
    }

    /** The nearest untouched natural column: its top block, the block under it, and its snow. */
    public record Sample(Material top, @Nullable Material under, boolean snow) {
    }

    /** A column's dressing: its top, the {@link Terraform#FILLER_ROWS} rows under it, the rest, and a snow layer on top. */
    public record Ground(Material top, Material filler, Material deep, boolean snowLayer) {
    }

    private GroundPalette() {
    }

    /** The ground of a column in {@code biome} with the nearest sample (null: none within reach); {@code reclaimed}: it was water. */
    public static Ground pick(Biome biome, @Nullable Sample nearest, boolean reclaimed) {
        if (nearest != null) {
            Material top = nearest.top();
            // a reclaimed column under a sampled meadow still gets the meadow's grass (the pad joins the land beside it)
            Material filler = filler(top, nearest.under());
            return new Ground(top, filler, deep(top, filler), nearest.snow() && top != Material.SNOW_BLOCK);
        }
        Ground ground = byBiome(biome.base(), reclaimed);
        return new Ground(ground.top(), ground.filler(), ground.deep(), biome.snowy() && ground.top() != Material.SNOW_BLOCK);
    }

    /** The biome's default ground (no snow; {@link #pick} adds it). */
    public static Ground byBiome(Base base, boolean reclaimed) {
        return switch (base) {
            case BEACH, DESERT -> new Ground(Material.SAND, Material.SANDSTONE, Material.SANDSTONE, false);
            case BADLANDS -> new Ground(Material.RED_SAND, Material.TERRACOTTA, Material.TERRACOTTA, false);
            case STONY_SHORE -> reclaimed ? new Ground(Material.GRAVEL, Material.STONE, Material.STONE, false)
                    : new Ground(Material.STONE, Material.STONE, Material.STONE, false);
            case TEMPERATE, LUSH -> reclaimed ? new Ground(Material.SAND, Material.SANDSTONE, Material.SANDSTONE, false)
                    : new Ground(Material.GRASS, Material.DIRT, Material.STONE, false);
        };
    }

    /** The rows under a top: dirt under soil, sandstone under sand, terracotta under red sand, the sample's own block under snow. */
    public static Material filler(Material top, @Nullable Material under) {
        return switch (top) {
            case GRASS, DIRT, PODZOL, MYCELIUM -> Material.DIRT;
            case MUD -> Material.MUD;
            // sandstone, not sand: a pad's lowest fill row may lie over air (the bounded fill under a floor)
            case SAND -> Material.SANDSTONE;
            case RED_SAND -> under == Material.TERRACOTTA ? Material.TERRACOTTA : Material.RED_SANDSTONE;
            case SNOW_BLOCK -> under == null || under == Material.SNOW_BLOCK || under.loose() ? Material.DIRT : under;
            case GRAVEL, STONE -> Material.STONE;
            case CLAY -> Material.CLAY;
            case SANDSTONE -> Material.SANDSTONE;
            case RED_SANDSTONE -> Material.RED_SANDSTONE;
            case TERRACOTTA -> Material.TERRACOTTA;
        };
    }

    /** The deep rows: sandstone under sand, terracotta under red sand and terracotta, stone otherwise. */
    public static Material deep(Material top, Material filler) {
        if (top == Material.SAND || filler == Material.SAND || filler == Material.SANDSTONE) return Material.SANDSTONE;
        if (top == Material.RED_SAND || filler == Material.TERRACOTTA) return Material.TERRACOTTA;
        if (filler == Material.RED_SANDSTONE) return Material.RED_SANDSTONE;
        return Material.STONE;
    }
}
