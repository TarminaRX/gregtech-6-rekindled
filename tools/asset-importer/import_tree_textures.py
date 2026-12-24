#!/usr/bin/env python3
"""Copies the textures of the trees of the original mod into this project, under lowercase names.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_tree_textures.py [folder of the original source]
"""
import shutil
import sys
from pathlib import Path

PROJECT = Path(__file__).resolve().parents[2]
UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures"

# By their names in TreeTypes.java.
TREES = {"rubber": "RUBBER"}
PARTS = {
    "SAPLING_SMALL": "sapling", "LEAVES": "leaves", "LOG_SIDE": "log", "LOG_TOP": "log_top",
    "BEAM_SIDE": "beam", "BEAM_TOP": "beam_top", "PLANKS": "planks",
}
OTHERS = {
    "blocks/iconsets/LOG_HOLE_RUBBER.png": "block/resin_hole/rubber.png",
    "blocks/iconsets/LOG_RESIN_RUBBER.png": "block/resin_hole/rubber_with_resin.png",
    "items/gt.multiitem.food/12050.png": "item/rubber_resin.png",
}


BAG = "blocks/machines/tools/sapbag"


def copy(source: Path, target: Path) -> None:
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(source, target)
    print(target.relative_to(PROJECT))


def main() -> None:
    for tree, original in TREES.items():
        for prefix, part in PARTS.items():
            copy(SOURCE / f"blocks/iconsets/{prefix}_{original}.png", TARGET / f"block/{part}/{tree}.png")
    for layer in ("colored", "overlay", "overlay_full"):
        for side in ("bottom", "top", "side"):
            copy(SOURCE / f"{BAG}/{layer}/{side}.png", TARGET / f"block/sap_bag/{layer}/{side}.png")
    for original, name in OTHERS.items():
        copy(SOURCE / original, TARGET / name)


if __name__ == "__main__":
    main()
