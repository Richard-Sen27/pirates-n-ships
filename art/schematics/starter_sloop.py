"""Generates the starter sloop BuildSpec (bow toward -Z) and prints it as JSON.

Also the base of the armed sloops (WS4c, TPL2): ``navy_sloop_armed.py`` and ``pirate_sloop_armed.py`` import
:func:`armed_spec`, which adds four guns and a shot locker (:func:`armed`) and a crow's nest with the fittings of the
ratline nets up to it (:func:`lookout`, SHIP3: railing latches and mast hoops; the nets are strung on placement); the
flag moves from the masthead to an ensign staff on the taffrail. Run on its own this file prints the starter sloop:
the player's own ship has no nest (it is the player's to rig). SHIP3 gave all three a detail pass (railings, ship's
lanterns, the bell, rope coils, mooring rings, a cargo hatch, the cabin's hammocks, chart table and pantry, stern
windows, name boards, more cargo in the hold; art/README.md "Ship detail (SHIP3)").
"""
import json

CX = 4          # centre line
OFF = 3         # z offset of the hull (room for the bowsprit)
L = 25          # hull length

# half-width of the hull at the waterline and above, by hull z (0 = stem)
HW = [0, 1, 1, 2, 2, 3, 3] + [4] * 14 + [3, 3, 3, 3]
assert len(HW) == L

# lower layers: half-width reduction and z range (rocker)
LOWER = {1: (2, 2, 21), 2: (1, 1, 23)}

FORE_END = 9    # last shifted z of the forecastle
CABIN = 19      # first shifted z of the cabin / quarterdeck
STERN = OFF + L - 1

blocks = {}


def put(x, y, z, b):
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
for zs in range(OFF + 3, OFF + 21):
    put(CX, 0, zs, "keel")

# hull layers 1..4: shell, hollow hold (y 2..3), deck at 4
for y in range(1, 5):
    for zs in range(OFF, STERN + 1):
        for x in range(0, 9):
            if not inside(x, y, zs):
                continue
            if y == 1 or edge(x, y, zs):
                put(x, y, zs, side_block(y))
            elif y == 4:
                put(x, y, zs, "deck")

# close the bottom: the rocker of layer 1 ends before layer 2 does, which left the hold open to the sea aft (x 3..5,
# z 25; SH1b). Every hollow hold cell of layer 2 gets a bottom plank under it.
for zs in range(OFF, STERN + 1):
    for x in range(0, 9):
        if inside(x, 2, zs) and (x, 2, zs) not in blocks and (x, 1, zs) not in blocks:
            put(x, 1, zs, side_block(1))

# y 5: bulwarks everywhere, forecastle floor forward, cabin walls aft
for zs in range(OFF, STERN + 1):
    for x in range(0, 9):
        if not inside(x, 5, zs):
            continue
        if edge(x, 5, zs):
            put(x, 5, zs, "top")
        elif zs <= FORE_END:
            put(x, 5, zs, "deck")

# forecastle rail
for zs in range(OFF, FORE_END + 1):
    for x in range(0, 9):
        if edge(x, 5, zs):
            put(x, 6, zs, "rail")
# stem head rises above the rail
put(CX, 6, OFF, "top")

# cabin (y 5..6) under the quarterdeck (floor y 7)
for zs in range(CABIN, STERN + 1):
    for x in range(0, 9):
        if not inside(x, 5, zs):
            continue
        if edge(x, 5, zs) or zs == CABIN:
            put(x, 6, zs, "top")
            if zs == CABIN:
                put(x, 5, zs, "top")
        put(x, 7, zs, "top" if edge(x, 5, zs) else "deck")
        if edge(x, 5, zs):
            put(x, 8, zs, "rail")
# quarterdeck front: open rail
for x in range(0, 9):
    if inside(x, 5, CABIN) and not edge(x, 5, CABIN):
        put(x, 8, CABIN, "rail")

# cabin door and windows
put(CX, 5, CABIN, "door_lower")
put(CX, 6, CABIN, "door_upper")
for x in (2, 6):
    put(x, 6, STERN, "pane")
for zs in (22, 25):
    put(0, 6, zs, "pane") if inside(0, 6, zs) else None
    put(8, 6, zs, "pane") if inside(8, 6, zs) else None
for zs in (24, 26):
    put(1, 6, zs, "pane")
    put(7, 6, zs, "pane")

