"""Generates the Ponder scene "ship_identity" (PND4, PND6b; docs/almanac.md "Scenes") and prints the BuildSpec as JSON.

A 13x9x13 harbour corner in the village palette (ST4a, art/structures/village/_style.py): shallow sea (sand, rocks and
seagrass on y 0..1, water up to y 4) with a small vessel from the ship set afloat in it, bow north
(art/structures/ponder/_ship.py: hull x 2..8, z 1..11, keel y 1, floor y 2, hold y 3..4, deck y 5, our dark oak bulwark
on y 6, the stem post rising as the stem head with the bowsprit forward of it, the rudder post aft; her transom is left
bare, she has no name yet). To the east, across a strip of water, a stone-brick quay (x 10..12, up to y 5) with the
harbor master's desk at [11, 6, 6] facing the ship, a lantern on a spruce post, barrels and a mooring ring. Her helm
stands aft at [5, 6, 9] facing south. On her port (west) quarter, the side the default camera from the north-west
sees (PND3), three name boards on the sheer strake's outer face at x 1, y 5, z 8..10, facing west (the viewer's left
is north, so the row's master is the board at z 8); saved alone (no joins), the scene joins them as they are placed.
A mermaid figurehead faces forward from the stem under the bowsprit at [5, 5, 0]."""
from _ship import MOD, Piece, coil, sea_floor, sea_round, vessel

W, H, D = 13, 9, 13
HELM = (5, 6, 9)
BOARDS = ((1, 5, 8), (1, 5, 9), (1, 5, 10))
FIGUREHEAD = (5, 5, 0)
QUAY_X, QUAY_TOP = 10, 5
DESK = (11, 6, 6)

p = Piece("ponder_ship_identity", "Ponder: Ship Identity", (W, H, D), {})
ship = vessel(p, cx=5, bow=1, length=11).build(name_boards=False).bulwark()
p.put(*HELM, f"{MOD}:helm[facing=south]")
coil(p, 3, 6, 9, "east")
coil(p, 5, 6, 3, "north")
for board in BOARDS:
    p.put(*board, f"{MOD}:nameplate[facing=west,left=false,right=false,waterlogged=false]")
p.put(*FIGUREHEAD, f"{MOD}:figurehead_mermaid[facing=north]")

# the quay, weathered along the waterline, with the harbor master's desk
p.fill(QUAY_X, 0, 0, W - 1, QUAY_TOP, D - 1, "minecraft:stone_bricks")
for z in range(D):
    for y in (2, 3, 4):
        if (z * 7 + y * 3) % 5 < 2:
            p.put(QUAY_X, y, z, "minecraft:mossy_stone_bricks")
        elif (z * 5 + y) % 7 == 0:
            p.put(QUAY_X, y, z, "minecraft:cracked_stone_bricks")
p.put(*DESK, f"{MOD}:harbor_desk[facing=west,waterlogged=false]")
p.put(11, 6, 2, "minecraft:spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]")
p.put(11, 7, 2, "minecraft:lantern[hanging=false,waterlogged=false]")
for pos in ((12, 6, 9), (12, 6, 10), (11, 6, 10), (12, 7, 10)):
    p.put(*pos, "minecraft:barrel[facing=up,open=false]")
p.put(QUAY_X, 6, 4, f"{MOD}:mooring_ring[face=floor,facing=west,waterlogged=false]")

sea_floor(p, 103, top=4, keep=[(1, 0, 9, 12), (0, 7, 1, 11)])
sea_round(p, ship, 4)

p.emit("ponder scene: a small vessel at a quay with the harbor master's desk, three name boards on her port quarter "
       "and a figurehead on the stem",
       ["Bow north. Hull x 2..8, z 1..11: keel y 1, floor y 2, deck y 5, bulwark y 6; sea y 1..4; quay x 10..12, y 0..5.",
        f"Helm {list(HELM)}; name boards {[list(b) for b in BOARDS]} facing west; figurehead {list(FIGUREHEAD)}; "
        f"desk {list(DESK)} facing west."])
