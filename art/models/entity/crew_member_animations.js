// Keyframe table and builder for crew_member.bbmodel (M2). Run in Blockbench (risky_eval) with the project open:
//   eval(require('fs').readFileSync('<repo>/art/models/entity/crew_member_animations.js', 'utf8'))
// Values are in file convention (what the exported .animation.json says, degrees and pixels): negative x swings an
// arm or leg forward, positive x leans `waist` forward, positive z lifts the right arm outwards and the left arm
// inwards, positive y swings a raised arm towards the mob's right. Blockbench stores keyframes negated (rotation
// [-x, -y, z], position [-x, y, z]); M2.toInternal does that, so never type file values into the keyframe panel.
// The head is never keyed: CrewMemberModel turns it with the look direction after the animations ran.
window.M2 = window.M2 || {};
M2.bone = n => Group.all.find(g => g.name === n);
M2.toInternal = (ch, v) => ch === 'rotation' ? [-v[0], -v[1], v[2]] : ch === 'position' ? [-v[0], v[1], v[2]] : v.slice();
M2.make = function (name, length, keys) {
  const old = Animation.all.find(a => a.name === name); if (old) old.remove(false);
  const a = new Animation({name, length, loop: 'loop', snapping: 100}).add(false);
  for (const bn in keys) for (const ch in keys[bn]) for (const t in keys[bn][ch]) {
    const v = M2.toInternal(ch, keys[bn][ch][t].map(x => Math.round(x * 1000) / 1000));
    const kf = a.getBoneAnimator(M2.bone(bn)).addKeyframe({channel: ch, time: +t, interpolation: 'linear',
      data_points: [{x: v[0], y: v[1], z: v[2]}]});
    kf.easing = 'easeInOutSine'; // GeckoLib keyframe easing (the GeckoLib plugin exports it as "easing")
  }
  return a;
};


M2.ANIMS = {
  // 4 s: breathing (chest swell), a slow weight shift from the waist, arms swaying slightly out of phase.
  idle: [4.0, {
    body: {scale: {0: [1, 1, 1], 2: [1.02, 1.012, 1.05], 4: [1, 1, 1]}},
    waist: {rotation: {0: [0, 0, -1.2], 2: [-1, 0, 1.2], 4: [0, 0, -1.2]}},
    right_arm: {rotation: {0: [1, 0, 3], 2: [-4, 0, 6], 4: [1, 0, 3]}},
    left_arm: {rotation: {0: [-1, 0, -3], 1: [-2, 0, -4], 3: [3, 0, -6], 4: [-1, 0, -3]}}
  }],
  // 1 s: legs ±32, arms ±28 in opposite phase, the upper body dips 0.6 px at full stride and twists ±3.
  walk: [1.0, {
    right_leg: {rotation: {0: [32, 0, 0], 0.5: [-32, 0, 0], 1: [32, 0, 0]}},
    left_leg: {rotation: {0: [-32, 0, 0], 0.5: [32, 0, 0], 1: [-32, 0, 0]}},
    right_arm: {rotation: {0: [-28, 0, 3], 0.5: [28, 0, 3], 1: [-28, 0, 3]}},
    left_arm: {rotation: {0: [28, 0, -3], 0.5: [-28, 0, -3], 1: [28, 0, -3]}},
    waist: {
      rotation: {0: [3, -3, 0], 0.5: [3, 3, 0], 1: [3, -3, 0]},
      position: {0: [0, -0.6, 0], 0.25: [0, 0, 0], 0.5: [0, -0.6, 0], 0.75: [0, 0, 0], 1: [0, -0.6, 0]}
    }
  }],
  // 2 s: hand over hand. Each arm reaches high and forward, pulls down to the belt (1.2 s, eased) and swings back up
  // (0.8 s); the left arm runs 1 s behind the right, so one hand always pulls. The hands meet in front of the chest
  // (y inwards). The waist leans 10° and dips to 20° in the middle of each pull; feet braced, right foot forward.
  work: [2.0, {
    right_arm: {rotation: {0: [-125, -12, 2], 0.6: [-92, -16, 2], 1.2: [-52, -10, 4], 2: [-125, -12, 2]}},
    left_arm: {rotation: {0: [-70, 13, -3], 0.2: [-52, 10, -4], 1: [-125, 12, -2], 1.6: [-92, 16, -2], 2: [-70, 13, -3]}},
    waist: {rotation: {0: [12, 0, 0], 0.6: [20, 2, 0], 1: [12, 0, 0], 1.6: [20, -2, 0], 2: [12, 0, 0]}},
    right_leg: {rotation: {0: [-16, 0, 3], 2: [-16, 0, 3]}},
    left_leg: {rotation: {0: [14, 0, -3], 2: [14, 0, -3]}}
  }],
  // 4 s: vanilla riding legs (-81 x, ±18 y), hands resting on the thighs, slow breathing.
  sit: [4.0, {
    right_leg: {rotation: {0: [-81, 18, 4], 4: [-81, 18, 4]}},
    left_leg: {rotation: {0: [-81, -18, -4], 4: [-81, -18, -4]}},
    right_arm: {rotation: {0: [-38, -10, 2], 2: [-40, -10, 3], 4: [-38, -10, 2]}},
    left_arm: {rotation: {0: [-38, 10, -2], 2: [-40, 10, -3], 4: [-38, 10, -2]}},
    waist: {rotation: {0: [-3, 0, 0], 2: [-4, 0, 0], 4: [-3, 0, 0]}},
    body: {scale: {0: [1, 1, 1], 2: [1.02, 1.01, 1.05], 4: [1, 1, 1]}}
  }],
  // ART1d, 4 s: lying on the back in a hammock (HammockSeat at the canvas top where the halves meet). The root drops
  // the hips 11 px onto the canvas and moves the body 4.5 px towards the feet so it is centred on the hammock; the upper
  // body is raised 17.5 and the straight legs 22.5 degrees (a shallow V fitted to the canvas profile), arms folded
  // over the belly, slow breathing. The head is not keyed: CrewMemberModel raises it 15 degrees while resting.
  sleep: [4.0, {
    root: {position: {0: [0, -11, -4.5], 4: [0, -11, -4.5]}},
    waist: {rotation: {0: [-72.5, 0, 0], 2: [-73.5, 0, 0], 4: [-72.5, 0, 0]}},
    body: {scale: {0: [1, 1, 1], 2: [1.02, 1.01, 1.05], 4: [1, 1, 1]}},
    right_arm: {rotation: {0: [-25, 0, -25], 2: [-27, 0, -25], 4: [-25, 0, -25]}},
    left_arm: {rotation: {0: [-25, 0, 25], 2: [-27, 0, 25], 4: [-25, 0, 25]}},
    right_leg: {rotation: {0: [-112.5, 0, 2], 4: [-112.5, 0, 2]}},
    left_leg: {rotation: {0: [-112.5, 0, -2], 4: [-112.5, 0, -2]}}
  }]
};

