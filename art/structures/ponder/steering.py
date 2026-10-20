"""Generates the Ponder scene "steering at the helm" (PND1, PND6a; docs/almanac.md "Scenes") and prints the BuildSpec.

A 13x7x13 patch of shallow sea (sand, gravel, rocks and seagrass on y 0..1, sea water on y 1..2) and a small boat from
the ship set (art/structures/ponder/_ship.py: the sloop's hull language) lying on the water with the bow north:
x 4..8, z 2..10, her floor on y 3 (on the sea, not in it), the wale round her on y 4, the deck on y 5 with our dark oak
bulwark on y 6, the stem head and the bowsprit forward (z 1), the transom with its name boards and the rudder post aft
(z 11). The helm stands on deck at [6, 6, 8], facing south, so the helmsman stands at its stern side and looks to the
bow. The boat sits on the surface rather than in it so that sailing her round her turning circle
(almanac/ponder/SteeringScene: to starboard about a point three blocks east of her middle) leaves no boat-shaped hole
in the sea."""
from _ship import MOD, Piece, coil, sea, sea_floor, vessel

W, H, D = 13, 7, 13
HELM = (6, 6, 8)

p = Piece("ponder_steering", "Ponder: Steering at the Helm", (W, H, D), {})
boat = vessel(p, cx=6, bow=2, length=9, beam=2, keel=None, floor=3, deck=5).build().bulwark()
p.put(*HELM, f"{MOD}:helm[facing=south]")
coil(p, 5, 6, 4, "east")
sea_floor(p, 5, top=2, rocks=4, grass=14, kelp=0)
sea(p, 2)

p.emit("ponder scene: a small boat lying on a patch of shallow sea with her helm on deck near the stern",
       ["Bow (north) at z 2, stern z 10 (sprit z 1, name boards and rudder z 11). Boat x 4..8: floor y 3 (on the sea), "
        "wale y 4, deck y 5, bulwark y 6.",
        f"Helm {list(HELM)} facing south. Sea water y 1..2."])
