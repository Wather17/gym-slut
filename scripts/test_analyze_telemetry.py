import json
import pathlib
import tempfile
import unittest

import analyze_telemetry


class AnalyzeTelemetryTest(unittest.TestCase):
    def test_json_v2_distinguishes_unused_rare_too_early_and_brazil_tz(self) -> None:
        payload = {
            "exportSchemaVersion": 2,
            "catalogVersion": 2,
            "generatedAtUtc": "2027-01-10T15:00:00Z",
            "timeZoneId": "America/Sao_Paulo",
            "events": [
                # 2026-11-30 23:30 -03:00 (41 days before 2027-01-10 -> inside 90d, outside 30d)
                {"eventId": "workout.finished", "occurredAtUtc": "2026-12-01T02:30:00Z"},
                {"eventId": "workout.finished", "occurredAtUtc": "2027-01-05T12:00:00Z"},
                {"eventId": "app.foreground.opened", "occurredAtUtc": "2027-01-05T11:55:00Z"},
                {"eventId": "app.foreground.opened", "occurredAtUtc": "2027-01-06T11:55:00Z"},
            ],
            "windowSummaries": [
                {
                    "windowKey": "90",
                    "eventSummaries": [
                        {"eventId": "workout.finished", "featureGroup": "ACTIVE_WORKOUT", "kind": "ACTION", "trackedSinceIsoDate": None},
                        {"eventId": "app.foreground.opened", "featureGroup": "CORE_APP", "kind": "SESSION", "trackedSinceIsoDate": "2026-12-27"},
                        {"eventId": "screen.academy.opened", "featureGroup": "ACADEMY", "kind": "SCREEN", "trackedSinceIsoDate": None},
                        {"eventId": "screen.meal_budget.opened", "featureGroup": "BUDGET", "kind": "SCREEN", "trackedSinceIsoDate": "2027-01-05"},
                    ],
                }
            ],
        }
        with tempfile.TemporaryDirectory() as tmp:
            path = pathlib.Path(tmp) / "telemetry.json"
            path.write_text(json.dumps(payload), encoding="utf-8")
            events, meta = analyze_telemetry.load_export(path)
            report = analyze_telemetry.analyze_events(events, meta, window_days=30, tz_name="America/Sao_Paulo")
            by_id = {r["eventId"]: r for r in report["rows"]}
            self.assertEqual(by_id["workout.finished"]["count"], 1)
            self.assertEqual(by_id["workout.finished"]["previousWindowCount"], 1)
            self.assertEqual(by_id["workout.finished"]["trendDelta"], 0)
            self.assertEqual(by_id["screen.academy.opened"]["status"], "UNUSED")
            self.assertEqual(by_id["screen.meal_budget.opened"]["status"], "TOO_EARLY")

            md = analyze_telemetry.render_report(report, "md")
            self.assertIn("Candidatas a Corte", md)
            self.assertIn("screen.academy.opened", md)
            self.assertIn("screen.meal_budget.opened", md)

            table = analyze_telemetry.render_report(report, "table")
            self.assertIn("workout.finished", table)

    def test_csv_v1_and_empty_json_v1(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            csv_path = pathlib.Path(tmp) / "t.csv"
            csv_path.write_text(
                "record_type,event_id,occurred_at_utc,month_utc,count\n"
                "event,screen.today.opened,2026-12-10T12:00:00Z,,\n"
                "monthly_total,screen.today.opened,,2026-12,1\n",
                encoding="utf-8",
            )
            events, meta = analyze_telemetry.load_export(csv_path)
            report = analyze_telemetry.analyze_events(
                events, meta, window_days=0, tz_name="America/Sao_Paulo",
                now_utc=analyze_telemetry.parse_iso_utc("2026-12-20T12:00:00Z"),
            )
            self.assertEqual(report["totalEvents"], 1)

            empty_json = pathlib.Path(tmp) / "empty.json"
            empty_json.write_text(
                json.dumps({"exportSchemaVersion": 1, "events": [], "monthlyCounts": []}),
                encoding="utf-8",
            )
            ev2, meta2 = analyze_telemetry.load_export(empty_json)
            rep2 = analyze_telemetry.analyze_events(ev2, meta2, window_days=90, tz_name="UTC")
            self.assertEqual(rep2["totalEvents"], 0)
            self.assertEqual(rep2["rows"], [])


if __name__ == "__main__":
    unittest.main()
