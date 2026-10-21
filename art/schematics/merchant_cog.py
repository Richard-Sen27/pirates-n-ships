"""Generates the merchant cog BuildSpec (SHIP4b; bow toward -Z) and prints it as JSON.

A beamy, high-sided round hull for the merchants' convoys and the shipwright's list, 11 wide and 26 long over all
(hull 22, a short bowsprit 3, the name boards one more), dark oak and spruce like the sloop and the brig. Decks from the
keel up: the keel (y 0) with ballast stones beside it, the bottom (y 1, ballast inside its planking), the hold (y 2..5,
four rows: two deeper than the sloop's, in two watertight compartments either side of a bulkhead at z 14), the main
deck (y 6) under a high bulwark (y 7), a forecastle one row up forward (floor y 7, the capstan), and aft the
sterncastle: the cabin on the main deck (y 7..8) under the castle deck (floor y 9, rails y 10) with the helm.

One mast amidships (z 12) with one large square sail between two yards (both 11 long, y 11 and 19 since SHIP5, one
block forward of the mast: the yard rule, PND3/TPL3) and a small jib to the bowsprit; a crow's nest on the masthead with ratline nets
from railing latches on the castle's side rails to mast hoops under the nest (SHIP3's way: the nets are strung when
the template is placed, from the ``nets`` list of its definition, see ``NETS``). No guns: merchants carry armed sailors.
The hold is stowed with empty cargo crates and barrels, which a materialised convoy fills (WS3b). SHIP3's detail set:
the railing family on the castles, ship's lanterns, the bell, rope coils, mooring rings, hatches, the cabin's
hammocks, chart table, pantry and sea chest, a water barrel, stern windows, name boards, the lion figurehead and the
flag on an ensign staff on the taffrail. Design, mass, trim and speed: art/README.md "The merchant cog (SHIP4b)".
"""
import json

CX = 5          # centre line
W = 11          # beam
OFF = 3         # z offset of the hull (room for the bowsprit)
L = 22          # hull length
STERN = OFF + L - 1          # 24, the transom

# half-width of the hull from the bilge up, by hull z (0 = stem): a bluff, full bow and a broad stern
HW = [1, 2, 3, 4, 4] + [5] * 15 + [4, 3]
assert len(HW) == L

KEEL, BOTTOM = 0, 1
HOLD = (2, 3, 4, 5)          # hold rows (the sloop's two plus two)
DECK = 6                     # main deck
BULWARK = 7                  # the bulwark row; the forecastle floor
FORE_END = 8                 # last z of the forecastle
CASTLE = 17                  # first z of the sterncastle (its front wall)
CASTLE_FLOOR = 9             # the castle deck, over the cabin (y 7..8)
BULKHEAD = 14                # the watertight bulkhead: fore hold z 4..13, aft hold z 15..23
WATERLINE = 4                # the template row at the surface (ShipTemplates.MERCHANT_COG_WATERLINE)

# the round underwater body: per row the half-width reduction and the hull z range (the rocker)
BODY = {KEEL: (3, 2, 19), BOTTOM: (2, 1, 20), 2: (1, 0, 21)}

MZ = 12                      # the mast
YZ = MZ - 1                  # the yards' column (one block forward of the mast)
MAST_TOP = 21
# SHIP5: the upper yard two rows higher (8 over the lower, the most F5a allows) and the full beam like the lower:
# 11 x 8 = 88 blocks² (SHIP4b's 10 x 6 = 60)
LOWER_YARD, UPPER_YARD = 11, 19
NEST = (CX, MAST_TOP + 1, MZ)
HOOPS = [(CX - 1, MAST_TOP, MZ, "west"), (CX + 1, MAST_TOP, MZ, "east")]
LATCH_ZS = (18, 20, 22)      # two apart: a strand leaves its latch's cell through the north face (SHIP2)
LATCH_Y = CASTLE_FLOOR + 2   # over the castle's side rails (y 10)
HELM = (CX, CASTLE_FLOOR + 1, 21)
ENSIGN = [(CX, CASTLE_FLOOR + 2, STERN), (CX, CASTLE_FLOOR + 3, STERN)]

