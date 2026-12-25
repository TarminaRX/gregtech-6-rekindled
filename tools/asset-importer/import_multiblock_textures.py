#!/usr/bin/env python3
"""Copies the pictures of large machines and their parts, their screens, and what their tooltips say about building them.

Needs the original source in old_ver/upstream and the exported reference/ data. It covers every main block there is, so a
new one needs no change here.
Run from anywhere: python3 tools/asset-importer/import_multiblock_textures.py [folder of the original source]
"""
import json
import re
import shutil
import sys
from pathlib import Path

from import_material_textures import PROJECT, to_snake_case

UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures"
JAVA = UPSTREAM / "src/main/java/gregtech/tileentity/multiblocks"
RESOURCES = PROJECT / "src/main/resources"
TARGET = RESOURCES / "assets/gregtech/textures"
MACHINES = SOURCE / "blocks/machines"


def read(name: str):
    return json.loads((PROJECT / "reference" / name).read_text(encoding="utf-8"))


def parameter(machine: dict, name: str) -> str | None:
    found = re.search(re.escape(name) + r':"([^"]*)"', machine["parameters"])
    return found and found[1]


def copy(source: Path, target: Path) -> None:
    shutil.copytree(source, target, dirs_exist_ok=True)


def main() -> None:
    machines = [machine for machine in read("machines.json") if ".multiblocks." in machine["class"]]
    parts = [machine for machine in machines if machine["class"].endswith("MultiTileEntityMultiBlockPart")]
    mains = [machine for machine in machines if machine not in parts]

    for texture in {parameter(part, "gt.texture") for part in parts}:
        # Next to the designs there are also drafts of the artist.
        for design in (MACHINES / "multiblockparts" / texture).iterdir():
            if design.is_dir():
                copy(design, TARGET / "block/machine/multiblock_part" / texture / design.name)

    textures = {parameter(machine, "gt.texture") for machine in mains}
    for texture in sorted(textures):
        folder = next((MACHINES / kind / texture for kind in ("basicmachines", "multiblockmains")
                       if (MACHINES / kind / texture).is_dir()), None)
        if folder:
            copy(folder, TARGET / "block/machine/multiblock" / texture)
        else:
            print(f"The original has no pictures for {texture}")

    # What turns inside the turbines.
    for file in (MACHINES / "multiblockmains").glob("*.png*"):
        shutil.copyfile(file, TARGET / "block/machine/multiblock" / file.name)

    maps = {settings["name"]: settings["gui"] for settings in read("recipe-maps.json")}
    screens = {parameter(machine, "gt.gui") or maps[parameter(machine, "gt.recipemap")]
               for machine in mains if parameter(machine, "gt.recipemap")}
    for screen in {Path(screen).stem for screen in screens}:
        shutil.copyfile(SOURCE / "gui/machines" / f"{screen}.png", TARGET / "gui/machine" / f"{to_snake_case(screen)}.png")

    # By the class of the main block. A line that ends with a space goes on with the name of a wall.
    tooltips = {}
    for file in sorted(JAVA.glob("*.java")):
        lines = re.findall(r'LH\.add\("gt\.tooltip\.multiblock\.[\w.]+\.(\d+)"\s*,\s*"((?:[^"\\]|\\.)*)"\)', file.read_text(encoding="utf-8"))
        if lines:
            tooltips[file.stem] = [json.loads(f'"{text}"') for _, text in sorted(lines, key=lambda line: int(line[0]))]
    target = RESOURCES / "gregtech/multiblock_tooltips.json"
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(json.dumps(tooltips, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"Copied {len(parts)} parts, {len(textures)} main blocks, {len(screens)} screens and {len(tooltips)} tooltips")


if __name__ == "__main__":
    main()
