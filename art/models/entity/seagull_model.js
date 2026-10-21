// Model and skin builder for seagull.bbmodel (MOB8). Run in Blockbench (risky_eval) in a GeckoLib Animated Model
// project of 64x32 (see art/README.md, "Seagulls (MOB8)"), then seagull_animations.js, then the export:
//   window.GU = {REPO: '<repo>'}; eval(require('fs').readFileSync(GU.REPO + '/art/models/entity/seagull_model.js', 'utf8'));
//   GU.build(); GU.paint(); (seagull_animations.js: GUA.build()); GU.export();
// Check that `Project` is the seagull project first: risky_eval acts on whichever tab is selected.
// Coordinates here are Blockbench's internal ones: the gull faces -z, internal x = -(file x), so the gull's left
// (file +x, bones wing_left, leg_left) is at internal -x. The rest pose has the wings spread level (the glide); the
// perch animation folds them along the back. Built after shark_model.js: per-face UV packed on shelves at one texel
// scale, mirror faces share their twin's rectangle with u reversed, the skin painted from each texel's 3D position.
// Two skins on one layout: the adult (white, grey mantle, black tips with white spots, yellow bill with the red spot)
// and the juvenile (brown speckled, dark bill), GU.paint(false) and GU.paint(true).
window.GU = window.GU || {};
GU.REPO = GU.REPO || '';
GU.W = 64; GU.H = 32;
GU.BONES = [
  ['root', null, [0, 0, 0]],
  ['body', 'root', [0, 4, 0]],
  ['head', 'body', [0, 6, -2.5]],
  ['bill', 'head', [0, 6.6, -5]],
  ['jaw', 'head', [0, 6.2, -5]],
  ['wing_left', 'body', [-1.5, 6.4, -1]],
  ['wing_left_tip', 'wing_left', [-6, 6.4, -1]],
  ['wing_right', 'body', [1.5, 6.4, -1]],
  ['wing_right_tip', 'wing_right', [6, 6.4, -1]],
  ['tail', 'body', [0, 5.5, 3]],
  ['leg_left', 'body', [-1, 3, 0.5]],
  ['leg_right', 'body', [1, 3, 0.5]]];
