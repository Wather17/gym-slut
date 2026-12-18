#!/usr/bin/env python3
"""Verify Kover XML line coverage for the core and data packages."""

from __future__ import annotations

import argparse
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

TARGET_PACKAGE_PREFIXES = (
    "com/gymslut/app/core/",
    "com/gymslut/app/data/",
)


def count_target_lines(report_path: Path) -> tuple[int, int]:
    """Return (covered lines, total lines) in core/data packages."""
    root = ET.parse(report_path).getroot()
    covered = 0
    total = 0

    for package in root.findall("package"):
        package_name = package.get("name", "")
        if not package_name.startswith(TARGET_PACKAGE_PREFIXES):
            continue

        for class_report in package.findall("class"):
            line_counter = next(
                (
                    counter
                    for counter in class_report.findall("counter")
                    if counter.get("type") == "LINE"
                ),
                None,
            )
            if line_counter is None:
                continue
            covered += int(line_counter.get("covered", "0"))
            total += int(line_counter.get("covered", "0"))
            total += int(line_counter.get("missed", "0"))

    return covered, total


def verify(report_path: Path, minimum_percent: float = 90.0) -> bool:
    if not 0 < minimum_percent <= 100:
        raise ValueError("minimum coverage must be greater than 0 and at most 100")

    covered, total = count_target_lines(report_path)
    if total == 0:
        print("Kover core/data coverage: no target lines found in report", file=sys.stderr)
        return False

    percentage = covered * 100.0 / total
    print(
        f"Kover core/data line coverage: {covered}/{total} "
        f"({percentage:.2f}%, minimum {minimum_percent:g}%)"
    )
    return percentage >= minimum_percent


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("report", type=Path, help="path to the Kover XML report")
    parser.add_argument(
        "--minimum",
        type=float,
        default=90.0,
        help="required coverage percentage (default: 90)",
    )
    args = parser.parse_args()

    try:
        passed = verify(args.report, args.minimum)
    except (ET.ParseError, OSError, ValueError) as error:
        print(f"Unable to verify Kover core/data coverage: {error}", file=sys.stderr)
        return 2
    return 0 if passed else 1


if __name__ == "__main__":
    raise SystemExit(main())
