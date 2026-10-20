# Playtest: waves (work package WV1)

The rules (the sea state from the weather and its easing, the wave field, the torque rule with its size scaling and
cap, the spill height, the sync payload) are covered by JUnit and GameTests: at storm the 7×17 test hull rolls
4.3° to each side, and settles within 10 s when the sea goes calm; a calm sea rolls it 0.36°; a 32×12 hull rolls
0.7° in a storm; a side hatch half a block above the waterline takes water in a storm and none in a calm sea; with
`waves.enabled = false` nothing acts. This checklist covers what only the game shows: how the rolling feels, the spray,
the camera sway and the state following real weather.

**How it works, in short.** Each dimension has a sea state: **calm** (waves up to 0.1 blocks), **moderate** (0.3),
**rough** (0.7) or **storm** (1.2), times `waves.amplitude`. Clear weather is calm or moderate (a slow noise switches
every few in-game hours), rain is rough, thunder is storm; the sea eases between states over `waves.state_change_seconds`
(60 s from calm to storm). The water surface does not move: the waves are two invisible sine trains (34 and 23 blocks
long, 9 and 6.5 s period) running with the wind. Every tick the wave height is sampled at the bow, stern and both sides
of each floating ship; the slope across the hull becomes a roll and pitch torque (Sable force group **"Waves"**), so the
ship rolls and pitches with the sea while the hull damping keeps it from building up. The highest crest around the hull
raises the sea at its openings, so a low open hatch or a low rim takes water over in rough seas. In rough and stormy
seas the bow throws spray with a splash when a crest rises over it.

Setup: `./gradlew :neoforge:runClient`, a creative world with cheats on, default config. Place a starter sloop on open
sea with `/pirates ship place starter_sloop assemble`. Turn on Sable's force display if you can (`/sable` debug, see
docs/sable-notes.md §9.2) to see the "Waves" force group. Please send screenshots or short clips of steps 2, 4 and 6,
and `latest.log` if anything goes wrong.

## Steps

1. **Read the sea.** Run `/pirates waves` (any player).
   - **Expected:** "Sea: calm (heading for calm), waves up to 0.10 blocks, coming from …°" (or moderate with 0.30). The
     direction is roughly where the wind comes from (`/pirates wind`), within about 25°.
2. **Storm on the sloop.** Stand on the deck amidships and run `/pirates waves set storm`. Watch for 30 seconds, then
   turn the sloop (or wait) so the waves come from the side, then from ahead.
   - **Expected:** the sloop starts rolling and pitching at once, smoothly, with a period of several seconds (not a
     jitter). Beam on, it rolls a few degrees to each side (the test hull rolls about 4.3° to each side; the sloop is
     bigger, so somewhat less); head on, it mostly pitches. It never capsizes and never flips from the waves alone.
     In the force display the "Waves" arrows swing back and forth.
   - Please tell us how it feels next to the heel of the sails (`sailing_runtime.sail_heel_factor`, default 0.25): set
     sail on a beam reach in the storm. Is the wave roll too weak, about right, or too strong? `waves.ship_torque`
     (default 5.5) scales it; `waves.max_torque_per_mass` (default 2) caps it for small boats.
3. **Calm again.** Run `/pirates waves set calm`.
   - **Expected:** within about 10 s the sloop lies still again (only the slow, tiny motion of the calm sea). Then run
     `/pirates waves clear`: "The sea follows the weather again".
4. **Spray at the bow.** `/pirates waves set storm`, then sail into the waves (or look at the bow from the deck while
   it pitches).
   - **Expected:** every few seconds, when the bow dips into a crest, white spray bursts up at the bow (water droplets
     and a few white puffs) with a splash sound, at most about once a second. At `/pirates waves set rough` it is
     rarer; at moderate and calm there is none. Client config `wave_effects.spray = false` turns spray and splash off.
5. **Camera sway.** Client config `wave_effects.camera_sway = true` (default off), `camera_sway_fraction` 0.5. Stand on
   the deck in the storm and look across the ship (to port or starboard), then along it.
   - **Expected:** looking across, the view tilts with the ship's heel, half as much as the deck (0.5); looking along
     the ship the view barely tilts (that motion is pitch). **Check the direction:** when the deck goes down on your
     right, the horizon should tilt as if your head went down to the right with it. If it tilts the other way, tell
     us (one sign constant, `WaveClient.ROLL_SIGN`). Off again: no tilt at all. Not aboard (swimming beside the ship):
     no tilt.
6. **A low hatch floods.** Build a small open boat or put an open trapdoor in the side of the sloop's hull about half a
   block above the waterline (one block above the water, on a hull that floats with the water just below that block).
   Keep it open, `/pirates waves set storm`, and wait a minute.
   - **Expected:** water comes in at the crests and stays in the compartment (the compartment's water rises in steps,
     and the ship sits lower). Close the trapdoor: no more water comes in. With `/pirates waves set calm` and the
     trapdoor open nothing comes in. `waves.spill = false` turns only the spilling off.
7. **The state follows the weather.** `/pirates waves clear`, then `/weather rain`, wait a minute, `/pirates waves`;
   then `/weather thunder`, wait a minute; then `/weather clear`.
   - **Expected:** rain → "heading for rough", and after about 30 s the sea is rough (the ship rocks more); thunder →
     storm after up to about a minute; clear → it eases back down to calm or moderate over about a minute. A friend on
     the server sees the same state (the sea is synced every 3 s).
8. **Waves off.** Server config `waves.enabled = false`.
   - **Expected:** `/pirates waves` says waves are off; ships lie still even in thunder, no spray, no spill.

## Known limits

- The water surface stays flat (design.md §1 non-goals): the ship rolls and pitches, but it does not heave up and down
  with the crests, and the water does not visibly move.
- The field is anchored at each ship (so a drifting wind direction cannot make the waves race far from the origin):
  the phase at a ship's middle comes from a fixed reference direction, the slope around it from the current
  direction. Two ships close together therefore see nearly, but not exactly, the same wave.
- The spill uses the highest crest around the whole hull at every opening, not the crest at that opening.
- Wave torque changes every tick, so a floating ship in waves never falls asleep in the physics engine (a cost for many
  anchored ships; see the performance check in milestone playtests).

## WD1: seeing the wind and the waves

The rules (spawn rate = `wind_effects.density` × wind speed, none below `wind_effects.min_strength`, more in gusts;
foam rate = `wave_effects.foam_density` × wave height, none below `foam_min_amplitude`, kept mostly on the crests;
positions spread evenly over the ring around the camera, streaks started upwind by half their drift so they are centred
on you mid-life; the streak quad turning about its axis to face you; fade in and out) are covered by JUnit
(`SeaEffectRulesTest`). Nothing here touches the server or gameplay. Only the look needs the game.

