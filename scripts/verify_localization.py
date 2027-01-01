#!/usr/bin/env python3
"""Localization completeness, placeholder consistency, and hardcoded UI string verifier.

Checks:
1. Every translatable <string> and <plurals> in res/values/strings*.xml exists in
   res/values-en/strings*.xml (and no extra orphaned keys exist in values-en).
2. Positional/printf placeholders match between PT-BR default and EN resources.
3. Every <plurals> entry in values-en contains both `one` and `other` quantities.
4. No unapproved hardcoded user-facing strings remain in Compose UI files
   (feature/**, core/designsystem/components/** excluding previews, core/notification/**).
   Narrowly scoped exceptions require `// i18n-ignore: <reason>` on the same line.
"""

from __future__ import annotations

import os
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path
from typing import Dict, List, Set, Tuple

PLACEHOLDER_RE = re.compile(r"%(?:(\d+)\$)?[-+#0,(]*\d*(?:\.\d+)?[sdifegoxXcbBhHaA]")
PT_ACCENT_RE = re.compile(r"[áàâãéêíóôõúüçÁÀÂÃÉÊÍÓÔÕÚÜÇ]")
IGNORE_MARKER_RE = re.compile(r"//\s*i18n-ignore:\s*\S+")

# Matches literal strings passed directly to common UI/notification APIs.
UI_LITERAL_PATTERNS: List[Tuple[str, re.Pattern[str]]] = [
    ("Text()", re.compile(r"\bText\s*\(\s*(?:text\s*=\s*)?\"([^\"\\]*(?:\\.[^\"\\]*)*)\"")),
    ("contentDescription", re.compile(r"\bcontentDescription\s*=\s*\"([^\"\\]*(?:\\.[^\"\\]*)*)\"")),
    ("title", re.compile(r"\btitle\s*=\s*\"([^\"\\]*(?:\\.[^\"\\]*)*)\"")),
    ("description", re.compile(r"\bdescription\s*=\s*\"([^\"\\]*(?:\\.[^\"\\]*)*)\"")),
    ("label", re.compile(r"\blabel\s*=\s*\"([^\"\\]*(?:\\.[^\"\\]*)*)\"")),
    ("placeholder", re.compile(r"\bplaceholder\s*=\s*\"([^\"\\]*(?:\\.[^\"\\]*)*)\"")),
    ("retryLabel", re.compile(r"\bretryLabel\s*=\s*\"([^\"\\]*(?:\\.[^\"\\]*)*)\"")),
    ("confirmLabel", re.compile(r"\bconfirmLabel\s*=\s*\"([^\"\\]*(?:\\.[^\"\\]*)*)\"")),
    ("dismissLabel", re.compile(r"\bdismissLabel\s*=\s*\"([^\"\\]*(?:\\.[^\"\\]*)*)\"")),
    ("showSnackbar()", re.compile(r"\bshowSnackbar\s*\(\s*(?:message\s*=\s*)?\"([^\"\\]*(?:\\.[^\"\\]*)*)\"")),
    ("setContentTitle()", re.compile(r"\bsetContentTitle\s*\(\s*\"([^\"\\]*(?:\\.[^\"\\]*)*)\"")),
    ("setContentText()", re.compile(r"\bsetContentText\s*\(\s*\"([^\"\\]*(?:\\.[^\"\\]*)*)\"")),
]

STRING_LIT_RE = re.compile(r"\"([^\"\\\n]*(?:\\.[^\"\\\n]*)*)\"")

