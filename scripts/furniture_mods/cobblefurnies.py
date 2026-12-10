"""CobbleFurnies (`cobblefurnies`): NeoForge 1.21.1 and 26.3; needs Architectury, Athena and Kotlin for Forge
(Cobblemon is optional: it is furniture for any house).

Measured from its models (unrotated variant `facing=north`): a chair's, an armchair's and a sofa's back and a
toilet's cistern are on the SOUTH side, a fridge's door and the television's screen on the north: `facing` is the
way a piece fronts, offset 0.

Its tables join by `north`/`east`/`south`/`west`, its sofas by `type`, its sinks and cookers by `connected_left`
/`connected_right`, its kitchen units (`cabinetry`) by `shape` (`default` alone), its curtains by
`horizontal_part`/`vertical_part`: each `join=True`.

Not used: the Poké Ball chair and desk, the arcade machines and the statues (a Pokémon Center's, not a home's),
armchairs (one seat: neither a dining chair nor a run of couch), wall cabinets and shelf brackets (no pool hangs
a thing over a counter), its floors and tiles.
"""
from furniture_table import Mod, Pick, picks, each
from furniture_mods import WOODS, COLOURS, CALM

# Cobblemon's two woods, where there is a Cobblemon (the 26.3 build has none)
COBBLE, WITH = ["apricorn", "saccharine"], ("1.21.1",)

MOD = Mod(
    "cobblefurnies", "CobbleFurnies", offset=0,
    alone={"type": "single", "open": "false"},
    table={
        "furniture/chair": picks(each("{}_chair", WOODS)) + picks(each("{}_chair", COBBLE), only=WITH) + picks(each("{}_chair", CALM))
                           + picks(each("{}_stool", ["white", "gray", "brown", "red"])),
        "furniture/table": picks(each("{}_table", WOODS) + each("{}_table", CALM), join=True)
                           + picks(each("{}_table", COBBLE), join=True, only=WITH),
        "furniture/sofa": picks(each("{}_sofa", COLOURS), join=True),
        "furniture/cabinet": picks(each("{}_cabinet", WOODS)) + picks(each("{}_cabinet", COBBLE), only=WITH),
        "furniture/counter": picks(each("{}_cabinetry", CALM), join=True),
        "furniture/drawer": picks(each("{}_drawer", CALM)) + picks(each("{}_nightstand", WOODS), vary=["concrete_color"])
                            + picks(each("{}_nightstand", COBBLE), vary=["concrete_color"], only=WITH),
        "furniture/sink": picks(each("{}_sink", CALM), join=True),
        "furniture/stove": picks(each("{}_stove", CALM), join=True),
        "furniture/fridge": picks(["light_fridge", "dark_fridge"]),
        "furniture/freezer": picks(["light_freezer", "dark_freezer"]),
        "furniture/toilet": picks(["light_toilet", "dark_toilet"]),
        "furniture/tv": picks(["tv"], vary=["channel"]),
        # its lamp stands (`mount_type=floor`) or is fixed to a wall
        "furniture/lamp": picks(each("{}_lamp", ["white", "light_gray", "yellow", "red", "blue", "green"]),
                                mount_type="floor", lit="true"),
        "decor/curtain": picks(each("{}_curtain", ["white", "red", "blue", "yellow", "cyan", "green"]), join=True,
                               open="true"),
        "decor/floor": picks(["potted_pothos"]),
    })