GU.PARTS = (function () {
  const P = [];
  const add = (bone, name, from, to, o) => P.push([bone, name, from, to, Object.assign({tag: 'body'}, o || {})]);
  add('body', 'body_main', [-2, 3, -3], [2, 6.4, 3.2]);
  add('body', 'breast', [-1.6, 2.6, -3.4], [1.6, 6, 1.5], {hide: ['up']});
  add('body', 'back', [-1.5, 6.4, -2.6], [1.5, 6.8, 2.8], {tag: 'mantle', hide: ['down']});
  add('body', 'rump', [-1.4, 3.6, 3.2], [1.4, 5.9, 4.2], {hide: ['north']});
  add('head', 'neck', [-1.1, 5.2, -3.6], [1.1, 7.2, -2.2], {hide: ['south']});
  add('head', 'head_main', [-1.3, 6, -5], [1.3, 8.4, -2.6]);
  add('head', 'crown', [-1, 8.4, -4.6], [1, 8.7, -2.9], {hide: ['down']});
  add('head', 'eye_left', [-1.36, 7.4, -4.3], [-1.3, 7.8, -3.9], {tag: 'eye'});
  add('head', 'eye_right', [1.3, 7.4, -4.3], [1.36, 7.8, -3.9], {tag: 'eye'});
  add('bill', 'bill_upper', [-0.4, 6.6, -6.9], [0.4, 7.3, -5], {tag: 'bill', hide: ['south']});
  add('bill', 'bill_hook', [-0.35, 6.25, -7.2], [0.35, 7.1, -6.9], {tag: 'bill', hide: ['south']});
  add('jaw', 'bill_lower', [-0.35, 6, -6.7], [0.35, 6.6, -5], {tag: 'jaw', hide: ['south']});
  add('wing_left', 'wing_left_inner', [-6, 6.2, -2.4], [-1.5, 6.6, 1.6], {tag: 'wing'});
  add('wing_left_tip', 'wing_left_outer', [-10, 6.25, -2], [-6, 6.55, 1], {tag: 'tip'});
  add('wing_left_tip', 'wing_left_end', [-11.6, 6.28, -1.6], [-10, 6.52, 0.1], {tag: 'tip'});
  add('wing_right', 'wing_right_inner', [1.5, 6.2, -2.4], [6, 6.6, 1.6], {tag: 'wing', mirrorOf: 'wing_left_inner'});
  add('wing_right_tip', 'wing_right_outer', [6, 6.25, -2], [10, 6.55, 1], {tag: 'tip', mirrorOf: 'wing_left_outer'});
  add('wing_right_tip', 'wing_right_end', [10, 6.28, -1.6], [11.6, 6.52, 0.1], {tag: 'tip', mirrorOf: 'wing_left_end'});
  add('tail', 'tail_main', [-1.5, 5.2, 3.2], [1.5, 5.8, 6.4], {tag: 'tail'});
  add('leg_left', 'leg_left_shank', [-1.2, 0.3, 0.3], [-0.8, 3.2, 0.7], {tag: 'leg', hide: ['up']});
  add('leg_left', 'leg_left_foot', [-1.6, 0, -0.9], [-0.4, 0.3, 0.7], {tag: 'leg'});
  add('leg_right', 'leg_right_shank', [0.8, 0.3, 0.3], [1.2, 3.2, 0.7], {tag: 'leg', hide: ['up'], mirrorOf: 'leg_left_shank'});
  add('leg_right', 'leg_right_foot', [0.4, 0, -0.9], [1.6, 0.3, 0.7], {tag: 'leg', mirrorOf: 'leg_left_foot'});
  return P;
})();
GU.FACES = ['north', 'south', 'east', 'west', 'up', 'down'];
GU.PATCHES = {eye: [62, 30]};
GU.dims = (from, to, f) => {
  const d = [to[0] - from[0], to[1] - from[1], to[2] - from[2]];
  return f === 'north' || f === 'south' ? [d[0], d[1]] : f === 'east' || f === 'west' ? [d[2], d[1]] : [d[0], d[2]];
};
GU.layout = function () {
  const prim = [], refs = [];
  for (const [bone, name, from, to, o] of GU.PARTS) {
    if (GU.PATCHES[o.tag]) continue;
    const hide = o.hide || [];
    const centred = Math.abs(from[0] + to[0]) < 1e-6;
    for (const f of GU.FACES) {
      if (hide.includes(f)) continue;
      if (o.mirrorOf) { refs.push([name, f, o.mirrorOf, f === 'east' ? 'west' : f === 'west' ? 'east' : f]); continue; }
      if (centred && f === 'east' && !hide.includes('west')) { refs.push([name, f, name, 'west']); continue; }
      prim.push([name, f, GU.dims(from, to, f)]);
    }
  }
  return {prim, refs};
};
// Shelf packer at scale s (texels per pixel); the bottom-right 4x2 corner is kept for the eye patch.
GU.pack = function (s) {
  const {prim, refs} = GU.layout();
  const items = prim.map(([n, f, d]) => ({n, f, w: Math.max(1, Math.round(d[0] * s)), h: Math.max(1, Math.round(d[1] * s))}));
  items.sort((a, b) => b.h - a.h || b.w - a.w || (a.n + a.f < b.n + b.f ? -1 : 1));
  let x = 0, y = 0, row = 0;
  const rects = {};
  for (const it of items) {
    if (x + it.w > GU.W) { x = 0; y += row; row = 0; }
    const limitW = (y + it.h > GU.H - 2) ? GU.W - 4 : GU.W;
    if (x + it.w > limitW) { x = 0; y += row; row = 0; }
    if (y + it.h > GU.H || (y + it.h > GU.H - 2 && x + it.w > GU.W - 4)) return null;
    rects[it.n + '.' + it.f] = [x, y, x + it.w, y + it.h];
    x += it.w; row = Math.max(row, it.h);
  }
  for (const [n, f, tn, tf] of refs) {
    const r = rects[tn + '.' + tf];
    rects[n + '.' + f] = [r[2], r[1], r[0], r[3]];
  }
  return rects;
};
GU.fit = function () {
  for (let s = 3; s > 0.3; s = Math.round((s - 0.05) * 100) / 100) { const r = GU.pack(s); if (r) return {s, rects: r}; }
  throw new Error('no fit');
};
GU.build = function () {
  const {s, rects} = GU.fit();
  GU.scale = s; GU.rects = rects;
  Undo.initEdit({outliner: true, elements: [], selection: true});
  for (const e of [...Outliner.elements]) e.remove();
  for (const g of [...Group.all]) g.remove(false);
  const G = {};
  for (const [n, p, o] of GU.BONES) G[n] = new Group({name: n, origin: o.slice()}).addTo(p ? G[p] : undefined).init();
  const made = [];
  for (const [bone, name, from, to, o] of GU.PARTS) {
    const faces = {};
    for (const f of GU.FACES) {
      if ((o.hide || []).includes(f)) { faces[f] = {uv: [0, 0, 0, 0], texture: null}; continue; }
      if (GU.PATCHES[o.tag]) { const [u, v] = GU.PATCHES[o.tag]; faces[f] = {uv: [u + 0.5, v + 0.5, u + 1.5, v + 1.5]}; continue; }
      faces[f] = {uv: rects[name + '.' + f].slice()};
    }
    const c = new Cube({name, from, to, box_uv: false, rotation: [0, 0, 0],
      origin: [(from[0] + to[0]) / 2, (from[1] + to[1]) / 2, (from[2] + to[2]) / 2], faces}).addTo(G[bone]).init();
    c.gu_tag = o.tag;
    made.push(c);
  }
  Undo.finishEdit('GU build', {outliner: true, elements: made});
  Canvas.updateAll();
  return {cubes: Cube.all.length, groups: Group.all.length, scale: s};
};

