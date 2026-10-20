"""Generates the seafarer village's dock head (the start piece: an 11x11 stone quay with the harbor master's hut) and
prints the BuildSpec as JSON.

The sea is to the north: ``pier_out`` on the north edge hangs the pier from the quay (the pier deck is level with the
paving, row y 0, which sits one block above sea level), ``streethead_out`` on the south edge leads inland (STR3: it draws from the streetheads pool, which never ends or bends, so every village climbs inland). The hut (east
half) has its door on the north side; inside, the harbor master's desk faces the door (its customer side north), and
the notice board stands on the quay beside the door, its notices facing the quay.

STR12a: ``shore_out`` on the east edge (row z 3, between the sea edge and the hut) hangs one shore building from
``village/shore_buildings``: the lighthouse, flush with the quay's sea edge, its door facing the quay. Not on the south
edge beside the inland street: the streetheads (the forks and the crossroads, 11 wide) cover x -5 to 9 behind the
quay, so a tower there would take the inland street's room."""
from _style import (DARK, PALETTE, corner_post, door_frame, flagpole, lantern_post, plinth, rafter_ends, trim_band,
                    window)
from buildspec import Piece

S = 11
HX0, HX1, HZ0, HZ1 = 5, 10, 4, 9      # the hut's walls
TOP = 3                               # last wall row
SHORE_Z = 3                           # STR12a: the shore connector's row on the east edge (the lighthouse's door)

p = Piece("village_dock_head", "Seafarer Dock Head", (S, 11, S), PALETTE)

# the quay: stone bricks with weathered patches (mossy towards the sea, cracked inland), a chiseled course along the
# sea edge
p.fill(0, 0, 0, S - 1, 0, S - 1, "bricks")
p.fill(0, 0, 0, S - 1, 0, 0, "chiseled")
for x, z, key in ((1, 3, "bricks_mossy"), (3, 6, "bricks_cracked"), (0, 9, "bricks_mossy"), (4, 1, "bricks_mossy"),
                  (2, 8, "bricks_cracked"), (9, 1, "bricks_mossy"), (1, 10, "bricks_cracked"), (0, 1, "bricks_mossy"),
                  (6, 1, "bricks_mossy"), (8, 2, "bricks_mossy"), (2, 2, "bricks_mossy"), (10, 1, "bricks_cracked"),
                  (3, 4, "bricks_cracked"), (4, 7, "bricks_cracked")):
    p.put(x, 0, z, key)

# the harbor master's hut: render walls between stripped spruce corner posts on a cobblestone plinth (the quay paving
# is its footing), plank floor, a dark roof with the ridge along x over a spruce band and rafter ends
p.fill(HX0 + 1, 0, HZ0 + 1, HX1 - 1, 0, HZ1 - 1, "spruce")
p.ring(HX0, HZ0, HX1, HZ1, 1, TOP, "render")
for x, z in ((HX0, HZ0), (HX1, HZ0), (HX0, HZ1), (HX1, HZ1)):
    corner_post(p, x, z, 1, TOP)
plinth(p, HX0, HZ0, HX1, HZ1, y=1, footing=False)
p.roof_ridge_x(HX0, HX1, HZ0, HZ1, TOP + 1, DARK, "dark_ridge", "render", plate="beam_x")
trim_band(p, HX0, HZ0, HX1, HZ1, TOP + 1)
rafter_ends(p, [(x, TOP, HZ0 - 1) for x in (HX0, HX1)], "north")
rafter_ends(p, [(x, TOP, HZ1 + 1) for x in (HX0, 7, HX1)], "south")
door_frame(p, 7, 1, HZ0, "north")
window(p, 9, 2, HZ0, "north", lintel=False)
window(p, HX0, 2, 7, "west", lintel=False)
window(p, 8, 2, HZ1, "south", lintel=False)
for z in (6, 8):
    window(p, HX1, 2, z, "east", lintel=False)

# inside: the desk across the room facing the door, cargo behind the harbor master, a lantern on the crates
p.put(7, 1, 6, "pirates_n_ships:harbor_desk[facing=north]")
p.put(6, 1, 8, "pirates_n_ships:cargo_barrel")
p.put(9, 1, 8, "pirates_n_ships:cargo_crate")
p.put(9, 2, 8, "pirates_n_ships:cargo_crate")
p.put(9, 3, 8, "lantern")
p.put(6, 1, 5, "minecraft:barrel[facing=up]")
p.put(9, 1, 5, "minecraft:lectern[facing=west,has_book=false,powered=false]")

# the notice board on the quay beside the hut door, facing the quay and the pier
p.put(9, 1, 2, "pirates_n_ships:notice_board[facing=north]")

# FLG5: the village's flag on a tall pole on a pedestal at the quay's sea edge, seen from the water
flagpole(p, 1, 2, 1, 8, "east")

# the pier landing between two lantern posts, mooring rings along the sea edge
lantern_post(p, 3, 1, 0)
lantern_post(p, 7, 1, 0)
p.put(1, 1, 0, "pirates_n_ships:mooring_ring[face=floor,facing=north,waterlogged=false]")
p.put(9, 1, 0, "pirates_n_ships:mooring_ring[face=floor,facing=north,waterlogged=false]")
lantern_post(p, 4, 1, 9)

# cargo waiting on the west side of the quay
for x, y, z in ((0, 1, 5), (0, 1, 6), (1, 1, 6), (0, 2, 6)):
    p.put(x, y, z, "pirates_n_ships:cargo_crate")
for x, y, z in ((0, 1, 8), (1, 1, 8), (0, 2, 8)):
    p.put(x, y, z, "pirates_n_ships:cargo_barrel")
p.put(1, 1, 3, "minecraft:barrel[facing=up]")
p.put(2, 1, 3, "minecraft:barrel[facing=north]")

# a bench against the hut's west wall, a barrel with a flower pot by the street
p.put(HX0 - 1, 1, 5, "minecraft:spruce_stairs[facing=east,half=bottom]")
p.put(HX0 - 1, 1, 6, "minecraft:spruce_stairs[facing=east,half=bottom]")
p.put(3, 1, 9, "minecraft:barrel[facing=up]")
p.put(3, 2, 9, "minecraft:flower_pot")

p.connector(5, 0, 0, "pier_out", "north", "minecraft:chiseled_stone_bricks")
p.connector(2, 0, S - 1, "streethead_out", "south", "minecraft:stone_bricks")
# STR12a: the shore building (the lighthouse) beside the quay on the east, its door on the paving between the notice
# board and the hut
p.connector(S - 1, 0, SHORE_Z, "shore_out", "east", "minecraft:stone_bricks")

p.emit("stone quay with the harbor master's hut, a notice board, lanterns and cargo",
       ["Start piece. Sea to the north: pier_out at [5, 0, 0], streethead_out at [2, 0, 10], shore_out at [10, 0, 3] (east).",
        "The paving (y 0) sits one block above sea level; the pier's deck continues it."])
