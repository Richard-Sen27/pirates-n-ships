# Playtest: ship templates (work package W0)

The converter, the placement maths, the refusals and the assembly of the starter sloop are covered by 15 JUnit tests
and 5 GameTests. What only a client shows: how the sloop floats, how the turned blocks face, and how it sails.

## Steps
1. **List:** `/pirates ship templates`: one line, `pirates_n_ships:starter_sloop (Starter Sloop): 9×21×29, helm 4 8 22,
   waterline row 2, price 400`.
2. **Place and assemble:** on a shore or a boat at sea level facing open ocean, `/pirates ship place starter_sloop
   assemble`: "Placed Starter Sloop (680 blocks) … bow to the <facing>, waterline at y 62", then "Ship assembled: 680
   blocks"; the sloop 3 blocks ahead, bow away, centred on you, floating roughly at the wale (say how far it settles up
   or down), the hold dry.
3. **Rig:** figurehead, nameplate, helm, winch, capstan and pump face sensibly after rotation; try all four facings
   without `assemble` and note any block that faces wrong (the cleat and the capstan are unchecked).
4. **Sailing:** board, use the sail winch (furled, half, full), set a wind with `/pirates wind set <from> 8`: the ship
   moves and the helm steers; optional jib with a rope from the head cleat above the upper yard to the bowsprit cleat.
5. **Refusal:** `/pirates ship place starter_sloop` facing land: "Something is in the way at x y z (add force …)"; on
   open water without `assemble` the hull stands in the water with a dry hold and helm-use assembles it.

## Basic sloop (W0b)
`starter_sloop_basic` is the same 9×21×29 hull with the helm at 4 8 22, but less fitted out: no cleats (so no jib
rope), the two yards one block forward in front of an unbroken mast, and three extra planks closing the stern of the
hold (row 2). Covered by the converter check and 2 GameTests (palette and helm; place and assemble facing north).
1. `/pirates ship templates` now lists two lines; the new one is `pirates_n_ships:starter_sloop_basic (Starter Sloop
   (basic)): 9×21×29, helm 4 8 22, waterline row 2, price 300`.
2. On open water, `/pirates ship place starter_sloop_basic assemble`: "Placed Starter Sloop (basic) (682 blocks) …",
   then "Ship assembled: 682 blocks". On board: the helm, the two yards (with sails), the winch, capstan, pump,
   flagpole, figurehead and nameplate, and no cleats. It floats like the full sloop and the hold is dry.
3. It sails: winch the sails out, set `/pirates wind set <from> 8`, and the ship moves and steers with the helm. Check
   that the forward-shifted yards still carry and show their sails.

## SW1: shipwright orders
A seafarer village's harbor master's desk has an **Orders** tab: the ship templates with their price (template price ×
`ships.order_price_factor`), build days (`ships.build_time_days.default` per 500 blocks) and materials (a log per 20
blocks, a wool per sail yard, × `ships.order_materials_factor`). Ordering gives a **Ship Receipt**; using the desk
with it once the ship is ready puts the ship, assembled and yours, at a free berth of the village pier. Covered by
JUnit (maths, berth geometry, codecs, tooltip states) and 4 GameTests (order, early pickup, berth 1, berth 2, no free
berth, order limit, lost order, other port kinds, toggle off). What only a client shows: the tab, the tooltip, and
how the ship lies at a generated pier.

Prepare: a new world (or find a village with `/locate structure pirates_n_ships:seafarer_village`), creative or
survival with 1000 doubloons, 128 logs (any kind) and 64 wool (any colour) in the inventory.
1. **Tab:** use the village's harbor master's desk. The market screen shows a third tab, **Orders**. It lists
   "Starter Sloop" (400 doubloons, 1.4 days, 34 logs, 16 wool) and "Starter Sloop (basic)" (300 doubloons, 1.4 days,
   35 logs, 16 wool), the heading "The shipwright builds (0 of 3 slipways taken)", and "Your orders: No orders here".
   With too few logs the materials line turns red and the Order button is grey with a tooltip saying what you need.
   At a pirate island's or a navy outpost's desk there is no Orders tab.
2. **Order:** click Order on the basic sloop. Status line "Ordered: Starter Sloop (basic), ready in 1.4 days. Keep the
   receipt"; 300 doubloons, 35 logs and 16 wool are gone; a Ship Receipt (paper icon, placeholder) is in the
   inventory; "Your orders" lists it with "ready in 1.4 days"; the heading says 1 of 3.
