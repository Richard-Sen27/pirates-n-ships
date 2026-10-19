#!/usr/bin/env python3
"""Builds the store page's section banners (REL2; docs/releasing.md, "Store banners").

Usage:
    tools/.venv/bin/python tools/store_banners.py            rebuild every banner into docs/release/images/
    tools/.venv/bin/python tools/store_banners.py --check    rebuild into memory and fail when a committed PNG differs
    tools/.venv/bin/python tools/store_banners.py --only hero,coast

Needs Pillow, which the system Python lacks: make the venv once with
    python3 -m venv tools/.venv
    tools/.venv/bin/pip install pillow
(`tools/.venv/` is git-ignored).

Every banner is 1280x400 (the hero 1280x640) and is made of four layers:

1. **The picture.** When the human's screenshot `docs/release/screenshots/<shot>.png` exists (the names are the
   README's "Screenshots" list, mapped per banner in BANNERS below), it is used. Otherwise the banner's stand-in is
   built from what the repository has: a ship schematic from `art/schematics/` drawn by the shape-aware isometric
   renderer of `tools/iso_render.py` (with sails between yard pairs, a painted sky and sea, foam at the waterline),
   the land of an isometric structure render lifted off its slab and set into the same painted sea, a GUI render on
   a painted plank table, or render sprites keyed off their flat backdrop. No stand-in shows a source image's
   backdrop or its straight edges (`render`, a plain crop, is only for pictures without a backdrop).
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
    from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont
except ImportError:  # pragma: no cover - the docstring says how to get it
    sys.exit("Pillow is missing: python3 -m venv tools/.venv && tools/.venv/bin/pip install pillow, "
             "then run tools/.venv/bin/python tools/store_banners.py")

sys.dont_write_bytecode = True
ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
import iso_render  # noqa: E402  (same folder; shapes, colours, turning)
from schem_to_structure import read_nbt, read_schematic  # noqa: E402

OUT = ROOT / "docs/release/images"
SHOTS = ROOT / "docs/release/screenshots"
FONT = ROOT / "art/fonts/IMFeENsc28P.ttf"
SCHEMATICS = ROOT / "art/schematics"
RENDERS = ROOT / "art/renders"

# The Almanac's colours (textures/item/palette.png).
BONE = (228, 218, 188)
BRASS = (198, 150, 58)
BRASS_LIGHT = (238, 204, 112)
BRASS_DARK = (134, 94, 34)
LEATHER_DARK = (78, 44, 24)
INK = (26, 24, 28)

# Colours for the mod's own blocks, which tools/iso_render.py does not know (it hashes unknown names).
MOD_COLOURS = {
    "yard": "5a3e22", "railing": "3c2a14", "bulwark": "3c2a14", "nameplate": "4a3018", "stern_window": "6a5030",
    "helm": "7a5836", "capstan": "6a4a2a", "sail_winch": "6a4a2a", "bilge_pump": "5a4a3a", "chart_table": "7a5836",
    "pantry": "7a5836", "water_barrel": "7a5836", "ship_lantern": "f0b040", "ships_bell": "c6963a",
    "figurehead": "c6963a", "flag_pedestal": "4a3018", "crows_nest": "5a3e22", "mast_hoop": "5a3e22",
    "railing_latch": "42424a", "swivel_gun": "303030", "cobbled_deepslate": "4a4a50", "rope_coil": "b89c6a",
}
SAIL = (226, 214, 186)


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


def island(path, centre=(0.62, 0.62), height=0.95, seed=1):
    """The land of an isometric structure render (art/renders/structures/*_iso.png) lifted out of its slab: the
    render's flat sea, the slab's cut sides and the backdrop are masked away, and the land is set into the banner's
    own painted sea at `centre` (fractions of the scene), `height` its height as a fraction of the scene's, with a
    foam ring along the new shore."""
    return {"kind": "island", "path": path, "centre": centre, "height": height, "seed": seed}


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
     "picture": island("structures/pirate_island_smoke_iso.png", centre=(0.64, 0.56), height=0.92, seed=8),
     "focus": (0.5, 0.5), "zoom": 1.0, "side": "left"},
    {"name": "almanac", "title": "The Captain's Almanac", "size": (1280, 400), "shot": "almanac-open",
     "picture": table_book("captains_almanac_screen.png", centre=(0.225, 0.5), height=0.72, tilt=-4.0),
     "focus": (0.5, 0.5), "zoom": 1.0, "side": "right"},
]


# --------------------------------------------------------------------------------------------------- ship scenes

def mod_colour(state):
    name = state.split(":", 1)[-1].split("[", 1)[0]
    for key in sorted(MOD_COLOURS, key=len, reverse=True):
        if key in name and (state.startswith("pirates_n_ships:") or key == "cobbled_deepslate"):
            hexa = MOD_COLOURS[key]
            return tuple(int(hexa[i:i + 2], 16) for i in (0, 2, 4))
    return iso_render.colour(state)


def mod_shape(state, along):
    """Boxes in sixteenths: iso_render's shapes, plus slim spars, railings and small fittings for our blocks."""
    name = state.split(":", 1)[-1].split("[", 1)[0]
    p = iso_render.props(state)
    if name == "yard":
        return [(0, 16, 6, 10, 6, 10)] if p.get("axis", "x") == "x" else [(6, 10, 6, 10, 0, 16)]
    if "railing" in name and "latch" not in name:
        sides = {"north": (0, 16, 0, 2), "south": (0, 16, 14, 16), "west": (0, 2, 0, 16), "east": (14, 16, 0, 16)}
        boxes = [(x0, x1, 0, 14, z0, z1) for side, (x0, x1, z0, z1) in sides.items() if p.get(side) == "true"]
        return boxes or [(6, 10, 0, 14, 6, 10)]
    if name in ("ship_lantern", "ships_bell", "railing_latch", "rope_coil"):
        return [(5, 11, 0, 8, 5, 11)]
    if name == "flagpole":
        return [(7, 9, 0, 16, 7, 9)]
    return iso_render.shape(state, along)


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


def sail_boxes(states, colour):
    """Cloth between every two yard rows that share a line (a square sail is set between two yards), bellied out."""
    rows = {}
    for (x, y, z), state in states.items():
        if state.split("[", 1)[0] == "pirates_n_ships:yard":
            axis = iso_render.props(state).get("axis", "x")
            line = (axis, z if axis == "x" else x)
            rows.setdefault(line, {}).setdefault(y, set()).add(x if axis == "x" else z)
    boxes = []
    for (axis, fixed), levels in rows.items():
        ys = sorted(levels)
        for low, high in zip(ys, ys[1:]):
            span = levels[low] & levels[high]
            if not span:
                continue
            for y in range(low, high):
                t = (y + 0.5 - low) / (high - low)
                belly = 0.45 * math.sin(math.pi * t)
                y0, y1 = y + (0.6 if y == low else 0), y + 1 + (-0.4 if y == high - 1 else 0)
                shade = tuple(int(c * (0.92 + 0.08 * math.sin(math.pi * t))) for c in colour)
                for a in span:
                    if axis == "x":
                        boxes.append((a, a + 1, y0, y1, fixed + 0.5 + belly, fixed + 0.6 + belly, shade))
                    else:
                        boxes.append((fixed + 0.5 + belly, fixed + 0.6 + belly, y0, y1, a, a + 1, shade))
    return boxes


def flood_boxes(states, level):
    """Water in the hold: air cells up to `level` between the hull's sides on both axes."""
    boxes = []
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
                    top = y + (0.8 if y == level else 1)
                    boxes.append((x, x + 1, y, top, z, z + 1, (52, 104, 168)))
    return boxes


def block_boxes(blocks, waterline, cut, offset=(0, 0)):
    boxes = []
    for (x, y, z), state in blocks.items():
        if y < waterline or (cut is not None and y > cut):
            continue
        along = "x" if (x - 1, y, z) in blocks or (x + 1, y, z) in blocks else "z"
        rgb = mod_colour(state)
        for x0, x1, y0, y1, z0, z1 in mod_shape(state, along):
            boxes.append((x + x0 / 16 + offset[0], x + x1 / 16 + offset[0], y + y0 / 16, y + y1 / 16,
                          z + z0 / 16 + offset[1], z + z1 / 16 + offset[1], rgb))
    return boxes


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


def draw_boxes(boxes, scale, light=True):
    """Painter's order isometric view (iso_render's projection and face shading) into an RGBA image, and the pixel
    position of the world origin, so callers can place foam and smoke."""
    hw, hh, vh = scale * 0.866, scale * 0.5, scale

    def proj(x, y, z):
        return (x - z) * hw, (x + z) * hh - y * vh

    corners = [proj(b[i], b[j], b[m]) for b in boxes for i in (0, 1) for j in (2, 3) for m in (4, 5)]
    minx, miny = min(c[0] for c in corners) - 4, min(c[1] for c in corners) - 4
    width = int(max(c[0] for c in corners) + 4 - minx) + 1
    height = int(max(c[1] for c in corners) + 4 - miny) + 1
    img = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)

    def poly(points, rgb):
        draw.polygon([(px - minx, py - miny) for px, py in points], fill=rgb + (255,))

    boxes = sorted(boxes, key=lambda b: (b[1] + b[5] + b[3], b[0] + b[4] + b[2]))
    for x0, x1, y0, y1, z0, z1, rgb in boxes:
        shade = lambda f: tuple(min(255, int(c * f)) for c in rgb)  # noqa: E731
        poly([proj(x0, y0, z1), proj(x1, y0, z1), proj(x1, y1, z1), proj(x0, y1, z1)], shade(0.8))
        poly([proj(x1, y0, z0), proj(x1, y0, z1), proj(x1, y1, z1), proj(x1, y1, z0)], shade(0.62))
        poly([proj(x0, y1, z0), proj(x1, y1, z0), proj(x1, y1, z1), proj(x0, y1, z1)], shade(1.0 if light else 0.9))
    return img, (lambda x, y, z: (proj(x, y, z)[0] - minx, proj(x, y, z)[1] - miny))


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
    boxes = block_boxes(blocks, spec["waterline"], spec["cut"])
    if spec["sails"] and spec["cut"] is None:
        boxes += sail_boxes(blocks, spec["sail_colour"])
    if spec["flood"] is not None:
        boxes += flood_boxes({p: s for p, s in blocks.items() if p[1] >= spec["waterline"]}, spec["flood"])
    footprint = [p for p in blocks if p[1] == spec["waterline"]]
    if spec["second"]:
        other, dx, dz, quarter = spec["second"]
        o_states, o_size = load_states(other)
        o_blocks = turn(o_states, o_size, (spec["view"] + quarter) % 4)
        boxes += block_boxes(o_blocks, spec["waterline"], None, (dx, dz))
        boxes += [(b[0] + dx, b[1] + dx, b[2], b[3], b[4] + dz, b[5] + dz, b[6])
                  for b in sail_boxes(o_blocks, spec["sail_colour"])]
        footprint += [(p[0] + dx, p[1], p[2] + dz) for p in o_blocks if p[1] == spec["waterline"]]
    ship_img, at = draw_boxes(boxes, spec["scale"])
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


def land_layer(img):
    """The land of an isometric slab render as RGBA. The slab is a hexagon on a flat backdrop: its top face is the
    render's sea with the land on it, its two front faces the cut sides. Everything below the top face's two front
    edges goes (the cut sides), and so do the backdrop and the sea; the land fades out over the last pixels before
    those edges so no straight cut shows."""
    img = img.convert("RGB")
    w, h = img.size
    px = img.load()
    bg = px[2, 2]

    def solid(x, y):
        r, g, b = px[x, y]
        return abs(r - bg[0]) + abs(g - bg[1]) + abs(b - bg[2]) > 12

    cols = [x for x in range(w) if any(solid(x, y) for y in range(0, h, 2))]
    minx, maxx = cols[0] + 2, cols[-1] - 2

    def extent(x):
        ys = [y for y in range(h) if solid(x, y)]
        return ys[0], ys[-1]

    left_top, left_bot = extent(minx)
    right_top, right_bot = extent(maxx)
    bottom = max(y for y in range(h) if any(solid(x, y) for x in range(minx, maxx, 3)))
    bottom_xs = [x for x in range(minx, maxx) if solid(x, bottom)]
    front_x = sum(bottom_xs) / len(bottom_xs)
    front_y = bottom - (left_bot - left_top)

    def edge(x):
        if x <= front_x:
            return left_top + (front_y - left_top) * (x - minx) / max(1.0, front_x - minx)
        return front_y + (right_top - front_y) * (x - front_x) / max(1.0, maxx - front_x)

    # The cut is pulled back by a ragged, deterministic amount and faded, so the land ends like a shore.
    fade = max(8.0, h * 0.05)
    alpha = Image.new("L", img.size, 0)
    apx = alpha.load()
    for x in range(minx, maxx + 1):
        t = x / w * 2 * math.pi
        ragged = h * (0.035 + 0.012 * math.sin(3 * t + 0.7) + 0.008 * math.sin(7 * t + 2.1)
                      + 0.005 * math.sin(17 * t + 4.3))
        limit = edge(x) - ragged
        for y in range(0, min(h, int(limit) + 1)):
            r, g, b = px[x, y]
            if not solid(x, y) or (b > r + 50 and b > g + 25):  # backdrop or the render's sea
                continue
            apx[x, y] = int(255 * min(1.0, (limit - y) / fade))
    alpha = alpha.filter(ImageFilter.MinFilter(3)).filter(ImageFilter.MaxFilter(3))
    out = img.convert("RGBA")
    out.putalpha(alpha)
    return out.crop(alpha.getbbox())


def build_island(spec, aspect):
    land = land_layer(Image.open(RENDERS / spec["path"]))
    height = int(land.height / spec["height"])
    width = int(height * aspect)
    scene = sky_and_sea(width, height, int(height * 0.24), spec["seed"]).convert("RGBA")
    # Pad the land so the foam ring can grow past its box without a straight cut.
    pad = 24
    padded = Image.new("RGBA", (land.width + 2 * pad, land.height + 2 * pad), (0, 0, 0, 0))
    padded.paste(land, (pad, pad))
    land = padded
    x = int(spec["centre"][0] * width - land.width / 2)
    y = int(spec["centre"][1] * height - land.height / 2)
    # Foam where the beach meets the painted sea: sand-coloured land, grown a little, minus the land itself.
    r, g, b = land.convert("RGB").split()
    beach = ImageChops.multiply(ImageChops.multiply(r.point(lambda v: 255 if v > 170 else 0),
                                                    ImageChops.subtract(r, b).point(lambda v: 255 if v > 25 else 0)),
                                land.getchannel("A").point(lambda a: 255 if a > 128 else 0))
    grown = beach.filter(ImageFilter.MaxFilter(15))
    ring = ImageChops.subtract(grown, land.getchannel("A")).filter(ImageFilter.GaussianBlur(5))
    foam = Image.new("RGBA", land.size, (232, 238, 236, 0))
    foam.putalpha(ring.point(lambda v: v * 150 // 255))
    paste_shadow(scene, land.getchannel("A").point(lambda a: a // 3), (6, 18, 28), 12, (x + 10, y + 14))
    composite_at(scene, foam, x, y)
    composite_at(scene, land, x, y)
    return scene.convert("RGB")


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
    args = parser.parse_args(argv)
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
    if stale:
        print(f"{len(stale)} banner(s) differ from the spec; run tools/.venv/bin/python tools/store_banners.py")
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
