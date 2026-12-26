#!/usr/bin/env python3
"""Unit tests for scripts/verify_design_system.py."""

from __future__ import annotations

import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import verify_design_system as vds  # noqa: E402


class VerifyDesignSystemTest(unittest.TestCase):
    def _create_repo(self, tmp: Path) -> Path:
        (tmp / "app/src/main/java/com/gymslut/app/feature/demo").mkdir(parents=True)
        (tmp / "app/src/main/java/com/gymslut/app/core/navigation").mkdir(parents=True)
        (tmp / "app/src/main/java/com/gymslut/app/core/designsystem").mkdir(parents=True)
        (tmp / "docs").mkdir(parents=True)
        (tmp / "scripts").mkdir(parents=True)
        return tmp

    def _write_baseline(self, root: Path, overrides: dict[str, int] | None = None) -> Path:
        ratchet = {name: 0 for name in vds.ratchet_rule_names()}
        if overrides:
            ratchet.update(overrides)
        path = root / "scripts/design_system_baseline.json"
        path.write_text(json.dumps({"ratchet": ratchet}, indent=2), encoding="utf-8")
        return path

    def test_clean_repo_passes(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            root = self._create_repo(Path(td))
            (root / "app/src/main/java/com/gymslut/app/feature/demo/Demo.kt").write_text(
                """
                // Button( in a comment must be ignored
                val color = GymSlutTheme.colors.primary
                GymSlutPrimaryButton(onClick = {}) {}
                """.strip(),
                encoding="utf-8",
            )
            baseline = self._write_baseline(root)
            code, output = vds.verify(root, baseline)
            self.assertEqual(code, 0, output)
            self.assertIn("PASSED", output)

    def test_hard_rule_violation_fails_even_with_zero_baseline(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            root = self._create_repo(Path(td))
            (root / "app/src/main/java/com/gymslut/app/feature/demo/Bad.kt").write_text(
                "val c = Color(0xFFFF0000)\n",
                encoding="utf-8",
            )
            baseline = self._write_baseline(root)
            code, output = vds.verify(root, baseline)
            self.assertEqual(code, 1)
            self.assertIn("color_hex", output)

    def test_ds_ignore_requires_non_empty_reason(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            root = self._create_repo(Path(td))
            (root / "app/src/main/java/com/gymslut/app/feature/demo/IgnoreOk.kt").write_text(
                "val c = Color(0xFFFF0000) // ds-ignore: test-fixture\n",
                encoding="utf-8",
            )
            baseline = self._write_baseline(root)
            code, output = vds.verify(root, baseline)
            self.assertEqual(code, 0, output)

            (root / "app/src/main/java/com/gymslut/app/feature/demo/IgnoreBad.kt").write_text(
                "val c = Color(0xFFFF0000) // ds-ignore:   \n",
                encoding="utf-8",
            )
            code2, output2 = vds.verify(root, baseline)
            self.assertEqual(code2, 1)
            self.assertIn("color_hex", output2)

    def test_ratchet_enforces_cap_and_reports_improvements(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            root = self._create_repo(Path(td))
            kt = root / "app/src/main/java/com/gymslut/app/feature/demo/Progress.kt"
            kt.write_text("CircularProgressIndicator()\nCircularProgressIndicator()\n", encoding="utf-8")
            baseline = self._write_baseline(root, {"raw_circular_progress": 1})
            code, output = vds.verify(root, baseline)
            self.assertEqual(code, 1)
            self.assertIn("raw_circular_progress", output)

            kt.write_text("GymSlutLoadingState()\n", encoding="utf-8")
            code_ok, output_ok = vds.verify(root, baseline)
            self.assertEqual(code_ok, 0, output_ok)
            self.assertIn("IMPROVED", output_ok)

    def test_legacy_drift_skips_prohibition_lines_and_catches_active_ones(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            root = self._create_repo(Path(td))
            doc = root / "docs/DESIGN_SYSTEM.md"
            doc.write_text(
                "Proibido usar #C8FF3D ou #8A3FFC.\nUse #FF1F7D.\n",
                encoding="utf-8",
            )
            baseline = self._write_baseline(root)
            code, output = vds.verify(root, baseline)
            self.assertEqual(code, 0, output)

            doc.write_text("Paleta atual: Industrial Neon.\n", encoding="utf-8")
            code2, output2 = vds.verify(root, baseline)
            self.assertEqual(code2, 1)
            self.assertIn("legacy_palette_drift", output2)

    def test_empty_state_for_error_detected(self) -> None:
        with tempfile.TemporaryDirectory() as td:
            root = self._create_repo(Path(td))
            (root / "app/src/main/java/com/gymslut/app/feature/demo/Err.kt").write_text(
                """
                GymSlutEmptyState(
                    title = stringResource(R.string.demo_error_title)
                )
                """.strip(),
                encoding="utf-8",
            )
            baseline = self._write_baseline(root)
            code, output = vds.verify(root, baseline)
            self.assertEqual(code, 1)
            self.assertIn("empty_state_for_error", output)

    def test_pr_summary_warns_when_ui_changed_without_snapshots(self) -> None:
        summary = vds.build_pr_summary(["app/src/main/java/com/gymslut/app/feature/today/TodayScreen.kt"])
        self.assertIn("Arquivos de UI/DS/Navegação alterados:** 1", summary)
        self.assertIn("Atenção:", summary)

        no_ui = vds.build_pr_summary(["docs/README.md"])
        self.assertIn("Nenhuma alteração", no_ui)


if __name__ == "__main__":
    unittest.main()
