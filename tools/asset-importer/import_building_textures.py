#!/usr/bin/env python3
"""Copies the textures of concrete, asphalt, construction foam, glass, paths, rails, scaffolds, ropes and foam cans of the
original mod into this project, under lowercase names.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_building_textures.py [folder of the original source]
"""
import shutil
import sys
from pathlib import Path

PROJECT = Path(__file__).resolve().parents[2]
UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
SOURCE = UPSTREAM / "src/main/resources/assets/gregtech/textures"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures"

# By the paths in BuildingKind.java. Glowing glass looks like the other one.
ICONS = {
    "CONCRETE": "building/concrete", "CONCRETE_REINFORCED": "building/reinforced_concrete", "ASPHALT": "building/asphalt",
    "CFOAM_HARDENED": "building/construction_foam", "CFOAM_FRESH": "building/fresh_construction_foam",
    "CFOAM_HARDENED_OWNED": "building/owned_construction_foam", "CFOAM_FRESH_OWNED": "building/fresh_owned_construction_foam",
    "GLASS_CLEAR": "building/glass", "PATH_TOP": "path/top", "PATH_SIDE": "path/side", "PATH_SLAB": "path/half_side",
    "PLATE": "scaffold/plate", "HATCH": "scaffold/hatch",
    "RAIL_ROAD_STRIPE": "track/road_stripe", "RAIL_ROAD_REFLECTOR": "track/road_reflector",
}
# By the names in GTBuildingBlocks.java.
TRACK_MATERIALS = (
    "aluminium", "bronze", "magnalium", "steel", "stainless_steel", "tungsten", "titanium", "tungsten_steel",
    "tungsten_carbide", "adamantium",
)
TRACKS = {
    "RAIL_STRAIGHT": "straight", "RAIL_TURNED": "turned", "RAIL_BOOSTER": "booster", "RAIL_BOOSTER_ACTIVE": "booster_powered",
    "RAIL_DETECTOR": "detector", "RAIL_DETECTOR_ACTIVE": "detector_powered",
}
COLORS = (
    "black", "red", "green", "brown", "blue", "purple", "cyan", "light_gray", "gray", "pink", "lime", "yellow",
    "light_blue", "magenta", "orange", "white",
)
CANS = {999: "empty", 1196: "foam_remover", 1197: "foam_remover_used", 1198: "foam_hardener", 1199: "foam_hardener_used"}


def copy(source: Path, target: Path) -> None:
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(source, target)
    print(target.relative_to(PROJECT))


def main() -> None:
    icons = SOURCE / "blocks/iconsets"
    for original, name in ICONS.items():
        copy(icons / f"{original}.png", TARGET / f"block/{name}.png")
    for material in TRACK_MATERIALS:
        for prefix, look in TRACKS.items():
            copy(icons / f"{prefix}_{material.replace('_', '').upper()}.png", TARGET / f"block/track/{look}/{material}.png")
    # There is an overlay as well, but it is empty.
    copy(SOURCE / "blocks/machines/tools/rope/colored.png", TARGET / "block/rope/colored.png")
    cans = dict(CANS)
    for first, kind in ((1100, "construction_foam"), (1132, "owned_construction_foam")):
        for number, color in enumerate(COLORS):
            cans[first + 2 * number] = f"{kind}/{color}"
            cans[first + 2 * number + 1] = f"{kind}/{color}_used"
    for number, name in cans.items():
        copy(SOURCE / f"items/gt.multiitem.randomtools/{number}.png", TARGET / f"item/spray_can/{name}.png")


if __name__ == "__main__":
    main()
