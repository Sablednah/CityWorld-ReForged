#!/usr/bin/env python3
"""Yuushya Townscape's blocks into CityWorld's pools (YUUSHYA-PLAN.md, Stage 1).

    python3 scripts/gen_yuushya_tags.py --jar <yuushya jar>            # write this checkout's files
    python3 scripts/gen_yuushya_tags.py --jar <jar> --root <checkout>  # write another checkout's (a worktree)
    python3 scripts/gen_yuushya_tags.py --jar <jar> --report           # print the table as measured, write nothing

Yuushya (mod id `yuushya`) is some 5,770 plain block states: the same ids on Forge 1.20.1, NeoForge 1.21.1 and
NeoForge 26.1, so one set of files serves every line it has a build for. This writes, from the ONE table below,

  data/cityworld/tags/block/<pool>.json          optional entries ("required": false), so a world without the mod
                                                 is untouched
  data/cityworld/data_maps/block/furniture.json  how each piece is turned and which of its states is placed

The jar is read only to CHECK the table against it and to read each block's properties and model: it is never
scanned for blocks to add (that is the trap gen_furniture_tags.py has: a full run drops pools). Every `yuushya:`
entry already in the files is taken out first, so a pick removed from the table goes from the files too; no other
mod's entry is touched.

What the jar told us, and the rules here follow:
  * `facing` points at a piece's BACK (33 families measured from their unrotated models: a chair's backrest, a
    TV's stand, a picture's wall are all on the side `facing` names). CityWorld writes the way a piece FRONTS, so
    every entry is `facingOffset: 180`.
  * `form` is a look chosen by the player (a sign's picture, a screen): `vary: ["form"]` picks one by position.
  * `pos`/`shape`/`xpos`... are worked out by the mod from a block's neighbours when one changes. Worldgen writes no
    neighbour updates, so each is set to its stand-alone value here.
  * `face` is floor/wall/ceiling: set by the pool (a hanging light is `ceiling`).
  * A model may reach outside its cell. One that reaches far (a three-wide television) is refused unless the
    table says `wide=True` on purpose.

The table is curated on purpose. A pool's entries weigh the same, and Yuushya makes each shape in up to 129
materials: all of its couches would bury every other sofa in the game. The owner's rule (2026-12-04): a blend,
about a third of furniture where others have a piece too; and its building materials used freely ("anyone
installing the pack wants to use the pack"): about half of walls, after his first look.
"""
import argparse, json, os, sys, zipfile

MOD = "yuushya"
WOODS = ["raw_oak_wood", "raw_spruce_wood", "raw_birch_wood", "raw_dark_oak_wood"]
PLAIN = ["white_concrete", "light_gray_concrete", "gray_concrete", "black_concrete"]
CLOTH = ["decorative_gray_wool", "decorative_light_gray_wool", "decorative_red_wool", "decorative_blue_wool",
         "decorative_brown_wool", "decorative_black_wool"]


CAR_PAINTS = ["blue", "dark", "red", "white", "yellow"]  # every car_<paint>_part_a, each with its part_b


def each(shape, materials):
    return [f"{shape}_{m}" for m in materials]


class Pick:
    """A block and how it is placed: `props` set on every placement, `wide` to allow a model that overhangs,
    `join` for a piece that joins others like it (the map's `reconnect`: CityWorld has the block work its own
    shape out from its neighbours as it is placed, since nothing updates a block during generation), `tall` for
    one of its three-cell pieces (a fridge, a vending machine: the block stands in three cells one over another,
    `pos` bottom, middle and top, and only the middle one has the model; placed as one block it is invisible),
    `stack` for a low piece stood so many high as one (a goods shelf two high is a shop's rack)."""

    def __init__(self, block, wide=False, join=False, tall=False, stack=1, offset=180, top=None, parts=(), spread=0, **props):
        self.spread = spread  # cells its model reaches round its own block, all ways (7.4's furniture-map `spread`)
        self.block, self.wide, self.join, self.tall, self.stack, self.offset, self.props = block, wide, join, tall, stack, offset, props
        self.top = top  # a Top: what belongs in the cell above it (7.4's furniture-map `top`)
        self.parts = list(parts)  # Parts: cells of the piece drawn in another block (7.4's layout `block`)


class Part:
    """A cell of a piece drawn in another block, placed with it or not at all: `right`, `up` and `back` in the frame
    of the block's `facing` (stand where it points, look at it). A bed frame's mattress, a car's back half."""

    def __init__(self, block, right=0, up=0, back=0, **props):
        self.block, self.right, self.up, self.back, self.props = block, right, up, back, props


class Top:
    """A piece's companion, placed in the cell above it when that cell is free: `chance` of the time, by position."""

    def __init__(self, block, chance=1.0, vary=(), **props):
        self.block, self.chance, self.vary, self.props = block, chance, list(vary), props


def picks(items, **kw):
    return [i if isinstance(i, Pick) else Pick(i, **kw) for i in items]