# stairs up to the quarterdeck on both sides
for x in (1, 7):
    put(x, 5, CABIN - 3, "stair")
    put(x, 5, CABIN - 2, "top")
    put(x, 6, CABIN - 2, "stair")
    put(x, 5, CABIN - 1, "top")
    put(x, 6, CABIN - 1, "top")
    put(x, 7, CABIN - 1, "stair")
    # gap in the quarterdeck front rail above the landing
    blocks.pop((x, 8, CABIN), None)

# step up to the forecastle
put(CX, 5, FORE_END + 1, "stair_fwd")

# bowsprit and figurehead
for zs in range(0, OFF):
    put(CX, 6, zs, "sprit")
put(CX, 4, OFF - 1, "figure")

# mast with the square sail. Yard rule (PND3, TPL3): the yards stand one block forward of the mast, in the column in
# front of it (z 12), never in the mast's own column. SHIP5: both yards the full beam (9 long) and 8 apart, the most
# F5a allows (sailing.sails.yard_max_gap): 9 x 8 = 72 blocks² (TPL3's 7 and 9 long, 6 apart: 48).
MZ = 13
YZ = MZ - 1
LOWER_YARD, UPPER_YARD = 9, 17
for y in range(1, 20):
    put(CX, y, MZ, "mast")
for x in range(0, 9):
    put(x, LOWER_YARD, YZ, "yard")
for x in range(0, 9):
    put(x, UPPER_YARD, YZ, "yard")
put(CX, 20, MZ, "flag")

# jib (TPL3): the head (A) cleat right above the upper yard's middle and the foot (C) cleat right below the lower
# yard's middle, both in the yards' column on the mast's fore face; the clew search from the head down passes the
# yard blocks (F5b), while the square sail keeps only air between its yards' middles (F5a). The tack (B) sits on the
# bowsprit one block in from its tip: 0.5 x 10 (head to clew) x 11 (clew to tack) = 55 blocks² since SHIP5 (TPL3's
# 44, before TPL3 0.5 x 7 x 12 = 42). SHIP5: the template rigs the stay on placement (STAYS, ShipTemplates.SLOOP_STAYS);
# before, the cleats stood bare and no sloop ever showed her jib.
JIB_HEAD = (CX, UPPER_YARD + 1, YZ)
JIB_CLEW = (CX, LOWER_YARD - 1, YZ)
JIB_TACK = (CX, 7, 1)
put(*JIB_HEAD, "cleat_mast")
put(*JIB_CLEW, "cleat_mast")
put(*JIB_TACK, "cleat_floor")

# SHIP5: a boomed fore-and-aft mainsail abaft the mast (SAIL5, the cutter's way): the head cleat high on the mast's
# after face, the boom on the same face at y 10 (over the heads of the crew on the quarterdeck, floor y 7), the tack
# cleat on a two-block stripped log post in the middle of the taffrail at the same height, so the foot runs level over
# the helmsman: 0.5 x 8 (head to boom) x 13 (boom to tack) = 52 blocks². The quarterdeck's rail cell there becomes the
# post's foot (the rails either side end on posts).
MAIN_HEAD = (CX, UPPER_YARD + 1, MZ + 1)
BOOM = (CX, 10, MZ + 1)
TACK_POST = [(CX, 8, STERN), (CX, 9, STERN)]
MAIN_TACK = (CX, 10, STERN)
put(*MAIN_HEAD, "cleat_aft")
put(*BOOM, "boom")
assert blocks.get(TACK_POST[0]) == "rail" and TACK_POST[1] not in blocks
for cell in TACK_POST:
    put(*cell, "post")
put(*MAIN_TACK, "cleat_floor")
# the stays the template rigs on placement (head, tack): ShipTemplates.SLOOP_STAYS
STAYS = [(JIB_HEAD, JIB_TACK), (MAIN_HEAD, MAIN_TACK)]

# hatch with a ladder down the mast into the hold
put(CX, 4, MZ - 1, "hatch")
put(CX, 3, MZ - 1, "ladder")
put(CX, 2, MZ - 1, "ladder")

