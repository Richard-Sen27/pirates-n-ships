// Model builder and exporter for pirate.bbmodel, sailor.bbmodel, navy_soldier.bbmodel, navy_officer.bbmodel
// (M3-art) and pirate_captain.bbmodel (ART6). Run in Blockbench (risky_eval) after seafarer_skins.js:
//   eval(require('fs').readFileSync('<repo>/art/models/entity/seafarer_models.js', 'utf8'))
//   SF.make('pirate', '<repo>')    opens a new GeckoLib project tab, builds, paints and animates it
//   SF.exportAll('<repo>')         writes geo, texture and project file of the open project
// Every type keeps the crew member's rig exactly (M2.BONES and M2.CONTRACT of crew_member_model.js: same bones,
// pivots and box-UV contract cubes) and adds detail cubes inside the contract bones, so the shared
// crew_member.animation.json drives it. Coordinates are file (Bedrock) coordinates as in crew_member_model.js: the model
// faces -z, its right side is -x; M2.mirror flips each element for Blockbench. A detail face is a colour patch name
// (SF.PATCHES[type]), 'R:<region>' (SF.REGIONS[type], a painted area of the sheet) or null (left out).
window.SF = window.SF || {};

const T = (bone, name, from, to, tex, extra) => Object.assign({bone, name, from, to, tex}, extra || {});
const sides = (r, rest) => Object.assign({north: r, south: r, east: r, west: r}, rest || {});
// both sides of the body: c for the right (-x) side; the left copy mirrors x, the z and y rotations and swaps the
// east and west faces (SF.mirror, the same flip M2.mirror does for Blockbench)
SF.mirror = function (c) {
  const o = Object.assign({}, c);
  o.from = [-c.to[0], c.from[1], c.from[2]]; o.to = [-c.from[0], c.to[1], c.to[2]];
  if (c.origin) o.origin = [-c.origin[0], c.origin[1], c.origin[2]];
  if (c.rot) o.rot = [c.rot[0], -c.rot[1], -c.rot[2]];
  if (c.faces) {
    o.faces = Object.assign({}, c.faces); delete o.faces.east; delete o.faces.west;
    if (c.faces.west !== undefined) o.faces.east = c.faces.west;
    if (c.faces.east !== undefined) o.faces.west = c.faces.east;
  }
  return o;
};
const pair = (c, rn, ln) => [Object.assign({}, c, {name: rn}), Object.assign(SF.mirror(c), {name: ln})];

SF.DETAILS = {};

// MOB4: optional child bones of a type, [name, parent, pivot] in file coordinates; a detail cube names one as its bone.
// The mod shows or hides them per pirate kind (PirateModel, PirateKind.bones); no animation keys them.
SF.CHILD_BONES = {
  pirate: [['v_tricorne', 'hat', [0, 24, 0]], ['v_headscarf', 'hat', [0, 24, 0]], ['v_bandana', 'hat', [0, 24, 0]],
    ['v_eyepatch', 'head', [0, 24, 0]], ['v_beard', 'head', [0, 24, 0]], ['v_hook', 'left_arm', [5, 22, 0]]]
};

// MOB4: the cubes of the pirate kinds' optional bones (bandana and eyepatch are today's cubes, above). Patch names are
// sheet slots (SF.PIRATE_PATCHES, extended by the MOB4 block of seafarer_skins.js); each kind's sheet paints them its
// own colours. Tricorne: the navy soldier's build (crown, back wall, two front walls at +-28.4 degrees meeting at the
// front point, floor plates) in flat patches with a trim edge. Headscarf: a cloth cap tied at the back with a tail.
// Beard: a full beard under the mouth. Hook: a wooden cuff over the left hand with an iron shaft and a hook turned
// forward.
SF.pirateKindDetails = function () {
  const wall = (name, sign) => {
    const cx = 2.9 * sign, cz = -1.0, a = 28.4 * sign;
    return [
      T('v_tricorne', name, [cx - 0.35, 30.6, cz - 6.1], [cx + 0.35, 34.2, cz + 6.1], 'hat_d',
        {faces: {west: 'hat', east: 'hat', up: 'pk_trim', north: 'pk_trim', south: 'hat_d'}, rot: [0, a, 0], origin: [cx, 30.6, cz]}),
      T('v_tricorne', name + '_plate', [cx - (sign < 0 ? 0.3 : 2.6), 30.4, cz - 5.6], [cx + (sign < 0 ? 2.6 : 0.3), 30.8, cz + 5.6], 'hat_d',
        {faces: {up: 'hat'}, rot: [0, a, 0], origin: [cx, 30.6, cz]})
    ];
  };
  return [
    T('v_tricorne', 'tricorne_crown', [-4.2, 31, -4.2], [4.2, 33.8, 4.2], 'hat', {faces: sides('hat', {up: 'hat_l', down: null})}),
    T('v_tricorne', 'tricorne_back', [-5.9, 30.6, 4.0], [5.9, 34.2, 4.7], 'hat_d', {faces: {south: 'hat', north: 'hat_d', up: 'pk_trim'}, rot: [-10, 0, 0], origin: [0, 30.6, 4.35]}),
    T('v_tricorne', 'tricorne_back_plate', [-5.6, 30.4, 1.6], [5.6, 30.8, 4.4], 'hat_d', {faces: {up: 'hat'}}),
    ...wall('tricorne_right', -1),
    ...wall('tricorne_left', 1),
    T('v_headscarf', 'headscarf_crown', [-4.3, 28.8, -4.3], [4.3, 32.35, 4.3], 'scarf', {faces: {down: null, up: 'scarf_d'}}),
    T('v_headscarf', 'headscarf_back', [-4.3, 25.6, 3.3], [4.3, 28.8, 4.35], 'scarf', {faces: {up: null, down: 'scarf_d'}}),
    T('v_headscarf', 'headscarf_knot', [-1.2, 26.4, 4.35], [1.2, 28.2, 5.3], 'scarf_d', {faces: {south: 'scarf'}}),
    T('v_headscarf', 'headscarf_tail', [-0.9, 23.4, 4.5], [0.5, 26.4, 5.0], 'scarf', {rot: [8, 0, -10], origin: [-0.2, 26.4, 4.75]}),
    T('v_beard', 'beard', [-3.2, 21.4, -4.45], [3.2, 24.6, -2.6], 'pk_beard', {faces: {up: null, south: null, down: 'pk_beard_d'}}),
    T('v_beard', 'beard_point', [-1.6, 20.4, -4.35], [1.6, 21.4, -2.9], 'pk_beard_d', {faces: {up: null}}),
    T('v_hook', 'hook_cuff', [3.7, 9.3, -2.3], [8.3, 12.6, 2.3], 'pk_wood', {faces: {down: 'steel_d'}}),
    T('v_hook', 'hook_shaft', [5.65, 7.0, -0.35], [6.35, 9.3, 0.35], 'steel', {faces: {up: null}}),
    T('v_hook', 'hook_bend', [5.65, 6.3, -2.1], [6.35, 7.0, 0.35], 'steel_d'),
    T('v_hook', 'hook_tip', [5.7, 7.0, -2.1], [6.3, 8.6, -1.45], 'steel', {rot: [-12, 0, 0], origin: [6, 7.0, -1.8]})
  ];
};