**How it works, in short.** Every client tick, white streaks are spawned within `wind_effects.radius` (24) blocks of
the camera, 1 to `wind_effects.height` (12) blocks above sea level, only in air (not in terrain, not inside a dry hull).
Each flies in a straight line along the synced wind at the wind's speed for `life_ticks` (40, 2 s), fading in and out;
its length grows with the wind (1.2 to 4.5 blocks). Foam streaks are flat, lie on top of the water within
`wave_effects.foam_radius` (24), point along the direction the waves run (±10°), drift slowly with them and last
`foam_life_ticks` (80). Both are world particles: a sailing ship moves through them. Video setting "Particles":
Decreased halves them, Minimal hides them.

Setup: `./gradlew :neoforge:runClient`, a creative world with cheats on, default config, open sea. Place a starter
sloop with `/pirates ship place starter_sloop assemble` and stand on its deck. `/pirates wind get` shows the wind,
`/pirates wind set <fromDegrees> <strength>` holds one and `/pirates wind clear` releases it; `/pirates waves set
<state>` holds a sea. Please send
screenshots or short clips of steps 2, 3, 5 and 7, and `latest.log` if anything goes wrong.

1. **Calm.** `/weather clear`, `/pirates waves set calm`, `/pirates wind set 0 2` (a 2 blocks/s wind from the north,
   below `wind_effects.min_strength` 4).
   - **Expected:** no wind streaks in the air, no foam on the water. Spray (WV1) also none.
2. **Breeze.** `/pirates wind set 0 10` (10 blocks/s from the north), `/pirates waves set moderate`. Look around from
   the deck.
   - **Expected:** a few thin white streaks at a time drift through the air from deck height up to the masthead, all
     flying the same way, from where `/pirates wind get` says the wind comes from, about twice as fast as a sprinting
     player. They fade in and out softly (no popping), are thin from the side and short when you look along the wind.
     A few faint, ragged foam patches lie flat on the water, stretched along the waves, in loose bands.
   - Compare with the **HUD wind arrow** (bottom left while aboard): the streaks fly the way the arrow points
     (downwind). Tell us if they ever disagree.
3. **Gale and storm.** `/pirates wind clear`, `/weather thunder`, `/pirates waves set storm`. Wait 30 s (the weather
   now drives the wind, with gusts).
   - **Expected:** many more streaks, longer and faster (the wind is 2.2 times stronger); during gusts (the HUD shows
     them) a flurry of extra streaks for a few seconds. The foam is denser, longer, brighter and gathers in bands that
     move slowly with the waves. Is it too much, too little, too opaque? Tell us; `wind_effects.density`,
     `wave_effects.foam_density` tune the numbers.
4. **Direction of the foam.** Still in the storm, run `/pirates waves`: it says which way the waves come from.
   - **Expected:** the long side of the foam patches points along that direction (within about 10°), and the bands
     of foam run across it.
5. **On a sailing ship.** Set sail on a beam reach (wind from the side) in the gale, then run downwind.
   - **Expected:** the streaks keep flying with the true wind, not with the ship: on a beam reach they cross the deck
     sideways while the ship moves through them; running downwind at nearly the wind's speed they seem to hang almost
     still around you. The foam stays where it lies on the water and slides past the hull.
6. **Inside the hull.** Go below deck into a dry hold (below the waterline) in the storm.
   - **Expected:** no foam on the water inside the hold (the dry region hides the water there, and no foam spawns in
     it); no streaks born inside the hold. Looking out through a hatch, streaks and foam outside are still there.
7. **Toggles and settings.** Client config `wind_effects.streaks = false`: no streaks; `wave_effects.foam = false`:
   no foam; video setting Particles: Decreased about half, Minimal none. Turn both back on.
8. **Away from the sea.** Fly 40 blocks up, then walk inland over hills, then dive under water.
   - **Expected:** high above the sea the streaks thin out and stop (they are only spawned near the sea's band); over
     land they appear only in open air near sea level (not inside hills); under water none.
9. **Performance.** In the storm with `wind_effects.density = 0.5`, `wave_effects.foam_density = 10` (both higher than
   default), watch the F3 particle count ("P:") and the frame rate for a minute, then reset to defaults.
   - **Expected:** at defaults the count rises by a few hundred at most in a storm; the frame rate does not drop
     noticeably. At the raised values it stays playable (each kind is capped at 48 new particles per tick).

### Known limits

- The streaks use the one wind the client knows (the wind at the player); with `wind.regional_variation` on, far
  streaks still fly with the player's wind.
- The water surface stays flat, so the foam lies flat on the still water level; its bands follow the invisible crests.
- A streak keeps the wind of the moment it was born for its 2 s of life, so after a sudden shift the old streaks fly
  on briefly before the new ones take over.
- Streaks do not collide: one born over the sea may drift into a hill or through a ship's hull and sails.
- Shader packs (Iris) were not checked.

## WD2: natural wind streaks

The human after WD1: "the wind and water particles are already REALLY good, but the wind particles still need some
refinement, they don't feel natural yet." WD2 changes only the wind streaks; the foam is untouched. The rules (speed
0.7–1.3 × the wind, heading ±8°, life 25–60 ticks, wobble 0.05–0.25 blocks; the triangular height around
`height_peak`; puffs keeping the mean rate; the fast-in, slow-out fade; opacity by wind speed; sprite weights) and the
four sprites are covered by JUnit (`WindStreakStyleTest`, `SeaEffectRulesTest`). Only the look needs the game.

