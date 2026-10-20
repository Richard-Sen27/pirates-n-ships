"""Generates the Ponder scene "pumps and flooding" (PND1, PND6a; docs/almanac.md "Scenes") and prints the BuildSpec.

A 13x8x13 patch of shallow sea (sea water up to y 4) with the vessel of the hold scenes (art/structures/ponder/_ship.py
``hold_set``: hull x 3..9, z 1..11, floor y 2, deck y 5, bulwark y 6, bow north): below her deck a pump compartment
between two plank bulkheads (z 4 and z 8), x 4..8, z 5..7, rows y 3 and 4, both below the waterline; a fore hold with a
barrel and an after hold with cargo, frames and a lantern; a grating over the compartment, the helm aft. The bilge pump
stands on the compartment's floor at [4, 3, 5], facing south. The scene (almanac/ponder/PumpsAndFloodingScene) opens
the set on the watcher's side (deck, port side and the sea beside her, through Ponder's section fades), knocks out the
starboard plank [9, 3, 7] (a breach below the waterline), floods the compartment row by row, pumps, patches, and closes
the set again."""
from _ship import MOD, Piece, hold_set

W, H, D = 13, 8, 13
PUMP = (4, 3, 5)
BREACH = (9, 3, 7)

p = Piece("ponder_pumps_and_flooding", "Ponder: Pumps and Flooding", (W, H, D), {})
ship = hold_set(p, 17)
p.put(*PUMP, f"{MOD}:bilge_pump[facing=south,waterlogged=false]")

p.emit("ponder scene: a small vessel afloat with a pump compartment below her deck, the bilge pump on its floor",
       ["Bow north. Hull x 3..9, z 1..11: floor y 2, hold y 3..4, deck y 5, bulwark y 6. Sea water y 1..4.",
        f"Compartment x 4..8, z 5..7 between bulkheads z 4 and z 8; bilge pump {list(PUMP)} facing south; the breach "
        f"(made by the scene) {list(BREACH)}."])
