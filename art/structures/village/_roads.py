"""STR20 helpers for the seafarer village's road ends (art/README.md, "Road ends that go somewhere (STR20)").

A street that ends at the edge of a village runs out over a **fade** (``road_fade_<rows>``, 7 wide, 6 to 10 long: the
cobbled crown with its kerbs ends, gravel takes over, then a dirt path that narrows and lets the grass through) and ends
at a **road end** (``road_end_*``): a signpost with a lantern, a gate in a fence before a field with a scarecrow, a bench
under a tree, a wayside shrine, a woodpile with a chopping block, a turning place with a cart. The road planner
(``world.structure.RoadEnds``) hangs them, never the jigsaw: the fade on a street's way on (``street_in``, north) with
the road end on its far end (``road_end_out`` south, ``road_end_in`` north). Both are laid by the streets' trail bed on
the ground, so their cells left empty show the terrain and their row 0 is the ground row. Everything is deterministic
(``_style.jit``)."""
from __future__ import annotations

import json

from _style import PALETTE, POOL, bench, flower, jit, lantern_post, tree  # first: it puts buildspec on the path
import buildspec  # noqa: E402
from buildspec import Piece  # noqa: E402

buildspec.CONNECTORS.update({
    "road_end_out": ("road_end_in", f"{POOL}/road_ends", "aligned"),
    "road_end_in": ("road_end_out", buildspec.EMPTY_POOL, "aligned"),
})

FADE_W = 7


