#!/usr/bin/env python3
"""Copies the pictures of reactor cores, reactor rods, geiger counters with their sensor, and the suit against radiation.

Needs the original source in old_ver/upstream, and Pillow for the characters on the display of a sensor and for the worn suit.
Run from anywhere: python3 tools/asset-importer/import_reactor_textures.py [folder of the original source]
"""
import shutil
import sys
from pathlib import Path

from PIL import Image, ImageFile

from import_material_textures import PROJECT

UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
ASSETS = UPSTREAM / "src/main/resources/assets"
SOURCE = ASSETS / "gregtech/textures"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures"

FOLDERS = {
    "blocks/machines/generators/reactor_core_1x1": "block/machine/reactor/core_1x1",
    "blocks/machines/generators/reactor_core_2x2": "block/machine/reactor/core_2x2",
    "blocks/machines/generators/reactor_rods": "block/machine/reactor/rod",
}
FILES = {
    "items/gt.multiitem.randomtools/10001": "item/empty_geiger_counter",
    "items/gt.multiitem.randomtools/10002": "item/geiger_counter",
    "blocks/machines/redstone/sensors/geigercounter/colored/front": "block/machine/sensor/geiger_counter/front",
    "blocks/machines/redstone/sensors/geigercounter/colored/back": "block/machine/sensor/geiger_counter/back",
    "blocks/machines/redstone/sensors/geigercounter/colored/side": "block/machine/sensor/geiger_counter/side",
    "blocks/machines/redstone/sensors/geigercounter/overlay/front": "block/machine/sensor/geiger_counter/overlay",
} | {f"items/armor/hazard_radiation/{slot}": f"item/radiation_suit/{piece}" for slot, piece in enumerate(("helmet", "chestplate", "leggings", "boots"))}
# Minecraft wants everything but the leggings in one picture.
ARMOR = {"radiation_suit_layer_1": "013", "radiation_suit_layer_2": "2"}
CHARACTERS = [*map(str, range(10)), *(f"0x{digit:x}" for digit in range(16)), "hex", "equal", "smaller", "greater", "scale", "percent", "neutron"]


def main() -> None:
    # The colour profile of the neutron is broken, but not its picture.
    ImageFile.LOAD_TRUNCATED_IMAGES = True
    for source, target in FOLDERS.items():
        shutil.copytree(SOURCE / source, TARGET / target, dirs_exist_ok=True)
    for source, target in FILES.items():
        (TARGET / target).parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(SOURCE / f"{source}.png", TARGET / f"{target}.png")
    for name, pieces in ARMOR.items():
        path = TARGET / f"models/armor/{name}.png"
        path.parent.mkdir(parents=True, exist_ok=True)
        pictures = [Image.open(SOURCE / f"armor/hazard_radiation/{piece}.png").convert("RGBA") for piece in pieces]
        suit = pictures[0]
        for picture in pictures[1:]:
            suit = Image.alpha_composite(suit, picture)
        suit.save(path)
    for name in CHARACTERS:
        picture = Image.open(ASSETS / f"gregapi/textures/blocks/overlays/characters/{name}.png").convert("RGBA")
        path = TARGET / f"block/machine/sensor/character/{name}.png"
        path.parent.mkdir(parents=True, exist_ok=True)
        corner = picture.crop((0, 0, picture.width // 4, picture.height // 4))
        corner.info.clear()
        corner.save(path)
    print(f"Copied {len(FOLDERS)} folders, {len(FILES) + len(ARMOR)} pictures and {len(CHARACTERS)} characters")


if __name__ == "__main__":
    main()