// ---- skin -------------------------------------------------------------------------------------------------------
GU.C = {
  white: [244, 244, 240], white_d: [222, 226, 230], mantle: [158, 170, 182], mantle_d: [138, 150, 164],
  black: [26, 26, 30], spot: [236, 236, 232], bill: [238, 196, 58], bill_d: [214, 168, 40], red: [204, 40, 32],
  leg: [222, 164, 150], eye: [16, 14, 12],
  j_base: [150, 126, 102], j_light: [196, 176, 150], j_dark: [104, 84, 66], j_belly: [178, 160, 138],
  j_wing: [118, 96, 76], j_edge: [178, 156, 128], j_tip: [64, 50, 40], j_bill: [56, 48, 44], j_bill_base: [140, 120, 110],
  j_leg: [196, 160, 150]
};
GU.hash = function (a, b, seed) {
  let h = (a * 374761393 + b * 668265263 + seed * 2147483647) | 0;
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  h = h ^ (h >>> 16);
  return (h >>> 0) / 4294967296;
};
GU.mix = (a, b, t) => [0, 1, 2].map(i => a[i] + (b[i] - a[i]) * t);
GU.smooth = (e0, e1, x) => { const t = Math.min(1, Math.max(0, (x - e0) / (e1 - e0))); return t * t * (3 - 2 * t); };
// colour of a texel at internal position p with outward normal n
GU.colour = function (tag, p, n, u, v, juv) {
  const C = GU.C, ax = Math.abs(p[0]), y = p[1], z = p[2];
  const r = GU.hash(u, v, 7), r2 = GU.hash(u, v, 13);
  const up = n[1] > 0.5, down = n[1] < -0.5;
  if (juv) {
    const speckle = (c) => r < 0.22 ? GU.mix(c, C.j_light, 0.6) : r > 0.86 ? GU.mix(c, C.j_dark, 0.55) : c;
    switch (tag) {
      case 'body': return speckle(down ? C.j_belly : y < 4.2 ? GU.mix(C.j_belly, C.j_base, 0.5) : C.j_base);
      case 'mantle': return speckle(C.j_wing);
      case 'wing': return up ? (r < 0.3 ? C.j_edge : C.j_wing) : speckle(C.j_base);
      case 'tip': return GU.mix(up ? C.j_wing : C.j_base, C.j_tip, GU.smooth(6.5, 8.5, ax));
      case 'tail': return z > 5.4 ? C.j_tip : speckle(C.j_base);
      case 'bill': case 'jaw': return z > -5.7 ? C.j_bill_base : C.j_bill;
      case 'leg': return C.j_leg;
    }
    return [255, 0, 255];
  }
  switch (tag) {
    case 'body': {
      if (up && y > 6.3) return C.mantle;
      return down ? C.white_d : C.white;
    }
    case 'mantle': return up ? C.mantle : GU.mix(C.mantle, C.mantle_d, 0.5);
    case 'wing': {
      if (up) return r < 0.08 ? C.mantle_d : C.mantle;
      if (down) return C.white_d;
      return n[2] > 0.5 ? C.white : C.mantle;
    }
    case 'tip': {
      const black = GU.smooth(6.6, 7.8, ax);
      let c = GU.mix(up ? C.mantle : down ? C.white_d : C.mantle, C.black, black);
      if (ax > 10.2 && ax < 11.2 && z > -1.3 && z < -0.3) c = C.spot;
      if (n[2] > 0.5 && ax < 9.5) c = GU.mix(c, C.white, 0.6);
      return c;
    }
    case 'tail': return down ? C.white_d : C.white;
    case 'bill': return n[1] > 0.5 || z < -6.5 ? C.bill : GU.mix(C.bill, C.bill_d, 0.3);
    case 'jaw': return z < -6.0 && !up ? C.red : C.bill;
    case 'leg': return C.leg;
  }
  return [255, 0, 255];
};
GU.FACE_ORDER = ['east', 'west', 'up', 'down', 'south', 'north'];
GU.corners = function (cube) {
  const g = cube.mesh.geometry, pos = g.attributes.position, uv = g.attributes.uv;
  cube.mesh.updateMatrixWorld(true);
  const inv = new THREE.Matrix4().copy(Project.model_3d.matrixWorld).invert();
  const out = {};
  GU.FACE_ORDER.forEach((f, k) => {
    const list = [];
    for (let i = 4 * k; i < 4 * k + 4; i++) {
      const p = new THREE.Vector3(pos.getX(i), pos.getY(i), pos.getZ(i));
      cube.mesh.localToWorld(p); p.applyMatrix4(inv);
      list.push({p: [p.x, p.y, p.z], uv: [uv.getX(i) * GU.W, (1 - uv.getY(i)) * GU.H]});
    }
    out[f] = list;
  });
  return out;
};
GU.paintPixels = function (juv) {
  Animator.showDefaultPose && Animator.showDefaultPose();
  const px = new Uint8ClampedArray(GU.W * GU.H * 4);
  const owner = new Array(GU.W * GU.H).fill(null);
  let conflicts = 0;
  const putPatch = (u, v, c) => { for (let j = 0; j < 2; j++) for (let i = 0; i < 2; i++) { const k = ((v + j) * GU.W + u + i) * 4; px[k] = c[0]; px[k + 1] = c[1]; px[k + 2] = c[2]; px[k + 3] = 255; } };
  putPatch(...GU.PATCHES.eye, GU.C.eye);
  for (const cube of Cube.all) {
    const tag = cube.gu_tag || GU.PARTS.find(p => p[1] === cube.name)[4].tag;
    if (GU.PATCHES[tag]) continue;
    const cs = GU.corners(cube);
    for (const f of GU.FACES) {
      if (cube.faces[f].texture === null || !cs[f]) continue;
      const list = cs[f];
      const us = list.map(c => c.uv[0]), vs = list.map(c => c.uv[1]);
      const u0 = Math.min(...us), u1 = Math.max(...us), v0 = Math.min(...vs), v1 = Math.max(...vs);
      const at = (uu, vv) => list.find(c => Math.abs(c.uv[0] - uu) < 1e-3 && Math.abs(c.uv[1] - vv) < 1e-3).p;
      const A = at(u0, v0), B = at(u1, v0), Cc = at(u0, v1), D = at(u1, v1);
      const e1 = [B[0] - A[0], B[1] - A[1], B[2] - A[2]], e2 = [Cc[0] - A[0], Cc[1] - A[1], Cc[2] - A[2]];
      const nn = [e1[1] * e2[2] - e1[2] * e2[1], e1[2] * e2[0] - e1[0] * e2[2], e1[0] * e2[1] - e1[1] * e2[0]];
      const len = Math.hypot(...nn) || 1;
      const n = nn.map(a => a / len);
      const ctr = list.reduce((a, c) => [a[0] + c.p[0] / 4, a[1] + c.p[1] / 4, a[2] + c.p[2] / 4], [0, 0, 0]);
      const all = GU.FACES.map(ff => cs[ff]).flat();
      const cc = all.reduce((a, c) => [a[0] + c.p[0] / all.length, a[1] + c.p[1] / all.length, a[2] + c.p[2] / all.length], [0, 0, 0]);
      const out = (ctr[0] - cc[0]) * n[0] + (ctr[1] - cc[1]) * n[1] + (ctr[2] - cc[2]) * n[2];
      const nw = out < 0 ? n.map(a => -a) : n;
      const ru = Math.round(u1 - u0), rv = Math.round(v1 - v0);
      for (let j = 0; j < rv; j++) for (let i = 0; i < ru; i++) {
        const s = (i + 0.5) / ru, t = (j + 0.5) / rv;
        const p = [0, 1, 2].map(k => A[k] * (1 - s) * (1 - t) + B[k] * s * (1 - t) + Cc[k] * (1 - s) * t + D[k] * s * t);
        const U = Math.round(u0) + i, V = Math.round(v0) + j;
        const col = GU.colour(tag, p, nw, U, V, juv).map(Math.round);
        const k = (V * GU.W + U) * 4;
        if (owner[V * GU.W + U] !== null) {
          if (px[k] !== col[0] || px[k + 1] !== col[1] || px[k + 2] !== col[2]) conflicts++;
          continue;
        }
        owner[V * GU.W + U] = cube.name + '.' + f;
        px[k] = col[0]; px[k + 1] = col[1]; px[k + 2] = col[2]; px[k + 3] = 255;
      }
    }
  }
  return {px, conflicts};
};
GU.toCanvas = function (px) {
  const cv = document.createElement('canvas'); cv.width = GU.W; cv.height = GU.H;
  const ctx = cv.getContext('2d'); const img = ctx.createImageData(GU.W, GU.H); img.data.set(px); ctx.putImageData(img, 0, 0);
  return cv;
};
// juv: paint the juvenile skin onto the project's texture (for its render); the export always writes both
GU.paint = function (juv) {
  const adult = GU.paintPixels(false), young = GU.paintPixels(true);
  GU.png = GU.toCanvas(adult.px).toDataURL('image/png');
  GU.pngJuvenile = GU.toCanvas(young.px).toDataURL('image/png');
  const url = juv ? GU.pngJuvenile : GU.png;
  let tex = Texture.all.find(t => t.name === 'seagull.png');
  if (!tex) { tex = new Texture({name: 'seagull.png'}).fromDataURL(url).add(false); }
  else tex.fromDataURL(url);
  for (const cube of Cube.all) for (const f in cube.faces) if (cube.faces[f].texture !== null) cube.faces[f].texture = tex.uuid;
  Canvas.updateAll();
  return {conflicts: adult.conflicts + young.conflicts, scale: GU.scale};
};

