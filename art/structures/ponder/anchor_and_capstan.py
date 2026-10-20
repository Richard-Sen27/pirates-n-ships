"""Generates the Ponder scene "the anchor and the capstan" (PND1, PND6a; docs/almanac.md "Scenes") and prints the
BuildSpec.

A 13x8x13 patch of shallow sea (sand, rocks and seagrass on y 0..1, sea water up to y 4) with a small vessel from the
ship set afloat in it, bow north (art/structures/ponder/_ship.py: hull x 3..9, z 1..11, keel y 1, floor y 2, hold
y 3..4, deck y 5, bulwark y 6), and the capstan on deck at [5, 6, 6], one block to port of the centre line, with room
round it for a hand walking the bars. The anchor hangs on the side nearer the capstan (``HullSide``): port (west), in
the first cell outside the hull, x 2, which is the side the default Ponder camera (from the north-west) looks at (PND3).
That column (x 2, z 6) is open sea from the seabed up, nothing grows in it. The scene
(almanac/ponder/AnchorAndCapstanScene) sets chain blocks into it (y 5 down to 3, waterlogged in the sea) link by link as
the anchor runs out and puts the sea back as the capstan heaves it in."""
from _ship import MOD, Piece, coil, sea_floor, sea_round, vessel

W, H, D = 13, 8, 13
CAPSTAN = (5, 6, 6)
CHAIN_X, CHAIN_Z = 2, 6

p = Piece("ponder_anchor_and_capstan", "Ponder: The Anchor and the Capstan", (W, H, D), {})
ship = vessel(p, cx=6, bow=1, length=11).build().bulwark()
ship.hatch(6, 9, 6, 9)
p.put(*CAPSTAN, f"{MOD}:capstan[anchor=raised]")
coil(p, 8, 6, 6, "west")
sea_floor(p, 31, top=4, keep=[(2, 0, 10, 12), (0, 4, 2, 8)])
sea_round(p, ship, 4)

p.emit("ponder scene: a small vessel afloat with a capstan on deck and the anchor chain's path to port",
       ["Bow (north) at z 1. Hull x 3..9, z 1..11: keel y 1, floor y 2, deck y 5, bulwark y 6. Sea water y 1..4.",
        f"Capstan {list(CAPSTAN)}; the chain runs at x {CHAIN_X}, z {CHAIN_Z} (set by the scene)."])
