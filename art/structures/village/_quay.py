"""STR15 helpers: the harbour front's quay runs (art/README.md, "Harbour fronts (STR15)"). The planner
(``world.structure.HarbourPlanner``) hangs them along the shore from the dock head's quay edge; the jigsaw never draws
them.

A quay run is 7 along the shore (x) and 6 deep (z), the sea to the north as on the dock head: its paving (row 5) is the
dock head's paving row, one above the sea surface (row 4), so the runs continue the dock head's quay. The paving stands
on stone pillars (PIER1, as the outpost's quay: a cobblestone footing at row 0 that the footings pass carries down to
the sea floor, stone bricks above, an edge course at the waterline along the sea edge), open water between them where
the run stands over the shallows; where it stands on the beach the pillars stand in the ground. The three rows over the
paving are cave air, so a bank one row higher than the quay is cut back.

Connectors (all read by the planner only): ``quay_run`` on both side faces at [0, 5, 3] (west) and [6, 5, 3] (east),
so a run hangs either way along the shore without a mirror; ``quay_pier_out`` at [3, 5, 0] (north, the sea edge)
draws a pier from ``village/quay_piers``; ``quay_building_out`` at [3, 5, 5] (south, the land edge) a building from
``village/quay_buildings``, its door toward the quay. The end cap is 3 along the shore."""
from __future__ import annotations

from _style import PALETTE, POOL, jit, lantern_post  # first: it puts buildspec on the path
import buildspec
from buildspec import EMPTY_POOL, Piece

L, D, H = 7, 6, 10          # along the shore, inland, high
DECK = 5                    # the paving row (the dock head's row 0)
SEA = DECK - 1              # the sea surface row
SIDE_Z = 3                  # the side connectors' row (the dock head's shore connector's row)
PIER_X = 3                  # the pier and building connectors' column
END_L = 3                   # the end cap's length

buildspec.CONNECTORS.update({
    "quay_run": ("quay_run", EMPTY_POOL, "aligned"),
    "quay_pier_out": ("pier_in", f"{POOL}/quay_piers", "aligned"),
    "quay_building_out": ("building_in", f"{POOL}/quay_buildings", "rollable"),
})

PALETTE.update({
    "bollard": "minecraft:stone_brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]",
    "bollard_cap": "minecraft:stone_brick_slab[type=bottom,waterlogged=false]",
    "parapet": "minecraft:stone_brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]",
    "parapet_mossy": "minecraft:mossy_stone_brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]",
    "ring_n": "pirates_n_ships:mooring_ring[face=floor,facing=north,waterlogged=false]",
    "cave_air": "minecraft:cave_air",
    "polished": "minecraft:polished_andesite",
})


def _paving(x, z, salt) -> str:
    r = jit(x, DECK, z, salt)
    if z == 0:
        return "chiseled" if r < 820 else "bricks_mossy"
    if z == D - 1:
        return "polished" if r < 700 else "andesite"
    return "bricks" if r < 720 else "bricks_mossy" if r < 860 else "bricks_cracked"


def base(p: Piece, length: int, salt: int, pillars=(1, 5), bollards=(1, 5), ring=True, lamp=True):
    """The quay's body: pillars at ``pillars`` (x) on the sea edge and the middle row, the edge course at the waterline,
    the paving, bollards on the sea edge, a mooring ring and a lamp post on the land edge; cave air over the paving."""
    for x in pillars:
        for z in (0, SIDE_Z):
            p.put(x, 0, z, "mossy" if jit(x, 0, z, salt) < 600 else "cobble")
            for y in range(1, SEA):
                p.put(x, y, z, "bricks_mossy" if y >= SEA - 2 and jit(x, y, z, salt) < 450 else "bricks")
            p.put(x, SEA, z, "bricks")
    for x in range(length):
        p.put(x, SEA, 0, "bricks_mossy" if jit(x, SEA, 0, salt + 1) < 400 else "bricks")
    for x in range(length):
        for z in range(D):
            p.put(x, DECK, z, _paving(x, z, salt))
    for x in bollards:
        p.put(x, DECK + 1, 0, "bollard")
        p.put(x, DECK + 2, 0, "bollard_cap")
    if ring:
        p.put(PIER_X - 1 if length > 4 else 1, DECK + 1, 0, "ring_n")
    if lamp:
        lantern_post(p, 0, DECK + 1, D - 1)


def clear_above(p: Piece, length: int):
    """Cave air over the paving where nothing stands (a bank up to the quay's row plus one is cut back)."""
    for x in range(length):
        for z in range(D):
            for y in range(DECK + 1, DECK + 4):
                if p.get(x, y, z) is None and (x, y, z) not in p.jigsaws:
                    p.put(x, y, z, "cave_air")


def side_connectors(p: Piece, length: int):
    p.connector(0, DECK, SIDE_Z, "quay_run", "west", "minecraft:stone_bricks")
    p.connector(length - 1, DECK, SIDE_Z, "quay_run", "east", "minecraft:stone_bricks")


def run_connectors(p: Piece, pier=True):
    """The run's connectors; only the plain run hangs a pier (the crane's jib and the slip stand on its sea edge)."""
    side_connectors(p, L)
    if pier:
        p.connector(PIER_X, DECK, 0, "quay_pier_out", "north", "minecraft:chiseled_stone_bricks")
    p.connector(PIER_X, DECK, D - 1, "quay_building_out", "south", "minecraft:polished_andesite")


