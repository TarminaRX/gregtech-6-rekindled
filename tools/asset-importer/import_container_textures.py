#!/usr/bin/env python3
"""Copies the textures of chests, safes, drawers, lockers, crafting tables, ender garbage bins and keys.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_container_textures.py [folder of the original source]
"""
import shutil
import sys
from pathlib import Path

from import_material_textures import PROJECT

UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures"

FOLDERS = {
    "safes/mechanical": "safe",
    "safes/keylocked": "locked_safe",
    "drawers/quad": "drawer",
    "lockers/normal": "locker",
    "lockers/charging": "charging_locker",
    "craftingtables/advanced": "advanced_crafting_table",
    "craftingtables/charging": "charging_crafting_table",
    "endergarbage/bin": "ender_garbage_bin",
    "endergarbage/dump": "ender_garbage_dump",
}
# These pictures are completely transparent.
EMPTY = {
    "safe/overlay": ("back", "side"), "locked_safe/overlay": ("back", "side"),
    "locked_safe/overlay_open": ("back", "front", "side"),
    "drawer/overlay": ("back", "bottom", "side", "top"),
    "locker/overlay": ("back", "bottom", "side", "top"), "charging_locker/overlay": ("back", "bottom", "side", "top"),
    "advanced_crafting_table/overlay": ("bottom", "side", "top"),
    "charging_crafting_table/overlay": ("bottom", "side", "top"), "ender_garbage_dump/overlay": ("top",),
}
# Everything in entity/chest goes on the sheet that the game keeps for chests.
FILES = {f"model/gt.multitileentity/{chest}.{layer}": f"entity/chest/{chest}_{layer}"
         for chest in ("metalchest", "woodchest", "lootchest") for layer in ("colored", "plain")}
FILES |= {f"gui/chests/{slots}": f"gui/chest/{slots}" for slots in (15, 36, 54)}
FILES |= {"gui/machines/Trash": "gui/chest/trash",
          "gui/machines/AdvancedCraftingTable": "gui/machine/advanced_crafting_table",
          "gui/machines/AdvancedCraftingTableCharging": "gui/machine/charging_crafting_table"}
KEYS = ("iron", "gold", "copper", "tin", "bronze", "brass", "silver", "platinum", "lead", "plastic")
FILES |= {f"items/gt.multiitem.randomtools/{30000 + number}": f"item/key/{metal}" for number, metal in enumerate(KEYS)}


def main() -> None:
    for source, target in FOLDERS.items():
        shutil.copytree(SOURCE / "blocks/machines" / source, TARGET / "block/machine" / target, dirs_exist_ok=True)
    for folder, names in EMPTY.items():
        for name in names:
            (TARGET / "block/machine" / folder / f"{name}.png").unlink()
    for source, target in FILES.items():
        (TARGET / target).parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(SOURCE / f"{source}.png", TARGET / f"{target}.png")
    print(f"Copied {len(FOLDERS)} folders and {len(FILES)} textures")


if __name__ == "__main__":
    main()
