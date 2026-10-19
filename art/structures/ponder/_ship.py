"""The ship set of the Ponder scenes (PND6a, art/README.md "Ponder sets (PND6a)"): a small vessel built in the language
of the shipped sloop (art/schematics/starter_sloop.py), as composable parts, so every scene shows a believable piece of
ship that is whole from every side and from above. Not a piece (the leading underscore keeps build_structures.py off it).

The hull language, bottom up (all rows relative to the hull's own ``keel``, ``floor`` and ``deck`` rows):

* the keel, a stripped dark oak log along the centre line under the floor (left out for a boat lying on the water);
* the floor, dark oak planks one block narrower than the sides (the sloop's rocker: the bilge turns in);
* the sides, dark oak planks round the hold, with the wale (stripped dark oak logs along the side) on the row under the
  deck;
* the deck, spruce planks inside a dark oak plank sheer strake;
* the bulwark, our own dark oak bulwark with its cap rail on every edge cell of the deck, stanchions where a run ends or
  turns (``RailingRules.posts``, as starter_sloop.py computes them), a gap where a gangway or a gun port is asked for;
* the bow: a stem post (stripped dark oak, upright) from the floor up through the bulwark row as the stem head, and a
  spruce bowsprit forward of it; the stern: a transom with the wale across it, our name boards on its face and a rudder
  post under them.

Parts on top: ``mast`` (spruce, with its yards one block forward by the yard rule), ``hatch`` (trapdoors with a slab
coaming), ``gun_port`` (a bulwark gun port in the bulwark), ``stern_windows`` (in the transom, a cabin behind them),
``bulkhead`` (a plank wall across the hold, closing a compartment), ``frames`` (ribs inside the hold), ``below_deck``
and ``hold_set`` (the holds of the pump scenes), ``coil`` and ``lantern_on_mast``; ``sea_round`` fills the sea round
the hull and leaves the hold dry, ``sea_floor`` (``_sea.py``) lays the seabed with its rocks and seagrass. Plans are bow north (-z), x grows east, so the port side is west: the side
the default Ponder camera (from the north-west) looks at.
"""
from __future__ import annotations

from _sea import MOD, WATER, Piece, sea, sea_floor  # noqa: F401  (re-exported for the scene generators)

PLANK = "minecraft:dark_oak_planks"
DECK = "minecraft:spruce_planks"
WALE_Z = "minecraft:stripped_dark_oak_log[axis=z]"
WALE_X = "minecraft:stripped_dark_oak_log[axis=x]"
POST = "minecraft:stripped_dark_oak_log[axis=y]"
SPRIT = "minecraft:spruce_log[axis=z]"
MAST = "minecraft:spruce_log[axis=y]"
COAMING = "minecraft:dark_oak_slab[type=bottom,waterlogged=false]"
HATCH = "minecraft:spruce_trapdoor[facing=north,half=top,open=false,powered=false,waterlogged=false]"
RUDDER = "minecraft:dark_oak_fence[east=false,north=true,south=false,waterlogged=false,west=false]"
BULWARK = "dark_oak_bulwark"

DIRS = (("north", 0, -1), ("east", 1, 0), ("south", 0, 1), ("west", -1, 0))
STEP = {name: (dx, dz) for name, dx, dz in DIRS}
CCW = {"north": "west", "west": "south", "south": "east", "east": "north"}
POST_PROP = {"north": "post_nw", "east": "post_ne", "south": "post_se", "west": "post_sw"}


def profile(length: int, beam: int) -> list[int]:
    """Half-widths from the stem aft: the bow fines in over ``beam`` rows (0, 1, 2 ...), the transom is one narrower."""
    hw = [min(i, beam) for i in range(length)]
    hw[-1] = max(1, beam - 1)
    return hw


