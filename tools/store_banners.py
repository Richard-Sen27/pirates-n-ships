#!/usr/bin/env python3
"""Builds the store page's section banners (REL2; docs/releasing.md, "Store banners").

Usage:
    tools/.venv/bin/python tools/store_banners.py            rebuild every banner into docs/release/images/
    tools/.venv/bin/python tools/store_banners.py --check    rebuild into memory and fail when a committed PNG differs
    tools/.venv/bin/python tools/store_banners.py --only hero,coast

Needs Pillow and numpy, which the system Python lacks: make the venv once with
    python3 -m venv tools/.venv
    tools/.venv/bin/pip install -r tools/requirements.txt
(`tools/.venv/` is git-ignored), and the Minecraft 1.21.1 client jar, which one Gradle build of the project caches
(`--mc-jar` names another; tools/mc_render.py lists where it looks). Byte-exact `--check` holds for the pinned
Pillow and numpy versions of tools/requirements.txt.

Every banner is 1280x400 (the hero 1280x640) and is made of four layers:

1. **The picture.** When the human's screenshot `docs/release/screenshots/<shot>.png` exists (the names are the
   README's "Screenshots" list, mapped per banner in BANNERS below), it is used. Otherwise the banner's stand-in is
   built from what the repository has: a ship schematic from `art/schematics/` drawn through the game's real block
   models and textures by `tools/mc_render.py` (REL8; with sail cloth between yard pairs on the sail texture, a
   painted sky and sea, foam at the waterline), a port's camp from a region dump under `art/schematics/regions/`
   reshaped into an island and drawn the same way, its water textured near the beach and fading into the painted
   sea, a GUI render on a painted plank table, or render sprites keyed off their flat backdrop. No stand-in shows a
   source image's backdrop or its straight edges (`render`, a plain crop, is only for pictures without a backdrop).
2. **A cover crop** to the banner's size round the spec's focus point (fractions of the picture).
3. **The grade:** a light warm tint towards the Almanac's leather and parchment, a vignette, and a darker band on the
   title's side so the title reads on any picture.
4. **The title** in IM FELL English SC (`art/fonts/IMFeENsc28P.ttf`, SIL Open Font License, `art/fonts/OFL.txt`) in
   bone white with a soft shadow, a thin brass rule under it with diamond ends, and brass corner brackets: the
   Almanac's colours (`textures/item/palette.png`: bone, brass, brass_dark, leather_dark).

Output is deterministic (fixed seeds, no timestamps in the PNGs), so a rebuild of an unchanged spec gives the same
bytes and `--check` can hold the committed images to the spec.
"""
from __future__ import annotations

import argparse
import io
import math
import random
import sys
from pathlib import Path

try:
    import numpy as np
    from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont
except ImportError:  # pragma: no cover - the docstring says how to get it
    sys.exit("Pillow is missing: python3 -m venv tools/.venv && tools/.venv/bin/pip install pillow, "
             "then run tools/.venv/bin/python tools/store_banners.py")

sys.dont_write_bytecode = True
ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
import iso_render  # noqa: E402  (same folder; turning block states)
import mc_render  # noqa: E402  (same folder; the block-model renderer)
from schem_to_structure import read_nbt, read_schematic  # noqa: E402

OUT = ROOT / "docs/release/images"
SHOTS = ROOT / "docs/release/screenshots"
FONT = ROOT / "art/fonts/IMFeENsc28P.ttf"
SCHEMATICS = ROOT / "art/schematics"
RENDERS = ROOT / "art/renders"
REGIONS = ROOT / "art/schematics/regions"
SUPERSAMPLE = 2

# The Almanac's colours (textures/item/palette.png).
BONE = (228, 218, 188)
BRASS = (198, 150, 58)
BRASS_LIGHT = (238, 204, 112)
BRASS_DARK = (134, 94, 34)
LEATHER_DARK = (78, 44, 24)
INK = (26, 24, 28)

# The cloth's tint: white is the undyed canvas of textures/block/sail_cloth.png, as the game draws an undyed sail.
SAIL = (255, 255, 255)
SAIL_TEXTURE = "pirates_n_ships:block/sail_cloth"
SAIL_FOOT_TEXTURE = "pirates_n_ships:block/sail_cloth_foot"
_ASSETS = []


def assets():
    """The block models and textures (tools/mc_render.py): the vanilla client jar plus our assets, loaded once."""
    if not _ASSETS:
        _ASSETS.append(mc_render.Assets(MC_JAR[0] if MC_JAR else None))
    return _ASSETS[0]


MC_JAR = []


# --------------------------------------------------------------------------------------------------- the spec

