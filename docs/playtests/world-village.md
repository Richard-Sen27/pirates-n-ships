# Playtest: seafarer villages at the coast (work package WG1)

The shore probe, rotation, berth extraction, climate mapping, port registry and the worldgen JSON are covered by JUnit
tests. GameTests place the village (dock head, pier, a street and its end) on a hand-built beach facing north and east
and check the quay edge, the pier deck height, both berths in the water, the port with two berths, the bound desk and
the `enabled` toggle. Only a real world shows where villages actually land, how they meet natural terrain and whether
the buildings collide.

Setup: `./gradlew :neoforge:runClient`, a **new** creative world (default world type; villages only generate in new
chunks), cheats on. Please send `latest.log` and screenshots, and note the world seed.

## Steps

1. **Find one.** `/locate structure pirates_n_ships:seafarer_village`, then `/tp` to the coordinates (pick a y above
   the ground, e.g. 80).
   - **Expected:** a village on a beach. If `/locate` finds nothing nearby, try a second seed or fly along a coast; the
     structure set spaces villages about 36 chunks apart (separation 12) and only beaches qualify
     (`#minecraft:is_beach`), and a site must have the sea within 12 blocks.
2. **Shore and quay.** Look at the dock head from above.
   - **Expected:** the stone quay's sea edge sits on the last row of land with the harbor master's hut on the land side;
     the pier runs straight out over the water from the quay's middle. The quay paving is one block above the sea
     surface (stand on it: the water surface is one block below your feet at the quay edge).
3. **Pier and berths.** Walk out on the pier.
   - **Expected:** the plank deck is level with the quay paving, one block above the water; piles go down into the
     water (on a shallow seabed their footings stand in the sand, on a deep one they hang in the water, see open
     problems). Beside the deck, about halfway out, on both sides, the water is open: these are the two berths (the
     jigsaw markers must be gone, replaced by water; no jigsaw blocks anywhere in the village).
4. **Port registry.** `/pirates world ports`.
   - **Expected:** a line `pirates_n_ships:village_<x>_<z> (seafarer_village, <climate>) in minecraft:overworld at
     <centre>, 2 berths [...]`; the climate is `temperate` on a normal beach, `cold` on a snowy beach.
   `/pirates world port nearest` (standing in the village).
   - **Expected:** distance a few blocks, the same port, and two "Berth at x, y, z, bow <dir>" lines. Fly to each berth
     position: it is the water column right beside the deck, at sea level, and `bow` points out to sea (the direction
     the pier runs).
5. **Harbor desk.** Use the harbor master's desk in the hut.
   - **Expected:** the market screen opens for that port (no "not bound" message). Break the desk and place it again
     inside the village: it binds again (the market opens). Place a desk far outside the village: "not bound".
6. **Notice board.** Next to the hut's door.
   - **Expected:** present and usable as before (no new behaviour in WG1).
7. **A rotated village.** Find villages whose sea lies east, south or west (`/locate` again from far away, or another
   seed).
   - **Expected:** the whole layout turns: the pier always points to the open sea, the hut's door and the street lead
     inland.
8. **Terrain seams.** Walk the streets and look at the buildings.
   - **Expected (known limits):** the village uses terrain adaptation `none` (see open problems), so streets follow
     the ground (cobbles one per column on the surface), while houses, the tavern and the shipwright stand level with
     their floor row on the surface at their door. On slopes a building may sit in the hill on one side or on a step on
     the other; the dock head may stand one step above the beach behind it. Please screenshot the worst seams.
9. **Collisions.** Count buildings along the streets.
   - **Expected:** some building slots stay empty, especially next to the tavern and the shipwright (11 wide against a
     7-long street): vanilla's jigsaw drops a piece that would overlap another. Every street ends in a small cobbled
     place with a lantern post and two barrels (the street end).
10. **Toggle.** In the server config set `world.structures.seafarer_village.enabled = false`, restart, fly to an
   unexplored coast.
   - **Expected:** no new villages; existing ones stay. Set `frequency = 0.5`: about half as many new villages.
   Since WG5 `spacing` and `separation` are read when new chunks generate: see "WG5" in `world-simulation.md`.
11. **Restart.** Save and quit, reopen the world, `/pirates world ports`.
   - **Expected:** the same ports with their berths; the desk still opens the market.

## Open problems to watch

- Piers on deep seabeds: the piles stop at the pier's y 0 (four blocks below the deck), so their footings hang in the
  water; on very shallow beaches the berths may be too shallow for a ship's hull.
