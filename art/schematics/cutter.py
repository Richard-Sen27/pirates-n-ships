"""Generates the cutter BuildSpec (SHIP4a; bow toward -Z) and prints it as JSON.

A cutter: a small, fast single-masted ship, 7 wide and 23 long over all (hull 17, bowsprit 3, the name boards one
more; SHIP5: a two-block boomkin over the transom), dark oak and spruce like the sloop. One mast stepped well forward (z 8) carries a boomed fore-and-aft mainsail
abaft it (SAIL5: the head cleat high on the mast's after face, the boom on the same face over the quarterdeck's heads,
the tack cleat on a post at the taffrail) and a jib forward of it (head and clew cleats on the mast's fore face, the
tack on the bowsprit) and, since SHIP5, a staysail inside the jib on the mast's port face; a crow's nest on the masthead with mast hoops under it and, on each side, a fan of three ratline
nets from railing latches on the quarterdeck's side rail (SHIP3's way; the nets and the two sails' stays are named by
the ship template definition and rigged when the template is placed: ``NETS``, ``STAYS``). Decks from the keel up: the
keel (y 0), the bottom (y 1), the hold (y 2..3), the main deck (y 4) with a one-block bulwark (y 5), and aft a small
cabin (y 5..6) under a short quarterdeck (floor y 7, railings y 8) with the helm. SHIP3's detail set: ship's lanterns,
the ship's bell, rope coils, hammocks, a chart table, name boards, a lion figurehead, mooring rings, the railing family,
a pantry and water barrels, the flag on an ensign staff on the taffrail.

``cutter_cells(armed)`` builds both variants: run on its own this file prints the orderable cutter (``cutter``);
``navy_cutter_armed.py`` and ``pirate_cutter_armed.py`` print the armed one, which adds one carriage cannon a side in the
waist behind an open bulwark port, a shot locker in the hold within the gun crews' supply range, and two swivel guns
on the taffrail's quarters (where the plain cutter carries two ship's lanterns). The design and the trim figures are
written down in art/README.md, "The cutter (SHIP4a)".
"""
import json

CX = 3          # centre line
W = 7           # beam
OFF = 3         # z offset of the hull (room for the bowsprit)
L = 17          # hull length
STERN = OFF + L - 1          # 19, the transom

# half-width of the hull at the waterline and above, by hull z (0 = stem): a beamy little hull with a square transom
HW = [0, 1, 2, 2] + [3] * 12 + [2]
assert len(HW) == L
# lower layers: half-width reduction and hull z range (rocker). SHIP4a's first try (the sloop's {1: (2, ...), 2: (1, ...)})
# floated her with four rows under water and the main deck at the surface: the bottom is now one block fuller each side
# (the bilge as wide as the sides from the hold up), for displacement low down and a stiffer hull
LOWER = {1: (1, 2, 14), 2: (0, 2, 15)}

DECK = 4                     # main deck
CABIN = 14                   # first z of the cabin / quarterdeck
QD_FLOOR = 7                 # quarterdeck floor (the cabin y 5..6 under it)
MZ = 8                       # the mast, stepped well forward
MAST_TOP = 20
NEST = (CX, MAST_TOP + 1, MZ)

# the mainsail (SAIL5): head on the mast's after face, the boom on the same face at y 10 (over the heads of the crew on
# the quarterdeck), the tack cleat aft. SHIP5: the head on the masthead block, the tack on the end of a two-block
# boomkin over the transom (from a two-block post in the middle of the taffrail), level with the boom: 0.5 x 10 x 12 =
# 60 blocks² (SHIP4a's 45, the tack on a one-block post on the taffrail)
MAIN_HEAD = (CX, MAST_TOP, MZ + 1)
BOOM = (CX, 10, MZ + 1)
TACK_POST = [(CX, 8, STERN), (CX, 9, STERN)]
BOOMKIN = [(CX, 9, STERN + 1), (CX, 9, STERN + 2)]
MAIN_TACK = (CX, 10, STERN + 2)
# the jib: head and clew on the mast's fore face, the tack on the bowsprit. SHIP5: the head on the masthead block, the
# tack on the bowsprit's tip: 0.5 x 13 x 7 = 45.5 blocks² (SHIP4a's 36)
JIB_HEAD = (CX, MAST_TOP, MZ - 1)
JIB_CLEW = (CX, 7, MZ - 1)
JIB_TACK = (CX, 7, 0)
# SHIP5: the staysail inside the jib. Its head and clew stand on the mast's port face: the jib's column on the fore face
# holds one sail only (a cleat between the jib's head and clew would be the jib's clew). The tack is on a post on the
# bow's port bulwark, so the staysail lies one block to port of the jib's plane and parallel to it; its head two below
# the masthead, out of the port net's cells under the hoop: 0.5 x 11 x 4 = 22 blocks²
STAY_HEAD = (CX - 1, MAST_TOP - 2, MZ)
STAY_CLEW = (CX - 1, 7, MZ)
STAY_POST = (CX - 1, 6, OFF + 1)
STAY_TACK = (CX - 1, 7, OFF + 1)
# the stays the template rigs on placement (the head first): the mainsail, the jib and the staysail
STAYS = [(MAIN_HEAD, MAIN_TACK), (JIB_HEAD, JIB_TACK), (STAY_HEAD, STAY_TACK)]

