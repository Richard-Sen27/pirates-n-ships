#!/usr/bin/env python3
"""Renders a schematic through the real block models and textures (REL8; art/README.md, "Textured renders (REL8)").

Usage:
    tools/.venv/bin/python tools/mc_render.py SCHEM --out PNG [--scale 24] [--turn 0..3] [--azimuth 45]
                                              [--elevation 35.26] [--cut Y] [--ss 2] [--mc-jar JAR]
    tools/.venv/bin/python tools/mc_render.py --self-test

Needs Pillow and numpy in the tools venv:
    python3 -m venv tools/.venv
    tools/.venv/bin/pip install -r tools/requirements.txt
(`tools/.venv/` is git-ignored). Single process, no JVM.

What it does, per block of a Sponge schematic (or a region dump of `world/structure/RegionSchematic`):

- **Block states.** The blockstate JSON is resolved as the game does: `variants` by property match (a property the
  schematic leaves out matches any value, preferring the default-like one: `shape=straight`, `waterlogged=false`, ...),
  the first model of a weighted list, `multipart` as the union of every part whose `when` holds (`OR`, `AND`, `a|b`).
  Panes, iron bars, fences and walls the schematic stores without their connection properties are connected to their
  neighbours the way the game would.
- **Models.** Parents are followed, `textures` merged and `#refs` resolved; every element (cuboid `from`/`to`, element
  `rotation` with `rescale`, `faces` with `uv`, face `rotation`, `tintindex`, `shade`, `cullface`) is turned by the
  variant's `x`/`y` (with `uvlock`) and drawn. Tints are fixed colours (plains grass and foliage, spruce and birch
  leaves, water). Animated textures show their first frame.
- **What the game draws apart from the block model.** Water (`minecraft:water` and `waterlogged=true`) is drawn as the
  fluid renderer does, at 14/16 of a block under open air, translucent and tinted. Chests and beds get stand-in models
  on their entity textures. A few of our block-entity parts (the helm's wheel, the cannon's barrel and quoin, the
  capstan's bars, the pump's handle, the bell) are drawn at rest from their stand-alone models (EXTRAS). Signs, skulls,
  banners and other entity-drawn blocks are left out and listed on stderr; entities are never drawn.
- **Missing assets.** A block without a blockstate or model is drawn as a magenta-and-black cube and listed on stderr.
- **Camera.** Orthographic, `azimuth` degrees from north towards east of the viewer (45 = the south-east corner, the
  old iso_render view), `elevation` degrees above the horizon (35.26 = true isometric, the old view), `scale` pixels
  for a vertical block edge. `turn` k turns the whole piece clockwise (seen from above) k quarter turns first, exactly
  as tools/iso_render.py and tools/store_banners.py turn their blocks, so the four corner views stay comparable.
- **Drawing.** Every face is a parallelogram on screen, so its 16x16 texture is mapped affinely (nearest texel, as the
  game's pixel look) into a z-buffer: opaque and cut-out faces first (texels with alpha below 0.1 are cut out, as the
  game's cutout layer), then translucent ones back to front, blended. Faces are shaded as the game does (top 1.0,
  north and south 0.8, east and west 0.6, bottom 0.5, slanted faces in between) and culled against full opaque
  neighbours by their `cullface`. `--ss` supersamples for smooth edges.

Vanilla assets are read from the Minecraft 1.21.1 client jar at render time and never copied into the repository:
`--mc-jar`, else the first of `~/.gradle/caches/neoformruntime/artifacts/minecraft_1.21.1_client.jar` and
`~/.gradle/caches/fabric-loom/1.21.1/minecraft-merged.jar` that exists (both appear after one Gradle build of the
project). Our assets come from `common/src/generated/resources/assets` (datagen) and `common/src/main/resources/assets`
(Blockbench exports, textures), in that order before the jar, like a resource pack.

`--self-test` renders a three-block piece (a log, a stair, a glass block) and checks the colours at known pixels.
"""
from __future__ import annotations

import argparse
import io
import json
import math
import sys
import zipfile
from pathlib import Path

try:
    import numpy as np
    from PIL import Image
except ImportError:  # pragma: no cover - the docstring says how to get them
    sys.exit("numpy and Pillow are missing: python3 -m venv tools/.venv && "
             "tools/.venv/bin/pip install -r tools/requirements.txt, then run tools/.venv/bin/python tools/mc_render.py")

sys.dont_write_bytecode = True
ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
from schem_to_structure import read_nbt, read_schematic  # noqa: E402

MC_JARS = (Path.home() / ".gradle/caches/neoformruntime/artifacts/minecraft_1.21.1_client.jar",
           Path.home() / ".gradle/caches/fabric-loom/1.21.1/minecraft-merged.jar")
MOD_ASSETS = (ROOT / "common/src/generated/resources/assets", ROOT / "common/src/main/resources/assets")

INVISIBLE = {"minecraft:air", "minecraft:cave_air", "minecraft:void_air", "minecraft:structure_void",
             "minecraft:barrier", "minecraft:light", "minecraft:moving_piston", "minecraft:jigsaw"}
# Drawn by the game as block entities only; left out (and listed) rather than shown as missing.
ENTITY_DRAWN = ("_sign", "_banner", "skull", "_head", "decorated_pot", "conduit", "shulker_box", "minecraft:bell",
                "end_portal", "end_gateway")
# Blocks that never hide their neighbours' faces although their model is a full cube.
SEE_THROUGH = ("glass", "leaves", "ice", "slime", "honey", "spawner", "barrier", "_pane", "iron_bars", "scaffolding",
               "mangrove_roots", "chorus")
TRANSLUCENT = ("water", "stained_glass", "minecraft:ice", "slime_block", "honey_block", "tinted_glass")

