"""Generates a row of three narrow town houses in one piece (16x7 footprint, each house 4 wide inside; STR11) and
prints the BuildSpec as JSON. The doors are in the north (-z) wall; the building connector is in front of the middle
house's door; row z 0 is the paved forecourt all three doors open onto.

Three houses that read as three: the west one white render under red tile, the middle one taller, smooth sandstone
infill under dark shingle with its chimney on the back wall, the east one white render under red tile with boarded
gables; shared walls between them, each with its own gable roof over the forecourt and the back on rafter ends. Each
house: a mossy plinth, a spruce band at the upper floor, a framed door under a hood, framed windows with shutters and
sills; downstairs a hearth, a crafting bench, a table with a chair, the household chest, a lantern, a ladder up;
upstairs a bed, a lantern on a barrel and a rug."""
from _style import (DARK, PALETTE, TILE, bench, chimney, corner_post, door_frame, hearth, jit, plinth, rafter_ends,
                    table, trim_band, window)
from buildspec import Piece

Z0, Z1 = 1, 7
# per house: west wall x, upper floor row, last wall row, roof, wall infill, gable infill, bed colour
HOUSES = (
    (0, 4, 7, TILE, "render", "render", "red"),
    (10, 4, 7, TILE, "render", "boards", "blue"),
    (5, 4, 8, DARK, "sandstone", "boards", "green"),      # the middle one last: its taller walls stand over the others'
)
p = Piece("village_row_houses", "Seafarer Row Houses", (16, 15, Z1 + 2), PALETTE)

# the forecourt
for x in range(0, 16):
    r = jit(x, 0, 0, 551)
    p.put(x, 0, 0, "cobble" if r < 500 else "path" if r < 800 else "gravel")

for x0, f2, top, roof, infill, gable, colour in HOUSES:
    x1 = x0 + 5
    door = x0 + 2
    ridge = "tile_ridge" if roof == TILE else "dark_ridge"
    p.fill(x0 + 1, 0, Z0 + 1, x1 - 1, 0, Z1 - 1, "spruce")
    p.fill(x0 + 1, f2, Z0 + 1, x1 - 1, f2, Z1 - 1, "spruce")
    p.ring(x0, Z0, x1, Z1, 1, top, infill)
    for x, z in ((x0, Z0), (x1, Z0), (x0, Z1), (x1, Z1)):
        corner_post(p, x, z, 1, top)
    plinth(p, x0, Z0, x1, Z1, y=1)
    trim_band(p, x0, Z0, x1, Z1, f2, only=(infill,))
    p.roof_ridge_x(x0, x1, Z0, Z1, top + 1, roof, ridge, gable, plate="beam_x")
    trim_band(p, x0, Z0, x1, Z1, top + 1, only=(gable,))
    rafter_ends(p, [(x, top, Z0 - 1) for x in range(x0 + 1, x1, 2)], "north")
    rafter_ends(p, [(x, top, Z1 + 1) for x in range(x0 + 1, x1, 2)], "south")
    door_frame(p, door, 1, Z0, "north", posts=False)
    p.put(door, 0, 0, "bricks")
    up = f2 + 2
    window(p, x0 + 4, 2, Z0, "north")
    window(p, door, up, Z0, "north", height=2 if top - f2 >= 4 else 1)
    window(p, x0 + 4, up, Z0, "north", height=2 if top - f2 >= 4 else 1)
    window(p, x0 + 3, 2, Z1, "south", lintel=False)
    window(p, x0 + 2, up, Z1, "south", lintel=False)
    # downstairs: a table with a chair, the bench, the chest, a lantern, a ladder up
    table(p, x0 + 1, 1, 3)
    bench(p, x0 + 1, 1, 4, "north")
    p.put(x0 + 4, 1, 3, "minecraft:crafting_table")
    p.put(x0 + 4, 2, 3, "minecraft:flower_pot")
    p.loot_chest(x0 + 1, 1, Z1 - 1, "east", "village/house")
    p.put(door, f2 - 1, 4, "lantern_hanging")
    p.fill(x0 + 4, 1, Z1 - 1, x0 + 4, f2 - 1, Z1 - 1, "minecraft:ladder[facing=north,waterlogged=false]")
    p.put(x0 + 4, f2, Z1 - 1, "minecraft:spruce_trapdoor[facing=north,half=top,open=true,powered=false,waterlogged=false]")
    # upstairs: the bed, a lantern on a barrel, a rug
    p.put(door, f2 + 1, 3, f"minecraft:{colour}_bed[facing=south,part=foot]")
    p.put(door, f2 + 1, 4, f"minecraft:{colour}_bed[facing=south,part=head]")
    p.put(x0 + 1, f2 + 1, Z1 - 1, "barrel_up")
    p.put(x0 + 1, f2 + 2, Z1 - 1, "lantern")
    p.put(x0 + 3, f2 + 1, 3, f"minecraft:{colour}_carpet")

# the hearths and chimneys: on the outer gables of the end houses, on the back wall of the middle one
chimney(p, 0, 5, 1, 12)
hearth(p, 1, 1, 5, "east")
chimney(p, 15, 5, 1, 12)
hearth(p, 14, 1, 5, "west")
chimney(p, 8, Z1, 1, 13)
hearth(p, 8, 1, Z1 - 1, "north")
# flower pots on the end houses' upper sills
p.put(4, 6, 0, "minecraft:potted_red_tulip")
p.put(14, 6, 0, "minecraft:potted_cornflower")

p.connector(7, 0, 0, "building_in", "north", "minecraft:cobblestone")
p.emit("a row of three narrow two-storey town houses, each with its own door, roof and colour",
       ["Faces north: the doors and the building_in connector (before the middle door) are on the -z side.",
        "The houses' doors are at x 2, 7 and 12; row z 0 is the paved forecourt."])