# pools that have no file until a mod fills them: a shop's wares by trade (ShopFitter, 7.4)
NEW_POOLS = ("shop/", "furniture/washer", "decor/pet", "decor/curtain", "decor/exit_sign", "road_kit/", "street_lamp/", "roof_kit/", "fittings/roof_kit", "fittings/block_car", "fittings/utility_pole", "utility_pole/", "fittings/traffic_light", "traffic_light/")
# pools of blocks placed as plain blocks by their own code (a roof is laid by StructureOnGroundProvider.slopeRoof, which
# turns each piece itself): no furniture-map entry, which would also make the block count as decoration
UNDECLARED = ("fittings/roof_kit", "roof_kit/", "fittings/window", "fittings/utility_pole", "utility_pole/", "traffic_light/")
# how far clockwise of the side its stripe is on `road_marking_0`'s facing is (set from the rig's picture)
STRIPE = 270
# pool (a path under tags/block) -> the picks
TABLE = {
    # ---- rooms: what CityWorld furnishes by role ----------------------------------------------------------------
    "furniture/chair": picks(each("chair", WOODS) + ["classroom_chair", "monobloc", "gaming_chair"]
                             + each("office_chair", ["black_concrete", "gray_concrete", "decorative_gray_wool", "decorative_blue_wool"])
                             + each("bar_stool", ["raw_oak_wood", "raw_dark_oak_wood"])
                             + each("cushion_armchair", ["decorative_gray_wool", "decorative_red_wool", "decorative_brown_wool"])),
    "furniture/table": picks(each("average_table", WOODS + ["white_concrete", "gray_concrete"])
                             + each("medium_table", ["raw_oak_wood", "raw_dark_oak_wood"]) + ["stone_table", "marble_table"]),
    "furniture/sofa": picks(each("couch", CLOTH), join=True, pos="none", shape="straight"),
    "furniture/desk": picks(["classroom_desk"], wide=True),
    # Its `bookshelf` is the bookcase: a cell of books that joins sideways into a wide one and stacks into a
    # tall one. Its `decoration_bookshelf` is a shelf of books for a wall, and was in here too at first (owner,
    # 2026-12-04: "its using book SHELVES from the mod which are shelves - as book CASES which the mod also
    # has and look good free standing - and connect well when 2/3 height as well"; seen on the 1.21.1 rig).
    "furniture/bookshelf": picks(each("bookshelf", WOODS), join=True, pos="none"),
    "furniture/cabinet": picks(["display_cabinet", "glass_showcase"], join=True, pos="none")
                         + picks(each("raw", [w + "_vertical_drawer" for w in ("oak", "spruce", "birch", "dark_oak")])),
    # its drawer-fronted and door-fronted cubes: a chest of drawers alone, a run of units along a kitchen wall
    "furniture/drawer": picks(each("raw", [w + "_drawer" for w in ("oak", "spruce", "birch", "dark_oak")])),
    "furniture/counter": picks(each("raw", [w + k for w in ("oak", "dark_oak") for k in ("_drawer", "_vertical_drawer")])),
    "furniture/stove": picks(["gas_stove_block"]),
    "furniture/fridge": picks(["refrigerator", "decorated_refrigerator"], tall=True),
    # ---- beds: a frame (`bed_frame_N`, drawn three cells long round its block, headboard on its `facing` side) and
    # a mattress (`inner_bed_N`, 21 covers) in the cell to its right: one piece of two blocks, two wide. Stood by
    # Furniture.placeBed at the foot cell a vanilla bed would use, its headboard reaches the cell by the wall and its
    # footboard one cell into the room (seen on the 1.21.1 rig; owner, 2026-12-05: "beds - frame and mattress").
    "furniture/bed": [Pick(f"bed_frame_{n}", wide=True, parts=[Part(f"inner_bed_{m}", right=1)])
                      for n, m in ((0, 3), (1, 0), (2, 9), (3, 14))],
    "furniture/freezer": picks(["freezer"], wide=True),
    # a park's seats (7.4's pool): CityWorld writes a stair's facing there, which is its back, as Yuushya's is
    "fittings/park_bench": picks(each("park_bench", WOODS), join=True, pos="none"),
    # ---- a toilet: its model has its cistern built in (24 px high, reaching 4 px behind its block). It once took
    # `toilet_water_tank` in the cell behind it too, a second cistern (owner, 2026-12-06: "toilets have sistern built in
    # dont need one behind"). Its `facing` is its back. Its washing machine is not used: drawn a cell and a half wide and
    # two high, it dwarfs a room and seems to stand in the doorway beside it (owner, 2026-12-06: "washing machine are
    # huge!!").
    "furniture/toilet": picks(["toilet"]),
    "furniture/sink": picks(["sink"], wide=True),
    "furniture/lamp": picks(["desk_lamp_0", "desk_lamp_1", "desk_lamp_2"]),
    "furniture/microwave": picks(["microwaver"]),
    "furniture/toaster": picks(["coffee_machine", "blender", "electric_steamer"]),
    "furniture/bin": picks(["wastepaper_basket", "recycle_bin_0", "recycle_bin_1", "recycle_bin_2"]),
    "furniture/computer": picks(["monitor_with_keyboard_and_mouse", "monitor_with_tablet", "laptop", "classic_terminal"], wide=True),
    # its flat screens (`tv`, `tv_online`: eight pictures as forms) are wider than a cell, as a big set is; stood on a
    # drawer by the lounge's television()
    "furniture/tv": picks(["old_tv"]) + picks(["tv", "tv_online"], wide=True),
    "furniture/ceiling_fan": picks(["ceiling_fan"], wide=True),
    "furniture/crate": picks(["crate", "packed_crate", "package_0", "package_1", "uncovered_package"]),
    # ---- loose decoration --------------------------------------------------------------------------------------
    "decor/surface": picks(["mug", "sorted_mug", "plate", "piled_plate", "books", "globe", "telephone_0", "kettle", "blender",
                            "tissue", "ashtray", "gold_vase", "bottle", "bottles", "paper_cup", "call_bell", "cereal_box",
                            "milk", "croissant", "small_coffee", "macchiato", "boom_box", "vinyl_record_player"]),
    "decor/desk": picks(["sticky_note", "list", "books", "sorted_magazine", "piled_magazine", "mug", "telephone_0",
                         "desk_lamp_0", "mini_printer", "paper_cup", "tissue"]),
    # its rugs are one block drawn three by three round its cell (Furniture.rug lays one where all nine are floor);
    # five of its sixteen, so the vanilla and furniture-set carpets keep their share
    "decor/rug": picks([f"carpet_{n}" for n in (0, 3, 7, 10, 13)], wide=True, spread=1),
    # curtains, drawn back at each end of a run of window (7.4's Furniture.curtains), back to the glass
    "decor/curtain": picks([f"{c}_curtain" for c in ("white", "red", "blue", "yellow", "cyan")]),
    # the sign inside over a building's way out (7.4's Furniture.exitSigns), back to the wall over the door
    "decor/exit_sign": picks(["exit_sign"], wide=True),
    # a ruin's walls: a water stain down two cells (its top half is a block of its own), flat to the wall, so it may
    # go where the way is kept clear ("the water stains CAN go in as it doesn't block", owner, 2026-12-06)
    "decor/grim_wall": [Pick("water_stain_bottom", parts=[Part("water_stain_top", up=1)])],
    "decor/feast": picks(["pizza", "sushi_set", "hot_pot", "peking_roast_duck", "beef_plate", "chocolate_cake"]),
    "decor/stove_top": picks(["steel_pot", "frying_pan", "pressure_cooker", "casserole_0", "casserole_1"]),
    # The water dispenser's socket takes its bottle upside down: `large_water_bottle` form 0 (y 1..17, no cap showing)
    # in the cell above sits into the dispenser's 20-px top; form 1 (`_rev`, y 0..16) is the bottle standing cap up,
    # which is how one stands on a floor (seen on the 1.21.1 rig; owner, 2026-12-05: "needs a water bottle on it most
    # times").
    "decor/floor": picks(["porcelain_vase", "easel", "easel_with_canvas", "guitar", "floor_fan", "dumbbell", "mop_bucket"])
                   + [Pick("water_dispenser", top=Top("large_water_bottle", chance=0.8, form="0")),
                      Pick("large_water_bottle", form="1")]
                   + picks(each("decorative_shelf", ["raw_oak_wood", "raw_dark_oak_wood"]), wide=True)
                   # an extinguisher by a wall (its model leans a pixel past its cell)
                   + picks(["fire_extinguisher"], wide=True),
    # a home's pet (7.4, Furniture.pet: one home in eight, treasures.interiors.pets): its four cats, and a fish tank
    # three blocks high (a lone column of its joining tank: bottom, middle and top at xpos/zpos none). The cats were
    # among the floor things, and one cat in the pool there made 106 in 441 chunks (owner: rarer, but all four)
    "decor/pet": picks(["tabby", "black_cat", "orange_cat", "white_cat"], wide=True)
                 + [Pick("fish_tank_" + t + "_bottom", xpos="none", zpos="none",
                         parts=[Part("fish_tank_" + t + "_middle", up=1, xpos="none", zpos="none"),
                                Part("fish_tank_" + t + "_top", up=2, xpos="none", zpos="none")]) for t in ("a", "b")],
    # ---- shops: what a trade sells, stood along its walls (ShopFitter, 7.4), and a till on its counter ----------
    "shop/newsagent/wares": picks(["goods_shelf_magazine", "magazine_shelf", "goods_shelf_candy", "goods_shelf_snack",
                                   "goods_shelf_small_soft_drink", "goods_shelf_potatochip"], stack=2) + picks(["large_magazine_shelf"], wide=True),
    "shop/bookshop/wares": picks(["goods_shelf_books", "goods_shelf_magazine", "magazine_shelf"], stack=2)
                           + picks(["large_magazine_shelf"], wide=True) + picks(each("bookshelf", ["raw_oak_wood", "raw_dark_oak_wood"]), join=True, pos="none"),
    "shop/greengrocer/wares": picks(["goods_shelf_jam", "goods_shelf_milk", "goods_shelf_soft_drink"], stack=2)
                              + picks(["packed_apple_crate", "packed_green_apple_crate", "packed_crate"]),
    "shop/butcher/wares": picks(["freezer"], wide=True) + picks(["goods_shelf_boxes"], stack=2),
    "shop/fishmonger/wares": picks(["freezer"], wide=True) + picks(["goods_shelf_boxes"], stack=2),
    "shop/apothecary/wares": picks(["goods_shelf_shampoo", "goods_shelf_glass", "goods_shelf_mini_boxes", "goods_shelf_paste"], stack=2),
    "shop/toolsmith/wares": picks(["goods_shelf_frying_pan", "goods_shelf_chopping_board", "goods_shelf_plate", "goods_shelf_mug",
                                   "goods_shelf_glass"], stack=2),
    "shop/draper/wares": picks(["clothes_showcase"]),
    # clothes on hooks along a draper's walls at head height (7.4's #cityworld:shop/<trade>/wall)
    "shop/draper/wall": picks([f"mounted_clothes_{n}" for n in (0, 2, 4, 6, 8, 10, 12, 14)], wide=True),
    "shop/cobbler/wares": picks(["goods_shelf_boxes", "goods_shelf_mini_boxes"], stack=2),
    "shop/wares": picks(["goods_shelf_boxes", "goods_shelf_mini_boxes"], stack=2),
    "shop/till": picks(["checkout_computer", "digital_payment"]),
    # ---- the street: its asphalt as the road, with its own markings, and its lantern on its post ---------------
    # (7.4: a surface's pieces by tag, #cityworld:road_kit/<surface>/<piece>; a lamp's post, #cityworld:street_lamp/
    # <lamp>/post.) `road_marking_0` is asphalt with a stripe along one edge: two of them make a centre line. Its
    # stripe is on the side OFFSET from its facing (measured on the 1.21.1 rig), hence its own offset.
    "fittings/road": picks(["asphalt"]),
    # ---- overhead lines: a pole on the kerb of a lower-built district's street, the arm in the cell beside it over
    # the road (its model reaches half a cell into the pole and carries the wire across its own cell), a wire along
    # the street through the arms (RoadLot.drawUtilityLine lays each wire's `distance` and facing as the mod's
    # CableBlock works them out from the arms either side; utility_pole_cross is not an arm to it)
    "fittings/utility_pole": picks(["utility_pole"], offset=0),
    "utility_pole/yuushya/utility_pole/arm": picks(["deployed_utility_service_drop"], offset=0, wide=True),
    "utility_pole/yuushya/utility_pole/wire": picks(["wire"], offset=0),
    # ---- traffic lights at a built-up district's junctions: the head hangs beside its post (its model reaches five
    # pixels into the cell behind it, the post's), back to the post, lamps to the traffic (RoadLot.drawTrafficLights)
    "fittings/traffic_light": picks(["traffic_lights_1", "traffic_lights_2"], wide=True),
    "traffic_light/yuushya/traffic_lights_1/post": picks(["pole_blue_metal"], offset=0),
    "traffic_light/yuushya/traffic_lights_2/post": picks(["pole_blue_metal"], offset=0),
    # ---- cars of blocks: a front half (`car_<paint>_part_a`) and a back half (`_part_b`) THREE cells behind it, each a
    # three-cell piece (`pos` bottom, middle, top: only the middle draws) whose model is three cells round its own
    # block (template_car_part_a x/z -16..32 px: the front half's open end is at +2, the back half's at -1, so they
    # meet three apart; one apart drew the wheels into each other, the owner's 1.21.1 look 2026-12-06). The car is
    # three wide and six long. Parked by ParkingLot.blockCar nose to the kerb, in place of CityWorld's own block car.
    "fittings/block_car": [Pick(f"car_{c}_part_a", tall=True, wide=True, offset=0,
                                parts=[Part(f"car_{c}_part_b", back=3, up=u, pos=p) for u, p in enumerate(("bottom", "middle", "top"))])
                           for c in CAR_PAINTS],
    # ---- windows: a frame in each cell, which joins along and up into one pane (`pos`, `ypos`; rig: four by three
    # of one block is one window). A building whose glass is the pane kind (half of them, FinishedBuildingLot
    # .pickGlassMaterial) takes one of the pool, turned across its wall by Material.withFaces as a framed window is.
    "fittings/window": picks([f"{c}_windows_0" for c in ("white", "gray", "black", "oak")], offset=0),
    # ---- roofs: its full-pitch kit (7.4's roof kits: #cityworld:fittings/roof_kit for a share of house roofs, and
    # each slope's own pieces by tag). `roof_N` is a 45° plank across the cell, high on its `facing` side as a stair's
    # is (vanilla's raised rail is turned the same way); `pos` adds verge boards at a run's ends, worked out by the
    # block itself when slopeRoof reconnects the roof. `roof_corner_N_outer` facing north is high to the north-east,
    # `_inner` low to the south-west; `roof_ridge_N` is a cap over one cell running across its facing. Its `*_tile_*`
    # family is half pitch (a block of rise over two), which CityWorld's stepped roofs cannot take.
    "fittings/roof_kit": picks([f"roof_{n}" for n in range(4)], offset=0),
    **{f"roof_kit/yuushya/roof_{n}/outer": picks([f"roof_corner_{n}_outer"], offset=0) for n in range(4)},
    **{f"roof_kit/yuushya/roof_{n}/inner": picks([f"roof_corner_{n}_inner"], offset=0) for n in range(4)},
    **{f"roof_kit/yuushya/roof_{n}/ridge": picks([f"roof_ridge_{n}"], offset=0) for n in range(4)},
    "road_kit/yuushya/asphalt/half_line": picks(["road_marking_0"], offset=STRIPE),
    "road_kit/yuushya/asphalt/crosswalk": picks(["road_marking_1"]),
    "light/street_lamp": picks(["medieval_street_light"]),
    "street_lamp/yuushya/medieval_street_light/post": picks(["medieval_street_light_post"]),
    "decor/wall": picks([f"painting_{n}" for n in range(12)] + ["calendar", "mounted_mirror", "flower_painting", "mounted_album"]
                        + each("round_clock", ["raw_oak_wood", "black_concrete", "white_concrete"]), wide=True)
                # its `decoration_bookshelf` hangs on a wall and has no flat top: as `furniture/shelf` it had plates
                # stood on it (owner, 2026-12-05: "basically its wall decoration")
                + picks(each("decoration_bookshelf", ["raw_oak_wood", "raw_dark_oak_wood", "raw_spruce_wood"]), pos="none"),
    # Its ceiling lamps, and its hanging and ring lights, which are told floor, wall or ceiling by `face`: the
    # seam that hangs a light reads the furniture map's `props` from 7.4 (before it, all 1,132 in one probe came
    # out `face=floor`, standing on the air under the ceiling).
    "decor/hanging_light": picks(["modern_lamp_ceiling", "round_ceiling_lamp", "gothic_ceiling_lamp", "oriental_lantern"])
                           + picks(each("hanging_light", ["white_acrylic", "quartz_acrylic", "yellow_acrylic", "black_framed_acrylic"])
                                   + each("ring_light", ["white_acrylic", "quartz_acrylic"]), face="ceiling"),
    # ---- what buildings are made of ("use it for building materials") ------------------------------------------
    # A pool has a fixed share of a wall's choices however many blocks are in it (MaterialProvider: 33 slots of
    # 62 for the stones, 6 for planks, 10 for wool, 13 for the game's plain materials), so what is listed here
    # only changes the mix INSIDE each share. The first cut (17 stones, 5 planks) made about a fifth of walls
    # Yuushya's, and the owner's look said "outside felt like too little. took a bit to find some new materials"
    # (2026-12-04). So: every cube of its that reads as a wall, chosen from a sheet of its textures. 54 of 87
    # stones, 15 of 27 planks, 16 of 32 wools: about half of all walls.
    # Left out on purpose: `framed_bricks` (each block a brick panel in a wooden frame: a wall of crates), its
    # tartan `decorative_*_wool` (the striped `_plain` ones read as painted siding), asphalt and road markings.
    "build/modern_stones": picks(
        ["red_bricks", "black_bricks", "pale_bricks", "pale_bricks_0", "pale_bricks_1", "pale_bricks_2", "pale_bricks_3",
         "smoke_bricks", "mossy_bricks", "square_brick", "dark_square_bricks", "embbed_dark_bricks", "embbed_pale_bricks",
         "embbed_magenta_pale_bricks", "embbed_marble_bricks", "embbed_stone_bricks", "marble_bricks_0", "marble_bricks_1",
         "marble", "smooth_marble", "chiseled_marble", "chiseled_marble_alt", "marble_cobblestone", "egg_cobblestone",
         "terracotta_cobblestone", "fossilized_cobblestone", "stone_with_dot", "wore_stone", "wore_lime_wall", "gray_wall",
         "japanese_wall", "columned_sandstone_a", "columned_sandstone_b",
         "cut_tile", "gray_tile", "park_tile", "scarlet_tile", "smooth_stonetile", "smooth_dark_stonetile", "smooth_sandtile",
         "reinforced_concrete", "lime__concrete", "light_gray_worn_concrete", "white_worn_concrete", "cream_worn_concrete",
         "mink_worn_concrete", "yellow_worn_concrete", "orange_worn_concrete",
         "a_metal_blindwall_0", "b_metal_blindwall_0", "a_metal_blindwall_1", "b_metal_blindwall_1", "blue_metal", "wore_metal"]),
    "build/concrete": picks(["light_gray_worn_concrete", "white_worn_concrete", "cream_worn_concrete", "mink_worn_concrete",
                             "yellow_worn_concrete", "orange_worn_concrete"]),
    "build/planks": picks([f"{w}_framed_{kind}" for kind in ("planks", "raw_wood_a", "raw_wood_b")
                           for w in ("oak", "birch", "dark_oak", "jungle", "acacia")]),
    "build/wool": picks([f"decorative_{c}_wool_plain" for c in ("white", "light_gray", "gray", "black", "brown", "red", "orange",
                                                                "yellow", "lime", "green", "cyan", "light_blue", "blue", "purple",
                                                                "magenta", "pink")]),
}

