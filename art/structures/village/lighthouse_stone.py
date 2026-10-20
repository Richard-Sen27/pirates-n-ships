"""Generates the seafarer village's stone lighthouse (STR12c: a round stone tower, 7x7 footprint, 22 high) and prints
the BuildSpec as JSON. The door and the shore connector are on the north (-z) side, as on the timber beacon
(``lighthouse.py``): row z 0 is the doorstep, the door at [3, 1, 1].

A round tower in the ST4a palette: a battered plinth of stone bricks (mossy towards the foot) seven wide, stepping in
under a course of stone brick stairs to a shaft five wide that rises to a corbelled gallery of full stone bricks with an
iron railing; the lantern room is the timber beacon's (posts and panes round a glowstone light and a sea lantern under
a brick pyramid roof with a lightning rod). Inside, as in the timber tower, the floor at [3, 1, 2] is free for the
lamplighter and a ladder climbs the back wall at x 3, z 4 to a hatch in the gallery floor. A barrel and a coil of rope
by the door.

STR12c (the human, 2026-10-19: "having it somewhere else on a stone shore also sounds quite interesting"): rolled
instead of the timber beacon per village, more often on cold shores, on the mole's tip and on a headland."""
from _style import PALETTE, jit, stairs_state, window
from buildspec import Piece

S = 7
C = 3                                 # the centre column


def outer(x, z):
    """The rounded seven-wide plan (the 7x7 square without its corners)."""
    dx, dz = abs(x - C), abs(z - C)
    return 0 <= x < S and 0 <= z < S and not (dx == 3 and dz >= 2) and not (dz == 3 and dx >= 2)


def shaft(x, z):
    """The rounded five-wide shaft (x and z 1..5 without the corners)."""
    dx, dz = abs(x - C), abs(z - C)
    return dx <= 2 and dz <= 2 and not (dx == 2 and dz == 2)


def interior(x, z):
    return abs(x - C) <= 1 and abs(z - C) <= 1


def rim(x, z):
    """A cell of the seven-wide plan on its edge (a neighbour outside the plan)."""
    return outer(x, z) and any(not outer(x + a, z + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))


def inward(x, z):
    """The facing from an outer cell toward the centre (for stairs whose high side is against the shaft)."""
    dx, dz = x - C, z - C
    if abs(dx) >= abs(dz):
        return "west" if dx > 0 else "east"
    return "north" if dz > 0 else "south"


PLINTH = 3                            # the plinth's last row
SHAFT_TOP = 14
GALLERY = 15
LR = GALLERY + 1                      # the lantern room's first row
LZ = 2                                # the lantern room's centre row (north of the hatch)
ROOF = LR + 3

PALETTE.update({
    "bars": "minecraft:iron_bars[east=false,north=false,south=false,waterlogged=false,west=false]",
    "brick_slab_stone": "minecraft:stone_brick_slab[type=bottom,waterlogged=false]",
})

p = Piece("village_lighthouse_stone", "Stone Lighthouse", (S, 22, S), PALETTE)


def masonry(x, y, z, salt=0):
    r = jit(x, y, z, 977 + salt)
    if y <= 1 and r < 450:
        return "bricks_mossy"
    if r < 90:
        return "bricks_cracked"
    if y >= 2 and r < 150:
        return "bricks_mossy"
    return "bricks"


# the foundation row: the round plan in stone bricks, a plank floor inside
for x in range(S):
    for z in range(S):
        if outer(x, z):
            p.put(x, 0, z, "spruce" if interior(x, z) else masonry(x, 0, z))
# the plinth: solid round the room, seven wide
for y in range(1, PLINTH + 1):
    for x in range(S):
        for z in range(S):
            if outer(x, z) and not interior(x, z):
                p.put(x, y, z, masonry(x, y, z))
# the door in a recess through the plinth's front, a chiseled keystone over it
for y in (1, 2):
    p.clear(C, y, 0)
