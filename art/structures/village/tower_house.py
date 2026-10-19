"""Generates the seafarer town's tower house (7x6 footprint, three storeys under a red tile roof; STR11) and prints
the BuildSpec as JSON. The door and the building connector are on the north (-z) side; row z 0 is the doorstep.

A tall narrow house: a mossy plinth, white render between stripped spruce corner posts, spruce bands at both upper
floors, framed windows with shutters and sills on every storey, a red tile roof with the ridge along x overhanging the
front and the back on rafter ends, boarded gables with a light, a brick chimney standing against the east gable. A
ladder runs up the back east corner through all floors. Ground floor: the hearth, a crafting bench, a table with a
chair, a hanging lantern. First floor: the household chest, a bookshelf, a barrel with a lantern. Top floor: the bed
under the roof, a lantern, a rug. The box is 15 high."""
from _style import (PALETTE, TILE, bed, bench, chimney, corner_post, door_frame, hearth, plinth, rafter_ends, table,
                    trim_band, window)
from buildspec import Piece

X0, X1, Z0, Z1 = 0, 6, 1, 6
FLOORS = (4, 8)
TOP = 10
DOOR = 3
p = Piece("village_tower_house", "Seafarer Tower House", (X1 + 2, 15, Z1 + 2), PALETTE)

p.fill(X0 + 1, 0, Z0 + 1, X1 - 1, 0, Z1 - 1, "spruce")
for f in FLOORS:
    p.fill(X0 + 1, f, Z0 + 1, X1 - 1, f, Z1 - 1, "spruce")
p.ring(X0, Z0, X1, Z1, 1, TOP, "render")
for x, z in ((X0, Z0), (X1, Z0), (X0, Z1), (X1, Z1)):
    corner_post(p, x, z, 1, TOP)
plinth(p, X0, Z0, X1, Z1, y=1)
for f in FLOORS:
    trim_band(p, X0, Z0, X1, Z1, f)

# the roof: ridge along x, eaves over the doorstep and the back on rafter ends; boarded gables over a band, a light
p.roof_ridge_x(X0, X1, Z0, Z1, TOP + 1, TILE, "tile_ridge", "boards", plate="beam_x")
trim_band(p, X0, Z0, X1, Z1, TOP + 1, only=("boards",))
p.put(X0, TOP + 2, 3, "pane")
rafter_ends(p, [(x, TOP, Z0 - 1) for x in range(X0, X1 + 1, 2)], "north")
rafter_ends(p, [(x, TOP, Z1 + 1) for x in range(X0, X1 + 1, 2)], "south")

# the door under its hood; windows on every storey
door_frame(p, DOOR, 1, Z0, "north", posts=False)
p.put(DOOR, 0, 0, "bricks")
window(p, 5, 2, Z0, "north")
window(p, 1, 2, Z0, "north")
for x in (2, 4):
    window(p, x, 6, Z0, "north")
window(p, DOOR, 9, Z0, "north")
window(p, X0, 2, 4, "west", lintel=False)
window(p, X0, 6, 3, "west", lintel=False)
window(p, X0, 9, 4, "west", lintel=False)
window(p, X1, 6, 4, "east", lintel=False)
window(p, X1, 9, 4, "east", lintel=False)
window(p, DOOR, 2, Z1, "south", lintel=False)
window(p, 2, 6, Z1, "south", lintel=False)
window(p, 3, 9, Z1, "south", lintel=False)
p.put(2, 6, 0, "minecraft:potted_red_tulip")

# the chimney against the east gable, the hearth inside
chimney(p, X1 + 1, 3, 0, 13)
hearth(p, X1 - 1, 1, 3, "west")

# the ladder up the back east corner through both floors
for f0, f1 in ((0, FLOORS[0]), (FLOORS[0], FLOORS[1])):
    p.fill(X1 - 1, f0 + 1, Z1 - 1, X1 - 1, f1 - 1, Z1 - 1, "minecraft:ladder[facing=north,waterlogged=false]")
    p.put(X1 - 1, f1, Z1 - 1, "minecraft:spruce_trapdoor[facing=north,half=top,open=true,powered=false,waterlogged=false]")

# ground floor: a crafting bench, a table with a chair, a lantern
p.put(1, 1, 2, "minecraft:crafting_table")
p.put(1, 2, 2, "minecraft:flower_pot")
table(p, 1, 1, 4)
bench(p, 2, 1, 4, "west")
p.put(1, 1, 5, "barrel_up")
p.put(DOOR, FLOORS[0] - 1, 4, "lantern_hanging")
# first floor: the chest, a bookshelf, a barrel with a lantern
p.loot_chest(1, FLOORS[0] + 1, 5, "east", "village/house")
p.put(1, FLOORS[0] + 1, 2, "minecraft:bookshelf")
p.put(4, FLOORS[0] + 1, 2, "barrel_up")
p.put(4, FLOORS[0] + 2, 2, "lantern")
p.put(2, FLOORS[0] + 1, 4, "minecraft:brown_carpet")
# top floor: the bed under the roof, a lantern, a rug
bed(p, 2, FLOORS[1] + 1, 3, "south", "red")
p.put(4, FLOORS[1] + 1, 2, "barrel_up")
p.put(4, FLOORS[1] + 2, 2, "lantern")
p.put(3, FLOORS[1] + 1, 3, "minecraft:red_carpet")

p.connector(DOOR, 0, 0, "building_in", "north", "minecraft:cobblestone")
p.emit("a tall narrow three-storey town house: white render on spruce posts, red tile roof, chimney on the gable",
       ["Faces north: the door and the building_in connector are on the -z side.",
        "y 0 is the foundation row; floors at y 4 and 8."])
