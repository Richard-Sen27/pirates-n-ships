# Playtest: armed sailors and sailor looks (work package MOB5)

The server side (the arming and look rolls and their save, an armed sailor taking on a pirate that hit a villager or
another sailor, a zombie in range, a player who hits it; leaving a player standing by alone; `defend_players` off; an
unarmed sailor still running from a pirate; the musket firing at a monster 10 blocks off; `arms_enabled` off; a hired
armed sailor aboard with its cutlass and look, and back again on dismissal; merchant fighters armed) is covered by
GameTests, and the defence rule by JUnit. This file checks what only a real client shows: the four looks, the weapons in
hand, the musket animations on a sailor, and how a defence feels. Please send screenshots and `latest.log` if anything
differs.

Setup: a survival world with cheats, `/difficulty normal`, default config. Stand on open, flat ground in daylight.

## 1. The four looks, front and back
1. `/pirates mob spawn sailor unarmed 0`, then `... unarmed 1`, `... unarmed 2`, `... unarmed 3`, a block apart.
2. Expected, front and back (screenshot both):
   - look 0: the original sailor, grey-blue knitted cap, red and white striped shirt, brown beard.
   - look 1: no cap at all (no floating cap cubes, nothing transparent where the head should be), red hair, freckles on
     the face and forearms, blue and white striped shirt, black neckerchief.
   - look 2: red ribbed woollen cap, grey hair and full grey beard, a brown coat open at the front over a linen shirt,
     the coat's back seam; grey neckerchief.
   - look 3: a woman, red dotted kerchief over dark hair, a dark braid hanging down the back of the head and the shirt,
     tied off with a red rag; cream shirt with rolled sleeves.
3. All four: canvas slops to mid-calf, black shoes; walk them about (`/pirates mob spawn sailor 4`): no stretched or
   missing pixels on arms and legs while walking.

## 2. Weapons in hand
1. `/pirates mob spawn sailor cutlass 2` and `/pirates mob spawn sailor musket 1`.
2. Expected: the cutlass sailor holds a cutlass in its right hand (or left, if it is left-handed); the musket sailor holds
   the musket in its right hand like a navy soldier at rest.

## 3. Defending a villager from a pirate
1. Spawn `/pirates mob spawn villager`, two blocks away a cutlass sailor, and six blocks away a pirate. Make the pirate
   hit the villager: stand behind the villager in creative (pirates ignore creative players), or `/damage` the villager
   `by` the pirate: `/damage @e[type=pirates_n_ships:villager,limit=1,sort=nearest] 1 minecraft:mob_attack by @e[type=pirates_n_ships:pirate,limit=1,sort=nearest]`.
2. Expected: within a second the sailor turns on the pirate and fights it with the swordplay (wind-up, parries); the
   pirate fights back. The villager runs.

## 4. Defending against a zombie
1. At dusk or with a helmet-wearing zombie: `/summon zombie ~8 ~ ~` near a cutlass sailor and a villager.
2. Expected: the sailor walks at the zombie and fights it instead of running; an unarmed sailor nearby runs.

## 5. A player passing by
1. Switch to survival. Walk round an armed sailor for half a minute, close up, with a bounty if you can get one.
2. Expected: it looks at you but never attacks. Hit it once: it fights you. Run off and wait 30 seconds
   (`mobs.grudge_ticks`): it gives up.

## 6. The musket
1. `/pirates mob spawn sailor musket` and `/summon husk ~10 ~ ~ {NoAI:1b}`.
2. Expected: the sailor raises the musket (aim pose, the musket following the husk), fires after about a second (smoke,
   bang), plays the reload over about 5 seconds, fires again. Step in close as the husk would: it shoves with the butt.
   Screenshot the aim pose.

## 7. Hiring keeps weapon and look
1. Moor your own ship at a seafarer village (a free hammock aboard, 10 doubloons). `/pirates mob spawn sailor cutlass 3`
   on the quay.
2. Sneak-use the sailor: chat names the fee. Sneak-use again: it is hired.
3. Expected: a crew member on your deck in look 3 (the woman with the kerchief and braid), holding the cutlass. Screenshot.
4. Sneak-use the captain's whistle on it: it is a sailor again on the spot, same look, cutlass in hand.
5. Try the same with a sailor outside any port: chat says it only signs on in a port.

## 8. Merchant convoy fighters
1. Find or wait for a merchant convoy (`/pirates world voyages`, sail near one).
2. Expected: its fighters (2 by default) are sailors in mixed looks holding a cutlass or a musket, standing on the open
   deck; they fight boarders who hit them or the crew, and never shoot at you while you only look.

## 9. Config off
1. Set `mobs.sailors.arms_enabled = false` in the server config and reload (`/reload` or restart).
2. Expected: every sailor's weapon disappears from its hand within a tick, and sailors run from pirates and monsters as
   before. Set it back: the weapons return.
3. Set `mobs.sailors.looks_enabled = false`: new sailors (`/pirates mob spawn sailor 4`) all wear look 0; existing ones
   keep theirs.
