# Playtest: port sites and terraforming (work package STR10)

The human, 2026-10-19: "have a certain pattern for the generation of structures to get rough locations, where the
better fitting spots can be found, and if they seem to be good overall, adjust certain terrain generational properties
to make it actually work perfectly." Design: docs/design.md §10.1, bullet "Port sites by pattern and terraforming".

Headless coverage: `SiteSearchTest`, `TerraformRulesTest` (the pure rules), `TerraformGameTests` (a village, an island
and an outpost on a bumpy snowy coast with a three-deep lagoon: ground under every foundation cell, no terrain inside a
building, every door clear, the water in front of the pier ship-deep; a house over 3 and over 6 rows of water; the plan
over a lagoon with and without the pads; the search moving a port off a cliff). Real noise, real biomes, beards and
snow are what this playtest is for.

Setup: `./gradlew :neoforge:runClient` (and once on Fabric, `./gradlew :fabric:runClient`), a **new** world (only new
chunks change), cheats on. Please send `latest.log` (grep `STR10`), screenshots with F3 and the seed.

1. **The log line per site.** Fly along a coast for a few minutes (or `/locate structure` each kind twice).
   - **Expected:** for each port one `STR9: <kind> at x z: planned …` line ending in `; STR10 site score 0.xx offset dx dz
     (sea …, berth …, land …, flat …)`; chunks turned down log `STR10: <kind> site at x z rejected: its best point scores
     0.xx`. Outposts always show offset `0 0` (their size leaves no room in vanilla's 8-chunk window).
2. **`/pirates world site score`** standing on a coast (and `/pirates world site score <x> <z>` for another chunk).
   - **Expected:** a header with the chunk's middle and `min_score`, then per kind the score at the middle and the three
     best points with offsets and their parts. A flat low shore scores about 0.7–0.95, a cliff 0.
3. **Pads under every building.** `/locate structure pirates_n_ships:seafarer_village`, `/tp`, walk round every house,
   the tavern, the inn, the chapel, the warehouse; repeat on a pirate island and a navy outpost.
   - **Expected:** no building floats: under each foundation there is ground (grass on soil, sand on the beach); round
     each building a one-block ring of ground level with its foundation, then a step down (or up) per ring to the
     terrain; nothing looks like a box on stilts or a cube of dirt sticking out of the sea.
4. **No terrain in walls or doorways.** Inside each building and in front of each door.
   - **Expected:** no grass, dirt, snow or stone block inside a room or against a doorway; snow layers outside are fine.
5. **From the quay into the village** (your screenshot of 2026-10-19: a sand mound behind the lamp posts). On a fresh
   seed, stand on the dock head's quay and walk inland through its street exit onto the first street piece, on a
   village whose beach rises behind the shore if you can find one.
   - **Expected:** air above the paving all the way, steps of at most one block (a slab or stair on a one-row step); no
     sand or grass mound between the quay and the first cobbled street piece. Report the F3 coordinates if a mound is
     still there (also say whether it lies inside the dock head's area or beside the street opening).
6. **Streets lined up.** Walk along a village street with houses on both sides.
   - **Expected:** each house's floor is level with the street in front of its door (a house far above or below its
     ground may sit up to four blocks off the street; report any with a step of two or more at the door).
7. **Reclaimed shallows.** Find a village or island with a lagoon or shallow bay behind the shore (a spit).
   - **Expected:** a house planned over shallow water (up to four deep) stands on a sandy pad built up from the bottom;
     over deeper water the house is left out or moved as before (no house in the sea on nothing).
8. **Berth and spot depth.** At the pier's end, `/pirates port spot <a ship template>` and deliver or order a large ship
   (or wait for an NPC ship).
   - **Expected:** the water at the berths and straight ahead of the pier, jetty or quay is deep (draught + 3 rows); no
     ship grounds there; a bank or reef more than five rows high in front is left (not dug through).
9. **Toggles.** In the server config `world.structures.site_search.enabled = false` and
   `world.structures.terraform.enabled = false`, new world, same seed.
   - **Expected:** ports sit at their chunk's middle as before STR10 (no `STR10 site score` in the log) and the ground
     is as the noise made it (STR8/STR9's trail beds and door clearing still work). Also try `terraform.apron = 0`
     (only the one-block ring), `max_fill_depth = 0` (no reclaim), `site_search.min_score = 0.6` (fewer, better sites).

## STR13: hills used, not flattened

Your screenshot of 2026-10-19 showed a street ending against a cut face. Find a village (and if you can a pirate island
and a navy outpost) built against a hill: new world, `/locate structure pirates_n_ships:seafarer_village` a few times
until one has rising ground a little inland of its dock head.

1. **Streets climb by stairs.** Walk every street from the dock head inland.
   - **Expected:** where the ground rises two to four blocks along a street, the street is a flight of stone steps
     between retaining walls with a lantern at the top (cobblestone steps and walls on an island, stone bricks with
     andesite kerbs at an outpost); a higher hill is climbed by two flights in a row. Every step is one block or a
     stair/slab; you never have to jump more than a block.
2. **No street ends at a wall.** Walk to the end of every street, trail and lane.
   - **Expected:** a street ends in a turning place, at a stair whose top meets the ground, or runs out onto a ramp up
     the slope; none stops dead against a wall or an earth face two or more blocks high.
3. **Terraces and door steps.** Walk round every building on the slope.
   - **Expected:** uphill of a building the ground is cut level with its floor and held by a stone wall (mossy, with
     vines, on a temperate shore); downhill it still steps down to the terrain. A building standing above its street has
     one to three stone stairs from the street up to its door; every door can be reached from the street without a jump
     of more than a block.
4. **Retaining walls.** Look along the sides of streets cut into the hill and round the terraces.
   - **Expected:** every vertical cut taller than a block is a wall of the port's stone (at most four blocks high,
     ground may continue above it), no bare dirt or stone faces; no wall blocks a doorway.
5. **Toggles.** `world.structures.hills.stairs`, `terraces`, `retaining_walls` off (new world, same seed).
   - **Expected:** streets cut into the hill a block a piece as before (no stair pieces), the ground steps up a block a
     ring round buildings, cut faces are bare earth. `terrace_cut = 0` cuts every uphill ring level.

## STR21: retaining walls, not stone masses

Your screenshot of 2026-10-20 showed a solid block of stone bricks beside a house on a hill. Find a village built
against a hill (as for STR13: new world, `/locate structure pirates_n_ships:seafarer_village` until one has rising ground
inland of its dock head), ideally also a pirate island and a village on a sandy shore.

1. **One block thick.** Walk along every street and round every building cut into the slope.
   - **Expected:** every cut taller than a block is held by a wall one block thick standing against the hill; the
     natural hill (grass, dirt) is right behind it and on top of it. Break a wall block: earth or stone of the hill
     behind, never more wall.
2. **Terraces.** Find a face more than three blocks high (a building or street cut deep into the hill).
   - **Expected:** a wall of at most three blocks, a one-block planted terrace (grass, or the shore's ground) behind it,
     then the next wall, at most three walls up the slope; no wall taller than three.
3. **No stone cubes.** Look over the whole village from above (spectator mode helps).
   - **Expected:** no solid volume of stone bricks or cobblestone anywhere outside the buildings, stairs and quays; no
     wall on a corner where the hill was never cut, none round a natural slope, none along the sides of a stair street
     (its own walls hold it), no wall standing above the ground beside it (a wall standing over lower ground has a slab on
     top).
4. **Lanterns and doors.** Look at every lantern post and doorway near a wall.
   - **Expected:** lantern posts stand on the streets, never on a wall; no wall in front of a door.
5. **Material.** On a temperate shore some wall blocks are mossy with vines, on a cold one cracked; on a sandy shore
   and on the pirate island the walls are cobblestone.
6. **Config.** `world.structures.terraform.wall_max_rows = 2` (new world, same seed): lower walls, more terraces;
   `terrace_depth = 4`: three-block-wide terraces between the walls.
