"""Check every structure file of the mod for block entity data that does not belong to its block (FIX3) and for
blocks that hang on nothing (PND6a).

Usage:
    python3 tools/check_structures.py                  # every .nbt under common/src (structures, ship templates, Ponder)
    python3 tools/check_structures.py a.nbt [b.nbt ...]
    python3 tools/check_structures.py --vanilla-table  # the vanilla table as JSON (SchemToStructureTest compares it)

A structure template's ``blocks`` entry may carry an ``nbt`` compound, the block entity the template places. Reported:

- **stray**: block entity data on a state that has no block entity (a non-entity block, or one of ours whose rule says
  that state has none);
- **wrong id**: block entity data whose ``id`` is not the block entity that state creates (one block's data copied onto
  another);
- **worldgen**: an entity block whose state creates no block entity, in a template the world generates (anything but
  ``assets/.../ponder``): worldgen leaves a ``DUMMY`` block entity tag at every entity block, and the level chunk then
  logs "Tried to load a block entity for block ... but failed" for it;
- **door** (STR6, only in the world's structure pieces, ``data/.../structure/<group>`` but not ``ships``): a door whose
  approach is blocked. On both sides of every door (the cell one step along its ``facing`` and the cell one step
  against it) the door's two rows must be passable: no block there in the template (the generator writes no air, so
  the cell stays as the terrain leaves it), or a block without a collision box (:func:`passable`); a jigsaw there counts
  as its ``final_state``. A bottom slab on the door's lower row is a step up: then the two rows above it
  must be passable. A side outside the template's box is not judged here (the neighbouring piece's business:
  ``DoorAccess`` checks the placed structures in the layout GameTests).

- **support** (PND6a, every structure of the mod: world pieces, ship templates and Ponder scenes): every attached block
  rests on a block that can hold it and every directional block faces the way it should (:func:`support_problems`):
  ladders, wall torches, wall signs and banners, buttons and levers, lanterns (standing or hanging), bells and
  trapdoors on what holds them; a door's and a bed's two halves match; a chest does not open into a wall; a stair's
  back faces a block, or the next step up of a stair or a roof; plants stand on something; our ship's lanterns, cleats,
  bells, mooring rings, chainplates, mast hoops, railing latches, ratlines, rope coils, the crow's nest, booms, swivel
  guns, name boards and figureheads on what their ``canSurvive`` asks for; our hammocks' and sea cots' halves match; a
  cannon's carriage is whole behind its muzzle and the muzzle does not face a wall; the helm's helmsman and the sail
  winch's crank have room; the stations stand on something. Findings listed in ``tools/support_baseline.txt`` (the
  structures other packages own) are counted, not failed; ``--support-report`` lists them.

The rules: :data:`MOD_RULES` for our blocks (keep in step with each block's ``newBlockEntity``; the registry-backed
``StructureBlockEntityGameTests`` is the authority and checks the same templates in a game) and :data:`VANILLA` for
vanilla's (from ``BlockEntityType``; ``SchemToStructureTest`` compares it with vanilla's registry). Any other block has
no block entity. ``tools/schem_to_structure.py`` runs the same check on every file it writes and refuses a bad one.
Exit code 1 when anything is reported. Standard library only.
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path
from typing import Callable

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
import schem_to_structure as nbt  # noqa: E402  (same folder: the NBT reader)

ROOT = Path(__file__).resolve().parent.parent
SOURCES = ROOT / "common" / "src"
MOD = "pirates_n_ships"

Rule = Callable[[dict], "str | None"]


def always(entity: str) -> Rule:
    return lambda props: entity


def by_property(key: str, value: str, entity: str, otherwise: str | None) -> Rule:
    return lambda props: entity if props.get(key) == value else otherwise


# Our entity blocks: registry path -> rule (block state properties -> block entity id, or None for none).
MOD_RULES: dict[str, Rule] = {
    "captains_almanac": always(f"{MOD}:captains_almanac"),
    "bilge_pump": always(f"{MOD}:bilge_pump"),
    "boarding_plank": always(f"{MOD}:boarding_plank"),
    # the upper half's block entity is an empty PartBlockEntity (FIX3)
    "brig_door": by_property("half", "lower", f"{MOD}:brig_door", f"{MOD}:brig_door_upper"),
    # the rear half's block entity is an empty PartBlockEntity (FIX3)
    "cannon": by_property("part", "front", f"{MOD}:cannon", f"{MOD}:cannon_rear"),
    "capstan": always(f"{MOD}:capstan"),
    "cargo_barrel": always(f"{MOD}:cargo_container"),
    "cargo_crate": always(f"{MOD}:cargo_container"),
    "chainplate": always(f"{MOD}:net_fitting"),
    "cleat": always(f"{MOD}:cleat"),
    "flagpole": always(f"{MOD}:flagpole"),
    "harbor_desk": always(f"{MOD}:harbor_desk"),
    "helm": always(f"{MOD}:helm"),
    "map_tile": always(f"{MOD}:map_tile"),
    # NB2: the anchor counts the postings, the other three parts carry an empty PartBlockEntity (FIX3)
    "market_notice_board": by_property("part", "bottom_left", f"{MOD}:market_notice_board", f"{MOD}:market_notice_board_part"),
    "mast_hoop": always(f"{MOD}:net_fitting"),
    "mooring_ring": always(f"{MOD}:mooring_ring"),
    "nameplate": always(f"{MOD}:nameplate"),
    "pantry": always(f"{MOD}:pantry"),
    "ratline_net_cell": always(f"{MOD}:ratline_net_cell"),
    # RL5: a railing latch's net end (the railing itself never carries a block entity)
    "railing_latch": always(f"{MOD}:net_fitting"),
    "sea_chest": always(f"{MOD}:sea_chest"),
    # a BedBlock without vanilla's BedBlockEntity: an entity block with no block entity, never in a generated structure
    "sea_cot": lambda props: None,
    "ships_bell": always(f"{MOD}:ships_bell"),
    "swivel_gun": always(f"{MOD}:swivel_gun"),
    "water_barrel": always(f"{MOD}:water_barrel"),
    "yard": always(f"{MOD}:yard"),
}

COLOURS = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple",
           "blue", "brown", "green", "red", "black"]
WOODS = ["oak", "spruce", "birch", "acacia", "cherry", "jungle", "dark_oak", "crimson", "warped", "mangrove", "bamboo"]
HEADS = ["skeleton_skull", "skeleton_wall_skull", "wither_skeleton_skull", "wither_skeleton_wall_skull", "zombie_head",
         "zombie_wall_head", "player_head", "player_wall_head", "creeper_head", "creeper_wall_head", "dragon_head",
         "dragon_wall_head", "piglin_head", "piglin_wall_head"]

# Vanilla 1.21.1 entity blocks: block path -> the block entity type path every state creates (BlockEntityType's
# registrations), None for one that creates none (the moving piston's comes from a static factory, not newBlockEntity).
VANILLA: dict[str, str | None] = {
    "furnace": "furnace", "chest": "chest", "trapped_chest": "trapped_chest", "ender_chest": "ender_chest",
    "jukebox": "jukebox", "dispenser": "dispenser", "dropper": "dropper", "spawner": "mob_spawner",
    "moving_piston": None, "brewing_stand": "brewing_stand", "enchanting_table": "enchanting_table",
    "end_portal": "end_portal", "beacon": "beacon", "daylight_detector": "daylight_detector", "hopper": "hopper",
    "comparator": "comparator", "structure_block": "structure_block", "end_gateway": "end_gateway",
    "command_block": "command_block", "chain_command_block": "command_block", "repeating_command_block": "command_block",
    "shulker_box": "shulker_box", "conduit": "conduit", "barrel": "barrel", "smoker": "smoker",
    "blast_furnace": "blast_furnace", "lectern": "lectern", "bell": "bell", "jigsaw": "jigsaw", "campfire": "campfire",
    "soul_campfire": "campfire", "bee_nest": "beehive", "beehive": "beehive", "sculk_sensor": "sculk_sensor",
    "calibrated_sculk_sensor": "calibrated_sculk_sensor", "sculk_catalyst": "sculk_catalyst",
    "sculk_shrieker": "sculk_shrieker", "chiseled_bookshelf": "chiseled_bookshelf",
    "suspicious_sand": "brushable_block", "suspicious_gravel": "brushable_block", "decorated_pot": "decorated_pot",
    "crafter": "crafter", "trial_spawner": "trial_spawner", "vault": "vault",
    **{f"{w}_sign": "sign" for w in WOODS}, **{f"{w}_wall_sign": "sign" for w in WOODS},
    **{f"{w}_hanging_sign": "hanging_sign" for w in WOODS}, **{f"{w}_wall_hanging_sign": "hanging_sign" for w in WOODS},
    **{h: "skull" for h in HEADS},
    **{f"{c}_banner": "banner" for c in COLOURS}, **{f"{c}_wall_banner": "banner" for c in COLOURS},
    **{f"{c}_shulker_box": "shulker_box" for c in COLOURS},
    **{f"{c}_bed": "bed" for c in COLOURS},
}


def entity_of(name: str, props: dict) -> tuple[bool, str | None]:
    """(is an entity block, the block entity id its state creates or None)."""
    namespace, _, path = name.partition(":")
    if namespace == MOD and path in MOD_RULES:
        return True, MOD_RULES[path](props)
    if namespace == "minecraft" and path in VANILLA:
        return True, None if VANILLA[path] is None else "minecraft:" + VANILLA[path]
    return False, None


# STR6: blocks without a collision box that may stand on a door's approach (carpets, plates, torches, plants, signs,
# banners, rails, buttons, snow of one layer); cobwebs have none but hold a walker fast, so they count as blocking.
PASSABLE_PARTS = ("carpet", "pressure_plate", "torch", "rail", "button", "_sign", "banner", "lever", "tripwire",
                  "redstone_wire", "short_grass", "fern", "dead_bush", "sapling", "dandelion", "poppy", "orchid",
                  "allium", "azure_bluet", "tulip", "oxeye_daisy", "cornflower", "lily_of_the_valley", "vine",
                  "seagrass")
PASSABLE_BLOCKS = {"minecraft:air", "minecraft:cave_air", "minecraft:water", "minecraft:light", "minecraft:structure_void"}
STEP_BLOCKS = ("_slab",)
DOOR_SIDES = {"north": (0, -1), "south": (0, 1), "east": (1, 0), "west": (-1, 0)}


def passable(name: str | None, props: dict) -> bool:
    """Whether a walker passes through this block: nothing (None), air or water, or a block without a collision box."""
    if name is None or name in PASSABLE_BLOCKS:
        return True
    if name == "minecraft:snow":
        return props.get("layers", "1") == "1"
    path = name.partition(":")[2]
    return name.startswith("minecraft:") and any(part in path for part in PASSABLE_PARTS) and "hanging" not in path


def is_step(name: str | None, props: dict) -> bool:
    """A bottom slab: a half-block step a walker climbs (a stair's collision box reaches the full block)."""
    return name is not None and name.endswith(STEP_BLOCKS) and props.get("type", props.get("half")) == "bottom"


def checks_doors(path: Path) -> bool:
    """The world's structure pieces (``data/<ns>/structure/<group>/``), not the ship templates nor Ponder scenes."""
    parts = path.parts
    return ("data" in parts and "structure" in parts and "ships" not in parts and "ponder" not in parts)


def door_problems(tags: dict) -> list[str]:
    """STR6: every door's approach on both sides is passable (see the module comment, **door**)."""
    size = [v.value for v in tags["size"].value]
    cells = template_cells(tags)
    problems = []
    for (x, y, z), (name, props) in sorted(cells.items(), key=lambda c: (c[0][1], c[0][2], c[0][0])):
        if not name.endswith("_door") or props.get("half") != "lower" or "facing" not in props:
            continue
        dx, dz = DOOR_SIDES[props["facing"]]
        for sign in (1, -1):
            cx, cz = x + dx * sign, z + dz * sign
            if not (0 <= cx < size[0] and 0 <= cz < size[2]):
                continue
            low = cells.get((cx, y, cz), (None, {}))
            rows = (y, y + 1)
            if is_step(*low):
                rows = (y + 1, y + 2)
            blocked = [(r, cells[(cx, r, cz)][0]) for r in rows if not passable(*cells.get((cx, r, cz), (None, {})))]
            if blocked:
                side = "facing" if sign == 1 else "behind"
                what = ", ".join(f"{n} at y {r}" for r, n in blocked)
                problems.append(f"[{x}, {y}, {z}] {name}[facing={props['facing']}]: the cell {side} it [{cx}, {cz}] is "
                                f"blocked ({what})")
    return problems


# ---------------------------------------------------------------- support (PND6a)
# The support rule (module comment, **support**): every attached block rests on a block that can hold it, every
# directional block faces the way it should. Modelled on each block's own ``canSurvive`` (vanilla 1.21.1 and ours:
# CleatBlock, ShipLanternBlock, ShipsBellBlock, ChainplateBlock, MastHoopBlock, RailingLatchBlock, RatlinesBlock,
# RopeCoilBlock, NameBoardBlock, SwivelGunBlock, BoomBlock, CrowsNestBlock, FlagPedestalBlock) without a block registry:
# a block's faces are judged from its name (:func:`face_sturdy`, :func:`center_support`), which is exact for the blocks
# the mod's structures are built from and errs toward "holds" for anything exotic.

EMPTY = {"minecraft:air", "minecraft:cave_air", "minecraft:void_air", "minecraft:water", "minecraft:structure_void",
         "minecraft:light"}
FULL_SUFFIXES = ("_planks", "_block", "_mosaic", "_log", "_wood", "_stem", "_hyphae", "_lamp", "_ore", "_leaves",
                 "_bricks", "_tiles", "_terracotta", "_concrete", "_wool")
NONFULL_PARTS = ("slab", "stairs", "fence", "_wall", "pane", "bars", "chain", "door", "carpet", "torch", "lantern",
                 "button", "lever", "ladder", "sign", "banner", "_bed", "chest", "rail", "pressure_plate", "sapling",
                 "flower", "seagrass", "kelp", "vine", "candle", "pot", "head", "skull", "campfire", "anvil", "bell",
                 "cake", "scaffolding", "lectern", "brewing_stand", "hopper", "cauldron", "grindstone", "stonecutter",
                 "enchanting_table", "snow", "dirt_path", "farmland", "conduit", "bamboo", "sugar_cane", "cactus",
                 "coral", "pickle", "lily", "short_grass", "tall_grass", "fern", "bush", "tulip", "poppy",
                 "dandelion", "orchid", "allium", "bluet", "daisy", "cornflower", "mushroom", "cobweb", "tripwire",
                 "redstone_wire", "repeater", "comparator", "daylight", "end_rod", "lightning_rod", "cluster", "_bud",
                 "dripleaf", "azalea", "spore", "roots", "sprouts", "fungus", "rose", "peony", "lilac", "sunflower",
                 "berry", "wheat", "carrots", "potatoes", "beetroots", "composter", "lichen", "vein", "frogspawn",
                 "egg", "heavy_core", "pointed_dripstone")
# ours that are whole blocks (the rest of ours is shaped)
MOD_FULL = ("hull_patch", "cargo_crate", "cargo_barrel", "water_barrel")
HORIZONTAL = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0)}
OPPOSITE = {"north": "south", "south": "north", "east": "west", "west": "east", "up": "down", "down": "up"}
STEP3 = {**HORIZONTAL, "up": (0, 1, 0), "down": (0, -1, 0)}


