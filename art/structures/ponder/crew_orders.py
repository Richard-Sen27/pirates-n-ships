"""Generates the Ponder scene "crew_orders" (PND2, PND6b; docs/almanac.md "Scenes") and prints the BuildSpec as JSON.

A 13x8x13 harbour corner in the village palette (ST4a, art/structures/village/_style.py). To the west a stone-brick
quay (x 0..2, from the seabed up to y 5, its top level with the ship's deck), mossy and cracked bricks along the
waterline, a ladder down its face at [3, 2..5, 12], a mooring ring on its edge, a lantern on a spruce post, barrels
and a crate waiting to be loaded, and the harbor master's desk at [1, 6, 6], its customer side facing east toward the
ship, his place behind it at [0, 6, 6] kept free. East of it shallow sea (sand, rocks and seagrass on y 0..1, water up
to y 4) and a small vessel from the ship set (art/structures/ponder/_ship.py: hull x 3..9, z 1..11, keel y 1, floor
y 2, deck y 5, our bulwark on y 6, bow north) lying alongside, a gangway gap in her port bulwark at z 6 facing the
desk. On her deck (no mast: the order wheel floats over her where it would stand): a sail winch at [4, 6, 4] with
its crank to the south, a cannon run out to starboard through a gun port (master [8, 6, 5] facing east, its rear
[7, 6, 5], the port [9, 6, 5]), a cargo barrel of powder and shot at [8, 6, 7] within the crew's supply reach, and the
helm aft at [6, 6, 9] facing south. The scene (almanac/ponder/CrewOrdersScene) puts the harbor master behind the desk
and the crew members on deck."""
from _ship import MOD, Piece, coil, sea_floor, sea_round, vessel

W, H, D = 13, 8, 13
QUAY_TOP = 5
DESK = (1, 6, 6)
WINCH = (4, 6, 4)
CANNON = (8, 6, 5)
SUPPLY = (8, 6, 7)
HELM = (6, 6, 9)

p = Piece("ponder_crew_orders", "Ponder: Crew and Orders", (W, H, D), {})
# the quay: stone bricks, the face weathered along the waterline
p.fill(0, 0, 0, 2, QUAY_TOP, D - 1, "minecraft:stone_bricks")
for z in range(D):
    for y in (2, 3, 4):
        if (z * 7 + y * 3) % 5 < 2:
            p.put(2, y, z, "minecraft:mossy_stone_bricks")
        elif (z * 5 + y) % 7 == 0:
            p.put(2, y, z, "minecraft:cracked_stone_bricks")
for y in range(2, QUAY_TOP + 1):
    p.put(3, y, 12, f"minecraft:ladder[facing=east,waterlogged={'true' if y <= 4 else 'false'}]")
p.put(*DESK, f"{MOD}:harbor_desk[facing=east,waterlogged=false]")
p.put(2, 6, 3, f"{MOD}:mooring_ring[face=floor,facing=east,waterlogged=false]")
p.put(1, 6, 2, "minecraft:spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]")
p.put(1, 7, 2, "minecraft:lantern[hanging=false,waterlogged=false]")
for pos in ((0, 6, 9), (0, 6, 10), (1, 6, 10), (0, 7, 10)):
    p.put(*pos, "minecraft:barrel[facing=up,open=false]")
p.put(0, 6, 11, f"{MOD}:cargo_crate")

ship = vessel(p, cx=6, bow=1, length=11)
ship.build().bulwark(gaps=[(3, 6)])
p.put(*WINCH, f"{MOD}:sail_winch[facing=south]")
p.put(9, 6, 5, f"{MOD}:dark_oak_bulwark_port[facing=east,open=true,propped=false,waterlogged=false]")
p.put(*CANNON, f"{MOD}:cannon[facing=east,load=empty,part=front,shot=ball,waterlogged=false]")
p.put(CANNON[0] - 1, CANNON[1], CANNON[2], f"{MOD}:cannon[facing=east,load=empty,part=rear,shot=ball,waterlogged=false]")
p.put(*SUPPLY, f"{MOD}:cargo_barrel")
p.put(*HELM, f"{MOD}:helm[facing=south]")
coil(p, 8, 6, 9, "west")
sea_floor(p, 67, top=4, keep=[(2, 0, 10, 12)])
sea_round(p, ship, 4)

p.emit("ponder scene: a quay with the harbor master's desk and a ship alongside with a winch, a cannon, its "
       "supply and the helm",
       [f"Quay x 0..2 up to y {QUAY_TOP}, desk {list(DESK)} facing east; ladder [3, 2..5, 12].",
        "Ship x 3..9, z 1..11: keel y 1, floor y 2, deck y 5, bulwark y 6 (a gap at z 6); sea y 1..4.",
        f"Winch {list(WINCH)}, cannon master "
        f"{list(CANNON)} facing east, supply {list(SUPPLY)}, helm {list(HELM)}."])