def ship(schem, view=0, waterline=2, sails=True, sail_colour=SAIL, cut=None, flood=None, heel=0.0, scale=26,
         second=None, smoke=(), ship_x=0.5, seed=1):
    """A ship scene: `schem` under art/schematics, seen from corner `view` (0..3 = SE, NE, NW, SW, as iso_render),
    blocks below `waterline` hidden under the sea, sails between yard pairs, `cut` hides rows above a y (to look
    inside), `flood` fills the hold's air up to that y with water, `heel` tilts the picture in degrees, `second` is
    another (schem, dx, dz, quarter turns) drawn in the same scene, `smoke` is a list of (fx, fy, radius) puffs,
    `ship_x` where the ship's middle sits across the scene (the scene takes the banner's shape, so the title's side
    stays open)."""
    return {"kind": "ship", "schem": schem, "view": view, "waterline": waterline, "sails": sails,
            "sail_colour": sail_colour, "cut": cut, "flood": flood, "heel": heel, "scale": scale, "second": second,
            "smoke": smoke, "ship_x": ship_x, "seed": seed}


def render(path, box=None):
    """A committed render under art/renders, optionally cropped to `box` (fractions: left, top, right, bottom)."""
    return {"kind": "render", "path": path, "box": box}


def sprites(backdrop, items):
    """Render sprites keyed off their flat backdrop and set onto `backdrop` (another picture spec): `items` are
    (path, crop box in pixels, centre fx, baseline fy, height as a fraction of the banner)."""
    return {"kind": "sprites", "backdrop": backdrop, "items": items}


def island(region, view=0, scale=10, centre=(0.62, 0.62), height=0.95, land=6.0, shallows=5.0, sea=12.0, seed=1):
    """A port's camp as an island: `region` is a region dump under art/schematics/regions (the structure on its flat
    test beach, tools/render_generated_structure.py's input), drawn through the block models from corner `view` at
    `scale`. The beach is cut back to `land` blocks (plus a ragged, seeded wobble) round the camp's own blocks and
    slopes down under the water over `shallows` blocks; the sea is drawn as textured water that fades into the
    banner's own painted sea over `sea` blocks, with foam along the shore. The scene is set at `centre` (fractions of
    the scene), `height` the island picture's height as a fraction of the scene's."""
    return {"kind": "island", "region": region, "view": view, "scale": scale, "centre": centre, "height": height,
            "land": land, "shallows": shallows, "sea": sea, "seed": seed}


def table_book(path, centre=(0.36, 0.52), height=0.86, tilt=-3.0):
    """A render keyed off its flat backdrop (the Almanac's open spread) lying on a painted dark plank table."""
    return {"kind": "table_book", "path": path, "centre": centre, "height": height, "tilt": tilt}


# Each banner: file name, title, size, the README screenshot that replaces the stand-in, the stand-in picture, the
# focus (fractions of the picture the crop centres on), the zoom (1 = the largest crop that fits) and the title side.
BANNERS = [
    {"name": "hero", "title": "Pirates 'n' Ships", "subtitle": "Build her. Sail her. Keep her afloat.",
     "size": (1280, 640), "shot": "hero-sloop-under-sail",
     "picture": ship("pirate_brig_armed", view=1, waterline=3, scale=24, heel=-4, ship_x=0.72, seed=7),
     "focus": (0.5, 0.5), "zoom": 1.0, "side": "left"},
    {"name": "build", "title": "Build Her", "size": (1280, 400), "shot": "first-hull",
     "picture": ship("starter_sloop", view=2, waterline=1, sails=False, cut=6, scale=30, ship_x=0.38, seed=2),
     "focus": (0.5, 0.5), "zoom": 1.0, "side": "right"},
    {"name": "sail", "title": "Sail Her", "size": (1280, 400), "shot": "heeling-at-the-wheel",
     "picture": ship("starter_sloop", view=3, waterline=2, scale=34, heel=5, ship_x=0.68, seed=3),
     "focus": (0.62, 0.48), "zoom": 1.25, "side": "left"},
    {"name": "afloat", "title": "Keep Her Afloat", "size": (1280, 400), "shot": "flooding-and-pump",
     "picture": ship("pirate_brig_armed", view=3, waterline=1, sails=False, cut=4, flood=3, scale=30, ship_x=0.36,
                     seed=4),
     "focus": (0.5, 0.5), "zoom": 1.0, "side": "right"},
    {"name": "crew", "title": "Crew and Orders", "size": (1280, 400), "shot": "crew-at-work",
     "picture": sprites(ship("starter_sloop", view=1, waterline=2, scale=30, ship_x=0.45, seed=5), [
         ("crew_member.png", (0, 0, 360, 480), 0.60, 0.97, 0.80),
         ("anim_crew_work.png", (0, 0, 200, 300), 0.72, 0.97, 0.74),
         ("crew_member.png", (360, 0, 720, 480), 0.84, 0.97, 0.80),
     ]),
     "focus": (0.5, 0.5), "zoom": 1.0, "side": "left"},
    {"name": "guns", "title": "Guns and Blades", "size": (1280, 400), "shot": "broadside",
     "picture": ship("pirate_brig_armed", view=0, waterline=3, scale=28, second=("navy_brig_armed", 24, 2, 2),
                     ship_x=0.64, smoke=((0.62, 0.55, 40), (0.66, 0.50, 50), (0.70, 0.57, 35)), seed=6),
     "focus": (0.5, 0.5), "zoom": 1.0, "side": "left"},
    {"name": "coast", "title": "The Coast", "size": (1280, 400), "shot": "harbour-village",
     "picture": island("pirate_island_smoke.schem", view=0, scale=12, land=4, centre=(0.64, 0.62), height=0.8,
                       seed=8),
     "focus": (0.5, 0.5), "zoom": 1.0, "side": "left"},
    {"name": "almanac", "title": "The Captain's Almanac", "size": (1280, 400), "shot": "almanac-open",
     "picture": table_book("captains_almanac_screen.png", centre=(0.225, 0.5), height=0.72, tilt=-4.0),
     "focus": (0.5, 0.5), "zoom": 1.0, "side": "right"},
]