- The quay is built at sea level + 1 regardless of the land behind it; sites whose ground is more than 4 blocks above
  the sea are skipped (`max_shore_height`).

## STR3: natural layout

Headless, `VillageLayoutGameTests` plans six villages through the real jigsaw and checks each is not a line (footprint
aspect at least 0.5), has at least 10 pieces and 4 distinct buildings and its pier's far end over the water, checks
with vanilla's beardifier that the beard leaves the berths' water alone, and places three of them on a flat test beach
(port, berths, the harbor master at the desk); the renders
`art/renders/structures/seafarer_village_{7,1234,5150}_{top,iso}.png` show those three, and
`seafarer_village_smoke_{top,iso}.png` the village of the NeoForge smoke world. Real terrain, the beard and the land
filter on a real coastline only show in a world. Setup as above (a **new** world; old villages keep their old layout),
cheats on, a few F2 screenshots from high above (`/tp ~ ~40 ~`, look down) and from the side.

1. **Three villages.** `/locate structure pirates_n_ships:seafarer_village`, `/tp` there, look at it from above; then
   find two more (`/tp` a few thousand blocks along the coast, `/locate` again).
   - **Expected:** each village starts at the dock head on the shore with the pier running out into the water; the
     street leaves the dock head inland and branches at once (a fork or a crossroads), then bends, forks, crosses,
     opens into a square with a well or a market stall and ends at a turning place (a kerbed end with benches, a
     little green with an oak, a loop round a flower bed). No village is one straight street; the three look different
     (layout and buildings).
2. **Buildings.** Walk the streets.
   - **Expected:** a mix of houses (the small cottage, a tall two-storey house, a cottage with a fenced vegetable
     garden behind it, a fisherman's cottage with a boat on trestles and a net), taverns (the big tavern, the inn with
     the hanging sign "The Salty Anchor"), shipwrights (the shed, an open slipway with a hull frame), a warehouse with a
     hoist, a net loft on posts, a fish market stall ("Fresh Fish"), a beacon tower, a chapel with a bell, a well;
     between them decorations (carts, barrels, nets, a rowing boat, flower beds, a bench under a tree, lantern posts,
     fish racks, woodpiles, laundry lines). Every door faces its street; hanging signs show their text; a building
     never stands in a street.
3. **Houses on slopes.** Find a village that climbs a slope.
   - **Expected:** buildings stand on levelled ground with the terrain eased round them (the beard), not floating with
     air under a corner and not half buried; streets follow the ground. Report a building that floats or sinks, with
     coordinates.
4. **The pier in the water.** Walk out on the pier, look down at the berths.
   - **Expected:** the pier's end stands in open water and both berths are water (`/pirates world port nearest` lists
     two), with no sand bar raised under the pier. A building on the beach beside the dock head may have raised the
     shore a little right in front of the quay: report it with a screenshot if it reaches the pier.
5. **The harbor master at the dock head.** Go into the hut on the quay.
   - **Expected:** the harbor master stands behind his desk facing the door; the desk opens the port's market.
6. **Nothing out at sea.** Look along the shoreline on both sides of the village.
   - **Expected:** no street, building or decoration out over the open sea (the land filter drops those); a street may
     cross a narrow inlet as a cobbled causeway with plank verges. Report anything floating on the water.

Open questions: are the villages the right size (14 to 72 pieces across 100 seeds, median 39, 70 to 130 blocks
across)? Is a beacon tower in most villages too many?

## STR7: room for ships at ports

