#!/usr/bin/env python3
"""Copies the textures of hoppers, pumps, long distance pipelines and the rings of restrictive pipes, and the screens of hoppers.

The other textures of item pipes are those of fluid pipes, see import_pipe_textures.py.

Needs the original source in old_ver/upstream and the exported reference/ data.
Run from anywhere: python3 tools/asset-importer/import_transport_textures.py [folder of the original source]
"""
import json
import re
import shutil
import sys
from pathlib import Path

PROJECT = Path(__file__).resolve().parents[2]
UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures"

FOLDERS = {
    "blocks/machines/automation/hopper": "block/machine/hopper",
    "blocks/machines/automation/queuehopper": "block/machine/queue_hopper",
    "blocks/machines/pump/rotation": "block/machine/pump",
    "blocks/machines/pipelines/item": "block/machine/pipeline_item",
    "blocks/machines/pipelines/fluid": "block/machine/pipeline_fluid",
}
FILES = {
    "blocks/iconsets/PIPE_RESTRICTOR": "block/machine/pipe/restrictor",
    "blocks/iconsets/LONG_DIST_PIPE_ITEM": "block/machine/pipe/long_distance_item",
    "blocks/iconsets/LONG_DIST_PIPE_FLUID": "block/machine/pipe/long_distance_fluid",
}


def hopper_sizes() -> list[str]:
    machines = json.loads((PROJECT / "reference/machines.json").read_text(encoding="utf-8"))
    return sorted({re.search(r"gt\.invsize:(\d+)", machine["parameters"])[1]
                   for machine in machines if machine["class"].endswith("Hopper")}, key=int)


def main() -> None:
    for source, target in FOLDERS.items():
        shutil.copytree(SOURCE / source, TARGET / target, dirs_exist_ok=True)
    # The overlays of hoppers are completely transparent.
    for hopper in ("hopper", "queue_hopper"):
        shutil.rmtree(TARGET / "block/machine" / hopper / "overlay")
    files = FILES | {f"gui/chests/{slots}": f"gui/chest/{slots}" for slots in hopper_sizes()}
    for source, target in files.items():
        (TARGET / target).parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(SOURCE / f"{source}.png", TARGET / f"{target}.png")
    print(f"Copied {len(FOLDERS)} folders and {len(files)} textures")


if __name__ == "__main__":
    main()