def spawn(block, at, odds, count=1, count_max=0, districts=None, styles=None, tall=False, join=False, **more):
    return dict(block=block, at=at, odds=odds, count=count, count_max=count_max, districts=districts, styles=styles,
                tall=tall, join=join, more=more)


BUILT = ["lowrise", "midrise", "highrise", "shopping", "municipal"]
# name -> a spawn file (data/cityworld/cityworld/spawn/yuushya/<name>.json, each `requires_mod: yuushya`): what
# stands on the pavements and hangs on the walls. A block that has a `form` is written `[form=*]` (any of its looks).
# Odds are by the chunk that matches: kept low, a street has a hundred chunks to a district.
SPAWNS = {
    "hydrant": spawn("fire_hydrant", "sidewalk", 0.08),
    "bin": spawn("recycle_bin_0", "sidewalk", 0.05),
    "bin_green": spawn("recycle_bin_3", "sidewalk", 0.04),
    "mailbox": spawn("mailbox", "sidewalk", 0.03, districts=BUILT + ["neighborhood"]),
    "newspaper_box": spawn("newspaper_box", "sidewalk", 0.03, districts=BUILT),
    "poster_stand": spawn("sign_11", "sidewalk", 0.07, districts=["lowrise", "midrise", "shopping"]),
    "bicycle_stop": spawn("bicycle_stop", "sidewalk", 0.04, districts=BUILT + ["park"]),
    "scooter": spawn("electric_motorcycle", "sidewalk", 0.03, districts=BUILT + ["neighborhood"], tall=True),
    "vending_red": spawn("vending_machine_red_v", "sidewalk", 0.025, districts=BUILT, tall=True, pad=1),
    "vending_blue": spawn("vending_machine_blue_v", "sidewalk", 0.025, districts=BUILT, tall=True, pad=1),
    "vending_gray": spawn("vending_machine_gray_v", "sidewalk", 0.02, districts=BUILT, tall=True, pad=1),
    "cone": spawn("cone", "sidewalk", 0.3, 1, 3, districts=["construction"]),
    "crash_barrel": spawn("crash_barrel", "sidewalk", 0.2, 1, 2, districts=["construction"]),
    # up the walls: one for each sixteen blocks of wall, where the wall stands on the ground
    "condenser": spawn("air_conditioning_condenser", "facade:4-60", 0.3, districts=["lowrise", "midrise", "highrise", "neighborhood"],
                       per=16, grounded=True),
    "condenser_meshed": spawn("meshed_air_conditioning_condenser", "facade:4-60", 0.15, districts=["lowrise", "midrise", "highrise"],
                              per=16, grounded=True),
    "condenser_rusty": spawn("rusty_air_conditioning_condenser", "facade:4-60", 0.3, districts=["industrial"], per=16, grounded=True),
    "condenser_ruin": spawn("rusty_air_conditioning_condenser", "facade:4-60", 0.25, districts=["lowrise", "midrise", "highrise"],
                            styles=["apocalypse"], per=16, grounded=True),
    "ventilator": spawn("ventilator", "facade:4-30", 0.2, districts=["industrial"], per=16, grounded=True),
    "cctv": spawn("cctv_camera", "facade:3-4", 0.06, districts=["municipal", "industrial", "shopping", "highrise"], grounded=True),
    # (a block up: on the alley's floor cell the poster's foot was at the pavement, owner 2026-12-07)
    "poster": spawn("small_poster_0", "alley", 0.15, 1, 2, lift=1),
    "poster_b": spawn("small_poster_1", "alley", 0.1, 1, 2, lift=1),
    "satellite_dish": spawn("satellite_dish", "roof", 0.12, districts=["lowrise", "midrise", "neighborhood"]),
    # an awning over a shopfront: three of its long rain sheds side by side, joined, over the doors (probe, seed
    # 8675309: 57 in 17 by 17 chunks at odds 1, every one a joined left/middle/right run). At street + 3 its cell is the
    # doors' top, and the shed sloping out from the wall hid them (owner, 2026-12-06: "awnings 1 block too low"): + 4.
    "awning": spawn("lengthened_rain_shed_0", "facade:4-4", 0.12, districts=["shopping", "lowrise", "midrise", "highrise"],
                    join=True, row=3, whole=True, windows=True, grounded=True),
    "awning_b": spawn("lengthened_rain_shed_2", "facade:4-4", 0.08, districts=["shopping", "lowrise", "midrise", "highrise"],
                      join=True, row=3, whole=True, windows=True, grounded=True),
    # bars over a ground floor's windows, in the lower-built districts
    "burglar_mesh": spawn("burglar_mesh", "facade:1-2", 0.06, districts=["lowrise", "industrial", "neighborhood"],
                          windows=True, grounded=True),
    # graffiti (one block drawn three by three on its wall) in the alleys and on the ground floors; `picture` 1 = it
    # wants wall a cell round it, clear in front (one in a nook two wide hung half in the air, owner 2026-12-07)
    "graffiti": spawn("graffiti_0", "alley", 0.06, districts=["industrial", "lowrise", "midrise"], lift=1, grounded=True,
                      picture=1),
    "graffiti_b": spawn("graffiti_1", "alley", 0.05, districts=["industrial", "lowrise", "midrise"], lift=1, grounded=True,
                        picture=1),
    "graffiti_ruin": spawn("graffiti_0", "facade:1-6", 0.2, styles=["apocalypse"], grounded=True, picture=1),
    "graffiti_ruin_b": spawn("graffiti_1", "facade:1-6", 0.2, styles=["apocalypse"], grounded=True, picture=1),
}

