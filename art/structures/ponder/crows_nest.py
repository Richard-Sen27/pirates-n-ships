"""Generates the Ponder scene "crows_nest" (PND2, PND6b; docs/almanac.md "Scenes") and prints the BuildSpec as JSON.

A 13x14x13 patch of shallow sea (sand, rocks and seagrass on y 0..1, sea water up to y 4) with a small vessel from the
ship set afloat in it, bow north (art/structures/ponder/_ship.py: hull x 3..9, z 1..11, keel y 1, floor y 2, hold
y 3..4, deck y 5, our dark oak bulwark on y 6). Her spruce mast is stepped on the floor at x 6, z 6 and stands to
y 11, its furled yard one block forward of it (z 5, the yard rule) on y 10, the crow's nest on its top at [6, 12, 6]
and a flagpole standing in the nest at [6, 13, 6] (FLG3). Ratlines lead up to it from the port (west) bulwark, the side
the default Ponder camera (from the north-west) looks at (PND3): three sloped links rising east from the bulwark's cap
([3, 7, 6], [4, 8, 6], [5, 9, 6]), then nets hung on the mast's west face ([5, 10, 6], [5, 11, 6]) and one hung on the
nest's side ([5, 12, 6]), so the climb runs from the rail to the nest's rim. The helm stands aft, a hatch forward. The
scene (almanac/ponder/CrowsNestScene) posts a lookout in the nest."""
from _ship import MOD, Piece, coil, sea_floor, sea_round, vessel

W, H, D = 13, 14, 13
MAST_X, MAST_Z, MAST_TOP = 6, 6, 11
NEST = (6, 12, 6)
POLE = (6, 13, 6)

p = Piece("ponder_crows_nest", "Ponder: The Crow's Nest", (W, H, D), {})
ship = vessel(p, cx=MAST_X, bow=1, length=11).build().bulwark()
ship.mast(MAST_Z, MAST_TOP, yards=(10,))
p.put(*NEST, f"{MOD}:crows_nest[pole=false,waterlogged=false]")
# FLG3: a one-block flagpole on the nest (on a footing it shows the top part); the scene shows it last and sets the
# nest's pole state then
p.put(*POLE, f"{MOD}:flagpole[facing=north,flag=none,part=top,waterlogged=false]")
for (x, y, z) in ((3, 7, 6), (4, 8, 6), (5, 9, 6)):
    p.put(x, y, z, f"{MOD}:ratlines[facing=east,kind=slope,waterlogged=false]")
for y in range(10, 13):
    p.put(5, y, 6, f"{MOD}:ratlines[facing=west,kind=wall,waterlogged=false]")
ship.hatch(6, 4, 6, 4)
p.put(6, 6, 9, f"{MOD}:helm[facing=south]")
coil(p, 8, 6, 8, "west")
sea_floor(p, 73, top=4, keep=[(2, 0, 10, 12)])
sea_round(p, ship, 4)

p.emit("ponder scene: a small vessel afloat with her mast, the crow's nest on its top and ratlines up to it",
       [f"Bow (north) at z 1. Hull x 3..9, z 1..11, deck y 5, bulwark y 6. Mast x {MAST_X}, z {MAST_Z}, y 3..{MAST_TOP} "
        f"(yard y 10, z 5); nest {list(NEST)}; pole on the nest {list(POLE)}.",
        "Ratlines: sloped [3, 7, 6], [4, 8, 6], [5, 9, 6] rising east from the bulwark; hung on the west face x 5, "
        "z 6, y 10..12."])