**What changed.** Each streak now flies at its own speed (`speed_spread` 0.3: 0.7 to 1.3 times the wind) and its own
heading (`heading_jitter_degrees` 8), bobs gently once over its life (`wobble` 0.25: 0.05 to 0.25 blocks, mostly up
and down, a third as much sideways) and lives 25 to 60 ticks (0.625 to 1.5 × `life_ticks` 40). About two thirds of
them come in loose puffs (`puff_share` 0.65, all of them at a gust's peak) of 3 to 6 streaks (`puff_size` 6) within 2
blocks (`puff_spread`) over 5 ticks (`puff_ticks`), with single streaks trickling between; the total stays what
`density` gave in WD1. Most fly about 3 blocks above the sea (`height_peak`), fewer higher, a few up to `height` 12.
The sprite is a tapered, slightly curved brush stroke, faint and hair-thin at the tail and fuller at the head: one of
four (nearly straight, gentle arc, soft S, and less often a "whoosh" that curls up and back at the head). They fade in
over the first 15 % of their life and dissolve slowly over the last 60 %. Opacity grows with the wind: 0.3 × `opacity`
(0.36) at 4 blocks/s, full from 12 blocks/s.

Setup as in WD1: `./gradlew :neoforge:runClient` (and once on Fabric, `./gradlew :fabric:runClient`), a creative
world, default config, open sea, `/pirates ship place starter_sloop assemble`, stand on the deck, `/weather clear`,
`/pirates waves set moderate`. Please send a short clip of steps 1 and 2 (10 s each, looking across the wind), and
`latest.log` if anything goes wrong.

1. **Moderate wind.** `/pirates wind set 0 6` (6 blocks/s from the north). Look across the wind (east or west), then
   along it.
   - **Expected:** faint, thin strokes, clearly paler than in WD1 at this speed, mostly between the deck and the
     top of the lower sails, a few higher. They do not all fly in lockstep: some overtake others, their lines fan out
     by a few degrees, each rises or dips gently once while it flies. They come in small loose clusters of 3 to 6 a
     moment apart, with single ones between. Each appears quickly and fades out slowly, no popping. Now and then one
     ends in a small curl at its leading end (it flies curl first). Their heads point downwind.
   - Tune: too regular → raise `speed_spread` (0.4) or `heading_jitter_degrees` (12); too wavy → lower `wobble`; too
     faint → raise `opacity`; too clumped → lower `puff_share`, or lower `puff_size`; clusters too tight → raise
     `puff_spread`; too low or high → `height_peak`.
2. **Strong wind.** `/pirates wind set 0 12`.
   - **Expected:** about twice as many streaks as at 6, fully bright, longer and faster; the puffs read as gusts of
     air rolling past the ship; still no lockstep and the same spread of heights. The overall count is what WD1 gave
     at 12 blocks/s.
3. **Gale with gusts.** `/pirates wind clear`, `/weather thunder`, wait for a gust (the HUD shows it).
   - **Expected:** during the gust nearly every streak comes in a puff and there are more of them; between gusts the
     trickle returns.
4. **Unchanged.** Repeat WD1 steps 6 (inside the hull: no streaks born in a dry hold), 7 (Particles: Decreased about
   half, Minimal none) and 8 (under water none). The foam looks exactly as before.
5. **Curl orientation.** In step 1, watch a streak with a curl from the side, then walk around to see it from the
   other side.
   - **Expected:** the curl is at the downwind end and rolls up and back from either side (the stroke's top edge is
     kept upward). Seen from straight above, curls may roll either way.

### Known limits

- The quad keeps the stroke's 4:1 aspect, so a long streak is also a wider quad; the stroke inside stays thin.
- Seen from straight above, a curved stroke can flip sideways as the camera passes over it.
- Puffs that are being born when the camera leaves the band over the sea are dropped.

## WAV2: the wave feel

The rules (six trains of 16 to 64 blocks with dispersion periods, one of them WV1's 34-block, 9-s swell; JONSWAP
weights around the sea state's peak: a calm sea is a long, low 56-block swell without wave groups, a moderate sea
peaks at 30 blocks, a storm at 34; directions within ±30° of the field's; fixed
phases from a seed; the wave groups; the heave force and its cap) are covered by JUnit (`WaveSpectrumTest`,
`WaveHeaveRuleTest`) and GameTests (`WaveGameTests`, pinned phase, one minute per window). Measured on both loaders:
the 7×17 test hull rolls ±4.5° in a storm, ±1.3° in a moderate sea and ±0.25° in a calm one, settles within 10 s, and
its successive roll crests differ by 36–43 % on average (no single clean sine); in a storm it heaves ±0.48 blocks
(0.4 × the 1.2-block wave height), and with `waves.heave = false` it keeps its height to 0.002 blocks (Sable's water is
flat, so nothing else lifts it). The 32×12 hull rolls 0.65° in a storm, 0.19° moderate, 0.04° calm, and heaves ±0.32.

**What changed for the player.** The sea is no longer one even swell: waves of different lengths run a little across
each other, so the roll comes in an uneven rhythm (a big roll, a smaller one, two medium ones), and in sets: for about
half a minute the waves build, then a calmer spell follows (from a moderate sea on; a calm sea is a long, even swell;
`waves.group_depth` 0.35, `waves.group_period_seconds` 60).
The hull now also rises on a crest and sinks into the trough (`waves.heave`, `heave_strength` 0.5, `heave_per_mass` 6).
The roll is stronger than WV1's after SH1 (`waves.ship_torque` 26, `max_torque_per_mass` 2.5, new `size_exponent` 1.0
so big ships lie steadier and small boats move more). The camera sway (when on) follows the real deck and adds no motion
of its own.

Setup as above: a starter sloop on open sea, standing on deck amidships, waves from the side (`/pirates waves` shows
where they come from; turn the sloop beam on). Please send a short clip of steps 1 and 2 and tell us how it feels.

1. **Rain.** `/weather rain`, `/pirates waves set rough`. Watch for two minutes.
   - **Expected:** the sloop rolls a few degrees, smoothly, but not like a metronome: some rolls are clearly bigger
     than the ones before and after, and every minute or so a run of three or four bigger rolls comes and goes. The
     whole ship lifts and sinks gently (look at the waterline against the hull, or at the horizon from the deck). No
     jitter, no jerks.
2. **Thunderstorm.** `/weather thunder`, `/pirates waves set storm`. Watch for two minutes beam on, then turn into the
   waves.
   - **Expected:** beam on, the sloop rolls more (the 7×17 test hull, smaller than the sloop, rolls about ±4.5°; the
     sloop should be somewhat less), unevenly, in sets; it rides up on the big crests by up to about half a block and
     drops into the troughs. Head on, the bow rises on the crests and falls, with spray when it digs in. It never
     capsizes from the waves alone. Is the roll too weak, about right, or too strong? `waves.ship_torque` scales it;
     `waves.heave_strength` the rise and fall; `waves.group_depth` how strongly the sets stand out; `waves.components`
     (2 to 12) how irregular the sea is.
3. **Calm.** `/weather clear`, `/pirates waves set calm`.
   - **Expected:** within about 10 s the sloop lies nearly still: at most a slight, slow, even rocking from a long swell.
4. **Camera sway.** Client config `wave_effects.camera_sway = true`, in the storm.
   - **Expected:** the view tilts only as the deck tilts, in the same uneven rhythm; with the ship lying still the view
     is still too.
   - **CAM1 (jumps and fades):** same settings, `wave_effects.camera_sway_ease_ticks` 5. Jump on the heeled deck: the
     view keeps the deck's tilt through the jump and does not snap on landing. Walk off the gangway onto land: the tilt
     eases out over about a quarter second. Jump over the rail into the sea: it fades out as you hit the water. Climb
     the ratlines: it stays. Board again: it eases in. With `camera_sway_ease_ticks = 0` it switches at once.
