# Playtest: cannons (work package G9, milestone 9 first half)

Loading order, aiming, firing, damage, block breaking, the hull breach and the config toggles are covered by 13 JUnit
tests and 11 GameTests. What only a client shows: the feel of aiming and firing, sounds, smoke, recoil, and shots
from a moving ship at another ship.

Setup: `./gradlew :neoforge:runClient`, a world with deep water, two ships (or one ship and a plank wall), cannons,
gunpowder and cannonballs. Please send `latest.log` if anything differs.

## Steps
1. **Placing.** Place a cannon on land facing east. Expected: the barrel points east, wheels at the sides, no missing
   textures; the item shows the model (a placeholder until its Blockbench batch).
2. **Loading.** Empty hand: "Not loaded: put in gunpowder, then a cannonball". Cannonball first: "Powder first, then the
   ball". Gunpowder: "Powder in…", one gunpowder gone. Gunpowder again: "The powder is in…". Cannonball: "Loaded…", a
   metal clunk. Cannonball again: "Already loaded". In creative no items are used.
3. **Aiming.** Sneak-use with an empty hand on the upper half four times: +5, +10, +15, +20, then it stays at +20. On
   the lower half down to −5. The elevation visibly changes the arc.
4. **Firing on land.** A loud shot, a flash, a big smoke puff; the ball flies about 3 blocks per tick and drops slowly;
   a plank wall loses one plank with particles and a splinter sound; stone stays; a zombie dies in one hit (20);
   powder within 5 s: "The barrel is still hot: X s".
5. **Firing into water.** Splash particles and sound; the ball disappears within a few blocks.
6. **From a moving ship.** A cannon on deck facing sideways, sailing: the ball leaves the muzzle (not from behind the
   ship or from far away), fired forward or backward it keeps the ship's speed and lands where you aimed, each shot
   nudges the ship away from the barrel. Say whether `recoil_impulse = 8` is noticeable but not silly.
7. **Hull damage.** At another ship's hull above the waterline: a plank breaks, no water. Just at or below the
   waterline (or a ball landing just short of the hull): a plank breaks, the hold starts flooding, the hull patch
   closes it and the pump drains it. The hit ship gets a small push.
8. **Toggles.** `combat.cannon_block_damage = false`: balls stop at planks without breaking them. `cannons.enabled =
   false`: "Cannons are disabled on this server". `cannons.recoil_impulse = 0`: no push. `cannons.blocks_per_hit = 3`:
   three planks deep.
9. **Crew.** Assign crew to two cannons with the whistle and load only one. The whistle wheel has six sectors with
   "Fire!" on the cannon icon. Choose it: the crew at the loaded gun says "Aye, firing!" and it fires after about half
   a second, the other says "The gun is not loaded, captain!", the action bar reads "Order: fire the cannons (1 crew
   carry it out)", and the whistle's last-order marker stays on the sail order. `/pirates crew order fire` behaves the
   same; aimed at a winch crew it answers "I can't fire the cannons from this station, captain!".
10. **Reload of the world.** A loaded cannon stays loaded; a cannon on a ship keeps its aim after leaving and rejoining.
11. **Sounds.** The shot is heard from a distance (volume 4), subtitle "Cannon fires".

## Also worth a look
- Is 5 s reload right? Is one plank per hit enough, or should a ball at close range go deeper?
- The ball is a large cannonball sprite in flight; say if it should be a sphere.


## P2: two-block cannon and swivel gun (placeholder models until F7g)
1. **Place a cannon** on land facing east: the clicked block holds the carriage front, the rear is one block west, the
   barrel overhangs one block east. With the rear spot blocked, or air under the rear: refused, item kept.
2. **Break the rear** in survival: both halves vanish, one cannon drops; the same from the front. In creative: both
   vanish, no drop.
3. **Use from the rear:** powder, then a ball, on the rear half; sneak-click to aim; fire with an empty hand on the
   rear. The shot leaves about a block ahead of the front block at about 0.9 blocks height. You can't walk over the
   gun; the outline is about 1.25 blocks tall.
4. **On a ship:** place on deck, assemble: both halves move, the model draws across both blocks without gaps or
   flicker at section borders, it fires from the world muzzle while sailing. Disassemble turned 90°: the halves stay
   together and keep facing the right way. Assign crew by clicking the rear: the crew sits beside the gun, not on it,
   and a second crew member is refused.
