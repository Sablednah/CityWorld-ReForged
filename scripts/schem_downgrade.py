#!/usr/bin/env python3
"""Rewrite a Sponge schematic so WorldEdit 7.2 on Minecraft 1.20.1 can open it.

    python3 scripts/schem_downgrade.py <in.schem> <out.schem> [--blocks <file of 1.20.1 block ids>] [--plan]

A schematic saved by WorldEdit 7.3+ (Minecraft 1.20.5 and later) is Sponge version 3: everything sits inside a
"Schematic" compound, and WorldEdit 7.2 stops at 'Schematic file is missing a "Version" tag'. This writes the same
building as version 2 with the 1.20.1 data version, and swaps every block 1.20.1 does not have for the nearest it
does (SWAPS below: pale oak to birch, a shelf to an open trapdoor, tuff bricks to stone bricks, copper trapdoors to
iron, wildflowers to pink petals, short_grass back to grass ...). A block with no stand-in becomes air and is
listed. Signs keep their words (1.21.5+ stores a line as plain text, 1.20.1 as JSON); banners lose their patterns
and a lectern its book, whose formats changed.

Why it matters for CityWorld: a bundled schematic is read on every line, the oldest of which is 1.20.1, so one
drawn in a newer game has to come down to that game's blocks before it ships (the newer lines data-fix it up
again). --blocks is a list of block ids, one a line, without the namespace: take it from the 1.20.1 client jar's
assets/minecraft/blockstates/ (the mc1.20.1 worktree's build/moddev/artifacts/client-extra-*.jar). --plan prints
the result layer by layer, one character a block.
"""
import gzip
import json
import struct
import sys

# ---- typed NBT: every value is (tag type, payload), so it is written back as it was read ------------------------


def read_nbt(raw):
    pos = [0]

    def rd(n):
        b = raw[pos[0]:pos[0] + n]
        pos[0] += n
        return b

    def name():
        return rd(struct.unpack(">H", rd(2))[0]).decode("utf8", "replace")

    def val(t):
        if t == 1: return struct.unpack(">b", rd(1))[0]
        if t == 2: return struct.unpack(">h", rd(2))[0]
        if t == 3: return struct.unpack(">i", rd(4))[0]
        if t == 4: return struct.unpack(">q", rd(8))[0]
        if t == 5: return struct.unpack(">f", rd(4))[0]
        if t == 6: return struct.unpack(">d", rd(8))[0]
        if t == 7: return rd(struct.unpack(">i", rd(4))[0])
        if t == 8: return name()
        if t == 9:
            lt = rd(1)[0]
            n = struct.unpack(">i", rd(4))[0]
            return (lt, [val(lt) for _ in range(n)])
        if t == 10:
            d = {}
            while True:
                t2 = rd(1)[0]
                if t2 == 0:
                    return d
                k = name()
                d[k] = (t2, val(t2))
        if t == 11: return [struct.unpack(">i", rd(4))[0] for _ in range(struct.unpack(">i", rd(4))[0])]
        if t == 12: return [struct.unpack(">q", rd(8))[0] for _ in range(struct.unpack(">i", rd(4))[0])]
        raise ValueError(t)

    t = rd(1)[0]
    root_name = name()
    return root_name, val(t)


def write_nbt(root_name, compound):
    def s(text):
        b = text.encode("utf8")
        return struct.pack(">H", len(b)) + b

    def val(t, v):
        if t == 1: return struct.pack(">b", v)
        if t == 2: return struct.pack(">h", v)
        if t == 3: return struct.pack(">i", v)
        if t == 4: return struct.pack(">q", v)
        if t == 5: return struct.pack(">f", v)
        if t == 6: return struct.pack(">d", v)
        if t == 7: return struct.pack(">i", len(v)) + bytes(v)
        if t == 8: return s(v)
        if t == 9:
            lt, items = v
            return struct.pack(">bi", lt if items else 0, len(items)) + b"".join(val(lt, i) for i in items)
        if t == 10:
            return b"".join(struct.pack(">b", t2) + s(k) + val(t2, v2) for k, (t2, v2) in v.items()) + b"\x00"
        if t == 11: return struct.pack(">i", len(v)) + b"".join(struct.pack(">i", i) for i in v)
        if t == 12: return struct.pack(">i", len(v)) + b"".join(struct.pack(">q", i) for i in v)
        raise ValueError(t)

    return struct.pack(">b", 10) + s(root_name) + val(10, compound)