def fade(length: int):
    """The fade of ``length`` rows: row 0 joins the street (cobbled crown, the kerbs' last stones, path verges), the
    crown turns to gravel over the first third, then a dirt path three wide, narrowing to the middle two or one as it
    reaches the road end; the edges thin out so the grass shows through."""
    p = Piece(f"village_road_fade_{length}", f"Seafarer Road (fade, {length} rows)", (FADE_W, 1, length), PALETTE)
    salt = 700 + length
    cobble_end = max(2, length // 4)
    gravel_end = max(cobble_end + 2, (length * 11) // 20)
    for z in range(length):
        for x in range(FADE_W):
            if (x, 0, z) in p.jigsaws:
                continue
            r = jit(x, 0, z, salt)
            crown = 2 <= x <= 4
            if z == 0:
                # the street's last row: crown, kerbs and verges carry on
                key = "cobble" if crown else "bricks" if x in (1, 5) else "path"
            elif z < cobble_end:
                if crown:
                    key = "cobble" if r < 600 else "gravel" if r < 850 else "mossy"
                elif x in (1, 5):
                    key = "bricks_mossy" if r < 300 else "gravel" if r < 650 else "coarse"
                else:
                    key = "path" if r < 500 else None
            elif z < gravel_end:
                if crown:
                    key = "gravel" if r < 700 else "cobble" if z < cobble_end + 1 and r < 850 else "coarse"
                elif x in (1, 5):
                    key = "coarse" if r < 450 else "path" if r < 600 else None
                else:
                    key = None
            else:
                # the dirt path narrows toward the end: three wide, then the middle and one side, then the middle
                t = (z - gravel_end) / max(1, length - 1 - gravel_end)
                half = 1.0 if t < 0.5 else 0.5 if t < 0.85 else 0.0
                d = abs(x - 3)
                if d == 0:
                    key = "path" if r < 820 else "coarse"
                elif d <= half + 0.01 or (d == 1 and half == 0.5 and x == 2 + (z % 2) * 2):
                    key = "path" if r < 650 else "coarse" if r < 850 else None
                elif d == 2 and t < 0.3 and r < 250:
                    key = "coarse"
                else:
                    key = None
            if key is not None:
                p.put(x, 0, z, key)
    p.connector(3, 0, 0, "street_in", "north", "minecraft:cobblestone")
    p.connector(3, 0, length - 1, "road_end_out", "south", "minecraft:dirt_path")
    p.emit(f"the end of a cobbled street fading over {length} rows into gravel and a narrowing dirt path",
           [f"street_in at [3, 0, 0] (north), road_end_out at [3, 0, {length - 1}] (south).",
            "Laid only by the road planner at a street's outer end (STR20), never drawn by the jigsaw."])


def end_piece(name: str, title: str, size, mid: int):
    """A road end's piece with its ``road_end_in`` at [``mid``, 0, 0] facing north (the fade's dirt path runs in)."""
    p = Piece(f"village_road_end_{name}", title, size, PALETTE)
    p.connector(mid, 0, 0, "road_end_in", "north", "minecraft:dirt_path")
    return p


def trodden(piece, cells, salt=0, keys=("path", "path", "coarse", "gravel")):
    """Trodden ground (dirt path, coarse dirt, a little gravel) on ``cells`` still empty."""
    for (x, z) in cells:
        if (x, 0, z) in piece.jigsaws or piece.get(x, 0, z) is not None:
            continue
        piece.put(x, 0, z, keys[jit(x, 0, z, salt) % len(keys)])


def disc(cx, cz, r, sx, sz):
    """The cells within ``r`` of (cx, cz) inside a box ``sx`` by ``sz``."""
    return [(x, z) for x in range(sx) for z in range(sz) if (x - cx) ** 2 + (z - cz) ** 2 <= r * r + 0.3]


def wall_sign(piece, x, y, z, facing, lines, wood="spruce"):
    """A wall sign at (x, y, z) whose text faces ``facing`` (it hangs on the block behind it), with up to four lines on
    its front. The block entity goes out through ``piece.jigsaws`` as a ``block_entity`` operation; ``Id`` is the sign's
    block entity type, ``minecraft:sign``, so ``tools/check_structures.py`` passes."""
    front = {"messages": [json.dumps(t) for t in (list(lines) + ["", "", "", ""])[:4]], "color": "black",
             "has_glowing_text": False}
    back = {"messages": [json.dumps("")] * 4, "color": "black", "has_glowing_text": False}
    piece._check(x, y, z)
    piece.blocks.pop((x, y, z), None)
    piece.jigsaws[(x, y, z)] = {
        "block": f"minecraft:{wood}_wall_sign[facing={facing},waterlogged=false]",
        "data": {"Id": "minecraft:sign", "front_text": front, "back_text": back, "is_waxed": False},
    }


def trapdoor(facing, half="bottom", open_=True, wood="spruce"):
    return (f"minecraft:{wood}_trapdoor[facing={facing},half={half},open={'true' if open_ else 'false'},"
            "powered=false,waterlogged=false]")


# ------------------------------------------------------------------ the road ends

def signpost():
    """A signpost: a stripped spruce post on a mossy footing with a lantern on top and boards pointing back to the
    harbour and on to the fields, on a trodden patch."""
    W, L = 5, 5
    p = end_piece("signpost", "Signpost", (W, 5, L), 2)
    trodden(p, disc(2, 2, 2.2, W, L), salt=711)
    p.put(2, 0, 3, "mossy")
    p.fill(2, 1, 3, 2, 3, 3, "post")
    p.put(2, 4, 3, "lantern")
    wall_sign(p, 2, 3, 2, "north", ["", "Harbour", "", ""])
    wall_sign(p, 3, 2, 3, "east", ["", "Fields", "", ""])
    wall_sign(p, 1, 2, 3, "west", ["", "Woods", "", ""])
    p.put(0, 1, 4, "minecraft:barrel[facing=up,open=false]")
    p.put(0, 0, 4, "coarse")
    return p, "a signpost with a lantern on top and boards to the harbour, the fields and the woods"


def field():
    """A fence with a gate across the path's end and a field behind it: wheat and carrots on farmland in rows, a
    scarecrow of a fence post, a hay bale and a carved pumpkin, the fence round the plot."""
    W, L = 9, 9
    p = end_piece("field", "Field Gate", (W, 5, L), 4)
    trodden(p, [(x, z) for x in range(3, 6) for z in range(0, 3)], salt=721)
    for x in range(W):
        if x == 4:
            continue
        p.put(x, 1, 2, "fence")
    p.put(4, 1, 2, "minecraft:spruce_fence_gate[facing=north,in_wall=false,open=false,powered=false]")
    for z in range(3, L):
        p.put(0, 1, z, "fence")
        p.put(W - 1, 1, z, "fence")
    for x in range(1, W - 1):
        p.put(x, 1, L - 1, "fence")
    for x in (0, W - 1):
        p.put(x, 0, 2, "coarse")
    # the plot: rows of wheat and carrots along z, a trodden row up the middle to the scarecrow
    for z in range(3, L - 1):
        for x in range(1, W - 1):
            if x == 4:
                p.put(x, 0, z, "path" if jit(x, 0, z, 722) < 700 else "coarse")
                continue
            p.put(x, 0, z, "minecraft:farmland[moisture=7]")
            if x in (1, 2, 6, 7):
                age = 4 + jit(x, 1, z, 723) % 4
                p.put(x, 1, z, f"minecraft:wheat[age={age}]")
            else:
                age = 3 + jit(x, 1, z, 724) % 5
                p.put(x, 1, z, f"minecraft:carrots[age={age}]")
    # the scarecrow at the back of the middle row
    p.put(4, 1, 6, "fence")
    p.put(4, 2, 6, "minecraft:hay_block[axis=y]")
    p.put(4, 3, 6, "minecraft:carved_pumpkin[facing=north]")
    p.put(3, 2, 6, "fence")
    p.put(5, 2, 6, "fence")
    return p, "a fence with a gate across the path and a field of wheat and carrots behind it, a scarecrow in the middle"


def bench_tree():
    """A bench under a young oak at the path's end, a lantern post beside it, flowers in the grass."""
    W, L = 7, 6
    p = end_piece("bench", "Bench under a Tree", (W, 8, L), 3)
    trodden(p, [(x, z) for x in range(2, 5) for z in range(0, 3)], salt=731)
    for x in range(1, 6):
        p.put(x, 0, 3, "path" if jit(x, 0, 3, 732) < 700 else "coarse")
    for x in (2, 3, 4):
        bench(p, x, 1, 3, "north")
    p.fill(2, 1, 4, 4, 1, 4, "slab")
    p.fill(2, 0, 4, 4, 0, 4, "coarse")
    p.put(1, 1, 3, trapdoor("east"))
    p.put(5, 1, 3, trapdoor("west"))
    p.put(5, 0, 5, "grass")
    tree(p, 5, 1, 5, height=4, crown=2, salt=733)
    p.put(0, 0, 4, "coarse")
    lantern_post(p, 0, 1, 4)
    for (x, z) in ((1, 5), (3, 5), (0, 2)):
        p.put(x, 0, z, "grass")
        flower(p, x, 1, z, 734)
    return p, "a bench under a young oak looking back down the road, a lantern post and flowers"


def shrine():
    """A wayside shrine: a stone brick niche on a plinth under a slab roof, a lantern inside, pots of flowers before it."""
    W, L = 5, 5
    p = end_piece("shrine", "Wayside Shrine", (W, 5, L), 2)
    trodden(p, [(x, z) for x in range(1, 4) for z in range(0, 2)], salt=741)
    p.fill(1, 0, 2, 3, 0, 4, "bricks")
    p.put(1, 0, 2, "bricks_mossy")
    p.fill(1, 1, 4, 3, 2, 4, "bricks")
    p.put(3, 2, 4, "bricks_cracked")
    for x in (1, 3):
        p.fill(x, 1, 3, x, 2, 3, "minecraft:stone_brick_wall")
    p.put(2, 1, 3, "lantern")
    p.put(2, 2, 4, "chiseled")
    p.fill(0, 3, 2, 4, 3, 4, "stone_slab")
    p.put(1, 1, 2, "minecraft:potted_poppy")
    p.put(3, 1, 2, "minecraft:potted_cornflower")
    p.put(0, 0, 3, "coarse")
    p.put(4, 0, 3, "path")
    return p, "a wayside shrine of stone bricks under a slab roof with a lantern in its niche and flowers before it"


def woodpile():
    """A woodpile at the path's end: split logs stacked between stakes, a chopping block, a sawhorse, chips of coarse
    dirt round them."""
    W, L = 7, 5
    p = end_piece("woodpile", "Woodpile", (W, 4, L), 3)
    trodden(p, [(x, z) for x in range(1, 6) for z in range(0, 5)], salt=751, keys=("coarse", "coarse", "path", "gravel"))
    p.fill(1, 1, 4, 5, 1, 4, "minecraft:spruce_log[axis=x]")
    p.fill(2, 2, 4, 4, 2, 4, "minecraft:spruce_log[axis=x]")
    p.put(3, 3, 4, "minecraft:oak_log[axis=x]")
    for x in (0, 6):
        p.put(x, 0, 4, "coarse")
        p.fill(x, 1, 4, x, 2, 4, "fence")
    p.put(2, 1, 2, "minecraft:oak_log[axis=y]")
    p.put(4, 1, 2, "fence")
    p.put(5, 1, 2, "fence")
    p.put(4, 2, 2, "minecraft:spruce_slab[type=bottom]")
    p.put(5, 2, 2, "minecraft:spruce_slab[type=bottom]")
    return p, "a stack of split logs between two stakes, a chopping block and a sawhorse"


def cart():
    """A well-trodden turning place where the path widens into a round of dirt and gravel, a hand cart parked at its
    east side with a crate, hay, a barrel and a pumpkin, a lantern post on the west."""
    W, L = 11, 8
    p = end_piece("cart", "Turning Place", (W, 4, L), 4)
    trodden(p, disc(4, 4, 3.4, W, L), salt=761, keys=("path", "path", "coarse", "gravel", "path"))
    # the cart: its bed on two wheels (trapdoors on its sides), the shafts resting on the ground toward the round
    p.fill(7, 0, 4, 9, 0, 6, "coarse")
    p.fill(7, 1, 4, 9, 1, 6, "minecraft:spruce_slab[type=top]")
    p.put(6, 1, 5, trapdoor("west"))
    p.put(10, 1, 5, trapdoor("east"))
    p.put(7, 1, 3, "fence")
    p.put(9, 1, 3, "fence")
    p.put(7, 2, 5, "crate")
    p.put(8, 2, 5, "minecraft:hay_block[axis=x]")
    p.put(9, 2, 6, "minecraft:barrel[facing=up,open=false]")
    p.put(8, 2, 6, "minecraft:pumpkin")
    p.put(0, 0, 6, "coarse")
    lantern_post(p, 0, 1, 6)
    return p, "a round of trodden dirt and gravel to turn a cart on, a hand cart parked at its side, a lantern post"


BUILDERS = {"signpost": signpost, "field": field, "bench": bench_tree, "shrine": shrine, "woodpile": woodpile, "cart": cart}


def build_end(name):
    p, description = BUILDERS[name]()
    p.emit(description, ["road_end_in at the middle of the north edge (y 0); laid only by the road planner at the end of a "
                         "street's fade (STR20), never drawn by the jigsaw."])
