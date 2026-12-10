"""Dusty Decorations (`dustydecorations`): Forge 1.20.1 (1.13, 487 blocks, an MCreator mod) and NeoForge 1.21.1
(2.3.x, 370 blocks, rewritten; needs GeckoLib). Props, not furniture: produce barrels and baskets, books and
papers, jars, pots, skulls, lanterns.

⚠ Its 1.21.1 build (2.3.2) does not load on a dedicated server: "Tried to load a client config on a dedicated
server!" stops a dev server at start (2026-12-10). In single player it is fine, so it is seen on the screenshot
rig and in a client world, never in a headless probe or self-test.

The two versions are two mods in all but name. 2.x folded 1.x's numbered blocks into properties (`jars`..`jars_6`
are `jars[amount=0..5]`, `poster_2`..`poster_10` are `posters[texture=]`) and renamed a good half of the rest
(`ink_n_quill` -> `ink_and_quill`, `cow_skull` -> `bovine_skull`): a pick one version lacks is marked `only=`.
Where an id is in both but only 2.x has the property (`jars`, `honey_jar`, `books`, `ceramic_pot`, `burlap_sack`,
`gourd`, `pots_and_pans`, `small_bookshelf`, `fishing_lures`) it is placed as it comes (the least `amount`, the
first `texture`), without `vary`: the checker refuses a `vary` the other jar lacks, so in 2.x these do not vary
until the machinery can say a property is one version's. `alone` is set only where a block has the property, so
it carries what differs: `lit` (2.x's lights are dark until lit; 1.x's have no such property) and `face`.

Measured from the models, both jars (unrotated variant `facing=north`; every blockstate turns north 0, east 90,
south 180, west 270): a poster, the knife rack, the fairy lights, the buoys and the lures are on the SOUTH face of
the cell, a shelf's brackets and bar and the row of `books` on its south side; the cash register's keys, a
camera's lens, a skull's snout, a plushie's legs and a frying pan's handle are to the north. `facing` is the way
a piece fronts, offset 0 throughout, no exceptions. A `face` piece is the game's button: `face=wall` lays the
floor model on the wall behind it (`x` 90), so `facing` is still the way it looks out, and a skull hangs snout
down. 2.x's life preserver has a six-way `facing` and no `face`; 1.x's has `face`.

Read from the classes (javap, nothing run): a paper lantern (light 12) and a copper light (15 lit; 9 in 1.x) pop
off without a block above them, so they are ceiling lights; a seaglass lamp (13) stands anywhere. A copper light
goes on and off by a click or a CHANGE of redstone signal, so one placed lit stays lit. 2.x's unwaxed
`copper_light` weathers into the shoddy one, which flickers, and 1.x's `copper_light` is the dark one of a pair:
the waxed light (2.x) and `copper_light_on` (1.x) are used.

No ordinary model (drawn by a GeckoLib block entity, so nothing here could be measured from a blockstate): the ten
paper lanterns in both; in 2.x the two scarecrows and `camera_quadropod`; in 1.x the two door knockers,
`movie_camera_on` and `nautilus_wind_chime` (and `bucket_o_coins` has an empty model). Of these only the plain
paper lanterns are used: the geometry file hangs one from the top of its cell by a string, the same all round,
with a ribbon into the cell below.

A cowhide rug is one block drawn two cells square over its own (8 px each way, 9 in 1.x): `spread` 1.

Not used:
  * the building blocks (seastone, seaglass, corrugated metal, quoins, wallpaper, murals, banisters, wicker,
    burlap and cushion blocks) and the awnings (outside a window; no pool stands things there);
  * the seasonal ones (ornaments, garlands, wreath, snowman, nutcracker, beet-o'-lantern, carved beetroot);
  * `camera` and `movie_camera`: in 2.x a small camera for a desk, in 1.x the same ids are a tripod two cells
    high, and a pick cannot be kept from a jar that has its id (1.x's `portable_camera` is the small one);
  * the hanging cod, salmon, sausages and gourds: they hang in the middle of a cell from a ceiling or a rope,
    and no pool hangs an unlit thing from a ceiling (a shop's wall pool hangs at head height, under nothing);
  * the frying pans on a wall, the oars, anchors, chains, shells, flags, shark jaws and glass buoys (a ship's
    or a harbour's), the gold coins, the mob-faced paper lanterns, the shoddy copper lights, the scarecrows.
"""
from furniture_table import Mod, Pick, picks

NEW = ("1.21.1",)
OLD = ("1.20.1",)

