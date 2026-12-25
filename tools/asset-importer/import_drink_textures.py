#!/usr/bin/env python3
"""Copies the pictures of bottles, wooden buckets, small containers, nozzles and dynamite of the original mod.

Bottles and buckets get the names of GTBottles.java and GTWoodenBuckets.java.
Run from anywhere: python3 tools/asset-importer/import_drink_textures.py [folder of the original source]
"""
import json
import re
import shutil
import sys
from pathlib import Path

from import_material_textures import PROJECT

UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures"

# These have been imported before, by other scripts.
OLDEST = {*range(1000, 1008), 32764, 32765, 32766}
NAMESAKES = {
    100: "white_grape_juice", 103: "red_grape_juice", 109: "green_grape_juice", 110: "purple_grape_juice",
    105: "white_grape_smoothie", 106: "red_grape_smoothie", 107: "green_grape_smoothie", 108: "purple_grape_smoothie",
    1102: "spoiled_milk",
}
FIRST_DYE = 32100
COLORS = ("black", "red", "green", "brown", "blue", "purple", "cyan", "light_gray", "gray", "pink", "lime", "yellow",
          "light_blue", "magenta", "orange", "white")
METALS = ("copper", "tin", "zinc", "lead", "bismuth", "brass", "bronze", "bismuth_bronze", "gold")
BLOCKS = {
    "tanks/cup": "cup", "tanks/jug": "jug", "tanks/thermos": "thermos", "tanks/barometer_gas_cylinder": "gas_cylinder",
    "tools/nozzle": "nozzle", "tools/capnozzle": "cap_nozzle", "tools/dynamite": "dynamite",
}


def bottle_name(bottle: dict) -> str:
    number = bottle["id"]
    if number in NAMESAKES:
        return NAMESAKES[number]
    name = re.sub(r" [Bb]ottle$|^Bottled? (o'|of )?", "", bottle["displayName"]).replace("'", "").replace("ñ", "n").lower()
    name = re.sub(r"[^a-z0-9]+", "_", name)
    if FIRST_DYE <= number < FIRST_DYE + 3 * len(COLORS):
        name += "/" + COLORS[(number - FIRST_DYE) % len(COLORS)]
    return name


def bucket_name(bucket: dict) -> str:
    metal, variant = divmod(bucket["id"] - 2000, 100)
    content = "spoiled_milk" if variant == 11 else re.sub(r" \(.*", "", bucket["tooltip"]).lower().replace(" ", "_")
    return f"{METALS[metal]}/{content}"


def copy(source: Path, target: Path) -> None:
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(source, target)


def main() -> None:
    known = json.loads((PROJECT / "reference/drink-stats.json").read_text())
    items = SOURCE / "items"
    for bottle in known["bottles"]:
        if bottle["id"] not in OLDEST:
            copy(items / f"gt.multiitem.bottles/{bottle['id']}.png", TARGET / f"item/bottle/{bottle_name(bottle)}.png")
    for bucket in known["buckets"]:
        copy(items / f"gt.multiitem.randomtools/{bucket['id']}.png", TARGET / f"item/wooden_bucket/{bucket_name(bucket)}.png")
    copy(items / "gt.multiitem.randomtools/899.png", TARGET / "item/clay_cup.png")
    copy(items / "gt.multiitem.randomtools/996.png", TARGET / "item/clay_jug.png")
    for original, name in BLOCKS.items():
        for source in (SOURCE / "blocks/machines" / original).rglob("*.png*"):
            copy(source, TARGET / "block/machine" / name / source.relative_to(SOURCE / "blocks/machines" / original))


if __name__ == "__main__":
    main()
