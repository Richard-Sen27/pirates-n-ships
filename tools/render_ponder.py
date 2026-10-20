#!/usr/bin/env python3
"""Textured renders of the Ponder scene sets (REL9; art/README.md, "Textured renders (REL8)").

Usage:
    tools/.venv/bin/python tools/render_ponder.py --all [--scale 16] [--ss 2]
    tools/.venv/bin/python tools/render_ponder.py --only ship_assembly [--only boarding ...]
    tools/.venv/bin/python tools/render_ponder.py --pieces [GROUP ...] [--only PIECE ...]

For every ``art/schematics/structures/ponder/<scene>.schem`` (the Sponge schematics ``tools/build_structures.py``
writes for the ``ponder`` group) it draws, through ``tools/mc_render.py`` (the real block models and textures,
translucent water, the seabed showing through it), two pictures into ``art/renders/structures/ponder/``:

- ``<scene>_nw.png``: the scene as Ponder's default view shows it. ``PonderScene.SceneTransform`` starts at x rotation
  -35 and y rotation 145 degrees; composing its matrices (rotate Y 145, then X -35, after the GUI's y flip) puts the
  watcher 35 degrees above the horizon on the north-west side of the scene, so the renderer's camera is azimuth 215
  (degrees from north towards east; ``mc_render.Camera``) and elevation 35;
- ``<scene>.png``: the same set from the opposite side (azimuth 35, elevation 35, the south-east), the side the
  scene's back wall hides from the default view.

``--pieces`` redraws the per-piece renders instead: every ``art/schematics/structures/<group>/<piece>.schem`` of the
named groups (default: every group but ``ponder``) into ``art/renders/structures/<group>/<piece>.png``, seen from the
south-east like the lab's own preview (azimuth 45, elevation 35.26), textured. A piece with no committed render
gets none (the lab writes those). ``--scale`` is the length of a vertical block edge in pixels (default 16, so a block is about 16 pixels). The output is
deterministic (no clock, no randomness). Standard output lists a file per scene; standard error lists, per scene, any
block the renderer drew as a magenta cube (a missing blockstate, model or texture) and the blocks it left out because
the game draws them as block entities. Single process; needs numpy and Pillow in the tools venv.
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

sys.dont_write_bytecode = True
HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
sys.path.insert(0, str(HERE))
import mc_render  # noqa: E402  (same folder; needs the tools venv)

SCHEMATICS = ROOT / "art" / "schematics" / "structures" / "ponder"
RENDERS = ROOT / "art" / "renders" / "structures" / "ponder"
ELEVATION = 35.0
# (file suffix, camera azimuth): Ponder's default view from the north-west, and the opposite side
VIEWS = (("_nw", 215.0), ("", 35.0))


def block_name(state: str) -> str:
    return state.split("[", 1)[0]


def render_scene(assets, name: str, scale: float, ss: int) -> list[str]:
    states, size = mc_render.load_schem(SCHEMATICS / f"{name}.schem")
    used = {block_name(s) for s in states.values()}
    known = set(assets.missing)
    for suffix, azimuth in VIEWS:
        img, _ = mc_render.render_states(states, size, assets, scale, 0, None, ss, azimuth, ELEVATION)
        RENDERS.mkdir(parents=True, exist_ok=True)
        img.save(RENDERS / f"{name}{suffix}.png", optimize=True)
        print(f"{name}{suffix}.png: {img.width}x{img.height}")
    problems = []
    for key, why in sorted(assets.missing.items()):
        if key in known or any(key.startswith(b) for b in used) or key.startswith("texture"):
            problems.append(f"{key} ({why})")
    return problems


def render_pieces(assets, groups: list[str], only: list[str], scale: float, ss: int) -> None:
    structures = ROOT / "art" / "schematics" / "structures"
    names = groups or sorted(d.name for d in structures.iterdir() if d.is_dir() and d.name != "ponder")
    for group in names:
        for path in sorted((structures / group).glob("*.schem")):
            if only and path.stem not in only:
                continue
            target = RENDERS.parent / group / f"{path.stem}.png"
            if not target.exists():
                print(f"render_ponder: {group}/{path.stem}: no committed render, left", file=sys.stderr)
                continue
            states, size = mc_render.load_schem(path)
            used = {block_name(s) for s in states.values()}
            img, _ = mc_render.render_states(states, size, assets, scale, 0, None, ss)
            img.save(target, optimize=True)
            bad = [f"{k} ({w})" for k, w in sorted(assets.missing.items()) if any(k.startswith(b) for b in used)]
            print(f"{group}/{path.stem}.png: {img.width}x{img.height}")
            if bad:
                print(f"render_ponder: {group}/{path.stem}: magenta fallback: " + "; ".join(bad), file=sys.stderr)


def main(argv: list[str]) -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("--all", action="store_true", help="every scene schematic")
    parser.add_argument("--only", action="append", default=[], metavar="SCENE", help="one scene (repeatable)")
    parser.add_argument("--pieces", nargs="*", default=None, metavar="GROUP",
                        help="redo the per-piece renders of these groups (default: all but ponder)")
    parser.add_argument("--scale", type=float, default=16, help="pixels per vertical block edge (default 16)")
    parser.add_argument("--ss", type=int, default=2, help="supersampling factor (default 2)")
    parser.add_argument("--mc-jar", type=Path, default=None, help="Minecraft 1.21.1 client jar (default: auto)")
    args = parser.parse_args(argv)
    if args.pieces is not None:
        render_pieces(mc_render.Assets(args.mc_jar), args.pieces, args.only, args.scale, args.ss)
        return 0
    if args.all == bool(args.only):
        parser.error("give --all, --only SCENE or --pieces")
    names = sorted(p.stem for p in SCHEMATICS.glob("*.schem")) if args.all else args.only
    for name in names:
        if not (SCHEMATICS / f"{name}.schem").is_file():
            parser.error(f"no scene schematic {SCHEMATICS / (name + '.schem')}")
    assets = mc_render.Assets(args.mc_jar)
    skipped_seen: set[str] = set()
    for name in names:
        problems = render_scene(assets, name, args.scale, args.ss)
        print(f"render_ponder: {name}: " + ("magenta fallback: " + "; ".join(problems) if problems else "no magenta"),
              file=sys.stderr)
        new = assets.skipped - skipped_seen
        if new:
            print(f"render_ponder: {name}: left out (block entities): " + ", ".join(sorted(new)), file=sys.stderr)
            skipped_seen |= new
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