# ---- what 1.20.1 does not have, and what stands in for it ------------------------------------------------------

def swap(state):
    """A block state as 1.20.1 names it. Returns (state, whether its block entity's data still fits)."""
    name, _, props = state.partition("[")
    props = dict(p.split("=") for p in props.rstrip("]").split(",")) if props else {}
    name = name.replace("minecraft:", "")
    keep = True

    def out(n, p=None):
        p = props if p is None else p
        return "minecraft:" + n + ("[" + ",".join(f"{k}={v}" for k, v in sorted(p.items())) + "]" if p else "")

    if name.endswith("_shelf"):  # 1.21.9: a wall shelf. An open trapdoor of the wood, against the same wall
        wood = name[:-len("_shelf")].replace("pale_oak", "birch")
        return out(wood + "_trapdoor", {"facing": props.get("facing", "north"), "half": "bottom", "open": "true",
                                         "powered": "false", "waterlogged": props.get("waterlogged", "false")}), False
    if "pale_oak" in name:  # 1.21.4: the palest wood 1.20.1 has is birch
        name = name.replace("pale_oak", "birch")
    if name.startswith("tuff_brick") or name in ("polished_tuff", "chiseled_tuff", "chiseled_tuff_bricks"):
        name = {"tuff_bricks": "stone_bricks", "polished_tuff": "stone_bricks", "chiseled_tuff": "chiseled_stone_bricks",
                "chiseled_tuff_bricks": "chiseled_stone_bricks"}.get(name, name.replace("tuff_brick", "stone_brick"))
    if name.startswith("polished_tuff_"):
        name = name.replace("polished_tuff", "stone_brick")
    if name.endswith("copper_trapdoor"):
        name = "iron_trapdoor"
    if name.endswith("copper_door"):
        name = "iron_door"
    if name.endswith("copper_grate"):
        name = "iron_bars"
        props = {}
    if name.endswith("copper_bulb"):
        name, props = "redstone_lamp", {"lit": props.get("lit", "false")}
    if name == "wildflowers" or name == "leaf_litter":
        name = "pink_petals"
        props = {"facing": props.get("facing", "north"), "flower_amount": props.get("flower_amount", props.get("segment_amount", "1"))}
    if name in ("firefly_bush", "bush"):
        name, props = "fern", {}
    if name == "short_grass":
        name = "grass"
    if name == "short_dry_grass" or name == "tall_dry_grass":
        name, props = "dead_bush", {}
    if name == "iron_chain":  # renamed in 1.21.9
        name = "chain"
    if name.endswith("_chain") and name != "chain":
        name = "chain"
    if name.endswith("copper_lantern"):
        name = "lantern"
    if name.endswith("copper_bars"):
        name = "iron_bars"
    return out(name), keep