# stations and gear
put(CX, 5, MZ + 1, "winch")
put(CX, 6, 7, "capstan")
put(6, 5, 17, "pump")
put(1, 5, 11, "barrel")
put(7, 5, 11, "barrel")
put(1, 5, 12, "crate")
put(2, 2, 16, "crate")
put(6, 2, 16, "crate")
put(2, 2, 17, "barrel")
put(6, 2, 17, "water")
put(2, 5, 17, "water")
put(CX, 8, 22, "helm")
put(CX, 5, STERN - 1, "chest")
for x in (1, 7):
    put(x, 9, STERN, "lantern")
for x in (1, 7):
    put(x, 7, FORE_END, "lantern")


# ---------------------------------------------------------------- SHIP3: the detail pass
# Every addition goes into a free cell (``fit``), symmetric about the centre line where it has any mass, out of the
# crew's walkways (the centre lane of the cabin, the waist, the stairs and the quarterdeck's net feet stay free).

def fit(x, y, z, b):
    assert (x, y, z) not in blocks, ((x, y, z), b, blocks[(x, y, z)])
    blocks[(x, y, z)] = b


# name boards (NAME2) on the transom, three joined boards where the single plate hung
for x in (3, 4, 5):
    fit(x, 4, STERN + 1, "plate_%d" % x)
# stern windows (ART2) in the transom: the cabin lies behind it
for x in (2, 4, 6):
    put(x, 6, STERN, "stern_window")
# the ship's bell on the mast's fore face over the hatch, above a climber's head and below the jib's clew cleat (its
# after face stays free for a hoop or a net over the winch)
fit(CX, 7, MZ - 1, "bell_n")
# rope coils on the forecastle either side of the capstan's lane
for x in (2, 6):
    fit(x, 6, FORE_END, "coil")
# mooring rings: on the bulwark's cap abaft the waist, both sides, and on the stem head for the bow line
for x in (0, 8):
    fit(x, 6, 18, "mooring_ring")
fit(CX, 7, OFF, "mooring_ring")
# a cargo hatch (grating) over the hold abaft the winch
assert blocks[(CX, 4, 17)] == "deck"
put(CX, 4, 17, "hatch")
# the cabin: two hammocks fore and aft between a crate and the transom, the chart table and the pantry either side of
# the sea chest (the lane x 4 from the door to the chest stays free), a ship's lantern on each side wall
for x in (2, 6):
    fit(x, 5, 24, "crate")
    fit(x, 5, 25, "ham_foot_s")
    fit(x, 5, 26, "ham_head_s")
fit(3, 5, STERN - 1, "chart_table")
fit(5, 5, STERN - 1, "pantry")
fit(1, 6, 21, "lantern_e")
fit(7, 6, 21, "lantern_w")
# the hold: more cargo abaft the crates, a ship's lantern on each side under the deck (above head height)
for x in (2, 6):
    fit(x, 2, 20, "crate")
    fit(x, 2, 21, "barrel")
fit(1, 3, 19, "lantern_e")
fit(7, 3, 19, "lantern_w")


# ---------------------------------------------------------------- SHIP3: the railing family for the rails
# The spruce fences of the forecastle (y 6) and the quarterdeck (y 8) become dark oak railings (RAIL6), railed on the
# edges that face off their deck, with posts where a run ends or turns (RailingRules.posts, as brig.py computes them).
# The four deck lanterns become ship's lanterns standing on the posts at the rails' ends (RAIL3: a post carries one).

def _on_forecastle(x, zs):
    return inside(x, 5, zs) and zs <= FORE_END


def _on_quarterdeck(x, zs):
    return inside(x, 5, zs) and zs >= CABIN


def _rail_dirs(x, y, zs):
    on = _on_forecastle if y == 6 else _on_quarterdeck
    out = []
    for name, dx, dz in (("north", 0, -1), ("east", 1, 0), ("south", 0, 1), ("west", -1, 0)):
        if not on(x + dx, zs + dz) and not (y == 6 and zs + dz > FORE_END):
            out.append(name)
    return out


RAILS = {cell: _rail_dirs(*cell) for cell, key in blocks.items() if key == "rail"}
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
for cell, key in list(blocks.items()):
    if key == "lantern":
        assert _posts((cell[0], cell[1] - 1, cell[2])), ("a lantern on a rail without a post", cell)
        blocks[cell] = "lantern_floor"

