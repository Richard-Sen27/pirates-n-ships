"""Generates the Ponder scene "mooring" (PND1, PND6a; docs/almanac.md "Scenes") and prints the BuildSpec as JSON.

A 13x9x13 harbour corner. To the west a stone-brick quay (x 0..2, from the seabed up to y 5, its top level with the
ship's deck): mossy and cracked bricks along the waterline, a ladder down its face at [3, 2..5, 9], a mooring ring on
its edge at [2, 6, 6], a lantern on a post, barrels waiting to be loaded. East of it shallow sea (sand, rocks and
seagrass on y 0..1, water up to y 4) and a small vessel from the ship set (art/structures/ponder/_ship.py: hull x 6..12,
z 1..11, keel y 1, floor y 2, deck y 5, our bulwark on y 6, bow north) lying off the quay against the scene's east edge,
a gangway gap in her port bulwark at z 6 with her own mooring ring on the deck edge there, [6, 6, 6]. The scene
(almanac/ponder/MooringScene) brings her one block in alongside the quay (her cells exactly, ``SetShip``), throws the
grappling hook onto the quay and ties the line off at her ring; she starts at the east edge so the cells she leaves are
the scene's border, not a hole in the sea."""
from _ship import MOD, Piece, coil, sea_floor, sea_round, vessel

W, H, D = 13, 9, 13
QUAY_TOP = 5
QUAY_RING = (2, 6, 6)
SHIP_RING = (6, 6, 6)

p = Piece("ponder_mooring", "Ponder: Mooring", (W, H, D), {})
# the quay: stone bricks, the face weathered along the waterline
p.fill(0, 0, 0, 2, QUAY_TOP, D - 1, "minecraft:stone_bricks")
for z in range(D):
    for y in (2, 3, 4):
        if (z * 7 + y * 3) % 5 < 2:
            p.put(2, y, z, "minecraft:mossy_stone_bricks")
        elif (z * 5 + y) % 7 == 0:
            p.put(2, y, z, "minecraft:cracked_stone_bricks")
for y in range(2, QUAY_TOP + 1):
    p.put(3, y, 9, "minecraft:ladder[facing=east,waterlogged=false]")
p.put(*QUAY_RING, f"{MOD}:mooring_ring[face=floor,facing=east,waterlogged=false]")
p.put(1, 6, 2, "minecraft:spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]")
p.put(1, 7, 2, "minecraft:lantern[hanging=false,waterlogged=false]")
for pos in ((0, 6, 9), (0, 6, 10), (1, 6, 10), (0, 7, 10)):
    p.put(*pos, "minecraft:barrel[facing=up,open=false]")

ship = vessel(p, cx=9, bow=1, length=11)
ship.build().bulwark(gaps=[(6, 6)])
p.put(*SHIP_RING, f"{MOD}:mooring_ring[face=floor,facing=west,waterlogged=false]")
p.put(9, 6, 9, f"{MOD}:helm[facing=south]")
coil(p, 7, 6, 9, "east")
sea_floor(p, 41, top=4, keep=[(0, 0, 2, 12), (5, 0, 12, 12), (3, 9, 3, 9)])
sea_round(p, ship, 4)

p.emit("ponder scene: a stone quay with a mooring ring and a small vessel lying off it with her own ring at the gangway",
       [f"Quay stone bricks x 0..2, y 0..{QUAY_TOP}; quay ring {list(QUAY_RING)}; ladder [3, 2..5, 9].",
        f"Ship x 6..12, z 1..11: keel y 1, floor y 2, deck y 5, bulwark y 6 (a gap at z 6); ship ring "
        f"{list(SHIP_RING)}. Sea water y 1..4."])
