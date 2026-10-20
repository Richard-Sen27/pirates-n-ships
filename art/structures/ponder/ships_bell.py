"""Generates the Ponder scene "ships_bell" (PND2, PND6b; docs/almanac.md "Scenes") and prints the BuildSpec as JSON.

A 13x9x13 patch of shallow sea (sand, rocks and seagrass on y 0..1, sea water up to y 4) with a small vessel from the
ship set afloat in it, bow north (art/structures/ponder/_ship.py: hull x 3..9, z 1..11, keel y 1, floor y 2, hold
y 3..4, deck y 5, our dark oak bulwark on y 6). Aft on her deck stands a small deckhouse (x 4..8, z 8..10: dark oak
plank walls on y 6..7 with stripped dark oak corner posts, a dark oak slab roof on y 8, a spruce door in its forward
wall at x 5). A ship's bell hangs on its wall bracket on that forward wall at [7, 7, 7] (facing north, away from the
wall), the side the default Ponder camera (from the north-west, PND3) sees, and a second bell stands in its frame on a
spruce post on the foredeck, [6, 7, 3] (the post at [6, 6, 3]; facing north, toward the bow). The scene
(almanac/ponder/ShipsBellScene) rings them through the bell's block entity."""
from _ship import MOD, PLANK, POST, Piece, coil, sea_floor, sea_round, vessel

W, H, D = 13, 9, 13
WALL_BELL = (7, 7, 7)
POST_BELL = (6, 7, 3)
HOUSE = (4, 8, 8, 10)  # x0, z0, x1, z1

p = Piece("ponder_ships_bell", "Ponder: The Ship's Bell", (W, H, D), {})
ship = vessel(p, cx=6, bow=1, length=11).build().bulwark()
x0, z0, x1, z1 = HOUSE
for y in (6, 7):
    for z in range(z0, z1 + 1):
        for x in range(x0, x1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                corner = x in (x0, x1) and z in (z0, z1)
                p.put(x, y, z, POST if corner else PLANK)
for z in range(z0, z1 + 1):
    for x in range(x0, x1 + 1):
        p.put(x, 8, z, "minecraft:dark_oak_slab[type=bottom,waterlogged=false]")
p.put(5, 6, z0, "minecraft:spruce_door[facing=north,half=lower,hinge=left,open=false,powered=false]")
p.put(5, 7, z0, "minecraft:spruce_door[facing=north,half=upper,hinge=left,open=false,powered=false]")
p.put(*WALL_BELL, f"{MOD}:ships_bell[face=wall,facing=north,ringing=false,waterlogged=false]")
p.put(6, 6, 3, "minecraft:spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]")
p.put(*POST_BELL, f"{MOD}:ships_bell[face=floor,facing=north,ringing=false,waterlogged=false]")
coil(p, 4, 6, 6, "east")
coil(p, 8, 6, 5, "west")
sea_floor(p, 79, top=4, keep=[(2, 0, 10, 12)])
sea_round(p, ship, 4)

p.emit("ponder scene: a small vessel afloat with a deckhouse aft, a ship's bell on its forward wall and one on a post",
       ["Bow (north) at z 1. Hull x 3..9, z 1..11, deck y 5, bulwark y 6. Sea water y 1..4.",
        f"Deckhouse x {x0}..{x1}, z {z0}..{z1}, walls y 6..7, roof y 8. Wall bell {list(WALL_BELL)} facing north; "
        f"post [6, 6, 3], bell on it {list(POST_BELL)} facing north."])
