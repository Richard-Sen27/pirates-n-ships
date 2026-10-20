package com.richardsenger.piratesnships.world.structure;

import com.richardsenger.piratesnships.world.structure.GroundPalette.Base;
import com.richardsenger.piratesnships.world.structure.GroundPalette.Biome;
import com.richardsenger.piratesnships.world.structure.GroundPalette.Ground;
import com.richardsenger.piratesnships.world.structure.GroundPalette.Material;
import com.richardsenger.piratesnships.world.structure.GroundPalette.Sample;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** STR17: {@link GroundPalette}, {@link NaturalWater}, the apron's width and the natural-water side score. */
class NaturalGroundRulesTest {

    static final int SEA = 62;
    /** Draught 4 plus berth depth 3, the default {@code max_basin_cut} 5: at least 3 rows of natural water. */
    static final int DEPTH = 7;
    static final int CUT = 5;

    // --- the palette ----------------------------------------------------------------------------------------------

    @Test
    void theBiomeDecidesWithoutASample() {
        assertEquals(new Ground(Material.SAND, Material.SANDSTONE, Material.SANDSTONE, false),
                GroundPalette.pick(new Biome(Base.BEACH, false), null, false), "a beach: sand");
        assertEquals(new Ground(Material.GRASS, Material.DIRT, Material.STONE, false),
                GroundPalette.pick(new Biome(Base.TEMPERATE, false), null, false), "inland: grass over dirt");
        assertEquals(new Ground(Material.GRASS, Material.DIRT, Material.STONE, true),
                GroundPalette.pick(new Biome(Base.TEMPERATE, true), null, false), "a snowy plain: grass under snow");
        assertEquals(new Ground(Material.SAND, Material.SANDSTONE, Material.SANDSTONE, true),
                GroundPalette.pick(new Biome(Base.BEACH, true), null, false), "a snowy beach: sand under snow");
        assertEquals(Material.STONE, GroundPalette.pick(new Biome(Base.STONY_SHORE, false), null, false).top(), "a stony shore: stone");
        assertEquals(Material.GRAVEL, GroundPalette.pick(new Biome(Base.STONY_SHORE, false), null, true).top(),
                "reclaimed on a stony shore: gravel");
        assertEquals(new Ground(Material.RED_SAND, Material.TERRACOTTA, Material.TERRACOTTA, false),
                GroundPalette.pick(new Biome(Base.BADLANDS, false), null, false), "badlands: red sand over terracotta");
        assertEquals(Material.SAND, GroundPalette.pick(new Biome(Base.DESERT, false), null, false).top(), "a desert: sand");
        assertEquals(Material.SAND, GroundPalette.pick(new Biome(Base.TEMPERATE, false), null, true).top(),
                "filled water inland without land beside it: sand, never grass on the seabed");
    }

    @Test
    void theNearestNaturalColumnWins() {
        // a pad on a snowy beach gets snow over sand, whatever the biome at the pad says
        Ground g = GroundPalette.pick(new Biome(Base.TEMPERATE, false), new Sample(Material.SAND, Material.SAND, true), false);
        assertEquals(new Ground(Material.SAND, Material.SANDSTONE, Material.SANDSTONE, true), g);
        // a meadow next to a beach biome: grass
        g = GroundPalette.pick(new Biome(Base.BEACH, false), new Sample(Material.GRASS, Material.DIRT, false), true);
        assertEquals(new Ground(Material.GRASS, Material.DIRT, Material.STONE, false), g);
        // snow blocks round it: a snow block top, no layer on it, dirt under it when the sample has sand or nothing
        g = GroundPalette.pick(new Biome(Base.TEMPERATE, true), new Sample(Material.SNOW_BLOCK, Material.STONE, true), false);
        assertEquals(new Ground(Material.SNOW_BLOCK, Material.STONE, Material.STONE, false), g);
        assertEquals(Material.DIRT, GroundPalette.filler(Material.SNOW_BLOCK, Material.SAND));
        // a swamp's mud, a jungle's podzol
        assertEquals(Material.MUD, GroundPalette.pick(new Biome(Base.LUSH, false), new Sample(Material.MUD, null, false), false).filler());
        assertEquals(Material.DIRT, GroundPalette.pick(new Biome(Base.LUSH, false), new Sample(Material.PODZOL, Material.DIRT, false), false)
                .filler());
    }

    @Test
    void noLooseFillerHangsOverAir() {
        for (Material top : Material.values()) {
            for (Material under : Material.values()) {
                Material filler = GroundPalette.filler(top, under);
                assertFalse(filler.loose(), top + " over " + under + " has a loose filler " + filler);
                assertFalse(GroundPalette.deep(top, filler).loose(), top + ": loose deep rows");
            }
        }
    }

    // --- the apron ------------------------------------------------------------------------------------------------

