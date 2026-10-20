"""Generates the Ponder scene "triangular sails" (SAIL5, PND6b; docs/almanac.md "Scenes") and prints the BuildSpec.

A 13x14x13 patch of shallow sea (sand, rocks and seagrass on y 0..1, sea water up to y 4) with a small vessel from the
ship set afloat in it, bow north (art/structures/ponder/_ship.py: hull x 3..9, z 1..11, keel y 1, floor y 2, hold
y 3..4, deck y 5, our dark oak bulwark on y 6, the stem head and bowsprit forward, the transom with its name boards and
rudder post aft). Her spruce mast is stepped on the floor at x 6, z 8 and stands to y 13. By the yard rule (PND3,
docs/design.md §3.4) the rig stands one block forward of the mast, in the column in front of it (z 7): the head cleat
high on the mast's north face at [6, 12, 7] and the clew cleat low on it at [6, 7, 7], both on the wall facing north;
the tack cleat on the deck forward at [6, 6, 3]. The stay runs from the head to the tack (the scene gives the cleats
their rope ends): drop 5, the tack 4 forward, so the cloth is 10 blocks of sail (the F5b rule), the same rig as before
the set was redone. The scene (almanac/ponder/TriangularSailsScene) later replaces the clew cleat by a boom facing north
(the SAIL5 boom), whose arm reaches the 4 blocks forward to the tack and swings with its sheet over the deck. The helm
stands aft at [6, 6, 9]."""
from _ship import MOD, Piece, coil, sea_floor, sea_round, vessel

W, H, D = 13, 14, 13
MAST_X, MAST_Z, MAST_TOP = 6, 8, 13
RIG_Z = MAST_Z - 1  # the yard rule: one block forward (north, toward the bow) of the mast
HEAD = (MAST_X, 12, RIG_Z)
CLEW = (MAST_X, 7, RIG_Z)
TACK = (MAST_X, 6, 3)

p = Piece("ponder_triangular_sails", "Ponder: Triangular Sails", (W, H, D), {})
ship = vessel(p, cx=MAST_X, bow=1, length=11).build().bulwark()
ship.mast(MAST_Z, MAST_TOP)
for pos in (HEAD, CLEW):
    p.put(*pos, f"{MOD}:cleat[face=wall,facing=north,trim=furled,waterlogged=false]")
p.put(*TACK, f"{MOD}:cleat[face=floor,facing=north,trim=furled,waterlogged=false]")
p.put(6, 6, 9, f"{MOD}:helm[facing=south]")
coil(p, 4, 6, 9, "east")
coil(p, 8, 6, 9, "west")
sea_floor(p, 113, top=4, keep=[(2, 0, 10, 12)])
sea_round(p, ship, 4)

p.emit("ponder scene: a small vessel afloat with a mast and the three cleats of a triangular sail forward of it",
       [f"Bow north. Hull x 3..9, z 1..11, deck y 5, bulwark y 6. Mast spruce at x {MAST_X}, z {MAST_Z}, y 3..{MAST_TOP}; "
        f"head cleat {list(HEAD)} and clew cleat {list(CLEW)} on the mast's north face, one block forward of it.",
        f"Tack cleat {list(TACK)} on the deck, 4 blocks forward of the clew; drop 5, area 10."])