def railing_posts(rails: dict) -> dict:
    """RailingRules.posts for a set of railing cells: {(x, y, z): [outboard edges]} -> {(x, y, z): {post corners}}."""
    out = {}
    for (x, y, z), dirs in rails.items():
        posts = set()
        for key in ("north", "east", "south", "west"):
            other = CCW[key]
            a, b = key in dirs, other in dirs
            if a and b:
                posts.add(key)
            elif a or b:
                dx, dz = STEP[other if a else key]
                edge_dir = key if a else other
                if edge_dir not in rails.get((x + dx, y, z + dz), []):
                    posts.add(key)
        out[(x, y, z)] = posts
    return out


def railing_state(block: str, dirs, posts) -> str:
    props = [f"{d}={str(d in dirs).lower()}" for d in ("east", "north", "south", "west")]
    props += [f"{POST_PROP[k]}={str(k in posts).lower()}" for k in ("east", "north", "south", "west")]
    props.append("waterlogged=false")
    return f"{MOD}:{block}[" + ",".join(sorted(props)) + "]"


class Ship:
    """A small vessel: the stem at ``(cx, bow)``, ``len(hw)`` rows aft, the half-width of row ``i`` is ``hw[i]``.

    ``keel`` is the keel's row (None for a boat lying on the water), ``floor`` the floor's, ``deck`` the deck's; the rows
    between floor and deck are the hold (the last of them carries the wale)."""

    def __init__(self, p: Piece, cx: int, bow: int, hw: list[int], keel: int | None, floor: int, deck: int):
        self.p = p
        self.cx = cx
        self.bow = bow
        self.hw = hw
        self.keel = keel
        self.floor = floor
        self.deck = deck
        self.rail = deck + 1
        self.stern = bow + len(hw) - 1
        self.gaps: set[tuple[int, int]] = set()

    # ------------------------------------------------------------ the plan

    def half(self, z: int) -> int:
        i = z - self.bow
        return self.hw[i] if 0 <= i < len(self.hw) else -1

    def inside(self, x: int, z: int) -> bool:
        w = self.half(z)
        return w >= 0 and abs(x - self.cx) <= w

    def edge(self, x: int, z: int) -> bool:
        return self.inside(x, z) and any(not self.inside(x + dx, z + dz) for _, dx, dz in DIRS)

    def outboard(self, x: int, z: int) -> list[str]:
        return [name for name, dx, dz in DIRS if not self.inside(x + dx, z + dz)]

    def floor_inside(self, x: int, z: int) -> bool:
        i = z - self.bow
        if not 0 < i < len(self.hw) - 1:
            return False
        return abs(x - self.cx) <= self.hw[i] - 1

    def cells(self):
        """Every (x, z) of the plan, bow first."""
        for z in range(self.bow, self.stern + 1):
            w = self.half(z)
            for x in range(self.cx - w, self.cx + w + 1):
                yield x, z

    def footprint(self) -> tuple[int, int, int, int]:
        w = max(self.hw)
        return self.cx - w, self.bow, self.cx + w, self.stern

    def interior(self, z: int) -> range:
        """The hold's (and the deck's) inner x range in row ``z``."""
        w = self.half(z)
        return range(self.cx - w + 1, self.cx + w)

    # ------------------------------------------------------------ the hull

    def build(self, sprit: bool = True, rudder: bool = True, name_boards: bool = True):
        p, cx = self.p, self.cx
        if self.keel is not None:
            for z in range(self.bow + 2, self.stern - 1):
                p.put(cx, self.keel, z, WALE_Z)
        for x, z in self.cells():
            if self.floor_inside(x, z):
                p.put(x, self.floor, z, PLANK)
            stem = z == self.bow
            if stem:
                for y in range(self.floor, self.deck + 1):
                    p.put(x, y, z, POST)
                continue
            # the sides start a row over the floor, which is one narrower (the bilge turns in)
            if self.edge(x, z):
                for y in range(self.floor + 1, self.deck):
                    p.put(x, y, z, self.wale(x, z) if y == self.deck - 1 else PLANK)
            p.put(x, self.deck, z, PLANK if self.edge(x, z) else DECK)
        # the stem head over the cap rail and the bowsprit
        p.put(cx, self.rail, self.bow, POST)
        if sprit and self.bow > 0:
            p.put(cx, self.rail, self.bow - 1, SPRIT)
        if rudder and p.inside(cx, self.deck - 1, self.stern + 1):
            for y in range(self.floor + 1, self.deck):
                p.put(cx, y, self.stern + 1, RUDDER)
        if name_boards:
            self.name_boards()
        return self

    def wale(self, x: int, z: int) -> str:
        out = self.outboard(x, z)
        return WALE_Z if ("east" in out or "west" in out) else WALE_X

    def name_boards(self):
        """Three joined name boards on the transom's face, on the deck row (NAME2, as the sloop carries them)."""
        z = self.stern + 1
        if not self.p.inside(self.cx, self.deck, z):
            return
        xs = (self.cx - 1, self.cx, self.cx + 1)
        for x in xs:
            left = "false" if x == xs[0] else "true"
            right = "false" if x == xs[-1] else "true"
            self.p.put(x, self.deck, z, f"{MOD}:dark_oak_nameplate[facing=south,left={left},right={right},"
                                        f"waterlogged=false]")

    def bulwark(self, gaps=()):
        """The bulwark round the deck edge, ``gaps`` ((x, z) cells) left open; the stem head stays."""
        self.gaps = set(gaps)
        rails = {}
        for x, z in self.cells():
            if not self.edge(x, z) or z == self.bow or (x, z) in self.gaps:
                continue
            rails[(x, self.rail, z)] = self.outboard(x, z)
        for cell, posts in railing_posts(rails).items():
            self.p.put(*cell, railing_state(BULWARK, rails[cell], posts))
        return self

    def gun_port(self, x: int, z: int):
        """A bulwark gun port, lid shut, in place of the bulwark at the deck edge cell ``(x, z)`` (call after
        ``bulwark``); it faces outboard, so a cannon behind it fires through it."""
        out = self.outboard(x, z)
        facing = "west" if "west" in out else "east" if "east" in out else out[0]
        self.p.put(x, self.rail, z, f"{MOD}:dark_oak_bulwark_port[facing={facing},open=false,propped=false,"
                                    f"waterlogged=false]")

    def stern_windows(self, y: int, xs=None):
        """Stern windows in the transom on row ``y`` (a cabin lies behind them), shutters open."""
        for x in xs or (self.cx - 1, self.cx + 1):
            self.p.put(x, y, self.stern, f"{MOD}:stern_window[facing=south,shutters=false]")

    # ------------------------------------------------------------ parts on and under the deck

    def hatch(self, x0: int, z0: int, x1: int, z1: int):
        """A hatch in the deck (trapdoors flush with it) inside a coaming of slabs one block wider all round."""
        for z in range(z0 - 1, z1 + 2):
            for x in range(x0 - 1, x1 + 2):
                if x0 <= x <= x1 and z0 <= z <= z1:
                    self.p.put(x, self.deck, z, HATCH)
                else:
                    self.p.put(x, self.rail, z, COAMING)

    def bulkhead(self, z: int):
        """A plank wall across the hold at row ``z``: the end of a compartment."""
        for x in self.interior(z):
            for y in range(self.floor + 1, self.deck):
                self.p.put(x, y, z, PLANK)

    def frames(self, zs):
        """Ribs: an upright stripped log against each side of the hold at the rows ``zs``."""
        w_rows = range(self.floor + 1, self.deck)
        for z in zs:
            inner = self.interior(z)
            for x in (inner.start, inner.stop - 1):
                for y in w_rows:
                    self.p.put(x, y, z, POST)

    def mast(self, z: int, top: int, yards=(), yard_len: int = 5, trim: str = "furled"):
        """A spruce mast stepped on the floor at ``(cx, z)`` up to ``top``, a hole through the deck; the yards on the
        rows ``yards`` one block forward of it (the yard rule), ``yard_len`` long and centred."""
        for y in range(self.floor + 1, top + 1):
            self.p.put(self.cx, y, z, MAST)
        half = yard_len // 2
        for y in yards:
            for x in range(self.cx - half, self.cx + half + 1):
                self.p.put(x, y, z - 1, f"{MOD}:yard[axis=x,trim={trim},waterlogged=false]")

    def on_deck(self, x: int, z: int, state: str):
        self.p.put(x, self.rail, z, state)

    def footprint_dry(self) -> tuple[int, int, int, int]:
        """The hull's column box for ``sea(dry=...)``: the hold stays air."""
        return self.footprint()


