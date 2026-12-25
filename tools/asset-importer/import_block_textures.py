#!/usr/bin/env python3
"""Copies the material block textures of the original mod into this project, under lowercase names.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_block_textures.py
It empties its target folder first, so run import_anvil_textures.py, import_crucible_textures.py
and import_pipe_textures.py afterwards.
"""
import shutil

from import_material_textures import OVERLAY, PROJECT, to_snake_case

SOURCE = PROJECT / "old_ver/upstream/src/main/resources/assets/gregtech/textures/blocks/materialicons"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures/block/material"

# Only the textures of blocks that the port already has. "oreDust" is the ore in sand and gravel.
NEEDED = {"ore", "oreDust", "oreSmall", "oreBedrock", "casingMachine", "casingMachineDouble", "casingMachineQuadruple", "casingMachineDense"}
ANIMATION = ".mcmeta"


def main() -> None:
    if TARGET.exists():
        shutil.rmtree(TARGET)
    copied = 0
    for texture in sorted(SOURCE.glob("*/*.png")):
        form = texture.stem.removesuffix(OVERLAY)
        if form not in NEEDED:
            continue
        suffix = "_overlay" if texture.stem.endswith(OVERLAY) else ""
        target = TARGET / to_snake_case(texture.parent.name) / f"{to_snake_case(form)}{suffix}.png"
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(texture, target)
        animation = texture.with_name(texture.name + ANIMATION)
        if animation.exists():
            shutil.copyfile(animation, target.with_name(target.name + ANIMATION))
        copied += 1
    print(f"Copied {copied} textures to {TARGET.relative_to(PROJECT)}")


if __name__ == "__main__":
    main()