# Technical / brand / punctuation-only literals that are never translatable UI copy.
EXEMPT_LITERALS: Set[str] = {
    "",
    " ",
    "•",
    "·",
    "—",
    "–",
    "-",
    "+",
    "×",
    "%",
    "/",
    "\\",
    ":",
    ";",
    ",",
    ".",
    "...",
    "…",
    "?",
    "!",
    "()",
    "(",
    ")",
    "Gym Slut",
    "Gym Academy",
    "Health Connect",
    "Samsung Health",
    "Cloudflare R2",
    "JSON",
    "CSV",
    "ZIP",
    ".zip",
    "Room",
    "FSRS-6",
    "e1RM",
    "RIR",
    "RPE",
    "NEAT",
    "kg",
    "g",
    "ml",
    "mL",
    "L",
    "cm",
    "km",
    "kcal",
    "min",
    "s",
    "h",
    "m",
    "bpm",
    "R$",
    "+15s",
    "0",
    "1",
    "2",
    "00:00",
    "UTF-8",
    "PT-BR",
    "EN",
    "pt-BR",
    "en",
}

NON_LETTER_ONLY_RE = re.compile(r"^[^A-Za-zÀ-ÿ]+$")
PURE_INTERPOLATION_RE = re.compile(r"^(?:\$\{[^}]+\}|\$[A-Za-z_]\w*|\s|[^A-Za-zÀ-ÿ])*$")
# Strings that only contain technical format specs / numbers / units like "%.1f kg" or "%d/%d"
UNIT_FORMAT_RE = re.compile(
    r"^(?:[\d.,:;/×x+\-–—•·()%$ ]|%\d*\$?[\d.]*[sdif]|kg|g|ml|mL|L|cm|km|kcal|min|hr|h|s|m|bpm|R\$|d|w)+$"
)


def extract_placeholders(text: str) -> List[str]:
    found: List[str] = []
    # Ignore literal percent escapes `%%`.
    cleaned = text.replace("%%", "")
    for m in PLACEHOLDER_RE.finditer(cleaned):
        found.append(m.group(0))
    return sorted(found)


def parse_resource_dir(res_dir: Path) -> Tuple[Dict[str, str], Dict[str, Dict[str, str]], Set[str]]:
    """Returns (strings_map, plurals_map, non_translatable_keys)."""
    strings: Dict[str, str] = {}
    plurals: Dict[str, Dict[str, str]] = {}
    non_translatable: Set[str] = set()

    if not res_dir.is_dir():
        return strings, plurals, non_translatable

    for xml_file in sorted(res_dir.glob("strings*.xml")):
        tree = ET.parse(xml_file)
        root = tree.getroot()
        for child in root:
            name = child.attrib.get("name")
            if not name:
                continue
            translatable = child.attrib.get("translatable", "true").lower() != "false"
            if child.tag == "string":
                if not translatable:
                    non_translatable.add(name)
                    continue
                strings[name] = "".join(child.itertext())
            elif child.tag == "plurals":
                if not translatable:
                    non_translatable.add(name)
                    continue
                items: Dict[str, str] = {}
                for item in child.findall("item"):
                    qty = item.attrib.get("quantity")
                    if qty:
                        items[qty] = "".join(item.itertext())
                plurals[name] = items

    return strings, plurals, non_translatable


