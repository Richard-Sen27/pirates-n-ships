"""Generates the Ponder scene "swivel_gun" (PND2, PND6b; docs/almanac.md "Scenes") and prints the BuildSpec as JSON.

A 13x8x13 patch of shallow sea (sand, rocks and seagrass on y 0..1, sea water up to y 4) with a small vessel from the
ship set afloat in it, bow north (art/structures/ponder/_ship.py: hull x 3..9, z 1..11, keel y 1, floor y 2, hold
y 3..4, deck y 5, our dark oak bulwark on y 6, the stem head and bowsprit forward, the transom with its name boards
and rudder post aft). On her foredeck, just abaft the bow bulwark, a spruce fence post stands on the centre line at
[6, 6, 3] with the swivel gun mounted on it at [6, 7, 3], empty, its yoke the placed block, so it sweeps over the bow.
A cargo barrel for the powder stands at [4, 6, 5] and a chest for the shot at [8, 6, 5]; the helm aft. The scene
(almanac/ponder/SwivelGunScene) loads the gun through its real ``load`` states and turns it through its block
entity's aim; a hand comes to stand behind it at [6, 6, 4]."""
from _ship import MOD, Piece, coil, sea_floor, sea_round, vessel

W, H, D = 13, 8, 13
GUN = (6, 7, 3)

p = Piece("ponder_swivel_gun", "Ponder: The Swivel Gun", (W, H, D), {})
ship = vessel(p, cx=6, bow=1, length=11).build().bulwark()
p.put(6, 6, 3, "minecraft:spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]")
p.put(*GUN, f"{MOD}:swivel_gun[load=empty,piece=yoke,waterlogged=false]")
p.put(4, 6, 5, f"{MOD}:cargo_barrel")
p.put(8, 6, 5, "minecraft:chest[facing=west,type=single,waterlogged=false]")
p.put(6, 6, 9, f"{MOD}:helm[facing=south]")
coil(p, 4, 6, 9, "east")
coil(p, 8, 6, 8, "west")
sea_floor(p, 59, top=4, keep=[(2, 0, 10, 12)])
sea_round(p, ship, 4)

p.emit("ponder scene: a small vessel afloat with a swivel gun on a post on her foredeck, powder and shot beside it",
       ["Bow (north) at z 1. Hull x 3..9, z 1..11: keel y 1, floor y 2, deck y 5, bulwark y 6. Sea water y 1..4.",
        f"Fence post [6, 6, 3], swivel gun {list(GUN)}; powder barrel [4, 6, 5], shot chest [8, 6, 5]."])