# --------------------------------------------------------------------------------------------------- ship scenes

def load_states(schem):
    data = read_schematic(read_nbt((SCHEMATICS / f"{schem}.schem").read_bytes()))
    states = {pos: s for pos, s in data["states"].items() if s.split("[", 1)[0] not in iso_render.SKIP}
    return states, data["size"]


def turn(states, size, k):
    """The blocks turned clockwise k times, as iso_render.render turns them."""
    sx, _, sz = size
    out = {}
    for (x, y, z), state in states.items():
        X, Z, depth = x, z, sz
        for i in range(k):
            X, Z = depth - 1 - Z, X
            depth = sx if i % 2 == 0 else sz
        out[(X, y, Z)] = iso_render.turned(state, k)
    return out


def add_sails(scene, blocks, tint, offset=(0, 0, 0)):
    """Cloth between every two yard rows that share a line (a square sail is set between two yards), bellied out, on
    the game's sail texture (one copy per block, the frayed foot on the bottom block), both faces drawn."""
    rows = {}
    for (x, y, z), state in blocks.items():
        if state.split("[", 1)[0] == "pirates_n_ships:yard":
            axis = iso_render.props(state).get("axis", "x")
            line = (axis, z if axis == "x" else x)
            rows.setdefault(line, {}).setdefault(y, set()).add(x if axis == "x" else z)
    ox, oy, oz = offset
    for (axis, fixed), levels in sorted(rows.items()):
        ys = sorted(levels)
        for low, high in zip(ys, ys[1:]):
            span = sorted(levels[low] & levels[high])
            if not span:
                continue
            top, bottom = high + 0.5, low + 0.5
            steps = 2 * (high - low)
            for i in range(steps):
                yt, yb = top - i * 0.5, top - (i + 1) * 0.5
                bt = 0.45 * math.sin(math.pi * (yt - bottom) / (top - bottom))
                bb = 0.45 * math.sin(math.pi * (yb - bottom) / (top - bottom))
                texture = SAIL_FOOT_TEXTURE if i >= steps - 2 else SAIL_TEXTURE
                v0 = (i % 2) * 8
                for a in span:
                    if axis == "x":
                        pts = ((a, yt, fixed + 0.5 + bt), (a + 1, yt, fixed + 0.5 + bt),
                               (a + 1, yb, fixed + 0.5 + bb), (a, yb, fixed + 0.5 + bb))
                    else:
                        pts = ((fixed + 0.5 + bt, yt, a + 1), (fixed + 0.5 + bt, yt, a),
                               (fixed + 0.5 + bb, yb, a), (fixed + 0.5 + bb, yb, a + 1))
                    scene.add_quad([(px + ox, py + oy, pz + oz) for px, py, pz in pts], texture,
                                   uv=(0, v0, 16, v0 + 8), tint=tint)


def flood_cells(states, level):
    """Water in the hold: air cells up to `level` between the hull's sides on both axes."""
    cells = {}
    solid = set(states)
    xs = sorted({p[0] for p in solid})
    zs = sorted({p[2] for p in solid})
    for y in range(0, level + 1):
        for z in zs:
            row = [x for x in xs if (x, y, z) in solid]
            if len(row) < 2:
                continue
            for x in range(min(row) + 1, max(row)):
                if (x, y, z) in solid:
                    continue
                col = [zz for zz in zs if (x, y, zz) in solid]
                if col and min(col) < z < max(col):
                    cells[(x, y, z)] = "minecraft:water"
    return cells


def sky_and_sea(width, height, horizon, seed):
    """A painted backdrop: dusk sky over a dark sea, with wave glints that thicken towards the viewer."""
    img = Image.new("RGB", (width, height))
    draw = ImageDraw.Draw(img)
    top, low = (34, 44, 66), (206, 168, 112)
    for y in range(horizon):
        t = (y / max(1, horizon - 1)) ** 1.6
        draw.line([(0, y), (width, y)], fill=tuple(int(a + (b - a) * t) for a, b in zip(top, low)))
    near, far = (12, 30, 46), (44, 86, 112)
    for y in range(horizon, height):
        t = (y - horizon) / max(1, height - horizon - 1)
        draw.line([(0, y), (width, y)], fill=tuple(int(a + (b - a) * (1 - t) ** 2) for a, b in zip(near, far)))
    rng = random.Random(seed)
    for _ in range(int(width * height / 900)):
        y = rng.uniform(horizon + 2, height)
        t = (y - horizon) / (height - horizon)
        x = rng.uniform(-20, width)
        length = 6 + 60 * t * rng.random()
        shade = int(120 + 90 * rng.random() * (1 - t * 0.5))
        draw.line([(x, y), (x + length, y)], fill=(shade - 40, shade, shade + 10), width=1 + int(2 * t))
    return img


