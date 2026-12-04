#!/usr/bin/env python3
"""Yuushya Townscape's blocks into CityWorld's pools (YUUSHYA-PLAN.md, Stage 1).

    python3 scripts/gen_yuushya_tags.py --jar <yuushya jar>            # write this checkout's files
    python3 scripts/gen_yuushya_tags.py --jar <jar> --root <checkout>  # write another checkout's (a worktree)
    python3 scripts/gen_yuushya_tags.py --jar <jar> --report           # print the table as measured, write nothing

Yuushya (mod id `yuushya`) is some 5,770 plain block states: the same ids on Forge 1.20.1, NeoForge 1.21.1 and
NeoForge 26.1, so one set of files serves every line it has a build for. This writes, from the ONE table below,

  data/cityworld/tags/block/<pool>.json          optional entries ("required": false), so a world without the mod
                                                 is untouched
  data/cityworld/data_maps/block/furniture.json  how each piece is turned and which of its states is placed

The jar is read only to CHECK the table against it and to read each block's properties and model: it is never
scanned for blocks to add (that is the trap gen_furniture_tags.py has: a full run drops pools). Every `yuushya:`
entry already in the files is taken out first, so a pick removed from the table goes from the files too; no other
mod's entry is touched.

What the jar told us, and the rules here follow:
  * `facing` points at a piece's BACK (33 families measured from their unrotated models: a chair's backrest, a
    TV's stand, a picture's wall are all on the side `facing` names). CityWorld writes the way a piece FRONTS, so
    every entry is `facingOffset: 180`.
  * `form` is a look chosen by the player (a sign's picture, a screen): `vary: ["form"]` picks one by position.
  * `pos`/`shape`/`xpos`... are worked out by the mod from a block's neighbours when one changes. Worldgen writes no
    neighbour updates, so each is set to its stand-alone value here.
  * `face` is floor/wall/ceiling: set by the pool (a hanging light is `ceiling`).
  * A model may reach outside its cell. One that reaches far (a three-wide television) is refused unless the
    table says `wide=True` on purpose.

The table is curated on purpose. A pool's entries weigh the same, and Yuushya makes each shape in up to 129
materials: all of its couches would bury every other sofa in the game. The owner's rule (2026-12-04): a blend,
about a third where others have a piece too; and its building materials used freely ("anyone installing the pack
wants to use the pack").
"""
import argparse, json, os, sys, zipfile

MOD = "yuushya"
WOODS = ["raw_oak_wood", "raw_spruce_wood", "raw_birch_wood", "raw_dark_oak_wood"]
PLAIN = ["white_concrete", "light_gray_concrete", "gray_concrete", "black_concrete"]
CLOTH = ["decorative_gray_wool", "decorative_light_gray_wool", "decorative_red_wool", "decorative_blue_wool",
         "decorative_brown_wool", "decorative_black_wool"]


def each(shape, materials):
    return [f"{shape}_{m}" for m in materials]


class Pick:
    """A block and how it is placed: `props` set on every placement, `wide` to allow a model that overhangs."""

    def __init__(self, block, wide=False, **props):
        self.block, self.wide, self.props = block, wide, props


def picks(items, **kw):
    return [i if isinstance(i, Pick) else Pick(i, **kw) for i in items]


