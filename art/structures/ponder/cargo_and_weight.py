"""Generates the Ponder scene "cargo and weight" (PND1, PND6a; docs/almanac.md "Scenes") and prints the BuildSpec.

A 13x8x13 patch of shallow sea (sea water up to y 4) with a small vessel from the ship set afloat in it, bow north
(art/structures/ponder/_ship.py: hull x 3..9, z 1..11, keel y 1, floor y 2, hold y 3..4, deck y 5, bulwark y 6; the
stem head and bowsprit forward, the transom with its name boards and rudder post aft), her helm aft at [6, 6, 9].
Four cargo crates (empty, ``load=0``) wait to be placed on deck: two right aft, either side of the helmsman's place, at
[4, 6, 10] and [8, 6, 10], two amidships at [5, 6, 6] and [7, 6, 6]. The scene
(almanac/ponder/CargoAndWeightScene) makes the ship one section (the hull cells exactly, ``SetShip``), loads the aft
crates (``load`` 4), trims her by the stern and sets her lower, then restows the cargo amidships."""
from _ship import MOD, Piece, coil, sea_floor, sea_round, vessel

W, H, D = 13, 8, 13
CRATE = f"{MOD}:cargo_crate[load=0]"
AFT = ((4, 6, 10), (8, 6, 10))
MIDSHIPS = ((5, 6, 6), (7, 6, 6))

p = Piece("ponder_cargo_and_weight", "Ponder: Cargo and Weight", (W, H, D), {})
ship = vessel(p, cx=6, bow=1, length=11).build().bulwark()
p.put(6, 6, 9, f"{MOD}:helm[facing=south]")
coil(p, 6, 6, 3, "north")
for pos in AFT + MIDSHIPS:
    p.put(*pos, CRATE)
sea_floor(p, 37, top=4, keep=[(2, 0, 10, 12)])
sea_round(p, ship, 4)

p.emit("ponder scene: a small vessel afloat with cargo crate places on deck aft and amidships",
       ["Bow (north) at z 1. Hull x 3..9, z 1..11: keel y 1, floor y 2, deck y 5, bulwark y 6. Sea water y 1..4.",
        f"Crates aft {[list(c) for c in AFT]}, amidships {[list(c) for c in MIDSHIPS]} (placed by the scene)."])
