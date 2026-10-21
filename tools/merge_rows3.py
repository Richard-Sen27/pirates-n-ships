"""Three-way merge of single-line conflict hunks (table rows) in a file of a merge in progress.
Usage: python3 merge3_rows.py <worktree> <relative path>
For every hunk where both sides are exactly one line, the base line (git stage 1) is found, the character-level
edits of each side against the base are computed with difflib, and both edit sets are applied to the base when
they do not overlap. Overlapping edits leave the hunk as it is and are reported (exit 2)."""
import difflib
import subprocess
import sys

wt, rel = sys.argv[1], sys.argv[2]
path = f"{wt}/{rel}"
base_text = subprocess.run(["git", "-C", wt, "show", f":1:{rel}"], check=True, capture_output=True, text=True).stdout
base_lines = base_text.split("\n")
text = open(path, encoding="utf-8").read()
lines = text.split("\n")


def edits(base, side):
    sm = difflib.SequenceMatcher(None, base, side, autojunk=False)
    out = []
    for tag, i1, i2, j1, j2 in sm.get_opcodes():
        if tag == "equal":
            continue
        out.append((i1, i2, side[j1:j2]))
    return out


def overlap(a, b):
    (a1, a2, _), (b1, b2, _) = a, b
    if a1 == a2 and b1 == b2:
        return False  # two inserts at the same place are fine
    return a1 < b2 and b1 < a2 if (a1 != a2 and b1 != b2) else (b1 < a1 < b2 if a1 == a2 else a1 < b1 < a2)


def merge3(base, ours, theirs):
    eo = [(i1, i2, t, "o") for i1, i2, t in edits(base, ours)]
    et = [(i1, i2, t, "t") for i1, i2, t in edits(base, theirs)]
    for a in eo:
        for b in et:
            if overlap(a[:3], b[:3]):
                return None
    allv = sorted(eo + et, key=lambda e: (e[0], e[1], 0 if e[3] == "o" else 1))
    res = []
    pos = 0
    for i1, i2, t, _ in allv:
        res.append(base[pos:i1])
        res.append(t)
        pos = max(pos, i2)
    res.append(base[pos:])
    return "".join(res)


out = []
i = 0
unresolved = 0
resolved = 0
while i < len(lines):
    if lines[i].startswith("<<<<<<< "):
        j = i + 1
        ours = []
        while not lines[j].startswith("======="):
            ours.append(lines[j])
            j += 1
        j += 1
        theirs = []
        while not lines[j].startswith(">>>>>>> "):
            theirs.append(lines[j])
            j += 1
        merged = None
        if len(ours) == 1 and len(theirs) == 1:
            o = ours[0]
            head = o[:40]
            cands = [b for b in base_lines if b.startswith(head)]
            if cands:
                base = max(cands, key=lambda b: difflib.SequenceMatcher(None, b, o, autojunk=False).ratio())
                merged = merge3(base, o, theirs[0])
        if merged is None:
            unresolved += 1
            out.extend(lines[i:j + 1])
            print("UNRESOLVED hunk at line", i + 1, "ours:", ours[0][:80] if ours else "", file=sys.stderr)
        else:
            resolved += 1
            out.append(merged)
        i = j + 1
    else:
        out.append(lines[i])
        i += 1

open(path, "w", encoding="utf-8").write("\n".join(out))
print("resolved", resolved, "unresolved", unresolved)
sys.exit(2 if unresolved else 0)
