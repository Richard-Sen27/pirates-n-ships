"""Generates the Ponder scene "galley_and_provisions" (PND2, PND6b; docs/almanac.md "Scenes") and prints the BuildSpec.

A 13x8x13 patch of shallow sea (sand, rocks and seagrass on y 0..1, sea water up to y 4) with a small vessel from the
ship set afloat in it, bow north (art/structures/ponder/_ship.py: hull x 3..9, z 1..11, keel y 1, floor y 2, hold
y 3..4, deck y 5, our dark oak bulwark on y 6). Below her deck the galley: a compartment between two plank bulkheads
(z 4 and z 9), x 4..8, z 5..8, rows y 3 and 4, with frames against the sides at its ends, the pantry against the
starboard side at [8, 3, 6] with its doors facing west, an empty water barrel at [8, 3, 8] in the after corner, a
barrel of stores against its forward side at [8, 3, 5] and a ship's lantern on the after bulkhead at [6, 4, 8]. The other cells round the pantry
stay free for the crew's meal seats (crew/galley MealRules: the four sides first). On deck: the main hatch over the
galley, the helm aft, rope coils. The scene (almanac/ponder/GalleyAndProvisionsScene) opens the set on the watcher's
side (the deck over the galley, the forward bulkhead and the port side with the sea beside it), fills the barrel
through its real fill levels, seats the crew, and closes the set again."""
from _ship import MOD, Piece, coil, sea_floor, sea_round, vessel

W, H, D = 13, 8, 13
PANTRY = (8, 3, 6)
BARREL = (8, 3, 8)
STORES = (8, 3, 5)
FORE, AFT = 4, 9

p = Piece("ponder_galley_and_provisions", "Ponder: The Galley and Provisions", (W, H, D), {})
ship = vessel(p, cx=6, bow=1, length=11).build().bulwark()
ship.bulkhead(FORE)
ship.bulkhead(AFT)
ship.frames((10,))
p.put(*PANTRY, f"{MOD}:pantry[facing=west,load=0]")
p.put(*BARREL, f"{MOD}:water_barrel[fill=0,load=0]")
p.put(*STORES, "minecraft:barrel[facing=up,open=false]")
p.put(6, 4, 8, f"{MOD}:ship_lantern[face=wall,facing=north,waterlogged=false]")
# the fore hold and the after hold behind the bulkheads
p.put(6, 3, 3, "minecraft:barrel[facing=up,open=false]")
p.put(6, 3, 10, f"{MOD}:cargo_crate[load=4]")
# on deck
ship.hatch(6, 6, 6, 7)
p.put(6, 6, 9, f"{MOD}:helm[facing=south]")
coil(p, 4, 6, 10, "east")
coil(p, 6, 6, 3, "north")
sea_floor(p, 83, top=4, keep=[(2, 0, 10, 12), (0, 4, 2, 9)])
sea_round(p, ship, 4)

p.emit("ponder scene: a small vessel afloat with her galley below deck: the pantry, a water barrel and the crew's seats",
       ["Bow (north) at z 1. Hull x 3..9, z 1..11: keel y 1, floor y 2, hold y 3..4, deck y 5, bulwark y 6. Sea y 1..4.",
        f"Galley x 4..8, z 5..8 between bulkheads z {FORE} and z {AFT}; pantry {list(PANTRY)} facing west, water barrel "
        f"{list(BARREL)} empty, lantern [6, 4, 8]."])
