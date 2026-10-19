"""Generates the seafarer town's customs house (11x9 footprint, two floors under a red tile roof; STR11) and prints
the BuildSpec as JSON. The door and the building connector are on the north (-z) side; row z 0 is the doorstep.

Built with ``_houses.cottage`` (two storeys, boarded gables), its ground storey in stone brick (an office, not a
cottage). Downstairs the clerk's desk in the west half (top slabs and a lectern, his chair behind it), shelves of
ledgers (bookshelves) along the back wall, a public counter by the door in the east half, crates and casks of
impounded goods; a ladder in the back east corner. Upstairs the clerk's bed, a writing table, more ledgers, the strong
chest. Outside a hanging sign and cargo waiting to be cleared."""
from _houses import cottage, peak, tie_beam_lantern
from _style import PALETTE, TILE, bed, bench, hanging_sign, table
from buildspec import Piece

X0, X1, Z0, Z1 = 0, 10, 1, 9
F2 = 4
p = Piece("village_customs_house", "Seafarer Customs House", (X1 + 1, peak(Z0, Z1, 2) + 2, Z1 + 2), PALETTE)
top = cottage(p, X0, Z0, X1, Z1, storeys=2, roof=TILE, gable="boards", salt=541)

# the ground storey in stone brick
for (x, y, z), key in list(p.blocks.items()):
    if key == "render" and 1 < y < F2:
        p.put(x, y, z, "bricks_mossy" if (x * 7 + y * 3 + z) % 9 == 0 else "bricks")

# outside: the sign on a bracket west of the door, cargo waiting to be cleared, a lantern east of the door
p.put(0, 3, 0, "fence")
hanging_sign(p, 0, 2, 0, 4, ["Customs", "House", "~ all cargo ~", "to be declared"])
p.put(1, 1, 0, "crate")
p.put(2, 1, 0, "cargo_barrel")
p.put(8, 1, 0, "fence")
p.put(8, 2, 0, "lantern")
p.put(9, 1, 0, "crate")
p.put(9, 2, 0, "crate")

# the clerk's desk: top slabs and a lectern, his chair behind it; ledgers on the back wall
p.put(2, 1, 5, "minecraft:spruce_slab[type=top]")
p.put(3, 1, 5, "minecraft:spruce_slab[type=top]")
p.put(4, 1, 5, "minecraft:lectern[facing=south,has_book=false,powered=false]")
p.put(2, 2, 5, "minecraft:flower_pot")
bench(p, 3, 1, 6, "north")
p.fill(1, 1, Z1 - 1, 4, 3, Z1 - 1, "minecraft:bookshelf")
p.put(1, 1, 6, "minecraft:bookshelf")
p.put(1, 2, 6, "lantern")
p.put(3, F2 - 1, 4, "lantern_hanging")

# the public counter by the door
for x in (7, 8, 9):
    p.put(x, 1, 4, "minecraft:spruce_slab[type=top]")
p.put(9, 2, 4, "minecraft:flower_pot")
p.put(7, F2 - 1, 6, "lantern_hanging")
# impounded goods
for x, key in ((5, "crate"), (6, "cargo_barrel"), (7, "crate")):
    p.put(x, 1, Z1 - 1, key)
p.put(5, 2, Z1 - 1, "crate")
p.put(8, 1, Z1 - 1, "minecraft:barrel[facing=up,open=false]")

# the ladder up in the back east corner
p.fill(9, 1, Z1 - 1, 9, 3, Z1 - 1, "minecraft:ladder[facing=north,waterlogged=false]")
p.put(9, F2, Z1 - 1, "minecraft:spruce_trapdoor[facing=north,half=top,open=true,powered=false,waterlogged=false]")

# upstairs: the clerk's bed, a writing table, ledgers, the strong chest
bed(p, 6, F2 + 1, 5, "south", "blue")
p.loot_chest(9, F2 + 1, 3, "west", "village/customs_house")
table(p, 2, F2 + 1, 3)
p.put(3, F2 + 1, 3, "minecraft:spruce_stairs[facing=east,half=bottom]")
p.fill(1, F2 + 1, 6, 1, F2 + 2, 7, "minecraft:bookshelf")
p.put(4, F2 + 1, 7, "minecraft:blue_carpet")
p.put(8, F2 + 1, 5, "barrel_up")
p.put(8, F2 + 2, 5, "lantern")
tie_beam_lantern(p, X0, X1, 5, top + 1)

p.connector(5, 0, 0, "building_in", "north", "minecraft:cobblestone")
p.emit("a two-storey customs house of stone brick and render: the clerk's desk and ledgers, a public counter",
       ["Faces north: the door and the building_in connector are on the -z side.",
        "The clerk sits at (3, 1, 6) facing his desk (north)."])