5. **A low hatch in a storm with heave.** Step 6 of WV1 again, with the default `waves.heave = true`.
   - **Expected:** water still comes in at the bigger crests, but less than with `waves.heave = false`, since the hull
     now rises with the crest (the GameTest with the hull held still took 5 blocks in 24 s; with heave on an earlier
     run took 0.25). Tell us whether low hatches still feel dangerous enough in a storm.

### Known limits

- The wave groups run east at the swell's group speed whatever the wave direction (the envelope uses a fixed
  reference direction, like the anchor's phase, so a drifting wind cannot sweep it far from the origin).
- The heave is a force from the mean wave height under the hull, not a moving water surface: Sable's buoyancy still
  sees flat water and pulls the hull back to the still waterline.
- Ships in waves still never fall asleep in the physics engine.

## WAKE1: the wake behind ships

The rules (the waterline outline of a hull read from one plot layer, only its sea side; the stem, stern and sides
found along the course, so a ship drifting sideways sheds its trail from the lee side; rates and opacity by speed,
nothing below `wake_min_speed`; the bow wave's sideways speed `speed × tan(wake_spread_degrees)`, so seen from the ship
its arms run back at the Kelvin angle; the stern trail drifting apart and settling; the fades) are covered by JUnit
(`WakeRulesTest`). Nothing here touches the server or gameplay. Only the look needs the game.

**How it works, in short.** Every client tick each ship within `wave_effects.wake_radius` (64) of the camera that moves
through the water at `wake_min_speed` (1 block/s) or more sheds flat foam quads (the WD1 foam sprite) on the water:
a **bow wave** on both sides of the stem moving straight out, so it forms a V of 19.5° (`wake_spread_degrees`) behind
the bow and fades over 6 s; a **stern trail** across the stern's width, drifting slowly apart so it widens into a V,
fading over `wake_life_ticks` (160, 8 s); above about 3.5 blocks/s a **thin foam line** along the hull sides (short
lived), and above about 4.5 blocks/s a few **splash streaks** rising at the stem. The rates and the opacity grow with
the speed up to `wake_full_speed` (8 blocks/s); `wake_density` (0.6 quads per tick per block of stern width at full
speed) scales all of them. The quads stay where the water is (a turning ship leaves a curved wake), never spawn inside
a dry hull, and share a cap of 48 per tick. The hull's waterline is read from the ship's blocks once a second.

Setup: `./gradlew :neoforge:runClient`, a creative world with cheats on, default config, open sea, `/weather clear`,
`/pirates waves set calm` (so the WD1 foam does not mix in). Place a starter sloop with
`/pirates ship place starter_sloop assemble` and take the helm; the HUD shows the speed (set its unit to blocks per
second in the HUD settings, or read knots: 1 block/s is about 1.94 kn). Hold a wind with `/pirates wind set <from> <strength>`
to reach the speeds below. Please send screenshots or short clips of steps 1 to 4 (from the deck and from a height of
about 15 blocks beside the ship), and `latest.log` if anything goes wrong.

1. **At anchor.** Anchor the sloop (or leave the sails furled in a calm).
   - **Expected:** no wake at all; the sloop rocking on the waves makes none either.
2. **2 blocks/s.** A light wind, sails set.
   - **Expected:** a faint, narrow trail behind the stern and a faint V of foam opening from the bow; no foam line
     along the sides, no splash. Tune the faintness with `wake_density` and `wake_min_speed`.
3. **5 blocks/s.** A fresh wind on a reach.
   - **Expected:** a clearer V trail behind the stern, widening slowly and fading out about 30 to 40 blocks behind; the
     bow wave's two arms run back from the stem at a narrow angle (about 20° each side of the course) and reach well
     out beside the trail; a thin foam line hugs the waterline along both sides; now and then a small splash at the bow.
4. **8 blocks/s.** A strong wind running free.
   - **Expected:** the densest and brightest wake (but still translucent), the trail stretching about 60 blocks;
     the bow wave clearly a V. Is the V too wide or too narrow? (`wake_spread_degrees`) Too long or short?
     (`wake_life_ticks`) Too dense or sparse? (`wake_density`) Do the foam quads z-fight with the water or the WD1
     foam?
5. **Turning.** At 5 blocks/s or more put the helm hard over and sail a full circle.
   - **Expected:** the trail stays on the water where the ship was, so it draws a curve (a circle after a full turn)
     and fades from its old end; it does not swing round with the stern.
6. **Inside and under the hull.** Watch from the deck and from inside the dry hold while sailing at 5 blocks/s.
   - **Expected:** no foam inside the hold (no quad appears on the water inside the hull, also not from the bow
     wave the hull sails over), none on the deck; foam beside the hull is drawn on the water, not on the planks.
7. **Particles setting and toggle.** Video setting Particles: Decreased gives about half; **Minimal gives none**.
   Client config `wave_effects.wake = false`: no wake. Turn them back.
8. **Several ships and range.** Place a second sloop, sail both, and watch from 50 and from 80 blocks away.
   - **Expected:** both leave a wake; beyond `wake_radius` (64) a ship leaves none (the old trail fades out).
9. **Performance.** At 8 blocks/s with `wake_density = 2`, watch the F3 particle count ("P:") and the frame rate.
   - **Expected:** at defaults a sloop at full speed adds roughly 400 to 600 particles; at the raised density it
     stays playable (48 new per tick at most).