SF.DETAILS.pirate = [
  // MOB4: the bandana's knot and tails and the eyepatch are optional child bones (SF.CHILD_BONES.pirate), shown per kind
  T('v_bandana', 'bandana_knot', [-1, 26.6, 4.55], [1, 28.4, 5.6], 'bandana_d', {faces: {south: 'bandana'}}),
  T('v_bandana', 'bandana_tail_right', [-1.6, 24.0, 4.7], [-0.5, 26.8, 5.2], 'bandana', {rot: [0, 0, -14], origin: [-1, 26.8, 4.95]}),
  T('v_bandana', 'bandana_tail_left', [0.4, 24.4, 4.7], [1.4, 26.8, 5.2], 'bandana_d', {rot: [0, 0, 18], origin: [0.9, 26.8, 4.95]}),
  T('v_eyepatch', 'eyepatch', [-3.1, 26.9, -4.3], [-0.9, 28.9, -4.0], 'black'),
  T('head', 'earring', [4, 25.4, -0.2], [4.4, 26.2, 0.4], 'gold'),
  ...pair(T('body', 'x', [-2.7, 16.5, -2.62], [-1.6, 24, -2.25], 'coat_l', {faces: {north: 'R:lapel', up: 'coat_ll'}}), 'lapel_right', 'lapel_left'),
  ...pair(T('body', 'x', [-4.3, 4, 2.3], [-0.15, 12.4, 2.85], 'coat_d', {faces: {south: 'R:tail_back', up: null}, rot: [-9, 0, 0], origin: [-2.2, 12.4, 2.55]}), 'coat_tail_right', 'coat_tail_left'),
  ...pair(T('body', 'x', [-4.85, 4, -2.3], [-4.3, 12.4, 2.85], 'coat_d', {faces: {west: 'R:tail_side', up: null}, rot: [0, 0, -5], origin: [-4.55, 12.4, 0]}), 'coat_skirt_right', 'coat_skirt_left'),
  T('body', 'sash', [-4.45, 12.7, -2.45], [4.45, 14.5, 2.45], 'sash', {faces: {up: 'sash_d', down: 'sash_d'}}),
  T('body', 'sash_knot', [2.2, 12.4, -2.85], [3.6, 14.1, -2.4], 'sash_l', {faces: {down: 'sash_d'}}),
  T('body', 'sash_end_a', [2.3, 9.8, -2.75], [3.1, 12.4, -2.45], 'sash', {rot: [0, 0, 6], origin: [2.7, 12.4, -2.6]}),
  T('body', 'sash_end_b', [3.1, 10.4, -2.72], [3.8, 12.4, -2.47], 'sash_d', {rot: [0, 0, -8], origin: [3.45, 12.4, -2.6]}),
  T('body', 'belt', [-4.4, 11.6, -2.4], [4.4, 12.7, 2.4], 'belt', {faces: {down: 'belt_d'}}),
  T('body', 'buckle', [-1, 11.4, -2.6], [1, 12.9, -2.35], 'brass', {faces: {down: 'brass_d', east: 'brass_d', west: 'brass_d'}}),
  T('body', 'buckle_hole', [-0.45, 11.85, -2.65], [0.45, 12.45, -2.55], 'belt_d'),
  ...pair(T('right_arm', 'x', [-8.5, 14.0, -2.5], [-3.5, 16.8, 2.5], 'coat_l', {faces: sides('R:cuff', {down: 'coat_d'})}), 'cuff_right', 'cuff_left').map((c, i) => Object.assign(c, {bone: i ? 'left_arm' : 'right_arm'})),
  ...pair(T('right_leg', 'x', [-4.35, 6.6, -2.45], [0.35, 8.3, 2.45], 'boot_d', {faces: sides('R:boot_cuff')}), 'boot_cuff_right', 'boot_cuff_left').map((c, i) => Object.assign(c, {bone: i ? 'left_leg' : 'right_leg'})),
  ...pair(T('right_leg', 'x', [-3.6, 0, -2.6], [-0.2, 1.3, -2.0], 'boot', {faces: {down: 'boot_d', up: 'boot_l'}}), 'toe_right', 'toe_left').map((c, i) => Object.assign(c, {bone: i ? 'left_leg' : 'right_leg'})),
  ...SF.pirateKindDetails()
];

