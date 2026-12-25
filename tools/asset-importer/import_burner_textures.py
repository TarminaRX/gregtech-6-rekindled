#!/usr/bin/env python3
"""Copies the textures of burning boxes for liquids, gas and fluidized beds, of heat exchangers, diesel engines and
automatic tools of the original mod into this project, under new names.

Needs the original source in old_ver/upstream, or in the folder given as the only argument.
Run from anywhere: python3 tools/asset-importer/import_burner_textures.py
"""
import shutil
import sys
from pathlib import Path

PROJECT = Path(__file__).resolve().parents[2]
UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures/blocks/machines"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures/block/machine"

FOLDERS = {
    "generators/burning_liquid": "burning_liquid",
    "generators/burning_gas": "burning_gas",
    "generators/burning_fluidbed": "burning_fluidized_bed",
    "generators/hot_fluid": "heat_exchanger",
    "generators/motor_liquid": "diesel_engine",
    "autotools/hammer": "automatic_hammer",
    "autotools/igniter": "automatic_igniter",
}


def main() -> None:
    for source, target in FOLDERS.items():
        shutil.copytree(SOURCE / source, TARGET / target, dirs_exist_ok=True)
    print(f"Copied {len(FOLDERS)} folders")


if __name__ == "__main__":
    main()