def sign_line(v):
    """A sign's line as 1.20.1 keeps it: a JSON text component in a string."""
    t, value = v
    if t == 8:
        text = value
        if text.startswith("{") or text.startswith('"'):
            return (8, text)  # already JSON
        return (8, json.dumps({"text": text}))
    if t == 10:
        return (8, json.dumps({k: v2 for k, (_, v2) in value.items() if isinstance(v2, (str, int, float))}))
    return (8, '{"text":""}')


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    known = None
    if "--blocks" in sys.argv:
        known = set(open(sys.argv[sys.argv.index("--blocks") + 1]).read().split())
        args.remove(sys.argv[sys.argv.index("--blocks") + 1])
    src, dst = args[0], args[1]
    root_name, root = read_nbt(gzip.open(src, "rb").read())
    sch = root["Schematic"][1] if "Schematic" in root else root
    version = sch["Version"][1]
    width, height, length = sch["Width"][1], sch["Height"][1], sch["Length"][1]
    if version >= 3:
        blocks = sch["Blocks"][1]
        palette, data = blocks["Palette"][1], blocks["Data"][1]
        entities = blocks.get("BlockEntities", (9, (10, [])))[1][1]
    else:
        palette, data = sch["Palette"][1], sch["BlockData"][1]
        entities = sch.get("BlockEntities", (9, (10, [])))[1][1]
    by_index = {index: state for state, (_, index) in palette.items()}
    cells, i, data = [], 0, bytes(data)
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
    assert len(cells) == width * height * length, (len(cells), width, height, length)

    new_palette, swapped, lost, fits = {"minecraft:air": 0}, {}, {}, {}
    out_cells = []
    for index in cells:
        old = by_index[index]
        new, keep = swap(old)
        base = new.split("[")[0].replace("minecraft:", "")
        if known is not None and base not in known and ":" not in base:
            lost[old.split("[")[0]] = lost.get(old.split("[")[0], 0) + 1
            new, keep = "minecraft:air", False
        elif new.split("[")[0] != old.split("[")[0]:
            key = (old.split("[")[0], new.split("[")[0])
            swapped[key] = swapped.get(key, 0) + 1
        fits[len(out_cells)] = keep
        out_cells.append(new_palette.setdefault(new, len(new_palette)))

    packed = bytearray()
    for v in out_cells:
        while True:
            byte = v & 0x7F
            v >>= 7
            packed.append(byte | (0x80 if v else 0))
            if not v:
                break

    kept = []
    for _, be in [(10, e) for e in entities]:
        pos = be["Pos"][1]
        if not fits.get(pos[0] + pos[2] * width + pos[1] * width * length, True):
            continue  # its block became another kind of block
        ident = be["Id"][1]
        out = {"Id": (8, ident), "Pos": (11, list(pos))}
        body = be.get("Data", (10, {}))[1] if version >= 3 else {k: v for k, v in be.items() if k not in ("Id", "Pos")}
        if ident.endswith("sign"):
            for side in ("front_text", "back_text"):
                if side in body:
                    text = dict(body[side][1])
                    if "messages" in text:
                        text["messages"] = (9, (8, [sign_line((text["messages"][1][0], line))[1]
                                                     for line in text["messages"][1][1]]))
                    text.pop("filtered_messages", None)
                    out[side] = (10, text)
            if "is_waxed" in body:
                out["is_waxed"] = body["is_waxed"]
        # a banner's patterns and a lectern's book changed format after 1.20.1: left off (a plain banner, an empty lectern)
        kept.append(out)

    offset = sch.get("Offset", (11, [0, 0, 0]))[1]
    v2 = {
        "Version": (3, 2),
        "DataVersion": (3, 3465),  # Minecraft 1.20.1
        "Width": (2, width), "Height": (2, height), "Length": (2, length),
        "Offset": (11, list(offset)),
        "Metadata": (10, {"WEOffsetX": (3, offset[0]), "WEOffsetY": (3, offset[1]), "WEOffsetZ": (3, offset[2])}),
        "PaletteMax": (3, len(new_palette)),
        "Palette": (10, {state: (3, index) for state, index in new_palette.items()}),
        "BlockData": (7, bytes(packed)),
        "BlockEntities": (9, (10, kept)),
    }
    with gzip.open(dst, "wb") as f:
        f.write(write_nbt("Schematic", v2))
    print(f"{src}: Sponge v{version}, {width} x {height} x {length} (x, y, z)")
    print(f"wrote {dst}: Sponge v2 for 1.20.1, {len(new_palette)} block states, {len(kept)} of {len(entities)} block entities")
    for (old, new), n in sorted(swapped.items(), key=lambda kv: -kv[1]):
        print(f"  {n:5d}  {old.replace('minecraft:', '')} -> {new.replace('minecraft:', '')}")
    for old, n in sorted(lost.items()):
        print(f"  {n:5d}  {old.replace('minecraft:', '')} -> air (no stand-in)")

    if "--plan" in sys.argv:
        inverse = {index: state for state, index in new_palette.items()}
        for y in range(height):
            rows = []
            for z in range(length):
                row = ""
                for x in range(width):
                    name = inverse[out_cells[x + z * width + y * width * length]].split("[")[0].replace("minecraft:", "")
                    row += "." if name == "air" else name[0]
                rows.append(row)
            if any(set(r) != {"."} for r in rows):
                print(f"y={y}")
                for z, r in enumerate(rows):
                    print(f"  {z:2d} {r}")


if __name__ == "__main__":
    main()