# pool (a path under tags/block) -> the picks
TABLE = {
    # ---- rooms: what CityWorld furnishes by role ----------------------------------------------------------------
    "furniture/chair": picks(each("chair", WOODS) + ["classroom_chair", "monobloc", "gaming_chair"]
                             + each("office_chair", ["black_concrete", "gray_concrete", "decorative_gray_wool", "decorative_blue_wool"])
                             + each("bar_stool", ["raw_oak_wood", "raw_dark_oak_wood"])
                             + each("cushion_armchair", ["decorative_gray_wool", "decorative_red_wool", "decorative_brown_wool"])),
    "furniture/table": picks(each("average_table", WOODS + ["white_concrete", "gray_concrete"])
                             + each("medium_table", ["raw_oak_wood", "raw_dark_oak_wood"]) + ["stone_table", "marble_table"]),
    "furniture/sofa": picks(each("couch", CLOTH), pos="none", shape="straight"),
    "furniture/desk": picks(["classroom_desk"], wide=True),
    "furniture/bookshelf": picks(each("bookshelf", WOODS) + each("decoration_bookshelf", ["raw_oak_wood", "raw_dark_oak_wood"]), pos="none"),
    "furniture/cabinet": picks(["display_cabinet", "glass_showcase"], pos="none"),
    "furniture/toilet": picks(["toilet"]),
    "furniture/sink": picks(["sink"], wide=True),
    "furniture/lamp": picks(["desk_lamp_0", "desk_lamp_1", "desk_lamp_2"]),
    "furniture/microwave": picks(["microwaver"]),
    "furniture/bin": picks(["wastepaper_basket", "recycle_bin_0", "recycle_bin_1", "recycle_bin_2"]),
    "furniture/computer": picks(["monitor_with_keyboard_and_mouse", "monitor_with_tablet", "laptop", "classic_terminal"], wide=True),
    "furniture/tv": picks(["old_tv"]),
    "furniture/crate": picks(["crate", "packed_crate", "package_0", "package_1", "uncovered_package"]),
    # ---- loose decoration --------------------------------------------------------------------------------------
    "decor/surface": picks(["mug", "sorted_mug", "plate", "piled_plate", "books", "globe", "telephone_0", "kettle", "blender",
                            "tissue", "ashtray", "gold_vase", "bottle", "bottles", "paper_cup", "call_bell", "cereal_box",
                            "milk", "croissant", "small_coffee", "macchiato", "boom_box", "vinyl_record_player"]),
    "decor/desk": picks(["sticky_note", "list", "books", "sorted_magazine", "piled_magazine", "mug", "telephone_0",
                         "desk_lamp_0", "mini_printer", "paper_cup", "tissue"]),
    "decor/feast": picks(["pizza", "sushi_set", "hot_pot", "peking_roast_duck", "beef_plate", "chocolate_cake"]),
    "decor/stove_top": picks(["steel_pot", "frying_pan", "pressure_cooker", "casserole_0", "casserole_1"]),
    "decor/floor": picks(["porcelain_vase", "water_dispenser", "large_water_bottle", "easel", "easel_with_canvas", "guitar",
                          "floor_fan", "dumbbell", "mop_bucket"]),
    "decor/wall": picks([f"painting_{n}" for n in range(12)] + ["calendar", "mounted_mirror", "flower_painting", "mounted_album"]
                        + each("round_clock", ["raw_oak_wood", "black_concrete", "white_concrete"]), wide=True),
    # Only its ceiling lamps with no `face` property. CityWorld hangs a light with the game's own `hanging`
    # property and does not read the furniture map there, so its 92 hanging and ring lights, which are told
    # floor, wall or ceiling by `face`, came out standing on the air under the ceiling (probe, 2026-12-04:
    # `face=floor` on all 1,132). They wait for that seam to read `props` (YUUSHYA-PLAN.md, Stage 2).
    "decor/hanging_light": picks(["modern_lamp_ceiling", "round_ceiling_lamp", "gothic_ceiling_lamp", "oriental_lantern"]),
    # ---- what buildings are made of ("use it for building materials") ------------------------------------------
    "build/modern_stones": picks(["red_bricks", "black_bricks", "pale_bricks", "smoke_bricks", "framed_bricks", "square_brick",
                                  "dark_square_bricks", "reinforced_concrete", "smooth_stonetile", "smooth_dark_stonetile",
                                  "smooth_sandtile", "gray_tile", "cut_tile", "marble", "smooth_marble", "marble_bricks_0",
                                  "gray_wall"]),
    "build/concrete": picks(["light_gray_worn_concrete", "white_worn_concrete", "cream_worn_concrete", "mink_worn_concrete",
                             "yellow_worn_concrete", "orange_worn_concrete"]),
    "build/planks": picks(["oak_framed_planks", "birch_framed_planks", "dark_oak_framed_planks", "jungle_framed_planks",
                           "acacia_framed_planks"]),
}