Config keys per aspect: `wake` (on/off), `wake_radius` (which ships), `wake_min_speed` (the speed where it starts),
`wake_full_speed` (where it is densest and brightest), `wake_density` (how much foam), `wake_life_ticks` (how long the
trail is), `wake_spread_degrees` (the angle of the bow wave's V and how fast the stern trail widens).

### Known limits

- With the visible surface on (`wave_effects.surface`, WAV3) the flat wake quads rise and fall with it like the
  foam; with it off or fallen back (Sodium, Iris, ...) they lie on the still water level. Check both in a storm: the
  wake should neither float above a trough nor sink into a crest.
- The speed is the ship's speed over the ground (there are no currents, so it is also its speed through the water);
  it comes from the pose change per tick, smoothed, so a ship that is towed or pushed also leaves a wake.
- The outline is one block layer at the waterline, re-read once a second: a hull that heels far over sheds from its
  upright outline; a block placed at the waterline shows up within a second.
- Every Sable sub-level floating at the waterline with at least four blocks in that layer counts as a ship (a raft
  or a drifting wreck leaves a wake too).
- Wake quads do not collide: a bow wave arm can cross a jetty or another hull.
- Shader packs (Iris) and Fabulous graphics were not checked.

## WAV3: the visible sea

The rules (which water columns carry the surface: still water at sea level − 1 with air above; the depth fade, 0 at
one block of water and full from `surface_full_depth` 4; the three LOD rings and their alignment, so they tile the area
exactly once; the seam skirts that close every slit between a fine and a coarse ring; the vertex heights against the
wave field; the anchor; the fallback from the mod list) are covered by JUnit (`hazards/waves/client/surface/*Test`), and
the hidden top face's mixin target by both loaders' `ClientMixinTargetsTest`. Headless budget at the defaults (near 32,
mid 128, far cells 16), an all-sea world in a storm: 8,256 cells and 512 seam skirts at render distance 12 (70,144
vertices with the underside, about 2 MB), 11,776 cells at 32 chunks (98,304 vertices, 2.8 MB); building the mesh took
0.3–0.4 ms per frame on the CPU in the test (without the cell cache, the vertex upload and the frustum, which drops what
is out of view). The underside is emitted only while the camera is below the highest possible crest. What only the
game shows is the look, the cost and the seams.

**What changed for the player.** The water at sea level is no longer a flat sheet: a mesh follows the synced waves
around the camera (1-block cells within 32 blocks, 4-block cells to 128, 16-block cells to the render distance), and
vanilla's flat top face of that water is hidden (a client mixin on the fluid renderer). Shallow water near a beach moves
less and the last block before the sand lies still. Foam streaks ride on the surface. Nothing in gameplay changed:
swimming, collisions, boats, buoyancy and the ships' physics stay on the flat sea level. Client config
`wave_effects.surface` (default on) and its five settings; toggling it re-renders the chunks once.

Setup: `./gradlew :neoforge:runClient` (then step 9 on Fabric), a creative world, default config, a starter sloop on open
sea with `/pirates ship place starter_sloop assemble`, a sandy beach within view. Turn on the F3 screen to read the
frame time. Please send screenshots or short clips of steps 1, 2, 4, 5 and 6, and `latest.log`.

1. **Calm.** `/pirates waves set calm`, stand on the beach, look over the sea.
   - **Expected:** the sea lies almost still: a long, low swell you only notice against the beach or a block at the
     waterline. The water looks like vanilla water (same texture, colour, transparency, fog), no flat second surface
     flickers through it (z-fighting would show as stripes), no holes.
2. **Moderate and storm.** `/pirates waves set moderate`, then `/pirates waves set storm`. Watch a minute each from the
   beach, from a hill, and from the sloop's deck.
   - **Expected:** crests and troughs run across the sea in the waves' direction (`/pirates waves` says where they come
     from; the foam lines up with them), uneven, in sets; up to about 1.6 blocks from crest to the still level in a
     storm. Smooth near you, coarser far away, with no gaps or cracks at about 32 and 128 blocks out (the ring
     borders), and no visible step where the texture scale changes at 32 blocks (if there is one, try
     `surface_near_radius` 64 and tell us). The surface moves smoothly, no jitter.
3. **The shore.** In the storm, stand at the waterline and look along the beach.
   - **Expected:** the waves die out in the last blocks before the sand; the water never rises over the beach blocks
     and never pulls away to show a gap at the sand's edge. Kelp and seagrass stay under the surface (except where a
     crest dips below a kelp top).