5. **Swivel on a fence:** hold right-click with an empty hand: the gun turns smoothly with your view (yaw and pitch,
   clamped at −30/+45). Let go while loaded: it fires where it points, the shot is a cannonball sprite, clearly
   shorter range than the cannon, planks intact. Another player sees it turn. Break the fence: the gun drops.
6. **Swivel on a ship:** with the ship turned, the gun still points where you look. While aiming, nothing else gets
   used (doors, items).
7. **Crew:** assign a crew member to a loaded swivel with the whistle, blow "Fire!": it fires after about half a
   second.
8. **Config:** `cannons.swivel.ammo = LEAD_SHOT` takes lead shot and draws it; `blocks_per_hit = 1` breaks planks;
   `enabled = false` makes the gun inert with a message.
9. **Visuals:** the placeholders and the swivel item icon in the GUI and in hand are stand-ins; judge sizes only.

Result (third playtest, 2026-10-07): the large cannon's size is right (two-block carriage, barrel a block ahead); F7g keeps the P2 geometry.

## Q2: world rules, drops and glancing hits
1. `/gamerule mobGriefing false`, fire at a hull: nothing breaks and the ball stops; back to true: the hull breaks.
2. Load a cannon (powder and ball) in survival and break the rear half: one cannon, one gunpowder, one cannonball
   drop; in creative nothing drops.
3. Load a swivel gun and break it, or its fence: swivel, gunpowder and the loaded shot drop.
4. Shoot a hull: the plank items appear beside the hole in the water or air, not inside the ship and not far away;
   holes below the waterline still flood.
5. Fire along a hull side at a shallow angle: the ball pings off and flies on, the hull is intact, and the ball
   looks smooth on the client (say if it sticks at the face for a moment). At about 45° with `blocks_per_hit` 3 two
   blocks break; straight on three.
6. Dedicated server with spawn protection and an op set: a non-op's shots break nothing near spawn, a moored ship
   inside the radius included.

## F7g: the real cannon and swivel gun models
1. **Cannon facing N, E, S and W** on flat land: no gap or seam where the master and rear blocks meet, the barrel
   reaching about 15 px over the block in front, wheels on the ground, nothing cut off, the outline roughly matching
   the model (0..20 px on the master, 0..18 on the rear).
2. **Loading:** powder adds the rammer leaning against the right cheek; the ball shows in the muzzle with a black
   ring; firing goes back to the empty model.
3. **Lighting:** from both sides the rear half (drawn by the master) is lit correctly and does not go dark next to
   solid blocks; from far away or at section borders, say if the barrel or the rear carriage vanishes.
4. **Swivel on a fence:** turn 360° (the yoke turns about the post centre), elevate fully up and down (the trunnions
   stay in the yoke bosses, the barrel never cuts the crossbar), the loaded ball shows at the muzzle.
5. **Both items** in the GUI, hotbar, hand (first and third person), on the ground and in an item frame.


## C9: crew loading
An assembled ship with a manned cannon and a chest within 4 blocks holding 5 gunpowder and 5 cannonballs.
1. **Load!** (gunpowder icon next to Fire! on the whistle): "Aye, loading!", the crew works about 4 s, then the loaded model, the powder and iron-door sounds, the chest down by one of each.
2. **Fire! and auto-reload:** the shot leaves, the crew works again, after 5 s the gun is loaded and the chest down one more; Fire! again shoots; with the chest empty the crew stays idle and Load! says "No powder and shot within reach, captain!".
3. **Fire! during the reload:** it finishes the load and fires, no "not loaded".
4. **Swivel:** loads in about 2 s; with `cannons.swivel.ammo_count` 3 it takes 3 balls and a broken gun returns 3.
5. **Refusals:** a loaded gun ("already loaded"); a chest beyond 4 blocks, on the dock, or with only powder; two cargo crates (powder and balls) work.
6. **Toggles:** `cannons.crew.enabled = false` refuses Load! and skips the reload; `auto_reload = false` leaves the gun empty; `supply_range` changes the reach. Hand-loading still works. The whistle wheel's 7 sectors still read well.