blocks = {}


def put(x, y, z, b):
    blocks[(x, y, z)] = b


def fit(x, y, z, b):
    """Puts a fitting into a free cell (never over the hull or another fitting)."""
    assert (x, y, z) not in blocks, ((x, y, z), b, blocks[(x, y, z)])
    blocks[(x, y, z)] = b


def hw(zs, y):
    z = zs - OFF
    if not 0 <= z < L:
        return -1
    if y in BODY:
        red, z0, z1 = BODY[y]
        if not z0 <= z <= z1:
            return -1
        w = HW[z] - red
        return w if w >= 0 else -1
    return HW[z]


def inside(x, y, zs):
    w = hw(zs, y)
    return w >= 0 and abs(x - CX) <= w


def edge(x, y, zs):
    return inside(x, y, zs) and any(
        not inside(x + dx, y, zs + dz) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))


def side_block(y):
    """Dark oak below the waterline, the wale at it, dark oak again, the spruce stripe at the deck, the bulwark."""
    return {WATERLINE: "wale", DECK: "band", BULWARK: "top"}.get(y, "lower")


# ---------------------------------------------------------------- hull

for zs in range(OFF, STERN + 1):
    for y in range(KEEL, BULWARK + 1):
        for x in range(W):
            if not inside(x, y, zs):
                continue
            if y == KEEL:
                put(x, y, zs, "keel" if x == CX else "ballast")
            elif y == BOTTOM or edge(x, y, zs):
                put(x, y, zs, side_block(y))
            elif y == DECK:
                put(x, y, zs, "deck")
            elif y in HOLD and zs == BULKHEAD:
                put(x, y, zs, "bulkhead")
            elif y == BULWARK and zs <= FORE_END:
                put(x, y, zs, "deck")

# a bottom plank under every hollow hold cell whose cell below is outside the hull (SH1b): the entry's and run's steps
for y in HOLD:
    for zs in range(OFF, STERN + 1):
        for x in range(W):
            if inside(x, y, zs) and (x, y, zs) not in blocks and not inside(x, y - 1, zs):
                put(x, y - 1, zs, side_block(y - 1))

# ballast stones in the bottom inside its outer planking (with the stones beside the keel log): a low, even centre of
# mass, so she floats upright with her hold rows under water (the figures in art/README.md)
for zs in range(OFF, STERN + 1):
    for x in range(W):
        if inside(x, BOTTOM, zs) and not edge(x, BOTTOM, zs):
            put(x, BOTTOM, zs, "ballast")

# the stem: the foremost cell of every row on the centre line is a log standing up
for y in range(BOTTOM, BULWARK + 1):
    zs = next(z for z in range(OFF, STERN + 1) if inside(CX, y, z))
    put(CX, y, zs, "stem")

# ---------------------------------------------------------------- the sterncastle: cabin and castle deck

for zs in range(CASTLE, STERN + 1):
    for x in range(W):
        if not inside(x, BULWARK, zs):
            continue
        if edge(x, BULWARK, zs) or zs == CASTLE:
            put(x, 8, zs, "top")
            if zs == CASTLE:
                put(x, BULWARK, zs, "top")
        put(x, CASTLE_FLOOR, zs, "top" if edge(x, BULWARK, zs) else "deck")

# cabin door, stern windows, side lights
put(CX, 7, CASTLE, "door_lower")
put(CX, 8, CASTLE, "door_upper")
for x in (3, 5, 7):
    put(x, 8, STERN, "stern_window")
for x in (0, W - 1):
    put(x, 8, 20, "pane")

# stairs up to the castle deck on both sides, one block in from the bulwark (three rows: the deck y 6 to the castle 9)
STAIR_XS = (1, W - 2)
for x in STAIR_XS:
    fit(x, 7, CASTLE - 3, "stair")
    fit(x, 7, CASTLE - 2, "top")
    fit(x, 8, CASTLE - 2, "stair")
    fit(x, 7, CASTLE - 1, "top")
    fit(x, 8, CASTLE - 1, "top")
    fit(x, 9, CASTLE - 1, "stair")

