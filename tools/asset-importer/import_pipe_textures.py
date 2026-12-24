#!/usr/bin/env python3
"""Copies the textures of pipes: their side, and the open end of every size.

The original has a second, uncoloured layer for each of them. All of those are empty, so they are left out.

Needs the original source in old_ver/upstream and the exported reference/ data.
Run from anywhere: python3 tools/asset-importer/import_pipe_textures.py [folder of the original source]
Run it after import_block_textures.py, which empties the folder of the block textures first.
"""
import json
import re
import shutil
import sys
from pathlib import Path

from import_material_textures import PROJECT, to_snake_case

UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures/blocks/materialicons"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures/block/material"
PIPES = "MultiTileEntityPipeFluid"
TEXTURES = ["pipeSide", "pipeTiny", "pipeSmall", "pipeMedium", "pipeLarge", "pipeHuge", "pipeQuadruple", "pipeNonuple"]


def read(name: str):
    return json.loads((PROJECT / "reference" / name).read_text(encoding="utf-8"))


def texture_sets() -> list[str]:
    """The texture sets of all materials that pipes are made of."""
    set_of_material = {material["name"]: material["blockTextureSet"] for material in read("materials.json")}
    materials = {re.search(r'gt\.material:"(\w+)"', machine["parameters"])[1]
                 for machine in read("machines.json") if machine["class"].endswith(PIPES)}
    return sorted({set_of_material[material] for material in materials})


def main() -> None:
    sets = texture_sets()
    for texture_set in sets:
        for texture in TEXTURES:
            target = TARGET / to_snake_case(texture_set) / f"{to_snake_case(texture)}.png"
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(SOURCE / texture_set / f"{texture}.png", target)
    print(f"Copied {len(TEXTURES)} textures of {len(sets)} texture sets")


if __name__ == "__main__":
    main()
