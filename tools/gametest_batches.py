#!/usr/bin/env python3
"""Reads a GameTest suite log and prints its batches: tests per batch and seconds per batch.

Usage: python3 tools/gametest_batches.py LOG [--top N] [--csv]

A batch's time runs from its "Running test batch" line to the next one (the last batch ends at the
"GAME TESTS COMPLETE" line or the last timestamp of the log). Timestamps have one-second resolution, so a
single batch reads as 0 or 1 s too short or long; the sums are exact to a second. Works on NeoForge and Fabric
logs. The summary groups batches by kind: config batches (name contains "_config_" or starts with
"pirates_n_ships_cfg_"), grouped module batches ("pirates_n_ships_group_..." from core.gametest.BatchGrouping)
and the rest (a class's or test's own batch).
"""
import argparse
import re
import sys
from collections import defaultdict

TS = re.compile(r"^\[(\d\d):(\d\d):(\d\d)\]")
BATCH = re.compile(r"Running test batch '([^']+)' \((\d+) tests\)")
COMPLETE = re.compile(r"(\d+) GAME TESTS COMPLETE IN ([\d.]+) min")


def seconds(line):
    m = TS.match(line)
    if not m:
        return None
    h, mi, s = map(int, m.groups())
    return h * 3600 + mi * 60 + s


def parse(path):
    batches = []  # [name, tests, start]
    end = None
    last = None
    complete = None
    day = 0
    prev = None
    with open(path, errors="replace") as f:
        for line in f:
            t = seconds(line)
            if t is None:
                continue
            if prev is not None and t + day < prev - 3600:  # past midnight
                day += 86400
            t += day
            prev = t
            last = t
            m = BATCH.search(line)
            if m:
                batches.append([m.group(1), int(m.group(2)), t])
                continue
            m = COMPLETE.search(line)
            if m:
                end = t
                complete = (int(m.group(1)), float(m.group(2)))
    if end is None:
        end = last
    rows = []
    for i, (name, tests, start) in enumerate(batches):
        stop = batches[i + 1][2] if i + 1 < len(batches) else end
        rows.append((name, tests, stop - start))
    return rows, complete


def kind(name):
    base = name.rsplit(":", 1)[0]
    if "_config_" in base or base.startswith("pirates_n_ships_cfg_"):
        return "config"
    if base.startswith("pirates_n_ships_group_"):
        return "module group"
    return "own batch"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("log")
    ap.add_argument("--top", type=int, default=15, help="slowest batches to list")
    ap.add_argument("--csv", action="store_true", help="print every batch as CSV")
    a = ap.parse_args()
    rows, complete = parse(a.log)
    if not rows:
        print("no batches found", file=sys.stderr)
        return 1
    if a.csv:
        print("batch,tests,seconds")
        for r in rows:
            print(f"{r[0]},{r[1]},{r[2]}")
        return 0
    total_t = sum(r[1] for r in rows)
    total_s = sum(r[2] for r in rows)
    print(f"batches: {len(rows)}  tests: {total_t}  seconds: {total_s} ({total_s / 60:.1f} min)")
    if complete:
        print(f"runner: {complete[0]} tests in {complete[1]} min")
    by = defaultdict(lambda: [0, 0, 0, 0])
    for name, tests, s in rows:
        k = by[kind(name)]
        k[0] += 1
        k[1] += tests
        k[2] += s
        k[3] += tests == 1
    print()
    print("| kind | batches | of them 1 test | tests | seconds | s/batch |")
    print("|---|---:|---:|---:|---:|---:|")
    for k in sorted(by):
        b, t, s, one = by[k]
        print(f"| {k} | {b} | {one} | {t} | {s} | {s / b:.1f} |")
    sizes = defaultdict(lambda: [0, 0])
    for _, tests, s in rows:
        bucket = "1" if tests == 1 else "2-5" if tests <= 5 else "6-20" if tests <= 20 else "21-50"
        sizes[bucket][0] += 1
        sizes[bucket][1] += s
    print()
    print("| tests per batch | batches | seconds |")
    print("|---|---:|---:|")
    for b in ("1", "2-5", "6-20", "21-50"):
        print(f"| {b} | {sizes[b][0]} | {sizes[b][1]} |")
    print()
    print(f"slowest {a.top} batches:")
    print("| batch | tests | seconds |")
    print("|---|---:|---:|")
    for name, tests, s in sorted(rows, key=lambda r: -r[2])[: a.top]:
        print(f"| `{name}` | {tests} | {s} |")
    return 0


if __name__ == "__main__":
    sys.exit(main())