SF.DETAILS.sailor = [
  T('hat', 'cap_brim', [-4.7, 29.4, -4.7], [4.7, 31.2, 4.7], 'cap_d', {faces: sides('R:cap_brim')}),
  T('hat', 'cap_crown', [-4.35, 31.2, -4.35], [4.35, 33.5, 4.35], 'cap', {faces: sides('R:cap_crown', {up: 'R:cap_top', down: null})}),
  T('hat', 'cap_fold', [-3.3, 33.5, -1.5], [3.3, 34.3, 3.9], 'cap', {faces: sides('R:cap_peak', {down: null}), rot: [-8, 0, 0], origin: [0, 33.5, 3.9]}),
  T('body', 'neckerchief_band', [-3.2, 23.2, -2.45], [3.2, 24, 2.45], 'kerchief_d', {faces: {up: null}}),
  T('body', 'neckerchief_flap', [-2, 22.2, -2.6], [2, 23.2, -2.2], 'kerchief'),
  T('body', 'neckerchief_tip', [-1.1, 21.0, -2.6], [1.1, 22.2, -2.2], 'kerchief'),
  T('body', 'neckerchief_point', [-0.45, 20.0, -2.6], [0.45, 21.0, -2.2], 'kerchief_d'),
  T('body', 'neckerchief_knot', [-0.7, 22.4, -2.85], [0.7, 23.5, -2.5], 'kerchief_d'),
  T('body', 'rope_belt', [-4.35, 11.9, -2.35], [4.35, 12.8, 2.35], 'tan', {faces: {down: 'canvas_d'}}),
  T('body', 'rope_knot', [1.1, 11.6, -2.65], [2.3, 13.0, -2.3], 'bone'),
  T('body', 'rope_end_a', [1.2, 9.9, -2.55], [1.7, 11.6, -2.35], 'tan', {rot: [0, 0, 5], origin: [1.45, 11.6, -2.45]}),
  T('body', 'rope_end_b', [1.8, 10.3, -2.55], [2.25, 11.6, -2.35], 'bone', {rot: [0, 0, -6], origin: [2.0, 11.6, -2.45]}),
  ...pair(T('right_arm', 'x', [-8.4, 17.6, -2.4], [-3.6, 18.9, 2.4], 'white', {faces: {down: 'red_stripe'}}), 'cuff_right', 'cuff_left').map((c, i) => Object.assign(c, {bone: i ? 'left_arm' : 'right_arm'})),
  ...pair(T('right_leg', 'x', [-4.3, 3.9, -2.4], [-0.1, 5.3, 2.4], 'canvas_d', {faces: sides('R:slops')}), 'hem_right', 'hem_left').map((c, i) => Object.assign(c, {bone: i ? 'left_leg' : 'right_leg'})),
  ...pair(T('right_leg', 'x', [-4.05, 0, -2.5], [0.25, 1.3, 2.25], 'shoe', {faces: {down: 'shoe_d', up: 'shoe_d'}}), 'shoe_right', 'shoe_left').map((c, i) => Object.assign(c, {bone: i ? 'left_leg' : 'right_leg'})),
  ...pair(T('right_leg', 'x', [-2.4, 0.5, -2.62], [-1.4, 1.25, -2.45], 'brass', {faces: {down: 'brass_d'}}), 'buckle_right', 'buckle_left').map((c, i) => Object.assign(c, {bone: i ? 'left_leg' : 'right_leg'}))
];