4. **Next to the ship.** On the sloop's deck in the storm, look over the side at the water against the hull, then
   from a little boat or swimming next to it.
   - **Expected:** the hull rides the same waves you see: when the bow lifts, a crest is under it. No water surface
     inside the hull (the hold is dry, no wave pokes through the floor); outside, crests may lap up the hull's side.
     Spray at the bow comes off the crest. Then step off: the waves keep their rhythm (they may speed up or slow down
     for a few seconds while the surface's anchor moves from the ship to you; tell us if that is noticeable).
5. **From under water.** Dive in open sea in the storm and look up.
   - **Expected:** the surface's underside moves overhead like the top side, with vanilla's underwater fog. Known
     limit: in a trough you can be under the old flat level (underwater fog) while above the drawn surface, or the
     other way round on a crest, for a moment. Tell us how often that is noticeable.
6. **Frame time.** F3, look out to sea at render distance 12 and 32, with `wave_effects.surface = true` and then
   `false` (the chunks re-render once on each switch).
   - **Expected:** a cost of about a millisecond or two per frame at the most; please send the two frame-time numbers
     (or FPS) for each distance. `surface_mid_radius` 64 and `surface_far_cell` 32 make it cheaper. A `latest.log`
     with the debug level shows "Sea surface, last 600 frames: … quads … µs per frame".
7. **Toggle and fallback.** Set `wave_effects.surface = false` in the config screen.
   - **Expected:** the chunks re-render once and the sea is flat vanilla water again; the foam lies flat. True again:
     the moving surface returns. With Sodium (or Embeddium, Iris) installed, the log says once "Visible sea surface
     (wave_effects.surface) is off: 'sodium' replaces the chunk renderer, the water stays flat" and the water is flat.
8. **Other water.** A lake above sea level, a river, a pool you pour on land at sea level − 1, water with a lily pad,
   the Nether and the End.
   - **Expected:** flowing water, water under a lily pad, lakes above or below sea level, and the other dimensions keep
     vanilla's water. A still pool at exactly sea level − 1 with air above moves like the sea (flat if it is shallow).
9. **Fabric.** Repeat steps 2, 4 and 6 with `./gradlew :fabric:runClient`.
   - **Expected:** the same. On Fabric the surface is drawn after the particles: look for foam streaks or splash
     particles that cut see-through holes into the water behind them, and tell us.

### Known limits

- Rendering only: swimming, collisions, boats, buoyancy and the ships' physics stay on the flat sea level; the camera's
  underwater fog follows the old flat level too.
- A coarse cell over a coast lies flat at the still level (its land part inside the beach's blocks), so far away a
  shoreline shows no waves in the last few blocks. **WAV5:** gone; every vertex of every ring takes the depth fade of
  its own corner, so the coarse rings follow the shore like the near ring and the ring borders show no step at a beach.
- The sprite is stretched over the coarse cells (4 and 16 blocks), like a lower mipmap; at 32 blocks a change of
  texture scale may show. **WAV5:** gone; the surface is drawn with its own repeating copy of the water frame, one tile
  per block in every ring.
- The waves the surface shows are anchored at the ship you are on (or near you), as the server anchors them at each
  ship; a ship far from yours rides waves that are a little out of phase with the ones drawn under it.
- Off with Sodium, Embeddium, Iris, Oculus and VulkanMod (flat water).

## WAV4: bigger waves

**What changed for the player.** Every sea state is higher, for the drawn sea and the ships alike: calm 0.15 blocks
(was 0.1), moderate 0.6 (0.3), rough 1.2 (0.7), storm 2.0 (1.2), times `waves.amplitude` (still 1.0). With the wave
groups the biggest crests of a set reach about 1.35 times that (a storm's about 2.5 blocks above the still sea, 5 from
crest to trough); most of the time the sea stands at about a third of it. A storm's waves are also longer now (peak 42
blocks, about 10 s, was 34) so they stay below the steepness at which real seas break. The ships were retuned so they
ride this sea instead of rolling harder: `waves.ship_torque` 18 (was 26), `heave_strength` 0.95 (0.5) and
`heave_per_mass` 25 (6), so the hull rises with about two thirds of each crest (0.4 before). The bow throws spray once
per crest that digs in (it sprayed every 0.8 s while a big crest stood over the bow). The foam streaks are fewer and
keep to the crests: `wave_effects.foam_density` 1.25 (2.5), the rate grows with the square root of the wave height, and
the troughs keep only a tenth of their foam. The shore fade runs out over 6 blocks (`surface_full_depth`, was 4), so the
last blocks before a beach rise no higher than before.

Measured (GameTests, pinned phase, one minute each, half ranges; before → after):

| Hull, sea | Roll | Pitch | Heave (× amplitude) | Roll crests change | Settles (10 s after calm) |
| --- | --- | --- | --- | --- | --- |
| 7×17, calm | 0.25° → 0.26° | 0.03° → 0.06° | 0.04 (0.39) → 0.11 (0.75) | 0.20 → 0.20 | |
| 7×17, moderate | 1.27° → 1.76° | 0.11° → 0.28° | 0.13 (0.44) → 0.50 (0.83) | 0.27 → 0.27 | |
| 7×17, storm | 4.45° → 4.73° | 0.41° → 0.60° | 0.48 (0.40) → 1.34 (0.67) | 0.36 → 0.57 | 0.08° → 0.09° |
| 32×12, calm | 0.04° → 0.04° | 0.003° → 0.005° | 0.03 → 0.08 | | |
| 32×12, moderate | 0.19° → 0.27° | 0.007° → 0.018° | 0.08 → 0.36 | 0.20 → 0.20 | |
| 32×12, storm | 0.66° → 0.62° | 0.03° → 0.04° | 0.32 (0.26) → 0.87 (0.43) | 0.24 → 0.31 | 0.014° → 0.015° |

The 7×17 hull's keel stays at least 0.85 blocks under the surface it rides in a storm (1.68 at rest). Bow spray of the
7×17 hull in a storm: 8 in a minute (29 without the once-per-crest rule). The starter sloop at rest with its deck hatch
open took no water in a minute of moderate, rough or storm sea (the moderate run in the strongest set of the wave
groups): the crests at the hull reach 0.6, 1.1 and 1.2 blocks and the sloop rides up with them, while water must reach
the deck to run down the hatch. A low side hatch 0.2 blocks above the waterline still fills in a storm.

Setup as for WAV3: `./gradlew :neoforge:runClient`, a creative world, default config (delete the old
`pirates_n_ships-server.toml` and `-client.toml` in the world's `serverconfig` and in `config`, or set the values above,
since an existing file keeps the old defaults), a starter sloop on open sea with `/pirates ship place starter_sloop
assemble`, a beach in view. Please send short clips of steps 1 to 3 and say for each whether it is too little, right or
too much.

1. **Clear weather.** `/weather clear`, `/pirates waves set calm`, then `/pirates waves set moderate`.
   - **Expected:** calm: a visible but gentle, long swell (you see the water rise and fall against the hull and the
     beach, a hand's breadth); the sloop lies nearly still. Moderate: clear low waves running across the sea, in sets,
     the sloop rocking gently (about 1–2°) and rising and sinking with them; a few foam streaks on the crests. No water
     comes into the open hatch.
2. **Rain.** `/weather rain`, `/pirates waves set rough`.
   - **Expected:** clear crests about a block high that the sloop rides: the hull rises on each crest and sinks into
     the trough, rolling a few degrees, unevenly. Some spray at the bow when it meets a crest head on. Foam streaks mark
     the crests, the troughs nearly clear.
3. **Thunder.** `/weather thunder`, `/pirates waves set storm`. Beam on for a minute, then turn into the waves.
   - **Expected:** big seas: long crests two blocks and more high in the sets, troughs as deep, the horizon broken up.
     Beam on the sloop rolls about 4–5° and rises and falls a block or more; head on the bow climbs each crest and drops
     into the trough, with spray once per crest it digs into (not a constant fountain). Foam about twice the moderate
     sea's, on the crests. It never capsizes from the waves alone. Is it extreme enough now? `waves.amplitude` scales
     everything (try 1.5).
4. **The shore in a storm.** Stand at the waterline and look along a beach, then at a steep coast from far away.
   - **Expected:** the waves die out over the last six blocks before the sand and never rise over the beach blocks.
     Far away (beyond 32 and 128 blocks, where the cells get coarse) a coast may show a short vertical step in the water
     where a coarse cell over the coast lies flat next to a moving fine cell; it is taller now with the higher waves.
     Tell us if you see one and where.
5. **Foam density.** In the storm and in the moderate sea, look around from the deck.
   - **Expected:** fewer white streaks than before WAV4 (the storm used to cover the water): lines of foam along the
     crests, little in the troughs, about twice as many in the storm as in the moderate sea.

### Known limits

- The drawn surface and the hull's response follow the same field, but the hull rides about two thirds of each crest:
  on the biggest crests the water still rises up the hull's side by a block or so.
- An open deck hatch on the sloop stays dry at rest even in a storm; only hatches near the waterline take water.
- An existing config file keeps the old defaults (`ship_torque` 26, `heave_strength` 0.5, `heave_per_mass` 6,
  `foam_density` 2.5, `surface_full_depth` 4).

## WAV5: the same water texture near and far

**What changed for the player.** The human (night screenshot): "the water looks different two chunks away, it has for
some reason a different texture". The far rings of the drawn sea (4-block cells from 32 blocks, 16-block cells from 128)
stretched the water sprite over a whole cell, since a sprite in the block atlas cannot repeat inside one quad, so the
texture grew 4 and 16 times coarser at the ring borders. Now the sea surface is drawn with its own small texture: the
current frame of `block/water_still` (a resource pack's too), with the atlas's mipmaps and repeat wrapping, refreshed
whenever vanilla's animation moves to the next frame (every 2 ticks), and the texture coordinates are world blocks, so
every ring shows one tile per block like vanilla's water. Same shader, colour, light, transparency and fog as before.
Also, a coarse cell over a coast no longer lies flat: each of its corners takes the depth fade of the water around that
corner (the near ring's rule), so the step at the ring borders by a beach (WAV4: up to ~2.7 blocks in a storm) is gone.
No config change.

Setup as for WAV3 (`./gradlew :neoforge:runClient`, then step 6 on Fabric), a creative world, a beach and open sea in
view, render distance 12 or more. Please send a screenshot of steps 1 and 3 and the frame times of step 5.

1. **Near and far, day and night.** `/time set noon`, stand on the beach or a hill and look out to sea; then
   `/time set midnight` and look again.
   - **Expected:** the water at 10, 40 and 200 blocks has the same texture: the fine ripple pattern of vanilla's water,
     smaller with distance and fading into the mipmaps far away, but with no band where it suddenly turns coarser or
     smoother at about 32 and 128 blocks. At night the same. Next to a lake or a river (vanilla's water) the sea looks
     the same.
2. **Animation.** Watch the water near and far for a few seconds.
   - **Expected:** the ripples flow everywhere at vanilla's speed, near and far alike; nothing frozen, no flicker.
3. **Ring borders.** `/pirates waves set storm`, `/weather thunder`. Look across open sea at 32 and 128 blocks out, then
   along a beach where it crosses those distances.
   - **Expected:** no visible seam, crack or step at the ring borders over open sea; at the beach the waves die out
     toward the sand the same way near and far, no wall of water at 32 or 128 blocks. Known limit: a small island or
     sandbar far out (smaller than a 16-block cell, its corners in deep water) may have crests drawn over it.
4. **Resource pack.** If you have one with a different water texture, turn it on (F3+T reloads).
   - **Expected:** the sea shows the pack's water, animated, near and far.
5. **Frame time.** F3 at render distance 12 and 32, in the storm, looking out to sea.
   - **Expected:** about the same as after WAV3/WAV4 (within noise).
6. **Fabric.** Repeat steps 1, 3 and 5 with `./gradlew :fabric:runClient`.
   - **Expected:** the same.

### Known limits

- The surface's copy of the water animation counts its own ticks from the last resource reload; vanilla's atlas does the
  same, so they run in step, but they may be a tick apart (invisible except right next to vanilla still water).
- Land wholly inside a far cell, away from its corners (a small island, a thin sandbar), can have crests drawn over it,
  since the cell's corners lie in deep water (before WAV5 such a cell lay flat).

## WAV7: one sea for the ships and the drawn water

**What changed for the player.** The human: "check if the boat movement on waves is actually synched with the waves in
the water. sometimes it seemed to me as if these were two separate systems". They were, a little: the wave field was
anchored (WV1), each ship's physics at the ship's hull and the drawn sea at the player's ship or at the camera (WAV3),
and two anchors gave two phases at the same point. Measured on a storm at (3000, −2000) with the waves 20° off the
trains' reference bearing: the drawn height at a ship's bow differed from the height the physics used by up to
0.16 blocks with the sea anchored at that ship (aboard), and by up to 1.2 blocks (crests drawn where the ship met a
trough) with the camera anchor 40 blocks away (watching from the quay). Now there is one sea for everything: the height
at a point and moment is the same for every ship, the spray and spill, the foam, the wake and the drawn surface. To make
that possible far from spawn, the waves no longer turn continuously with the wind: they keep their direction until the
wind (with its slow offset) has moved more than `waves.direction_step_degrees` (10°) away, and then crossfade to the new
direction over `waves.direction_fade_seconds` (15 s). New server config: those two values.

Setup: `./gradlew :neoforge:runClient`, a creative world with open sea and a quay or beach, `wave_effects.surface` on,
a starter sloop in the water. Please send a short video or a few screenshots of steps 1 to 3.

1. **From the quay.** `/pirates waves set storm`. Stand on the quay or a beach and watch the sloop sailing past (a second
   player at the helm, or anchored a little off the shore), and a vanilla boat in the water nearby.
   - **Expected:** the sloop's bow and stern rise on the crests the drawn sea shows under them and sink into its troughs,
     in step; a crest you see run under the hull lifts it as it passes. The vanilla boat (once WAV6 has landed) climbs
     the same crests. Before WAV7 a ship 40 blocks from you could rise while the water under it was drawn in a trough.
2. **Aboard.** Board the sloop and sail into the waves, then across them.
   - **Expected:** your bow climbs the crest you see in front of it and drops into the trough behind it; no crest passes
     through the hull without lifting it. (The hull rides about two thirds of a crest's height by design, WAV4: the
     water still laps a little up the sides on the biggest crests.)
3. **A direction change.** `/pirates waves set storm 270` (waves from the west), wait 5 s, then `/pirates waves set storm 0`
   (from the north) and watch the open sea for 20 s. The command turns the sea at once; for the gradual turn of normal
   play, `/pirates waves clear` and `/weather thunder` and watch over a few in-game hours, or set
   `waves.direction_step_degrees` to 1 to see more steps.
   - **Expected:** with the command the crests swing at once (a held direction applies immediately, as before). In normal
     play, every so often (when the wind has moved 10° away) the crests swing to the new direction over about 15 s: for
     a few seconds the sea looks choppier and a little lower while the two patterns overlap, then the new rows of crests
     run on. Nothing jumps, and the ships keep riding what you see throughout.
4. **Far from spawn.** `/tp @s 12000 ~ -9000` (open ocean), spawn or sail a sloop there, `/pirates waves set storm`.
   Repeat steps 1 and 2. If you can, also try `/tp @s 1000000 ~ 1000000`.
   - **Expected:** the same as near spawn: the waves run smoothly at their normal speed (no jitter, no racing or frozen
     crests), and the ship rides the drawn crests. (Sable itself stalls slow motion far out, `docs/sable-notes.md`
     §9.0l; that is about the ship's drift, not the waves.)
5. **Fabric.** Repeat steps 1 and 2 with `./gradlew :fabric:runClient`.
   - **Expected:** the same.

### Known limits

- The client blends the size of the sea (height, peak wavelength, wave groups) between syncs as before, so while the
  weather changes the state the drawn waves can be up to a sync interval (3 s) behind the server's in height; their
  crests stay in the same places.
- Within a few blocks of a shore the drawn waves fade with the water depth (WAV3), the physics' do not; a ship never
  sails there.
- During a direction crossfade the two seas partly cancel, so the sea is up to about a third lower for a few seconds
  around the middle of the fade.

## WAV6: vanilla boats ride the waves

**What changed for the player.** The human: "the regular minecraft boats are not reacting to the waves". On the open
sea (still water at sea level with air above, deeper than one block, outside any dry hull) a vanilla boat now floats on
the moving surface: its water level is the still level plus the wave height at the boat, faded toward the beach like
the drawn sea, the same on the server and on the client of the player who rows it. The hull model leans along the slope
of the sea (at most `wave_effects.boat_tilt_degrees`, default 8, eased); the rider sits upright as in vanilla. Items
floating on the open sea bob with the surface. In lakes, rivers, one-block-deep water, on a deck or pier and inside a
hull nothing changes. New server config `waves.boats` and `waves.floating_items` (both on), client
`wave_effects.boat_tilt_degrees`.

Setup: `./gradlew :neoforge:runClient` (then step 7 on Fabric), a creative world by an ocean with a beach, the starter
sloop or any ship in the water, `/pirates waves set storm`, `/weather thunder`. Please send a short clip or screenshots
of steps 1 to 3.

1. **Row into the storm beside a ship.** Place an oak boat next to the ship, get in and row out a little, then stop.
   - **Expected:** the boat climbs the crests and sinks into the troughs (about ±1 block in a storm, more in the bigger
     sets), on the same crests as the ship beside it and in step with the drawn sea around it: the water line stays at the hull's side, the sea never covers the
     boat or leaves it hanging above a trough. The bow and the sides lean with the slope, a few degrees, smoothly.
2. **No snapping for the rider.** Row about, turn, stop, and get in and out a few times.
   - **Expected:** no jerks or teleports of the boat or the camera, none when mounting or dismounting (the server takes
     over the empty boat at the same height).
3. **A watching player.** Open to LAN with a second client (or watch an empty boat drift), look at the boat from the
   ship's deck.
   - **Expected:** the boat moves smoothly up and down on the crests the watcher's drawn sea shows; it never jumps.
4. **The beach.** Park a boat in the shallows (one block of water) and one on the sand.
   - **Expected:** both stay put; boats in water two to five blocks deep rise and fall less than out at sea.
5. **Lakes and rivers.** Place a boat on a lake above or below sea level and on a river.
   - **Expected:** vanilla: flat, still.
6. **Items.** Throw a few items into the open sea from the ship and from the beach.
   - **Expected:** out at sea they bob with the swell at the surface; in the shallows they lie as in vanilla.
   `/config` or the server config with `waves.boats = false`: boats float flat again; `waves.floating_items = false`:
   items float flat; client `wave_effects.boat_tilt_degrees = 0`: boats rise and fall but do not lean.
7. **Fabric.** Repeat steps 1, 2 and 6 with `./gradlew :fabric:runClient`.
   - **Expected:** the same.

### Known limits

- A boat reads the one global sea (WAV7) through `SeaStates#heightAt` on the server and `ClientWaves#heightAt` on the
  client, so it rides the same crests as the ships and the drawn sea; while the weather changes the client's blended
  sea can be up to a sync interval behind the server's in height (see WAV7), so a boat changing hands (mounting,
  dismounting) may settle by a few hundredths of a block.
- A boat that comes down a crest onto a beach collects fall distance like a boat dropping from a ledge; a very steep
  storm crest at a beach could in theory break it.

## WAV8: the surface at obstacles, waves at the shore, the shore's sounds

The rules are covered by JUnit (`ObstacleRuleTest`: a post, a pier of piles, a two- and a five-block wreck, a beach,
a lily pad, an islet in a one-deep lagoon, an unloaded neighbour; `ShoreRulesTest`: run-up share and height, wet sand,
break or lap per sea state, the waterline along a beach and round a corner, the spread of the sound points;
`SurfaceMesherShoreTest`: the mesh over a post follows the sea, the run-up vertices, wash and wet quads at a beach).
What only the game shows:

1. **A post or a wreck in a storm.** `/pirates waves set storm`, build a 1×1 log post from the sea floor to two blocks
   above the water in open sea (or go to a shipwreck), and watch it from a boat and from under water.
   - **Expected:** in every trough the post stands out of the water with the surface sinking round it; in every crest
     the water climbs its sides. No pile of flat water in the trough, no hole in the crest, no funnel seen from below.
     The same for a row of pier piles, a two-block wreck and a lily pad over deep water (the lily pad stays at its
     height, the water rises over it in a crest and sinks below it in a trough).
2. **A beach in a storm.** Stand on a gentle sand beach.
   - **Expected:** each crest washes a sheet of water up to about three blocks up the sand (less where the beach is
     steep), whitish while it breaks, and drains back in the trough; the sand it covered stays darker for about three
     seconds. Foam and splashes along the waterline when a big crest arrives. The surf sound and the breaking-wave
     sound are still silent (their files are not downloaded yet; no warning in the log).
3. **A calm bay.** `/pirates waves set calm`, the same beach.
   - **Expected:** a thin line of foam laps up the waterline and back with each small wave, no spray; a quiet lapping
     sound from the nearest stretch of shore, coming from its direction, fading as you walk inland (gone by about 48
     blocks) and when you dive.
4. **A quay wall in a storm.** Stand on a stone quay one block or more above the water.
   - **Expected:** at the bigger crests water splashes up the wall's face (splashes and white puffs up to about a block
     and a half). No wash sheet on top of the quay.
5. **Turning things off.** Client config `wave_effects.shore_break = false`: no foam or spray at the shore;
   `shore_sounds = false`: the lapping fades out; `shore_runup_blocks = 0`: the water stops at the waterline;
   `obstacle_ring = 0`: posts pin the surface again (the old look).
6. **With Sodium (or Embeddium, Iris).** Repeat steps 2 and 3.
   - **Expected:** nothing breaks: the water stays flat (no run-up, no wet band), the foam at the waterline lies at
     the still level, the lapping sound plays.
7. **Fabric.** Repeat steps 1 to 3 with `./gradlew :fabric:runClient`.
   - **Expected:** the same.

### Known limits

- A lily pad's own block keeps vanilla's flat water top under it, so in a deep trough a small flat square of water
  may show under the pad.
- The obstacle and run-up columns at a chunk's edge are settled when the chunk is read; a neighbour chunk that loads
  later is taken into account at the next refresh (about a second near you, ten seconds farther away).
- The surf loop and the breaking-wave one-shots wait for their recordings (see `docs/credits.md`, "Still to
  download").
