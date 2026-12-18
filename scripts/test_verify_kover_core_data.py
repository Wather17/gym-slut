import tempfile
import unittest
from pathlib import Path

from verify_kover_core_data import count_target_lines, verify


class KoverCoreDataVerifierTest(unittest.TestCase):
    def setUp(self):
        self.temp_dir = tempfile.TemporaryDirectory()
        self.report = Path(self.temp_dir.name) / "report.xml"

    def tearDown(self):
        self.temp_dir.cleanup()

    def write_report(self, xml: str) -> None:
        self.report.write_text(xml, encoding="utf-8")

    def test_counts_only_core_and_data_source_lines(self):
        self.write_report(
            """<report>
              <package name="com/gymslut/app/core/meals">
                <class name="A">
                  <counter type="LINE" covered="1" missed="1"/>
                </class>
              </package>
              <package name="com/gymslut/app/data/repository">
                <class name="B">
                  <counter type="LINE" covered="1" missed="0"/>
                </class>
              </package>
              <package name="com/gymslut/app/debugtools">
                <class name="Debug">
                  <counter type="LINE" covered="1" missed="0"/>
                </class>
              </package>
              <package name="com/gymslut/app/feature/today">
                <class name="Screen">
                  <counter type="LINE" covered="1" missed="0"/>
                </class>
              </package>
            </report>"""
        )

        self.assertEqual((2, 3), count_target_lines(self.report))
        self.assertTrue(verify(self.report, minimum_percent=60))
        self.assertFalse(verify(self.report, minimum_percent=70))

    def test_empty_target_is_not_a_false_positive(self):
        self.write_report(
            """<report>
              <package name="com/gymslut/app/feature/today">
                <class name="Screen">
                  <counter type="LINE" covered="1" missed="0"/>
                </class>
              </package>
            </report>"""
        )

        self.assertEqual((0, 0), count_target_lines(self.report))
        self.assertFalse(verify(self.report))

    def test_missing_report_is_reported_as_error(self):
        with self.assertRaises(FileNotFoundError):
            count_target_lines(self.report)


if __name__ == "__main__":
    unittest.main()
