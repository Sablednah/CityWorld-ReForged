"""Whimsy Deco (`whimsy_deco`): Forge 1.20.1 (1.2) and NeoForge 1.21.1 (1.3), the same 88 ids. Needs GeckoLib,
which its mods.toml does not say: without it its registration fails and the game stops loading (a test server
and the screenshot client both, 2026-12-10).

Measured from its models (unrotated variant `facing=north`): a washing machine's and a sofa's back, a dartboard's
and a shower's wall are on the SOUTH side: `facing` is the way a piece fronts, offset 0.

Mostly small things for a table or a shop counter. Its cash machine is two cells high and stands on the floor
(CityWorld's own cash machines stand on a pedestal, so it is not in that pool).
"""
from furniture_table import Mod, Pick, picks, each

MOD = Mod(
    "whimsy_deco", "Whimsy Deco", offset=0,
    alone={"wall": "false"},
    table={
        "furniture/chair": picks(["rattan_stool"]),
        "furniture/sofa": picks(["moroccan_sofa"], join=True, wide=True),
        "furniture/washer": picks(["washing_machine"]),
        "decor/surface": picks(["phone", "black_phone", "red_phone", "blue_phone", "vintage_globe",
                                "antique_vintage_globe", "lucky_cat", "gold_lucky_cat", "matryoshka_doll", "recorder"]),
        "decor/desk": picks(["phone", "black_phone", "vintage_globe"]),
        "decor/wall": picks(["dartboard", "horseshoe", "golden_horseshoe"]),
        "shop/till": picks(["cash_register", "black_cash_register", "gray_cash_register", "copper_curio_cash_register",
                            "iron_curio_cash_register", "gold_curio_cash_register"], wide=True),
    },
    spawns={
        "cone": {"block": "whimsy_deco:traffic_cone", "at": "sidewalk", "odds": 0.3, "count": 1, "count_max": 3,
                 "districts": ["construction"]},
        "gatcha_machine": {"block": "whimsy_deco:gatcha_machine", "at": "sidewalk", "odds": 0.04,
                           "districts": ["shopping", "lowrise", "midrise"]},
    })