# armed: one carriage cannon a side in the waist, a shot locker in the hold under the deck's middle, two swivels aft
GUN_Z = 10
LOCKER = (CX, 3, GUN_Z)
SWIVELS = [(1, QD_FLOOR + 2, STERN), (W - 2, QD_FLOOR + 2, STERN)]

# ratline nets: latches on the quarterdeck's side rails (two apart: a strand leaves its latch's cell toward the bow, the
# cell there must be free), hoops on the mast's top block under the nest
LATCH_ZS = (14, 16, 18)
LATCH_Y = QD_FLOOR + 2
HOOPS = [(CX - 1, MAST_TOP, MZ, "west"), (CX + 1, MAST_TOP, MZ, "east")]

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
    if y in LOWER:
        red, z0, z1 = LOWER[y]
        if not z0 <= z <= z1:
            return -1
        return HW[z] - red
    return HW[z]


def inside(x, y, zs):
    w = hw(zs, y)
    return w >= 0 and abs(x - CX) <= w


def edge(x, y, zs):
    return inside(x, y, zs) and any(
        not inside(x + dx, y, zs + dz) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))


def side_block(y):
    return {1: "lower", 2: "lower", 3: "wale", 4: "band"}.get(y, "top")


# keel
for zs in range(OFF + 4, OFF + 14):
    put(CX, 0, zs, "keel")

# hull layers 1..4: shell, hollow hold (y 2..3), deck at 4
for y in range(1, DECK + 1):
    for zs in range(OFF, STERN + 1):
        for x in range(W):
            if not inside(x, y, zs):
                continue
            if y == 1 or edge(x, y, zs):
                put(x, y, zs, side_block(y))
            elif y == DECK:
                put(x, y, zs, "deck")

# close the bottom under every hollow hold cell (SH1b), from the top hold row down (the fuller bottom ends a row short
# of the stem, so the foremost cell of the upper hold row needs a plank under it)
for y in (3, 2):
    for zs in range(OFF, STERN + 1):
        for x in range(W):
            if inside(x, y, zs) and (x, y, zs) not in blocks and (x, y - 1, zs) not in blocks and (
                    y == 2 or not inside(x, y - 1, zs)):
                put(x, y - 1, zs, side_block(y - 1))

# y 5: the bulwark all round (a cutter is flush-decked forward)
for zs in range(OFF, STERN + 1):
    for x in range(W):
        if inside(x, 5, zs) and edge(x, 5, zs):
            put(x, 5, zs, "top")
# stem head
put(CX, 6, OFF, "top")

# cabin (y 5..6) under the quarterdeck (floor y 7), its rails at y 8
for zs in range(CABIN, STERN + 1):
    for x in range(W):
        if not inside(x, 5, zs):
            continue
        if edge(x, 5, zs) or zs == CABIN:
            put(x, 6, zs, "top")
            if zs == CABIN:
                put(x, 5, zs, "top")
        put(x, QD_FLOOR, zs, "top" if edge(x, 5, zs) else "deck")
        if edge(x, 5, zs):
            put(x, QD_FLOOR + 1, zs, "rail")
# quarterdeck front: open rail
for x in range(W):
    if inside(x, 5, CABIN) and not edge(x, 5, CABIN):
        put(x, QD_FLOOR + 1, CABIN, "rail")

# cabin door and windows: side lights either side, three stern windows in the transom
put(CX, 5, CABIN, "door_lower")
put(CX, 6, CABIN, "door_upper")
for x in (0, W - 1):
    put(x, 6, 16, "pane")