def _path(name: str) -> str:
    return name.partition(":")[2]


def is_empty(name: str | None) -> bool:
    return name is None or name in EMPTY


def is_full(name: str | None) -> bool:
    """A whole block: every face sturdy."""
    if is_empty(name):
        return False
    path = _path(name)
    if name.startswith(MOD + ":"):
        return path.endswith(MOD_FULL)
    if path.endswith(FULL_SUFFIXES):
        return True
    return not any(part in path for part in NONFULL_PARTS)


def is_mod(name: str | None, *suffixes: str) -> bool:
    """One of our blocks whose path is one of ``suffixes`` or ends with ``_<suffix>`` (a wood family member)."""
    if name is None or not name.startswith(MOD + ":"):
        return False
    path = _path(name)
    return any(path == s or path.endswith("_" + s) for s in suffixes)


def is_fence(name: str | None) -> bool:
    return name is not None and name.startswith("minecraft:") and name.endswith("_fence")


def is_wall(name: str | None) -> bool:
    return name is not None and name.startswith("minecraft:") and name.endswith("_wall")


def is_mast(name: str | None) -> bool:
    """SailingBlocks.MASTS: logs and wooden fences."""
    if name is None or not name.startswith("minecraft:"):
        return False
    path = _path(name)
    return path.endswith(("_log", "_wood", "_stem", "_hyphae")) or (is_fence(name) and path != "nether_brick_fence")


