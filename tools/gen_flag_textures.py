#!/usr/bin/env python3
"""Cloth textures for flags (work packages E1c, F6). Reuses the palette and helpers of
gen_placeholder_textures.py (not edited here).

Run (from the repository root, with the venv described in gen_placeholder_textures.py):
    tools/.venv/bin/python tools/gen_flag_textures.py            # write every texture
    tools/.venv/bin/python tools/gen_flag_textures.py --list     # print the names

The flag items are hand-made 3D models (ART1b) and need no sprite; ART1c removed the item sprites.
Block textures (32x16): block/flag_<kind>.png, the cloth on the flagpole (FlagClothModel). The cloth is 24 model
pixels long and 16 high, mapped 1:1 (square pixels):
    columns  0..23  the cloth, column 0 at the pole's center, column 23 at the tip. Columns 0..1 sit inside the
                    pole and are never seen; column 2 is the dark hoist edge against the pole; 3..23 the field.
    columns 24..31  an edge swatch in the cloth's base color, sampled by the thin top and bottom edges.
The front face shows the texture as drawn (hoist on the left), the back face mirrors it.
Device textures (FLG4, 32x16, same layout): block/flag_<kind>_device.png for the merchant, navy and Jolly Roger flags,
the faction's device alone (the plain cloth's own pixels where the device is, everything else transparent). The
renderer draws a customised faction flag as the custom cloth in its banner's colour, the banner's patterns, then this.
Cloth finish (ART3, `finish`, applied over every design): a plain weave over the field (alternate texels a little
lighter and darker, plus a faint thread variation per row and column), a canvas heading tape on the hoist column
(column 2) with two dark grommets, a stitch line along column 3 (every other row darker), and a frayed fly: a few
texels of the tip column (23) are transparent, the column before them a shade darker. The renderer
(FlagClothRenderer, FlagRipple) draws the cloth in eight 3-column strips that ripple.
Deterministic, and honors tools/protected_textures.txt like the base script.
"""
import argparse
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from gen_placeholder_textures import CLEAR, P, TEX, Canvas, protected  # noqa: E402

W, H = 32, 16
HOIST = 2          # dark hoist column
F0, F1 = 3, 23     # field columns
SWATCH = 24        # first edge swatch column


class Cloth(Canvas):
    """A 32x16 canvas with the cloth layout above."""

    def __init__(self, base, hoist="wood_d"):
        self.img = Image.new("RGBA", (W, H), CLEAR)
        self.rect(0, 0, F1, H - 1, base)
        self.rect(0, 0, HOIST, H - 1, hoist)
        self.rect(SWATCH, 0, W - 1, H - 1, base)

    def px(self, x, y, c):
        if 0 <= x < W and 0 <= y < H:
            self.img.putpixel((x, y), P[c])

    def field(self, x0, y0, x1, y1, c):
        """A rectangle clipped to the field (never paints the hoist or the swatch)."""
        self.rect(max(x0, F0), y0, min(x1, F1), y1, c)


class DeviceMask(Cloth):
    """A transparent 32x16 canvas: a device drawn on it marks the device's pixels (FLG4)."""

    def __init__(self):
        self.img = Image.new("RGBA", (W, H), CLEAR)


def device_merchant(cv):
    cv.field(F0, 6, F1, 9, "red")


def device_navy(cv):
    cv.field(F0, 7, F1, 8, "white")    # horizontal arm
    cv.field(9, 0, 10, 15, "white")    # vertical arm, toward the hoist (Nordic cross)


def flag_merchant():
    cv = Cloth("white")
    device_merchant(cv)
    return cv


def flag_navy():
    cv = Cloth("blue")
    device_navy(cv)
    return cv


def flag_jolly_roger():
    cv = Cloth("black")
    device_jolly_roger(cv)
    return cv


def device_jolly_roger(cv):
    # skull, centered on column 13
    cv.field(10, 2, 16, 6, "bone")
    cv.field(11, 1, 15, 1, "bone")
    cv.field(11, 7, 15, 8, "bone")
    cv.field(11, 4, 12, 5, "black")    # eyes
    cv.field(14, 4, 15, 5, "black")
    cv.px(13, 6, "black")              # nose
    cv.px(12, 8, "black")              # teeth gaps
    cv.px(14, 8, "black")
    # crossbones
    cv.line(9, 10, 17, 14, "bone")
    cv.line(17, 10, 9, 14, "bone")
    for x, y in ((8, 10), (9, 9), (18, 10), (17, 9), (8, 14), (9, 15), (18, 14), (17, 15)):
        cv.px(x, y, "bone")