## WS4a: NPC gunnery ("Fire at will")
Two assembled ships about 25 blocks apart on open water. Yours has a cannon facing the other ship (broadside or bow),
a crew member at it and a chest within 4 blocks with 5 gunpowder and 5 cannonballs. The other ship (the dummy) has
no crew and a flagpole flying the Jolly Roger (by hand, or `/pirates flag set <pole pos> jolly_roger`; `/pirates flag strike <pos>` / `raise <pos>` for step 4).
Your own ship flies nothing or a merchant flag.
1. **Fire at will:** whistle, the new "Fire at will" entry (fire-charge icon, 8 sectors now). The crew answers
   "Aye, firing at will!", loads, then every second or so the barrel visibly steps up or down (the wood-knock sound)
   until it is aimed, and fires by itself. Most shots should hit the dummy's hull at 25 blocks; say roughly how many of
   five hit. It keeps firing and reloading until the chest is empty.
2. **The arc:** turn your ship (or the dummy) until the dummy is more than about 15° off the barrel: the crew stops
   firing and the barrel stays; turn back and it resumes. A cannon facing the bow never fires at a ship abeam.
3. **Moving target:** sail the dummy across the barrel at a few blocks per second (or sail your own ship past it):
   the crew still hits now and then (it leads the target). Say whether shots fall short or behind.
4. **Striking the colours:** strike the dummy's flag at its pole: the crew stops within one aim interval (1 s) and
   never fires again while it is struck; raise it again and the crew resumes. Strike your own ship's flag instead:
   your crew holds fire.
5. **Not hostile:** set the dummy to a merchant or navy flag: an unflagged or merchant gunner ignores it. Hoist the
   navy flag on your own ship: it now fires at the Jolly Roger only; hoist the Jolly Roger on yours: it fires at a
   navy or merchant dummy (and you commit the crimes for hitting a merchant, as for any crew shot).
6. **Release crew** on the whistle: the crew leaves the gun and gunnery stops; manning the gun again with "Load!"
   does not restart it until "Fire at will" is given again.
7. **Damage multiplier on your own hull:** swap roles: put a crew and supply on the dummy with its cannon facing your
   ship, fly the Jolly Roger on yours, and `/pirates crew order fire_at_will` standing on the dummy. About half of the
   hits on your hull break a plank (`cannons.npc.npc_block_damage_multiplier` 0.5); set it to 0 and hits only push,
   set it to 1 and every hit breaks one. A plain "Fire!" from your own crew always breaks the full amount.
8. **Toggles:** `cannons.npc.enabled = false`: "Fire at will" is refused ("This gun won't fire, captain!") and nothing
   fires by itself; `arc_degrees`, `engage_range` (the dummy beyond it is ignored), `aim_interval_ticks` (slower
   barrel steps) and `fire_interval_ticks` change what their names say.

## CAN2: the barrel tilts with the elevation
The block model is now only the carriage; the barrel and the quoin (the wedge under the breech) are drawn by a block
entity renderer at the gun's elevation step. Reference: `art/renders/cannon_tilt.png` (0°, 10°, 20°). Place a cannon
on land facing east, stand beside it.
1. **Each step:** sneak-use the upper half six times, then the lower half six times. With the default 6 steps the
   barrel shows −5°, 0°, 5°, 10°, 15°, 20°, matching the action-bar message: the muzzle rises, the breech sinks between
   the cheeks, and the quoin under the breech thins and slides back toward the rear until at 20° the breech lies on
   the low stool bed. At −5° the muzzle dips and the quoin grows under the raised breech. Look closely for the barrel
   or the quoin cutting into the cheeks, the bed or the cap squares at any step; say which step and where.
2. **Smooth tilt:** each step swings over about 6 ticks (0.3 s) instead of jumping; stepping twice quickly carries on
   from where the barrel is, without a jerk.
3. **Facing and light:** place guns facing north, south and west too: the barrel turns with the carriage and always
   points out the muzzle side; under a roof and at night the barrel is as dark as the carriage (no glowing barrel).
4. **Loaded looks:** gunpowder in: the rammer leans on the carriage and a thin light priming quill stands in the vent;
   a cannonball in: the ball sits in the muzzle (and tilts with it); fire: back to the bare barrel. All three looks at
   0° and at 20°.
5. **Item:** the cannon item in the hotbar, in hand and in an item frame still shows the whole gun (barrel level).
6. **Relog and distance:** aim a gun to 15°, leave the world and come back (or walk 10 chunks away and back): the
   barrel shows 15° at once, without swinging up. The raised muzzle does not vanish when only its tip is on screen
   (look past the gun so the carriage is just off screen).
