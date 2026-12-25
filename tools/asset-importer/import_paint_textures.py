#!/usr/bin/env python3
"""Copies the textures of cans of paint of the original mod into this project, under lowercase names.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_paint_textures.py [folder of the original source]
"""
import sys
from pathlib import Path

from import_building_textures import COLORS, PROJECT, TARGET, copy

UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures/items/gt.multiitem.randomtools"


def main() -> None:
    cans = {1000 + 2 * number: f"paint/{color}" for number, color in enumerate(COLORS)} | {1096: "paint_remover"}
    for number, name in cans.items():
        copy(SOURCE / f"{number}.png", TARGET / f"item/spray_can/{name}.png")
        copy(SOURCE / f"{number + 1}.png", TARGET / f"item/spray_can/{name}_used.png")


if __name__ == "__main__":
    main()
