#!/usr/bin/env python3
"""Copies the textures of the fluids in reference/fluids.json.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_fluid_textures.py
Run it after import_block_textures.py, which empties the folder of the block textures first.
"""
import json
import shutil

from import_material_textures import PROJECT, to_snake_case

SOURCE = PROJECT / "old_ver/upstream/src/main/resources/assets/gregtech/textures/blocks"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures/block"
ANIMATION = ".mcmeta"


def target_of(texture: str) -> str:
    """The same rule as FluidAssets.textureOf."""
    parts = texture.split("/")
    if parts[0] == "fluids":
        return "fluid/" + "/".join(parts[1:]).replace(" ", "_")
    return f"material/{to_snake_case(parts[1])}/{parts[2]}"


def main() -> None:
    fluids = json.loads((PROJECT / "reference/fluids.json").read_text(encoding="utf-8"))
    textures = sorted({fluid["texture"].split(":")[1] for fluid in fluids if "texture" in fluid})
    for texture in textures:
        target = TARGET / f"{target_of(texture)}.png"
        target.parent.mkdir(parents=True, exist_ok=True)
        for ending in ("", ANIMATION):
            source = SOURCE / f"{texture}.png{ending}"
            if source.exists() or not ending:
                shutil.copyfile(source, target.with_name(target.name + ending))
    print(f"Copied {len(textures)} textures")


if __name__ == "__main__":
    main()
