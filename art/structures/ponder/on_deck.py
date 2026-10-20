"""Generates the Ponder scene "on_deck" (PND4, PND6b; docs/almanac.md "Scenes") and prints the BuildSpec as JSON.

A 13x9x13 patch of shallow sea (sand, rocks and seagrass on y 0..1, sea water up to y 4) with our vessel from the ship
set afloat in it, bow north (art/structures/ponder/_ship.py: hull x 3..9, z 1..11, keel y 1, floor y 2, hold y 3..4,
deck y 5; the stem head and bowsprit forward, the transom with its name boards and rudder post aft). Her bow, starboard
side and stern carry our dark oak bulwark on y 6; her port (west) gunwale, the side the default camera from the
north-west sees (PND3), is a dark oak railing all along it at x 3, y 6, z 4..10 (end posts where it meets the bulwark
at the bow and the stern), with two floor chainplates on its top at [3, 7, 6] and [3, 7, 8], the ends of the boarding
net the scene strings (RAIL5). West of her, across one block of water, a pirate longboat lies on the water: a spruce
floor on y 4 at x 0..1, z 6..9, stair ends at z 5 and z 10 and a slab gunwale along her outer side. The leaners stand
in the railing's cells at z 5 and z 10. The helm stands aft, a hatch amidships to starboard."""
from _ship import MOD, Piece, coil, railing_posts, railing_state, sea_floor, sea_round, vessel

W, H, D = 13, 9, 13
X = 3
RAIL_Z = (4, 10)
PLATES = ((X, 7, 6), (X, 7, 8))
BOAT = (0, 6, 1, 9)

p = Piece("ponder_on_deck", "Ponder: On Deck", (W, H, D), {})
ship = vessel(p, cx=6, bow=1, length=11).build()
port = [(X, z) for z in range(RAIL_Z[0], RAIL_Z[1] + 1)]
ship.bulwark(gaps=port)
rails = {(X, 6, z): ship.outboard(X, z) for (_, z) in port}
for cell, posts in railing_posts(rails).items():
    p.put(*cell, railing_state("dark_oak_railing", rails[cell], posts))
for plate in PLATES:
    p.put(*plate, f"{MOD}:chainplate[face=floor,facing=north,waterlogged=false]")

# the pirate longboat, lying on the water
x0, z0, x1, z1 = BOAT
p.fill(x0, 4, z0, x1, 4, z1, "minecraft:spruce_planks")
for x in (x0, x1):
    p.put(x, 4, z0 - 1, "minecraft:spruce_stairs[facing=north,half=bottom,shape=straight,waterlogged=true]")
    p.put(x, 4, z1 + 1, "minecraft:spruce_stairs[facing=south,half=bottom,shape=straight,waterlogged=true]")
for z in range(z0, z1 + 1):
    p.put(x0, 5, z, "minecraft:spruce_slab[type=bottom,waterlogged=false]")

# on deck
ship.hatch(7, 6, 7, 6)
p.put(6, 6, 9, f"{MOD}:helm[facing=south]")
coil(p, 8, 6, 9, "west")
coil(p, 6, 6, 3, "north")
sea_floor(p, 107, top=4, keep=[(2, 0, 10, 12), (0, 4, 1, 11)])
sea_round(p, ship, 4)

p.emit("ponder scene: a vessel with a railing to port and two chainplates on it, a pirate longboat alongside",
       ["Bow north. Hull x 3..9, z 1..11: keel y 1, floor y 2, deck y 5, bulwark y 6; sea y 1..4.",
        f"Railing x {X}, y 6, z {RAIL_Z[0]}..{RAIL_Z[1]}; chainplates {[list(c) for c in PLATES]}; "
        f"longboat x {x0}..{x1}, z {z0}..{z1}, floor y 4."])
