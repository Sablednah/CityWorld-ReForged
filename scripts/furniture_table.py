"""The table machinery behind scripts/gen_mod_furniture.py: one furniture or decoration mod's blocks, written as
picks into CityWorld's pools, checked against the mod's jar.

This is gen_yuushya_tags.py's machinery made to serve any mod (that script is left as it is: its output is
released). A mod is a file under scripts/furniture_mods/ holding one `MOD = Mod(...)`; see another_furniture.py
for the smallest whole one.

The rules that script paid for hold here:
  * The jar is read only to CHECK the table and to read each block's properties and model. It is never scanned
    for blocks to add: a pool's entries weigh the same, and a mod that makes one shape in sixteen colours would
    bury every other mod's piece.
  * `facing` is MEASURED per family, from the unrotated model's geometry and then by eye on the screenshot rig;
    a mod's `offset` is its usual answer and a pick may carry its own.
  * A property a mod works out from a block's neighbours (a sofa's `type`, a shelf's `horizontal`) is never
    worked out during generation, when nothing updates a block: the table gives its stand-alone value (`alone`),
    and `join=True` has CityWorld ask the block for its shape as it is placed.
"""
import json
import os
import zipfile

# how far outside its cell a model may reach, in pixels, before it needs `wide=True`
REACH = 7.0
# pools that have no file until a mod fills them (a pool not listed here and without a file is a typo)
NEW_POOLS = ("shop/", "furniture/washer", "furniture/hospital_bed", "decor/",
             "road_kit/", "street_lamp/", "roof_kit/", "fittings/", "utility_pole/", "traffic_light/")
# what holds a cell that a one-block model fills beyond its own (Pick.room)
ROOM = ("minecraft:light", {"level": "0"})
# pools of blocks placed as plain blocks by their own code: no furniture-map entry
UNDECLARED = ("fittings/roof_kit", "roof_kit/", "fittings/window", "fittings/utility_pole", "utility_pole/",
              "traffic_light/", "build/")
# pools whose blocks must be whole cubes (a wall is built of them)
CUBES = ("build/",)


class Pick:
    """A block and how it is placed.

    props   set on every placement (`tucked="false"`)
    offset  how far clockwise of its front its `facing` points (None: the mod's usual)
    wide    allow a model that reaches more than REACH pixels outside its cell
    join    the piece joins others like it: CityWorld has the block work its own shape out as it is placed
    cells   a piece of several cells of its own block, one above another or side by side: a list of
            (right, up, back, {props}) for each cell after the first, the first being the block itself
    first   the first cell's own props, when `cells` is given
    stack   a low piece stood so many high as one
    top     a Top: what belongs in the cell above it
    parts   Parts: cells of the piece drawn in another block
    spread  cells its model reaches round its own block, all ways (a rug drawn three by three is 1)
    room    cells its ONE block's model fills beyond its own, as (right, up, back): a fridge two cells high in one
            block is [(0, 1, 0)]. The piece stands only where they are free, and each is then held by a light
            block of level 0 (ROOM: nothing to see, to walk into or to break, and any block replaces it), so no
            clock is hung inside the fridge's top half. A piece whose mod gives it a block per cell wants `cells`.
    vary    properties picked by position (a chair's `variant`)
    weight  how often it is drawn beside the others of its pools (1 unless given): a tag has no weights, so a piece
            in six colours is six times as likely as a piece in one; `weight=0.25` on each of the six makes the
            family count as one and a half. Written to the furniture map, so not for a `build/` pool's blocks
    only    the mod's versions ("1.20.1") this pick is for: left out of every other version's output without a
            word, whether the block is there or not; a pick without `only` that the jar lacks is an error
    """

    def __init__(self, block, offset=None, wide=False, join=False, cells=(), first=None, stack=1, top=None,
                 parts=(), spread=0, vary=(), only=None, room=(), weight=None, **props):
        self.weight = weight
        self.room = [tuple(cell) for cell in room]
        self.block, self.offset, self.wide, self.join = block, offset, wide, join
        self.cells, self.first, self.stack, self.top = list(cells), dict(first or {}), stack, top
        self.parts, self.spread, self.vary, self.only, self.props = list(parts), spread, list(vary), only, props


