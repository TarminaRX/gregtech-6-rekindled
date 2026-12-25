#!/usr/bin/env python3
"""Copies the textures of the trees and all other wood of the original mod into this project, under lowercase names.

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
TREES = {
    "rubber": "RUBBER", "maple": "MAPLE", "willow": "WILLOW", "blue_mahoe": "BLUEMAHOE", "hazel": "HAZEL",
    "cinnamon": "CINNAMON", "coconut": "COCONUT", "rainbowood": "RAINBOWOOD", "blue_spruce": "BLUESPRUCE",
}
PARTS = {
    "SAPLING_SMALL": "sapling", "LEAVES": "leaves", "LOG_SIDE": "log", "LOG_TOP": "log_top",
    "BEAM_SIDE": "beam", "BEAM_TOP": "beam_top", "PLANKS": "planks",
}
# By their names in GTWoods.java and DeadWood.java.
BEAMS = {
    "oak": "OAK", "spruce": "SPRUCE", "birch": "BIRCH", "jungle": "JUNGLE", "acacia": "ACACIA", "dark_oak": "DARKOAK",
    "rubber_wood": "RUBBERWOOD", "wood": "WOOD", "greatwood": "GREATWOOD", "silverwood": "SILVERWOOD",
    "skyroot": "SKYROOT", "darkwood": "DARKWOOD",
}
DEAD_WOOD = {"dead": "DRY", "rotten": "ROTTEN", "mossy": "MOSSY", "frozen": "FROZEN"}
PLANKS = {"compressed": "COMPRESSED", "wood": "WOOD", "treated": "TREATED", **DEAD_WOOD}
OTHERS = {
    "blocks/iconsets/LOG_HOLE_MAPLE.png": "block/sap_hole/maple.png",
    "blocks/iconsets/LOG_SAP_MAPLE.png": "block/sap_hole/maple_with_sap.png",
    "blocks/iconsets/LOG_HOLE_RAINBOWOOD.png": "block/sap_hole/rainbowood.png",
    "blocks/iconsets/LOG_SAP_RAINBOWOOD.png": "block/sap_hole/rainbowood_with_sap.png",
    "items/gt.multiitem.food/260.png": "item/hazelnut.png",
    "items/gt.multiitem.food/280.png": "item/cinnamon_bark.png",
    "items/gt.multiitem.food/290.png": "item/coconut.png",
    "items/gt.multiitem.food/12103.png": "item/nut_remains.png",
    "items/gt.multiitem.food/12201.png": "item/dry_bark.png",
    "items/gt.multiitem.bottles/32766.png": "item/glue_bottle.png",
    "blocks/iconsets/LOG_HOLE_RUBBER.png": "block/resin_hole/rubber.png",
    "blocks/iconsets/LOG_RESIN_RUBBER.png": "block/resin_hole/rubber_with_resin.png",
    "items/gt.multiitem.food/12050.png": "item/rubber_resin.png",
    # Leaves of the seasons: maples in autumn and winter, blue spruces at Christmas.
    "blocks/iconsets/LEAVES_MAPLE_YELLOW.png": "block/leaves/maple_yellow.png",
    "blocks/iconsets/LEAVES_MAPLE_ORANGE.png": "block/leaves/maple_orange.png",
    "blocks/iconsets/LEAVES_MAPLE_RED.png": "block/leaves/maple_red.png",
    "blocks/iconsets/LEAVES_MAPLE_BROWN.png": "block/leaves/maple_brown.png",
    "blocks/iconsets/LEAVES_BLUESPRUCE_XMAS.png": "block/leaves/blue_spruce_christmas.png",
    "blocks/iconsets/LEAVES_BLUESPRUCE_XMAS.png.mcmeta": "block/leaves/blue_spruce_christmas.png.mcmeta",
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
    for woods, parts in (
        (BEAMS, {"BEAM_SIDE": "beam", "BEAM_TOP": "beam_top"}),
        (DEAD_WOOD, {"LOG_SIDE": "log", "LOG_TOP": "log_top"}),
        (PLANKS, {"PLANKS": "planks"}),
    ):
        for wood, original in woods.items():
            for prefix, part in parts.items():
                copy(SOURCE / f"blocks/iconsets/{prefix}_{original}.png", TARGET / f"block/{part}/{wood}.png")
    for layer in ("colored", "overlay", "overlay_full"):
        for side in ("bottom", "top", "side"):
            copy(SOURCE / f"{BAG}/{layer}/{side}.png", TARGET / f"block/sap_bag/{layer}/{side}.png")
    for original, name in OTHERS.items():
        copy(SOURCE / original, TARGET / name)


if __name__ == "__main__":
    main()
