#!/usr/bin/env python3
"""Copies the textures of steam boilers and steam engines of the original mod into this project, under new names.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_steam_textures.py
"""
import shutil
from pathlib import Path

PROJECT = Path(__file__).resolve().parents[2]
SOURCE = PROJECT / "old_ver/upstream/src/main/resources/assets"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures/block/machine"

# Only the overlays that are not completely transparent.
COPIES = {
    "gregtech/textures/blocks/machines/tanks/boiler_steam/colored": "boiler_steam/colored",
    "gregtech/textures/blocks/machines/tanks/boiler_steam/overlay/top.png": "boiler_steam/overlay/top.png",
    "gregtech/textures/blocks/machines/engines/kinetic_steam/colored": "engine_steam/colored",
    "gregtech/textures/blocks/machines/engines/kinetic_steam/overlay/back.png": "engine_steam/overlay/back.png",
    "gregapi/textures/blocks/overlays/barometer": "barometer",
}


def main() -> None:
    for source, target in COPIES.items():
        (TARGET / target).parent.mkdir(parents=True, exist_ok=True)
        if (SOURCE / source).is_dir():
            shutil.copytree(SOURCE / source, TARGET / target, dirs_exist_ok=True)
        else:
            shutil.copyfile(SOURCE / source, TARGET / target)
    print(f"Copied {len(COPIES)} files and folders")


if __name__ == "__main__":
    main()
