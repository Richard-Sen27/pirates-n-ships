# Playtest: village life

## LIFE1: the village people, their day, hiring and the stalls

Setup: a new world (or chunks not generated yet), `/locate structure pirates_n_ships:seafarer_village`, fly there.
Operators can put any role down with `/pirates village spawn <role>`; `/time set` moves the day.

1. **Who lives here.** Walk the village by day (`/time set 2000`).
   - Expected: one person per building, each in the outfit of the trade (see `art/README.md`, "Village people's
     outfits"): villagers in felt caps at the cottages, a fishwife in a checked scarf and white apron, an old net mender
     in a green cap under the net loft, a dockhand in a grey bandana in the warehouse, a shipwright in a leather apron,
     an innkeeper in a red waistcoat behind the bar, a lamplighter in a grey coat at the beacon tower, vendors in straw
     hats at the fish market and at both stalls of the market square. The harbor master is at his desk as before.
   - Check: textures sit right on the sailor's model (cap cubes, shawl, aprons, skirts); the innkeeper's cap cubes are
     invisible (no floating hat). Screenshot each role front and back.
2. **Work.** Stand near the fisher's cottage at `/time set 1000`, then `/time set 6000`.
   - Expected: the fishwife works (the `work` animation) at the drying rack in her yard, then walks to the fish
     market and works beside the vendor. Others work at their benches, crates, nets, the hull, the bar.
3. **Dusk.** `/time set 11000`.
   - Expected: villagers walk to the tavern or inn and sit on its chairs (the `sit` animation, hips on the stair, not
     floating or sunk), or on a square's bench or their own chair. The innkeeper stays at the bar.
   - Check the sitting height and facing (towards the table, away from the stair's back).
4. **Night.** `/time set 14000`.
   - Expected: everybody goes to a bed and lies on it (the `sleep` animation) along the bed, head on the pillow
     half; a villager whose bed is upstairs climbs or steps up after about ten seconds. Without a free bed they stand
     at home. Check that sleepers neither sink into the mattress nor float above it.
5. **Lamps.** `/time set 11500` near the beacon tower, then `/time set 22600`.
   - Expected: the lamplighter carries a lantern from lamp post to lamp post, pausing at each with the work animation,
     then goes back to the tower and puts the lantern away. (Lanterns cannot be lit or put out in vanilla.)
6. **Monsters.** Spawn a zombie next to a villager at night (`/summon zombie`).
   - Expected: the zombie hunts the villager; the villager gets up from bed or bench and runs; afterwards it goes back
     to its routine.
7. **Stalls.** By day, use the fish market's vendor, both market square vendors and a shipwright.
   - Expected: the market screen opens with that stall's wares only (fish market: cod, salted fish; provisions: salt
     pork, hardtack, rum; chandler: rope, cloth, nails; shipwright: hull patch, toolkit). Buy and sell; the purse and
     inventory change; the toolkit cannot be sold back. Walk away: the screen closes. At night: "The stall's shut".
   - Check the free 2×2 paved corner south of the west stall (for the notice board) and that the stalls look right.
8. **Hiring.** Moor your own ship with a free hammock at the village's pier, then sneak-use the dockhand twice.
   - Expected: the first names the fee (10), the second hires; the dockhand is gone from the village and stands on
     your deck in the dockhand's clothes, with its name. After three days a new dockhand works at the warehouse
     (`/pirates village respawn` after `/time add 72000` to check quickly).
9. **Config.** `mobs.villagers.routines` off: villagers stroll. `roles` off: new villages get plain villagers only.

Report: screenshots of every outfit, the sitting and sleeping poses, the market screen of a stall; any villager
stuck (where, which role, which time); `logs/latest.log`.

## LIFE4: looks, more roles, children and the market visit

Setup: a new world or ungenerated chunks (villages generated before LIFE4 keep their people), `/locate structure
pirates_n_ships:seafarer_village`. `/pirates village spawn <role> [look]` puts any role (`chaplain`, `cooper`,
`washerwoman`, `old_salt`, `serving_maid`, `fisherman`, `child`) in look 0, 1 or 2 where you stand.

1. **Looks.** Spawn every role in each look in a row (`/pirates village spawn fishwife 0`, `... 1`, `... 2`, ...).
   - Expected: the three looks of a role wear the same clothes but differ in skin, hair, beard or age and shirt or
     skirt colour (table in `art/README.md`, "Villager looks, more roles and children"). The detail cubes (neckerchief,
     cuffs, buckles) match each look's colours; no floating or missing cap on the chaplain and the serving maid (both
     bareheaded, the maid with a red ribbon painted in her hair).
   - In a generated village two villagers of the same trade (two vendors, the houses' villagers) mostly look different.
   - Screenshot every role front and back, and the 45 sheets as a row if you can.
2. **The new roles at work.** `/time set 2000` in a village with a chapel, a tavern, an inn, a warehouse, a well square
   and a pier.
   - Chaplain beside the chapel's lectern (east of it) facing the pews, work pose. Cooper at the warehouse's barrels
     (north-east corner inside). Washerwoman at the well of the square, south of it, facing the well. Old salt seated on
     a tavern chair with a bottle of rum in hand (check the bottle sits in the hand, not through the leg). Serving maid
     at the inn's bar, then at a table every 2000 ticks. Fisherman at the pier's seaward end facing the sea, a fishing
     rod in hand in the work pose (check the rod reads as fishing, not as stabbing).
   - `/time set 7000`: the washerwoman at a laundry line if one stands within 32 blocks; the fisherman at the net in
     his cottage's yard, the rod put away; the chaplain strolling about the nearest square.
   - `/time set 11500`: the chaplain sits in a pew facing the altar.
3. **Children.** Find the village's child (half size, small red cap and smock).
   - Expected: half the height of a grown-up, held items and shadow small too; the name tag just above its head.
     At 2000 it runs about the nearest square within a few blocks, at 6000 stands by the market, at 14000 lies in a
     free bed of its house or stands at its doorstep. It never works at a station; talking gives a child's line;
     sneak-using it says it is too young to sign on (twice: never hired).
4. **Market visit.** `/time set 5000` and watch the market square and the fish market until 9000.
   - Expected: one by one the villagers without a stall (not the vendors, the shipwright or children) walk to a stall,
     stand on the customers' side facing the counter for about 15 seconds (`market_visit_ticks` 300), then go back to
     their day. Never more than three at one place; each goes once a day.
5. **Config.** `mobs.villagers.extra_roles` off: new villages get only LIFE1's roles and none of the new ones moves
   in again. `children` 0 or 2. `looks` off: every new villager wears look 0. `market_visits` off: no visits.
6. **Hiring.** Hire a cooper (any look) onto your ship: he boards in the cooper's clothes (in look 0 until the crew
   outfits carry the look, MOB5).

