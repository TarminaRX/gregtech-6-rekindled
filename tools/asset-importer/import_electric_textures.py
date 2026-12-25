#!/usr/bin/env python3
"""Copies the textures of wires, batteries, battery boxes, transformers and everything else that is electric.

Needs the original source in old_ver/upstream and the exported reference/ data.
Run from anywhere: python3 tools/asset-importer/import_electric_textures.py [folder of the original source]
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

FOLDERS = {
    "blocks/machines/dynamos/electric_rotation": "block/machine/dynamo_electric",
    "blocks/machines/motors/rotation_electric": "block/machine/motor_electric",
    "blocks/machines/engines/kinetic_electric": "block/machine/engine_electric",
    "blocks/machines/heaters/heat_electric": "block/machine/heater_electric",
    "blocks/machines/cooler/cryo_electric": "block/machine/cooler_electric",
    "blocks/machines/magnets/magnet_electric": "block/machine/magnet_electric",
    "blocks/machines/lasers/laser_electric": "block/machine/laser_electric",
    "blocks/machines/quantumenergizer/quantum_laser": "block/machine/quantum_energizer",
    "blocks/machines/transformers/transformer_electric": "block/machine/transformer_electric",
    "blocks/machines/energystorages/battery_electric": "block/machine/battery_box",
    "blocks/machines/energystorages/battery_electric_large": "block/machine/battery_box_large",
    "blocks/machines/solarpanels/solarpanel_electric_8eu": "block/machine/solar_panel",
    "blocks/machines/batteries/eu": "block/machine/battery/eu",
    "blocks/machines/batteries/lu": "block/machine/battery/lu",
}
# These pictures are completely transparent, whatever the state.
EMPTY = {
    "motor_electric": ("back", "side"), "heater_electric": ("back", "side"), "laser_electric": ("back", "side"),
    "cooler_electric": ("side",), "magnet_electric": ("side",), "solar_panel": ("bottom",),
    "engine_electric": ("engine", "front", "side"),
}
FILES = {f"blocks/iconsets/INSULATION_{size}": f"block/machine/insulation/{size.lower()}"
         for size in ("FULL", "TINY", "SMALL", "MEDIUM", "LARGE", "HUGE")}
FILES |= {f"gui/chests/{slots}": f"gui/chest/{slots}" for slots in (4, 16)}


def read(name: str):
    return json.loads((PROJECT / "reference" / name).read_text(encoding="utf-8"))


def wire_texture_sets() -> list[str]:
    """The texture sets of all materials that wires are made of."""
    set_of_material = {material["name"]: material["blockTextureSet"] for material in read("materials.json")}
    materials = {re.search(r'gt\.material:"(\w+)"', machine["parameters"])[1]
                 for machine in read("machines.json") if machine["class"].endswith("MultiTileEntityWireElectric")}
    return sorted({set_of_material[material] for material in materials})


def main() -> None:
    for source, target in FOLDERS.items():
        shutil.copytree(SOURCE / source, TARGET / target, dirs_exist_ok=True)
        for overlay in (TARGET / target).glob("overlay*"):
            for name in EMPTY.get(Path(target).name, ()):
                (overlay / f"{name}.png").unlink()
    # The hull of an electric engine is only drawn above the colour, not below it.
    (TARGET / "block/machine/engine_electric/colored/engine_hull.png").unlink()
    for source, target in FILES.items():
        (TARGET / target).parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(SOURCE / f"{source}.png", TARGET / f"{target}.png")
    sets = wire_texture_sets()
    for texture_set in sets:
        target = TARGET / "block/material" / to_snake_case(texture_set) / "wire.png"
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(SOURCE / "blocks/materialicons" / texture_set / "wire.png", target)
    print(f"Copied {len(FOLDERS)} folders, {len(FILES)} textures and those of wires in {len(sets)} texture sets")


if __name__ == "__main__":
    main()
