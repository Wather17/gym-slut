#!/usr/bin/env python3
"""Design System quality gate verifier for Gym Slut.

Enforces:
1. Hard-zero rules on `feature/**` and `core/navigation/**` for banned patterns
   (hardcoded hex colors, gradients, shadows, elevation > 0.dp, inline fontSize/TextStyle,
   RoundedCornerShape literals, and blocked raw Material 3 widgets).
2. Ratchet (baseline-capped) rules via `scripts/design_system_baseline.json` so legacy
   debt can only decrease over time, never increase.
3. Legacy palette / naming drift check across design docs, project skills, and
   `core/designsystem/**`.

Narrowly scoped exceptions require an explicit reason on the same line:
- Kotlin:   `// ds-ignore: <reason>`
- Markdown: `<!-- ds-ignore: <reason> -->`
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from dataclasses import dataclass
from pathlib import Path
from typing import Dict, Iterable, List, Optional, Sequence, Tuple

KT_IGNORE_RE = re.compile(r"//\s*ds-ignore:\s*\S+")
MD_IGNORE_RE = re.compile(r"<!--\s*ds-ignore:\s*\S+[^>]*-->")
PROHIBITION_LINE_RE = re.compile(
    r"(proibid[oa]s?|sem\s+`|zero\s+`|banid[oa]s?|substitu[ií]d[oa]|aus[eê]ncia\s+de|não\s+usa|legacy\s+banned|nunca\s+use)",
    re.IGNORECASE,
)

UI_SCAN_SUBDIRS = (
    "app/src/main/java/com/gymslut/app/feature",
    "app/src/main/java/com/gymslut/app/core/navigation",
)

DRIFT_SCAN_FILES = (
    "docs/DESIGN_SYSTEM.md",
    "docs/REDESIGN_PLAN.md",
    ".agents/skills/gym-slut-invariants/SKILL.md",
    ".agents/skills/design-quality-gates/SKILL.md",
)
DRIFT_SCAN_DIRS = (
    "app/src/main/java/com/gymslut/app/core/designsystem",
)

DEFAULT_BASELINE_PATH = "scripts/design_system_baseline.json"

HARD_RULES: Dict[str, re.Pattern[str]] = {
    "color_hex": re.compile(r"\bColor\(0x[0-9A-Fa-f]+\)"),
    "brush_gradient": re.compile(r"\bBrush\.(?:linear|vertical|horizontal|radial|sweep)Gradient\b"),
    "shadow_modifier": re.compile(r"\.shadow\s*\("),
    "hardcoded_elevation_dp": re.compile(
        r"\b(?:tonalElevation|shadowElevation|defaultElevation)\s*=\s*[1-9]\d*(?:\.\d+)?\.dp\b"
    ),
    "hardcoded_font_size_sp": re.compile(r"\bfontSize\s*=\s*\d+(?:\.\d+)?\.sp\b"),
    "inline_text_style": re.compile(r"\bTextStyle\s*\("),
    "rounded_corner_shape": re.compile(r"\bRoundedCornerShape\s*\("),
    "raw_m3_blocked_widget": re.compile(
        r"\b(?:"
        r"Button|OutlinedButton|TextButton|AlertDialog|FilterChip|ModalBottomSheet|"
        r"Card|ElevatedCard|OutlinedCard|"
        r"FloatingActionButton|SmallFloatingActionButton|LargeFloatingActionButton|ExtendedFloatingActionButton|"
        r"TopAppBar|CenterAlignedTopAppBar|LargeTopAppBar|MediumTopAppBar|"
        r"NavigationBar|NavigationBarItem|"
        r"TabRow|ScrollableTabRow|PrimaryTabRow|SecondaryTabRow|"
        r"Badge|AssistChip|InputChip|SuggestionChip|ElevatedFilterChip"
        r")\s*\("
    ),
}

RATCHET_UI_RULES: Dict[str, re.Pattern[str]] = {
    "raw_outlined_textfield": re.compile(r"\b(?:OutlinedTextField|TextField)\s*\("),
    "material_color_scheme": re.compile(r"\bMaterialTheme\.colorScheme\b"),
    "raw_dialog": re.compile(r"\b(?:BasicAlertDialog|Dialog)\s*\("),
    "raw_surface": re.compile(r"\bSurface\s*\("),
    "raw_circular_progress": re.compile(r"\bCircularProgressIndicator\s*\("),
    "raw_linear_progress": re.compile(r"\bLinearProgressIndicator\s*\("),
    "raw_segmented_button": re.compile(r"\bSegmentedButton\s*\("),
    "off_4dp": re.compile(r"(?<![\w.])(?:[135679]|1[01345789]|2[1235679]|3[01345789])\.dp\b"),
    "raw_spaced_by_dp": re.compile(r"\bspacedBy\(\s*\d+(?:\.\d+)?\.dp\b"),
    "raw_padding_dp": re.compile(r"\.padding\([^)]*\d+(?:\.\d+)?\.dp"),
    "manual_mono_tnum": re.compile(r"\b(?:fontFamily\s*=\s*GeistMonoFontFamily|fontFeatureSettings\s*=\s*\"tnum\")"),
    "alpha_literal": re.compile(r"\.copy\(\s*alpha\s*=\s*0?\.\d+f?\s*\)"),
}

EMPTY_STATE_START_RE = re.compile(r"\bGymSlutEmptyState\s*\(")
ERROR_COPY_RE = re.compile(r"\b(?:title|description)\s*=.*(?:error|erro|falha)", re.IGNORECASE)
LEGACY_DRIFT_RE = re.compile(r"Industrial Neon|#C8FF3D|#8A3FFC|#FF0A78|0xFFC8FF3D|0xFF8A3FFC|0xFFFF0A78", re.IGNORECASE)


@dataclass(frozen=True)
class Finding:
    rule: str
    path: str
    line: int
    snippet: str


def _strip_kt_comments_preserving_lines(text: str) -> List[str]:
    """Return lines with block comments and non-ignore line comments stripped."""
    result_chars: List[str] = []
    i = 0
    n = len(text)
    in_string = False
    in_block = False
    in_line = False
    while i < n:
        ch = text[i]
        nxt = text[i + 1] if i + 1 < n else ""
        if in_block:
            if ch == "*" and nxt == "/":
                in_block = False
                result_chars.append("  ")
                i += 2
            else:
                result_chars.append("\n" if ch == "\n" else " ")
                i += 1
        elif in_line:
            if ch == "\n":
                in_line = False
                result_chars.append("\n")
            i += 1
        elif in_string:
            result_chars.append(ch)
            if ch == "\\" and i + 1 < n:
                result_chars.append(nxt)
                i += 2
            elif ch == '"':
                in_string = False
                i += 1
            else:
                i += 1
        else:
            if ch == "/" and nxt == "*":
                in_block = True
                result_chars.append("  ")
                i += 2
            elif ch == "/" and nxt == "/":
                in_line = True
                i += 2
            elif ch == '"':
                in_string = True
                result_chars.append(ch)
                i += 1
            else:
                result_chars.append(ch)
                i += 1
    return "".join(result_chars).splitlines()


def _iter_kt_files(root: Path, rel_dirs: Sequence[str]) -> Iterable[Path]:
    for rel in rel_dirs:
        base = root / rel
        if not base.is_dir():
            continue
        for path in sorted(base.rglob("*.kt")):
            if path.is_file():
                yield path


def _is_kt_ignored(raw_line: str) -> bool:
    return KT_IGNORE_RE.search(raw_line) is not None


def _is_md_ignored(raw_line: str) -> bool:
    return MD_IGNORE_RE.search(raw_line) is not None


def _is_drift_prohibition(raw_line: str) -> bool:
    return PROHIBITION_LINE_RE.search(raw_line) is not None


def scan_repository(root: Path) -> List[Finding]:
    findings: List[Finding] = []

    for path in _iter_kt_files(root, UI_SCAN_SUBDIRS):
        rel = path.relative_to(root).as_posix()
        raw_text = path.read_text(encoding="utf-8")
        raw_lines = raw_text.splitlines()
        code_lines = _strip_kt_comments_preserving_lines(raw_text)

        for idx, (raw_line, code_line) in enumerate(zip(raw_lines, code_lines), start=1):
            if _is_kt_ignored(raw_line):
                continue
            for rule, pattern in HARD_RULES.items():
                for _ in pattern.finditer(code_line):
                    findings.append(Finding(rule, rel, idx, raw_line.strip()[:120]))
            for rule, pattern in RATCHET_UI_RULES.items():
                for _ in pattern.finditer(code_line):
                    findings.append(Finding(rule, rel, idx, raw_line.strip()[:120]))

            if EMPTY_STATE_START_RE.search(code_line):
                window = code_lines[idx - 1 : idx + 4]
                if any(ERROR_COPY_RE.search(w) for w in window):
                    findings.append(Finding("empty_state_for_error", rel, idx, raw_line.strip()[:120]))

    # Drift scan on docs, skills, and core/designsystem (including comments!)
    for rel_file in DRIFT_SCAN_FILES:
        path = root / rel_file
        if not path.is_file():
            continue
        is_md = path.suffix.lower() == ".md"
        for idx, raw_line in enumerate(path.read_text(encoding="utf-8").splitlines(), start=1):
            if (is_md and _is_md_ignored(raw_line)) or (not is_md and _is_kt_ignored(raw_line)):
                continue
            if _is_drift_prohibition(raw_line):
                continue
            if LEGACY_DRIFT_RE.search(raw_line):
                findings.append(Finding("legacy_palette_drift", rel_file, idx, raw_line.strip()[:120]))

    for path in _iter_kt_files(root, DRIFT_SCAN_DIRS):
        rel = path.relative_to(root).as_posix()
        for idx, raw_line in enumerate(path.read_text(encoding="utf-8").splitlines(), start=1):
            if _is_kt_ignored(raw_line) or _is_drift_prohibition(raw_line):
                continue
            if LEGACY_DRIFT_RE.search(raw_line):
                findings.append(Finding("legacy_palette_drift", rel, idx, raw_line.strip()[:120]))

    return findings


def count_by_rule(findings: Sequence[Finding]) -> Dict[str, int]:
    all_rules = list(HARD_RULES.keys()) + list(RATCHET_UI_RULES.keys()) + [
        "empty_state_for_error",
        "legacy_palette_drift",
    ]
    counts: Dict[str, int] = {r: 0 for r in all_rules}
    for f in findings:
        counts[f.rule] = counts.get(f.rule, 0) + 1
    return counts


def ratchet_rule_names() -> List[str]:
    return list(RATCHET_UI_RULES.keys()) + ["empty_state_for_error", "legacy_palette_drift"]


def load_baseline(path: Path) -> Dict[str, int]:
    data = json.loads(path.read_text(encoding="utf-8"))
    if not isinstance(data, dict) or not isinstance(data.get("ratchet"), dict):
        raise ValueError(f"Invalid baseline schema in {path}")
    return {str(k): int(v) for k, v in data["ratchet"].items()}


def write_baseline(path: Path, counts: Dict[str, int]) -> None:
    payload = {
        "_comment": (
            "Ratchet limits for legacy design-system debt. Counts may only decrease; "
            "run `python3 -B scripts/verify_design_system.py --write-baseline` after paying down debt."
        ),
        "ratchet": {k: counts.get(k, 0) for k in ratchet_rule_names()},
    }
    path.write_text(json.dumps(payload, indent=2, sort_keys=True) + "\n", encoding="utf-8")


def build_pr_summary(changed_files: Sequence[str]) -> str:
    ui_files = [
        f for f in changed_files
        if f.startswith("app/src/main/java/com/gymslut/app/feature/")
        or f.startswith("app/src/main/java/com/gymslut/app/core/designsystem/")
        or f.startswith("app/src/main/java/com/gymslut/app/core/navigation/")
    ]
    snapshot_files = [f for f in changed_files if f.startswith("app/src/test/snapshots/")]
    if not ui_files and not snapshot_files:
        return "### Design Quality Gates\n\nNenhuma alteração em `feature/`, `core/designsystem/` ou `core/navigation/` neste PR.\n"

    lines = [
        "### Design Quality Gates — Impacto Visual no PR",
        "",
        f"- **Arquivos de UI/DS/Navegação alterados:** {len(ui_files)}",
        f"- **Snapshots Roborazzi alterados:** {len(snapshot_files)}",
    ]
    if ui_files and not snapshot_files:
        lines.append(
            "- **Atenção:** houve alteração em código de UI sem mudança em snapshots — confirme se a mudança é apenas estrutural/refatoração ou se falta cobertura visual (`recordRoborazziDebug`)."
        )
    lines.extend([
        "",
        "Checklist rápido (`design-quality-gates`):",
        "- [ ] Seção lógica da IA (`Hoje` / `Treino` / `Dieta` / `Progresso` / `Configurações`) clara com entrada e saída.",
        "- [ ] Wrappers `GymSlut*` reutilizados e estados `loading` / `empty` / `error` tratados.",
        "- [ ] Acessibilidade (`>= 48.dp`, `heading()`, `tnum`), PT-BR/EN e aderência neutra (sem `error` para avisos não-destrutivos).",
        "",
    ])
    return "\n".join(lines)


def verify(
    root: Path,
    baseline_path: Path,
    *,
    write_baseline_flag: bool = False,
) -> Tuple[int, str]:
    findings = scan_repository(root)
    counts = count_by_rule(findings)

    if write_baseline_flag:
        write_baseline(baseline_path, counts)
        return 0, f"Wrote baseline to {baseline_path}"

    baseline = load_baseline(baseline_path)
    failures: List[str] = []
    improvements: List[str] = []

    for rule in HARD_RULES:
        if counts[rule] > 0:
            failures.append(f"[HARD] {rule}: {counts[rule]} violation(s) (limit 0)")

    for rule in ratchet_rule_names():
        limit = baseline.get(rule, 0)
        actual = counts[rule]
        if actual > limit:
            failures.append(f"[RATCHET] {rule}: {actual} > baseline {limit} (+{actual - limit})")
        elif actual < limit:
            improvements.append(f"[IMPROVED] {rule}: {actual} < baseline {limit} (-{limit - actual})")

    lines: List[str] = []
    if failures:
        lines.append("Design system verification FAILED:")
        lines.extend(f"  - {msg}" for msg in failures)
        failed_rules = {msg.split()[1].rstrip(":") for msg in failures}
        lines.append("")
        lines.append("Violations:")
        for f in findings:
            if f.rule in failed_rules:
                lines.append(f"  [{f.rule}] {f.path}:{f.line}: {f.snippet}")
        lines.append("")
        lines.append("Use `// ds-ignore: <reason>` (Kotlin) or `<!-- ds-ignore: <reason> -->` (Markdown) only for justified exceptions.")
        return 1, "\n".join(lines)

    lines.append("Design system verification PASSED.")
    lines.append("  Hard rules: all 0 violations.")
    for rule in ratchet_rule_names():
        lines.append(f"  Ratchet {rule}: {counts[rule]}/{baseline.get(rule, 0)}")
    if improvements:
        lines.append("")
        lines.append("Debt reduced! Consider tightening scripts/design_system_baseline.json:")
        lines.extend(f"  - {msg}" for msg in improvements)
    return 0, "\n".join(lines)


def main(argv: Optional[Sequence[str]] = None) -> int:
    parser = argparse.ArgumentParser(description="Verify Gym Slut Design System invariants.")
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parent.parent)
    parser.add_argument("--baseline", type=Path, default=None)
    parser.add_argument("--write-baseline", action="store_true")
    parser.add_argument("--pr-summary", type=Path, default=None, help="File listing changed repo-relative paths")
    args = parser.parse_args(argv)

    root = args.root.resolve()
    baseline_path = args.baseline.resolve() if args.baseline else root / DEFAULT_BASELINE_PATH

    if args.pr_summary is not None:
        changed = [line.strip() for line in args.pr_summary.read_text(encoding="utf-8").splitlines() if line.strip()]
        print(build_pr_summary(changed))
        return 0

    code, report = verify(root, baseline_path, write_baseline_flag=args.write_baseline)
    print(report)
    return code


if __name__ == "__main__":
    sys.exit(main())
