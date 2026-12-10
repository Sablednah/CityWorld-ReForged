"""Create: Interiors (`interiors`): Forge 1.20.1 and NeoForge 1.21.1; an add-on for Create, which it needs.

Measured from its models (unrotated variant `facing=north`): a chair's back is on the SOUTH side: `facing` is the
way a piece fronts, offset 0. Its chairs are upholstered seats that join into a couch (`armrests` both, left,
right or none, worked out from the seats beside one): `join=True`, in the sofa pool.

Not used: the floor chairs and cushions (seats with no legs), the wall-mounted table.
"""
from furniture_table import Mod, picks, each
from furniture_mods import COLOURS

MOD = Mod(
    "interiors", "Create: Interiors", offset=0,
    alone={"armrests": "both", "cropped_back": "false"},
    table={
        "furniture/sofa": picks(each("{}_chair", COLOURS), join=True, wide=True),
    })
