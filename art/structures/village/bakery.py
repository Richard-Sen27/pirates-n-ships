"""Generates the seafarer town's bakery (11x9 footprint, one storey under a red tile roof; STR11) and prints the
BuildSpec as JSON. The door and the building connector are on the north (-z) side; row z 0 is the shop front.

Built with ``_houses.cottage`` (one storey, rendered gables, the chimney on the east gable): a brick oven of two
smokers in the east wall beside the hearth under the chimney, a counter across the room with a cake on it (the vendor
behind it, room for two customers before it), racks of loaves along the back wall (top slab shelves on barrels, hay
bales), sacks of flour and a composter, the baker's bed and chest in the back west corner. A hanging sign and a
bench outside."""
from _houses import cottage, peak, tie_beam_lantern
from _style import PALETTE, TILE, bed, bench, hanging_sign
from buildspec import Piece

X0, X1, Z0, Z1 = 0, 10, 1, 9
p = Piece("village_bakery", "Seafarer Bakery", (X1 + 1, peak(Z0, Z1, 1) + 2, Z1 + 2), PALETTE)
top = cottage(p, X0, Z0, X1, Z1, storeys=1, roof=TILE, gable="render", salt=521)

# the shop front: a sign on a bracket west of the door, a bench and a flower pot
p.put(0, 3, 0, "fence")
hanging_sign(p, 0, 2, 0, 4, ["Bakery", "", "fresh bread", "every morning"])
bench(p, 8, 1, 0, "north")
p.put(9, 1, 0, "barrel_up")
p.put(9, 2, 0, "minecraft:flower_pot")

# the oven: brick in the east wall beside the hearth, two smokers, a brick hood
p.fill(X1 - 1, 1, 3, X1 - 1, 3, 4, "brick")
for z in (3, 4):
    p.put(X1 - 2, 1, z, "minecraft:smoker[facing=west,lit=false]")
    p.put(X1 - 2, 2, z, "brick")
    p.put(X1 - 2, 3, z, "minecraft:brick_slab[type=top]")

# the counter (top slabs, a cake in the middle), the vendor behind it, a gap at the west end
for x in range(3, 8):
    p.put(x, 1, 4, "minecraft:spruce_slab[type=top]")
p.put(5, 2, 4, "minecraft:cake[bites=0]")
p.put(3, 2, 4, "minecraft:flower_pot")

# racks of loaves along the back wall: shelves on barrels, hay bales on them
for x in range(3, 8):
    p.put(x, 1, Z1 - 1, "minecraft:barrel[facing=up,open=false]")
    p.put(x, 2, Z1 - 1, "minecraft:spruce_slab[type=top]")
for x in (3, 4, 6):
    p.put(x, 3, Z1 - 1, "minecraft:hay_block[axis=x]")
p.put(5, 3, Z1 - 1, "minecraft:cake[bites=0]")
p.put(7, 3, Z1 - 1, "lantern")
p.put(X1 - 2, 1, Z1 - 1, "minecraft:composter[level=0]")
p.put(X1 - 1, 1, Z1 - 1, "minecraft:hay_block[axis=y]")
p.put(X1 - 1, 1, Z1 - 2, "minecraft:white_wool")
p.put(X1 - 1, 2, Z1 - 1, "minecraft:white_wool")

# sacks of grain and flour by the door
p.put(1, 1, 2, "minecraft:hay_block[axis=y]")
p.put(1, 1, 3, "minecraft:hay_block[axis=z]")
p.put(1, 2, 2, "minecraft:white_wool")

# the baker's bed and chest in the back west corner
bed(p, 1, 1, Z1 - 3, "south", "white")
p.loot_chest(1, 1, Z1 - 1, "east", "village/bakery")
p.put(2, 1, Z1 - 3, "minecraft:white_carpet")
tie_beam_lantern(p, X0, X1, 5, top + 1)

p.connector(5, 0, 0, "building_in", "north", "minecraft:cobblestone")
p.emit("a one-storey bakery with a brick oven, a counter and racks of loaves",
       ["Faces north: the door and the building_in connector are on the -z side.",
        "The vendor stands behind the counter at (5, 1, 5) facing north."])
