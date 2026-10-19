"""Generates the Ponder scene "sails and the sail winch" (PND1, PND6a; docs/almanac.md "Scenes") and prints the BuildSpec.

A 13x15x13 patch of shallow sea (sea water up to y 4) with a small vessel from the ship set afloat in it, bow north
(art/structures/ponder/_ship.py: hull x 3..9, z 1..11, keel y 1, floor y 2, hold y 3..4, deck y 5, bulwark y 6), and
her mast: spruce, stepped on the floor at x 6, z 6 and standing to y 13, with a square sail rigged on it: an upper yard
(five yard blocks along x, x 4..8) on y 12 and a lower yard on y 8. By the yard rule (PND3, docs/design.md §3.4) both
yards stand one block forward of the mast, in the column in front of it (z 5), never in the mast's own column; their
middle blocks [6, y, 5] are in one column with only air between them, so the cloth drops four blocks (the F5a rule: 2
to 8 blocks, only air or mast blocks between the middles). A ship's lantern hangs on the mast's after face. The sail
winch stands on deck at [4, 6, 7], aft and to port of the mast, where the default Ponder camera (from the north-west)
sees it past the sail, its crank facing south. The scene (almanac/ponder/SailsAndWinchScene) gives the upper yard's
head [6, 12, 5] its cloth through the real yard rule and steps the trim furled, half, full."""
from _ship import MOD, Piece, coil, lantern_on_mast, sea_floor, sea_round, vessel

W, H, D = 13, 15, 13
MAST_X, MAST_Z = 6, 6
YARD_Z = MAST_Z - 1  # the yard rule: one block forward (north, toward the bow) of the mast
LOWER, UPPER = 8, 12
WINCH = (4, 6, 7)

p = Piece("ponder_sails_and_winch", "Ponder: Sails and the Sail Winch", (W, H, D), {})
ship = vessel(p, cx=MAST_X, bow=1, length=11).build().bulwark()
ship.mast(MAST_Z, 13, yards=(LOWER, UPPER))
lantern_on_mast(p, MAST_X, 7, MAST_Z + 1, "south")
ship.hatch(6, 8, 6, 8)
p.put(*WINCH, f"{MOD}:sail_winch[facing=south]")
coil(p, 8, 6, 7, "west")
sea_floor(p, 29, top=4, keep=[(2, 0, 10, 12)])
sea_round(p, ship, 4)

p.emit("ponder scene: a small vessel afloat with her mast, a square sail between two yards forward of it and a sail "
       "winch on deck",
       [f"Bow north. Hull x 3..9, z 1..11, deck y 5. Mast spruce at x {MAST_X}, z {MAST_Z}, y 3..13; yards along x "
        f"(x 4..8) on y {LOWER} and y {UPPER} at z {YARD_Z}, one block forward of the mast.",
        f"Upper yard head [{MAST_X}, {UPPER}, {YARD_Z}]; sail winch {list(WINCH)} facing south."])
