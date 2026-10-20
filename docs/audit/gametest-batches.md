# GameTest batches (TST2, TST3)

Where the full GameTest suite spends its time, and what the central batch grouping (`core/gametest/BatchGrouping`)
changes. Measured with `tools/gametest_batches.py <log>` (batches, tests per batch, seconds per batch from the
"Running test batch" timestamps; `--csv` for every batch).

## How the runner spends its time

- Vanilla runs the tests of one batch at the same time, one batch after another. Each test of a batch waits for its
  chunks, then 20 more ticks, then places its template; the batch ends when its last test ends.
- The GameTest server does not sleep between ticks (`GameTestServer#waitUntilNextTick` only runs queued tasks), so the
  suite's time is the server thread's CPU time. Parallel tests in one batch share the ticks: the 13 default batches of
  50 tests took 83 s for 650 tests (0.13 s a test), the 701 single-test batches 0.55 s a batch (median quarter).
- The grid is not cleared between batches; `MixinGameTestServer` lays out the whole suite's grid up front, so the
  grouping changes only the order of the cells, not the grid's size (2,385 x 2,504 blocks round the origin, well
  inside `GameTestGrid.SAFE_RANGE`).

## Baseline (batch-1514 stage logs, 2026-10-19)

NeoForge (`gametest-1.log`, 1,513 tests, an idle machine, runner: 28.46 min):

| kind | batches | of them 1 test | tests | seconds | s/batch |
|---|---:|---:|---:|---:|---:|
| config | 406 | 401 | 422 | 873 | 2.2 |
| own batch | 344 | 300 | 1091 | 834 | 2.4 |

| tests per batch | batches | seconds |
|---|---:|---:|
| 1 | 701 | 1065 |
| 2-5 | 26 | 549 |
| 6-20 | 10 | 10 |
| 21-50 | 13 | 83 |

The slowest batches:

| batch | tests | seconds |
|---|---:|---:|
| `pirates_n_ships_config_world_resite:0` (`RealCoastGameTests`) | 1 | 689 |
| `pirates_n_ships_village_layout:0` (`VillageLayoutGameTests` placed) | 3 | 195 |
| `pirates_n_ships_structure_layout:0` (`StructureLayoutGameTests` placed) | 3 | 170 |
| `pirates_n_ships_outpost_layout:0` (`OutpostLayoutGameTests` placed) | 3 | 154 |
| `pirates_n_ships_port_terrain:0` | 3 | 14 |
| `pirates_n_ships:0` | 50 | 13 |
| `pirates_n_ships_sailing_turn_half:0` | 1 | 11 |

Fabric (`gametest-fabric.log`, 1,514 tests, 750 batches): 66.0 min of wall clock between the first and the last batch,
while the runner's own stopwatch said 30.72 min (it counts `System.nanoTime`, which stops while macOS sleeps or the
process is starved; the wall clock is what the stage waits for). The slowest batches: `structure_layout` 1,582 s,
`config_world_resite` 717 s, `outpost_layout` 572 s, `config_worldsim_lane_voyage_brig` 233 s, `village_layout` 191 s.

**The finding that matters most:** four batches of ten tests take 1,208 s of the NeoForge suite's 1,707 s (71 %):
`RealCoastGameTests.smokeSeedPortsKeepTheirPieces` (11.5 min of synchronous noise sampling in one tick:
`NoiseBasedChunkGenerator#getFirstFreeHeight` per terrain sample, uncached, for every site twice) and the nine
`*Placed<n>` tests of the three layout classes (each builds a 160 x 160 beach with `setBlock`, about 280,000 blocks with
water and light updates, then places and dumps a whole port). They are CPU on the server thread: no batching makes them
faster. Everything else, all 740 other batches, takes about 8 minutes. **So the target of 15 minutes cannot be
reached by grouping**: those four batches alone are 20 minutes on an idle machine. They need their own package (cache
the noise heights or sample fewer sites; build the beach with section writes or without neighbour updates; or move the
four into a separate slow lane the stage runs less often).

## The grouping rule

See `core/gametest/package-info.java` and `BatchGrouping`. In short, at registration (`ModGameTests.of`):

1. Tests listed in `core/gametest/IsolatedTests` keep their declared batch: 76 whole classes and 62 lists of methods,
   each with its reason (ships that sail, split or are found level-wide; voyages, raids, squads, patrols; whole ports
   or structures; mobs whose AI walks or targets beyond the cell; shots leaving the cell; the clock, the weather, game
   rules, wind or sea-state holds; the port, captain, harbor master and faction registries; markets; tight tick
   windows). Every class with a test outside the default batch was read for it (159 classes, 2026-10-19).
2. `OverrideScan` reads the test's bytecode (`ClassFileScan`, a small class file reader; common has no ASM). A test
   whose overrides are not constants at its start (a computed value, an override in a lambda, a restore of its own,
   `ConfigValue.set`), or that calls `setDayTime`, `setWeatherParameters` or `getGameRules`, keeps its declared batch.
