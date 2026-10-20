"""STR12c helpers for the lighthouse's ways (art/README.md, "Where the lighthouse stands (STR12c)"): the shore path that
runs along the waterline from the dock head to the tower, its two bends, and the stone mole that carries the tower out
to sea. The planner (``world.structure.LighthousePlanner``) hangs them; the jigsaw never draws them.

The shore path's cross-section, 5 wide, read walking along it (the sea always on the left, as from the dock head's
east connector): a low stone wall on the sea side (stone bricks with a stone brick wall on top), a cobbled crown 3
wide (cobblestone with mossy cobblestone and andesite, as the streets), a dirt path verge on the land side with a lamp
post. In the template the path runs south (+z) from ``shore_in`` on the north face, so the sea side is x 4 (east).

The mole, 5 wide: a 3 wide walkway of cobblestone and stone bricks between parapets, its body of stone bricks
(mossy at the waterline) round a cobblestone core three rows down from the walkway; the planner's footings
(``MoleFootings``) carry the body down to the sea floor, solid. Its ``shore_in`` is on its west face at the landward
end, so hung from a shore connector facing along the shore it turns out to sea (to the left), and the tower hangs
from the ``shore_out`` at its tip."""
from __future__ import annotations

from _style import PALETTE, jit, lantern_post
from _streets import crown_key
from buildspec import Piece

W = 5                      # the path's and the mole's width
PATH_L = 7                 # a straight shore path's length
BEND = 5                   # a bend's side

PALETTE.update({
    "sea_wall": "minecraft:stone_brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]",
    "sea_wall_mossy": "minecraft:mossy_stone_brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]",
})


def _wall(piece, x, z, salt):
    """A cell of the low sea wall: stone bricks on the path's row, a stone brick wall (now and then mossy) on top."""
    r = jit(x, 0, z, salt)
    piece.put(x, 0, z, "bricks" if r < 700 else "bricks_mossy" if r < 880 else "bricks_cracked")
    piece.put(x, 1, z, "sea_wall_mossy" if jit(x, 1, z, salt) < 300 else "sea_wall")


def _crown(piece, x, z, salt):
    piece.put(x, 0, z, crown_key(x, z, salt))


def _verge(piece, x, z, salt):
    r = jit(x, 0, z, salt + 2)
    piece.put(x, 0, z, "path" if r < 650 else "coarse" if r < 850 else "gravel")


def straight():
    """A straight shore path, 5 wide and 7 long: ``shore_in`` at [2, 0, 0] (north), ``shore_out`` at [2, 0, 6]
    (south); the sea wall on x 4, a lamp post on the verge (x 0) in the middle."""
    salt = 1201
    p = Piece("village_shore_path", "Shore Path", (W, 4, PATH_L), PALETTE)
    for z in range(PATH_L):
        _verge(p, 0, z, salt)
        for x in (1, 2, 3):
            _crown(p, x, z, salt)
        _wall(p, 4, z, salt)
    lantern_post(p, 0, 1, 3)
    p.connector(2, 0, 0, "shore_in", "north", "minecraft:cobblestone")
    p.connector(2, 0, PATH_L - 1, "shore_out", "south", "minecraft:cobblestone")
    p.emit("a cobbled path along the shore with a low stone sea wall and a lamp post",
           ["Runs south from shore_in [2, 0, 0] to shore_out [2, 0, 6]; the sea is on the east (x 4, the wall).",
            "Terrain matching like a street; the planner hangs it from the dock head's shore_out, the tower at its end."])


