#!/usr/bin/env python3
"""Copies the pictures of the original's books under the names that GTBooks gives them, and the look of the
Aspectonomicon in a bookshelf.

Needs the original source in old_ver/upstream.
Run from anywhere: python3 tools/asset-importer/import_book_textures.py [folder of the original source]
"""
import shutil
import sys
from pathlib import Path

from import_material_textures import PROJECT

UPSTREAM = Path(sys.argv[1]) if len(sys.argv) > 1 else PROJECT / "old_ver/upstream"
TEXTURES = UPSTREAM / "src/main/resources/assets/gregtech/textures"
TARGET = PROJECT / "src/main/resources/assets/gregtech/textures"
# As in GTBooks.
COLORS = ["black", "white", "red", "green", "blue", "cyan", "magenta", "yellow", "brown", "orange", "purple"]
OTHERS = {32000: "book/bronze_emblem", 32001: "large_book/bronze_emblem", 32002: "material_dictionary",
          32003: "large_material_dictionary", 32004: "book/radiation_symbol", 32005: "large_book/radiation_symbol",
          32700: "aspectonomicon", 32765: "dusty_guide_book", 32766: "dusty_material_dictionary"}


def copy(source: Path, target: str) -> None:
    path = TARGET / target
    path.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(source, path)


def main() -> None:
    books = dict(OTHERS)
    for number, color in enumerate(COLORS):
        books[number] = f"book/{color}"
        books[1000 + number] = f"large_book/{color}"
    for number, path in books.items():
        copy(TEXTURES / f"items/gt.multiitem.books/{number}.png", f"item/{path}.png")
    for side in ("BACK", "SIDE"):
        copy(TEXTURES / f"blocks/books/BOOK_THAUMONOMICON_{side}.png", f"block/bookshelf/book_thaumonomicon_{side.lower()}.png")
    print(f"Copied {len(books)} books")


if __name__ == "__main__":
    main()
