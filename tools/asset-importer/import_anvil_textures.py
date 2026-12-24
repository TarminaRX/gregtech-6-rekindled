#!/usr/bin/env python3
"""Copies the block textures that anvils use, under lowercase names.

Needs the original source in old_ver/upstream and the exported reference/ data.
Run from anywhere: python3 tools/asset-importer/import_anvil_textures.py [folder of the original source]
"""
import json
import re
import shutil
import sys
from pathlib import Path

PROJECT = Path(__file__).resolve().parents[2]
UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures/blocks/materialicons"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures/block/material"


def main() -> None:
    materials = json.loads((PROJECT / "reference/materials.json").read_text(encoding="utf-8"))
    machines = json.loads((PROJECT / "reference/machines.json").read_text(encoding="utf-8"))
    texture_sets = {material["name"]: material["blockTextureSet"] for material in materials}
    anvils = [machine for machine in machines if machine["class"].endswith("MultiTileEntityAnvil")]
    names = {re.search(r'gt\.material:"([^"]+)"', anvil["parameters"])[1] for anvil in anvils}

    # Their overlays are fully transparent, so they are left out.
    for texture_set in sorted({texture_sets[name] for name in names}):
        target = TARGET / texture_set.lower() / "block_solid.png"
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(SOURCE / texture_set / "blockSolid.png", target)
        print(target.relative_to(PROJECT))


if __name__ == "__main__":
    main()