palette = {
    "lower": "minecraft:dark_oak_planks",
    "wale": "minecraft:stripped_dark_oak_log[axis=z]",
    "band": "minecraft:spruce_planks",
    "top": "minecraft:dark_oak_planks",
    "keel": "minecraft:stripped_dark_oak_log[axis=z]",
    "deck": "minecraft:spruce_planks",
    "rail": "minecraft:spruce_fence",
    "pane": "minecraft:glass_pane",
    "door_lower": "minecraft:spruce_door[facing=north,half=lower,hinge=left,open=false]",
    "door_upper": "minecraft:spruce_door[facing=north,half=upper,hinge=left,open=false]",
    "stair": "minecraft:spruce_stairs[facing=south,half=bottom]",
    "stair_fwd": "minecraft:spruce_stairs[facing=north,half=bottom]",
    "sprit": "minecraft:spruce_log[axis=z]",
    "mast": "minecraft:spruce_log[axis=y]",
    "hatch": "minecraft:spruce_trapdoor[facing=north,half=top,open=false]",
    "ladder": "minecraft:ladder[facing=north]",
    "lantern": "minecraft:lantern[hanging=false]",
    "yard": "pirates_n_ships:yard[axis=x]",
    "flag": "pirates_n_ships:flagpole",
    "cleat_mast": "pirates_n_ships:cleat[face=wall,facing=north]",
    "cleat_floor": "pirates_n_ships:cleat[face=floor,facing=north]",
    "cleat_aft": "pirates_n_ships:cleat[face=wall,facing=south]",
    "boom": "pirates_n_ships:boom[facing=south,sheet=4,waterlogged=false]",
    "post": "minecraft:stripped_dark_oak_log[axis=y]",
    "figure": "pirates_n_ships:figurehead_lion[facing=north]",
    "winch": "pirates_n_ships:sail_winch[facing=south]",
    "capstan": "pirates_n_ships:capstan",
    "pump": "pirates_n_ships:bilge_pump[facing=west]",
    "barrel": "pirates_n_ships:cargo_barrel",
    "crate": "pirates_n_ships:cargo_crate",
    "water": "pirates_n_ships:water_barrel[fill=4]",
    "helm": "pirates_n_ships:helm[facing=south]",
    "chest": "pirates_n_ships:sea_chest[facing=north]",
    "plate": "pirates_n_ships:nameplate[facing=south]",
    # SHIP3
    "plate_3": "pirates_n_ships:dark_oak_nameplate[facing=south,left=false,right=true]",
    "plate_4": "pirates_n_ships:dark_oak_nameplate[facing=south,left=true,right=true]",
    "plate_5": "pirates_n_ships:dark_oak_nameplate[facing=south,left=true,right=false]",
    "stern_window": "pirates_n_ships:stern_window[facing=south,shutters=false]",
    "bell_n": "pirates_n_ships:ships_bell[face=wall,facing=north]",
    "coil": "pirates_n_ships:rope_coil[facing=north,layers=2,waterlogged=false]",
    "mooring_ring": "pirates_n_ships:mooring_ring[face=floor,facing=north,waterlogged=false]",
    "ham_foot_s": "pirates_n_ships:hammock[facing=south,part=foot,waterlogged=false]",
    "ham_head_s": "pirates_n_ships:hammock[facing=south,part=head,waterlogged=false]",
    "chart_table": "pirates_n_ships:chart_table[facing=north]",
    "pantry": "pirates_n_ships:pantry[facing=north]",
    "lantern_e": "pirates_n_ships:ship_lantern[face=wall,facing=east]",
    "lantern_w": "pirates_n_ships:ship_lantern[face=wall,facing=west]",
    "lantern_floor": "pirates_n_ships:ship_lantern[face=floor,facing=north]",
    **{key: state for state, key in RAIL_KEYS.items()},
}

# armed variant (WS4c): two cannons a side in the waist, a shot locker in the hold
GUN_ZS = (13, 15)            # shifted z of the gun pairs, either side of the winch (z 14), abaft the mast (z 13)
LOCKER = (CX, 3, 14)         # beside the mast step in the hold, under the winch: within reach of all four guns
ARMED_PALETTE = {
    "gun_w": "pirates_n_ships:cannon[facing=west,load=empty,part=front]",
    "gun_rear_w": "pirates_n_ships:cannon[facing=west,load=empty,part=rear]",
    "gun_e": "pirates_n_ships:cannon[facing=east,load=empty,part=front]",
    "gun_rear_e": "pirates_n_ships:cannon[facing=east,load=empty,part=rear]",
    "port_w": "pirates_n_ships:dark_oak_bulwark_port[facing=west,height=single,open=true,propped=false,shut=false,waterlogged=false]",
    "port_e": "pirates_n_ships:dark_oak_bulwark_port[facing=east,height=single,open=true,propped=false,shut=false,waterlogged=false]",
    "locker": "minecraft:barrel[facing=up,open=false]",
    "locker_stand": "minecraft:spruce_planks",
}