GRASS = (0x91, 0xBD, 0x59)
FOLIAGE = (0x77, 0xAB, 0x2F)
WATER = (0x3F, 0x76, 0xE4)
TINTS = (("spruce_leaves", (0x61, 0x99, 0x61)), ("birch_leaves", (0x80, 0xA7, 0x55)),
         ("mangrove_leaves", (0x92, 0xC6, 0x48)), ("leaves", FOLIAGE), ("vine", FOLIAGE), ("lily_pad", (0x20, 0x80, 0x30)),
         ("water", WATER), ("grass", GRASS), ("fern", GRASS), ("sugar_cane", GRASS), ("bush", GRASS),
         ("melon_stem", (0xE0, 0xC7, 0x1C)), ("pumpkin_stem", (0xE0, 0xC7, 0x1C)))
DEFAULTISH = {"false", "none", "straight", "bottom", "lower", "floor", "north", "y", "0", "1", "single", "empty",
              "ball", "head", "left", "low", "side", "true_up"}

DIRS = {"down": (0, -1, 0), "up": (0, 1, 0), "north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0),
        "east": (1, 0, 0)}
FACING_Y = {"north": 0, "east": 90, "south": 180, "west": 270}


def _corners(direction, f, t):
    """The face's corners in the texture's order: top left, top right, bottom right, bottom left, seen from outside."""
    x0, y0, z0 = f
    x1, y1, z1 = t
    return {
        "up": ((x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)),
        "down": ((x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)),
        "north": ((x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)),
        "south": ((x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)),
        "west": ((x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)),
        "east": ((x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)),
    }[direction]


def default_uv(direction, f, t):
    """The uv the game gives a face without one (FaceBakery), from the element's bounds in sixteenths."""
    x0, y0, z0 = f
    x1, y1, z1 = t
    return {
        "down": (x0, 16 - z1, x1, 16 - z0), "up": (x0, z0, x1, z1),
        "north": (16 - x1, 16 - y1, 16 - x0, 16 - y0), "south": (x0, 16 - y1, x1, 16 - y0),
        "west": (z0, 16 - y1, z1, 16 - y0), "east": (16 - z1, 16 - y1, 16 - z0, 16 - y0),
    }[direction]


def rot_x(deg):
    c, s = _cs(deg)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]], dtype=float)


def rot_y(deg):
    c, s = _cs(deg)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]], dtype=float)


def rot_z(deg):
    c, s = _cs(deg)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]], dtype=float)