// --- LIFE5: village geometry on the sailor's model ------------------------------------------------------------------
// Optional child bones of the sailor geometry (one geo: villagers, sailors, hired crew in an outfit). The mod shows a
// sheet's bone set and hides the rest (mob/client/LookBones, VillagerOutfit.bones, SailorLooks.bones); no animation keys
// them, they follow their parents. The skirt is three bones: a flared band on `waist` and a panel with a hem on each leg,
// so it swings with the walk; the leg panels meet at x 0 and enclose their legs. Faces read the LIFE5 patch slots
// (SF.LIFE5_PATCHES, 17..31 of the sailor's list) and the LIFE5 regions of seafarer_skins.js.
SF.CHILD_BONES.sailor = [
  ['v_skirt', 'waist', [0, 12, 0]], ['v_skirt_right', 'right_leg', [-1.9, 12, 0]], ['v_skirt_left', 'left_leg', [1.9, 12, 0]],
  ['v_bonnet', 'hat', [0, 24, 0]], ['v_headscarf', 'hat', [0, 24, 0]], ['v_cap_small', 'hat', [0, 24, 0]],
  ['v_shawl', 'body', [0, 24, 0]], ['v_apron_bib', 'body', [0, 24, 0]], ['v_stoop', 'body', [0, 24, 0]], ['v_smock', 'body', [0, 24, 0]],
  ['v_pipe', 'head', [0, 24, 0]], ['v_beard_long', 'head', [0, 24, 0]], ['v_basket', 'left_arm', [5, 22, 0]]
];
SF.life5Details = function () {
  // a leg's skirt panel and hem; written per side in file coordinates (the front halves read different regions)
  const legPanel = (side) => {
    const bone = side < 0 ? 'v_skirt_right' : 'v_skirt_left', n = side < 0 ? 'right' : 'left';
    const x0 = side < 0 ? -4.9 : 0, x1 = side < 0 ? 0 : 4.9, h0 = side < 0 ? -5.3 : 0, h1 = side < 0 ? 0 : 5.3;
    const outer = side < 0 ? 'west' : 'east', inner = side < 0 ? 'east' : 'west';
    const f = {north: side < 0 ? 'R:skirt_front_r' : 'R:skirt_front_l', south: 'R:skirt_side', up: 'lv_low_d', down: 'lv_low_d'};
    f[outer] = 'R:skirt_side'; f[inner] = 'lv_low_d';
    return [T(bone, 'skirt_' + n, [x0, 2.6, -3.1], [x1, 10.6, 3.1], 'lv_low', {faces: f}),
      T(bone, 'skirt_hem_' + n, [h0, 1.2, -3.5], [h1, 2.6, 3.5], 'lv_low_d', {faces: {up: 'lv_low'}})];
  };
  return [
    T('v_skirt', 'skirt_band', [-4.6, 10.2, -2.8], [4.6, 12.6, 2.8], 'lv_low',
      {faces: {north: 'R:skirt_top_front', south: 'R:skirt_top', east: 'R:skirt_top', west: 'R:skirt_top', up: 'lv_low_d', down: 'lv_low_d'}}),
    ...legPanel(-1), ...legPanel(1),
    // bonnet: a cloth crown over the top and back of the head, a stiff brim framing the face, ribbons under the chin
    T('v_bonnet', 'bonnet_crown', [-4.4, 26.2, -2.8], [4.4, 32.7, 4.4], 'lv_hat', {faces: sides('R:hatcloth', {north: null, up: 'lv_hat', down: 'lv_hat_d'})}),
    T('v_bonnet', 'bonnet_brim_top', [-4.9, 31.6, -5.0], [4.9, 33.1, -2.8], 'lv_hat_l', {faces: {down: 'lv_hat_d', south: null}}),
    ...pair(T('v_bonnet', 'x', [-4.9, 25.4, -5.0], [-4.4, 31.6, -2.8], 'lv_hat_l', {faces: {up: null, south: null}}), 'bonnet_brim_right', 'bonnet_brim_left'),
    ...pair(T('v_bonnet', 'x', [-4.45, 23.6, -3.6], [-4.0, 25.4, -3.1], 'lv_hat_d'), 'bonnet_tie_right', 'bonnet_tie_left'),
    T('v_bonnet', 'bonnet_tie_chin', [-4.0, 23.6, -3.6], [4.0, 24.0, -3.1], 'lv_hat_d', {faces: {up: null}}),
    T('v_bonnet', 'bonnet_bow', [3.6, 23.0, -4.0], [4.9, 24.4, -3.0], 'lv_hat_d'),
    // headscarf: a kerchief over the crown (the eyes stay free), a flap down the back, a knot and a tail
    T('v_headscarf', 'headscarf_crown', [-4.35, 28.6, -4.35], [4.35, 32.4, 4.35], 'lv_hat', {faces: sides('R:hatcloth', {up: 'lv_hat', down: null})}),
    T('v_headscarf', 'headscarf_back', [-4.35, 25.2, 3.35], [4.35, 28.6, 4.35], 'lv_hat', {faces: sides('R:hatcloth', {up: null, down: 'lv_hat_d'})}),
    T('v_headscarf', 'headscarf_knot', [-1.2, 26.2, 4.35], [1.2, 28.0, 5.3], 'lv_hat_d', {faces: {south: 'lv_hat'}}),
    T('v_headscarf', 'headscarf_tail', [-0.9, 23.4, 4.5], [0.6, 26.2, 5.0], 'lv_hat', {rot: [8, 0, -10], origin: [-0.15, 26.2, 4.75]}),
    // a child's small knitted cap with a rim and a bobble
    T('v_cap_small', 'cap_small_crown', [-3.6, 31.0, -3.6], [3.6, 33.2, 3.6], 'lv_hat', {faces: {down: null}}),
    T('v_cap_small', 'cap_small_rim', [-4.3, 30.4, -4.3], [4.3, 31.4, 4.3], 'lv_hat_d', {faces: {down: null}}),
    T('v_cap_small', 'cap_small_bobble', [-0.8, 33.2, -0.8], [0.8, 34.2, 0.8], 'lv_hat_l'),
    // shawl: wrapped round the shoulders, a point down the chest and one down the back
    T('v_shawl', 'shawl_wrap', [-4.55, 19.4, -2.75], [4.55, 24.35, 2.75], 'lv_up', {faces: {down: 'lv_up_d'}}),
    T('v_shawl', 'shawl_front', [-1.8, 17.4, -2.95], [1.8, 19.4, -2.6], 'lv_up', {faces: {up: null}}),
    T('v_shawl', 'shawl_front_tip', [-0.8, 16.2, -2.95], [0.8, 17.4, -2.6], 'lv_up_d', {faces: {up: null}}),
    T('v_shawl', 'shawl_back', [-2.4, 16.8, 2.6], [2.4, 19.4, 2.95], 'lv_up', {faces: {up: null}}),
    T('v_shawl', 'shawl_back_tip', [-1.2, 15.4, 2.6], [1.2, 16.8, 2.95], 'lv_up_d', {faces: {up: null}}),
    // an apron's bib on the chest with its straps to the neck (the apron below the waist is painted)
    T('v_apron_bib', 'apron_bib', [-3.0, 13.6, -2.65], [3.0, 19.8, -2.3], 'lv_apron_d', {faces: {north: 'lv_apron'}}),
    ...pair(T('v_apron_bib', 'x', [-3.0, 19.8, -2.6], [-2.3, 23.9, -2.3], 'lv_apron_d'), 'apron_strap_right', 'apron_strap_left'),
    // an elder's rounded upper back
    T('v_stoop', 'stoop_hump', [-3.6, 18.6, 2.2], [3.6, 24.3, 3.3], 'lv_up', {faces: {down: 'lv_up_d'}}),
    T('v_stoop', 'stoop_round', [-2.8, 19.6, 3.3], [2.8, 23.6, 3.9], 'lv_up_d', {faces: {south: 'lv_up'}}),
    // a child's smock flaring over the hips
    T('v_smock', 'smock', [-4.5, 8.2, -2.6], [4.5, 12.4, 2.6], 'lv_low', {faces: {up: null, down: 'lv_low_d'}}),
    // a clay pipe from the left corner of the mouth
    T('v_pipe', 'pipe_stem', [0.6, 25.2, -6.8], [1.1, 25.7, -3.9], 'lv_small'),
    T('v_pipe', 'pipe_bowl', [0.35, 25.2, -7.8], [1.35, 27.0, -6.8], 'lv_small', {faces: {up: 'lv_small_d'}}),
    // a long beard below the mouth, tapering to a point
    T('v_beard_long', 'beard_long', [-3.4, 20.6, -4.55], [3.4, 25.0, -2.5], 'lv_beard', {faces: {north: 'R:beard', up: null, south: null, down: 'lv_beard_d'}}),
    T('v_beard_long', 'beard_long_lower', [-2.4, 18.8, -4.45], [2.4, 20.6, -2.8], 'lv_beard', {faces: {up: null, down: 'lv_beard_d'}}),
    T('v_beard_long', 'beard_long_tip', [-1.1, 17.6, -4.3], [1.1, 18.8, -3.1], 'lv_beard_d', {faces: {up: null}}),
    // a wicker basket hung from the left hand outside the skirt, its load on top, two handle staves up into the hand
    T('v_basket', 'basket', [5.0, 6.8, -2.6], [9.0, 10.0, 2.0], 'lv_basket', {faces: {up: null, down: 'lv_basket_d'}}),
    T('v_basket', 'basket_rim', [4.9, 9.8, -2.7], [9.1, 10.3, 2.1], 'lv_basket_d', {faces: {down: null}}),
    T('v_basket', 'basket_load', [5.4, 9.6, -2.2], [8.6, 10.8, 1.6], 'lv_small', {faces: {down: null, up: 'lv_small_d'}}),
    T('v_basket', 'basket_handle_a', [5.3, 10.3, -0.5], [5.8, 12.6, 0.0], 'lv_basket_d'),
    T('v_basket', 'basket_handle_b', [7.5, 10.3, -0.5], [8.0, 12.6, 0.0], 'lv_basket_d')
  ];
};
SF.DETAILS.sailor.push(...SF.life5Details());

