"""Generates the seafarer town's chandlery (11x9 footprint, two floors under a dark shingle roof; STR11) and prints the
BuildSpec as JSON. The door and the building connector are on the north (-z) side; row z 0 is the shop front.

Built with ``_houses.cottage`` (two storeys, boarded gables). The ship's chandler's shop: a counter of top slabs across
the room with the vendor's place behind it and room for two customers before it, shelves of rope coils on barrels
along the back wall, bolts of sailcloth (white and brown wool) on the west wall, nails in barrels and chains hanging
from the beams on the east; a hanging sign on a bracket by the door, barrels and a crate outside. Upstairs the
chandler's bed, more bolts and coils and the shop's chest; a ladder in the back corner."""
from _houses import cottage, peak, tie_beam_lantern
from _style import DARK, PALETTE, bed, hanging_sign
from buildspec import Piece

X0, X1, Z0, Z1 = 0, 10, 1, 9
F2 = 4
COIL = "pirates_n_ships:rope_coil[facing=%s,layers=%d]"
p = Piece("village_chandlery", "Seafarer Chandlery", (X1 + 1, peak(Z0, Z1, 2) + 2, Z1 + 2), PALETTE)
top = cottage(p, X0, Z0, X1, Z1, storeys=2, roof=DARK, gable="boards", salt=511)

# the shop front: a sign on a bracket west of the door, barrels and a crate of goods outside, a lantern east
p.put(0, 3, 0, "fence")
hanging_sign(p, 0, 2, 0, 4, ["Ship's", "Chandler", "rope ~ cloth", "~ nails ~"])
p.put(1, 1, 0, "minecraft:barrel[facing=up,open=false]")
p.put(9, 1, 0, "crate")
p.put(9, 2, 0, COIL % ("north", 3))
p.put(10, 1, 0, "fence")
p.put(10, 2, 0, "lantern")

# the counter across the room (a gap at the west end lets the vendor through), customers' side to the north
for x in range(4, 9):
    p.put(x, 1, 5, "minecraft:spruce_slab[type=top]")
p.put(8, 2, 5, COIL % ("east", 1))
p.put(4, 2, 5, "minecraft:flower_pot")
# shelves of rope on barrels along the back wall
for x in range(3, 9):
    p.put(x, 1, 8, "minecraft:barrel[facing=up,open=false]" if x % 2 else "cargo_barrel")
    p.put(x, 2, 8, COIL % ("north", 1 + x % 3))
# bolts of sailcloth on the west wall
for z, h, wool in ((5, 2, "white"), (6, 3, "white"), (7, 1, "brown")):
    for y in range(1, 1 + h):
        p.put(1, y, z, f"minecraft:{wool}_wool")
p.put(1, 1, 4, "minecraft:brown_wool")
# nails in barrels and chains on the east wall, a shelf with coils
for z in (5, 6, 7):
    p.put(9, 1, z, "minecraft:barrel[facing=west,open=false]")
    p.put(9, 2, z, "minecraft:spruce_slab[type=top]")
p.put(9, 3, 6, COIL % ("west", 2))
p.put(8, 3, 7, "chain_y")
p.put(8, 3, 3, "chain_y")
p.put(6, 3, 3, "lantern_hanging")
p.put(6, 3, 7, "lantern_hanging")
p.put(2, 1, 2, "crate")
p.put(2, 2, 2, "minecraft:white_wool")

# the ladder up in the back west corner
p.fill(1, 1, 8, 1, 3, 8, "minecraft:ladder[facing=north,waterlogged=false]")
p.put(1, F2, 8, "minecraft:spruce_trapdoor[facing=north,half=top,open=true,powered=false,waterlogged=false]")

# upstairs: the chandler's bed, the chest, more stock
bed(p, 7, F2 + 1, 6, "south", "brown")
p.loot_chest(9, F2 + 1, 4, "west", "village/shipwright")
p.put(9, F2 + 1, 6, "barrel_up")
p.put(9, F2 + 2, 6, "lantern")
for x, wool in ((2, "white"), (3, "white"), (4, "brown")):
    p.put(x, F2 + 1, 3, f"minecraft:{wool}_wool")
p.put(2, F2 + 2, 3, "minecraft:white_wool")
p.put(3, F2 + 1, 5, COIL % ("south", 3))
p.put(5, F2 + 1, 6, "minecraft:brown_carpet")
tie_beam_lantern(p, X0, X1, 5, top + 1)

p.connector(5, 0, 0, "building_in", "north", "minecraft:cobblestone")
p.emit("a two-storey chandler's shop: rope, sailcloth and nails behind a counter, a bed upstairs",
       ["Faces north: the door and the building_in connector are on the -z side.",
        "The vendor stands behind the counter at (5, 1, 6) facing north."])