def armed(base):
    """The hull of ``base`` with four guns and the shot locker; nothing else changes.

    Each gun stands on the waist deck (y 5) facing outboard, its muzzle (master, part=front) next to the bulwark and
    its carriage's rear one block inboard; the bulwark block in front of the muzzle is replaced by a dark oak bulwark gun
    port (CAN4b; it was a bare gap: the waist bulwark is one block high, the barrel sits at 12..20 px and would run into
    it), whose lid stands open over the gun and which holds the gun's breeching. The locker is a vanilla
    barrel (any container within cannons.crew.supply_range = 4 of a gun feeds its crew; a barrel opens under the
    deck where a chest would not) on a plank stand on the hold floor.
    """
    out = dict(base)
    for zs in GUN_ZS:
        for x, side in ((0, "w"), (8, "e")):
            step = 1 if x == 0 else -1
            assert out.get((x, 5, zs)) == "top", (x, zs)  # the waist bulwark
            for cell in ((x + step, 5, zs), (x + 2 * step, 5, zs)):
                assert cell not in out, cell  # free deck
            out[(x, 5, zs)] = "port_" + side  # CAN4b: a gun port, not a bare gap (it lashes the gun's breeching)
            out[(x + step, 5, zs)] = "gun_" + side
            out[(x + 2 * step, 5, zs)] = "gun_rear_" + side
    lx, ly, lz = LOCKER
    assert (lx, ly, lz) not in out and (lx, ly - 1, lz) not in out
    out[(lx, ly, lz)] = "locker"
    out[(lx, ly - 1, lz)] = "locker_stand"
    return out


# crow's nest and ratline nets (TPL2; SHIP3 replaced RL1's ladder ratlines with RL2's nets): the nest sits on the mast
# top (the mast runs to y 19) where the flag was, so the flag moves to a two-block ensign staff on the taffrail rail. On
# each side a fan of three ratline nets runs from railing latches on the quarterdeck's side rail (x 0 / x 8, y 9 over
# the rail at y 8, z 19, 21 and 23) up to a mast hoop on the mast's top block right under the nest (x 3 / x 5, y 19,
# z 13), as on the brig (SHIP1). The latches stand two apart: a strand leaving its latch toward the bow climbs only
# about ten blocks over eight, so it leaves the latch's cell through its north face, and that cell must be free (SHIP2's
# finding on the brig). The nets are strung when the template is placed, from the ``nets`` list of its ship template
# definition (``NETS``, ShipTemplates.SLOOP_NETS). The sheet stands aft of the square sail's cloth (more than three
# blocks abaft the yards' plane wherever it is below the upper yard) and west / east of the jib's plane x 4; the yards,
# the sail and the stay stay untouched. A climber steps from the quarterdeck onto the rail by a latch, climbs the net to
# the hoop and over the top into the nest.
NEST = (CX, 20, MZ)
# on the taffrail rail (CX - 2, 8, STERN), clear of the mainsail's tack post (SHIP5: the staff stood on the centre line)
ENSIGN = [(CX - 2, 9, STERN), (CX - 2, 10, STERN)]
HOOPS = [(CX - 1, 19, MZ, "west"), (CX + 1, 19, MZ, "east")]
LATCH_ZS = (19, 21, 23)
LATCH_Y = 9                                  # over the quarterdeck's side rail (y 8)
LOOKOUT_PALETTE = {
    "nest": "pirates_n_ships:crows_nest",
    "ensign_bottom": "pirates_n_ships:flagpole[facing=north,flag=none,part=bottom]",
    "ensign_top": "pirates_n_ships:flagpole[facing=north,flag=none,part=top]",
    "hoop_w": "pirates_n_ships:mast_hoop[facing=west,waterlogged=false]",
    "hoop_e": "pirates_n_ships:mast_hoop[facing=east,waterlogged=false]",
    "latch_w": "pirates_n_ships:railing_latch[facing=west,waterlogged=false]",
    "latch_e": "pirates_n_ships:railing_latch[facing=east,waterlogged=false]",
}