3. A test that overrides config joins the tests that override the same values the same way
   (`pirates_n_ships_config_set_<first field>_<crc>_<part>`).
4. Every other test joins its module's batch (`pirates_n_ships_group_<module>_<part>`).

Shared batches hold at most 40 tests (`-Dpirates_n_ships.gametest.batch_cap`). A shared batch remembers the overrides
it was formed for; any other override in it fails the test with the fix in the message. `-Dpirates_n_ships.gametest.grouping=false`
restores the declared batches. Every test logs `GameTest origin <x, y, z> <test> in <batch>` when it starts.

`SuitePlanTest` (JUnit) plans the whole compiled suite without a game: no shared batch over the cap, every isolated
test in its declared batch and sharing it with no grouped test, one override set per config batch, every
`IsolatedTests` entry an existing test. Its plan on 2026-10-19: 1,512 tests, 753 batches declared, 724 after
grouping; 862 tests keep their batch (852 isolated, 10 with overrides that cannot be known ahead), 540 join module
batches, 110 join config-set batches. It writes the plan to `common/build/tst2-plan.csv`.

Why so few batches go away: almost every test that declared a batch of its own did so for a reason the reading
confirmed (ships under sail, AI, the clock, level-wide registries). The 136 declared batches that do merge took 48 s
of the baseline; the 603 that stay took 1,575 s, of which the four above are 1,208 s.

## Grouped runs (TST2 branch, 2026-10-19)

| run | loader | load | tests | batches | runner | wall | result |
|---|---|---|---:|---:|---:|---:|---|
| 1 | NeoForge | 3 other test servers at its start | 1,513 | 722 | 31.88 min | 31.9 min | all passed |
| 2 | NeoForge | 1 other test server | 1,513 | 722 | 31.72 min | 31.7 min | all passed |
| 3 | NeoForge | 2 other test servers | 1,513 | 722 | 25.28 min | 25.3 min | all passed |
| 4 | Fabric | 1 to 2 other test servers | 1,514 | 722 | 25.29 min | 25.3 min | all passed |

By kind (run 3; the others alike): config 400 batches (389 of one test, 795 s), module groups 26 (544 tests, 24 s
in all), declared batches 296 (698 s). The four heavy batches in every run: `config_world_resite` 619 to 689 s,
`structure_layout` 131 to 206 s, `village_layout` 106 to 133 s, `outpost_layout` 72 to 134 s; together 15 to 19
minutes of each run.

Before and after: 750 batches become 722. The 544 tests of the module groups ran in 18 to 36 s in all (26 batches);
as the declared batches they had been, the same tests took about 1.5 minutes of single-test and default batches in the
baseline. No run was on an idle machine (the merge stage and other agents ran test servers throughout), so the
minutes are not comparable with the baseline's 28.46 idle minutes; the batch counts and per-kind seconds are. No test
failed in a grouped run, so no class had to be added to `IsolatedTests` and no test was changed.

## What would reach the target

1. The four heavy batches (about 20 of the 28 idle minutes): make `RealCoastGameTests` and the `*Placed<n>` layout
   tests cheaper, or run them in a slow lane (a separate scoped run the stage starts in parallel with the suite, or
   once per batch of merges instead of per suite). This is test code, outside TST2's scope.
2. Then the declared single-test batches (about 650 batches, 0.5 to 1 s each, 6 to 10 minutes): each needs a reason
   read out of `IsolatedTests` before it can share. The entries are conservative; the biggest groups are ship tests
   that hold the dimension-wide wind (`WindOverride`) or sea state (`SeaStates.set`) and AI-mob tests. A finer rule
   (tests holding the same wind or sea state share a batch, as config sets do) would need those holds to go through a
   declarative helper the scan can read.

## The slow batches made cheap (TST3, 2026-10-20)

The four batches above, and the two the suite grew since (the town placements of STR11 had joined the world module's
batch with the site search of STR10, 2,133 s in one batch), were CPU on the server thread. What changed (test code
only; no gameplay code, no assertion):

1. **Coasts per chunk section** (`core/gametest/CoastBuilder`). The beaches and coasts are written straight into the
   chunk sections; then, once per chunk, the heightmaps are primed again, the sky light sources refilled, a section
   that turned from air to blocks (or back) is told to the light engine with one light check per column at its top,
   and the chunk is resent to its watchers. No neighbour shape updates, no `onPlace` (no scheduled water and sand
   ticks), no light task per block. The blocks are the same. Users: the three layout classes (`straightBeach`) and
   `PortTerrainGameTests.buildBumpyShore`, `HillGameTests.buildHill`, `TerraformGameTests.buildCoast` and its rising
   beach (`fill`). A 160 by 160 beach (270,000 blocks) takes 60 to 330 ms, a town's 224 by 224 (542,000) under 1 s.
