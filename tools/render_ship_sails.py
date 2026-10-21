#!/usr/bin/env python3
"""Renders a ship template with its sails set (SHIP5; art/README.md "Sail plans (SHIP5)").

Usage:
    tools/.venv/bin/python tools/render_ship_sails.py TEMPLATE [TEMPLATE ...] [--suffix _sails] [--turn 0..3]
                                                      [--scale 16] [--out-dir art/renders/ships]
                                                      [--stays-from FILE.json] [--schem FILE.schem]

A ship's cloth is drawn by block entity renderers in the game, so `tools/mc_render.py` shows a template's yards,
cleats and booms but no sails. This script draws the template through `mc_render` and adds every sail at full trim as
flat cloth (`textures/block/sail_cloth.png`), found by the game's own rules:

- **Square sails** (F5a, `sailing/sail/YardLinker`): a row of yard blocks along one axis heads a sail when the first
  cell under its middle block that is neither air nor a mast (a log) is the middle block of another yard with the same
  axis 2..8 blocks below; the cloth is the trapezoid between the two yards, drawn in the yards' plane.
- **Triangular sails** (F5b, `sailing/sail/StayLinker`): the stays the template definition lists (datagen's
  `ship_template/<name>.json`, `stays`), each from its head cleat to its tack cleat; the clew is the first cleat or
  boom under the head, through air, mast and yard blocks. The cloth is the triangle head, tack, clew. A boomed sail is
  drawn centred (the boom fore and aft).

The cloth is flat (no belly) and tessellated into small parallelograms, since `mc_render` maps textures affinely onto
parallelograms only. Writes `<out-dir>/<template><suffix>_<corner>.png` (corner `se` for turn 0, `ne`, `nw`, `sw`).
Needs the tools venv (`tools/mc_render.py`'s docstring).
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import mc_render  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
SCHEMATICS = ROOT / "art" / "schematics"
DEFINITIONS = ROOT / "common" / "src" / "generated" / "resources" / "data" / "pirates_n_ships" / "pirates_n_ships" / "ship_template"
CLOTH = "pirates_n_ships:block/sail_cloth"
CORNERS = ("se", "ne", "nw", "sw")
YARD_MIN_GAP, YARD_MAX_GAP, YARD_MAX_LENGTH = 2, 8, 15
STEP = 0.25   # cloth cell size [blocks]


def name_of(state: str) -> str:
    return state.split("[", 1)[0]


def is_open(state: str | None) -> bool:
    """Air or a mast block (any log standing up, as the game's `#pirates_n_ships:masts` holds the logs)."""
    if state is None:
        return True
    n = name_of(state)
    return n.endswith("_air") or n == "minecraft:air" or n.endswith("_log") or n.endswith("_wood") or n == "pirates_n_ships:yard"


def yard_axis(state: str | None) -> str | None:
    if state is None or name_of(state) != "pirates_n_ships:yard":
        return None
    return "x" if "axis=x" in state else "z"


def yard_row(states, x, y, z):
    """(axis, y, fixed, lo, hi) of the yard through (x, y, z), or None."""
    axis = yard_axis(states.get((x, y, z)))
    if axis is None:
        return None
    a, fixed = (x, z) if axis == "x" else (z, x)
    at = (lambda i: (i, y, fixed)) if axis == "x" else (lambda i: (fixed, y, i))
    lo = hi = a
    while yard_axis(states.get(at(lo - 1))) == axis:
        lo -= 1
    while yard_axis(states.get(at(hi + 1))) == axis:
        hi += 1
    if hi - lo + 1 > YARD_MAX_LENGTH:
        return None
    return axis, y, fixed, lo, hi


def middle(row):
    axis, y, fixed, lo, hi = row
    m = (lo + hi) // 2
    return (m, y, fixed) if axis == "x" else (fixed, y, m)


def square_sails(states):
    rows = set()
    for (x, y, z), s in states.items():
        if yard_axis(s):
            r = yard_row(states, x, y, z)
            if r:
                rows.add(r)
    sails = []
    for upper in rows:
        mx, my, mz = middle(upper)
        for d in range(1, YARD_MAX_GAP + 1):
            s = states.get((mx, my - d, mz))
            if yard_axis(s) is None and is_open(s):
                continue
            if yard_axis(s) is None or d < YARD_MIN_GAP:
                break
            lower = yard_row(states, mx, my - d, mz)
            if lower and lower[0] == upper[0] and middle(lower) == (mx, my - d, mz):
                sails.append((upper, lower))
            break
    return sails


def is_clew(state: str | None) -> bool:
    return state is not None and name_of(state) in ("pirates_n_ships:cleat", "pirates_n_ships:boom")


def triangles(states, stays):
    out = []
    for st in stays:
        head, tack = tuple(st["head"]), tuple(st["tack"])
        if head[1] < tack[1]:
            head, tack = tack, head
        clew = None
        for y in range(head[1] - 1, tack[1] - 1, -1):
            s = states.get((head[0], y, head[2]))
            if is_clew(s):
                clew = (head[0], y, head[2])
                break
            if not is_open(s):
                break
        if clew is None:
            print(f"render_ship_sails: the stay {head} -> {tack} makes no sail", file=sys.stderr)
            continue
        out.append((head, tack, clew))
    return out


def centre(p):
    return np.array(p, dtype=float) + 0.5


def add_patch(scene, p00, p10, p01, p11, uv_scale=1.0):
    """The bilinear patch with corners p00 (u0 v0), p10 (u1 v0), p01 (u0 v1), p11 (u1 v1), as small parallelograms."""
    width = max(np.linalg.norm(p10 - p00), np.linalg.norm(p11 - p01))
    height = max(np.linalg.norm(p01 - p00), np.linalg.norm(p11 - p10))
    nu = max(1, int(np.ceil(width / STEP)))
    nv = max(1, int(np.ceil(height / STEP)))
    for i in range(nu):
        for j in range(nv):
            def at(u, v):
                return (1 - v) * ((1 - u) * p00 + u * p10) + v * ((1 - u) * p01 + u * p11)
            u0, u1, v0, v1 = i / nu, (i + 1) / nu, j / nv, (j + 1) / nv
            tl, tr, bl = at(u0, v0), at(u1, v0), at(u0, v1)
            br = tr + bl - tl
            # texture: 16 texels per block of cloth
            tu0 = (u0 * width) % 1.0 * 16
            tv0 = (v0 * height) % 1.0 * 16
            du, dv = (u1 - u0) * width * 16, (v1 - v0) * height * 16
            scene.add_quad([tl, tr, br, bl], CLOTH, uv=(tu0, tv0, tu0 + du, tv0 + dv), both=True)


def add_square(scene, upper, lower):
    def ends(row):
        axis, y, fixed, lo, hi = row
        if axis == "x":
            return np.array((lo, y + 0.5, fixed + 0.5)), np.array((hi + 1, y + 0.5, fixed + 0.5))
        return np.array((fixed + 0.5, y + 0.5, lo)), np.array((fixed + 0.5, y + 0.5, hi + 1))
    (a0, a1), (b0, b1) = ends(upper), ends(lower)
    add_patch(scene, a0, a1, b0, b1)


def add_triangle(scene, head, tack, clew):
    a, b, c = centre(head), centre(tack), centre(clew)
    # the patch's v runs from the head down the vertical edge to the clew, u from that edge out toward the tack
    add_patch(scene, a, a, c, b)


def render(name, out_dir, suffix, turns, scale, stays_from=None, schem=None):
    states, size = mc_render.load_schem(schem or SCHEMATICS / f"{name}.schem")
    definition = json.loads(Path(stays_from or DEFINITIONS / f"{name}.json").read_text())
    stays = definition.get("stays", [])
    assets = mc_render.Assets()
    tris = triangles(states, stays)
    squares = square_sails(states)
    for turn in turns:
        scene = mc_render.Scene(assets)
        scene.add_blocks(states, size, turn=turn)
        cloth = mc_render.Scene(assets)
        for upper, lower in squares:
            add_square(cloth, upper, lower)
        for t in tris:
            add_triangle(cloth, *t)
        sx, _, sz = size
        for face in cloth.faces:
            # turn the piece as mc_render.turn_pos does for blocks, in continuous coordinates: x' = depth - z, z' = x
            pts = face.pts.copy()
            depth = sz
            for i in range(turn):
                x, z = pts[:, 0].copy(), pts[:, 2].copy()
                pts[:, 0], pts[:, 2] = depth - z, x
                depth = sx if i % 2 == 0 else sz
            face.pts = pts
            scene.faces.append(face)
        img, _ = scene.render(mc_render.Camera(scale), ss=2)
        out = out_dir / f"{name}{suffix}_{CORNERS[turn]}.png"
        out.parent.mkdir(parents=True, exist_ok=True)
        img.save(out, optimize=True)
        print(f"{out}: {img.width}x{img.height}, {len(squares)} square and {len(tris)} triangular sails")
    mc_render.report(assets)


def main(argv):
    p = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    p.add_argument("templates", nargs="+")
    p.add_argument("--suffix", default="_sails")
    p.add_argument("--turn", type=int, action="append", help="0..3 (repeatable; default 0 and 2)")
    p.add_argument("--scale", type=float, default=16)
    p.add_argument("--out-dir", type=Path, default=ROOT / "art" / "renders" / "ships")
    p.add_argument("--stays-from", type=Path, default=None, help="a template definition JSON to read the stays from")
    p.add_argument("--schem", type=Path, default=None, help="the schematic (default art/schematics/<template>.schem)")
    a = p.parse_args(argv)
    for name in a.templates:
        render(name, a.out_dir, a.suffix, a.turn or [0, 2], a.scale, a.stays_from, a.schem)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