def is_anchor(name: str | None) -> bool:
    """RiggingContent.RATLINES_ANCHORS: fences, walls, our railings, bulwarks, yards and the crow's nest."""
    return is_fence(name) or is_wall(name) or is_mod(name, "railing", "bulwark", "yard", "crows_nest")


def is_railing(name: str | None) -> bool:
    """A RailingBlock (the railing and its solid variant, the bulwark)."""
    return is_mod(name, "railing", "bulwark")


def face_sturdy(cell, face: str) -> bool:
    """Whether the block's ``face`` (north/south/east/west/up/down) is sturdy (``isFaceSturdy``, full support)."""
    name, props = cell
    if is_full(name):
        return True
    if name is None:
        return False
    path = _path(name)
    if path.endswith("_slab"):
        kind = props.get("type", "bottom")
        return kind == "double" or (kind == "top" and face == "up") or (kind == "bottom" and face == "down")
    if path.endswith("_stairs"):
        half = props.get("half", "bottom")
        return face == props.get("facing") or (half == "bottom" and face == "down") or (half == "top" and face == "up")
    if path.endswith("_trapdoor") and props.get("open") == "false":
        half = props.get("half", "bottom")
        return (half == "top" and face == "up") or (half == "bottom" and face == "down")
    return False


def center_support(cell, face: str) -> bool:
    """``Block.canSupportCenter``: the middle of the block's ``face`` (up or down) holds a lantern or a torch."""
    name, props = cell
    if face_sturdy(cell, face):
        return True
    if name is None:
        return False
    path = _path(name)
    if is_fence(name) or is_wall(name) or path in ("iron_bars", "chain") or path.endswith("_pane") or path == "glass_pane":
        return path != "chain" or props.get("axis", "y") == "y"
    # RAIL3: a lantern stands on a railing post or hangs under a railing
    if is_railing(name):
        return face == "down" or any(props.get(k) == "true" for k in ("post_ne", "post_nw", "post_se", "post_sw"))
    return False


