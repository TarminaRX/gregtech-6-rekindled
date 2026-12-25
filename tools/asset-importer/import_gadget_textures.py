#!/usr/bin/env python3
"""Copies the pictures of lighters, compasses, bags and other small things, under the names that GTGadgets gives them.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_gadget_textures.py [folder of the original source]
"""
import re
import shutil
import sys
from pathlib import Path

from import_material_textures import PROJECT

UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures/items"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures/item"
REGISTRY = PROJECT / "src/main/java/gregtech/registry/GTGadgets.java"
SMALL_THINGS = "gt.multiitem.randomtools"
TECHNOLOGICAL = "gt.multiitem.technological"
TOOLS = ["wrench", "screwdriver", "saw", "hammer", "cutter", "chisel", "rubber_hammer", "blade", "drill", "file"]
COMPASSES = ["north", "face", "spawn", "center", "death"]
CHIPS = ["redstone", "iron", "gold", "diamond", "ender", "quartz", "comparator", "emerald"]
# From the top counterclockwise.
NEEDLES = ["N", "NNE", "NE", "NEE", "E", "SEE", "SE", "SSE", "S", "SSW", "SW", "SWW", "W", "NWW", "NW", "NNW"]


def main() -> None:
    code = REGISTRY.read_text(encoding="utf-8")
    pictures = {path: f"{SMALL_THINGS}/{int(number.replace('_', ''))}"
                for number, path in re.findall(r'(?:plain|add|hidden|lighter)\(([\d_]+), "([^"]+)"', code) if not path.endswith("page_")}
    pictures |= {f"magic_research_paper/page_{page}": f"{SMALL_THINGS}/{7990 + page}" for page in range(1, 9)}
    pictures |= {f"robot_tip/{tool}": f"{SMALL_THINGS}/{8000 + number}" for number, tool in enumerate(TOOLS)}
    pictures |= {f"tool_token/{tool}": f"{SMALL_THINGS}/{8500 + number}" for number, tool in enumerate(TOOLS)}
    pictures |= {f"compass/{compass}": f"{SMALL_THINGS}/{11000 + number}" for number, compass in enumerate(COMPASSES)}
    pictures |= {f"compass/needle_{number}": f"iconsets/COMPASS_{name}" for number, name in enumerate(NEEDLES)}
    pictures |= {f"circuit_board/bc_{chip}": f"{TECHNOLOGICAL}/{30280 + number}" for number, chip in enumerate(CHIPS)}
    pictures |= {f"circuit/bc_{chip}": f"{TECHNOLOGICAL}/{30380 + number}" for number, chip in enumerate(CHIPS)}
    for path, picture in pictures.items():
        target = TARGET / f"{path}.png"
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(SOURCE / f"{picture}.png", target)
        if (animation := SOURCE / f"{picture}.png.mcmeta").exists():
            shutil.copyfile(animation, target.with_name(target.name + ".mcmeta"))
    print(f"Copied {len(pictures)} pictures")


if __name__ == "__main__":
    main()