def vessel(p: Piece, cx: int, bow: int, length: int, beam: int = 3, keel: int | None = 1, floor: int = 2,
           deck: int = 5) -> Ship:
    return Ship(p, cx, bow, profile(length, beam), keel, floor, deck)


def sea_round(p: Piece, ship: Ship, top: int, extra_dry=()):
    """Sea water in every free cell up to ``top`` outside the hull's hold (the hold and anything inside the hull plan
    stays dry: cells inside the plan between floor and deck are left alone)."""
    sx, _, sz = p.size
    for y in range(1, top + 1):
        for z in range(sz):
            for x in range(sx):
                if p.get(x, y, z) is not None:
                    continue
                if ship.inside(x, z) and y > ship.floor:
                    continue
                if any(a <= x <= c and b <= z <= d for (a, b, c, d) in extra_dry):
                    continue
                p.put(x, y, z, WATER)


def lantern_on_mast(p: Piece, x: int, y: int, z: int, facing: str):
    """A ship's lantern on a mast's face (the cell ``facing`` of the mast)."""
    p.put(x, y, z, f"{MOD}:ship_lantern[face=wall,facing={facing},waterlogged=false]")


def coil(p: Piece, x: int, y: int, z: int, facing: str = "north", layers: int = 2):
    p.put(x, y, z, f"{MOD}:rope_coil[facing={facing},layers={layers},waterlogged=false]")


