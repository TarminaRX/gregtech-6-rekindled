#!/usr/bin/env python3
"""Copies the textures of flowers and glowtus of the original mod into this project, under the names of the port.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_plant_textures.py [folder of the original source]
"""
import shutil
import sys
from pathlib import Path

PROJECT = Path(__file__).resolve().parents[2]
UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures/blocks/iconsets"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures/block"

# Three pictures are named after the common name of the plant.
OTHER_NAMES = {
    "sagebrush": "artemisia_tridentata", "four_wing_saltbush": "atriplex_canescens", "copper_plant": "becium_homblei",
    "prince_s_plume": "princes_plume",
}


def main() -> None:
    for prefix, folder in (("FLOWER_", "flower"), ("GLOWTUS_", "glowtus")):
        (TARGET / folder).mkdir(parents=True, exist_ok=True)
        for texture in sorted(SOURCE.glob(prefix + "*.png")):
            name = texture.stem.removeprefix(prefix).lower()
            shutil.copyfile(texture, TARGET / folder / f"{OTHER_NAMES.get(name, name)}.png")
            print(folder, OTHER_NAMES.get(name, name))


if __name__ == "__main__":
    main()
