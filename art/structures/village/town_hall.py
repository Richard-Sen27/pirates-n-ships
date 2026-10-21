"""Generates the seafarer town's town hall (11x11 walls, two storeys, gable-end to the street; STR11) and prints the
BuildSpec as JSON. The door and the building connector are on the north (-z) side; row z 0 is the porch.

Ground floor: the hall, a map table under a hanging lantern, a cartography table, shelves of records, a lectern, two
benches before the hearth on the east wall, a staircase up the west wall. Upper floor: the council room, a long table
down the middle with chairs on both sides and one at its head, bookshelves, the town's chest. The town bell hangs on a
beam out of the front gable, under a little hood. The box is 15 high (bell and chimney cap included).

Look (ST4a): a mossy cobblestone plinth, white render between stripped spruce posts and the stripped oak door posts, a
spruce band at the upper floor, framed windows with shutters and sills, a red tile roof with the ridge along z
overhanging both eaves on rafter ends, boarded gables over a spruce band, a brick chimney on the east wall."""
from _style import (PALETTE, TILE, bench, chimney, corner_post, door_frame, flagpole, hanging_sign, hearth, lantern_post,
                    plinth, rafter_ends, stairs_state, table, trim_band, window)
from buildspec import Piece

X0, X1, Z0, Z1 = 1, 11, 1, 11      # walls
FLOOR2, TOP = 4, 7                  # the upper floor's boards, the last wall row
ROOF = TOP + 1
DOOR = 6

p = Piece("village_town_hall", "Seafarer Town Hall", (X1 + 2, 15, Z1 + 1), PALETTE)

# floors
p.fill(X0 + 1, 0, Z0 + 1, X1 - 1, 0, Z1 - 1, "oak")
p.fill(X0 + 1, FLOOR2, Z0 + 1, X1 - 1, FLOOR2, Z1 - 1, "spruce")

# walls: render between stripped spruce posts, the oak door posts; the plinth, a band at the upper floor
p.ring(X0, Z0, X1, Z1, 1, TOP, "render")
for x, z in ((X0, Z0), (X1, Z0), (X0, Z1), (X1, Z1), (X0, 6), (X1, 6), (4, Z1), (8, Z1)):
    corner_post(p, x, z, 1, TOP)
for x in (DOOR - 1, DOOR + 1):
    corner_post(p, x, Z0, 1, TOP, "oak_post")
plinth(p, X0, Z0, X1, Z1, y=1, keep=("post", "oak_post"))
trim_band(p, X0, Z0, X1, Z1, FLOOR2)
# the wall plates under the eaves
p.fill(X0, ROOF, Z0 + 1, X0, ROOF, Z1 - 1, "beam_z")
p.fill(X1, ROOF, Z0 + 1, X1, ROOF, Z1 - 1, "beam_z")

# the roof: ridge along z, both eaves overhanging; boarded gables over a spruce band, a light in each
p.roof_ridge_z(Z0, Z1, X0, X1, ROOF, TILE, "tile_ridge", gable="boards", overhang=1)
trim_band(p, X0, Z0, X1, Z1, ROOF, only=("boards",))
p.put(DOOR, ROOF + 2, Z0, "pane")
p.put(DOOR, ROOF + 2, Z1, "pane")
rafter_ends(p, [(X0 - 1, TOP, z) for z in range(Z0, Z1 + 1, 2)], "west")
rafter_ends(p, [(X1 + 1, TOP, z) for z in range(Z0, Z1 + 1, 2)], "east")

# the bell on a beam out of the front gable, a hood over it
p.put(DOOR, ROOF + 4, Z0, "beam_z")
p.put(DOOR, ROOF + 4, 0, "beam_z")
p.put(DOOR, ROOF + 3, 0, "minecraft:bell[attachment=ceiling,facing=north,powered=false]")
p.put(DOOR - 1, ROOF + 5, 0, stairs_state("spruce", "east"))
p.put(DOOR + 1, ROOF + 5, 0, stairs_state("spruce", "west"))
p.put(DOOR, ROOF + 5, 0, "minecraft:spruce_slab[type=bottom]")

# the door under its hood, the porch with lantern posts and a sign
door_frame(p, DOOR, 1, Z0, "north", posts=False)
p.fill(3, 0, 0, 9, 0, 0, "cobble")
p.put(DOOR, 0, 0, "bricks")
lantern_post(p, 4, 1, 0)
lantern_post(p, 8, 1, 0)
p.put(1, 3, 0, "fence")
hanging_sign(p, 1, 2, 0, 8, ["Town Hall", "", "~ Council ~"])