for x in (2, 3, 4):
    put(x, 6, STERN, "stern_window")

# stairs up to the quarterdeck on both sides: three open treads (no risers under them, a ship's ladder of stairs)
for x in (1, W - 2):
    put(x, 5, CABIN - 3, "stair")
    put(x, 6, CABIN - 2, "stair")
    put(x, 7, CABIN - 1, "stair")
    blocks.pop((x, QD_FLOOR + 1, CABIN), None)   # the gap in the front rail over the landing

# bowsprit and figurehead
for zs in range(0, OFF):
    put(CX, 6, zs, "sprit")
fit(CX, 4, OFF - 1, "figure")

# the mast from the bottom to the masthead, the crow's nest on it
for y in range(1, MAST_TOP + 1):
    put(CX, y, MZ, "mast")
fit(*NEST, "nest")

# the mainsail: head cleat, boom, the tack on the boomkin, which stands on a stripped log post in the middle of the
# taffrail
fit(*MAIN_HEAD, "cleat_aft")
fit(*BOOM, "boom")
assert blocks.get(TACK_POST[0]) == "rail", TACK_POST
put(*TACK_POST[0], "post")
fit(*TACK_POST[1], "post")
for cell in BOOMKIN:
    fit(*cell, "boomkin")
fit(*MAIN_TACK, "cleat_floor")
# the jib
fit(*JIB_HEAD, "cleat_mast")
fit(*JIB_CLEW, "cleat_mast")
fit(*JIB_TACK, "cleat_floor")
# the staysail
assert blocks.get((STAY_POST[0], STAY_POST[1] - 1, STAY_POST[2])) == "top", "the staysail's post stands on the bulwark"
fit(*STAY_HEAD, "cleat_port")
fit(*STAY_CLEW, "cleat_port")
fit(*STAY_POST, "post")
fit(*STAY_TACK, "cleat_floor")

# hatch with a ladder down the mast into the hold, forward of the mast
put(CX, DECK, MZ - 1, "hatch")
fit(CX, 3, MZ - 1, "ladder")
fit(CX, 2, MZ - 1, "ladder")
# a cargo hatch (grating) over the hold abaft the waist
assert blocks[(CX, DECK, 12)] == "deck"
put(CX, DECK, 12, "hatch")

# stations: the capstan forward (its hand stands north of it), the sail winch abaft the mast (its hand stands east of
# it), the bilge pump against the cabin front (its hand north of it), the helm on the quarterdeck
fit(CX, 5, 6, "capstan")
fit(CX, 5, MZ + 1, "winch")
fit(4, 5, CABIN - 1, "pump")
fit(2, 5, CABIN - 1, "water")
fit(CX, QD_FLOOR + 1, 16, "helm")

# ---------------------------------------------------------------- the detail set (SHIP3's)
# the ship's bell on the mast's after face over the winch, under the boom
fit(CX, 7, MZ + 1, "bell_s")
# rope coils forward either side of the hatch
for x in (1, W - 2):
    fit(x, 5, MZ - 1, "coil")
# mooring rings on the bulwark's cap in the waist, both sides, and on the stem head for the bow line
for x in (0, W - 1):
    fit(x, 6, 12, "mooring_ring")
fit(CX, 7, OFF, "mooring_ring")
# ship's lanterns on the cabin front over the water barrel and the pump
for x in (2, 4):
    fit(x, 6, CABIN - 1, "lantern_n")
# the cabin: two hammocks fore and aft between a crate and the transom, the chart table and the pantry either side of
# the sea chest (the lane x 3 from the door to the chest stays free), a ship's lantern on each side wall
for x in (1, W - 2):
    fit(x, 5, 16, "crate")
    fit(x, 5, 17, "ham_foot_s")
    fit(x, 5, 18, "ham_head_s")
fit(2, 5, 18, "chart_table")
fit(CX, 5, 18, "chest")
fit(4, 5, 18, "pantry")
fit(1, 6, 15, "lantern_e")
fit(W - 2, 6, 15, "lantern_w")
# the hold: cargo and a water barrel (no lanterns: the block budget of 250 doubloons, ShipOrderMath.CUTTER_BLOCKS)
for x, zs, b in ((2, 14, "crate"), (4, 14, "crate"), (2, 15, "barrel"), (4, 15, "barrel"), (2, 16, "water"),
                 (4, 16, "barrel")):
    fit(x, 2, zs, b)