# step up to the forecastle
fit(CX, BULWARK, FORE_END + 1, "stair_fwd")

# ---------------------------------------------------------------- bow, mast, rig

# the bowsprit, its heel on the stem head, and the lion under it
for zs in range(0, OFF + 1):
    put(CX, 8, zs, "sprit")
fit(CX, 7, OFF - 1, "figure")

for y in range(BOTTOM, MAST_TOP + 1):
    put(CX, y, MZ, "mast")
for x in range(W):
    put(x, LOWER_YARD, YZ, "yard")
for x in range(W):
    put(x, UPPER_YARD, YZ, "yard")

# the jib (TPL3): head cleat right above the upper yard, clew cleat right below the lower one, both on the mast's fore
# face in the yards' column; the tack on the bowsprit one block in from its tip. SHIP5: the template rigs the stay on
# placement (STAYS; the cleats stood bare before, so the cog never showed her jib), its head two rows higher with the
# upper yard: 0.5 x 10 x 10 = 50 blocks² (40 before).
JIB_HEAD = (CX, UPPER_YARD + 1, YZ)
JIB_CLEW = (CX, LOWER_YARD - 1, YZ)
JIB_TACK = (CX, 9, 1)
fit(*JIB_HEAD, "cleat_mast")
fit(*JIB_CLEW, "cleat_mast")
fit(*JIB_TACK, "cleat_floor")
# the stays the template rigs on placement (head, tack): ShipTemplates.MERCHANT_COG_STAYS
STAYS = [(JIB_HEAD, JIB_TACK)]

# ---------------------------------------------------------------- hatches, stations, gear

# a hatch and a ladder into each hold room: the fore one on the mast's fore face, the aft one on the bulkhead
put(CX, DECK, YZ, "hatch")
for y in HOLD:
    fit(CX, y, YZ, "ladder_n")
put(CX, DECK, BULKHEAD + 1, "hatch")
for y in HOLD:
    fit(CX, y, BULKHEAD + 1, "ladder_s")
# a cargo hatch (grating) over the fore hold, forward of the ladder's
put(CX, DECK, 9, "hatch")

fit(CX, BULWARK, MZ + 1, "winch")
fit(CX, 8, 6, "capstan")
fit(*HELM, "helm")
# bilge pumps over each hold room (pump_reach 4 from the deck row down into the hold)
fit(1, BULWARK, 10, "pump")
fit(W - 3, BULWARK, 16, "pump")
# the ship's bell on the mast's fore face over the hatch, above a climber's head and below the jib's clew cleat
fit(CX, 9, YZ, "bell_n")
# rope coils on the forecastle either side of the capstan
for x in (3, 7):
    fit(x, 8, 6, "coil")
# mooring rings on the bulwark's cap, both sides of the waist
for x in (0, W - 1):
    fit(x, 8, 15, "mooring_ring")

# the cabin: two hammocks fore and aft between a crate and the transom, the chart table, the sea chest and the pantry
# across its after end (the lane x 5 from the door to the chest free), a water barrel and a barrel by the front wall,
# a ship's lantern on each side wall
for x in (2, W - 3):
    fit(x, 7, 21, "crate")
    fit(x, 7, 22, "ham_foot_s")
    fit(x, 7, 23, "ham_head_s")
fit(4, 7, 23, "chart_table")
fit(CX, 7, 23, "chest")
fit(6, 7, 23, "pantry")
fit(1, 7, 18, "water")
fit(W - 2, 7, 18, "barrel")
fit(1, 8, 19, "lantern_e")
fit(W - 2, 8, 19, "lantern_w")

# the hold: rows of cargo crates (two high) and barrels along both sides of each room, the centre lane (x 4..6) and the
# ladders free; a ship's lantern on the bulkhead's faces over the lane (the hold's top row)
CARGO_ROWS = {"fore": (8, 9, 10), "aft": (17, 18, 19, 20, 21)}
for zs in CARGO_ROWS["fore"] + CARGO_ROWS["aft"]:
    for x in (2, W - 3):
        fit(x, 2, zs, "crate")
        fit(x, 3, zs, "crate")
    for x in (3, W - 4):
        fit(x, 2, zs, "barrel")
