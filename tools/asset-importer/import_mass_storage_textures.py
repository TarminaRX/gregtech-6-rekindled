#!/usr/bin/env python3
"""Copies the textures of mass storage, bookshelves, bottle crates and tape of the original mod into this project.

Digits repeat in the original's pictures, because blocks show a small part of them. Only one repetition of two by two is
kept. Needs Pillow and the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_mass_storage_textures.py [folder of the original source]
"""
import shutil
import sys
from pathlib import Path

from PIL import Image

PROJECT = Path(__file__).resolve().parents[2]
UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
ASSETS = UPSTREAM / "src/main/resources/assets"
BLOCKS = ASSETS / "gregtech/textures/blocks"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures"

KINDS = ("standard", "logistics", "barrel", "box")
SIDES = ("bottom", "top", "front", "back", "side")
# By their names in BookLook.java.
BOOKS = ("BOOK_VANILLA", "BOOK_ENCHANTED", "BOOK_COLORED", "BOOK_MATDICT", "BOOK_GT", "BOOK_DUSTY", "SCROLL", "FOLDER", "FOLDER_RED",
         "FOLDER_GREEN", "FOLDER_BLUE", "RECORD", "FRAME", "TABLET_COMPUTER_METALLIC", "EXTRUDER_SHAPE", "EXTRUDER_SIMPLE_SHAPE",
         "HARD_DRIVE", "TAPE_WHITE", "TAPE_GRAY", "TAPE_BLACK")
# By their names in ShelfWood.java. Those of Minecraft and rubber have their pictures already.
WOODS = {"maple": "MAPLE", "willow": "WILLOW", "blue_mahoe": "BLUEMAHOE", "hazel": "HAZEL", "cinnamon": "CINNAMON", "coconut": "COCONUT",
         "rainbowood": "RAINBOWOOD", "blue_spruce": "BLUESPRUCE", "compressed": "COMPRESSED", "wood": "WOOD", "treated": "TREATED",
         "dead": "DRY", "rotten": "ROTTEN", "mossy": "MOSSY", "frozen": "FROZEN"}
TAPES = {12000: "tape", 12001: "used_tape", 12002: "duct_tape", 12003: "used_duct_tape", 12008: "brain_tape", 12009: "used_brain_tape"}


def copy(source: Path, target: str) -> None:
    path = TARGET / target
    path.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(source, path)


def main() -> None:
    for layer in ("colored", "overlay"):
        for kind in KINDS:
            for side in SIDES:
                copy(BLOCKS / f"machines/massstorage/{kind}/{layer}/{side}.png", f"block/machine/mass_storage/{kind}/{layer}/{side}.png")
        copy(BLOCKS / f"machines/massstorage/inserter/{layer}/sides.png", f"block/machine/storage_inserter/{layer}/sides.png")
    for name in [*map(str, range(10)), "percent"]:
        picture = Image.open(ASSETS / f"gregapi/textures/blocks/overlays/characters/{name}.png").convert("RGBA")
        path = TARGET / f"block/mass_storage/digit_{name}.png"
        path.parent.mkdir(parents=True, exist_ok=True)
        picture.crop((0, 0, picture.width // 4, picture.height // 4)).save(path)
    copy(BLOCKS / "iconsets/DUCT_TAPE.png", "block/mass_storage/duct_tape.png")
    for part in ("CAP", "SIDES", "TOP"):
        copy(BLOCKS / f"iconsets/BOTTLECRATE_BOTTLE_{part}.png", f"block/bottle_crate/{part.lower()}.png")
    for book in BOOKS:
        for side in ("BACK", "SIDE"):
            copy(BLOCKS / f"books/{book}_{side}.png", f"block/bookshelf/{book.lower()}_{side.lower()}.png")
    for wood, original in WOODS.items():
        copy(BLOCKS / f"iconsets/PLANKS_{original}.png", f"block/bookshelf/planks/{wood}.png")
    for number, name in TAPES.items():
        copy(ASSETS / f"gregtech/textures/items/gt.multiitem.randomtools/{number}.png", f"item/{name}.png")


if __name__ == "__main__":
    main()
