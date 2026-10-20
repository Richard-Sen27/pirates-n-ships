"""Generates the small jetty of the harbour front (STR15, art/README.md "Harbour fronts (STR15)") and prints the
BuildSpec as JSON.

A 3 wide plank jetty 12 long on spruce piles (cobblestone footings on row 0, carried down to the floor by the footings
pass), the deck on row 5 level with the quay's paving, the sea surface row 4; columns x 0 and x 4 hold the two berth
markers [0, 4, 6] and [4, 4, 6], bow north. A lamp post and a ladder at the seaward end, cleats and a ring along the
edges, a barrel and a bait bin. ``pier_in`` at [2, 5, 11] (south): the planner hangs it from a quay run's ``quay_pier_out``;
it is never extended."""
from _style import PALETTE, lantern_post
from buildspec import Piece

W, L = 5, 12
DECK = 5
SEA = DECK - 1
WEST, EAST = 1, W - 2
BERTH_Z = 6

p = Piece("village_jetty_small", "Small Jetty", (W, 9, L), PALETTE)

# piles on footings every four blocks along both edges, a cross beam at the waterline under each pair
for z in range(1, L, 4):
    for x in (WEST, EAST):
        p.put(x, 0, z, "mossy" if (x + z) % 3 else "cobble")
        p.fill(x, 1, z, x, SEA, z, "pile")
    p.put(2, SEA, z, "beam_x")
p.put(2, 0, 1, "cobble")                         # the ladder's backing pile
p.fill(2, 1, 1, 2, SEA, 1, "pile")
# the deck: stringers on the edges, planks between, a weathered board or two
p.fill(WEST, DECK, 0, WEST, DECK, L - 1, "beam_z")
p.fill(EAST, DECK, 0, EAST, DECK, L - 1, "beam_z")
p.fill(2, DECK, 0, 2, DECK, L - 1, "spruce")
for z in (3, 8):
    p.put(2, DECK, z, "dark")

# the seaward end: a lamp post on the west, a ladder down the middle; cleats, a ring, a barrel and a bait bin
lantern_post(p, WEST, DECK + 1, 0)
for y in range(SEA - 1, DECK + 1):
    p.put(2, y, 0, "minecraft:ladder[facing=north]")
for z in (3, 9):
    p.put(WEST, DECK + 1, z, "pirates_n_ships:cleat[face=floor,facing=north]")
    p.put(EAST, DECK + 1, z, "pirates_n_ships:cleat[face=floor,facing=north]")
p.put(EAST, DECK + 1, 6, "pirates_n_ships:mooring_ring[face=floor,facing=east,waterlogged=false]")
p.put(EAST, DECK + 1, 1, "minecraft:barrel[facing=up,open=false]")
p.put(EAST, DECK + 1, L - 2, "minecraft:composter[level=0]")

p.berth(0, SEA, BERTH_Z, "north")
p.berth(W - 1, SEA, BERTH_Z, "north")
p.connector(2, DECK, L - 1, "pier_in", "south", "minecraft:spruce_planks")

p.emit("a small plank jetty on spruce piles with a lamp, a ladder, cleats and two berths",
       ["Runs north from pier_in [2, 5, 11] (south end, deck row 5 = the quay's paving row).",
        "Sea level is row 4; berth markers at [0, 4, 6] and [4, 4, 6], bow north."])