p.put(C, PLINTH, 0, "chiseled")
p.put(C, PLINTH, 1, "chiseled")
p.put(C, 1, 1, "minecraft:spruce_door[facing=south,half=lower,hinge=left,open=false]")
p.put(C, 2, 1, "minecraft:spruce_door[facing=south,half=upper,hinge=left,open=false]")
# the batter: a course of stone brick stairs stepping in to the shaft
for x in range(S):
    for z in range(S):
        if outer(x, z) and not shaft(x, z):
            if abs(x - C) == 3 or abs(z - C) == 3:
                p.put(x, PLINTH + 1, z, stairs_state("stone_brick", inward(x, z)))
            else:
                p.put(x, PLINTH + 1, z, "brick_slab_stone")
# the shaft: five wide, banded with a chiseled course, small windows up the stair side
for y in range(PLINTH + 1, SHAFT_TOP + 1):
    for x in range(S):
        for z in range(S):
            if shaft(x, z) and not interior(x, z):
                p.put(x, y, z, "chiseled" if y == 9 and (x == C or z == C) else masonry(x, y, z, 5))
window(p, C, 7, 1, "north", shutters=False, sill=False)
window(p, 1, 10, C, "west", shutters=False, sill=False, lintel=False)
window(p, 5, 12, C, "east", shutters=False, sill=False, lintel=False)
window(p, C, 12, 1, "north", shutters=False, sill=False, lintel=False)
# corbels under the gallery's overhang
for x in range(S):
    for z in range(S):
        if outer(x, z) and not shaft(x, z):
            if abs(x - C) == 3 or abs(z - C) == 3:
                p.put(x, SHAFT_TOP, z, stairs_state("stone_brick", inward(x, z), "top"))
            else:
                p.put(x, SHAFT_TOP, z, "minecraft:stone_brick_slab[type=top,waterlogged=false]")
# the gallery: a floor of full stone bricks over the whole plan, an iron railing round its edge
for x in range(S):
    for z in range(S):
        if outer(x, z):
            p.put(x, GALLERY, z, "bricks")
            if rim(x, z):
                p.put(x, GALLERY + 1, z, "bars")
# the ladder up the back wall, a hatch through the gallery floor
p.fill(C, 1, 4, C, SHAFT_TOP, 4, "minecraft:ladder[facing=north,waterlogged=false]")
p.put(C, GALLERY, 4, "minecraft:spruce_trapdoor[facing=north,half=bottom,open=true,powered=false,waterlogged=false]")
# the lantern room (the timber beacon's): glass panes between corner posts round the light, a brick pyramid roof
for x in range(2, 5):
    for z in range(LZ - 1, LZ + 2):
        if x in (2, 4) or z in (LZ - 1, LZ + 1):
            corner = x in (2, 4) and z in (LZ - 1, LZ + 1)
            p.fill(x, LR, z, x, LR + 2, z, "post" if corner else "pane")
p.put(C, LR, LZ, "minecraft:glowstone")
p.put(C, LR + 1, LZ, "minecraft:sea_lantern")
for x in range(1, 6):
    for z in range(LZ - 2, LZ + 3):
        ring = max(abs(x - C), abs(z - LZ))
        if ring == 2:
            facing = "south" if z == LZ - 2 else "north" if z == LZ + 2 else "east" if x == 1 else "west"
            p.put(x, ROOF, z, stairs_state("brick", facing))
        elif ring == 1:
            facing = "south" if z == LZ - 1 else "north" if z == LZ + 1 else "east" if x == 2 else "west"
            p.put(x, ROOF + 1, z, stairs_state("brick", facing))
p.put(C, ROOF + 1, LZ, "brick")
p.put(C, ROOF + 2, LZ, "minecraft:lightning_rod[facing=up,powered=false,waterlogged=false]")
# inside: a lantern on a barrel in the corner by the ladder; by the door: a barrel and a coil of rope
p.put(4, 1, 4, "minecraft:barrel[facing=up,open=false]")
p.put(4, 2, 4, "lantern")
p.put(5, 1, 0, "minecraft:barrel[facing=up,open=false]")
p.put(1, 1, 0, "pirates_n_ships:rope_coil[facing=north,layers=2]")

p.connector(C, 0, 0, "shore_in", "north", "minecraft:stone_bricks")
p.emit("a round stone lighthouse: a battered plinth, a tapering shaft, an iron-railed gallery, a glazed lantern room",
       ["Faces north: the door and the shore_in connector are on the -z side (as the timber beacon).",
        "Inside the lamplighter stands at [3, 1, 2]; the ladder climbs x 3, z 4 to a hatch in the gallery at row 15."])
