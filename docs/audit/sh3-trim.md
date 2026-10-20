# Trim under sail before and after SH3

Measured by `SailingGameTestsTrim` (2026-10-20): each shipped template placed bow north in a 160 × 160 basin, 11 blocks
of water, settled for 5 s, then all sail set with the strongest wind the wind model makes (37 blocks/s, a thunderstorm
at the peak of a gust) kept dead astern, where a square rig drives hardest. Steady trim = mean pitch over the last 5 s
of a 15 s run, against the trim at rest, + = bow down. The test asserts −1° to `stability.max_pitch_degrees` (3°).

"Before" is the code of `main` at the SH3 branch point (pitch scaled by `sail_heel_factor` 0.25 and capped like the
heel at 3 per kpg and 25°, no longitudinal righting). "After" is SH3's defaults: `sail_pitch_factor` 0.05,
`max_pitch_torque_per_mass` 0.6, `max_pitch_degrees` 3, `pitch_righting_factor` 0.3, `max_pitch_metacentric_height` 6,
and the sails' drive moved 70 % of the way down to the keel centre for its pitching moment (the keel's and rudder's forces are drag, not drive: counted in, a ship pushed without sails got the keel drag's couple almost in full).

| Template | Hull L × B, draft | Before: steady trim (most) | After: steady trim (most) | Speed after |
|---|---|---|---|---|
| starter_sloop | 29 × 9, 3.6 | 2.25 (2.25) | 0.58 (0.58) | 4.0 m/s |
| starter_sloop_basic | 29 × 9, 3.5 | 2.22 (2.23) | 0.57 (0.57) | 4.1 m/s |
| navy_sloop_armed | 29 × 9, 3.7 | 2.12 (2.12) | 0.58 (0.58) | 3.9 m/s |
| pirate_sloop_armed | 29 × 9, 3.7 | 2.09 (2.10) | 0.58 (0.58) | 3.9 m/s |
| brig | 32 × 9, 4.9 | 7.92 (9.83) | 0.78 (0.79) | 5.0 m/s |
| navy_brig_armed | 32 × 9, 4.9 | 7.76 (9.57) | 0.79 (0.80) | 5.0 m/s |
| pirate_brig_armed | 32 × 9, 4.9 | 7.61 (9.31) | 0.79 (0.80) | 5.0 m/s |
| cutter | 21 × 7, 3.5 | 15.66 (16.16) | −0.39 (−0.28) | 5.6 m/s |
| navy_cutter_armed | 21 × 7, 3.6 | 23.40 (24.38) | −0.49 (−0.30) | 5.6 m/s |
| pirate_cutter_armed | 21 × 7, 3.6 | 23.73 (24.03) | −0.50 (−0.31) | 5.6 m/s |
| merchant_cog | 26 × 11, 4.9 | 2.30 (2.72) | 0.55 (0.57) | 2.6 m/s |

The two-master of the pier screenshot is a brig: 8 to 10° bow down before, about 0.8° after.

## Why three changes and not one

1. **The pitch budget alone** (`sail_pitch_factor` 0.05 with its cap) took the brig from 7.9 to 4.5° and the cutter
   from 15.7 to 10.2°, no further: most of the trim was not our sails' moment. The drive is applied at the centre of
   mass and Sable's own water drag on the submerged blocks, which balances it at a steady speed, acts below it, an
   unscaled bow-down couple (`docs/sable-notes.md` §9.0f). Moving the drive fully down to the keel centre for its
   pitching moment overshot (0.7 to 4° bow up): Sable's drag acts higher, on a hollow hull's sides too. 70 % of the sails' force
   lands every template between 0.5° bow up and 0.8° bow down.
2. **Longitudinal righting** (`pitch_righting_factor` 0.3) gives the long hulls a trim stiffness that grows with `L²`;
   the heel's metacentric height cap of 1.5 held every shipped hull to the heel's stiffness, hence its own cap
   (`max_pitch_metacentric_height` 6). It also covers the dry lift's stale centroid between re-analyses (it moves only
   after 5° of tilt, so a ship that trims less than that gets no bow-up help from the dry hull: the sloop ran 5° bow
   down until its re-analysis and then 1.1°).
3. **Measured alternatives:** stiffness alone needed `pitch_righting_factor` 2.5 with a cap of 48 to bring the cutter
   to 2.3°, and at 1.5 the 5×5 cargo hull no longer trimmed to its chest of iron (0.56 against the test's 0.8 blocks).

## Cargo, heel, turns, waves after SH3

- A chest of iron in the 5×5 cargo hull (`CargoWeightGameTests`): trim 0.92 blocks toward the chest (SH1 measured
  1.70 with no pitch righting, 1.09 at factor 0.1), sink 0.49 blocks; the thresholds (0.8, 0.4) are unchanged.
- Heel on a beam reach at full sail (`SailingGameTestsHeel`, sloop): 3.4° at 6 blocks/s and 6.6° at 12 (2.3 and 6.4
  before), 8.0° steady in the strongest wind (8.2 before); every heel run's steady trim between −1 and 3°. The armed
  brig on a reach at 6 (`BrigTrimGameTests`): 10.0° as before.
- Heel in a hard turn before a wind of 12 (`SailingGameTestsTurning`, against the heel just before the turn): sloop
  0.26° before, 1.3° after; brig 1.9° before, 1.0° after. The sloop leans more because the sails' and the keel's roll
  no longer cancel each other inside one scaled sum; both stay far inside `max_turn_heel_degrees` (8). Steady circle
  unchanged: sloop 3.30 → 3.34 L, brig 3.42 → 3.36 L. The brig's rate rose 1.62 → 1.72 deg/s with her speed (1.55 →
  1.63 blocks/s, the bow no longer pressed down), so the test compares the circle, not the rate.
- Waves (`WaveGameTests`): green.