7. **NPC aiming at sea:** on a sailing ship with a crewed cannon and "Fire at will" (WS4a steps above), the barrel
   steps visibly and smoothly while the crew aims, rocks with the ship, and the ball leaves along the drawn barrel.
   A second player watching from another ship sees the same steps.
8. **Toggles (client config):** `cannon_visuals.enabled = false`: every barrel is drawn level (aiming still works,
   only the look stays level); `cannon_visuals.tilt_ticks = 0`: steps jump at once; 20: slow swings. Server
   `cannons.max_elevation_degrees = 30`: the barrel stops tilting at 20° (the model's limit) while the shots still
   go to 30°.

## CAN3: chain shot and grapeshot
New items: Chain Shot (2 iron ingots + 1 chain in a row, gives 2) and Grapeshot (8 iron nuggets around a string, gives 2),
3D item models since ART15 (`art/models/chain_shot.bbmodel`, `grapeshot.bbmodel`). Both load like a cannonball after the powder (the loaded barrel still
shows a round ball). Build a target: a ship (or yards on land) with a full square sail of two 7-wide yards a few
blocks apart, ratlines on the mast, a rope line or a stay between two cleats, and a cannon 10 to 20 blocks off.
1. **Items and recipes (ART15 looks):** both show in the creative tab and the recipe book as 3D models; hover names
   "Chain Shot", "Grapeshot". Chain shot: two dark iron balls joined by three chain links, lying on the slot's
   diagonal (lower left to upper right), the links readable as open loops at 16 px. Grapeshot: a three-quarter view
   like a block: a round wooden sabot, a canvas wrap with a cord tie round the lower tier of balls, four balls on
   top and a cord knot on the rod. In third person the chain shot is held out in the fist with a ball either side of
   the chain, the grapeshot like a small block; in first person both sit low right, wholly in view. On the ground
   and in an item frame both are 3D (the chain shot on the frame's diagonal). Check against `art/renders/chain_shot.png`
   and `grapeshot.png`, and that neither shimmers where the links or the tie meet the balls.
2. **Chain shot through a sail:** load powder and chain shot, aim the barrel through the middle of the full sail and
   fire. Expected: white cloth bits and a wool tearing sound where it passes, a hole about three blocks across in the
   cloth (whole blocks of cloth gone), the cloth block just above each hole showing the frayed foot edge, the shot
   flying on behind the sail. Nothing of the hull breaks, ever. In flight (ART15) the chain shot is its 3D model,
   about a block from ball to ball, tumbling end over end (two turns a second) about the axis across its flight,
   smoothly and without jumps between frames. On a ship: `/pirates ship forces` (or the speed on
   the HUD) shows the sail pushing less than before.
3. **Chain shot at rigging:** fire so the shot passes within a block or so of the rope line or the stay: the rope
   snaps (leash-break sound) and is gone from both cleats; a cut stay takes its triangular sail with it. Shoot at the
   mast near the ratlines: the nets within 1.5 blocks break (they drop as items), the mast stays.
4. **Chain shot range and spread:** at the same elevation, chain shot lands clearly shorter than a ball (about six
   tenths of its speed) and a few shots in a row scatter slightly.
5. **Mending:** wait a minute after a tear: one block of cloth comes back per minute, starting at the top
   (`cannons.chain_shot.mend_ticks`, 0 = never). Breaking and replacing the upper yard gives a whole sail at once.
6. **Furled and reefed:** furl the sail and fire chain shot through where the cloth would hang: nothing tears. Half
   sail: only the drawn upper half can be torn.
7. **Grapeshot:** stand a few mobs (or a second player) on an enemy deck or a platform 6 to 15 blocks in front of a
   cannon loaded with grapeshot and fire: nine small iron balls (ART15: each about a sixth of a block across, much
   smaller than a cannonball; not flat nugget sprites) fly out in a narrow cone, the mobs in the cone take
   3 damage each (one hit per volley per mob), no block breaks and no ship is pushed. A friend standing on your own
   deck right in front of the muzzle is never hit. Beyond about 15 blocks the pellets fall into the sea.
8. **Breaking a loaded gun:** load chain shot (or grapeshot) and break the cannon in survival: you get the cannon,
   one gunpowder and the chain shot (grapeshot) back, not a cannonball.
9. **Crew loading:** put gunpowder, cannonballs, chain shot and grapeshot in a chest by a crewed gun and blow
   "Load!": the crew loads a ball. With server `cannons.crew.load_preference = CHAIN` the crew loads chain shot
   instead; with only grapeshot in the chest it loads grapeshot.
10. **NPC choice:** with "Fire at will" and a mixed locker, a hostile ship with three or more armed mobs or players on
    deck within 24 blocks gets grapeshot; an empty deck gets balls. A navy patrol hunting you (WS4b) with chain shot
    in its locker shoots chain shot while you are under way. A freshly appeared navy or pirate ship's shot locker holds
    2 chain shot and 2 grapeshot beside its balls (`world_simulation.materialize.chain_shot_rounds`, `grapeshot_rounds`).
11. **Toggles:** `cannons.chain_shot.enabled = false` (or `grapeshot.enabled`): the gun answers "This shot is
    disabled on this server" and keeps the powder; `chain_shot.rigging_damage = false`: chain shot tears and cuts
    nothing; `cannon_block_damage = false` or `mobGriefing` off: ratlines survive, cloth and ropes still tear.

## CAN4a: guns on wheels and gun port lids

Covered headlessly: the run-out timing and refusal, lashing by gun port, railing and rope (and casting it off), a
loose gun rolling one block at a time and stopping at a block, hurting and pushing a pig, going over an edge, a lid
shut over a gun by hand (gun refuses, opens, runs out, fires), a heeled hull rolling a loose gun to the rail while a
lashed one stays, a storm shutting the port once and the gunnery and the port order opening it in the storm. What only
a client shows: the carriage jumping back and running out, the lighting of the carriage (now drawn with the barrel),
and the feel of loose guns at sea. Setup: a ship with bulwark gun ports, a gun behind one port, a second gun on an open
stretch of deck, gunpowder, balls, rope, a whistle, a crew member.

1. **Recoil and run-out:** fire the gun behind the port. Expected: the whole gun (carriage, quoin, barrel) jumps back
   about half a block and rolls forward to the port over 4 seconds; loading it at once and firing within those 4 s
   says "The gun has not run out". With a gunner at the gun, "Fire!" waits for the run-out and the run-out takes about
   1.5 s. The ship heels a little with each shot of a broadside, never alarmingly (`cannons.recoil_impulse`).
2. **Lighting:** the carriage looks as it did before (same textures, no darker or missing faces), on land and aboard.
3. **Lashing:** the gun behind the port never rolls. Place the second gun with nothing in front of its muzzle: it is
   loose. Use a rope on it: "The gun is lashed", one rope gone. Sneak-use its rear half with an empty hand: "Lashing
   cast off", the rope comes back. Sneak-use its front still aims.
4. **Loose gun, heel:** with the loose gun across the ship (barrel toward a side), sail so she heels more than 6°
   toward the gun's muzzle or rear (or hold `/pirates waves set rough`). Expected: the gun rolls one block every half
   second to the lee side and stops at the rail or the first block; a crew member or mob standing in its way takes
   4 damage and is shoved aside. Fire a loose gun on a level deck: it rolls back a block or two.
5. **Overboard:** a loose gun at an open deck edge (no rail) rolls over: both halves vanish with a splash and a cannon
   item floats in the sea (`cannons.loose_drops_item = false`: nothing drops).
6. **Crew re-lashing:** put rope in a chest within 4 blocks of the loose gun and post a gunner at it: the gun is lashed
   within half a second, one rope gone from the chest.
7. **Gun port lid:** use the lid of the port in front of the lashed gun with an empty hand. Expected: the lid shuts, the
   gun slides back half a block, firing says "The gun port is closed". Use the lid again: it opens, the gun rolls out
   over 4 s and then fires.
8. **Storm:** `/pirates waves set storm`. Expected: every port of the ship shuts once, the guns run in. Open one by
   hand: it stays open while the storm lasts (the crew never re-closes it). Whistle **Gun ports**: "The crew closes
   the gun ports"; again: "The crew opens the gun ports"; with no gun behind any port: "No gun stands behind a gun
   port". Shut them again and blow **Fire at will** (with a hostile ship near) or **Fire!** at a manned gun: the
   ports open and the guns fire, in the storm. `cannons.ports_close_in_storm = false`: the storm leaves them alone.
9. **Toggles:** `cannons.loose_guns = false`: no gun ever rolls. `cannons.runout_ticks = 0`: the gun fires again as soon
   as it is loaded (and is drawn run out at once).

## CAN4b: training the gun, and shots that clear the gun port

Setup: a creative world, `/pirates ship place navy_brig_armed assemble` and `/pirates ship place navy_sloop_armed assemble`
at sea, gunpowder and cannonballs, a rope, a crew whistle.

1. **Traverse by the rear.** Stand behind a gun on the brig's gun deck. Use the rear half with an empty hand on its
   right side: the gun (carriage and barrel) turns 5° right, smoothly, and the action bar says "Trained 5° to the
   right". The left side turns it left. Hold sprint and use it: three steps at once. Expected: the gun stops at 15°
   either way behind a port ("The gun cannot turn further"); the barrel never pokes into the hull beside the port.
2. **Centre.** Sneak and use the rear of a trained gun: "Trained straight out", the gun turns back. On a gun that is
   straight out with a rope on it, the same sneak-use casts the rope off (CAN4a).
3. **Elevation steps.** Sneak-use the gun's upper half eight times from level: it rises in 5° steps to +20°, and
   lowers to −20°. Expected: on every armed template (brig, sloop, cutter) every step is allowed; then build a plank
   over a one-block gun port on land in front of a gun: raising stops early with "The shot would hit the hull".
4. **Through the port.** On the brig and the sloop, load a gun, aim it +20° and fire, then −20° and fire, then train it
   15° and fire: every ball leaves through the port without breaking the ship's own hull (watch the planks around the
   port). The brig's ports are two blocks high; their lid opens as two leaves (upper up, lower down) and both close
   when you use either block of the port with a gun behind it.
5. **Next to a mast.** On land, put a log one block ahead and one to the right of a gun's muzzle: the gun trains right
   only to 15° (the barrel would hit the log at 20°), left to 30°.
6. **NPC gunners lead a crossing target.** Give a crewed, supplied gun "Fire at will" with a Jolly Roger ship passing
   off its line (`/pirates crew order fire_at_will`): the gun turns a step every second toward the target, fires when it
   bears, and turns straight out again once the target is gone.
7. **Lashed by their ports.** On a freshly placed armed sloop, sneak-use a gun's rear: "No rope on this gun" (the port
   holds it). Break the port in front of it and heel the ship: the gun now rolls.