fit(4, 5, BULKHEAD - 1, "lantern_n")
fit(6, 5, BULKHEAD + 1, "lantern_s")

# name boards on the transom under the stern windows
for x in (4, 5, 6):
    fit(x, DECK, STERN + 1, "plate_%d" % x)

# ---------------------------------------------------------------- the railing family

def _on_forecastle(x, zs):
    return inside(x, BULWARK, zs) and zs <= FORE_END


def _on_castle(x, zs):
    return inside(x, BULWARK, zs) and zs >= CASTLE


def railing_cells():
    """(x, y, z) -> edges: the forecastle's rail (y 8, open aft) and the castle's (y 10, its front gapped at the stairs)."""
    out = {}
    for zs in range(OFF, FORE_END + 1):
        for x in range(W):
            if not edge(x, BULWARK, zs):
                continue
            dirs = [n for n, dx, dz in (("north", 0, -1), ("east", 1, 0), ("south", 0, 1), ("west", -1, 0))
                    if not _on_forecastle(x + dx, zs + dz) and zs + dz <= FORE_END]
            if dirs:
                out[(x, 8, zs)] = dirs
    for zs in range(CASTLE, STERN + 1):
        for x in range(W):
            if not _on_castle(x, zs):
                continue
            dirs = [n for n, dx, dz in (("north", 0, -1), ("east", 1, 0), ("south", 0, 1), ("west", -1, 0))
                    if not _on_castle(x + dx, zs + dz)]
            if dirs:
                out[(x, CASTLE_FLOOR + 1, zs)] = dirs
    for x in STAIR_XS:
        out.pop((x, CASTLE_FLOOR + 1, CASTLE))
    out.pop((CX, 8, OFF))    # the bowsprit's heel
    return out


RAILS = railing_cells()
POST_PROP = {"north": "post_nw", "east": "post_ne", "south": "post_se", "west": "post_sw"}
CCW = {"north": "west", "west": "south", "south": "east", "east": "north"}
STEP = {"north": (0, -1), "east": (1, 0), "south": (0, 1), "west": (-1, 0)}


def posts(cell):
    """RailingRules.posts: a post where two edges meet, or where an edge's run does not go on into the neighbour."""
    dirs = RAILS[cell]
    x, y, z = cell
    out = set()
    for key in ("north", "east", "south", "west"):
        other = CCW[key]
        a, b = key in dirs, other in dirs
        if a and b:
            out.add(key)
        elif a or b:
            dx, dz = STEP[other if a else key]
            edge_dir = key if a else other
            if edge_dir not in RAILS.get((x + dx, y, z + dz), []):
                out.add(key)
    return out


RAIL_KEYS = {}
for cell in sorted(RAILS):
    p = posts(cell)
    props = ["%s=%s" % (d, str(d in RAILS[cell]).lower()) for d in ("east", "north", "south", "west")]
    props += ["%s=%s" % (POST_PROP[k], str(k in p).lower()) for k in ("east", "north", "south", "west")]
    props.append("waterlogged=false")
    state = "pirates_n_ships:dark_oak_railing[" + ",".join(sorted(props)) + "]"
    fit(*cell, RAIL_KEYS.setdefault(state, "rail_%d" % len(RAIL_KEYS)))

# ship's lanterns standing on the rails' end posts (RAIL3): the forecastle's after corners and the taffrail's quarters
for cell in ((0, 8, FORE_END), (W - 1, 8, FORE_END), (2, CASTLE_FLOOR + 1, STERN), (W - 3, CASTLE_FLOOR + 1, STERN)):
    assert posts(cell), ("a lantern on a rail without a post", cell)
    fit(cell[0], cell[1] + 1, cell[2], "lantern_floor")

# ---------------------------------------------------------------- the lookout: nest, nets, ensign

