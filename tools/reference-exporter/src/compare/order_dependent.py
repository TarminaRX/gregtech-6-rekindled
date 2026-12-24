"""Lists the records that are not the same in every export.

Usage: order_dependent.py result.json base-folder other-folder...
"""
import gzip
import json
import sys
from pathlib import Path


def read_records(path):
    opener = gzip.open if path.suffix == ".gz" else open
    with opener(path, "rt", encoding="utf-8") as file:
        return {line.rstrip("\n").rstrip(",") for line in file}


def main():
    result, *folders = map(Path, sys.argv[1:])
    base = folders[0]
    found = []
    for path in sorted(base.rglob("*.json*")):
        name = path.relative_to(base).as_posix()
        exports = [read_records(folder / name) for folder in folders]
        for record in sorted(set.union(*exports) - set.intersection(*exports)):
            in_reference = "true" if record in exports[0] else "false"
            launches = sum(record in export for export in exports)
            found.append(f'{{"file":{json.dumps(name)},"inReference":{in_reference},"launches":{launches},"record":{record}}}')
    result.write_text("[\n" + ",\n".join(found) + "\n]\n", encoding="utf-8")
    print(f"{len(found)} order-dependent records out of {len(folders)} launches, written to {result}")


if __name__ == "__main__":
    main()
