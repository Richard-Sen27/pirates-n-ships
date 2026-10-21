"""Generates the harbour front's boathouse (STR15, art/README.md "Harbour fronts (STR15)") and prints the BuildSpec as
JSON. The building connector is on the north (-z) side, before the boat doors; row z 0 is the apron toward the quay.

A timber shed gable-end to the quay (11 by 9): a cobblestone plinth, spruce boards between stripped spruce posts over a
spruce band, a dark shingle roof with the ridge along z and rafter ends, a wide boat way in the front gable between
oak posts under a lintel and a hoist beam, framed windows with recessed sills on the sides. Inside: a rowing boat up on
trestles, oars leaning on the wall, nets, a workbench and a tar pot, a lantern on a tie beam."""
from _style import DARK, PALETTE, corner_post, jit, plinth, window
from buildspec import Piece

X0, X1, Z0, Z1 = 0, 10, 1, 9
TOP = 4

p = Piece("village_boathouse", "Boathouse", (X1 + 1, 12, Z1 + 1), PALETTE)

# floor: gravel and planks, the boat way cobbled
p.fill(X0 + 1, 0, Z0 + 1, X1 - 1, 0, Z1 - 1, "spruce")
for x in range(3, 8):
    for z in range(Z0, Z1):
        p.put(x, 0, z, "gravel" if jit(x, 0, z, 1551) < 500 else "cobble")
# walls: boards between posts on a plinth, a band under the eaves
p.ring(X0, Z0, X1, Z1, 1, TOP, "boards")
for x, z in ((X0, Z0), (X1, Z0), (X0, Z1), (X1, Z1), (X0, 5), (X1, 5), (5, Z1)):
    corner_post(p, x, z, 0, TOP)
plinth(p, X0, Z0, X1, Z1, y=1)
p.fill(X0 + 1, TOP, Z0, X1 - 1, TOP, Z0, "beam_x")
p.fill(X0 + 1, TOP, Z1, X1 - 1, TOP, Z1, "beam_x")
p.fill(X0, TOP, Z0 + 1, X0, TOP, Z1 - 1, "beam_z")
p.fill(X1, TOP, Z0 + 1, X1, TOP, Z1 - 1, "beam_z")
# the roof, ridge along z, boarded gables
p.roof_ridge_z(Z0, Z1, X0, X1, TOP + 1, DARK, "dark_ridge", gable="boards")
# the boat way: 5 wide, 3 high, oak posts and a lintel, a hoist beam out over the apron with a chain
for x in range(3, 8):
    for y in range(1, 4):
        p.clear(x, y, Z0)
    p.put(x, TOP, Z0, "frame_x")
    p.put(x, 0, Z0, "cobble")
for x in (2, 8):
    p.fill(x, 1, Z0, x, 3, Z0, "frame_post")
p.fill(3, 0, 0, 7, 0, 0, "cobble")
p.put(5, TOP + 2, Z0, "beam_z")
p.put(5, TOP + 2, 0, "beam_z")
p.put(5, TOP + 1, 0, "chain_y")
# windows on the long walls (recessed sills on the box faces), one in the back gable
for z in (3, 7):
    window(p, X0, 2, z, "west", lintel=False)
    window(p, X1, 2, z, "east", lintel=False)
window(p, 5, 2, Z1, "south", lintel=False)
p.put(5, 3, Z1, "frame_x")

# inside: the boat on two trestles along the boat way, its bow to the doors
for z in (4, 7):
    p.put(4, 1, z, "fence")
    p.put(6, 1, z, "fence")
    p.fill(4, 2, z, 6, 2, z, "beam_x")
for z in range(4, 8):
    p.put(5, 3, z, "spruce")
    p.put(4, 3, z, "minecraft:spruce_slab[type=bottom]")
    p.put(6, 3, z, "minecraft:spruce_slab[type=bottom]")
p.put(5, 3, 3, "minecraft:spruce_stairs[facing=south,half=bottom]")
p.put(5, 3, 8, "minecraft:spruce_stairs[facing=north,half=bottom]")
# oars leaning on the west wall, nets on the east wall, a workbench, a tar pot and a barrel at the back
for z in (2, 3):
    p.put(X0 + 1, 1, z, "minecraft:spruce_trapdoor[facing=east,half=bottom,open=true]")
p.put(X1 - 1, 2, 3, "net")
p.put(X1 - 1, 2, 4, "net")
p.put(X1 - 1, 1, 7, "minecraft:crafting_table")
p.put(X1 - 1, 1, 8, "minecraft:cauldron")
p.put(X0 + 1, 1, 8, "minecraft:barrel[facing=up,open=false]")
p.put(X0 + 1, 1, 7, "pirates_n_ships:cargo_crate")
# a tie beam across the shed with a lantern hanging from it
p.fill(X0 + 1, TOP, 5, X1 - 1, TOP, 5, "beam_x")
p.put(5, TOP - 1, 5, "lantern_hanging")

p.connector(5, 0, 0, "building_in", "north", "minecraft:cobblestone")
p.emit("a timber boathouse with a wide boat way, a rowing boat on trestles, oars, nets and a workbench",
       ["Faces north: the boat way and the building_in connector [5, 0, 0] are on the -z side, row z 0 is the apron."])