def paste_shadow(canvas, alpha, colour, blur, at):
    """A blurred shadow of `alpha` in `colour` composited onto `canvas` with its top left at `at`. The layer is
    padded before blurring, so the blur never stops at the source's box in a straight edge."""
    pad = int(blur * 3) + 2
    mask = Image.new("L", (alpha.width + 2 * pad, alpha.height + 2 * pad), 0)
    mask.paste(alpha, (pad, pad))
    layer = Image.new("RGBA", mask.size, tuple(colour) + (0,))
    layer.putalpha(mask.filter(ImageFilter.GaussianBlur(blur)))
    composite_at(canvas, layer, at[0] - pad, at[1] - pad)


def composite_at(canvas, layer, x, y):
    """alpha_composite at any offset: the part of `layer` that falls outside the canvas is cut off."""
    x, y = int(x), int(y)
    left, top = max(0, -x), max(0, -y)
    if left >= layer.width or top >= layer.height:
        return
    canvas.alpha_composite(layer.crop((left, top, layer.width, layer.height)), (x + left, y + top))


def build_ship(spec, aspect):
    states, size = load_states(spec["schem"])
    blocks = turn(states, size, spec["view"])
    waterline, top = spec["waterline"], spec["cut"]

    def keep(pos, state):
        return pos[1] >= waterline and (top is None or pos[1] <= top)

    scene = mc_render.Scene(assets())
    scene.add_blocks(states, size, turn=spec["view"], keep=keep)
    if spec["sails"] and spec["cut"] is None:
        add_sails(scene, blocks, spec["sail_colour"])
    if spec["flood"] is not None:
        scene.add_blocks(flood_cells({p: s for p, s in blocks.items() if p[1] >= waterline}, spec["flood"]))
    footprint = [p for p in blocks if p[1] == waterline]
    if spec["second"]:
        other, dx, dz, quarter = spec["second"]
        o_states, o_size = load_states(other)
        k = (spec["view"] + quarter) % 4
        o_blocks = turn(o_states, o_size, k)
        scene.add_blocks(o_states, o_size, turn=k, offset=(dx, 0, dz), keep=lambda p, s: p[1] >= waterline)
        add_sails(scene, o_blocks, spec["sail_colour"], (dx, 0, dz))
        footprint += [(p[0] + dx, p[1], p[2] + dz) for p in o_blocks if p[1] == waterline]
    ship_img, at = scene.render(mc_render.Camera(spec["scale"]), ss=SUPERSAMPLE)
    if spec["heel"]:
        # Heel the ship alone (the sea stays level) about her waterline's middle.
        before = ship_img.size
        ship_img = ship_img.rotate(spec["heel"], resample=Image.BICUBIC, expand=True)
        plain, angle = at, math.radians(spec["heel"])

        def at(x, y, z):  # PIL turns counter-clockwise about the middle; image y points down
            px, py = plain(x, y, z)
            dx, dy = px - before[0] / 2, py - before[1] / 2
            return (ship_img.width / 2 + dx * math.cos(angle) + dy * math.sin(angle),
                    ship_img.height / 2 - dx * math.sin(angle) + dy * math.cos(angle))

    margin_top, margin_bottom = int(ship_img.height * 0.16), int(ship_img.height * 0.14)
    height = ship_img.height + margin_top + margin_bottom
    width = int(max(ship_img.width * 1.2, height * aspect))
    margin_x = int(min(max(0, spec["ship_x"] * width - ship_img.width / 2), width - ship_img.width))
    water_y = margin_top + max(at(*p)[1] for p in footprint) if footprint else height * 0.7
    horizon = int(min(water_y - ship_img.height * 0.35, height * 0.42))
    scene = sky_and_sea(width, height, max(40, horizon), spec["seed"]).convert("RGBA")

    foam = Image.new("RGBA", scene.size, (0, 0, 0, 0))
    fdraw = ImageDraw.Draw(foam)
    rng = random.Random(spec["seed"] * 31)
    for p in footprint:
        cx, cy = at(p[0] + 0.5, p[1], p[2] + 0.5)
        cx, cy = cx + margin_x, cy + margin_top
        r = spec["scale"] * (0.9 + 0.5 * rng.random())
        fdraw.ellipse([cx - r * 1.6, cy - r * 0.55, cx + r * 1.6, cy + r * 0.55], fill=(230, 236, 236, 150))
    foam = foam.filter(ImageFilter.GaussianBlur(spec["scale"] * 0.35))
    scene.alpha_composite(foam)
    paste_shadow(scene, ship_img.getchannel("A").point(lambda a: 70 if a else 0), (0, 0, 0), 10,
                 (margin_x + 14, margin_top + 18))
    scene.alpha_composite(ship_img, (margin_x, margin_top))

    if spec["smoke"]:
        puffs = Image.new("RGBA", scene.size, (0, 0, 0, 0))
        pdraw = ImageDraw.Draw(puffs)
        srng = random.Random(spec["seed"] * 97)
        for fx, fy, radius in spec["smoke"]:
            for _ in range(14):
                r = radius * (0.4 + 0.6 * srng.random()) * width / 1600
                cx = fx * width + srng.uniform(-1.2, 1.2) * r
                cy = fy * height + srng.uniform(-0.6, 0.6) * r
                grey = int(200 + 40 * srng.random())
                pdraw.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(grey, grey, grey - 6, 70))
        scene.alpha_composite(puffs.filter(ImageFilter.GaussianBlur(width / 300)))
    return scene.convert("RGB")


