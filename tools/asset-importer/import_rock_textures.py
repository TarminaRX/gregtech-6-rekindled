#!/usr/bin/env python3
"""Copies the textures of the natural rocks of the original mod into this project, under lowercase names.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_rock_textures.py [folder of the original source]
"""
import shutil
import sys
from pathlib import Path

PROJECT = Path(__file__).resolve().parents[2]
UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures/blocks"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures/block"

SHAPES = {"STONE": "stone", "COBBLE": "cobblestone", "COBBLE_MOSSY": "mossy_cobblestone"}
ROCKS = {
    "granite.black": "granite_black", "granite.red": "granite_red", "basalt": "basalt", "marble": "marble",
    "limestone": "limestone", "granite": "granite", "diorite": "diorite", "andesite": "andesite",
    "komatiite": "komatiite", "greenschist": "greenschist", "blueschist": "blueschist", "kimberlite": "kimberlite",
    "quartzite": "quartzite", "slate": "slate", "shale": "shale",
}
ROCK_ORES = {
    "ANTHRACITE": "coal", "LIGNITE": "lignite", "SALT": "salt", "ROCKSALT": "sylvite", "BAUXITE": "bauxite",
    "OIL": "oil_shale", "GYPSUM": "gypsum", "MILKYQUARTZ": "milky_quartz", "NETHERQUARTZ": "nether_quartz",
}


def copy(source: Path, target: Path) -> None:
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(source, target)
    print(target.relative_to(PROJECT))


def main() -> None:
    for original, rock in ROCKS.items():
        for texture, shape in SHAPES.items():
            copy(SOURCE / f"stones/gt.stone.{original}/{texture}.png", TARGET / shape / f"{rock}.png")
    for original, ore in ROCK_ORES.items():
        copy(SOURCE / f"iconsets/ORE_{original}.png", TARGET / f"rock_ore/{ore}.png")


if __name__ == "__main__":
    main()