# name boards on the transom
for x, key in ((2, "plate_l"), (3, "plate_m"), (4, "plate_r")):
    fit(x, DECK, STERN + 1, key)

# ---------------------------------------------------------------- the railing family for the quarterdeck's rails
# dark oak railings railed on the edges that face off the quarterdeck, posts where a run ends or turns
# (RailingRules.posts, as starter_sloop.py computes them)


def _on_quarterdeck(x, zs):
    return inside(x, 5, zs) and zs >= CABIN


def _rail_dirs(x, zs):
    out = []
    for name, dx, dz in (("north", 0, -1), ("east", 1, 0), ("south", 0, 1), ("west", -1, 0)):
        if not _on_quarterdeck(x + dx, zs + dz):
            out.append(name)
    return out


RAILS = {cell: _rail_dirs(cell[0], cell[2]) for cell, key in blocks.items() if key == "rail"}
POST_PROP = {"north": "post_nw", "east": "post_ne", "south": "post_se", "west": "post_sw"}
CCW = {"north": "west", "west": "south", "south": "east", "east": "north"}
STEP = {"north": (0, -1), "east": (1, 0), "south": (0, 1), "west": (-1, 0)}


def _posts(cell):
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
    assert RAILS[cell], cell
    p = _posts(cell)
    props = ["%s=%s" % (d, str(d in RAILS[cell]).lower()) for d in ("east", "north", "south", "west")]
    props += ["%s=%s" % (POST_PROP[k], str(k in p).lower()) for k in ("east", "north", "south", "west")]
    props.append("waterlogged=false")
    state = "pirates_n_ships:dark_oak_railing[" + ",".join(sorted(props)) + "]"
    blocks[cell] = RAIL_KEYS.setdefault(state, "rail_%d" % len(RAIL_KEYS))

# ship's lanterns on the taffrail's corner posts (RAIL3: a post carries one), the flag on a two-block ensign staff on
# the taffrail beside the tack post
for x in (1, W - 2):
    assert _posts((x, QD_FLOOR + 1, STERN)), ("a lantern on a rail without a post", x)
    fit(x, QD_FLOOR + 2, STERN, "lantern_floor")
ENSIGN = [(2, QD_FLOOR + 2, STERN), (2, QD_FLOOR + 3, STERN)]
assert blocks[(2, QD_FLOOR + 1, STERN)].startswith("rail_")
fit(*ENSIGN[0], "ensign_bottom")
fit(*ENSIGN[1], "ensign_top")

# mast hoops on the mast's top block under the nest, railing latches on the quarterdeck's side rails
for x, y, z, facing in HOOPS:
    assert blocks.get((CX, y, z)) == "mast"
    fit(x, y, z, "hoop_" + facing[0])


def latches():
    return [(0, LATCH_Y, zs, "west") for zs in LATCH_ZS] + [(W - 1, LATCH_Y, zs, "east") for zs in LATCH_ZS]


for x, y, z, facing in latches():
    assert facing in RAILS[(x, y - 1, z)], ("the latch's railing has no %s edge" % facing, (x, y - 1, z))
    fit(x, y, z, "latch_" + facing[0])

# the ratline nets: every latch on a side to that side's hoop (a fan of three strands each, RL4/RL5)
NETS = [((x, y, z), next((hx, hy, hz) for hx, hy, hz, f in HOOPS if f == side)) for x, y, z, side in latches()]