def check_resources(values_dir: Path, values_en_dir: Path) -> List[str]:
    errors: List[str] = []
    pt_strings, pt_plurals, non_trans = parse_resource_dir(values_dir)
    en_strings, en_plurals, _ = parse_resource_dir(values_en_dir)

    if not pt_strings and not pt_plurals:
        errors.append(f"No string resources found in {values_dir}")
        return errors

    for key in sorted(pt_strings.keys()):
        if key not in en_strings:
            errors.append(f"[MissingTranslation] String '{key}' missing in {values_en_dir}")
            continue
        pt_ph = extract_placeholders(pt_strings[key])
        en_ph = extract_placeholders(en_strings[key])
        if pt_ph != en_ph:
            errors.append(
                f"[PlaceholderMismatch] String '{key}': default={pt_ph} vs en={en_ph}"
            )

    for key in sorted(en_strings.keys()):
        if key in non_trans:
            errors.append(f"[NonTranslatableTranslated] String '{key}' is translatable=false")
        elif key not in pt_strings:
            errors.append(f"[ExtraTranslation] String '{key}' in {values_en_dir} missing in default")

    for key in sorted(pt_plurals.keys()):
        if key not in en_plurals:
            errors.append(f"[MissingTranslation] Plurals '{key}' missing in {values_en_dir}")
            continue
        en_items = en_plurals[key]
        for required_qty in ("one", "other"):
            if required_qty not in en_items:
                errors.append(
                    f"[PluralsIncomplete] Plurals '{key}' in {values_en_dir} missing quantity='{required_qty}'"
                )
        pt_items = pt_plurals[key]
        pt_ph_all = sorted({tuple(extract_placeholders(v)) for v in pt_items.values()})
        for qty, val in sorted(en_items.items()):
            en_ph = extract_placeholders(val)
            if qty in pt_items:
                expected_ph = extract_placeholders(pt_items[qty])
                if en_ph != expected_ph:
                    errors.append(
                        f"[PlaceholderMismatch] Plurals '{key}' ({qty}): en={en_ph} != default={expected_ph}"
                    )
            elif "other" in pt_items:
                expected_ph = extract_placeholders(pt_items["other"])
                if en_ph != expected_ph:
                    errors.append(
                        f"[PlaceholderMismatch] Plurals '{key}' ({qty}): en={en_ph} != default(other)={expected_ph}"
                    )
            elif pt_ph_all and tuple(en_ph) not in pt_ph_all:
                errors.append(
                    f"[PlaceholderMismatch] Plurals '{key}' ({qty}): en={en_ph} not matching default={pt_ph_all}"
                )

    for key in sorted(en_plurals.keys()):
        if key not in pt_plurals:
            errors.append(f"[ExtraTranslation] Plurals '{key}' in {values_en_dir} missing in default")

    return errors


def is_translatable_literal(raw: str) -> bool:
    s = raw.strip()
    if s in EXEMPT_LITERALS:
        return False
    if NON_LETTER_ONLY_RE.match(s):
        return False
    if PURE_INTERPOLATION_RE.match(s):
        return False
    if UNIT_FORMAT_RE.match(s):
        return False
    if s.startswith("http://") or s.startswith("https://") or s.startswith("com.gymslut."):
        return False
    return True


def strip_kotlin_comment(line: str) -> str:
    # Preserve `// i18n-ignore:` check on the original line before calling this.
    in_str = False
    escaped = False
    i = 0
    while i < len(line):
        ch = line[i]
        if escaped:
            escaped = False
        elif ch == "\\" and in_str:
            escaped = True
        elif ch == '"':
            in_str = not in_str
        elif not in_str and ch == "/" and i + 1 < len(line) and line[i + 1] == "/":
            return line[:i]
        i += 1
    return line


def strip_block_comments_line(
    line: str,
    in_block_comment: bool,
    in_raw_string: bool,
) -> tuple[str, bool, bool]:
    out: List[str] = []
    in_str = False
    escaped = False
    i = 0
    n = len(line)
    while i < n:
        if in_block_comment:
            end_idx = line.find("*/", i)
            if end_idx == -1:
                return "".join(out), True, in_raw_string
            i = end_idx + 2
            in_block_comment = False
            continue
        if in_raw_string:
            if line.startswith('"""', i):
                out.append('"""')
                i += 3
                in_raw_string = False
            else:
                out.append(line[i])
                i += 1
            continue
        ch = line[i]
        if in_str:
            out.append(ch)
            if escaped:
                escaped = False
            elif ch == "\\":
                escaped = True
            elif ch == '"':
                in_str = False
            i += 1
            continue
        if line.startswith("//", i):
            out.append(line[i:])
            break
        if line.startswith("/*", i):
            in_block_comment = True
            i += 2
            continue
        if line.startswith('"""', i):
            out.append('"""')
            i += 3
            in_raw_string = True
            continue
        if ch == '"':
            in_str = True
        out.append(ch)
        i += 1
    return "".join(out), in_block_comment, in_raw_string


def is_preview_file(path: Path) -> bool:
    return path.name.endswith("Previews.kt")


