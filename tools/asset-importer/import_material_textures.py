#!/usr/bin/env python3
"""Copies the material item textures of the original mod into this project, under lowercase names.

Needs the original source in old_ver/upstream and the exported reference/prefixes.json.
Run from anywhere: python3 tools/asset-importer/import_material_textures.py
"""
import json
import re
import shutil
from pathlib import Path

PROJECT = Path(__file__).resolve().parents[2]
SOURCE = PROJECT / "old_ver/upstream/src/main/resources/assets/gregtech/textures/items/materialicons"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures/item/material"

OVERLAY = "_OVERLAY"
WORD_START = re.compile(r"(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])")


def to_snake_case(name: str) -> str:
    """Must follow the same rules as gregtech.material.ResourceNames."""
    return WORD_START.sub("_", name).lower()


def main() -> None:
    forms = json.loads((PROJECT / "reference/prefixes.json").read_text(encoding="utf-8"))
    needed = {form["textureSet"] for form in forms if form["hasItem"]}

    if TARGET.exists():
        shutil.rmtree(TARGET)
    copied = 0
    for texture in sorted(SOURCE.glob("*/*.png")):
        form = texture.stem.removesuffix(OVERLAY)
        if form not in needed:
            continue
        suffix = "_overlay" if texture.stem.endswith(OVERLAY) else ""
        target = TARGET / to_snake_case(texture.parent.name) / f"{to_snake_case(form)}{suffix}.png"
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(texture, target)
        copied += 1
    print(f"Copied {copied} textures to {TARGET.relative_to(PROJECT)}")


if __name__ == "__main__":
    main()
