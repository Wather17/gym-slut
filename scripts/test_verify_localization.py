import tempfile
import unittest
from pathlib import Path

import verify_localization as vl


class VerifyLocalizationTest(unittest.TestCase):
    def _write(self, path: Path, content: str) -> None:
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")

    def test_matching_resources_pass(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            self._write(
                root / "values" / "strings.xml",
                """<resources>
                    <string name="hello">Olá, %1$s!</string>
                    <plurals name="sets">
                        <item quantity="one">%1$d série</item>
                        <item quantity="other">%1$d séries</item>
                    </plurals>
                    <string name="internal_key" translatable="false">raw</string>
                </resources>""",
            )
            self._write(
                root / "values-en" / "strings.xml",
                """<resources>
                    <string name="hello">Hello, %1$s!</string>
                    <plurals name="sets">
                        <item quantity="one">%1$d set</item>
                        <item quantity="other">%1$d sets</item>
                    </plurals>
                </resources>""",
            )
            errors = vl.check_resources(root / "values", root / "values-en")
            self.assertEqual(errors, [])

    def test_missing_translation_and_placeholder_mismatch_fail(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            self._write(
                root / "values" / "strings.xml",
                """<resources>
                    <string name="a">Olá</string>
                    <string name="b">Total: %1$d de %2$d</string>
                </resources>""",
            )
            self._write(
                root / "values-en" / "strings.xml",
                """<resources>
                    <string name="b">Total: %1$s</string>
                    <string name="orphan">Extra</string>
                </resources>""",
            )
            errors = vl.check_resources(root / "values", root / "values-en")
            self.assertTrue(any("MissingTranslation" in e and "'a'" in e for e in errors))
            self.assertTrue(any("PlaceholderMismatch" in e and "'b'" in e for e in errors))
            self.assertTrue(any("ExtraTranslation" in e and "'orphan'" in e for e in errors))

    def test_hardcoded_ui_string_and_ignore_marker(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            kt = root / "app/src/main/java/com/gymslut/app/feature/demo/DemoScreen.kt"
            self._write(
                kt,
                """package com.gymslut.app.feature.demo
                @Composable
                fun DemoScreen() {
                    Text("Hardcoded button")
                    Text("Allowed") // i18n-ignore: unit demonstration
                    Text(stringResource(R.string.ok))
                    Text("kg")
                    Text("Gym Slut")
                    val msg = "Sessão salva"
                }
                """,
            )
            errors = vl.scan_kotlin_file(kt, root)
            self.assertEqual(len(errors), 2)
            self.assertTrue(any("Hardcoded button" in e for e in errors))
            self.assertTrue(any("Sessão salva" in e for e in errors))

    def test_mime_wildcard_literal_does_not_open_block_comment(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            kt = root / "app/src/main/java/com/gymslut/app/feature/demo/MimeScreen.kt"
            self._write(
                kt,
                """package com.gymslut.app.feature.demo
                @Composable
                fun MimeScreen() {
                    launcher.launch(arrayOf("application/json", "*/*"))
                    Text("Should be detected after wildcard")
                }
                """,
            )
            errors = vl.scan_kotlin_file(kt, root)
            self.assertEqual(len(errors), 1)
            self.assertTrue(any("Should be detected after wildcard" in e for e in errors))

    def test_plural_placeholder_mismatch_per_quantity_fails(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            self._write(
                root / "values" / "strings.xml",
                """<resources>
                    <plurals name="days">
                        <item quantity="one">1 dia</item>
                        <item quantity="other">%d dias</item>
                    </plurals>
                </resources>""",
            )
            self._write(
                root / "values-en" / "strings.xml",
                """<resources>
                    <plurals name="days">
                        <item quantity="one">1 day</item>
                        <item quantity="other">days</item>
                    </plurals>
                </resources>""",
            )
            errors = vl.check_resources(root / "values", root / "values-en")
            self.assertTrue(any("PlaceholderMismatch" in e and "'days'" in e and "other" in e for e in errors))

    def test_expression_body_preview_does_not_hide_following_composable(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            kt = root / "app/src/main/java/com/gymslut/app/feature/demo/PreviewedScreen.kt"
            self._write(
                kt,
                """package com.gymslut.app.feature.demo
                @Preview
                @Composable
                private fun DemoPreview() = Text("Preview text")

                @Composable
                fun RealScreen() {
                    Text("Leaked hardcoded string")
                }
                """,
            )
            errors = vl.scan_kotlin_file(kt, root)
            self.assertEqual(len(errors), 1)
            self.assertTrue(any("Leaked hardcoded string" in e for e in errors))


if __name__ == "__main__":
    unittest.main()
