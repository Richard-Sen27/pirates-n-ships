# Playtest: pirates, sailors and the navy (work package M3)

Hostility, the duelist brain, the musketeer cycle, crimes, drops, the spawn command and mobs on a moving deck are
covered by 24 JUnit tests and 10 GameTests. What only a client shows: looks, the telegraph poses and their rotation
signs, spawn egg colours, and how the fights feel.

Setup: `./gradlew :neoforge:runClient`, survival with cheats, a saber, `/pirates mob spawn <type> [count]` or the spawn
eggs, a ship for step 8. The mobs use script-made textures on the sailor rig until their Blockbench models land.
Please send `latest.log` if anything differs.

## Steps
1. **Looks.** Spawn each type: pirate (dark coat, bandana, eyepatch, cutlass in hand), sailor, navy soldier (blue coat,
   white cross belts, tricorn, musket), officer (gold trim, bicorne, saber); idle and walk animations, the head follows
   you. Spawn eggs should be coloured (grey eggs mean the colour registration failed).
2. **Pirate duel.** Holding a saber, stand near a pirate: it walks up, and before each hit its arm visibly rises
   (slash) or draws back (thrust). Parry just before the hit: no damage, the pirate staggers (arm flung out, leaning
   back) and you can riposte. Swing at it: it sometimes guards (blade across the body) and sometimes parries. Check
   the rotation signs: the arm should rise up and forward, not down and back; say so if mirrored.
3. **Officer.** A noticeably better parrier than the pirate.
4. **Navy, innocent.** With a clean score (`/pirates law score get @s`), stand 8 blocks from a soldier for 10 s: it
   ignores you.
5. **Navy, wanted.** Raise your score to WANTED (`/pirates law score set @s 60`): the soldier targets you, raises its
   musket (both arms forward), fires a smoking shot within about a second, reloads for 5 s, backs off if you come
   closer than 4 blocks and shoves you at arm's length.
6. **Factions.** A pirate and a soldier or officer 10 blocks apart fight each other.
7. **Sailor.** Hit it or bring a pirate or a zombie close: it runs.
8. **Ship.** Stand pirates and navy on an assembled ship and sail: they ride along and don't slide off. A strolling
   mob may walk off a small deck (known).
9. **Crimes.** Hit a soldier: `attack_navy` in `/pirates law last @s`. Kill one: `kill_navy`. Kill a pirate: nothing.
10. **Drops.** Pirates drop doubloons and now and then a cutlass; navy drop lead shot and gunpowder; `mobs.drops =
    false` drops nothing.
11. **Toggles.** `pirates_hostile = false`: pirates leave you alone until you hit them; `pirate.peaceful = true`: they
    never fight back; `navy_hostile = false`: wanted players are left alone; `factions_fight = false`: pirates and navy
    ignore each other; `sailor.enabled = false`: sailors disappear and the command refuses them;
    `melee.skill_based_combat = false`: pirates fight with vanilla melee; `navy_infinite_ammo = false`: soldiers stop
    after 12 shots.


Addendum (Q1, feints): spawn a pirate (set `melee.npc_skill_multiplier` to 5 so it always feints), hold a sword and parry as soon as it raises its arm: it sometimes stops the swing (no hit, a brief recovery), your parry runs out into the lockout, and its next swing hits you. With `melee.npc_feints = false` it never does this. Say how the aborted swing looks on the mob (the arm pose treats the feint recovery like a normal recovery).


## M5: approach and hits
Survival, difficulty Easy or higher. Run `/pirates mob debug on` first: its reply shows the difficulty (on peaceful
pirates ignore players; say if that was your setup during the third playtest).
1. **Standing still** 5 blocks away: the pirate walks up and hits within about a second, then every 1–2 s.
2. **Walking away** at normal speed: it catches up within several seconds and hits; sprinting gets away.
3. **Strafing** around it at 3 blocks: it closes in and hits within a few seconds, without stuttering.
4. **Kiting** (step back whenever it gets close): it still lands hits within about 10 s.
5. **Hitting it:** after the knockback it resumes the chase at once.
6. **On a deck:** it chases and hits on the deck and does not run off the edge after you.
7. **Parry and feints** still work (`melee.npc_skill_multiplier` 5 for feints).
8. If anything is still off, keep debug on during the fight, send `latest.log` (search `[mob debug]`), then
   `/pirates mob debug off`.


## M3-art: the looks
1. **Front and back, each type.** Pirate: bandana with knot and tails, eyepatch on his right eye, earring, open dark
   coat with lapels and gold buttons, sash ends on his left hip, coat tails, boot cuffs. Sailor: blue-grey knitted
   cap, red and white stripes, black neckerchief, rope belt, rolled hems, buckled shoes. Soldier: tricorn pointing
   forward, white cross belts with a brass plate front and back, red collar and cuffs, cartridge box at the back,
   red-lined tails, black gaiters. Officer: bicorne side to side with a gold edge and loop, epaulettes, crimson sash
   with gold tassels, gold-edged tails, tall boots. No missing textures, no z-fighting.