# pools whose blocks must be whole cubes with one state (a wall is built of them)
CUBES = ("build/",)
# how far outside its cell a model may reach, in pixels, before it needs `wide=True`
REACH = 7.0
# the stand-alone value of each joining property, set where the table does not
ALONE = {"pos": "none", "shape": "straight", "xpos": "none", "zpos": "none", "ypos": "none", "front": "none", "back": "none"}


class Jar:
    def __init__(self, path):
        self.zip = zipfile.ZipFile(path)
        self.names = set(self.zip.namelist())

    def state(self, block):
        name = f"assets/{MOD}/blockstates/{block}.json"
        return json.loads(self.zip.read(name)) if name in self.names else None

    def properties(self, block):
        out = {}
        for key in self.state(block).get("variants", {}):
            for kv in key.split(","):
                if "=" in kv:
                    a, b = kv.split("=")
                    out.setdefault(a, set()).add(b)
        return out

    def elements(self, ref):
        ns, path = ref.split(":") if ":" in ref else ("minecraft", ref)
        name = f"assets/{ns}/models/{path}.json"
        if name not in self.names:
            return None
        model = json.loads(self.zip.read(name))
        if "elements" in model:
            return model["elements"]
        return self.elements(model["parent"]) if "parent" in model else None

    def cube(self, block):
        """Whether every state of the block is a whole cube: a model of the game's own cube kinds, or boxes that
        fill the cell."""
        for variant in self.state(block).get("variants", {}).values():
            variant = variant[0] if isinstance(variant, list) else variant
            els = self.elements(variant["model"])
            if els is None:
                continue  # its parent is one of the game's (cube_all, cube_column...)
            lo = [min(e["from"][i] for e in els) for i in range(3)]
            hi = [max(e["to"][i] for e in els) for i in range(3)]
            if lo != [0, 0, 0] or hi != [16, 16, 16]:
                return False
        return True

    def reach(self, block, props):
        """How far the model placed with these props reaches outside its cell (None: a cube, or not measurable)."""
        for key, variant in self.state(block).get("variants", {}).items():
            variant = variant[0] if isinstance(variant, list) else variant
            have = dict(kv.split("=") for kv in key.split(",") if "=" in kv)
            if any(have.get(a) != b for a, b in props.items()):
                continue
            els = self.elements(variant["model"])
            if not els:
                return None
            lo = min(min(e["from"][0], e["from"][2]) for e in els)
            hi = max(max(e["to"][0], e["to"][2]) for e in els)
            return max(0.0, -lo, hi - 16.0)
        return None