TERRAIN = ("minecraft:dirt", {})


def support_problems(tags: dict, terrain: bool = False) -> list[str]:
    """The support rule over one template: one line per finding. With ``terrain`` (the world's structure pieces) a
    cell the template leaves empty on its foundation row (y 0) is the ground the piece stands on, and holds."""
    size = [v.value for v in tags["size"].value]
    cells = template_cells(tags)

    def inside(p):
        return all(0 <= p[i] < size[i] for i in range(3))

    def at(p):
        if p not in cells and terrain and p[1] <= 0:
            return TERRAIN
        return cells.get(p, (None, {}))

    def step(p, d, n=1):
        dx, dy, dz = STEP3[d]
        return p[0] + dx * n, p[1] + dy * n, p[2] + dz * n

    problems = []

    def need(p, cell, ok: bool, what: str, toward=None):
        """Report ``what`` unless ``ok``; a support cell outside the template's box is not judged here."""
        if ok or (toward is not None and not inside(toward)):
            return
        name, props = cell
        state = name + ("[" + ",".join(f"{k}={props[k]}" for k in sorted(props)) + "]" if props else "")
        problems.append(f"{list(p)} {state}: {what}")

    def holds(p, d, test, what, cell):
        """The neighbour of ``p`` toward ``d`` passes ``test``."""
        q = step(p, d)
        need(p, cell, test(at(q)), f"{what} ({d} of it: {at(q)[0] or 'nothing'})", q)

    def free(p, d, cell, what):
        q = step(p, d)
        need(p, cell, passable(*at(q)) and passable(*at(step(q, "up"))), f"{what} ({d} of it is blocked: "
             f"{at(q)[0] if not passable(*at(q)) else at(step(q, 'up'))[0]})", q)

    for p, cell in sorted(cells.items(), key=lambda c: (c[0][1], c[0][2], c[0][0])):
        name, props = cell
        if is_empty(name):
            continue
        path = _path(name)
        facing = props.get("facing")
        back = OPPOSITE.get(facing) if facing in HORIZONTAL else None
        vanilla = name.startswith("minecraft:")
        if vanilla:
            if path == "ladder" or path.endswith("wall_torch") or path in ("wall_torch",):
                holds(p, back, lambda c: face_sturdy(c, facing), "hangs on nothing that holds it", cell)
            elif path.endswith("_wall_sign") or path.endswith("_wall_banner") or path.endswith("_wall_head") \
                    or path.endswith("_wall_skull") or path.endswith("_wall_hanging_sign"):
                holds(p, back, lambda c: not is_empty(c[0]), "hangs on nothing", cell)
            elif path in ("torch", "soul_torch", "redstone_torch"):
                holds(p, "down", lambda c: center_support(c, "up"), "stands on nothing that holds it", cell)
            elif path.endswith("_sign") and "hanging" not in path or path.endswith("_banner"):
                holds(p, "down", lambda c: not is_empty(c[0]), "stands on nothing", cell)
            elif path.endswith("_hanging_sign"):
                holds(p, "up", lambda c: not is_empty(c[0]), "hangs from nothing", cell)
            elif path.endswith("_button") or path == "lever":
                face = props.get("face", "wall")
                if face == "wall":
                    holds(p, back, lambda c: face_sturdy(c, facing), "is fixed to nothing that holds it", cell)
                else:
                    d = "down" if face == "floor" else "up"
                    holds(p, d, lambda c, d=d: face_sturdy(c, OPPOSITE[d]), "is fixed to nothing that holds it", cell)
            elif path in ("lantern", "soul_lantern"):
                if props.get("hanging") == "true":
                    holds(p, "up", lambda c: center_support(c, "down"), "hangs from nothing that holds it", cell)
                else:
                    holds(p, "down", lambda c: center_support(c, "up"), "stands on nothing that holds it", cell)
            elif path == "bell":
                attach = props.get("attachment", "floor")
                if attach == "floor":
                    holds(p, "down", lambda c: face_sturdy(c, "up"), "stands on nothing that holds it", cell)
                elif attach == "ceiling":
                    holds(p, "up", lambda c: face_sturdy(c, "down"), "hangs from nothing that holds it", cell)
                else:
                    ends = [not is_empty(at(step(p, d))[0]) for d in (facing, back)]
                    need(p, cell, all(ends) if attach == "double_wall" else any(ends), "its beam rests on nothing")
            elif path.endswith("_trapdoor"):
                # vanilla's trapdoors need no support; one that touches nothing at all floats
                need(p, cell, any(not is_empty(at(step(p, d))[0]) for d in STEP3), "touches nothing (it floats)")
            elif path.endswith("_door"):
                other = step(p, "up" if props.get("half") == "lower" else "down")
                o_name, o_props = at(other)
                match = o_name == name and all(o_props.get(k) == props.get(k) for k in ("facing", "hinge", "open")) \
                    and o_props.get("half") != props.get("half")
                need(p, cell, match, f"its other half is missing or does not match ({o_name or 'nothing'})", other)
                if props.get("half") == "lower":
                    holds(p, "down", lambda c: face_sturdy(c, "up"), "stands on nothing that holds it", cell)
            elif path.endswith("_bed"):
                _pair(p, cell, at, step, need)
            elif path in ("chest", "trapped_chest") and facing in HORIZONTAL:
                q = step(p, facing)
                need(p, cell, not is_full(at(q)[0]), f"opens into a wall ({at(q)[0]})", q)
            elif path.endswith("_stairs") and facing in HORIZONTAL:
                # its back against a block, the next step of a stair or a roof course behind and above (below for an
                # upside-down one), a row of stairs side by side facing the same way (a pew, a bench, a counter), or a chair
                q = step(p, facing)
                diag = step(q, "up" if props.get("half", "bottom") == "bottom" else "down")
                side = [d for d in HORIZONTAL if d not in (facing, back)]
                row = any(_path(at(step(p, d))[0] or ":").endswith("_stairs") and at(step(p, d))[1].get("facing") == facing
                          and at(step(p, d))[1].get("half") == props.get("half") for d in side)
                # a chair: its seat faces a table (a block that is not whole) and its back stands free
                front = at(step(p, back))[0]
                chair = not is_empty(front) and not is_full(front) and props.get("half", "bottom") == "bottom"
                need(p, cell, not is_empty(at(q)[0]) or not is_empty(at(diag)[0]) or row or chair,
                     "its back faces nothing (no wall, stair or step behind it)", q)
            elif path in ("seagrass", "kelp", "kelp_plant", "short_grass", "fern", "dead_bush", "sugar_cane") \
                    or path.endswith(("_sapling", "_tulip", "_carpet", "_pressure_plate")) or path in (
                    "poppy", "dandelion", "cornflower", "allium", "azure_bluet", "oxeye_daisy", "lily_of_the_valley",
                    "rail", "flower_pot"):
                holds(p, "down", lambda c: not is_empty(c[0]), "stands on nothing", cell)
            elif path in ("tall_seagrass", "tall_grass", "large_fern", "rose_bush", "peony", "lilac", "sunflower"):
                if props.get("half") == "upper":
                    holds(p, "down", lambda c: c[0] == name and c[1].get("half") == "lower", "has no lower half", cell)
                else:
                    holds(p, "down", lambda c: not is_empty(c[0]), "stands on nothing", cell)
            continue
        # ours
        face = props.get("face")
        if is_mod(name, "ship_lantern"):
            if face == "floor":
                holds(p, "down", lambda c: center_support(c, "up"), "stands on nothing that holds it", cell)
            elif face == "ceiling":
                holds(p, "up", lambda c: center_support(c, "down"), "hangs from nothing that holds it", cell)
            else:
                holds(p, back, lambda c: face_sturdy(c, facing), "hangs on nothing that holds it", cell)
        elif is_mod(name, "cleat"):
            d = back if face == "wall" else ("down" if face == "floor" else "up")
            holds(p, d, lambda c, d=d: face_sturdy(c, OPPOSITE[d]) or is_mast(c[0]),
                  "is fixed to nothing that holds it", cell)
        elif is_mod(name, "ships_bell"):
            if face == "floor":
                holds(p, "down", lambda c: center_support(c, "up"), "stands on nothing that holds it", cell)
            else:
                holds(p, back, lambda c: face_sturdy(c, facing), "hangs on nothing that holds it", cell)
        elif is_mod(name, "mooring_ring"):
            d = back if face == "wall" else ("down" if face == "floor" else "up")
            holds(p, d, lambda c: not is_empty(c[0]), "is fixed to nothing", cell)
        elif is_mod(name, "chainplate"):
            d = back if face == "wall" else "down"
            need(p, cell, face != "ceiling", "a chainplate never hangs from a ceiling")
            holds(p, d, lambda c, d=d: face_sturdy(c, OPPOSITE[d]) or is_anchor(c[0]), "is fixed to nothing that holds it",
                  cell)
        elif is_mod(name, "mast_hoop"):
            holds(p, back, lambda c: face_sturdy(c, facing) or is_anchor(c[0]), "is round no mast", cell)
        elif is_mod(name, "railing_latch"):
            holds(p, "down", lambda c: is_railing(c[0]) and c[1].get(facing) == "true",
                  f"sits on no railing with a {facing} edge", cell)
        elif is_mod(name, "ratlines"):
            behind = at(step(p, back)) if back else (None, {})
            below = at(step(p, "down"))
            if props.get("kind") == "wall":
                need(p, cell, face_sturdy(behind, facing) or is_anchor(behind[0]), "a hung net with nothing behind it",
                     step(p, back))
            else:
                previous = at(step(step(p, "down"), back)) if back else (None, {})
                front = at(step(p, facing)) if facing in HORIZONTAL else (None, {})
                need(p, cell, center_support(below, "up") or is_anchor(below[0]) or is_mod(below[0], "ratlines")
                     or (is_mod(previous[0], "ratlines") and previous[1].get("kind") == "slope"
                         and previous[1].get("facing") == facing)
                     or face_sturdy(front, back) or is_anchor(front[0]), "a sloped net that rests on nothing")
        elif is_mod(name, "rope_coil", "flag_pedestal"):
            holds(p, "down", lambda c: face_sturdy(c, "up"), "stands on nothing that holds it", cell)
        elif is_mod(name, "crows_nest"):
            holds(p, "down", lambda c: center_support(c, "up"), "stands on nothing that holds it", cell)
        elif is_mod(name, "boom"):
            holds(p, back, lambda c: is_mast(c[0]) or face_sturdy(c, facing), "is fixed to no mast", cell)
        elif is_mod(name, "swivel_gun"):
            holds(p, "down", lambda c: face_sturdy(c, "up") or is_fence(c[0]) or is_wall(c[0]) or is_railing(c[0])
                  or _path(c[0] or ":") in ("iron_bars", "brig_bars"), "stands on no mount", cell)
        elif is_mod(name, "nameplate"):
            holds(p, back, lambda c: face_sturdy(c, facing), "is fixed to nothing that holds it", cell)
        elif name.startswith(MOD + ":figurehead_"):
            holds(p, back, lambda c: not is_empty(c[0]), "faces away from no bow (nothing behind it)", cell)
        elif is_mod(name, "hammock", "sea_cot"):
            _pair(p, cell, at, step, need)
        elif is_mod(name, "cannon") and facing in HORIZONTAL:
            if props.get("part") == "front":
                rear = at(step(p, back))
                need(p, cell, rear[0] == name and rear[1].get("part") == "rear" and rear[1].get("facing") == facing,
                     f"its carriage's rear half is not behind it ({rear[0] or 'nothing'})", step(p, back))
                muzzle = step(p, facing)
                need(p, cell, not is_full(at(muzzle)[0]), f"its muzzle faces a wall ({at(muzzle)[0]})", muzzle)
        elif is_mod(name, "helm") and facing in HORIZONTAL:
            free(p, facing, cell, "its helmsman has no room behind it")
        elif is_mod(name, "sail_winch") and facing in HORIZONTAL:
            free(p, facing, cell, "its crank side has no room to work it")
        if is_mod(name, "helm", "sail_winch", "capstan", "oar_bench", "cannon", "bilge_pump"):
            holds(p, "down", lambda c: not is_empty(c[0]), "stands on nothing", cell)
    return problems


