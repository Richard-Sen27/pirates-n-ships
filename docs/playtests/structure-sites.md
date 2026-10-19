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