def latches():
    return [(0, LATCH_Y, zs, "west") for zs in LATCH_ZS] + [(8, LATCH_Y, zs, "east") for zs in LATCH_ZS]


# the ratline nets of the armed sloops: every latch on a side to that side's hoop (a fan of three strands each)
NETS = [((x, y, z), next((hx, hy, hz) for hx, hy, hz, f in HOOPS if f == side)) for x, y, z, side in latches()]


def lookout(base):
    """``base`` with the crow's nest on the mast top, the ratline fittings and the flag on the taffrail."""
    out = dict(base)
    nx, ny, nz = NEST
    assert out.get(NEST) == "flag" and out.get((nx, ny - 1, nz)) == "mast", "the nest goes where the flag was"
    out[NEST] = "nest"
    for (x, y, z), key in zip(ENSIGN, ("ensign_bottom", "ensign_top")):
        assert (x, y, z) not in out, (x, y, z)
    assert out.get((ENSIGN[0][0], ENSIGN[0][1] - 1, ENSIGN[0][2])).startswith("rail_")
    out[ENSIGN[0]] = "ensign_bottom"
    out[ENSIGN[1]] = "ensign_top"
    for x, y, z, facing in HOOPS:
        assert (x, y, z) not in out and out.get((CX, y, z)) == "mast", (x, y, z)
        out[(x, y, z)] = "hoop_" + facing[0]
    for x, y, z, facing in latches():
        assert (x, y, z) not in out, (x, y, z)
        assert facing in RAILS[(x, y - 1, z)], ("the latch's railing has no %s edge" % facing, (x, y - 1, z))
        out[(x, y, z)] = "latch_" + facing[0]
    return out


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
    return {
        "id": spec_id,
        "name": name,
        "minecraftVersion": "1.21.1",
        "size": {"x": 9, "y": 21, "z": STERN + 2},
        "palette": {k: v for k, v in pal.items() if k in used},
        "operations": ops,
        "metadata": {"style": style, "notes": notes},
    }


NOTES = ["Bow toward -Z. Helm faces south.",
         "Square sail: yards at y=9 and y=17 (both 9 long) at z=12, one block forward of the mast at z=13.",
         "Jib: the template rigs a rope from the head cleat above the upper yard [4, 18, 12] to the bowsprit cleat "
         "[4, 7, 1]; the clew cleat sits below the lower yard [4, 8, 12].",
         "Mainsail (boomed): the template rigs a rope from the head cleat on the mast's after face [4, 18, 14] to the "
         "tack cleat on the taffrail post [4, 10, 27]; the boom is on the mast's after face [4, 10, 14].",
         "Fittings (SHIP3): dark oak railings on the forecastle and quarterdeck, ship's lanterns on the rails' end "
         "posts, the ship's bell on the mast's fore face [4, 7, 12], rope coils on the forecastle, mooring rings on "
         "the bulwark and the stem head, a cargo hatch [4, 4, 17]; cabin: two hammocks, chart table, pantry, sea chest, "
         "lanterns, three stern windows; hold: crates, barrels, water barrel, lanterns; name boards on the transom."]
ARMED_NOTES = NOTES + ["Guns: two a side in the waist at z=13 and z=15, muzzles at x=1 (west) and x=7 (east) "
                       "through bulwark gun ports in the bulwark at x=0 and x=8; shot locker (barrel) in the hold at [4, 3, 14].",
                       "Crow's nest on the mast top at [4, 20, 13]; mast hoops at [3|5, 19, 13]; railing latches at "
                       "[0|8, 9, 19|21|23] on the quarterdeck rails: the template strings a net from every latch to "
                       "its side's hoop when it is placed. The flag on an ensign staff on the taffrail at "
                       "[2, 9..10, 27]."]


def armed_spec(spec_id, name):
    return spec(lookout(armed(blocks)), {**palette, **ARMED_PALETTE, **LOOKOUT_PALETTE}, spec_id, name,
                "single-mast sloop with forecastle and stern cabin, four guns in the waist, a crow's nest",
                ARMED_NOTES)


if __name__ == "__main__":
    print(json.dumps(spec(blocks, palette, "pns_starter_sloop", "Starter Sloop",
                          "single-mast sloop with forecastle and stern cabin", NOTES)))
