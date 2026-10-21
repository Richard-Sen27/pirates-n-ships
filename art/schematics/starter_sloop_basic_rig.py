"""SHIP5: gives the human's basic starter sloop (``starter_sloop_basic.schem``, hand-built, no generator) a jib.

The basic sloop is the human's own WorldEdit schematic and has no generator, so this script patches the three cells a
jib needs into it, in place and idempotently (running it again changes nothing), the way TPL3 rigged the starter
sloop's jib: the head cleat right above the upper yard [4, 17, 12], the clew cleat right below the lower yard
[4, 9, 12] (both on the mast's fore face, in the yards' column; F5b's clew search passes the yard blocks), the tack
cleat on the bowsprit one block in from its tip [4, 7, 1]: 0.5 x 8 x 11 = 44 blocks². The template definition names
the stay (``ShipTemplates.STARTER_SLOOP_BASIC``), so it is rigged when the ship is placed. Nothing else changes: the
basic sloop keeps her square sail (9 and 7 long, 6 apart) and stays the cheap ship. Then convert as usual:
``python3 tools/schem_to_structure.py art/schematics/starter_sloop_basic.schem``.
"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent.parent
sys.path.insert(0, str(ROOT / "tools"))
from schem_to_structure import BYTE_ARRAY, INT, Tag, decode_varints, read_nbt, write_nbt  # noqa: E402

SCHEM = Path(__file__).resolve().parent / "starter_sloop_basic.schem"
CELLS = {
    (4, 17, 12): "pirates_n_ships:cleat[face=wall,facing=north]",
    (4, 9, 12): "pirates_n_ships:cleat[face=wall,facing=north]",
    (4, 7, 1): "pirates_n_ships:cleat[face=floor,facing=north]",
}
# what the cells may hold before: air (the first run) or the cleat itself (a later one)
BEFORE = "minecraft:air"


def encode_varints(values):
    out = bytearray()
    for v in values:
        while True:
            b = v & 0x7F
            v >>= 7
            if v:
                out.append(b | 0x80)
            else:
                out.append(b)
                break
    return bytes(out)


def main():
    root = read_nbt(SCHEM.read_bytes())
    tags = root.value["Schematic"].value if "Schematic" in root.value else root.value
    width, height, length = (int(tags[k].value) for k in ("Width", "Height", "Length"))
    if "Blocks" in tags:
        palette_tag, data_key, holder = tags["Blocks"].value["Palette"], "Data", tags["Blocks"].value
    else:
        palette_tag, data_key, holder = tags["Palette"], "BlockData", tags
    palette = {state: int(index.value) for state, index in palette_tag.value.items()}
    by_id = {v: k for k, v in palette.items()}
    ids = decode_varints(bytes(b & 0xFF for b in holder[data_key].value), width * height * length)
    changed = 0
    for (x, y, z), state in CELLS.items():
        i = (y * length + z) * width + x
        current = by_id[ids[i]]
        if current == state:
            continue
        assert current == BEFORE, ((x, y, z), current)
        if state not in palette:
            palette[state] = len(palette)
            palette_tag.value[state] = Tag(INT, palette[state])
        ids[i] = palette[state]
        changed += 1
    if changed:
        data = encode_varints(ids)
        holder[data_key] = Tag(BYTE_ARRAY, data)
        if "PaletteMax" in tags:
            tags["PaletteMax"] = Tag(INT, len(palette))
        SCHEM.write_bytes(write_nbt(root))
    print(f"{SCHEM.name}: {changed} cells changed")


if __name__ == "__main__":
    main()