// tricorn: three upturned brim walls around a low crown (back wall along x, two front walls meeting at a point)
SF.tricornWall = function (name, sign) {
  const cx = 2.9 * sign, cz = -1.0, a = 28.4 * sign;
  return [
    T('hat', name, [cx - 0.35, 30.6, cz - 6.1], [cx + 0.35, 34.2, cz + 6.1], 'hat_d',
      {faces: {west: sign < 0 ? 'R:brim_out' : 'R:brim_in', east: sign < 0 ? 'R:brim_in' : 'R:brim_out', up: 'belt_white', north: 'belt_white', south: 'hat_d'}, rot: [0, a, 0], origin: [cx, 30.6, cz]}),
    T('hat', name + '_plate', [cx - (sign < 0 ? 0.3 : 2.6), 30.4, cz - 5.6], [cx + (sign < 0 ? 2.6 : 0.3), 30.8, cz + 5.6], 'hat_d',
      {faces: {up: 'hat'}, rot: [0, a, 0], origin: [cx, 30.6, cz]})
  ];
};
SF.DETAILS.navy_soldier = [
  T('hat', 'tricorn_crown', [-4.2, 31, -4.2], [4.2, 33.8, 4.2], 'hat', {faces: sides('R:crown', {up: 'R:crown_top', down: null})}),
  T('hat', 'tricorn_back', [-5.9, 30.6, 4.0], [5.9, 34.2, 4.7], 'hat_d', {faces: {south: 'R:brim_out', north: 'R:brim_in', up: 'belt_white'}, rot: [-10, 0, 0], origin: [0, 30.6, 4.35]}),
  T('hat', 'tricorn_back_plate', [-5.6, 30.4, 1.6], [5.6, 30.8, 4.4], 'hat_d', {faces: {up: 'hat'}}),
  ...SF.tricornWall('tricorn_right', -1),
  ...SF.tricornWall('tricorn_left', 1),
  T('hat', 'cockade', [3.15, 31.6, -4.6], [3.45, 33.4, -2.8], 'black', {rot: [0, 28.4, 0], origin: [2.9, 30.6, -1.0]}),
  T('hat', 'cockade_button', [3.4, 32.2, -4.1], [3.6, 32.8, -3.3], 'white', {rot: [0, 28.4, 0], origin: [2.9, 30.6, -1.0]}),
  T('head', 'queue', [-0.6, 22.6, 4.0], [0.6, 25.6, 4.6], 'grey', {faces: {down: 'grey_d'}}),
  T('head', 'queue_bow', [-1.3, 25.0, 4.05], [1.3, 26.0, 4.75], 'black'),
  T('body', 'collar', [-4.4, 22.9, -2.45], [4.4, 24, 2.45], 'facing_d', {faces: sides('R:collar', {up: 'facing_d', down: null})}),
  T('body', 'belt_plate', [-1, 17.7, -2.62], [1, 19.6, -2.3], 'brass', {faces: {down: 'brass_d', east: 'brass_d', west: 'brass_d'}}),
  T('body', 'cartridge_box', [-3.6, 11.4, 2.9], [-0.6, 13.8, 3.9], 'black', {faces: {up: 'shoe'}}),
  T('body', 'cartridge_badge', [-2.5, 12.2, 3.9], [-1.7, 13.0, 4.0], 'brass'),
  ...pair(T('body', 'x', [-4.3, 6, 2.3], [-0.15, 12.4, 2.85], 'navy_d', {faces: {south: 'R:tail_back', north: 'facing', up: null}, rot: [-8, 0, 0], origin: [-2.2, 12.4, 2.55]}), 'coat_tail_right', 'coat_tail_left'),
  ...pair(T('body', 'x', [-4.85, 6, -2.3], [-4.3, 12.4, 2.85], 'navy_d', {faces: {west: 'R:tail_side', east: 'facing', up: null}, rot: [0, 0, -4], origin: [-4.55, 12.4, 0]}), 'coat_skirt_right', 'coat_skirt_left'),
  ...pair(T('right_arm', 'x', [-8.45, 13.9, -2.45], [-3.55, 16.5, 2.45], 'facing_d', {faces: sides('R:cuff')}), 'cuff_right', 'cuff_left').map((c, i) => Object.assign(c, {bone: i ? 'left_arm' : 'right_arm'})),
  ...pair(T('right_leg', 'x', [-4.0, 0, -2.6], [0.2, 1.1, 2.2], 'shoe', {faces: {down: 'shoe_d'}}), 'shoe_right', 'shoe_left').map((c, i) => Object.assign(c, {bone: i ? 'left_leg' : 'right_leg'})),
  ...pair(T('right_leg', 'x', [-2.4, 0.4, -2.72], [-1.4, 1.05, -2.55], 'brass', {faces: {down: 'brass_d'}}), 'buckle_right', 'buckle_left').map((c, i) => Object.assign(c, {bone: i ? 'left_leg' : 'right_leg'})),
  ...pair(T('right_leg', 'x', [-4.4, 4.6, -2.5], [0.4, 5.4, 2.5], 'shoe_d', {faces: sides('R:gaiter')}), 'gaiter_top_right', 'gaiter_top_left').map((c, i) => Object.assign(c, {bone: i ? 'left_leg' : 'right_leg'}))
];

