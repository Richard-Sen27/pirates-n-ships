# Sail plans before and after SHIP5

Measured by `SailPlanGameTests` (NeoForge, 2026-10-21): each shipped template placed bow north in a 160 × 160 basin
(11 blocks of water) and assembled by `ShipTemplatePlacer` (nets strung, stays rigged, as at a shipwright or a
voyage), settled 5 s, then all sail set with the wind on the starboard beam, kept there as she turns:

- **reach**: wind 6 (the middle of the clear-weather range) for 20 s; speed = mean forward speed over the last 5 s,
  heel = mean |roll| over the same window ("most" = the largest |roll| of the reach);
- **gale**: then the strongest wind the wind model makes (36.96: a thunderstorm at the peak of the strongest gust) on
  the same beam; heel = the largest |roll| (the test asserts it stays within `stability.max_heel_degrees`, 25).

"Before" is the code and templates at the SHIP5 branch point (the gale phase then ran 15 s and the fastest hulls met
the basin's wall, so only the gale heel is compared; the after run's gale is 10 s). Areas in blocks²: square +
triangular, from the sailing runtime.

| Template | Sails before | Sails after | Reach speed before → after [blocks/s] | Reach heel before → after [°] | Gale heel (most) before → after [°] |
|---|---|---|---|---|---|
| starter_sloop | square 48 (jib cleats bare) | square 48 + jib 44 | 0.25 → **0.84** | 1.7 → 5.7 | 8.3 → 10.4 |
| starter_sloop_basic | square 48 | square 48 + jib 44 | 0.26 → **0.87** | 0.4 → 5.0 | 10.1 → 10.4 |
| navy_sloop_armed | square 48 (jib cleats bare) | square 48 + jib 44 | 0.24 → **0.82** | 0.4 → 4.4 | 10.1 → 10.3 |
| pirate_sloop_armed | square 48 (jib cleats bare) | square 48 + jib 44 | 0.24 → **0.82** | 4.0 → 3.7 | 10.0 → 11.5 |
| brig | 4 square 142 (jib cleats bare) | 4 square 142 + jib 38.5 | 0.32 → **0.53** | 9.8 → 10.7 | 15.5 → 15.8 |
| navy_brig_armed | 4 square 142 (jib cleats bare) | 4 square 142 + jib 38.5 | 0.32 → **0.53** | 9.5 → 10.5 | 15.7 → 16.2 |
| pirate_brig_armed | 4 square 142 (jib cleats bare) | 4 square 142 + jib 38.5 | 0.32 → **0.53** | 9.3 → 10.7 | 16.1 → 16.0 |
| cutter | boomed main 45 + jib 36 | unchanged | 1.63 → 1.63 | 18.1 → 18.9 | 23.1 → 23.4 |
| navy_cutter_armed | boomed main 45 + jib 36 | unchanged | 1.56 → 1.51 | 19.0 → 17.4 | 23.0 → 23.3 |
| pirate_cutter_armed | boomed main 45 + jib 36 | unchanged | 1.56 → 1.56 | 19.2 → 19.0 | 23.9 → 23.5 |
| merchant_cog | square 60 (jib cleats bare) | square 88 + jib 50 | 0.16 → **0.57** | 2.3 → 1.8 | 6.1 → 6.9 |

The heel on the reach is a mean over a short window in a wind kept on the beam while the ship slowly turns; the heel
tests below are the bounds the plans had to keep.

## The bounds the plans kept

