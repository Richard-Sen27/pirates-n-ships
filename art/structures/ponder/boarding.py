"""Generates the Ponder scene "boarding" (PND2, PND6b; docs/almanac.md "Scenes") and prints the BuildSpec as JSON.

A 15x8x13 patch of shallow sea (sand, rocks and seagrass on y 0..1, sea water on y 1..2) with two small boats from the
ship set (art/structures/ponder/_ship.py, as in "steering at the helm") lying on the water side by side, bows north:
ours on the west (x 1..5, cx 3) and a pirate boat on the east (x 10..14, cx 12), both z 2..10 (bowsprit z 1, name
boards and rudder post z 11), floor y 3 (on the sea, not in it), wale y 4, deck y 5, our dark oak bulwark on y 6.
Each has a gangway gap in the bulwark of the side facing the other at z 6: ours at [5, 6, 6], hers at [10, 6, 6]. Our
helm stands aft at [3, 6, 8]; she flies the Jolly Roger from a flagpole on her afterdeck at [12, 6, 9]. The scene
(almanac/ponder/BoardingScene) hauls her three blocks west (her cells exactly, ``SetShip``), so her deck edge at the
gap stands at x 7 and the gap between the hulls (x 6) is one block wide; the boats lie on the water, so the sea she
leaves shows no hole. The boarding plank is then laid from the top of our deck edge at the gap, [5, 5, 6]: two cells
on y 6, [6, 6, 6] and [7, 6, 6], the tip resting on her deck edge (deck to deck)."""
from _ship import MOD, Piece, coil, sea, sea_floor, vessel

W, H, D = 15, 8, 13
POLE = (12, 6, 9)

p = Piece("ponder_boarding", "Ponder: Boarding", (W, H, D), {})
ours = vessel(p, cx=3, bow=2, length=9, beam=2, keel=None, floor=3, deck=5).build().bulwark(gaps=[(5, 6)])
theirs = vessel(p, cx=12, bow=2, length=9, beam=2, keel=None, floor=3, deck=5).build().bulwark(gaps=[(10, 6)])
p.put(3, 6, 8, f"{MOD}:helm[facing=south]")
coil(p, 2, 6, 4, "east")
p.put(*POLE, f"{MOD}:flagpole[facing=north,flag=jolly_roger,part=single,waterlogged=false]")
coil(p, 13, 6, 4, "west")
sea_floor(p, 61, top=2, rocks=4, grass=16, kelp=0)
sea(p, 2)

p.emit("ponder scene: two small boats lying apart on shallow sea, gangway gaps facing, the eastern one under the "
       "Jolly Roger",
       ["Bows north. Ours x 1..5, theirs x 10..14, both z 2..10: floor y 3, wale y 4, deck y 5, bulwark y 6; sea y 1..2.",
        f"Gangway gaps [5, 6, 6] and [10, 6, 6]; Jolly Roger pole {list(POLE)}. The plank (set by the scene) runs east on "
        f"y 6 from x 6."])