class Part:
    """A cell of a piece drawn in another block, placed with it or not at all: `right`, `up` and `back` in the
    frame of the block's `facing` (stand where it points, look at it). `turn` is the degrees clockwise this block
    is turned from the piece (a car's back half whose `facing` is its tail: 180)."""

    def __init__(self, block, right=0, up=0, back=0, turn=0, **props):
        self.block, self.right, self.up, self.back, self.turn, self.props = block, right, up, back, turn, props


class Top:
    """A piece's companion, placed in the cell above it when that cell is free: `chance` of the time."""

    def __init__(self, block, chance=1.0, vary=(), **props):
        self.block, self.chance, self.vary, self.props = block, chance, list(vary), props


def picks(items, **kw):
    return [i if isinstance(i, Pick) else Pick(i, **kw) for i in items]


def each(pattern, names):
    """`each("{}_chair", WOODS)`: the pattern filled with each name."""
    return [pattern.format(n) for n in names]


class Mod:
    """One mod's table.

    id      its namespace
    name    how it is called in messages
    offset  the usual `facingOffset` of its oriented pieces (0: `facing` is the front; 180: the back)
    alone   the stand-alone value of each joining property, set where the table does not
    table   pool (a path under tags/block) -> picks
    rooms   name -> a cityworld:room file's body (its `requires` is added)
    spawns  name -> a cityworld:spawn file's body (its `requires_mod` is added)
    fitouts name -> a cityworld:schematic_fitout file's body (its `requires_mod` is added): the mod's blocks at
            cells of a shipped schematic
    subset  the mod's versions ("1.20.1") that have only some of these blocks: there a pick or a spawn whose block
            the jar lacks is left out without a word, as if each were marked `only`
    """

    def __init__(self, id, name, offset=0, alone=None, table=None, rooms=None, spawns=None, subset=(), fitouts=None):
        self.id, self.name, self.offset = id, name, offset
        self.subset = tuple(subset)  # versions whose jar has only some of the blocks: what it lacks is left out
        self.alone, self.table = dict(alone or {}), dict(table or {})
        self.rooms, self.spawns, self.fitouts = dict(rooms or {}), dict(spawns or {}), dict(fitouts or {})


class Jar:
    def __init__(self, path):
        self.path = path
        self.zip = zipfile.ZipFile(path)
        self.names = set(self.zip.namelist())
        self.namespaces = {n.split("/")[1] for n in self.names
                           if n.startswith("assets/") and "/blockstates/" in n and n.endswith(".json")}

    def state(self, ns, block):
        name = f"assets/{ns}/blockstates/{block}.json"
        return json.loads(self.zip.read(name)) if name in self.names else None

    def properties(self, ns, block):
        """property -> the values the blockstate file names, and whether the file is a multipart one (which
        names only the values it draws something for: a property it never mentions cannot be checked)."""
        out, doc = {}, self.state(ns, block)
        for key in doc.get("variants", {}):
            for kv in key.split(","):
                if "=" in kv:
                    a, b = kv.split("=", 1)
                    out.setdefault(a, set()).add(b)
        multipart = "multipart" in doc
        for part in doc.get("multipart", []):
            when = part.get("when", {})
            for clause in when.get("OR") or when.get("AND") or [when]:
                for a, b in clause.items():
                    if isinstance(b, str):
                        out.setdefault(a, set()).update(b.split("|"))
        return out, multipart

    def elements(self, ref, depth=0):
        ns, path = ref.split(":") if ":" in ref else ("minecraft", ref)
        name = f"assets/{ns}/models/{path}.json"
        if name not in self.names or depth > 8:
            return None
        model = json.loads(self.zip.read(name))
        if "elements" in model:
            return model["elements"]
        return self.elements(model["parent"], depth + 1) if "parent" in model else None

    def cube(self, ns, block):
        for variant in self.state(ns, block).get("variants", {}).values():
            variant = variant[0] if isinstance(variant, list) else variant
            els = self.elements(variant["model"])
            if els is None:
                continue  # its parent is one of the game's (cube_all, cube_column...)
            lo = [min(e["from"][i] for e in els) for i in range(3)]
            hi = [max(e["to"][i] for e in els) for i in range(3)]
            if lo != [0, 0, 0] or hi != [16, 16, 16]:
                return False
        return True

    def reach(self, ns, block, props):
        """How far the model placed with these props reaches outside its cell (None: not measurable)."""
        for key, variant in self.state(ns, block).get("variants", {}).items():
            variant = variant[0] if isinstance(variant, list) else variant
            have = dict(kv.split("=", 1) for kv in key.split(",") if "=" in kv)
            if any(have.get(a, b) != b for a, b in props.items()):
                continue
            els = self.elements(variant["model"])
            if not els:
                return None
            lo = min(min(e["from"][0], e["from"][2]) for e in els)
            hi = max(max(e["to"][0], e["to"][2]) for e in els)
            return max(0.0, -lo, hi - 16.0)
        return None