M2.buildAnimations = function () {
  for (const name of ['idle', 'walk', 'work', 'sit', 'sleep']) M2.make(name, M2.ANIMS[name][0], M2.ANIMS[name][1]);
  return Animation.all.map(a => a.name);
};
M2.buildAnimations();

// --- LIFE7: work clips that fit the station ------------------------------------------------------------------------
// One clip per mob.village.WorkKind (and sit_read, the clerk at his desk), played by the village people at their posts
// instead of the generic `work` (mobs.villagers.station_animations). Same file convention as above; the head is never
// keyed (READ and the bent kinds look down through the waist's lean, which the head rides on). The keys were checked
// against the station geometry by mob/village/WorkPoseRigTest (GeckoLib's transforms): the hands stay above a
// waist-high surface (16 px) one block ahead, the smith's hammer head comes down onto the anvil, the rod points at the
// water. Build them with M2.buildWork() (after the lines above); export with M2.exportWork(repo).
M2.legs = (len, r, l) => ({right_leg: {rotation: {0: r || [-6, 0, 2], [len]: r || [-6, 0, 2]}},
  left_leg: {rotation: {0: l || [6, 0, -2], [len]: l || [6, 0, -2]}}});
M2.WORK_ANIMS = {
  // 2 s: at a bench, counter, desk or barrel: both hands on the top (16 px) a block ahead, the right hand planing
  // forward and back, the left holding the work; a slight lean.
  work_bench: [2.0, Object.assign({
    waist: {rotation: {0: [10, 0, 0], 1: [13, -3, 0], 2: [10, 0, 0]}},
    right_arm: {rotation: {0: [-64, -10, 0], 1: [-76, -14, 0], 2: [-64, -10, 0]}},
    left_arm: {rotation: {0: [-66, 12, 0], 1: [-68, 12, 0], 2: [-66, 12, 0]}}
  }, M2.legs(2))],
  // 3 s: bent to the top of a crate, lifting it to the chest, a moment's hold, set down again.
  work_lift: [3.0, Object.assign({
    root: {position: {0: [0, -0.5, 0.5], 0.9: [0, 0, 0], 1.6: [0, 0, 0], 2.3: [0, -0.5, 0.5], 3: [0, -0.5, 0.5]}},
    waist: {rotation: {0: [25, 0, 0], 0.9: [8, 0, 0], 1.6: [-4, 0, 0], 2.3: [27, 0, 0], 3: [25, 0, 0]}},
    right_arm: {rotation: {0: [-84, -15, 0], 0.9: [-85, -18, 0], 1.6: [-80, -18, 0], 2.3: [-86, -15, 0], 3: [-84, -15, 0]}},
    left_arm: {rotation: {0: [-84, 15, 0], 0.9: [-85, 18, 0], 1.6: [-80, 18, 0], 2.3: [-86, 15, 0], 3: [-84, 15, 0]}}
  }, M2.legs(3, [-14, 0, 4], [10, 0, -4]))],
  // 2 s: at the net, hands in front at chest height pulling a line, one hand after the other.
  work_mend: [2.0, Object.assign({
    waist: {rotation: {0: [6, 0, 0], 0.5: [7, 3, 0], 1: [6, 0, 0], 1.5: [7, -3, 0], 2: [6, 0, 0]}},
    right_arm: {rotation: {0: [-88, -14, 0], 0.5: [-66, -24, -4], 1: [-80, -12, 0], 1.5: [-90, -12, 0], 2: [-88, -14, 0]}},
    left_arm: {rotation: {0: [-80, 12, 0], 0.5: [-90, 12, 0], 1: [-88, 14, 0], 1.5: [-66, 24, 4], 2: [-80, 12, 0]}}
  }, M2.legs(2))],
  // 3 s: the rod held out over the water with both hands, the tip down at the water; a slow lift and back.
  work_fish: [3.0, Object.assign({
    waist: {rotation: {0: [4, 0, 0], 1.5: [-2, 0, 0], 3: [4, 0, 0]}},
    right_arm: {rotation: {0: [-30, -8, 0], 1.5: [-42, -8, 0], 3: [-30, -8, 0]}},
    right_hand: {rotation: {0: [80, 0, 0], 1.5: [70, 0, 0], 3: [80, 0, 0]}},
    left_arm: {rotation: {0: [-36, 24, 0], 1.5: [-46, 24, 0], 3: [-36, 24, 0]}}
  }, M2.legs(3, [-10, 0, 2], [8, 0, -2]))],
  // 2 s: behind the bar: the right hand lifts a jug and tips it over the mug the left holds on the counter.
  work_pour: [2.0, Object.assign({
    waist: {rotation: {0: [6, 0, 0], 0.6: [6, -4, 0], 1.3: [7, -5, 0], 2: [6, 0, 0]}},
    right_arm: {rotation: {0: [-56, -12, 0], 0.6: [-80, -14, -8], 1.3: [-82, -16, -14], 2: [-56, -12, 0]}},
    left_arm: {rotation: {0: [-58, 16, 0], 1: [-60, 18, 0], 2: [-58, 16, 0]}}
  }, M2.legs(2))],
  // 3 s: at the lectern or the ledger shelves: both hands on the book, leaning over it (the head rides the waist down),
  // a page turned with the right hand.
  work_read: [3.0, Object.assign({
    waist: {rotation: {0: [14, 0, 0], 1.5: [16, -2, 0], 3: [14, 0, 0]}},
    right_arm: {rotation: {0: [-65, -12, 0], 1.2: [-66, -12, 0], 1.6: [-72, -34, -6], 2.0: [-65, -12, 0], 3: [-65, -12, 0]}},
    left_arm: {rotation: {0: [-65, 12, 0], 3: [-65, 12, 0]}}
  }, M2.legs(3))],
  // 2 s: bent over the tub, scrubbing: the hands push forward and draw back by turns.
  work_wash: [2.0, Object.assign({
    root: {position: {0: [0, 0, 1], 2: [0, 0, 1]}},
    waist: {rotation: {0: [35, 0, 0], 0.5: [37, 2, 0], 1: [35, 0, 0], 1.5: [37, -2, 0], 2: [35, 0, 0]}},
    right_arm: {rotation: {0: [-80, -12, 0], 0.5: [-95, -12, 0], 1: [-80, -12, 0], 1.5: [-88, -12, 0], 2: [-80, -12, 0]}},
    left_arm: {rotation: {0: [-95, 12, 0], 0.5: [-80, 12, 0], 1: [-95, 12, 0], 1.5: [-88, 12, 0], 2: [-95, 12, 0]}}
  }, M2.legs(2, [-12, 0, 4], [10, 0, -4]))],
  // 1.5 s: at the anvil: the hammer raised overhead, struck down onto the anvil at 0.8 s, held, raised again; the left
  // hand holds the work on the anvil.
  work_hammer: [1.5, Object.assign({
    waist: {rotation: {0: [-4, 0, 0], 0.5: [-6, 0, 0], 0.8: [16, 0, 0], 0.95: [16, 0, 0], 1.5: [-4, 0, 0]}},
    right_arm: {rotation: {0: [-150, -6, 8], 0.5: [-165, -6, 8], 0.8: [-86, -8, 0], 0.95: [-85, -8, 0], 1.5: [-150, -6, 8]}},
    right_hand: {rotation: {0: [0, 0, 0], 0.5: [0, 0, 0], 0.8: [68, 0, 0], 0.95: [68, 0, 0], 1.5: [0, 0, 0]}},
    left_arm: {rotation: {0: [-66, 16, 0], 0.8: [-74, 16, 0], 1.5: [-66, 16, 0]}}
  }, M2.legs(1.5, [-14, 0, 3], [12, 0, -3]))],
  // 2 s: at the forge, working the bellows: both hands on the handle, pulled down and let up again.
  work_forge: [2.0, Object.assign({
    waist: {rotation: {0: [8, 0, 0], 0.8: [18, 0, 0], 2: [8, 0, 0]}},
    right_arm: {rotation: {0: [-81, -10, 0], 0.8: [-64, -10, 0], 2: [-81, -10, 0]}},
    left_arm: {rotation: {0: [-81, 10, 0], 0.8: [-64, 10, 0], 2: [-81, 10, 0]}}
  }, M2.legs(2, [-12, 0, 2], [10, 0, -2]))],
  // 2.5 s: reaching up to the lantern on its post, on tiptoe at the top of the reach, the left hand at the side.
  work_lamp: [2.5, Object.assign({
    root: {position: {0: [0, 0, 0], 1.2: [0, 0.6, 0], 2.5: [0, 0, 0]}},
    waist: {rotation: {0: [-4, 0, 0], 1.2: [-7, 0, 0], 2.5: [-4, 0, 0]}},
    right_arm: {rotation: {0: [-158, -4, 10], 1.2: [-172, -6, 4], 2.5: [-158, -4, 10]}},
    left_arm: {rotation: {0: [-10, 0, -6], 1.2: [-14, 0, -8], 2.5: [-10, 0, -6]}}
  }, M2.legs(2.5))],
  // 2.5 s: hanging fish (or washing) on the rack's rails at head height, the arms up, one hand after the other.
  work_rack: [2.5, Object.assign({
    waist: {rotation: {0: [0, 0, 0], 1.25: [0, 0, 0], 2.5: [0, 0, 0]}},
    right_arm: {rotation: {0: [-125, -12, 0], 0.6: [-132, -14, 0], 1.25: [-112, -14, 0], 1.9: [-118, -12, 0], 2.5: [-125, -12, 0]}},
    left_arm: {rotation: {0: [-112, 14, 0], 0.6: [-118, 12, 0], 1.25: [-125, 12, 0], 1.9: [-132, 14, 0], 2.5: [-112, 14, 0]}}
  }, M2.legs(2.5))],
  // 4 s: seated at a desk (the clerk): the sit legs, both hands on the ledger, leaning over it, a page turned.
  sit_read: [4.0, {
    right_leg: {rotation: {0: [-81, 18, 4], 4: [-81, 18, 4]}},
    left_leg: {rotation: {0: [-81, -18, -4], 4: [-81, -18, -4]}},
    waist: {rotation: {0: [12, 0, 0], 2: [14, -2, 0], 4: [12, 0, 0]}},
    right_arm: {rotation: {0: [-70, -12, 0], 2.2: [-72, -12, 0], 2.6: [-78, -32, -6], 3: [-70, -12, 0], 4: [-70, -12, 0]}},
    left_arm: {rotation: {0: [-70, 12, 0], 4: [-70, 12, 0]}}
  }]
};
M2.WORK_NAMES = Object.keys(M2.WORK_ANIMS);
M2.buildWork = function () {
  for (const name of M2.WORK_NAMES) M2.make(name, M2.WORK_ANIMS[name][0], M2.WORK_ANIMS[name][1]);
  return M2.WORK_NAMES;
};
// Writes the LIFE7 clips into the shared animation file: Blockbench's own export of them (Animator.buildFile) replaces
// or appends their entries; every other entry stays as it is (key order and content).
M2.exportWork = function (repo) {
  const fs = require('fs'), path = repo + '/common/src/main/resources/assets/pirates_n_ships/animations/crew_member.animation.json';
  const built = Animator.buildFile(null, M2.WORK_NAMES).animations, file = JSON.parse(fs.readFileSync(path, 'utf8'));
  for (const name of M2.WORK_NAMES) file.animations[name] = built[name];
  fs.writeFileSync(path, autoStringify(file) + '\n');
  return Object.keys(file.animations);
};
// Preview strips art/renders/anim_villager_<kind>.png: three frames (0, 1/3 and 2/3 of the loop) from the front
// three-quarter (top row) and from the worker's right side (bottom row), with a proxy of the station a block ahead for
// the shot only (not saved): a waist-high top (bench, counter, desk, anvil, bellows), a crate, a tub, a rail at head
// height (rack), a lantern post, the water's edge (fish).
M2.PROPS = {
  work_bench: [[16, 16, 16, 0, -16, 0x8a6a40]], work_pour: [[16, 16, 16, 0, -16, 0x6a4a2a]],
  work_read: [[10, 14, 10, 0, -14, 0x7a5a3a]], work_hammer: [[10, 16, 6, 0, -16, 0x3a3a40]],
  work_forge: [[16, 12, 12, 0, -16, 0x5a3a2a]], work_lift: [[16, 16, 16, 0, -18, 0xa07a48]],
  work_wash: [[14, 10, 14, 0, -18, 0x6a6a72]], work_rack: [[24, 1.5, 1.5, 0, -12, 0x7a5a3a, 30]],
  work_lamp: [[2, 40, 2, 0, -12, 0x2a2a2a], [5, 6, 5, 0, -10, 0xffcc66, 36]], work_fish: [[30, 1, 30, 0, -30, 0x3060a0, -12]],
  work_mend: [[24, 24, 0.5, 0, -12, 0x9a8a60, 6]], sit_read: [[16, 4, 12, 0, -12, 0x7a5a3a, 12]]
};
M2.renderWork = function (repo) {
  const W = 220, H = 280, views = [[-40, 30, -48], [58, 22, -10]], out = [];
  const r = new THREE.WebGLRenderer({preserveDrawingBuffer: true, alpha: true, antialias: true});
  r.setSize(W, H); r.setClearColor(0x000000, 0);
  const grid = typeof three_grid !== 'undefined' ? three_grid.visible : null;
  if (grid !== null) three_grid.visible = false;
  const light = new THREE.AmbientLight(0xffffff, 0.6);
  for (const name of M2.WORK_NAMES) {
    const a = Animation.all.find(x => x.name === name);
    const props = (M2.PROPS[name] || []).map(p => {
      const m = new THREE.Mesh(new THREE.BoxGeometry(p[0], p[1], p[2]), new THREE.MeshLambertMaterial({color: p[5]}));
      m.position.set(p[3], (p[6] || 0) + p[1] / 2, p[4]); scene.add(m); return m;
    });
    scene.add(light); a.select();
    const c = document.createElement('canvas'); c.width = W * 3 + 160; c.height = H * 2;
    const ctx = c.getContext('2d'); ctx.fillStyle = '#d7dde3'; ctx.fillRect(0, 0, c.width, c.height);
    for (let i = 0; i < 3; i++) {
      Timeline.setTime(a.length * i / 3); Animator.preview();
      views.forEach((v, j) => {
        const cam = new THREE.PerspectiveCamera(40, W / H, 1, 1000);
        cam.position.set(v[0], v[1], v[2]); cam.lookAt(new THREE.Vector3(0, 14, -6));
        r.render(scene, cam); ctx.drawImage(r.domElement, 160 + i * W, j * H);
      });
    }
    props.forEach(p => scene.remove(p)); scene.remove(light);
    ctx.fillStyle = '#223'; ctx.font = '16px sans-serif';
    ctx.fillText(name, 8, H - 10); ctx.fillText(a.length + ' s', 8, H + 14);
    const file = 'anim_villager_' + name.replace(/^work_/, '') + '.png';
    require('fs').writeFileSync(repo + '/art/renders/' + file, Buffer.from(c.toDataURL('image/png').split(',')[1], 'base64'));
    out.push(file);
  }
  if (grid !== null) three_grid.visible = grid;
  r.dispose(); Animator.showDefaultPose();
  return out;
};