// ---- export (art/README.md recipe) ------------------------------------------------------------------------------
GU.ASSETS = 'common/src/main/resources/assets/pirates_n_ships/';
GU.ANIMS = ['fly', 'glide', 'perch', 'peck', 'call'];
GU.round = function r(v) {
  if (typeof v === 'number') return Math.round(v * 10000) / 10000 + 0;
  if (Array.isArray(v)) return v.map(r);
  if (v && typeof v === 'object') { const o = {}; for (const k in v) o[k] = r(v[k]); return o; }
  return v;
};
GU.export = function () {
  const fs = require('fs'), root = GU.REPO + '/';
  Animator.showDefaultPose();
  const geo = GU.round(Codecs.bedrock.compile({raw: true}));
  fs.writeFileSync(root + GU.ASSETS + 'geo/seagull.geo.json', autoStringify(geo));
  const anim = GU.round(Animator.buildFile(null, GU.ANIMS));
  fs.writeFileSync(root + GU.ASSETS + 'animations/seagull.animation.json', autoStringify(anim));
  fs.writeFileSync(root + GU.ASSETS + 'textures/entity/seagull.png', Buffer.from(GU.png.split(',')[1], 'base64'));
  fs.writeFileSync(root + GU.ASSETS + 'textures/entity/seagull_juvenile.png', Buffer.from(GU.pngJuvenile.split(',')[1], 'base64'));
  const proj = Codecs.project.compile({raw: true});
  for (const t of proj.textures) { t.path = ''; t.relative_path = '../../../' + GU.ASSETS + 'textures/entity/seagull.png'; }
  fs.writeFileSync(root + 'art/models/entity/seagull.bbmodel', JSON.stringify(proj));
  return {geoBones: geo['minecraft:geometry'][0].bones.length, anims: Object.keys(anim.animations)};
};
