"""Generates the Ponder scene "patching a breach" (PND1, PND6a; docs/almanac.md "Scenes") and prints the BuildSpec.

A 13x8x13 patch of shallow sea (sea water up to y 4) with the vessel of the hold scenes (art/structures/ponder/_ship.py
``hold_set``, as in "pumps and flooding": hull x 3..9, z 1..11, the compartment x 4..8, z 5..7, rows y 3 and 4 between
the bulkheads z 4 and z 8), here holed: the starboard plank [9, 3, 7] is gone and the sea stands in the hole, and the
flood has already filled the compartment's lower row. The scene (almanac/ponder/HullRepairScene) opens the set on the
watcher's side and puts the hull patch into the breach."""
from _ship import WATER, Piece, hold_set

W, H, D = 13, 8, 13
BREACH = (9, 3, 7)

p = Piece("ponder_hull_repair", "Ponder: Patching a Breach", (W, H, D), {})
ship = hold_set(p, 23)
p.put(*BREACH, WATER)  # the hole, open to the sea
p.fill(4, 3, 5, 8, 3, 7, WATER)  # flood water in the compartment's lower row

p.emit("ponder scene: a small vessel afloat, holed below the waterline, her pump compartment half flooded",
       ["Bow north. Hull x 3..9, z 1..11: floor y 2, hold y 3..4, deck y 5, bulwark y 6. Sea water y 1..4.",
        f"Breach {list(BREACH)} (sea water); flood water in the compartment x 4..8, z 5..7 on y 3."])