palette = {
    "lower": "minecraft:dark_oak_planks",
    "wale": "minecraft:stripped_dark_oak_log[axis=z]",
    "band": "minecraft:spruce_planks",
    "top": "minecraft:dark_oak_planks",
    "keel": "minecraft:stripped_dark_oak_log[axis=z]",
    "deck": "minecraft:spruce_planks",
    "post": "minecraft:stripped_dark_oak_log[axis=y]",
    "pane": "minecraft:glass_pane",
    "door_lower": "minecraft:spruce_door[facing=north,half=lower,hinge=left,open=false]",
    "door_upper": "minecraft:spruce_door[facing=north,half=upper,hinge=left,open=false]",
    "stair": "minecraft:spruce_stairs[facing=south,half=bottom]",
    "sprit": "minecraft:spruce_log[axis=z]",
    "mast": "minecraft:spruce_log[axis=y]",
    "hatch": "minecraft:spruce_trapdoor[facing=north,half=top,open=false]",
    "ladder": "minecraft:ladder[facing=north]",
    "cleat_mast": "pirates_n_ships:cleat[face=wall,facing=north]",
    "cleat_aft": "pirates_n_ships:cleat[face=wall,facing=south]",
    "cleat_floor": "pirates_n_ships:cleat[face=floor,facing=north]",
    "boom": "pirates_n_ships:boom[facing=south,sheet=4,waterlogged=false]",
    "cleat_port": "pirates_n_ships:cleat[face=wall,facing=west]",
    "boomkin": "minecraft:stripped_dark_oak_log[axis=z]",
    "figure": "pirates_n_ships:figurehead_lion[facing=north]",
    "winch": "pirates_n_ships:sail_winch[facing=south]",
    "capstan": "pirates_n_ships:capstan",
    "pump": "pirates_n_ships:bilge_pump[facing=west]",
    "barrel": "pirates_n_ships:cargo_barrel",
    "crate": "pirates_n_ships:cargo_crate",
    "water": "pirates_n_ships:water_barrel[fill=4]",
    "helm": "pirates_n_ships:helm[facing=south]",
    "chest": "pirates_n_ships:sea_chest[facing=north]",
    "nest": "pirates_n_ships:crows_nest",
    "plate_l": "pirates_n_ships:dark_oak_nameplate[facing=south,left=false,right=true]",
    "plate_m": "pirates_n_ships:dark_oak_nameplate[facing=south,left=true,right=true]",
    "plate_r": "pirates_n_ships:dark_oak_nameplate[facing=south,left=true,right=false]",
    "stern_window": "pirates_n_ships:stern_window[facing=south,shutters=false]",
    "bell_s": "pirates_n_ships:ships_bell[face=wall,facing=south]",
    "coil": "pirates_n_ships:rope_coil[facing=north,layers=2,waterlogged=false]",
    "mooring_ring": "pirates_n_ships:mooring_ring[face=floor,facing=north,waterlogged=false]",
    "ham_foot_s": "pirates_n_ships:hammock[facing=south,part=foot,waterlogged=false]",
    "ham_head_s": "pirates_n_ships:hammock[facing=south,part=head,waterlogged=false]",
    "chart_table": "pirates_n_ships:chart_table[facing=north]",
    "pantry": "pirates_n_ships:pantry[facing=north]",
    "lantern_e": "pirates_n_ships:ship_lantern[face=wall,facing=east]",
    "lantern_w": "pirates_n_ships:ship_lantern[face=wall,facing=west]",
    "lantern_n": "pirates_n_ships:ship_lantern[face=wall,facing=north]",
    "lantern_floor": "pirates_n_ships:ship_lantern[face=floor,facing=north]",
    "ensign_bottom": "pirates_n_ships:flagpole[facing=north,flag=none,part=bottom]",
    "ensign_top": "pirates_n_ships:flagpole[facing=north,flag=none,part=top]",
    "hoop_w": "pirates_n_ships:mast_hoop[facing=west,waterlogged=false]",
    "hoop_e": "pirates_n_ships:mast_hoop[facing=east,waterlogged=false]",
    "latch_w": "pirates_n_ships:railing_latch[facing=west,waterlogged=false]",
    "latch_e": "pirates_n_ships:railing_latch[facing=east,waterlogged=false]",
    **{key: state for state, key in RAIL_KEYS.items()},
}

ARMED_PALETTE = {
    "gun_w": "pirates_n_ships:cannon[facing=west,load=empty,part=front]",
    "gun_rear_w": "pirates_n_ships:cannon[facing=west,load=empty,part=rear]",
    "gun_e": "pirates_n_ships:cannon[facing=east,load=empty,part=front]",
    "gun_rear_e": "pirates_n_ships:cannon[facing=east,load=empty,part=rear]",
    "port_w_open": "pirates_n_ships:dark_oak_bulwark_port[facing=west,open=true,propped=false,waterlogged=false]",
    "port_e_open": "pirates_n_ships:dark_oak_bulwark_port[facing=east,open=true,propped=false,waterlogged=false]",
    "locker": "minecraft:barrel[facing=up,open=false]",
    "locker_stand": "minecraft:spruce_planks",
    "swivel": "pirates_n_ships:swivel_gun",
}


