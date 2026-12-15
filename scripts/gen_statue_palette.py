#!/usr/bin/env python3
"""The blocks a skin statue is built of, each with the colour it reads as: cityworld/statue_palette.json.

    python3 scripts/gen_statue_palette.py

Reads the game's own block textures from the build's resources jar (build/moddev/artifacts, after any build) and
writes each block's mean colour. The list is the owner's (2026-11-27): "limit it to wool, concrete, terracotta,
woods, stones, and so on", nothing rare ("no emeralds or iron, diamonds or gold"). Left out on purpose: blocks that
fall (sand, concrete powder), and the base stones the ore pass re-lays as ore (stone, andesite, diorite, granite,
tuff, deepslate: their polished forms stand in). Every block here exists on all six lines back to 1.20.1.
"""
import glob
import io
import json
import os
import zipfile

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
COLOURS = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple",
           "blue", "brown", "green", "red", "black"]
BLOCKS = {}  # block -> texture
for c in COLOURS:
    BLOCKS[f"{c}_wool"] = f"{c}_wool"
    BLOCKS[f"{c}_concrete"] = f"{c}_concrete"
    BLOCKS[f"{c}_terracotta"] = f"{c}_terracotta"
BLOCKS["terracotta"] = "terracotta"
for w in ("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo", "crimson", "warped"):
    BLOCKS[f"{w}_planks"] = f"{w}_planks"
for b in ("polished_andesite", "polished_diorite", "polished_granite", "polished_deepslate", "polished_blackstone",
          "smooth_stone", "cobblestone", "stone_bricks", "bricks", "mud_bricks", "packed_mud", "nether_bricks",
          "red_nether_bricks", "end_stone_bricks", "prismarine_bricks", "dark_prismarine", "calcite", "dripstone_block",
          "smooth_basalt", "deepslate_bricks", "deepslate_tiles", "polished_blackstone_bricks", "quartz_bricks",
          "snow", "clay", "purpur_block"):
    BLOCKS[b] = b
BLOCKS["snow_block"] = BLOCKS.pop("snow")
BLOCKS["smooth_sandstone"] = "sandstone_top"
BLOCKS["smooth_red_sandstone"] = "red_sandstone_top"
BLOCKS["smooth_quartz"] = "quartz_block_bottom"
# a bright red (owner, 2026-12-15): red wool is the brightest red otherwise, and a skin's (255, 23, 23) read as orange
# concrete; the cap face, as the block stands placed
BLOCKS["red_mushroom_block"] = "red_mushroom_block"


def main():
    jars = glob.glob(os.path.join(HERE, "..", "build/moddev/artifacts/*minecraft-resources.jar"))
    if not jars:
        raise SystemExit("no resources jar under build/moddev/artifacts: build once first")
    out = {}
    with zipfile.ZipFile(jars[0]) as z:
        for block, tex in BLOCKS.items():
            img = Image.open(io.BytesIO(z.read(f"assets/minecraft/textures/block/{tex}.png"))).convert("RGBA")
            px = [p for p in img.getdata() if p[3] > 0]
            out["minecraft:" + block] = [round(sum(p[i] for p in px) / len(px)) for i in range(3)]
    path = os.path.join(HERE, "..", "src/main/resources/cityworld/statue_palette.json")
    with open(path, "w") as f:
        f.write("{\n" + ",\n".join(f'  "{k}": {json.dumps(v)}' for k, v in out.items()) + "\n}\n")
    print(f"{len(out)} blocks -> {os.path.relpath(path)}")


if __name__ == "__main__":
    main()