# ---------------------------------------------------------------- the hold set (pumps and flooding, patching a breach)

HOLD_FORE, HOLD_AFT = 4, 8   # the bulkheads of the pump compartment (rows z); the compartment is z 5..7, x 4..8, y 3..4


def below_deck(p: Piece, ship: Ship):
    """The holds fore and aft of the pump compartment: frames against the sides, cargo, a lantern under the deck."""
    ship.bulkhead(HOLD_FORE)
    ship.bulkhead(HOLD_AFT)
    ship.frames((3, 10))
    # the after hold: crates and barrels stowed against the transom, a lantern on the after bulkhead
    for x, state in ((5, f"{MOD}:cargo_crate[load=4]"), (6, "minecraft:barrel[facing=up,open=false]"),
                     (7, f"{MOD}:cargo_crate[load=2]")):
        p.put(x, 3, 10, state)
    p.put(6, 4, 10, f"{MOD}:cargo_crate[load=4]")
    p.put(5, 3, 9, "minecraft:barrel[facing=up,open=false]")
    p.put(6, 4, 9, f"{MOD}:ship_lantern[face=wall,facing=south,waterlogged=false]")
    # the fore hold: a barrel between the frames
    p.put(6, 3, 3, "minecraft:barrel[facing=up,open=false]")


def hold_set(p: Piece, seed: int) -> Ship:
    """The vessel of the hold scenes: as the assembly scene's (x 3..9, z 1..11, deck y 5, sea to y 4), her holds laid out
    below (``below_deck``), a grating over the compartment and the helm aft."""
    ship = vessel(p, cx=6, bow=1, length=11).build().bulwark()
    below_deck(p, ship)
    ship.hatch(6, 6, 6, 6)
    p.put(6, 6, 9, f"{MOD}:helm[facing=south]")
    coil(p, 4, 6, 9, "east")
    sea_floor(p, seed, top=4, keep=[(2, 0, 10, 12), (0, 4, 2, 8)])
    sea_round(p, ship, 4)
    return ship