Report: screenshots of the looks, the rod, the bottle, a child next to a grown-up, a crowd at a stall; any villager
stuck (role, place, time); `logs/latest.log`.

## LIFE5: own geometry for women, elders and children

Setup: any world (LIFE5 changes only the client model and the sheets, existing villagers pick it up).
`/pirates village spawn <role> <look>` puts a role down in look 0, 1 or 2. Renders to compare with: `art/renders/villager_<role>_<look>.png`
and `art/renders/sailor_3.png`.

1. **Every role and look with its bones.** Spawn each in a row and compare with the table:

   | role | look 0 | look 1 | look 2 |
   |---|---|---|---|
   | villager | none | none | stoop |
   | fishwife | skirt, headscarf (blue checks), shawl | same | same + stoop |
   | net mender | stoop, long grey beard | stoop | none |
   | dockhand, chaplain | none | none | none |
   | shipwright | leather apron bib | bib | bib + stoop |
   | innkeeper, lamplighter, cooper | none | none | stoop |
   | vendor | skirt, straw bonnet with green ribbons, basket on the left arm | same | same + stoop |
   | washerwoman | skirt, white headscarf, apron bib | same | same + stoop |
   | old salt | clay pipe, long white beard, stoop | pipe, long grey beard, stoop | pipe |
   | serving maid | skirt, white bonnet with red ribbons | same | same |
   | fisherman | none | none | stoop, long white beard |
   | child | small cap with bobble, smock | same | same |

   - Expected: only the listed bones show; nobody else (a dockhand, a harbor master, a plain sailor) shows a skirt,
     beard, basket or bonnet floating around them. No painted cap shows under a bonnet, headscarf or small cap.
   - The skirt's colour is the look's (fishwife look 1 red, look 2 brown; washerwoman look 1 red; maid look 2 grey).
