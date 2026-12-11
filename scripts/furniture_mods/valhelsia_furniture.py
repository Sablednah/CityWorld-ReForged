"""Valhelsia Furniture (`valhelsia_furniture`): Forge 1.20.1 and NeoForge 1.21.1 and 26.x, the same 748 ids; needs
Valhelsia Core.

Measured from its models (unrotated variant `facing=north`): a chair's back and a curtain's rail are on the SOUTH
side: `facing` is the way a piece fronts, offset 0. Its tables join by `north`/`east`/`south`/`west`, its desks
by `left`/`right`, its curtains by `part`: each `join=True`. The tables do join in a generated city; the desks
and curtains do not: a desk's `updateShape` only copies the flag of the desk beside it, and it is
`getStateForPlacement` that sets one, so two desks join only as a player places the second.

1.1.0 on 26.2 fails to load beside many other mods (`RegistryHelper`: Valhelsia Core's instance is null): the
dependency on its library has no ordering and the mods are constructed at once. Alone with CityWorld it loads.

It makes every chair and table in ten woods by sixteen cloths: the pools take the bare woods and a few
upholstered ones, or its 330 chairs would be every chair in the city.
"""
from furniture_table import Mod, picks, each
from furniture_mods import CALM

ITS_WOODS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "crimson", "warped"]
PADDED = [f"{c}_upholstered_{w}_chair" for c in ("white", "gray", "brown", "red", "blue", "green")
          for w in ("oak", "spruce", "dark_oak")]

CURTAINS = picks(each("open_{}_curtain", ["white", "red", "blue", "yellow", "cyan", "green"]), join=True)

MOD = Mod(
    "valhelsia_furniture", "Valhelsia Furniture", offset=0,
    alone={},
    table={
        "furniture/chair": picks(each("{}_chair", ITS_WOODS) + PADDED + each("{}_stool", ITS_WOODS)),
        "furniture/table": picks(each("{}_table", ITS_WOODS), join=True),
        "furniture/desk": picks(each("{}_desk", ITS_WOODS) + each("{}_desk_drawer", ITS_WOODS), join=True),
        "furniture/lamp": picks(each("{}_fabric_desk_lamp", CALM), switched_on="true"),
        "decor/curtain": CURTAINS,
        # standing single (as they do: see above) each is a rail with its drapes, whole in one cell: one in each
        # row of a window was a rail across the middle of the glass (owner on 26.3, 2026-12-11)
        "decor/pelmet": CURTAINS,
    })
