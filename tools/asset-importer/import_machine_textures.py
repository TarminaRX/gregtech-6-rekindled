#!/usr/bin/env python3
"""Copies the machine and screen textures of the original mod into this project, under new names.

Needs the original source in old_ver/upstream and the exported reference/ data.
Run from anywhere: python3 tools/asset-importer/import_machine_textures.py [folder of the original source]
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
    "blocks/machines/generators/burning_brick": "block/machine/burning_brick",
    "blocks/machines/generators/burning_solid": "block/machine/burning_solid",
    # Their overlays are left out, because those are completely transparent.
    "blocks/machines/tools/mortar/colored": "block/machine/mortar",
    "blocks/machines/tools/mixing_bowl/colored": "block/machine/mixing_bowl",
    "blocks/machines/tanks/drum": "block/machine/drum",
    "blocks/machines/tanks/barrel": "block/machine/barrel",
    "blocks/machines/tanks/plasticcan": "block/machine/plastic_canister",
    "blocks/machines/tanks/measuring_pot": "block/machine/measuring_pot",
    "blocks/machines/tools/tap": "block/machine/tap",
    "blocks/machines/tools/funnel": "block/machine/funnel",
}
# The names after "gt.texture" in reference/machines.json. Their screens come along.
BASIC_MACHINES = ["oven", "crusher", "sifter", "squeezer", "compressor", "press", "roaster", "distillery", "extruder", "smelter", "crystallisationcrucible", "dryer", "laminator",
                  "catalyticcracker", "steamcracker", "fermenter", "melter",
                  "lathe", "buzzsaw", "rollingmill", "rollbender", "rollformer", "clustermill", "wiremill", "sander",
                  "shredder", "centrifuge", "mixer", "burnmixer", "debarker", "sluice", "loom",
                  "polarizer", "magneticseparator", "bath", "coagulator", "autoclave", "generifier",
                  "laserengraver", "laserwelder", "canner", "injector", "electrolyzer",
                  "electricmixer", "electricloom", "electricsifter", "boxinator", "unboxinator", "autocrafter", "slicer", "lightning", "freezer",
                  "cryomixer", "nanofab", "massfab", "replicator", "scannermolecular", "printer", "scannervisuals", "plantalyzer", "bumblelyzer"]


def screens_of_basic_machines() -> set[str]:
    """A machine names its own screen, or else has that of its recipe map."""
    def read(file: str):
        return json.loads((PROJECT / "reference" / file).read_text(encoding="utf-8"))

    def parameter(machine: dict, name: str) -> str | None:
        found = re.search(name.replace(".", r"\.") + r':"([^"]*)"', machine["parameters"])
        return found and found[1]

    of_map = {settings["name"]: settings["gui"] for settings in read("recipe-maps.json")}
    machines = [machine for machine in read("machines.json")
                if "MultiTileEntityBasicMachine" in machine["class"] and parameter(machine, "gt.texture") in BASIC_MACHINES]
    screens = {parameter(machine, "gt.gui") or of_map[parameter(machine, "gt.recipemap")] for machine in machines}
    return {Path(screen).stem for screen in screens}


def main() -> None:
    for source, target in FOLDERS.items():
        shutil.copytree(SOURCE / source, TARGET / target, dirs_exist_ok=True)
    for name in BASIC_MACHINES:
        shutil.copytree(SOURCE / "blocks/machines/basicmachines" / name, TARGET / "block/machine" / name, dirs_exist_ok=True)
    screens = screens_of_basic_machines()
    for screen in screens:
        target = TARGET / "gui/machine" / f"{to_snake_case(screen)}.png"
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(SOURCE / "gui/machines" / f"{screen}.png", target)
    print(f"Copied {len(FOLDERS) + len(BASIC_MACHINES)} machines and {len(screens)} screens")


if __name__ == "__main__":
    main()