# pools whose blocks must be whole cubes with one state (a wall is built of them)
CUBES = ("build/",)
# how far outside its cell a model may reach, in pixels, before it needs `wide=True`
REACH = 7.0
# the stand-alone value of each joining property, set where the table does not
ALONE = {"pos": "none", "shape": "straight", "xpos": "none", "zpos": "none", "ypos": "none", "front": "none", "back": "none"}


class Jar:
    def __init__(self, path):
        self.zip = zipfile.ZipFile(path)
        self.names = set(self.zip.namelist())

    def state(self, block):
        name = f"assets/{MOD}/blockstates/{block}.json"
        return json.loads(self.zip.read(name)) if name in self.names else None

    def properties(self, block):
        out = {}
        for key in self.state(block).get("variants", {}):
            for kv in key.split(","):
                if "=" in kv:
                    a, b = kv.split("=")
                    out.setdefault(a, set()).add(b)
        return out

    def elements(self, ref):
        ns, path = ref.split(":") if ":" in ref else ("minecraft", ref)
        name = f"assets/{ns}/models/{path}.json"
        if name not in self.names:
            return None
        model = json.loads(self.zip.read(name))
        if "elements" in model:
            return model["elements"]
        return self.elements(model["parent"]) if "parent" in model else None

    def cube(self, block):
        """Whether every state of the block is a whole cube: a model of the game's own cube kinds, or boxes that
        fill the cell."""
        for variant in self.state(block).get("variants", {}).values():
            variant = variant[0] if isinstance(variant, list) else variant
            els = self.elements(variant["model"])
            if els is None:
                continue  # its parent is one of the game's (cube_all, cube_column...)
            lo = [min(e["from"][i] for e in els) for i in range(3)]
            hi = [max(e["to"][i] for e in els) for i in range(3)]
            if lo != [0, 0, 0] or hi != [16, 16, 16]:
                return False
        return True

    def reach(self, block, props):
        """How far the model placed with these props reaches outside its cell (None: a cube, or not measurable)."""
        for key, variant in self.state(block).get("variants", {}).items():
            variant = variant[0] if isinstance(variant, list) else variant
            have = dict(kv.split("=") for kv in key.split(",") if "=" in kv)
            if any(have.get(a) != b for a, b in props.items()):
                continue
            els = self.elements(variant["model"])
            if not els:
                return None
            lo = min(min(e["from"][0], e["from"][2]) for e in els)
            hi = max(max(e["to"][0], e["to"][2]) for e in els)
            return max(0.0, -lo, hi - 16.0)
        return None