// bicorne worn athwart: a low crown, a stepped front and back flap leaning towards each other, end plates
SF.bicorneFlap = function (side) {
  const z0 = side < 0 ? -4.75 : 4.05, z1 = z0 + 0.7, rot = [side < 0 ? 18 : -18, 0, 0], origin = [0, 30.4, side < 0 ? -4.4 : 4.4];
  const out = side < 0 ? 'north' : 'south', inn = side < 0 ? 'south' : 'north', n = side < 0 ? 'front' : 'back';
  const f = {up: 'hat_d', down: 'hat_d', east: 'hat_d', west: 'hat_d'}; f[out] = 'R:flap'; f[inn] = 'R:flap_in';
  const piece = (name, x0, x1, top) => T('hat', 'bicorne_' + n + '_' + name, [x0, 30.4, z0], [x1, top, z1], 'hat_d', {faces: Object.assign({}, f), rot, origin});
  return [piece('centre', -3, 3, 36.4), piece('right', -5.6, -3, 35.0), piece('left', 3, 5.6, 35.0),
    piece('right_tip', -7.6, -5.6, 33.4), piece('left_tip', 5.6, 7.6, 33.4)];
};
SF.DETAILS.navy_officer = [
  T('hat', 'bicorne_crown', [-4.3, 30.6, -3.6], [4.3, 33.4, 3.6], 'hat', {faces: sides('R:crown', {up: 'R:crown_top', down: null})}),
  ...SF.bicorneFlap(-1),
  ...SF.bicorneFlap(1),
  T('hat', 'bicorne_end_right', [-7.6, 30.4, -4.05], [-4.3, 31.6, 4.05], 'hat_d', {faces: {up: 'hat'}}),
  T('hat', 'bicorne_end_left', [4.3, 30.4, -4.05], [7.6, 31.6, 4.05], 'hat_d', {faces: {up: 'hat'}}),
  T('hat', 'bicorne_loop', [-0.8, 31.6, -5.05], [0.8, 35.6, -4.75], 'gold', {faces: {east: 'gold_d', west: 'gold_d'}, rot: [18, 0, 0], origin: [0, 30.4, -4.4]}),
  T('hat', 'bicorne_button', [-0.45, 32.0, -5.2], [0.45, 32.9, -5.0], 'gold_l', {rot: [18, 0, 0], origin: [0, 30.4, -4.4]}),
  T('hat', 'bicorne_cockade', [-1.4, 33.6, -5.0], [1.4, 35.2, -4.8], 'black', {rot: [18, 0, 0], origin: [0, 30.4, -4.4]}),
  T('head', 'queue', [-0.6, 22.6, 4.0], [0.6, 25.6, 4.6], 'white', {faces: {down: 'belt_shade'}}),
  T('head', 'queue_bow', [-1.3, 25.0, 4.05], [1.3, 26.0, 4.75], 'black'),
  T('body', 'collar', [-4.4, 22.9, -2.45], [4.4, 24, 2.45], 'navy', {faces: {up: 'gold', down: null}}),
  T('body', 'sash', [-4.45, 11.8, -2.45], [4.45, 13.8, 2.45], 'crimson_d', {faces: sides('R:sash')}),
  T('body', 'sash_knot', [3.7, 11.3, -2.1], [4.95, 13.7, 0.5], 'crimson_l', {faces: {down: 'crimson_d'}}),
  T('body', 'sash_end_a', [4.45, 8.0, -1.7], [4.95, 11.4, -0.5], 'crimson', {rot: [0, 0, 4], origin: [4.7, 11.4, -1.1]}),
  T('body', 'sash_end_b', [4.45, 8.6, -0.4], [4.95, 11.4, 0.7], 'crimson_d', {rot: [0, 0, -3], origin: [4.7, 11.4, 0.15]}),
  T('body', 'tassel_a', [4.35, 7.0, -1.8], [5.05, 8.0, -0.4], 'gold', {rot: [0, 0, 4], origin: [4.7, 11.4, -1.1]}),
  T('body', 'tassel_b', [4.35, 7.6, -0.5], [5.05, 8.6, 0.8], 'gold_d', {rot: [0, 0, -3], origin: [4.7, 11.4, 0.15]}),
  ...pair(T('body', 'x', [-4.3, 5, 2.3], [-0.15, 12.4, 2.85], 'navy_d', {faces: {south: 'R:tail_back', north: 'white', up: null}, rot: [-8, 0, 0], origin: [-2.2, 12.4, 2.55]}), 'coat_tail_right', 'coat_tail_left'),
  ...pair(T('body', 'x', [-4.85, 5, -2.3], [-4.3, 12.4, 2.85], 'navy_d', {faces: {west: 'R:tail_side', east: 'white', up: null}, rot: [0, 0, -4], origin: [-4.55, 12.4, 0]}), 'coat_skirt_right', 'coat_skirt_left'),
  ...pair(T('right_arm', 'x', [-8.6, 23.9, -2.6], [-4.2, 24.7, 2.6], 'gold', {faces: {up: 'R:epaulette', down: 'gold_d'}}), 'epaulette_right', 'epaulette_left').map((c, i) => Object.assign(c, {bone: i ? 'left_arm' : 'right_arm'})),
  ...pair(T('right_arm', 'x', [-8.95, 21.6, -2.6], [-8.6, 23.9, 2.6], 'gold_d', {faces: sides('R:fringe', {up: null})}), 'fringe_right', 'fringe_left').map((c, i) => Object.assign(c, {bone: i ? 'left_arm' : 'right_arm'})),
  ...pair(T('right_arm', 'x', [-8.6, 21.8, -2.9], [-5.0, 23.9, -2.6], 'gold_d', {faces: sides('R:fringe', {up: null})}), 'fringe_front_right', 'fringe_front_left').map((c, i) => Object.assign(c, {bone: i ? 'left_arm' : 'right_arm'})),
  ...pair(T('right_arm', 'x', [-8.6, 21.8, 2.6], [-5.0, 23.9, 2.9], 'gold_d', {faces: sides('R:fringe', {up: null})}), 'fringe_back_right', 'fringe_back_left').map((c, i) => Object.assign(c, {bone: i ? 'left_arm' : 'right_arm'})),
  ...pair(T('right_arm', 'x', [-8.45, 13.9, -2.45], [-3.55, 16.7, 2.45], 'navy_d', {faces: sides('R:cuff')}), 'cuff_right', 'cuff_left').map((c, i) => Object.assign(c, {bone: i ? 'left_arm' : 'right_arm'})),
  ...pair(T('right_leg', 'x', [-4.35, 6.4, -2.45], [0.35, 8.3, 2.45], 'boot_d', {faces: sides('R:boot_top')}), 'boot_top_right', 'boot_top_left').map((c, i) => Object.assign(c, {bone: i ? 'left_leg' : 'right_leg'})),
  ...pair(T('right_leg', 'x', [-3.6, 0, -2.6], [-0.2, 1.2, -2.0], 'boot', {faces: {down: 'boot_d', up: 'boot_l'}}), 'toe_right', 'toe_left').map((c, i) => Object.assign(c, {bone: i ? 'left_leg' : 'right_leg'}))
];

