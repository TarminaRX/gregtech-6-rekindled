#!/usr/bin/env python3
"""Copies the textures of flux machines, laser absorbers, crystal chargers, ZPMs, power cells and long distance transformers.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_power_textures.py [folder of the original source]
"""
import shutil
import sys
from pathlib import Path

PROJECT = Path(__file__).resolve().parents[2]
UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures"

FOLDERS = {
    "dynamos/flux_rotation": "flux_dynamo",
    "motors/rotation_flux": "flux_motor",
    "engines/kinetic_flux": "flux_engine",
    "heaters/heat_flux": "flux_heater",
    "cooler/cryo_flux": "flux_cooler",
    "magnets/magnet_flux": "flux_magnet",
    "lasers/laser_flux": "flux_laser",
    "laserabsorbers/electric_laser": "laser_absorber",
    "energystorages/crystal_laser": "crystal_charger",
    "energystorages/crystal_laser_large": "large_crystal_charger",
    "energystorages/zpm_quantum": "zpm_decharger/quantum",
    "energystorages/zpm_electricity": "zpm_decharger/electric",
    "transformers/longdistancetransformer_electric": "long_distance_transformer",
}
# These pictures are completely transparent, whatever the state.
EMPTY = {
    "flux_engine": ("engine", "front", "side"),
    "zpm_decharger/quantum": ("side",),
    "zpm_decharger/electric": ("side",),
}
VOLTAGES = ("EV", "IV", "LuV", "ZPM", "UV")
FILES = {
    "ZPM_TOP": "zpm/top", "ZPM_SIDES": "zpm/sides", "ZPM_BOTTOM": "zpm/bottom",
    "ANEUTRONIC_FUSION_TOP": "aneutronic_fusion_cell/top", "ANEUTRONIC_FUSION_SIDES": "aneutronic_fusion_cell/sides",
    "ANEUTRONIC_FUSION_BOTTOM": "aneutronic_fusion_cell/bottom",
    "POWERCELL_TOP": "power_cell/top", "POWERCELL_SIDES": "power_cell/sides",
    "POWERCELL_TOP_OVERLAY": "power_cell/top_overlay", "POWERCELL_SIDES_OVERLAY": "power_cell/sides_overlay",
} | {f"LONG_DIST_WIRE_{voltage}": f"long_distance_wire/{voltage.lower()}" for voltage in VOLTAGES}


def copy(source: Path, target: Path) -> None:
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(source, target)


def main() -> None:
    machines = TARGET / "block/machine"
    for source, target in FOLDERS.items():
        shutil.copytree(SOURCE / "blocks/machines" / source, machines / target, dirs_exist_ok=True)
        for overlay in (machines / target).glob("overlay*"):
            for name in EMPTY.get(target, ()):
                (overlay / f"{name}.png").unlink()
    # The hull of an engine is only drawn above the colour, not below it.
    (machines / "flux_engine/colored/engine_hull.png").unlink()
    for source, target in FILES.items():
        copy(SOURCE / f"blocks/iconsets/{source}.png", machines / f"{target}.png")
    copy(SOURCE / "gui/chests/1.png", TARGET / "gui/chest/1.png")
    print(f"Copied {len(FOLDERS)} folders and {len(FILES) + 1} textures")


if __name__ == "__main__":
    main()
