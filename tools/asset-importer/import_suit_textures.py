#!/usr/bin/env python3
"""Copies the pictures of the suits against insects, cold, heat, chemicals and everything.

Needs the original source in old_ver/upstream, and Pillow.
Run from anywhere: python3 tools/asset-importer/import_suit_textures.py [folder of the original source]
"""
import shutil
import sys
from pathlib import Path

from PIL import Image

from import_material_textures import PROJECT

UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures"
SUITS = {"insect_suit": "insects", "frost_suit": "frost", "heat_suit": "heat", "gas_suit": "biochemgas", "universal_suit": "universal"}
PIECES = ("helmet", "chestplate", "leggings", "boots")
# Minecraft wants everything but the leggings in one picture.
LAYERS = {1: "013", 2: "2"}


def main() -> None:
    for suit, original in SUITS.items():
        for number, piece in enumerate(PIECES):
            target = TARGET / f"item/{suit}/{piece}.png"
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(SOURCE / f"items/armor/hazard_{original}/{number}.png", target)
        for layer, numbers in LAYERS.items():
            pictures = [Image.open(SOURCE / f"armor/hazard_{original}/{number}.png").convert("RGBA") for number in numbers]
            worn = pictures[0]
            for picture in pictures[1:]:
                worn = Image.alpha_composite(worn, picture)
            worn.save(TARGET / f"models/armor/{suit}_layer_{layer}.png")
    print(f"Copied {len(SUITS)} suits")


if __name__ == "__main__":
    main()
