#!/usr/bin/env python3
"""Copies the pictures of food and cans under the names that FoodType gives them, and those of the layers of sandwiches.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_food_textures.py [folder of the original source]
"""
import json
import re
import shutil
import sys
from pathlib import Path

from import_material_textures import PROJECT

UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
ASSETS = UPSTREAM / "src/main/resources/assets/gregtech/textures"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures"


def is_elsewhere(meta: int) -> bool:
    """The same as in FoodType: wood, grass, grain, remains, clay and honeycombs."""
    return (meta in (260, 280, 290, 12050, 12201) or 12000 <= meta <= 12007 or 12100 <= meta <= 12103
            or 12300 <= meta <= 12314 or 30000 <= meta <= 30203)


def path_of(key: str, is_can: bool) -> str:
    rest = re.sub(r"(?<=[a-z])(?=[A-Z])", "_", re.sub(r"^Food_(Can_)?", "", key)).lower()
    return ("can/" if is_can else "food/") + rest


def copy(source: Path, target: Path) -> None:
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(source, target)
    animation = source.with_name(source.name + ".mcmeta")
    if animation.exists():
        shutil.copyfile(animation, target.with_name(target.name + ".mcmeta"))


def main() -> None:
    copy(ASSETS / "items/gt.multiitem.randomtools/998.png", TARGET / "item/can/empty.png")
    copied = 1
    for entry in json.loads((PROJECT / "reference/food-items.json").read_text(encoding="utf-8")):
        group, meta = entry["item"].removeprefix("gregtech:"), entry["meta"]
        is_can = group.endswith("cans")
        if group.endswith("bottles") or not is_can and is_elsewhere(meta):
            continue
        copy(ASSETS / f"items/{group}/{meta}.png", TARGET / f"item/{path_of(entry['key'], is_can)}.png")
        copied += 1
    for layer in sorted((ASSETS / "blocks/sandwiches").glob("*.png")):
        copy(layer, TARGET / f"block/sandwich/{layer.stem.lower()}.png")
        copied += 1
    print(f"Copied {copied} pictures")


if __name__ == "__main__":
    main()
