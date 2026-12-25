#!/usr/bin/env python3
"""Copies the textures of storage blocks and crates of the original mod into this project, under new names.

Nearly all of the original's 41 texture sets have the same picture for these blocks, so each picture is copied only once.
gregtech.resource.StorageBlockAssets knows which texture sets use which. This stops if a picture is not where it says.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_storage_textures.py [folder of the original source]
"""
import shutil
import sys
from pathlib import Path

from import_material_textures import PROJECT, to_snake_case

UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures/blocks"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures/block/storage"

# Which texture sets have a picture of their own, by form. All others look like METALLIC.
SPECIAL = {
    "blockRaw": {"gem": "CUBE CUBE_SHINY DIAMOND EMERALD GEM_HORIZONTAL GEM_VERTICAL HEX LAPIS OPAL REDSTONE RUBY SHARDS",
                 "dull": "DULL", "shiny": "FIERY GLASS LIGNITE PRISMARINE QUARTZ SHINY"},
    "blockGem": {"rough": "BRICK REDSTONE ROUGH STONE", "fine": "FINE FLINT LAPIS PAPER QUARTZ WOOD",
                 "powder": "FOOD LIGNITE POWDER", "hex": "HEX"},
    "blockDust": {"rough": "BRICK FLINT LAPIS LIGNITE QUARTZ REDSTONE ROUGH STONE"},
    "blockIngot": {},
    "blockPlate": {"wood": "LEAF WOOD"},
    "blockPlateGem": {"wood": "LEAF WOOD"},
    "crateGtRaw": {}, "crateGtGem": {}, "crateGtDust": {}, "crateGtIngot": {}, "crateGtPlate": {}, "crateGtPlateGem": {},
}
# The overlays of all others are completely transparent.
WITH_OVERLAY = {("blockRaw", "gem"), ("crateGtRaw", "metallic")}


def main() -> None:
    if TARGET.exists():
        shutil.rmtree(TARGET)
    TARGET.mkdir(parents=True)
    shutil.copyfile(SOURCE / "iconsets/CRATE.png", TARGET / "crate.png")
    copied = 1
    for form, special in SPECIAL.items():
        picture_of = {texture_set: picture for picture, sets in special.items() for texture_set in sets.split()}
        for suffix in ("", "_OVERLAY"):
            contents: dict[str, bytes] = {}
            for texture in sorted(SOURCE.glob(f"materialicons/*/{form}{suffix}.png")):
                picture = picture_of.get(texture.parent.name, "metallic")
                if suffix and (form, picture) not in WITH_OVERLAY:
                    continue
                if contents.setdefault(picture, texture.read_bytes()) != texture.read_bytes():
                    sys.exit(f"{texture} differs from the others called {picture}")
            for picture, content in contents.items():
                target = TARGET / to_snake_case(form) / f"{picture}{suffix.lower()}.png"
                target.parent.mkdir(exist_ok=True)
                target.write_bytes(content)
                copied += 1
    print(f"Copied {copied} textures to {TARGET.relative_to(PROJECT)}")


if __name__ == "__main__":
    main()
