"""Generates the seafarer town's large warehouse (11x13 walls, two full floors and a loft; STR11) and prints the
BuildSpec as JSON. The building connector is on the north (-z) side, in front of the loading way; row z 0 is the apron.

The village warehouse's big brother, gable-end to the street: a ground storey of cobblestone (mossy at the foot) with
stone brick quoins and barred windows, an upper storey of spruce boards between stripped spruce posts behind a spruce
band, a dark shingle roof with the ridge along z overhanging both eaves on rafter ends, a loft hatch in the front gable
under a hoist beam with a chain and a crate. Inside, two floors of cargo: crates along the west wall (the dockhand's),
barrels and casks along the east wall (the cooper's, with a cooper's bench and stool), a staircase up the back wall,
more stacks and the warehouse chest upstairs, lanterns on both floors. The box is 15 high."""
from _style import DARK, PALETTE, corner_post, jit, lantern_post, rafter_ends, window
from buildspec import Piece

X0, X1, Z0, Z1 = 1, 11, 1, 13
FLOOR2, TOP = 4, 7
ROOF = TOP + 1
MID = 6
p = Piece("village_warehouse_large", "Seafarer Warehouse (large)", (X1 + 2, 15, Z1 + 1), PALETTE)

# floors
p.fill(X0 + 1, 0, Z0 + 1, X1 - 1, 0, Z1 - 1, "spruce")
p.fill(X0 + 1, FLOOR2, Z0 + 1, X1 - 1, FLOOR2, Z1 - 1, "spruce")
# the ground storey: cobblestone going mossy at the foot, stone brick quoins
for y in range(0, FLOOR2):
    for x in range(X0, X1 + 1):
        for z in range(Z0, Z1 + 1):
            if x in (X0, X1) or z in (Z0, Z1):
                mossy = jit(x, y, z, 471) < (600 if y == 0 else 250 if y == 1 else 80)
                p.put(x, y, z, "mossy" if mossy else "cobble")
for x, z in ((X0, Z0), (X1, Z0), (X0, Z1), (X1, Z1), (X0, 7), (X1, 7)):
    for y in range(1, FLOOR2):
        p.put(x, y, z, "bricks_mossy" if y == 1 else "chiseled" if y == 2 and z == 7 else "bricks")
# the upper storey: boards between posts, a band at the floor, plates under the eaves
p.ring(X0, Z0, X1, Z1, FLOOR2, TOP, "boards")
p.fill(X0, FLOOR2, Z0, X1, FLOOR2, Z0, "beam_x")
p.fill(X0, FLOOR2, Z1, X1, FLOOR2, Z1, "beam_x")
p.fill(X0, FLOOR2, Z0 + 1, X0, FLOOR2, Z1 - 1, "beam_z")
p.fill(X1, FLOOR2, Z0 + 1, X1, FLOOR2, Z1 - 1, "beam_z")
for x, z in ((X0, Z0), (X1, Z0), (X0, Z1), (X1, Z1), (X0, 7), (X1, 7), (4, Z0), (8, Z0), (4, Z1), (8, Z1),
             (X0, 4), (X1, 4), (X0, 10), (X1, 10)):
    corner_post(p, x, z, FLOOR2 + 1, TOP)
p.fill(X0, ROOF, Z0 + 1, X0, ROOF, Z1 - 1, "beam_z")
p.fill(X1, ROOF, Z0 + 1, X1, ROOF, Z1 - 1, "beam_z")
# the roof: ridge along z, both eaves overhanging on rafter ends; boarded gables
p.roof_ridge_z(Z0, Z1, X0, X1, ROOF, DARK, "dark_ridge", gable="boards", overhang=1)
rafter_ends(p, [(X0 - 1, TOP, z) for z in range(Z0, Z1 + 1, 2)], "west")
rafter_ends(p, [(X1 + 1, TOP, z) for z in range(Z0, Z1 + 1, 2)], "east")
p.put(MID, ROOF + 2, Z1, "pane")

# the loading way: a 3 wide opening with an oak lintel and posts, a cobbled apron
for x in (MID - 1, MID, MID + 1):
    for y in (1, 2):
        p.clear(x, y, Z0)
    p.put(x, 3, Z0, "frame_x")
    p.put(x, 0, Z0, "cobble")
for x in (MID - 2, MID + 2):
    p.fill(x, 1, Z0, x, 2, Z0, "frame_post")