def _cs(deg):
    if deg % 90 == 0:
        q = int(deg // 90) % 4
        return (1, 0, -1, 0)[q], (0, 1, 0, -1)[q]
    r = math.radians(deg)
    return math.cos(r), math.sin(r)


def state_rotation(x, y):
    """The blockstate's x/y rotation as the game builds it (ModelRotation: rotateYXZ(-y, -x, 0))."""
    return rot_y(-y) @ rot_x(-x)


def turn_matrix(k):
    """k quarter turns clockwise seen from above (north to east), as a blockstate y of 90k."""
    return rot_y(-90 * k)


def turn_pos(pos, size, k):
    """A block position after turning the piece clockwise k times (tools/store_banners.turn, iso_render.render)."""
    x, y, z = pos
    sx, _, sz = size
    depth = sz
    for i in range(k):
        x, z = depth - 1 - z, x
        depth = sx if i % 2 == 0 else sz
    return x, y, z


def parse_state(state):
    name, _, rest = state.partition("[")
    if ":" not in name:
        name = "minecraft:" + name
    props = {}
    if rest:
        for kv in rest.rstrip("]").split(","):
            if "=" in kv:
                k, v = kv.split("=", 1)
                props[k.strip()] = v.strip()
    return name, props


def split_id(rid, ns="minecraft"):
    if ":" in rid:
        return tuple(rid.split(":", 1))
    return ns, rid


# --------------------------------------------------------------------------------------------------- assets

class Assets:
    """Blockstates, models and textures: our assets first, then the vanilla client jar."""

    def __init__(self, mc_jar=None, roots=MOD_ASSETS):
        jar = Path(mc_jar) if mc_jar else next((p for p in MC_JARS if p.exists()), None)
        if jar is None or not jar.exists():
            sys.exit("no Minecraft 1.21.1 client jar: pass --mc-jar, or build the project once so Gradle caches "
                     + " or ".join(str(p) for p in MC_JARS))
        self.jar = zipfile.ZipFile(jar)
        self.names = set(self.jar.namelist())
        self.roots = [Path(r) for r in roots]
        self._json, self._models, self._textures = {}, {}, {}
        self.missing = {}       # block or asset -> why
        self.skipped = set()    # entity-drawn blocks left out

    def read(self, rel):
        for root in self.roots:
            p = root / rel
            if p.is_file():
                return p.read_bytes()
        name = "assets/" + rel
        return self.jar.read(name) if name in self.names else None

    def json(self, rel):
        if rel not in self._json:
            data = self.read(rel)
            self._json[rel] = json.loads(data) if data is not None else None
        return self._json[rel]

    def model(self, mid):
        """The model with its parents folded in: {'elements': [...] or None, 'textures': {...}} or None if missing."""
        if mid in self._models:
            return self._models[mid]
        ns, path = split_id(mid)
        if path.startswith("builtin/"):
            out = {"elements": None, "textures": {}, "builtin": path}
        else:
            data = self.json(f"{ns}/models/{path}.json")
            if data is None:
                out = None
            else:
                base = {"elements": None, "textures": {}}
                if "parent" in data:
                    base = self.model(data["parent"])
                if base is None:
                    out = None
                else:
                    textures = dict(base["textures"])
                    textures.update(data.get("textures", {}))
                    out = {"elements": data.get("elements", base["elements"]), "textures": textures,
                           "builtin": base.get("builtin"),
                           "ao": data.get("ambientocclusion", base.get("ao", True))}
        self._models[mid] = out
        return out

    def texture(self, tid):
        """RGBA uint8 array of a texture's first frame; a magenta-and-black checker when missing."""
        if tid in self._textures:
            return self._textures[tid]
        ns, path = split_id(tid)
        data = self.read(f"{ns}/textures/{path}.png")
        if data is None:
            self.missing[f"texture {ns}:{path}"] = "no such texture"
            arr = missing_texture()
        else:
            img = Image.open(io.BytesIO(data)).convert("RGBA")
            meta = self.read(f"{ns}/textures/{path}.png.mcmeta")
            if meta is not None:
                anim = json.loads(meta).get("animation")
                if anim is not None:
                    fw = anim.get("width", img.width)
                    fh = anim.get("height", fw if "width" in anim else img.width)
                    frames = anim.get("frames")
                    first = 0
                    if frames:
                        first = frames[0]["index"] if isinstance(frames[0], dict) else frames[0]
                    per_row = max(1, img.width // fw)
                    fx, fy = (first % per_row) * fw, (first // per_row) * fh
                    img = img.crop((fx, fy, fx + fw, fy + fh))
            arr = np.asarray(img, dtype=np.uint8).copy()
        self._textures[tid] = arr
        return arr

    # ----------------------------------------------------------------------------------------------- blockstates

    def parts(self, name, props):
        """[(model id, x, y, uvlock)] for a block state, or None when its blockstate is missing."""
        ns, path = split_id(name)
        bs = self.json(f"{ns}/blockstates/{path}.json")
        if bs is None:
            return None
        if "variants" in bs:
            best, best_score = None, -1
            for key, value in bs["variants"].items():
                pairs = [kv.split("=", 1) for kv in key.split(",") if "=" in kv]
                if any(k in props and props[k] != v for k, v in pairs):
                    continue
                score = sum(1 for k, v in pairs if k not in props and v in DEFAULTISH)
                if score > best_score:
                    best, best_score = value, score
            if best is None:
                return None
            return [_apply(best)]
        out = []
        for part in bs.get("multipart", []):
            when = part.get("when")
            if when is None or _holds(when, props):
                out.append(_apply(part["apply"]))
        return out


def _apply(value):
    v = value[0] if isinstance(value, list) else value
    return v["model"], v.get("x", 0), v.get("y", 0), v.get("uvlock", False)


def _holds(when, props):
    if "OR" in when:
        return any(_holds(w, props) for w in when["OR"])
    if "AND" in when:
        return all(_holds(w, props) for w in when["AND"])
    for k, v in when.items():
        options = str(v).lower().split("|")
        if k in props:
            if props[k] not in options:
                return False
        elif not any(o in ("false", "none") for o in options):
            return False
    return True


def missing_texture():
    arr = np.zeros((16, 16, 4), dtype=np.uint8)
    arr[..., 3] = 255
    for y in range(16):
        for x in range(16):
            if (x // 8 + y // 8) % 2 == 0:
                arr[y, x, :3] = (248, 0, 248)
    return arr


def tint_for(name):
    short = name.split(":", 1)[-1]
    for key, rgb in TINTS:
        if key in short:
            return rgb
    return (255, 255, 255)


# --------------------------------------------------------------------------------------------------- stand-ins

def _box(f, t, faces):
    return {"from": list(f), "to": list(t), "faces": faces}


def _chest_model():
    """A single chest on the entity texture (64 px; uv in sixteenths of it), front (lock) to the north."""
    def side(u0, v0, u1, v1):  # the entity texture's side strips are upside down
        return {"uv": [u0, v1, u1, v0], "texture": "#chest"}
    base = _box((1, 0, 1), (15, 10, 15), {
        "north": side(10.5, 8.25, 14, 10.75), "south": side(3.5, 8.25, 7, 10.75),
        "west": side(0, 8.25, 3.5, 10.75), "east": side(7, 8.25, 10.5, 10.75),
        "down": {"uv": [7, 4.75, 10.5, 8.25], "texture": "#chest"}})
    lid = _box((1, 10, 1), (15, 14, 15), {
        "up": {"uv": [7, 0, 10.5, 3.5], "texture": "#chest"},
        "north": side(10.5, 3.5, 14, 4.5), "south": side(3.5, 3.5, 7, 4.5),
        "west": side(0, 3.5, 3.5, 4.5), "east": side(7, 3.5, 10.5, 4.5)})
    lock = _box((7, 7, 0), (9, 11, 1), {d: {"uv": [0.25, 0.25, 0.75, 1.25], "texture": "#chest"}
                                         for d in ("north", "west", "east", "up", "down")})
    return [base, lid, lock]


def _bed_model(part):
    """One half of a bed on the entity texture, head end to the north (the facing)."""
    top = [1.5, 1.5, 5.5, 5.5] if part == "head" else [1.5, 7, 5.5, 11]
    faces = {"up": {"uv": top, "texture": "#bed"},
             "west": {"uv": [0, 1.5, 1.5, 5.5] if part == "head" else [0, 7, 1.5, 11], "texture": "#bed",
                      "rotation": 90},
             "east": {"uv": [5.5, 1.5, 7, 5.5] if part == "head" else [5.5, 7, 7, 11], "texture": "#bed",
                      "rotation": 270}}
    if part == "head":
        faces["north"] = {"uv": [1.5, 0, 5.5, 1.5], "texture": "#bed"}
    else:
        faces["south"] = {"uv": [5.5, 5.5, 9.5, 7], "texture": "#bed"}
    return [_box((0, 3, 0), (16, 9, 16), faces)]


def stand_in(name, props):
    """Parts for blocks the game draws as block entities, or None."""
    short = name.split(":", 1)[-1]
    y = FACING_Y.get(props.get("facing", "north"), 0)
    if short in ("chest", "trapped_chest"):
        return [({"elements": _chest_model(), "textures": {"chest": "minecraft:entity/chest/normal"}}, 0, y)]
    if short == "ender_chest":
        return [({"elements": _chest_model(), "textures": {"chest": "minecraft:entity/chest/ender"}}, 0, y)]
    if short.endswith("_bed"):
        colour = short[:-4]
        return [({"elements": _bed_model(props.get("part", "head")),
                  "textures": {"bed": f"minecraft:entity/bed/{colour}"}}, 0, y)]
    return None


# Block-entity parts the game draws at rest next to the block model: (block, condition, base model suffix,
# [(model template, dy in sixteenths)]); {wood} is the wood prefix of the block's own model.
EXTRAS = (
    ("pirates_n_ships:helm", lambda p: True, "_helm", [("pirates_n_ships:block/{wood}_helm_wheel", 0)]),
    ("pirates_n_ships:capstan", lambda p: True, "_capstan", [("pirates_n_ships:block/{wood}_capstan_bars", 0)]),
    ("pirates_n_ships:cannon", lambda p: p.get("part", "front") == "front", "_cannon_carriage",
     [("pirates_n_ships:block/{wood}_cannon_quoin", 0), ("pirates_n_ships:block/cannon_barrel", 0)]),
    ("pirates_n_ships:bilge_pump", lambda p: True, "_bilge_pump",
     [("pirates_n_ships:block/bilge_pump_rod", 0), ("pirates_n_ships:block/bilge_pump_handle", 0)]),
    ("pirates_n_ships:ships_bell", lambda p: True, None,
     [("pirates_n_ships:block/ships_bell_bell", "wall"), ("pirates_n_ships:block/ships_bell_clapper", "wall")]),
)


# --------------------------------------------------------------------------------------------------- the scene

class Face:
    __slots__ = ("pts", "uv", "tex", "tint", "translucent", "alpha", "both", "ao")

    def __init__(self, pts, uv, tex, tint, translucent=False, alpha=1.0, both=False):
        self.pts = np.asarray(pts, dtype=float)   # 4x3 world, texture order TL, TR, BR, BL
        self.uv = np.asarray(uv, dtype=float)     # 4x2 in sixteenths
        self.tex = tex                            # RGBA uint8 array
        self.tint = np.asarray(tint, dtype=float) / 255.0
        self.translucent = translucent
        self.alpha = alpha
        self.both = both
        self.ao = None                            # brightness at the four corners (smooth lighting), or None


class Scene:
    """Faces in world space (blocks are unit cubes at their integer positions), drawn by render()."""

    def __init__(self, assets, ao=True):
        self.assets = assets
        self.ao = ao
        self.faces = []
        self._full = {}

    # ----------------------------------------------------------------------------------------------- blocks

    def add_blocks(self, states, size=None, turn=0, offset=(0, 0, 0), keep=None, tint=None, fade=None):
        """Every block of `states` ({(x, y, z): state}) after turning the piece clockwise `turn` times (needs `size`)
        and moving it by `offset`. `keep(pos, state)` filters (the filtered-out blocks count as air, so a cut shows
        inside). Faces against full opaque neighbours are culled. `tint(name, props)` overrides the tint colours;
        `fade(pos, state)` below 1 draws that block translucent at that opacity (a sea floor fading out)."""
        a = self.assets
        blocks = {}
        for pos, state in states.items():
            name, props = parse_state(state)
            if name in INVISIBLE or (keep is not None and not keep(pos, state)):
                continue
            blocks[pos] = (name, props)
        for pos, (name, props) in blocks.items():
            _connect(name, props, pos, blocks, self._is_full)
        turn_m = turn_matrix(turn)
        for pos, (name, props) in blocks.items():
            neighbours = {d: blocks.get((pos[0] + v[0], pos[1] + v[1], pos[2] + v[2])) for d, v in DIRS.items()}
            if all(n is not None and self._is_full(*n) for n in neighbours.values()):
                continue
            tpos = turn_pos(pos, size, turn) if turn else pos
            base = np.array(tpos, dtype=float) + np.array(offset, dtype=float)
            water = name == "minecraft:water" or props.get("waterlogged") == "true" or name == "minecraft:bubble_column"
            if name not in ("minecraft:water", "minecraft:bubble_column"):
                def occludes(dx, dy, dz, pos=pos):
                    n = blocks.get((pos[0] + dx, pos[1] + dy, pos[2] + dz))
                    return n is not None and self._is_full(*n)
                opacity = fade(pos, states[pos]) if fade else 1.0
                for face in self._block_faces(name, props, neighbours, tint, occludes if self.ao else None):
                    face.pts = (face.pts - 0.5) @ turn_m.T + 0.5 + base
                    if opacity < 1.0:
                        face.translucent, face.alpha = True, max(0.0, opacity)
                    self.faces.append(face)
            if water:
                for face in self._water_faces(neighbours):
                    face.pts = (face.pts - 0.5) @ turn_m.T + 0.5 + base
                    self.faces.append(face)

    def _is_full(self, name, props):
        key = (name, tuple(sorted(props.items())))
        if key not in self._full:
            full = False
            if not any(s in name for s in SEE_THROUGH) and name != "minecraft:water":
                parts = self.assets.parts(name, props)
                for mid, *_ in parts or ():
                    model = self.assets.model(mid)
                    for el in (model or {}).get("elements") or ():
                        if el["from"] == [0, 0, 0] and el["to"] == [16, 16, 16] and not el.get("rotation"):
                            full = True
            self._full[key] = full
        return self._full[key]

    def _block_faces(self, name, props, neighbours, tint, occludes=None):
        a = self.assets
        if any(s in name for s in ENTITY_DRAWN):
            a.skipped.add(name)
            return []
        models = []
        special = stand_in(name, props)
        if special is not None:
            models = [(m, x, y, False) for m, x, y in special]
        else:
            parts = a.parts(name, props)
            if parts is None:
                a.missing[name] = "no blockstate"
                return _magenta_cube()
            for mid, x, y, uvlock in parts:
                model = a.model(mid)
                if model is None:
                    a.missing[name] = f"no model {mid}"
                    return _magenta_cube()
                if model["elements"] is None and model.get("builtin"):
                    a.missing[name] = f"built-in model {mid}"
                    return _magenta_cube()
                models.append((model, x, y, uvlock))
            models += self._extras(name, props, parts)
        colour = tint(name, props) if tint else tint_for(name)
        translucent = any(s in name for s in TRANSLUCENT)
        out = []
        for model, x, y, uvlock in models:
            if isinstance(model, tuple):  # an extra: (model, dy)
                model, dy = model
            else:
                dy = 0
            out += self._model_faces(model, x, y, uvlock, neighbours, colour, translucent, dy,
                                     occludes if model.get("ao", True) else None)
        return out

    def _extras(self, name, props, parts):
        out = []
        for block, cond, suffix, extras in EXTRAS:
            if block != name or not cond(props):
                continue
            wood = ""
            if suffix and parts:
                path = split_id(parts[0][0])[1].split("/")[-1]
                wood = path[:-len(suffix)] if path.endswith(suffix) else path.split(suffix)[0]
            y = FACING_Y.get(props.get("facing", "north"), 0)
            for template, dy in extras:
                mid = template.format(wood=wood)
                model = self.assets.model(mid)
                if model is None or model["elements"] is None:
                    self.assets.missing[f"{name} part"] = f"no model {mid}"
                    continue
                if dy == "wall":
                    dy = -1.2 if props.get("face") == "wall" else 0
                out.append(((model, dy), 0, y, False))
        return out

    def _model_faces(self, model, x, y, uvlock, neighbours, colour, translucent, dy=0, occludes=None):
        a = self.assets
        rot = state_rotation(x, y)
        out = []
        for el in model["elements"] or ():
            f = np.array(el["from"], dtype=float)
            t = np.array(el["to"], dtype=float)
            erot = el.get("rotation")
            for direction, face in el.get("faces", {}).items():
                tex_ref = face.get("texture")
                tid = _resolve(tex_ref, model["textures"])
                if tid is None:
                    a.missing[f"texture {tex_ref}"] = "unresolved reference"
                    tex = missing_texture()
                else:
                    tex = a.texture(tid)
                cull = face.get("cullface")
                if cull:
                    cv = np.rint(rot @ np.array(DIRS[cull], dtype=float)).astype(int)
                    cdir = next(d for d, v in DIRS.items() if tuple(cv) == v)
                    n = neighbours.get(cdir)
                    if n is not None and self._is_full(*n):
                        continue
                    if n is not None and n[0] == "minecraft:water" and translucent and "water" in n[0]:
                        continue
                pts = np.array(_corners(direction, f, t), dtype=float)
                if dy:
                    pts[:, 1] += dy
                if erot:
                    pts = _element_rotation(pts, erot)
                pts = (pts / 16.0 - 0.5) @ rot.T + 0.5
                uv = face.get("uv") or default_uv(direction, f, t)
                k = int(face.get("rotation", 0)) // 90
                if uvlock and (x or y):
                    final = _axis_dir(pts)
                    if final is not None:
                        lo, hi = pts.min(axis=0) * 16, pts.max(axis=0) * 16
                        uv, k = default_uv(final, lo, hi), 0
                        pts = np.array(_corners(final, lo / 16, hi / 16), dtype=float)
                u0, v0, u1, v1 = uv
                cw = [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]
                uvc = [cw[(i - k) % 4] for i in range(4)]
                shade = _shade(pts) if el.get("shade", True) else 1.0
                tint = colour if "tintindex" in face else (255, 255, 255)
                tint = tuple(c * shade for c in tint)
                face = Face(pts, uvc, tex, tint, translucent=translucent)
                if occludes is not None and el.get("shade", True):
                    face.ao = _ambient_occlusion(pts, occludes)
                out.append(face)
        return out

    def _water_faces(self, neighbours):
        a = self.assets
        tex = a.texture("minecraft:block/water_still")
        above = neighbours.get("up")
        covered = above is not None and (above[0] == "minecraft:water" or above[1].get("waterlogged") == "true")
        h = 1.0 if covered else 14.2 / 16
        out = []
        f, t = (0, 0, 0), (1, h, 1)
        for direction in ("up", "north", "south", "west", "east"):
            n = neighbours.get(direction)
            if n is not None and (n[0] == "minecraft:water" or n[1].get("waterlogged") == "true"
                                  or self._is_full(*n)):
                continue
            if direction == "up" and covered:
                continue
            pts = np.array(_corners(direction, f, t), dtype=float)
            uv = default_uv(direction, (0, 0, 0), (16, h * 16, 16))
            u0, v0, u1, v1 = uv
            shade = _shade(pts)
            out.append(Face(pts, [(u0, v0), (u1, v0), (u1, v1), (u0, v1)], tex,
                            tuple(c * shade for c in WATER), translucent=True))
        return out

    # ----------------------------------------------------------------------------------------------- quads

    def add_quad(self, pts, texture, uv=(0, 0, 16, 16), tint=(255, 255, 255), both=True, translucent=False,
                 alpha=1.0, shade=True):
        """A free textured quad (corners in texture order TL, TR, BR, BL), e.g. sail cloth; `both` draws its back."""
        pts = np.asarray(pts, dtype=float)
        tex = self.assets.texture(texture) if isinstance(texture, str) else texture
        u0, v0, u1, v1 = uv
        s = _shade(pts) if shade else 1.0
        self.faces.append(Face(pts, [(u0, v0), (u1, v0), (u1, v1), (u0, v1)], tex, tuple(c * s for c in tint),
                               translucent=translucent, alpha=alpha, both=both))

    # ----------------------------------------------------------------------------------------------- drawing

    def render(self, camera, ss=2, pad=4):
        """(RGBA image, at) where at(x, y, z) is a world point's pixel in the image."""
        right, down, toward, k = camera.axes()
        k_ss = k * ss
        faces = self.faces
        if not faces:
            return Image.new("RGBA", (1, 1)), (lambda x, y, z: (0.0, 0.0))
        pts = np.stack([f.pts for f in faces])                  # N x 4 x 3
        sx = pts @ right * k_ss
        sy = pts @ down * k_ss
        depth = pts @ toward
        pad_ss = pad * ss
        minx = math.floor(sx.min()) - pad_ss
        miny = math.floor(sy.min()) - pad_ss
        width = math.ceil(sx.max()) - minx + pad_ss
        height = math.ceil(sy.max()) - miny + pad_ss
        width += (-width) % ss
        height += (-height) % ss
        sx -= minx
        sy -= miny
        colour = np.zeros((height, width, 3), dtype=np.float32)
        alpha = np.zeros((height, width), dtype=np.float32)
        zbuf = np.full((height, width), -np.inf)

        normals = np.cross(pts[:, 3] - pts[:, 0], pts[:, 1] - pts[:, 0])
        facing = normals @ toward
        opaque, translucent = [], []
        for i, face in enumerate(faces):
            if facing[i] <= 1e-9 and not face.both:
                continue
            (translucent if face.translucent or face.alpha < 1.0 else opaque).append(i)
        centre = depth.mean(axis=1)
        translucent.sort(key=lambda i: (centre[i], i))
        for i in opaque:
            _raster(faces[i], sx[i], sy[i], depth[i], colour, alpha, zbuf, False)
        for i in translucent:
            _raster(faces[i], sx[i], sy[i], depth[i], colour, alpha, zbuf, True)

        if ss > 1:
            colour = colour.reshape(height // ss, ss, width // ss, ss, 3).mean(axis=(1, 3))
            alpha = alpha.reshape(height // ss, ss, width // ss, ss).mean(axis=(1, 3))
        safe = np.where(alpha > 0, alpha, 1)[..., None]
        rgb = np.clip(colour / safe * 255 + 0.5, 0, 255).astype(np.uint8)
        a8 = np.clip(alpha * 255 + 0.5, 0, 255).astype(np.uint8)
        img = Image.fromarray(np.dstack([rgb, a8]), "RGBA")

        def at(x, y, z):
            p = np.array((x, y, z), dtype=float)
            return (float(p @ right * k_ss - minx) / ss, float(p @ down * k_ss - miny) / ss)
        return img, at


def _raster(face, sx, sy, depth, colour, alpha, zbuf, blend):
    s0 = np.array((sx[0], sy[0]))
    su = np.array((sx[1] - sx[0], sy[1] - sy[0]))
    sv = np.array((sx[3] - sx[0], sy[3] - sy[0]))
    det = su[0] * sv[1] - su[1] * sv[0]
    if abs(det) < 1e-6:
        return
    h, w = zbuf.shape
    x0 = max(0, int(math.floor(sx.min() - 1)))
    x1 = min(w, int(math.ceil(sx.max() + 1)))
    y0 = max(0, int(math.floor(sy.min() - 1)))
    y1 = min(h, int(math.ceil(sy.max() + 1)))
    if x1 <= x0 or y1 <= y0:
        return
    xs = np.arange(x0, x1, dtype=float) + 0.5 - s0[0]
    ys = np.arange(y0, y1, dtype=float)[:, None] + 0.5 - s0[1]
    a = (xs * sv[1] - ys * sv[0]) / det
    b = (su[0] * ys - su[1] * xs) / det
    # Grow the face by half a pixel on every side so neighbouring faces meet without a seam; the z-buffer decides.
    ea = 0.5 / max(1e-6, math.hypot(*su))
    eb = 0.5 / max(1e-6, math.hypot(*sv))
    if blend:  # translucent faces must not overlap their neighbours, or the shared edge is blended twice
        inside = (a >= 0) & (a < 1) & (b >= 0) & (b < 1)
    else:
        inside = (a >= -ea) & (a <= 1 + ea) & (b >= -eb) & (b <= 1 + eb)
    if not inside.any():
        return
    a = np.clip(a, 0, 1)
    b = np.clip(b, 0, 1)
    d = depth[0] + a * (depth[1] - depth[0]) + b * (depth[3] - depth[0])
    uv = face.uv
    u = uv[0, 0] + a * (uv[1, 0] - uv[0, 0]) + b * (uv[3, 0] - uv[0, 0])
    v = uv[0, 1] + a * (uv[1, 1] - uv[0, 1]) + b * (uv[3, 1] - uv[0, 1])
    tex = face.tex
    th, tw = tex.shape[:2]
    # Nearest texel; nudge towards the texel's inside so an edge pixel never samples the neighbouring texel.
    ui = np.clip(np.floor(u / 16.0 * tw - 1e-6 * np.sign(uv[1, 0] - uv[0, 0] + uv[3, 0] - uv[0, 0])), 0, tw - 1).astype(int)
    vi = np.clip(np.floor(v / 16.0 * th - 1e-6 * np.sign(uv[3, 1] - uv[0, 1] + uv[1, 1] - uv[0, 1])), 0, th - 1).astype(int)
    texel = tex[vi, ui]
    ta = texel[..., 3].astype(np.float32) / 255.0
    zb = zbuf[y0:y1, x0:x1]
    rgb = texel[..., :3].astype(np.float32) / 255.0 * face.tint.astype(np.float32)
    if face.ao is not None:
        c = face.ao
        light = ((1 - a) * (1 - b) * c[0] + a * (1 - b) * c[1] + a * b * c[2] + (1 - a) * b * c[3]).astype(np.float32)
        rgb = rgb * light[..., None]
    if not blend:
        mask = inside & (ta >= 0.1) & (d >= zb - 1e-9)
        zb[mask] = d[mask]
        colour[y0:y1, x0:x1][mask] = rgb[mask]
        alpha[y0:y1, x0:x1][mask] = 1.0
    else:
        mask = inside & (ta > 0) & (d > zb + 1e-9)
        k = (ta * face.alpha)[mask][:, None]
        c = colour[y0:y1, x0:x1]
        al = alpha[y0:y1, x0:x1]
        c[mask] = rgb[mask] * k + c[mask] * (1 - k)
        al[mask] = k[:, 0] + al[mask] * (1 - k[:, 0])


def _ambient_occlusion(pts, occludes):
    """The game's smooth-lighting occlusion at a face's four corners (flat full light otherwise): each corner averages
    the cell in front of the face (open, 1.0) with its two side cells and the corner cell of the layer the face looks
    into, a full opaque block counting 0.2 and anything else 1.0 (both sides blocked: the corner counts as blocked).
    Faces flush with the block's side look into the neighbour's layer, the others into the block's own."""
    d = _axis_dir(pts)
    if d is None:
        return None
    n = DIRS[d]
    axis = next(i for i in range(3) if n[i])
    edge = pts[0][axis]
    flush = abs(edge - (1.0 if n[axis] > 0 else 0.0)) < 1e-6
    layer = [0, 0, 0]
    if flush:
        layer[axis] = n[axis]
    t1, t2 = [i for i in range(3) if i != axis]
    out = []
    for c in pts:
        s1 = 1 if c[t1] > 0.5 else -1
        s2 = 1 if c[t2] > 0.5 else -1
        a = list(layer)
        a[t1] += s1
        b = list(layer)
        b[t2] += s2
        k = list(layer)
        k[t1] += s1
        k[t2] += s2
        o1, o2 = occludes(*a), occludes(*b)
        oc = (o1 and o2) or occludes(*k)
        out.append((1.0 + sum(0.2 if o else 1.0 for o in (o1, o2, oc))) / 4)
    return np.array(out, dtype=np.float32)


def _resolve(ref, textures, depth=0):
    if ref is None or depth > 12:
        return None
    if ref.startswith("#"):
        return _resolve(textures.get(ref[1:]), textures, depth + 1)
    return ref


def _element_rotation(pts, erot):
    origin = np.array(erot.get("origin", (8, 8, 8)), dtype=float)
    angle = float(erot.get("angle", 0))
    axis = erot.get("axis", "y")
    m = {"x": rot_x, "y": rot_y, "z": rot_z}[axis](angle)
    out = (pts - origin) @ m.T
    if erot.get("rescale"):
        s = 1.0 / math.cos(math.radians(abs(angle))) if angle else 1.0
        scale = np.array([1.0 if axis == "x" else s, 1.0 if axis == "y" else s, 1.0 if axis == "z" else s])
        out = out * scale
    return out + origin


def _axis_dir(pts):
    n = np.cross(pts[3] - pts[0], pts[1] - pts[0])
    length = np.linalg.norm(n)
    if length < 1e-9:
        return None
    n = n / length
    for d, v in DIRS.items():
        if np.dot(n, v) > 0.999:
            return d
    return None


def _shade(pts):
    """The game's directional shade for a face's normal (Forge's diffuse formula; exact for the six directions)."""
    n = np.cross(pts[3] - pts[0], pts[1] - pts[0])
    length = np.linalg.norm(n)
    if length < 1e-12:
        return 1.0
    x, y, z = n / length
    return float(min(1.0, x * x * 0.6 + y * y * ((3 + y) / 4) + z * z * 0.8))


def _magenta_cube():
    tex = missing_texture()
    out = []
    for d in DIRS:
        pts = np.array(_corners(d, (0, 0, 0), (1, 1, 1)), dtype=float)
        s = _shade(pts)
        out.append(Face(pts, [(0, 0), (16, 0), (16, 16), (0, 16)], tex, (255 * s,) * 3))
    return out


def _connect(name, props, pos, blocks, is_full):
    """Panes, bars, fences and walls stored without their connections connect to their neighbours as in the game."""
    short = name.split(":", 1)[-1]
    if short.endswith("_pane") or short == "iron_bars":
        family = lambda n: n.endswith("_pane") or n.endswith("iron_bars") or n.endswith("_wall")  # noqa: E731
    elif short.endswith("_fence"):
        family = lambda n: n.endswith("_fence") or n.endswith("_fence_gate")  # noqa: E731
    elif short.endswith("_wall"):
        family = lambda n: n.endswith("_wall") or n.endswith("_pane") or n.endswith("_fence_gate")  # noqa: E731
    else:
        return
    if "north" in props:
        return
    for d in ("north", "east", "south", "west"):
        v = DIRS[d]
        n = blocks.get((pos[0] + v[0], pos[1] + v[1], pos[2] + v[2]))
        joined = n is not None and (family(n[0]) or is_full(*n))
        if short.endswith("_wall"):
            props[d] = "low" if joined else "none"
        else:
            props[d] = "true" if joined else "false"
    if short.endswith("_wall"):
        props.setdefault("up", "true")


class Camera:
    def __init__(self, scale=24.0, azimuth=45.0, elevation=math.degrees(math.atan(1 / math.sqrt(2)))):
        self.scale, self.azimuth, self.elevation = scale, azimuth, elevation

    def axes(self):
        a, e = math.radians(self.azimuth), math.radians(self.elevation)
        # viewer towards (sin a, ., cos a) on the ground: 45 = south-east (+x, +z)
        toward = np.array((math.sin(a) * math.cos(e), math.sin(e), math.cos(a) * math.cos(e)))
        right = np.array((math.cos(a), 0.0, -math.sin(a)))
        down = np.array((math.sin(a) * math.sin(e), -math.cos(e), math.cos(a) * math.sin(e)))
        # scale is the vertical block edge's length; straight down (a map) it is a block's width
        return right, down, toward, self.scale / math.cos(e) if math.cos(e) > 0.2 else self.scale


def report(assets, out=sys.stderr):
    for name, why in sorted(assets.missing.items()):
        print(f"mc_render: magenta cube or texture for {name} ({why})", file=out)
    if assets.skipped:
        print("mc_render: left out (drawn by the game as block entities): " + ", ".join(sorted(assets.skipped)),
              file=out)


def load_schem(path):
    data = read_schematic(read_nbt(Path(path).read_bytes()))
    return data["states"], data["size"]


def render_states(states, size, assets, scale=24, turn=0, cut=None, ss=2, azimuth=45.0, elevation=None):
    scene = Scene(assets)
    scene.add_blocks(states, size, turn=turn, keep=(lambda p, s: p[1] <= cut) if cut is not None else None)
    cam = Camera(scale, azimuth) if elevation is None else Camera(scale, azimuth, elevation)
    return scene.render(cam, ss=ss)


# --------------------------------------------------------------------------------------------------- self-test

def self_test(assets):
    """Three blocks in a row along x: a spruce log (axis y), a spruce stair facing west, a glass block."""
    states = {(0, 0, 0): "minecraft:spruce_log[axis=y]",
              (2, 0, 0): "minecraft:spruce_stairs[facing=west,half=bottom,shape=straight,waterlogged=false]",
              (4, 0, 0): "minecraft:glass"}
    scene = Scene(assets)
    scene.add_blocks(states, (5, 1, 1))
    img, at = scene.render(Camera(32), ss=1)
    px = img.load()
    log_top = assets.texture("minecraft:block/spruce_log_top")
    log_side = assets.texture("minecraft:block/spruce_log")
    planks = assets.texture("minecraft:block/spruce_planks")
    glass = assets.texture("minecraft:block/glass")
    failures = []

    def expect(label, point, texture, uv, shade):
        x, y = at(*point)
        got = px[int(x), int(y)]
        tex = texture[int(uv[1] / 16 * texture.shape[0]), int(uv[0] / 16 * texture.shape[1])]
        want = tuple(int(c * shade / 255 * 255 + 0.5) for c in tex[:3])
        if any(abs(g - w) > 1 for g, w in zip(got[:3], want)) or got[3] != 255:
            failures.append(f"{label}: pixel {got} at ({x:.1f}, {y:.1f}), expected {want}")

    # The log: end grain on top (shade 1.0), bark on the south (0.8) and east (0.6) faces.
    expect("log top", (0.53, 1.0, 0.47), log_top, (8.5, 7.5), 1.0)
    expect("log south", (0.47, 0.53, 1.0), log_side, (7.5, 7.5), 0.8)
    expect("log east", (1.0, 0.53, 0.47), log_side, (8.5, 7.5), 0.6)
    # The stair facing west (turned 180, uv locked): its high step on the west half, the low step's top at half
    # height on the east half, the texture laid on as if unturned.
    expect("stair high step", (2.22, 1.0, 0.53), planks, (3.5, 8.5), 1.0)
    expect("stair low step", (2.78, 0.5, 0.53), planks, (12.5, 8.5), 1.0)
    expect("stair south side", (2.25, 0.25, 1.0), planks, (4.0, 12.0), 0.8)
    # The glass: a frame texel is drawn, the clear middle shows nothing behind it.
    expect("glass frame", (4.03, 0.5, 1.0), glass, (0.4, 8.0), 0.8)
    x, y = at(4.5, 0.5, 1.0)
    if px[int(x), int(y)][3] != 0:
        failures.append(f"glass middle: pixel {px[int(x), int(y)]}, expected clear")
    if assets.missing:
        failures.append(f"missing assets: {assets.missing}")
    for f in failures:
        print("FAIL " + f)
    print(f"self-test: {8 - len(failures)} of 8 checks passed" if len(failures) <= 8 else "self-test failed")
    return 1 if failures else 0


def main(argv):
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("schem", type=Path, nargs="?", help="Sponge schematic (.schem) or region dump")
    parser.add_argument("--out", type=Path, help="PNG to write")
    parser.add_argument("--scale", type=float, default=24, help="pixels for a vertical block edge (default 24)")
    parser.add_argument("--turn", type=int, default=0, help="quarter turns clockwise first (0..3: SE, NE, NW, SW)")
    parser.add_argument("--azimuth", type=float, default=45.0, help="viewer's bearing, degrees from north (45: SE)")
    parser.add_argument("--elevation", type=float, default=None, help="degrees above the horizon (default 35.26)")
    parser.add_argument("--cut", type=int, default=None, help="leave out rows above this y")
    parser.add_argument("--ss", type=int, default=2, help="supersampling factor (default 2)")
    parser.add_argument("--mc-jar", type=Path, default=None, help="Minecraft 1.21.1 client jar (default: auto)")
    parser.add_argument("--self-test", action="store_true", help="render three blocks and check known pixels")
    args = parser.parse_args(argv)
    assets = Assets(args.mc_jar)
    if args.self_test:
        return self_test(assets)
    if not args.schem or not args.out:
        parser.error("give a schematic and --out")
    states, size = load_schem(args.schem)
    img, _ = render_states(states, size, assets, args.scale, args.turn, args.cut, args.ss, args.azimuth,
                           args.elevation)
    img.save(args.out, optimize=True)
    report(assets)
    print(f"{args.out}: {img.width}x{img.height}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