def build(mod, jar, version=None):
    """The tag entries and the data-map values of one mod, checked against its jar; what is wrong with the table;
    and a line per pick for the report."""
    ns = mod.id
    tags, data, wrong, notes, seen_layout = {}, {}, [], [], {}

    def check(where, block, props):
        have, multipart = jar.properties(ns, block)
        for name, value in props.items():
            if name not in have:
                if not multipart:
                    wrong.append(f"{where}: {block} has no property {name}")
            elif value not in have[name] and not multipart:
                wrong.append(f"{where}: {block} has no {name}={value} (it has {sorted(have[name])})")
        return have

    for pool, chosen in mod.table.items():
        ids = []
        for pick in chosen:
            # a pick for other versions of the mod: the block may be here too, shaped another way (a bin whose
            # looks are `shape` in one version and `blockstate` in another is two picks)
            if pick.only is not None and version is not None and version not in pick.only:
                continue
            if jar.state(ns, pick.block) is None:
                if version in mod.subset:
                    continue
                if pick.only is None or (version is not None and version in pick.only):
                    wrong.append(f"{pool}: no block {ns}:{pick.block}")
                continue
            have, _ = jar.properties(ns, pick.block)
            props = {k: str(v) for k, v in pick.props.items()}
            for name, value in mod.alone.items():
                if name in have and name not in props and name not in pick.vary and not pick.join:
                    props[name] = value
            check(pool, pick.block, props)
            if pool.startswith(CUBES):
                if set(have) - {"facing", "axis"} or not jar.cube(ns, pick.block):
                    wrong.append(f"{pool}: {pick.block} is not a plain cube (it has {sorted(have)})")
            else:
                reach = jar.reach(ns, pick.block, props)
                if reach is not None and reach > REACH and not pick.wide and not pick.room:
                    wrong.append(f"{pool}: {pick.block} reaches {reach:.0f} px outside its cell (wide=True to allow)")
                notes.append((pool, pick.block, sorted(have), reach))
            ids.append(f"{ns}:{pick.block}")
            if pool.startswith(UNDECLARED):
                continue
            value = dict(data.get(f"{ns}:{pick.block}", {}))
            if "facing" in have and "facing" not in props:
                value["facingOffset"] = mod.offset if pick.offset is None else pick.offset
            if props:
                merged = dict(value.get("props", {}))
                for name, v in props.items():
                    if merged.get(name, v) != v:
                        wrong.append(f"{pick.block} is given {name}={merged[name]} in one pool and {v} in another")
                    merged[name] = v
                value["props"] = dict(sorted(merged.items()))
            if pick.vary:
                for name in pick.vary:
                    if name not in have:
                        wrong.append(f"{pool}: {pick.block} has no property {name} to vary")
                value["vary"] = pick.vary
            if pick.join:
                value["reconnect"] = True
            if pick.spread:
                value["spread"] = pick.spread
            if pick.weight is not None and pick.weight != 1:
                if not 0 <= pick.weight <= 100:
                    wrong.append(f"{pool}: {pick.block} has a weight outside 0 to 100")
                if value.get("weight", pick.weight) != pick.weight:
                    wrong.append(f"{pick.block} is given two weights in two pools (the map is by block)")
                value["weight"] = pick.weight
            if pick.top:
                t = pick.top
                if jar.state(ns, t.block) is None:
                    wrong.append(f"{pool}: {pick.block}'s companion {ns}:{t.block} does not exist")
                else:
                    check(f"{pool}: companion of {pick.block}", t.block, {k: str(v) for k, v in t.props.items()})
                    top = {"block": f"{ns}:{t.block}"}
                    if t.props:
                        top["props"] = {k: str(v) for k, v in sorted(t.props.items())}
                    if t.vary:
                        top["vary"] = t.vary
                    if t.chance < 1:
                        top["chance"] = t.chance
                    value["top"] = top
            layout = None
            if pick.cells:
                layout = [{"props": {k: str(v) for k, v in sorted(pick.first.items())}} if pick.first else {}]
                check(pool, pick.block, {k: str(v) for k, v in pick.first.items()})
                for right, up, back, cell_props in pick.cells:
                    check(pool, pick.block, {k: str(v) for k, v in cell_props.items()})
                    cell = {k: v for k, v in (("right", right), ("up", up), ("back", back)) if v}
                    if cell_props:
                        cell["props"] = {k: str(v) for k, v in sorted(cell_props.items())}
                    layout.append(cell)
            elif pick.stack > 1:
                layout = [{"up": n} if n else {} for n in range(pick.stack)]
            if pick.parts:
                layout = list(layout or [{}])
                for part in pick.parts:
                    if jar.state(ns, part.block) is None:
                        wrong.append(f"{pool}: {pick.block}'s part {ns}:{part.block} does not exist")
                        continue
                    check(f"{pool}: part of {pick.block}", part.block, {k: str(v) for k, v in part.props.items()})
                    cell = {k: v for k, v in (("right", part.right), ("up", part.up), ("back", part.back)) if v}
                    if part.props:
                        cell["props"] = {k: str(v) for k, v in sorted(part.props.items())}
                    cell["block"] = f"{ns}:{part.block}"
                    if part.turn:
                        cell["turn"] = part.turn
                    layout.append(cell)
            if pick.room:
                layout = list(layout or [{}])
                for right, up, back in pick.room:
                    cell = {k: v for k, v in (("right", right), ("up", up), ("back", back)) if v}
                    if not cell or any(cell == {k: v for k, v in c.items() if k in ("right", "up", "back")} for c in layout):
                        wrong.append(f"{pool}: {pick.block}'s room {(right, up, back)} is a cell it already has")
                    cell["props"] = dict(ROOM[1])
                    cell["block"] = ROOM[0]
                    layout.append(cell)
            if layout:
                value["layout"] = layout
            if seen_layout.setdefault(pick.block, layout) != layout:  # (the map is by block, not by pool)
                wrong.append(f"{pick.block} is stood two ways in two pools")
            if value:
                data[f"{ns}:{pick.block}"] = value
        if len(set(ids)) != len(ids):
            wrong.append(f"{pool}: a block is listed twice")
        tags[pool] = ids
    return tags, data, wrong, notes