def _pair(p, cell, at, step, need):
    """A bed-like block (vanilla beds, our hammock and sea cot): its foot and head lie one block apart along ``facing``."""
    name, props = cell
    facing = props.get("facing")
    if facing not in HORIZONTAL:
        return
    head = props.get("part") == "head"
    other = step(p, OPPOSITE[facing] if head else facing)
    o_name, o_props = at(other)
    match = o_name == name and o_props.get("facing") == facing and o_props.get("part") == ("foot" if head else "head")
    need(p, cell, match, f"its {'foot' if head else 'head'} is missing or does not match ({o_name or 'nothing'})", other)


def template_cells(tags: dict) -> dict:
    """{(x, y, z): (name, props)} of a template's blocks; a jigsaw counts as its ``final_state``."""
    palette = tags["palettes"].value[0].value if "palettes" in tags else tags["palette"].value
    states = []
    for entry in palette:
        e = entry.value
        props = {k: v.value for k, v in e["Properties"].value.items()} if "Properties" in e else {}
        states.append((e["Name"].value, props))
    cells = {}
    for block in tags.get("blocks", nbt.Tag(nbt.LIST, [])).value:
        b = block.value
        pos = tuple(p.value for p in b["pos"].value)
        name, props = states[b["state"].value]
        if name == "minecraft:jigsaw" and "nbt" in b and "final_state" in b["nbt"].value:
            final = b["nbt"].value["final_state"].value
            fname, _, rest = final.partition("[")
            fprops = dict(kv.split("=", 1) for kv in rest.rstrip("]").split(",") if "=" in kv)
            name, props = (fname if ":" in fname else "minecraft:" + fname), fprops
        cells[pos] = (name, props)
    return cells


