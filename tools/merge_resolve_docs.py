"""Resolve conflict hunks in a docs file: bullets matched by their bold key keep the longer side, other lines are the
union (ours first, then theirs' extras). Usage: python3 resolve_docs.py <file>"""
import re
import sys

path = sys.argv[1]
text = open(path, encoding="utf-8").read()
lines = text.split("\n")
out = []
i = 0
hunks = 0


def key(l):
    m = re.match(r"\s*- \*\*(.+?)\*\*", l)
    return m.group(1) if m else None


while i < len(lines):
    if lines[i].startswith("<<<<<<< "):
        hunks += 1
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
        tk = {key(l): l for l in theirs if key(l)}
        used = set()
        merged = []
        for l in ours:
            k = key(l)
            if k and k in tk:
                merged.append(l if len(l) >= len(tk[k]) else tk[k])
                used.add(k)
            else:
                merged.append(l)
        for l in theirs:
            k = key(l)
            if k and k in used:
                continue
            if l in ours:
                continue
            merged.append(l)
        out.extend(merged)
        i = j + 1
    else:
        out.append(lines[i])
        i += 1

open(path, "w", encoding="utf-8").write("\n".join(out))
print("resolved hunks:", hunks)
