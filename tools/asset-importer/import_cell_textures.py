#!/usr/bin/env python3
"""Copies the pictures of capsule cells. Their overlays are empty and left out.

Run from anywhere: python3 tools/asset-importer/import_cell_textures.py [folder of the original source]
"""
import shutil
import sys
from pathlib import Path

from import_material_textures import PROJECT

UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures/blocks/machines/tanks/cell/colored"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures/block/machine/cell"

if __name__ == "__main__":
    shutil.copytree(SOURCE, TARGET, dirs_exist_ok=True)
