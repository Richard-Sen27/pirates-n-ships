"""Helpers shared by the Ponder scene generators that need the sea (PND1, docs/almanac.md "Scenes"): a seabed base plate
and sea water around whatever the scene built. Not a piece (the leading underscore keeps build_structures.py off it)."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from buildspec import MOD, Piece  # noqa: E402,F401  (re-exported for the scene generators)

WATER = "minecraft:water[level=0]"


def seabed(p: Piece, key: str = "minecraft:sand"):
    """The whole y 0 layer (Ponder's base plate) as seabed."""
    sx, _, sz = p.size
    p.fill(0, 0, 0, sx - 1, 0, sz - 1, key)


def sea(p: Piece, top: int, dry=(), x0: int = 0, z0: int = 0, x1=None, z1=None):
    """Sea water in every empty cell of rows 1..top (the sea surface is the top of row ``top``) inside the given box,
    except inside the ``dry`` boxes ((x0, z0, x1, z1) column ranges: a hull's hold stays air)."""
    sx, _, sz = p.size
    x1 = sx - 1 if x1 is None else x1
    z1 = sz - 1 if z1 is None else z1
    for y in range(1, top + 1):
        for z in range(z0, z1 + 1):
            for x in range(x0, x1 + 1):
                if any(a <= x <= c and b <= z <= d for (a, b, c, d) in dry):
                    continue
                if p.get(x, y, z) is None:
                    p.put(x, y, z, WATER)


def hull(p: Piece, x0: int, z0: int, x1: int, z1: int, bottom: int, wall_top: int, deck=None,
         plank: str = "minecraft:spruce_planks"):
    """A box hull: a bottom row, walls up to ``wall_top`` around a hollow hold, and optionally a full deck row. Returns
    the hull's footprint (x0, z0, x1, z1) for ``sea(dry=...)``."""
    p.fill(x0, bottom, z0, x1, bottom, z1, plank)
    if wall_top > bottom:
        p.ring(x0, z0, x1, z1, bottom + 1, wall_top, plank)
    if deck is not None:
        p.fill(x0, deck, z0, x1, deck, z1, plank)
    return (x0, z0, x1, z1)


# ---------------------------------------------------------------- PND6a: a seabed with life
# The seabed of the real sets (art/README.md "Ponder sets (PND6a)"): sand with patches of gravel and clay on y 0 (the
# whole base plate), and on y 1, in what becomes sea, a few rocks, seagrass (short and tall) and the odd kelp. Laid out
# by a fixed seed, so the build is the same every run; ``keep`` boxes ((x0, z0, x1, z1) column ranges) stay bare (under
# a ship that moves, a chain's column, a quay). Call it before ``sea`` (the life takes its cells first, the sea fills the
# rest) and after the hull and the quay are placed (nothing grows in a cell already taken).

class _Rand:
    """A small linear congruential generator: the same numbers on every Python, no ``random`` module state."""

    def __init__(self, seed: int):
        self.s = seed & 0x7FFFFFFF

    def next(self, n: int) -> int:
        self.s = (self.s * 1103515245 + 12345) & 0x7FFFFFFF
        return (self.s >> 8) % n


ROCKS = ("minecraft:cobblestone", "minecraft:mossy_cobblestone", "minecraft:andesite", "minecraft:stone")


def sea_floor(p: Piece, seed: int, top: int, keep=(), rocks: int = 3, grass: int = 10, kelp: int = 1):
    """Sand on y 0 with gravel and clay patches, then ``rocks`` rocks, ``grass`` seagrass and ``kelp`` kelp stalks on
    y 1 in free cells outside ``keep``. Kelp stalks reach up to ``top - 1`` (the sea surface row stays open)."""
    sx, _, sz = p.size
    r = _Rand(seed)
    for z in range(sz):
        for x in range(sx):
            if p.get(x, 0, z) is None:
                p.put(x, 0, z, "minecraft:sand")
    for patch in ("minecraft:gravel", "minecraft:gravel", "minecraft:clay"):
        px, pz = r.next(sx), r.next(sz)
        for dz in (-1, 0, 1):
            for dx in (-1, 0, 1):
                x, z = px + dx, pz + dz
                if 0 <= x < sx and 0 <= z < sz and (dx == 0 or dz == 0 or r.next(2)) \
                        and p.get(x, 0, z) == p.key("minecraft:sand"):
                    p.put(x, 0, z, patch)

    def free(x, z, height=1):
        if any(a <= x <= c and b <= z <= d for (a, b, c, d) in keep):
            return False
        return all(p.get(x, y, z) is None for y in range(1, 1 + height)) and p.get(x, 0, z) is not None

    placed = 0
    for _ in range(rocks * 20):
        if placed >= rocks:
            break
        x, z = r.next(sx), r.next(sz)
        if free(x, z):
            p.put(x, 1, z, ROCKS[r.next(len(ROCKS))])
            placed += 1
    placed = 0
    for _ in range(grass * 20):
        if placed >= grass:
            break
        x, z = r.next(sx), r.next(sz)
        if not free(x, z) or p.get(x, 0, z) != p.key("minecraft:sand"):
            continue
        if top >= 3 and r.next(3) == 0 and free(x, z, 2):
            p.put(x, 1, z, "minecraft:tall_seagrass[half=lower]")
            p.put(x, 2, z, "minecraft:tall_seagrass[half=upper]")
        else:
            p.put(x, 1, z, "minecraft:seagrass")
        placed += 1
    placed = 0
    for _ in range(kelp * 20):
        if placed >= kelp or top < 3:
            break
        x, z = r.next(sx), r.next(sz)
        height = top - 1
        if not free(x, z, height) or p.get(x, 0, z) != p.key("minecraft:sand"):
            continue
        for y in range(1, height):
            p.put(x, y, z, "minecraft:kelp_plant")
        p.put(x, height, z, "minecraft:kelp[age=20]")
        placed += 1
