"""Unusual Furniture (`unusual_furniture`): NeoForge 1.21.1 (2.0.x) and Forge 1.20.1 (1.1.x). The 1.20.1 build is
an older mod under the same name: the chairs, stools, coffee tables, sofas, drawers, shelves and curtains share
their ids, but it works its looks out as one numbered `blockstate` property where 2.0 has `shape` and `lit`, its
ceiling lamps are spelt `celling`, and it has no table lamps, clock or poster types. Picks marked NEW or OLD are
one version's.

Measured from both versions' models (unrotated variant `facing=north`): a chair's, a sofa's and a bench's back and a
curtain's rail are on the SOUTH side: `facing` is the way a piece fronts, offset 0.

Its lamp (`table_lamp`) stacks by `shape`: `single` on a table, `bottom` under `top` a floor lamp; a block is
stood one way only, so the colours are shared out.

Not used yet: its street things (hydrants, barriers, the manhole), beams, railings and open stairs, plushies,
the tall benches.
"""
from furniture_table import Mod, Pick, picks, each
from furniture_mods import WOODS, COLOURS

NEW, OLD = ("1.21.1",), ("1.20.1",)

MOD = Mod(
    "unusual_furniture", "Unusual Furniture", offset=0,
    alone={"shape": "single", "blockstate": "0"},
    table={
        "furniture/chair": picks(each("{}_chair", WOODS) + each("{}_stool", WOODS)),
        # (its dining tables are drawn two cells wide round one block: the chairs beside one would stand in it)
        "furniture/table": picks(each("{}_coffee_table", WOODS)) + picks(["industrial_coffee_table"], only=NEW),
        "furniture/sofa": picks(each("{}_sofa", COLOURS), join=True),
        "furniture/drawer": picks(each("{}_drawer", WOODS)),
        "furniture/shelf": picks(each("{}_shelf", WOODS)),
        "furniture/lamp": picks(each("{}_table_lamp", ["white", "light_gray", "yellow", "red", "blue", "green"]), only=NEW),
        "furniture/floor_lamp": [Pick(f"{c}_table_lamp", only=NEW, first={"shape": "bottom"}, cells=[(0, 1, 0, {"shape": "top"})])
                                 for c in ("orange", "brown", "gray", "black", "cyan", "pink")],
        "furniture/bin": picks(["trash"], vary=["shape"], only=NEW) + picks(["trash"], vary=["blockstate"], only=OLD),
        "decor/hanging_light": picks(each("{}_ceiling_lamp", WOODS) + ["copper_ceiling_lamp"], lit="true", only=NEW)
                               + picks(each("{}_celling_lamp", WOODS) + ["copper_celling_lamp"], only=OLD),
        "decor/curtain": picks(each("{}_curtain", ["white", "red", "blue", "yellow", "cyan", "green"]), join=True),
        "decor/wall": picks(["wooden_clock"], only=NEW) + picks(["poster"], vary=["poster_type"], only=NEW),
        "decor/floor": picks(["greek_pot", "stone_pot", "huge_pot", "blackstone_pot", "fudge_pot"])
                       + picks(["bauhaus_pot", "tall_terracotta_pot"], only=NEW)
                       + picks(["tall_clay_pot", "vintage_flower_pot", "cat_plush", "cow_plush", "pig_plush"], only=OLD),
    })
