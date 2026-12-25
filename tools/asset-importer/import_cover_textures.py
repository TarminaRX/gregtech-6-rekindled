#!/usr/bin/env python3
"""Copies the pictures of covers on blocks, and those of the material blocks that plates look like.

Needs the original source in old_ver/upstream.
Run from anywhere, after import_block_textures.py: python3 tools/asset-importer/import_cover_textures.py [folder of the original source]
"""
import re
import shutil
import sys
from pathlib import Path

from import_block_textures import ANIMATION, TARGET as MATERIAL_TARGET
from import_material_textures import OVERLAY, PROJECT, to_snake_case

UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures/blocks"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures/block/cover"
PLATES = PROJECT / "src/main/java/gregtech/cover/Plates.java"

# The folders of covers that the port has.
COVERS = ["autoredstoneswitch", "autoswitch", "autotimerswitch", "blank", "buttonselector", "conveyor", "coverswitch", "crafting",
          "detectorrunningactively", "detectorrunningpassively", "detectorrunningpossible", "detectorrunningsuccessfully", "drain",
          "energydisplay", "energyredstone", "filterfluid", "filteritem", "manualselector", "pressurevalve", "progressredstone", "pump",
          "redstoneconductor", "redstoneemitter", "redstonerepeater", "redstoneselector", "redstoneswitch", "redstonetorch",
          "retrieveritem", "robotarm", "selectortag", "shutter", "statusdisplay", "vent", "warning"]


def copy(source: Path, target: Path) -> None:
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(source, target)
    animation = source.with_name(source.name + ANIMATION)
    if animation.exists():
        shutil.copyfile(animation, target.with_name(target.name + ANIMATION))


def main() -> None:
    covers = SOURCE / "machines/covers"
    pictures = [covers / "base.png", covers / "canvas.png"] + [picture for cover in COVERS for picture in sorted((covers / cover).rglob("*.png"))]
    for picture in pictures:
        copy(picture, TARGET / str(picture.relative_to(covers)).lower())

    designs = re.search(r"DESIGNS = Map.of\((.*?)\);", PLATES.read_text(encoding="utf-8"), re.DOTALL).group(1)
    forms = {form for blocks in re.findall(r"List.of\((.*?)\)", designs) for form in re.findall(r'"(\w+)"', blocks)}
    copied = 0
    for texture in sorted((SOURCE / "materialicons").glob("*/*.png")):
        form = texture.stem.removesuffix(OVERLAY)
        if form not in forms:
            continue
        suffix = "_overlay" if texture.stem.endswith(OVERLAY) else ""
        copy(texture, MATERIAL_TARGET / to_snake_case(texture.parent.name) / f"{to_snake_case(form)}{suffix}.png")
        copied += 1
    print(f"Copied {len(pictures)} pictures of covers and {copied} of plates")


if __name__ == "__main__":
    main()