def scan_kotlin_file(path: Path, repo_root: Path) -> List[str]:
    errors: List[str] = []
    rel = path.relative_to(repo_root)
    if is_preview_file(path):
        return errors

    lines = path.read_text(encoding="utf-8").splitlines()
    in_block_comment = False
    in_raw_string = False
    in_preview = False
    preview_saw_brace = False
    preview_brace_depth = 0
    preview_saw_fun = False

    for lineno, raw_line in enumerate(lines, start=1):
        line, in_block_comment, in_raw_string = strip_block_comments_line(
            raw_line, in_block_comment, in_raw_string
        )

        # Skip @Preview annotated functions.
        if re.match(r"^\s*@Preview\b", line):
            in_preview = True
            preview_saw_brace = False
            preview_brace_depth = 0
            preview_saw_fun = False
            continue
        if in_preview:
            code_for_preview = strip_kotlin_comment(line)
            if re.search(r"\bfun\b", code_for_preview):
                preview_saw_fun = True
            sanitized_braces = re.sub(r'"(?:\\.|[^"\\])*"', '""', code_for_preview)
            open_count = sanitized_braces.count("{")
            close_count = sanitized_braces.count("}")
            if open_count > 0:
                preview_saw_brace = True
            preview_brace_depth += open_count - close_count
            if preview_saw_brace and preview_brace_depth <= 0:
                in_preview = False
            elif preview_saw_fun and not preview_saw_brace and "=" in sanitized_braces and not sanitized_braces.strip().endswith("="):
                in_preview = False
            continue

        if IGNORE_MARKER_RE.search(raw_line):
            continue

        code = strip_kotlin_comment(line)
        if not code.strip():
            continue

        # Skip imports, package, annotations, Log/require/check technical lines.
        stripped = code.strip()
        if (
            stripped.startswith("import ")
            or stripped.startswith("package ")
            or stripped.startswith("const val ")
            or stripped.startswith("Log.")
            or stripped.startswith("@")
        ):
            continue

        reported_on_line = False
        for api_name, pattern in UI_LITERAL_PATTERNS:
            for m in pattern.finditer(code):
                lit = m.group(1)
                if is_translatable_literal(lit):
                    errors.append(
                        f"[HardcodedUiString] {rel}:{lineno} in {api_name}: \"{lit}\""
                    )
                    reported_on_line = True

        if not reported_on_line and PT_ACCENT_RE.search(code):
            for m in STRING_LIT_RE.finditer(code):
                lit = m.group(1)
                if PT_ACCENT_RE.search(lit) and is_translatable_literal(lit):
                    errors.append(
                        f"[HardcodedPtString] {rel}:{lineno}: \"{lit}\""
                    )

    return errors


def check_kotlin_sources(repo_root: Path) -> List[str]:
    src_root = repo_root / "app" / "src" / "main" / "java" / "com" / "gymslut" / "app"
    scan_dirs = [
        src_root / "feature",
        src_root / "core" / "designsystem" / "components",
        src_root / "core" / "notification",
    ]
    errors: List[str] = []
    for directory in scan_dirs:
        if not directory.is_dir():
            continue
        for kt_file in sorted(directory.rglob("*.kt")):
            errors.extend(scan_kotlin_file(kt_file, repo_root))
    return errors


def main(argv: List[str]) -> int:
    repo_root = Path(argv[1]).resolve() if len(argv) > 1 else Path(__file__).resolve().parent.parent
    values_dir = repo_root / "app" / "src" / "main" / "res" / "values"
    values_en_dir = repo_root / "app" / "src" / "main" / "res" / "values-en"

    errors: List[str] = []
    errors.extend(check_resources(values_dir, values_en_dir))
    errors.extend(check_kotlin_sources(repo_root))

    if errors:
        print(f"Localization verification FAILED with {len(errors)} issue(s):", file=sys.stderr)
        for err in errors:
            print(f"  - {err}", file=sys.stderr)
        return 1

    print("Localization verification PASSED (resources, placeholders, and UI strings clean).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
