#!/usr/bin/env python3
"""Copies the textures of turbines, axles, gearboxes and everything else that turns, and those of the bottles of oil.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_rotation_textures.py [folder of the original source]
"""
import shutil
import sys
from pathlib import Path

PROJECT = Path(__file__).resolve().parents[2]
UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures"

# Overlays that are completely transparent are left out.
FOLDERS = {
    "blocks/machines/turbines/rotation_steam": "block/machine/turbine_steam",
    "blocks/machines/engines/kinetic_rotation/colored": "block/machine/engine_rotation/colored",
    "blocks/machines/engines/kinetic_rotation/colored_active": "block/machine/engine_rotation/colored_active",
    "blocks/machines/transformers/transformer_rotation/colored": "block/machine/transformer_rotation/colored",
    "blocks/machines/transformers/transformer_rotation/colored_active": "block/machine/transformer_rotation/colored_active",
    "blocks/machines/tools/crank": "block/machine/crank",
}
FILES = {
    "blocks/machines/engines/kinetic_rotation/overlay/side": "block/machine/engine_rotation/overlay/side",
    "blocks/machines/engines/kinetic_rotation/overlay_active/side": "block/machine/engine_rotation/overlay_active/side",
    "blocks/iconsets/AXLE": "block/machine/axle/end",
    "blocks/iconsets/AXLE_CLOCKWISE": "block/machine/axle/end_clockwise",
    "blocks/iconsets/AXLE_COUNTERCLOCKWISE": "block/machine/axle/end_counterclockwise",
    "blocks/iconsets/GEARBOX": "block/machine/gearbox/box",
    "blocks/iconsets/GEARBOX_AXLE": "block/machine/gearbox/box_with_axle",
    "blocks/iconsets/GEAR": "block/machine/gearbox/gear",
    "blocks/iconsets/GEAR_CLOCKWISE": "block/machine/gearbox/gear_clockwise",
    "blocks/iconsets/GEAR_COUNTERCLOCKWISE": "block/machine/gearbox/gear_counterclockwise",
    "items/gt.multiitem.bottles/1000": "item/olive_oil_bottle",
    "items/gt.multiitem.bottles/1001": "item/sunflower_oil_bottle",
    "items/gt.multiitem.bottles/1002": "item/nut_oil_bottle",
    "items/gt.multiitem.bottles/1003": "item/seed_oil_bottle",
    "items/gt.multiitem.bottles/1004": "item/hemp_oil_bottle",
    "items/gt.multiitem.bottles/1005": "item/lin_oil_bottle",
    "items/gt.multiitem.bottles/1006": "item/fish_oil_bottle",
    "items/gt.multiitem.bottles/1007": "item/whale_oil_bottle",
    "items/gt.multiitem.bottles/32764": "item/lubricant_bottle",
}
# The sides of an axle: standing still, and moving in four directions.
FILES |= {f"blocks/iconsets/AXLE_{name.upper()}": f"block/machine/axle/{name}"
          for name in ("vertical", "horizontal", "up", "down", "left", "right")}


def main() -> None:
    for source, target in FOLDERS.items():
        shutil.copytree(SOURCE / source, TARGET / target, dirs_exist_ok=True)
    for source, target in FILES.items():
        (TARGET / target).parent.mkdir(parents=True, exist_ok=True)
        # Some of them move, which a second file describes.
        for suffix in (".png", ".png.mcmeta"):
            if (SOURCE / (source + suffix)).exists():
                shutil.copyfile(SOURCE / (source + suffix), TARGET / (target + suffix))
    print(f"Copied {len(FOLDERS)} folders and {len(FILES)} textures")


if __name__ == "__main__":
    main()