2. **The seed's noise, cached and sampled a cell at a time** (`world/structure/SeedTerrain`). The real-coast tests
   plan on a `ChunkGenerator` that wraps the overworld noise generator and keeps every `getBaseHeight` answer per
   heightmap type and column, so every reader shares it (the plan's terrain, the jigsaw's terrain-matching heights,
   the levelling's surface rows). A miss samples the whole noise cell (4 by 4 columns, every heightmap type) with one
   `NoiseChunk`, walked as the generator's chunk fill walks it; `RealCoastGameTests.seedTerrainMatchesTheNoise`
   checks 1,024 column answers against the generator's own `getBaseHeight` (equal). The smoke seed test plans each
   site with STR8's rules and with STR9's back to back on one cache (the override is flipped per site), the search
   test plans the chunk's middle and searches each site on one cache; the cache is dropped between sites. Sampling is
   97 % of both tests' time: 74,369 distinct columns (smoke seed) and 72,443 (search) are read; a column on its own
   costs about 6 ms, a cell about 8 ms. Two by two cells at once was slower (303 s against 225 s): the planning reads
   about three columns per cell, scattered.
3. **The slow lane** (`IsolatedTests.slow(...)`): the two real-coast tests, each in its own declared batch, with the
   reason. `tools/gametest_batches.py` reports the slow lane's batches apart and flags every other batch over
   `--slow` seconds (60) as unlisted; `SuitePlanTest.slowTestsAreRealAndKeepTheirBatch` checks the entries. The stage
   script is unchanged: the suite runs them as before.
4. The town placements (`VillageLayoutGameTests.townPlaced1..3`) are listed in `IsolatedTests` like the village
   placements (they register ports and place every resident); they keep `pirates_n_ships_town_layout`.

The smoke seed test keeps all 147 sites: its results are the same to the piece (STR8 and STR9 totals per kind, the
search's ports and pieces per kind identical before and after).

### Measured

No run was on an idle machine except where noted; the merge stage and other agents ran test servers. Compare
columns of one row only.

Scoped runs of `RealCoastGameTests`, the three layout classes (seconds per batch):

| batch | before (TST2 idle baseline) | before (3 other servers) | height memo only | final (1 other server) |
|---|---:|---:|---:|---:|
| `config_world_resite` (smoke seed) | 689 | 1,385 | 651 | 155 |
| `real_coast_search` (was inside `group_world_0`) | in the 83 s default batches | in 2,133 | in 653 | 164 |
| `group_world_0` (with the town placements before) | | 2,133 | 653 | 9 |
| `town_layout` | | (in `group_world_0`) | | 7 |
| `structure_layout` | 170 | 744 | 16 | 2 |
| `village_layout` | 195 | 632 | 44 | 13 |
| `outpost_layout` | 154 | 252 | 34 | 10 |

The two real-coast tests alone, the same load: a column at a time 434 s (smoke seed) and 601 s (search), a cell at a
time 225 s and 241 s. Per placed test after the change: built and placed in 2 to 9 s, checked in 0.5 to 3 s.

Three scoped runs on the final tree, all green: the four classes with `PortTerrainGameTests`, `TerraformGameTests`
and `HillGameTests` (41 tests, 7.7 min), then the four classes twice (25 tests, 7.4 and 5.7 min; the last: smoke seed
152 s, search 138 s, every layout and town batch 3 to 14 s).

Full suites:

| run | loader | load | tests | batches | runner | slow lane | the rest | result |
|---|---|---|---:|---:|---:|---:|---:|---|
| 1 | NeoForge | 3 other test servers throughout; before the terraform, hill and rising coasts used the builder | 1,584 | 774 | 58.25 min | 341 + 320 s | 47.2 min | all passed |
| 2 | NeoForge | idle at its start, 3 other test servers by its end; the wall clock ran 38.5 min (the search test's own clock said 219 s of its 718: starved or asleep) | 1,584 | 774 | 30.30 min | 299 + 718 s | 21.6 min | all passed |
| 3 | Fabric | shared with other agents | 1,585 | 774 | 23.87 min | 218 + 154 s | 18.0 min | all passed |

Runs 2 and 3 are on the tree after main's batches 5 and 6 (the last merge of main into the branch). **The target
(under 15 minutes on an idle machine) is not proven**: the machine was never idle for a whole suite while the
measurements ran (other agents and the merge stage ran test servers). What can be said: the six slow batches that
held 20 of the 28 idle minutes (and 59 of 86 loaded minutes in the scoped baseline) now hold 6 to 17 minutes of a
loaded run, almost all of it the two real-coast tests; the layout, town, terraform and hill batches are seconds.
On the idle baseline's scale (the smoke seed test took 689 s idle, 1,385 s under the scoped baseline's load, 155 s
under a lighter load now) the two slow-lane tests should take about two minutes each on an idle machine, which puts
the idle suite near 12 minutes; the next idle stage run will tell.

What would cut the slow lane further: fewer columns read by the planning (gameplay code: `SiteScore` and the plan's
probes read about 500 distinct columns a site, scattered over about 190 cells), or fewer sites (the smoke seed test's
147 and the search test's 36; both kept, so their assertions keep their reach).
