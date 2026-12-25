#!/usr/bin/env python3
"""Copies the pictures of molds, circuit parts and selector tags, under the names that GTTechnology and its lists give them.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_technology_textures.py [folder of the original source]
"""
import re
import shutil
import sys
from pathlib import Path

from import_material_textures import PROJECT

UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures/item"
REGISTRY = PROJECT / "src/main/java/gregtech/registry"
LISTS = ["GTTechnology", "CoverItems", "SlicerBlades", "FinishedCircuits", "ElectricComponents", "LaserEmitters", "BatteryParts"]
SELECTOR_TAGS = 25


def main() -> None:
    text = "".join((REGISTRY / f"{name}.java").read_text(encoding="utf-8") for name in LISTS)
    entries = re.findall(r'(?:item|hidden)\((\d+), "([^"]+)"', text)
    pictures = {TARGET / f"{path}.png": SOURCE / f"gregtech/textures/items/gt.multiitem.technological/{number}.png"
                for number, path in entries}
    for number in range(SELECTOR_TAGS):
        pictures[TARGET / f"selector_tag/{number}.png"] = SOURCE / f"gregapi/textures/items/gt.integrated_circuit/{number}.png"
    for target, source in pictures.items():
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(source, target)
    print(f"Copied {len(pictures)} pictures")


if __name__ == "__main__":
    main()