def build(jar):
    """The tag entries and the data-map values, checked against the jar; and what is wrong with the table."""
    tags, data, wrong, notes, seen_layout = {}, {}, [], [], {}
    for pool, chosen in TABLE.items():
        ids = []
        for pick in chosen:
            if jar.state(pick.block) is None:
                wrong.append(f"{pool}: no block {MOD}:{pick.block}")
                continue
            have = jar.properties(pick.block)
            props = dict(pick.props)
            for name, value in ALONE.items():
                if name in have and name not in props and not pick.tall:
                    props[name] = value
            if pick.tall and sorted(have.get("pos", ())) != ["bottom", "middle", "none", "top"]:
                wrong.append(f"{pool}: {pick.block} is not one of the three-cell pieces")
            for name, value in props.items():
                if name not in have:
                    wrong.append(f"{pool}: {pick.block} has no property {name}")
                elif value not in have[name]:
                    wrong.append(f"{pool}: {pick.block} has no {name}={value} (it has {sorted(have[name])})")
            if pool.startswith(CUBES):
                # (a cube that can be turned, its picture having a way up, is placed as it comes)
                if set(have) - {"facing"} or not jar.cube(pick.block):
                    wrong.append(f"{pool}: {pick.block} is not a plain cube (it has {sorted(have)})")
            else:
                reach = jar.reach(pick.block, {**props, "pos": "middle"} if pick.tall else props)
                if reach is not None and reach > REACH and not pick.wide:
                    wrong.append(f"{pool}: {pick.block} reaches {reach:.0f} px outside its cell (wide=True to allow)")
                notes.append((pool, pick.block, sorted(have), reach))
            ids.append(f"{MOD}:{pick.block}")
            if pool.startswith(CUBES) or pool.startswith(UNDECLARED):
                continue
            value = dict(data.get(f"{MOD}:{pick.block}", {}))
            if "facing" in have:
                value["facingOffset"] = pick.offset
            if props:
                merged = dict(value.get("props", {}))
                for name, v in props.items():
                    if merged.get(name, v) != v:
                        wrong.append(f"{pick.block} is given {name}={merged[name]} in one pool and {v} in another")
                    merged[name] = v
                value["props"] = dict(sorted(merged.items()))
            if "form" in have and "form" not in props:  # (a form the table names is kept, never varied away)
                value["vary"] = ["form"]
            if pick.join:
                value["reconnect"] = True
            if pick.spread:
                value["spread"] = pick.spread
            if pick.top:
                t = pick.top
                if jar.state(t.block) is None:
                    wrong.append(f"{pool}: {pick.block}'s companion {MOD}:{t.block} does not exist")
                else:
                    have_t = jar.properties(t.block)
                    for name, v in t.props.items():
                        if v not in have_t.get(name, ()):
                            wrong.append(f"{pool}: companion {t.block} has no {name}={v}")
                    top = {"block": f"{MOD}:{t.block}"}
                    if t.props:
                        top["props"] = dict(sorted(t.props.items()))
                    if t.vary:
                        top["vary"] = t.vary
                    if t.chance < 1:
                        top["chance"] = t.chance
                    value["top"] = top
            layout = None
            if pick.tall:
                layout = [{"props": {"pos": "bottom"}}, {"up": 1, "props": {"pos": "middle"}}, {"up": 2, "props": {"pos": "top"}}]
            elif pick.stack > 1:
                layout = [{"up": n} if n else {} for n in range(pick.stack)]
            if pick.parts:
                layout = list(layout or [{}])
                for part in pick.parts:
                    if jar.state(part.block) is None:
                        wrong.append(f"{pool}: {pick.block}'s part {MOD}:{part.block} does not exist")
                        continue
                    cell = {k: v for k, v in (("right", part.right), ("up", part.up), ("back", part.back)) if v}
                    if part.props:
                        cell["props"] = dict(sorted(part.props.items()))
                    cell["block"] = f"{MOD}:{part.block}"
                    layout.append(cell)
            if layout:
                value["layout"] = layout
            if seen_layout.setdefault(pick.block, layout) != layout:  # (the map is by block, not by pool)
                wrong.append(f"{pick.block} is stood two ways in two pools")
            if value:
                data[f"{MOD}:{pick.block}"] = value
        if len(set(ids)) != len(ids):
            wrong.append(f"{pool}: a block is listed twice")
        tags[pool] = ids
    return tags, data, wrong, notes