# Known support findings outside the Ponder sets of PND6a (one "<path relative to the repository>: <finding>" per line):
# reported by the packages that own those structures, not failing the build. A finding not listed fails it; a listed one
# that is gone is reported so its line can go.
SUPPORT_BASELINE = Path(__file__).resolve().parent / "support_baseline.txt"


def support_baseline() -> set[str]:
    if not SUPPORT_BASELINE.exists():
        return set()
    return {line.rstrip("\n") for line in SUPPORT_BASELINE.read_text(encoding="utf-8").splitlines()
            if line.strip() and not line.startswith("#")}


def generated_by_worldgen(path: Path) -> bool:
    """Ponder scene templates (assets/.../ponder) are only ever loaded by Ponder, never placed by worldgen."""
    return "ponder" not in path.parts or "assets" not in path.parts


def check_root(root: nbt.Tag, worldgen: bool = True) -> list[str]:
    """Problems of one structure template compound (see the module comment)."""
    tags = root.value
    palettes = []
    if "palettes" in tags:
        palettes = [p.value for p in tags["palettes"].value]
    elif "palette" in tags:
        palettes = [tags["palette"].value]
    problems = []
    for palette in palettes:
        states = []
        for entry in palette:
            e = entry.value
            props = {k: v.value for k, v in e["Properties"].value.items()} if "Properties" in e else {}
            states.append((e["Name"].value, props))
        for block in tags.get("blocks", nbt.Tag(nbt.LIST, [])).value:
            b = block.value
            name, props = states[b["state"].value]
            pos = [p.value for p in b["pos"].value]
            state = name + ("[" + ",".join(f"{k}={props[k]}" for k in sorted(props)) + "]" if props else "")
            entity_block, expected = entity_of(name, props)
            data = b.get("nbt")
            given = data.value["id"].value if data is not None and "id" in data.value else None
            if data is not None and expected is None:
                problems.append(f"{pos} {state}: stray block entity data {given} (this state has no block entity)")
            elif data is not None and given != expected:
                problems.append(f"{pos} {state}: block entity data {given}, but this state's block entity is {expected}")
            elif entity_block and expected is None and worldgen:
                problems.append(f"{pos} {state}: an entity block without a block entity in a generated structure "
                                f"(worldgen logs a failed block entity load)")
    return problems