Headless, `ShipSpotTest` (JUnit) pins the spot rule, `BerthDepthGameTests` places a village on a sloped beach (the
pier's end in five blocks of water) and finds one extension section, four berths, every berth's mooring deep for the
largest sloop after the carve, the piles on the carved floor and an ordered ship at berth 1; `ShipSpotGameTests` sends
a pickup from a shallow berth into the deep water and refuses one with no deep water; `MaterializeGameTests` puts an
NPC ship leaving a shallow berth in deep water. The look of the extension pieces, the carved basin round the berths on
real coastlines, and the ships at real berths only show in a world. Use a **new** world for steps 1 to 4 and an
**old** one (generated before this version) for step 5; cheats on, F2 screenshots and the chat lines.

1. **A shallow beach.** `/locate structure pirates_n_ships:seafarer_village` a few times until a village's pier ends in
   shallow water (you can see the sand from the deck), `/tp` there.
   - **Expected:** the pier runs on by one or two extension sections (the same plank deck, level with the pier, on
     taller piles, a lantern post at each corner of the end and a ladder down; the pier's own end rail is gone so you
     walk straight on). `/pirates world port nearest` lists two berths per section more. Report a section that floats,
     cuts into a sand bar above the water, or stands crooked against the pier.
2. **Deep water at the berths.** Swim along the pier on both sides and dive at each berth.
   - **Expected:** beside every berth the floor lies six blocks below the surface over a long basin (about 13 blocks
     out from the deck and 50 along it), the piles reach down to it, no kelp in it; the beach, the quay and the
     buildings are untouched. Report a hole in the beach or a cut into land above the sea.
3. **Ordering a ship.** Order the starter sloop at the harbor master's desk, finish it with
   `/pirates ship orders finish <id>`, use the desk with the receipt.
   - **Expected:** she appears alongside berth 1 on the side away from the pier with one water column between, afloat,
     not touching sand, the pier not gathered into her. Order and pick up two more: the second goes to the next berth,
     the third farther along or out (the chat names the berth it started from). `/pirates port spot
     pirates_n_ships:starter_sloop` before each pickup names the place she will take.
4. **NPC ships.** `/pirates world voyages spawn convoy <this village> <another port>` (port ids from
   `/pirates world ports`; a lane must exist), stand on the pier.
   - **Expected:** an NPC ship that appears at the port lies in deep water off the pier, never on the beach or the
     sand by the berth.
5. **An old port.** In a world from before this version, go to a village whose berths are shallow and pick up an
   ordered ship (or redeem a commission at an outpost).
   - **Expected:** the ship appears in the nearest deep water off the pier (maybe turned across it), not on the sand.
     Where there is no deep water within 64 blocks, the action bar says "No deep water near the pier for her" and the
     receipt stays in your hand.

## STR11: towns

Fresh world (new seed), creative, `extra_roles` on (default). Watch the server log for `STR9: seafarer_village (STR11
town) at x z` lines while you fly along a coast, or `/locate structure pirates_n_ships:seafarer_village` a few times and
check the log line of each.

1. **Find a town.** `/tp` to the coordinates of a `(STR11 town)` log line.
   - **Expected:** a port clearly larger than a village (streets reaching about 80 blocks from the dock head, roughly
     twice the buildings), the first street forks right at the quay and a customs house stands at that fork. Compare
     with a plain village nearby (a log line without `STR11 town`): smaller, no town hall, no fountain square. Report
     a town that runs in one line along the beach or inland (aspect), or one whose streets break off at a chunk border.
2. **Two squares.** Walk the town's streets.
   - **Expected:** a second square with a stone brick fountain (water stays in the basin, no spill onto the paving), a
     greengrocer's and a spice seller's stall with striped awnings and benches round the fountain, besides the well or
     market square. The fountain square leads on to another street to the south.
3. **The new buildings, furnished and lit.** Enter each that the town has: town hall (council table upstairs, a bell
   under the front gable), large warehouse (two floors of crates and barrels, a hoist beam over the door), chandlery,
   bakery (brick oven, chimney), smithy (anvil, forge under a roof), customs house (desk, lectern, shelves), row
   houses (three doors, three homes), tower house (ladder or stairs to a bed at the top).
   - **Expected:** every door opens onto a clear doorstep on both sides; every room has a light (no mob spawns inside at
     night); no building floats over or sinks into the ground (the pads round it step down to the terrain). Screenshot
     each from outside; report flat walls, missing furniture, dark rooms.
4. **The smith and the clerk at work.** `/time set 2000`, go to the smithy and the customs house.
   - **Expected:** the smith (shaven head, black beard, scorched leather apron) stands at the anvil facing it, hammer in
     hand, the work pose; at `/time set 7000` he is at the forge. The clerk (claret frock coat, grey queue) sits at his
     desk with a book and quill in hand; at `/time set 6500` he stands at the ledger shelves. `/pirates village spawn
     smith 1` and `clerk 2` show the other looks. Check that the held hammer and book read well in the hand.
5. **The stalls trade.** At `/time set 3000` use the chandlery's vendor, the bakery's vendor and both fountain square
   vendors.
   - **Expected:** each opens its stall: the chandler's (rope, cloth, nails), the bakery's (bread, pumpkin pie,
     cookie, hardtack), the greengrocer's (apple, carrot, potato, melon slice), the spice seller's (spices, tobacco,
     sugar, cocoa beans; prices from the port's market where the port trades them). Buy one of each and sell one back.
6. **Residents everywhere.** At night (`/time set 18000`) walk through the row houses and the tower house.
   - **Expected:** a villager asleep in each of the three row-house beds and in the tower house's top bed; the clerk,
     the smith and the two shop vendors in their own beds.
7. **Towns off.** Set `world.structures.seafarer_village.towns = false`, restart, fly to new coast.
   - **Expected:** only villages generate (no `STR11 town` log lines); existing towns stay.

## STR12a: one lighthouse, by the quay

Fresh world (new seed), creative. `/locate structure pirates_n_ships:seafarer_village` a few times (and towns: log
lines with `STR11 town`), `/tp` to each.

1. **One tower, at the water.** Look along the quay of every village and town you find.
   - **Expected:** at most one beacon tower per village or town, standing on the shore right beside the stone quay on
     the side of the harbor master's hut, its front flush with the quay's sea edge and its door facing the quay (the
     paving between the notice board and the hut). Never a tower inland among the houses, never two. A village on a
     cliff or a spit may have none (the tower would stand over deep water); report how often that happens.
2. **The ground under it.** Walk round the tower.
   - **Expected:** it stands on its own pad (sand or soil filled under it, a stepped apron round it), not floating over
     water and not sunk into a bank; the door is reachable from the quay without jumping.
3. **The light and the lamplighter.** `/time set 13000` and stand on the pier.
   - **Expected:** the lantern room shines (glowstone and sea lantern); the lamplighter walks to the tower at dusk and
     his lamp round still works (the posts and lanterns he lights as before). Climb the ladder inside: it leads through
     the hatch onto the gallery.
4. **The net loft's ladder.** Find a net loft (a loft on posts with nets drying under it) and climb its outside ladder.
   - **Expected:** the ladder carries on through an open trapdoor in the landing; at the top step south through the
     loft door. Coming down, step onto the trapdoor from the landing and you drop onto the ladder. A villager that sleeps
     or works upstairs in the other houses still gets up (the inn, the tall house, the chandlery, the customs house, the
     row houses and the tower house all climb through an open hatch).
5. **The log.** Each village's `STR9:` log line ends its drop counts with `lighthouse 0 (one is kept)`.
   - **Expected:** 0 everywhere with the mod's own pools; a number only with a datapack that puts towers back into the
     buildings pool.

## MOB7b: the watch keeps the street clear and walks by day

Fresh world (new seed), creative. Find a village and a town (`/locate structure pirates_n_ships:seafarer_village`; towns
log `STR11 town`), `/time set 6000` (noon), `/pirates village watch` on the quay lists the watch.

1. **The dock head by day.** Stand on the quay of a town (four watchmen) and look at the street leaving it inland.
   - **Expected:** two watchmen flank the street where it leaves the quay: one on the paving by the stacked cargo, one
     beside the lantern post, both looking up the street. The street itself (three cobbled blocks wide) is free; nobody
     stands in a row across it.
2. **The others walk.** Follow the other two for a minute.
   - **Expected:** they stroll the streets at a walk (slower than at night), each on his own, and stop for about ten
     seconds beside a square (at its edge, under the market's awning or by the well's bench), then walk on. They never
     stand still in the middle of a street.
3. **They swap.** `/time add 6000` and look again (or wait a quarter day).
   - **Expected:** different watchmen now stand at the dock head; one of the two who stood before is walking. Over a
     day each watchman both stands and walks. In a village (two watchmen) one stands at the dock head, the other walks.
4. **Step aside.** Walk straight up to a standing watchman and stop right in front of him.
   - **Expected:** within about three seconds he steps a block to the side (off the cobbles where he can), waits there
     while you stay, and goes back to his place a few seconds after you have left. He never steps into water or through
     a door. Do the same with a villager walking past: he makes way for them too.
5. **Passing on the street.** Walk towards a walking watchman along a street.
   - **Expected:** he moves over to his right to let you pass and then carries on.
6. **Never a wall.** Check two or three towns at different hours of the day.
   - **Expected:** a town's four never form a row across a street or a square's mouth.
7. **Night unchanged.** `/time set 14000`.
   - **Expected:** the watch leaves the posts and walks the streets in pairs with lanterns, pausing at the lamp posts,
     as before; at dawn (`/time set 23500`) they return to the day duty.
8. **Day rounds off.** Set `mobs.village_watch.day_rounds = false`, `/time set 6000`.
   - **Expected:** one watchman stands at each post all day (a town of four: both dock head posts and one post of each
     square, or both posts of the first square); none in the street.

## STR16: natural berth basins

Fresh world (new seed), creative, night vision helps (`/effect give @s night_vision 9999`). Find a seafarer village
(`/locate structure pirates_n_ships:seafarer_village`) and a navy outpost (`/locate structure
pirates_n_ships:navy_outpost`); on a sandy or gravelly shore if you can.

1. **Along the village pier.** Swim under the pier from the beach out to its end and back along the other side.
   - **Expected:** the beach in front of the dock head keeps its natural gentle slope under the water; the bottom then
     drops a block at a time down to the berths, is deepest beside the pier and in front of its end, and rises a block
     at a time again away from it to the natural floor. No vertical wall of sand or stone anywhere round the basin, no
     flat rectangular pit.
2. **The floor.** Look at the deepened floor.
   - **Expected:** sand (or gravel, clay, whatever the sea floor round the village is), never bare stone or dirt; seagrass
     on it about as thick as on the floor round it, kelp on the slopes where the sea round has kelp, none right beside
     the berths. No sand falls when you swim past (it rests on sandstone or stone).
3. **Piles and pillars.** Look at every pile of the pier and its extension sections, then the navy outpost's quay.
   - **Expected:** each pile reaches the floor in its own wood, its cobblestone footing on the floor; the quay's stone
     pillars every four blocks stand on the bowl, none hangs in the water, none ends in a long cobblestone shaft.
4. **The shore edge.** Swim along the dock head's quay edge and round any building standing over the water.
   - **Expected:** the ground under them slopes down into the basin; no straight drop of several blocks from the quay's
     foot to the basin floor, except where a berth or the water in front of the pier comes right up to it (there the
     full depth is kept so a ship fits; report how often and how ugly such a step is).
5. **A ship still fits.** At the shipwright order the brig (or `/pirates port spot pirates_n_ships:brig`).
   - **Expected:** she is delivered at a berth (the chat names it), afloat, not aground and not across the pier.
6. **Config.** In the server config set `world.ports.basin_slope` to 0 and `basin_floor_finish` to false, find a new
   village in fresh chunks.
   - **Expected:** the old straight-sided basin with a bare floor (for comparison); set them back afterwards.

## STR12c: where the lighthouse stands

Fresh world (new seed), creative. Find a dozen villages (`/locate structure pirates_n_ships:seafarer_village`, `/tp`,
then fly along the coast to the next); each village's `STR9:` log line ends with `; STR12c lighthouse <placement>,
<design>` (and `(rolled <placement>)` when it fell back). Note the seed and coordinates of one village per placement.

1. **By the quay.** A village whose log says `quay`.
   - **Expected:** the tower beside the quay as before (STR12a): east of the harbor master's hut, its front flush with
     the quay's sea edge, its door onto the paving.
2. **Along the shore.** A village whose log says `shore, ... N shore path pieces`.
   - **Expected:** from the quay's east side a cobbled path 5 wide runs along the waterline (a low stone brick wall on
     the sea side, a lamp post on the land side of each piece), bending where the coast bends, 8 to 24 blocks long; the
     tower stands at its end with its door toward the path, on land (its corners not over water), on its own pad.
3. **On the mole.** A village whose log says `mole, mole <length>` (14, 11 or 8).
   - **Expected:** a solid stone breakwater (stone bricks with a cobbled walkway between low parapets, a lamp post and
     mooring rings) runs straight out to sea, usually after one or two pieces of shore path, well clear of the pier's
     berths (no moored or arriving ship touches it); the tower (mostly the stone one) stands on its tip over the water,
     its door onto the walkway. Dive under: the mole and the tower's plinth are solid stone down to the sea floor, no
     water gap, no piles.
4. **On a headland.** A village on a hilly coast whose log says `headland`.
   - **Expected:** the tower (mostly the stone one) stands on the highest point of the shore near the village, at least
     3 blocks above the sea, on a levelled pad with retaining walls where the hill was cut; a cobbled footpath (cobbles,
     gravel, dirt path) with lamp posts every 8 blocks leads from its door down to the nearest street. Walk it: no
     unclimbable step of more than one block (report where there is one: the footpath follows the ground, it is not
     levelled).
5. **The stone tower.** Find a village on a cold shore (snowy beach, frozen ocean).
   - **Expected:** most of them have the round stone tower: a battered plinth, a tapering shaft, an iron-railed gallery,
     the same lantern room; the door opens, the ladder inside leads through the hatch onto the gallery.
6. **The lamplighter.** At each of the four, `/time set 12500` and wait by the tower.
   - **Expected:** the lamplighter (peaked cap) comes from the tower at dusk and walks his lamp round, including the
     path's, the mole's or the footpath's lamp posts; he goes back to the tower.
7. **Never two.** In every village you visit: at most one tower, never one among the houses.
8. **Config.** Set `world.structures.seafarer_village.lighthouse.quay_weight = 1` and the other three weights to 0,
   restart, fly to new coast.
   - **Expected:** every new village has its tower by the quay again (the log says `quay`).

## STR17: ground that matches the biome, piers only in natural water

Fresh world (new seed), creative. Fly along coasts and `/locate structure pirates_n_ships:seafarer_village` (and the cold
village on snowy shores) until you have a village on each of: a snowy shore, a green (grass) coast, a sandy beach. The
log line of each village (`STR10 site score ...` or `STR17: ... rejected`) helps to tell which sites were turned down.

1. **A snowy village.** Walk round every building.
   - **Expected:** the ground round each house (its one-block apron and the one step down or up to the terrain) is the
     land's own ground under a snow layer, white like the snow beyond it; no pale sand slab cut into the snow. The
     streets, the stairs and the cells right in front of every door carry no snow from the village (vanilla's own
     snowfall may still dust stone paving, as in every vanilla snowy village: report it if it blocks a door).
2. **A grass coast.** The same walk.
   - **Expected:** green grass round every house, no sand ring; the levelled ground ends two blocks from the walls, the
     land between the houses keeps its own shape and grass.
3. **A beach village.**
   - **Expected:** sand round the houses as before; houses on reclaimed water stand on sand.
4. **Open water.** Swim along every pier, jetty and quay of each village from the shore out.
   - **Expected:** no pool or channel dug into the beach; every pier reaches out into open sea, its berths and the water
     in front of its end deep enough that the floor drops away from the natural sea floor (no carved trench along the
     shore). The beach beside the dock head is the natural beach.
5. **A ship still arrives.** At each village `/pirates port spot pirates_n_ships:brig`, then order the brig at the
   shipwright (or wait for a convoy to reach the village).
   - **Expected:** a spot is found in front of the pier or at a berth; the ship appears there afloat, not aground.
6. **Fewer villages on shelves.** Fly along a coast with a wide shallow shelf (light blue water far out).
   - **Expected:** no village there, or one that has moved along the coast to deeper water; the server log says
     `STR17: ... rejected: no side faces open natural water` for such sites. The dock head needs `pier_sea_run` (40)
     blocks of open water in front of it; on the smoke seed's first 12 sites per kind the search keeps 7 villages,
     4 outposts and 6 islands (11 / 8 / 7 without the rule). Report how sparse villages feel along ordinary coasts.
7. **Config.** Set `world.ports.natural_water_only` to false, `world.ports.apron_width` to 3 and
   `world.structures.biome_ground` to false, restart, find a new village in fresh chunks.
   - **Expected:** the old behaviour for comparison (sand-filled pads, wider aprons, harbours dug into shelves); set them
     back afterwards.

## STR15: harbour fronts scaled with the settlement

Fresh world (new seed), creative. Fly along beaches and `/locate structure pirates_n_ships:seafarer_village`; each
port's `STR9:` log line ends with `; STR15 <village|town> harbour, runs W+E (aimed W+E), piers [...], mole L, buildings
[...]`. A town's line starts `STR9: seafarer_village (STR11 town)`. Note one town and two villages.

1. **A town's waterfront.** A town whose line names two piers or more.
   - **Expected:** paved stone quays run along the waterline from both sides of the harbor master's quay (on the
     lighthouse's side past a tower standing by the quay), at the quay's height, three to five 7-block stretches a side
     with bollards, a mooring ring and a lamp post each, ending in a low parapet with a lamp (or the mole). Here and there a stretch has a timber hoist crane
     with crates, or stone stairs down to the water with a rowing boat in a slip. Dive under: the quay stands on stone
     pillars reaching the sea floor, no pillar hanging in the water.
2. **Piers.** On the same town.
   - **Expected:** two or three piers in all (the timber one at the hut, a stone pier, another timber pier or a small
     plank jetty), with open water at least 12 blocks wide between their decks; every pier has a berth each side with
     deep water (stand on the berth's water, look down: at least 6 blocks of water).
3. **The mole.** A town whose line names `mole <length>`.
   - **Expected:** STR12c's stone breakwater at the end of the western quays (the side with fewer piers), its walkway
     level with the quay, out to sea clear of the moored ships' water.
4. **Buildings facing the harbour.** On the town.
   - **Expected:** behind the quays a row of buildings (usually four or more, both sides together): warehouses, the
     chandlery, the customs house, the fish market and the boathouse (a timber shed with a wide boat way and a rowing
     boat on trestles inside), never two of a kind side by side, each with its door or boat way onto the quay, on
     levelled ground (no floor hanging over air or water), people inside where the building has them. The town has one
     customs house (on the quay or at its first street fork). Where a street was cut back for them it ends on its
     cobbles without a gap to walk into. Walk through every door: nothing blocks it.
5. **An ordered ship at a free berth.** At the town's harbor master, order the basic sloop, finish it with
   `/pirates ship orders finish <id>` and pick it up; then order and pick up a second and a third.
   - **Expected:** the first lies at the hut's pier; when its berths are taken, the next lies at another pier's berth
     (the stone pier, the second pier or the jetty), alongside, bow to the sea, never on sand.
6. **A convoy docking.** Stay near a town for a few in-game days (or speed up with `/time add`), watch for merchant ships
   arriving.
   - **Expected:** an arriving ship appears in deep water near any of the town's piers, not on the beach, not inside a
     quay or the mole.
7. **The lighthouse beyond the quays.** A town whose line names `lighthouse shore` or `mole` with no `(rolled ...)`.
   - **Expected:** the shore path (or the mole with the tower on its tip) starts at the far end of the eastern quays,
     not at the harbor master's hut; a town whose line says `lighthouse quay` has its tower either beside the hut (the
     quays start beyond it) or right at the end of the eastern quays.
8. **A village still small.** Two villages.
   - **Expected:** at most one stretch of quay a side (often none), the hut's pier, and sometimes a small plank jetty at
     the end of two stretches on one side; no stone pier, no quay buildings.
9. **Config.** Set `world.structures.seafarer_village.harbour.enabled = false`, restart, fly to new coast.
   - **Expected:** new villages and towns have the harbor master's quay and its pier only (the log line has no `STR15`).

## WG7: denser ports

The structure grids are denser: villages 14/5, navy outposts 20/7, pirate islands 26/10 (was 20/7, 28/10, 36/14), and
the zones between them shrank to match. Use a fresh world (an existing config keeps its old numbers; delete the
`spacing` and `separation` lines of `world.structures.seafarer_village`, `navy_outpost` and `pirate_island` to take the
new ones). The smoke seed 2718281828 is the one measured (`docs/audit/port-density.md`).

1. **Defaults.** Create a world on seed 2718281828 and open `config/pirates_n_ships-server.toml`.
   - **Expected:** the village section reads `spacing = 14`, `separation = 5`; outposts 20 and 7; islands 26 and 10.
2. **How far to the first ports.** From the spawn, run `/locate structure pirates_n_ships:seafarer_village`, then
   `pirates_n_ships:navy_outpost`, then `pirates_n_ships:pirate_island`, and note the three distances.
   - **Expected:** the nearest village about 1,200 blocks, the nearest island about 1,100, the nearest outpost
     about 1,500 (under 2,500). Report all three.
3. **Sail along a coast.** Take a brig from spawn along the nearest coast toward the village and time the trip.
   - **Expected:** about 150 seconds at 8 blocks/s for the first village; report the time. Further villages and
     islands follow within a few hundred to a thousand blocks along coasts, more often than before.
4. **No ports on top of each other.** Visit a place where a village, an outpost and an island lie near each other.
   - **Expected:** no two ports overlap or touch; an outpost is at least 4 chunks (about 64 blocks) from a village's
     start, a pirate camp at least 5 from a village's or an outpost's. Report any that overlap.
5. **Convoys.** Wait or sail to see convoys between ports.
   - **Expected:** convoys run between more pairs of ports than on the old defaults (`/pirates world ports` lists them).
6. **Config.** Set the three spacings back to 20, 28 and 36 (separations 7, 10, 14), restart, explore new chunks.
   - **Expected:** the sparser grid for chunks generated afterwards; set them back after.

## WG8: ports only on water that reaches the sea

New ports stand only on water that leads to the open sea through water a ship can sail (at least 2 blocks deep); patrol
chases and the pirate captain's cruises steer by the same depth cells as the sea lanes. Use a fresh world on the smoke
seed 2718281828 (`docs/audit/lanes.md`, section WG8, has the measured ports and lanes).

1. **Defaults.** Open `config/pirates_n_ships-server.toml`, section `[world.ports]`.
   - **Expected:** `sea_connected_only = true`, `sea_reach_cells = 48`, `sea_check_budget = 4000`.
2. **Every port near spawn sails to the sea.** Visit every village, outpost and pirate island within sight of spawn
   (`/locate structure ...` for each kind, then the next ones along the coasts). From each pier, sail out.
   - **Expected:** from every port you reach the open ocean (an ocean biome, no land on the horizon) without crossing
     a sandbar or carrying the boat; no port stands on a lake or on a bay joined to the sea only by a river. Report any
     port that does, with its coordinates.
3. **Turned-down sites in the log.** Search the server log for `no side faces water that reaches the open sea` and
   `water that does not reach the open sea`.
   - **Expected:** a few lines while new chunks generate; teleport to one of the named coordinates and check that the
     water there is a lake or a closed bay.
4. **Lanes between nearby ports.** Run `/pirates world ports`, pick two ports less than 3,000 blocks apart, and run
   `/pirates world voyages lane <a> <b>` (wait a few seconds and run it again while the search runs).
   - **Expected:** a lane for most such pairs (try five); "separate seas" should be rare now. Report the count.
5. **Convoys.** Play an hour near the ports (or let the server run with a player online).
   - **Expected:** `/pirates world voyages` lists convoys that have arrived at several different ports.
6. **Chases.** Fly the Jolly Roger near a navy outpost until a patrol hunts you, and lead it along a coast with a
   sandbar or shallows between you and it.
   - **Expected:** the patrol's course runs round the sandbar, not across it; no patrol runs aground chasing you.
7. **Config.** Set `sea_connected_only = false`, restart and explore new chunks on lakes.
   - **Expected:** ports may appear on lakes again in newly generated chunks; set it back after.

## STR19: the pirate jetty five planks wide

1. **The jetty.** Find a pirate island (or its bay) and walk onto the jetty from the camp's sand.
   - **Expected:** the deck is five planks wide (like the village pier), with patched boards across the whole width, rope rails and bollards on the edges, the crane and barrels at the landward end, a lantern and a ladder at the seaward end.
2. **Berths.** Look at the water on both sides of the deck.
   - **Expected:** open, deep water beside each long side, one block out from the deck edge; no posts or planks in the way.
3. **Ships delivered.** Hire or deliver a ship to the island's port (a convoy or an order).
   - **Expected:** it lies alongside the jetty in deep water, bow to the sea, without touching the deck.
4. **The extension.** In a bay where the water at the jetty's end is shallow, walk to the end.
   - **Expected:** a second five-wide section carries the deck on seaward in line with the first, deck level, with its own berths.

## STR20: streets never over water, road ends that go somewhere

Explore new chunks along a temperate coast with ponds and lakes inland (and, for step 6, a badlands or savanna coast
where surface lava lakes turn up).

1. **No street in water.** Walk every street of three or four new villages and towns.
   - **Expected:** no street piece, lantern post, chest or verge stands in or over water anywhere; no plank boards on
     a street's verge. Report any you find with its coordinates.
2. **A filled pond.** Look for a village where a small pond lay under a street or a house (a patch of fresh grass or
   sand level with the ground where the noise had water).
   - **Expected:** the filled patch reads as ground: the biome's top block (grass inland, sand on a beach, snow on a
     snowy shore), no water left under it, no lily pads or seagrass on it.
3. **A lake or river.** Find a village beside a larger lake, a river or the harbour's shallows.
   - **Expected:** the street ends before the water (with a road end where there is room, else at the water's edge on
     dry ground); no house stands in the lake.
4. **Road ends.** Follow each street out of the village.
   - **Expected:** where the street leaves the village, the cobbles run into gravel and then a narrowing dirt path, and
     the path ends at a signpost with a lantern, a gate in a fence before a field with a scarecrow, a bench under a
     tree, a wayside shrine, a woodpile or a turning place with a cart; each on level natural ground, never on a cliff
     edge, against a cut face or in the sea, and never right at a house's door. Inner ends between houses keep their
     green or loop.
5. **Config.** Set `world.structures.seafarer_village.roads.road_ends = false` and `fill_ponds = false`, restart and
   explore new chunks.
   - **Expected:** streets end at the old turning places; a street over a pond is left out instead of filled.
6. **Lava.** Find a village or town near a surface lava lake.
   - **Expected:** no lava within about 12 blocks of any of its pieces (filled with ground), nothing has caught fire;
     lava in caves under it is untouched. With `world.structures.lava_margin = 0` the lava stays.
