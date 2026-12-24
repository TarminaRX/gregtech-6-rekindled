#!/usr/bin/env python3
"""Copies the textures of molten and solid metal in crucibles and molds, and the pictures of clay molds.

Needs the original source in old_ver/upstream and the exported reference/ data.
Run from anywhere: python3 tools/asset-importer/import_crucible_textures.py [folder of the original source]
Run it after import_block_textures.py, which empties the folder of the block textures first.
"""
import json
import re
import shutil
import sys
from pathlib import Path

from import_material_textures import PROJECT, to_snake_case

UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures"
ANIMATION = ".mcmeta"
CLAY = "gregtech:gt.multiitem.randomtools"
CLAY_PARTS = {989: "clay_crucible", 990: "clay_basin", 991: "clay_mold", 992: "clay_faucet", 993: "clay_crossing"}


def copy(source: Path, target: Path) -> None:
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(source, target)
    animation = source.with_name(source.name + ANIMATION)
    if animation.exists():
        shutil.copyfile(animation, target.with_name(target.name + ANIMATION))


def read(name: str):
    return json.loads((PROJECT / "reference" / name).read_text(encoding="utf-8"))


def clay_pictures() -> dict[int, str]:
    """The number of every clay part in the original, with its name here."""
    form_of_shape = {shape: mold["form"] for mold in read("molds.json") for shape in mold["shapes"]}
    pictures = dict(CLAY_PARTS)
    for recipe in read("smelting.json"):
        shape = re.search(r"gt\.mold:(\d+)", recipe["output"].get("nbt", ""))
        if recipe["input"]["item"] == CLAY and shape:
            form = form_of_shape.get(int(shape[1]), "nugget")
            pictures[recipe["input"]["meta"]] = f"clay_mold/{to_snake_case(form)}"
    return pictures


def main() -> None:
    sets = sorted({material["blockTextureSet"] for material in read("materials.json")})
    for texture_set in sets:
        for original, name in (("molten", "molten"), ("blockSolid", "block_solid")):
            copy(SOURCE / f"blocks/materialicons/{texture_set}/{original}.png",
                 TARGET / f"block/material/{to_snake_case(texture_set)}/{name}.png")
    # What a crucible looks like inside while nothing in it is molten.
    copy(SOURCE / "blocks/materialicons/NONE/blockRaw.png", TARGET / "block/machine/crucible/solid.png")
    pictures = clay_pictures()
    for number, name in pictures.items():
        copy(SOURCE / f"items/gt.multiitem.randomtools/{number}.png", TARGET / f"item/{name}.png")
    print(f"Copied the textures of {len(sets)} texture sets and {len(pictures)} clay parts")


if __name__ == "__main__":
    main()
