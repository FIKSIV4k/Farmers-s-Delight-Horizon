#!/usr/bin/env python3
"""Patch a SliceBoard jar with the CraftEngine compatibility API.

Example:
  python tools/patch_sliceboard.py \
    --input SliceBoard-2.0.0.jar \
    --compat sliceboard-compat/target/SliceBoardCompat-1.0.0.jar \
    --output SliceBoard-2.0.2-CraftEngine.jar \
    --config pack/SliceBoard/config.yml
"""
from __future__ import annotations

import argparse
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile

PLUGIN_YML = """name: SliceBoard
version: '2.0.2-ce3'
main: dev.moonaticks.sliceboard.SliceBoardPlugin
api-version: '1.21'
depend:
  - SliceBoardBridge
permissions:
  slice.reload:
    description: Разрешает перезагрузку SliceBoard
    default: op
commands:
  slice:
    description: Команды разделочной доски
    usage: /slice reload
    permission: slice.reload
"""

def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--input", required=True, type=Path)
    parser.add_argument("--compat", required=True, type=Path)
    parser.add_argument("--output", required=True, type=Path)
    parser.add_argument("--config", required=True, type=Path)
    args = parser.parse_args()

    for item in (args.input, args.compat, args.config):
        if not item.is_file():
            raise SystemExit(f"Файл не найден: {item}")

    with ZipFile(args.compat) as compat:
        compat_entries = {
            name: compat.read(name)
            for name in compat.namelist()
            if name.startswith("dev/lone/itemsadder/api/") and name.endswith(".class")
        }
    if not compat_entries:
        raise SystemExit("В compat JAR не найдены классы dev/lone/itemsadder/api.")

    replacements = {
        "plugin.yml": PLUGIN_YML.encode("utf-8"),
        "config.yml": args.config.read_bytes(),
    }

    args.output.parent.mkdir(parents=True, exist_ok=True)
    with ZipFile(args.input) as source, ZipFile(args.output, "w", ZIP_DEFLATED, compresslevel=9) as target:
        skipped = set(replacements) | set(compat_entries)
        for info in source.infolist():
            if info.filename in skipped:
                continue
            target.writestr(info, source.read(info.filename))
        for name, payload in replacements.items():
            target.writestr(name, payload)
        for name, payload in compat_entries.items():
            target.writestr(name, payload)

    with ZipFile(args.output) as result:
        names = set(result.namelist())
    required = {
        "plugin.yml",
        "config.yml",
        "dev/lone/itemsadder/api/CustomStack.class",
        "dev/lone/itemsadder/api/Events/FurnitureInteractEvent.class",
        "dev/lone/itemsadder/api/Events/FurnitureBreakEvent.class",
    }
    missing = required - names
    if missing:
        args.output.unlink(missing_ok=True)
        raise SystemExit(f"Итоговый JAR неполный: {sorted(missing)}")
    print(f"Готово: {args.output}")

if __name__ == "__main__":
    main()