    @Test
    void theApronIsAtMostApronWidthWide() {
        assertEquals(1, Terraform.apronSteps(2, 2), "default: the apron and one step");
        assertEquals(2, new TerraformRules.Rules(Terraform.apronSteps(2, 2), 6, 4, 4).outerRing(), "two rings round the footprint");
        assertEquals(0, Terraform.apronSteps(2, 1), "width 1: the apron alone");
        assertEquals(2, Terraform.apronSteps(2, 7), "a wider limit keeps the configured steps");
        assertEquals(0, Terraform.apronSteps(0, 3));
    }

    // --- natural water --------------------------------------------------------------------------------------------

    @Test
    void aColumnHoldsWithEnoughNaturalWater() {
        assertFalse(NaturalWater.holds(SEA + 1, SEA, DEPTH, CUT), "land");
        assertFalse(NaturalWater.holds(SEA, SEA, DEPTH, CUT), "one row of water is a shelf");
        assertFalse(NaturalWater.holds(SEA - 1, SEA, DEPTH, CUT), "two rows");
        assertTrue(NaturalWater.holds(SEA - 2, SEA, DEPTH, CUT), "three rows: at most five to dig");
        assertTrue(NaturalWater.holds(SEA - 20, SEA, DEPTH, CUT), "deep sea");
        assertTrue(NaturalWater.holds(SEA, SEA, DEPTH, 16), "with a large cap any water holds");
        assertFalse(NaturalWater.holds(SEA + 1, SEA, DEPTH, 16), "but never land");
        assertEquals(0, NaturalWater.waterRows(SEA + 3, SEA));
    }

    /** Sea north of z 0: {@code shelf} rows deep for {@code shelfLength} blocks, then {@code deep} rows. */
    static PortStructure.Terrain coast(int shelf, int shelfLength, int deep) {
        return (x, z) -> z >= 0 ? SEA + 2 : z >= -shelfLength ? SEA - shelf + 1 : SEA - deep + 1;
    }

    @Test
    void theRunMustBeOpenNaturalWater() {
        // the last land column at z 0, the sea north
        assertTrue(NaturalWater.openRun(coast(6, 0, 6), SEA, 0, 0, Direction.NORTH, 52, DEPTH, CUT), "deep water all the way");
        assertTrue(NaturalWater.openRun(coast(1, 20, 6), SEA, 0, 0, Direction.NORTH, 52, DEPTH, CUT),
                "a shallow inner half (the pier's root) and deep water beyond");
        assertFalse(NaturalWater.openRun(coast(1, 40, 6), SEA, 0, 0, Direction.NORTH, 52, DEPTH, CUT),
                "a shelf under the berths and the ship spot");
        PortStructure.Terrain sandBar = (x, z) -> z >= 0 || z == -30 || z == -31 ? SEA + 1 : SEA - 5;
        assertFalse(NaturalWater.openRun(sandBar, SEA, 0, 0, Direction.NORTH, 52, DEPTH, CUT), "a sand bar across the run");
        assertTrue(NaturalWater.openRun(sandBar, SEA, 0, 0, Direction.NORTH, 20, DEPTH, CUT), "a shorter run stops before it");
        assertTrue(NaturalWater.openRun(coast(1, 60, 1), SEA, 0, 0, Direction.NORTH, 0, DEPTH, CUT), "run 0: no rule");
        // the lattice never samples the land column itself, whichever way the sea lies
        PortStructure.Terrain east = (x, z) -> x <= 7 ? SEA + 2 : SEA - 6;
        assertTrue(NaturalWater.openRun(east, SEA, 7, 0, Direction.EAST, 52, DEPTH, CUT), "sea east of an odd shore column");
        PortStructure.Terrain west = (x, z) -> x >= -6 ? SEA + 2 : SEA - 6;
        assertTrue(NaturalWater.openRun(west, SEA, -6, 0, Direction.WEST, 52, DEPTH, CUT), "sea west of an even shore column");
    }

    @Test
    void aShelfSideScoresNothingWithTheRule() {
        SiteScore.Params old = new SiteScore.Params(12, 4, 47, 3, 24, 32, 4);
        SiteScore.Params natural = new SiteScore.Params(12, 4, 47, 3, 24, 32, 4, 52, DEPTH, CUT);
        PortStructure.Terrain shelf = coast(1, 60, 1);
        SiteCandidate before = SiteScore.score(shelf, SEA, 0, 8, 0, 8, old);
        SiteCandidate after = SiteScore.score(shelf, SEA, 0, 8, 0, 8, natural);
        assertTrue(before.score() > 0.3, "the old rules took the shelf: " + before);
        assertEquals(0.0, after.score(), 1e-9, "a shelf in front of the only side gives no site: " + after);
        SiteCandidate deep = SiteScore.score(coast(6, 0, 6), SEA, 0, 8, 0, 8, natural);
        assertTrue(deep.score() > 0.3, "deep water keeps its site: " + deep);
        List<SiteCandidate> ranked = SiteSearch.rank(shelf, SEA, 0, 8, 32, 8, natural);
        assertTrue(SiteSearch.best(ranked, 0.3, 4).isEmpty(), "no point on the shelf coast reaches the threshold");
    }
}
