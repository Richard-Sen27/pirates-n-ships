# Port density on the smoke seed (WG7)

The human (2026-10-20): the ports are too far apart. WG7 drops the spacing and separation defaults by about 30 %
(villages 20/7 to 14/5, navy outposts 28/10 to 20/7, pirate islands 36/14 to 26/10, wrecks stay 24/8) and scales the
exclusion zones between the sets with them. This file is the measurement, with STR17's natural-water rule on (its
default), on the dedicated-server smoke seed 2718281828. `PortDensityGameTests#smokeSeedPortDensity` produces every
number (lines `WG7 ...` in the log); rerun it with
`./gradlew :neoforge:runGameTestServer -Ppirates_n_ships.gametest.only=PortDensityGameTests` (about four minutes).

## Method

- **Candidates are what the game would offer.** For each kind the test takes the potential chunk of every grid cell
  within 9,000 blocks of (0, 0) (`SpreadGrid`, the same salts as the structure sets), drops the chunks the exclusion
  zones turn down (our villages and outposts, vanilla's villages and woodland mansions, from their real placements),
  and keeps the chunks where a beach lies within the search's reach (the chunk's middle and, for villages and
  islands, a 5 by 5 lattice 32 blocks round it, since the site search moves a port up to 32 blocks; the outposts
  search radius is 0). The frequency roll (0.8 for outposts and islands) is not applied, so both columns count the
  same candidates; multiply the outpost and island port counts by 0.8 for what a world shows.
