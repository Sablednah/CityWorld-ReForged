#!/usr/bin/env python3
"""Every block in a Yuushya Townscape jar, measured (YUUSHYA-PLAN.md section 8.2).

    python3 scripts/yuushya_inventory.py --jar <yuushya jar>                 # write scripts/yuushya_inventory.json
    python3 scripts/yuushya_inventory.py --jar <jar> --find <word>           # print the rows whose id has <word>
    python3 scripts/yuushya_inventory.py --jar <jar> --low                   # pieces whose collision top is under a block
    python3 scripts/yuushya_inventory.py --jar <jar> --group <item group>    # one creative tab, in its order

Read from the jar, never from GitHub (the repository lags the releases):
  data/yuushya/register/*.json   the mod's own list of blocks: class, creative tab ("item_group"), the models of
                                 each `form`, what a click does ("usage"). A "template" there is a shape made in
                                 every material its `for_class` names: those blocks are `<template>_<material>`.
  assets/yuushya/blockstates/    the properties of each block and the model of each state
  assets/yuushya/models/         the boxes of each model: how far a piece reaches and how tall it is
  data/yuushya/collision/        the real collision shape of a state (1,401 blocks have one): what stands on it
  assets/yuushya/lang/en_us.json names

A row:  id, name, file (the register file it is listed in, or "template:<shape>"), cls, group, props {name: values},
        forms (models of each form), usage, model {lo, hi} (pixels, of the state with every property at its first
        value, `facing=north`), collision_top (pixels; None when the block has no collision file), solid (False when
        the register says has_collision false).
"""
import argparse, json, os, re, sys, zipfile

MOD = "yuushya"
HERE = os.path.dirname(os.path.abspath(__file__))


class Jar:
    def __init__(self, path):
        self.zip = zipfile.ZipFile(path)
        self.names = set(self.zip.namelist())
        self._models = {}

    def json(self, name):
        return json.loads(self.zip.read(name).decode("utf-8")) if name in self.names else None

    def model(self, ref):
        """The boxes of a model (its parents' if it has none of its own), as [(from, to)]."""
        if ref in self._models:
            return self._models[ref]
        ns, path = ref.split(":") if ":" in ref else ("minecraft", ref)
        doc = self.json(f"assets/{ns}/models/{path}.json")
        out = None
        if doc is not None:
            if "elements" in doc:
                out = [(e["from"], e["to"]) for e in doc["elements"]]
            elif "parent" in doc:
                parent = doc["parent"]
                if parent.split(":")[-1] in ("block/cube", "block/cube_all", "block/cube_column", "block/cube_bottom_top",
                                             "block/cube_column_horizontal", "block/orientable", "block/leaves"):
                    out = [([0, 0, 0], [16, 16, 16])]
                else:
                    out = self.model(parent)
        self._models[ref] = out
        return out


def bounds(boxes):
    if not boxes:
        return None
    lo = [min(b[0][i] for b in boxes) for i in range(3)]
    hi = [max(b[1][i] for b in boxes) for i in range(3)]
    return {"lo": [round(v, 2) for v in lo], "hi": [round(v, 2) for v in hi]}


def props_of(state):
    out = {}
    for key in state.get("variants", {}):
        for kv in key.split(","):
            if "=" in kv:
                a, b = kv.split("=")
                out.setdefault(a, [])
                if b not in out[a]:
                    out[a].append(b)
    for part in state.get("multipart", []):
        when = part.get("when", {})
        for cond in when.get("OR", [when]):
            for a, b in cond.items():
                for v in str(b).split("|"):
                    out.setdefault(a, [])
                    if v not in out[a]:
                        out[a].append(v)
    return out


def first_model(state):
    """The model of the plainest state: facing=north, every other property at a stand-alone value if it has one."""
    variants = state.get("variants")
    if variants:
        prefer = {"facing": "north", "pos": "none", "form": "0", "face": "floor", "shape": "straight"}
        # a tall piece (pos bottom/middle/top: fridge, vending machine, car) draws its whole model from the middle
        if any("pos=middle" in key for key in variants) and any("pos=bottom" in key for key in variants):
            prefer["pos"] = "middle"
        best, score = None, -1
        for key, v in variants.items():
            have = dict(kv.split("=") for kv in key.split(",") if "=" in kv)
            s = sum(1 for a, b in prefer.items() if have.get(a) == b)
            if s > score:
                best, score = v, s
        v = best[0] if isinstance(best, list) else best
        return [v["model"]]
    models = []
    for part in state.get("multipart", []):
        apply = part["apply"]
        apply = apply[0] if isinstance(apply, list) else apply
        if not part.get("when"):
            models.append(apply["model"])
    return models or [state["multipart"][0]["apply"]["model"] if isinstance(state["multipart"][0]["apply"], dict)
                      else state["multipart"][0]["apply"][0]["model"]]