def build_spawns(jar, data, wrong):
    """The spawn files, checked against the jar; a three-cell piece gets its layout in the furniture map."""
    out = {}
    for name, sp in SPAWNS.items():
        block = sp["block"]
        if jar.state(block) is None:
            wrong.append(f"spawn {name}: no block {MOD}:{block}")
            continue
        have = jar.properties(block)
        if "facing" not in have:
            wrong.append(f"spawn {name}: {block} has no facing (a spot's heading would not turn it)")
        value = dict(data.get(f"{MOD}:{block}", {}))
        value["facingOffset"] = 180
        if sp["tall"]:
            if sorted(have.get("pos", ())) != ["bottom", "middle", "none", "top"]:
                wrong.append(f"spawn {name}: {block} is not one of the three-cell pieces")
            value["layout"] = [{"props": {"pos": "bottom"}}, {"up": 1, "props": {"pos": "middle"}}, {"up": 2, "props": {"pos": "top"}}]
        elif any(p in have for p in ALONE):
            value["props"] = {p: v for p, v in ALONE.items() if p in have}
        if sp.get("join"):
            value["reconnect"] = True
        if sp["more"].get("picture"):  # a picture drawn bigger than its block: the wall it needs round it (7.4)
            value["spread"] = sp["more"]["picture"]
        data[f"{MOD}:{block}"] = value
        doc = {"requires_mod": MOD, "block": f"{MOD}:{block}" + ("[form=*]" if "form" in have else ""), "at": sp["at"],
               "odds": sp["odds"], "count": sp["count"]}
        if sp["count_max"]:
            doc["count_max"] = sp["count_max"]
        for key in ("districts", "styles"):
            if sp[key]:
                doc[key] = sp[key]
        # A wall, a roof or an alley is a building's: without this a cliff in a district's own patch of wild land
        # counted as a wall, and an air-conditioner stood on a hillside among the sheep (seen on the 1.21.1 rig).
        if sp["at"].split(":")[0] in ("facade", "alley", "roof"):
            doc["lots"] = ["structure", "road"]
        doc.update({k: v for k, v in sp["more"].items() if k != "picture"})
        out[name] = doc
    return out