3. **Tooltip:** hover the receipt: "Starter Sloop (basic) at Village <x> <z>", "Ready in 1.4 days" (yellow), "Hand it
   in at the village's harbor master's desk". `/time add 12000` and hover again: about 0.9 days.
4. **Too early:** hold the receipt and use the desk: chat "Not ready: 0.9 days to go"; the receipt stays.
5. **Finish:** `/pirates ship orders` lists "<id>: Starter Sloop (basic) for <you>, ready in 0.9 days".
   `/pirates ship orders finish <id>` (tab-completes): "Order <id> (Starter Sloop (basic) at Village …) is ready for
   pickup". (The receipt's tooltip updates the next time you use the desk with it.)
6. **Pickup:** use the desk with the receipt: chat "Your Starter Sloop (basic) lies at berth 1"; the receipt is gone;
   the sloop floats beside the pier with one water column between hull and pier, bow pointing seaward along the pier,
   assembled (the helm takes the wheel). `/pirates ship info` on board names it; the owner is you (crew commands work).
   Report: does it lie at the pier or was it slid seaward (up to 16 blocks when the quay or beach is in the way)? Is it
   on the side away from the pier? Does it bump the pier when it settles?
7. **Second ship:** order again, finish, pick up: "… lies at berth 2", on the other side of the pier.
8. **Both berths full:** a third order, finish, pickup: "No berth is free; come back later"; the receipt stays and
   `/pirates ship orders` still lists the order. Sail one ship away (or disassemble it) and pick up again: it works.
9. **Limit:** with three open orders the Order button is grey ("All slipways are taken; come back later").
10. **Config off:** set `ships.shipwright_orders = false` (server config): the Orders tab says "The shipwright takes no
    orders" and lists nothing; an open order can still be picked up. Turn it back on.
11. **Lost order:** not needed in game (covered by a GameTest): a receipt whose port record is gone says "This order
    was lost" and stays.

## TPL3: the sloops follow the yard rule, the jib kept

`starter_sloop`, `navy_sloop_armed` and `pirate_sloop_armed` now carry both yards one block **forward** of the mast
(z 12, the mast at z 13), the mast one unbroken column of logs, and the jib's cleats in the yards' column: the head
cleat right above the upper yard [4, 17, 12], the clew cleat right below the lower yard [4, 9, 12], the tack on the
bowsprit one block in from its tip [4, 7, 1]. The rule change behind it: a triangular sail's clew search (from the head
down to the clew) passes yard blocks as well as air and mast; a square sail still needs only air or mast between its
yards' middles.

Prepare: creative, a flat stretch of open sea, `/pirates wind set 180 8` (wind from the south, dead astern of a ship
heading north).
1. **Starter sloop:** stand at the shore facing the sea, `/pirates ship place starter_sloop assemble`.
   - **Expected:** both yards stand in front of the mast (seen from the side, the mast runs straight from the deck to
     the masthead behind them, no yard cuts through it); the head cleat sits on the mast's fore face just above the
     upper yard, the clew cleat just below the lower yard; one cleat on the bowsprit.
2. **Square sail:** use the sail winch to half, then full.
   - **Expected:** the square cloth hangs from the upper yard to the lower one in front of the mast, bellies downwind,
     and does not flicker through the mast more than a real sail would; the ship gathers way as before.
3. **Jib:** take a rope, use it on the head cleat above the upper yard, then on the bowsprit cleat.
   - **Expected:** the rope is used up, a stay runs from the head to the bowsprit, and with the winch at half or full
     the jib's cloth fills the triangle head, bowsprit, clew: its after edge runs straight down past both yards to the
     clew cleat below the lower yard. Both sails draw at once; the square sail does not vanish when the jib is rigged.
     Report how the jib's edge looks where it passes the yards (cloth through the yard beam, a gap, z-fighting).
4. **Navy armed sloop:** `/pirates ship place navy_sloop_armed assemble` beside it, repeat steps 2 and 3.
   - **Expected:** as on the starter sloop; the crow's nest on the mast top, the ratlines untouched by the cloth.