2. **Walking:** limbs animate like the crew member; the legs passing through the back coat tails at full stride is
   known, say if it looks bad.
3. **Work and sit poses** (a station, or riding a boat): coat skirts and sash ends stay attached.
4. **Weapons:** cutlass, saber and the musket's aim pose sit in the hand under the cuffs; the officer's epaulettes
   follow the arm.
5. **Head turning:** the bandana knot, cap, tricorn, bicorne and queue turn with the head; from above nothing pokes
   through the bicorne flaps; the nameplate should clear the hats.


## M6: the soldier's musket
1. **Aim.** Wanted (`/pirates law score set @s 60`), 8–15 blocks from a soldier: it raises the musket over about a
   third of a second, right hand at the lock, left arm under the barrel, slight body turn, head tipped down; the
   barrel points at you, also when you stand higher or lower.
2. **Shot** after about a second of steady aim.
3. **Reload** right after: butt to the ground, two pours, two rams, raise and cock, lasting the whole reload (5 s;
   with `mobs.musket_reload_ticks` 50 twice as fast, still ending with the next aim).
4. **Moving while reloading:** legs walk, arms keep reloading.
5. **Shove** within 1.8 blocks: a quick butt-stroke forward, then back to the previous pose; a reload carries on.
6. **Pirate and officer** telegraph, guard, parry and stagger poses look as before; the **crew member** is unchanged;
   no soldier is left-handed.


Note (third playtest, "no damage from any mob attacks"): on peaceful difficulty vanilla zeroes every mob-caused hit on a player (`Player.hurt` scales with difficulty), so our pirates' swords and the navy's balls land without damage; test fights on normal (`/difficulty normal`). Since M5 mobs on peaceful ignore players entirely.


Addendum (M6b, `/difficulty normal`, wanted): **aim** 8–15 blocks from a soldier: the musket rises to the shoulder, barrel level and pointing at you, following you higher and lower (this pose changes with the fix: it is the most important check). **Reload from the side:** the butt rests on the ground just in front of the feet, the muzzle stands up at chest height (within about 10° of vertical) through both pours and rams, then the musket rises at about 30° across the body for cocking. **From the front:** the musket stands before the right half of the body, the left hand near the muzzle. **Shove:** butt first, the muzzle back past the right shoulder at the hit. **Other mobs:** cutlass and saber look as before.


## MOB3: monsters and the mod's people, the pirate island's fence
Survival, `/difficulty normal`, at night (`/time set midnight`). Since MOB7 `mobs.monsters_attack_npcs` is off by
default: turn it on in the server config toml (then restart) for the steps below. Defaults otherwise:
`crew_fight_monsters`, `sharks_attack_npcs`, `kraken_takes_crew` on, `mobs.harbor_master.fears_pirates_at_islands` off.
1. **Zombie and sailor ashore.** `/pirates mob spawn sailor`, then a zombie 6 blocks away: the zombie walks at the
   sailor and hits him; the sailor runs from it. With `mobs.monsters_attack_npcs` off (in the server config toml, then
   restart) the zombie walks past him to you.
2. **Armed and unarmed crew.** Spawn two crew members on land (`/pirates crew spawn`), give one an iron sword in the
   main hand (e.g. `/item replace entity <crew> weapon.mainhand with iron_sword`), spawn a zombie between them: the
   armed one turns on the zombie and fights it (sword swings), the unarmed one runs; both stay calm again once the
   zombie is dead.
3. **The deck at night.** Moor your ship at a quay with crew asleep in hammocks; spawn zombies on the quay a few blocks
   from the hull: they never go for the sleepers (nothing in the hammocks stirs). Spawn one zombie on your deck: it
   goes for the nearest hand, its first blow wakes a sleeper, who runs (or fights, armed).
4. **At sea.** Anchored in deep water at night with crew on deck: drowned circling the ship leave the crew alone
   (no tridents at the deck), they still go for you in the water.
5. **Shark.** Push a crew member or a sailor overboard near a shark (`/pirates mob spawn shark`): it circles and bites
   him as it would you.
6. **Kraken.** With crew standing on deck (not at a station), `/pirates mob spawn kraken` beside the ship: a deck
   swipe knocks them overboard, a tentacle grabs a swimmer and drags him under.
7. **The fence.** At a pirate island, stand by the harbor master with pirates around him: he keeps his post, talks to
   you (the market opens) and never says "not now" because of them. At a seafarer village or navy outpost,
   `/pirates mob spawn pirate` beside the harbor master: he runs, and "not now" until the pirate is gone or far.
8. **Villages at night** (watch over a night or two): say whether harbor masters or sailors die to zombies too often;
   a dead harbor master is replaced after `mobs.harbor_master.respawn_days`.

## MOB4: pirate kinds

Set `/difficulty normal`. Screenshots of every kind front and back, and of each step below.

