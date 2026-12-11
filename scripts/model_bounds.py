#!/usr/bin/env python3
"""The box a mod block's model fills, in pixels, as it is drawn facing north (the variant's `y` turn applied).

    python3 -I scripts/model_bounds.py <mod jar> <namespace> <regex of block names> [--boxes]

One line a block: x, y and z from..to (a cell is 0..16; z 16 is the back of a piece that faces north, x under 0
is its right as you look at it), then the cells that box covers beyond its own as the furniture map counts them
(`right`, `up`, `back`). `--boxes` lists every element. Written for the furniture tables: what a piece's
`room` should hold, whether it leans on a wall behind it (z up to 16 and tall) or hangs (nothing near y 0), and
which of two drawers is the tall one. The jar is only read (run with -I: a mod jar is somebody else's file).
"""
import math
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from furniture_table import Jar  # noqa: E402


def turned(box, y):
    (x0, y0, z0), (x1, y1, z1) = box
    for _ in range((y // 90) % 4):  # a blockstate's y turn is clockwise seen from above
        x0, z0, x1, z1 = 16 - z1, x0, 16 - z0, x1
    return (x0, y0, z0), (x1, y1, z1)


def boxes(jar, ns, block):
    doc = jar.state(ns, block) or {}
    variants = doc.get("variants") or {}
    keys = [k for k in variants if "facing=north" in k] or list(variants)
    if not keys:
        return None
    variant = variants[keys[0]]
    variant = variant[0] if isinstance(variant, list) else variant
    els = jar.elements(variant["model"])
    if not els:
        return None
    return [turned((e["from"], e["to"]), variant.get("y", 0)) for e in els]


def main():
    jar, ns, pattern = Jar(sys.argv[1]), sys.argv[2], re.compile(sys.argv[3])
    names = sorted(n.split("/")[-1][:-5] for n in jar.names
                   if n.startswith(f"assets/{ns}/blockstates/") and n.endswith(".json"))
    for block in names:
        if not pattern.fullmatch(block):
            continue
        bs = boxes(jar, ns, block)
        if not bs:
            print(f"{block:34} (no elements of its own)")
            continue
        lo = [min(b[0][i] for b in bs) for i in range(3)]
        hi = [max(b[1][i] for b in bs) for i in range(3)]
        # cells beyond its own that the box reaches by more than two pixels
        def cells(a, b):
            return math.floor((a + 2) / 16), math.ceil((b - 2) / 16) - 1
        cx, cy, cz = cells(lo[0], hi[0]), cells(lo[1], hi[1]), cells(lo[2], hi[2])
        print(f"{block:34} x {lo[0]:6.1f}..{hi[0]:5.1f}  y {lo[1]:6.1f}..{hi[1]:5.1f}  z {lo[2]:6.1f}..{hi[2]:5.1f}"
              f"   right {-cx[1]}..{-cx[0]}  up {cy[0]}..{cy[1]}  back {cz[0]}..{cz[1]}")
        if "--boxes" in sys.argv:
            for (a, b) in bs:
                print("      ", [round(v, 1) for v in a], [round(v, 1) for v in b])


if __name__ == "__main__":
    main()
