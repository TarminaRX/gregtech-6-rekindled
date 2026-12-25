#!/usr/bin/env python3
"""Copies the textures of flowers, glowtus, bales, grass, crops, bushes and the plant pot of the original mod into this project, under the names of the port.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_plant_textures.py [folder of the original source]
"""
import re
import shutil
import sys
from pathlib import Path

PROJECT = Path(__file__).resolve().parents[2]
UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
TEXTURES = UPSTREAM / "src/main/resources/assets/gregtech/textures"
SOURCE = TEXTURES / "blocks/iconsets"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures/block"

# Three pictures are named after the common name of the plant.
OTHER_NAMES = {
    "sagebrush": "artemisia_tridentata", "four_wing_saltbush": "atriplex_canescens", "copper_plant": "becium_homblei",
    "prince_s_plume": "princes_plume",
}

BALES = {
    "grass": ("GRASS", ""), "dry_grass": ("GRASS", "_DRY"), "moldy_grass": ("GRASS", "_MOLDY"), "rotten_grass": ("GRASS", "_ROTTEN"),
    "rye": ("RYE", ""), "oats": ("OAT", ""), "barley": ("BARLEY", ""), "rice": ("RICE", ""),
}
# The overlays that are missing here are empty pictures.
BLOCKS = {
    "bush/bush": "plants/bush/colored/bush", "bush/berries": "plants/bush/colored/berries",
    "bush/berries_immature": "plants/bush/colored/berries_immature",
    "plant_pot/top": "plantpot/colored/top", "plant_pot/bottom": "plantpot/colored/bottom",
    "plant_pot/side": "plantpot/colored/side", "plant_pot/earth": "plantpot/overlay/top",
}


def copy(source: Path, target: Path) -> None:
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(source, target)


def import_bales_and_bushes() -> None:
    for name, (kind, state) in BALES.items():
        for side in ("top", "side"):
            copy(SOURCE / f"{kind}_{side.upper()}{state}.png", TARGET / f"bale/{name}_{side}.png")
    for name, source in BLOCKS.items():
        copy(TEXTURES / f"blocks/machines/{source}.png", TARGET / f"{name}.png")
    code = (PROJECT / "src/main/java/gregtech/registry/GTBales.java").read_text(encoding="utf-8")
    for number, name in re.findall(r'= loose\((\d+), "([^"]+)"', code):
        copy(TEXTURES / f"items/gt.multiitem.food/{number}.png", TARGET.parent / f"item/{name}.png")


def main() -> None:
    for prefix, folder in (("FLOWER_", "flower"), ("GLOWTUS_", "glowtus")):
        (TARGET / folder).mkdir(parents=True, exist_ok=True)
        for texture in sorted(SOURCE.glob(prefix + "*.png")):
            name = texture.stem.removeprefix(prefix).lower()
            shutil.copyfile(texture, TARGET / folder / f"{OTHER_NAMES.get(name, name)}.png")
            print(folder, OTHER_NAMES.get(name, name))
    import_bales_and_bushes()


if __name__ == "__main__":
    main()
