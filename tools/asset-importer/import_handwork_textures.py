#!/usr/bin/env python3
"""Copies the textures of juicers, bowls, bathing pots, grindstones, sifting tables, dust funnels and the mold for coins of
the original mod into this project, under new names.

Needs the original source in old_ver/upstream, or in the folder given as the only argument.
Run from anywhere: python3 tools/asset-importer/import_handwork_textures.py
"""
import shutil
import sys
from pathlib import Path

PROJECT = Path(__file__).resolve().parents[2]
UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures"

# All others are completely transparent.
COLORED = {
    "juicer": ["bottom", "insides", "middleside", "middletop", "sides", "top"],
    "mixing_bowl": ["bottom", "insides", "sides", "top"],
    "bathing_pot": ["bottom", "insides", "sides", "top"],
    "bathing_pot_wood": ["bottom", "insides", "sides", "top"],
    "grindstone": ["axle", "bottom", "legs"],
    "sifting_table": ["border", "grid", "legs", "plate"],
    "dust_funnel": ["bottom", "hole", "sides", "top"],
    "mold_coinage": ["bottom", "hole", "side", "top"],
}
OVERLAY = {
    "mixing_bowl": ["bottom", "insides", "sides", "top", "tablebottom", "tableside"],
    "bathing_pot": ["tablebottom", "tableside"],
    "bathing_pot_wood": ["sides", "tablebottom", "tableside"],
    "grindstone": ["stone"],
    "sifting_table": ["grid"],
}


def main() -> None:
    count = 0
    for layer, folders in {"colored": COLORED, "overlay": OVERLAY}.items():
        for folder, names in folders.items():
            target = TARGET / "block/machine/handwork" / folder / layer
            target.mkdir(parents=True, exist_ok=True)
            for name in names:
                shutil.copyfile(SOURCE / "blocks/machines/tools" / folder / layer / f"{name}.png", target / f"{name}.png")
                count += 1
    shutil.copyfile(SOURCE / "items/gt.multiitem.randomtools/994.png", TARGET / "item/clay_juicer.png")
    print(f"Copied {count + 1} textures")


if __name__ == "__main__":
    main()
