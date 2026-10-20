"""Generates the town's stone pier (STR15, art/README.md "Harbour fronts (STR15)") and prints the BuildSpec as JSON.

The village pier's frame (7 wide, 20 long, ``pier_in`` at the south end on the deck row 5, the sea surface row 4,
berths [0, 4, 9] and [6, 4, 9] bow north) in the quay's masonry: a stone brick deck between polished andesite kerbs on
stone pillars (PIER1: cobblestone footings on row 0, carried down to the floor by the footings pass) every four blocks
along both edges, joined by an edge course at the waterline, open water between them. On the deck: bollards at the
berths' bow and stern, mooring rings and cleats, lamp posts at both ends, a ladder down at the seaward end, a bench
and cargo at the landward end. The planner hangs it from a quay run's ``quay_pier_out``; it is never extended."""
from _style import PALETTE, jit, lantern_post
from buildspec import Piece

W, L = 7, 20
DECK = 5
SEA = DECK - 1
WEST, EAST = 1, W - 2
BERTH_Z = 9

p = Piece("village_pier_stone", "Stone Pier", (W, 9, L), PALETTE)
p.palette.update({
    "polished": "minecraft:polished_andesite",
    "bollard": "minecraft:stone_brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]",
    "bollard_cap": "minecraft:stone_brick_slab[type=bottom,waterlogged=false]",
})

PILLAR_ZS = tuple(range(1, L, 4))
for z in PILLAR_ZS:
    for x in (WEST, EAST):
        p.put(x, 0, z, "mossy" if jit(x, 0, z, 1541) < 600 else "cobble")
        for y in range(1, SEA):
            p.put(x, y, z, "bricks_mossy" if y >= SEA - 2 and jit(x, y, z, 1541) < 450 else "bricks")
p.put(3, 0, 1, "cobble")                         # the ladder's backing pillar
p.fill(3, 1, 1, 3, SEA - 1, 1, "bricks")
for x in (WEST, EAST):
    for z in range(L):
        p.put(x, SEA, z, "bricks_mossy" if jit(x, SEA, z, 1542) < 350 else "bricks")
for x in range(WEST + 1, EAST):
    for z in PILLAR_ZS:
        p.put(x, SEA, z, "bricks")

# the deck: andesite kerbs, stone brick paving with weathered patches, a chiseled landing at the sea end
for z in range(L):
    p.put(WEST, DECK, z, "polished")
    p.put(EAST, DECK, z, "polished")
    for x in range(WEST + 1, EAST):
        r = jit(x, DECK, z, 1543)
        p.put(x, DECK, z, "chiseled" if z == 0 else "bricks" if r < 760 else "bricks_mossy" if r < 900 else "bricks_cracked")
for z in (6, 12):
    for x in range(WEST + 1, EAST):
        p.put(x, DECK, z, "andesite")

# bollards at the berths' bow and stern, mooring rings and cleats between
for z in (4, 14):
    for x in (WEST, EAST):
        p.put(x, DECK + 1, z, "bollard")
        p.put(x, DECK + 2, z, "bollard_cap")
for z in (2, 9, 16):
    p.put(WEST, DECK + 1, z, "pirates_n_ships:mooring_ring[face=floor,facing=west,waterlogged=false]")
    p.put(EAST, DECK + 1, z, "pirates_n_ships:mooring_ring[face=floor,facing=east,waterlogged=false]")
for z in (7, 11):
    p.put(WEST, DECK + 1, z, "pirates_n_ships:cleat[face=floor,facing=north]")
    p.put(EAST, DECK + 1, z, "pirates_n_ships:cleat[face=floor,facing=north]")

# lamp posts at the seaward corners and the landward end, a ladder down the end
lantern_post(p, WEST, DECK + 1, 0)
lantern_post(p, EAST, DECK + 1, 0)
lantern_post(p, WEST, DECK + 1, L - 2)
for y in range(SEA - 1, DECK + 1):
    p.put(3, y, 0, "minecraft:ladder[facing=north]")

# the landward end: cargo waiting
p.put(EAST, DECK + 1, L - 3, "minecraft:barrel[facing=up,open=false]")
p.put(EAST, DECK + 1, L - 4, "pirates_n_ships:cargo_barrel")
p.put(WEST, DECK + 1, L - 4, "pirates_n_ships:cargo_crate")
p.put(WEST, DECK + 2, L - 4, "pirates_n_ships:cargo_crate")
p.put(WEST + 1, DECK + 1, L - 4, "pirates_n_ships:cargo_barrel")

p.berth(0, SEA, BERTH_Z, "north")
p.berth(W - 1, SEA, BERTH_Z, "north")
p.connector(3, DECK, L - 1, "pier_in", "south", "minecraft:stone_bricks")

p.emit("stone pier on pillars with bollards, mooring rings, cleats, lamps and two berths",
       ["Runs north from pier_in [3, 5, 19] (south end, deck row 5 = the quay's paving row).",
        "Sea level is row 4; berth markers at [0, 4, 9] and [6, 4, 9], bow north."])
