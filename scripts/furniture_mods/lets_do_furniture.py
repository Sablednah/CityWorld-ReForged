"""[Let's Do] Furniture (`furniture`): Forge 1.20.1 (1.0.x, 176 blocks) and NeoForge 1.21.1 (1.1.x, 361); needs
Architectury and, on 1.21.1, Foundation (on 1.20.1, Let's Do API). 1.0 has only some of 1.1's blocks.

Measured from its models (unrotated variant `facing=north`): a bench's, a desk chair's and a sofa's back and a
mirror's and a wall lamp's wall are on the SOUTH side: `facing` is the way a piece fronts, offset 0.

Its sofa, desk, dresser, lamp, mirror and curtain join by `type` (`none` alone); its desk chair and wardrobe are
two cells high (`half`).
"""
from furniture_table import Mod, Pick, picks, each

ITS_WOODS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry"]
CLOTHS = ["white", "light_gray", "gray", "brown", "red", "blue", "green", "yellow"]


def tall(block):
    return Pick(block, first={"half": "lower"}, cells=[(0, 1, 0, {"half": "upper"})])


CURTAINS = picks(each("curtain_{}", ["white", "red", "blue", "yellow", "cyan", "green"]), join=True, open="true")

MOD = Mod(
    "furniture", "[Let's Do] Furniture", offset=0, subset=("1.20.1",),
    alone={"type": "none", "open": "false"},
    table={
        "furniture/chair": [tall(f"{w}_desk_chair") for w in ITS_WOODS],
        "furniture/sofa": picks(each("sofa_{}", CLOTHS), join=True),
        "furniture/desk": picks(each("{}_desk", ITS_WOODS), join=True),
        "furniture/drawer": picks(each("{}_dresser", ITS_WOODS), join=True),
        "furniture/cabinet": picks(each("{}_cabinet", ITS_WOODS)),
        "furniture/wardrobe": [tall(f"{w}_wardrobe") for w in ITS_WOODS],
        "furniture/lamp": picks(each("lamp_{}", ["white", "light_gray", "yellow", "red"]), lit="true"),
        "furniture/floor_lamp": [Pick(f"lamp_{c}", first={"type": "bottom", "lit": "true"},
                                      cells=[(0, 1, 0, {"type": "top", "lit": "true"})])
                                 for c in ("orange", "brown", "blue", "green")],
        "furniture/bin": picks(["bin"], fill_stage="0"),
        "decor/wall": picks(each("lamp_wall_{}", ["white", "yellow", "orange"]) + each("{}_clock", ["oak", "spruce", "dark_oak"])
                            + each("{}_mirror", ["oak", "spruce", "dark_oak"])),
        "decor/curtain": CURTAINS,
        # open, it is drawn as a pelmet and nothing else (9 to 16 px for `type` none and top, no model below):
        # in both rows of a window it was a strip across the top and another across the middle (owner, 2026-12-10)
        "decor/pelmet": CURTAINS,
        "decor/surface": picks(["boat_in_a_jar"]),
        # the sewing kit stood on office shelves from the surface pool (owner, 2026-12-10): a draper sells it, and
        # a flat has one now and then (the room below)
        "shop/draper/wares": picks(["sewing_kit"]),
        "decor/desk": picks(["blueprints"]),
        "shop/till": picks(["cash_register"]),
    },
    rooms={
        # a desk by the wall with its chair, a dresser in the corner; three times in ten a sewing kit on the desk.
        # A floor of flats has seven rooms of CityWorld's own at weight 1 each.
        "writing_desk": {"for": ["flat"], "weight": 1, "size": [3, 2], "pieces": [
            {"pool": "cityworld:furniture/desk", "cell": [1, 0, 0], "facing": "out"},
            {"block": "furniture:sewing_kit", "cell": [1, 1, 0], "facing": "out", "chance": 0.3, "required": False},
            {"pool": "cityworld:furniture/chair", "cell": [1, 0, 1], "facing": "wall"},
            {"pool": "cityworld:furniture/drawer", "at": "corner", "facing": "out", "required": False}],
            "keep_clear": [[1, 2]]},
    })
