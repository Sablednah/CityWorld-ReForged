#!/usr/bin/env python3
"""Fill the hollow inside of a legacy .schematic: every air cell that cannot be reached from outside the build.

    python3 scripts/schem_fill.py <file.schematic>... [--with 35:15] [--dry]

The old player statues were built as shells, which nobody saw until a pack stood them as holograms (owner,
2026-11-27: "the existing schematics players are hollow - and you can see it in the hologram ... 'repair' with a
wool fill"). Air is "outside" when a walk through air reaches the edge of the schematic's box (six ways, no
diagonals); what is left is inside and is set to --with (a legacy id:data, black wool by default). The file is
written back in place, everything else in it untouched.
"""
import gzip
import os
import sys
from collections import deque

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from schem_downgrade import read_nbt, write_nbt  # typed NBT, as read


def fill(path, block, data_value, dry):
    name, root = read_nbt(gzip.open(path, "rb").read())
    w, h, l = root["Width"][1], root["Height"][1], root["Length"][1]
    blocks, data = bytearray(root["Blocks"][1]), bytearray(root["Data"][1])
    at = lambda x, y, z: (y * l + z) * w + x
    outside, queue = set(), deque()
    for x in range(w):
        for y in range(h):
            for z in range(l):
                if (x in (0, w - 1) or y in (0, h - 1) or z in (0, l - 1)) and blocks[at(x, y, z)] == 0:
                    outside.add((x, y, z))
                    queue.append((x, y, z))
    while queue:
        x, y, z = queue.popleft()
        for dx, dy, dz in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
            n = (x + dx, y + dy, z + dz)
            if 0 <= n[0] < w and 0 <= n[1] < h and 0 <= n[2] < l and n not in outside and blocks[at(*n)] == 0:
                outside.add(n)
                queue.append(n)
    filled = 0
    for x in range(w):
        for y in range(h):
            for z in range(l):
                if blocks[at(x, y, z)] == 0 and (x, y, z) not in outside:
                    blocks[at(x, y, z)] = block
                    data[at(x, y, z)] = data_value
                    filled += 1
    print(f"{path}: {w} x {h} x {l}, {filled} cells inside" + (" (not written)" if dry or not filled else ""))
    if filled and not dry:
        root["Blocks"] = (7, bytes(blocks))
        root["Data"] = (7, bytes(data))
        with gzip.open(path, "wb") as f:
            f.write(write_nbt(name, root))


def main():
    argv = sys.argv[1:]
    block, data_value = 35, 15
    if "--with" in argv:
        block, data_value = (int(v) for v in argv[argv.index("--with") + 1].split(":"))
    files = [a for i, a in enumerate(argv) if not a.startswith("--") and (i == 0 or argv[i - 1] != "--with")]
    for path in files:
        fill(path, block, data_value, "--dry" in argv)


if __name__ == "__main__":
    main()