nx, ny, nz = NEST
assert blocks.get((nx, ny - 1, nz)) == "mast"
fit(*NEST, "nest")
for x, y, z, facing in HOOPS:
    assert blocks.get((CX, y, z)) == "mast"
    fit(x, y, z, "hoop_" + facing[0])


def latches():
    return [(0, LATCH_Y, zs, "west") for zs in LATCH_ZS] + [(W - 1, LATCH_Y, zs, "east") for zs in LATCH_ZS]


for x, y, z, facing in latches():
    assert facing in RAILS[(x, y - 1, z)], ("the latch's railing has no %s edge" % facing, (x, y - 1, z))
    fit(x, y, z, "latch_" + facing[0])

# every latch on a side to that side's hoop: a fan of three strands each (RL4/RL5), ShipTemplates.MERCHANT_COG_NETS
NETS = [((x, y, z), next((hx, hy, hz) for hx, hy, hz, f in HOOPS if f == side)) for x, y, z, side in latches()]

assert blocks.get((ENSIGN[0][0], ENSIGN[0][1] - 1, ENSIGN[0][2])).startswith("rail_")
fit(*ENSIGN[0], "ensign_bottom")
fit(*ENSIGN[1], "ensign_top")

palette = {
    "lower": "minecraft:dark_oak_planks",
    "wale": "minecraft:stripped_dark_oak_log[axis=z]",
    "band": "minecraft:spruce_planks",
    "top": "minecraft:dark_oak_planks",
    "keel": "minecraft:stripped_dark_oak_log[axis=z]",
    "stem": "minecraft:stripped_dark_oak_log[axis=y]",
    "ballast": "minecraft:cobbled_deepslate",
    "deck": "minecraft:spruce_planks",
    "bulkhead": "minecraft:dark_oak_planks",
    "pane": "minecraft:glass_pane",
    "door_lower": "minecraft:spruce_door[facing=north,half=lower,hinge=left,open=false]",
    "door_upper": "minecraft:spruce_door[facing=north,half=upper,hinge=left,open=false]",
    "stair": "minecraft:spruce_stairs[facing=south,half=bottom]",
    "stair_fwd": "minecraft:spruce_stairs[facing=north,half=bottom]",
    "sprit": "minecraft:spruce_log[axis=z]",
    "mast": "minecraft:spruce_log[axis=y]",
    "hatch": "minecraft:spruce_trapdoor[facing=north,half=top,open=false]",
    "ladder_n": "minecraft:ladder[facing=north]",
    "ladder_s": "minecraft:ladder[facing=south]",
    "yard": "pirates_n_ships:yard[axis=x]",
    "cleat_mast": "pirates_n_ships:cleat[face=wall,facing=north]",
    "cleat_floor": "pirates_n_ships:cleat[face=floor,facing=north]",
    "figure": "pirates_n_ships:figurehead_lion[facing=north]",
    "winch": "pirates_n_ships:sail_winch[facing=south]",
    "capstan": "pirates_n_ships:capstan",
    "pump": "pirates_n_ships:bilge_pump[facing=west]",
    "barrel": "pirates_n_ships:cargo_barrel",
    "crate": "pirates_n_ships:cargo_crate",
    "water": "pirates_n_ships:water_barrel[fill=4]",
    "helm": "pirates_n_ships:helm[facing=south]",
    "chest": "pirates_n_ships:sea_chest[facing=north]",
    "chart_table": "pirates_n_ships:chart_table[facing=north]",
    "pantry": "pirates_n_ships:pantry[facing=north]",
    "plate_4": "pirates_n_ships:dark_oak_nameplate[facing=south,left=false,right=true]",
    "plate_5": "pirates_n_ships:dark_oak_nameplate[facing=south,left=true,right=true]",
    "plate_6": "pirates_n_ships:dark_oak_nameplate[facing=south,left=true,right=false]",
    "stern_window": "pirates_n_ships:stern_window[facing=south,shutters=false]",
    "bell_n": "pirates_n_ships:ships_bell[face=wall,facing=north]",
    "coil": "pirates_n_ships:rope_coil[facing=north,layers=2,waterlogged=false]",
    "mooring_ring": "pirates_n_ships:mooring_ring[face=floor,facing=north,waterlogged=false]",
    "ham_foot_s": "pirates_n_ships:hammock[facing=south,part=foot,waterlogged=false]",
    "ham_head_s": "pirates_n_ships:hammock[facing=south,part=head,waterlogged=false]",
    "lantern_e": "pirates_n_ships:ship_lantern[face=wall,facing=east]",
    "lantern_w": "pirates_n_ships:ship_lantern[face=wall,facing=west]",
    "lantern_n": "pirates_n_ships:ship_lantern[face=wall,facing=north]",
    "lantern_s": "pirates_n_ships:ship_lantern[face=wall,facing=south]",
    "lantern_floor": "pirates_n_ships:ship_lantern[face=floor,facing=north]",
    "nest": "pirates_n_ships:crows_nest",
    "ensign_bottom": "pirates_n_ships:flagpole[facing=north,flag=none,part=bottom]",
    "ensign_top": "pirates_n_ships:flagpole[facing=north,flag=none,part=top]",
    "hoop_w": "pirates_n_ships:mast_hoop[facing=west,waterlogged=false]",
    "hoop_e": "pirates_n_ships:mast_hoop[facing=east,waterlogged=false]",
    "latch_w": "pirates_n_ships:railing_latch[facing=west,waterlogged=false]",
    "latch_e": "pirates_n_ships:railing_latch[facing=east,waterlogged=false]",
    **{key: state for state, key in RAIL_KEYS.items()},
}