# A mod may list in one of the game's own tags a block that is not what the tag's name says: Cluttered's spools of
# thread and seal plushes are in #minecraft:wool, and CityWorld built towers of spools (owner, 2026-12-10). A pool
# that draws from an outside tag takes such a block out again with a `remove` entry.
DOOR = {"facing", "half", "hinge", "open", "powered"}
SHAPES = {"fittings/door": DOOR, "fittings/interior_door": DOOR, "fittings/store_door": DOOR,
          "fittings/trapdoor": {"facing", "half", "open", "powered", "waterlogged"}}


def tag_dir_of(root):
    base = os.path.join(root, "src/main/resources/data/cityworld/tags")
    return os.path.join(base, "block" if os.path.isdir(os.path.join(base, "block")) else "blocks")


def misfits(root, jar):
    """pool -> the jar's own blocks that reach it through an outside tag and do not belong: in a `build/` pool one
    that is not a plain cube, in a door pool one with a property no door has (Create's sliding doors: `visible`)."""
    tag_dir, out = tag_dir_of(root), {}
    for dirpath, _, files in os.walk(tag_dir):
        for name in files:
            pool = os.path.relpath(os.path.join(dirpath, name), tag_dir)[:-5].replace(os.sep, "/")
            if not (pool.startswith("build/") or pool in SHAPES):
                continue
            for v in json.load(open(os.path.join(dirpath, name), encoding="utf-8"))["values"]:
                tag = v["id"] if isinstance(v, dict) else v
                if not tag.startswith("#") or tag.startswith("#cityworld:"):
                    continue
                ns, path = tag[1:].split(":")
                for sub in ("block", "blocks"):
                    entry = f"data/{ns}/tags/{sub}/{path}.json"
                    if entry not in jar.names:
                        continue
                    for w in json.loads(jar.zip.read(entry)).get("values", []):
                        block = w["id"] if isinstance(w, dict) else w
                        if block.startswith("#") or block.split(":")[0] not in jar.namespaces:
                            continue
                        if jar.state(*block.split(":", 1)) is None:
                            continue
                        have, _ = jar.properties(*block.split(":", 1))
                        if pool in SHAPES:
                            odd = bool(set(have) - SHAPES[pool])
                        else:
                            odd = bool(set(have) - {"facing", "axis"}) or not jar.cube(*block.split(":", 1))
                        if odd and block not in out.setdefault(pool, []):
                            out[pool].append(block)
    return out


