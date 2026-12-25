#!/usr/bin/env python3
"""Copies the pictures of tools that are the same for every material, and the sounds of tools.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_tool_assets.py [folder of the original source]
"""
import re
import shutil
import sys
from pathlib import Path

PROJECT = Path(__file__).resolve().parents[2]
UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets"
TARGET = PROJECT / "src/main/resources/assets/gregtech"

PICTURES = ["WRENCH", "MONKEYWRENCH", "MAGNIFYING_GLASS", "HAND_DRILL", "KNIFE", "HANDLE_FILE", "HANDLE_SAW", "HANDLE_SCREWDRIVER", "HANDLE_CHISEL", "HANDLE_SWORD",
            "ROLLING_PIN", "BENDING_CYLINDER", "WIRE_CUTTER", "CROWBAR", "PLUNGER", "PINCERS", "SCISSORS",
            "POWER_UNIT_LV", "POWER_UNIT_MV", "POWER_UNIT_HV", "JACKHAMMER", "HANDLE_BUZZSAW", "HANDLE_ELECTRIC_SCREWDRIVER",
            "HANDLE_ELECTRIC_DRILL", "TIP_ELECTRIC_DRILL", "HANDLE_ELECTRIC_MIXER", "TIP_ELECTRIC_MIXER",
            "HANDLE_ELECTRIC_TRIMMER", "TIP_ELECTRIC_TRIMMER", "GRAFTER",
            "CLUB", "SCOOP", "BUTCHERYKNIFE", "BENDING_CYLINDER_SMALL", "FLINT_TINDER",
            *(f"POCKET_MULTITOOL_{tool}" for tool in ("CLOSED", "KNIFE", "SAW", "FILE", "SCREWDRIVER", "CUTTER", "SCISSORS", "CHISEL"))]
SOUNDS = ["wrench", "screwdriver"]
ITEMS = {
    "gt.multiitem.randomtools/987": "clay_tap",
    "gt.multiitem.randomtools/988": "clay_funnel",
    "gt.multiitem.randomtools/995": "clay_bowl",
    "gt.multiitem.randomtools/997": "clay_measuring_pot",
    "gt.multiitem.randomtools/10000": "tool/thermometer",
    "gt.multiitem.bottles/32765": "mercury_bottle",
}

# What gives the metal in an extruder its form. The numbers of 31 more shapes for low heat are 200 higher.
EXTRUDER_SHAPES = PROJECT / "src/main/java/gregtech/recipe/ExtruderShape.java"
FIRST_SHAPE = 10000
KINDS_OF_SHAPES = {"extruder_shape": 0, "low_heat_extruder_shape": 200}
SELECTOR_TAGS = 25


def copy(source: Path, target: Path) -> None:
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(source, target)
    print(target.relative_to(PROJECT))


def main() -> None:
    for picture in PICTURES:
        for suffix in ("", "_OVERLAY"):
            name = picture + suffix
            copy(SOURCE / f"gregtech/textures/items/iconsets/{name}.png",
                 TARGET / f"textures/item/tool/{name.lower()}.png")
    for source, target in ITEMS.items():
        copy(SOURCE / f"gregtech/textures/items/{source}.png", TARGET / f"textures/item/{target}.png")
    shapes = re.findall(r"^    ([A-Z_]+)\((\d+),", EXTRUDER_SHAPES.read_text(encoding="utf-8"), re.MULTILINE)
    for kind, offset in KINDS_OF_SHAPES.items():
        for shape, number in shapes:
            copy(SOURCE / f"gregtech/textures/items/gt.multiitem.technological/{FIRST_SHAPE + offset + int(number)}.png",
                 TARGET / f"textures/item/{kind}/{shape.lower()}.png")
    for number in range(SELECTOR_TAGS):
        copy(SOURCE / f"gregapi/textures/items/gt.integrated_circuit/{number}.png", TARGET / f"textures/item/selector_tag/{number}.png")
    for sound in SOUNDS:
        copy(SOURCE / f"gregapi/sounds/{sound}.ogg", TARGET / f"sounds/{sound}.ogg")


if __name__ == "__main__":
    main()
