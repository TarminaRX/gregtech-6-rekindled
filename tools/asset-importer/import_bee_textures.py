#!/usr/bin/env python3
"""Copies the textures of bumblebees, combs, hives and bumbliaries of the original mod into this project, under the names of the port.

Needs the original source in old_ver/upstream. The names of the bees come from BeeKind.java.
Run from anywhere: python3 tools/asset-importer/import_bee_textures.py [folder of the original source]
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
BEES = PROJECT / "src/main/java/gregtech/bee"

FOLDERS = {
    "blocks/nature/bumblehive": "block/machine/bumblehive",
    "blocks/machines/tools/bumbliary": "block/machine/bumbliary",
    "blocks/machines/tools/bumbliary_adv": "block/machine/advanced_bumbliary",
}
SCREENS = {"Bumbliary": "bumbliary", "BumbliaryAdvanced": "advanced_bumbliary"}
# These pictures are completely transparent.
EMPTY = {"bumblehive": ("bottom", "side", "top"), "bumbliary": ("bottom", "side")}
OVERLAYS = ("princess", "queen", "dead", "scanned")


def copy(source: str, target: str) -> None:
    """Also takes what says how a picture moves. The game reads its size today, and the original has wrong numbers there."""
    (TARGET / target).parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(SOURCE / f"{source}.png", TARGET / f"{target}.png")
    if (SOURCE / f"{source}.png.mcmeta").exists():
        animation = json.loads((SOURCE / f"{source}.png.mcmeta").read_text())
        for size in ("width", "height"):
            animation["animation"].pop(size, None)
        (TARGET / f"{target}.png.mcmeta").write_text(json.dumps(animation, separators=(",", ":")) + "\n")


def path_of(name: str) -> str:
    """Like BeeKind.path()."""
    return re.sub("_$", "", re.sub("[^a-z0-9]+", "_", name.lower().replace(" bumblebee", "")))


def main() -> None:
    for number, name in re.findall(r'add\((\d+), "([^"]*)"', (BEES / "BeeKind.java").read_text()):
        copy(f"items/gt.multiitem.bumblebee/{number}", f"item/bumblebee/{path_of(name)}")
    for overlay in OVERLAYS:
        copy(f"items/gt.multiitem.bumblebee/overlay_{overlay}", f"item/bumblebee/overlay/{overlay}")
    for name, number in re.findall(r"^    ([A-Z]+)\((\d+), ", (BEES / "Comb.java").read_text(), re.M):
        copy(f"items/gt.multiitem.food/{number}", f"item/comb/{name.lower()}")
    for source, target in FOLDERS.items():
        for layer in ("colored", "overlay"):
            for texture in (SOURCE / source / layer).glob("*.png"):
                copy(f"{source}/{layer}/{texture.stem}", f"{target}/{layer}/{texture.stem.replace('sides', 'side')}")
    for block, names in EMPTY.items():
        for name in names:
            (TARGET / "block/machine" / block / "overlay" / f"{name}.png").unlink()
    for source, target in SCREENS.items():
        copy(f"gui/machines/{source}", f"gui/machine/{target}")


if __name__ == "__main__":
    main()
