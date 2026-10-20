"""Generates the Ponder scene "assembling a ship" (PND1, PND6a; docs/almanac.md "Scenes") and prints the BuildSpec.

A 13x8x13 patch of shallow sea (sand, gravel, rocks, seagrass and a kelp on y 0..1; sea water up to y 4) with a small
vessel afloat in it, bow north, built from the ship set (art/structures/ponder/_ship.py, the sloop's hull language):
hull x 3..9, z 1..11, keel y 1, floor y 2, hold y 3..4 (the wale on y 4), deck y 5 with a hatch and its coaming
amidships, our dark oak bulwark with its cap rail on y 6, the stem head and the bowsprit forward, the transom with its
name boards and the rudder post aft, two rope coils on deck. The helm stands aft on deck at [6, 6, 9], facing south,
so the helmsman behind it looks north to the bow; it is shown by the scene when it is placed. A cargo barrel at
[6, 6, 3], forward of the hatch, is the block the scene places aboard after assembly (hidden until then). The scene
(almanac/ponder/ShipAssemblyScene) shows the hull, places the helm, makes the hull one moving section and glues the
barrel onto it."""
from _ship import MOD, Piece, coil, sea_floor, sea_round, vessel

W, H, D = 13, 8, 13
HELM = (6, 6, 9)
BARREL = (6, 6, 3)

p = Piece("ponder_ship_assembly", "Ponder: Assembling a Ship", (W, H, D), {})
ship = vessel(p, cx=6, bow=1, length=11).build().bulwark()
ship.hatch(6, 5, 6, 6)
coil(p, 4, 6, 9, "east")
coil(p, 8, 6, 9, "west")
p.put(*HELM, f"{MOD}:helm[facing=south]")
p.put(*BARREL, f"{MOD}:cargo_barrel")
sea_floor(p, 11, top=4, keep=[(2, 0, 10, 12)])
sea_round(p, ship, 4)

p.emit("ponder scene: a small vessel afloat in shallow sea, her helm aft, a barrel to place aboard later",
       ["Bow (north) at z 1, stern z 11. Hull x 3..9: keel y 1, floor y 2, hold y 3..4, deck y 5, bulwark y 6.",
        f"Sea water y 1..4 outside the hull. Helm {list(HELM)} facing south; barrel (placed later) {list(BARREL)}."])
