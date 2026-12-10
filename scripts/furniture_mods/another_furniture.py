"""Another Furniture (`another_furniture`): Forge 1.20.1 (3.0.x) and NeoForge 1.21.1 (4.0.x), the same 177 ids.

Measured from its models (unrotated variant `facing=north`): a chair's backrest, a sofa's back, a shelf's wall
side, a curtain's rail and a wall lamp's plate are all on the SOUTH side, and a drawer's front is its north face:
`facing` is the way a piece fronts, offset 0 throughout.

Its pieces join by their own properties, worked out from their neighbours: a table's legs (`leg_1..4`), a sofa's
`type`, a shelf's and a curtain's `horizontal`/`vertical`. Each is `join=True`.

A sofa works its `type` out from a `Level` only: during generation it answers nothing (4.0.3 checks first; 3.0.4
for 1.20.1 casts, and threw), so its runs are joined when the chunk is finished (`SupportBlocks.joinWhenFinished`):
85 of 85 pairs on a 1.21.1 server, 124 of 124 on a 1.20.1 one. Its curtains stood `horizontal=single` side by
side in both (not looked into).

Not used: shutters, flower boxes and the awning (outside a window; no pool stands things there yet), the tall
stool (a bar stool, too high for a table), the service bell.
"""
from furniture_table import Mod, Pick, Part, picks, each
from furniture_mods import WOODS, COLOURS, CALM

CURTAINS = picks(each("{}_curtain", ["white", "red", "blue", "yellow", "cyan", "green"]), join=True, open="true")

MOD = Mod(
    "another_furniture", "Another Furniture", offset=0,
    alone={"type": "single", "horizontal": "single", "tucked": "false", "open": "false", "low": "false"},
    table={
        # a chair's back comes in eleven carvings (`variant`), picked by where it stands
        "furniture/chair": picks(each("{}_chair", WOODS), vary=["variant"])
                           + picks(each("{}_stool", ["white", "light_gray", "brown", "red", "blue"])),
        "furniture/table": picks(each("{}_table", WOODS), join=True),
        "furniture/sofa": picks(each("{}_sofa", COLOURS), join=True),
        "furniture/drawer": picks(each("{}_drawer", WOODS)),
        "furniture/shelf": picks(each("{}_shelf", WOODS), join=True),
        # its lamp is three things by `facing`: `up` a table lamp, a side a wall lamp, and `base=false` on a
        # `lamp_connector` post a floor lamp. A block is stood one way only, so the colours are shared out.
        "furniture/lamp": picks(each("{}_lamp", ["white", "light_gray", "yellow", "red", "blue", "green"]),
                                facing="up", base="true", lit="true"),
        "furniture/floor_lamp": [Pick(f"{c}_lamp_connector", base="true",
                                      parts=[Part(f"{c}_lamp", up=1, facing="up", base="false", lit="true")])
                                 for c in ("white", "light_gray", "yellow", "orange", "brown", "black")],
        "decor/wall": picks(each("{}_lamp", ["orange", "brown", "gray", "black"]), base="true", lit="true"),
        "decor/curtain": CURTAINS,
        # standing single (as they do: see above) each is drawn as a pelmet, 8 to 16 px
        "decor/pelmet": CURTAINS,
    })