2. **Walking.** Follow a fishwife and a vendor walking (`/time set 2000`).
   - Expected: the skirt's lower panels swing with the legs; between them a gap opens at full stride, but no leg
     sticks out through the front or the back of the skirt. The vendor's basket swings with her left arm and stays
     outside the skirt.
3. **Stairs and benches.** Let a woman walk up stairs and sit on a bench at dusk (`/time set 11500`, the market's
   benches or a tavern bench for the serving maid).
   - Expected: sitting, the leg panels lie over the thighs; check how far the skirt's band and the panels' undersides
     sink into the bench (at most about a pixel is expected). On stairs nothing clips more than while walking.
4. **Sleeping.** `/time set 14000`: a fishwife or a washerwoman in bed.
   - Expected: the skirt follows the legs along the bed; the band may dip about a pixel into the mattress.
5. **Elders.** An old salt sitting on the tavern bench with his bottle; the pipe at the left corner of the mouth, the
   long beard over the chest (check the bottle and the beard do not cross badly), the rounded back.
6. **Work poses.** The vendor at her stall and the washerwoman at the well in the work clip: check the basket when the
   vendor's left arm is raised (it rises with the arm).
7. **Hiring.** Hire a fishwife onto your ship (sneak-use twice) and go aboard.
   - Expected: the crew member still wears her skirt, headscarf and shawl (look 0) and swings the skirt walking on deck.
   - Hire a sailor in look 3 (the woman): aboard she keeps her trousers and shows the red dotted headscarf bone.
8. **Children.** A child next to a grown-up: half size with its cap and smock, nothing hanging outside the small model.

Report: screenshots of each role and look front and back, a walking and a sitting woman, a hired fishwife aboard;
anything floating or clipping (role, look, pose); `logs/latest.log`.

## LIFE6: names follow the look