def write_removals(root, namespaces, removals):
    """Each pool's `remove` list: these namespaces' entries are replaced by the ones given, the rest are kept."""
    tag_dir, prefixes, changed = tag_dir_of(root), tuple(n + ":" for n in namespaces), 0
    for dirpath, _, files in os.walk(tag_dir):
        for name in files:
            path = os.path.join(dirpath, name)
            pool = os.path.relpath(path, tag_dir)[:-5].replace(os.sep, "/")
            doc = json.load(open(path, encoding="utf-8"))
            before = doc.get("remove", [])
            kept = [v for v in before if not (v["id"] if isinstance(v, dict) else v).startswith(prefixes)]
            after = kept + [{"id": i, "required": False} for i in sorted(removals.get(pool, []))]
            if after == before:
                continue
            if after:
                doc["remove"] = after
            else:
                del doc["remove"]
            with open(path, "w", encoding="utf-8") as fh:
                json.dump(doc, fh, indent=2)
                fh.write("\n")
            changed += 1
    return changed


def write(root, mod_ids, tags, data):
    """Writes the pools and the furniture map of the given mods into a checkout: every entry of theirs already in
    the files is taken out first, so a pick removed from a table goes from the files too; no other mod's entry is
    touched."""
    base = os.path.join(root, "src/main/resources/data/cityworld")
    tag_dir = os.path.join(base, "tags", "block" if os.path.isdir(os.path.join(base, "tags", "block")) else "blocks")
    prefixes = tuple(m + ":" for m in mod_ids)
    ours = lambda v: (v["id"] if isinstance(v, dict) else v).startswith(prefixes)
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
    for pool in [p for p in tags if tags[p] and not os.path.exists(os.path.join(tag_dir, p + ".json"))]:
        if not pool.startswith(NEW_POOLS):
            raise SystemExit(f"no such pool file under {tag_dir}: {pool}")
        path = os.path.join(tag_dir, pool + ".json")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w", encoding="utf-8") as fh:
            json.dump({"replace": False, "values": [{"id": i, "required": False} for i in tags[pool]]}, fh, indent=2)
            fh.write("\n")
        changed += 1
    path = os.path.join(base, "data_maps/block/furniture.json")
    doc = json.load(open(path, encoding="utf-8"))
    # everyone else's entries stay in the order they are in (a line's file is not sorted, and sorting it is
    # 4,500 lines of diff that change nothing); these mods' entries follow, sorted
    values = {k: v for k, v in doc["values"].items() if not k.startswith(prefixes)}
    for block in sorted(data):
        values[block] = {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": block.split(":")[0]}],
                         "value": data[block]}
    doc["values"] = values
    with open(path, "w", encoding="utf-8") as fh:
        json.dump(doc, fh, indent=2)
        fh.write("\n")
    return changed


def write_folder(root, kind, mod_id, docs):
    """A mod's cityworld:room, cityworld:spawn or cityworld:schematic_fitout files: its folder is emptied and
    written again."""
    folder = os.path.join(root, "src/main/resources/data/cityworld/cityworld", kind, mod_id)
    if os.path.isdir(folder):
        for old in os.listdir(folder):
            os.remove(os.path.join(folder, old))
    if not docs:
        if os.path.isdir(folder):
            os.rmdir(folder)
        return
    os.makedirs(folder, exist_ok=True)
    for name, doc in docs.items():
        with open(os.path.join(folder, name + ".json"), "w", encoding="utf-8") as fh:
            json.dump(doc, fh, indent=2)
            fh.write("\n")
