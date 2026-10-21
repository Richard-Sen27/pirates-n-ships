# Pirates 'n' Ships: how it works

> **This is the testing and reference guide**, for the people who build and test the mod: it names config keys,
> commands and test notes. The player's in-game guide, the Captain's Almanac, is its own text in the mod's voice and
> lives in [`almanac/`](almanac/) (format: [`almanac.md`](almanac.md)); a mechanic that changes here must be changed
> there too.

A guide to everything that exists in the mod today: what each block, item and system does and how to use it.
It describes the code on `main`, not the plans. For the plans see [`design.md`](design.md), and for the state of
the work see [`progress.md`](progress.md).

> **Status: prototype.** Everything below is implemented and covered by automated tests on a headless server.
> Nobody has played it in a client yet. How things look and feel (ships floating, water inside hulls, sailing speed,
> crew on deck) is unverified until the playtests in [`playtests/`](playtests/) are done.
> The operator commands under `/pirates` reach every system directly, for testing; in a normal game the ports,
> the navy, the hiring desks and the NPC ships drive them.
> Numbers in texts (action bar, tooltips, screens, command replies) always use a dot, independent of the system
> locale: a German system reads "Too long: 6.3 of 8 blocks", never "6,3".

Requirements: Minecraft 1.21.1, NeoForge or Fabric, the [Sable](https://github.com/ryanhcode/sable) mod, which
provides the physics for moving ships, GeckoLib (the animated mobs) and, on the client, the Player Animation Library.

## Contents
1. [Your first ship](#1-your-first-ship)
2. [Ships](#2-ships)
3. [Sailing](#3-sailing)
4. [Crew](#4-crew)
5. [Flags](#5-flags)
6. [Provisions](#6-provisions)
7. [Cargo and trade](#7-cargo-and-trade)
8. [Law, bounties and the brig](#8-law-bounties-and-the-brig)
9. [Weapons and combat](#9-weapons-and-combat)
10. [All blocks](#10-all-blocks)
11. [All items](#11-all-items)
12. [Commands](#12-commands)
13. [Configuration](#13-configuration)
14. [Datapacks](#14-datapacks)
15. [What does not exist yet](#15-what-does-not-exist-yet)

---

## 0. The guide book
The in-game guide is the **Captain's Almanac**, a leather-bound tome with brass corners. It works the same on NeoForge
and Fabric and needs no other mod.

- **Getting one:** every player gets one Almanac the first time they join a world (server config
  `almanac.give_on_first_join`, on by default; once per player, so a lost book is not replaced, and while the switch
  is off nothing is given and the book comes at the first login after it is turned on). More are crafted shapeless
  from a book, two leather and two copper ingots; the recipe unlocks once you hold a book.
- **Reading in hand:** use the Almanac (right-click) to open it.
- **Placing it:** sneak-use it on top of a block to set the tome down, on any surface and also underwater. It lies
  closed until someone right-clicks it to read; then it opens with a page flip and stays open while they read and a
  few seconds after (`almanac.open_ticks`). Breaking it drops the book. With `almanac.enabled` off the Almanac is
  decoration and never opens.
- **The index (ALM8):** the first opening after joining a world shows the index spread: on the left page every
  chapter's icon and title in book order, in its bookmark colour (click one to open the chapter, hover for the full
  title), on the right the book's foreword and "Continue where you left off:" with a button to the chapter and page
  last read (a player who has read nothing gets "New aboard? Begin here:" and the first chapter). Later openings in
  the same session go straight to the page last read; Home turns back to the index, and so does turning back past the
  first chapter. The index has no bookmark and no page numbers.
- **Turning pages:** the arrows in the page corners, the arrow keys, Page Up and Page Down or the mouse wheel. The
  bookmarks down the left edge (continuing down the right edge when the left is full) jump to a chapter; links in the
  text jump to other chapters. Escape closes the book. The page you last read is remembered, also after death and
  relog (`almanac.remember_page`).
- **Recipe panels and spotlights (ALM8):** where a chapter introduces a craftable block or item it shows its crafting
  grid: the 3x3 inputs, an arrow and the result with its count, a two-arrow mark on shapeless recipes, the inputs of a
  tag cycling once a second, a tooltip on every slot. The panel reads the recipe the server sent, so a datapack that
  changes a recipe changes the panel; a recipe that does not exist shows "This recipe is not in the world". Every
  chapter opens with its picture and an item spotlight: the item framed at twice its size with its name under it.
- **Show me:** some pages have a "Show me" button that plays a Ponder scene of the mechanic (22 scenes: assembling a
  ship, steering, sails and the winch, anchor and capstan, pumps and flooding, hull repair, mooring, cargo and weight,
  loading and firing a cannon, crew orders, boarding, flags and allegiance, the crow's nest, the ship's bell, galley
  and provisions, hammocks and rest, the swivel gun, oars, ratline nets, railings and bulwarks, her name and
  figurehead, hands on deck). The back button returns to the same page. The same scenes open from the inventory:
  every block and item a scene shows (PND5: its schematic's blocks, the items it uses, every wood of a wood family)
  carries Ponder's hint in its tooltip; hold the Ponder key (W by default) while hovering it. An item's own scenes come
  first (the helm: assembly and steering, then crew orders, oars and her name). Ponder's index lists one member of
  each wood family (the oak railing, the helm), not one per wood. Blocks and items without a scene: clothing, tools,
  weapons other than the cutlass and musket, food other than rum and limes, the brig, the chart table, cleat, notice
  board, sea chest, stern window, ship lantern, rope, map tile and spawn eggs.
- **JEI:** with JEI (Just Enough Items) installed, every block and item the Almanac describes has an information
  page in JEI with that text (R or U over it), and JEI gains two pages of the mod's own: the Harbor Market (each
  trade good with its buy and sell prices) and Ship's Provisions (what the crew counts as food, water or rum).

This file is the testing and reference guide: it lists every block, item, command and config value for testers and
server owners. The Almanac's chapters are a separate text written for players (`docs/almanac/`, generated into the
book with `python3 tools/gen_almanac.py` and `./gradlew :neoforge:runData`). Since ALM8 the chapters are short (half
their former length): exact numbers and edge cases live here. The chapter source's block markup for the new pieces is
a line of its own: `{recipe:<id>}` (one of our recipes; the generator stops on an id that is not in the generated
recipes, and every recipe of ours has exactly one panel in the book) and `{spotlight:<item id>}` (format in
`docs/almanac.md`).

### What the Almanac no longer spells out (ALM8)

The content pass moved these details out of the player's chapters; everything else it cut is stated in the sections
below.

- **Ships:** very far from the world's centre (tens of thousands of blocks out) ships stop moving true (floating-point
  precision). A hull patch used anywhere but a real hole of an assembled ship says so and is not spent.
- **Steering:** the line above the hotbar shows the rudder angle; let go of the wheel and the rudder stays where you
  left it.
- **Sails:** a yard is at most 15 blocks long (`sailing.sails.yard_max_length`); a longer row of yard blocks is no
  yard and carries no sail.
- **Mooring:** a harbour counts a ship as moored at its port once she lies still (anchored) within about 32 blocks of
  it.
- **Crew:** morale runs from 0 to 100, a new hand comes aboard at 70 (`crew.morale.start`). Hunger costs a hand 10
  morale a day, thirst 25 (`provisions.hunger_morale_per_day`, `thirst_morale_per_day`); scurvy lowers it every day
  until cured; a rum ration raises it a little each day. To hire, your own ship must lie within 32 blocks of the port
  (`crew.hiring.ship_radius`). A hand speaks up only when he cannot carry out an order ("This ship has no sails,
  captain!").
- **Provisions:** the crew refuses foul fare as rations (rotten flesh, spider eyes and the like). Water and rum count
  wherever they are stowed aboard, in a pantry or a water barrel. Prisoners in the brig eat and drink half a hand's
  share and get no rum.
- **Settings:** `flooding.pump_reach` 4, `crew_stations.ticks_per_trim_step` 40 (the 2-second trim step). A datapack
  can add chapters to the Almanac or replace ours (`data/<ns>/almanac/chapters/`, format in `docs/almanac.md`).

### Advancements (ADV1)
The advancements screen (L) has a tab of its own, "Pirates 'n' Ships", with the helm as its icon. It opens on joining
and branches into Shipwright (a helm, launching, setting sail, the anchor, a patched leak, a ship ordered, a brig, a
ship of 500 blocks), Crew (hiring, an order, a night in a hammock, eight hands, wages, a deserter won back, ten loyal
days), Trade (doubloons earned in all: 1, 1,000 and 10,000; a contract; a quest; an escorted convoy), Combat (a gun
fired, a ship hit, a grapple on another ship, boarding, a capture, a shark, the kraken), The world (every port kind
visited, a treasure, a wreck chest, a flag, ten chart markers, a minute aboard in a storm), The law (a fine paid,
shackles, the brig, a letter of marque or the Jolly Roger), Career (every navy rank and every infamy rank) and The
Almanac (opened, a "Show me" scene, every chapter read). The kraken, the treasure and the capture stay hidden until
earned. Each pays experience once (task 5, goal 15, challenge 40), times `advancements.experience_scale`; with
`advancements.enabled` off none of the mod's criteria fires. The full table, every criterion and where it fires:
[`advancements.md`](advancements.md).

## 1. Your first ship

1. **Build a hull** from any blocks, floating in water. Planks, slabs, stairs and glass are watertight. Leave a
   one-block gap to the shore or a dock: anything that touches the hull becomes part of the ship.
   The ship floats level as you built it (the auto-ballast, see [Heel](#heel)), so no heavy bottom is needed. Raw
   stone, dirt, sand and the like are terrain and never become part of a ship (see [Assembly](#assembly-at-the-helm)).
   The blocks of this mod that are not full cubes (cleats, cannons, yards, lanterns, pumps and the like; all but the
   brig door) can be waterlogged like a vanilla slab: place one in water or fill it with a bucket. Its own water is
   never flood water.
2. **Place a helm** on deck. Stand behind it and look where the ship should go: the bow is the direction the
   helmsman looks.
3. **Rig a square sail**: a mast of logs or fences with two rows of **yards** across it, one 2 to 8 blocks above the other, and a **sail winch** somewhere on deck. A **capstan** gives you an anchor.
4. **Use the helm.** The connected blocks become a ship: a physics object that floats, with a dry hold.
5. **Use the sail winch** to hoist the sails (furled → half → full). The wind pushes the ship.
6. **Steer at the helm:** hold right-click on the helm to take the wheel, then move the mouse or hold A/D to turn it:
   right or D turns it clockwise and the ship to starboard, left or A to port. The wheel turns three quarters of a turn
   each way from midships, and the line above the hotbar shows the rudder angle. Let go to release it; the wheel stays
   where you left it. (Server option `helm.wheel.drag_steering = false` brings back clicking the wheel's thirds.)
7. **Use the capstan** to drop the anchor, and again to raise it.
8. **Sneak-use the helm with an empty hand** to turn the ship back into normal blocks. The ship has to be nearly still
   and level.

For testing you can fix the wind with `/pirates wind set <fromDegrees> <strength>`, and see what pushes the ship with
`/pirates ship forces`.

---

## 2. Ships

### Assembly at the helm
Using a **helm** that stands in the world assembles a ship:
- It collects every block connected to the helm, through faces and edges.
- It never takes air, fluids, or **terrain** (dirt, sand, stone, ores, gravel, ice, snow, leaves, corals, kelp and
  similar: the block tag `pirates_n_ships:terrain`, which includes `#minecraft:base_stone_overworld`, so raw stone,
  granite, diorite, andesite, deepslate and tuff never assemble; cobblestone and stone bricks do). Logs are not
  terrain, so a wooden build counts. The tag
  `pirates_n_ships:never_assemble` excludes more blocks (bedrock, barriers, portals, command blocks).
- The limit is 2048 blocks. Above it the helm refuses and tells you. A dock that touches the hull counts towards it.
- Chests and other block entities keep their contents.
- The sea is put back where the hull stood, so no hole is left in the water.
- The ship gets a record (its id, a name, the owner). Use a **name tag** on the helm of an assembled ship to name it.

### Disassembly
Sneak-use the helm with an empty hand to open the [ship screen](#ship-screen), then press **Disassemble** on its Ship
tab twice (the second click confirms). With the ship screen switched off (`ship_screen.enabled`), the sneak-use
disassembles at once, as it used to. The ship is put back into the world as blocks, snapped to the block grid with
its heading rounded to the nearest 90°. It is refused when:
- the ship moves faster than 0.3 m/s or turns too fast,
- it is tilted more than 6°,
- something solid is in the way (the message names the position).

**If your helm breaks,** the ship stays a ship: its stations keep working, but nothing steers or disassembles it until
you place a helm anywhere on its deck. The first helm placed steers; a second helm on the same ship does nothing while
the first stands. Using a helm on a floating hull the mod has lost track of makes it your ship again.

Players and mobs on deck are set down on the deck blocks. Water inside the hull is removed.

### Ship screen
Sneak-use the helm of your assembled ship with an empty hand to open the **ship screen**: the ship and her crew on one
page, three tabs.
- **Ship:** her name (type a new one and press Rename or Enter; your career title goes in front, as with a name tag),
  the flag she flies and what it tells others (struck colours, and whether the navy has seen through a false flag),
  her captain with his title, the hull (compartments, how many flood, open breaches, pumps working), the load and
  speed, the anchor (stowed, running out, down while she still moves, anchored, weighing), the sails (full, reefed,
  furled), crew and bunks, the supplies left in days and the last payday. **Disassemble** (click twice) disassembles
  her at this helm.
- **Crew:** the captain's whistle orders as buttons (hoist, reef, furl, man the pumps, fire, load, fire at will, the
  gun ports, the anchor, row or ship oars, board or back aboard, release crew; "Release crew" also ends "Fire at will"). The anchor is one button: it reads "Drop anchor"
  while the anchor is stowed or coming up and "Raise anchor" while it runs out or holds, and gives that order; the
  boarding button reads "Board!" or, while your boarders are across, "Back aboard". Then every hand aboard with morale, station
  or off duty, the order being carried out, who hired them, unpaid, and a warning when low morale has them close to
  deserting. **Release** takes a hand off their station, **Dismiss** lets them go as the whistle's sneak-use does.
- **Stations:** every station aboard (winches, pumps, cannons, capstans, the helm), who mans it, the order worked
  there or an open job waiting for a free hand. **Release** frees it; **Man** lists your free hands, pick one with
  **Send** and they go there and stay (like assigning with the whistle).

The orders go out exactly as from the whistle: hands at the stations that take them start at once, unmanned stations
become open jobs. Only the ship's owner opens the screen (anyone, on a ship without an owner); others are told it is
not their ship. Release and Dismiss follow the whistle's rules: the captain or whoever hired that hand. The screen
updates every second while open and closes when you step more than 8 blocks from the helm (`ship_screen.reach`). The
whistle keeps working as before. Server config `ship_screen` (`enabled`, `reach`, `refresh_ticks`).

### The dry hull
An assembled ship analyses its own hull:
- An air space counts as part of the hull when it lies **below its own pour point**, the lowest way water could get in.
  So a closed cabin is dry, and an open boat is dry up to its rim.
- Watertight: full blocks, slabs, stairs, glass. Not watertight: fences, walls, bars, panes, ladders, chains.
  The block tags `pirates_n_ships:watertight` and `pirates_n_ships:not_watertight` override this.
- Doors, trapdoors and fence gates are **openings**: watertight when closed, a way for water when open.
- Inside the dry part there is no water: you don't swim, you can breathe, and no water is drawn (through Sable's water
  occlusion). Slabs, stairs and closed hatches inside the hull are drawn dry in their empty half too, as long as that
  half faces the dry room and not the sea or the sky. Known gaps: boats, fishing bobbers and mob pathfinding still see
  the water.

### Flooding and sinking
- **A breach:** a hull block that is destroyed below the waterline lets water into the room behind it. So does an
  opening that is open below the waterline. Water comes in faster the bigger the hole and the deeper it lies.
  A 1×1 hole one block under water lets in about one block of water per second.
- Rooms joined by an open door or hatch level out. A closed door holds the water back.
- A ship's compartments come from its blocks alone: rolling and pitching on the waves never splits or joins them, and
  the water stays in the room it is in (only the water levels follow the tilt).
- Placing a block into the breach stops the inflow.
- **Buoyancy:** the dry volume under water lifts the ship, and flood water weighs it down. A fully flooded ship sinks.
- The flood state is saved with the ship.
- Flood water shows as a level water surface inside the room, rising and falling with the flood (client config
  `dry_hull_view.flood_surface`); below it you get the underwater view.
- Below that surface you hold your breath as in the sea: with your head under the flood water your air runs out and
  you start to drown, even where the flood stands higher than the sea outside. Respiration, Water Breathing, Conduit
  Power and a turtle helmet help as usual; lift your head above the water and you breathe again (server config
  `dry_hull.flood_breath`).

### Fighting a leak
A hull block destroyed below the waterline leaves a breach, and water runs into that room at a rate; deeper holes leak
faster.
- **Hull Patch** (2 planks and 1 coal or charcoal give 2): stand inside, look at the edge of the hole (the face of a hull
  block next to it) and use the patch. It fills the hole with a tarred plank block and the water stops at once. A patch
  only goes into a real hole in an assembled ship; elsewhere it tells you so and is not used up. You can break the
  patch later and put in a normal plank, but the hole is open while you swap.
- **Bilge Pump** (a stick on top, plank, bucket, plank in the middle, a plank below): place it on the hold floor, or on
  the deck right above the hold, since its pipe reaches 4 blocks down through the planks. Hold right-click on it to
  pump: it removes 1 block of water per second and stops when you let go. The action bar shows how much water is left,
  or "The bilge is dry". It drains the highest flooded room below it. Pumping makes you hungry slowly. Several pumps in
  one room add up.
- A crew member can man a pump like a sail winch: assign it with the whistle, then pick **Man the pumps** in the
  whistle wheel (or `/pirates crew order pump`). It pumps until the room is dry and answers "The bilge is dry" when
  there is nothing to do. Ship-wide orders reach only the crew whose station takes them; an order to the wrong station
  is refused.
- Server config `flooding`: `pump_enabled`, `pump_rate`, `pump_reach`, `pump_use_ticks`, `pump_exhaustion`,
  `patch_enabled`.

### Limits to know
- **Stay near the world origin.** Sable's physics uses 32-bit positions. Beyond about 100,000 blocks from the origin a
  slow ship reports a speed but stops moving. Beyond several million blocks ships can sink into solid blocks.
- **Small hulls are livelier.** The auto-ballast (`stability.auto_ballast`, on by default) cancels the trim and heel
  of the build itself, so a ship floats level as built; what you load later (cargo, flood water, crew) still trims
  and heels her, and a narrow, short hull heels and pitches more than a long, wide one. The heeling force of sails is
  scaled down to 25% (`sailing_runtime.sail_heel_factor`). With the auto-ballast off, a heavy stern castle sits the
  ship stern down. No tipping figures have been measured since the ballast came in.
- **Trim under sail and heel in a turn.** Sails press the bow down only a little: their pitching moment is applied at
  5% (`sailing_runtime.sail_pitch_factor`, 1 = the full physical moment), capped at `stability.max_pitch_torque_per_mass`
  (0.6) and eased off toward `stability.max_pitch_degrees` (3°), and the hull's righting moment along its length is on
  (`stability.pitch_righting_factor` 0.3, capped at `stability.max_pitch_metacentric_height` 6; it grows with the
  length, so a long ship trims least; 0 = off). Before the strongest wind every shipped ship trims within a degree of level
  (the cutter used to dive 16 to 24°, the brig 8°). A hard turn heels
  a ship through `sailing_runtime.turn_heel_factor` (0.1) up to `stability.max_turn_heel_degrees` (8°), on top of the
  sails' own heel; the rate of turn does not change with these. Waves, cargo, flood water and a gybe still trim and
  heel a ship as before.
- A ship only floats on water that is under its own hull. A ship in a dry dock next to the sea stays put.

---

## 3. Sailing

### Wind
Each dimension has one wind: a direction and a strength of 3 to 12 blocks per second that drift slowly over time.
Rain makes it 1.5 times stronger and a thunderstorm 2.2 times, with gusts during thunderstorms. It is the same for
every player and is sent to clients, which show it through the wind streaks below, the wind arrow of the
[ship HUD](#ship-hud), the flags and the set of the sail cloth. `/pirates wind get` prints it.

**Seeing the wind.** Over the sea, thin white streaks drift through the air around you, from deck height up into the
rigging, flying with the wind at the wind's own speed: they come from where the wind comes from and show its strength
by how many there are and how fast they go. In a light breeze there are none, in a gale many, and a gust brings a
flurry. They hang in the world, not on your ship, so on a sailing ship you see the true wind and your ship moving
through it, as the HUD's wind arrow shows it. Like real air they are never quite uniform: each flies a little faster
or slower and a few degrees off the wind with a gentle bob, most come in loose puffs of a few, they gather around deck
height, and they are faint brush strokes in a light wind and bright whooshes in a strong one. They are only a picture:
nothing in the game depends on them. Client settings `wind_effects` (`streaks` turns them off; `density`,
`min_strength`, `radius`, `height`, `life_ticks`, and for their look `speed_spread`, `heading_jitter_degrees`,
`wobble`, `height_peak`, `puff_share`, `puff_size`, `puff_spread`, `puff_ticks`, `opacity`); the video setting
"Particles: Decreased" halves them and "Minimal" hides them.

### Sails
A **square sail** is built from two **yards**. A yard is a straight row of yard blocks (a thin spar; place them against
each other's ends to extend one); its middle block marks the mast column. Put a second yard with the same direction
2 to 8 blocks straight below the first, with only air or mast blocks (logs, fences) between the two middle blocks, and
the pair is one sail. The cloth is drawn between the yards, not built from blocks: furled is a roll under the upper
yard, half reaches half way down, full reaches the lower yard. Its area is the mean yard length times the distance
between the yards, so two 5-wide yards 5 apart give 25. Three yards on one mast make two sails. A yard that heads no
sail tells you so when you click it. Rig both yards (the one at the head of the sail and the one at its foot) in the
column in front of the mast, one block forward of it, not in the mast's own column: the rule accepts both, but only
the first looks like a real rig, with the cloth hanging before the mast (the yard rule; the NPC ships and the Almanac's
scenes are built that way).

A **triangular (fore-and-aft) sail** is rigged with a rope and three **cleats**. Put one cleat high on the mast's side
(the head), one on the deck or a bowsprit further forward and at least 2 blocks lower (the tack), and one straight
below the head (the clew). Use a **rope** on the head cleat, then on the tack cleat (at most 16 blocks away): the rope
is used up and a stay runs between them. The cloth fills the triangle between the stay and the clew: furled is a bundle
along the stay, half reaches half way down the mast, full fills the triangle. Its area is half of head-to-tack times
head-to-clew. Click the head cleat with the empty hand to cycle its trim. Breaking the clew hides the cloth but keeps
the stay; breaking the tack drops the rope (not in creative). Between the head and the clew only air, mast blocks
and **yard blocks** may stand, so a jib's cleats can share the yards' column in front of the mast: the head right above
the upper yard and the clew right below the lower one, the yards in between. The square sail is not affected as long as
no cleat sits between its two yards. The starter and armed sloops are rigged this way: yards at z 12, one block forward
of the mast at z 13, the jib's head cleat at [4, 17, 12], its clew at [4, 9, 12] and the tack on the bowsprit at
[4, 7, 1] (a jib of 44 blocks²).

**The boom (SAIL5).** A **boom** in the clew cleat's place makes a triangular sail a boomed sail that serves from
close-hauled to a dead run on either tack. How to rig one: put the head cleat high on the mast's side, one block forward
or aft of the mast (the yard rule's column), place the boom on the same face of the mast lower down, straight below the
head (it sits on a mast block or a sturdy face behind it, like a wall cleat), put the tack cleat on the deck, a bowsprit
or a boomkin at or below the boom's height, and rope the head to the tack. The sail's foot now runs along the boom: the
boom's arm is drawn from its pivot out as far as the tack lies horizontally, the stay rope is drawn from the head to the boom's end (SAIL6; it still
links the head to the tack cleat), the cloth fills the triangle of that rope, the boom and the mast side (no rope there),
and a sheet rope runs from the boom's end to the tack. A mainsail has its boom pointing aft to a tack on the stern;
pointing forward to a bowsprit it is a club-footed jib. The area is the same as with a clew cleat.
- **Sheeting.** The boom swings to port or starboard in 9 steps of 15°, up to 60° each way (block state `sheet`, 4 is
  centred). Its sail draws by the boom's angle to the wind: centred close-hauled (no closer than 45° off the wind,
  `sailing.boom_min_wind_angle`), 45° out on a beam reach, all the way out (60°) from a broad reach to a run, so the
  ship takes the wind from close-hauled round to dead astern. A boom sheeted off its best angle draws less
  (`1 − (off / 60°)²`), a boom out on the windward side is **aback** and draws nothing, and a boom sheeted so far out
  that the wind runs along the cloth luffs. Downwind a boomed sail drives 0.75 of its best (a jib 0.45).
- **Auto-trim** (`sailing.boom_auto_trim`, on): the crew sheets every boom of an assembled ship one step toward its best
  angle for the wind it feels, one step per `crew_stations.ticks_per_trim_step` (the winch's rate), with or without a
  crew member at the winch.
- **Tacking and gybing.** A boom that is aback swings across to the same angle on the other side by itself (with
  auto-trim on or off): quietly when the wind comes from forward of the beam (she tacked), with a bang and a small heel
  toward the new leeward side when the wind crossed the stern (a **gybe**, `sailing.gybe_force`). Running up to 10° by
  the lee does not gybe her.
- **By hand.** Use a boom with an empty hand to sheet it one step toward the side of its centre line you click; sneak-use
  centres it. The action bar shows the angle. The crew leaves a boom sheeted by hand alone for
  `sailing.boom_hand_hold_ticks` (600, half a minute). The winch and the whistle's sail orders set or furl a boomed sail
  like any other.
- `sailing.booms` off: a boom is a plain clew and its sail draws like a jib.

| Sail | Area | Good at |
|---|---|---|
| Square sail (two yards) | yard length × distance | Wind from astern. Useless close to the wind. |
| Triangular sail (a stay and three cleats) | half of head-to-tack × head-to-clew | Wind from the side. Still drives at 45° to the wind. |
| Boomed sail (a stay, two cleats and a boom) | the same | From 45° off the wind round to a run, on either tack, sheeted by the crew. |

**Rope lines.** A rope used on two cleats (or a cleat and a mooring ring, or two rings) on the same ship, or both on
land, up to 16 blocks apart, makes a rope line when it is no stay: a decorative rope that sags in the middle. Each
anchor holds up to 4 ropes, so you can run a line along a railing. A rope from a high cleat down to a lower one
becomes a sail's stay as soon as a cleat sits straight below its upper end. Breaking an anchor gives the ropes back.
Server config `sailing.sails.rope_lines`, `rope_sag`.

- **Trim:** furled (no force), half, full. The cloth shows the trim and bellies to the downwind side.
- The force grows with the wind you feel on board, the sail's area and its trim. A ship running before the wind can't
  go faster than the wind.
- **No-go zone:** within 30° of the wind no sail drives the ship forward.
- Sails only work on a ship that is afloat.
- Yards run across the ship, stays run along it. Directions are only visual: the crew is assumed to trim the sails optimally, except a boom's, whose angle counts (above).

**Dyeing sails and banners.** Use a **dye** on the upper yard of a square sail (any of its blocks) or on the head cleat
of a triangular sail: the whole cloth takes the colour, hanging, reefed or furled, and one dye is used up. A white dye
brings back the natural canvas; there is no washing out. A large square sail can also carry a **banner**: use a banner
on its upper yard, and the cloth takes the banner's base colour with its patterns drawn upright over it, rippling and
bellying with the cloth. Both yards must be at least 3 blocks long and 2 blocks apart. The design reads right from the
side facing the ship's bow (on land: from the south for a yard running east-west, from the east for one running
north-south) and mirrored from behind. Sneak-use the yard with an empty hand to take the banner back; breaking the yard
block that holds it drops it. While a banner hangs, dyes are refused. Triangular sails take dye only. Colours and
banners are only a look: they never change a sail's force, and they stay on through assembly, disassembly and trim
changes. Server config `sailing.sails.dyeing`, `banners`, `banner_min_width`, `banner_min_drop`; client config
`sail_visuals.banner_layers` (off: the base colour only).

**Sails in the wind.** The cloth shows how a sail meets the wind you feel on board. A sail that draws bellies out to
leeward, deeper the stronger the wind, and breathes slowly. On a ship the cloth knows where the bow is and follows the
same rule as the force, with the crew bracing the yards: it draws whenever the sail drives the ship, a square sail on a
beam reach too, and luffs (hangs slack and shakes) in the no-go zone and head to wind, from the moment the ship is
assembled. On land, where nobody trims it, a sail luffs when the wind runs along its cloth. Half sail bellies less, a
furled sail stays a bundle, and in a calm the cloth just sags a little. It is only a look: the force comes from the
rules above. Client config
`sail_visuals.enabled`, `max_belly`, `flutter_amplitude`, `segments`.

### Sail winch
Using it cycles the trim of **all** sails on its ship: furled → half → full → furled. Clicking an upper yard or a head cleat with the
empty hand cycles only that sail.

### Keel
A ship in water resists moving sideways much more than moving forward, so a sail on a beam reach drives it ahead
instead of pushing it downwind. No block is needed for this.

### Rolling and creaking
A ship that heels or is shoved swings back and settles within a few seconds (roll and pitch damping, config `sailing`).
While it rolls, its planks creak now and then from somewhere in the lower hull, louder and more often the harder it
rolls, never as a loop; a ship lying still is silent. The creak is the mod's own sound (`pirates_n_ships:ship.creak`).
Server config `hull_creaking` (on/off, creaks per second, the minimum gap, volume and pitch ranges, the rolling rate
that counts).

### Sea music
The mod brings its own music. Aboard a ship (standing on deck or sitting at a station) the next track is a sea
shanty; at sea but not aboard (an ocean, deep ocean or beach biome) it is an ambient sea track; anywhere else vanilla
music plays as usual. A running track is never cut off: the pool changes when it ends, and the gap between tracks is
2 to 5 minutes by default (client config `audio`: `min_gap_seconds`, `max_gap_seconds`, `shanties_aboard`,
`music_enabled`, `music_volume`). The tracks and their authors are listed in [`credits.md`](credits.md).

### Helm and rudder
Hold right-click on the helm of an assembled ship and turn the wheel (mouse or A/D); the rudder follows it up to 35°
each way, and the line above the hotbar shows the angle. With `helm.wheel.drag_steering = false` you click the wheel
instead: the right third (as the helmsman sees it) one step to starboard, the left third to port, the middle back to
midships, three steps per side. The rudder only works while the ship moves through the water, and it reverses when the
ship goes astern. Hard over, the starter sloop turns a circle about three to four ship lengths across (some 100
blocks), at any speed: a slow ship turns on the same circle, it just takes longer to sail it (at full sail before a
fresh wind about a minute for a quarter turn). It heels a little in the turn but never far. Server config: how sharp
the ship turns is `sailing.rudder_force_factor` (3; 1 is the weaker rudder of earlier versions), the largest rudder
angle `sailing.max_rudder_angle`.

### A helmsman holds the course
Assign a crew member to the ship's helm (whistle on the crew member, then on the helm) or simply give a course:
`/pirates crew order course <x> <z>` (more pairs for waypoints, `loop` to sail them round and round); a free hand takes
the helm by himself. He turns the wheel toward each point in turn and puts the rudder midships when the last one is
reached ("We've arrived, captain!"). He does not touch the sails: order "Hoist sails" as well. Take the wheel
yourself at any time and he lets go; release it and he steers on. Only the ship's steering helm holds a course, and
if the ship stops making headway with its sails set he tells you it is stuck. Server config `crew_stations.course`.

### Heel
Wind on the side of a sail pushes the ship over. A hull rights itself: the wider and the shallower it is, the stiffer
it stands. The starter sloop leans about 2° in a moderate beam wind and about 5° in a strong one, and comes back
upright a second or two after you furl. Sails spill their wind as the heel nears 25°, so even a storm will not lay a
ship on its side under sail alone. Along the length a hull is far stiffer: full sail dips the bow a degree or so,
and a hard turn leans her over a little more. Cargo stowed to one side and water in the hold still make a ship list; pump it out
and trim the load. Server config `stability`.

A ship floats level as you built it: the shipwright ballasts it, so a tall stern castle or a heavy gun deck on one side
does not tip it. What you load later does: cargo, flood water and damage still trim and heel it. Only an absurd build
(a tower of iron far aft) is more than the ballast can make good. Server config `stability.auto_ballast`.

### Capstan and anchor
The anchor is a real object: it hangs outside the hull on the side nearer to the capstan, just below the deck, and
moves with the ship. The anchor is heavy and falls on its own: let it go while the ship has way on and it keeps the
ship's speed for a moment, sinks at about 4 blocks a second and lands a few blocks astern of where it left the hull,
with the chain rattling, a splash when it enters the water and a thud when it lands. Once it bites, the chain pulls
the ship back at the bow, softly, so there is no dead stop. Because the hawse is on the capstan's side, a ship under
sail swings hard round toward that side and ends up head to its chain, bow toward the anchor. A ship pulling harder
than the anchor holds drags it over the seabed. The ship counts as anchored once the anchor holds and the ship has
stopped. Using the capstan again heaves the chain in at 2.5 blocks a second and pulls the anchor along the seabed and
up to the hull; using it mid-way lets go again. A fresh drop is refused when there is no ground within the chain's
length (32 blocks) straight below the hawse: "No ground within 32 blocks below: the anchor would not hold". (Letting
go again while it is being weighed skips that check; an anchor that then falls past the chain's end hangs there and
does not hold.) Server config `anchor_chain` (fall, chain, holding, sounds) and `sailing_runtime.anchor_enabled`,
`sailing_runtime.anchor_chain_length`.

You can also put a crew member on the capstan: use the Captain's Whistle on the crew member, then on the
capstan. The whistle menu (and the ship screen) has one anchor entry that switches with the anchor: it reads "Drop
anchor" while the anchor is stowed or coming up and "Raise anchor" while it runs out or holds, and the order follows
the anchor's state when you give it (like using the capstan by hand). "Drop anchor" makes the hand lean into the bars
for two seconds before the anchor runs out, and "Raise anchor" starts the winding at once; he keeps pushing until the
anchor is stowed. While he works, the
capstan's bars turn and he walks round the drum pushing them, then steps back to his spot. A free hand on deck
takes an unmanned capstan by himself when you give the order. Over water deeper than the chain he refuses: "No
ground for the anchor within the chain's reach, captain!" Commands: `/pirates crew order drop_anchor` and
`raise_anchor` (the command keeps both directions; only the wheel and the screen have the one toggle). Server config
`crew_stations.capstan`.

### Oars
In a calm, against the wind or to creep into a harbour, pick **Row** on the captain's whistle (or the ship screen):
every hand who is not at another station takes an oar. No block is needed: a hand walks to the rail, on one side and
then the other in turn so the ship runs straight, and rows standing there, facing aft, the oar out over the side. A
spot at the rail is a deck cell beside the hull's edge, a railing or a one-block bulwark, on the port or starboard side
(never at the bow or stern). An **Oak Oar Bench** placed at the rail (it faces the way you look when you place it, so
look outboard) is a station: a free hand walks to it, sits on the thwart facing aft and rows a quarter harder than one
standing (`oars.bench_bonus`, 1.25). Each rower adds `oars.thrust_per_rower` along the bow; the push fades as the ship
nears `oars.max_speed` (3 blocks a second), so three hands move the small test hull at about 0.7 blocks a second and
oars alone never pass the limit. Oars add to the sails. A tired crew (hungry, thirsty or drunk, see
[Upkeep](#upkeep)) rows slower, as it hauls slower. More hands on one side turn the ship a little.

While the ship rows, the same whistle entry reads **Ship oars**: the oars come in and every rower walks back to where it
stood. Any other order (a sail order, the pumps, Release crew) ends the rowing first, and the hands ship oars by
themselves when the sails drive the ship faster than `oars.max_speed` × `ship_oars_speed_factor` for two seconds. Rowers
stay at their oars through the night. Command: `/pirates crew order row`. Server config `oars` (`enabled`,
`thrust_per_rower`, `bench_bonus`, `max_speed`, `side_torque`, `ship_oars_speed_factor`, `ship_oars_ticks`).

---

### When a ship breaks apart
Shoot or break the only block joining two parts of a ship and it splits: the part with the helm stays your ship, the
other part becomes a wreck (its nameplate says "Wreck of …") that drifts but no longer sails; crew on it stay aboard;
bits under four blocks fall apart into items. `/pirates ship info` shows a piece's id, origin and wreck flag
(operators). Server config `assembly.split`.

**Putting it back together.** Craft a Shipwright's Toolkit (Carpenter's Hammer, Saw, Nails and Leather) and some Nails
(3 iron nuggets make 8). Sneak-use the toolkit on the half you want to keep, usually the one with the helm; while you
hold it, green sparkles show where the other pieces are close. Bring the broken-off piece back against it, lined up
straight (no more than a few degrees off), touching face to face; if there is a one-block gap, place planks to bridge
it first. Then use the toolkit on the broken-off piece: after a second of hammering it is nailed back on, keeps its
chests and stations, and the ship keeps its name. Each repair uses 4 nails. Only pieces of the same ship can be
joined, and the piece you nail on may have at most 200 blocks (`assembly.rejoin.max_piece_blocks`): when the far piece
is bigger, the toolkit refuses and you rejoin a smaller piece, for instance by keeping the bigger half and nailing the
smaller one to it. Server config `assembly.rejoin`.

### Hauling with the rope
With your hook set in a ship and the rope in your hand, hold sneak: the rope's length freezes. Walk back and the
rope pulls the ship toward you; a hook near the bow or stern swings it round. Let go of sneak and the rope pays out
again. Pull too hard and the rope slips through your hand rather than snapping. Standing on the ground or a deck
you feel nothing; in the air or in the water the rope pulls you toward the hook. A rope tied to a cleat can't be
hauled by hand. **Climbing:** with your own rope still in your hand (an empty hand or a hook in it), each right-click
is one pull: the rope gets a step shorter (1.5 blocks) and draws you up toward the hook, when the hook is at least two
blocks above your feet (a mast, a cliff, a hull side from the water). After a pull the hook in your hotbar shows a short
cooldown (half a second) in which further clicks do nothing; holding the button pulls once per cooldown, so you climb
steadily. Close under the hook a pull puts you on top, where the hook bit in. A hook level with you or below is no
climb; tie the rope off on a cleat to use it as a line, and only such a tied rope is a line others can slide along.
**Hanging and swinging:** once you are off the ground with the hook above you (climbing, pulled up off a deck, or
stepping off an edge with the rope in hand), the rope holds you like a liana: you get no farther from the hook than the
rope is long and gravity swings you down under it and up the other side. Your keys only give a little thrust along the
swing: holding forward (W) or back (S) just leans you a few degrees; to swing out, pump like on a playground swing,
forward as you swing forward and back as you swing back, and the swing builds up to about 20 degrees on a 4-block rope.
Strafing (A, D) pushes too, but less than half as hard. Nothing gets you faster than 0.8 blocks per tick (16 m/s) on
the rope, not even a long drop. Without input the swing dies down in about eight seconds. The rope hangs from the hook
under its own weight: straight when you hang at full length, sagging when it is slack. **Poses** (with the Player
Animation Library, seen in F5 and by other players): hanging still you hold the rope with both hands above your head,
legs pressed together; each pull while hanging is one hand-over-hand climb with the knees; while you swing the legs
trail and your whole body leans along the rope toward the hook; a pull while you still stand is a hand-over-hand pull on
the rope ahead. In first person you see both raised arms (the lean is third person only). Take another item in hand to let go and drop (sneaking lets go too, except on a hook in a ship,
where sneak freezes the rope for hauling as above); the hook stays where it is. On a ship under way the hook moves
with the hull and you hang on with it. Server config `grapple.hauling`, `haul_stiffness`, `haul_damping`,
`haul_max_force`, `haul_player_pull`, `pull_cooldown_ticks`, `rope_climb_step`, `rope_climb_speed`, `swing`,
`swing_push`, `swing_push_sideways`, `swing_max_speed`, `swing_damping`.

### Fire at will
Pick "Fire at will" on the captain's whistle and your gun crews take over their cannons. Every second each crew
raises or lowers its barrel one step toward the best elevation for the nearest hostile ship within its arc (15°
either side of the barrel) and 64 blocks, leads a moving target, loads from powder and shot nearby, and fires when
the shot will hit. Who counts as hostile depends on your own flag: under a navy flag they fire on the Jolly Roger
and on wanted captains; under the Jolly Roger they fire on navy and merchant ships; under a merchant flag or none
they fire only on the Jolly Roger. Nobody fires on a ship that has struck its colours, and your crew holds fire if
you strike yours. Shots your crew fires on its own break fewer planks than a captain's "Fire!". "Release crew" ends
it. Turn the ship to bring the guns to bear: a cannon cannot turn sideways. Server config `cannons.npc`.

### Boarding along the rope
Once a grappling rope is latched onto another ship and tied off on a cleat or mooring ring of yours (use the cleat or
ring while your hook is out), look at the rope and use it: you hang from it and slide down to the lower end, following
both ships as they move. A rope still in the thrower's hand is no slide (he can only climb it, see
[Hauling with the rope](#hauling-with-the-rope)). Sneak to let go. A level rope is crawled slowly toward the hook. From the
crow's nest down to an enemy deck is the classic move. Server config `grapple.slide`.

### Boarding plank
Craft one from three wooden slabs over two iron nuggets. It is a gangway: lay it from a ship, a pier or the shore onto
a ship, a pier or the shore. Use it on the top of a gunwale, rail or pier edge block, facing where it should go; it
runs straight out from beside that block, level with its top (used on the side of the block, it lies a block lower).
It reaches up to six blocks to the first deck or pier it can land on, preferring one level with its start, then one a
block up or down, and so on: resting on that deck or pier, or meeting the top edge of a higher one. The plank is one
straight board at a single pitch from its start to its landing, as steep as a block of rise for every block of run
(45 degrees) at most; under the board are small steps, so you and your crew walk up and down without jumping. While
you hold the plank, the board it would lay where you look is outlined in green, or the cell in the way in red. A
refusal says why on the action bar: something in the way (and how far out), too far, too steep (and the steepest
pitch allowed), nothing to land on, or no plank from here (for example along a pier, where there is nothing to bridge).

A plank that touches a ship lies on that ship and moves with her, even when you lay it from the pier. Keep the ends
together: when the far end drifts more than a block and a half sideways, or more than two and a half blocks up or down
(a moored ship rides out a storm's heave), or a ship or a block an end rests on is gone, the whole plank breaks and
drops back as one item. A plank between two piers is plain blocks. Breaking any part takes the whole plank down; sneak
and use it with an empty hand, from either end, to take it up again. Server config `boarding.plank` (`max_length`,
`max_pitch`, `pick_up`, `break_distance`, `break_rise`; the ramp settings `max_rise`, `rise_run` and `steep_fallback`
of earlier versions are gone and ignored in an old config file); client config `boarding_view.preview`. Planks laid
with an earlier version are turned into straight boards the first time their world loads (a level one stays as it
is; a sloped one is laid again from its near end, or drops back as one plank if no straight board fits there).

### Boarding: the crew go across
Lie alongside another ship (haul her in with the grappling hook, or lay a gangway across) and give **Board!** on the
captain's whistle (or the ship screen's button). Every hand of your ship goes except the gunners and the helmsman:
each leaves his station, walks to the nearest way across and crosses it: along a gangway between the two ships
(whichever ship it was laid from), over touching hulls, or with a jump over a gap of up to two blocks of water to a deck
at most a block higher or lower. A railing stops them; a railing gate or port is an opening. On her deck they fight her
crew and any monster aboard: a hand with an empty hand first takes a cutlass, saber or rapier from a chest or barrel of
your ship and fences with it like the pirates do, otherwise he fights with his fists. Her people fight back, and your
own free hands defend your deck the same way when someone boards you. No way across: "No way across to board", and
nobody moves.

When her deck has been clear of enemies for ten seconds you are told "Her deck is yours" and the boarders come home. To
take the ship herself, step aboard as before: an NPC ship is yours once her fighters are dead and you stand on her deck
for a while (the capture of the world simulation, with its deeds; a merchant taken is piracy, and the goods taken from
her are plunder that a harbor master will not buy). While they are across the same entry reads **Back aboard**: they
come home over the nearest way back, also when you give it from her deck, and walk to the stations they left. A
boarder whose way back is gone (the gangway broken, the ships drifted apart) stays and fights on, and comes home as soon
as a way opens again. A hand who has not got across after ten seconds is set down on the far side.

NPC ships board you too: a pirate ship (the navy, when you fly the Jolly Roger or are wanted) that lies alongside your
ship, with a gangway or a gap of up to two blocks, sends her fighters across after eight seconds when her guns have
fired on you or she is the faster or the heavier ship, and they are not outnumbered. Her captain calls them back when
his ship floods or when your people outnumber them two to one. Server config `boarding`: `board_order`, `board_gap`
(2), `boarders_keep_stations`, `capture_seconds` (10), `npc_boarding`, `npc_board_delay` (8 seconds),
`npc_recall_outnumbered`, `npc_recall_flooded`, `take_arms`, `unarmed_damage`, `crew_skill`, `cross_timeout_ticks`,
`order_check_ticks`.

### Map tiles
Craft a Map Tile from 8 sticks around a paper and place it on a table or a wall. Put several side by side in a
rectangle, all facing the same way, and they form one board of up to 8 by 8 tiles. Use any tile with your chart in
hand: the chart opens with a frame the shape of the board. Drag it over the part you want, pick a zoom (each step shows
a wider area, coarser), choose whether your markers go on it, and press Draw. Drawing costs ink: an ink sac or glow
ink sac per tile, and a kraken's ink pays for eight; creative players draw for free. Later, anyone who has charted more
can use the board again and press Update: what they know fills in the blank parchment, and what was drawn before
stays. They pay only for the tiles that changed. "New" draws the board afresh at another area or zoom, and "Clear"
wipes it. Looking at a tile tells who drew or last updated it, when, and the area. Break a tile and it keeps its part
of the drawing as an item; put it back in its place and the board is whole again. Server options under
`chart.tiles`: `enabled`, `redraw_allowed`, `require_chart_item`, `reach`, `tile_cells`, `max_board_side`, `max_zoom`,
`ink_cost_enabled`, `ink_per_tile`, `kraken_ink_tile_value`.

### Decor
Dress up your ship. The **Ship's Lantern** (a lantern and two gold nuggets) stands on deck, hangs from a beam or
from a bracket on a wall, and lights like a lantern, even underwater. The **Ship's Bell** sits on a post or a wall;
right-click to ring it. **Rope Coils** (four rope) stack up to four on one spot. **Stern Windows** go into a wall
from outside; right-click to close or open the shutters. The **Chart Table** is a captain's table with a chart
spread out on it. The **Sea Cot** is a wooden bed for the captain's cabin: sleep in it and set your spawn like in a
bed, on land and aboard an assembled ship. Aboard you lie in it as the ship sails on, count toward skipping the night,
get up on the deck beside it, and respawn at the cot wherever the ship has gone. Server config `ship_decor`
(`sea_cot_sleeping`, `sea_cot_sleeping_aboard`).

### Ratlines
Ratlines are rope nets for climbing a mast, up to a crow's nest or a yard. Craft four from three string between four
sticks (a stick in each corner). Click the side of a mast (logs, fence posts, walls or any solid side) to hang a net on
it like a ladder; it falls and drops when the mast block behind it goes. A net hangs on a yard too: on its end, or
on its side when no sail hangs from it (a sail's cloth fills the sides of its yards; you are told so). Click the top of the deck or the gunwale to
lay a sloped net instead: it rises at 45 degrees the way you look, so stand at the gunwale facing the mast. Click a
ratline you already placed to add the next one at the end of its run: straight up a hanging net, one up and one
forward along a sloped one, so a run climbs from the gunwale to the masthead like real shrouds. Sneak to place against
the clicked side instead. Climb a hanging net like a ladder; walk up a sloped one, stepping on its ratlines. A sloped
net needs the deck, a ratline below it, the previous net of its run, or the mast, a yard or a crow's nest in front of
it to rest on; break one and the nets above it that rest on nothing else fall too. A sloped run may lie its last net
on the end of a yard right beside the mast: walk up into it, face the mast and push forward, and you climb on up the
hanging net above without a jump. Ratlines work in water and on a sailing ship. Server config
`rigging.ratlines_enabled`.

### Railings
A **Railing** lies along the outward edge of a block, not across its middle like a fence: a top rail, a lower rail and
balusters standing on the deck, 2 pixels in from the edge. Craft four from three sticks over three planks of one wood
(oak for now; other woods follow). Click the top of the deck near the side the rail should go on (near the middle of
the block it goes on the side you face); click the side of a block to rail the edge against it. Posts appear by
themselves where a run ends or turns: a straight run has a post at each end, a gap of one block gets a post on both
sides, and clicking a railing again (not sneaking) rails another edge of the same block, which makes a corner (one
post) or, around a hatch, a surround. Each edge is one railing; breaking the block gives back one per edge. Like a
fence, a railing is too high to jump (1.5 blocks; server config `ship_decor.railing_collision_blocks`, 1.0 lets players
vault it) and crew do not walk through it.

A **Railing Port** (two sticks over three planks, gives 2) is the opening in a railing: its two posts and a low sill,
no rails. A railing beside it ends against its post. A cannon placed right behind it fires through it at every
elevation; use a boarding plank on the sill while facing out and the gangway starts in the block beyond the port at
deck height, so the port is also where boarders go across. **Ports side by side** on the same edge make one wide
opening: the posts between them go, only the outer ends keep theirs, and the sill runs through, so a cannon behind any
of its blocks fires through and a plank starts from any of its blocks. A **swivel gun** placed on a railing sits on the rail
itself, at the edge (with a corner railing, on the edge nearest your click), and its crew stands on the deck inside;
**ratlines** stand on a railing's top or hang on its side. Railings weigh like fences on a ship and hold water. Server
config `ship_decor.railings_enabled` (off: railings, ports and gates cannot be placed; placed ones stay).

A **Railing Gate** (a stick, an iron nugget and a stick over three planks) is a port with a swinging leaf: closed it is
a railing section with two iron hinge straps on one post and a latch on the other (the post on the half you click is the
hinge), open it swings outboard like a fence gate. Use it, or give it a redstone signal, to open and close it. A run of
railing continues into it without a second post. Closed it blocks like a railing and crew go around it; open, crew walk
through, and a boarding plank used on its sill while facing out lays the gangway from beyond it, as from a port (a
plank in hand does not swing the gate). **Double gate:** place a second gate right beside a gate on the same edge and it
hangs on the other side (the first turns its hinge round if it has to), so the two leaves hang on the outer posts and
meet in the middle with no post between them; using either leaf opens or shuts both (a redstone signal still moves
each leaf by itself, like doors). A gate already in a pair is never taken by a third, so a row of gates pairs as first
and second, third and fourth. An open double gate is two blocks wide: a plank goes out from either sill. **Railing posts carry things:** wherever a railing (or a port's or gate's) post
stands, a lantern or soul lantern hangs below the block or stands on it, and a chain runs on from it; a plain stretch
of rail carries nothing. The **grappling hook** holds on a railing or gate like on a cleat (twice the rope's length),
but a hard haul tears the railing out and the rope lets go (`grapple.railing_break_force`).

A **Bulwark** (a stick, a plank and a stick over three planks, gives 4) is the railing's solid variant: a plank wall
2 pixels thick along the block's edge with a log cap rail on top, placed exactly like a railing (another click adds an
edge, one item per edge), with square stanchions where a run ends or turns. A bulwark run goes on only into another
bulwark or a gun port; next to a railing both end in a post. It blocks and weighs like a railing, is not part of the
hull (a bulwarked deck floods and stays dry like a railed one), carries a swivel gun, ratlines, chainplates and the
grappling hook, and lanterns hang from its stanchions. A carriage cannon right behind a plain bulwark fires into it:
the ball is spent at once and breaks the wall (server config `cannons.walls_block_barrel`). A **Bulwark Gun Port** (a
bulwark and an iron nugget) has a square notch from a low sill up through the cap rail and a lid hinged at the top:
the lid swings up and out by itself when a carriage cannon stands right behind the port facing it (and shuts when the
gun goes), and with an empty hand you prop it open or shut it. With a gun behind it you shut the lid over the gun:
the gun is drawn in and cannot fire ("The gun port is closed") until you open the lid again (see [Cannons](#cannons),
guns on wheels). The cannon fires through an open port at every elevation unless the hull above it is in the way, and
a boarding plank used on its sill while facing out lays the gangway, as from a railing port, while the lid is open.
Place a second gun port facing the same way on top of one and the two make a **two-high port**: one opening through
both blocks with the cap rail across its top and a lid of two leaves (the upper swings up, the lower drops down),
worked from either block; use it where the wall over a gun is two blocks high, so a raised barrel's shot clears it.

**Ratline nets (RL2).** For a longer or steeper climb, string a net between two iron fittings. A **chainplate** (two
from an iron ingot under a ring of three iron nuggets) goes on top of the rail or on its side (any solid face, or a
fence, wall or railing); a **mast hoop** (two from three iron ingots over a ring of three nuggets) goes on the side of a
mast like a ladder. Craft a **ratline net** from five string and four sticks (string across the middle row and in the
middle of the top and bottom rows, sticks in the corners). Use it on one fitting ("Net tied: now use the other
fitting", the net glints), then on the other: the net is strung between their rings and used up. It is refused, with
a short reason in the action bar, when the line is longer than 32 blocks (`rigging.net_max_length`, up to 64), flatter than 30°
(`rigging.net_min_pitch`), runs through a block ("Blocked at x y z"), joins the land to a ship or two ships, or a
fitting already holds a net. The net is drawn as two side ropes with a rung every half block; every block it passes
through holds an invisible, climbable net cell. Walk into the net (from the chainplate) and hold forward or jump: you
climb along the net's line at any slope, as fast as up a ladder (slower on a net flatter than about 38°); back climbs
down, sneaking holds on. The fittings are climbable too, so you get on at the chainplate and off at the hoop.
Breaking a fitting, a net cell or putting a block into the net brings the whole net down: one net drops at its
chainplate, the fittings stay. Nets work in water and sail with the ship. Server config `rigging.nets_enabled`,
`rigging.net_assist` (off: plain ladder climbing, which takes a diagonal net only with jump and forward held
together).

**Triangular nets (RL4).** A mast hoop takes up to five nets (`rigging.net_max_strands`), each from its own chainplate
(a chainplate still takes one); a full hoop says "Hoop full: at most 5 nets". The nets on one hoop form a **fan**: put
three chainplates along the rail and string each to the same hoop, and the space between neighbouring nets is netted
too, so you get the wide-at-the-bottom, pointed-at-the-top shrouds of a real ship. The whole triangle is climbable:
step in anywhere along the rail between the chainplates and climb straight up to the hoop. It is drawn as one net: every
strand's rope from its chainplate to the hoop and rungs every half block across all of them, narrowing towards the
hoop. Two neighbouring chainplates more than 6 blocks apart (`rigging.net_max_spread`) stay separate nets with nothing
in between ("Too far apart for one net: 7.2"). The space between must be clear like the net's own line (another
chainplate in it is fine). Each strand is still one net item: breaking a chainplate, a net cell or putting a block
into the net drops that strand's net at its chainplate and the rest of the fan closes up again; breaking the hoop drops
every strand. All nets of a fan must be on one ship (or all on land).

**Boarding nets (RAIL5).** Put two chainplates on top of two railings of one straight run, railed on the same edge,
with at least one block between them, and string a ratline net from one to the other: "Boarding net strung along the
rail". It hangs upright along the rail, from the rail top to a block above it, with a sagging top rope. Anyone who comes
over the rail from outboard into the net (a boarder jumping across, a mob, a player) is held behind it for a second,
slowed like in half a cobweb, and may then climb over (the net is climbable); the ship's own crew (on her deck, at her
stations, or hired by her owner) pass freely both ways. It cannot be mined or built over: three hits with a **cutlass**
cut it down and drop one net at the first chainplate. Chainplates on two edges ("Boarding nets run along one rail
edge"), on neighbouring railings ("Leave a block between the chainplates") or more than 8 blocks apart ("Too long") are
refused. Server config `rigging.boarding_nets` (off: such a net is refused as too flat, and strung ones hold nobody),
`boarding_net_length` (8), `boarding_net_hold` (20 ticks), `boarding_net_cut_hits` (3).

### Hammocks
Your crew sleeps in hammocks. Hang one between two supports at the same height (fence posts, walls, logs, or a solid
wall such as the hull side): click the block next to one support while looking toward the other. Recipe: 2 string
over 3 wool. At nightfall every crew member who is not at a station turns in to the nearest free hammock and gets up at
dawn. A night in a hammock raises its morale by 5; a night on a ship without a free hammock for it lowers it by 10 (it
will grumble). Crew on duty all night are unaffected, and an order at night gets sleepers up at once. Each hammock is
one bunk: use the captain's whistle on a crew member, or `/pirates crew info`, to see morale and "crew 3 / bunks 2".

You can sleep in a hammock too, on land or aboard: right-click a free one at night (or in a thunderstorm) and you lie
in it like in a bed. Aboard you stay in it while the ship sails and turns, you count toward skipping the night, and
"Leave Bed" (or the dawn) puts you on your feet beside it. The usual bed rules apply: not by day, not with monsters
nearby, not in a hammock a crew member sleeps in. A hammock you sleep in is taken: no crew member turns in to it that
night. Using a hammock sets your respawn point there, as a bed does; on a ship the point sails with the ship, so you
respawn at the hammock wherever the ship is. Server config `crew.morale`, `crew.hammock.player_sleep`.

### When an order reaches nobody
If the whistle or `/pirates crew order` says nobody carries an order out, the line now tells you why: no ship under
you, no station on board can do it, nothing to do, or no sails with the reason (a gap over 8 blocks between the yards,
a block in the mast between them, yards off the mast's column, a lower yard longer than the upper). `/pirates ship
rigging` lists every yard and what it carries, the triangular sails and the crew aboard.

### Upkeep
Every dawn your crew eats and drinks one day of provisions from the pantries and water barrels aboard and wants its
pay: 2 doubloons each, taken from any chest, barrel or cargo crate on the ship (the ones nearest the helm first).
Hungry or thirsty crew lose morale and work slower; rum cheers them up, but a crew that finds rum for 10 days or more
in the pantries drinks a double ration and works at 60% speed; weeks without citrus or fresh food bring scurvy. A crew
that goes 3 days in a row without food, or 1 day without water, deserts at the next dawn whatever its morale (all of it,
the same way as below; the owner hears what they went without). Unpaid crew lose 8 morale, paid crew gain 1. If the
coins aboard run short, the rest of the wages comes out of your own purse while you are online in that dimension (chests and crates always pay first). A sailor whose morale stays
below 20 for two dawns means to desert: he tells you and walks off at the next port the ship comes within 48 blocks
of, onto the quay by the berth, or wherever the ship is after three more dawns; feed and pay him back above 20 and he
changes his mind. Twice a day, at noon and at sunset, the crew not at a station sit down by the pantry (or the water
barrel) to eat for a few seconds; an order gets them up at once. The meal is only a sight: rations are still taken
once a day at dawn. If mutiny is enabled in the config, a crew whose average stays below 15 for three dawns turns
pirate and takes your ship. `/pirates crew info` shows supplies left, the last payday and what your purse paid; the
whistle shows "unpaid", "deserting", who hired a sailor and the days of food and water left. Server config
`crew.wages`, `crew.desertion`, `crew.mutiny`, `crew.meals`, `provisions`.

### Orders, not assignments
You don't have to assign every sailor. Give an order with the whistle (or `/pirates crew order`), and every unmanned
station that can carry it out becomes an open job: free crew standing on your ship take the nearest one by themselves
within a second, get to work and stay there afterwards. Crew you put at a station yourself with the whistle stay put
and are never moved. If nobody is free you hear "No free hands" once; the job waits for the next crew member who comes
aboard. "Release crew" sends everyone off and cancels the open jobs. Server config `crew_stations.job_board`.

### Ordering a ship
At a seafarer village, open the harbor master's desk and switch to the **Orders** tab. Each ship shows its price in
doubloons, how many days the shipwright needs, and the logs and wool he wants. Click **Order** to pay and receive a
**Ship Receipt**; its tooltip shows how long the ship still needs. When the receipt says "Ready for pickup", use the
same desk while holding it: your ship appears assembled at a free berth beside the pier, and it is yours. If both
berths are taken, come back later; the receipt stays valid. The shipwright works on at most three ships at once.
Server config `ships.shipwright_orders`, `build_time_days`, `order_price_factor`, `order_materials_factor`,
`max_orders_per_port`.

Where she appears (STR7): alongside a berth, on the side away from the pier with one water column between hull and
pier, if the water there is deep (her draught plus three blocks under the keel, no kelp or ice) and nothing of the
beach, sand or rock lies within three blocks of her. If the berth is shallow (a village generated before this
version) or taken, the shipwright looks outward over the water from the berths, up to 64 blocks, and puts her in the
nearest deep, open water, sometimes turned across the pier; the chat still names the berth he started from. If there
is none, the action bar says "No deep water near the pier for her" and the receipt stays. A granted ship (a navy or
pirate commission) is delivered the same way, and so is an NPC ship leaving or reaching its port. Operators can ask
`/pirates port spot <template>` where a ship would appear at the nearest port. New ports carve the sea floor round
their berths to that depth and lengthen a pier, jetty or quay by one or two sections where its end stands in shallow
water. The deepened water is a natural basin, not a pit: full depth only where the ships lie and in front of the
pier, its floor rising back to the natural sea floor a block at a time round it, and the beach and the quays sloping
down into it; the new floor gets the sand or gravel of the sea floor round it and its seagrass and kelp back. Server
config `world.ports` (`ship_clearance`, `berth_depth`, `ship_spot_search`, `pier_extension`, `carve_berths`,
`basin_slope`, `basin_step`, `basin_floor_finish`). Since STR17 a new port is only built where its pier, its berths
and the water in front of them already lie over the sea: the dock head must face `pier_sea_run` (40) blocks of open
water, the outer half of it no more than `max_basin_cut` rows too shallow, and dry land is never dug out for a harbour;
a site without such water moves to the next spot round it or gets no port (`natural_water_only`, `pier_sea_run`).
Since WG8 that water must also lead to the open sea, as a sea lane sees it: from the water in front of the pier, the
lanes' first local search (8-block cells at least 2 blocks deep, `voyages.lane_min_depth`, up to `lanes.min_cells`
cells) must not find the water closed, and then the quick survey on 64-block patches must reach open ocean within
`sea_reach_cells` (48) patches, about 3,000 blocks. So no port stands on a lake, an enclosed sea or a bay that only a
shallow or narrow river joins to the sea, and convoys can sail from every port; on the smoke seed this leaves about 60 %
of the ports near spawn, and 82 % of the pairs within 3,000 blocks get a lane (`docs/audit/lanes.md`). A check that has looked at `sea_check_budget` (4000)
patches without an answer lets the port be built (a huge sea never turns a site down). Server config `world.ports`
(`sea_connected_only`, `sea_reach_cells`, `sea_check_budget`); the server log names each site turned down for it
(`... rejected: no side faces water that reaches the open sea`).

The shipwright offers the **cutter** (250 doubloons), the starter sloop (400), the basic sloop (300) and the **brig** (1250: her hull at the
sloop's price per block, 1224 hull blocks at 400 doubloons per 685, plus her eight cannons at their recipe's cost; she
takes longer to build and wants more logs and wool). The starter sloop comes fitted out (709 blocks): dark oak
railings round the forecastle and the quarterdeck with ship's lanterns on their end posts, the ship's bell on the
mast over the hatch, rope coils on the forecastle, mooring rings on the bulwark and the stem, a cargo hatch over the
hold, and aft a cabin with two hammocks, a chart table, a pantry, the sea chest, lanterns and three stern windows,
her name boards on the transom below them; more crates and barrels and two lanterns in the hold. The brig is a two-masted ship 32 blocks long and 9 wide: two
square sails on each mast (set at the sail winch abaft each mast) and a jib (rig a rope from the head cleat high on
the fore mast to the bowsprit cleat), ballast stones in her bottom, a hold in three watertight compartments under the
lower gun deck (hatches and ladders from the gun deck) with a brig cell behind a brig door in the aft hold, a gun deck
with **eight cannons** behind open gun ports and four shot lockers (barrels) between them, the galley and the crew's
hammocks on the gun deck, and the great cabin at its after end with a chart table and a sea chest, under the
quarterdeck one step above the weather deck, where the helm and the flag are. She floats with about five rows of her
hull under water (the sea up to the gun deck floor, the ports clear of it) and stands upright at rest. The capstan
forward works the anchor; the bilge pump on the gun deck reaches the main hold. Go below by either companion (the
stairs down through the weather deck, one forward, one abaft the main mast). She is too big to rejoin as one piece
with the shipwright's toolkit (200 blocks). Navy patrols and pirate raiders also sail armed brigs: the same eight
guns, plus a crow's nest on the main mast with ratline nets up to it from the quarterdeck rails, and swivel guns on
the taffrail. Their armed sloops carry the starter sloop's fittings, four guns, a crow's nest on the mast top and
on each side a fan of three ratline nets from latches on the quarterdeck rail up to a mast hoop under the nest:
step onto the rail by a latch and climb into the nest.

The **cutter** is the small, fast one: one mast stepped well forward, 21 blocks long over all and 7 wide (449 blocks, at
the sloop's price per block: 250 doubloons). Her drive is two triangular sails, rigged when she is built: a **boomed
mainsail** abaft the mast (the head cleat high on the mast, the boom on the mast over the quarterdeck, the tack cleat on
a post at the taffrail) and a **jib** forward of it to the bowsprit. The boom swings with the wind: the crew (or the
ship herself, `sailing.boom_auto_trim`) sheets it out to leeward, so she draws on either tack from close-hauled to a
run; use the boom to sheet it by hand. Set both sails at the sail winch abaft the mast. Forward of the mast a hatch and
a ladder lead into the hold, the capstan works the anchor; aft a cabin with two hammocks, a chart table, a pantry and the
sea chest under a short quarterdeck with the helm. She carries a crow's nest on the masthead with a fan of three ratline
nets on each side from the quarterdeck rails, the bell, ship's lanterns, rope coils, mooring rings, the lion
figurehead, name boards and the flag on an ensign staff aft. She floats with three and a half rows under water (the sea
at her wale, the main deck just clear of it) and stands upright at rest. The navy and the pirates sail armed cutters as their small chasers: one cannon a side in the waist
behind an open bulwark port, a shot locker in the hold, and swivel guns on the taffrail's corners. Which ship a patrol,
a raider or a pirate captain sails is drawn by weight: `world_simulation.navy` and `world_simulation.raids`
(`sloop_weight` 2, `brig_weight` 2, `cutter_weight` 1) over `world_simulation.voyages.navy_templates` and
`pirate_templates`.
The shipwright also sells the **merchant cog** (625 doubloons: her 1051 blocks at the sloop's price per block, no guns;
she takes about six days to build). She is the merchants' ship: 26 blocks long and 11 wide, beamy and high-sided, slow
(on a beam reach about two thirds of the sloop's speed), with a deep hold of four rows in two watertight rooms, each
reached by a hatch and a ladder from the main deck and stowed with 32 cargo crates and 16 cargo barrels. Forward a
small forecastle carries the capstan (the anchor); aft the sterncastle holds the cabin (two hammocks, a chart table,
the sea chest, a pantry, a water barrel) under the castle deck with the helm and the flag on its staff on the
taffrail. One mast carries one large square sail (the winch abaft the mast) and a small jib (rig a rope from the head
cleat above the upper yard to the bowsprit cleat), and a crow's nest with three ratline nets a side from latches on
the castle's rails. Two bilge pumps on the main deck reach the two holds. She floats with about five rows under water
(the hold's lower three rows), upright at rest. She is too big to rejoin as one piece with the shipwright's toolkit.

### Seafarer villages
Seafarer villages generate on beaches. A stone quay with the harbor master's hut faces the sea, and a plank pier runs
straight out over the water with two ship berths, one on each side halfway out; where the water at its end is
shallow, it runs on by one or two sections with two more berths each (STR7). Streets lead inland with cottages, a
tavern and a shipwright's shed, and end in a small cobbled place. A village or town has at most one beacon tower (a
small lighthouse), never inland among the houses and never two (STR12a). Where it stands is rolled per village (STR12c):
beside the quay, east of the harbor master's hut, its door toward the quay; at the end of a short cobbled path along
the shore (a low stone sea wall and lamp posts, 8 to 24 blocks from the quay, bending where the coast bends); on the tip
of a solid stone mole reaching out to sea beyond the berths (only where the moored ships leave it room, otherwise along
the shore); or on a headland, the highest point of the coast within 48 blocks that stands at least 3 above the sea,
on a terraced pad with a cobbled footpath and lamp posts down to the nearest street (otherwise along the shore). It is
either the timber beacon or a round stone tower with a battered plinth and an iron-railed gallery; the stone one is
more common on cold shores, moles and headlands. The lamplighter lives in either and lights the path's and the mole's
lamps on his round. Server config `world.structures.seafarer_village.lighthouse` (the four placement weights, the
headland's search and rise, the stone tower's chances).

Harbour fronts (STR15): beside the harbor master's quay the shore is paved on as quays, stretches of 7 blocks at the
same height on stone pillars, with bollards, mooring rings and a lamp post each, now and then a timber hoist crane or
stone stairs down to the water with a rowing boat moored in a slip, and a low parapet with a lamp at the end. A
village gets one stretch on a side about half the time, and now and then a small plank jetty with two more berths at
the end of two stretches. A town on a shore that runs straight for at least 24 blocks gets three to five stretches on
each side, two or three piers in all (the stone pier, a second timber pier or the small jetty, always with open water
between them), a stone mole at the end of its western quays, and a row of buildings facing the harbour behind its
quays: warehouses, the chandlery, the customs house (moved down from the first street fork), the fish market and a
boathouse with a rowing boat on trestles; houses or short street ends standing where the waterfront goes make way for
it. The quays end before a bank higher than a block or water deeper than 6. The lighthouse stands beyond the harbour:
its shore path or mole starts at the far end of the eastern quays (or the tower stands right there), unless it stands
by the harbor master's quay, in which case the quays start beyond it. Every pier's berths belong to the port: a ship you order or are granted, and the merchant and navy ships
calling, take any free berth. Server config `world.structures.seafarer_village.harbour` (`enabled`,
`village_quay_chance`, `village_jetty_chance`, the town's runs and piers, `town_min_sea_run`, `town_mole`,
`town_buildings`, `max_quay_depth`, `pier_spacing`). A village's market square has the big market
notice board beside its west stall (see [Law](#law), Notice board). The harbor master's desk belongs to the village's
port: use it to open the port's market. A desk you place anywhere inside a village joins that port too. Operators can
list ports with `/pirates world ports` and find the nearest with `/pirates world port nearest`. Server config
`world.structures.seafarer_village`.

How far apart the structures lie is server config too (WG5): each kind has a grid of `spacing` chunks with at most one
start per cell, at least `separation` chunks from the next. Defaults (WG7, denser again): villages 14/5, navy outposts
20/7, pirate islands 26/10, wrecks 24/8 (WG6 had 20/7, 28/10, 36/14), so a village is usually a few hundred blocks from the next on a coast. A changed value
applies to chunks generated afterwards; structures already in the world stay where they are. `/locate` follows the
configured grid. An existing config file keeps the values it has: delete the `spacing` and `separation` lines (or the
file) to take new defaults. A navy outpost never starts within 3 chunks of a village's start, and a pirate camp never
within 4 chunks of a village's or an outpost's, so two ports never stand wall to wall (STR6). No port starts within 6
chunks of a vanilla village's possible start or 10 of a woodland mansion's (STR8).

Where a port goes (STR8): its pier, jetty or quay and four blocks beyond its end must lie over the sea; a site whose
best side would put the pier on a sandbar or a spit tries its other sides, else no port generates there
(`world.structures.piers_end_in_water`). Streets, trails and lanes are laid level, each piece at most one block above
or below the one before it, on a bed cut into the ground or filled up beside it (`world.structures.level_trails`); a
piece that would need more than `max_trail_step_rows` (8) blocks of cutting or filling is left out with what hangs from
it, so a street climbs a slope as a terrace of one-block steps, and each one-block step carries half slabs on the lower
piece's last row so you walk up it without jumping (STR9, `world.structures.trail_slabs`). Bends, forks and
junctions always lead on straight, so two turns never follow each other. Huts, houses and decorations stand with their
four corners on land, trails with their centre and four of five sample points. The fort's wall runs end with a tower
on land where the coast turns away. Since STR9 a piece that breaks one of these rules is first re-sited
(`world.structures.resite_pieces`): a hut or house over the water moves up to three blocks inland or becomes a smaller
building, a street piece becomes a straight one that keeps the houses on its sides, a wall run ends one wall earlier
so its tower stands on land; each side of a site that faces the sea is tried, and a site where every side would lose
more than half its port (`min_port_share`, 0.5: a spit with a lagoon behind it) gets no port at all, so ports are a
little rarer but whole again. The two cells in front of every door, on both sides, are cleared of ground, plants,
snow and decorations when the port generates (`world.structures.clear_doors`). Pier piles, jetty posts and quay pillars stand on the sea floor however deep the water is, and the navy quay is a deck on stone pillars with open water under it (`world.structures.piles_to_floor`). Since STR10 a port looks round its rough location for the best spot (open sea in front of the pier, deep water at the berths, flat land behind; `world.structures.site_search`, a chunk whose best spot scores under `min_score` gets no port), and its buildings stand on pads of natural ground: filled under the floor, cleared inside and one block round the walls, stepping a block a ring down to the terrain (`world.structures.terraform`); a house planned over water at most four blocks deep stands on reclaimed ground, and the water straight ahead of the pier is dug deep enough for ships. Since STR17 the levelled ground round a building is at most two blocks wide (`world.ports.apron_width`) and takes the ground of the land beside it: grass inland, sand on beaches and in deserts, stone on stony shores, red sand in badlands, and a snow layer where the land round it lies under snow, never on the streets (`world.structures.biome_ground`). Since STR13 a port uses the hills it is built on instead of cutting them away (`world.structures.hills`): a street, trail or lane that climbs (or falls) two to four blocks becomes a flight of stone steps between retaining walls with a lamp at the top, a street that would end against the hill gets a stair or a ramp up the slope beyond it, a building on a slope stands on a terrace cut level into the hill with a wall behind it and stone steps down to its street, and every cut face more than a block high is built as a wall of the port's stone (mossy and hung with vines on mild shores). Since STR20 a village's streets never run through water: a small pond under a street or a house is filled with the ground of the land round it (`world.structures.seafarer_village.roads.fill_ponds`, up to `pond_fill_columns` water blocks), while a larger lake, a river or the harbour's shallows end the street before the water and keep the houses out of it (there are no bridges yet). A street that ends at the edge of a village fades from cobbles into gravel and a dirt path (`fade_blocks`) and ends at a signpost with a lantern, a gate in a fence before a field with a scarecrow, a bench under a tree, a wayside shrine, a woodpile or a turning place with a cart, always on level natural ground and away from the doors (`road_ends`). Lava pools on the surface within `world.structures.lava_margin` blocks of any port are filled before anything can catch fire, and a site with much lava nearby is passed over. Ports keep off snowy and frozen shores
(the biome tag `pirates_n_ships:cold_shores`: snowy beaches, frozen seas): each kind has a second structure for those
shores (`seafarer_village_cold`, `pirate_island_cold`, `navy_outpost_cold`) on the same grid, which generates at only
`cold_frequency` (0.1) of its sites.

Chests in the ports' buildings hold loot (STR6), rolled when you first open them: household goods, food and a few
doubloons in village houses, the warehouse and the chapel; rum, food and coins in taverns and inns; nails, rope, cloth
and tools at the shipwright's and the net loft; rations, lead shot, powder and now and then a weapon in an outpost's
barracks, brig and officers' quarters, more arms in its armoury, stores in its store house and towers; rum, food and
plunder in a pirate camp's tents, huts and taverns, and in a captain's hut a blank treasure map, a purse of doubloons
and a blade or pistol. Server config `world.structures.loot` (off: new chests generate empty) and
`world.structures.loot_rolls` (scales how much they hold).

### Seafarer towns
A village on a good site grows into a **town** (STR11). When the port's site search scores its spot at least
`town_min_score` (0.6) and the town's plan keeps at least `town_min_share` (0.7) of its pieces on that ground, the port
is laid out as a town; otherwise it stays a village. A town is also never smaller than the village that site would
give: the village is planned too, and a town that would keep fewer pieces gives way to it. A town reaches 80 blocks from its dock head instead of 64, has
more streets and buildings (about twice a village's pieces), and besides everything a village has it can hold a town
hall (two storeys, a council room with a long table, a bell on the gable), a large warehouse (two floors of crates and
barrels, a hoist over the door), a chandlery (rope, cloth and nails on the shelves, a counter), a bakery (a brick oven,
loaves on racks), a smithy (forge, anvil, grindstone), row houses (three narrow houses in a row, three families) and a
second square with a fountain and two stalls. Its first street forks at the dock, and a customs house stands there. A
plain village now and then has a bakery, a smithy or a tower house too. Town and village are one structure: `/locate
structure pirates_n_ships:seafarer_village` finds both, and the server log names a town (`STR9: seafarer_village (STR11
town) at ...`). The new buildings' chests hold their own loot: papers, books and coins in the town hall; tobacco,
spices, rum, cloth and a purse in the customs house; iron, nails, coal and chain at the smithy; bread, wheat and
hardtack at the bakery; cargo in the large warehouse. Server config `world.structures.seafarer_village` (`towns`, off:
every new port stays a village; `town_min_score`, `town_min_share`; `town_must_outgrow`, off: a town that keeps its
share is kept even when it comes out smaller than its village).

### Village people
Every seafarer village generated since LIFE1 has its people, one per building, on the sailor's build with an outfit
of their own trade (hat, coat and clothing): a villager in a felt cap and waistcoat in each of the four houses, a
fishwife in a checked head scarf and white apron at the fisher's cottage, an old net mender in a green knitted cap at
the net loft, a dockhand in a grey bandana at the warehouse, a shipwright in a leather apron at the shipwright's shed
or the slipway, an innkeeper in a red waistcoat behind the bar of the tavern or the inn, a lamplighter in a peaked cap
and long grey coat at the beacon tower, and vendors in straw hats at the fish market and at the two stalls of the
market square (provisions on the west side, the chandler on the east; the free paved corner south of the west stall
is kept for the market notice board). The dock head keeps its harbor master, who works as before.

They keep a day. In the morning each walks to its station and works there (the fishwife at the drying rack in her
yard, then at the fish market's counter from noon; the net mender under the loft; the dockhand among the warehouse's
crates, then at the cargo on the pier; the shipwright at his bench, then the hull); at dusk they sit at a tavern or
inn table, on a bench of a square or on their own chair; at night they sleep in a bed of the village (their own
house's first, else the nearest free one; without a free bed they stay at home). The innkeeper keeps the bar until
midnight. Vanilla lanterns cannot be lit or put out, so the lamplighter walks the village's lamp posts with a lantern
in hand at dusk and again at dawn, stopping at each. Like sailors they never fight: they run from monsters and from
pirates, and get up from bench or bed to do so. By default monsters leave the village people alone (see Crew and
monsters below); with `mobs.monsters_attack_npcs` on they hunt them as they hunt villagers. Someone who cannot reach a
station, seat or bed (a bed up a ladder, a crowd in the way) steps onto it after a while.

Talk to a vendor or a shipwright (use him) to open his **stall**: the market screen with his wares only (see
[Markets](#markets)); at night his stall is shut. Everyone else has a word for you. Sneak and use any of them to
**hire** them: the first time they name the fee, the second time (within ten seconds) they sign on, through the same
rules as the harbor desk's Crew tab, and go aboard your ship moored at the port in their own outfit and look. A villager who
died or was hired away is replaced by a newcomer after three days. Villages generated before this update keep
whoever lived there (vanilla villagers stay vanilla villagers); new chunks of the world get the new people. Operators:
`/pirates village spawn <role> [look]` puts one down where you stand (look 0, 1 or 2), `/pirates village respawn`
fills free places now.

Villages generated since LIFE4 have more people, and two people of one trade rarely look alike: every role comes in
three looks (skin, hair colour and length, a beard or the lines of age, the colour of a shirt or skirt), always in the
clothes of the trade. A chaplain in a black cassock works beside the chapel's lectern facing the pews, walks about the
square at midday and sits in a pew at dusk; a cooper in a flat cap tends the warehouse's barrels; a washerwoman in a
white kerchief works at the well of the square, then at a laundry line if one stands near; an old salt in a tarred hat sits
on a tavern bench from morning to night with a bottle in hand; a serving maid in a red bodice goes between the inn's bar
and its tables; and a fisherman in a yellow sou'wester stands at the pier's end with a rod from dawn, then works at his
cottage's net. Each village also has a child (half the size of a grown-up, in a small cap and a smock) who plays about
the square, stands by the market at midday and sleeps at home; children have no trade and cannot be hired. Around noon
every grown-up without a stall pays the market a visit: they walk to a stall of the market square or the fish market,
stand at the counter for a while (at most three at one place) and go back to their day. A hired villager boards in its
trade's clothes (for now always in the first look).

The village people have shapes of their own, not only colours: the fishwife, the vendor, the washerwoman and the
serving maid wear long skirts that swing as they walk, with a bonnet or a kerchief over their hair (the fishwife a
shawl, the washerwoman an apron's bib, the vendor a basket on her arm); the old people walk with rounded shoulders, the
old salt and the old net mender wear long beards and the old salt a clay pipe; the children wear a small knitted cap
and a smock. A woman sailor ties her kerchief over her hair but keeps her trousers aboard.

A town has its own people as well (STR11): a smith in a scorched leather apron hammers at the smithy's anvil with a
hammer in hand, then tends the forge; a customs clerk in a claret frock coat sits at the customs house's desk with his
ledger and fetches papers from the shelves; a vendor keeps the chandlery's counter (the chandler's wares), another the
bakery's (bread, pumpkin pie, biscuits, hardtack), and the fountain square has a greengrocer (apples, carrots,
potatoes, melon) and a spice seller (spices, tobacco, sugar, cocoa: the port's market sets their price where it trades
them); the large warehouse has a dockhand and a cooper, each of the row houses a family, the tower house one. The town
hall's council chairs are seats for the evening. The smith and the clerk are extra roles (`extra_roles` off: neither
comes).

Each of them works the way the station asks: planing at a bench or wiping a counter, bending to lift crates, pulling
the net's lines, holding a rod out over the water, pouring at the bar, reading at the lectern or over the ledger
(the clerk seated at his desk), scrubbing over the tub, striking the anvil and working the bellows, reaching up to a
lantern, hanging fish or washing on a rack. With `station_animations` off they all use the crew's one work motion.

Server config `mobs.villagers` (`enabled`, `roles`, `routines`, `vendor_price_scale`, `vendor_buyback`,
`respawn_days`, `max_lamps`, `stuck_ticks`, `hire_confirm_ticks`, `looks`, `children`, `extra_roles`,
`market_visits`, `market_visit_ticks`, `market_visit_crowd`, `station_animations`).

**The village watch.** Every newly generated seafarer village keeps a watch: two watchmen (four in a town or a large
village of sixteen streets or more), sailors in a dark watch coat with a broad belt and a black cocked hat, each with a cutlass
or a musket. By day half of them stand beside the way, never on it: two posts flank the street where it leaves the dock
head (on the quay's paving by the cargo and by the lantern post, looking up the street), and each square has two at its
edge; the others stroll the streets at a walk, stopping a while at a free post by each square and the dock head, and
every quarter of a day (`day_shift_ticks`) they swap, so each watchman both stands and walks. A standing watchman steps
aside when a player or a villager comes up right in front of him and goes back a few seconds later; a walking one keeps
to the right of someone coming the other way. With `day_rounds` off one watchman stands at each post all day. At night (from dusk, 13000, until shortly before sunrise, 23000) they leave their posts
and walk the village's streets in pairs, a lantern in hand, pausing at each lamp post by the way; with dawn they go back
to their posts. A watchman takes on the monsters that hunt villagers (zombies, husks, drowned, illagers and the like)
and hostile pirates (the raiders a raid lands included) within 24 blocks, even before they hurt anyone, and anyone who
hurts one of the village's people; a player who did nothing is never attacked (one who strikes a watchman or a villager
is, unless `mobs.sailors.defend_players` is off). The villagers keep running from danger. A watchman can be hired like
any sailor in a port (sneak-use twice) and goes aboard in his coat with his weapon; a watchman who died or was hired
away is replaced three days later. Operators: `/pirates village watch [port]` lists a port's watch (without a port: the
one you stand in), `/pirates village watch spawn` puts a watchman where you stand (inside a port he joins its watch).
Server config `mobs.village_watch` (`enabled`, `count`, `town_count`, `musket_share`, `defend_range`, `patrol_from`,
`patrol_until`, `respawn_days`, `lantern`, `day_rounds`, `day_round_speed`, `day_pause_ticks`, `day_shift_ticks`,
`yield_distance`, `yield_ticks`).

### Navy outposts
Navy outposts are stone forts on beaches, rarer than villages. A sea gate leads to a quay with two berths. The
curtain walls carry cannons (unloaded) and end in corner towers. One building stands outside the land gate: a
barracks, a brig with two cells, or a watchtower. The harbor master's office in the court holds the navy market's
desk and a notice board. Every outpost has a garrison that stands at its posts and never wanders, despawns or
respawns: by default one officer beside the office door and six soldiers at the land gate and on the walls. Use the
officer to turn in shackled pirates and bounty proofs, to pay fines with doubloons, and to ransom captured navy
officers or merchants. With `law.ransom_needs_port` on, only an outpost's officer pays ransoms. With a bounty, the
soldiers open fire on sight. `/locate structure pirates_n_ships:navy_outpost` finds one; `/pirates world ports`
lists it. Server config `world.structures.navy_outpost`.

### The watch
A navy outpost never sleeps. Every so often the officer of the fort calls three of his soldiers from their posts and
leads them round the fort in file: across the parade court, through the land and sea gates, out onto the quay, up the
stairs and along the walls, stopping a while at each post. Strike one of them and the whole squad turns on you, the
officer's blade first; kill a man and another leaves his post to fill the file at the next stop. At nightfall the
watch returns to the posts, and the guards stand fast again until morning. Operators: `/pirates mob squad
info|patrol|return`. Server config `mobs.squad`.

### Ship HUD
While you are aboard a ship, two small panels show its state. At the bottom left, a little in from the edge, the compass rose
turns a little ship-shaped needle to the bow's heading; the light arrow outside the rose sits on the side the wind comes
from and points the way it blows: the longer it is, the stronger the wind, and it turns amber in a gust. Below it you
read the speed (in knots, or blocks per second) and the rudder angle; nothing more (the ship's name and load are in the ship screen).
At the bottom right, clear of the hotbar, the hull strip shows your hull from bow (left) to stern: one cell per
compartment, filling blue as water comes in, with a red mark where a breach lets the sea in and a pump sign while a
pump drains it. The panels stay while you walk the deck, jump, climb the rigging or sit at the helm, and go a moment
after you leave the ship. The compass stays put when chat messages come in: they are drawn over it. Client options
under `ship_hud`: on/off, `compass_corner` and `hull_corner` (put both in one corner to stack them as one panel),
`margin` (the distance from the screen edges), size and speed unit; servers can switch it off with
`ships.ship_status_hud`.

### Cargo weight
What you carry weighs the ship down. Crates, cargo barrels, pantries and water barrels get heavier as they fill: a crate
full of iron weighs as much as twenty-three planks. Weight goes by the stack: a full stack of most items weighs 16 units
whatever its size (`cargo_trade.weight_per_stack`), a full stack of **heavy cargo** (ingots, ore, raw metal, metal
blocks, anvils, iron bars, chains, cannonballs: the item tag `pirates_n_ships:heavy_cargo`) 64 units
(`heavy_weight_per_stack`), and trade goods weigh their own kind's weight per item (sugar 0.25, iron 1). A ship can
carry `load_levels.capacity_per_block` (5.1) units for every block of her. Chests and other vanilla containers press down where they stand, so a heavy
chest in the bow trims the ship by the bow. Spread heavy cargo and keep it low and central. The
[ship screen](#ship-screen) shows the load: Light, Laden, Heavily laden or Overloaded (`/pirates ship info` shows the
numbers); the rudder line at the wheel and the HUD do not. A laden ship
sits lower, so it floods sooner through a breach, and it is slower to accelerate and turn. Server config
`cargo_trade.cargo_weight_affects_ships`, `weight_factor`, `weigh_interval_ticks`, `load_levels`.

### The factions
The sea has three powers: the Navy, the Pirates and the Merchants. Each has a temper (aggression) and a purse
(wealth), and each pair shares a measure of bad blood (tension). Navy kills of pirates, plundered merchants, convoys
that arrive or sink, raids and lost patrols all shift them, and so do your own deeds. Tempers cool a little every
day. High tension between the Navy and the Pirates means more patrols, more hunting and more raids. Operators can see
the state with `/pirates world factions`. Server config `world_simulation.factions`.

### Reputation
The navy, the pirates and the villagers each remember you on a scale from −100 to 100 (`/pirates rep`). Killing
pirates and turning them in pleases the navy; killing navy sailors, plundering merchants and selling to fences wins
the pirates over; trading at villages pleases the villagers and harming them does the opposite. Scores drift back
toward 0 by about 2 points a day. Villagers and fences give up to 10 % better prices to people they like and worse to
people they don't, and villagers stop trading below −60. Pirates leave you alone above 40 until you strike first, and
below −60 the navy opens fire even without a bounty. A navy flag is only honest while your navy reputation is at
least 0, you have no bounty and you are not a suspect; otherwise the navy may see through your false colours. Server
config `reputation`.

### Convoys
Merchant ships sail between the ports along sea lanes that keep clear of the coasts. A convoy loads goods where they
are made (cheap) and carries them to a port that wants them (expensive), so prices move: the port it leaves pays a
little more for what it bought, the port it reaches pays a little less once it has sold. Convoys sail about 4 blocks
a second, faster before the wind and slower into it. Harbor masters now reckon contract distances along these lanes,
and routes that pass near a pirate island pay a risk bonus. Two ports send convoys to each other when their centres
lie 200 to 6000 blocks apart (`convoy_min_distance`, `convoy_max_distance`; 3000 before WG5). Operators can watch the
traffic with `/pirates world voyages`. Server config `world_simulation.lanes`, `world_simulation.voyages`. A convoy
that meets a player at sea sails a merchant cog with her cargo in the crates and barrels of her hold and armed
sailors aboard (`merchant_templates`: the cog by default; add `pirates_n_ships:starter_sloop` or
`pirates_n_ships:brig` to the list for other hulls).

A lane follows the real depth of the water. The sea is read as 8-block cells straight from the world
generator's terrain, without generating or loading a chunk, so a lane reaches unexplored sea: a cell is water when the
sea floor at its centre and at its four corners lies at least 2 blocks under the surface (`voyages.lane_min_depth`),
whatever the biome map says. So a lane never runs over a dry sandbar or a reef, and a strait or river mouth the biome
map draws as land is open to it; a channel narrower than about a boat's width (8 to 16 blocks) is not. Before the
fine search, a quick survey on 64-block cells checks whether the two ports share a sea at all and marks a corridor
along it; the fine search then looks along the corridor first, and may use up to 400 000 cells
(`voyages.lane_search_budget`) when the survey found the two connected. Where a lane runs straight across open water
it keeps a cell (8 blocks) of water between itself and any land (`voyages.lane_clearance_cells`), and it never slips
diagonally between two land cells; near a port it keeps to the water cells the search walked. The lane starts in the
port's first berth's cell, or the nearest water cell within 8 cells of it, and ends the same way at the other port.
With `voyages.lane_height_cells` off, lanes use the older biome map of 32-block cells (`cell_blocks`): ocean cells are
water, beach cells shore a lane may cross at six times the cost (`cross_shores`, `shore_cost`), rivers land. The
search may look at 400 cells for every cell of straight distance between the two ports, at least 20 000 and at most
200 000 (`cells_per_cell`, `min_cells`, `max_cells`); a long search runs in slices of 5 ms in the background. Two
ports on separate seas get no lane and no convoys: `/pirates world voyages lane <a> <b>` then says "the two lie on
separate seas" and names the extent of the closed sea around the first port; it says so only after searching every
water cell the first port's sea reaches. A search that runs out of cells says so with its budget instead, and adds when
the survey found no water between the two. Raising `world_simulation.lanes.version` throws away every cached lane; an
update that changes the search rules, or switching `lane_height_cells`, does that by itself. A navy patrol chasing a
ship and a pirate captain cruising out to sea steer by the same 8-block cells, so they never set a course across a
sandbar either (the biome map with `lane_height_cells` off).

### Ships on the horizon
NPC ships sail the sea lanes between ports even when nobody watches. When you come within sight of one, it becomes a
real ship: a merchantman under the merchant flag with goods in her hold and a few armed sailors, a navy patrol, or a
pirate under the Jolly Roger. Navy and pirate sloops carry four cannons, two a side, firing through ports in the
bulwark; they put to sea with their guns loaded and twelve rounds of powder and shot per gun in the shot locker, a
barrel in the hold beside the mast. Merchants carry no powder. She sails on to her destination and fades back into
the distance when you leave. Take goods from a merchant's hold while aboard and you have plundered her (powder and
shot from a shot locker are not cargo). Sink her with your cannons and the deed is yours. Kill every fighter aboard
and hold her deck for a few seconds, and she is yours, crew and all. Capturing a merchant is piracy in the navy's
eyes. Operators: `/pirates world voyages spawn near convoy|patrol|raid`. Server config
`world_simulation.materialize` (`cannon_rounds`, `guns_start_loaded`), `world_simulation.voyages` (which ship
templates each faction sails).

### Navy patrols
The navy sends patrols between its outposts, or out toward the nearest pirate island and back when an outpost stands
alone; an aggressive navy sends more. A patrol keeps a lookout of about 256 blocks. It gives chase to any player's
ship that flies the Jolly Roger, whose false colours it has seen through, or whose captain is wanted or carries a
bounty of 50 doubloons or more, whatever flag that ship flies. You'll get word when a patrol sights you. Once it
closes in, the patrol circles you at about 20 blocks while its gun crews fire. Strike your colours and its guns fall
silent: it keeps you in sight for half a minute, then sails on. Raise the Jolly Roger again and the chase is back on.
Outrun it (no contact within 64 blocks for two minutes, or more than 384 blocks between you) and it breaks off.
Patrols that kill pirates, and patrols lost at sea, stir up the bad blood between the navy and the pirates.
Operators: `/pirates world patrols`. Server config `world_simulation.navy`.

### Raids
Stay long at a navy outpost or a seafarer village and the pirates take notice: every minute a player spends there
raises the chance of a raid a little (capped), and the more bad blood between the Navy and the Pirates, the faster it
rises. When a raid comes, the settlement hears "Sails on the horizon!" and its bells ring (the fort's alarm bell; a
village has none and only hears the warning). Pirate ships (sloops, brigs or cutters) under the Jolly Roger sail in from the nearest pirate
island, guns ready; off the quay they drop anchor and put their fighters ashore, who fight the garrison and you. Kill
them all and the raiders are beaten off; if they hold the shore for five minutes they sail off having had their way.
Either way the ships leave, and the settlement is safe from raids for five days. Raiders do not loot. Operators can
force a raid with `/pirates world raid <port>` and see the chances with `/pirates world raid chance`. Server config
`world_simulation.raids`, `world_simulation.retaliation_enabled`.

### Careers
Two ladders, and you can only climb one. *Navy:* talk to a navy officer with an empty hand and enlist once the navy
trusts you (navy reputation 10, no bounty, no friends among the pirates). Killing or turning in pirates, navy quests
and a growing navy reputation promote you: Midshipman, Lieutenant, Captain, Commodore, Admiral. Firing on the navy
or a merchant while in service is desertion: you lose your rank and the navy wants you for it. You may resign at any
officer. *Infamy:* plunder fenced, captures and pirate reputation make you a Buccaneer, Dread Captain and finally
Pirate Lord; a known pirate is never taken into the navy. *Letter of marque:* not ready to serve? Buy a letter from
a navy officer (200 doubloons, navy reputation 20). Every pirate you kill under it earns prize money (5 doubloons, a
pirate captain 50) that any navy officer pays out. Attacking the navy or a merchant voids it for three days.
`/pirates career` shows where you stand. **What a rank is worth:** from Lieutenant the navy flag is yours by right: an
officer flying it is never charged with false colours for low navy reputation (a bounty still is), and navy outposts
let you dock for free. Each new rank comes with a gift: a Lieutenant receives the officer's bicorne, a saber and the
officer's outfit: the Officer's Coat, Officer's Breeches and Officer's Boots (once; a full pack drops them at your
feet). The outfit is armour that marks you as navy; you can also craft each piece (see "Coats, breeches and boots"). From Captain the harbor master's desk at a navy outpost has an Orders tab: the
navy shipyard builds you any ship the village shipwrights do, at 70 % of the price (Commodore 50 %, Admiral 40 %),
delivered to the outpost's quay. On the other side, infamy talks at the fences: a Buccaneer, Dread Captain or Pirate
Lord trades as if the pirates liked him 7, 13 or 20 points more, and from Dread Captain up pirates leave you alone
until you attack them. **Titles:** navy officers carry their rank before their name (Mid., Lt., Capt., Cdre. or
Adm.), a letter of marque makes you a Privateer, and growing infamy calls you Buccaneer, Dread Pirate and finally
Pirate Lord, in chat, in the player list and over your head unless you already belong to another team. A small box at
the top left shows your rank, your navy and pirate reputation and your letter for a few seconds when you join, when
your rank changes ("Promoted to Lieutenant", "Now Buccaneer") and after you close the career screen, then fades; pin
it, hide it or move it to another corner in the client config (`career_hud.mode`, `show_seconds`, `corner`). When you name your own ship with a name tag at the helm, your title goes in front of its name
("Capt. Black Gull"); after a promotion, rename it to show the new title. **Fighting ships:** no shipwright sells
the armed sloops of the navy and the pirates. You earn one by rank or you take one. The first time you reach Captain
in the navy, a Ship Commission comes with the rank (a full pack drops it at your feet). Hand it to a navy officer or
use it on the harbor master's desk of a navy outpost: an armed navy sloop with four guns waits at a free berth of the
outpost, assembled, yours, named with your title ("Capt. Vigilant") and flying the navy flag. Reach Dread Captain on
the pirate side and the brethren grant you a pirate sloop under the Jolly Roger the same way, at the fence's desk of a
pirate island. Each side grants one ship per player, and only to the captain named on the commission; a navy
commission is void once you leave the service. The shot locker comes empty, so buy powder and cannonballs before you
sail. If no berth is free, come back later: you keep the commission. The other road is to take one at sea: kill the
fighters of a navy or pirate sloop and hold her deck (see [Ships on the horizon](#ships-on-the-horizon)). Server
config `careers`, `careers.rewards`, `careers.ship_grants`, `careers.name_prefix`, `careers.title_on_ship`.

### Quests
Every harbor master's desk has a Quests tab with up to three offers, which the port renews when they run out after
two days. Accept up to three at once; each must be done within five days. Pirate hunts come from villages and navy
outposts, prisoner deliveries only from navy outposts, navy raids only from pirate islands (the defaults of
`quests.types.*`: villages offer deliver, kill_monster, hunt_pirates, find_treasure, hunt_captain, escort; navy
outposts hunt_pirates, turn_in, kill_monster, deliver, hunt_captain, escort, hunt_ship; pirate islands hunt_navy,
find_treasure, deliver, kill_monster, plunder_convoy, hunt_patrol). Monster hunts ask for sharks or, rarely (always
in cold waters), the kraken. A cargo run puts a contract in your Contracts tab: deliver it at the destination's desk
for a raised reward with no deposit. A treasure hunt hands you a treasure map; open the chest to finish. Completing a
quest pays doubloons and raises your reputation with the giver's side (navy, pirates or villagers). Villages and navy outposts may also send
you after the nearest pirate island's named captain (within 3000 blocks): bring him down yourself or hand him to a
navy officer in shackles for 400 doubloons on top of his bounty; if someone else gets him first, the quest fails,
and his successor doesn't count. **Quests at sea:** villages and navy outposts ask you to escort a convoy to another
port: on accepting, a merchant ship sets sail from the harbour, and you must keep within 96 blocks of her on at least
half of her course and see her make port (120 doubloons, plus 60 per 1000 blocks of the way). If she is sunk or taken,
or arrives without you, the escort fails. If no sea route to that port is known yet, the harbor master first charts
one (the quest shows "charting the route") and the convoy sails as soon as it is ready; if no route turns up within two
minutes, the escort is called off without counting against you. Pirate islands want merchant convoys plundered (take goods from a convoy's
hold while you stand aboard) or navy patrols sunk or captured; navy outposts want pirate ships sunk or captured. A
sinking counts for whoever fired the last cannonball that hit her within the last minute; a capture for whoever holds
her deck. These hunts are offered only while such ships are at sea. Holding a letter of marque, you also earn 60
doubloons of prize money on the spot for every pirate ship you sink or capture. Drop a quest in the tab or with
`/pirates quest abandon <id>`; `/pirates quest list` shows your quests. Server config `quests` (`quests.sea_quests`
for the sea quests), `careers.prize_money`.

### Pirate captains
Every pirate island has a captain: a named pirate (for example "Black-Tooth Bartholomew Crowe") who keeps to the
middle of his hut, or to the camp trail if the island has no captain's hut. He is a dangerous swordsman with 40
health, and the navy keeps a standing bounty of 300 doubloons on him, posted on every notice board. To fight him
one-on-one, sneak and use him with a sword in hand: if he accepts, his crew within 16 blocks keep out of the duel
unless you strike them. The duel ends when one of you falls, when you run more than 32 blocks away, or after five
minutes. If you hit him first he refuses: no honour, no duel. Slain, he drops his captain's hat (wear it yourself), maybe his coat, breeches and boots, a purse of doubloons
and a treasure map of his island, and you get a bounty proof to hand to a navy officer. Taken alive in shackles, the
navy pays the captain's reward of 150 plus his bounty alive. Five days after his fall a successor with a new name and
a new bounty takes his post. Server config `mobs.captain`.

A captain does not always stay home. Every two days he may put to sea (an even chance) on a pirate ship under the
Jolly Roger, out to 600 blocks along the lane toward a village or navy outpost, or into open sea, and back again;
while he is away his hut stands empty and `/pirates mob captain list` says he is at sea. He sails as the ship's lead
fighter, and his ship fires on navy and merchant ships it meets. Carry a letter of marque or a bounty proof and he
hunts you: within 192 blocks his ship circles yours and its guns take you as their target, until you get away,
strike your colours, or he loses you. He never strikes his own colours. Killing him at sea counts as on land (duel
him aboard, shoot him, or sink his ship: if it goes down with him, whoever hit it last gets his bounty proof), and
his ship is yours to capture once he and his fighters are dead. Shackled aboard, he is your prisoner and his ship
sails on without him. Otherwise he comes home to his post when his voyage ends. Server config
`world_simulation.captain`.

### Pirate islands
Pirate camps sit on beaches, rarer than villages, with a jetty (two berths), tents, a tavern hut, a captain's hut and
a fence's shack under the Jolly Roger. Pirates hang about the camp day and night and attack strangers. The fence's
desk opens a market that buys plunder and rum dear and sells little. Somewhere under two crossed logs a chest lies
buried two blocks deep: dig at the cross for doubloons, rum, provisions and, with luck, a pistol. Server config
`world.structures.pirate_island`.

### Wrecks
Sunken ships lie on the ocean floor of every ocean: a broken sloop, a scattered cargo field, a mast stump with its
yard, or the stern of a larger ship. Each has a chest of ship's stores (doubloons, rum, salted fish, rope, nails,
lead shot, now and then a cutlass, rarely kraken ink). Tall wrecks only lie in deep water; in shallow seas you find
cargo fields. Bring water breathing or night vision. `/locate structure pirates_n_ships:wreck` finds the nearest.
The sea chest in the sloop's hold is empty. Server config `world.structures.wreck.enabled`, `frequency`.

### Treasure maps
Fences on pirate islands sell blank treasure maps (60 doubloons), and wreck chests hold one now and then. Use a
blank map and it marks the nearest pirate island's buried treasure that nobody has found yet (within about 2000
blocks); otherwise it stays blank. While you hold the map, it shows the island in chart style with a red X and
tells you the way: "NW, 340 blocks". At the X, dig about two blocks into the sand and open the chest. The treasure
is found: every map of it turns grey and keeps as a souvenir, and the next blank map leads to another treasure.
Operators: `/pirates world treasure give [port]`. Server config `world.treasure_maps`, `cargo_trade.treasure_map_price`.

### Waves
The sea follows the weather: a low swell or a light chop in fair weather, rough in rain, a storm in thunder, changing
over about a minute. A fair-weather chop lifts the water about half a block, rain about a block, and in a thunderstorm
the biggest crests stand two blocks and more above the still sea. Ships roll, pitch and rise with the waves (big ships far less than small boats). The sea is not one
even swell: waves of different lengths run a little across each other, so the rhythm is irregular, and they come in
sets, a run of bigger waves for half a minute and then a calmer spell. On a crest the bow lifts and the whole hull rides
up, in a trough it sinks back. In rough seas the bow
throws spray, and any open hatch or low rim close to the waterline lets water in at the crests, so close your hatches
and keep a pump ready before a storm. `/pirates waves` shows the sea; operators can hold a state with `/pirates waves
set storm` and release it with `/pirates waves clear`. The camera can roll with the ship (client setting
`wave_effects.camera_sway`, off by default). Faint foam streaks lie on the water around you, stretched along the
direction the waves run and gathered on the crests: none in a calm sea, a few in a moderate one, about twice as many in
a storm, and none inside a dry hull (client setting `wave_effects.foam`). A moving ship leaves a wake: a bow wave of foam
spreading out from the stem in a narrow V, a foam trail behind the stern that widens and fades over about 8 seconds and
stays where the water is (a turning ship leaves a curved wake), and at speed a thin line of foam along the waterline;
the faster the ship, the denser and brighter, nothing below 1 block per second or at anchor (client settings
`wave_effects.wake`, `wake_density`, `wake_life_ticks`, `wake_min_speed`, `wake_full_speed`, `wake_spread_degrees`,
`wake_radius`). Server config `waves`.

The sea itself moves: around you the water surface rises into crests and sinks into troughs with the same waves that
rock the ships, smooth near you and coarser toward the horizon, flat at the beach where the water is shallow, and never
inside a dry hull. The foam rides on it. Swimming, collisions and the ships' buoyancy still use the flat sea level, so a
crest can wash over your feet without lifting you. Boats ride the swell too: on the open sea a boat climbs the crests,
sinks into the troughs and leans with the slope, and items thrown into the sea bob with it, while in lakes, rivers,
shallow water and inside a hull they float as before (server config `waves.boats`, `waves.floating_items`, client
setting `wave_effects.boat_tilt_degrees`). You can see it from under water too.
Client settings `wave_effects.surface` (on by default), `surface_near_radius`, `surface_mid_radius`, `surface_far_cell`,
`surface_full_depth` and `surface_underside`. With a mod that replaces Minecraft's chunk renderer (Sodium, Embeddium,
Iris, Oculus, VulkanMod) the surface turns itself off and the water stays flat as before; the waves still rock the
ships.

Posts, pier piles, wrecks, buoys and lily pads standing alone in the sea don't flatten the waves: in a trough the post
stands out of the water, in a crest the water climbs its sides (client setting `wave_effects.obstacle_ring`, 2: groups of
blocks up to five wide count; 0 treats every block as shore). At a beach the crests wash up to three blocks up the
sand and drain back in the troughs, leaving a darker wet band that dries in about three seconds (`shore_runup_blocks`,
`shore_runup_strength`, `runup_rise`, `wet_fade_ticks`; part of the moving surface, so off where it is off). In
calm and moderate seas a thin line of foam laps up the waterline and back; in rough and stormy seas the bigger crests
break with foam and spray and throw water up quay walls and cliffs (`shore_break`, `shore_break_min_height`,
`shore_break_density`). You hear the shore from up to 48 blocks: lapping waves in calm and moderate seas, surf and now
and then a breaking wave in rough and stormy ones, from the nearest stretches of waterline and silent with your head
under water, the lapping always clearly louder than the gulls at the waterline (`shore_sounds`, `shore_sound_volume`, `shore_sound_points`; the surf and breaking-wave recordings are
still to come, so a rough shore is quiet for now).

### Sea hazards
In a thunderstorm at sea a waterspout can form 48 to 96 blocks from you: a turning column of spray up to 24 blocks
high with a low roar. Within 8 blocks of it you, your boat, loose items and light ships are pulled toward it and
lifted; inside it the wind tears at set sails and drops them a step every few seconds (full to half, half to
furled). Steer clear, or furl first. In the deep ocean, at any time, a whirlpool can appear: a slowly drifting ring
of foam around a dark centre that pulls everything within 12 blocks inward and around. Close to its centre it drags
boats and swimmers under, and a ship caught at its centre is slowly turned. Big ships barely notice either hazard.
Operators: `/pirates hazard spawn <waterspout|whirlpool> [x y z]`, `/pirates hazard clear [radius]`; everything is
in the server config under `hazards`, the particles under the client's `hazard_visuals`.

### Chart
Every captain keeps their own chart. As you sail, the coasts within about 96 blocks are drawn in automatically:
ink coastlines, hatched shallows, sandy beaches, and the open sea, where the odd sea serpent lurks. Craft a
Chart (paper, leather, a feather) and use it to open your map. Drag to pan, scroll to zoom, and right-click to
place a marker (X, anchor, skull, port or danger) with a name; click a marker to rename or delete it. There is no
limit on markers (`chart.max_markers` 0; a number brings a cap back; an old config file keeps its old 64 until you
change or delete that line). The **Markers (n)** button in the bottom-right corner opens a list of your markers,
nearest first, each with its compass point and distance ("NW, 340 blocks"); click one and the chart centres on it
and rings it for a moment; the wheel scrolls the list, Esc or the button closes it. Map boards have the same button
when you draw on them. The wheel zooms out three steps further than before (`chart.max_zoom_out` 3: at the default
4-block cells the widest view is 32 blocks per pixel, about 13,000 blocks across); far out the coasts are drawn
coarser, the most common kind of ground per pixel, with the coast still inked. You are a small compass needle whose
red tip points where you face. The ship you stand on is drawn as a ship pointing along its bow, and your own ships
lying anywhere loaded are drawn in navy blue (`chart.show_ships`). **The chart never shows other players or their
ships** (multiplayer: nobody can find you with a chart), nor the convoys and patrols of the world simulation. Ports
are on every chart from the start (village, navy outpost, pirate island, each with its own icon and its name, or its
id while ports have no names; `chart.ports_always_known`, false: only once you came near). Wrecks and the mod's other
structures go on your chart for good once you have been within `chart.structure_reveal_distance` (96) blocks of
them; vanilla structures never do (`chart.show_structures` turns all of this off). Hover over an icon for its legend.
The M key opens the chart while you hold one in either hand; only if the server turns on `chart.open_without_item`
(off by default) does it open without one. Only the overworld's seas are charted.

The land on the chart is drawn in parchment inks, as on a pirate's chart, but a place where people built something
shows in colour (CHART5): a cell counts as built when at least two of the columns read in it (`chart.built_columns`,
2) have a man-made block on top: planks, slabs, stairs, fences and doors of wood, wool, bricks and stone bricks,
cobblestone and walls, smooth stone, terracotta and concrete, glass, paths, lanterns, campfires, barrels, chests,
crafting tables, furnaces, bookshelves, beds, hay bales, scaffolding and every block of this mod. Logs and leaves
(a forest stays natural), stone, sand, dirt and grass are never built. Built cells take vanilla's map colour for
what was built, softened onto the parchment, so roofs, paths and decks show while forests, plains and mountains stay
minimal ink. The sea keeps the chart's blue wash and the coasts their ink line. `chart.style` picks the look: `INK`
(the default) as described, `COLOURED` paints all land in the colours of the blocks (CHART4), `PLAIN` is ink only. The
server tells every client its style, so a change shows the next time the chart is opened. Ground charted before this
version has no built marks yet and stays in ink until you sail past it again. Map tiles and boards always draw in ink.
`chart.colour_columns` (4) sets how many columns per cell side are read for the colour (fewer is cheaper on a busy
server). While you read the chart you hold it unrolled in both hands; it unrolls and rolls up smoothly over half a
second, and other players see it too (`chart.held_open`). Names on the chart and on map tiles are written in dark ink
with a cream outline over light ground and in cream ink with a dark outline over dark ground, so they read without
hovering; `chart_visuals.label_halo` (true) turns the outline off.

## 4. Crew

A **crew member** is a simple NPC. Hire one at a harbor desk (see "Hiring crew" below) or spawn one with
`/pirates crew spawn`.

**Stations** are blocks a crew member can man. The sail winch, helm, cannon, swivel gun, bilge pump, capstan and
crow's nest are stations. A crew member at a station stands on
an invisible seat that travels with the ship, so it stays at its post while the ship moves.

Crew **walk** to their place: a sailor on deck who is sent to a station, to a meal or to a hammock walks across the
deck (even while the ship sails) and takes the place when he gets there; the station starts its work only once he has
arrived. A place he cannot reach (behind a wall, up the mast to the crow's nest) or has not reached after 10 seconds
puts him there anyway, as does an order to a sailor who is not on that ship. On the way he steps round crew, villagers
and players in his path, keeping to his right; where there is no room past a seated hand or a player he waits a
moment, and two sailors meeting in a narrow gangway let the one back off until the other has passed. Server config
`crew.walk` (`enabled` off: crew take their place at once; `avoids_crew` off: they walk straight into people;
`wait_ticks`: how long they wait before looking again).

Idle crew **lean on the rail**: a sailor with no order, no station, no meal and no hammock looks for a railing within 6
blocks on his ship, walks to it, steps up to the rail, turns to face the sea and leans on it, forearms on the top rail,
looking out and now and then turning his head, for 30 to 90 seconds; then he strolls again for at least 30 seconds.
At most three lean at once per ship, never in neighbouring blocks, and never in the rail blocks beside the helm or
another station, nor where something stands on the rail. Any order, the meal call or nightfall ends it at once. Server
config `crew.rail_lean` (`enabled`, `radius`, `min_seconds`, `max_seconds`, `leaners`, `pause_seconds`).

The **captain's whistle** (creative tab) gives orders:
- Use it on a crew member, then on a station: the crew member takes that station.
- Use it on an assigned crew member: it is released.
- Use it in the air: opens the order wheel with twelve orders: Hoist sails, Reef sails, Furl sails, Man the pumps,
  Fire!, Load!, Fire at will, Gun ports, the anchor, Row, Board!, Release crew. The anchor is one toggle: it reads "Drop anchor" while the
  anchor is stowed or coming up and "Raise anchor" while it runs out or holds (the label follows the ship status your
  HUD shows; the server decides from the anchor's state when the order arrives). Row is a toggle too: it reads Ship oars
  while the ship rows (see [Oars](#oars)). So is "Board!": it reads "Back aboard" while your boarders are across (see
  [Boarding: the crew go across](#boarding-the-crew-go-across)). Point at one and click, or hold the
  use key, aim and release. The order goes to the crew on the ship you stand on whose station takes it; unmanned stations
  become open jobs (see [Orders, not assignments](#orders-not-assignments)). Esc closes the wheel.

The [ship screen](#ship-screen) at the helm (sneak-use with an empty hand) gives the same orders, assigns and releases
hands and shows every hand's morale, station and order at a glance.

A crew member answers in chat ("Aye, hoisting the sails!") and then works: each trim step takes 2 seconds, and the
sails change when the work is done. A player can still use the winch directly.

A crew member is released when its station is broken, its ship is disassembled or removed, or it dies.

**Crew and monsters.** By default monsters leave the mod's people alone, so a village is not emptied night after night
(its watch deals with the monsters that come anyway). With `mobs.monsters_attack_npcs` on, zombies, husks, drowned,
zombie villagers, illagers and ravagers hunt crew members, sailors, villagers and harbor masters just as they hunt
vanilla villagers. Aboard a ship only a monster that is on the same ship does: a drowned in
the sea or a zombie on the quay leaves the people on deck alone, so a crew asleep in its hammocks at sea or alongside a
quay is safe as long as nothing climbs aboard. A crew member with a weapon in hand (a cutlass, a sword, an axe or a
trident) fights a monster that hunts or hits him; one without runs from it. Hands at a station stay at their post, and
a monster's blow gets a sleeper out of his hammock (the night still counts as one in the hammock). A crew member killed
by a monster is gone like any other: his station is freed and you hire a new hand. Skeletons, spiders and creepers go
for players only, as with villagers. Server config `mobs`: `monsters_attack_npcs`, `crew_fight_monsters`,
`crew_defence_range`.

---

The crew member is animated (idle, walking, working at a station, sitting in a boat) through GeckoLib, a required
mod on both sides; it is a Blockbench-made sailor (striped shirt, red bandana, neckerchief, belt and knife, bare feet) with idle, walking, hauling and sitting animations.

### Hiring crew
Every harbor desk has a **Crew** tab. Each day a port has a few people looking for a berth: sailors at seafarer
villages, pirates at pirate islands, navy ratings at navy outposts. Each asks a one-time fee (10, 20 or 15 doubloons)
and then the daily wage. Villagers won't sign on with someone they refuse to trade with. Pirates sign on only with a
friend of the pirates or a captain of some infamy (Buccaneer and up); each is a deckhand, cutthroat, pistoleer,
musketeer or bosun and keeps that look and its blade aboard (dismissed, it is a pirate of that kind again). Navy ratings sign on only with an enlisted
officer. Before you hire, moor your own ship at the port: the recruit walks straight aboard and waits on the deck
nearest the desk. Every crew member needs a free hammock, so hang more hammocks to take on more hands. To let someone
go, sneak and use your captain's whistle on them: they leave your service as an ordinary sailor. Only you or whoever
hired them can do that, or anyone at all if the ship has no owner. Operators: `/pirates crew hire <sailor|pirate|navy>`
and `/pirates crew dismiss`. Server config `crew.hiring`.

The people of a seafarer village can be hired too: sneak and use one twice (the first names the fee, the sailor's),
and they go aboard in their own outfit, a fishwife or an innkeeper among your hands ([Village people](#village-people)).

### Crow's nest
A barrel of spruce staves with iron hoops for the top of a mast. Place it on a log, a fence, a wall or any block with
a solid top; it breaks and drops when the block under it goes. It is one block, but the barrel is a block and a half
across and stands chest high, so whoever is in it is plainly up in the nest. Only its floor is solid: climb a ladder up
the mast and step in over the rim (sneak to stay put). A flagpole placed on the nest rises from its middle and flies the
flag above it (see [Flags](#5-flags)).

Whoever is in the nest keeps the lookout. Put a crew member up there with the Captain's Whistle (use it on the crew
member, then on the nest): he takes his post inside the barrel and keeps watch until you release him. Or stand in it
yourself. Every 3 seconds the lookout scans 160 blocks round the ship and calls what is new to everyone aboard and in
the nest:
- **ships**, by the flag they fly: a merchant, a navy ship, a pirate ship, a wreck, or a sail when no flag flies;
- **land**: the nearest coast (one call per stretch of coast);
- **sharks** and **the kraken**.

A call is one short line over the hotbar (at most 40 characters): "Sail two points to starboard, 140 blocks", "Land
ahead, 300 blocks", "Pirate ship aft to port, 160 blocks". With it a small hand bell rings from the nest (higher and
softer than the Ship's Bell), and the ship panel's compass rose shows a small diamond on its rim at the sighting's
bearing, white for land, red for a pirate ship, blue for a navy ship and grey for anything else; it fades out after
30 seconds. Several calls at once follow each other on the hotbar line. Nothing goes to chat.

Bearings are named from the bow: ahead, "n points to starboard (or port)" (32 points round the horizon), abeam, "on the
starboard (or port) quarter" abaft the beam, astern; when a line would be too long it names only the side ("to
starboard", "aft to port"). A ship the lookout knows by sight is called by her name. Each ship, shark or coast is called
once, then again once it has come 64 blocks closer than at its last call or 2 minutes after it; the lookout remembers it
for 5 minutes after he last saw it. Only loaded chunks are watched. Recipe: planks, rope, planks over two iron nuggets,
over three planks. Server config `lookout`: `enabled`, `announce` (off: the watch is silent), `range`,
`scan_interval_ticks`, `memory_ticks`, `recall_blocks`, `recall_seconds`, `mark_seconds`, and the land rays
(`land_directions`, `land_step`, `land_min_distance`, `land_region`).

### Pirates, sailors and the navy
Pirates (dark coat, bandana, eyepatch, cutlass) attack players and the navy on sight. They fight with the same
swordplay as you: watch for the raised arm before a slash or the drawn-back arm before a thrust, and parry just
before the blow lands to stagger them and riposte. Beware: a pirate sometimes feints, stopping a swing to bait an
early parry and striking while your guard is spent. Navy soldiers (blue coat, white cross belts, tricorn) carry muskets:
they leave you alone unless you are wanted, then keep their distance, aim for a second and fire, and shove you back if
you get close. Officers (gold trim, bicorne) are skilled saber duelists. Pirates and navy fight each other on sight.
Most sailors never fight and run from danger: from monsters, which hunt them as they hunt villagers, and from pirates.
Some carry a cutlass or a musket (a quarter of them; every fighter of a merchant ship): an **armed sailor** never
attacks anyone unprovoked, whatever your bounty or flag, but it stands its ground and takes on whoever hits it, whoever
hurts a sailor, villager, harbor master or crew member near it, and the zombies and illagers that hunt people; with a
musket it keeps its distance, aims and fires like a navy soldier. Sailors come in four looks (a striped shirt and
knitted cap; a red-haired, freckled lad; an old grey-bearded hand in a brown coat; a woman with a kerchief and a dark
braid). In a port, sneak and use a sailor twice to hire it (the first names the fee, as with villagers): it comes
aboard in its own look with its weapon in hand, and dismissed again it is the same sailor. `/pirates mob spawn sailor
<unarmed|cutlass|musket> [look]` spawns one. Server config `mobs.sailors`: `arms_enabled` (off: every sailor unarmed
and running, as before), `armed_fraction`, `musket_share`, `looks_enabled`, `skill`, `infinite_ammo`, `defend_range`,
`defend_players`, `hire_confirm_ticks`; a merchant's fighters by `world_simulation.materialize.merchant_*_weight`.
Pirates and navy are no prey to monsters, but fight back when one hits them. Hitting or killing navy is a crime;
killing pirates is not. Pirates drop
doubloons and sometimes a cutlass; navy drop lead shot and gunpowder. Operators spawn them with `/pirates mob spawn <pirate|sailor|navy_soldier|navy_officer>
[count]` or with spawn eggs, and `/pirates mob debug on` traces what nearby duelists decide (it also shows the
difficulty: on peaceful they ignore players, and vanilla zeroes all mob damage to players there, so set
`/difficulty normal` to fight); natural spawning comes with the world structures. Everything is in the `mobs` server
config.

Pirates come in five kinds, each with its own look. **Deckhands** (green headscarf, blue jacket) are the weakest
fencers and have the least health. **Cutthroats** (bandana and eyepatch) are the cutlass pirates described above.
**Pistoleers** (a woman in a tricorne and a wine-red coat) fire a pistol shot when you are 3 to 10 blocks away, then come
at you with the cutlass; they reload once, so expect a second shot if you back off. **Musketeers** (blue bandana,
beard, leather coat) fight like navy soldiers: they keep their distance, aim and fire, and shove you back when you get
close. **Bosuns** (tricorne with a gold edge, grey beard, an iron hook for a left hand) wield a saber, fence better than a
cutthroat and take more hits to bring down. A musketeer may drop its musket, a pistoleer its pistol and a bosun its
saber. The kind is chosen when the pirate spawns, on islands, aboard pirate ships and from eggs. Operators pick one with
`/pirates mob spawn pirate <deckhand|cutthroat|pistoleer|musketeer|bosun> [count]`. The weights, health, skills, pistol
range and drop chances are under `mobs.pirate.kinds`, and `enabled = false` makes every pirate a cutthroat.

### The kraken
The kraken lurks in the deep ocean and rises beside ships within 32 blocks, more often at night and in storms. Its
tentacles grip the hull near the waterline and drag the ship down, beat masts to splinters and sweep the deck;
swimmers are pulled under. Crew on deck are swept overboard and grabbed like you are (`mobs.kraken_takes_crew`). Its eyes are its weak spots (triple damage); 40 damage on a tentacle cuts it and it lets go
until it grows back. Below 30 % health it sinks away. Drops a Kraken Beak and Kraken Ink. Switch it off with
`hazards.kraken.enabled`; tune it under `mobs.kraken`. Operators: `/pirates mob spawn kraken`.

Krakens also appear in regular oceans where the water is at least 20 blocks deep (`min_water_depth`), at 0.3 of the
deep-ocean chance (`hazards.kraken.ocean_chance_factor`; off with `ocean_spawns = false`), so routes that never cross the
deep ocean can still meet one.

**The elder kraken** is a rarer, much larger kraken (2.2 times the size): dark and barnacled, scarred, with a spined
crown, a torn fin and glowing eyes and crown spots. It has 900 health and armour 12, reaches twice as far, grips with up
to six arms at twice the force (on ships up to 2.5 times the hazards' mass cap, so a brig feels it), breaks masts twice
as often, swipes twice as hard, fights twice as long and sinks away only below 20 %. It appears only where the water is
at least 30 blocks deep (`hazards.kraken.elder_min_water_depth`), at `hazards.kraken.elder_chance_per_day` (0.005, a
tenth of the kraken's; the same night and storm multipliers; rolled before the kraken's), never within 600 blocks of
another kraken (`elder_min_separation`). The lookout calls it "A great kraken". It drops two or three beaks, 6 to 12 ink
and an Elder Kraken Eye, a trophy for now (a hidden advancement). Its numbers are under `mobs.kraken.elder` (`scale`,
`health`, `armour`, `reach_factor`, `grip_factor`, `mass_cap_factor`, `max_grips`, `mast_strike_factor`,
`swipe_damage_factor`, `attack_duration_factor`, `retreat_health_fraction`). Operators: `/pirates mob spawn kraken
elder`, or the Elder Kraken Spawn Egg.

### Sharks
Sharks roam every ocean, cruising a few blocks under the surface. A shark that spots you swimming circles you
before it charges and bites. Wounded swimmers drive it into a blood frenzy, and then it charges straight in. Stay
on deck or in a boat and it leaves you alone; climb out of the water and it loses you at once. A crew member, sailor,
pirate or soldier who goes overboard is prey as well (`mobs.sharks_attack_npcs`). If it can't land a
bite for a while, it gives up. Sharks fight back when hurt. Drops: sometimes a cod, rarely a prismarine shard. Server
config `mobs.shark.*`, including `enabled`, `peaceful` and the spawn weight, which takes effect at the next server
start. Operators: `/pirates mob spawn shark` or the spawn egg.

### Seagulls
By day flocks of 3 to 8 gulls gather over the water of a port, around a ship at sea and over a wreck, circling 8 to
20 blocks up, gliding with a flap now and then; about one in five is a brown-speckled young bird. They land on pier
piles, bollards, lamp posts, roofs and the beach for 10 to 60 seconds, follow a ship out to sea for a while
(`follow_ship_blocks`, 400) and sit on its mastheads, yards and crow's nest while it lies still (not under sail), dive
for fish thrown into the water and now and then float on the sea, where a shark may take them. Come within 3 blocks
or shoot at them and they fly off. At dusk they fly to a perch and fall silent; in a storm they sit it out or leave.
Each cry comes from a gull, and with three or more of them around you a soft murmur of the flock plays; with no gulls
near, there is no gull sound. A killed gull sometimes drops a feather. Server config `mobs.seagulls.*` (`enabled`,
`spawn_chance_per_minute`, `max_per_anchor`, `max_near_player`, `follow_ship_blocks`, `feather_chance`,
`call_interval_seconds`). Operators: `/pirates mob spawn seagull` or the spawn egg.

## 5. Flags

The **flagpole** flies a flag that shows a ship's allegiance.

The flag cloth is one block high and one and a half blocks long and hangs downwind from the top of the pole, so a
pole needs free space downwind.

**Tall poles.** Stack flagpoles on each other to build one tall pole, up to 6 blocks (server config
`flags.max_pole_height`; a taller pole is refused). The top block flies the flag: the pole shows its iron cleat at the
foot and its gilded finial at the top. You can use any block of the pole, the flag is always worked at the top.
Placing another flagpole on a pole that flies a flag takes the flag up with it, nothing drops; breaking the top block
drops the flag, breaking a block in the middle splits the pole in two (the upper part keeps the flag). With
`flags.stacked_poles` off every block is a pole of its own.

**Flag pedestal.** A squat plinth carved from a log, banded with iron, with a socket on top. Place it on any block with
a solid top (it pops off when that block goes) and put a flagpole on it: the pole stands in the socket and the pedestal
becomes its foot, with the cleat and the halyard belayed on it, while the pole blocks above stay bare. Using the
pedestal works the pole like using the pole itself. The pedestal does not count towards the pole's height. Breaking the
pedestal brings the whole pole down with its flag. One log over a wooden slab makes two pedestals. It can stand under
water like every small block.

**A pole on the crow's nest.** Place a flagpole on top of a crow's nest and it rises from the middle of the barrel: the
nest shows the pole's foot with its iron collar and the cleat inside the barrel, and the flag flies from the top of the
pole above the nest. Give the pole at least two blocks so the cloth clears the barrel's rim. The lowest pole block lets
you and the lookout stand in the nest as before (it does not push anyone out), the lookout keeps watch and calls as
usual, and breaking the nest brings the pole down.

**The flag runs along the pole.** While you hoist or raise a flag it climbs from the foot of the pole to the top, and
while you strike or take it down it runs down again, over the 3 seconds the work takes. Client config
`flag_visuals.hoist_animation` turns this off (the flag then appears and vanishes at once).

| Flag | Meaning for the law rules |
|---|---|
| none or Merchant Flag | Neutral to everyone. |
| Navy Flag | Navy and merchants friendly, pirates hostile. A false flag if the captain has a bounty or too little navy standing. |
| Jolly Roger | Pirates friendly, navy hostile, merchants may surrender. Being seen under it is a crime. |
| any vanilla banner | A custom flag: neutral. The cloth shows the banner's colour and patterns. |
| a faction flag crafted with a banner | The same faction flag with the banner as its field (see below). |

At the pole:
- **Use it with a flag item:** hoists that flag after 3 seconds and gives back the old one.
- **Use it with an empty hand:** strikes the colors (the flag is lowered but kept), or raises them again.
- **Sneak-use with an empty hand:** takes the flag down.
- Breaking the pole drops the flag.

**What the flag does.** The flag your ship flies is the highest flag on its poles. Under the Jolly Roger the navy attacks
everyone aboard on sight and charges you for being seen; pirates leave you alone. A navy flag lets you pass the navy,
unless you are a suspect or worse: then every navy soldier within range may see through your colours. If one does, you
are charged heavily and the navy hunts your ship for five minutes, whatever you fly. A navy ship with a manned
crow's nest sees your flag half again as far off and sees through it half again as fast. Striking your colours surrenders:
navy and pirates stop attacking. Firing on a ship that struck its colours, or on one flying a merchant flag or banner,
is a crime; if your crew fires, the charge goes to you as the ship's owner. Server config `law.flags`, `flags_brig`
(false-colours detection, crow's nest observers, surrender).

The flag streams downwind at the exact wind angle. The world reacts to it as described above: navy soldiers, outposts
and patrols read it (see [Navy patrols](#navy-patrols)), your gun crews pick their targets by it (see
[Fire at will](#fire-at-will)), and the NPC ships on the sea lanes fly their own.

---

Hoist any banner on a flagpole to fly a custom flag: the cloth takes the banner's base colour and shows every pattern
of the banner, as if the banner were hung sideways from the pole (its top edge at the pole, its length along the
cloth); the back of the flag shows the design mirrored, like a real flag. Client config `flag_visuals.banner_upright`
stands the design upright instead (its top at the top of the cloth, stretched to the cloth's length).

**Custom faction flags.** Put a Jolly Roger, navy flag or merchant flag in a crafting grid together with any banner:
you get the same flag back with the banner as its **field**, and the banner is used up. The flag keeps its device
(the skull and bones, the navy cross, the merchant stripe) drawn over the banner's base colour and patterns, on the
pole on both faces and while it is hoisted; the item takes the banner's colour and its tooltip lists the field's
colour and patterns, like a shield's. It is still the same flag for everyone: a red Jolly Roger is a Jolly Roger to
the navy, the pirates and the law. Striking and taking it down give it back with its field. Craft it again with
another banner to change the field, or alone to get the plain flag back. Server config `flags.custom_faction_flags`
(off: the recipe is refused).

## 6. Provisions

### Pantry
The doors face you when you place it.
A container with 27 slots that opens like a chest. It is the ship's food store.
- Anything edible counts as food, weighted by its nutrition. One crew member needs 6 nutrition per day (about one
  loaf of bread and a bit).
- **Fresh food spoils** after 5 days in the pantry and turns into rotten flesh. Preserved food never spoils: hardtack,
  salted fish, salt pork, bread, cookies, dried kelp, honey bottles, golden carrots and golden apples.
- Sneak-use it with both hands empty to read what it holds: food, water and rum, and what spoils next.
- **Hoppers** can only put provisions in, and can only take out what is not a provision (empty bottles, bowls, rotten
  flesh). So a hopper below works as a waste chute.

### Water barrel
The water in a placed barrel takes the colour of the water around it (blue at sea, murky in a swamp); the item
shows plain blue water.
Holds up to 16 rations of fresh water. One crew member drinks one ration per day.
- A water bucket adds 3 rations, a water bottle 1. An empty bucket takes 3 out, a glass bottle 1.
- Rain slowly refills a barrel under the open sky.
- The top shows the fill level. A broken barrel keeps its water in the item.

### What the rules do
Every dawn each ship with crew aboard eats and drinks one day from its pantries and water barrels (see
[Upkeep](#upkeep)). `/pirates provisions` runs the same rules on a pantry for testing:
- A crew eats perishable food first, the food closest to spoiling before the rest.
- Hungry crew lose morale and work at 75% speed. Thirsty crew lose morale faster and work at 50%. The work speed is set
  at dawn and holds until the next one. After 3 days of hunger or 1 day of thirst in a row the whole crew deserts at
  the next dawn, whatever its morale (`provisions.hunger_desertion_days`, `thirst_desertion_days`; off with
  `crew.desertion.enabled`).
- **Rum:** a ration raises morale. With rum for 10 days of the ration or more in the pantries the crew drinks a double
  ration and works at 60% speed until 6000 ticks after the binge ends (`provisions.rum_binge_days`,
  `rum_binge_rations`, `drunk_work_speed`, `drunk_duration_ticks`).
- **Scurvy** sets in after 8 days without fresh food or fruit (apple, melon, berries, lime) and is cured by eating some.

---

### Cold water and swimming
Swimming or wading in frozen or cold oceans and frozen rivers fills the freezing meter like powder snow: after
about 7 seconds you are frozen and take damage every 2 seconds. You are safe in a boat, on a ship's deck or inside
a dry hull, in any piece of leather armour, or after a bottle of rum ("Warm", 2 minutes). Swimming makes you hungry
half again as fast as in vanilla. Server config `survival`.

### Sea chest
Craft it from three leather over iron, chest, iron. It holds 54 stacks and keeps them when broken, carried or
floated. Use it in the air to carry it on your back: you can't jump, sprint or swim, you walk slower, and in water
it drags you under. Place it on water to float it; it drifts with the wind and the current. Use it to open,
sneak-use to pick it up, or hit it to knock it loose as an item. On a ship's deck it is placed as a block. Server
config `sea_chest`.

### Paddling a sea chest
Craft a paddle from two planks and a stick (planks up the right side, the stick bottom left). Use it on a floating
sea chest, from the water or the shore, to sit on the lid. With the paddle in either hand, forward and back paddle
it (about 1.5 blocks a second, half that backwards) and left and right turn it; it still drifts with the wind and
the current, and without the paddle in hand it only drifts. One rider at a time. Paddling makes you hungry like
swimming, and in cold water your legs hang in it, so you freeze as if swimming. Sneak to get off. You can't open
the chest while sitting on it: get off first, then use it. Server config `sea_chest` (`paddle_enabled`,
`paddle_speed`, `paddle_turn_degrees`, `paddle_hunger_factor`).

## 7. Cargo and trade

### Cargo crate and cargo barrel
Containers with slots like a small chest's. Use one to open its screen (parchment in a wooden frame, titled with the
block's name) and move stacks in and out as in a chest; shift-click works. Under the slots the screen shows the
cargo's weight against a full container's (`Weight: 64 of 576`; nine stacks of heavy cargo fill it). When the slot
count is no multiple of nine, the rest of the last row is boarded up with a closed hatch.

| | Holds |
|---|---|
| Cargo Crate | 9 slots (server config `cargo_trade.containers.crate_slots`, 1 to 27) |
| Cargo Barrel | 9 slots (`barrel_slots`, 1 to 27) |

- Any item fits, plundered goods beside clean ones (each keeps its mark; a market sells plunder only as plunder).
  `cargo_trade.containers.accepts` = `TRADE_GOODS_ONLY` limits the slots to trade goods.
- A container never holds more than a vanilla chest of the same size: nine slots of sugar are 576 sugar.
- Breaking one spills its contents like a chest; the crate or barrel itself drops empty.
- Hoppers fill and empty it, other mods' pipes connect to it and to the pantry, and a comparator reads how full it is.
- **Older worlds:** a crate or barrel that held up to 2,048 items of one kind in bulk keeps every item. What fits fills
  its slots; the rest waits out of sight and moves into the slots as you empty them, and it all drops if you break the
  crate. An old filled crate item unpacks the same way when placed, and cannot be put into another crate.

### Doubloons
The gold doubloon is the currency. It has no recipe: it comes from trade, contracts and quests, bounties and
turn-ins at navy officers, slain pirates and pirate captains, wreck chests and buried treasure. `/pirates trade coins`
shows how many you carry (it gives none; in creative take them from the creative tab).

### Trade goods
Twelve goods have a base price and a weight. They are data-driven (see [Datapacks](#14-datapacks)).

| Good | Item | Base price | Comes from |
|---|---|---|---|
| Sugar | sugar | 2 | tropical ports |
| Fish | cod | 1.5 | temperate and cold ports |
| Timber | oak log | 1 | temperate and cold ports |
| Iron | iron ingot | 6 | cold and arid ports |
| Grain | wheat | 1 | temperate ports |
| Hides | leather | 3 | arid and temperate ports |
| Cocoa | cocoa beans | 4 | tropical ports |
| Gunpowder | gunpowder | 8 | navy outposts |
| Tobacco | tobacco | 5 | tropical and arid ports |
| Spices | spices | 12 | tropical ports |
| Cloth | cloth | 6 | temperate ports |
| Rum | rum | 4 | tropical ports |

### Markets
Every port in the world has a market: each [seafarer village](#seafarer-villages), [navy outpost](#navy-outposts)
and [pirate island](#pirate-islands) registers one when it generates, run from its harbor master's desk. For testing,
`/pirates trade port <name> <kind> <climate>` creates a port anywhere (kinds `seafarer_village`, `navy_outpost`,
`pirate_island`; climates `tropical`, `temperate`, `arid`, `cold`).
- **Port names.** Every generated port has a proper name of its own, drawn from the world seed when it registers:
  villages read like "Port Marlow", "Saltmarsh Quay", "Falmouth" or "St. Brendan's", navy outposts "Fort Anson",
  "Fort St. Anne" or "Gullsend Battery", pirate islands "Bone Cay", "Dead Man's Reach" or "Kidd's Folly". No two ports
  of a world share a name. The harbor master's greeting, the desk's title, contracts, quests, harbor dues, desertions
  and the voyage and lane replies all use it; a world from before names existed gets them on its first load. With
  `world.ports.names` off you see the readable id instead ("Village 1192 1530"). Ports made with `/pirates trade port`
  have no registry entry and keep their readable id.
- A port **produces** some goods (cheap there) and **demands** others (expensive there), depending on its kind and
  climate.
- **Buying raises the price, selling lowers it.** Prices drift back by about 30% of the gap per day.
- Buying and selling in the same port always loses money. Carrying goods from a port that produces them to one that
  demands them pays, but less with every stack.
- You can trade from your inventory or from a cargo container next to you.
- **Village stalls** (LIFE1). In a seafarer village the vendors and the shipwright keep stalls: the fish market
  (cod, salted fish), the market square's provisions stall (salt pork, hardtack, rum) and chandler (rope, cloth,
  nails), and the shipwright (hull patches; his toolkit is sold, never bought back). Talking to the vendor opens the
  market screen with his wares only. A ware that is one of the port's trade goods (fish, rum, cloth) goes through the
  port's market with its live price; every other ware has a fixed price (salt pork 4, hardtack 3, salted fish 3, rope 3,
  nails 2, hull patch 12, toolkit 40 doubloons, times `mobs.villagers.vendor_price_scale`), and the vendor buys it
  back for half (`vendor_buyback`). The villagers' reputation swings both, as at the desk, and a stall trade counts
  as village trade.

### Harbor master's desk
Every port's market is run from a **harbor master's desk** (a book and a gold nugget over three planks, planks below
in the corners). Right-click a desk to open the market screen: the port's name and kind, your doubloons, and every good
the port trades. Green goods are produced here (cheap to buy), orange goods are wanted here (good to sell). Pick a
quantity (1, 8, 16, 64 or type one), then Buy or Sell; the prices shown are totals for that quantity and move as you
trade. The toggle next to the quantity decides whether Sell takes your clean or your plundered stacks: fences on
pirate islands pay less for plunder, village and navy desks refuse it (see "Stolen goods"). The Contracts tab lists today's
delivery offers (Accept pays the deposit) and your accepted contracts (Deliver at the destination port). Stay within 8
blocks of the desk; walking away closes the screen. A desk that belongs to no port says so. Operators bind desks with
`/pirates trade desk bind <port>` while looking at the desk (`<port>` is a full id or a test port name such as `cane`),
check with `/pirates trade desk info`, and `/pirates trade desk unbind`. Server config: Cargo Trade → Harbor Desks
(`desks_enabled`, `desk_reach`). The `/pirates trade` commands remain as a debugging fallback.

**Stolen goods.** Goods taken from captured or sunk ships carry a plunder mark. Only a pirate fence buys them, at a
discount and with no questions. A village or navy harbor master turns them away ("The harbor master wants no stolen
goods") and reports you to the navy: the first time each day at each port adds to your criminal score
(`law.severity.selling_plunder`), and a high enough score puts a bounty on your head. The navy also looks into your
hold: sail within sight of navy soldiers or an outpost with more than 16 marked goods aboard, under any flag, and you
are suspected of piracy once per ship and day. Fence your plunder before you go near the navy. Server config
`law.plunder_notice`, `law.plunder_notice_units`.

### The harbor master
Every port's desk has a harbor master behind it: in the village's dock-head hut, in the navy fort's office, and behind
the fence's counter on pirate islands. He wears a green frock coat and a peaked cap. Right-click him (not sneaking) to
open the port's market, just as using the desk does; he greets you by the port's name when it opens ("Welcome to Port
Marlow, captain."). If you hit him, or he is running from danger, he waves you off ("not now") for a while. In a
village or a navy outpost he runs from pirates as sailors do; on a pirate island he is the pirates' fence and stays
calm among them (he runs only from one that attacks him), unless `mobs.harbor_master.fears_pirates_at_islands` is on.
Monsters hunt him as they hunt villagers; he runs and comes back to his post. He keeps to his post and walks back if
pushed away. If he
dies, a new harbor master takes the post after 3 days (`mobs.harbor_master.respawn_days`). With
`cargo_trade.harbor_desks.direct_use` off, the desk only says "Talk to the harbor master" and the market opens
through him. Server config `mobs.harbor_master`.

### Harbor dues
Navy outposts charge a small docking fee (5 doubloons) when your ship ties up at a berth or drops anchor inside the
outpost, once per day per ship. It comes from your purse, or from the doubloons in your ship's chests when your purse
is short. If nobody can pay, the dues are owed: the outpost's harbor desk will not trade with you until you use it
with doubloons in hand. Captains the navy trusts, and navy officers from Lieutenant up, dock for free. Sailing through
the harbor without stopping costs nothing. Server config `cargo_trade.port_fees`.

### Contracts
A port offers delivery contracts: bring an amount of a good to another port by a deadline for a reward. Accepting
takes a deposit of 20% of the reward, and delivering pays the reward and returns the deposit. A player can hold three
at a time.

### Plunder
Goods can carry a **plundered** mark (shown in the tooltip). A pirate island buys them at 35% less, no questions asked.
Village and navy desks turn them away and report you (see "Stolen goods" above). Goods taken from an NPC ship's
hold carry the mark; operators can mark stacks with `/pirates trade plunder`.

---

## 8. Law, bounties and the brig

### Criminal score
Every player and mob has a score. Crimes raise it:

| Crime | Points |
|---|---|
| Theft from a village chest | 5 |
| Attacking a villager | 5 |
| Attacking the navy | 10 |
| Seen under the Jolly Roger | 10 |
| Attacking a neutral ship, press-ganging, suspected piracy (plunder seen aboard) | 15 |
| Offering stolen goods at a village or navy desk | 17 |
| Killing a villager | 20 |
| Killing a navy member | 30 |
| Caught under false colors, attacking a ship that struck its colors | 40 |
| Piracy (capturing a ship) | 50 |
| Desertion | 60 |

- The score makes you **suspect** from 10, **wanted** from 50 and **notorious** from 200.
- It goes down by 10 points per in-game day, starting 5 minutes after your last crime.
- The same crime against the same victim doesn't count twice within its repeat window
  (`law.repeat_cooldown_seconds.<crime>`): 30 seconds for attacking the navy or a villager, 60 for theft, 120 for
  attacking a neutral ship or one that struck its colours, 300 for the Jolly Roger and false colours, 600 for piracy
  and desertion, 1200 for selling plunder and suspected piracy; kills and press-ganging always count.
- A fine costs 3 doubloons per point, paid at a navy officer (see below). Notorious criminals can't pay.

Every crime in the table is detected in the world:
- **Hurting or killing villagers, wandering traders and the navy**, also with arrows or by your pets (`law.world.combat_crimes`).
- **Theft:** taking items out of a container that stands in a village and that no player placed, while a villager
  can see you. Putting items in is fine.
- **Flags:** being seen by the navy under the Jolly Roger, caught under false colours, or with plunder aboard
  (suspected piracy); see [Flags](#5-flags) and [Stolen goods](#harbor-masters-desk).
- **Firing on ships:** a cannonball into a neutral ship or one that struck its colours.
- **Selling plunder** at a village or navy desk, **piracy** (capturing a merchant), **press-ganging** a prisoner,
  **desertion** from the navy.

`/pirates law crime` records any of them by hand, for testing.

### Fines, ransom, press-gang and release
Pay your fine at a navy officer: hold doubloons and right-click him. Each criminal-score point costs 3 doubloons by
default, and he takes only the whole points you can afford; he won't deal with wanted criminals. Lead a shackled navy
officer, navy soldier or merchant (sailor, villager, trader) to a navy officer and right-click him with an empty hand
to ransom them. Hold the captain's whistle and right-click a shackled sailor standing on your own ship to press-gang
them into your crew (low morale, and a crime). Sneak and right-click your own prisoner with an empty hand to let them
go. Server config `law.officer_fines`, `law.ransom_needs_port`, `flags_brig.prisoner_interactions`.

### Bounties
- At a score of 50 the navy puts a **bounty** on you of twice your score. It grows with the score and is withdrawn
  when the score falls below 25.
- Players add bounties on anyone at a **notice board** (below), 10 doubloons or more (`law.player_bounty_minimum`).
  Operators can do the same with `/pirates law bounty place`.
- **Claiming:** killing a target with a bounty puts a **Bounty Proof** into the killer's inventory. Handing it in pays
  the bounty. Delivering the target alive pays 1.5 times as much. A claim wipes the target's score.
- **Turning in:** right-click a navy officer with a Bounty Proof to collect the bounty in doubloons. To deliver
  prisoners alive, walk up to an officer with your shackled prisoners within 4 blocks and right-click him with an
  empty hand: a bounty pays 1.5 times, and a captured pirate earns 10 doubloons on top. The navy leads NPC prisoners
  away; a captured player is set free on the spot with a clean record. You get your shackles back. Officers won't
  deal with you while the navy hunts you.
- **Notice board:** craft it from planks and paper (planks, paper, planks, twice). Use it to see every bounty: who is
  wanted, for how much, who placed it and when, and whether there is a bounty on you. To place one, type a name (an
  online player or anyone already on the board, or click a suggested name), enter at least 10 doubloons and press
  Place; the doubloons come out of your inventory. The list updates while it is open.
- **Market notice board (NB2):** the big 2 wide × 2 high board on two posts that stands on a village's market square,
  beside the west stall facing the stalls. Craft it from two notice boards of one wood with a paper between them, over two of that wood's logs
  (board, paper, board; log, empty, log); every wood has one. To place it you need the 2×2 in front of you free: the
  block you click becomes its bottom left and it runs to your right and up. Breaking any part takes the whole board and
  drops it once. Use any part to open the same screen as the small board. Its look shows how much is posted: **empty**
  (only pins and torn scraps), **some** (a few notices, one or more postings) or **busy** (papered over with a wanted
  poster, from 5 postings). Postings are every bounty on the board plus the open quest offers of the port it stands
  in (a board outside a port only counts bounties). It recounts every 10 seconds, at once when a bounty is placed at a
  board, and when it is loaded. Server options `law.notice_board.busy_threshold` (5) and `refresh_ticks` (200).

### Shackles and prisoners
- **Use shackles on a mob** that is at 25% health or less: it becomes your prisoner. It stops fighting and can't
  despawn. Bosses can't be captured. Players can only be captured if the server allows it and they have a bounty.
- **Use shackles on your prisoner** to lead it or let go. A led prisoner follows you like a mob on a lead.
- A prisoner left alone outside a cell tries to escape (`brig.escape_chance_per_minute`, 10 % a minute). A prisoner
  being led never escapes. Player prisoners don't escape; they go free when their sentence runs out. Master switch
  `flags_brig.prisoner_escapes`.

### Brig bars and brig door
Locking and unlocking a brig door needs a **Brig Key** (an iron ingot over an iron nugget). Use the key on the door:
"Brig door locked" with a padlock, again to unlock. Any key works on any brig door, so keep them from your prisoners.
The owner of a door still opens it without a key; nobody else, no mob and no redstone can. Bars connect to the door.

- **Brig bars** connect like iron bars.
- The **brig door** belongs to the player who placed it. Only the brig key locks or unlocks it (any player holding a
  key can); without a key, using it to lock only tells you that you need one. A locked door opens only for its owner
  and ignores mobs and redstone.
- A prisoner is **in a cell** when it stands in a closed space of at most 64 blocks, bounded by solid blocks, brig bars
  and a closed, locked brig door. There it stays, and it doesn't try to escape, unless it is held on a ship whose
  crew is unhappy: while the crew's average morale is below 20 (`crew.desertion.desert_below`), a prisoner breaks out
  of a locked cell with a chance of about 2% a minute (`brig.low_morale_escape_chance_per_minute`). A ship without
  crew keeps its prisoners like a cell ashore. Cells work aboard ships too.

What you can do with a prisoner: deliver it at a navy officer for its bounty, ransom it there, press-gang it with the
captain's whistle (a crime), or release it (see [Fines, ransom, press-gang and release](#fines-ransom-press-gang-and-release));
`/pirates brig` does each of these without the officer, for testing.

---

## 9. Weapons and combat

| Item | Today |
|---|---|
| Rapier | Sword: slash 4 (reach 2.8), thrust 9 (reach 3.6). The thruster. |
| Cutlass | Sword: slash 7 (reach 2.6), thrust 6.5 (reach 2.8). The slasher. |
| Saber | Sword: slash 6 (reach 2.7), thrust 7.5 (reach 3.2). In between. |
| Pistol | 10 damage, 3 s to load, wide spread; see Firearms. |
| Musket | 14 damage, 5 s to load, flatter and tighter; also fires the grappling hook; see Firearms. |
| Lead Shot, Cannonball | Ammunition: lead shot for the pistol and musket, cannonballs for cannons; see Firearms and Cannons. |
| Grappling Hook | Thrown by hand or fired from a musket; hooks a ship or a block, hauls, climbs; see Grappling hook. |

The swords fight with the skill system (slash, thrust, guard, parry, riposte, stamina; see [Swordplay](#swordplay)),
on by default (`melee.skill_based_combat`). The slash and thrust figures above are the per-weapon values in
`data/pirates_n_ships/pirates_n_ships/weapon/`, which a datapack can change. The tooltip shows the items' vanilla
attributes (rapier 5 damage at speed 2.0, saber 6 at 1.6, cutlass 7 at 1.2), which is how they hit with
`melee.skill_based_combat` off, as plain swords.

---

### Firearms
The pistol and the musket are single-shot flintlocks. Hold right-click with one lead shot and one gunpowder in your
inventory to load (3 seconds for the pistol, 5 for the musket, with the bow pose; letting go early cancels and costs
nothing; creative mode needs no ammo). The tooltip shows "Loaded" or "Not loaded". **Left-click fires, right-click
aims.** With a loaded gun, hold right-click to aim: after a second of steady aiming the shot is tighter and the musket
zooms in a little. Press left-click to fire, either while aiming or straight from the hip (no right-click: the full,
wider spread of the gun). Letting go of right-click never fires, it only lowers the gun, which stays loaded. A gun in
your main hand never swings, hits or breaks blocks with left-click, and left-click does nothing while you load. To
lower an aimed gun, you can also press sneak: the gun goes down still loaded and stays down while you keep sneaking
(server option `firearms.aim.lower_on_sneak`). The server option `firearms.fire_on_attack` (on by default) switches
back to the old scheme when turned off: hold right-click to aim and release to fire (a quick click fires at once), and
left-click is an ordinary attack again. While you load, a white
bar under the gun's slot fills up; a loaded gun shows a full gold bar in the hotbar and inventory, its hammer cocked back, and its tooltip
says "Loaded" or "Not loaded". You see yourself aim and reload (the Player Animation Library drives it, client option
`firearm_animations.enabled`). Firing: a lead ball flies out with smoke and a small kick, the gun is unloaded again and needs half a second before it
can be used. The pistol scatters; the musket hits harder (14 damage against the pistol's 10) and flies flatter and tighter. Standing in the rain, a quarter of
the shots misfire with a click and the charge stays in. Without ammo the gun only clicks. Shooting someone counts as an
attack for the law, and the death message names you. Everything is in the `firearms` server config (and the misfire
chance in `combat`).

### Cannons
Craft a cannon (2 iron ingots, 1 iron block, 2 logs, 1 planks) and place it on a deck or on land; the muzzle points
the way you face. **Load** it by using it with gunpowder, then with a cannonball (powder first, always). **Aim** by
sneaking and using it with an empty hand: the upper half of the block raises the barrel, the lower half lowers it,
from −20° to +20° in 5° steps (the action bar shows the angle). **Fire** by using it with an empty hand. The barrel
needs 5 seconds to cool before new powder goes in. A ball hits for 20 damage and smashes the wooden block it hits; a
hole below a ship's waterline lets the sea in, so pump and patch. From a moving ship the shot carries the ship's speed,
and each shot pushes your ship back a little; a hit pushes the other ship. Balls that hit water splash and sink. A crew
member at a cannon fires it on the whistle order **Fire!** (or `/pirates crew order fire`) once you have loaded it:
"Aye, firing!", and the gun goes off half a second later; crew at unloaded guns answer "The gun is not loaded,
captain!". Server options: section `cannons` (on/off, damage, speed,
gravity, reload, elevations, blocks per hit, recoil and impact push) and `combat.cannon_block_damage`.

Placing a cannon: click the deck block where the **front** of the carriage should stand; the rear takes the block
toward you and the barrel overhangs one block ahead, so click the spot by the rail. Both halves need a block
underneath. Load and aim on either half, fire on the front half; breaking either half gives the whole cannon back.

**Training the gun.** Use the gun's **rear** half with an empty hand on its left or right side (as you stand behind
the gun looking out) and the gun turns one 5° step that way, carriage and barrel together; hold the sprint key (the
handspike) while you use it and it turns three steps at once. It turns up to 30° either way ("Trained 10° to the
right"); sneak and use the rear of a trained gun to train it straight out again. A gun never turns its barrel into a
block beside it: behind a gun port the bulwark next to the port stops it at 15°, and a mast or a crate beside the
muzzle sooner ("The gun cannot turn further"). Raising or lowering the barrel stops at the last elevation whose shot
clears your own hull for three blocks ("The shot would hit the hull"): a gun behind a one-block port under a plank
cannot reach its highest steps. The gun ports of the brig's gun deck are two blocks high, so their guns reach every
elevation; their lid opens in two leaves, the upper one swinging up, the lower one dropping down. Gun crews firing at
will train their guns onto a target up to 30° off the gun's line before they fire, never choose a step whose shot
would hit their own hull, and train their guns straight out again when they have nothing to aim at. Server options:
`cannons.traverse_step_degrees`, `traverse_max_degrees`, `traverse_ticks`, `port_clear_blocks`.

**Guns on wheels.** Each shot throws the carriage 0.6 blocks back (only where the block behind the gun is free and has
deck under it) and the gun **stays there**: it does not fire again until it is run out ("The gun has not been run
out"), that is back within 0.15 blocks of its place. **Handling a gun by hand:** with an empty hand, hold use on either
side of the gun's front half or on the end of its trail (the rear half's back face); the top and muzzle end of the front
still fire, the rear's top and sides still train. While you hold use, walk: the gun rolls the way you walk, 0.4 blocks a
second along its barrel and half that sideways, and you walk about as slowly ("Walk to move the gun"). A second player
on the same gun (or a gunner manning it) adds half the speed again, up to four hands. The carriage slides smoothly
within its block and moves to the next block once it is half a block into a free one; it never moves into a block, a
door, a railing or over an open deck edge, and stops touching it. Pushed home against its gun port, bulwark or railing
it is lashed again ("The gun is run out") and the hold ends. Walking more than 1.5 blocks away or letting go of use ends
the hold. A gun **made fast** (lashed and run out) will not move ("The gun is lashed"): sneak-use its rear to cast off
the rope, or, at a port, the breeching ("Breeching cast off"). A gun on a rope only runs forward to its rope's block.
The **gunner** at a manned gun runs it out before he loads or fires (1.5 seconds, `crew_runout_ticks`), so **Fire!**
and the crew's reload wait for it. A gun moved to another block loses its gunner (he stands down). A gun is **lashed** when a bulwark, a gun port, a railing or a rope railing stands in the
block right in front of its muzzle (its breeching is made fast there), or when you use a **rope** on it (the rope is
used up; "The gun is lashed"). Sneak and use the gun's **rear** half with an empty hand to cast the rope off and take
it back. A gun you place yourself starts loose; the guns of generated ships stand behind gun ports that hold them,
and a generated gun with nothing in front of its muzzle comes with a rope on. Aboard a ship a
**loose** gun rolls on its wheels, one block every half second: backwards for a second after it fires, and downhill
along its barrel while the deck tilts more than 6° that way (a heel for a gun at the side, the trim for one along the
ship). It stops at any block, hurts whoever stands in its way for 4 and shoves them aside, and goes overboard where the
deck ends (the cannon drops as an item into the sea). A gunner at a loose gun lashes it with a rope from a chest,
barrel or crate within 4 blocks. Close a **gun port** over a gun by using the lid with an empty hand: the gun runs in
and cannot fire ("The gun port is closed"); open it and the gun is ready again where it stood. When a storm sets in the crew closes
every gun port of the ship once; open them again whenever you like, in any weather: by hand, with the whistle's (or
the helm screen's) **Gun ports** order (closes every port while one with a gun behind it stands open, otherwise opens
them), or by **Fire!** (each gunner opens his own port) and **Fire at will** (the gunnery opens them all). Only a
closed lid ever stops a shot. Server options: `cannons.recoil_blocks`, `runout_ticks`, `crew_runout_ticks`,
`recoil_impulse`, `loose_guns`, `loose_angle`, `roll_interval`, `recoil_roll_ticks`, `loose_damage`,
`loose_drops_item`, `ports_close_in_storm`.

Cannonballs obey the world's rules: with `mobGriefing` off or inside the spawn protection nothing breaks. Blocks
they smash drop their items, a gun you break gives back its powder and shot, and a ball that grazes a hull at a
shallow angle pings off instead of breaking it; a square hit does the most damage.

**Chain shot and grapeshot** load like a cannonball, after the powder. **Chain shot** (2 iron ingots and a chain,
gives 2) is two balls on a chain: it flies slower and shorter than a ball (six tenths of its speed) and a little off
the line, breaks no hull, and rips through rigging. Where it passes through a square sail it tears the cloth within
1.5 blocks: the holes show, the cloth above a hole hangs with a frayed edge, and the sail draws only with what is
left of it, so the ship loses way. It also cuts every rope it passes within 1.5 blocks of (a cut stay drops its
triangular sail) and breaks the ratlines around where it tears or strikes. Torn cloth mends by itself, one block of
it a minute, from the yard down; a new upper yard brings new cloth at once. Navy and pirate ships carry a few rounds of chain shot and grapeshot in their shot lockers beside the balls (`world_simulation.materialize.chain_shot_rounds`, `grapeshot_rounds`). **Grapeshot** (8 iron nuggets in a
string-tied bag, gives 2) bursts from the muzzle as nine pellets in a narrow cone at four tenths of a ball's speed:
each pellet hurts whoever it hits for 3 and breaks nothing, and none hit the people on your own deck, so fire it
across a crowded enemy deck before boarding. Breaking a loaded gun gives back the shot that was in it.

Crew loading takes whatever shot the supply holds: the ball first, unless the server's `cannons.crew.load_preference`
names chain shot or grapeshot. Crews firing at will choose by themselves: grapeshot when three or more fighters
stand on the target's deck within 24 blocks, chain shot at a ship they chase (a navy patrol's quarry, a pirate
captain's prey) while it still makes way, else balls, and only what the locker holds. Server options:
`cannons.chain_shot` and `cannons.grapeshot` (each on/off, speed, spread, damage; chain shot's radius, rigging damage
and mending), `cannons.npc` (`prefers_chain_shot`, `chain_shot_min_speed`, `grapeshot_min_fighters`,
`grapeshot_range`).

### Swivel gun
A small gun on a yoke (three iron ingots over a stick) that mounts on a fence, wall, iron bars, brig bars or any
full block. Load gunpowder, then a cannonball (or lead shot if the server says so). Hold right-click with an empty
hand: the gun turns wherever you look while you hold, up to 45° up and 30° down; let go to fire. Sneak-use tells
you what it needs. It hits less hard and less far than the cannon and breaks no planks unless the server allows it;
it reloads in three seconds. Crew assigned to it fire it on the whistle's "Fire!".

Crew at a gun can also load it: put gunpowder and cannonballs (or the swivel's shot) in a chest, barrel or cargo
crate within 4 blocks of the gun on the same ship, then blow "Load!" on the whistle. After every "Fire!" the crew
reloads by itself from that supply, so a manned, supplied gun keeps firing as fast as it cools down (server config
`cannons.crew`).

### Grappling hook
**Shooting the hook.** Put the grappling hook in your **off hand** and a musket in your main hand. Hold use to load
the hook into the musket (its full reload and one gunpowder), then aim with right-click and fire it with left-click: a flat shot on a 64-block
rope. Thrown by hand, the hook's rope is 32 blocks. The hook catches on any solid surface: another ship (the rope hauls
both ships together), your own ship (a line to slide down, e.g. from the mast top), or land (from a ship it slowly
hauls your ship toward that point like a kedge; from land it is a zip line). It slips off leaves and glass panes. To
slide, tie the rope off on a cleat or mooring ring first, then look at the rope with an empty hand (or a hook in it)
and use it; with a musket in hand, use always works the musket. Left-handed players can turn off `grapple.launch.offhand_required` to swap the hands.

**Cleats** work like mooring rings: a hook flying close to a cleat catches on it, and using a cleat on your ship
while your hook is out ties the rope off there.

**Mooring rings** (4 iron ingots make 2) mount on decks, walls or beams. A hook that flies within a block of a ring
on another ship catches on it and holds twice as far before tearing loose. With your hook latched, use a ring on
your own ship to tie the rope there: the ships keep hauling together and you can walk away. Sneak and use with an
empty hand, or breaking a ring, lets go.

**Throwing by hand.** Without a musket in the other hand, right-click throws the hook in one natural arc, like a thrown
trident: a throw 45 degrees up lands about nine blocks away, a level throw about five and a half
(`grapple.hand_throw_velocity`, `hand_throw_gravity`). Aim a little above what you want to hit; it reaches a rail from
alongside. For range, fire it from the musket, which keeps its own fast, flat shot. If it hits the hull of another
ship it bites in and hangs there, following the ship; from your own ship the taut rope hauls both ships together
until they lie side by side, ready for boarding, then goes slack. It also holds on your own ship (a line, not a haul;
`grapple.latch_own_ship`) and on land (`grapple.latch_world_blocks`). On land the rope does not drag a hooked ship by
itself: hold sneak to freeze its length and walk back to haul (see [Hauling with the rope](#hauling-with-the-rope)).
A hook that hits water or a creature does not hold (a creature takes a small hit) and comes back after two seconds.
To let go, sneak and right-click with an empty hand. The rope snaps when you are farther from the hook than the rope
is long (32 blocks thrown, 64 fired from a musket, twice that when the hook caught on a ring or cleat), and the hook
comes back (or is lost, if the server says so). Throwing a second hook releases the first. Server options: section
`grapple`.

### Swordplay
Swords make themselves heard, one sound per attack: a miss whooshes (lower for a thrust), a hit slices flesh and a
thrust bites harder, a chestplate rings, and blade on blade clangs, loudly for a parry, dully for a blocked blow
or when you catch an opponent mid-swing. Drawing a sword plays a short scrape. Server owners turn sword sounds off or change
their volume under `melee.sounds`.

With a rapier, cutlass or saber in hand the mouse works differently (server config `melee.skill_based_combat`,
on by default; vanilla weapons are untouched):
- **Slash:** a quick left click. A wide, short arc after a brief wind-up.
- **Thrust:** hold left click about 0.3 seconds (`melee_input.hold_to_thrust_ticks`, 6) and release. Narrow, long reach, harder than a slash on the rapier and saber, slow to recover if it
  misses.
- **Guard:** hold right click. It blocks every hit from the front completely, but each blocked blow costs stamina,
  and heavier blows cost more. When you can't pay for a blow, your guard breaks: the hit gets through, softened by
  your blade, and you stagger. Hits from behind or the side ignore your guard.
- **Parry:** a quick right tap just before a hit lands. The hit is deflected, the attacker staggers, and for about a
  second you may **riposte** (attack for bonus damage). A parry with no hit coming costs stamina and locks parrying
  briefly.
- **Stamina:** a brass-framed bar while you hold a sword, above the food row on the right (or left of the hotbar
  with the client option `melee_hud.position`); it fades out when full and comes back the moment you fight. Attacks, guarding and failed parries drain
  it; it refills after a moment of rest. Empty, you can neither guard nor parry and stagger easily. The bar turns
  violet while you are staggered and shows a grey block during the parry lockout.
- Right click is taken over while a mod sword is held, so swap to another item to open doors or use the helm.
- Your attacks, guard, parry and stagger are animated in first and third person through the Player Animation
  Library (a required client mod); the animations are authored in Blockbench (`art/animations/`). Client config
  `melee_animations`: on/off, first person auto/on/off (auto steps back for camera mods), layer priority.
- Client config `melee_input` (tap and hold thresholds) and `melee_hud` (bar on/off, scale, offsets).

## 10. All blocks

| Block | Recipe | What it does |
|---|---|---|
| Helm | 4 sticks, 1 planks | Assembles, steers and disassembles a ship. A real ship's wheel on a pedestal (Blockbench model). See [Ships](#2-ships) and [Sailing](#3-sailing). |
| Yard | 3 logs in a row (gives 3) | A spar. Two rows on one mast make a square sail; the cloth is drawn between them. See [Sails](#sails). |
| Cleat | 1 iron ingot between 2 planks (gives 2) | Attaches to floors, walls and masts. Three cleats and a rope make a triangular sail. See [Sails](#sails). |
| Boom | 2 stripped logs and 1 iron ingot in a row (gives 2), in every wood | Goes on a mast in a triangular sail's clew place; its sail swings with the wind. See [Sails](#sails). |
| Sail Winch | 2 string, 1 iron ingot, 3 planks | Sets the trim of all sails on its ship. A crew station. The crank faces you when placed. |
| Capstan | 2 logs, 1 stick, 2 chains, 1 iron block, 3 planks | Drops and raises the anchor. |
| Harbor Master's Desk | book, gold nugget, 5 planks | Opens a port's market screen when bound to the port. See [Harbor master's desk](#harbor-masters-desk). |
| Cannon | 2 iron ingots, 1 iron block, 2 logs, 1 planks | Loads powder and a cannonball, aims by elevation, fires. A crew station. See [Cannons](#cannons). |
| Bilge Pump | 1 stick, 3 planks, 1 bucket | Pumps water out of the hold below it. A crew station. See [Fighting a leak](#fighting-a-leak). |
| Crow's Nest | 5 planks, 1 rope, 2 iron nuggets | A lookout barrel for the masthead; whoever stands in it calls out ships, land and sea monsters. A crew station. See [Crow's nest](#crows-nest). |
| Hull Patch (block) | placed by the item | A tarred plank that closes a breach. Watertight hull block. |
| Flagpole | 3 sticks (gives 2) | Flies a flag. A thin pole with a finial and a cleat (Blockbench model). See [Flags](#5-flags). |
| Flag Pedestal | 1 log over 1 wooden slab (gives 2) | A plinth carved from a log that a flagpole stands in; the pole's foot with its cleat. See [Flags](#5-flags). |
| Pantry | 8 planks, 1 wheat | Food store with spoilage. See [Provisions](#6-provisions). |
| Water Barrel | 6 planks, 4 iron nuggets, 1 water bucket | Holds 16 rations of water. Crafted full. |
| Cargo Crate | 4 planks, 4 sticks | Container with 9 slots. |
| Cargo Barrel | 6 planks, 4 iron nuggets | Container with 9 slots. |
| Brig Bars | 4 iron bars, 2 planks (gives 6) | Bars for cells. |
| Brig Door | 4 iron ingots, 2 iron bars | Lockable door for cells. |
| Notice Board | 4 planks, 2 paper | Lists every bounty and places new ones for doubloons. |
| Market Notice Board | 2 notice boards, 1 paper, 2 logs (one wood) | The 2×2 board of a village's market square; the same screen as the notice board, and it looks empty, some or busy by how much is posted. Needs a free 2×2. |
| Mermaid, Lion, Eagle and Skull Figurehead | 4 planks and a prismarine shard, gold ingot, feather or bone | Decoration for the bow. Click the hull block it should hang on: the plate lands there and the figure looks at you. |
| Name Board (was Nameplate) | any sign, 1 gold nugget (gives 3) | A framed oak plate fixed flat on the hull's side (no chains). Boards side by side on one face join into one board, and the ship's name is drawn once across the whole row, as large as the board's height allows: one board shows it small, three or more read from 30 to 60 blocks. Shows the name once the ship is assembled and named (name tag on the helm); renaming updates it within a second, disassembly clears it. Old nameplates load as boards. Dye on a board colours the whole row's name, glow ink makes it glow, an ink sac undoes both (twice for the plain paint), honeycomb locks it (no unwaxing, as on signs). Server options `ship_identity.nameplate_shows_name`, `name_board_dyeable` (true), `name_board_distance` (64, how far the name is drawn). |
| Oak Railing | 3 sticks over 3 oak planks (gives 4) | A rail along a block's edge with automatic end and corner posts; click again to rail another edge. Drops one per edge. See [Railings](#railings). |
| Oak Oar Bench | 3 oak planks over 2 sticks | A thwart with thole pins: a crew station where a hand rows seated, a quarter harder than at the rail. Faces the way you look when placed (look outboard). See [Oars](#oars). |
| Oak Railing Port | 2 sticks (the corners) over 3 oak planks (gives 2) | The opening in a railing: two posts and a sill. A cannon fires through it, a boarding plank goes out from its sill. See [Railings](#railings). |
| Oak Bulwark | a stick, a plank and a stick over 3 oak planks (gives 4) | A solid plank wall along a block's edge with a cap rail and stanchions, placed like a railing. A cannon behind it fires into it. Drops one per edge. See [Railings](#railings). |
| Oak Bulwark Gun Port | 1 oak bulwark, 1 iron nugget | A bulwark with a square gun port; its lid opens for a cannon behind it or by hand, and a boarding plank goes out from its sill while open. See [Railings](#railings). |

All blocks drop themselves. Wooden ones are mined with an axe, the bars and the door with a pickaxe.

---

### Hats
Wear a pirate hat, bandana, navy tricorn or officer's bicorne by right-clicking with it or putting it in the
helmet slot. Each gives +1 armour (server config `apparel.hat_armor`; 0 turns it off). Crafted from three black wool
over leather, bone, leather (pirate hat), leather, white wool, leather (navy tricorn) or leather, gold nugget, leather
(officer's bicorne); red wool, string, red wool for the bandana.

### Coats, breeches and boots
The **Officer's Coat** and the **Captain's Coat** go on the chest, with knee-long tails that hang from the waist,
split at the back, and swing back with your stride. The captain's coat is charcoal edged in gold over a brocade
waistcoat, with a red sash on the left hip and a leather baldric over the right shoulder; the **Captain's Breeches**
(legs) and **Captain's Boots** (feet, tall with turned-down tops) complete the pirate captain's look, with his hat.
The navy officer's coat is completed the same way: the **Officer's Breeches** are white with a navy stripe down the
outer seam and the **Officer's Boots** black with turned-down tops and brass buckles, as the navy's officers wear them.
None of them wears out. Armour: coat +3, breeches +2, boots +1 (server config `apparel.officers_coat_armor`,
`apparel.officers_breeches_armor`, `apparel.officers_boots_armor`, `apparel.captains_coat_armor`,
`apparel.captains_breeches_armor`, `apparel.captains_boots_armor`; 0 turns one off).
Crafted: the captain's coat from six black wool with a gold ingot on top, red wool in the middle and leather below;
the breeches from black wool in the leggings shape with leather at the waist; the boots from black wool over leather.
The officer's coat from blue wool round white wool with a gold ingot on top; the officer's breeches from white wool in
the leggings shape with blue wool at the waist; the officer's boots from two gold nuggets over black wool over leather.
A new Lieutenant receives the officer's coat, breeches and boots together (see Careers); navy officers do not drop them.
A slain pirate captain drops each piece of his clothing with a 35 % chance (server config
`mobs.captain.clothing_drop_chance`).

## 11. All items

| Item | Recipe | What it does |
|---|---|---|
| Rapier | 2 iron ingots, 1 stick | Sword. See [Weapons](#9-weapons-and-combat). |
| Cutlass | 3 iron ingots, 1 stick | Sword. |
| Saber | 2 iron ingots, 1 gold ingot, 1 stick | Sword. |
| Pistol | 2 iron ingots, 1 flint, 1 planks | Single-shot flintlock: load with lead shot and gunpowder, fire. See [Firearms](#firearms). |
| Musket | 2 iron ingots, 1 flint, 1 planks | Longer reload, flatter and tighter shot. See [Firearms](#firearms). |
| Lead Shot | 2 iron nuggets (gives 4) | Ammunition for pistol and musket, one per load, with one gunpowder. |
| Oar | 1 planks over 2 sticks, on a diagonal | What a rowing hand holds. In your own hand it is only for the look. See [Oars](#oars). |
| Cannonball | 4 iron ingots (gives 2) | Ammunition for the cannon, loaded after the gunpowder. |
| Chain Shot | 2 iron ingots, 1 chain (gives 2) | Cannon shot that tears sails and cuts rigging, no hull damage. See [Cannons](#cannons). |
| Grapeshot | 8 iron nuggets, 1 string (gives 2) | Cannon shot: a cone of nine pellets that hurt the people on a deck. See [Cannons](#cannons). |
| Grappling Hook | 3 iron ingots, 1 string | Throw it at another ship to hook it and haul the hulls together. See [Grappling hook](#grappling-hook). |
| Rope | 3 string in a column | Use it on a cleat or mooring ring, then on a second one up to 16 blocks away on the same ship: a stay (2+ blocks lower, cleats only) or a decorative rope line. It glints while it remembers the first anchor. |
| Hull Patch | 2 planks, 1 coal or charcoal (gives 2) | Use on the edge of a hole in an assembled hull to close the breach. See [Fighting a leak](#fighting-a-leak). |
| Doubloon | none | Currency. |
| Tobacco | none | Trade good. |
| Spices | none | Trade good. |
| Cloth | 3 string | Trade good. |
| Rum | 1 sugar cane, 2 sugar, 1 glass bottle | Trade good and provision. Drinkable, leaves a bottle. |
| Hardtack | 3 wheat, 1 water bucket (gives 2) | Food (4 nutrition) that never spoils. |
| Salted Fish | 1 cod or salmon, 1 dried kelp | Food (5 nutrition) that never spoils. |
| Salt Pork | 1 porkchop, 1 dried kelp | Food (6 nutrition) that never spoils. |
| Lime | none | Food (3 nutrition) that prevents scurvy. |
| Shackles | 2 iron ingots, 1 chain | Captures weakened mobs. See [the brig](#8-law-bounties-and-the-brig). |
| Merchant Flag | 1 stick, 2 white wool, 1 red dye | Flag for the flagpole. |
| Navy Flag | 1 stick, 2 blue wool, 1 white dye | Flag for the flagpole. |
| Jolly Roger | 1 stick, 2 black wool, 1 bone | Flag for the flagpole. |
| Chart | paper, leather, feather | Opens your own chart (coastlines, markers, ports and wrecks you know, your ships). |
| Bounty Proof | none | Given for killing a target with a bounty. Hand it in for the reward. |
| Captain's Whistle | none | Assigns crew to stations and gives orders from a radial menu. See [Crew](#4-crew). |

Everything is in the "Pirates 'n' Ships" creative tab. Items without a recipe come from loot, trade and
NPCs (the captain's whistle has none; it is in the creative tab).

---

## 12. Commands

Every command hangs under `/pirates`. Most need operator rights (permission level 2); they reach each system
directly for testing. Every player may use `/pirates career`, `/pirates rep`, `/pirates quest list`,
`/pirates quest abandon <id>` and `/pirates waves` (level 0); their other branches stay at level 2. Level 2 is the only
other level in use.

**Open to every player (level 0)**

| Command | What it does |
|---|---|
| `/pirates career` | Your navy rank, infamy and letter of marque. |
| `/pirates rep` | Your reputation with the navy, the pirates and the villagers. |
| `/pirates quest list` | Your accepted quests. |
| `/pirates quest abandon <id>` | Drops one of your quests. |
| `/pirates waves` | The current sea state and any override. |

**Operators (level 2)**

| Command | What it does |
|---|---|
| `/pirates career <player>` | Another player's career. |
| `/pirates career set <player> navy <none\|midshipman\|lieutenant\|captain\|commodore\|admiral>`, `… infamy <deckhand\|buccaneer\|dread_captain\|pirate_lord>` | Sets a rank. |
| `/pirates career letter <player> grant\|void` | Grants or voids a letter of marque. |
| `/pirates career ship_grant <player> reset` | Forgets the player's ship grants; a rank held re-grants at once. |
| `/pirates rep <player>`, `/pirates rep set <player> <navy\|pirates\|villagers> <value>` | Reads or sets a reputation. |
| `/pirates quest offer <port> <type>` | Creates a quest offer at a port (hunt_pirates, kill_monster, turn_in, deliver, find_treasure, hunt_navy, hunt_captain, escort, plunder_convoy, hunt_patrol, hunt_ship). |
| `/pirates quest complete <id>` | Completes one of your quests at once. |
| `/pirates waves set <calm\|moderate\|rough\|storm> [fromDegrees]`, `/pirates waves clear` | Holds a sea state (optionally a wave direction), or releases it. |
| `/pirates wind get` | Shows the wind at you and whether it is fixed. |
| `/pirates wind set <fromDegrees> <strength>` | Fixes the wind: the compass bearing it blows from, and blocks per second. |
| `/pirates wind clear` | Returns to the natural wind. |
| `/pirates ship forces` | For the ship you stand on: speed, heading, wind angle, how deep it sits, rudder and anchor, and every force on it. |
| `/pirates ship rigging` | Every yard and what it carries (or why not), the triangular sails, the crew aboard. |
| `/pirates ship info` | The ship you stand on: id, name, origin, wreck flag, load. |
| `/pirates ship templates` | Lists the prebuilt ships. |
| `/pirates ship place <template> [assemble \| force [assemble]]` | Puts one on the water in front of you, bow away from you; `force` ignores obstructions, `assemble` makes it a ship. |
| `/pirates ship orders [port]`, `/pirates ship orders finish <order>` | Shipyard orders at the nearest (or a named) port; finishes one at once. |
| `/pirates crew spawn` | Spawns a crew member. |
| `/pirates crew info [crew]` | Morale, crew and bunks, supplies left, the last payday. |
| `/pirates crew assign <crew> <station>` | Puts a crew member at a station. |
| `/pirates crew release <crew>` | Releases crew from their stations. |
| `/pirates crew order <hoist\|reef\|furl\|pump\|fire\|load\|fire_at_will\|drop_anchor\|raise_anchor> [crew]` | Gives an order, ship-wide or to the named crew. The anchor keeps its two directions here; the whistle wheel and the ship screen have one anchor toggle. Boarding is given on the whistle or the ship screen only. |
| `/pirates crew order course <x> <z> [<x> <z> …] [loop]` | Gives the helmsman a course through waypoints. |
| `/pirates crew hire <sailor\|pirate\|navy> [port]`, `/pirates crew dismiss <crew>` | Hires a candidate; dismisses a hired hand. |
| `/pirates provisions show <crew> [pos]` | What the pantry you look at holds, and how many days it feeds that crew. |
| `/pirates provisions advance <days> <crew> [prisoners] [rum] [pos]` | Lets that crew live off the pantry for some days and prints what happened. |
| `/pirates flag get\|strike\|raise <pos>`, `/pirates flag set <pos> <none\|merchant\|navy\|jolly_roger\|custom>` | Reads or changes a flagpole without the delay. |
| `/pirates trade port <name> <seafarer_village\|navy_outpost\|pirate_island> <tropical\|temperate\|arid\|cold>` | Creates a test port. |
| `/pirates trade open\|goods\|buy\|sell …` | Opens a market, lists prices, buys and sells with real coins and items (`sell … plundered` sells marked goods, `container` uses the crate you look at). |
| `/pirates trade contracts <from> <to>`, `/pirates trade contract list\|accept\|deliver …` | Delivery contracts between two ports. |
| `/pirates trade weight` | Cargo weight of the container you look at. |
| `/pirates trade plunder` | Marks the stack in your hand as plundered. |
| `/pirates trade coins` | Shows the doubloons you carry (it gives none). |
| `/pirates trade desk bind <port>`, `… unbind`, `… info` | Binds the harbor desk you look at to a port, unbinds it, or names its port. |
| `/pirates law score get\|set\|add <target> …` | Reads or changes a criminal score. |
| `/pirates law crime <target> <crime>` | Records a crime (any crime in the [table](#criminal-score)). |
| `/pirates law last <target>`, `/pirates law hostile <target>` | The last recorded crime, and whether the navy would attack. |
| `/pirates law fine <target> <doubloons>` | Pays a fine without an officer. |
| `/pirates law bounty list\|place\|claim\|clear …` | Bounties. `claim proof` uses the Bounty Proof in your hand, `claim <target> dead\|alive` claims directly. |
| `/pirates brig list [radius]` | Prisoners nearby. |
| `/pirates brig capture <target>` | Takes the target prisoner. |
| `/pirates brig deliver <prisoner> [deckhand\|buccaneer\|officer\|captain]`, `… ransom <prisoner> <common\|merchant\|navy_officer> [captain]`, `… pressgang <prisoner>`, `… release <prisoner>` | What an officer or the whistle does with a prisoner, without them. |
| `/pirates brig releases [target]` | The release record. |
| `/pirates world site score [x z]` | STR10: how the port site search scores the chunk you stand in (or the one at x z): per port kind the score at its middle and the three best points with their offsets (sea, berth depth, land, flatness). |
| `/pirates world ports`, `/pirates world port nearest`, `/pirates world port <port>` | The port registry (name and id); the nearest port, or one port, with its berths and treasure sites. A `<port>` here, in `voyages spawn convoy`, `voyages lane` and `raid` is its id (`pirates_n_ships:village_1192_1530`, or just `village_1192_1530`) or its name in quotes (`"Port Marlow"`, any case); the start of a name is enough when only one port's name starts so, otherwise the reply lists the ports it could mean. |
| `/pirates world treasure give [port]` | A treasure map for that port or the nearest pirate island. |
| `/pirates world factions`, `… factions report <event>`, `… factions reset` | The faction state; applies an event; resets it. |
| `/pirates world raid chance`, `/pirates world raid <port>` | Raid chances per settlement; starts a raid at once. |
| `/pirates world voyages [list]` | Active voyages. |
| `/pirates world voyages spawn convoy <from> <to>`, `… spawn near <convoy\|patrol\|raid>` | Starts a convoy between two ports; spawns a test voyage 48 blocks ahead of you, materialized. |
| `/pirates world voyages advance <id> <blocks>`, `… lane <from> <to>`, `… materialize <id>`, `… dematerialize <id>` | Moves a voyage on; prints a sea lane; turns a voyage into real ships and back. |
| `/pirates world patrols` | The navy patrols. |
| `/pirates hazard spawn <waterspout\|whirlpool> [pos]`, `/pirates hazard clear [radius]` | Spawns or removes sea hazards. |
| `/pirates mob spawn <pirate\|sailor\|navy_soldier\|navy_officer\|pirate_captain\|harbor_master\|villager\|shark\|kraken> [count]`, `/pirates mob spawn sailor <unarmed\|cutlass\|musket> [look]`, `/pirates mob spawn kraken elder [count]` | Spawns the mod's mobs (a sailor with a given arming and look 0..3; an elder kraken). |
| `/pirates village spawn <role>`, `/pirates village respawn` | Puts a villager of a role (`villager`, `fishwife`, `net_mender`, `dockhand`, `shipwright`, `innkeeper`, `lamplighter`, `vendor`) where you stand; fills the free places of the villages now. |
| `/pirates mob debug on\|off` | Traces what nearby duelists decide. |
| `/pirates mob captain spawn\|list`, `/pirates mob captain voyage <island>` | Pirate captains; sends an island's captain to sea now. |
| `/pirates mob squad info\|patrol\|return` | The navy outpost's watch. |

The playtest checklists in [`playtests/`](playtests/) show the commands in use.

---

## 13. Configuration

Open it in game under Mods → Pirates 'n' Ships → Config (on Fabric through Mod Menu). Gameplay settings are in the
server config, which is synced to clients; how things look and sound is in the client config. Every feature has a
switch and every strength or rate has a value. One row per top-level section, as declared in the code
(`ModConfigs.server(...)` / `ModConfigs.client(...)`); nested groups are named after the dot.

**Server config**

| Section | What it controls |
|---|---|
| `core` | Debug logging. |
| `perf` | The manual performance test's budget (`budget_ms`, 50: the p95 tick time allowed with four NPC ships); nothing in a game reads it. |
| `assembly` | Assembly and disassembly on/off, block limit, how still and level a ship must be to disassemble, restoring the sea, draining the hull and moving entities on disassembly; `split` (ships breaking apart, wreck size and lifetime), `rejoin` (the shipwright's toolkit: max piece size, gap, angle, nails, work time, toolkit durability). |
| `dry_hull` | Dry hull on/off, buoyancy of the dry volume, weight of flood water, drowning under flood water (`flood_breath`), partial blocks drawn dry, analysis and sync timings. |
| `flooding` | Flooding on/off, inflow rate, re-analysis on tilt; bilge pump on/off, rate, reach, use time and exhaustion; hull patch on/off. |
| `ships` | The ship HUD on/off and its sync, shipwright orders (on/off, build days per template in `build_time_days` (only `default` matches a template today), price and material factors, orders per port); `sinking_enabled`, `wreck_persistence_days` and the `order_price_doubloons` group are declared but read by nothing yet (the price is the template's times `order_price_factor`; see `docs/audit/config-defaults.md`). |
| `ship_identity` | Name boards showing the ship's name, their refresh, how far the name is drawn (`name_board_distance`, 64 blocks), whether dye, glow ink, ink sacs and honeycomb paint it (`name_board_dyeable`). |
| `ship_screen` | The ship screen at the helm on/off (off: sneak-use disassembles at once), its reach, how often it refreshes. |
| `ship_decor` | The ship's bell ring time; sleeping in the sea cot, on land and aboard; railings on or off and their collision height (`railings_enabled`, `railing_collision_blocks`). |
| `rigging` | Ratlines on/off; ratline nets on/off, their longest length (32 blocks, up to 64) and flattest pitch, the climbing assist; how many nets one mast hoop holds and how far apart two neighbouring chainplates may be to be netted together; boarding nets along the rail on/off (`boarding_nets`), their longest length, how long they hold a boarder and the cutlass hits that cut one. |
| `wind` | Wind strength range, how fast it changes, weather multipliers, gusts, regional variation, sync interval. |
| `sailing` | Sail force, half-trim factor, rudder strength and turning authority (`rudder_force_factor`, `max_rudder_angle`), keel drag, roll and pitch damping; the boom (`booms`, `boom_min_wind_angle`, `boom_auto_trim`, `boom_hand_hold_ticks`, `gybe_force`); `sails` (yard gaps and lengths, stay length and drop, rope lines and sag, dyeing, banners and their minimum size). |
| `sailing_runtime` | Sailing forces, steering and anchor on/off, sail heel factor, sail pitch factor, turn heel factor, sails needing water, rudder steps, the anchor chain's length (`anchor_chain_length`), draft, scan interval. |
| `stability` | Righting and heel: on/off, righting factor and damping, the heel at which sails spill, pitch righting, the trim cap of the sails (`max_pitch_torque_per_mass`, `max_pitch_degrees`), the heel cap of a turn (`max_turn_heel_degrees`), the auto-ballast (`auto_ballast`, on by default) and its cap. |
| `helm` | `wheel`: steering by turning the wheel (`drag_steering`), mouse and key rates, turns lock to lock, view lock, reach. |
| `oars` | Rowing on/off (`enabled`), each rower's thrust, the bench bonus (1.25), the rowing speed limit (3 blocks a second), the yaw of unequal sides, when the crew ship oars under sail. |
| `anchor_chain` | The anchor's fall and sink speed, raising speed, chain stiffness and damping, holding force, drag and scraping, heel, the sounds and their volumes. |
| `hull_creaking` | Creaking on/off, creaks per second, minimum gap, volume and pitch ranges, the rolling rate that counts. |
| `waves` | Sea state on/off, amplitude and components, wave groups, how fast the state and the wave direction change, heave and torque on ships, spill over low rims, vanilla boats and floating items riding the waves, sync. |
| `hazards` | Waterspouts and whirlpools (`waterspouts`, `whirlpools`: on/off, chances, durations, radii, pull, lift, spin, drag-down, drift, sail damage, per-player cap), spawn distances and interval, ship force scale and mass cap; `kraken` (on/off, chance per day; the elder kraken's chance, water depth and separation; regular-ocean spawns and their chance factor). |
| `crew_stations` | Crew stations on/off, time per trim step, order and acknowledgement radius; `capstan` (crew at the capstan), `course` (the helmsman's course keeping), `job_board` (free hands taking open jobs). |
| `lookout` | Crow's nest lookout on/off, calls on/off, range, scan interval, how long a sighting is remembered, when it is called again, how long its compass mark stays, the land rays. |
| `crew` | Crew size; `wages`, `morale`, `desertion`, `mutiny`, `meals`, `hammock` (players sleeping in hammocks), `hiring`, `walk`, `rail_lean` (idle crew leaning on the rail: on/off, radius, how long, how many per ship, the pause between). |
| `provisions` | Consumption on/off and rate, food and water per crew and day, rum ration and morale, drunkenness, hunger and thirst effects, scurvy, spoilage, water barrel capacity, rain refill, weights. |
| `survival` | `cold_water` (on/off, freeze rate, warm effect length), `swim_hunger` and its multiplier. |
| `sea_chest` | Sea chest on/off, worn speed, sink pull, wind drift and its cap, draft; paddling on/off, speed, backing speed, turn rate, hunger. |
| `flags` | Hoisting delay, flags following the wind (land and ship update intervals), banners as flags, custom faction flags, stacked poles and the pole height limit. |
| `cargo_trade` | Cargo weight on ships, weight factor and interval, the treasure map price; `containers`, `load_levels`, `market`, `market_backend`, `contracts`, `plunder`, `harbor_desks`, `port_fees`. |
| `law` | Criminal score on/off, thresholds, decay, fines (`officer_fines`, cost per point), bounties (navy and player), plunder notices, ransom at a port; `severity` and `repeat_cooldown_seconds` per crime, `world` (crime detection, theft witnesses, navy hostility), `flags` (seeing flags, blown cover), `bounty` (officer turn-ins, notice boards), `notice_board` (the market board's look: `busy_threshold`, `refresh_ticks`), `pirate_turn_in` (rewards per kind). |
| `flags_brig` | False-colours detection (ranges, rates, crow's nest observers), the navy flag's minimum standing, NPC surrender, capturing players, prisoner escapes and interactions. |
| `brig` | Capture threshold, leading distances and speed, cell size, escape chances (alone and in a cell under low crew morale), ransoms, player capture time. |
| `reputation` | Reputation on/off, decay, thresholds (pirates friendly, navy hostile, villagers trading), price swing, the daily village trade cap; `deeds` (what each deed is worth to each side). |
| `careers` | Careers on/off, enlistment, desertion, the officer's reach, name prefixes and titles on ships, prize money; `navy.*` and `infamy.*` (what each rank needs), `letter` (letter of marque), `rewards` (gifts, fee waiver, flag right, navy shipyard prices in `navy_ship_price`, infamy prices), `ship_grants`. |
| `quests` | Quests on/off, offers per port, deadlines, active cap, counts, sea quests, escort rules, the captain hunt radius; `types` (which port kind offers which quest), `rewards`. |
| `world` | `structures.*` (seafarer villages, navy outposts with their garrison, pirate islands with buried treasure, wrecks: on/off, frequency, `spacing` and `separation` in chunks, read when new chunks generate; `loot` and `loot_rolls` for the chests in the ports' buildings; STR8: `level_trails`, `clear_doors`, `piers_end_in_water`, and each port kind's `cold_frequency` for snowy and frozen shores; STR9: `resite_pieces`, `min_port_share`, `max_trail_step_rows`, `trail_slabs`; STR10: `site_search` (`enabled`, `radius`, `step`, `min_score`, `candidates`) and `terraform` (`enabled`, `apron`, `max_fill`, `max_cut`, `max_fill_depth`, `max_basin_cut`, `max_pad_step`); STR11: `seafarer_village.towns`, `town_min_score`, `town_min_share`; STR10b: `town_must_outgrow`; STR13: `hills` (`stairs`, `terraces`, `terrace_cut`, `retaining_walls`); STR217: `terraform.wall_max_rows` (3: the most blocks a retaining wall stands, one block thick against the hill) and `terraform.terrace_depth` (2: how far back the next wall up a taller face stands, a planted terrace between); STR17: `biome_ground`; STR20: `seafarer_village.roads` (`fill_ponds`, `pond_fill_columns`, `road_ends`, `fade_blocks`) and `lava_margin`), `spawn_weights` (only `pirate` is read; the shark's weight lives in `mobs`), `treasure_maps`, `ports` (`names`: ports show their proper names, off shows the readable ids; STR7: where a delivered or arriving ship appears, `ship_clearance`, `berth_depth`, `ship_spot_search`; new ports' `pier_extension` and `carve_berths`; STR16: `basin_slope`, `basin_step`, `basin_floor_finish`; STR17: `apron_width`, `natural_water_only`, `pier_sea_run`; WG8: `sea_connected_only`, `sea_reach_cells`, `sea_check_budget`). |
| `world_simulation` | The off-screen world on/off, convoys and patrols per day, voyage cap, materialize radius, retaliation; `factions`, `lanes`, `voyages`, `materialize` (crews, fighters, guns and shot lockers of NPC ships), `navy` (patrols), `raids`, `captain` (pirate captains at sea). |
| `mobs` | Hostility, detection and fight ranges, duelist behaviour, skill tiers, musket timings and ammo, shove, drops; `pirate`, `sailor`, `navy_soldier`, `navy_officer` (on/off, peaceful), `captain` (pirate captains, duels, drops, respawn), `harbor_master` (also whether the island's fence fears pirates), `sailors` (armed sailors and looks: `arms_enabled`, `armed_fraction`, `musket_share`, `looks_enabled`, `skill`, `infinite_ammo`, `defend_range`, `defend_players`, `hire_confirm_ticks`), `villagers` (the village people: `roles`, `routines`, `vendor_price_scale`, `vendor_buyback`, `respawn_days`, `max_lamps`, `stuck_ticks`, `hire_confirm_ticks`, `voices`, `voice_volume`), `squad` (the outpost's watch), `village_watch` (the village watch: `enabled`, `count`, `town_count`, `musket_share`, `defend_range`, `patrol_from`, `patrol_until`, `respawn_days`, `lantern`, `day_rounds`, `day_round_speed`, `day_pause_ticks`, `day_shift_ticks`, `yield_distance`, `yield_ticks`), `seagulls` (the gulls: `enabled`, `spawn_chance_per_minute`, `max_per_anchor`, `max_near_player`, `follow_ship_blocks`, `feather_chance`, `call_interval_seconds`), `kraken` (with `kraken.elder`, the elder kraken), `shark`; monsters and the mod's people (`monsters_attack_npcs`, `crew_fight_monsters`, `crew_defence_range`, `sharks_attack_npcs`, `kraken_takes_crew`). |
| `melee` | Skill-based sword fighting (`skill_based_combat`, on by default): parry and riposte windows, guard, stamina, stagger, feint recovery, NPC feints and skill, `directional_mode` (declared, no effect yet); `sounds`. |
| `firearms` | Firearms on/off, `fire_on_attack`, ball lifetime and gravity, cooldown, gunpowder use; `aim` (hold and steady times, aimed spread, sneak lowers the gun), `pistol` and `musket` (damage, muzzle velocity, spread, reload, recoil, sound). |
| `combat` | Cannon block damage, rain misfires; `damage_multipliers` (cannon on blocks and entities, firearms). |
| `cannons` | Cannons on/off, damage, muzzle speed, gravity, reload, elevations, traverse (`traverse_step_degrees`, `traverse_max_degrees`, `traverse_ticks`), the shot's clearance of the own hull (`port_clear_blocks`), blocks per hit, recoil and impact, ball lifetime and water, `mobGriefing` and spawn protection, drops, a barrel run into a bulwark (`walls_block_barrel`), glancing hits; guns on wheels (`recoil_blocks`, `crew_runout_ticks`, `handling`, `handling_speed`, `hand_bonus`, `max_hands`, `runout_tolerance`, `loose_guns`, `loose_angle`, `roll_interval`, `recoil_roll_ticks`, `loose_damage`, `loose_drops_item`, `ports_close_in_storm`); `swivel`, `chain_shot`, `grapeshot`, `crew` (loading by the crew, load preference), `npc` (fire at will). |
| `grapple` | Grappling hook on/off, throw speed and arc (`hand_throw_velocity`, `hand_throw_gravity` by hand), rope length, haul force and damping, hold distance and slack, shore haul, entity damage, lost hooks, latching on world blocks and on your own ship, cleats and rings, railings holding the hook and tearing out (`latches_hold`, `railing_break_force`), climbing (`pull_cooldown_ticks`, `rope_climb_step`), hanging and swinging on the rope (`swing`, `swing_push`, `swing_push_sideways`, `swing_max_speed`, `swing_damping`); `launch` (from the musket), `slide` (sliding along a rope). |
| `boarding` | The "Board!" order on/off (`board_order`), the widest gap jumped (`board_gap`, 2), gunners and helmsman staying (`boarders_keep_stations`), the clear deck's hold before "Her deck is yours" (`capture_seconds`), NPC boarding on/off and its delay (`npc_boarding`, `npc_board_delay`), the NPC recall (`npc_recall_outnumbered`, `npc_recall_flooded`), swords from the chests (`take_arms`), the punch (`unarmed_damage`), the crew's sword skill (`crew_skill`), the crossing's fallback (`cross_timeout_ticks`), how often boarders look around (`order_check_ticks`); `plank`: the boarding plank on/off, length, steepest pitch (`max_pitch`, 45 degrees), pick-up, break distance and rise. |
| `apparel` | Armour of the hats, coats, breeches and boots. |
| `chart` | Charts on/off, cell size, sampling radius and interval, shallow depth, the cell cap, opening without the item (`open_without_item`, off by default), marker cap (`max_markers`, 0 = none), zoom-out steps (`max_zoom_out`), ships (`show_ships`), structures (`show_structures`, `ports_always_known`, `structure_reveal_distance`), the land's look (`style`: `INK` with the built cells in colour, the default, `COLOURED` block colours or `PLAIN` ink only; `built_columns` columns that make a cell built; `colour_columns` read per cell side), the held chart (`held_open`); other players are never shown; `tiles` (map tiles). |
| `almanac` | The Captain's Almanac readable on/off (`enabled`), how long a placed tome stays open (`open_ticks`), the last page remembered per player (`remember_page`), the first-join gift (`give_on_first_join`). |
| `advancements` | The mod's advancement criteria on/off (`enabled`; off: none of them fires and no experience is paid) and the multiplier on the experience each advancement pays (`experience_scale`, 1.0). |

**Client config**

| Section | What it controls |
|---|---|
| `audio` | Music on/off and volume, the gap between tracks, shanties aboard; `ambience_volume` scales the gulls and the tavern; `ambience` (`seagull_volume` (0.35), how loud the seagulls' cries and a flock around you are, quiet by default so the shore carries over them; whether gulls exist at all is the server's seagulls group under its mobs section; the tavern's chatter: `tavern`, `tavern_volume`, `tavern_min_residents`). |
| `ship_hud` | The ship HUD on/off, corners of the compass and the hull strip, margin, scale, speed unit. |
| `helm_view` | The rudder angle line at the wheel. |
| `dry_hull_view` | The flood water surface, hiding water plants inside dry hulls. |
| `pump_visuals` | The pump's stroke animation. |
| `bell_visuals` | The bell's swing. |
| `sail_visuals` | Cloth movement on/off, belly, flutter, segments, banner layers on sails. |
| `flag_visuals` | The hoist animation, banners drawn upright. |
| `wind_effects` | The wind streaks: on/off, density, minimum strength, radius, height, life, look (spread, jitter, wobble, puffs, opacity), gust boost. |
| `wave_effects` | Camera sway (off by default), foam, spray, the moving water surface, the wake, how far vanilla boats tilt, waves round posts and wrecks (`obstacle_ring`), the wash up the beach (`shore_runup_blocks`), breaking and lapping waves (`shore_break`), the shore sounds (`shore_sounds`). |
| `hazard_visuals` | Particle density and sounds of waterspouts and whirlpools. |
| `cannon_visuals` | The barrel's tilt animation. |
| `boarding_view` | The boarding plank's placement preview (`preview`: the run outlined green, the cell in the way red). |
| `sea_chest_visuals` | The floating chest's bob. |
| `chart_visuals` | Doodles on the chart; `label_halo`: the outline round names on the chart and map tiles. |
| `melee_input` | Hold-to-thrust and parry-tap thresholds. |
| `melee_hud` | Stamina bar on/off, position, scale, offsets, opacity, fading. |
| `melee_animations` | Sword animations on/off, first-person mode, crouch, fade, layer priority. |
| `firearm_animations` | Pistol and musket animations on/off. |
| `firearm_view` | The musket's zoom while aiming. |
| `career_hud` | The rank box: mode (fade, pinned, hidden), how long it shows, its corner. |
| `almanac_screen` | Page-turn animation length and sound, book size. |

Many defaults are first guesses that need playtesting. [`progress.md`](progress.md) lists the ones to review, and [`audit/config-defaults.md`](audit/config-defaults.md) reviews every value against the design (CFG1). `python3 tools/check_config_docs.py` checks this table against the code.

### Testing note: the performance test (PERF1)

A headless load test measures the server's tick time with ships around a player on a rough sea: the player on a
starter sloop with railings, three ratline nets and a boarding net, six crew (two rowing, two at stations, two leaning
on the rail), and N = 1, 4 and 8 materialised armed NPC ships plus a merchant convoy and a navy patrol, two of them
firing at each other and three pirates boarding the convoy. It is registered only with the switch on, so the normal
suite, CI and releases never run it: `./gradlew :neoforge:runGameTestServer -Ppirates_n_ships.gametest.only=PerformanceGameTests
-Ppirates_n_ships.perf=true` (on Fabric `:fabric:runGameTest` with the same flags; add
`-Ppirates_n_ships.perf.dir=<dir>` for the report directory, default `perf` in the run directory). Each N measures
1200 ticks after settling (the first test of a run also warms the JVM up for 1200 ticks) and writes `perf-N.txt`
(min/median/p95/max tick time per tick and per second, ships, entities by type), `perf-summary.txt` (the cost of one
more ship) and, for N = 8, a stack-sample profile of the mod's and Sable's methods plus vanilla's profiler report
(`profile-n8-1.txt`; the `/perf` recorder's zip goes to `debug/profiling`). The N = 4 test fails when its p95 tick
time is over `perf.budget_ms`. The GameTest server ticks as fast as it can, so 1200 ticks take less than a minute
and the numbers carry the noise of whatever else runs on the machine: run it twice and keep the better run. Findings
and the numbers so far: [`audit/performance.md`](audit/performance.md).

---

## 14. Datapacks

**Definitions** are JSON files under `data/<namespace>/pirates_n_ships/<type>/<name>.json`. A datapack can add entries
in its own namespace, or replace one of ours by shipping a file at the same path. A broken file is logged and skipped.

| Type | Folder | Contents |
|---|---|---|
| Ship templates | `ship_template` | Structure id, name key, helm position, waterline row, bow direction, price. The structures come from WorldEdit schematics in `art/schematics/` through `tools/schem_to_structure.py`. |
| Trade goods | `trade_good` | Item, base price, weight, category, where it is produced. |
| Weapons | `weapon` | Timings, damage, reach, arc, stamina costs and guard values for the fighting system. A weapon whose name matches an item id applies to that item. |

**Tags** you can extend:

| Tag | Effect |
|---|---|
| block `pirates_n_ships:terrain` | Never part of a ship. |
| block `pirates_n_ships:never_assemble` | Never part of a ship. |
| block `pirates_n_ships:watertight`, `not_watertight` | Overrides whether a block keeps water out. |
| item `pirates_n_ships:provisions/preserved` | Food that never spoils. |
| item `pirates_n_ships:provisions/anti_scurvy` | Food that prevents scurvy. |
| item `pirates_n_ships:provisions/rum`, `fresh_water`, `water_barrel` | What counts as rum and as water. |
| item `pirates_n_ships:provisions/excluded` | Food the crew won't eat (rotten flesh and similar). |
| item `pirates_n_ships:flags` | Items that can be hoisted. |
| entity `pirates_n_ships:law_protected` | Hurting these is a crime (villagers, wandering traders). |
| entity `pirates_n_ships:navy` | Navy members (the navy soldier and navy officer). |
| entity `pirates_n_ships:law_enforcers` | Never get a criminal record (iron golems, the navy). |
| entity `pirates_n_ships:not_capturable` | Can't be shackled (bosses). |

Sable reads block weight from its own tags. The mod's blocks are already sorted into `sable:light`, `sable:heavy` and
the like.

---

## 15. What does not exist yet

Checked against the code on 2026-10-09. Everything else in this guide is built and on main.

- **Audio:** the sea music and the creaks exist, but most actions have no sounds of their own yet; that waits for sound files. Every action, its sound today and the recording that would fit are listed in [`audit/sounds.md`](audit/sounds.md), silent ones first.
- **Melee extras:** feints by players and a directional attack and parry mode (optional milestone); the stagger tuning is an open decision.
- **The logbook** named in the design (a record of voyages and deeds) has no block or screen yet.
- **A wanted display** beyond the chat lines and the rank box.
- **Hull paint and trim** (dyeable planks), an optional item in the design.
- **On Fabric:** no config screen without Mod Menu (edit the config files instead), and the Fabric client has not been
  played yet. The Almanac works on both loaders.