# ---- rooms as data (7.4, cityworld:room; RoomFiles): the mod's own arrangements, offered beside CityWorld's rooms of
# a building's floor (three by three, seen from inside facing the wall: `cell` is [along, up, out]). Its pools are the
# table's, and `requires` keeps a file to a world with the mod. A file weighs 2 against one of CityWorld's own rooms
# unless it says (the meeting room and the kitchenette 1: 413 meeting rooms in 441 chunks at 2 was every office).
def P(pool=None, block=None, **kw):
    d = {}
    if pool:
        d["pool"] = "cityworld:" + pool
    if block:
        d["block"] = MOD + ":" + block
    d.update(kw)
    return d


ROOMS = {
    # a desk against the wall with a screen on it, a chair at it, a bookcase in a corner
    "study": {"for": ["office/private", "civic/office", "flat", "library/reading"], "size": [3, 2],
              "pieces": [P("furniture/desk", cell=[1, 0, 0], facing="out"),
                         P("furniture/computer", cell=[1, 1, 0], facing="out", required=False),
                         P(block="gaming_chair", cell=[1, 0, 1], facing="wall"),
                         P("furniture/bookshelf", at="corner", facing="out", required=False),
                         P("furniture/lamp", cell=[0, 1, 0], chance=0.5, required=False)],
              "keep_clear": [[1, 2]]},
    # a screen on a chest of drawers, a couch across from it, a low table between now and then
    "tv_lounge": {"for": ["flat", "office/lounge", "library/lounge"], "size": [3, 3],
                  "pieces": [P("furniture/drawer", cell=[1, 0, 0], facing="out"),
                             P("furniture/tv", cell=[1, 1, 0], facing="out"),
                             P("furniture/sofa", at="front", facing="wall", count=3),
                             P("furniture/table", cell=[1, 0, 1], chance=0.5, required=False)]},
    # a run of units along the wall with the cooker in it, a fridge or a microwave by it
    "kitchenette": {"for": ["flat", "cafe"], "size": [3, 1], "weight": 1,
                    "pieces": [P("furniture/stove", cell=[1, 0, 0], facing="out"),
                               P("furniture/counter", cell=[0, 0, 0], facing="out"),
                               P("furniture/sink", cell=[2, 0, 0], facing="out", required=False),
                               P("furniture/counter", cell=[2, 0, 0], facing="out", required=False),
                               P("decor/stove_top", cell=[1, 1, 0], chance=0.6, required=False),
                               P("furniture/microwave", cell=[0, 1, 0], chance=0.5, required=False)]},
    # a table with a chair on each side
    "meeting": {"for": ["office", "civic/office", "school"], "size": [3, 3], "weight": 1,
                "pieces": [P("furniture/table", cell=[1, 0, 1]),
                           P("furniture/chair", cell=[0, 0, 1], facing="right", required=False),
                           P("furniture/chair", cell=[2, 0, 1], facing="left", required=False),
                           P("furniture/chair", cell=[1, 0, 2], facing="wall", required=False),
                           P("furniture/chair", cell=[1, 0, 0], facing="out", required=False)]},
}


