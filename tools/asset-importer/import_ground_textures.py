#!/usr/bin/env python3
"""Copies the pictures of mud, clay, black sand, dyed grass, crystals and fluid springs, under the names that GTGround gives them.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_ground_textures.py [folder of the original source]
"""
import re
import shutil
import sys
from pathlib import Path

from import_material_textures import PROJECT, to_snake_case

UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures"
REGISTRY = PROJECT / "src/main/java/gregtech/registry/GTGround.java"


def main() -> None:
    code = REGISTRY.read_text(encoding="utf-8")
    pictures = {"block/fluid_spring": "blocks/iconsets/FLUID_SPRING"}
    for path, texture in re.findall(r'(?:soft|clay|sand)\(\d+, "([^"]+)".*?// ([A-Z_]+)', code):
        pictures[f"block/ground/{path}"] = f"blocks/iconsets/{texture}"
    for look in re.search(r"looks = List\.of\((.*?)\)", code).group(1).replace('"', "").split(", "):
        for side in ("top", "side"):
            pictures[f"block/dyed_grass/{look}_{side}"] = f"blocks/iconsets/GRASSBLOCK_{side.upper()}_{look.upper()}"
    for material in re.findall(r'"(\w+)"', re.search(r"crystals\((\"Ars.*?)\);", code, re.DOTALL).group(1)):
        pictures[f"block/crystal_ore/{to_snake_case(material)}"] = f"blocks/iconsets/CRYSTAL_ORE_{material.upper()}"
    for number, path in re.findall(r'ball\(\w+, (\d+), "([^"]+)"', code):
        pictures[f"item/{path}"] = f"items/gt.multiitem.food/{number}"
    for path, source in pictures.items():
        target = TARGET / f"{path}.png"
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(SOURCE / f"{source}.png", target)
        animation = SOURCE / f"{source}.png.mcmeta"
        if animation.exists():
            shutil.copyfile(animation, target.with_name(target.name + ".mcmeta"))
    print(f"Copied {len(pictures)} pictures")


if __name__ == "__main__":
    main()