- **Sites are searched as the game does** (`PortStructure#search`: the scored lattice, STR17's rule, the jigsaw
  plan), on the seed's cached noise (`SeedTerrain`). Vanilla's biome check is applied where the port ends up (the
  stub's position, y 64): a port the search moved onto non-beach land is counted as no port, as the game would.
- "First 12" are the first 12 candidates per kind in order of distance from (0, 0). "Within 4,000" searches every
  candidate within 4,000 blocks (none were cut off by the cap of 150). Spawn is taken as (0, 0); the smoke world's
  real spawn is within a few hundred blocks of it.
- **Port pairs** are straight-line distances between every two ports found (all three kinds), not the lane search's
  sea route: the lane search needs a built world, and its false "separate seas" verdicts are LANE2's. A straight line
  overstates what a convoy can sail, so read the pairs as an upper bound; the change between the columns is the point.
- The earlier numbers (STR17: 7 of 11 villages, 4 of 8 outposts, 6 of 7 islands; WG6: nearest village 2446 blocks)
  came from a fixed list of sites that `/locate` printed on an older grid. The grids moved, so those sites are not
  candidates any more and the two methods do not compare; the WG6 column below is the same method as WG7's.

## Results

| | WG6 (20/7, 28/10, 36/14) | WG7 (14/5, 20/7, 26/10) |
|---|---|---|
| Grid cells per 1000 x 1000 blocks, villages / outposts / islands | 9.75 / 5.00 / 3.02 | 19.93 / 9.77 / 5.78 |
| Cells per 1000 x 1000 blocks, all three kinds | 17.8 | 35.5 (2.0 times) |
| Cells of the 9,000-block disc left by the exclusion zones, villages / outposts / islands | 1960 of 2480 / 339 of 1272 / 294 of 769 | 4028 of 5071 / 853 of 2486 / 563 of 1471 |
| Candidates with a beach in reach in that disc, villages / outposts / islands | 210 / 5 / 25 | 437 / 20 / 61 |
| First 12 candidates that yield a port, villages / outposts / islands | 3 / 0 of 5 / 3 | 4 / 4 / 7 |
| Candidates within 4,000 blocks, villages / outposts / islands | 36 / 1 / 2 | 67 / 3 / 13 |
| Ports within 4,000 blocks, villages / outposts / islands | 13 / 0 / 1 | 25 / 0 / 8 |
| Nearest village from (0, 0) | 1205 blocks (150 s at 8 blocks/s) | 1212 blocks (151 s) |
| Nearest outpost | none within 9,000 | 4115 blocks (514 s) |
| Nearest island | 3369 blocks (421 s) | 1100 blocks (137 s) |
| Ports found in the three searches (up to 150 candidates each) | 16 | 37 |
| Port pairs within 6,000 blocks (`convoy_max_distance`), straight line | 90 | 547 |
| Port pairs within 3,000 blocks | 36 | 253 |
| Site search per candidate (loaded machine, mean) | villages 1.9 s, outposts 0.6 s, islands 1.6 s | villages 1.9 s, outposts 0.5 s, islands 1.8 s |

## What it says

- **More ports, mostly beyond the first one.** Within 4,000 blocks the villages go from 13 to 25 and the islands from
  1 to 8; the pairs a convoy could sail (within 6,000 blocks) go from 90 to 547. The nearest village does not move
  (1205 to 1212 blocks): it is the same coast, and no new grid cell falls closer to the spawn on a beach. What changes
  is how many villages follow it: 25 ports of the kind inside 4,000 blocks instead of 13. The first-port distance
  of 150 s at 8 blocks/s is therefore not reduced by this change; only the density beyond it is.
- **Outposts are the problem, and it is not the grid.** 853 cells survive the zones in the 9,000-block disc, 20 have a
  beach in reach and 4 become ports (first 12 candidates), against 339, 5 and 0 before. Three things stack: the
  outposts search with radius 0 (their chunk's middle has to be a beach, so a 16 by 16 block target), the 5-chunk zone
  round every village start, and vanilla's village (6) and mansion (10) zones. Making the grid denser still only
  multiplies a very small number; the next steps are, in order of effect: let the outposts search a radius (the cap is
  0 because the 96-block layout would leave the 128-block window; a smaller outpost start or a window-aware search),
  then drop the zone against villages to 3 chunks (the outposts and villages already keep apart by their own reach).
  Neither is built here.
- **The search moves ports onto the wrong biome.** In the runs, 6 (WG6) and 14 (WG7) village searches and 3 and 1 island
  searches ended on a forest, taiga or stony shore after the search moved the port (up to 32 blocks), where vanilla
  then refuses the start (the log lines `the port at ... stands in a biome the structure does not accept`). That is a loss
  the game has today, in both columns, and it hits villages hardest. A biome check
  inside `SiteSearch` (reject lattice points whose biome the structure does not accept) would turn those into ports
  at the next best point. It is `SiteScore`/`SiteSearch` territory, so it is not part of WG7.
- **Exclusion zones.** They are fixed chunk counts sized to what the layouts reach (about 64 blocks, 4 chunks, from the
  start), not to the spacing; at the new village grid (cells of 14 chunks) the old 8-chunk outpost zone (17 by 17
  chunks) would have covered more than a whole cell and removed nearly every outpost, so it is 5 (11 by 11, about 60 %
  of a cell, the share 8 had at 20). Islands go from 6 to 4 against both. The starts of an outpost and a village are
  now at least 6 chunks (96 blocks) apart, islands at least 5 (80 blocks): the 64-block reaches can meet in the worst
  case (an overlap check in a real world is part of the playtest). Vanilla's zones (6 and 10 chunks) are
  unchanged.

## Performance

- Cost per candidate: a site search takes 0.5 to 1.9 s on a loaded machine (scored lattice of 49 points plus the
  plans), and an open-sea candidate costs a few milliseconds; the search runs once per chunk of a placement when it
  generates, off the server thread's tick-critical path like any structure start.
- Candidates per 1000 x 1000 blocks (grid cells): 17.8 before, 35.5 after, 2.0 times, under the three times the brief
  names. The candidates that cost a real search (a beach in reach) are 39 before and 83 within 4,000 blocks after, also
  2.1 times. No coast-aware grid is needed at these numbers; if a later change pushes the ratio past three, the next step
  is a grid that only offers cells with coast in them (the placement could ask the biome source first).