5. **Lookout's climb:** on the navy sloop walk up the port ratlines from the quarterdeck toward the bow without
   jumping, into the top sloped net beside the mast (right above and behind the upper yard's end), face the mast, push
   forward up the hung net and step sideways into the crow's nest.
   - **Expected:** a continuous climb without a jump; the top sloped net stays put (it stands on the net below it, the
     yard is now in front of it); nothing blocks the way into the nest.
6. **Pirate armed sloop:** `/pirates ship place pirate_sloop_armed assemble`: the same rig as the navy sloop.
7. **NPC ships:** `/pirates world voyages` and spawn or meet a navy patrol (`/pirates world materialize` near one):
   its yards stand forward of the mast, its lookout climbs to the nest.

Report: a screenshot of each sloop from the side with both sails set, one of the jib's edge passing the yards, and
`latest.log`.

## SHIP1: the brig

A second, larger template: the two-masted `brig` (shipwright, 725 doubloons) and the armed `navy_brig_armed` and
`pirate_brig_armed` (NPC patrols and raiders). Design and renders: `art/README.md` "The brig (SHIP1)",
`art/renders/ships/brig_*.png`.

Prepare: creative, open sea at least 40 blocks across, `/pirates wind set 180 8` (from the south).
1. **Place:** stand at the shore facing north, `/pirates ship place brig assemble`.
   - **Expected:** a 32-block brig appears ahead of you and floats level (no list, no trim) with the gun port lids
     shut a little above the water; nothing dark or wet in the hold (look down the three hatches on the gun deck).
2. **Look round:** walk the weather deck, down each companion (forward and abaft the main mast) to the gun deck, down a hatch ladder into each
   hold, back up, up the stairs to the quarterdeck, into the cabin.
   - **Expected:** every stair is walkable without a jump; the railing runs round the weather deck with a wide port
     and a gate on each side; the rope railing along the quarterdeck's break; the cabin's stern windows, chart table
     and sea chest; the brig cell with its door at the after end of the gun deck; the hammocks and the galley. Report
     anything that looks wrong (a gap in the rail, a post where none belongs, a lintel cutting a gun's barrel).
3. **Sail:** use each sail winch (abaft each mast) to full; rig the jib with a rope from the head cleat high on the
   fore mast to the bowsprit cleat; take the helm.
   - **Expected:** four square sails (two per mast) and the jib draw; she gathers way before the wind and answers the
     helm, a little slower to turn than the sloop.
4. **Anchor:** use the capstan forward.
   - **Expected:** the anchor drops on the side nearer the capstan and holds; using it again weighs it.
5. **Navy brig:** `/pirates ship place navy_brig_armed assemble` beside her.
   - **Expected:** eight carriage guns on the gun deck behind open ports; four shot barrels between them; two swivel
     guns on the quarterdeck rails; the crow's nest on the main masthead and on each side three ratline nets from
     iron latches on the rail abaft the main mast fanning up to a hoop under the nest, clear of the main sails when set.
6. **Climb:** stand on the deck beside a latch, look at the main mast and hold forward.
   - **Expected:** the net carries you up to the hoop and you step over into the crow's nest without jumping; walk
     back out over the hoop, let go and the net brings you down to the rail.
7. **Guns:** load a gun (powder, then a ball) and fire it.
   - **Expected:** the ball leaves through the port; the lid stays open.
8. **Crew:** hire eight hands, assign them with the whistle to the helm, both winches, the capstan, the pump, two guns
   and the nest.
   - **Expected:** each walks to his station (down a companion for the gun deck); the lookout is put in the nest. At
     night every hand finds a hammock.
9. **Order:** at a seafarer village's harbor master's desk, Orders tab.
   - **Expected:** the Brig is listed at 725 doubloons with more build days and materials than the sloop; at pickup
     she appears at a free berth (STR7's berth depth applies; report if she is placed over the quay or the beach).
10. **NPC ships:** meet navy patrols and pirate raiders (`/pirates world voyages spawn near patrol`).
   - **Expected:** some sail the armed brig; she sails and her lookout sits in the nest.

Report: screenshots from the side, from the bow and of the deck, one of the nets with the sails set, and `latest.log`.

## SHIP3: ratline nets on every template and a detail pass

The armed sloops drop RL1's ladder ratlines for RL2 ratline nets strung from railing latches to mast hoops, as on the
armed brigs; every template got a detail pass from the mod's own blocks. Headless: the nets of every template with a
nest are strung on placement and a mock player climbs one into the nest and back down (`ShipNetClimbGameTests`, all
four armed templates), the nets stand on the assembled navy sloop (`ArmedShipGameTests`), their cells are free and
clear of the cloth and the jib (`ArmedSloopLayoutTest`, `BrigLayoutTest`), the trim and floating tests pass. What needs
eyes is how it looks and feels.

Prepare: creative, a flat stretch of open sea, daytime and then night (`/time set night`), `/pirates wind set 180 8`.
1. **Starter sloop:** `/pirates ship place starter_sloop assemble`.
   - **Expected:** dark oak railings with turned posts round the forecastle and the quarterdeck (no spruce fences),
     ship's lanterns standing on the rails' end posts (forecastle aft corners, taffrail corners) and lit at night; the
     ship's bell on the mast's fore face over the hatch; two rope coils on the forecastle either side of the capstan;
     mooring rings on the bulwark abaft the waist and on the stem head; a second hatch (cargo grating) abaft the winch.
     The transom shows three stern windows over three joined name boards; the lion figurehead under the bowsprit faces
     forward. No ladder ratlines anywhere.
2. **The cabin:** go in by the cabin door.
   - **Expected:** two hammocks fore and aft against the sides, each hung between a crate and the transom; a chart
     table and a pantry either side of the sea chest at the back; a lantern on each side wall; the walk from the door
     to the chest stays free. Lie in a hammock at night: you sleep (or the "not tired" message), you can get out.
3. **The hold:** go down the ladder by the mast.
   - **Expected:** two lanterns on the sides under the deck (above your head), crates and barrels both sides aft,
     the water barrel; nothing in the way from the ladder.
4. **The bell:** use the bell. **Expected:** it swings and rings.
5. **Navy armed sloop:** `/pirates ship place navy_sloop_armed assemble` beside it.
   - **Expected:** on each side three iron latches on the quarterdeck's side rail (z 19, 21, 23 of the template, the
     three forward rail blocks beside the cabin) and one net sheet from them up to a mast hoop under the crow's nest;
     the net stands behind the square sail (set the sail: the cloth never passes through the net) and clear of the jib;
     the flag on its staff on the taffrail.
6. **Climb as a player:** step from the quarterdeck onto the port rail by a latch, walk forward into the net and hold
   forward.
   - **Expected:** the net carries you up to the hoop and over the top you step into the nest without a jump; walk back
     out over the hoop and the net catches you and lets you down to the rail. Sneak on the rail: you stand, the net
     lets go.
7. **Under way:** sail at half sail and climb again. **Expected:** as at rest, the ship carries you.
8. **Pirate armed sloop and the brigs:** `/pirates ship place pirate_sloop_armed assemble`, then `brig`,
   `navy_brig_armed` and `pirate_brig_armed` in turn.
   - **Expected:** the pirate sloop like the navy sloop; the brigs as before, plus ship's lanterns on the bulkheads in
     each hold room (top row, on the centre line beside the ladders), two rope coils either side of the flag pedestal,
     mooring rings beside the knighthead and on the taffrail's quarters. The brigs' nets climb as before (step 6 from a
     quarterdeck latch).
9. **NPC lookout:** materialise a navy patrol (or meet one) on the armed sloop and on the armed brig.
   - **Expected:** a lookout sits in the crow's nest; the nets hang from latch to hoop on both sides.
10. **Look for z-fighting** on the stern windows, the name boards, the lanterns on the posts and the latches on the
    rails, and for a ship that floats level at rest (no list) with her waterline where it was.

Report: a screenshot of each template from the quarter, one of the sloop's cabin, one of a net from the deck, and
`latest.log` (a "net … was not strung" warning is a bug).

## SHIP4a: the cutter

A small, fast single-masted ship: a boomed mainsail abaft the mast and a jib forward of it, both rigged by the
template when she is placed (`ShipTemplate.stays`, new), a crow's nest with a fan of three ratline nets a side, SHIP3's
detail set; 250 doubloons at the shipwright. The armed navy and pirate cutters add a cannon a side behind an open
bulwark port, a shot locker in the hold and two swivels on the taffrail; patrols, raiders and pirate captains draw them
by weight (`world_simulation.navy.*_weight`, `world_simulation.raids.*_weight`: sloop 2, brig 2, cutter 1).
Headless: `CutterLayoutTest` (layout, nets, sails, price), `CutterGameTests` (placing north and east, the rest trim,
a beam reach on both tacks, paths, a patrol on her, the shipwright's list), `ShipNetClimbGameTests` (all three cutters).

Prepare: creative, a flat stretch of open sea, `/pirates wind set 90 8` (from the east).
1. **Place:** `/pirates ship templates` lists `cutter (Cutter): 7×22×21, helm 3 8 16, waterline row 3, price 250` and
   the two armed ones (price 0). `/pirates ship place cutter assemble`.
   - **Expected:** the cutter floats level with three and a half rows of hull under water (the wale at the surface,
     the main deck about half a block over it), no list. The mainsail stands abaft the mast from the head cleat high on the mast to the tack cleat on the post at the
     taffrail, the boom on the mast over the quarterdeck; the jib from the mast to the bowsprit. No "stay … was not
     rigged" or "net … was not strung" warning in `latest.log`.
2. **Set sail:** use the sail winch abaft the mast (full).
   - **Expected:** both sails fill. With the wind on the beam the boom swings out to leeward (about 45°), the sheet
     rope from the boom's end to the tack cleat follows it; the cloth bellies to leeward. Steer through the wind
     (tack) and then away from it until the wind crosses the stern (gybe): the boom crosses over each time, with a bang
     on the gybe. Use the boom by hand: it steps 15° per click (sneak to centre) and the crew leaves it for 30 s.
3. **Speed against the sloop:** place `starter_sloop` beside her, set all her sails, and sail both on each point of
   sail (close-hauled about 50° off the wind, beam reach, broad reach, dead run) in wind 8.
   - **Expected:** report the speed of each (F3 or the ship info) on each point. The cutter should point higher than the
     sloop (the sloop's square sail does nothing close-hauled) and hold her own on a reach; on a dead run the sloop may
     be quicker.
4. **The nets and the nest:** step from the quarterdeck onto the side rail by a latch and walk forward into the net.
   - **Expected:** it carries you up to the hoop under the crow's nest and you step into the nest; back out over the
     hoop the net lets you down. Set the sails and watch the mainsail with the boom out: the cloth may touch the lee
     nets when the boom is far out (shrouds on a real cutter do the same); report whether it looks wrong.
5. **Below and aft:** the hatch and ladder forward of the mast into the hold (cargo, the water barrel, two lanterns);
   the cabin door under the quarterdeck: two hammocks, the chart table, the sea chest, the pantry, lanterns; the helm on
   the quarterdeck, the bell on the mast's after face, the flag on its staff at the taffrail's port side.
6. **The armed cutters:** `/pirates ship place navy_cutter_armed assemble` and `pirate_cutter_armed`.
   - **Expected:** one cannon a side in the waist behind an open bulwark port; a barrel (shot locker) in the hold under
     the deck's middle; swivel guns on the taffrail's corners. Load and fire a gun: the ball leaves through the port.
7. **A patrol on a cutter:** in a server config set `world_simulation.navy.sloop_weight` and `brig_weight` to 0, then
   `/pirates world voyages spawn near patrol` (or wait for a patrol).
   - **Expected:** a navy cutter appears with both guns loaded, a lookout in the nest, the helm manned, and sails off
     with both sails set. The same for a raid with `world_simulation.raids.*_weight`.
8. **Order one:** at a seafarer village's harbor master's desk the **Orders** tab lists the Cutter at 250 doubloons;
   order, finish with `/pirates ship orders finish <id>` and pick her up: she lies at the berth with both sails rigged.

Report: screenshots of the cutter from the quarter, with the boom out on each tack, and the speeds of step 3.
## SHIP4b: the merchant cog

A new template, `merchant_cog`: 11 wide, 26 long, a deep hold in two rooms stowed with crates and barrels, a
forecastle, a sterncastle with the cabin and the helm, one square sail and a small jib, a crow's nest with ratline
nets, no guns; sold at the shipwright (625) and sailed by the merchant convoys. Headless: placed and assembled with
her six nets, afloat 4.95 rows deep, roll 0.00°, pitch 0.63°, righting from 12° of heel, 0.17 blocks/s on a beam
reach in wind 6 against the sloop's 0.26, a convoy materialised on her with its cargo in two crates, a mock player up
a net into the nest, every station reachable from the helm, ordered and picked up (`MerchantCogGameTests`,
`MerchantCogLayoutTest`). What needs eyes is how she looks, sails and feels.

Prepare: creative, a flat stretch of open sea at least 8 deep, daytime, `/pirates wind set 180 6`.
1. **Place her:** `/pirates ship place merchant_cog assemble`.
   - **Expected:** a broad, high-sided hull (dark oak, a stripped log wale at the waterline, a spruce stripe at the
     deck) with a small railed forecastle forward and a higher sterncastle aft; she settles upright with her wale at the
     water and the main deck about a row and a half above it; no list.
2. **The hold and cargo:** go down the hatch by the mast and the hatch abaft the bulkhead.
   - **Expected:** two rooms divided by a bulkhead, each with a ladder, a lantern over the centre lane, crates two high
     and barrels along both sides, the lane free; open a crate: empty.
3. **The cabin and the castle:** in by the door under the castle, then up either stair to the castle deck.
   - **Expected:** two hammocks against the sides, chart table, sea chest and pantry at the back, a water barrel and a
     barrel by the door, lanterns on the walls, three stern windows; on the castle the helm, the ensign staff on the
     taffrail and lanterns on the rail's posts at the taffrail's quarters.
4. **Her speed against the sloop:** place a starter sloop 30 blocks beside her, set the square sail of both at the
   winch, wind on the beam (`/pirates wind set <heading + 90> 6`).
   - **Expected:** both make way; the cog clearly slower (about two thirds of the sloop's speed) and slower to gather
     way; she heels a little and stands up again when furled. Rig the jib (rope from the head cleat above the upper yard
     to the bowsprit cleat): it sets.
5. **The nets and the nest:** step from the castle deck onto the side rail by a latch and walk forward into the net.
   - **Expected:** three nets a side from the castle rails to a hoop under the nest, behind the square sail (set it:
     the cloth never touches a net); the net carries you up, you step into the nest, and back out the net lets you down.
6. **A convoy on a cog:** `/pirates world voyages spawn near convoy` (or meet one at sea).
   - **Expected:** she is a merchant cog under the merchant flag; armed sailors on deck, a lookout in the nest; her hold
     has the convoy's goods in one or more crates or barrels; boarding and taking cargo works as on the other hulls.
7. **Order her:** at a seafarer village's harbour desk, Orders tab.
   - **Expected:** "Merchant Cog" for 625 doubloons, 53 logs and 20 wool; once built she is delivered at a berth. She is
     11 wide, two wider than the brig the berths were carved for: report if she is delivered over the quay or the beach
     or refused where a brig is not.

Report: screenshots from the quarter, the bow, of the hold and the cabin, of a net with the sail set, the speeds seen
in step 4 (the ship HUD), and `latest.log`.

## SHIP5: fuller sail plans, jibs and booms on every ship

Setup: creative world, `/pirates wind set 90 6` (wind from the east, moderate), stand on a shore facing north.

1. **Every ship shows her triangular sails:** place each with `/pirates ship place <name> assemble`
   (`starter_sloop`, `starter_sloop_basic`, `navy_sloop_armed`, `brig`, `navy_brig_armed`, `cutter`, `navy_cutter_armed`,
   `merchant_cog`) and set all sails at the winch.
   - **Expected:** the sloops show the square sail, a jib to the bowsprit and a boomed mainsail abaft the mast; the
     basic sloop the square sail and a jib; the brigs four square sails, a jib and a boomed spanker aft, the flag on the
     foremast head; the cutters a boomed mainsail to the boomkin over the transom, a jib to the bowsprit's tip and a
     staysail just to port of the jib; the cog her square sail and a jib. Each stay is drawn as a rope from head to tack.
2. **Set and furl at the winch:** cycle the winch through furled, half and full.
   - **Expected:** every sail, the triangular ones included, follows; furled jibs bundle along the stay.
3. **Faster on a reach:** sail the starter sloop and the cutter with the wind on the beam; read the speed on the ship HUD.
   - **Expected:** the sloop clearly faster than before SHIP5 (see docs/audit/sail-plans.md for the measured
     numbers); the boom swings out to leeward on its own on either tack.
4. **Nothing clips:** walk the quarterdeck under each boom, look along the nets with the sails set.
   - **Expected:** no boom or foot of a sail through a head on the quarterdeck or through the helmsman; the jib and the
     square sail never run through each other; the cutter's staysail and jib do not cut through each other on either
     tack (report a screenshot if they do, they stand one block apart); with a boom far out to leeward its sail may lie
     against the lee nets (as the cutter's always did).
5. **The guns still fire clear:** on `navy_sloop_armed` and `navy_brig_armed`, fire a broadside at each elevation.
   - **Expected:** every shot leaves through its port; no ball hits the rigging blocks.

Report: screenshots of every ship with all sail set (bow quarter), the HUD speeds of step 3, and `latest.log`.
