#!/usr/bin/env python3
"""Copies the screens that the recipe viewer shows: the frame of NEI and every recipe map's own screen.

Needs the original source in old_ver/upstream and the exported reference/ data.
Run from anywhere: python3 tools/asset-importer/import_viewer_textures.py [folder of the original source]
"""
import json
import shutil
import sys
from pathlib import Path

from import_material_textures import PROJECT, to_snake_case

UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures/gui/machines"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures/gui/machine"
PREFIX = "gregtech:textures/gui/machines/"


def main() -> None:
    maps = json.loads((PROJECT / "reference/recipe-maps.json").read_text())
    screens = {settings["gui"][len(PREFIX):-len(".png")] for settings in maps} | {"NEI"}
    copied, missing = 0, []
    for screen in sorted(screens):
        target = TARGET / f"{to_snake_case(screen)}.png"
        if target.exists():
            continue
        # The original names a few screens that it never had, and NEI showed nothing there.
        if not (SOURCE / f"{screen}.png").exists():
            missing.append(screen)
            continue
        shutil.copyfile(SOURCE / f"{screen}.png", target)
        copied += 1
    print(f"Copied {copied} screens; the original has none for {', '.join(missing)}")


if __name__ == "__main__":
    main()