def armed(base):
    """``base`` with a gun a side behind an open bulwark port, the shot locker and the two swivels; nothing else.

    Each gun stands on the waist deck (y 5) facing outboard, its muzzle (the master) next to the bulwark and the
    carriage's rear one block inboard, the bulwark block in front of the muzzle an open bulwark port. Its crew stands on
    the first free side of the muzzle, north (z 9), which stays clear of the centre lane. The locker is a vanilla barrel
    on a plank stand in the hold under the deck's middle, within cannons.crew.supply_range (4) of both guns. The swivels
    take the taffrail corner posts from the plain cutter's lanterns.
    """
    out = dict(base)
    for x, side in ((0, "w"), (W - 1, "e")):
        step = 1 if x == 0 else -1
        assert out.get((x, 5, GUN_Z)) == "top", (x, GUN_Z)          # the waist bulwark
        for cell in ((x + step, 5, GUN_Z), (x + 2 * step, 5, GUN_Z), (x + step, 5, GUN_Z - 1)):
            assert cell not in out, cell                           # free deck, and the gun crew's place
        out[(x, 5, GUN_Z)] = "port_%s_open" % side
        out[(x + step, 5, GUN_Z)] = "gun_" + side
        out[(x + 2 * step, 5, GUN_Z)] = "gun_rear_" + side
    lx, ly, lz = LOCKER
    assert (lx, ly, lz) not in out and (lx, ly - 1, lz) not in out and out.get((lx, ly + 1, lz)) == "deck"
    out[(lx, ly, lz)] = "locker"
    out[(lx, ly - 1, lz)] = "locker_stand"
    for cell in SWIVELS:
        assert out.get(cell) == "lantern_floor", cell
        out[cell] = "swivel"
    return out


def cutter_cells(armed_variant):
    return armed(blocks) if armed_variant else dict(blocks)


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
    missing = used - set(pal)
    assert not missing, missing
    return {
        "id": spec_id,
        "name": name,
        "minecraftVersion": "1.21.1",
        "size": {"x": W, "y": NEST[1] + 1, "z": STERN + 3},
        "palette": {k: v for k, v in pal.items() if k in used},
        "operations": ops,
        "metadata": {"style": style, "notes": notes},
    }


NOTES = ["Bow toward -Z. Helm [3, 8, 16] faces south.",
         "Mainsail (boomed): head cleat [3, 20, 9] and boom [3, 10, 9] on the mast's after face, tack cleat "
         "[3, 10, 21] on the boomkin over the transom; the template rigs the stay from the head to the tack.",
         "Jib: head cleat [3, 20, 7] and clew cleat [3, 7, 7] on the mast's fore face, tack cleat [3, 7, 0] on the "
         "bowsprit's tip; the template rigs the stay from the head to the tack.",
         "Staysail: head cleat [2, 18, 8] and clew cleat [2, 7, 8] on the mast's port face, tack cleat [2, 7, 4] on a "
         "post on the bow's port bulwark; the template rigs the stay from the head to the tack.",
         "Crow's nest on the masthead [3, 21, 8]; mast hoops at [2|4, 20, 8]; railing latches at [0|6, 9, 14|16|18] on "
         "the quarterdeck rails: the template strings a net from every latch to its side's hoop when it is placed.",
         "Fittings: dark oak railings round the quarterdeck, ship's lanterns, the bell [3, 7, 9], rope coils, mooring "
         "rings, two hatches; cabin: two hammocks, chart table, pantry, sea chest, three stern windows; the flag on an "
         "ensign staff [2, 9..10, 19]; name boards on the transom."]
ARMED_NOTES = NOTES + ["Guns: one a side in the waist at z=10, muzzles at x=1 (west) and x=5 (east) behind open "
                       "bulwark ports; shot locker (barrel) in the hold at [3, 3, 10]; swivel guns on the taffrail's "
                       "corner posts [1|5, 9, 19]."]


def armed_spec(spec_id, name):
    return spec(cutter_cells(True), {**palette, **ARMED_PALETTE}, spec_id, name,
                "single-mast cutter with a boomed mainsail, a jib and a staysail, a gun a side, swivels aft, a crow's nest",
                ARMED_NOTES)


if __name__ == "__main__":
    print(json.dumps(spec(cutter_cells(False), palette, "pns_cutter", "Cutter",
                          "single-mast cutter with a boomed mainsail, a jib and a staysail, a crow's nest", NOTES)))
