#!/usr/bin/env python3
"""Cut a Sponge schematic down: keep some columns and rows, after setting a few blocks.

    python3 scripts/schem_cut.py <in.schem> <out.schem> --x 2,4-10,15-22 --z 2-17 [--y 0-19]
            [--set "x,y,z=minecraft:block[state]"]... [--be "x,y,z>x,y,z"]... [--plan]

--x, --z and --y name the columns, rows and layers to KEEP, in the file's own coordinates; what is left closes up.
Leaving a run out of the middle (--x 2,4-10,15-22) shortens a building by a bay: pick a run the building repeats
over, so the two cut faces match. --set writes a block first (the file's coordinates, before the cut); --be moves a
block entity (a sign's text) with its block. The file is written back in the version it was read in, with its
block states and block-entity data untouched, so a schematic drawn in a newer game stays that game's.

How the 25 x 19 Lamb of God church became one chunk (2026-11-27): the two middle pew rows and their window bay
out of the nave, one step out of the porch, the garden trimmed, and its name board moved in beside the door.
"""
import gzip
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from schem_downgrade import read_nbt, write_nbt  # typed NBT, as read


def spans(text, size):
    if text is None:
        return list(range(size))
    out = []
    for part in text.split(","):
        a, _, b = part.partition("-")
        out += list(range(int(a), int(b or a) + 1))
    return out


def main():
    argv = sys.argv[1:]
    def options(flag):
        return [argv[i + 1] for i, a in enumerate(argv) if a == flag]
    def option(flag):
        found = options(flag)
        return found[0] if found else None
    flags = {"--x", "--y", "--z", "--set", "--be"}
    files = [a for i, a in enumerate(argv) if not a.startswith("--") and (i == 0 or argv[i - 1] not in flags)]
    src, dst = files[0], files[1]
    root_name, root = read_nbt(gzip.open(src, "rb").read())
    nested = "Schematic" in root
    sch = root["Schematic"][1] if nested else root
    version = sch["Version"][1]
    width, height, length = sch["Width"][1], sch["Height"][1], sch["Length"][1]
    holder = sch["Blocks"][1] if version >= 3 else sch
    data_key = "Data" if version >= 3 else "BlockData"
    palette = holder["Palette"][1]
    entities = holder.get("BlockEntities", (9, (10, [])))[1][1]

    cells, i, data = [], 0, bytes(holder[data_key][1])
    while i < len(data):
        v = shift = 0
        while True:
            c = data[i]
            i += 1
            v |= (c & 0x7F) << shift
            shift += 7
            if not c & 0x80:
                break
        cells.append(v)
    index_of = {state: index for state, (_, index) in palette.items()}

    def at(x, y, z):
        return x + z * width + y * width * length

    for spec in options("--set"):
        where, _, state = spec.partition("=")
        x, y, z = (int(v) for v in where.split(","))
        if state not in index_of:
            index_of[state] = max(index_of.values()) + 1
        cells[at(x, y, z)] = index_of[state]
        # a block entity left where another block now stands goes with the block it belonged to
        entities = [e for e in entities if list(e["Pos"][1]) != [x, y, z]]
    for spec in options("--be"):
        a, _, b = spec.partition(">")
        old, new = [int(v) for v in a.split(",")], [int(v) for v in b.split(",")]
        for e in entities:
            if list(e["Pos"][1]) == old:
                e["Pos"] = (11, new)

    xs, ys, zs = spans(option("--x"), width), spans(option("--y"), height), spans(option("--z"), length)
    new_x, new_y, new_z = ({old: new for new, old in enumerate(axis)} for axis in (xs, ys, zs))
    used, out_cells = {}, []
    by_index = {index: state for state, index in index_of.items()}
    for y in ys:
        for z in zs:
            for x in xs:
                state = by_index[cells[at(x, y, z)]]
                out_cells.append(used.setdefault(state, len(used)))
    packed = bytearray()
    for v in out_cells:
        while True:
            byte = v & 0x7F
            v >>= 7
            packed.append(byte | (0x80 if v else 0))
            if not v:
                break
    kept = []
    for e in entities:
        x, y, z = e["Pos"][1]
        if x in new_x and y in new_y and z in new_z:
            e = dict(e)
            e["Pos"] = (11, [new_x[x], new_y[y], new_z[z]])
            kept.append(e)

    sch["Width"], sch["Height"], sch["Length"] = (2, len(xs)), (2, len(ys)), (2, len(zs))
    holder["Palette"] = (10, {state: (3, index) for state, index in used.items()})
    holder[data_key] = (7, bytes(packed))
    holder["BlockEntities"] = (9, (10, kept))
    if "PaletteMax" in sch:
        sch["PaletteMax"] = (3, len(used))
    if "Offset" in sch:
        sch["Offset"] = (11, [0, sch["Offset"][1][1], 0])
    with gzip.open(dst, "wb") as f:
        f.write(write_nbt(root_name, root))
    print(f"{src}: {width} x {height} x {length} -> {dst}: {len(xs)} x {len(ys)} x {len(zs)} (x, y, z), "
          f"{len(used)} block states, {len(kept)} of {len(entities)} block entities")
    if "--plan" in argv:
        inverse = {index: state for state, index in used.items()}
        for y in range(len(ys)):
            print(f"y={y}")
            for z in range(len(zs)):
                row = ""
                for x in range(len(xs)):
                    name = inverse[out_cells[x + z * len(xs) + y * len(xs) * len(zs)]].split("[")[0].replace("minecraft:", "")
                    row += "." if name == "air" else name[0]
                print(f"  {z:2d} {row}")


if __name__ == "__main__":
    main()