def spec(cells, pal, spec_id, name, style, notes):
    """The BuildSpec of ``cells``: runs along x merged into box operations, the palette keys in use only."""
    ops = []
    for (y, zs) in sorted({(y, z) for (_, y, z) in cells}):
        xs = sorted(x for (x, yy, z) in cells if yy == y and z == zs)
        start = prev = xs[0]
        for x in xs[1:] + [None]:
            if x is not None and x == prev + 1 and cells[(x, y, zs)] == cells[(start, y, zs)]:
                prev = x
                continue
            ops.append({"type": "box", "from": [start, y, zs], "to": [prev, y, zs], "block": cells[(start, y, zs)]})
            if x is not None:
                start = prev = x
    used = set(cells.values())
    assert used <= set(pal), sorted(used - set(pal))
    return {
        "id": spec_id,
        "name": name,
        "minecraftVersion": "1.21.1",
        "size": {"x": W, "y": NEST[1] + 1, "z": STERN + 2},
        "palette": {k: v for k, v in pal.items() if k in used},
        "operations": ops,
        "metadata": {"style": style, "notes": notes},
    }


NOTES = ["Bow toward -Z. Helm on the castle deck at [5, 10, 21], facing south.",
         "Decks: ballast stones at y=0..1, hold y=2..5 (bulkhead at z=14: fore hold, aft hold), main deck y=6 under a "
         "high bulwark (y=7), forecastle floor y=7 forward of z=9, cabin y=7..8 aft of z=17 under the castle deck y=9.",
         "Mast z=12 (top y=21), yards at z=11, y=11 and y=19 (both 11 long).",
         "Jib: the template rigs a rope from the head cleat [5, 20, 11] to the bowsprit cleat [5, 9, 1]; clew cleat "
         "[5, 10, 11].",
         "Cargo: crates two high and barrels along both sides of each hold room (empty; convoys fill them).",
         "Crow's nest on the masthead at [5, 22, 12]; mast hoops at [4|6, 21, 12]; railing latches at "
         "[0|10, 11, 18|20|22] on the castle rails: the template strings a net from every latch to its side's hoop "
         "when it is placed. The flag on an ensign staff on the taffrail at [5, 11..12, 24]."]

if __name__ == "__main__":
    print(json.dumps(spec(blocks, palette, "pns_merchant_cog", "Merchant Cog",
                          "single-mast merchant cog with a deep hold, forecastle and sterncastle, a crow's nest", NOTES)))