def quay_run():
    p = Piece("village_quay_run", "Quay", (L, H, D), PALETTE)
    base(p, L, 1501)
    # cargo waiting by the sea edge, clear of the pier's landing and the building's door
    p.put(5, DECK + 1, 2, "pirates_n_ships:cargo_barrel")
    p.put(6, DECK + 1, 1, "minecraft:barrel[facing=up,open=false]")
    clear_above(p, L)
    run_connectors(p)
    p.emit("a paved stone quay along the shore with bollards, a mooring ring and a lamp post",
           ["7 along the shore, 6 deep; paving row 5 = the dock head's row 0, sea surface row 4, pillar footings row 0.",
            "quay_run on both sides [0, 5, 3] and [6, 5, 3], quay_pier_out [3, 5, 0] north, quay_building_out [3, 5, 5] south."])


def quay_crane():
    p = Piece("village_quay_crane", "Quay with a Crane", (L, H, D), PALETTE)
    base(p, L, 1511, ring=False)
    # a timber hoist crane: a spruce post braced by stairs, a fence jib out over the sea edge with the hoist chain and
    # a lantern, a crate on the hook resting on the kerb
    cx, cz = 2, 2
    p.fill(cx, DECK + 1, cz, cx, H - 1, cz, "pile")
    p.put(cx - 1, DECK + 1, cz, "minecraft:dark_oak_stairs[facing=east,half=bottom]")
    p.put(cx + 1, DECK + 1, cz, "minecraft:dark_oak_stairs[facing=west,half=bottom]")
    p.put(cx, DECK + 1, cz + 1, "minecraft:dark_oak_stairs[facing=north,half=bottom]")
    p.put(cx, H - 1, cz - 1, "fence")
    p.put(cx, H - 1, cz - 2, "fence")
    p.put(cx, H - 2, cz - 2, "chain_y")
    p.put(cx, H - 3, cz - 2, "chain_y")
    p.put(cx, DECK + 1, cz - 2, "crate")
    p.put(cx, H - 2, cz - 1, "lantern_hanging")
    # crates and barrels stacked behind the crane
    for x, y, z in ((4, DECK + 1, 3), (5, DECK + 1, 3), (4, DECK + 2, 3), (5, DECK + 1, 4)):
        p.put(x, y, z, "crate" if (x + y) % 2 else "cargo_barrel")
    p.put(5, DECK + 2, 3, "minecraft:barrel[facing=up,open=false]")
    clear_above(p, L)
    run_connectors(p, pier=False)
    p.emit("a quay run with a timber hoist crane over the sea edge and stacked cargo",
           ["As the quay run; the crane's post at [2, 6..9, 2], its jib north to the sea edge with the hoist chain."])


def quay_stairs():
    p = Piece("village_quay_stairs", "Quay with Water Stairs", (L, H, D), PALETTE)
    base(p, L, 1521, bollards=(1, 5), ring=False)
    # a slip cut into the sea edge (x 2..4, z 0..2): stone stairs down to the water on its west side, a rowing boat
    # moored in it, tied to a ring on the paving beside it
    for x in range(2, 5):
        for z in range(0, 3):
            p.put(x, DECK, z, "cave_air")
            if z == 0:
                p.clear(x, SEA, z)
    for x in range(2, 5):
        p.put(x, SEA, 3, "bricks")                          # the slip's back wall under the paving
    p.put(2, DECK, 2, "minecraft:stone_brick_stairs[facing=south,half=bottom,waterlogged=false]")
    p.put(2, SEA, 2, "bricks")
    p.put(2, SEA, 1, "minecraft:stone_brick_stairs[facing=south,half=bottom,waterlogged=true]")
    p.put(2, SEA - 1, 1, "bricks")
    p.put(2, SEA, 0, "minecraft:stone_brick_slab[type=bottom,waterlogged=true]")
    p.put(2, SEA - 1, 0, "bricks")
    # the boat: a spruce hull of slabs with a pointed bow (north), a thwart of planks, an oar laid in it
    for z in (0, 1, 2):
        for x in (3, 4):
            p.put(x, SEA, z, "minecraft:spruce_slab[type=bottom,waterlogged=true]")
    p.put(3, SEA, 1, "spruce")
    p.put(4, SEA, 1, "spruce")
    p.put(5, DECK + 1, 1, "pirates_n_ships:mooring_ring[face=floor,facing=west,waterlogged=false]")
    clear_above(p, L)
    run_connectors(p, pier=False)
    p.emit("a quay run with stone stairs down to the water and a moored rowing boat in a slip",
           ["As the quay run; the slip at x 2..4, z 0..2 with the stairs down its west side."])


def quay_end():
    p = Piece("village_quay_end", "Quay End", (END_L, H, D), PALETTE)
    base(p, END_L, 1531, pillars=(1,), bollards=(), ring=False, lamp=False)
    # a low parapet round the sea edge and a lamp at the corner
    for x in range(END_L):
        p.put(x, DECK + 1, 0, "parapet_mossy" if jit(x, DECK + 1, 0, 1531) < 300 else "parapet")
    lantern_post(p, 1, DECK + 1, 1)
    clear_above(p, END_L)
    side_connectors(p, END_L)
    p.emit("the end of a quay run: a low parapet on the sea edge and a lamp",
           ["3 along the shore, 6 deep, the quay's rows; quay_run on both sides [0, 5, 3] and [2, 5, 3]."])
