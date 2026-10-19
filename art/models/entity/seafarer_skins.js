// Skin painter for pirate.bbmodel, sailor.bbmodel, navy_soldier.bbmodel, navy_officer.bbmodel (M3-art) and
// pirate_captain.bbmodel (ART6).
// Load in Blockbench (risky_eval) before seafarer_models.js:
//   eval(require('fs').readFileSync('<repo>/art/models/entity/seafarer_skins.js', 'utf8'))
// SF.paint(type) returns a 64x64 sheet on the vanilla player skin layout (wide arms, outer layer included). Detail
// cubes of seafarer_models.js read two kinds of areas of the sheet: flat 2x2 colour patches (SF.PATCH_AREA,
// u 56..63, v 16..31, 32 patches in the order of the type's patch list) and painted regions (SF.REGIONS[type]) in the
// free corners of the skin layout. Deterministic: a seeded generator per type, same script, same pixels.
window.SF = window.SF || {};

SF.C = {
  black: [24, 22, 26], white: [236, 232, 220], shirt_d: [196, 192, 180], bone: [220, 210, 180],
  skin_d: [168, 116, 84], skin: [204, 150, 112], skin_l: [226, 178, 140],
  tan_d: [140, 92, 62], tan: [176, 122, 86], tan_l: [196, 142, 104],
  pale_d: [190, 140, 108], pale: [224, 176, 142],
  hair_black: [30, 26, 28], hair_d: [54, 36, 24], hair: [82, 56, 36],
  grey_d: [150, 146, 142], grey: [190, 186, 180], grey_l: [214, 210, 204],
  eye: [44, 70, 120], eye_brown: [74, 50, 30], mouth: [120, 30, 30], scar: [150, 92, 72],
  coat_d: [34, 26, 24], coat: [52, 40, 34], coat_l: [78, 60, 48], coat_ll: [100, 78, 60],
  bandana_d: [110, 20, 26], bandana: [150, 30, 36], bandana_l: [186, 52, 52],
  sash_d: [120, 22, 34], sash: [160, 34, 46], sash_l: [196, 64, 70],
  breeches_d: [118, 96, 68], breeches: [146, 122, 88],
  boot_d: [26, 20, 18], boot: [44, 34, 28], boot_l: [70, 54, 42],
  belt_d: [58, 36, 22], belt: [92, 58, 34],
  brass_d: [156, 104, 22], brass: [222, 170, 48], brass_l: [252, 226, 120],
  steel_d: [92, 98, 110], steel: [150, 156, 168],
  red_stripe: [168, 40, 40], red_stripe_d: [130, 28, 30],
  cap_d: [66, 76, 96], cap: [88, 100, 126], cap_l: [112, 126, 152],
  kerchief_d: [20, 20, 26], kerchief: [40, 40, 50],
  canvas_d: [150, 136, 106], canvas: [182, 168, 136], canvas_l: [204, 192, 162],
  shoe_d: [22, 20, 22], shoe: [38, 34, 36],
  navy_d: [22, 32, 70], navy: [34, 50, 104], navy_l: [50, 70, 132],
  facing_d: [126, 22, 28], facing: [168, 34, 40],
  buff_d: [170, 148, 104], buff: [200, 178, 130],
  belt_white: [240, 238, 230], belt_shade: [200, 198, 190],
  hat_d: [16, 14, 18], hat: [32, 30, 36], hat_l: [52, 50, 58],
  gold_d: [156, 104, 22], gold: [222, 170, 48], gold_l: [252, 226, 120],
  cockade: [236, 232, 220], crimson_d: [110, 18, 36], crimson: [150, 28, 50], crimson_l: [184, 56, 74],
  cc_d: [20, 17, 22], cc: [34, 29, 36], cc_l: [56, 48, 58], cc_ll: [78, 68, 80],
  brocade_d: [112, 78, 26], brocade: [150, 110, 40], brocade_l: [184, 146, 70],
  hm_coat_d: [22, 46, 42], hm_coat: [34, 68, 60], hm_coat_l: [54, 94, 82],
  hm_cap_d: [20, 24, 40], hm_cap: [32, 38, 62], hm_trouser_d: [42, 42, 48], hm_trouser: [62, 62, 70]
};

