"""Generates the Ponder scene "ratline_nets" (PND4, PND6b; docs/almanac.md "Scenes") and prints the BuildSpec as JSON.

A 13x13x13 patch of shallow sea (sand, rocks and seagrass on y 0..1, sea water up to y 4) with a small vessel from the
ship set afloat in it, bow north (art/structures/ponder/_ship.py: hull x 3..9, z 1..11, keel y 1, floor y 2, hold
y 3..4, deck y 5, our dark oak bulwark on y 6, a railing with its cap rail on every deck edge). Over her port (west)
bulwark, the side the default camera from the north-west sees (PND3), the invisible net ends of three railing latches
on its cap at [3, 7, 4], [3, 7, 6] and [3, 7, 8] (RL5: the scene sets each latch when it strings the net, so the eye
bolt appears on the cap then). Her spruce mast stands at x 6, z 6 from the floor to y 11, a mast hoop on its west face
at [5, 11, 6] (six blocks over the deck, facing west), and the crow's nest on the mast's top at [6, 12, 6], one block
over the hoop (RL3's masthead rig). The nets themselves are block entity links the scene strings
(almanac/ponder/RatlineNetsScene); the climbable cells are invisible and left out, and the space they span between
the bulwark and the hoop is clear. No yards: the yard rule has nothing to place. The helm aft, a hatch forward."""
from _ship import MOD, Piece, coil, sea_floor, sea_round, vessel

W, H, D = 13, 13, 13
PLATES = ((3, 7, 4), (3, 7, 6), (3, 7, 8))
MAST_X, MAST_Z, MAST_TOP = 6, 6, 11
HOOP = (5, 11, 6)
NEST = (6, 12, 6)

p = Piece("ponder_ratline_nets", "Ponder: Ratline Nets", (W, H, D), {})
ship = vessel(p, cx=MAST_X, bow=1, length=11).build().bulwark()
ship.mast(MAST_Z, MAST_TOP)
for plate in PLATES:
    p.put(*plate, f"{MOD}:railing_latch[facing=west,waterlogged=false]")
p.put(*HOOP, f"{MOD}:mast_hoop[facing=west,waterlogged=false]")
p.put(*NEST, f"{MOD}:crows_nest[pole=false,waterlogged=false]")
ship.hatch(6, 4, 6, 4)
p.put(6, 6, 9, f"{MOD}:helm[facing=south]")
coil(p, 8, 6, 7, "west")
sea_floor(p, 97, top=4, keep=[(2, 0, 10, 12)])
sea_round(p, ship, 4)

p.emit("ponder scene: a small vessel afloat, three latch net ends on her port bulwark, a mast with a hoop and a crow's "
       "nest",
       [f"Bow (north) at z 1. Hull x 3..9, z 1..11, deck y 5, bulwark y 6; latch net ends over the port bulwark at "
        f"{[list(c) for c in PLATES]}.",
        f"Mast x {MAST_X}, z {MAST_Z}, y 3..{MAST_TOP}; hoop {list(HOOP)} facing west; nest {list(NEST)}."])