1. **The five looks.** `/pirates mob spawn pirate deckhand`, then `cutthroat`, `pistoleer`, `musketeer`, `bosun`, a few
   blocks apart, in creative so they leave you alone. Expect (compare `art/renders/pirate_<kind>.png`): deckhand with
   a green headscarf tied at the back, ginger hair, blue jacket, striped shirt; cutthroat as before (red bandana with
   knot and tails, eyepatch); pistoleer a woman with long black hair and a braid down the back, black tricorne with a
   pale edge, wine-red coat, cutlass in the right hand and a pistol in the left; musketeer with a blue bandana, black
   beard, brown leather coat, musket; bosun with a black tricorne edged in gold, grey beard, sea-green coat, saber in
   the right hand and an iron hook at the end of the left arm. Nobody shows a second kind's hat, beard or hook.
2. **Hats and hook on the rig.** Walk around each of them while they stroll and while they fight you (survival): the
   tricorne, headscarf and bandana stay on the head when it turns and nods, the beard stays on the chin, the hook stays
   at the left hand's end while the arm swings. Say if anything floats, sinks into the head or lags.
3. **The pistoleer.** In survival, step 8 blocks from a pistoleer: she raises the left arm with the pistol pointing at
   you (level, not at the sky or the ground), fires after about a second (smoke, the shot sound, a hit), then comes at
   you with the cutlass and duels like a pirate. Back off to 5+ blocks after about 4 seconds: one more shot, then never
   again.
4. **The musketeer.** Step 10 blocks from a musketeer: he aims with the soldier's musket pose, fires, reloads (the
   soldier's reload animation), backs off when you close in and shoves you with the musket butt at arm's length.
5. **The bosun's duel.** Fence a bosun: he parries clearly more often than a cutthroat, takes 30 health to kill (about
   8 cutlass hits), and keeps the hook on the left.
6. **The loot.** Kill several of each kind (`/pirates mob spawn pirate musketeer 10` etc.; the chances are 10 % musket,
   10 % pistol, 15 % saber, `mobs.pirate.kinds.*_drop_chance`): musketeers sometimes drop a musket, pistoleers a
   pistol, bosuns a saber; every pirate still drops doubloons.
7. **The mix.** Visit a pirate island or let a pirate ship materialise: the pirates are a mix of kinds (about 4 deckhands,
   4 cutthroats, 2 pistoleers, 2 musketeers, 1 bosun in 13). Set `mobs.pirate.kinds.enabled = false` in the server
   config and spawn new pirates: all cutthroats. Pirates that already had a kind keep it after a reload of the world.

## MOB8: real seagulls

Daytime, clear weather (`/time set 1000`, `/weather clear`), near a port by the sea. Screenshots of each step; a short
video of the flock and of a landing helps. Set the game's "Ambient/Environment" slider to 100 % and keep the subtitles
on (Options, Accessibility).

1. **Gulls over the harbor.** Stand on the quay of a port and wait up to two minutes (`mobs.seagulls.spawn_chance_per_minute`
   0.5): a flock of 3 to 8 gulls arrives and circles over the port's water, 8 to 20 blocks up, gliding with occasional
   flaps; about one in five is brown speckled (a juvenile). Compare `art/renders/seagull.png`. They stay over the water
   near the port and never fly into a house.
2. **Perching.** Within a minute or so gulls land on pier piles, bollards, lamp posts, roofs or the beach (on top of the
   block, feet on it, wings folded along the back with the black tips crossed over the tail), peck now and then and
   take off again after 10 to 60 seconds. Walk up to one: within 3 blocks it flies off. Shoot an arrow past one: it
   flies off.
3. **Cries from where they are.** Turn around under the flock: each cry ("Seagull cries" subtitle) comes from a gull
   (the subtitle's arrow points at it, the gull throws its head up and opens its bill as it cries). With 3 or more gulls
   within about 24 blocks a soft murmur ("Seagulls call") plays from the flock; with fewer it stops. Walk inland 60
   blocks: silence. Stand on a quay with no gulls (kill them or `/kill @e[type=pirates_n_ships:seagull]`): no gull
   sound at all, the old ever-present gull loop is gone, and the shore's lap is clearly audible.
4. **Following your ship.** Sail out of the port: some gulls trail your ship, circling behind the stern. Stop the ship
   (slower than 2 blocks a second): gulls land on the mast tops, the yards or the crow's nest and ride along. Sail on:
   they take off. After about 400 blocks they turn back and are gone.
5. **Fish.** Throw a raw cod or salmon into the water near the flock: a gull dives for it and eats it (the item is gone).
6. **Dusk and night.** `/time set 12000`: the gulls fly to perches and fall silent; at night they sit still and no new
   flock comes. `/time set 0`: they take off and call again.
7. **Storm.** `/weather thunder`: flying gulls either land and sit it out or fly away; no cries, no new flocks.
8. **On the water and sharks.** Gulls now and then settle on the water and float for a while; a shark nearby may take a
   floating gull but never a flying or perched one.
9. **Spawn egg and command.** The Seagull Spawn Egg and `/pirates mob spawn seagull 5` work; those gulls circle where
   they were let go. Set `mobs.seagulls.enabled = false` (server config): the gulls disappear and none spawn or cry.
10. **Drops.** Kill a few gulls: about every third drops a feather (`mobs.seagulls.feather_chance`).