# --------------------------------------------------------------------------------------------------- other pictures

def key_out(img, tolerance=26, ramp=6):
    """A render on a flat backdrop as RGBA: pixels near the corner colour (and the grey grid lines on it) go clear;
    `ramp` is how fast the alpha rises past the tolerance (255: a hard key for flat GUI art)."""
    img = img.convert("RGB")
    bg = img.getpixel((2, 2))
    diff = ImageChops.difference(img, Image.new("RGB", img.size, bg)).convert("L")
    alpha = diff.point(lambda d: 0 if d < tolerance else min(255, (d - tolerance + 1) * ramp))
    alpha = alpha.filter(ImageFilter.MinFilter(3))
    out = img.convert("RGBA")
    out.putalpha(alpha)
    return out


def build_picture(spec, size):
    if spec["kind"] == "ship":
        return build_ship(spec, size[0] / size[1])
    if spec["kind"] == "render":
        img = Image.open(RENDERS / spec["path"]).convert("RGB")
        if spec["box"]:
            l, t, r, b = spec["box"]
            img = img.crop((int(l * img.width), int(t * img.height), int(r * img.width), int(b * img.height)))
        return img
    if spec["kind"] == "sprites":
        back = cover(build_picture(spec["backdrop"], size), size, (0.5, 0.5), 1.0)
        back = back.filter(ImageFilter.GaussianBlur(3)).convert("RGBA")
        for path, box, fx, fy, frac in spec["items"]:
            sprite = key_out(Image.open(RENDERS / path).crop(box))
            bbox = sprite.getchannel("A").getbbox()
            if bbox:
                sprite = sprite.crop(bbox)
            h = int(size[1] * frac)
            sprite = sprite.resize((max(1, int(sprite.width * h / sprite.height)), h), Image.LANCZOS)
            x, y = int(fx * size[0] - sprite.width / 2), int(fy * size[1] - sprite.height)
            paste_shadow(back, sprite.getchannel("A").point(lambda a: a // 2), (0, 0, 0), 6, (x + 8, y + 6))
            composite_at(back, sprite, x, y)
        return back.convert("RGB")
    if spec["kind"] == "island":
        return build_island(spec, size[0] / size[1])
    if spec["kind"] == "table_book":
        return build_table_book(spec, size)
    raise ValueError(f"unknown picture kind {spec['kind']}")


TERRAIN = {"minecraft:sand", "minecraft:sandstone", "minecraft:stone", "minecraft:dirt", "minecraft:grass_block",
           "minecraft:bedrock", "minecraft:barrier", "minecraft:water", "minecraft:air", "minecraft:snow",
           "minecraft:cave_air", "minecraft:red_sand", "minecraft:gravel_beach", "minecraft:gravel",
           "minecraft:coarse_dirt", "minecraft:podzol", "minecraft:rooted_dirt", "minecraft:clay", "minecraft:mud",
           "minecraft:diorite", "minecraft:andesite", "minecraft:granite", "minecraft:deepslate", "minecraft:tuff",
           "minecraft:netherrack", "minecraft:mycelium", "minecraft:moss_block", "minecraft:dripstone_block",
           "minecraft:calcite", "minecraft:smooth_basalt", "minecraft:blackstone"}
NATURAL_PARTS = ("_leaves", "vine", "bamboo", "grass", "fern", "kelp", "_ore", "flower", "mushroom", "sapling",
                 "lily", "bush", "sugar_cane", "melon", "cocoa", "azalea", "dripleaf", "tulip", "orchid", "peony",
                 "lilac", "rose", "poppy", "dandelion", "cornflower", "allium", "bluet", "daisy")


def natural(name):
    """A block of the wild island (trees, plants, ores) rather than of the camp: it follows the terrain it grows on."""
    if name in TERRAIN:
        return True
    if name.endswith("_log") and not name.startswith("minecraft:stripped"):
        return True
    return any(part in name for part in NATURAL_PARTS)


def shape_island(states, size, spec):
    """The region reshaped into an island: (states, kept land columns, the distance of every column to that land, the
    sea's surface y). Land columns farther than `land` (with a wobble) from the camp's own blocks are lowered under
    the sea along a slope, the old sea floor is raised to the same slope, and the water goes (it is drawn as quads)."""
    name = lambda st: st.split("[", 1)[0]  # noqa: E731
    sx, _, sz = size
    surface = max((p[1] for p, st in states.items() if name(st) == "minecraft:water"), default=0)
    top = {}
    core = set()
    for (x, y, z), st in states.items():
        n = name(st)
        if n in ("minecraft:air", "minecraft:cave_air", "minecraft:water", "minecraft:barrier"):
            continue
        if not natural(n) and y >= surface:
            core.add((x, z))
        if n in TERRAIN and y > top.get((x, z), -1):
            top[(x, z)] = y
    grid = np.array([(x, z) for x in range(sx) for z in range(sz)], dtype=float)

    def distance(cells):
        pts = np.array(sorted(cells), dtype=float)
        out = np.full(len(grid), 1e9)
        for i in range(0, len(pts), 512):
            d = np.sqrt(((grid[:, None, :] - pts[None, i:i + 512, :]) ** 2).sum(axis=2)).min(axis=1)
            out = np.minimum(out, d)
        return {(int(x), int(z)): float(d) for (x, z), d in zip(grid, out)}

    to_core = distance(core)
    rng = random.Random(spec["seed"])
    phases = [rng.uniform(0, 2 * math.pi) for _ in range(6)]

    def wobble(x, z):
        return (1.6 * math.sin(x / 7.0 + phases[0]) + 1.3 * math.sin(z / 5.5 + phases[1])
                + 0.9 * math.sin((x + z) / 3.7 + phases[2]) + 0.6 * math.sin((x - z) / 2.9 + phases[3]))

    # A column is beach when its sand stands above the sea (a building's floor may replace the top sand block).
    land = {c for c, d in to_core.items() if top.get(c, -1) >= surface and d <= spec["land"] + wobble(*c)}
    to_land = distance(land)
    out = {}
    for (x, y, z), st in states.items():
        n = name(st)
        if n in ("minecraft:water", "minecraft:air", "minecraft:cave_air"):
            continue
        if (x, z) not in land and natural(n):
            continue  # rebuilt below
        out[(x, y, z)] = st
    for (x, z), d in to_land.items():
        if (x, z) in land:
            continue
        slope = surface - 1 - min(5, int(max(0.0, d - 1) / (spec["shallows"] / 4)))
        for y in range(max(0, surface - 7), slope + 1):
            out.setdefault((x, y, z), "minecraft:sand")
    return out, land, to_land, surface


def build_island(spec, aspect):
    states, size = mc_render.load_schem(REGIONS / spec["region"])
    shaped, land, to_land, surface = shape_island(states, size, spec)
    shallows, sea = spec["shallows"], spec["sea"]
    view = spec["view"]

    def built(state):
        return not natural(state.split("[", 1)[0])

    def keep(pos, state):
        x, y, z = pos
        return y >= surface - 6 and ((x, z) in land or built(state) or to_land[(x, z)] <= shallows + 1)

    def fade(pos, state):
        """Under water the floor fades with depth and with distance from the beach, as the game's water fog does."""
        x, y, z = pos
        depth = 0.62 ** max(0, surface - y)
        if (x, z) in land or built(state):
            return depth
        return depth * max(0.0, min(1.0, (shallows + 1 - to_land[(x, z)]) / (shallows * 0.6)))

    scene = mc_render.Scene(assets())
    scene.add_blocks(shaped, size, turn=view, keep=keep, fade=fade)
    water = assets().texture("minecraft:block/water_still")
    level = surface + 14.2 / 16
    shore = []
    for (x, z), d in sorted(to_land.items()):
        if (x, z) in land or d > sea or (x, surface, z) in shaped:
            continue
        tx, _, tz = mc_render.turn_pos((x, surface, z), size, view)
        # fades out with the distance from the beach and before the region's straight edge
        edge = min(x, size[0] - 1 - x, z, size[2] - 1 - z)
        opacity = max(0.0, min(1.0, 1.15 - d / sea)) * max(0.0, min(1.0, edge / 10))
        if opacity <= 0:
            continue
        scene.add_quad(((tx, level, tz), (tx + 1, level, tz), (tx + 1, level, tz + 1), (tx, level, tz + 1)), water,
                       tint=mc_render.WATER, both=False, translucent=True, alpha=opacity)
        if d <= 1.5:
            shore.append((tx + 0.5, level, tz + 0.5))
    picture, at = scene.render(mc_render.Camera(spec["scale"]), ss=SUPERSAMPLE)

    height = int(picture.height / spec["height"])
    width = int(height * aspect)
    x = int(spec["centre"][0] * width - picture.width / 2)
    y = int(spec["centre"][1] * height - picture.height / 2)
    # The horizon sits just above the island picture, so no drawn water stands against the sky.
    horizon = max(40, y + picture.getchannel("A").getbbox()[1] - 4)
    backdrop = sky_and_sea(width, height, horizon, spec["seed"]).convert("RGBA")
    paste_shadow(backdrop, picture.getchannel("A").point(lambda a: a // 4), (6, 18, 28), 12, (x + 10, y + 14))
    composite_at(backdrop, picture, x, y)
    # Foam where the beach meets the water: soft white along the shore cells, under nothing but the sky.
    foam = Image.new("RGBA", backdrop.size, (0, 0, 0, 0))
    fdraw = ImageDraw.Draw(foam)
    frng = random.Random(spec["seed"] * 31)
    r = spec["scale"] * 0.9
    for point in shore:
        cx, cy = at(*point)
        cx, cy = cx + x, cy + y
        k = 0.8 + 0.5 * frng.random()
        fdraw.ellipse([cx - r * 1.3 * k, cy - r * 0.5 * k, cx + r * 1.3 * k, cy + r * 0.5 * k], fill=(236, 240, 238, 90))
    backdrop.alpha_composite(foam.filter(ImageFilter.GaussianBlur(spec["scale"] * 0.4)))
    return backdrop.convert("RGB")


def plank_table(size, seed=11):
    """A dark plank table top in the Almanac's wood colours: boards of slightly different tint, grain and seams."""
    w, h = size
    img = Image.new("RGB", size, (64, 42, 26))
    draw = ImageDraw.Draw(img)
    rng = random.Random(seed)
    board = max(24, h // 7)
    for top in range(0, h, board):
        tint = rng.uniform(0.8, 1.15)
        base = tuple(int(c * tint) for c in (78, 52, 32))
        draw.rectangle([0, top, w, top + board], fill=base)
        for _ in range(int(w / 14)):
            gy = top + rng.uniform(2, board - 2)
            gx = rng.uniform(-40, w)
            shade = tuple(max(0, int(c * rng.uniform(0.7, 0.92))) for c in base)
            draw.line([(gx, gy), (gx + rng.uniform(30, 160), gy + rng.uniform(-1.5, 1.5))], fill=shade, width=1)
        draw.line([(0, top), (w, top)], fill=(30, 18, 10), width=2)
        for _ in range(2):
            jx = rng.uniform(0, w)
            draw.line([(jx, top), (jx, top + board)], fill=(30, 18, 10), width=2)
    return img


def build_table_book(spec, size):
    table = plank_table(size).convert("RGBA")
    book = key_out(Image.open(RENDERS / spec["path"]), tolerance=2, ramp=255)
    book = book.crop(book.getchannel("A").getbbox())
    h = int(size[1] * spec["height"])
    book = book.resize((int(book.width * h / book.height), h), Image.LANCZOS)
    book = book.rotate(spec["tilt"], resample=Image.BICUBIC, expand=True)
    x = int(spec["centre"][0] * size[0] - book.width / 2)
    y = int(spec["centre"][1] * size[1] - book.height / 2)
    paste_shadow(table, book.getchannel("A").point(lambda a: a * 3 // 4), (10, 6, 4), 10, (x + 12, y + 14))
    composite_at(table, book, x, y)
    return table.convert("RGB")


def cover(img, size, focus, zoom):
    """The largest crop of `img` with the banner's aspect ratio (divided by `zoom`) round `focus`, scaled to size."""
    w, h = size
    scale = max(w / img.width, h / img.height) * zoom
    cw, ch = w / scale, h / scale
    cx = min(max(focus[0] * img.width, cw / 2), img.width - cw / 2)
    cy = min(max(focus[1] * img.height, ch / 2), img.height - ch / 2)
    box = (int(round(cx - cw / 2)), int(round(cy - ch / 2)), int(round(cx + cw / 2)), int(round(cy + ch / 2)))
    return img.crop(box).resize(size, Image.LANCZOS)


# --------------------------------------------------------------------------------------------------- the frame

def grade(img, side):
    w, h = img.size
    tint = Image.merge("RGB", [img.convert("L").point(lambda v, lo=lo, hi=hi: int(lo + (hi - lo) * v / 255))
                               for lo, hi in zip(INK, BONE)])
    img = Image.blend(img, tint, 0.18)
    # Vignette: an ellipse of light in a dark frame, blurred.
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).ellipse([-w * 0.12, -h * 0.25, w * 1.12, h * 1.25], fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(min(w, h) * 0.18))
    dark = Image.new("RGB", (w, h), INK)
    img = Image.composite(img, Image.blend(img, dark, 0.65), mask)
    # The title's side: a soft band of leather-dark.
    band = Image.new("L", (w, h), 0)
    bdraw = ImageDraw.Draw(band)
    for x in range(w):
        t = x / w if side == "right" else 1 - x / w
        if side == "center":
            t = 0
        bdraw.line([(x, 0), (x, h)], fill=int(190 * max(0.0, (t - 0.45) / 0.55) ** 1.4))
    if side == "center":
        for y in range(h):
            bdraw.line([(0, y), (w, y)], fill=int(150 * max(0.0, (y / h - 0.5) / 0.5) ** 1.3))
    return Image.composite(Image.new("RGB", (w, h), LEATHER_DARK), img, band)


def corners(draw, w, h):
    inset, arm = 16, 34
    for cx, cy, dx, dy in ((inset, inset, 1, 1), (w - inset, inset, -1, 1),
                           (inset, h - inset, 1, -1), (w - inset, h - inset, -1, -1)):
        draw.line([(cx, cy + dy * arm), (cx, cy), (cx + dx * arm, cy)], fill=BRASS, width=3)
        draw.line([(cx + dx * 6, cy + dy * arm * 0.6), (cx + dx * 6, cy + dy * 6), (cx + dx * arm * 0.6, cy + dy * 6)],
                  fill=BRASS_DARK, width=1)


def title(img, banner):
    w, h = img.size
    hero = h > 400
    size = 104 if hero else 70
    font = ImageFont.truetype(str(FONT), size)
    text = banner["title"]
    tw = font.getlength(text)
    margin = 74
    side = banner["side"]
    x = margin if side == "left" else (w - margin - tw if side == "right" else (w - tw) / 2)
    y = h * (0.36 if hero else 0.40) - size / 2
    shadow = Image.new("RGBA", img.size, (0, 0, 0, 0))
    sdraw = ImageDraw.Draw(shadow)
    sdraw.text((x + 3, y + 4), text, font=font, fill=INK + (230,))
    img = img.convert("RGBA")
    img.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(5)))
    draw = ImageDraw.Draw(img)
    draw.text((x, y), text, font=font, fill=BONE)
    # The brass rule with diamond ends, under the title.
    ry = y + size * 1.12
    draw.line([(x, ry), (x + tw, ry)], fill=BRASS, width=2)
    draw.line([(x + 8, ry + 5), (x + tw - 8, ry + 5)], fill=BRASS_DARK, width=1)
    for ex in (x - 2, x + tw + 2):
        draw.polygon([(ex - 6, ry + 1), (ex, ry - 5), (ex + 6, ry + 1), (ex, ry + 7)], fill=BRASS_LIGHT)
    if banner.get("subtitle"):
        sub = ImageFont.truetype(str(FONT), 40)
        sx = x if side != "center" else (w - sub.getlength(banner["subtitle"])) / 2
        draw.text((sx + 2, ry + 26 + 2), banner["subtitle"], font=sub, fill=INK)
        draw.text((sx, ry + 26), banner["subtitle"], font=sub, fill=BRASS_LIGHT)
    corners(draw, w, h)
    return img.convert("RGB")


# --------------------------------------------------------------------------------------------------- main

def source(banner):
    shot = SHOTS / f"{banner['shot']}.png"
    return shot if shot.exists() else None


def build(banner):
    shot = source(banner)
    size = banner["size"]
    if shot:
        picture = Image.open(shot).convert("RGB")
        focus, zoom = banner.get("shot_focus", (0.5, 0.5)), 1.0
    else:
        picture, focus, zoom = build_picture(banner["picture"], size), banner["focus"], banner["zoom"]
    img = cover(picture, size, focus, zoom)
    img = grade(img, banner["side"])
    return title(img, banner)


def encode(img):
    buf = io.BytesIO()
    img.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def main(argv):
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--check", action="store_true", help="fail when a committed banner differs from a rebuild")
    parser.add_argument("--only", default="", help="comma-separated banner names")
    parser.add_argument("--mc-jar", default=None, help="Minecraft 1.21.1 client jar (default: found in the Gradle "
                                                       "caches, see tools/mc_render.py)")
    args = parser.parse_args(argv)
    if args.mc_jar:
        MC_JAR.append(args.mc_jar)
    only = {n.strip() for n in args.only.split(",") if n.strip()}
    OUT.mkdir(parents=True, exist_ok=True)
    stale = []
    for banner in BANNERS:
        if only and banner["name"] not in only:
            continue
        data = encode(build(banner))
        path = OUT / f"{banner['name']}.png"
        origin = f"screenshot {banner['shot']}.png" if source(banner) else "stand-in"
        if args.check:
            if not path.exists() or path.read_bytes() != data:
                stale.append(path.name)
            print(f"{path.name}: {'differs' if path.name in stale else 'up to date'} ({origin})")
        else:
            path.write_bytes(data)
            print(f"{path.relative_to(ROOT)}: {banner['size'][0]}x{banner['size'][1]}, {origin}, "
                  f"{len(data) // 1024} KiB")
    if _ASSETS:
        mc_render.report(_ASSETS[0])
    if stale:
        print(f"{len(stale)} banner(s) differ from the spec; run tools/.venv/bin/python tools/store_banners.py")
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