def collision_top(doc):
    if not doc:
        return None, None
    best = None
    for st in doc.get("blockstates", []):
        if "facing=north" in st.get("variant", "") or best is None:
            boxes = [(c["from"], c["to"]) for c in st.get("collision", [])]
            best = boxes
            if "facing=north" in st.get("variant", ""):
                break
    if best is None:
        return None, None
    if not best:
        return 0.0, []
    return max(b[1][1] for b in best), best


def register(jar):
    """name -> entry, and the templates and texture names."""
    entries, templates, textures = {}, {}, set()
    for name in sorted(n for n in jar.names if n.startswith(f"data/{MOD}/register/") and n.endswith(".json")):
        base = os.path.basename(name)[:-5]
        doc = jar.json(name)
        for kind, items in doc.items():
            if not isinstance(items, list):
                continue
            for e in items:
                if not isinstance(e, dict) or e.get("class_type") == "_comment" or "name" not in e:
                    continue
                if base == "_class":
                    continue
                if e.get("class_type") == "template":
                    templates[e["name"]] = e
                    continue
                if base in ("texture", "texture_remain"):
                    textures.add(e["name"])
                entries.setdefault(e["name"], dict(e, file=base))
    return entries, templates, textures


def inventory(jar):
    lang = jar.json(f"assets/{MOD}/lang/en_us.json") or {}
    entries, templates, textures = register(jar)
    tnames = sorted(templates, key=len, reverse=True)
    rows = []
    for name in sorted(n for n in jar.names if n.startswith(f"assets/{MOD}/blockstates/") and n.endswith(".json")):
        bid = os.path.basename(name)[:-5]
        state = jar.json(name)
        e = entries.get(bid)
        material = None
        if e is None:
            for t in tnames:
                if bid.startswith(t + "_"):
                    e = dict(templates[t], file="template:" + t)
                    material = bid[len(t) + 1:]
                    break
        e = e or {"file": "?"}
        boxes = []
        for m in first_model(state):
            boxes += jar.model(m) or []
        ctop, cboxes = collision_top(jar.json(f"data/{MOD}/collision/{bid}.json"))
        props = e.get("properties", {})
        rows.append({
            "id": bid,
            "name": lang.get(f"block.{MOD}.{bid}", ""),
            "file": e.get("file"),
            "material": material,
            "cls": e.get("class_type"),
            "kit": (e.get("blockstate") or {}).get("kit"),
            "group": e.get("item_group"),
            "props": props_of(state),
            "forms": [f for f in (e.get("blockstate") or {}).get("forms", [])],
            "usage": e.get("usage"),
            "model": bounds(boxes),
            "collision_top": ctop,
            "solid": props.get("has_collision", True),
            "render": e.get("render_type"),
        })
    return rows


def row_line(r):
    m = r["model"]
    size = "-" if not m else "x{:.0f}..{:.0f} y{:.0f}..{:.0f} z{:.0f}..{:.0f}".format(m["lo"][0], m["hi"][0], m["lo"][1], m["hi"][1], m["lo"][2], m["hi"][2])
    props = ",".join(f"{k}[{len(v)}]" if len(v) > 4 else f"{k}={'/'.join(v)}" for k, v in r["props"].items())
    ct = "-" if r["collision_top"] is None else f"{r['collision_top']:.0f}"
    props = props.replace("facing=east/north/south/west", "F")
    return f"{r['id']:38s} {(r['cls'] or '')[:12]:12s} {size:28s} c{ct:>3} {props}"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--jar", required=True)
    ap.add_argument("--out", default=os.path.join(HERE, "yuushya_inventory.json"))
    ap.add_argument("--find")
    ap.add_argument("--low", action="store_true")
    ap.add_argument("--group")
    args = ap.parse_args()
    rows = inventory(Jar(args.jar))
    if args.find or args.low or args.group:
        for r in rows:
            if args.find and not re.search(args.find, r["id"]):
                continue
            if args.group and r["group"] != args.group:
                continue
            if args.low and not (r["collision_top"] is not None and 0 < r["collision_top"] < 16):
                continue
            print(row_line(r))
        return
    with open(args.out, "w", encoding="utf-8") as fh:
        json.dump({"jar": os.path.basename(args.jar), "blocks": rows}, fh, indent=0, ensure_ascii=False)
        fh.write("\n")
    groups = {}
    for r in rows:
        groups[r["group"]] = groups.get(r["group"], 0) + 1
    print(f"yuushya: {len(rows)} blocks -> {args.out}")
    for g, n in sorted(groups.items(), key=lambda kv: -kv[1]):
        print(f"  {g}: {n}")


if __name__ == "__main__":
    main()