def build(jar):
    """The tag entries and the data-map values, checked against the jar; and what is wrong with the table."""
    tags, data, wrong, notes = {}, {}, [], []
    for pool, chosen in TABLE.items():
        ids = []
        for pick in chosen:
            if jar.state(pick.block) is None:
                wrong.append(f"{pool}: no block {MOD}:{pick.block}")
                continue
            have = jar.properties(pick.block)
            props = dict(pick.props)
            for name, value in ALONE.items():
                if name in have and name not in props:
                    props[name] = value
            for name, value in props.items():
                if name not in have:
                    wrong.append(f"{pool}: {pick.block} has no property {name}")
                elif value not in have[name]:
                    wrong.append(f"{pool}: {pick.block} has no {name}={value} (it has {sorted(have[name])})")
            if pool.startswith(CUBES):
                # (a cube that can be turned, its picture having a way up, is placed as it comes)
                if set(have) - {"facing"} or not jar.cube(pick.block):
                    wrong.append(f"{pool}: {pick.block} is not a plain cube (it has {sorted(have)})")
            else:
                reach = jar.reach(pick.block, props)
                if reach is not None and reach > REACH and not pick.wide:
                    wrong.append(f"{pool}: {pick.block} reaches {reach:.0f} px outside its cell (wide=True to allow)")
                notes.append((pool, pick.block, sorted(have), reach))
            ids.append(f"{MOD}:{pick.block}")
            if pool.startswith(CUBES):
                continue
            value = dict(data.get(f"{MOD}:{pick.block}", {}))
            if "facing" in have:
                value["facingOffset"] = 180
            if props:
                merged = dict(value.get("props", {}))
                for name, v in props.items():
                    if merged.get(name, v) != v:
                        wrong.append(f"{pick.block} is given {name}={merged[name]} in one pool and {v} in another")
                    merged[name] = v
                value["props"] = dict(sorted(merged.items()))
            if "form" in have:
                value["vary"] = ["form"]
            if value:
                data[f"{MOD}:{pick.block}"] = value
        if len(set(ids)) != len(ids):
            wrong.append(f"{pool}: a block is listed twice")
        tags[pool] = ids
    return tags, data, wrong, notes


def write(root, tags, data):
    base = os.path.join(root, "src/main/resources/data/cityworld")
    tag_dir = os.path.join(base, "tags", "block" if os.path.isdir(os.path.join(base, "tags", "block")) else "blocks")
    ours = lambda v: (v["id"] if isinstance(v, dict) else v).startswith(MOD + ":")
    changed = 0
    for dirpath, _, files in os.walk(tag_dir):
        for name in files:
            path = os.path.join(dirpath, name)
            pool = os.path.relpath(path, tag_dir)[:-5].replace(os.sep, "/")
            doc = json.load(open(path, encoding="utf-8"))
            kept = [v for v in doc["values"] if not ours(v)]
            added = [{"id": i, "required": False} for i in tags.get(pool, [])]
            if not added and len(kept) == len(doc["values"]):
                continue
            values = kept + added
            if pool.startswith("furniture/"):  # role files are kept sorted by id; the others keep their order
                values.sort(key=lambda v: v["id"] if isinstance(v, dict) else v)
            doc["values"] = values
            with open(path, "w", encoding="utf-8") as fh:
                json.dump(doc, fh, indent=2)
                fh.write("\n")
            changed += 1
    missing = [p for p in tags if tags[p] and not os.path.exists(os.path.join(tag_dir, p + ".json"))]
    if missing:
        sys.exit(f"no such pool file under {tag_dir}: {missing}")
    path = os.path.join(base, "data_maps/block/furniture.json")
    doc = json.load(open(path, encoding="utf-8"))
    values = {k: v for k, v in doc["values"].items() if not k.startswith(MOD + ":")}
    for block, value in data.items():
        values[block] = {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": MOD}], "value": value}
    doc["values"] = dict(sorted(values.items()))
    with open(path, "w", encoding="utf-8") as fh:
        json.dump(doc, fh, indent=2)
        fh.write("\n")
    print(f"yuushya: {sum(map(len, tags.values()))} entries in {len(tags)} pools ({changed} tag files written), "
          f"{len(data)} furniture-map entries, under {root}")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--jar", required=True)
    ap.add_argument("--root", default=os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
    ap.add_argument("--report", action="store_true")
    args = ap.parse_args()
    tags, data, wrong, notes = build(Jar(args.jar))
    if args.report:
        for pool, block, have, reach in notes:
            print(f"{pool:22s} {block:40s} {','.join(have) or '-':22s} reach {'-' if reach is None else format(reach, '.0f')}"
                  f"  {json.dumps(data.get(MOD + ':' + block, {}))}")
    if wrong:
        sys.exit("yuushya: the table does not fit the jar:\n  " + "\n  ".join(wrong))
    if not args.report:
        write(os.path.abspath(args.root), tags, data)


if __name__ == "__main__":
    main()
