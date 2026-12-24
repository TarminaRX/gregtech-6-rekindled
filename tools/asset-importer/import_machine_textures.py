#!/usr/bin/env python3
"""Copies the machine and screen textures of the original mod into this project, under new names.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_machine_textures.py
"""
import shutil
from pathlib import Path

PROJECT = Path(__file__).resolve().parents[2]
SOURCE = PROJECT / "old_ver/upstream/src/main/resources/assets/gregtech/textures"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures"

FOLDERS = {
    "blocks/machines/generators/burning_brick": "block/machine/burning_brick",
    "blocks/machines/generators/burning_solid": "block/machine/burning_solid",
    "blocks/machines/basicmachines/oven": "block/machine/oven",
    # Their overlays are left out, because those are completely transparent.
    "blocks/machines/tools/mortar/colored": "block/machine/mortar",
    "blocks/machines/tools/mixing_bowl/colored": "block/machine/mixing_bowl",
}
SCREENS = {"gui/machines/Oven.png": "gui/machine/oven.png"}


def main() -> None:
    for source, target in FOLDERS.items():
        shutil.copytree(SOURCE / source, TARGET / target, dirs_exist_ok=True)
    for source, target in SCREENS.items():
        (TARGET / target).parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(SOURCE / source, TARGET / target)
    print(f"Copied {len(FOLDERS)} machines and {len(SCREENS)} screens")


if __name__ == "__main__":
    main()
