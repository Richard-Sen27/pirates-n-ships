# Lanes on the smoke seed: biome map against height cells (LANE2, 2026-10-20)

Seed 2718281828 (the dedicated-server smoke test's), vanilla's overworld noise built in a GameTest, nothing generated.
Reproduce: `./gradlew :neoforge:runGameTestServer -Ppirates_n_ships.gametest.only=LaneAuditGameTests` (the pairs,
`lanes.csv`) and `…=LaneMapAuditGameTests` (the depth maps and the rule variants), output in
`neoforge/build/gametest/lane-audit/`. Both classes register nothing unless named, so the suite never runs them.

Times are from a machine at load average 17 to 50 (other agents' builds and test servers); the same work took a fifth
of the time on an idle machine earlier the same day (`noiseFloorMatchesTheGenerator`: 0.068 ms a column idle, 0.33 to
0.61 ms loaded). Sample counts do not depend on the load.

## Port pairs within the convoy range

The 34 port sites within 4,000 blocks of spawn that the smoke test planned on this seed (`world.structure.RealCoastSites`:
16 villages, 9 islands, 9 outposts; WG7's denser grid lands after this audit), each moved to the nearest water cell
within 256 blocks as its berth would be. Every pair 200 to 6,000 blocks apart (`convoy_max_distance`): 522 pairs. Each
mode searches all pairs on one warm set of grids, as a running server does.

| | biome map (LANE1 rules, 32-block cells) | height cells (LANE2, 8-block cells) |
|---|---|---|
| lanes found | 7 | **13** (all 7 of the biome map's, plus 6) |
| separate seas (NO_PATH) | 142 | 478 (419 settled by the local search, 51 after the corridor, 8 after a coarse budget) |
| budget ran out | 1 | 31 |
| no sea at a berth (NO_START, NO_END) | 372 (no ocean or beach cell within 256 blocks of the water the site lies on) | 0 |
| time per search, mean | 7 ms | 480 ms (median 0 ms, 90 % under 1.5 s, worst 36 s), loaded machine |
| time per found lane, mean | | 386 ms |
| terrain samples (columns) | | 727,318 (1,378,663 more answered by the biome prefilter) |

The six new lanes (five were "separate seas" on the biome map, one had no sea at its berth):

| from | to | straight | lane | time |
|---|---|---|---|---|
| 1980 1996 | 2404 404 | 1647 | 3804 | 2.8 s |
| 1980 1996 | 3612 964 | 1931 | 3174 | 0.4 s |
| 1980 1996 | 4140 1956 | 2160 | 2784 | 0.1 s |
| 1980 1996 | 1420 1852 | 578 | 4040 | 0.2 s |
| 1116 3084 | 1372 2956 | 286 | 352 | 0 s (the biome map found no sea at the berth) |
| -1508 2588 | -3524 2484 | 2019 | 2213 | 34 ms |

Why so few lanes at all: on this seed the coast near spawn is a maze of lakes, rivers and enclosed seas, and most port
sites lie on different waters. The height cells settle 419 of the 522 pairs in the local phase (a small closed water
around one of the two). Denser ports (WG7) add more pairs on the same seas.

## WG5's village pair: a true "separate seas"

`village_5017_2200` and `village_6728_3933`, 2,435 blocks apart. On height cells the coarse survey passes (it sees any
water, rivers included), the corridor holds no lane, and the fine search floods the first village's whole sea, 333,020
cells, without reaching the second: NO_PATH within the raised budget of 400,000.

![depth map](lanes-villages.png)

The depth map (x 3400..8400, z 600..5600, a pixel per 5 blocks; brown land, yellow under 2 blocks of water, cyan the
first village's sea as the fine cells flood it, green the second village's water, blue other water, red the coarse
path): the first village lies on the big western sea, the second in an inland lake that reaches the sea only through
rivers a few blocks wide. Rule variants on the same pair (`LaneMapAuditGameTests#villageVariants`):

| fine cells | rule | min depth | verdict |
|---|---|---|---|
| 8 blocks | centre and four corners (the default) | 2 | NO_PATH after 333,020 cells |
| 8 blocks | centre and four corners | 1 | NO_PATH after 341,425 cells |
| 8 blocks | centre only | 2 | budget of 1,000,000 cells ran out |
| 4 blocks | centre and four corners | 2 | budget of 1,000,000 cells ran out |
| 4 blocks | centre only | 1 | lane of 5,485 blocks after 913,950 cells |

Only 4-block cells at a depth of one block join the two, through rivers no convoy ship fits. The verdict stands.

## LANE1's pairs

The seafarer village's berth (1189, 1546) to open water at (5904, 8624): a lane on both maps (9,776 blocks on height
cells, 170,829 cells in all phases, 3.9 s cold). The pirate island (-3027, 4326) and the navy outpost (-5243, 2439):
separate seas on the biome map; on height cells the coarse survey passes (rivers again) and the fine search runs out of
its 400,000 cells, so the reply is "the search budget … ran out", not "separate seas" (18 s cold;
`TerrainLaneGameTests#laneOnePairsOnHeightCells` pins only that there is no lane).

## Accuracy of the terrain read

`TerrainLaneGameTests#noiseFloorMatchesTheGenerator`, 1,024 columns round the village pair: the noise floor equals the
generator's `OCEAN_FLOOR_WG` height on 979, is within a block on 1,009, and gives the same depth verdict on 1,021 (the
three others: the generator finds a floor at 63 where the noise reads 56 to 60, aquifer barriers); the lanes' short scan
(about 4 density rows a column instead of 9) gives the long scan's verdict on all 1,024. The biome prefilter called 448
of 15,876 columns open sea, none shallow; a ring of dry land biomes would have called 211 of 7,998 deep columns land,
so the prefilter never answers land.

## Cost

A first search over a big closed sea costs 10 to 60 s of CPU on this machine (the 333,020-cell flood above: 207,000
columns sampled), spread over `millis_per_check` slices (5 ms a second), so it takes a while of game time; the columns
stay cached (up to 1,000,000 per dimension), and later searches on the same sea take milliseconds. Most of a column's
cost is the 2D terrain terms (continents, erosion, the splines), computed once per column.

## WG8: ports only on water that reaches the sea (2026-10-21)

`LaneAuditGameTests#wg7bPortLanes` (same command as above; writes `wg8_ports.csv` and `wg8_pairs.csv`): every WG7b
candidate within 4,000 blocks of spawn searched as the game does (`PortDensityGameTests#wg7bPorts`), once with
`world.ports.sea_connected_only` off and once on, then every pair of the ports found searched on height cells. Each
port's lane endpoint is the nearest fine water cell within 256 blocks of its start; the "port water" column is WG8's
check at that endpoint.

| | before (check off) | coarse survey only (first build) | after (local search, then the coarse survey) |
|---|---|---|---|
| ports within 4,000 blocks, villages / outposts / islands | 33 / 9 / 9 (of 67 / 22 / 13 candidates) | 32 / 9 / 7 | **20 / 5 / 5** |
| ports whose water does not reach the sea (check at the endpoint) | 22 of 51 (13 villages, 4 outposts, 5 islands) | 0 of 48 (by the coarse survey) | 1 of 30 (an island, the endpoint is not the berth the search checked) |
| pairs 200..6,000 blocks | 1142 | 996 | 370 |
| lanes found | 162 | 162 | 152 |
| separate seas (NO_PATH) / budget ran out | 787 / 193 | 688 / 146 | 99 / 119 |
| pairs 200..3,000 blocks | 543 | 463 | 180 |
| lanes among them | 157 (29 %) | 157 (34 %) | **147 (82 %)** |
| separate seas / budget ran out among them | 349 / 37 | 290 / 16 | 33 / 0 |
| survey time (both searches, all candidates, loaded machine) | 261 s | | 223 s |

- **The coarse survey alone is too lenient.** A 64-block cell is water when any of its five points is, so two waters
  a few blocks apart share a cell, and the smoke seed has seas of ocean biome that are closed (the lanes' local search
  floods them within 20,000 fine cells). With the coarse survey alone the filter dropped only one village and two
  islands, and 290 of the 463 near pairs were still separate seas, 198 of them between two ports the survey called
  open. The check therefore runs the lanes' local phase first: a flood over the 8-block cells (`lanes.min_cells`,
  20,000) without any open sea; a water it floods whole is closed, only a larger one goes on to the coarse survey.
- **Target met for the lanes, not for the villages.** 82 % of the pairs within 3,000 blocks get a lane (the target was
  half), and no port near spawn stands on a closed lake by the check. But 13 of 33 villages (39 %), 4 of 9 outposts and
  4 of 9 islands within 4,000 blocks are gone: more than the third the brief allows. Ten lanes were lost with them
  (ports sharing a small sea whose lanes did not leave it).
- **Next lever (not built):** the ports lost stood on small closed waters, so a larger `sea_reach_cells` does not bring
  them back. What would: denser grids or more candidates per cell on coasts that reach the sea (a placement that asks
  the check before choosing its chunk, i.e. a connectivity-aware grid that offers only cells whose coast reaches open
  sea), or a lower `lanes.min_cells` for the check (smaller enclosed seas would then count as sea, and their convoys
  would stay inside them).