def build_rooms(jar, tags, wrong):
    out = {}
    for name, room in ROOMS.items():
        for piece in room["pieces"]:
            if "block" in piece and not jar.state(piece["block"].split(":", 1)[1]):
                wrong.append(f"room {name}: no block {piece['block']}")
            if "pool" in piece and piece["pool"].split(":", 1)[1] not in tags:
                wrong.append(f"room {name}: the table fills no pool {piece['pool']}")
        out[name] = dict(room, requires=[MOD], weight=room.get("weight", 2))
    return out


def write_rooms(root, rooms):
    folder = os.path.join(root, "src/main/resources/data/cityworld/cityworld/room", MOD)
    if os.path.isdir(folder):
        for old in os.listdir(folder):
            os.remove(os.path.join(folder, old))
    os.makedirs(folder, exist_ok=True)
    for name, doc in rooms.items():
        with open(os.path.join(folder, name + ".json"), "w", encoding="utf-8") as fh:
            json.dump(doc, fh, indent=2)
            fh.write("\n")
    print(f"yuushya: {len(rooms)} room files under {folder}")


def write_spawns(root, spawns):
    folder = os.path.join(root, "src/main/resources/data/cityworld/cityworld/spawn", MOD)
    if os.path.isdir(folder):
        for old in os.listdir(folder):
            os.remove(os.path.join(folder, old))
    os.makedirs(folder, exist_ok=True)
    for name, doc in spawns.items():
        with open(os.path.join(folder, name + ".json"), "w", encoding="utf-8") as fh:
            json.dump(doc, fh, indent=2)
            fh.write("\n")
    print(f"yuushya: {len(spawns)} spawn files under {folder}")


def write(root, tags, data):
    base = os.path.join(root, "src/main/resources/data/cityworld")
    tag_dir = os.path.join(base, "tags", "block" if os.path.isdir(os.path.join(base, "tags", "block")) else "blocks")
    ours = lambda v: (v["id"] if isinstance(v, dict) else v).startswith(MOD + ":")
    changed = 0
    for dirpath, _, files in os.walk(tag_dir):
        for name in files:
            path = os.path.join(dirpath, name)
            pool = os.path.relpath(path, tag_dir)[:-5].replace(os.sep, "/")
            doc = json.load(open(path, encoding="utf-8"))
            kept = [v for v in doc["values"] if not ours(v)]
            added = [{"id": i, "required": False} for i in tags.get(pool, [])]
            if not added and len(kept) == len(doc["values"]):
                continue
            values = kept + added
            if pool.startswith("furniture/"):  # role files are kept sorted by id; the others keep their order
                values.sort(key=lambda v: v["id"] if isinstance(v, dict) else v)
            doc["values"] = values
            with open(path, "w", encoding="utf-8") as fh:
                json.dump(doc, fh, indent=2)
                fh.write("\n")
            changed += 1
    for pool in [p for p in tags if tags[p] and not os.path.exists(os.path.join(tag_dir, p + ".json"))]:
        if not pool.startswith(NEW_POOLS):  # (a pool only this table fills gets its file here; any other is a typo)
            sys.exit(f"no such pool file under {tag_dir}: {pool}")
        path = os.path.join(tag_dir, pool + ".json")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w", encoding="utf-8") as fh:
            json.dump({"replace": False, "values": [{"id": i, "required": False} for i in tags[pool]]}, fh, indent=2)
            fh.write("\n")
        changed += 1
    path = os.path.join(base, "data_maps/block/furniture.json")
    doc = json.load(open(path, encoding="utf-8"))
    values = {k: v for k, v in doc["values"].items() if not k.startswith(MOD + ":")}
    for block, value in data.items():
        values[block] = {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": MOD}], "value": value}
    doc["values"] = dict(sorted(values.items()))
    with open(path, "w", encoding="utf-8") as fh:
        json.dump(doc, fh, indent=2)
        fh.write("\n")
    print(f"yuushya: {sum(map(len, tags.values()))} entries in {len(tags)} pools ({changed} tag files written), "
          f"{len(data)} furniture-map entries, under {root}")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--jar", required=True)
    ap.add_argument("--root", default=os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
    ap.add_argument("--report", action="store_true")
    ap.add_argument("--no-spawns", dest="spawns", action="store_false")
    args = ap.parse_args()
    jar = Jar(args.jar)
    tags, data, wrong, notes = build(jar)
    spawns = build_spawns(jar, data, wrong)
    rooms = build_rooms(jar, tags, wrong)
    if args.report:
        for pool, block, have, reach in notes:
            print(f"{pool:22s} {block:40s} {','.join(have) or '-':22s} reach {'-' if reach is None else format(reach, '.0f')}"
                  f"  {json.dumps(data.get(MOD + ':' + block, {}))}")
    if wrong:
        sys.exit("yuushya: the table does not fit the jar:\n  " + "\n  ".join(wrong))
    if not args.report:
        write(os.path.abspath(args.root), tags, data)
        if args.spawns:  # (the spots these stand at are 7.4's: not for a tree that is still 7.3)
            write_spawns(os.path.abspath(args.root), spawns)
            write_rooms(os.path.abspath(args.root), rooms)


if __name__ == "__main__":
    main()
