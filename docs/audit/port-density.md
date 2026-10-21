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
  Real lanes (LANE2, `docs/audit/lanes.md`): on 34 earlier port sites within 4,000 blocks of spawn, 522 pairs within
  6,000 blocks gave 13 lanes on the terrain's height cells against 7 on the biome map; most sites there lie on
  different lakes and seas. The same audit on this grid's ports needs their positions (`LaneAuditGameTests#SITES`).
- The earlier numbers (STR17: 7 of 11 villages, 4 of 8 outposts, 6 of 7 islands; WG6: nearest village 2446 blocks)
  came from a fixed list of sites that `/locate` printed on an older grid. The grids moved, so those sites are not
  candidates any more and the two methods do not compare; the WG6 column below is the same method as WG7's.

## Results

| | WG6 (20/7, 28/10, 36/14) | WG7 (14/5, 20/7, 26/10) | WG7b (same grids, outposts search a radius, outpost zone 3, biome-checked search) |
|---|---|---|---|
| Grid cells per 1000 x 1000 blocks, villages / outposts / islands | 9.75 / 5.00 / 3.02 | 19.93 / 9.77 / 5.78 | 19.93 / 9.77 / 5.78 |
| Cells per 1000 x 1000 blocks, all three kinds | 17.8 | 35.5 (2.0 times) | 35.5 |
| Cells of the 9,000-block disc left by the exclusion zones, villages / outposts / islands | 1960 of 2480 / 339 of 1272 / 294 of 769 | 4028 of 5071 / 853 of 2486 / 563 of 1471 | 4028 of 5071 / 1510 of 2486 / 563 of 1471 |
| Candidates with a beach in reach in that disc, villages / outposts / islands | 210 / 5 / 25 | 437 / 20 / 61 | 437 / 140 / 61 |
| First 12 candidates that yield a port, villages / outposts / islands | 3 / 0 of 5 / 3 | 4 / 4 / 7 | 5 / 4 / 8 |
| Candidates within 4,000 blocks, villages / outposts / islands | 36 / 1 / 2 | 67 / 3 / 13 | 67 / 22 / 13 |
| Ports within 4,000 blocks, villages / outposts / islands | 13 / 0 / 1 | 25 / 0 / 8 | 33 / 9 / 9 |
| Nearest village from (0, 0) | 1205 blocks (150 s at 8 blocks/s) | 1212 blocks (151 s) | 1212 blocks (151 s) |
| Nearest outpost | none within 9,000 | 4115 blocks (514 s) | 1539 blocks (192 s) |
| Nearest island | 3369 blocks (421 s) | 1100 blocks (137 s) | 1100 blocks (137 s) |
| Ports found in the three searches (up to 150 candidates each) | 16 | 37 | 51 |
| Port pairs within 6,000 blocks (`convoy_max_distance`), straight line | 90 | 547 | 1151 |
| Port pairs within 3,000 blocks | 36 | 253 | 556 |
| Site search per candidate (loaded machine, mean) | villages 1.9 s, outposts 0.6 s, islands 1.6 s | villages 1.9 s, outposts 0.5 s, islands 1.8 s | villages 1.7 s, outposts 1.6 s, islands 1.6 s |

WG7b was added after the first two columns were measured. The WG6 and WG7 columns were measured with the search as
STR17 left it and are kept as recorded; the WG7b column is the same grids with the two changes below. (The test's
`WG6` run now uses the WG7b search too, as a control: 16 villages, 1 outpost and 1 island within 4,000 blocks.)

## What WG7b changed

- **Outposts search a radius.** The outpost's jigsaw may reach 96 blocks, which left the window formula
  (`128 - reach - 24 - 8`) with radius 0. Its layouts reach about 64 in the dumps, so `SiteSearch.OUTPOST_REACH` (72)
  now stands in for the 96 when the cap is worked out: radius 24 blocks (step 8). The outpost's village zone drops from
  5 to 3 chunks. Risk: a rare layout that runs the full 96 blocks from a start moved 24 blocks may lose its far end in
  vanilla's window.
- **A moved port keeps a valid biome.** `PortStructure#search` leaves out the lattice points whose biome, read at the
  stub's position (sea surface + 2, y 64), is not one the structure accepts (the generation context's `validBiome`,
  vanilla's own rule), ranks the rest, and checks the biome at the real stub of each plan before accepting it. The
  alternative, keeping the stub on the original beach cell and moving only the plan, was not chosen: the stub's
  position is the plan's anchor, so the plan would not move. The log lines `stands in a biome the structure does not
  accept` are gone (6 and 14 village rejections before).
- Result: the nearest outpost is 1539 blocks (192 s) instead of 4115, outposts within 4,000 blocks go from 0 to 9,
  villages from 25 to 33, and the pairs within 6,000 blocks from 547 to 1151. The searched candidates within 4,000
  blocks rise to 102 (2.6 times WG6's 39, 1.2 times WG7's 83), the outposts now costing real searches (1.6 s each);
  still under three times.

## What it says

- **More ports, mostly beyond the first one.** Within 4,000 blocks the villages go from 13 to 25 and the islands from
  1 to 8; the pairs a convoy could sail (within 6,000 blocks) go from 90 to 547. The nearest village does not move
  (1205 to 1212 blocks): it is the same coast, and no new grid cell falls closer to the spawn on a beach. What changes
  is how many villages follow it: 25 ports of the kind inside 4,000 blocks instead of 13. The first-port distance
  of 150 s at 8 blocks/s is therefore not reduced by this change; only the density beyond it is.
- **(Before WG7b) Outposts are the problem, and it is not the grid.** 853 cells survive the zones in the 9,000-block disc, 20 have a
  beach in reach and 4 become ports (first 12 candidates), against 339, 5 and 0 before. Three things stack: the
  outposts search with radius 0 (their chunk's middle has to be a beach, so a 16 by 16 block target), the 5-chunk zone
  round every village start, and vanilla's village (6) and mansion (10) zones. Making the grid denser still only
  multiplies a very small number; the next steps are, in order of effect: let the outposts search a radius (the cap is
  0 because the 96-block layout would leave the 128-block window; a smaller outpost start or a window-aware search),
  then drop the zone against villages to 3 chunks (the outposts and villages already keep apart by their own reach).
  Neither is built here.
- **(Before WG7b) The search moves ports onto the wrong biome.** In the runs, 6 (WG6) and 14 (WG7) village searches and 3 and 1 island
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

## WG8: only water that reaches the sea

With `world.ports.sea_connected_only` on (the default since WG8), a site counts only when its water connects to the
open sea as a lane search sees it (`docs/audit/lanes.md`, section WG8, for the method and the lanes). On the WG7b grid
within 4,000 blocks of spawn (`LaneAuditGameTests#wg7bPortLanes`):

| | villages | outposts | islands | all | pairs within 3,000 with a lane |
|---|---|---|---|---|---|
| check off | 33 of 67 candidates | 9 of 22 | 9 of 13 | 51 | 157 of 543 |
| check on | 20 of 67 | 5 of 22 | 5 of 13 | 30 | 147 of 180 |

The check costs 13 of 33 villages (39 %), more than the third the brief allowed; the next lever is in `lanes.md`. The
search time per candidate does not rise (223 s for all candidates with the check against 261 s without: rejected sites
skip the jigsaw). This file's `PortDensityGameTests` runs with the check on, so its WG6 and WG7b columns from now on
count only sea-connected ports.