# Greyscale for the banner cloth only (the shared palette P has no neutral greys). The custom cloth model is tinted
# with the banner's base dye colour (FlagTint, G8), so the texture must be near-white and colourless.
GREY = {
    "field": (242, 242, 242, 255), "fold_l": (250, 250, 250, 255), "fold_d": (230, 230, 230, 255),
    "weave": (236, 236, 236, 255), "border": (214, 214, 214, 255), "hoist": (186, 186, 186, 255),
    "swatch": (222, 222, 222, 255),
}


def flag_custom():
    """Any banner: a light greyscale cloth that the block colour handler tints with the banner's base colour.
    Near-white field with soft vertical folds and a faint weave, a light-grey border on the top, bottom and fly
    edges, a light-grey edge swatch. Banner patterns are not shown."""
    cv = Cloth("white")
    g = lambda x, y, c: cv.img.putpixel((x, y), GREY[c])  # noqa: E731
    for y in range(H):
        for x in range(W):
            g(x, y, "field")
        for x in range(HOIST + 1):
            g(x, y, "hoist")
        for x in range(SWATCH, W):
            g(x, y, "swatch")
    for y in range(1, H - 1):
        for x in range(F0, F1):
            fold = (x - F0) % 7
            if fold == 2:
                g(x, y, "fold_l")       # light crest of a fold
            elif fold == 5:
                g(x, y, "fold_d")       # shadowed trough
            elif (x + y) % 4 == 0:
                g(x, y, "weave")        # faint diagonal weave
    for x in range(F0, F1 + 1):
        g(x, 0, "border")
        g(x, H - 1, "border")
    for y in range(H):
        g(F1, y, "border")
    return cv


TAPE = (206, 198, 178, 255)        # canvas heading tape on the hoist (bone, a little darker)
TAPE_GREY = (204, 204, 204, 255)   # the banner cloth's tape stays colourless (it is tinted)
GROMMET = (58, 58, 64, 255)
FRAY_ROWS = (3, 7, 8, 12)          # tip texels that are frayed away


def _shade(c, d):
    return tuple(max(0, min(255, v + d)) for v in c[:3]) + (c[3],)


def finish(cv, grey=False):
    """The ART3 cloth finish over a finished design (see the module docstring)."""
    img = cv.img
    row = [((y * 7 + 3) % 5) - 2 for y in range(H)]       # thread variation, -2..2
    col = [((x * 11 + 1) % 5) - 2 for x in range(W)]
    for y in range(H):
        for x in range(F0, F1 + 1):
            c = img.getpixel((x, y))
            d = (5 if (x + y) % 2 == 0 else -5) + row[y] + col[x]
            img.putpixel((x, y), _shade(c, d))
    for y in range(H):
        img.putpixel((HOIST, y), _shade(TAPE_GREY if grey else TAPE, -10 if y % 2 else 0))
        if y % 2 == 0:
            img.putpixel((F0, y), _shade(img.getpixel((F0, y)), -40))
    for y in (1, H - 2):
        img.putpixel((HOIST, y), GROMMET)
    for y in FRAY_ROWS:
        img.putpixel((F1, y), CLEAR)
        img.putpixel((F1 - 1, y), _shade(img.getpixel((F1 - 1, y)), -14))
    return cv


BLOCKS = {"flag_merchant": flag_merchant, "flag_navy": flag_navy, "flag_jolly_roger": flag_jolly_roger,
          "flag_custom": flag_custom}
DEVICES = {"flag_merchant": device_merchant, "flag_navy": device_navy, "flag_jolly_roger": device_jolly_roger}


def device(name):
    """FLG4: block/<name>_device.png, the faction's device alone for a customised flag: the finished plain cloth's
    pixels where the device is drawn (so the device looks exactly as on the plain flag, weave and fray included),
    everything else (field, hoist tape, edge swatch) transparent."""
    plain = finish(BLOCKS[name]()).img
    mask = DeviceMask()
    DEVICES[name](mask)
    out = Image.new("RGBA", (W, H), CLEAR)
    for y in range(H):
        for x in range(W):
            if mask.img.getpixel((x, y))[3] and plain.getpixel((x, y))[3]:
                out.putpixel((x, y), plain.getpixel((x, y)))
    return out


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--list", action="store_true", help="print kind/name of every texture and exit")
    args = ap.parse_args()
    jobs = [("block", n, lambda f=f, n=n: finish(f(), grey=(n == "flag_custom")).img) for n, f in BLOCKS.items()]
    jobs += [("block", n + "_device", lambda n=n: device(n)) for n in DEVICES]
    if args.list:
        for kind, name, _ in jobs:
            print(f"{kind}/{name}")
        return
    skip = protected()
    for kind, name, fn in jobs:
        if name in skip:
            print(f"skip   {kind}/{name} (protected)")
            continue
        out = TEX / kind / f"{name}.png"
        out.parent.mkdir(parents=True, exist_ok=True)
        fn().save(out, format="PNG", optimize=False)
        print(f"wrote  {kind}/{name}")


if __name__ == "__main__":
    main()