def bend(seaward: bool):
    """A quarter bend of the shore path, 5 by 5: ``shore_in`` at [2, 0, 0] (north); ``seaward`` it turns east, toward
    the sea, and leaves through ``shore_out`` at [4, 0, 2] (the wall only on the inside corner), else it turns west,
    away from the sea, through [0, 0, 2] (the wall round the outside corner)."""
    salt = 1211 if seaward else 1221
    side = "left" if seaward else "right"
    p = Piece(f"village_shore_path_bend_{side}", f"Shore Path (bend {side})", (BEND, 4, BEND), PALETTE)
    for x in range(BEND):
        for z in range(BEND):
            if seaward:
                wall = (x, z) == (4, 0)
                verge = x == 0 or z == 4
            else:
                wall = x == 4 or z == 4
                verge = (x, z) == (0, 0)
            if wall:
                _wall(p, x, z, salt)
            elif verge:
                _verge(p, x, z, salt)
            else:
                _crown(p, x, z, salt)
    if seaward:
        lantern_post(p, 0, 1, 4)
        p.connector(4, 0, 2, "shore_out", "east", "minecraft:cobblestone")
    else:
        p.put(0, 0, 0, "coarse")
        lantern_post(p, 0, 1, 0)
        p.connector(0, 0, 2, "shore_out", "west", "minecraft:cobblestone")
    p.connector(2, 0, 0, "shore_in", "north", "minecraft:cobblestone")
    out = "[4, 0, 2] (east, toward the sea)" if seaward else "[0, 0, 2] (west, away from the sea)"
    p.emit(f"a quarter bend of the shore path ({side}) where the coast turns",
           [f"shore_in [2, 0, 0] (north), shore_out {out}; the sea is on the left walking along it."])


DECK = 3                   # the mole's walkway row (the dock head's paving row; the sea surface is row 2)


def mole(length: int):
    """A stone mole, 5 wide and ``length`` long, its tip at z 0 (north, out to sea), its landward end at
    z ``length - 1``. ``shore_in`` at [0, 3, length - 3] (west), ``shore_out`` at [2, 3, 0] (north) under the tower."""
    L = length
    salt = 1300 + length
    p = Piece(f"village_mole_{L}", f"Stone Mole ({L})", (W, 7, L), PALETTE)
    for x in range(W):
        for z in range(L):
            face = x in (0, W - 1) or z == 0
            for y in range(DECK):
                if face:
                    r = jit(x, y, z, salt)
                    key = "bricks_mossy" if (y < 2 and r < 450) else "bricks_cracked" if r < 120 else "bricks"
                else:
                    key = "mossy" if jit(x, y, z, salt + 1) < 250 else "cobble"
                p.put(x, y, z, key)
            # the walkway: stone brick kerbs, a cobbled middle with andesite and stone brick patches
            if x in (0, W - 1):
                p.put(x, DECK, z, "bricks")
            else:
                r = jit(x, DECK, z, salt + 2)
                p.put(x, DECK, z, "cobble" if r < 550 else "bricks" if r < 800 else "andesite" if r < 920 else "mossy")
    # the parapets on the seaward run (the landward five rows stay open: the path comes in from the west there), a
    # lamp post in the west parapet halfway out, mooring rings on the walkway
    open_from = L - 5
    for z in range(0, open_from):
        for x in (0, W - 1):
            p.put(x, DECK + 1, z, "sea_wall_mossy" if jit(x, DECK + 1, z, salt) < 250 else "sea_wall")
    mid = max(1, open_from // 2)
    p.put(0, DECK + 1, mid, "fence")
    p.put(0, DECK + 2, mid, "fence")
    p.put(0, DECK + 3, mid, "lantern")
    for z in (2, max(3, open_from - 2)):
        if z < open_from:
            p.put(3, DECK + 1, z, "pirates_n_ships:mooring_ring[face=floor,facing=east,waterlogged=false]")
    lantern_post(p, W - 1, DECK + 1, L - 1)
    p.connector(0, DECK, L - 3, "shore_in", "west", "minecraft:stone_bricks")
    p.connector(2, DECK, 0, "shore_out", "north", "minecraft:stone_bricks")
    p.emit(f"a solid stone mole {L} long with a walkway between parapets, carried out to sea for the lighthouse",
           [f"shore_in [0, 3, {L - 3}] (west, the landward end), shore_out [2, 3, 0] (north, the tip, where the tower hangs).",
            "Row 3 is the walkway (the dock head's paving row); rows 0 to 2 are its body, carried down to the floor by "
            "the footings."])