8. **Look.** Check the trained gun's carriage against the deck and the port jambs at 15°, and the two-high port's open
   and shut leaves on the brig from outside.

## CAN5: handling the guns by hand

Setup: a creative world, `/pirates ship place navy_brig_armed assemble` at sea, gunpowder and cannonballs, a rope, a
crew whistle; a second player for step 5. Note: in CAN4b's step 7 a sneak-use on the rear of a port gun now says
"Breeching cast off" instead of "No rope on this gun".

1. **The gun stays back.** Load a gun on the brig's gun deck and fire: the carriage jumps back about half a block,
   quickly, and stays there (no slow slide forward any more). Load it again and fire: "The gun has not been run out".
2. **Grab and walk it forward.** Empty hand, hold right click on the end of its trail (the back face of the rear half)
   or on either side of its front half: "Walk to move the gun". Walk forward: the gun rolls slowly (about 0.4 blocks a
   second), you walk about as slowly, you hear the wheels. Expected: it stops against the port, "The gun is run out",
   the hold ends; it fires again.
3. **Pull it back and sideways.** Sneak-use the rear of the run-out gun: "Breeching cast off". Take hold again and walk
   backwards, then sideways: it glides smoothly within its block and steps to the next block past the middle, at half
   the pace sideways. Expected: it never enters a block, a mast, a door or a railing, and stops at the deck edge.
   Walking more than 1.5 blocks away or letting go ends the hold; your walking speed is normal again.
4. **Lashed guns refuse.** Take hold of a gun standing run out at its port: "The gun is lashed", it does not move. Put
   a rope on a loose gun in the middle of the deck: the same. Fire the roped gun: walk it forward, it only goes forward
   to where it was roped and is lashed there again.
5. **Two hands.** With a second player holding the same gun, it moves visibly faster (half again as fast).
6. **The gunner runs it out.** Post a crew member at a gun with powder and shot nearby and blow **Fire!**: he fires;
   the gun jumps back; he pushes it home (about 1.5 seconds, the loading pose) and then reloads. A second **Fire!**
   fires the run-out gun.
7. **Loose guns still roll.** Cast off a gun's breeching, leave it, and heel the ship: it rolls downhill as before
   (CAN4a's rule unchanged).
8. **Toggle.** `cannons.handling = false`: a gun fires again as soon as it is loaded, and holding it says "Guns cannot be
   moved by hand here".

