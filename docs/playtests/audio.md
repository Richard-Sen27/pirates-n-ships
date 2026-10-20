# Playtest: sound pipeline and sea music (work package G1)

The selection logic, the `sounds.json` builder and the resource consistency are covered by JUnit tests and a GameTest.
Only a client shows what the music does in a real world, whether the volume scaling works and how the sounds feel.

Setup: `./gradlew :neoforge:runClient`, a creative world, subtitles on (Options → Music & Sounds → Show Subtitles).
To hear music quickly, open the client config (Mods → Pirates 'n' Ships → Config → client config → Audio) and set
`min_gap_seconds = 0` and `max_gap_seconds = 5`, or run `/stopsound @s music` to end the current track.
Please send `latest.log` if anything differs.

## Steps

1. **At sea.** `/locate biome minecraft:ocean`, teleport there, stand on the shore or swim.
   - **Expected:** after the current vanilla track ends plus the gap, "There Be Pirates – The Quest" or "There Be
     Pirates – Lost in the Deep" plays. The same on a beach.
2. **Aboard.** Assemble a ship or step onto one, or sit in a station seat.
   - **Expected:** the next track is a shanty ("Leave Her Johnny" or "The Ghost Of Gallows Reef"). Jumping on deck must
     not switch back to sea music (3 s grace). Aboard a ship on a river or lake also counts as aboard.
3. **Elsewhere** (plains, forest).
   - **Expected:** only vanilla music, though a running track of ours finishes first.
4. **`shanties_aboard = false`.**
   - **Expected:** aboard you get the sea pool.
5. **`music_enabled = false`.**
   - **Expected:** never our music, anywhere.
6. **`music_volume = 0.3`.**
   - **Expected:** the next of our tracks starts clearly quieter than vanilla music at the same slider. Moving the music
     slider during one of our tracks brings it back to the plain slider volume (known limit, see progress.md).
7. **Anchor.** Drop and raise the anchor at the capstan.
   - **Expected:** chain, splash and thud sound as before, and the subtitles now read "Anchor chain rattles",
     "Anchor splashes" and "Anchor lands" instead of vanilla's.
8. **Gun and sword sounds.** `/playsound pirates_n_ships:combat.pistol_shot master @s`, then likewise
   `combat.pistol_empty`, `combat.cannon_shot`, `combat.cannon_volley`, `combat.melee.swing` (repeat it to hear the
   four variants), `combat.melee.parry`, `combat.melee.hit_armor`, `combat.melee.hit_heavy` (three variants),
   `combat.melee.unsheathe`, `combat.melee.disarm`, `combat.melee.weapon_break`.
   - **Expected:** each plays with its subtitle at roughly similar loudness. Tell us if the gun sounds are too quiet
     next to vanilla sounds (they measured 2 to 3 LU below the target).
9. **Log.** `latest.log` has no "Unable to play unknown soundEvent" warnings for `pirates_n_ships:*`.

## Also worth a look
- Our music replaces vanilla's underwater and creative-mode music in sea biomes. Say whether that feels right.
- Is the 2 to 5 minute gap between tracks (default) too long or too short?


Addendum (A1): board a ship and let it roll: occasional quiet wooden creaks from different spots in the lower hull, more often when it rolls harder, at least 2 s apart, never a loop, no door or chest sounds any more; several creaks in a row should not sound identical (two variants, pitch 0.5–0.8); subtitles show "Ship creaks"; a ship lying still is silent. Judge the level against the waves and music: too faint means raising `hull_creaking.maxVolume`.

Addendum (AUD2), the coast, the tavern and the villagers' voices. Turn subtitles on (Options, Accessibility).
1. **Gulls at a village by day.** Stand on the quay of a seafarer village at noon in fair weather.
   - **Expected:** within a few seconds a gull flock fades in, drifting slowly around you up in the air (the sound moves
     from side to side), with single cries now and then (every 20 to 60 s since the rebalance below); subtitles "Seagulls call" and "Seagull cries".
     Walk inland: quieter, and gone about 48 blocks from the sea. The loop never clicks or jumps at its seam (30 s).
2. **At sea near a wreck.** Sail out of sight of land, then near a wreck (`/locate structure pirates_n_ships:wreck`).
   - **Expected:** on a ship over open water the gulls play; with no port or wreck near and on foot on a lonely beach
     they do not.
3. **Night, rain, storm, under water.** `/time set night`, `/weather rain`, `/weather thunder`, dive.
   - **Expected:** silent at night; clearly quieter in rain; silent in a thunderstorm and under water (fading over about 3 s).
4. **The tavern.** Walk into a village tavern or inn by day while the innkeeper is inside.
   - **Expected:** chatter and laughter fade in over 2 s as you pass the door, quietly audible just outside (within
     about 6 blocks), fading out over 2 s as you walk away; subtitle "Tavern chatter". At night when nobody is inside
     (or with `tavern_min_residents` above the number inside) it stays quiet. The shanties keep playing by their own rules.
5. **Villagers.** Talk to a villager, talk to a vendor (his stall opens), hit one, sneak-use one twice.
   - **Expected (while the voice files are not downloaded yet):** no vanilla villager "hmm" anywhere: silence and no
     subtitles from them, and `latest.log` shows no "Unable to play" warnings for `pirates_n_ships:villager.*`.
   - **Expected (after the files are converted and data regenerated):** a man's or a woman's voice by the villager's
     look ("Villager greets", "Villager refuses", "Villager hurts", "Villager hums" now and then, never while asleep),
     children higher; at work a smith's hammer, a bench saw, a net rope creak, a fishing line, a pour behind the bar, a
     slosh at the tub, a flint at the lamps every few seconds, the clerk reading quietly.
6. **`mobs.villagers.voices = false`.**
   - **Expected:** the vanilla villager sounds are back and the work sounds stop.

Addendum (AUD3), a quieter coast. Default settings, fair weather, daytime. (Since MOB8 the gulls are birds: steps 1 to
3 hold where a flock is; with no gulls near there is no gull sound at all, and `seagull_range` is gone. See
`docs/playtests/mobs.md`, "MOB8".)
1. **A village beach by day.** Stand at the waterline of a calm sea.
   - **Expected:** the lapping of the shore is the dominant sound; the gulls are a quiet background accent, with a single
     cry about every half minute (never two within 10 s).
2. **Walk inland.** Go away from the water.
   - **Expected:** the gulls fade clearly sooner than before (gone by roughly 70 percent of `seagull_range`); the lap does
     not get drowned by anything and fades with its own distance. If the gulls are still too present, lower
     `seagull_volume`; if they are gone, raise it.
3. **Rough sea.** `/weather thunder` is silent for gulls; on a stormy shore the surf and breaking waves play as before.
4. **The tavern.** Inside a tavern the chatter is as loud as before AUD3.