- `SailingGameTestsHeel` (SH1's targets on the starter sloop, wind from the east): full sail in wind 6 **5.55°** steady
  (target ≤ 6; 3.4 before), in wind 12 **8.83°** (≤ 12), in the strongest wind max 10.2° and upright within 0.5 s of
  furling. `sloopWithoutStabilityHeelsFar` measures the square sail alone, as SH1 did: with the jib and no righting
  torque she capsizes.
- `BrigTrimGameTests` (SHIP2's beam reach in wind 6, armed brig): 0.53 blocks/s (0.32 before), 11.13° steady (bound
  12). With the 49.5 jib (the tack on TPL3's cleat [4, 10, 1]) she made 0.60 blocks/s at 9.68° in one run and 12.12°
  (failed) in another after batch 13 landed, so the jib's tack moved two blocks in to [4, 10, 3] (38.5) for margin.
- `CutterGameTests`: the cutter's plan is SHIP4a's.
- `MerchantCogGameTests`: the cog 0.57 blocks/s against the sloop's 0.85 on the same reach, still the slower.
- Every template's steady heel in the strongest wind stays within `stability.max_heel_degrees` (25); the cutters come
  closest (steady 22.8 to 24.0, largest 23.3 to 24.1 in scoped runs). A jib on the cutter's bowsprit tip (42 for 36)
  measured 24.1 to 24.4 scoped and 25.6 in the full suite, so the cutter keeps SHIP4a's plan. Her steady heel there is
  the same with 81 or 87 blocks² of sail: at 37 blocks/s of wind the sails' moment is many times the stability
  model's cap per mass, and the heel sits where `RightingModel.limitHeel` fades it out below 25°; how far a gust swings
  past that is the stability model's (SAIL7, SH1), not the plan's, so `SailPlanGameTests` bounds the steady heel and
  logs the largest.

## The larger plans that were tried and cut

Built through the lab, measured, and reduced again (the brief: reduce the plan, not the cap):

| Plan tried | Area | Result | Bound |
|---|---|---|---|
| sloop: square 9 × 8, jib 55, boomed main 52 | 72 + 107 | 7.7° at full sail, wind 6 | SH1: 6 |
| sloop: square 48, jib 44, boomed main 52 | 48 + 96 | 8.9° at full sail, wind 6; bow 1.5° up dead before the strongest wind | SH1: 6; SH3: −1 |
| brig: courses and topsails 94 + 111, jib 58.5, spanker 60 | 205 + 118.5 | 14.5° steady on the reach | SHIP2: 12 |
| brig: SHIP2's square sails, jib 49.5, spanker 60 | 142 + 109.5 | 15.2° steady on the reach | SHIP2: 12 |
| cutter: boomed main 60 on a boomkin, jib 45.5, staysail 22 | 127.5 | 30 to 33° in the strongest wind | 25 |
| cutter: SHIP4a's main 45, jib 42 (tack on the bowsprit's tip) | 87 | largest 24.1 to 24.4° scoped, 25.6° in the full suite | 25 |
| brig: SHIP2's square sails, jib 49.5 | 142 + 49.5 | 9.68 and 12.12° steady in two runs | SHIP2: 12 |

Sail by sail (a scratch experiment, beam reach in wind 6, mean |roll| and forward speed after 15 s; not committed):

| Sails set | Sloop heel, speed | Brig heel, speed |
|---|---|---|
| square only | 1.1°, 0.23 | 9.4°, 0.29 |
| square + jib | 5.1°, 0.84 | 11.1°, 0.58 |
| square + boomed sail | 7.6°, 0.88 | 12.4°, 0.59 |
| all | 9.0°, 1.46 | 13.8°, 0.87 |
| jib only | 2.2°, 0.63 | |
| jib + boomed sail | 8.9°, 1.35 | |

On a beam reach the square sails drive little and the fore-and-aft sails drive well, but a boomed sail auto-trimmed to
the wind also heels a hull far more per block² than a square one. With the current righting model and bounds the sloop
and the brig have room for their jib only. A boomed mainsail on the sloop (nearly doubling her reach speed again) and a
spanker on the brig are ready to add as soon as the sail model (SAIL7) or the heel bounds change: the cells were
checked clear (the boom at y 10 over the sloop's quarterdeck, y 12 over the brig's; the brig's flag would move to the
fore masthead, out of the boom's path).
