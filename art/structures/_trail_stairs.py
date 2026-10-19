"""STR13: the stair pieces of the three trail sets (art/README.md, "Hills used, not flattened (STR13)").

A stair piece is a straight 7 wide and 7 long (along z, like the sets' short straights) that rises ``rise`` rows (2, 3
or 4) from its ``*_in`` end (north, row 0) to its out end (south, row ``rise``): stone steps in the 3 wide crown, the
kerbs beside it at the step's height, and a retaining wall of the set's stone on both sides (x 0 and x 6) rising with
it one block above the steps, with a lamp on the wall at the top. Every column is solid from row 0 up to its step (the
bed processor lays row 0 on the bed row and fills below it), so nothing under the steps is hollow.

The rows follow ``step_row`` (the same formula as ``TrailStairs.stepRow`` in the mod): a landing at both ends, one row
per block between them. The planner (``PortStructure.level``) swaps a straight or an end for a stair piece; the pieces
are never drawn by the jigsaw (their pools are only read by the planner)."""
from __future__ import annotations

W = L = 7


def step_row(z: int, rise: int, length: int = L) -> int:
    """The walk row of the crown at ``z`` (0 at the in end, ``rise`` at the out end): one row a block, centred."""
    a = (length - 1 - rise) // 2
    return max(0, min(rise, z - a))


def build(piece, rise: int, style: dict):
    """Fills ``piece`` (size W x rise + 5 x L) with the stair.

    ``style``: ``wall(x, y, z)`` and ``crown(x, z)``, ``kerb(x, z)`` palette keys or states, ``fill`` (the hidden core),
    ``step`` (a stairs block id, faced up the slope), ``lamp(piece, x, y, z)`` (a lamp standing on (x, y - 1, z)),
    ``connect(piece, x, y, z, name, facing, final_state)``, the connector names ``in`` and ``out`` and their final states.
    """
    for z in range(L):
        r = step_row(z, rise)
        riser = z > 0 and r > step_row(z - 1, rise)
        for x in range(W):
            if x in (0, W - 1):
                # the retaining wall: from the bed row to one above the step
                for y in range(0, r + 2):
                    piece.put(x, y, z, style["wall"](x, y, z))
                continue
            for y in range(0, r):
                piece.put(x, y, z, style["fill"])
            if x in (1, W - 2):
                piece.put(x, r, z, style["kerb"](x, z))
            elif riser:
                piece.put(x, r, z, f"{style['step']}[facing=south,half=bottom]")
            else:
                piece.put(x, r, z, style["crown"](x, z))
    # the lamp at the top, on the west wall
    top = step_row(L - 2, rise)
    style["lamp"](piece, 0, top + 2, L - 2)
    style["connect"](piece, 3, 0, 0, style["in"], "north", style["final_in"])
    style["connect"](piece, 3, rise, L - 1, style["out"], "south", style["final_out"])