// pirate captain (ART6): a wide hat with the brim cocked up on the left and a white plume sweeping back (`hat`), beard
// with two beaded braids and an earring (`head`), knee-long coat tails and skirts, lapels, jabot, red sash with a
// knot and long ends on the left hip, a leather baldric over the right shoulder (`body`), wide crimson cuffs, bucket-top
// boots. The plume is a chain of vanes in the yz plane, each turned about x from where the last one ends.
SF.plume = function () {
  const segs = [[20, 3.0, 2.0], [50, 3.2, 2.8], [85, 3.2, 2.6], [120, 2.6, 2.0], [150, 1.8, 1.2]];
  let o = [3.0, 34.2, -3.4];
  return segs.map(([a, len, w], i) => {
    const c = T('hat', 'plume_' + (i + 1), [o[0] - 0.5, o[1], o[2] - w / 2], [o[0] + 0.5, o[1] + len, o[2] + w / 2], 'white',
      {faces: {east: 'R:plume', west: 'R:plume', down: null}, rot: [a, 0, 0], origin: o.slice()});
    const r = a * Math.PI / 180;
    o = [o[0], o[1] + len * Math.cos(r), o[2] + len * Math.sin(r)];
    return c;
  });
};
SF.DETAILS.pirate_captain = [
  T('hat', 'hat_crown', [-4.3, 31.0, -4.3], [4.3, 34.8, 4.3], 'hat', {faces: sides('R:crown', {up: 'R:crown_top', down: null})}),
  T('hat', 'hat_band', [-4.45, 31.2, -4.45], [4.45, 32.1, 4.45], 'sash', {faces: sides('R:band', {up: null, down: null})}),
  T('hat', 'hat_brim', [-7.0, 30.6, -7.0], [4.3, 31.2, 7.0], 'gold', {faces: {up: 'R:brim_top', down: 'R:brim_under'}}),
  T('hat', 'hat_brim_cocked', [4.3, 30.6, -7.0], [6.8, 31.2, 7.0], 'gold', {faces: {up: 'R:brim_top', down: 'R:brim_under', west: null}, rot: [0, 0, 60], origin: [4.3, 30.9, 0]}),
  T('hat', 'plume_clasp', [2.4, 33.0, -4.6], [3.6, 34.2, -4.3], 'gold_l', {faces: {down: 'gold_d', east: 'gold_d', west: 'gold_d'}}),
  ...SF.plume(),
  T('head', 'beard', [-3.2, 21.6, -4.4], [3.2, 24.4, -2.6], 'hair_black', {faces: {up: null, south: null}}),
  ...pair(T('head', 'x', [-2.0, 19.4, -4.2], [-1.0, 21.8, -3.2], 'hair_black', {faces: {up: null}}), 'braid_right', 'braid_left'),
  ...pair(T('head', 'x', [-2.15, 20.0, -4.35], [-0.85, 20.7, -3.05], 'gold', {faces: {down: 'gold_d'}}), 'braid_bead_right', 'braid_bead_left'),
  T('head', 'earring', [4, 25.2, -0.2], [4.4, 26.2, 0.4], 'gold'),
  ...pair(T('body', 'x', [-2.7, 15.5, -2.62], [-1.6, 24, -2.25], 'cc_l', {faces: {north: 'R:lapel', up: 'cc_ll'}}), 'lapel_right', 'lapel_left'),
  T('body', 'jabot', [-1.0, 19.4, -2.6], [1.0, 23.6, -2.25], 'white', {faces: {north: 'R:jabot', up: null}}),
  ...pair(T('body', 'x', [-4.3, 2.4, 2.3], [-0.15, 12.4, 2.85], 'cc_d', {faces: {south: 'R:tail_back', up: null}, rot: [-9, 0, 0], origin: [-2.2, 12.4, 2.55]}), 'coat_tail_right', 'coat_tail_left'),
  ...pair(T('body', 'x', [-4.85, 2.4, -2.3], [-4.3, 12.4, 2.85], 'cc_d', {faces: {west: 'R:tail_side', up: null}, rot: [0, 0, -5], origin: [-4.55, 12.4, 0]}), 'coat_skirt_right', 'coat_skirt_left'),
  T('body', 'sash', [-4.45, 12.4, -2.45], [4.45, 14.6, 2.45], 'sash', {faces: sides('R:sash', {up: 'sash_d', down: 'sash_d'})}),
  T('body', 'sash_knot', [2.4, 12.1, -2.9], [4.0, 14.2, -2.4], 'sash_l', {faces: {down: 'sash_d'}}),
  T('body', 'sash_end_a', [2.6, 8.4, -2.8], [3.4, 12.2, -2.5], 'sash', {rot: [0, 0, 6], origin: [3.0, 12.2, -2.65]}),
  T('body', 'sash_end_b', [3.3, 9.0, -2.77], [4.0, 12.2, -2.52], 'sash_d', {rot: [0, 0, -8], origin: [3.65, 12.2, -2.65]}),
  T('body', 'baldric_front', [-0.6, 12.0, -2.8], [0.6, 24.6, -2.5], 'belt', {faces: {north: 'R:baldric'}, rot: [0, 0, 33.7], origin: [0, 18.3, -2.65]}),
  T('body', 'baldric_back', [-0.6, 12.0, 2.5], [0.6, 24.6, 2.8], 'belt', {faces: {south: 'R:baldric'}, rot: [0, 0, 33.7], origin: [0, 18.3, 2.65]}),
  T('body', 'baldric_buckle', [-0.7, 17.6, -2.95], [0.7, 18.9, -2.75], 'brass', {faces: {down: 'brass_d'}, rot: [0, 0, 33.7], origin: [0, 18.3, -2.65]}),
  ...pair(T('right_arm', 'x', [-8.65, 13.6, -2.65], [-3.35, 17.4, 2.65], 'crimson_d', {faces: sides('R:cuff', {down: 'cc_d'})}), 'cuff_right', 'cuff_left').map((c, i) => Object.assign(c, {bone: i ? 'left_arm' : 'right_arm'})),
  ...pair(T('right_leg', 'x', [-4.5, 6.4, -2.6], [0.5, 9.4, 2.6], 'boot_l', {faces: sides('R:boot_cuff', {up: 'boot_d'})}), 'boot_cuff_right', 'boot_cuff_left').map((c, i) => Object.assign(c, {bone: i ? 'left_leg' : 'right_leg'})),
  ...pair(T('right_leg', 'x', [-3.6, 0, -2.6], [-0.2, 1.3, -2.0], 'boot', {faces: {down: 'boot_d', up: 'boot_l'}}), 'toe_right', 'toe_left').map((c, i) => Object.assign(c, {bone: i ? 'left_leg' : 'right_leg'}))
];

// --- building ---------------------------------------------------------------------------------------------------

SF.faceUv = function (type, key) {
  if (key.startsWith('R:')) {
    const r = SF.REGIONS[type][key.slice(2)]; if (!r) throw new Error(type + ' region ' + key);
    return [r[0], r[1], r[0] + r[2], r[1] + r[3]];
  }
  const i = SF.PATCHES[type].indexOf(key); if (i < 0) throw new Error(type + ' patch ' + key);
  const u = 56 + 2 * (i % 4), v = 16 + 2 * Math.floor(i / 4);
  return [u + 0.5, v + 0.5, u + 1.5, v + 1.5];
};