MOD = Mod(
    "dustydecorations", "Dusty Decorations", offset=0,
    alone={"face": "wall", "lit": "true"},
    table={
        # a board at the top of its cell on two brackets: what stands on it stands flush
        "furniture/shelf": picks(["oak_large_shelf", "spruce_large_shelf", "birch_large_shelf", "dark_oak_large_shelf",
                                  "cherry_large_shelf"]),
        "furniture/crate": picks(["empty_barrel", "apple_barrel", "potato_barrel", "sweet_berries_barrel",
                                  "wicker_basket"]),
        "furniture/lamp": picks(["honey_seaglass_lamp", "teal_seaglass_lamp", "mint_seaglass_lamp",
                                 "hazel_seaglass_lamp"]),
        "furniture/cutting_board": picks(["knife_and_cutting_board"]) + picks(["cutting_board"], only=NEW)
                                   + picks(["cuttingboard"], only=OLD),
        "decor/stove_top": picks(["pots_and_pans"]) + picks(["big_cooking_pot"], only=NEW)
                           + picks(["cooking_pot"], only=OLD)
                           + picks(["iron_frying_pan"], only=NEW, face="floor")
                           + picks(["frying_pan"], only=OLD, face="floor"),
        "decor/feast": picks(["sweet_berry_pie"], only=OLD),
        "decor/surface": picks(["jars", "honey_jar", "decorative_bowl", "gourd"])
                         + picks(["plushie"], only=NEW, vary=["texture"])
                         + picks(["plushy", "tea_kettle"], only=OLD),
        "decor/desk": picks(["books", "vintage_globe"])
                      + picks(["book_stack", "scattered_papers"], only=NEW, vary=["texture"])
                      + picks(["paper_stack", "ink_and_quill", "globe"], only=NEW)
                      + picks(["bookstack", "scattered_paper_base", "stacked_paper", "ink_n_quill", "small_globe",
                               "open_book", "portable_camera"], only=OLD),
        "decor/floor": picks(["ceramic_pot", "glazed_ceramic_pot", "burlap_sack", "lilac_wicker_basket",
                              "peony_wicker_basket"])
                       + picks(["coiled_rope"], only=NEW) + picks(["rope_coil"], only=OLD),
        # a small shelf is hung on a wall with what is on it: a row of books, or jars and boxes
        "decor/wall": picks(["small_bookshelf", "treasure_map"])
                      + picks(["posters", "fairy_lights"], only=NEW, vary=["texture"])
                      + picks(["cluttered_small_shelf"], only=NEW, vary=["amount"])
                      + picks(["poster_decor", "poster_3", "poster_6", "fairylights", "cluttered_shelf"], only=OLD),
        "decor/hanging_light": picks(["paper_lantern", "orchid_paper_lantern", "sakura_paper_lantern",
                                      "taiga_paper_lantern"])
                               + picks(["waxed_copper_light"], only=NEW) + picks(["copper_light_on"], only=OLD),
        "decor/rug": picks(["cowhide_rug"], only=NEW, wide=True, spread=1, vary=["texture"])
                     + picks(["cow_hide_rug", "cow_hide_rug_2"], only=OLD, wide=True, spread=1),
        # Apocalypse only. A block is stood one way, so the skulls are shared out: the horse's on the floor, the
        # dog's on a table, the cow's on the wall
        "decor/grim_floor": picks(["equine_skull"], face="floor") + picks(["fish_bones"], only=NEW, face="floor")
                            + picks(["fishbones"], only=OLD, face="floor"),
        "decor/grim_surface": picks(["canine_skull", "fish_bones"], only=NEW, face="floor")
                              + picks(["wolf_skull", "fishbones"], only=OLD, face="floor"),
        "decor/grim_wall": picks(["bovine_skull"], only=NEW) + picks(["cow_skull"], only=OLD),
        "shop/till": picks(["vintage_cash_register"]),
        # stood on the floor with their backs to a shop's walls, and one beside its counter
        "shop/greengrocer/wares": picks(["apple_barrel", "carrot_barrel", "potato_barrel", "beetroot_barrel",
                                         "apple_wicker_basket", "carrot_wicker_basket"]),
        "shop/fishmonger/wares": picks(["cod_barrel", "salmon_barrel", "cod_wicker_basket", "salmon_wicker_basket"]),
        "shop/bookshop/wares": picks(["book_stack"], only=NEW, vary=["texture"]) + picks(["bookstack"], only=OLD),
        "shop/newsagent/wares": picks(["paper_stack"], only=NEW) + picks(["stacked_paper"], only=OLD),
        # hung on a shop's walls at head height
        "shop/butcher/wall": picks(["hanging_knives", "wedged_cleaver"]),
        "shop/fishmonger/wall": picks(["life_preserver", "fishing_lures"])
                                + picks(["wooden_buoys"], only=NEW) + picks(["wooden_buoy"], only=OLD),
    })
