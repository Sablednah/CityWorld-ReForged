"""Urban Decor (`urban_decor`): Forge 1.20.1 (1.0.x, 169 blocks) and NeoForge 1.21.1 (1.2.x, 364); needs RunicLib.
Every 1.20.1 block is in 1.21.1 under the same id; what only 1.2 has is marked `only=NEW`.

Measured from its models (unrotated variant `facing=north`): a toilet's cistern, a radiator's and a calendar's
wall and a washing machine's back are on the SOUTH side, a fridge's door on the north: `facing` is the way a
piece fronts, offset 0. Its bathtub is two cells, `part` foot and head as a bed's.

`wrap_type` is a plastic wrap a player puts on a piece: `none` here.
"""
from furniture_table import Mod, Pick, picks, each

NEW = ("1.21.1",)
BUILT = ["lowrise", "midrise", "highrise", "shopping", "municipal"]

MOD = Mod(
    "urban_decor", "Urban Decor", offset=0,
    alone={"wrap_type": "none", "open": "false"},
    table={
        "furniture/toilet": picks(["toilet", "dark_toilet"]),
        "furniture/bath": [Pick(b, offset=180, wide=True, first={"part": "foot"}, cells=[(0, 0, -1, {"part": "head"})])
                           for b in ("bathtub", "dark_bathtub")],
        "furniture/sink": picks(["sink", "dark_sink"], vary=["variant"]),
        "furniture/fridge": picks(["fridge", "dark_fridge"]),
        "furniture/freezer": picks(["freezer", "dark_freezer"]),
        "furniture/stove": picks(["oven", "dark_oven"]),
        "furniture/microwave": picks(["microwave"]),
        "furniture/toaster": picks(["toaster"]),
        # a dishwasher is a unit of the counter's run; a dryer stands where a washing machine does
        "furniture/counter": picks(["dishwasher", "dark_dishwasher"]),
        "furniture/washer": picks(["washing_machine", "dark_washing_machine", "dryer", "dark_dryer"]),
        "furniture/cabinet": picks(["cupboard", "dark_cupboard"], vary=["variant"]),
        "furniture/chair": picks(["plastic_chair"], only=NEW, face="floor", broken="false"),
        "furniture/floor_lamp": [Pick("floor_lamp", first={"half": "lower"},
                                      cells=[(0, 1, 0, {"half": "upper", "lit": "true", "shade": "true"})])],
        "furniture/bin": picks(["trash_can"], vary=["variant"]),
        "decor/desk": picks(["desk_fan"]) + picks(["stapler"], only=NEW),
        "decor/wall": picks(["wall_clock"] + each("{}_calendar", ["oak", "spruce", "birch", "dark_oak"]), only=NEW),
        "decor/floor": picks(["toolbox"]) + picks(["speaker", "pet_bed"], only=NEW),
        "shop/till": picks(["cash_register", "dark_cash_register"], only=NEW),
    },
    spawns={
        # on the pavements, up the walls and on the roofs (cityworld:spawn; odds are by the chunk that matches)
        "air_conditioner": {"block": "urban_decor:air_conditioner", "at": "facade:4-60", "odds": 0.3, "per": 16,
                            "grounded": True, "lots": ["structure", "road"],
                            "districts": ["lowrise", "midrise", "highrise", "neighborhood"]},
        "satellite_dish": {"block": "urban_decor:satellite_dish", "at": "roof", "odds": 0.12,
                           "districts": ["lowrise", "midrise", "neighborhood"]},
        "wall_satellite_dish": {"block": "urban_decor:wall_satellite_dish", "at": "facade:6-40", "odds": 0.1,
                                "grounded": True, "lots": ["structure", "road"],
                                "districts": ["lowrise", "midrise", "neighborhood"]},
    })
