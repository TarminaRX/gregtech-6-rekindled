#!/usr/bin/env python3
"""Copies the pictures of sensors with their units, instruments, switches for USB sticks and hard drives, and advanced buttons.

The geiger counter and the characters that all sensors share come from import_reactor_textures.py. Needs the original source
in old_ver/upstream, and Pillow.
Run from anywhere: python3 tools/asset-importer/import_sensor_textures.py [folder of the original source]
"""
import shutil
import sys
from pathlib import Path

from PIL import Image, ImageFile

from import_material_textures import PROJECT

UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
ASSETS = UPSTREAM / "src/main/resources/assets"
SOURCE = ASSETS / "gregtech/textures"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures"

# As in SensorType, with the names of the original's folders where they differ.
SENSORS = {name: name for name in ("thermometer", "gibblometer", "luminometer", "chronometer", "itemometer", "stackometer", "fluidometer",
                                   "bucketometer", "electrometer", "progressmeter", "tachometer", "laserometer")} | {
    "light_weightometer": "lightweightometer", "medium_weightometer": "mediumweightometer", "heavy_weightometer": "heavyweightometer",
    "super_heavy_weightometer": "superheavyweightometer", "tps_meter": "tpsmeter", "player_counter": "playercounter",
    "kilo_bucketometer": "kilobucketometer", "kilo_gibblometer": "kilogibblometer"}
UNITS = ("kelvin", "gibbl", "lumin", "clock", "liter", "cubicmeter", "cubicdecameter", "gramm", "kilogramm", "ton", "kiloton", "eu", "lu", "ru", "greg")
ITEMS = {9001: "debug_scanner", 10003: "electrometer", 10004: "tachometer"} | {f"9002/{charge}": f"portable_scanner/{charge}" for charge in range(1, 9)}
SWITCHES = {"usb": "usb_switch", "hdd": "hdd_switch"}
SCREENS = {"USBSwitch": "usb_switch", "HDDSwitch": "hdd_switch"}
BUTTONS = "blocks/machines/redstone/buttons/advanced"


def copy(source: Path, target: str) -> None:
    path = TARGET / f"{target}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(source, path)


def copy_buttons() -> int:
    """All of them have the same body, so only what is different on some is copied for those. Pictures without anything are left out."""
    folder = SOURCE / BUTTONS
    bodies = {"colored_off": "0/0/colored_off", "colored_on": "6/20/colored_on", "overlay_off": "0/0/overlay_off", "overlay_on": "0/0/overlay_off"}
    pixels_of = {layer: Image.open(folder / f"{picture}.png").convert("RGBA").tobytes() for layer, picture in bodies.items()}
    for layer, name in {"colored_off": "colored_off", "colored_on": "colored_on", "overlay_off": "overlay"}.items():
        copy(folder / f"{bodies[layer]}.png", f"block/machine/advanced_button/{name}")
    count = 3
    for picture in sorted(folder.glob("*/*/*.png")):
        pixels = Image.open(picture).convert("RGBA")
        if pixels.tobytes() == pixels_of.get(picture.stem) or pixels.getchannel("A").getextrema()[1] == 0:
            continue
        copy(picture, f"block/machine/advanced_button/{picture.parent.parent.name}/{picture.parent.name}/{picture.stem}")
        count += 1
    return count


def main() -> None:
    # The colour profile of some characters is broken, but not their picture.
    ImageFile.LOAD_TRUNCATED_IMAGES = True
    for name, original in SENSORS.items():
        for part in ("front", "back", "side"):
            copy(SOURCE / f"blocks/machines/redstone/sensors/{original}/colored/{part}.png", f"block/machine/sensor/{name}/{part}")
        # Only the front has an overlay with anything on it.
        copy(SOURCE / f"blocks/machines/redstone/sensors/{original}/overlay/front.png", f"block/machine/sensor/{name}/overlay")
    for unit in UNITS:
        picture = Image.open(ASSETS / f"gregapi/textures/blocks/overlays/characters/{unit}.png").convert("RGBA")
        corner = picture.crop((0, 0, picture.width // 4, picture.height // 4))
        corner.info.clear()
        corner.save(TARGET / f"block/machine/sensor/character/{unit}.png")
    for number, name in ITEMS.items():
        copy(SOURCE / f"items/gt.multiitem.randomtools/{number}.png", f"item/{name}")
    for original, name in SWITCHES.items():
        for layer in ("colored", "overlay"):
            for part in ("bottom", "top", "side"):
                copy(SOURCE / f"blocks/machines/{original}/switch/{layer}/{part}.png", f"block/machine/{name}/{layer}/{part}")
    for original, name in SCREENS.items():
        copy(SOURCE / f"gui/machines/{original}.png", f"gui/machine/{name}")
    print(f"Copied {len(SENSORS)} sensors, {len(UNITS)} units, {len(ITEMS)} pictures of items, {len(SWITCHES)} switches and {copy_buttons()} pictures of buttons")


if __name__ == "__main__":
    main()
