#!/usr/bin/env python3
"""Furniture and decoration mods into CityWorld's pools, one table a mod (scripts/furniture_mods/<mod id>.py).

    python3 scripts/gen_mod_furniture.py --jars <folder or jar>...                 # write this checkout's files
    python3 scripts/gen_mod_furniture.py --jars <...> --root <checkout>            # write another checkout's
    python3 scripts/gen_mod_furniture.py --jars <...> --report [--only <mod id>]   # print what was measured
    python3 scripts/gen_mod_furniture.py --jars <...> --version 1.20.1             # which of a mod's versions

A mod is written only when its jar is among those given: a mod whose jar is not there keeps the entries it has
(never dropped, the trap gen_furniture_tags.py's full run has). Give the jars of the Minecraft version the
checkout is for: a mod's ids can differ between its versions (Unusual Furniture's do), and an entry for a block
that version lacks is an error line in the log of every world. A line without the mod at all (1.21.11) takes
whichever jar is newest: none of its entries load there.

Writes, for each mod,
  data/cityworld/tags/block/<pool>.json          optional entries ("required": false)
  data/cityworld/data_maps/block/furniture.json  how each piece is turned and which of its states is placed
  data/cityworld/cityworld/room/<mod>/, spawn/<mod>/   where its table has rooms or spawns
"""
import argparse
import importlib
import json
import os
import pkgutil
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import furniture_table as ft  # noqa: E402
import furniture_mods  # noqa: E402


def tables():
    out = {}
    for info in pkgutil.iter_modules(furniture_mods.__path__):
        mod = importlib.import_module("furniture_mods." + info.name).MOD
        out[mod.id] = mod
    return out


def find_jars(paths):
    found = []
    for path in paths:
        if os.path.isdir(path):
            found += [os.path.join(path, n) for n in sorted(os.listdir(path)) if n.endswith(".jar")]
        else:
            found.append(path)
    return found


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--jars", nargs="+", required=True)
    ap.add_argument("--root", default=os.path.join(HERE, ".."))
    ap.add_argument("--version", help="the mods' Minecraft version, for picks marked only=")
    ap.add_argument("--only", action="append", help="a mod id (may be given more than once)")
    ap.add_argument("--report", action="store_true")
    args = ap.parse_args()
    mods = tables()
    if args.only:
        mods = {k: v for k, v in mods.items() if k in args.only}
    jars, removals, scanned = {}, {}, set()
    for path in find_jars(args.jars):
        try:
            jar = ft.Jar(path)
        except Exception as e:  # (a folder of mods holds things that are not zips)
            print(f"skipped {path}: {e}", file=sys.stderr)
            continue
        for ns in jar.namespaces & set(mods):
            jars[ns] = jar
        # every jar given, a library too (Create's sliding doors are in #minecraft:wooden_doors): what it lists in
        # an outside tag that a building or a door pool draws from, and is not such a block
        if not args.only:
            scanned |= jar.namespaces
            for pool, blocks in ft.misfits(os.path.abspath(args.root), jar).items():
                removals.setdefault(pool, []).extend(blocks)
                print(f"{pool}: takes out {', '.join(blocks)}")
    all_tags, all_data, wrong, done, spawns = {}, {}, [], [], {}
    for ns, mod in sorted(mods.items()):
        if ns not in jars:
            print(f"{mod.name}: no jar given, its entries are left as they are")
            continue
        tags, data, bad, notes = ft.build(mod, jars[ns], args.version)
        wrong += [f"{mod.name}: {w}" for w in bad]
        # a spawn's block must be the mod's own and in this jar; one marked "only" (versions) is left out elsewhere
        kept = {}
        for name, body in mod.spawns.items():
            body = dict(body)
            only = body.pop("only", None)
            block = body.get("block", "").split("[")[0].split("{")[0]
            # ("#tag": one of a block tag's blocks, 7.6: the tag is this table's own pool or another's)
            if block and not block.startswith("#") and jars[ns].state(*block.split(":", 1)) is None:
                if args.version not in mod.subset and (only is None or (args.version and args.version in only)):
                    wrong.append(f"{mod.name}: spawn {name}: no block {block}")
                continue
            kept[name] = body
        spawns[ns] = kept
        if args.report:
            for pool, block, have, reach in notes:
                print(f"{pool:22s} {ns + ':' + block:52s} {','.join(have) or '-':30s} reach "
                      f"{'-' if reach is None else format(reach, '.0f')}  {json.dumps(data.get(ns + ':' + block, {}))}")
        for pool, ids in tags.items():
            all_tags.setdefault(pool, []).extend(ids)
        all_data.update(data)
        done.append(mod)
        print(f"{mod.name}: {sum(map(len, tags.values()))} entries in {len(tags)} pools, {len(data)} furniture-map "
              f"entries, {len(mod.rooms)} rooms, {len(mod.spawns)} spawns  ({os.path.basename(jars[ns].path)})")
    if wrong:
        sys.exit("the tables do not fit the jars:\n  " + "\n  ".join(wrong))
    if args.report or not done:
        return
    root = os.path.abspath(args.root)
    changed = ft.write(root, [m.id for m in done], all_tags, all_data)
    changed += ft.write_removals(root, scanned, removals)
    for mod in done:
        ft.write_folder(root, "room", mod.id,
                        {n: dict(r, requires=[mod.id], weight=r.get("weight", 2)) for n, r in mod.rooms.items()})
        ft.write_folder(root, "spawn", mod.id, {n: dict(s, requires_mod=mod.id) for n, s in spawns[mod.id].items()})
        ft.write_folder(root, "schematic_fitout", mod.id,
                        {n: dict(f, requires_mod=mod.id) for n, f in mod.fitouts.items()})
    print(f"{changed} tag files written under {root}")


if __name__ == "__main__":
    main()