SF.rng = function (seed) {
  let h = 1779033703 ^ seed.length;
  for (let i = 0; i < seed.length; i++) { h = Math.imul(h ^ seed.charCodeAt(i), 3432918353); h = (h << 13) | (h >>> 19); }
  let a = h >>> 0;
  return function () {
    a = (a + 0x6D2B79F5) >>> 0; let t = a;
    t = Math.imul(t ^ (t >>> 15), t | 1); t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
};

// Box-UV offsets of the vanilla player skin (wide arms): [u, v, width, height, depth].
SF.HEAD = [0, 0, 8, 8, 8]; SF.HAT = [32, 0, 8, 8, 8];
SF.BODY = [16, 16, 8, 12, 4]; SF.JACKET = [16, 32, 8, 12, 4];
SF.RARM = [40, 16, 4, 12, 4]; SF.RSLEEVE = [40, 32, 4, 12, 4];
SF.LARM = [32, 48, 4, 12, 4]; SF.LSLEEVE = [48, 48, 4, 12, 4];
SF.RLEG = [0, 16, 4, 12, 4]; SF.RPANTS = [0, 32, 4, 12, 4];
SF.LLEG = [16, 48, 4, 12, 4]; SF.LPANTS = [0, 48, 4, 12, 4];
SF.ARMS = [SF.RARM, SF.LARM]; SF.SLEEVES = [SF.RSLEEVE, SF.LSLEEVE];
SF.LEGS = [SF.RLEG, SF.LLEG]; SF.PANTS = [SF.RPANTS, SF.LPANTS];
SF.PATCH_AREA = [56, 16, 8, 16];

SF.Sheet = class {
  constructor(name) { this.d = new Uint8ClampedArray(64 * 64 * 4); this.rnd = SF.rng('pns:seafarer:' + name); }
  px(x, y, c) {
    if (x < 0 || y < 0 || x > 63 || y > 63) return;
    const k = (y * 64 + x) * 4;
    if (c === null) { this.d[k + 3] = 0; return; }
    const v = SF.C[c]; if (!v) throw new Error('colour ' + c);
    this.d[k] = v[0]; this.d[k + 1] = v[1]; this.d[k + 2] = v[2]; this.d[k + 3] = 255;
  }
  rect(x, y, w, h, c) { for (let j = y; j < y + h; j++) for (let i = x; i < x + w; i++) this.px(i, j, c); }
  speckle(x, y, w, h, c, p) { for (let j = y; j < y + h; j++) for (let i = x; i < x + w; i++) if (this.rnd() < p) this.px(i, j, c); }
  faces(b) {
    const [u, v, w, h, d] = b;
    return { top: [u + d, v, w, d], bottom: [u + d + w, v, w, d], right: [u, v + d, d, h], front: [u + d, v + d, w, h],
      left: [u + d + w, v + d, d, h], back: [u + 2 * d + w, v + d, w, h] };
  }
  sides(b) { const f = this.faces(b); return [f.right, f.front, f.left, f.back]; }
  fill(b, c, shade, p) { for (const r of Object.values(this.faces(b))) { this.rect(...r, c); if (shade) this.speckle(...r, shade, p || 0.12); } }
  band(b, row, rows, c, shade, p) { for (const r of this.sides(b)) { this.rect(r[0], r[1] + row, r[2], rows, c); if (shade) this.speckle(r[0], r[1] + row, r[2], rows, shade, p || 0.12); } }
  // a vertical seam line (one column) on every side face at column col (from that face's left edge)
  column(r, col, row, rows, c) { for (let j = 0; j < rows; j++) this.px(r[0] + col, r[1] + row + j, c); }
  // a region filled with c, optional speckle, then the top row in edge (for brims and flaps)
  region(r, c, shade, p, edge) { this.rect(...r, c); if (shade) this.speckle(...r, shade, p || 0.15); if (edge) this.rect(r[0], r[1], r[2], 1, edge); }
  patches(list) {
    list.forEach((c, i) => this.rect(56 + 2 * (i % 4), 16 + 2 * Math.floor(i / 4), 2, 2, c));
  }
  canvas() {
    const cv = document.createElement('canvas'); cv.width = 64; cv.height = 64;
    const ctx = cv.getContext('2d'); ctx.putImageData(new ImageData(this.d, 64, 64), 0, 0); return cv;
  }
};

// --- shared parts -----------------------------------------------------------------------------------------------

SF.head = function (s, o) {
  s.fill(SF.HEAD, o.skin, o.skin_d, 0.05);
  const f = s.faces(SF.HEAD);
  s.rect(...f.top, o.hair); s.speckle(...f.top, o.hair_d, 0.3);
  s.band(SF.HEAD, 0, o.hairRows || 2, o.hair, o.hair_d, 0.3);
  const bk = f.back; s.rect(bk[0], bk[1], bk[2], o.backRows || 5, o.hair); s.speckle(bk[0], bk[1], bk[2], o.backRows || 5, o.hair_d, 0.3);
  // side faces: the back half (cols 0..3 of the right face, 4..7 of the left) has hair down to row 4, the ear is
  // the column next to the middle
  for (const side of ['right', 'left']) {
    const r = f[side], back = side === 'right' ? 0 : 4, ear = side === 'right' ? 4 : 3;
    s.rect(r[0] + back, r[1] + 2, 4, 3, o.hair); s.speckle(r[0] + back, r[1] + 2, 4, 3, o.hair_d, 0.3);
    s.px(r[0] + ear, r[1] + 4, o.skin_d); s.px(r[0] + ear, r[1] + 5, o.skin_d);
  }
  const [fx, fy] = f.front;
  s.rect(fx + 1, fy + 3, 2, 1, o.brow || o.hair_d); s.rect(fx + 5, fy + 3, 2, 1, o.brow || o.hair_d);
  s.px(fx + 1, fy + 4, 'white'); s.px(fx + 2, fy + 4, o.eye || 'eye');
  s.px(fx + 5, fy + 4, o.eye || 'eye'); s.px(fx + 6, fy + 4, 'white');
  s.rect(fx + 3, fy + 4, 2, 2, o.skin_l || o.skin); s.rect(fx + 3, fy + 5, 2, 1, o.skin_d);
  s.rect(fx + 3, fy + 6, 2, 1, 'mouth');
  s.px(fx + 1, fy + 5, o.skin_d); s.px(fx + 6, fy + 5, o.skin_d);
  return f;
};

// the front half of a head side face (cols), where cheeks, stubble and beard go
SF.cheek = (s, f, side) => [f[side][0] + (side === 'right' ? 4 : 0), f[side][1]];

SF.hands = function (s, skin, skin_d) {
  for (const a of SF.ARMS) { s.band(a, 10, 2, skin, skin_d, 0.04); s.rect(...s.faces(a).bottom, skin); }
};

// --- pirate -----------------------------------------------------------------------------------------------------
// Tanned, black hair, stubble, a scar, a black eyepatch over the right eye with its strap around the head, a dark red
// bandana with bone-white dots (hat layer; knot and tails are cubes), a long dark coat (jacket and sleeve layers,
// open front over a white shirt; tails, cuffs and lapels are cubes), red sash and belt (cubes), breeches, boots.
SF.PIRATE_PATCHES = ['bandana', 'bandana_d', 'coat', 'coat_d', 'coat_l', 'coat_ll', 'sash', 'sash_d', 'belt', 'belt_d',
  'brass', 'brass_d', 'boot', 'boot_d', 'boot_l', 'black', 'white', 'shirt_d', 'gold', 'hair_black', 'sash_l', 'steel'];
SF.REGIONS = {};
SF.REGIONS.pirate = {
  tail_back: [56, 32, 4, 9], tail_side: [60, 32, 4, 9], tail_in: [56, 41, 8, 2],
  cuff: [36, 16, 8, 3], boot_cuff: [12, 16, 8, 3], lapel: [0, 16, 4, 4]
};
SF.pirate = function () {
  const s = new SF.Sheet('pirate'), R = SF.REGIONS.pirate;
  const f = SF.head(s, {skin: 'tan', skin_d: 'tan_d', skin_l: 'tan_l', hair: 'hair_black', hair_d: 'black', eye: 'eye_brown', brow: 'black'});
  const [fx, fy] = f.front;
  s.rect(fx, fy + 4, 8, 4, 'tan'); s.speckle(fx, fy + 5, 8, 3, 'tan_d', 0.25);
  s.rect(fx + 3, fy + 4, 2, 1, 'tan_l'); s.rect(fx + 3, fy + 5, 2, 1, 'tan_d');
  s.px(fx + 5, fy + 4, 'eye_brown'); s.px(fx + 6, fy + 4, 'white');
  s.rect(fx + 5, fy + 3, 2, 1, 'black');
  s.rect(fx + 2, fy + 6, 4, 1, 'hair_black'); s.px(fx + 1, fy + 6, 'hair_d'); s.px(fx + 6, fy + 6, 'hair_d');
  s.rect(fx + 2, fy + 7, 4, 1, 'hair_d'); s.rect(fx + 3, fy + 7, 2, 1, 'mouth');
  s.speckle(fx, fy + 5, 2, 3, 'hair_d', 0.5); s.speckle(fx + 6, fy + 5, 2, 3, 'hair_d', 0.5);
  for (const side of ['right', 'left']) { const [cx, cy] = SF.cheek(s, f, side); s.speckle(cx, cy + 5, 4, 3, 'hair_d', 0.4); }
  s.px(fx + 7, fy + 4, 'scar'); s.px(fx + 6, fy + 5, 'scar');
  s.rect(fx + 1, fy + 3, 2, 3, 'black'); s.px(fx, fy + 3, 'black'); s.px(fx + 3, fy + 3, 'black');
  for (const side of ['right', 'left', 'back']) { const r = f[side]; s.rect(r[0], r[1] + 3, r[2], 1, 'black'); }
  // bandana on the hat layer
  const h = s.faces(SF.HAT);
  s.rect(...h.top, 'bandana'); s.speckle(...h.top, 'bandana_d', 0.25);
  s.band(SF.HAT, 0, 3, 'bandana', 'bandana_d', 0.2);
  for (const r of s.sides(SF.HAT)) { s.rect(r[0], r[1] + 2, r[2], 1, 'bandana_d'); for (let x = r[0] + 1; x < r[0] + r[2]; x += 3) s.px(x, r[1] + 1, 'bone'); }
  for (let i = 0; i < 6; i++) s.px(h.top[0] + 1 + ((i * 5) % 7), h.top[1] + 1 + i, 'bone');
  // shirt under the coat
  s.fill(SF.BODY, 'white', 'shirt_d', 0.12);
  const b = s.faces(SF.BODY), [bx, by] = b.front;
  s.rect(bx + 3, by, 2, 3, 'tan'); s.px(bx + 3, by + 3, 'tan_d'); s.px(bx + 4, by + 3, 'tan');
  s.px(bx + 2, by + 4, 'shirt_d'); s.px(bx + 5, by + 4, 'shirt_d');
  s.band(SF.BODY, 7, 5, 'breeches', 'breeches_d', 0.2);
  // coat on the jacket layer: open front, lapels and gold buttons
  s.fill(SF.JACKET, 'coat', 'coat_d', 0.1); for (const r of Object.values(s.faces(SF.JACKET))) s.speckle(...r, 'coat_l', 0.04);
  const j = s.faces(SF.JACKET), [jx, jy] = j.front;
  s.rect(...j.bottom, null);
  s.rect(jx + 2, jy, 4, 12, null);
  for (let r = 0; r < 12; r++) { s.px(jx + 1, jy + r, 'coat_l'); s.px(jx + 6, jy + r, 'coat_l'); }
  for (const r of [2, 5, 8]) { s.px(jx, jy + r, 'brass'); s.px(jx + 7, jy + r, 'brass'); }
  s.column(j.back, 3, 6, 6, 'coat_d'); s.column(j.back, 4, 6, 6, 'coat_d');
  s.px(j.back[0] + 2, j.back[1] + 6, 'brass'); s.px(j.back[0] + 5, j.back[1] + 6, 'brass');
  // sleeves: shirt under coat sleeves, hands
  for (const a of SF.ARMS) s.fill(a, 'white', 'shirt_d', 0.1);
  SF.hands(s, 'tan', 'tan_d');
  for (const sl of SF.SLEEVES) { s.fill(sl, 'coat', 'coat_d', 0.18); s.band(sl, 9, 3, null); s.rect(...s.faces(sl).bottom, null); s.band(sl, 0, 1, 'coat_l'); }
  // legs: breeches and boots
  for (const l of SF.LEGS) {
    s.fill(l, 'breeches', 'breeches_d', 0.2); s.band(l, 6, 6, 'boot', 'boot_d', 0.25); s.band(l, 11, 1, 'boot_d');
    s.rect(...s.faces(l).bottom, 'boot_d'); s.column(s.faces(l).front, 1, 7, 4, 'boot_l');
  }
  // regions
  s.region(R.tail_back, 'coat', 'coat_d', 0.2); s.rect(R.tail_back[0], R.tail_back[1] + 8, 4, 1, 'coat_ll');
  s.px(R.tail_back[0] + 1, R.tail_back[1] + 1, 'brass');
  s.region(R.tail_side, 'coat', 'coat_d', 0.2); s.rect(R.tail_side[0], R.tail_side[1] + 8, 4, 1, 'coat_ll');
  s.region(R.tail_in, 'coat_d', 'black', 0.2);
  s.region(R.cuff, 'coat_l', 'coat', 0.15, 'coat_ll'); s.px(R.cuff[0] + 2, R.cuff[1] + 1, 'brass'); s.px(R.cuff[0] + 6, R.cuff[1] + 1, 'brass');
  s.region(R.boot_cuff, 'boot_l', 'boot', 0.25); s.rect(R.boot_cuff[0], R.boot_cuff[1] + 2, 8, 1, 'boot');
  s.region(R.lapel, 'coat_l', 'coat', 0.1); s.rect(R.lapel[0], R.lapel[1], 1, 4, 'coat_ll');
  s.patches(SF.PIRATE_PATCHES);
  return s;
};

// --- sailor -----------------------------------------------------------------------------------------------------
// Fair, brown hair and a short beard; a grey-blue knitted cap (cubes on `hat`, ribbed), a red and white striped shirt,
// a black neckerchief and a rope belt (cubes), wide canvas slops to mid-calf with rolled hems, black shoes with
// brass buckles (cubes).
SF.SAILOR_PATCHES = ['kerchief', 'kerchief_d', 'canvas', 'canvas_d', 'canvas_l', 'tan', 'bone', 'shoe', 'shoe_d',
  'brass', 'brass_d', 'cap', 'cap_d', 'skin', 'skin_d', 'white', 'red_stripe'];
SF.REGIONS.sailor = {
  cap_top: [32, 0, 8, 8], cap_brim: [24, 0, 8, 3], cap_crown: [24, 3, 8, 3], cap_peak: [24, 6, 8, 2],
  slops: [56, 32, 8, 3]
};
SF.sailor = function () {
  const s = new SF.Sheet('sailor'), R = SF.REGIONS.sailor;
  const f = SF.head(s, {skin: 'skin', skin_d: 'skin_d', skin_l: 'skin_l', hair: 'hair', hair_d: 'hair_d', hairRows: 3});
  const [fx, fy] = f.front;
  s.rect(fx + 1, fy + 6, 6, 2, 'hair'); s.speckle(fx + 1, fy + 6, 6, 2, 'hair_d', 0.35); s.px(fx, fy + 6, 'hair'); s.px(fx + 7, fy + 6, 'hair');
  s.rect(fx + 3, fy + 6, 2, 1, 'mouth'); s.px(fx + 2, fy + 5, 'hair'); s.px(fx + 5, fy + 5, 'hair');
  for (const side of ['right', 'left']) { const [cx, cy] = SF.cheek(s, f, side); s.rect(cx, cy + 5, 4, 3, 'hair'); s.speckle(cx, cy + 4, 4, 4, 'hair_d', 0.3); }
  // shirt: red and white stripes, open collar
  s.fill(SF.BODY, 'white', 'shirt_d', 0.08);
  for (let r = 1; r < 11; r += 2) s.band(SF.BODY, r, 1, 'red_stripe', 'red_stripe_d', 0.15);
  const [bx, by] = s.faces(SF.BODY).front;
  s.rect(bx + 3, by, 2, 2, 'skin'); s.px(bx + 3, by + 2, 'skin_d');
  s.band(SF.BODY, 11, 1, 'canvas', 'canvas_d', 0.3);
  for (const a of SF.ARMS) {
    s.fill(a, 'skin'); s.rect(...s.faces(a).top, 'white');
    s.band(a, 0, 6, 'white', 'shirt_d', 0.08); s.band(a, 1, 1, 'red_stripe'); s.band(a, 3, 1, 'red_stripe'); s.band(a, 5, 1, 'shirt_d');
  }
  // slops: wide canvas trousers to mid-calf; the trousers layer flares them at the hem; shoes
  for (const l of SF.LEGS) {
    s.fill(l, 'canvas', 'canvas_d', 0.07); s.band(l, 8, 3, 'skin', 'skin_d', 0.08); s.band(l, 11, 1, 'shoe');
    s.rect(...s.faces(l).bottom, 'shoe_d');
    s.column(s.faces(l).front, 2, 1, 6, 'canvas_d');
  }
  for (const p of SF.PANTS) { s.band(p, 4, 4, 'canvas', 'canvas_d', 0.07); s.band(p, 7, 1, 'canvas_d'); }
  // knitted cap regions: ribs are alternating columns
  const knit = (r, rib) => { s.region(r, 'cap', null, 0); for (let x = r[0]; x < r[0] + r[2]; x += rib) s.rect(x, r[1], 1, r[3], 'cap_d'); };
  knit(R.cap_brim, 2); s.rect(R.cap_brim[0], R.cap_brim[1], 8, 1, 'cap_l');
  knit(R.cap_crown, 2); s.region(R.cap_top, 'cap', 'cap_d', 0.1); s.rect(R.cap_top[0] + 3, R.cap_top[1] + 3, 2, 2, 'cap_d');
  s.region(R.cap_peak, 'cap_d', 'cap', 0.3);
  s.region(R.slops, 'canvas_l', 'canvas', 0.2); s.rect(R.slops[0], R.slops[1] + 2, 8, 1, 'canvas_d');
  s.patches(SF.SAILOR_PATCHES);
  return s;
};

// --- navy -------------------------------------------------------------------------------------------------------
SF.navyCoat = function (s, trim, waist, waist_d) {
  s.fill(SF.BODY, waist, waist_d, 0.12);
  const b = s.faces(SF.BODY), [bx, by] = b.front;
  for (let r = 1; r < 9; r += 2) s.px(bx + 4, by + r, 'gold');
  s.band(SF.BODY, 9, 3, waist, waist_d, 0.2);
  // coat on the base body sides and back too (the jacket layer adds the open front edges)
  s.rect(...b.right, 'navy'); s.rect(...b.left, 'navy'); s.rect(...b.back, 'navy'); s.rect(...b.top, 'navy');
  for (const k of ['right', 'left', 'back']) s.speckle(...b[k], 'navy_d', 0.15);
  s.fill(SF.JACKET, 'navy', 'navy_d', 0.15);
  const j = s.faces(SF.JACKET), [jx, jy] = j.front;
  s.rect(...j.bottom, null); s.rect(...j.top, null);
  s.rect(jx + 2, jy, 4, 12, null);
  for (let r = 0; r < 12; r++) { s.px(jx + 1, jy + r, r < 6 ? trim : 'navy_l'); }
  for (let r = 0; r < 12; r++) { s.px(jx + 6, jy + r, r < 6 ? trim : 'navy_l'); }
  for (const r of [1, 3, 5]) { s.px(jx, jy + r, 'gold'); s.px(jx + 7, jy + r, 'gold'); }
  for (const a of SF.ARMS) { s.fill(a, 'navy', 'navy_d', 0.12); s.band(a, 0, 1, 'navy_l'); }
  SF.hands(s, 'pale', 'pale_d');
  for (const l of SF.LEGS) { s.fill(l, 'white', 'belt_shade', 0.1); s.rect(...s.faces(l).top, 'white'); }
};

// Navy soldier: blue coat with red facings over a white waistcoat, white cross belts with a brass plate (cube),
// red cuffs and turnbacks (cubes), white breeches, black gaiters and shoes, powdered queue, black tricorn (cubes)
// edged in white with a black cockade.
SF.NAVY_SOLDIER_PATCHES = ['navy', 'navy_d', 'facing', 'facing_d', 'belt_white', 'belt_shade', 'brass', 'brass_d',
  'shoe', 'shoe_d', 'hat', 'hat_d', 'white', 'black', 'grey', 'grey_d', 'steel'];
SF.REGIONS.navy_soldier = {
  brim_out: [0, 0, 8, 4], brim_in: [0, 4, 8, 4], crown: [24, 0, 8, 3], crown_top: [32, 0, 8, 8],
  tail_back: [56, 32, 4, 7], tail_side: [60, 32, 4, 7], cuff: [36, 16, 8, 3], collar: [12, 16, 8, 2],
  gaiter: [24, 3, 8, 3]
};
SF.navy_soldier = function () {
  const s = new SF.Sheet('navy_soldier'), R = SF.REGIONS.navy_soldier;
  const f = SF.head(s, {skin: 'pale', skin_d: 'pale_d', skin_l: 'skin_l', hair: 'grey', hair_d: 'grey_d', brow: 'grey_d', hairRows: 2, backRows: 6});
  const [bkx, bky] = f.back; s.rect(bkx + 3, bky + 5, 2, 3, 'black');
  for (const side of ['right', 'left']) { const r = f[side]; s.px(r[0] + (side === 'right' ? 1 : 2), r[1] + 3, 'grey_l'); s.px(r[0] + (side === 'right' ? 1 : 2), r[1] + 4, 'grey'); }
  SF.navyCoat(s, 'facing', 'buff', 'buff_d');
  // cross belts on the jacket layer front and back (over the waistcoat gap, too)
  for (const k of ['front', 'back']) {
    const [x, y] = s.faces(SF.JACKET)[k];
    for (let i = 0; i < 8; i++) { s.px(x + i, y + 2 + i, 'belt_shade'); s.px(x + 7 - i, y + 2 + i, 'belt_shade'); }
    for (let i = 0; i < 8; i++) { s.px(x + i, y + 1 + i, 'belt_white'); s.px(x + 7 - i, y + 1 + i, 'belt_white'); }
  }
  for (const k of ['right', 'left']) { const r = s.faces(SF.JACKET)[k]; s.px(r[0] + 1, r[1] + 9, 'belt_white'); s.px(r[0] + 2, r[1] + 9, 'belt_white'); }
  // gaiters: black, buttoned on the outside, over the trousers layer; shoes on the legs
  for (const l of SF.LEGS) { s.band(l, 10, 2, 'shoe', 'shoe_d', 0.2); s.rect(...s.faces(l).bottom, 'shoe_d'); }
  for (const p of SF.PANTS) { s.band(p, 7, 4, 'shoe', 'shoe_d', 0.15); s.band(p, 7, 1, 'shoe_d'); s.rect(...s.faces(p).bottom, null); s.rect(...s.faces(p).top, null); }
  s.column(s.faces(SF.RPANTS).right, 1, 8, 3, 'steel'); s.column(s.faces(SF.LPANTS).left, 2, 8, 3, 'steel');
  // tricorn regions
  s.region(R.brim_out, 'hat', 'hat_d', 0.2, 'belt_white'); s.region(R.brim_in, 'hat_d', 'hat', 0.2, 'belt_white');
  s.region(R.crown, 'hat', 'hat_d', 0.2); s.region(R.crown_top, 'hat', 'hat_d', 0.25);
  s.region(R.tail_back, 'navy', 'navy_d', 0.15); s.rect(R.tail_back[0] + 3, R.tail_back[1], 1, 7, 'facing');
  s.region(R.tail_side, 'navy', 'navy_d', 0.15); s.rect(R.tail_side[0], R.tail_side[1], 1, 7, 'facing');
  s.region(R.cuff, 'facing', 'facing_d', 0.15, 'facing_d'); s.px(R.cuff[0] + 1, R.cuff[1] + 1, 'white'); s.px(R.cuff[0] + 5, R.cuff[1] + 1, 'white');
  s.region(R.collar, 'facing', 'facing_d', 0.15);
  s.region(R.gaiter, 'shoe', 'shoe_d', 0.2);
  s.patches(SF.NAVY_SOLDIER_PATCHES);
  return s;
};

// Navy officer: the navy coat with gold lace and buttons, gold epaulettes with fringe (cubes on the arms), blue cuffs
// with gold rings (cubes), a crimson waist sash with tasselled ends (cubes), white breeches, tall black boots with
// turned-down tops (cubes), powdered hair, a black bicorne athwart (cubes) edged in gold with a gold loop.
SF.NAVY_OFFICER_PATCHES = ['navy', 'navy_d', 'gold', 'gold_d', 'gold_l', 'crimson', 'crimson_d', 'crimson_l', 'hat',
  'hat_d', 'boot', 'boot_d', 'boot_l', 'white', 'black', 'belt_shade', 'cockade'];
SF.REGIONS.navy_officer = {
  flap: [0, 0, 8, 5], flap_in: [0, 5, 8, 3], crown: [24, 0, 8, 3], crown_top: [32, 0, 8, 8],
  fringe: [36, 16, 8, 2], epaulette: [12, 16, 8, 4], tail_back: [56, 32, 4, 8], tail_side: [60, 32, 4, 8],
  cuff: [24, 3, 8, 3], sash: [56, 40, 8, 2], boot_top: [56, 42, 8, 2]
};
SF.navy_officer = function () {
  const s = new SF.Sheet('navy_officer'), R = SF.REGIONS.navy_officer;
  const f = SF.head(s, {skin: 'skin_l', skin_d: 'skin', skin_l: 'skin_l', hair: 'grey_l', hair_d: 'grey', brow: 'grey_d', hairRows: 2, backRows: 6});
  const [bkx, bky] = f.back; s.rect(bkx + 3, bky + 5, 2, 3, 'black');
  const [fx, fy] = f.front; s.px(fx + 2, fy + 6, 'skin'); s.px(fx + 5, fy + 6, 'skin');
  for (const side of ['right', 'left']) { const r = f[side]; s.px(r[0] + (side === 'right' ? 1 : 2), r[1] + 3, 'white'); s.px(r[0] + (side === 'right' ? 1 : 2), r[1] + 4, 'grey_l'); }
  SF.navyCoat(s, 'gold', 'white', 'belt_shade');
  const j = s.faces(SF.JACKET);
  for (const k of ['right', 'left']) { const r = j[k]; s.rect(r[0], r[1] + 11, r[2], 1, 'gold_d'); }
  s.rect(j.back[0], j.back[1] + 11, 8, 1, 'gold_d');
  for (const r of [7, 9, 11]) { s.px(j.front[0], j.front[1] + r, 'gold'); s.px(j.front[0] + 7, j.front[1] + r, 'gold'); }
  for (const a of SF.ARMS) { const fr = s.faces(a); s.rect(fr.front[0], fr.front[1] + 7, 4, 1, 'gold'); }
  for (const l of SF.LEGS) { s.band(l, 5, 7, 'boot', 'boot_d', 0.2); s.column(s.faces(l).front, 1, 6, 5, 'boot_l'); s.rect(...s.faces(l).bottom, 'boot_d'); }
  s.region(R.flap, 'hat', 'hat_d', 0.2, 'gold'); s.rect(R.flap[0], R.flap[1] + 1, 8, 1, 'gold_d');
  s.region(R.flap_in, 'hat_d', 'hat', 0.2, 'gold');
  s.region(R.crown, 'hat', 'hat_d', 0.2); s.region(R.crown_top, 'hat', 'hat_d', 0.25);
  s.region(R.fringe, 'gold', null, 0); for (let x = 0; x < 8; x += 2) s.rect(R.fringe[0] + x, R.fringe[1], 1, 2, 'gold_d');
  s.region(R.epaulette, 'gold', 'gold_d', 0.2, 'gold_l');
  s.region(R.tail_back, 'navy', 'navy_d', 0.15); s.rect(R.tail_back[0] + 3, R.tail_back[1], 1, 8, 'gold'); s.rect(R.tail_back[0], R.tail_back[1] + 7, 4, 1, 'gold');
  s.region(R.tail_side, 'navy', 'navy_d', 0.15); s.rect(R.tail_side[0], R.tail_side[1], 1, 8, 'gold'); s.rect(R.tail_side[0], R.tail_side[1] + 7, 4, 1, 'gold');
  s.region(R.cuff, 'navy', 'navy_d', 0.15, 'gold'); s.rect(R.cuff[0], R.cuff[1] + 2, 8, 1, 'gold'); s.px(R.cuff[0] + 3, R.cuff[1] + 1, 'gold_l');
  s.region(R.sash, 'crimson', 'crimson_d', 0.3); s.rect(R.sash[0], R.sash[1], 8, 1, 'crimson_l');
  s.region(R.boot_top, 'boot_l', 'boot', 0.3);
  s.patches(SF.NAVY_OFFICER_PATCHES);
  return s;
};

// --- pirate captain (ART6) --------------------------------------------------------------------------------------
// The named captain of the pirate island (BOS1): weathered, black hair going grey at the temples, a full black beard
// with two braids tied with gold beads (cubes), a scar through the left brow and cheek, a gold earring; a wide black
// hat with a gold edge, a red band, the brim cocked up on the left and a white plume (cubes on `hat`; the hat layer
// stays empty); a long charcoal coat to the knee edged in gold with brass buttons and wide crimson cuffs (jacket and
// sleeve layers plus cube tails, skirts, lapels and cuffs), a white jabot, a gold brocade waistcoat, a red sash with a
// knot on the left hip, a leather baldric over the right shoulder, dark breeches and tall bucket-top boots.
SF.PIRATE_CAPTAIN_PATCHES = ['cc', 'cc_d', 'cc_l', 'cc_ll', 'gold', 'gold_d', 'gold_l', 'sash', 'sash_d', 'sash_l',
  'belt', 'belt_d', 'boot', 'boot_d', 'boot_l', 'hat', 'hat_d', 'white', 'shirt_d', 'hair_black', 'black', 'crimson',
  'crimson_d', 'brass', 'brass_d', 'brocade', 'steel'];
SF.REGIONS.pirate_captain = {
  brim_top: [0, 0, 8, 8], brim_under: [56, 0, 8, 8], crown: [24, 0, 8, 3], band: [24, 3, 8, 2], plume: [24, 5, 8, 3],
  crown_top: [32, 0, 8, 8], lapel: [0, 16, 4, 4], jabot: [52, 16, 4, 4], cuff: [36, 16, 8, 4], boot_cuff: [12, 16, 8, 4],
  tail_back: [56, 32, 4, 12], tail_side: [60, 32, 4, 12], sash: [56, 44, 8, 2], baldric: [56, 46, 8, 2]
};
SF.pirate_captain = function () {
  const s = new SF.Sheet('pirate_captain'), R = SF.REGIONS.pirate_captain;
  const f = SF.head(s, {skin: 'tan', skin_d: 'tan_d', skin_l: 'tan_l', hair: 'hair_black', hair_d: 'black', eye: 'eye_brown', brow: 'black', hairRows: 2, backRows: 7});
  const [fx, fy] = f.front;
  // grey at the temples
  for (const side of ['right', 'left']) { const r = f[side], c = side === 'right' ? 3 : 4; s.px(r[0] + c, r[1] + 2, 'grey'); s.px(r[0] + c, r[1] + 3, 'grey_d'); }
  // full beard: moustache on row 5, beard from the cheeks down, the mouth inside it
  s.rect(fx, fy + 5, 8, 3, 'hair_black'); s.speckle(fx, fy + 5, 8, 3, 'black', 0.3);
  s.rect(fx + 3, fy + 4, 2, 1, 'tan_l'); s.rect(fx + 1, fy + 5, 2, 1, 'black'); s.rect(fx + 5, fy + 5, 2, 1, 'black');
  s.rect(fx + 3, fy + 5, 2, 1, 'tan_d'); s.rect(fx + 3, fy + 6, 2, 1, 'mouth');
  for (const side of ['right', 'left']) { const [cx, cy] = SF.cheek(s, f, side); s.rect(cx, cy + 5, 4, 3, 'hair_black'); s.speckle(cx, cy + 4, 4, 1, 'hair_black', 0.6); }
  // scar through the left brow, past the eye, onto the cheek
  s.px(fx + 6, fy + 2, 'scar'); s.px(fx + 6, fy + 3, 'scar'); s.px(fx + 7, fy + 4, 'scar'); s.px(fx + 7, fy + 5, 'scar');
  // shirt, brocade waistcoat, breeches
  s.fill(SF.BODY, 'white', 'shirt_d', 0.12);
  const b = s.faces(SF.BODY), [bx, by] = b.front;
  s.rect(bx + 2, by + 3, 4, 6, 'brocade'); s.speckle(bx + 2, by + 3, 4, 6, 'brocade_d', 0.3); s.speckle(bx + 2, by + 3, 4, 6, 'brocade_l', 0.15);
  for (const r of [4, 6, 8]) s.px(bx + 4, by + r, 'gold_l');
  s.band(SF.BODY, 9, 3, 'belt_d', 'black', 0.2);
  // coat on the jacket layer: open front edged in gold, brass buttons, a vent at the back
  s.fill(SF.JACKET, 'cc', 'cc_d', 0.12); for (const r of Object.values(s.faces(SF.JACKET))) s.speckle(...r, 'cc_l', 0.05);
  const j = s.faces(SF.JACKET), [jx, jy] = j.front;
  s.rect(...j.bottom, null); s.rect(...j.top, null);
  s.rect(jx + 2, jy, 4, 12, null);
  for (let r = 0; r < 12; r++) { s.px(jx + 1, jy + r, 'gold_d'); s.px(jx + 6, jy + r, 'gold_d'); }
  for (const r of [2, 4, 6, 8, 10]) { s.px(jx, jy + r, 'brass'); s.px(jx + 7, jy + r, 'brass'); }
  for (const k of ['right', 'left', 'back']) { const r = j[k]; s.rect(r[0], r[1] + 11, r[2], 1, 'gold_d'); }
  s.column(j.back, 3, 5, 7, 'cc_d'); s.column(j.back, 4, 5, 7, 'cc_d');
  s.px(j.back[0] + 2, j.back[1] + 5, 'brass'); s.px(j.back[0] + 5, j.back[1] + 5, 'brass');
  // arms: shirt under the coat sleeves, hands; sleeves end where the cuff cubes sit
  for (const a of SF.ARMS) s.fill(a, 'white', 'shirt_d', 0.1);
  SF.hands(s, 'tan', 'tan_d');
  for (const sl of SF.SLEEVES) { s.fill(sl, 'cc', 'cc_d', 0.15); s.band(sl, 9, 3, null); s.rect(...s.faces(sl).bottom, null); s.band(sl, 0, 1, 'cc_l'); }
  // legs: dark breeches, tall boots from row 4
  for (const l of SF.LEGS) {
    s.fill(l, 'belt_d', 'black', 0.2); s.band(l, 4, 8, 'boot', 'boot_d', 0.25); s.band(l, 11, 1, 'boot_d');
    s.rect(...s.faces(l).bottom, 'boot_d'); s.column(s.faces(l).front, 1, 7, 4, 'boot_l');
  }
  // hat regions: black felt, a gold edge on the brim, a red band, a white plume with grey barbs
  s.region(R.brim_top, 'hat', 'hat_d', 0.2); s.rect(R.brim_top[0], R.brim_top[1], 8, 1, 'gold'); s.rect(R.brim_top[0], R.brim_top[1] + 7, 8, 1, 'gold');
  s.rect(R.brim_top[0], R.brim_top[1], 1, 8, 'gold'); s.rect(R.brim_top[0] + 7, R.brim_top[1], 1, 8, 'gold');
  s.region(R.brim_under, 'hat_d', 'hat', 0.2);
  s.region(R.crown, 'hat', 'hat_d', 0.2); s.region(R.crown_top, 'hat', 'hat_d', 0.25); s.rect(R.crown_top[0] + 2, R.crown_top[1] + 3, 4, 2, 'hat_d');
  s.region(R.band, 'sash', 'sash_d', 0.25, 'sash_l');
  s.region(R.plume, 'white', 'shirt_d', 0.2); for (let x = R.plume[0]; x < R.plume[0] + 8; x += 2) s.px(x, R.plume[1] + 2, 'shirt_d');
  // coat regions
  s.region(R.tail_back, 'cc', 'cc_d', 0.18); s.rect(R.tail_back[0], R.tail_back[1] + 11, 4, 1, 'gold_d'); s.rect(R.tail_back[0] + 3, R.tail_back[1], 1, 12, 'gold_d');
  s.px(R.tail_back[0] + 1, R.tail_back[1] + 1, 'brass');
  s.region(R.tail_side, 'cc', 'cc_d', 0.18); s.rect(R.tail_side[0], R.tail_side[1] + 11, 4, 1, 'gold_d'); s.rect(R.tail_side[0], R.tail_side[1], 1, 12, 'gold_d');
  s.region(R.cuff, 'crimson', 'crimson_d', 0.2, 'gold'); s.rect(R.cuff[0], R.cuff[1] + 3, 8, 1, 'gold_d');
  for (const x of [1, 3, 5, 7]) s.px(R.cuff[0] + x, R.cuff[1] + 2, 'brass');
  s.region(R.boot_cuff, 'boot_l', 'boot', 0.25); s.rect(R.boot_cuff[0], R.boot_cuff[1] + 3, 8, 1, 'boot');
  s.region(R.lapel, 'cc_l', 'cc', 0.1); s.rect(R.lapel[0], R.lapel[1], 1, 4, 'gold');
  s.region(R.jabot, 'white', 'shirt_d', 0.2); s.rect(R.jabot[0], R.jabot[1] + 1, 4, 1, 'shirt_d'); s.rect(R.jabot[0], R.jabot[1] + 3, 4, 1, 'shirt_d');
  s.region(R.sash, 'sash', 'sash_d', 0.3); s.rect(R.sash[0], R.sash[1], 8, 1, 'sash_l');
  s.region(R.baldric, 'belt', 'belt_d', 0.3); s.rect(R.baldric[0], R.baldric[1], 8, 1, 'belt_d');
  s.patches(SF.PIRATE_CAPTAIN_PATCHES);
  return s;
};

// --- harbor master (PRT1a) ----------------------------------------------------------------------------------------
// A texture variant on the sailor's model (no geometry of its own, SF.VARIANTS): an older man, grey hair and grey
// side-whiskers, a dark navy peaked cap with a gold band (the sailor's cap cubes), a bottle-green frock coat (jacket,
// sleeve and the upper trousers layer as its skirts; open front over a buff waistcoat, brass buttons), a white cravat
// (the neckerchief cubes), dark trousers with turn-ups (the slops cubes) and black shoes with brass buckles. The patch
// list keeps the sailor's order: the sailor's cubes read their colours by position.
SF.HARBOR_MASTER_PATCHES = ['white', 'shirt_d', 'hm_trouser', 'hm_trouser_d', 'hm_trouser', 'hm_coat_d', 'brass', 'shoe',
  'shoe_d', 'brass', 'brass_d', 'hm_cap', 'hm_cap_d', 'pale', 'pale_d', 'hm_coat_l', 'hm_coat_d'];
SF.harbor_master = function () {
  const s = new SF.Sheet('harbor_master'), R = SF.REGIONS.sailor;
  const f = SF.head(s, {skin: 'pale', skin_d: 'pale_d', skin_l: 'skin_l', hair: 'grey', hair_d: 'grey_d', brow: 'grey_d', hairRows: 2, backRows: 6});
  const [fx, fy] = f.front;
  s.rect(fx + 2, fy + 6, 4, 1, 'grey'); s.px(fx + 1, fy + 6, 'grey_d'); s.px(fx + 6, fy + 6, 'grey_d');   // moustache
  s.rect(fx + 3, fy + 7, 2, 1, 'mouth');
  s.rect(fx, fy + 4, 1, 4, 'grey'); s.rect(fx + 7, fy + 4, 1, 4, 'grey');                                     // whiskers
  for (const side of ['right', 'left']) { const [cx, cy] = SF.cheek(s, f, side); s.rect(cx, cy + 3, 4, 5, 'grey'); s.speckle(cx, cy + 3, 4, 5, 'grey_d', 0.3); }
  // a buff waistcoat over a white shirt; the coat's sides and back on the base layer
  s.fill(SF.BODY, 'buff', 'buff_d', 0.12);
  const b = s.faces(SF.BODY), [bx, by] = b.front;
  s.rect(bx + 2, by, 4, 2, 'white'); s.px(bx + 3, by + 2, 'white'); s.px(bx + 4, by + 2, 'white');
  for (let r = 3; r < 10; r += 2) s.px(bx + 4, by + r, 'brass');
  s.rect(...b.right, 'hm_coat'); s.rect(...b.left, 'hm_coat'); s.rect(...b.back, 'hm_coat'); s.rect(...b.top, 'hm_coat');
  for (const k of ['right', 'left', 'back']) s.speckle(...b[k], 'hm_coat_d', 0.12);
  // the frock coat on the jacket layer: open front with lapels and brass buttons, a back seam and two back buttons
  s.fill(SF.JACKET, 'hm_coat', 'hm_coat_d', 0.12);
  const j = s.faces(SF.JACKET), [jx, jy] = j.front;
  s.rect(...j.bottom, null); s.rect(...j.top, null);
  s.rect(jx + 2, jy, 4, 12, null);
  for (let r = 0; r < 12; r++) { s.px(jx + 1, jy + r, r < 4 ? 'hm_coat_l' : 'hm_coat'); s.px(jx + 6, jy + r, r < 4 ? 'hm_coat_l' : 'hm_coat'); }
  for (const r of [2, 5, 8]) { s.px(jx, jy + r, 'brass'); s.px(jx + 7, jy + r, 'brass'); }
  s.column(j.back, 3, 7, 5, 'hm_coat_d'); s.column(j.back, 4, 7, 5, 'hm_coat_d');
  s.px(j.back[0] + 2, j.back[1] + 7, 'brass'); s.px(j.back[0] + 5, j.back[1] + 7, 'brass');
  // sleeves: coat to the wrist with turned-back cuffs, hands bare
  for (const a of SF.ARMS) { s.fill(a, 'hm_coat', 'hm_coat_d', 0.12); s.band(a, 8, 2, 'hm_coat_l'); s.band(a, 0, 1, 'hm_coat_l'); }
  SF.hands(s, 'pale', 'pale_d');
  for (const sl of SF.SLEEVES) {
    s.fill(sl, 'hm_coat', 'hm_coat_d', 0.12); s.band(sl, 8, 2, 'hm_coat_l'); s.band(sl, 10, 2, null);
    s.rect(...s.faces(sl).bottom, null); s.px(s.faces(sl).front[0] + 1, s.faces(sl).front[1] + 8, 'brass');
  }
  // dark trousers to the shoes; the coat's skirts on the upper trousers layer
  for (const l of SF.LEGS) {
    s.fill(l, 'hm_trouser', 'hm_trouser_d', 0.1); s.band(l, 11, 1, 'shoe');
    s.rect(...s.faces(l).bottom, 'shoe_d'); s.column(s.faces(l).front, 2, 0, 9, 'hm_trouser_d');
  }
  for (const p of SF.PANTS) { s.band(p, 0, 4, 'hm_coat', 'hm_coat_d', 0.12); s.band(p, 3, 1, 'hm_coat_d'); }
  s.rect(...s.faces(SF.RPANTS).left, null); s.rect(...s.faces(SF.LPANTS).right, null);
  // the peaked cap: a black band edged in gold under a navy crown
  s.region(R.cap_brim, 'hm_cap_d', 'black', 0.2); s.rect(R.cap_brim[0], R.cap_brim[1] + 1, 8, 1, 'gold');
  s.rect(R.cap_brim[0] + 3, R.cap_brim[1], 2, 1, 'gold_l');
  s.region(R.cap_crown, 'hm_cap', 'hm_cap_d', 0.15); s.rect(R.cap_crown[0], R.cap_crown[1] + 2, 8, 1, 'hm_cap_d');
  s.region(R.cap_top, 'hm_cap', 'hm_cap_d', 0.12); s.rect(R.cap_top[0] + 3, R.cap_top[1] + 3, 2, 2, 'hm_cap_d');
  s.region(R.cap_peak, 'hm_cap_d', 'hm_cap', 0.3);
  s.region(R.slops, 'hm_trouser', 'hm_trouser_d', 0.2); s.rect(R.slops[0], R.slops[1] + 2, 8, 1, 'hm_trouser_d');
  s.patches(SF.HARBOR_MASTER_PATCHES);
  return s;
};

// --- villagers (LIFE1) ------------------------------------------------------------------------------------------
// The people of the seafarer villages: texture variants on the sailor's model (SF.VARIANTS), one per role, each an
// outfit of three layers like the apparel items' wearer: a hat (the cap's cubes; 'none' leaves them transparent), a
// coat (the jacket and sleeve layers or the base over the shirt), the clothing under it (shirt, breeches or skirt,
// shoes). The names are mob.village.VillagerOutfit's. The detail cubes of the sailor's model take their colours from
// the patch list: neckerchief (0, 1), the rope belt (3, 5, 6), shoes (7, 8), buckles (9, 10), the cap fold (11, 12),
// skin (13, 14), the shirt cuffs (15, 16); a null patch hides its cubes.
Object.assign(SF.C, {
  felt_d: [70, 52, 38], felt: [96, 72, 52], felt_l: [120, 92, 66],
  linen_d: [196, 186, 160], linen: [222, 214, 190],
  wc_brown_d: [82, 54, 34], wc_brown: [112, 76, 46], wc_brown_l: [138, 98, 62],
  stocking_d: [150, 150, 146], stocking: [184, 184, 178],
  scarf_d: [52, 74, 128], scarf: [78, 104, 160], scarf_l: [210, 214, 222],
  shawl_d: [128, 70, 40], shawl: [164, 96, 52], shawl_l: [190, 126, 74],
  skirt_d: [40, 58, 96], skirt: [58, 80, 126],
  apron_d: [200, 196, 184], apron: [234, 230, 218],
  auburn_d: [96, 42, 24], auburn: [134, 64, 34],
  knit_d: [62, 84, 64], knit: [86, 112, 86], knit_l: [110, 138, 108],
  smock_d: [168, 156, 124], smock: [198, 186, 152],
  bandana_g_d: [92, 94, 98], bandana_g: [128, 130, 134],
  leather_d: [74, 46, 28], leather: [108, 70, 42], leather_l: [140, 96, 60],
  workshirt_d: [80, 98, 118], workshirt: [104, 124, 146],
  saw: [214, 190, 140], ginger_d: [124, 58, 24], ginger: [168, 86, 36],
  vest_red_d: [112, 26, 30], vest_red: [148, 40, 42], vest_red_l: [178, 66, 62],
  lamp_d: [56, 58, 64], lamp: [80, 84, 92], lamp_l: [106, 110, 118],
  straw_d: [178, 146, 72], straw: [216, 186, 104], straw_l: [236, 212, 140],
  green_d: [44, 86, 54], green: [62, 112, 70], green_l: [92, 140, 96]
});

// the shared body of a villager: face, shirt or dress, legs; roles paint their layers over it
SF.villagerBase = function (s, o) {
  if (s.lookBase) o = Object.assign({}, o, s.lookBase); // LIFE4: a look's face (beard, hair length) over the role's
  const f = SF.head(s, {skin: o.skin, skin_d: o.skin_d, skin_l: o.skin_l || o.skin, hair: o.hair, hair_d: o.hair_d,
    hairRows: o.hairRows || 2, backRows: o.backRows || 5, brow: o.brow, eye: o.eye});
  const [fx, fy] = f.front;
  if (o.woman) {
    // long hair down the back and over the ears, a softer mouth
    const len = o.shortHair ? 6 : 8; // LIFE4: hair cut to the jaw
    const bk = f.back; s.rect(bk[0], bk[1], bk[2], len, o.hair); s.speckle(bk[0], bk[1], bk[2], len, o.hair_d, 0.3);
    for (const side of ['right', 'left']) { const r = f[side], back = side === 'right' ? 0 : 4; s.rect(r[0] + back, r[1] + 2, 4, len - 2, o.hair); s.speckle(r[0] + back, r[1] + 2, 4, len - 2, o.hair_d, 0.3); }
    s.px(fx, fy + 2, o.hair); s.px(fx + 7, fy + 2, o.hair); s.px(fx, fy + 3, o.hair_d); s.px(fx + 7, fy + 3, o.hair_d);
    s.rect(fx + 3, fy + 6, 2, 1, 'mouth'); s.px(fx + 1, fy + 5, o.skin_l || o.skin); s.px(fx + 6, fy + 5, o.skin_l || o.skin);
  } else if (o.beard) {
    s.rect(fx + 1, fy + 6, 6, 2, o.beard); s.speckle(fx + 1, fy + 6, 6, 2, o.hair_d, 0.35); s.px(fx, fy + 6, o.beard); s.px(fx + 7, fy + 6, o.beard);
    s.rect(fx + 3, fy + 6, 2, 1, 'mouth'); s.px(fx + 2, fy + 5, o.beard); s.px(fx + 5, fy + 5, o.beard);
    for (const side of ['right', 'left']) { const [cx, cy] = SF.cheek(s, f, side); s.rect(cx, cy + 5, 4, 3, o.beard); s.speckle(cx, cy + 4, 4, 4, o.hair_d, 0.3); }
  } else if (o.moustache) {
    s.rect(fx + 2, fy + 6, 4, 1, o.moustache); s.rect(fx + 3, fy + 7, 2, 1, 'mouth');
  } else {
    s.speckle(fx + 1, fy + 6, 6, 2, o.skin_d, 0.3); s.rect(fx + 3, fy + 6, 2, 1, 'mouth');
  }
  // the shirt (or the dress's bodice)
  s.fill(SF.BODY, o.shirt, o.shirt_d, 0.1);
  const [bx, by] = s.faces(SF.BODY).front;
  if (!o.highNeck) { s.rect(bx + 3, by, 2, 2, o.skin); s.px(bx + 3, by + 2, o.skin_d); }
  for (const a of SF.ARMS) {
    s.fill(a, o.shirt, o.shirt_d, 0.1);
    if (o.rolled) { s.band(a, o.rolled, 12 - o.rolled, o.skin, o.skin_d, 0.06); s.band(a, o.rolled - 1, 1, o.shirt_d); }
  }
  SF.hands(s, o.skin, o.skin_d);
  // legs: breeches with stockings, trousers, or a skirt to the ankle
  for (const l of SF.LEGS) {
    s.fill(l, o.legs, o.legs_d, 0.12);
    if (o.stockings) s.band(l, 7, 4, o.stockings, o.stockings_d, 0.1);
    s.band(l, 11, 1, 'shoe'); s.rect(...s.faces(l).bottom, 'shoe_d');
    if (!o.skirt) s.column(s.faces(l).front, 2, 1, 6, o.legs_d);
  }
  if (o.skirt) {
    // the skirt flares on the trousers layer, its hem a darker band; the body's lower rows are the waist
    for (const p of SF.PANTS) { s.band(p, 0, 11, o.legs, o.legs_d, 0.12); s.band(p, 10, 1, o.legs_d); s.rect(...s.faces(p).bottom, null); s.rect(...s.faces(p).top, null); }
    s.band(SF.BODY, 10, 2, o.legs, o.legs_d, 0.12);
  }
  return f;
};

// hats: the cap's cubes (brim, crown, top, fold); null leaves them transparent
SF.villagerHat = function (s, hat) {
  const R = SF.REGIONS.sailor;
  const paint = (c, cd, cl, top) => {
    s.region(R.cap_brim, cd, c, 0.25); s.rect(R.cap_brim[0], R.cap_brim[1], 8, 1, cl);
    s.region(R.cap_crown, c, cd, 0.15); s.region(R.cap_top, top || c, cd, 0.12); s.region(R.cap_peak, cd, c, 0.3);
  };
  switch (hat) {
    case 'none':
      for (const r of [R.cap_brim, R.cap_crown, R.cap_top, R.cap_peak]) s.rect(...r, null);
      return [null, null];
    case 'felt_cap':
      paint('felt', 'felt_d', 'felt_l'); s.rect(R.cap_brim[0], R.cap_brim[1] + 1, 8, 1, 'felt_d'); return ['felt', 'felt_d'];
    case 'head_scarf':
      paint('scarf', 'scarf_d', 'scarf_l');
      for (const r of [R.cap_brim, R.cap_crown, R.cap_top]) for (let y = r[1]; y < r[1] + r[3]; y++) for (let x = r[0]; x < r[0] + r[2]; x++) if ((x + y) % 3 === 0) s.px(x, y, 'scarf_l');
      return ['scarf', 'scarf_d'];
    case 'knitted_cap': {
      paint('knit', 'knit_d', 'knit_l');
      for (const r of [R.cap_brim, R.cap_crown]) for (let x = r[0]; x < r[0] + r[2]; x += 2) s.rect(x, r[1], 1, r[3], 'knit_d');
      return ['knit', 'knit_d'];
    }
    case 'grey_bandana':
      paint('bandana_g', 'bandana_g_d', 'bandana_g'); s.rect(R.cap_brim[0], R.cap_brim[1] + 2, 8, 1, 'bandana_g_d'); return ['bandana_g', 'bandana_g_d'];
    case 'leather_cap':
      paint('leather', 'leather_d', 'leather_l'); s.px(R.cap_crown[0] + 3, R.cap_crown[1] + 1, 'brass'); return ['leather', 'leather_d'];
    case 'peaked_cap':
      paint('lamp', 'lamp_d', 'lamp_l'); s.rect(R.cap_brim[0], R.cap_brim[1] + 1, 8, 1, 'black');
      s.rect(R.cap_crown[0] + 3, R.cap_crown[1] + 1, 2, 1, 'brass'); return ['lamp', 'lamp_d'];
    case 'straw_hat':
      paint('straw', 'straw_d', 'straw_l');
      for (const r of [R.cap_brim, R.cap_crown, R.cap_top]) s.speckle(...r, 'straw_d', 0.2);
      s.rect(R.cap_crown[0], R.cap_crown[1] + 2, 8, 1, 'green'); return ['straw', 'straw_d'];
    // LIFE4
    case 'flat_cap':
      paint('flatcap', 'flatcap_d', 'flatcap_l'); s.rect(R.cap_crown[0], R.cap_crown[1] + 2, 8, 1, 'flatcap_d'); return ['flatcap', 'flatcap_d'];
    case 'linen_cap':
      paint('apron', 'apron_d', 'white'); s.rect(R.cap_brim[0], R.cap_brim[1] + 2, 8, 1, 'apron_d'); return ['apron', 'apron_d'];
    case 'tarred_hat':
      paint('hat', 'hat_d', 'hat_l'); s.rect(R.cap_crown[0], R.cap_crown[1] + 2, 8, 1, 'hat_l'); return ['hat', 'hat_d'];
    case 'sou_wester':
      paint('oilskin', 'oilskin_d', 'oilskin_l'); s.rect(R.cap_brim[0], R.cap_brim[1] + 2, 8, 1, 'oilskin_d'); return ['oilskin', 'oilskin_d'];
    case 'small_cap':
      paint('bandana', 'bandana_d', 'bandana_l'); s.rect(R.cap_top[0] + 3, R.cap_top[1] + 3, 2, 2, 'bandana_l'); return ['bandana', 'bandana_d'];
    case 'hair_ribbon':
      // no cap: the cap's cubes stay transparent, the ribbon is painted on the head (SF.VILLAGER_EXTRA.serving_maid)
      for (const r of [R.cap_brim, R.cap_crown, R.cap_top, R.cap_peak]) s.rect(...r, null);
      return [null, null];
    default: throw new Error('hat ' + hat);
  }
};

// an apron over the front of the body and legs (base layer), with a string at the waist
SF.apron = function (s, c, cd, rows) {
  const [bx, by] = s.faces(SF.BODY).front;
  s.rect(bx + 1, by + (rows.bodyFrom || 4), 6, 12 - (rows.bodyFrom || 4), c); s.speckle(bx + 1, by + (rows.bodyFrom || 4), 6, 12 - (rows.bodyFrom || 4), cd, 0.1);
  if (rows.bib) { s.rect(bx + 2, by + 1, 4, 3, c); s.px(bx + 1, by, cd); s.px(bx + 6, by, cd); }
  for (const l of SF.LEGS) { const fr = s.faces(l).front; s.rect(fr[0], fr[1], fr[2], rows.legRows || 8, c); s.speckle(fr[0], fr[1], fr[2], rows.legRows || 8, cd, 0.1); }
};

SF.villagerSheet = function (role, look) {
  // LIFE4: look 0 is LIFE1's sheet (same seed, same pixels); looks 1 and 2 have their own seed and SF.villagerLook
  const s = new SF.Sheet(look ? SF.villagerTexture(role, look) : 'villager_' + role), R = SF.REGIONS.sailor;
  if (look) SF.villagerLook(s, role, look);
  let patches;
  if (SF.VILLAGER_EXTRA && SF.VILLAGER_EXTRA[role]) {
    patches = SF.VILLAGER_EXTRA[role](s, R);
  } else if (role === 'villager') {
    // felt cap, brown waistcoat over a linen shirt, brown breeches, grey stockings
    SF.villagerBase(s, {skin: 'skin', skin_d: 'skin_d', skin_l: 'skin_l', hair: 'hair', hair_d: 'hair_d', beard: 'hair',
      shirt: 'linen', shirt_d: 'linen_d', rolled: 0, legs: 'wc_brown', legs_d: 'wc_brown_d', stockings: 'stocking', stockings_d: 'stocking_d'});
    const [hat, hat_d] = SF.villagerHat(s, 'felt_cap');
    const b = s.faces(SF.BODY), [bx, by] = b.front;
    for (const k of ['front', 'right', 'left', 'back']) { const r = b[k]; s.rect(r[0], r[1] + 2, r[2], 8, 'wc_brown'); s.speckle(r[0], r[1] + 2, r[2], 8, 'wc_brown_d', 0.15); }
    s.rect(bx + 3, by + 2, 2, 8, 'linen'); for (const r of [3, 5, 7, 9]) s.px(bx + 2, by + r, 'brass');
    s.region(R.slops, 'stocking', 'stocking_d', 0.1); s.rect(R.slops[0], R.slops[1], 8, 1, 'wc_brown_d');
    patches = ['wc_brown_l', 'wc_brown', null, 'belt_d', null, 'belt', 'brass', 'shoe', 'shoe_d', 'brass', 'brass_d', hat, hat_d,
      'skin', 'skin_d', 'linen', 'linen_d'];
  } else if (role === 'fishwife') {
    // a checked head scarf, a knitted shawl round the shoulders, sleeves rolled, a blue skirt and a white apron
    SF.villagerBase(s, {woman: true, skin: 'pale', skin_d: 'pale_d', skin_l: 'skin_l', hair: 'auburn', hair_d: 'auburn_d', eye: 'eye_brown',
      shirt: 'linen', shirt_d: 'linen_d', rolled: 5, legs: 'skirt', legs_d: 'skirt_d', skirt: true, highNeck: true});
    const [hat, hat_d] = SF.villagerHat(s, 'head_scarf');
    // the shawl on the jacket layer: the shoulders and upper chest, knotted at the front
    const j = s.faces(SF.JACKET);
    for (const k of ['front', 'right', 'left', 'back']) { const r = j[k]; s.rect(r[0], r[1], r[2], 4, 'shawl'); s.speckle(r[0], r[1], r[2], 4, 'shawl_d', 0.25); s.rect(r[0], r[1] + 4, r[2], 1, 'shawl_d'); }
    s.rect(...j.top, 'shawl'); s.rect(j.back[0] + 2, j.back[1] + 5, 4, 2, 'shawl_d'); s.px(j.back[0] + 3, j.back[1] + 7, 'shawl_d');
    for (const sl of SF.SLEEVES) { s.band(sl, 0, 2, 'shawl', 'shawl_d', 0.2); s.rect(...s.faces(sl).top, 'shawl'); }
    SF.apron(s, 'apron', 'apron_d', {bodyFrom: 7, legRows: 10});
    s.region(R.slops, 'skirt', 'skirt_d', 0.15); s.rect(R.slops[0], R.slops[1] + 2, 8, 1, 'skirt_d');
    patches = ['shawl', 'shawl_d', null, 'apron_d', null, 'apron', 'apron', 'shoe', 'shoe_d', 'shoe_d', 'shoe', hat, hat_d,
      'pale', 'pale_d', 'linen', 'linen_d'];
  } else if (role === 'net_mender') {
    // an old hand: grey beard, a green knitted cap, an oatmeal smock with a rope belt, canvas trousers
    SF.villagerBase(s, {skin: 'tan', skin_d: 'tan_d', skin_l: 'tan_l', hair: 'grey', hair_d: 'grey_d', beard: 'grey', brow: 'grey_d',
      shirt: 'smock', shirt_d: 'smock_d', rolled: 7, legs: 'canvas', legs_d: 'canvas_d'});
    const [hat, hat_d] = SF.villagerHat(s, 'knitted_cap');
    const [bx, by] = s.faces(SF.BODY).front; s.rect(bx + 3, by, 2, 3, 'smock_d'); s.px(bx + 4, by + 1, 'tan');
    for (const r of [2, 6]) s.speckle(bx, by + r, 8, 1, 'smock_d', 0.5);
    s.region(R.slops, 'canvas_l', 'canvas', 0.2); s.rect(R.slops[0], R.slops[1] + 2, 8, 1, 'canvas_d');
    patches = ['smock_d', 'smock_d', null, 'canvas_d', null, 'tan', 'bone', 'shoe', 'shoe_d', 'steel', 'steel_d', hat, hat_d,
      'tan', 'tan_d', 'smock', 'smock_d'];
  } else if (role === 'dockhand') {
    // a grey bandana, shirt sleeves rolled to the shoulder, a red neckerchief, canvas slops, a sash belt
    SF.villagerBase(s, {skin: 'tan', skin_d: 'tan_d', skin_l: 'tan_l', hair: 'hair_black', hair_d: 'black', eye: 'eye_brown', brow: 'black',
      shirt: 'white', shirt_d: 'shirt_d', rolled: 3, legs: 'canvas', legs_d: 'canvas_d'});
    const [hat, hat_d] = SF.villagerHat(s, 'grey_bandana');
    const [bx, by] = s.faces(SF.BODY).front; s.speckle(bx, by + 2, 8, 9, 'canvas_d', 0.06);
    for (const p of SF.PANTS) { s.band(p, 4, 4, 'canvas', 'canvas_d', 0.07); s.band(p, 7, 1, 'canvas_d'); }
    s.region(R.slops, 'canvas_l', 'canvas', 0.2); s.rect(R.slops[0], R.slops[1] + 2, 8, 1, 'canvas_d');
    patches = ['bandana', 'bandana_d', null, 'canvas_d', null, 'sash', 'sash_d', 'shoe', 'shoe_d', 'steel', 'steel_d', hat, hat_d,
      'tan', 'tan_d', 'white', 'shirt_d'];
  } else if (role === 'shipwright') {
    // a ginger beard, a leather cap, a blue-grey work shirt under a long leather apron dusted with sawdust
    SF.villagerBase(s, {skin: 'skin', skin_d: 'skin_d', skin_l: 'skin_l', hair: 'ginger', hair_d: 'ginger_d', beard: 'ginger',
      shirt: 'workshirt', shirt_d: 'workshirt_d', rolled: 8, legs: 'breeches', legs_d: 'breeches_d', stockings: 'stocking', stockings_d: 'stocking_d'});
    const [hat, hat_d] = SF.villagerHat(s, 'leather_cap');
    SF.apron(s, 'leather', 'leather_d', {bodyFrom: 1, bib: true, legRows: 9});
    const [bx, by] = s.faces(SF.BODY).front; s.speckle(bx + 1, by + 2, 6, 10, 'saw', 0.12); s.rect(bx + 1, by + 7, 6, 1, 'leather_l');
    s.region(R.slops, 'stocking', 'stocking_d', 0.1); s.rect(R.slops[0], R.slops[1], 8, 1, 'breeches_d');
    patches = [null, null, null, 'leather_d', null, 'leather', 'brass', 'shoe', 'shoe_d', 'brass', 'brass_d', hat, hat_d,
      'skin', 'skin_d', 'workshirt', 'workshirt_d'];
  } else if (role === 'innkeeper') {
    // bareheaded and balding, a black moustache, a red waistcoat over a white shirt, a long white bar apron
    SF.villagerBase(s, {skin: 'pale', skin_d: 'pale_d', skin_l: 'skin_l', hair: 'hair_d', hair_d: 'hair_black', moustache: 'hair_black',
      hairRows: 1, shirt: 'white', shirt_d: 'shirt_d', rolled: 0, legs: 'wc_brown', legs_d: 'wc_brown_d', stockings: 'white', stockings_d: 'shirt_d'});
    SF.villagerHat(s, 'none');
    const h = s.faces(SF.HEAD); s.rect(...h.top, 'pale'); s.speckle(...h.top, 'pale_d', 0.15); // bald on top
    const b = s.faces(SF.BODY), [bx, by] = b.front;
    for (const k of ['front', 'right', 'left', 'back']) { const r = b[k]; s.rect(r[0], r[1] + 1, r[2], 8, 'vest_red'); s.speckle(r[0], r[1] + 1, r[2], 8, 'vest_red_d', 0.15); }
    s.rect(bx + 3, by + 1, 2, 7, 'white'); for (const r of [2, 4, 6]) s.px(bx + 2, by + r, 'brass');
    SF.apron(s, 'apron', 'apron_d', {bodyFrom: 9, legRows: 10});
    s.region(R.slops, 'white', 'shirt_d', 0.1); s.rect(R.slops[0], R.slops[1], 8, 1, 'wc_brown_d');
    patches = ['white', 'shirt_d', null, 'apron_d', null, 'apron', 'apron', 'shoe', 'shoe_d', 'brass', 'brass_d', null, null,
      'pale', 'pale_d', 'white', 'vest_red_d'];
  } else if (role === 'lamplighter') {
    // a peaked cap with a brass badge, a long grey coat (jacket and sleeves, the skirts on the trousers layer), dark breeches
    SF.villagerBase(s, {skin: 'pale', skin_d: 'pale_d', skin_l: 'skin_l', hair: 'hair_black', hair_d: 'black', brow: 'black',
      shirt: 'white', shirt_d: 'shirt_d', rolled: 0, legs: 'hm_trouser', legs_d: 'hm_trouser_d'});
    const [hat, hat_d] = SF.villagerHat(s, 'peaked_cap');
    s.fill(SF.JACKET, 'lamp', 'lamp_d', 0.12);
    const j = s.faces(SF.JACKET), [jx, jy] = j.front;
    s.rect(...j.bottom, null); s.rect(...j.top, null);
    s.rect(jx + 3, jy, 2, 3, null);
    for (let r = 3; r < 12; r += 2) s.px(jx + 4, jy + r, 'brass');
    s.rect(jx, jy + 7, 8, 1, 'lamp_d');
    for (const a of SF.ARMS) s.fill(a, 'lamp', 'lamp_d', 0.12);
    SF.hands(s, 'pale', 'pale_d');
    for (const sl of SF.SLEEVES) { s.fill(sl, 'lamp', 'lamp_d', 0.12); s.band(sl, 8, 2, 'lamp_l'); s.band(sl, 10, 2, null); s.rect(...s.faces(sl).bottom, null); }
    for (const p of SF.PANTS) { s.band(p, 0, 6, 'lamp', 'lamp_d', 0.12); s.band(p, 5, 1, 'lamp_d'); }
    s.rect(...s.faces(SF.RPANTS).left, null); s.rect(...s.faces(SF.LPANTS).right, null);
    s.region(R.slops, 'hm_trouser', 'hm_trouser_d', 0.2); s.rect(R.slops[0], R.slops[1] + 2, 8, 1, 'hm_trouser_d');
    patches = ['black', 'kerchief', null, 'lamp_d', null, 'lamp_d', 'brass', 'shoe', 'shoe_d', 'brass', 'brass_d', hat, hat_d,
      'pale', 'pale_d', 'lamp_l', 'lamp_d'];
  } else if (role === 'vendor') {
    // a straw hat with a green band, a green dress with elbow sleeves, a green and white striped apron
    SF.villagerBase(s, {woman: true, skin: 'skin', skin_d: 'skin_d', skin_l: 'skin_l', hair: 'hair_d', hair_d: 'hair_black', eye: 'eye_brown',
      shirt: 'green', shirt_d: 'green_d', rolled: 6, legs: 'green', legs_d: 'green_d', skirt: true, highNeck: false});
    const [hat, hat_d] = SF.villagerHat(s, 'straw_hat');
    SF.apron(s, 'apron', 'apron_d', {bodyFrom: 6, legRows: 10});
    const [bx, by] = s.faces(SF.BODY).front;
    for (let x = bx + 1; x < bx + 7; x += 2) s.rect(x, by + 6, 1, 6, 'green_l');
    for (const l of SF.LEGS) { const fr = s.faces(l).front; for (let x = fr[0]; x < fr[0] + fr[2]; x += 2) s.rect(x, fr[1], 1, 10, 'green_l'); }
    s.region(R.slops, 'green', 'green_d', 0.15); s.rect(R.slops[0], R.slops[1] + 2, 8, 1, 'green_d');
    patches = ['green_l', 'green_d', null, 'apron_d', null, 'apron', 'apron', 'shoe', 'shoe_d', 'shoe_d', 'shoe', hat, hat_d,
      'skin', 'skin_d', 'green', 'green_d'];
  } else {
    throw new Error('role ' + role);
  }
  if (s.lookAfter) s.lookAfter(s);
  s.patches(patches);
  return s;
};
SF.VILLAGER_ROLES = ['villager', 'fishwife', 'net_mender', 'dockhand', 'shipwright', 'innkeeper', 'lamplighter', 'vendor'];
SF.villager = () => SF.villagerSheet('villager');
for (const r of SF.VILLAGER_ROLES.slice(1)) SF['villager_' + r] = () => SF.villagerSheet(r);

SF.TYPES = ['pirate', 'sailor', 'navy_soldier', 'navy_officer', 'pirate_captain'];
SF.PATCHES = {pirate: SF.PIRATE_PATCHES, sailor: SF.SAILOR_PATCHES, navy_soldier: SF.NAVY_SOLDIER_PATCHES, navy_officer: SF.NAVY_OFFICER_PATCHES,
  pirate_captain: SF.PIRATE_CAPTAIN_PATCHES};
SF.paint = type => SF[type]();
// Texture variants drawn on another type's model (MobKind.geoId in the mod): painted by SF.paint, never built.
SF.VARIANTS = {harbor_master: 'sailor'};
// LIFE1: the villagers' outfits, one sheet per role on the sailor's model
for (const r of SF.VILLAGER_ROLES) SF.VARIANTS[r === 'villager' ? 'villager' : 'villager_' + r] = 'sailor';

// --- sailor looks (MOB5) ----------------------------------------------------------------------------------------
// More sheets on the sailor's own model for the plain sailor (mob.sailor.SailorLooks; look 0 is sailor.png, unchanged):
// 1 a young deckhand, bare-headed with red hair and freckles, a blue and white striped shirt; 2 an old hand with a grey
// beard, a red woollen cap and a brown coat; 3 a woman with a red kerchief over her hair, a dark braid down her back and
// a cream shirt. All keep the sailor's canvas slops and shoes. The patch list keeps the sailor's order (its cubes read
// their colours by position): neckerchief (0, 1), rope belt (2..6), shoes (7, 8), buckles (9, 10), cap fold (11, 12),
// skin (13, 14), shirt cuffs (15, 16); a null patch hides its cubes (look 1 has no cap).
Object.assign(SF.C, {
  sl_red_d: [118, 44, 20], sl_red: [166, 72, 32], sl_freckle: [184, 112, 76],
  sl_stripe_d: [36, 58, 112], sl_stripe: [52, 82, 150],
  sl_wool_d: [92, 34, 30], sl_wool: [124, 50, 42], sl_wool_l: [150, 72, 60],
  sl_coat_d: [70, 46, 28], sl_coat: [98, 66, 40], sl_coat_l: [124, 88, 56],
  sl_cream_d: [204, 192, 160], sl_cream: [232, 222, 194],
  sl_scarf_d: [118, 28, 38], sl_scarf: [160, 44, 54], sl_scarf_l: [214, 186, 132],
  sl_braid_d: [22, 16, 14], sl_braid: [46, 32, 26]
});

// the sailor's slops and shoes (as SF.sailor paints them)
SF.sailorLegs = function (s, skin, skin_d) {
  const R = SF.REGIONS.sailor;
  for (const l of SF.LEGS) {
    s.fill(l, 'canvas', 'canvas_d', 0.07); s.band(l, 8, 3, skin, skin_d, 0.08); s.band(l, 11, 1, 'shoe');
    s.rect(...s.faces(l).bottom, 'shoe_d'); s.column(s.faces(l).front, 2, 1, 6, 'canvas_d');
  }
  for (const p of SF.PANTS) { s.band(p, 4, 4, 'canvas', 'canvas_d', 0.07); s.band(p, 7, 1, 'canvas_d'); }
  s.region(R.slops, 'canvas_l', 'canvas', 0.2); s.rect(R.slops[0], R.slops[1] + 2, 8, 1, 'canvas_d');
};

SF.sailorLook = function (n) {
  const s = new SF.Sheet('sailor_' + n), R = SF.REGIONS.sailor;
  const knit = (c, cd, cl) => {
    const rib = r => { s.region(r, c, null, 0); for (let x = r[0]; x < r[0] + r[2]; x += 2) s.rect(x, r[1], 1, r[3], cd); };
    rib(R.cap_brim); s.rect(R.cap_brim[0], R.cap_brim[1], 8, 1, cl);
    rib(R.cap_crown); s.region(R.cap_top, c, cd, 0.1); s.rect(R.cap_top[0] + 3, R.cap_top[1] + 3, 2, 2, cd);
    s.region(R.cap_peak, cd, c, 0.3);
  };
  let patches;
  if (n === 1) {
    // bare-headed: a red mop of hair, freckles over the nose and cheeks, a blue and white striped shirt
    const f = SF.head(s, {skin: 'pale', skin_d: 'pale_d', skin_l: 'skin_l', hair: 'sl_red', hair_d: 'sl_red_d', brow: 'sl_red_d', hairRows: 3, backRows: 6});
    const [fx, fy] = f.front;
    s.px(fx, fy + 3, 'sl_red'); s.px(fx + 7, fy + 3, 'sl_red'); // the fringe over the temples
    s.speckle(fx + 1, fy + 6, 6, 1, 'pale_d', 0.3); s.rect(fx + 3, fy + 6, 2, 1, 'mouth');
    for (const [x, y] of [[1, 5], [2, 5], [5, 5], [6, 5], [0, 5], [7, 5], [2, 6], [5, 6]]) s.px(fx + x, fy + y, 'sl_freckle');
    for (const side of ['right', 'left']) { const [cx, cy] = SF.cheek(s, f, side); s.px(cx + 1, cy + 5, 'sl_freckle'); s.px(cx + 2, cy + 6, 'sl_freckle'); }
    for (const r of [R.cap_brim, R.cap_crown, R.cap_top, R.cap_peak]) s.rect(...r, null);
    s.fill(SF.BODY, 'white', 'shirt_d', 0.08);
    for (let r = 1; r < 11; r += 2) s.band(SF.BODY, r, 1, 'sl_stripe', 'sl_stripe_d', 0.15);
    const [bx, by] = s.faces(SF.BODY).front;
    s.rect(bx + 3, by, 2, 2, 'pale'); s.px(bx + 3, by + 2, 'pale_d');
    s.band(SF.BODY, 11, 1, 'canvas', 'canvas_d', 0.3);
    for (const a of SF.ARMS) {
      s.fill(a, 'pale', 'pale_d', 0.04); s.rect(...s.faces(a).top, 'white');
      s.band(a, 0, 6, 'white', 'shirt_d', 0.08); s.band(a, 1, 1, 'sl_stripe'); s.band(a, 3, 1, 'sl_stripe'); s.band(a, 5, 1, 'shirt_d');
      const fr = s.faces(a).front; s.speckle(fr[0], fr[1] + 6, 4, 4, 'sl_freckle', 0.12);
    }
    SF.sailorLegs(s, 'pale', 'pale_d');
    patches = ['kerchief', 'kerchief_d', 'canvas', 'canvas_d', 'canvas_l', 'tan', 'bone', 'shoe', 'shoe_d', 'brass', 'brass_d',
      null, null, 'pale', 'pale_d', 'white', 'sl_stripe'];
  } else if (n === 2) {
    // an old hand: grey hair and a full grey beard, a red woollen cap, a brown coat open over a linen shirt
    const f = SF.head(s, {skin: 'tan', skin_d: 'tan_d', skin_l: 'tan_l', hair: 'grey', hair_d: 'grey_d', brow: 'grey_d', hairRows: 2, backRows: 5});
    const [fx, fy] = f.front;
    s.rect(fx + 1, fy + 5, 6, 3, 'grey'); s.speckle(fx + 1, fy + 5, 6, 3, 'grey_d', 0.35); s.px(fx, fy + 6, 'grey'); s.px(fx + 7, fy + 6, 'grey');
    s.rect(fx + 3, fy + 5, 2, 1, 'tan_l'); s.rect(fx + 3, fy + 6, 2, 1, 'mouth');
    s.px(fx + 1, fy + 2, 'tan_d'); s.px(fx + 6, fy + 2, 'tan_d'); // furrows
    for (const side of ['right', 'left']) { const [cx, cy] = SF.cheek(s, f, side); s.rect(cx, cy + 4, 4, 4, 'grey'); s.speckle(cx, cy + 4, 4, 4, 'grey_d', 0.3); }
    knit('sl_wool', 'sl_wool_d', 'sl_wool_l');
    s.fill(SF.BODY, 'linen', 'linen_d', 0.1);
    const b = s.faces(SF.BODY), [bx, by] = b.front;
    s.rect(bx + 3, by, 2, 2, 'grey'); // the beard over the collar
    s.rect(...b.right, 'sl_coat'); s.rect(...b.left, 'sl_coat'); s.rect(...b.back, 'sl_coat'); s.rect(...b.top, 'sl_coat');
    for (const k of ['right', 'left', 'back']) s.speckle(...b[k], 'sl_coat_d', 0.12);
    s.band(SF.BODY, 11, 1, 'canvas', 'canvas_d', 0.3);
    s.fill(SF.JACKET, 'sl_coat', 'sl_coat_d', 0.12);
    const j = s.faces(SF.JACKET), [jx, jy] = j.front;
    s.rect(...j.bottom, null); s.rect(...j.top, null);
    s.rect(jx + 2, jy, 4, 12, null);
    for (let r = 0; r < 12; r++) { s.px(jx + 1, jy + r, 'sl_coat_l'); s.px(jx + 6, jy + r, 'sl_coat_l'); }
    for (const r of [2, 5, 8]) s.px(jx, jy + r, 'bone');
    s.column(j.back, 3, 7, 5, 'sl_coat_d'); s.rect(j.back[0], j.back[1] + 6, 8, 1, 'sl_coat_d');
    for (const a of SF.ARMS) { s.fill(a, 'sl_coat', 'sl_coat_d', 0.12); s.band(a, 8, 2, 'sl_coat_l'); }
    SF.hands(s, 'tan', 'tan_d');
    for (const sl of SF.SLEEVES) { s.fill(sl, 'sl_coat', 'sl_coat_d', 0.14); s.band(sl, 8, 2, 'sl_coat_l'); s.band(sl, 10, 2, null); s.rect(...s.faces(sl).bottom, null); }
    SF.sailorLegs(s, 'tan', 'tan_d');
    patches = ['grey', 'grey_d', 'canvas', 'canvas_d', 'canvas_l', 'tan', 'bone', 'shoe', 'shoe_d', 'steel', 'steel_d',
      'sl_wool', 'sl_wool_d', 'tan', 'tan_d', 'sl_coat_l', 'sl_coat_d'];
  } else if (n === 3) {
    // a woman: a red kerchief tied over her hair, a dark braid down her back, a cream shirt with rolled sleeves
    const f = SF.villagerBase(s, {woman: true, skin: 'skin', skin_d: 'skin_d', skin_l: 'skin_l', hair: 'sl_braid', hair_d: 'sl_braid_d',
      eye: 'eye_brown', brow: 'sl_braid_d', shirt: 'sl_cream', shirt_d: 'sl_cream_d', rolled: 6, legs: 'canvas', legs_d: 'canvas_d'});
    // the kerchief on the cap's cubes, pale dots on red
    const scarf = r => {
      s.region(r, 'sl_scarf', 'sl_scarf_d', 0.2);
      for (let y = r[1]; y < r[1] + r[3]; y++) for (let x = r[0]; x < r[0] + r[2]; x++) if ((x * 2 + y) % 5 === 0) s.px(x, y, 'sl_scarf_l');
    };
    scarf(R.cap_brim); s.rect(R.cap_brim[0], R.cap_brim[1], 8, 1, 'sl_scarf_d');
    scarf(R.cap_crown); scarf(R.cap_top); s.region(R.cap_peak, 'sl_scarf_d', 'sl_scarf', 0.3);
    // the braid: down the back of the head, then over the shirt's back on the jacket layer (the rest of it transparent)
    const bk = f.back;
    s.rect(bk[0] + 3, bk[1] + 4, 2, 4, 'sl_braid'); for (let y = 4; y < 8; y += 2) s.px(bk[0] + 3, bk[1] + y, 'sl_braid_d');
    const jb = s.faces(SF.JACKET).back;
    for (let y = 0; y < 8; y++) { s.px(jb[0] + 3, jb[1] + y, y % 2 ? 'sl_braid' : 'sl_braid_d'); s.px(jb[0] + 4, jb[1] + y, y % 2 ? 'sl_braid_d' : 'sl_braid'); }
    s.px(jb[0] + 3, jb[1] + 8, 'sl_scarf'); s.px(jb[0] + 4, jb[1] + 8, 'sl_scarf'); // tied off with a red rag
    s.px(jb[0] + 3, jb[1] + 9, 'sl_braid_d');
    const [bx, by] = s.faces(SF.BODY).front; s.px(bx + 3, by + 3, 'sl_cream_d'); s.px(bx + 4, by + 4, 'sl_cream_d'); // lacing
    s.band(SF.BODY, 11, 1, 'canvas', 'canvas_d', 0.3);
    SF.sailorLegs(s, 'skin', 'skin_d');
    patches = ['sl_scarf', 'sl_scarf_d', 'canvas', 'canvas_d', 'canvas_l', 'tan', 'bone', 'shoe', 'shoe_d', 'brass', 'brass_d',
      'sl_scarf', 'sl_scarf_d', 'skin', 'skin_d', 'sl_cream', 'sl_cream_d'];
  } else {
    throw new Error('sailor look ' + n);
  }
  s.patches(patches);
  return s;
};
SF.SAILOR_LOOKS = [1, 2, 3];
for (const n of SF.SAILOR_LOOKS) SF['sailor_' + n] = () => SF.sailorLook(n);
Object.assign(SF.VARIANTS, {sailor_1: 'sailor', sailor_2: 'sailor', sailor_3: 'sailor'});
// --- MOB4: pirate kinds -----------------------------------------------------------------------------------------
// One sheet per kind on the pirate's model (geo/pirate.geo.json, its optional v_ bones shown per kind by the mod):
// pirate_deckhand, pirate_pistoleer, pirate_musketeer, pirate_bosun; the cutthroat keeps pirate.png. The pirate's
// patch list grows by ten slots for the kinds' bones (tricorne, headscarf, beard, hook), so pirate.png gains them too.
// Every kind keeps the pirate's layout (the same patches and regions), in its own colours: SF.PIRATE_KINDS[kind].pal
// maps a slot or role to the kind's colour. Written with `node tools/paint_seafarer_skins.js pirate pirate_deckhand ...`.
Object.assign(SF.C, {
  pk_trim: [200, 190, 160], pk_beard: [40, 30, 26], pk_beard_d: [24, 18, 16], pk_wood: [104, 70, 40],
  pk_ginger_d: [140, 62, 26], pk_ginger: [184, 92, 40],
  pk_dark_d: [92, 58, 38], pk_dark: [120, 78, 52], pk_dark_l: [146, 98, 68],
  pk_jacket_d: [58, 72, 92], pk_jacket: [78, 96, 120], pk_jacket_l: [104, 124, 148], pk_jacket_ll: [130, 150, 170],
  pk_ochre_d: [150, 104, 30], pk_ochre: [190, 140, 50], pk_ochre_l: [218, 172, 84],
  pk_wine_d: [74, 18, 30], pk_wine: [104, 28, 42], pk_wine_l: [134, 46, 60], pk_wine_ll: [160, 70, 82],
  pk_leather_d: [70, 46, 28], pk_leather: [98, 66, 40], pk_leather_l: [124, 86, 54], pk_leather_ll: [148, 108, 72],
  pk_green_d: [30, 70, 46], pk_green: [44, 96, 62], pk_green_l: [66, 124, 84],
  pk_sea_d: [24, 56, 70], pk_sea: [34, 78, 96], pk_sea_l: [52, 104, 124], pk_sea_ll: [76, 130, 148],
  pk_hat_d: [26, 22, 20], pk_hat: [44, 38, 34], pk_hat_l: [64, 56, 50],
  pk_lips: [168, 64, 70], pk_freckle: [196, 130, 92], pk_green_eye: [60, 110, 70]
});
SF.PIRATE_PATCHES.push('hat', 'hat_d', 'hat_l', 'pk_trim', 'pk_beard', 'pk_beard_d', 'scarf', 'scarf_d', 'steel_d', 'pk_wood');

// Per kind: the face (skin, hair, eyes, beard or a woman's long hair and braid), the hat layer (a bandana or nothing:
// the tricorne and headscarf are cubes), the shirt (stripes or plain), and pal: patch slot -> the kind's colour.
SF.PIRATE_KINDS = {
  deckhand: {
    face: {skin: 'pale', skin_d: 'pale_d', skin_l: 'skin_l', hair: 'pk_ginger', hair_d: 'pk_ginger_d', eye: 'eye', freckles: true},
    shirt: 'white', shirt_d: 'shirt_d', stripe: 'red_stripe', breeches: 'canvas', breeches_d: 'canvas_d',
    pal: {coat: 'pk_jacket', coat_d: 'pk_jacket_d', coat_l: 'pk_jacket_l', coat_ll: 'pk_jacket_ll', sash: 'pk_ochre', sash_d: 'pk_ochre_d',
      sash_l: 'pk_ochre_l', brass: 'steel', brass_d: 'steel_d', hair_black: 'pk_ginger', scarf: 'pk_green', scarf_d: 'pk_green_d', gold: 'steel'}
  },
  pistoleer: {
    face: {skin: 'skin', skin_d: 'skin_d', skin_l: 'skin_l', hair: 'hair_black', hair_d: 'black', eye: 'pk_green_eye', woman: true},
    shirt: 'white', shirt_d: 'shirt_d', breeches: 'boot', breeches_d: 'boot_d',
    pal: {coat: 'pk_wine', coat_d: 'pk_wine_d', coat_l: 'pk_wine_l', coat_ll: 'pk_wine_ll', sash: 'kerchief', sash_d: 'kerchief_d',
      sash_l: 'pk_hat_l', hat: 'pk_hat', hat_d: 'pk_hat_d', hat_l: 'pk_hat_l', pk_trim: 'bone'}
  },
  musketeer: {
    face: {skin: 'pk_dark', skin_d: 'pk_dark_d', skin_l: 'pk_dark_l', hair: 'hair_black', hair_d: 'black', eye: 'eye_brown', beard: 'hair_black'},
    shirt: 'canvas_l', shirt_d: 'canvas', breeches: 'breeches', breeches_d: 'breeches_d', bandana: ['scarf', 'scarf_d'],
    pal: {coat: 'pk_leather', coat_d: 'pk_leather_d', coat_l: 'pk_leather_l', coat_ll: 'pk_leather_ll', sash: 'pk_green', sash_d: 'pk_green_d',
      sash_l: 'pk_green_l', bandana: 'scarf', bandana_d: 'scarf_d', pk_beard: 'hair_black', pk_beard_d: 'black'}
  },
  bosun: {
    face: {skin: 'tan', skin_d: 'tan_d', skin_l: 'tan_l', hair: 'grey', hair_d: 'grey_d', eye: 'eye', beard: 'grey', scar: true},
    shirt: 'white', shirt_d: 'shirt_d', stripe: 'navy', breeches: 'breeches', breeches_d: 'breeches_d',
    pal: {coat: 'pk_sea', coat_d: 'pk_sea_d', coat_l: 'pk_sea_l', coat_ll: 'pk_sea_ll', sash: 'sash', sash_d: 'sash_d', sash_l: 'sash_l',
      hat: 'pk_hat', hat_d: 'pk_hat_d', hat_l: 'pk_hat_l', pk_trim: 'gold', pk_beard: 'grey', pk_beard_d: 'grey_d', hair_black: 'grey'}
  }
};

SF.pirateKind = function (kind) {
  const k = SF.PIRATE_KINDS[kind]; if (!k) throw new Error('pirate kind ' + kind);
  const s = new SF.Sheet('pirate_' + kind), R = SF.REGIONS.pirate, o = k.face;
  const c = n => k.pal[n] || n;
  const f = SF.head(s, {skin: o.skin, skin_d: o.skin_d, skin_l: o.skin_l, hair: o.hair, hair_d: o.hair_d, eye: o.eye, brow: o.hair_d,
    hairRows: o.woman ? 2 : 2, backRows: o.woman ? 8 : 5});
  const [fx, fy] = f.front;
  if (o.woman) {
    // long hair over the ears and down the back, lips, lashes; the braid hangs down the coat's back (below)
    for (const side of ['right', 'left']) { const r = f[side], back = side === 'right' ? 0 : 4; s.rect(r[0] + back, r[1] + 2, 4, 6, o.hair); s.speckle(r[0] + back, r[1] + 2, 4, 6, o.hair_d, 0.3); }
    s.px(fx, fy + 2, o.hair); s.px(fx + 7, fy + 2, o.hair); s.rect(fx, fy + 3, 1, 4, o.hair_d); s.rect(fx + 7, fy + 3, 1, 4, o.hair_d);
    s.rect(fx + 3, fy + 6, 2, 1, 'pk_lips'); s.px(fx + 1, fy + 5, o.skin_l); s.px(fx + 6, fy + 5, o.skin_l);
    s.px(fx + 1, fy + 3, 'black'); s.px(fx + 6, fy + 3, 'black');
  } else if (o.beard) {
    // a full beard and moustache (the v_beard cube hangs below it)
    s.rect(fx + 1, fy + 5, 6, 3, o.beard); s.speckle(fx + 1, fy + 5, 6, 3, o.hair_d, 0.35); s.px(fx, fy + 6, o.beard); s.px(fx + 7, fy + 6, o.beard);
    s.rect(fx + 3, fy + 4, 2, 1, o.skin_l); s.rect(fx + 2, fy + 5, 4, 1, o.beard); s.rect(fx + 3, fy + 6, 2, 1, 'mouth');
    for (const side of ['right', 'left']) { const [cx, cy] = SF.cheek(s, f, side); s.rect(cx, cy + 5, 4, 3, o.beard); s.speckle(cx, cy + 4, 4, 4, o.hair_d, 0.3); }
  } else {
    s.speckle(fx + 1, fy + 6, 6, 2, o.skin_d, 0.2); s.rect(fx + 3, fy + 6, 2, 1, 'mouth');
  }
  if (o.freckles) { for (const [x, y] of [[1, 5], [2, 5], [5, 5], [6, 5], [2, 4], [5, 4]]) if (s.rnd() < 0.8) s.px(fx + x, fy + y, 'pk_freckle'); }
  if (o.scar) { s.px(fx + 1, fy + 2, 'scar'); s.px(fx + 1, fy + 3, 'scar'); s.px(fx + 2, fy + 5, 'scar'); }
  // the hat layer: a bandana (musketeer) or nothing (tricorne and headscarf are cubes; the sheet stays transparent there)
  if (k.bandana) {
    const [b, bd] = k.bandana, h = s.faces(SF.HAT);
    s.rect(...h.top, b); s.speckle(...h.top, bd, 0.25);
    s.band(SF.HAT, 0, 3, b, bd, 0.2);
    for (const r of s.sides(SF.HAT)) { s.rect(r[0], r[1] + 2, r[2], 1, bd); for (let x = r[0] + 1; x < r[0] + r[2]; x += 3) s.px(x, r[1] + 1, 'white'); }
  }
  // shirt under the coat (stripes for the deckhand and the bosun), breeches from row 7
  s.fill(SF.BODY, k.shirt, k.shirt_d, 0.12);
  if (k.stripe) for (let r = 1; r < 7; r += 2) s.band(SF.BODY, r, 1, k.stripe);
  const b = s.faces(SF.BODY), [bx, by] = b.front;
  s.rect(bx + 3, by, 2, 3, o.skin); s.px(bx + 3, by + 3, o.skin_d);
  s.band(SF.BODY, 7, 5, k.breeches, k.breeches_d, 0.2);
  // coat on the jacket layer, open front
  s.fill(SF.JACKET, c('coat'), c('coat_d'), 0.1); for (const r of Object.values(s.faces(SF.JACKET))) s.speckle(...r, c('coat_l'), 0.04);
  const j = s.faces(SF.JACKET), [jx, jy] = j.front;
  s.rect(...j.bottom, null);
  s.rect(jx + 2, jy, 4, 12, null);
  for (let r = 0; r < 12; r++) { s.px(jx + 1, jy + r, c('coat_l')); s.px(jx + 6, jy + r, c('coat_l')); }
  for (const r of [2, 5, 8]) { s.px(jx, jy + r, c('brass')); s.px(jx + 7, jy + r, c('brass')); }
  s.column(j.back, 3, 6, 6, c('coat_d')); s.column(j.back, 4, 6, 6, c('coat_d'));
  if (o.woman) { for (let r = 0; r < 7; r++) { s.px(j.back[0] + 3 + (r % 2), j.back[1] + r, r % 3 === 2 ? o.hair_d : o.hair); } s.px(j.back[0] + 3, j.back[1] + 7, 'pk_lips'); }
  // sleeves: shirt under coat sleeves, hands
  for (const a of SF.ARMS) s.fill(a, k.shirt, k.shirt_d, 0.1);
  SF.hands(s, o.skin, o.skin_d);
  for (const sl of SF.SLEEVES) { s.fill(sl, c('coat'), c('coat_d'), 0.18); s.band(sl, 9, 3, null); s.rect(...s.faces(sl).bottom, null); s.band(sl, 0, 1, c('coat_l')); }
  // legs: breeches and boots
  for (const l of SF.LEGS) {
    s.fill(l, k.breeches, k.breeches_d, 0.2); s.band(l, 6, 6, 'boot', 'boot_d', 0.25); s.band(l, 11, 1, 'boot_d');
    s.rect(...s.faces(l).bottom, 'boot_d'); s.column(s.faces(l).front, 1, 7, 4, 'boot_l');
  }
  // regions, in the kind's coat colours
  s.region(R.tail_back, c('coat'), c('coat_d'), 0.2); s.rect(R.tail_back[0], R.tail_back[1] + 8, 4, 1, c('coat_ll'));
  s.px(R.tail_back[0] + 1, R.tail_back[1] + 1, c('brass'));
  s.region(R.tail_side, c('coat'), c('coat_d'), 0.2); s.rect(R.tail_side[0], R.tail_side[1] + 8, 4, 1, c('coat_ll'));
  s.region(R.tail_in, c('coat_d'), 'black', 0.2);
  s.region(R.cuff, c('coat_l'), c('coat'), 0.15, c('coat_ll')); s.px(R.cuff[0] + 2, R.cuff[1] + 1, c('brass')); s.px(R.cuff[0] + 6, R.cuff[1] + 1, c('brass'));
  s.region(R.boot_cuff, 'boot_l', 'boot', 0.25); s.rect(R.boot_cuff[0], R.boot_cuff[1] + 2, 8, 1, 'boot');
  s.region(R.lapel, c('coat_l'), c('coat'), 0.1); s.rect(R.lapel[0], R.lapel[1], 1, 4, c('coat_ll'));
  s.patches(SF.PIRATE_PATCHES.map(c));
  return s;
};
SF.PIRATE_KIND_NAMES = ['deckhand', 'pistoleer', 'musketeer', 'bosun'];
for (const kind of SF.PIRATE_KIND_NAMES) SF['pirate_' + kind] = () => SF.pirateKind(kind);
Object.assign(SF.VARIANTS, {pirate_deckhand: 'pirate', pirate_pistoleer: 'pirate', pirate_musketeer: 'pirate', pirate_bosun: 'pirate'});
// --- LIFE4: villager looks, the new roles and the children ----------------------------------------------------
// Every role has three looks (mob.village.VillagerOutfit.LOOKS): look 0 is LIFE1's sheet (villager_<role>.png, the same
// pixels), looks 1 and 2 (villager_<role>_1.png, _2.png; the plain villager's villager_1.png, villager_2.png) vary skin
// tone, hair colour and length, beard or age lines and the shirt or skirt colour, the outfit's layers the same. A look
// remaps colour names on its sheet (SF.villagerLook: every px of the sheet, the patches too, so the detail cubes follow)
// and overrides SF.villagerBase's face options (s.lookBase); s.lookAfter adds age lines or a queue. The new roles are
// painted by SF.VILLAGER_EXTRA[role] inside SF.villagerSheet. Write them with
//   node tools/paint_seafarer_skins.js villager_chaplain villager_chaplain_1 ...   (SF.LIFE4_SHEETS lists them all)
Object.assign(SF.C, {
  dark_d: [96, 62, 42], dark: [124, 82, 56], dark_l: [148, 104, 74],
  olive_d: [150, 110, 76], olive: [186, 140, 100], olive_l: [206, 162, 120],
  blond_d: [176, 140, 72], blond: [212, 178, 104],
  chestnut_d: [92, 46, 26], chestnut: [128, 70, 38],
  white_hair_d: [196, 194, 188], white_hair: [228, 226, 220],
  shirt_blue_d: [140, 160, 186], shirt_blue: [172, 190, 212],
  shirt_ochre_d: [176, 146, 86], shirt_ochre: [204, 176, 112],
  skirt_red_d: [112, 36, 34], skirt_red: [146, 52, 46],
  skirt_brown_d: [86, 62, 40], skirt_brown: [116, 86, 56],
  skirt_grey_d: [84, 90, 100], skirt_grey: [110, 118, 130],
  cassock_d: [18, 18, 24], cassock: [32, 32, 40], cassock_l: [56, 56, 66],
  flatcap_d: [60, 50, 44], flatcap: [84, 72, 62], flatcap_l: [108, 94, 82],
  check_d: [120, 40, 36], check: [168, 72, 60],
  bodice_d: [110, 24, 30], bodice: [146, 36, 42],
  oilskin_d: [184, 148, 30], oilskin: [222, 184, 52], oilskin_l: [240, 212, 96],
  jersey_d: [30, 38, 70], jersey: [44, 56, 98]
});

SF.TONES = {
  skin: ['skin_d', 'skin', 'skin_l'], tan: ['tan_d', 'tan', 'tan_l'], pale: ['pale_d', 'pale', 'skin_l'],
  dark: ['dark_d', 'dark', 'dark_l'], olive: ['olive_d', 'olive', 'olive_l']
};

// the face each role's look 0 is painted with: its skin tone and its hair (main, shade)
SF.VILLAGER_FACE = {
  villager: ['skin', 'hair', 'hair_d'], fishwife: ['pale', 'auburn', 'auburn_d'], net_mender: ['tan', 'grey', 'grey_d'],
  dockhand: ['tan', 'hair_black', 'black'], shipwright: ['skin', 'ginger', 'ginger_d'], innkeeper: ['pale', 'hair_d', 'hair_black'],
  lamplighter: ['pale', null, null], vendor: ['skin', 'hair_d', 'hair_black'], chaplain: ['pale', 'grey', 'grey_d'],
  cooper: ['tan', 'hair_d', 'hair_black'], washerwoman: ['skin', 'chestnut', 'chestnut_d'], old_salt: ['tan', 'white_hair', 'white_hair_d'],
  serving_maid: ['pale', 'ginger', 'ginger_d'], fisherman: ['skin', 'hair', 'hair_d'], child: ['skin', 'hair', 'hair_d']
};

// looks 1 and 2 of each role: tone (target), hair (target main, shade), map (more colour names), base (face options),
// age (lines at the eyes and on the brow), queue (a tied queue down the back)
SF.VILLAGER_LOOKS = {
  villager: [{tone: 'tan', hair: ['blond', 'blond_d'], map: {linen: 'shirt_blue', linen_d: 'shirt_blue_d'}, base: {beard: null}},
    {tone: 'dark', hair: ['grey', 'grey_d'], age: true, base: {beard: null, moustache: 'hair'}}],
  fishwife: [{tone: 'dark', hair: ['hair_black', 'black'], map: {skirt: 'skirt_red', skirt_d: 'skirt_red_d'}, base: {shortHair: true}},
    {tone: 'skin', hair: ['grey', 'grey_d'], age: true, map: {skirt: 'skirt_brown', skirt_d: 'skirt_brown_d'}}],
  net_mender: [{tone: 'dark', hair: ['white_hair', 'white_hair_d'], age: true, base: {beard: null, moustache: 'grey'}},
    {tone: 'skin', hair: ['chestnut', 'chestnut_d'], map: {smock: 'shirt_ochre', smock_d: 'shirt_ochre_d'}}],
  dockhand: [{tone: 'dark', hair: ['chestnut', 'chestnut_d'], map: {bandana: 'knit', bandana_d: 'knit_d'}, base: {beard: 'hair_black'}},
    {tone: 'pale', hair: ['blond', 'blond_d'], queue: true, map: {bandana: 'scarf', bandana_d: 'scarf_d'}}],
  shipwright: [{tone: 'dark', hair: ['hair_black', 'black'], map: {workshirt: 'shirt_ochre', workshirt_d: 'shirt_ochre_d'}},
    {tone: 'tan', hair: ['grey', 'grey_d'], age: true, base: {beard: null, moustache: 'ginger'}}],
  innkeeper: [{tone: 'tan', hair: ['ginger', 'ginger_d'], base: {moustache: null, beard: 'hair_d'}},
    {tone: 'dark', hair: ['grey', 'grey_d'], age: true}],
  lamplighter: [{tone: 'skin', base: {hair: 'ginger', hair_d: 'ginger_d', brow: 'ginger_d', beard: 'ginger'}},
    {tone: 'olive', age: true, base: {hair: 'grey', hair_d: 'grey_d', brow: 'grey_d', moustache: 'grey'}}],
  vendor: [{tone: 'pale', hair: ['blond', 'blond_d'], base: {shortHair: true}},
    {tone: 'dark', hair: ['grey', 'grey_d'], age: true}],
  chaplain: [{tone: 'dark', hair: ['hair_black', 'black'], base: {beard: 'grey'}},
    {tone: 'tan', hair: ['hair', 'hair_d'], queue: true}],
  cooper: [{tone: 'pale', hair: ['ginger', 'ginger_d'], map: {check: 'shirt_blue', check_d: 'shirt_blue_d'}},
    {tone: 'dark', hair: ['grey', 'grey_d'], age: true, base: {beard: null, moustache: 'hair_d'}}],
  washerwoman: [{tone: 'dark', hair: ['hair_black', 'black'], map: {skirt_grey: 'skirt_red', skirt_grey_d: 'skirt_red_d'}},
    {tone: 'pale', hair: ['grey', 'grey_d'], age: true, base: {shortHair: true}, map: {skirt_grey: 'skirt_brown', skirt_grey_d: 'skirt_brown_d'}}],
  old_salt: [{tone: 'dark', hair: ['grey', 'grey_d']},
    {tone: 'pale', hair: ['ginger', 'ginger_d'], base: {beard: null, moustache: 'white_hair'}}],
  serving_maid: [{tone: 'skin', hair: ['blond', 'blond_d'], map: {bodice: 'scarf', bodice_d: 'scarf_d'}},
    {tone: 'dark', hair: ['hair_black', 'black'], base: {shortHair: true}, map: {skirt_brown: 'skirt_grey', skirt_brown_d: 'skirt_grey_d'}}],
  fisherman: [{tone: 'tan', hair: ['hair_black', 'black'], base: {beard: null}, map: {jersey: 'knit', jersey_d: 'knit_d'}},
    {tone: 'pale', hair: ['white_hair', 'white_hair_d'], age: true}],
  child: [{tone: 'pale', hair: ['ginger', 'ginger_d'], base: {woman: true}, map: {bandana: 'scarf', bandana_d: 'scarf_d', bandana_l: 'scarf_l'}},
    {tone: 'dark', hair: ['hair_black', 'black'], map: {bandana: 'knit', bandana_d: 'knit_d', bandana_l: 'knit_l', smock: 'shirt_blue', smock_d: 'shirt_blue_d'}}]
};

SF.villagerTexture = (role, look) => (role === 'villager' ? 'villager' : 'villager_' + role) + (look ? '_' + look : '');

// dresses sheet s in look `look` of `role`: the colour map on its pixels, the face options, the touches after
SF.villagerLook = function (s, role, look) {
  const spec = SF.VILLAGER_LOOKS[role][look - 1], face = SF.VILLAGER_FACE[role];
  const map = {};
  const from = SF.TONES[face[0]], to = SF.TONES[spec.tone || face[0]];
  from.forEach((c, i) => { if (c !== to[i]) map[c] = to[i]; });
  if (spec.hair && face[1]) { map[face[1]] = spec.hair[0]; map[face[2]] = spec.hair[1]; }
  Object.assign(map, spec.map || {});
  const px = SF.Sheet.prototype.px;
  s.px = function (x, y, c) { return px.call(this, x, y, c !== null && map[c] ? map[c] : c); };
  s.lookBase = spec.base || null;
  const skinD = to[0], skin = to[1], hair = spec.hair ? spec.hair[0] : (spec.base && spec.base.hair) || face[1];
  s.lookAfter = function (sheet) {
    const f = sheet.faces(SF.HEAD), [fx, fy] = f.front;
    if (spec.age) {
      // crow's feet beside the eyes, a line across the brow where the brow is bare
      px.call(sheet, fx, fy + 4, skinD); px.call(sheet, fx + 7, fy + 4, skinD);
      const v = SF.C[skin];
      for (let x = fx + 2; x < fx + 6; x++) {
        const k = ((fy + 2) * 64 + x) * 4;
        if (sheet.d[k] === v[0] && sheet.d[k + 1] === v[1] && sheet.d[k + 2] === v[2]) px.call(sheet, x, fy + 2, skinD);
      }
    }
    if (spec.queue && hair) {
      const bk = f.back; sheet.rect(bk[0] + 3, bk[1] + 5, 2, 3, hair); px.call(sheet, bk[0] + 3, bk[1] + 5, 'black'); px.call(sheet, bk[0] + 4, bk[1] + 5, 'black');
    }
  };
};

// a long garment on the jacket, sleeve and trousers layers (the lamplighter's coat's way): body rows to `rows`, open
// at the front column pair when `open`
SF.longCoat = function (s, c, cd, cl, rows, open) {
  s.fill(SF.JACKET, c, cd, 0.12);
  const j = s.faces(SF.JACKET), [jx, jy] = j.front;
  s.rect(...j.bottom, null); s.rect(...j.top, null);
  if (rows < 12) for (const k of ['front', 'right', 'left', 'back']) s.rect(j[k][0], j[k][1] + rows, j[k][2], 12 - rows, null);
  if (open) s.rect(jx + 3, jy, 2, rows, null);
  for (const a of SF.ARMS) s.fill(a, c, cd, 0.12);
  for (const sl of SF.SLEEVES) { s.fill(sl, c, cd, 0.12); s.band(sl, 8, 2, cl); s.band(sl, 10, 2, null); s.rect(...s.faces(sl).bottom, null); }
};

SF.VILLAGER_EXTRA = {
  // a black cassock buttoned to the neck with white preaching bands, black breeches and stockings, bareheaded, grey hair
  chaplain: function (s, R) {
    SF.villagerBase(s, {skin: 'pale', skin_d: 'pale_d', skin_l: 'skin_l', hair: 'grey', hair_d: 'grey_d', brow: 'grey_d', eye: 'eye_brown',
      shirt: 'cassock', shirt_d: 'cassock_d', rolled: 0, legs: 'cassock', legs_d: 'cassock_d', highNeck: true});
    SF.villagerHat(s, 'none');
    SF.hands(s, 'pale', 'pale_d');
    const [bx, by] = s.faces(SF.BODY).front;
    s.rect(bx + 3, by, 2, 3, 'white'); s.px(bx + 3, by + 3, 'white'); s.px(bx + 4, by + 3, 'shirt_d');
    for (let r = 4; r < 12; r += 2) s.px(bx + 4, by + r, 'cassock_l');
    for (const p of SF.PANTS) { s.band(p, 0, 9, 'cassock', 'cassock_d', 0.12); s.band(p, 8, 1, 'cassock_d'); }
    s.region(R.slops, 'cassock', 'cassock_d', 0.2); s.rect(R.slops[0], R.slops[1] + 2, 8, 1, 'cassock_l');
    return ['white', 'shirt_d', null, 'cassock_d', null, 'cassock_d', 'cassock', 'shoe', 'shoe_d', 'steel', 'steel_d', null, null,
      'pale', 'pale_d', 'cassock_l', 'cassock_d'];
  },
  // a flat cap, a red checked shirt rolled to the elbow under a short leather waist apron, breeches and stockings
  cooper: function (s, R) {
    SF.villagerBase(s, {skin: 'tan', skin_d: 'tan_d', skin_l: 'tan_l', hair: 'hair_d', hair_d: 'hair_black', beard: 'hair_d', brow: 'hair_black',
      shirt: 'check', shirt_d: 'check_d', rolled: 6, legs: 'breeches', legs_d: 'breeches_d', stockings: 'stocking', stockings_d: 'stocking_d'});
    const [hat, hat_d] = SF.villagerHat(s, 'flat_cap');
    for (const b of [SF.BODY, ...SF.ARMS]) {
      for (const r of s.sides(b)) {
        for (let x = r[0] + 1; x < r[0] + r[2]; x += 3) for (let y = r[1]; y < r[1] + Math.min(r[3], b === SF.BODY ? 12 : 5); y++) s.px(x, y, 'check_d');
        for (let y = r[1] + 1; y < r[1] + Math.min(r[3], b === SF.BODY ? 12 : 5); y += 3) s.rect(r[0], y, r[2], 1, 'check_d');
      }
    }
    SF.hands(s, 'tan', 'tan_d');
    SF.apron(s, 'leather', 'leather_d', {bodyFrom: 7, legRows: 6});
    const [bx, by] = s.faces(SF.BODY).front; s.rect(bx, by + 7, 8, 1, 'leather_d'); s.px(bx + 6, by + 9, 'steel');
    s.region(R.slops, 'stocking', 'stocking_d', 0.1); s.rect(R.slops[0], R.slops[1], 8, 1, 'breeches_d');
    return ['check', 'check_d', null, 'leather_d', null, 'leather', 'brass', 'shoe', 'shoe_d', 'brass', 'brass_d', hat, hat_d,
      'tan', 'tan_d', 'check', 'check_d'];
  },
  // a white linen cap, sleeves rolled high, a grey skirt and a wet white apron, chestnut hair
  washerwoman: function (s, R) {
    SF.villagerBase(s, {woman: true, skin: 'skin', skin_d: 'skin_d', skin_l: 'skin_l', hair: 'chestnut', hair_d: 'chestnut_d', eye: 'eye_brown',
      shirt: 'linen', shirt_d: 'linen_d', rolled: 3, legs: 'skirt_grey', legs_d: 'skirt_grey_d', skirt: true, highNeck: false});
    const [hat, hat_d] = SF.villagerHat(s, 'linen_cap');
    SF.apron(s, 'apron', 'apron_d', {bodyFrom: 5, bib: true, legRows: 10});
    for (const l of SF.LEGS) { const fr = s.faces(l).front; s.speckle(fr[0], fr[1] + 6, fr[2], 4, 'shirt_d', 0.3); }
    s.region(R.slops, 'skirt_grey', 'skirt_grey_d', 0.15); s.rect(R.slops[0], R.slops[1] + 2, 8, 1, 'skirt_grey_d');
    return ['linen', 'linen_d', null, 'apron_d', null, 'apron', 'apron', 'shoe', 'shoe_d', 'shoe_d', 'shoe', hat, hat_d,
      'skin', 'skin_d', 'linen', 'linen_d'];
  },
  // an old sailor ashore: white hair and beard, deep lines, a tarred low hat, a navy pea jacket over a blue striped
  // shirt, canvas slops
  old_salt: function (s, R) {
    SF.villagerBase(s, {skin: 'tan', skin_d: 'tan_d', skin_l: 'tan_l', hair: 'white_hair', hair_d: 'white_hair_d', beard: 'white_hair',
      brow: 'white_hair_d', shirt: 'white', shirt_d: 'shirt_d', rolled: 0, legs: 'canvas', legs_d: 'canvas_d'});
    const [hat, hat_d] = SF.villagerHat(s, 'tarred_hat');
    for (let r = 1; r < 11; r += 2) s.band(SF.BODY, r, 1, 'navy_l', 'navy', 0.15);
    const f = s.faces(SF.HEAD), [fx, fy] = f.front;
    s.px(fx, fy + 4, 'tan_d'); s.px(fx + 7, fy + 4, 'tan_d'); s.rect(fx + 2, fy + 2, 4, 1, 'tan_d');
    SF.longCoat(s, 'navy', 'navy_d', 'navy_l', 9, true);
    const j = s.faces(SF.JACKET), [jx, jy] = j.front; s.px(jx + 2, jy + 3, 'brass'); s.px(jx + 2, jy + 6, 'brass'); s.px(jx + 5, jy + 3, 'brass'); s.px(jx + 5, jy + 6, 'brass');
    SF.hands(s, 'tan', 'tan_d');
    for (const p of SF.PANTS) { s.band(p, 4, 4, 'canvas', 'canvas_d', 0.07); s.band(p, 7, 1, 'canvas_d'); }
    s.region(R.slops, 'canvas_l', 'canvas', 0.2); s.rect(R.slops[0], R.slops[1] + 2, 8, 1, 'canvas_d');
    return ['kerchief', 'kerchief_d', null, 'canvas_d', null, 'belt', 'belt_d', 'shoe', 'shoe_d', 'brass', 'brass_d', hat, hat_d,
      'tan', 'tan_d', 'navy', 'navy_d'];
  },
  // a red laced bodice over a white blouse, a brown skirt and a short white apron, a red ribbon in her ginger hair
  serving_maid: function (s, R) {
    SF.villagerBase(s, {woman: true, skin: 'pale', skin_d: 'pale_d', skin_l: 'skin_l', hair: 'ginger', hair_d: 'ginger_d', eye: 'eye',
      shirt: 'white', shirt_d: 'shirt_d', rolled: 7, legs: 'skirt_brown', legs_d: 'skirt_brown_d', skirt: true, highNeck: false});
    SF.villagerHat(s, 'hair_ribbon');
    const h = s.faces(SF.HEAD); s.band(SF.HEAD, 1, 1, 'bodice', 'bodice_d', 0.2); s.rect(h.back[0] + 3, h.back[1] + 2, 2, 2, 'bodice');
    for (const k of ['front', 'right', 'left', 'back']) { const r = s.faces(SF.BODY)[k]; s.rect(r[0], r[1] + 3, r[2], 7, 'bodice'); s.speckle(r[0], r[1] + 3, r[2], 7, 'bodice_d', 0.15); }
    const [bx, by] = s.faces(SF.BODY).front;
    for (let r = 4; r < 10; r += 2) { s.px(bx + 3, by + r, 'white'); s.px(bx + 4, by + r + 1, 'white'); }
    SF.apron(s, 'apron', 'apron_d', {bodyFrom: 10, legRows: 6});
    s.region(R.slops, 'skirt_brown', 'skirt_brown_d', 0.15); s.rect(R.slops[0], R.slops[1] + 2, 8, 1, 'skirt_brown_d');
    return ['bodice', 'bodice_d', null, 'apron_d', null, 'apron', 'apron', 'shoe', 'shoe_d', 'shoe_d', 'shoe', null, null,
      'pale', 'pale_d', 'white', 'shirt_d'];
  },
  // a yellow sou'wester and an open oilskin coat over a navy jersey, canvas trousers in tall black sea boots
  fisherman: function (s, R) {
    SF.villagerBase(s, {skin: 'skin', skin_d: 'skin_d', skin_l: 'skin_l', hair: 'hair', hair_d: 'hair_d', beard: 'hair',
      shirt: 'jersey', shirt_d: 'jersey_d', rolled: 0, legs: 'canvas', legs_d: 'canvas_d', highNeck: true});
    const [hat, hat_d] = SF.villagerHat(s, 'sou_wester');
    for (const r of [2, 5, 8]) s.speckle(...s.faces(SF.BODY).front.slice(0, 1), s.faces(SF.BODY).front[1] + r, 8, 1, 'jersey_d', 0.5);
    SF.longCoat(s, 'oilskin', 'oilskin_d', 'oilskin_l', 10, true);
    SF.hands(s, 'skin', 'skin_d');
    for (const l of SF.LEGS) { s.band(l, 6, 6, 'boot', 'boot_l', 0.1); s.rect(...s.faces(l).bottom, 'boot_d'); }
    for (const p of SF.PANTS) { s.band(p, 6, 2, 'boot', 'boot_l', 0.1); s.band(p, 6, 1, 'boot_l'); }
    s.region(R.slops, 'boot', 'boot_l', 0.15); s.rect(R.slops[0], R.slops[1], 8, 1, 'boot_l');
    return ['jersey', 'jersey_d', null, 'canvas_d', null, 'oilskin_d', 'oilskin', 'boot', 'boot_d', 'steel', 'steel_d', hat, hat_d,
      'skin', 'skin_d', 'oilskin', 'oilskin_d'];
  },
  // a child: a small red wool cap, a long oatmeal smock over bare shins, no beard
  child: function (s, R) {
    SF.villagerBase(s, {skin: 'skin', skin_d: 'skin_d', skin_l: 'skin_l', hair: 'hair', hair_d: 'hair_d', hairRows: 2,
      shirt: 'smock', shirt_d: 'smock_d', rolled: 0, legs: 'skin', legs_d: 'skin_d'});
    const [hat, hat_d] = SF.villagerHat(s, 'small_cap');
    SF.hands(s, 'skin', 'skin_d');
    const [bx, by] = s.faces(SF.BODY).front; s.rect(bx + 3, by, 2, 2, 'smock_d'); s.px(bx + 2, by + 6, 'smock_d'); s.px(bx + 5, by + 6, 'smock_d');
    for (const p of SF.PANTS) { s.band(p, 0, 5, 'smock', 'smock_d', 0.1); s.band(p, 4, 1, 'smock_d'); }
    s.region(R.slops, 'smock', 'smock_d', 0.15); s.rect(R.slops[0], R.slops[1] + 2, 8, 1, 'smock_d');
    return ['smock_d', 'smock_d', null, 'smock_d', null, 'bandana', 'bandana_d', 'shoe', 'shoe_d', 'shoe', 'shoe_d', hat, hat_d,
      'skin', 'skin_d', 'smock', 'smock_d'];
  }
};

SF.LIFE4_ROLES = ['chaplain', 'cooper', 'washerwoman', 'old_salt', 'serving_maid', 'fisherman', 'child'];
SF.LIFE4_SHEETS = [];
for (const r of [...SF.VILLAGER_ROLES, ...SF.LIFE4_ROLES]) {
  for (let look = 0; look < 3; look++) {
    const name = SF.villagerTexture(r, look);
    if (!SF[name]) SF[name] = () => SF.villagerSheet(r, look);
    if (look > 0 || SF.LIFE4_ROLES.includes(r)) SF.LIFE4_SHEETS.push(name);
  }
}
Object.assign(SF.VARIANTS, Object.fromEntries(SF.LIFE4_SHEETS.map(n => [n, 'sailor'])));

// --- LIFE5: the colours of the village geometry --------------------------------------------------------------------
// The sailor's model gains optional v_ bones (seafarer_models.js, SF.CHILD_BONES.sailor): skirt, bonnet, headscarf,
// shawl, apron bib, stoop, pipe, basket, long beard, and the children's small cap and smock. Their faces read 15 new
// patch slots after the sailor's 17 (SF.LIFE5_PATCHES; sailor.png keeps its 17, SF.PATCHES.sailor lists all 32 for the
// build) and seven new regions in corners no sailor-layout sheet used. A sheet that shows a bone paints them here, after
// its LIFE1/LIFE4 painter, through the sheet's own px, so a look's colour map recolours the skirt and the scarf too. A
// sheet with a head bone (bonnet, headscarf, small cap) clears the cap's regions and its fold slots (11, 12): the bone
// replaces the painted cap. SF.LIFE5_BONES is mob.village.VillagerOutfit's and mob.sailor.SailorLooks's table.
SF.LIFE5_PATCHES = ['lv_low', 'lv_low_d', 'lv_hat', 'lv_hat_d', 'lv_hat_l', 'lv_up', 'lv_up_d', 'lv_apron', 'lv_apron_d',
  'lv_beard', 'lv_beard_d', 'lv_small', 'lv_small_d', 'lv_basket', 'lv_basket_d'];
SF.PATCHES.sailor = SF.SAILOR_PATCHES.concat(SF.LIFE5_PATCHES);
Object.assign(SF.REGIONS.sailor, {
  skirt_front_r: [56, 35, 4, 8], skirt_front_l: [60, 35, 4, 8], skirt_top_front: [56, 43, 8, 4], skirt_top: [56, 47, 8, 1],
  skirt_side: [0, 0, 8, 8], hatcloth: [56, 0, 8, 4], beard: [56, 4, 8, 4]
});
Object.assign(SF.C, {wicker_d: [128, 92, 46], wicker: [168, 128, 70], crust: [176, 112, 52], crust_d: [134, 80, 36]});

// bone sets per role, looks 0, 1, 2 (short names: v_<name>; 'skirt' is v_skirt, v_skirt_right, v_skirt_left)
SF.LIFE5_BONES = {
  villager: [[], [], ['stoop']],
  fishwife: [['skirt', 'headscarf', 'shawl'], ['skirt', 'headscarf', 'shawl'], ['skirt', 'headscarf', 'shawl', 'stoop']],
  net_mender: [['stoop', 'beard_long'], ['stoop'], []],
  dockhand: [[], [], []],
  shipwright: [['apron_bib'], ['apron_bib'], ['apron_bib', 'stoop']],
  innkeeper: [[], [], ['stoop']],
  lamplighter: [[], [], ['stoop']],
  vendor: [['skirt', 'bonnet', 'basket'], ['skirt', 'bonnet', 'basket'], ['skirt', 'bonnet', 'basket', 'stoop']],
  chaplain: [[], [], []],
  cooper: [[], [], ['stoop']],
  washerwoman: [['skirt', 'headscarf', 'apron_bib'], ['skirt', 'headscarf', 'apron_bib'], ['skirt', 'headscarf', 'apron_bib', 'stoop']],
  old_salt: [['pipe', 'beard_long', 'stoop'], ['pipe', 'beard_long', 'stoop'], ['pipe']],
  serving_maid: [['skirt', 'bonnet'], ['skirt', 'bonnet'], ['skirt', 'bonnet']],
  fisherman: [[], [], ['stoop', 'beard_long']],
  child: [['cap_small', 'smock'], ['cap_small', 'smock'], ['cap_small', 'smock']],
  smith: [[], [], []],
  clerk: [[], [], []]
};
SF.LIFE5_SAILOR_BONES = [[], [], [], ['headscarf']];

// each role's colours for the slots, in its look-0 colour names (a look's map recolours them): low (skirt or smock),
// hat (cloth, shade, light; pattern 'check' or 'dots'; the cloth's speckle, else the shade), up (shawl or the back under a stoop), apron (bib and the apron
// over the skirt: rows of the skirt's front, stripe colour, wet speckle), beard, small (pipe or the basket's load), basket
SF.LIFE5_DRESS = {
  villager: {up: ['wc_brown', 'wc_brown_d']},
  fishwife: {low: ['skirt', 'skirt_d'], hat: ['scarf', 'scarf_d', 'scarf_l', 'check'], up: ['shawl', 'shawl_d'], apron: ['apron', 'apron_d', 7]},
  net_mender: {up: ['smock', 'smock_d'], beard: ['grey', 'grey_d']},
  shipwright: {up: ['workshirt', 'workshirt_d'], apron: ['leather', 'leather_d', 0]},
  innkeeper: {up: ['vest_red', 'vest_red_d']},
  lamplighter: {up: ['lamp', 'lamp_d']},
  vendor: {low: ['green', 'green_d'], hat: ['straw', 'green_d', 'straw_l', null, 'straw_d'], up: ['green', 'green_d'], apron: ['apron', 'apron_d', 7, 'green_l'],
    small: ['crust', 'crust_d'], basket: ['wicker', 'wicker_d']},
  cooper: {up: ['check', 'check_d']},
  washerwoman: {low: ['skirt_grey', 'skirt_grey_d'], hat: ['apron', 'apron_d', 'white'], up: ['linen', 'linen_d'], apron: ['apron', 'apron_d', 7, null, true]},
  old_salt: {up: ['navy', 'navy_d'], beard: ['white_hair', 'white_hair_d'], small: ['bone', 'grey_d']},
  serving_maid: {low: ['skirt_brown', 'skirt_brown_d'], hat: ['white', 'bodice', 'apron'], apron: ['apron', 'apron_d', 4]},
  fisherman: {up: ['oilskin', 'oilskin_d'], beard: ['hair', 'hair_d']},
  child: {low: ['smock', 'smock_d'], hat: ['bandana', 'bandana_d', 'bandana_l']}
};

SF.life5Slot = (s, name, c) => { const i = 17 + SF.LIFE5_PATCHES.indexOf(name); s.rect(56 + 2 * (i % 4), 16 + 2 * Math.floor(i / 4), 2, 2, c); };

// paints the LIFE5 slots and regions of sheet s for the bones `bones` in the colours `d`
SF.life5Paint = function (s, bones, d) {
  if (!bones.length) return;
  const R = SF.REGIONS.sailor;
  if (bones.some(b => b === 'bonnet' || b === 'headscarf' || b === 'cap_small')) {
    for (const r of [R.cap_brim, R.cap_crown, R.cap_top, R.cap_peak]) s.rect(...r, null);
    for (const i of [11, 12]) s.rect(56 + 2 * (i % 4), 16 + 2 * Math.floor(i / 4), 2, 2, null);
  }
  if (d.low) {
    const [c, cd] = d.low;
    SF.life5Slot(s, 'lv_low', c); SF.life5Slot(s, 'lv_low_d', cd);
    // the skirt's cloth: folds every other column, a darker hem row; the front halves carry the apron
    const cloth = r => { s.region(r, c, cd, 0.12); for (let x = r[0] + 1; x < r[0] + r[2]; x += 2) s.rect(x, r[1] + 1, 1, r[3] - 1, cd); s.rect(r[0], r[1] + r[3] - 1, r[2], 1, cd); };
    cloth(R.skirt_side); cloth(R.skirt_front_r); cloth(R.skirt_front_l);
    s.region(R.skirt_top_front, c, cd, 0.12); s.rect(...R.skirt_top, c);
    if (d.apron && d.apron[2]) {
      const [a, ad, rows, stripe, wet] = d.apron, x0 = R.skirt_front_r[0] + 1, y0 = R.skirt_front_r[1];
      s.rect(x0, y0, 6, rows, a); s.speckle(x0, y0, 6, rows, ad, 0.1);
      if (stripe) for (let x = x0; x < x0 + 6; x += 2) s.rect(x, y0, 1, rows, stripe);
      if (wet) s.speckle(x0, y0 + rows - 3, 6, 3, 'shirt_d', 0.35);
      s.rect(x0, y0 + rows - 1, 6, 1, ad);
      const t = R.skirt_top_front; s.rect(t[0] + 1, t[1] + 1, 6, 3, a); s.rect(t[0], t[1], 8, 1, ad);
      if (stripe) for (let x = t[0] + 1; x < t[0] + 7; x += 2) s.rect(x, t[1] + 1, 1, 3, stripe);
    }
  }
  if (d.hat) {
    const [c, cd, cl, pattern] = d.hat;
    SF.life5Slot(s, 'lv_hat', c); SF.life5Slot(s, 'lv_hat_d', cd); SF.life5Slot(s, 'lv_hat_l', cl);
    const r = R.hatcloth; s.region(r, c, d.hat[4] || cd, 0.15);
    for (let y = r[1]; y < r[1] + r[3]; y++) for (let x = r[0]; x < r[0] + r[2]; x++) {
      if (pattern === 'check' && (x + y) % 3 === 0) s.px(x, y, cl);
      if (pattern === 'dots' && (x * 2 + y) % 5 === 0) s.px(x, y, cl);
    }
  }
  if (d.up) { SF.life5Slot(s, 'lv_up', d.up[0]); SF.life5Slot(s, 'lv_up_d', d.up[1]); }
  if (d.apron) { SF.life5Slot(s, 'lv_apron', d.apron[0]); SF.life5Slot(s, 'lv_apron_d', d.apron[1]); }
  if (d.beard) {
    SF.life5Slot(s, 'lv_beard', d.beard[0]); SF.life5Slot(s, 'lv_beard_d', d.beard[1]);
    const r = R.beard; s.region(r, d.beard[0], d.beard[1], 0.3); s.rect(r[0] + 3, r[1], 2, 1, d.beard[1]);
  }
  if (d.small) { SF.life5Slot(s, 'lv_small', d.small[0]); SF.life5Slot(s, 'lv_small_d', d.small[1]); }
  if (d.basket) { SF.life5Slot(s, 'lv_basket', d.basket[0]); SF.life5Slot(s, 'lv_basket_d', d.basket[1]); }
};

SF.villagerSheetLife4 = SF.villagerSheet;
SF.villagerSheet = function (role, look) {
  const s = SF.villagerSheetLife4(role, look);
  SF.life5Paint(s, SF.LIFE5_BONES[role][look || 0], SF.LIFE5_DRESS[role] || {});
  return s;
};
SF.sailorLookLife4 = SF.sailorLook;
SF.sailorLook = function (n) {
  const s = SF.sailorLookLife4(n);
  if (n === 3) SF.life5Paint(s, SF.LIFE5_SAILOR_BONES[3], {hat: ['sl_scarf', 'sl_scarf_d', 'sl_scarf_l', 'dots']});
  return s;
};
// the sheets LIFE5 repaints (every sheet with a bone set); write them with node tools/paint_seafarer_skins.js
SF.LIFE5_SHEETS = [];
for (const role in SF.LIFE5_BONES) SF.LIFE5_BONES[role].forEach((b, look) => { if (b.length) SF.LIFE5_SHEETS.push(SF.villagerTexture(role, look)); });
SF.LIFE5_SHEETS.push('sailor_3');

// --- STR11: the town's smith and customs clerk ------------------------------------------------------------------
// Two roles of the town buildings (mob.village.VillageRole SMITH, CLERK), painted the LIFE4 way: SF.VILLAGER_EXTRA[role]
// paints look 0, SF.VILLAGER_LOOKS[role] the looks 1 and 2. Write them with
//   node tools/paint_seafarer_skins.js villager_smith villager_smith_1 villager_smith_2 villager_clerk villager_clerk_1 villager_clerk_2
Object.assign(SF.C, {
  soot_d: [52, 50, 52], soot: [78, 74, 76],
  frock_d: [70, 24, 34], frock: [98, 36, 48], frock_l: [128, 58, 68]
});

Object.assign(SF.VILLAGER_FACE, {smith: ['tan', 'hair_black', 'black'], clerk: ['pale', 'grey_l', 'grey']});

Object.assign(SF.VILLAGER_LOOKS, {
  smith: [{tone: 'pale', hair: ['ginger', 'ginger_d'], map: {soot: 'shirt_blue', soot_d: 'shirt_blue_d'}},
    {tone: 'dark', hair: ['grey', 'grey_d'], age: true, base: {beard: null, moustache: 'hair_black'}}],
  clerk: [{tone: 'tan', hair: ['chestnut', 'chestnut_d'], map: {grey_d: 'chestnut_d', frock: 'navy', frock_d: 'navy_d', frock_l: 'navy_l'}},
    {tone: 'dark', hair: ['hair_black', 'black'], age: true, map: {grey_d: 'black', frock: 'wc_brown', frock_d: 'wc_brown_d', frock_l: 'wc_brown_l'}}]
});

Object.assign(SF.VILLAGER_EXTRA, {
  // a shaven head and a black beard, a sooty shirt rolled to the shoulder, a long scorched leather apron with a bib,
  // breeches and stockings; soot on the bare forearms
  smith: function (s, R) {
    SF.villagerBase(s, {skin: 'tan', skin_d: 'tan_d', skin_l: 'tan_l', hair: 'hair_black', hair_d: 'black', beard: 'hair_black', brow: 'black',
      eye: 'eye_brown', hairRows: 1, backRows: 3, shirt: 'soot', shirt_d: 'soot_d', rolled: 3, legs: 'breeches', legs_d: 'breeches_d',
      stockings: 'stocking', stockings_d: 'stocking_d'});
    SF.villagerHat(s, 'none');
    const h = s.faces(SF.HEAD); s.rect(...h.top, 'tan'); s.speckle(...h.top, 'tan_d', 0.25); // shaven
    SF.hands(s, 'tan', 'tan_d');
    for (const a of SF.ARMS) s.speckle(...s.faces(a).front, 'soot_d', 0.1);
    SF.apron(s, 'leather_d', 'boot_l', {bodyFrom: 1, bib: true, legRows: 10});
    const [bx, by] = s.faces(SF.BODY).front;
    s.speckle(bx + 1, by + 2, 6, 10, 'soot_d', 0.18); s.px(bx + 2, by + 5, 'boot_d'); s.px(bx + 5, by + 9, 'boot_d');
    s.rect(bx, by + 7, 8, 1, 'belt_d'); s.px(bx + 4, by + 7, 'steel');
    for (const l of SF.LEGS) { const fr = s.faces(l).front; s.speckle(fr[0], fr[1], fr[2], 10, 'soot_d', 0.12); }
    s.region(R.slops, 'stocking', 'stocking_d', 0.1); s.rect(R.slops[0], R.slops[1], 8, 1, 'breeches_d');
    return [null, null, null, 'leather_d', null, 'leather', 'steel', 'shoe', 'shoe_d', 'steel', 'steel_d', null, null,
      'tan', 'tan_d', 'soot', 'soot_d'];
  },
  // powdered grey hair in a queue tied with black ribbon, a white stock, a buff waistcoat under a long claret frock
  // coat with brass buttons, buff breeches, white stockings
  clerk: function (s, R) {
    SF.villagerBase(s, {skin: 'pale', skin_d: 'pale_d', skin_l: 'skin_l', hair: 'grey_l', hair_d: 'grey', brow: 'grey_d', eye: 'eye',
      shirt: 'white', shirt_d: 'shirt_d', rolled: 0, legs: 'buff', legs_d: 'buff_d', stockings: 'white', stockings_d: 'shirt_d', highNeck: true});
    SF.villagerHat(s, 'none');
    const f = s.faces(SF.HEAD), bk = f.back;
    s.rect(bk[0] + 3, bk[1] + 5, 2, 3, 'grey_l'); s.px(bk[0] + 3, bk[1] + 5, 'black'); s.px(bk[0] + 4, bk[1] + 5, 'black');
    const b = s.faces(SF.BODY), [bx, by] = b.front;
    for (const k of ['front', 'right', 'left', 'back']) { const r = b[k]; s.rect(r[0], r[1] + 2, r[2], 8, 'buff'); s.speckle(r[0], r[1] + 2, r[2], 8, 'buff_d', 0.12); }
    s.rect(bx + 3, by, 2, 3, 'white'); s.px(bx + 3, by + 3, 'shirt_d'); s.px(bx + 4, by + 3, 'white');
    for (const r of [4, 6, 8]) s.px(bx + 4, by + r, 'brass');
    SF.longCoat(s, 'frock', 'frock_d', 'frock_l', 11, true);
    const j = s.faces(SF.JACKET), [jx, jy] = j.front;
    for (const r of [2, 4, 6]) { s.px(jx + 2, jy + r, 'brass'); s.px(jx + 5, jy + r, 'brass'); }
    s.rect(jx + 2, jy, 1, 2, 'frock_l'); s.rect(jx + 5, jy, 1, 2, 'frock_l'); // the lapels
    SF.hands(s, 'pale', 'pale_d');
    for (const sl of SF.SLEEVES) s.band(sl, 8, 1, 'white');
    for (const p of SF.PANTS) { s.band(p, 0, 5, 'frock', 'frock_d', 0.12); s.band(p, 4, 1, 'frock_d'); }
    s.rect(...s.faces(SF.RPANTS).left, null); s.rect(...s.faces(SF.LPANTS).right, null);
    s.region(R.slops, 'buff', 'buff_d', 0.15); s.rect(R.slops[0], R.slops[1] + 2, 8, 1, 'frock_d');
    return ['white', 'shirt_d', null, 'frock_d', null, 'buff', 'brass', 'shoe', 'shoe_d', 'brass', 'brass_d', null, null,
      'pale', 'pale_d', 'frock_l', 'frock_d'];
  }
});

SF.STR11_ROLES = ['smith', 'clerk'];
SF.STR11_SHEETS = [];
for (const r of SF.STR11_ROLES) {
  for (let look = 0; look < 3; look++) {
    const name = SF.villagerTexture(r, look);
    if (!SF[name]) SF[name] = () => SF.villagerSheet(r, look);
    SF.STR11_SHEETS.push(name);
  }
}
Object.assign(SF.VARIANTS, Object.fromEntries(SF.STR11_SHEETS.map(n => [n, 'sailor'])));
// --- the village watch (MOB7) -----------------------------------------------------------------------------------
// One sheet on the sailor's own model for the village watchman (mob.sailor.SailorLooks.WATCH, never rolled by a plain
// sailor): a weathered man with dark hair and stubble, a black cocked hat edged in brass with a white cockade (the cap's
// cubes), a dark blue-grey watch coat buttoned to the throat in two rows of brass, a broad brown belt with a brass buckle
// over it, the coat's skirts to the knee (the upper trousers layer), grey breeches, black shoes with brass buckles. The
// patch list keeps the sailor's order: neckerchief (0, 1) as the coat's collar, rope belt (2..6) as the leather belt,
// shoes (7, 8), buckles (9, 10), cap fold (11, 12) as the hat, skin (13, 14), cuffs (15, 16).
// Written with `node tools/paint_seafarer_skins.js sailor_watch`.
Object.assign(SF.C, {
  wt_coat_d: [24, 28, 38], wt_coat: [40, 46, 60], wt_coat_l: [62, 70, 88],
  wt_breeches_d: [86, 84, 80], wt_breeches: [116, 112, 106]
});
SF.sailorWatch = function () {
  const s = new SF.Sheet('sailor_watch'), R = SF.REGIONS.sailor;
  const f = SF.head(s, {skin: 'tan', skin_d: 'tan_d', skin_l: 'tan_l', hair: 'hair_black', hair_d: 'hair_d', brow: 'hair_black', hairRows: 2, backRows: 5});
  const [fx, fy] = f.front;
  s.speckle(fx + 1, fy + 5, 6, 3, 'tan_d', 0.45); s.rect(fx + 3, fy + 6, 2, 1, 'mouth');               // stubble
  for (const side of ['right', 'left']) { const [cx, cy] = SF.cheek(s, f, side); s.speckle(cx, cy + 5, 4, 3, 'tan_d', 0.4); }
  // the coat on the base layer: closed to the throat, two rows of brass buttons, the belt over the waist
  s.fill(SF.BODY, 'wt_coat', 'wt_coat_d', 0.12);
  const b = s.faces(SF.BODY), [bx, by] = b.front;
  s.rect(bx + 2, by, 4, 1, 'wt_coat_l');
  for (let r = 2; r < 7; r += 2) { s.px(bx + 2, by + r, 'brass'); s.px(bx + 5, by + r, 'brass'); }
  s.band(SF.BODY, 7, 2, 'belt', 'belt_d', 0.25);
  s.rect(bx + 3, by + 7, 2, 2, 'brass'); s.px(bx + 3, by + 8, 'brass_d');
  s.band(SF.BODY, 9, 3, 'wt_coat', 'wt_coat_d', 0.12);
  // the jacket layer: the coat's sides and back with the belt again, open in front over the base layer
  s.fill(SF.JACKET, 'wt_coat', 'wt_coat_d', 0.12);
  const j = s.faces(SF.JACKET), [jx, jy] = j.front;
  s.band(SF.JACKET, 7, 2, 'belt', 'belt_d', 0.25);
  s.rect(...j.top, null); s.rect(...j.bottom, null);
  s.rect(jx + 1, jy, 6, 12, null);
  s.column(j.back, 3, 9, 3, 'wt_coat_d'); s.column(j.back, 4, 9, 3, 'wt_coat_d');
  // sleeves: coat to the wrist with lighter turned-back cuffs and a brass button
  for (const a of SF.ARMS) { s.fill(a, 'wt_coat', 'wt_coat_d', 0.12); s.band(a, 8, 2, 'wt_coat_l'); }
  SF.hands(s, 'tan', 'tan_d');
  for (const sl of SF.SLEEVES) {
    s.fill(sl, 'wt_coat', 'wt_coat_d', 0.12); s.band(sl, 8, 2, 'wt_coat_l'); s.band(sl, 10, 2, null);
    s.rect(...s.faces(sl).bottom, null); s.px(s.faces(sl).front[0] + 1, s.faces(sl).front[1] + 8, 'brass');
  }
  // grey breeches to the shoes; the coat's skirts on the upper trousers layer
  for (const l of SF.LEGS) {
    s.fill(l, 'wt_breeches', 'wt_breeches_d', 0.1); s.band(l, 11, 1, 'shoe');
    s.rect(...s.faces(l).bottom, 'shoe_d'); s.column(s.faces(l).front, 2, 0, 9, 'wt_breeches_d');
  }
  for (const p of SF.PANTS) { s.band(p, 0, 4, 'wt_coat', 'wt_coat_d', 0.12); s.band(p, 3, 1, 'wt_coat_d'); }
  s.rect(...s.faces(SF.RPANTS).left, null); s.rect(...s.faces(SF.LPANTS).right, null);
  // the cocked hat: black felt, a brass edge on the brim, a white cockade at the front
  s.region(R.cap_brim, 'hat', 'hat_d', 0.2); s.rect(R.cap_brim[0], R.cap_brim[1] + 2, 8, 1, 'brass_d');
  s.px(R.cap_brim[0] + 3, R.cap_brim[1] + 1, 'cockade'); s.px(R.cap_brim[0] + 4, R.cap_brim[1] + 1, 'cockade');
  s.region(R.cap_crown, 'hat', 'hat_d', 0.15); s.rect(R.cap_crown[0], R.cap_crown[1] + 2, 8, 1, 'hat_l');
  s.region(R.cap_top, 'hat', 'hat_d', 0.12); s.rect(R.cap_top[0] + 3, R.cap_top[1] + 3, 2, 2, 'hat_l');
  s.region(R.cap_peak, 'hat_d', 'hat', 0.3); s.rect(R.cap_peak[0], R.cap_peak[1] + 1, 8, 1, 'brass_d');
  s.region(R.slops, 'wt_breeches', 'wt_breeches_d', 0.2); s.rect(R.slops[0], R.slops[1] + 2, 8, 1, 'wt_breeches_d');
  s.patches(['wt_coat_l', 'wt_coat_d', 'belt', 'belt_d', 'belt', 'brass', 'brass_d', 'shoe', 'shoe_d', 'brass', 'brass_d',
    'hat', 'hat_d', 'tan', 'tan_d', 'wt_coat_l', 'wt_coat_d']);
  return s;
};
SF.sailor_watch = () => SF.sailorWatch();
Object.assign(SF.VARIANTS, {sailor_watch: 'sailor'});
