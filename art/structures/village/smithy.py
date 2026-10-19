"""Generates the seafarer town's smithy (13x9 footprint; STR11) and prints the BuildSpec as JSON. The building
connector is on the north (-z) side, in front of the open forge; row z 0 is the apron.

An open-fronted forge under a dark shingle roof on posts, and the smith's room on its west side. The forge: a brick
hearth with a blast furnace in the back east corner under a brick hood and chimney, the anvil in the middle, a
grindstone, a smithing table and a barrel of iron by the back wall, chains and a lantern from the tie beam, a water
trough (a cauldron), a heap of coal; the floor gravel and cobblestone. The room: white render between stripped spruce
posts on the mossy plinth, framed windows, a door into the forge, the smith's bed, chest and a lantern.

The ridge runs along x; both eaves overhang on rafter ends; the gables are boarded."""
from _style import (DARK, PALETTE, bed, chimney, corner_post, door, jit, lantern_post, plinth, rafter_ends, trim_band,
                    window)
from buildspec import Piece

X0, XR, X1, Z0, Z1 = 0, 4, 12, 1, 9     # the room x 0..4, the forge x 4..12
TOP = 4
p = Piece("village_smithy", "Seafarer Smithy", (X1 + 1, 13, Z1 + 2), PALETTE)

# the forge's floor: gravel, cobblestone and coarse dirt, a cobbled apron
for x in range(XR + 1, X1):
    for z in range(Z0, Z1):
        r = jit(x, 0, z, 531)
        p.put(x, 0, z, "cobble" if r < 450 else "gravel" if r < 800 else "coarse")
for x in range(6, 11):
    p.put(x, 0, 0, "cobble" if jit(x, 0, 0, 532) < 700 else "gravel")

# the room: floor, render walls between posts, the plinth, windows, a door into the forge
p.fill(X0 + 1, 0, Z0 + 1, XR - 1, 0, Z1 - 1, "spruce")
p.ring(X0, Z0, XR, Z1, 1, TOP, "render")
for x, z in ((X0, Z0), (XR, Z0), (X0, Z1), (XR, Z1), (X0, 5)):
    corner_post(p, x, z, 1, TOP)
plinth(p, X0, Z0, XR, Z1, y=1)
trim_band(p, X0, Z0, XR, Z1, TOP)
window(p, 2, 2, Z0, "north")
for z in (3, 7):
    window(p, X0, 2, z, "west", lintel=False)
window(p, 2, 2, Z1, "south", lintel=False)
door(p, XR, 1, 6, facing="west", hinge="right")
p.put(XR, 3, 6, "frame_z")

# the forge's frame: posts at the open front's corners and along the east side, a lintel beam, a low back wall
for x, z in ((X1, Z0), (X1, 5), (X1, Z1), (8, Z1)):
    corner_post(p, x, z, 1, TOP)
p.fill(XR + 1, TOP, Z0, X1 - 1, TOP, Z0, "beam_x")
p.fill(X1, TOP, Z0 + 1, X1, TOP, Z1 - 1, "beam_z")
for x in range(XR + 1, X1):
    if p.get(x, 1, Z1) is None:
        for y in (0, 1, 2):
            p.put(x, y, Z1, "mossy" if jit(x, y, Z1, 533) < (500 if y < 2 else 150) else "cobble")
        p.put(x, 3, Z1, "render")
        p.put(x, TOP, Z1, "beam_x")
for z in range(Z0 + 1, Z1):
    if p.get(X1, 1, z) is None:
        p.put(X1, 0, z, "mossy" if jit(X1, 0, z, 534) < 500 else "cobble")
        p.put(X1, 1, z, "mossy" if jit(X1, 1, z, 534) < 300 else "cobble")
        p.put(X1, 2, z, "fence")
p.put(X1, 3, 3, "lantern")

# the roof: ridge along x over the whole, eaves front and back on rafter ends, boarded gables
p.roof_ridge_x(X0, X1, Z0, Z1, TOP + 1, DARK, "dark_ridge", "boards", plate="beam_x")
p.put(X0, TOP + 3, 5, "pane")
rafter_ends(p, [(x, TOP, Z0 - 1) for x in range(X0, X1 + 1, 2)], "north")
rafter_ends(p, [(x, TOP, Z1 + 1) for x in range(X0, X1 + 1, 2)], "south")

# the hearth: brick with a blast furnace in the back east corner, a brick hood, the chimney
for x, z in ((11, 8), (10, 8), (11, 7)):
    p.put(x, 1, z, "brick")
    p.put(x, 2, z, "brick")
p.put(10, 1, 7, "minecraft:blast_furnace[facing=north,lit=false]")
p.fill(10, 3, 7, 11, 3, 8, "brick")
chimney(p, 11, 8, 3, 11)
p.put(9, 1, 8, "minecraft:coal_block")
p.put(9, 1, 7, "minecraft:coal_block")
# the anvil, the grindstone, the smithing table, a barrel of iron, the water trough
p.put(7, 1, 5, "minecraft:anvil[facing=east]")
p.put(6, 1, 8, "minecraft:grindstone[face=floor,facing=north]")
p.put(7, 1, 8, "minecraft:smithing_table")
p.put(5, 1, 8, "minecraft:barrel[facing=up,open=false]")
p.put(5, 2, 8, "minecraft:iron_bars")
p.put(11, 1, 3, "minecraft:water_cauldron[level=3]")
p.put(11, 1, 2, "minecraft:barrel[facing=up,open=false]")
# a tie beam with chains (tongs and hooks) and a lantern
p.fill(XR + 1, TOP + 1, 5, X1 - 1, TOP + 1, 5, "beam_x")
p.put(8, TOP, 5, "lantern_hanging")
p.put(6, TOP, 5, "chain_y")
p.put(10, TOP, 5, "chain_y")
lantern_post(p, 11, 1, 0)

# the room: the smith's bed, chest, a table and a lantern
bed(p, 1, 1, 6, "south", "gray")
p.loot_chest(3, 1, Z1 - 1, "west", "village/smithy")
p.put(1, 1, 2, "minecraft:barrel[facing=up,open=false]")
p.put(1, 2, 2, "lantern")
p.put(3, 1, 2, "minecraft:crafting_table")
p.put(2, 1, 4, "minecraft:gray_carpet")

p.connector(8, 0, 0, "building_in", "north", "minecraft:cobblestone")
p.emit("an open-fronted smithy: forge, anvil and grindstone under a shingle roof, the smith's room beside it",
       ["Faces north: the building_in connector is on the -z side in front of the open forge, row z 0 is the apron.",
        "The smith stands at (7, 1, 4) facing the anvil (south) and at (10, 1, 6) facing the forge (south)."])