1. `/pirates village spawn <role> <look>` for every role and look 0..2 (fishwife, vendor, washerwoman, serving maid and the
   child's look 1 are women): the name tag's first name is a woman's for those, a man's for the others.
2. At a seafarer village's desk (Crew tab) check today's sailor recruits: after hiring, each one's sheet and name agree
   (look 3, the woman with the headscarf, has a woman's name; the rest men's).
3. At a pirate island's desk hire several recruits: a pistoleer (tricorne, woman) has a woman's name, the others men's.
4. Existing villagers in an old world keep their saved names (no renaming on load).
## LIFE7: work clips that fit the station

Setup: a new world (or a village generated after this build; older villages get the role's default kinds), a seafarer
village and a town (`/locate structure pirates_n_ships:seafarer_village`), creative, `/gamerule doDaylightCycle false`.
Strips of every clip without the game: `art/renders/anim_villager_<kind>.png`.

1. **Morning (`/time set 2000`).** Visit every role at its station:
   - villager at the house bench, vendors at their stalls, the cooper at the barrels, the shipwright at the bench:
     both hands on the top, the right planing; no hand or forearm sinks into the bench or counter.
   - dockhand at the warehouse crates: bends to the top of the crate, lifts to the chest, sets down.
   - net mender: hands in front of the chest pulling the net's lines.
   - fisherman at the pier's end: the rod points out over the water, tip down, a slow lift.
   - fishwife at the drying rack: both arms up at the rails.
   - innkeeper and serving maid at the bar: the right hand lifts and tips over the left hand on the counter.
   - chaplain at the lectern: leaning over the book, hands on it, a page turned.
   - washerwoman at the well: bent over, scrubbing; the hands should be over or in the well's rim, not through its side.
   - smith at the anvil (town): the hammer goes up over the head and comes down onto the anvil's top; the hammer's head
     should meet the anvil, not stop in the air above it or go through it.
   - clerk at the ledger shelves: reading standing; then `/time set 3000`: seated at his desk, leaning over the
     ledger with both hands on it (`sit_read`), legs as in the plain sitting pose.
   - lamplighter at the beacon's foot and, at `/time set 11600`, at each lamp post: reaching up to the lantern.
2. **Afternoon (`/time set 7000`).** The fishwife at the fish market's counter (bench clip, hands on the counter), the
   fisherman at the rack in his yard (arms up), the dockhand at the pier's cargo (lifting), the shipwright at the
   hull, the smith at the forge (6000–8000: both hands on the bellows, pulling down), the
   washerwoman at the laundry line (arms up, hanging the washing), the serving maid at the tables (bench clip).
3. **Config.** Set `mobs.villagers.station_animations = false` and wait for a villager to arrive at a station again
   (`/time set 1000`, then `/time set 2000`): every one plays the old hand-over-hand work motion.
4. **Crew untouched.** Hire a villager onto a ship and post it at the helm, a gun and a winch: the ship clips (helm,
   cannon, hand over hand at the winch) as before.

Report: a screenshot per role at each station (front and side), anything that clips through a counter, bench, anvil or
well, a clip that does not fit its station; `logs/latest.log`.
## MOB7: the village watch, villages safe by default

A **new** world (or new chunks: only villages generated with this build get a watch), survival, `/difficulty normal`,
default server config. Find a seafarer village (`/locate structure pirates_n_ships:seafarer_village`).

1. **By day at their posts.** `/time set 2000`, walk into the village. `/pirates village watch` (standing in it) lists
   two watchmen "on duty" with their posts.
   - Expected: one watchman stands on the quay where the street leaves the dock head (beside the barrel and the lantern
     post), looking up the street; one at the mouth of a square (well or market), looking down the street that comes
     in. Both wear the dark blue-grey coat with brass buttons, the broad brown belt and a black cocked hat with a white
     cockade; one or both carry a cutlass or a musket. Each has a sailor's name. They do not stroll about.
   - A village with only a dock head and no square: the second watchman stands one block beside the first.
2. **At night in pairs with lanterns.** `/time set 13000` and follow them.
   - Expected: both get a lantern in the off hand and leave their posts; one leads along the village's streets (one
     point per street piece, the nearest next), the other follows two or three blocks behind; at a lamp post near the
     way the leader stops for about three seconds, then walks on; the round loops. `/time set 23500`: they walk back to
     their posts and the lanterns go away.
   - Check that they do not get stuck on a street piece for long (a blocked stop is skipped after 20 seconds) and do
     not walk into the sea from the pier.
3. **A zombie near a villager.** By night, `/summon zombie` on a street about 20 blocks from a watchman, next to a
   villager.
   - Expected: the watchman runs at it (cutlass) or shoots it (musket) and kills it; the villager runs away. The zombie
     does not go for the villager (it goes for you instead).
4. **A pirate attacking a villager.** `/pirates mob spawn pirate` 15 blocks from a watchman.
   - Expected: with `mobs.pirates_hostile` on (default) the watchman takes the pirate on at once, even before it hurts
     anyone; the villagers run from the pirate.
5. **A passing player is ignored.** Walk past both watchmen, stand next to them for a minute.
   - Expected: they never draw on you. Hit one: he fights back (with `mobs.sailors.defend_players` on).
6. **Respawn after death.** Kill a watchman (`/kill @e[tag=pirates_n_ships.watchman,limit=1,sort=nearest]`), then
   `/pirates village watch`: his slot reads "lost on day N, to be replaced". `/time add 72000` (three days), wait five
   seconds near the post.
   - Expected: a new watchman (another name) stands on that post and the list shows him on duty.
7. **Hiring.** Moor your ship at the village, sneak-use a watchman twice and pay.
   - Expected: he goes aboard in the watch's coat and hat with his weapon; three days later a new watchman stands on
     his post.
8. **Villages intact after three nights.** Leave the game running at the village for three nights (or `/time add`
   with the chunks loaded, standing in the village).
   - Expected: zombies and husks walk about at night, but no villager, harbor master or sailor is hunted or killed by
     them; the watch kills the ones that come near. `/pirates village watch` still lists every watchman on duty (or
     replaced).

Report: screenshots of a watchman front and back by day, the pair walking with lanterns at night, the fight against a
zombie and a pirate, the list before and after a respawn; anything stuck, floating or clipping; `logs/latest.log`.
