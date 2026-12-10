"""Handcrafted (`handcrafted`): Forge 1.20.1 (3.0.x) and NeoForge 1.21.1 (4.0.x), the same ids; needs Resourceful Lib.

Measured from its models (unrotated variant `facing=north`): a chair's and a couch's back are on the SOUTH side,
a drawer's, a cupboard's and the oven's fronts are their north faces: `facing` is the way a piece fronts, offset 0.
Its bed is a vanilla bed in everything but looks (`part` foot and head, `facing` from foot to head): offset 180
and the head one cell along `facing`, as vanilla's.

`color` is a cushion or a cloth (`none`: bare wood) and `type` a look the player picks with a tool: a bed's colour
and a cupboard's or a counter's look are picked by where it stands. A couch's colour is left as it comes, since
each cell of a run would pick its own.

Not used: the trims (building details), cushions, the tall benches, the two-cell trophies, the kitchen hood.
"""
from furniture_table import Mod, Pick, picks, each
from furniture_mods import WOODS

SMALL_TROPHIES = ["bear", "fox", "goat", "salmon", "wolf", "pufferfish", "tropical_fish"]

MOD = Mod(
    "handcrafted", "Handcrafted", offset=0,
    alone={"shape": "single"},
    table={
        "furniture/chair": picks(each("{}_chair", WOODS)),
        "furniture/sofa": picks(each("{}_couch", WOODS), join=True),
        "furniture/table": picks(each("{}_table", WOODS), join=True),
        "furniture/desk": picks(each("{}_desk", WOODS)),
        "furniture/counter": picks(each("{}_counter", WOODS), vary=["type"]),
        "furniture/cabinet": picks(each("{}_cupboard", WOODS), vary=["type"]),
        "furniture/drawer": picks(each("{}_drawer", WOODS), vary=["type"]) + picks(each("{}_nightstand", WOODS)),
        "furniture/shelf": picks(each("{}_shelf", WOODS), join=True, vary=["type"]),
        "furniture/bed": [Pick(f"{w}_fancy_bed", offset=180, wide=True, vary=["color"], first={"part": "foot"},
                               cells=[(0, 0, -1, {"part": "head"})]) for w in WOODS],
        "furniture/stove": picks(["oven"]),
        "decor/surface": picks(["wood_plate", "terracotta_plate", "white_plate", "wood_cup", "terracotta_cup",
                                "wood_bowl", "terracotta_bowl"], vary=["pieces"])
                         + picks(["wood_crockery_combo", "terracotta_crockery_combo", "white_crockery_combo"])
                         + picks(["berry_jam_jar"], vary=["jars"]),
        "decor/desk": picks(["stackable_book"], vary=["books", "seed"]),
        "decor/floor": picks(["terracotta_medium_pot", "terracotta_wide_pot", "terracotta_thick_pot",
                              "terracotta_thin_pot"]),
        "decor/wall": picks(each("{}_trophy", SMALL_TROPHIES)),
    })
