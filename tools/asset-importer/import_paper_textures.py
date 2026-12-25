#!/usr/bin/env python3
"""Copies the pictures of printed pages, blueprints and canvases, under the names that GTPaper gives them.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_paper_textures.py [folder of the original source]
"""
import re
import shutil
import sys
from pathlib import Path

from import_material_textures import PROJECT

UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures/items/gt.multiitem.randomtools"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures/item"
REGISTRY = PROJECT / "src/main/java/gregtech/registry/GTPaper.java"
FIRST_CANVAS = 7030
# In the order of the original.
COLORS = ["black", "red", "green", "brown", "blue", "purple", "cyan", "light_gray",
          "gray", "pink", "lime", "yellow", "light_blue", "magenta", "orange", "white"]


def main() -> None:
    pictures = {path: int(number) for number, path in re.findall(r'paper\((\d+), "([^"]+)"', REGISTRY.read_text(encoding="utf-8"))}
    for number, color in enumerate(COLORS):
        pictures[f"canvas/{color}"] = FIRST_CANVAS + number
    for path, number in pictures.items():
        target = TARGET / f"{path}.png"
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(SOURCE / f"{number}.png", target)
    print(f"Copied {len(pictures)} pictures")


if __name__ == "__main__":
    main()
