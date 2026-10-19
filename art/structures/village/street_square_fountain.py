"""Generates the seafarer town's fountain square (17x17; STR11) and prints the BuildSpec as JSON.

The town's second square. The street comes in from the north, opens into a paved square with rounded corners and
leaves on the south side. In the middle a fountain: a stone brick basin (a rim of stone bricks capped with slabs) round
water, a chiseled pillar with a lantern on a wall post in its middle. Two stalls under striped awnings stand in the
north corners, their counters towards the street: the greengrocer west (melons, pumpkins, hay, a composter, potted
plants) and the spice and tobacco seller east (barrels, casks, sacks of brown and orange wool). Benches face the
fountain from west and east, lantern posts stand at the south corners. Buildings on the west and east sides,
decorations south of them; a paved stretch south of the fountain is left free for strolling."""
from _streets import lay, line, square_paving, square_verge
from _style import PALETTE, bench, lantern_post
from buildspec import Piece

S = 17
C = 8
FZ = 9          # the fountain's centre row
p = Piece("village_street_square_fountain", "Seafarer Square (fountain)", (S, 7, S), PALETTE)

street = lay(p, line(C, -4, C, S + 3), salt=561)
cells = square_paving(p, 1, 3, S - 2, S - 2, salt=562, street=street)
square_verge(p, cells, salt=563)

# the fountain: a 5x5 basin, its rim stone bricks capped with slabs, water inside, a pillar with a lantern
p.fill(C - 2, 0, FZ - 2, C + 2, 0, FZ + 2, "bricks")
for x in range(C - 2, C + 3):
    for z in range(FZ - 2, FZ + 3):
        if x in (C - 2, C + 2) or z in (FZ - 2, FZ + 2):
            p.put(x, 1, z, "bricks_mossy" if (x + z) % 5 == 0 else "bricks")
            p.put(x, 2, z, "stone_slab")
        elif (x, z) != (C, FZ):
            p.put(x, 1, z, "minecraft:water[level=0]")
p.put(C, 1, FZ, "chiseled")
p.put(C, 2, FZ, "chiseled")
p.put(C, 3, FZ, "minecraft:stone_brick_wall[up=true,north=none,south=none,east=none,west=none,waterlogged=false]")
p.put(C, 4, FZ, "lantern")

# the stalls: four posts under a striped awning each
SZ0, SZ1 = 3, 6


def stall(x0, x1):
    for x in (x0, x1):
        for z in (SZ0, SZ1):
            p.fill(x, 1, z, x, 3, z, "post")
    for z in range(SZ0, SZ1 + 1):
        for x in range(x0, x1 + 1):
            p.put(x, 4, z, "red" if (x + z) % 2 == 0 else "white")


# west: the greengrocer; the counter on the street side (x 4), the vendor behind it at (3, 1, 4)
stall(1, 4)
p.put(4, 1, 4, "minecraft:spruce_slab[type=top]")
p.put(4, 1, 5, "crate")
p.put(4, 2, 5, "minecraft:potted_fern")
p.put(1, 1, 4, "minecraft:melon")
p.put(1, 1, 5, "minecraft:pumpkin")
p.put(2, 1, 5, "minecraft:hay_block[axis=y]")
p.put(1, 2, 4, "minecraft:carved_pumpkin[facing=east]")
p.put(2, 1, 6, "minecraft:composter[level=0]")
p.put(2, 3, 4, "lantern_hanging")
# east: the spice and tobacco seller; the counter at x 12, the vendor behind it at (13, 1, 4)
stall(12, 15)
p.put(12, 1, 4, "minecraft:spruce_slab[type=top]")
p.put(12, 1, 5, "cargo_barrel")
p.put(12, 2, 5, "minecraft:flower_pot")
p.put(15, 1, 4, "barrel_up")
p.put(15, 2, 4, "minecraft:orange_wool")
p.put(15, 1, 5, "minecraft:brown_wool")
p.put(14, 1, 5, "minecraft:orange_wool")
p.put(14, 1, 6, "cargo_barrel")
p.put(14, 3, 4, "lantern_hanging")

# benches facing the fountain, lantern posts at the south corners, a barrel with flowers
for z in (FZ, FZ + 1):
    bench(p, C - 4, 1, z, "east")
    bench(p, C + 4, 1, z, "west")
lantern_post(p, 2, 1, S - 3)
lantern_post(p, S - 3, 1, S - 3)
p.put(S - 3, 1, 10, "barrel_up")
p.put(S - 3, 2, 10, "minecraft:flower_pot")

p.connector(C, 0, 0, "street_in", "north", "minecraft:cobblestone")
p.connector(C, 0, S - 1, "street_out", "south", "minecraft:cobblestone")
p.connector(0, 0, FZ, "building_out", "west", "minecraft:dirt_path")
p.connector(S - 1, 0, FZ, "building_out", "east", "minecraft:dirt_path")
p.connector(0, 0, 13, "deco_out", "west", "minecraft:dirt_path")
p.connector(S - 1, 0, 13, "deco_out", "east", "minecraft:dirt_path")

p.emit("the town's fountain square: a stone brick fountain, two market stalls, benches, lanterns",
       ["street_in at [8, 0, 0] (north), street_out at [8, 0, 16] (south); building_out at [0, 0, 9] (west) and "
        "[16, 0, 9] (east); deco_out at [0, 0, 13] (west) and [16, 0, 13] (east)."])
