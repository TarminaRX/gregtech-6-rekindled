#!/usr/bin/env python3
"""Copies the pictures of laser wire, logistics wire, drum and covers, and of extenders, bridges and filters.

Needs the original source in old_ver/upstream, and Pillow to lay the two pictures of each wire on each other.
Run from anywhere: python3 tools/asset-importer/import_logistics_textures.py [folder of the original source]
"""
import re
import shutil
import sys
from pathlib import Path

from PIL import Image

from import_material_textures import PROJECT

UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures"
COVERS = PROJECT / "src/main/java/gregtech/logistics/LogisticsCovers.java"

FOLDERS = {
    "blocks/machines/covers/logistics": "block/cover/logistics",
    "blocks/machines/tanks/logistics": "block/machine/logistics_tank",
    "blocks/machines/extenders": "block/machine/extender",
}
FILES = {"gui/machines/Filter": "gui/machine/filter", "gui/machines/FilterPrefix": "gui/machine/filter_forms"}
WIRES = {"LOGISTICS_WIRE": "logistics_wire", "FIBER_WIRE": "laser_fiber_wire"}


def main() -> None:
    for source, target in FOLDERS.items():
        shutil.copytree(SOURCE / source, TARGET / target, dirs_exist_ok=True)
    covers = re.findall(r'(?:display|bus)\((\d+), "([^"]+)"', COVERS.read_text(encoding="utf-8"))
    files = FILES | {f"items/gt.multiitem.technological/{number}": f"item/cover/logistics/{path}" for number, path in covers}
    for source, target in files.items():
        (TARGET / target).parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(SOURCE / f"{source}.png", TARGET / f"{target}.png")

    # Nothing colours these wires, so one picture is enough for each.
    for source, target in WIRES.items():
        wire, overlay = (Image.open(SOURCE / f"blocks/iconsets/{source}{part}.png").convert("RGBA") for part in ("", "_OVERLAY"))
        Image.alpha_composite(wire, overlay).save(TARGET / f"block/machine/{target}.png")
    print(f"Copied {len(FOLDERS)} folders and {len(files)} pictures")


if __name__ == "__main__":
    main()
