#!/usr/bin/env python3
"""Copies the pictures of coins, things that lie on the ground, the certificate, the Greg o'Lantern and the magic field absorber.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_misc_textures.py [folder of the original source]
"""
import shutil
import sys
from pathlib import Path

from import_material_textures import PROJECT

UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures/blocks"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures/block"

FOLDERS = {
    "machines/magicenergyabsorber": "machine/magic_field_absorber",
    "machines/placeables/ingot": "placed/ingots",
    "machines/placeables/plate": "placed/plates",
    "machines/placeables/plateGem": "placed/gem_plates",
    "machines/placeables/scrap": "placed/scrap",
}
FILES = {
    "iconsets/COIN": "coin/embossed",
    "iconsets/COIN_TOP": "coin/top",
    "iconsets/COIN_BOTTOM": "coin/bottom",
    "iconsets/COIN_SIDE": "coin/side",
    "iconsets/GREG_O_LANTERN": "greg_o_lantern",
    "certificate/BACK": "certificate/none",
    "certificate/SILVER": "certificate/silver",
    "certificate/GOLD": "certificate/gold",
}


def main() -> None:
    for source, target in FOLDERS.items():
        shutil.copytree(SOURCE / source, TARGET / target, dirs_exist_ok=True)
    for source, target in FILES.items():
        for ending in (".png", ".png.mcmeta"):
            if not (SOURCE / (source + ending)).exists():
                continue
            (TARGET / target).parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(SOURCE / (source + ending), TARGET / (target + ending))
    print(f"Copied {len(FOLDERS)} folders and {len(FILES)} pictures")


if __name__ == "__main__":
    main()
