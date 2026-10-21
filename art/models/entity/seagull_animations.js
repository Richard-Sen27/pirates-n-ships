// Keyframe table and builder for seagull.bbmodel (MOB8). Run in Blockbench (risky_eval) with the project open, after
// seagull_model.js:
//   eval(require('fs').readFileSync('<repo>/art/models/entity/seagull_animations.js', 'utf8')); GUA.build();
// Values are in file convention (what the exported .animation.json says, degrees and pixels). Blockbench stores
// keyframes negated (rotation [-x, -y, z], position [-x, y, z]); GUA.toInternal does that. The signs below are proven
// by SeagullRigTest with GeckoLib's own transforms:
//   wing_left z negative lifts its tip, wing_right z positive lifts its tip (flap up);
//   wing_left y negative folds its tip back along the body, wing_right y positive likewise (perch);
//   leg x positive swings the foot back (tucked in flight); head and jaw x positive lower the bill (peck, open bill).
// `root` rotation and `head` y rotation are never keyed: SeagullModel turns them in code (the rig test checks).
window.GUA = window.GUA || {};
GUA.bone = n => Group.all.find(g => g.name === n);
GUA.toInternal = (ch, v) => ch === 'rotation' ? [-v[0], -v[1], v[2]] : ch === 'position' ? [-v[0], v[1], v[2]] : v.slice();
GUA.make = function (name, length, loop, keys) {
  const old = Animation.all.find(a => a.name === name); if (old) old.remove(false);
  const a = new Animation({name, length, loop, snapping: 100}).add(false);
  for (const bn in keys) for (const ch in keys[bn]) for (const t in keys[bn][ch]) {
    const [vec, easing] = keys[bn][ch][t];
    const v = GUA.toInternal(ch, vec.map(x => Math.round(x * 1000) / 1000 + 0));
    const kf = a.getBoneAnimator(GUA.bone(bn)).addKeyframe({channel: ch, time: +t, interpolation: 'linear',
      data_points: [{x: v[0], y: v[1], z: v[2]}]});
    kf.easing = easing;
  }
  return a;
};
// a key list for one channel: [[time, [x, y, z]], ...], all easeInOutSine
GUA.keys = (list) => { const o = {}; for (const [t, v] of list) o[t] = [v, 'easeInOutSine']; return o; };
GUA.mirror = (list) => list.map(([t, v]) => [t, [v[0], -v[1], -v[2]]]);
GUA.TUCK = [[0, [75, 0, 0]]];
GUA.FLAP_L = [[0, [0, 0, 22]], [0.3, [0, 0, -38]], [0.6, [0, 0, 22]]];
GUA.FLAP_TIP_L = [[0, [0, 0, -6]], [0.15, [0, 0, 12]], [0.45, [0, 0, -14]], [0.6, [0, 0, -6]]];
GUA.GLIDE_L = [[0, [0, 0, -6]], [1, [0, 0, -9]], [2, [0, 0, -6]]];
GUA.FOLD_L = [[0, [-4, -86, 0]], [3, [-4, -86, 0]]];
GUA.FOLD_TIP_L = [[0, [0, -6, 0]], [3, [0, -6, 0]]];
GUA.ANIMS = {
  // 0.6 s: a full wing beat, the tips trailing, the body lifted on the downstroke, legs tucked back
  fly: [0.6, 'loop', {
    wing_left: {rotation: GUA.keys(GUA.FLAP_L)},
    wing_right: {rotation: GUA.keys(GUA.mirror(GUA.FLAP_L))},
    wing_left_tip: {rotation: GUA.keys(GUA.FLAP_TIP_L)},
    wing_right_tip: {rotation: GUA.keys(GUA.mirror(GUA.FLAP_TIP_L))},
    body: {position: GUA.keys([[0, [0, 0.3, 0]], [0.3, [0, -0.3, 0]], [0.6, [0, 0.3, 0]]])},
    tail: {rotation: GUA.keys([[0, [-4, 0, 0]], [0.3, [2, 0, 0]], [0.6, [-4, 0, 0]]])},
    leg_left: {rotation: GUA.keys(GUA.TUCK)},
    leg_right: {rotation: GUA.keys(GUA.TUCK)}
  }],
  // 2 s: wings held out with a slight lift at the tips, a slow roll, the tail steering
  glide: [2.0, 'loop', {
    wing_left: {rotation: GUA.keys(GUA.GLIDE_L)},
    wing_right: {rotation: GUA.keys(GUA.mirror(GUA.GLIDE_L))},
    wing_left_tip: {rotation: GUA.keys([[0, [0, 0, 4]], [2, [0, 0, 4]]])},
    wing_right_tip: {rotation: GUA.keys([[0, [0, 0, -4]], [2, [0, 0, -4]]])},
    body: {rotation: GUA.keys([[0, [0, 0, 0]], [0.5, [0, 0, 3]], [1.5, [0, 0, -3]], [2, [0, 0, 0]]])},
    tail: {rotation: GUA.keys([[0, [0, 0, 0]], [1, [0, 6, 0]], [2, [0, 0, 0]]])},
    leg_left: {rotation: GUA.keys(GUA.TUCK)},
    leg_right: {rotation: GUA.keys(GUA.TUCK)}
  }],
  // 3 s: standing, wings folded along the back with the black tips crossed over the tail, breathing, a small nod
  perch: [3.0, 'loop', {
    wing_left: {rotation: GUA.keys(GUA.FOLD_L)},
    wing_right: {rotation: GUA.keys(GUA.mirror(GUA.FOLD_L))},
    wing_left_tip: {rotation: GUA.keys(GUA.FOLD_TIP_L)},
    wing_right_tip: {rotation: GUA.keys(GUA.mirror(GUA.FOLD_TIP_L))},
    body: {scale: GUA.keys([[0, [1, 1, 1]], [1.5, [1.03, 1.03, 1]], [3, [1, 1, 1]]])},
    head: {rotation: GUA.keys([[0, [0, 0, 0]], [1.5, [4, 0, 0]], [3, [0, 0, 0]]])}
  }],
  // 0.6 s, once: two quick pecks at the ground
  peck: [0.6, 'once', {
    head: {rotation: GUA.keys([[0, [0, 0, 0]], [0.15, [45, 0, 0]], [0.3, [12, 0, 0]], [0.42, [42, 0, 0]], [0.6, [0, 0, 0]]])},
    jaw: {rotation: GUA.keys([[0, [0, 0, 0]], [0.15, [12, 0, 0]], [0.3, [0, 0, 0]], [0.42, [12, 0, 0]], [0.6, [0, 0, 0]]])}
  }],
  // 1 s, once: the head thrown up, the bill opening three times (the long call)
  call: [1.0, 'once', {
    head: {rotation: GUA.keys([[0, [0, 0, 0]], [0.2, [-40, 0, 0]], [0.8, [-40, 0, 0]], [1, [0, 0, 0]]])},
    jaw: {rotation: GUA.keys([[0, [0, 0, 0]], [0.2, [30, 0, 0]], [0.35, [8, 0, 0]], [0.5, [30, 0, 0]], [0.65, [8, 0, 0]],
      [0.8, [26, 0, 0]], [1, [0, 0, 0]]])}
  }]
};
GUA.build = function () {
  for (const name in GUA.ANIMS) GUA.make(name, GUA.ANIMS[name][0], GUA.ANIMS[name][1], GUA.ANIMS[name][2]);
  return Animation.all.map(a => a.name);
};