p.fill(MID - 2, 0, 0, MID + 2, 0, 0, "cobble")
lantern_post(p, MID - 3, 1, 0)
lantern_post(p, MID + 3, 1, 0)
# the loft hatch in the front gable, the hoist beam over it with a chain and a crate
p.put(MID, ROOF + 1, Z0, "minecraft:spruce_trapdoor[facing=north,half=bottom,open=true,powered=false,waterlogged=false]")
p.clear(MID, ROOF + 2, Z0)
p.put(MID, ROOF + 3, Z0, "beam_z")
p.put(MID, ROOF + 3, 0, "beam_z")
p.put(MID, ROOF + 2, 0, "chain_y")
p.put(MID, ROOF + 1, 0, "chain_y")
p.put(MID, ROOF, 0, "crate")

# windows: barred on the ground storey, framed with shutters upstairs
for x in (3, 9):
    p.put(x, 2, Z0, "minecraft:iron_bars")
    window(p, x, 6, Z0, "north", lintel=False)
for z in (4, 10):
    for x in (X0, X1):
        p.put(x, 2, z, "minecraft:iron_bars")
    window(p, X0, 6, z, "west", lintel=False)
    window(p, X1, 6, z, "east", lintel=False)
for x in (3, 9):
    window(p, x, 6, Z1, "south", lintel=False)
    p.put(x, 2, Z1, "minecraft:iron_bars")

# ground floor: crates along the west wall (the dockhand's), barrels along the east (the cooper's), sacks of grain
for z, h in ((3, 3), (4, 2), (5, 3), (6, 1), (8, 2), (9, 3), (10, 2), (11, 3)):
    for y in range(1, h + 1):
        p.put(X0 + 1, y, z, "crate" if (y + z) % 3 else "cargo_barrel")
for z, h in ((3, 2), (5, 3), (9, 2), (11, 1)):
    for y in range(1, h + 1):
        p.put(X0 + 2, y, z, "crate")
for z in range(3, 12):
    if z == 7:
        continue
    p.put(X1 - 1, 1, z, "minecraft:barrel[facing=up,open=false]" if z % 2 else "cargo_barrel")
    if z % 3:
        p.put(X1 - 1, 2, z, "cargo_barrel" if z % 2 else "minecraft:barrel[facing=west,open=false]")
p.put(X1 - 1, 1, 7, "minecraft:smithing_table")                         # the cooper's bench
p.put(X1 - 2, 1, 7, "minecraft:spruce_stairs[facing=east,half=bottom]")
p.put(X1 - 2, 1, 3, "minecraft:hay_block[axis=y]")
p.put(X1 - 2, 1, 4, "minecraft:hay_block[axis=z]")
p.put(X1 - 2, 2, 3, "minecraft:hay_block[axis=x]")
p.put(5, 1, 9, "crate")
p.put(5, 2, 9, "crate")
p.put(6, 1, 9, "cargo_barrel")
p.put(MID, FLOOR2 - 1, 4, "lantern_hanging")
p.put(MID, FLOOR2 - 1, 9, "lantern_hanging")

# the staircase up the back wall (rising east), the hole above it and a rail beside it
for i, x in enumerate(range(4, 8)):
    p.put(x, 1 + i, Z1 - 1, "minecraft:spruce_stairs[facing=east,half=bottom]")
for x in range(4, 7):
    p.clear(x, FLOOR2, Z1 - 1)
    p.put(x, FLOOR2 + 1, Z1 - 2, "fence")

# upper floor: more stacks, the warehouse chest, lanterns from a tie beam
for x, z, h in ((2, 2, 3), (2, 3, 2), (3, 2, 2), (2, 7, 2), (2, 8, 1), (10, 2, 2), (10, 5, 3), (9, 5, 1),
                (10, 6, 2), (10, 9, 3), (9, 9, 2), (5, 4, 1), (7, 4, 2)):
    for y in range(FLOOR2 + 1, FLOOR2 + 1 + h):
        p.put(x, y, z, "crate" if (x + y + z) % 3 else "cargo_barrel")
p.loot_chest(X1 - 1, FLOOR2 + 1, 3, "west", "village/warehouse")
p.put(3, FLOOR2 + 1, 10, "minecraft:hay_block[axis=y]")
p.put(8, FLOOR2 + 1, 10, "barrel_up")
p.fill(X0 + 1, ROOF, 7, X1 - 1, ROOF, 7, "beam_x")
for x in (4, 8):
    p.put(x, TOP, 7, "lantern_hanging")

p.connector(MID, 0, 0, "building_in", "north", "minecraft:cobblestone")
p.emit("a large two-storey warehouse of cobblestone and spruce boards, gable-end to the street, with a hoist beam",
       ["Faces north: the building_in connector is on the -z side in front of the loading way, row z 0 is the apron."])