SF.build = function (type) {
  Undo.initEdit({outliner: true, elements: [], selection: true});
  for (const e of [...Outliner.elements]) e.remove();
  for (const g of [...Group.all]) g.remove(false);
  const G = {};
  for (const [n, p, o] of M2.BONES) G[n] = new Group({name: n, origin: [-o[0], o[1], o[2]]}).addTo(p ? G[p] : undefined).init();
  for (const [n, p, o] of (SF.CHILD_BONES[type] || [])) G[n] = new Group({name: n, origin: [-o[0], o[1], o[2]]}).addTo(G[p]).init();
  const made = [];
  for (const c0 of M2.CONTRACT) {
    const c = M2.mirrorContract(c0);
    made.push(new Cube({name: c.name, from: c.from, to: c.to, inflate: c.inflate, box_uv: true, uv_offset: c.box}).addTo(G[c.bone]).init());
  }
  const names = new Set();
  for (const c of SF.DETAILS[type].map(SF.mirror)) {
    if (names.has(c.name)) throw new Error('duplicate cube ' + c.name); names.add(c.name);
    const faces = {};
    for (const f of ['north', 'south', 'east', 'west', 'up', 'down']) {
      const t = (c.faces && c.faces[f] !== undefined) ? c.faces[f] : c.tex;
      faces[f] = t === null ? {uv: [0, 0, 0, 0], texture: null} : {uv: SF.faceUv(type, t), texture: 0};
    }
    made.push(new Cube({name: c.name, from: c.from, to: c.to, inflate: c.inflate || 0, box_uv: false, rotation: c.rot || [0, 0, 0],
      origin: c.origin || [(c.from[0] + c.to[0]) / 2, (c.from[1] + c.to[1]) / 2, (c.from[2] + c.to[2]) / 2], faces}).addTo(G[c.bone]).init());
  }
  const tex = Texture.all[0];
  if (tex) for (const cube of Cube.all) for (const f in cube.faces) if (cube.faces[f].texture !== null) cube.faces[f].texture = tex.uuid;
  Undo.finishEdit('M3-art build ' + type, {outliner: true, elements: made});
  Canvas.updateAll();
  return {cubes: Cube.all.length, groups: Group.all.length};
};

SF.texturePath = (repo, type) => repo + '/common/src/main/resources/assets/pirates_n_ships/textures/entity/' + type + '.png';
SF.geoPath = (repo, type) => repo + '/common/src/main/resources/assets/pirates_n_ships/geo/' + type + '.geo.json';

SF.paintTexture = function (type) {
  const url = SF.paint(type).canvas().toDataURL('image/png');
  let tex = Texture.all[0];
  if (!tex) { tex = new Texture({name: type + '.png'}).fromDataURL(url).add(false); }
  else tex.fromDataURL(url);
  tex.name = type + '.png';
  return tex;
};

SF.make = function (type, repo) {
  setupProject(Formats.geckolib_model);
  Project.name = type; Project.geometry_name = type; Project.model_identifier = type;
  Project.texture_width = 64; Project.texture_height = 64; Project.visible_box = [3, 3, 1.5];
  const fs = require('fs');
  SF.paintTexture(type);
  eval(fs.readFileSync(repo + '/art/models/entity/crew_member_model.js', 'utf8'));
  const res = SF.build(type);
  eval(fs.readFileSync(repo + '/art/models/entity/crew_member_animations.js', 'utf8'));
  eval(fs.readFileSync(repo + '/art/models/entity/musket_animations.js', 'utf8'));
  return res;
};

SF.round = function (v) {
  if (Array.isArray(v)) return v.map(SF.round);
  if (v && typeof v === 'object') { const o = {}; for (const k in v) o[k] = SF.round(v[k]); return o; }
  if (typeof v === 'number') return Math.round(v * 10000) / 10000;
  return v;
};

SF.exportAll = function (repo) {
  const fs = require('fs'), type = Project.name;
  const geo = SF.round(Codecs.bedrock.compile({raw: true}));
  fs.writeFileSync(SF.geoPath(repo, type), autoStringify(geo));
  const tex = Texture.all[0];
  const png = tex.canvas.toDataURL('image/png').split(',')[1];
  fs.writeFileSync(SF.texturePath(repo, type), Buffer.from(png, 'base64'));
  const proj = Codecs.project.compile({raw: true});
  for (const t of proj.textures) { t.path = ''; t.relative_path = '../../../common/src/main/resources/assets/pirates_n_ships/textures/entity/' + type + '.png'; }
  fs.writeFileSync(repo + '/art/models/entity/' + type + '.bbmodel', JSON.stringify(proj));
  return {type, cubes: Cube.all.length, animations: Animation.all.map(a => a.name)};
};

// Render strip art/renders/<file>: front three-quarter, the mob's left side, back three-quarter, in the default pose.
SF.VIEWS = [[-32, 26, -50], [60, 22, 0], [36, 26, 46]];
SF.render = function (repo, file, views) {
  const W = 360, H = 480, vs = views || SF.VIEWS;
  const r = new THREE.WebGLRenderer({preserveDrawingBuffer: true, alpha: true, antialias: false});
  r.setSize(W, H); r.setClearColor(0x000000, 0);
  const out = document.createElement('canvas'); out.width = W * vs.length; out.height = H;
  const ctx = out.getContext('2d'); ctx.fillStyle = '#d7dde3'; ctx.fillRect(0, 0, out.width, out.height);
  const grid = typeof three_grid !== 'undefined' ? three_grid.visible : null;
  if (grid !== null) three_grid.visible = false;
  Animator.showDefaultPose();
  vs.forEach((p, i) => {
    const cam = new THREE.PerspectiveCamera(38, W / H, 1, 1000);
    cam.position.set(p[0], p[1], p[2]); cam.lookAt(new THREE.Vector3(0, 17, 0));
    r.render(scene, cam); ctx.drawImage(r.domElement, i * W, 0);
  });
  if (grid !== null) three_grid.visible = grid;
  r.dispose();
  require('fs').writeFileSync(repo + '/art/renders/' + file, Buffer.from(out.toDataURL('image/png').split(',')[1], 'base64'));
  return file;
};