def check_file(path: Path) -> list[str]:
    root = nbt.read_nbt(path.read_bytes())
    problems = check_root(root, generated_by_worldgen(path))
    if checks_doors(path.resolve()):
        problems += door_problems(root.value)
    return problems + [SUPPORT + p for p in support_problems(root.value, terrain=checks_doors(path.resolve()))]


SUPPORT = "support: "


def relative(path: Path) -> str:
    try:
        return path.resolve().relative_to(ROOT).as_posix()
    except ValueError:
        return path.as_posix()


def all_files() -> list[Path]:
    return sorted(p for p in SOURCES.rglob("*.nbt") if "build" not in p.relative_to(SOURCES).parts)


def main(argv: list[str]) -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("files", nargs="*", type=Path, help="structure files (default: every .nbt under common/src)")
    parser.add_argument("--vanilla-table", action="store_true", help="print the vanilla table as JSON and exit")
    parser.add_argument("--support-report", action="store_true", help="also list the known support findings")
    args = parser.parse_args(argv)
    if args.vanilla_table:
        print(json.dumps({f"minecraft:{k}": None if v is None else f"minecraft:{v}" for k, v in sorted(VANILLA.items())},
                         indent=1))
        return 0
    files = args.files or all_files()
    baseline = support_baseline()
    seen = set()
    known = 0
    bad = 0
    entities = 0
    for path in files:
        problems = []
        for problem in check_file(path):
            line = f"{relative(path)}: {problem}"
            if problem.startswith(SUPPORT) and line in baseline:
                seen.add(line)
                known += 1
                if args.support_report:
                    print(f"known {line}")
                continue
            problems.append(problem)
        root = nbt.read_nbt(path.read_bytes()).value
        entities += sum(1 for b in root.get("blocks", nbt.Tag(nbt.LIST, [])).value if "nbt" in b.value)
        for problem in problems:
            print(f"{path}: {problem}")
        bad += bool(problems)
    if not args.files:
        for line in sorted(baseline - seen):
            print(f"fixed (remove from {SUPPORT_BASELINE.name}): {line}")
    print(f"{len(files)} structure files, {entities} block entities, {bad} with problems, {known} known support "
          f"findings ({SUPPORT_BASELINE.name})")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