# windows: tall ones downstairs, shutters and sills where the box leaves room
for x in (3, 9):
    window(p, x, 2, Z0, "north")
    window(p, x, 5, Z0, "north", height=2, sill=False)
window(p, DOOR, 5, Z0, "north", height=2, sill=False)
for z in (3, 9):
    window(p, X0, 2, z, "west", lintel=False)
    window(p, X0, 5, z, "west", height=2, lintel=False)
    window(p, X1, 5, z, "east", height=2, lintel=False)
window(p, X1, 2, 3, "east", lintel=False)
for x in (2, 6, 10):
    window(p, x, 2, Z1, "south", lintel=False)
    window(p, x, 5, Z1, "south", height=2, lintel=False, sill_out=True)

# the chimney on the east wall, the hearth at its foot with two benches before it
chimney(p, X1, 8, 1, 13)
hearth(p, X1 - 1, 1, 8, "west")
bench(p, X1 - 2, 1, 8, "east")
bench(p, X1 - 2, 1, 9, "east")

# the hall: a map table under a lantern, records, a lectern, a cartography table, a crate of papers
for x in (5, 6, 7):
    table(p, x, 1, 5)
p.put(DOOR, FLOOR2 - 1, 5, "lantern_hanging")
p.fill(6, 1, Z1 - 1, 8, 2, Z1 - 1, "minecraft:bookshelf")
p.put(6, 3, Z1 - 1, "minecraft:flower_pot")
p.put(8, 3, Z1 - 1, "lantern")
p.put(X1 - 1, 1, 3, "minecraft:lectern[facing=west,has_book=false,powered=false]")
p.put(X1 - 1, 1, 5, "minecraft:cartography_table")
p.put(4, 1, Z1 - 1, "barrel_up")
p.put(4, 2, Z1 - 1, "lantern")
p.put(5, 1, Z1 - 1, "crate")
p.put(2, 1, 2, "minecraft:spruce_stairs[facing=west,half=bottom]")
p.put(3, 1, 2, "minecraft:spruce_stairs[facing=east,half=bottom]")
for z in range(3, 8):
    p.put(DOOR, 0, z, "minecraft:red_terracotta" if z % 2 else "oak")

# the staircase up the west wall (rising north), the hole above it and a rail beside it
for i, z in enumerate(range(Z1 - 1, Z1 - 5, -1)):
    p.put(X0 + 1, 1 + i, z, "minecraft:spruce_stairs[facing=north,half=bottom]")
for z in range(Z1 - 3, Z1):
    p.clear(X0 + 1, FLOOR2, z)
    p.put(X0 + 2, FLOOR2 + 1, z, "fence")

# the council room: a long table, chairs on both sides and one at its head, a red runner, shelves, the town's chest
for x in range(4, 9):
    table(p, x, FLOOR2 + 1, 6)
for x in (4, 6, 8):
    bench(p, x, FLOOR2 + 1, 5, "south")
    bench(p, x, FLOOR2 + 1, 7, "north")
bench(p, 9, FLOOR2 + 1, 6, "west")
for x in range(4, 9):
    p.put(x, FLOOR2 + 1, 3, "minecraft:red_carpet")
p.fill(X1 - 1, FLOOR2 + 1, 2, X1 - 1, FLOOR2 + 2, 3, "minecraft:bookshelf")
p.loot_chest(X1 - 1, FLOOR2 + 1, Z1 - 1, "north", "village/town_hall")
p.put(X1 - 2, FLOOR2 + 1, Z1 - 1, "barrel_up")
p.put(X1 - 2, FLOOR2 + 2, Z1 - 1, "lantern")
p.fill(X0 + 1, ROOF, 6, X1 - 1, ROOF, 6, "beam_x")              # a tie beam under the ridge
for x in (3, DOOR, 9):
    p.put(x, TOP, 6, "lantern_hanging")

# FLG5: the village's flag on a tall pole on a pedestal at the porch's east end, over the eaves
p.fill(10, 0, 0, 12, 0, 0, "cobble")
flagpole(p, 11, 2, 0, 9, "west")

p.connector(DOOR, 0, 0, "building_in", "north", "minecraft:cobblestone")
p.emit("a two-storey town hall, gable-end to the street, with the town bell on the front gable",
       ["Faces north: the door and the building_in connector are on the -z side, row z 0 is the porch.",
        "The bell hangs at x 6, y 11, z 0 from a beam out of the front gable."])
