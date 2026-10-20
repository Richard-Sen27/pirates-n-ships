"""Generates the Ponder scene "hammocks_and_rest" (PND2, PND6b; docs/almanac.md "Scenes") and prints the BuildSpec.

A 13x8x13 patch of shallow sea (sand, rocks and seagrass on y 0..1, sea water up to y 4) with a small vessel from the
ship set afloat in it, bow north (art/structures/ponder/_ship.py: hull x 3..9, z 1..11, keel y 1, floor y 2, hold
y 3..4, deck y 5, our dark oak bulwark on y 6). Below her deck the crew's berth: a compartment between two plank
bulkheads (z 4 and z 10), x 4..8, z 5..9, rows y 3 and 4. Two hammocks hang east-west between spruce fence posts at
the same height: the posts at x 4 and x 7 on z 5 and z 7 (y 3, on the hold's floor), each hammock's foot at x 5 and
its head at x 6 (facing east). A sea cot stands at z 9, foot [5, 3, 9], head [6, 3, 9] (facing east), a sea chest
at its foot and a ship's lantern on the after bulkhead at [8, 4, 9]. On deck: a hatch over the berth, rope coils.
The scene (almanac/ponder/HammocksAndRestScene) opens the set on the watcher's side (the deck over the berth, the
forward bulkhead and the port side with the sea beside it), sends the crew to their hammocks, and closes it again."""
from _ship import MOD, Piece, coil, sea_floor, sea_round, vessel

W, H, D = 13, 8, 13
POST = "minecraft:spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]"
ROWS = (5, 7)
COT_Z = 9
FORE, AFT = 4, 10

p = Piece("ponder_hammocks_and_rest", "Ponder: Hammocks and Rest", (W, H, D), {})
ship = vessel(p, cx=6, bow=1, length=11).build().bulwark()
ship.bulkhead(FORE)
ship.bulkhead(AFT)
for z in ROWS:
    p.put(4, 3, z, POST)
    p.put(7, 3, z, POST)
    p.put(5, 3, z, f"{MOD}:hammock[facing=east,part=foot,waterlogged=false]")
    p.put(6, 3, z, f"{MOD}:hammock[facing=east,part=head,waterlogged=false]")
p.put(5, 3, COT_Z, f"{MOD}:sea_cot[facing=east,occupied=false,part=foot,waterlogged=false]")
p.put(6, 3, COT_Z, f"{MOD}:sea_cot[facing=east,occupied=false,part=head,waterlogged=false]")
p.put(4, 3, COT_Z, "minecraft:chest[facing=east,type=single,waterlogged=false]")
p.put(8, 4, 9, f"{MOD}:ship_lantern[face=wall,facing=north,waterlogged=false]")
p.put(6, 3, 3, "minecraft:barrel[facing=up,open=false]")
# on deck
ship.hatch(6, 7, 6, 7)
coil(p, 4, 6, 3, "east")
coil(p, 8, 6, 10, "west")
sea_floor(p, 89, top=4, keep=[(2, 0, 10, 12), (0, 4, 2, 10)])
sea_round(p, ship, 4)

p.emit("ponder scene: a small vessel afloat with her crew's berth below deck: two hammocks between posts and a sea cot",
       ["Bow (north) at z 1. Hull x 3..9, z 1..11: keel y 1, floor y 2, hold y 3..4, deck y 5, bulwark y 6. Sea y 1..4.",
        f"Berth x 4..8, z 5..9 between bulkheads z {FORE} and z {AFT}. Hammocks on z 5 and z 7: posts x 4 and x 7, "
        f"foot x 5, head x 6 (facing east), y 3. Sea cot foot [5, 3, {COT_Z}], head [6, 3, {COT_Z}], facing east."])
