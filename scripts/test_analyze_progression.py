from __future__ import annotations

import json
import pathlib
import subprocess
import sys
import tempfile
import unittest
import zipfile

import analyze_progression as ap


BASE = 1_800_000_000_000


def set_row(number: int, *, weight: float = 20.0, reps: int = 10, duration: int = 30,
            completed_at: int | None = None, rest: int | None = 60, rir: int | None = 2,
            kind: str = "WORKING", discomfort: bool = False, order: int = 0,
            tracking: str = "WEIGHT_REPS", session_id: int = 1, row_id: int | None = None) -> dict:
    return {"id": row_id or number, "sessionId": session_id, "exerciseId": 1,
            "exerciseNameSnapshot": "Supino", "equipmentNameSnapshot": "Barra",
            "exerciseOrderIndex": order, "setNumber": number, "weightKg": weight,
            "reps": reps, "durationSeconds": duration, "completed": True,
            "completedAtEpochMs": completed_at, "restSeconds": rest,
            "trackingTypeSnapshot": tracking, "rir": rir, "setType": kind,
            "hasDiscomfort": discomfort}


def session(sid: int, finished: int, *, weight: float = 20.0, reps: int = 10,
            duration: int = 30, sets: int = 3, order: int = 0, tracking: str = "WEIGHT_REPS",
            rir: int | None = 2, discomfort: bool = False, rest: int | None = 60,
            rest_gap_seconds: int | None = None) -> dict:
    rows = []
    for number in range(1, sets + 1):
        completed_at = finished - (sets - number) * (rest_gap_seconds or 100) * 1000 if rest_gap_seconds else None
        rows.append(set_row(number, weight=weight, reps=reps, duration=duration,
                            completed_at=completed_at, rest=rest, rir=rir,
                            discomfort=discomfort, order=order, tracking=tracking,
                            session_id=sid, row_id=sid * 10 + number))
    return {"sessionId": sid, "sets": rows, "finishedAtEpochMs": finished,
            "exerciseOrderIndex": order, "prescribedRestSeconds": rest, "readiness": None}


class LoadBackupTests(unittest.TestCase):
    def test_reads_json_and_zip_backup_at_root(self):
        with tempfile.TemporaryDirectory() as folder:
            json_path = pathlib.Path(folder, "backup.json")
            json_path.write_text('{"schemaVersion":24}', encoding="utf-8")
            self.assertEqual(ap.load_backup(json_path)["schemaVersion"], 24)
            zip_path = pathlib.Path(folder, "backup.zip")
            with zipfile.ZipFile(zip_path, "w") as archive:
                archive.writestr("backup.json", '{"schemaVersion":24}')
            self.assertEqual(ap.load_backup(zip_path)["schemaVersion"], 24)

    def test_rejects_missing_invalid_oversized_and_nested_backup(self):
        with tempfile.TemporaryDirectory() as folder:
            root = pathlib.Path(folder)
            with self.assertRaisesRegex(ValueError, "não encontrado"):
                ap.load_backup(root / "missing.json")
            unsupported = root / "backup.txt"
            unsupported.write_text("{}", encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "Use um backup"):
                ap.load_backup(unsupported)
            bad_json = root / "bad.json"
            bad_json.write_text("{oops", encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "JSON UTF-8 válido"):
                ap.load_backup(bad_json)
            no_entry = root / "no-entry.zip"
            with zipfile.ZipFile(no_entry, "w") as archive:
                archive.writestr("media/equipment/cover.webp", b"fake image")
            with self.assertRaisesRegex(ValueError, "raiz"):
                ap.load_backup(no_entry)
            traversal = root / "traversal.zip"
            with zipfile.ZipFile(traversal, "w") as archive:
                archive.writestr("../backup.json", "{}")
            with self.assertRaisesRegex(ValueError, "Caminho ZIP"):
                ap.load_backup(traversal)
            unsafe_sibling = root / "unsafe-sibling.zip"
            with zipfile.ZipFile(unsafe_sibling, "w") as archive:
                archive.writestr("backup.json", "{}")
                archive.writestr("../outside", "no extraction")
            with self.assertRaisesRegex(ValueError, "Caminho ZIP"):
                ap.load_backup(unsafe_sibling)
            corrupt = root / "corrupt.zip"
            corrupt.write_bytes(b"not a zip archive")
            with self.assertRaisesRegex(ValueError, "inválido"):
                ap.load_backup(corrupt)
            cli = subprocess.run([sys.executable, "-B", str(pathlib.Path(ap.__file__).resolve()), str(corrupt)],
                                 capture_output=True, text=True, check=False)
            self.assertNotEqual(cli.returncode, 0)
            self.assertIn("Erro:", cli.stderr)
            large = root / "large.json"
            large.write_bytes(b" " * (ap.MAX_BACKUP_BYTES + 1))
            with self.assertRaisesRegex(ValueError, "10 MiB"):
                ap.load_backup(large)
            large_zip = root / "large.zip"
            with zipfile.ZipFile(large_zip, "w") as archive:
                archive.writestr("backup.json", b" " * (ap.MAX_BACKUP_BYTES + 1))
            with self.assertRaisesRegex(ValueError, "10 MiB"):
                ap.load_backup(large_zip)


class ProgressionParityTests(unittest.TestCase):
    def evaluate(self, tracking: str = "WEIGHT_REPS", recent: list[dict] | None = None,
                 **kwargs):
        return ap.evaluate_sessions(tracking, kwargs.pop("target_sets", 3), kwargs.pop("target_reps", 10),
                                    recent if recent is not None else [session(1, BASE)], **kwargs)

    def test_weight_requires_two_clean_sessions_under_ten_percent(self):
        result = self.evaluate(recent=[session(2, BASE), session(1, BASE - 2_000)], custom_load_increment_kg=1.0)
        self.assertEqual((result["guidance"], result["consolidatedSessions"], result["requiredSessions"]),
                         ("INCREASE_LOAD", 2, 2))

    def test_ten_percent_jump_requires_three_sessions(self):
        two = self.evaluate(recent=[session(3, BASE), session(2, BASE - 1_000)], custom_load_increment_kg=2.0)
        three = self.evaluate(recent=[session(3, BASE), session(2, BASE - 1_000), session(1, BASE - 2_000)], custom_load_increment_kg=2.0)
        self.assertEqual((two["guidance"], two["requiredSessions"]), ("CONSOLIDATE", 3))
        self.assertEqual((three["guidance"], three["consolidatedSessions"]), ("INCREASE_LOAD", 3))

    def test_break_current_and_between_sessions_resets_streak(self):
        current = self.evaluate(recent=[session(3, BASE), session(2, BASE - 15 * ap.MILLIS_PER_DAY)], now_epoch_ms=BASE + ap.LONG_BREAK_DAYS * ap.MILLIS_PER_DAY)
        between = self.evaluate(recent=[session(3, BASE), session(2, BASE - 15 * ap.MILLIS_PER_DAY), session(1, BASE - 16 * ap.MILLIS_PER_DAY)], now_epoch_ms=BASE)
        self.assertEqual(current["consolidationReason"], "LONG_BREAK")
        self.assertEqual((between["guidance"], between["consolidatedSessions"]), ("CONSOLIDATE", 1))

    def test_excessive_rest_uses_45_seconds_and_all_working_pairs(self):
        sets = session(1, BASE, rest=60, rest_gap_seconds=200)["sets"]
        result = self.evaluate(recent=[{**session(1, BASE), "sets": sets}], now_epoch_ms=BASE)
        self.assertEqual(result["consolidationReason"], "EXCESSIVE_REST")
        # Outliers below 10s and above 600s are ignored by the gate.
        for gap in (9, 601):
            sets = session(1, BASE, rest=60, rest_gap_seconds=gap)["sets"]
            result = self.evaluate(recent=[{**session(1, BASE), "sets": sets}], now_epoch_ms=BASE)
            self.assertNotEqual(result["consolidationReason"], "EXCESSIVE_REST")

    def test_partial_zero_rir_and_discomfort_block(self):
        partial_rir = session(1, BASE)["sets"]
        partial_rir[-1]["rir"] = 0
        low = self.evaluate(recent=[{**session(1, BASE), "sets": partial_rir}], now_epoch_ms=BASE)
        sore = self.evaluate(recent=[session(1, BASE, discomfort=True)], now_epoch_ms=BASE)
        self.assertEqual(low["consolidationReason"], "LOW_RIR")
        self.assertEqual(sore["consolidationReason"], "DISCOMFORT_REPORTED")

    def test_weight_alignment_and_order_shift_break_streak(self):
        mismatch = self.evaluate(recent=[session(2, BASE), session(1, BASE - 1000, weight=19.98)])
        aligned = self.evaluate(recent=[session(2, BASE), session(1, BASE - 1000, weight=19.995)], custom_load_increment_kg=1.0)
        shifted = self.evaluate(recent=[session(2, BASE, order=4), session(1, BASE - 1000, order=0)], current_exercise_order_index=4)
        self.assertEqual(mismatch["consolidatedSessions"], 1)
        self.assertEqual(aligned["guidance"], "INCREASE_LOAD")
        self.assertEqual(shifted["consolidatedSessions"], 1)

    def test_target_rep_floor_advances_one_rep_without_rir_acceleration(self):
        recent = [session(1, BASE, reps=9, sets=3, rir=4)]
        result = self.evaluate(recent=recent, target_reps_min=8)
        self.assertEqual((result["guidance"], result["suggestedReps"]), ("INCREASE_REPS", 10))

    def test_custom_increment_decimal_rounding_and_fallback_bands(self):
        custom = self.evaluate(recent=[session(2, BASE), session(1, BASE - 1000)], custom_load_increment_kg=1.235)
        fallback = self.evaluate(recent=[session(2, BASE, weight=50), session(1, BASE - 1000, weight=50)])
        self.assertEqual(custom["suggestedWeightKg"], 21.24)
        self.assertEqual(fallback["suggestedWeightKg"], 52.5)
        expected = ((10, 11.0, 3), (20, 22.0, 3), (50, 52.5, 2), (100, 105.0, 2))
        for base, load, needed in expected:
            rows = [session(sid, BASE - (3 - sid) * 1000, weight=base) for sid in range(3, 3 - needed, -1)]
            self.assertEqual(self.evaluate(recent=rows)["suggestedWeightKg"], load)

    def test_bodyweight_duration_cardio_and_missing_duration(self):
        bodyweight = [session(2, BASE, tracking="BODYWEIGHT_REPS", weight=0), session(1, BASE - 1000, tracking="BODYWEIGHT_REPS", weight=0)]
        duration = [session(2, BASE, tracking="DURATION"), session(1, BASE - 1000, tracking="DURATION")]
        self.assertEqual(self.evaluate("BODYWEIGHT_REPS", bodyweight)["suggestedReps"], 11)
        self.assertEqual(self.evaluate("DURATION", duration, target_duration_seconds=30)["suggestedDurationSeconds"], 35)
        self.assertEqual(self.evaluate("DURATION", duration)["guidance"], "PREVIOUS_SESSION_ONLY")
        self.assertEqual(self.evaluate("CARDIO_TIME_DISTANCE", [session(1, BASE, tracking="CARDIO_TIME_DISTANCE")])["guidance"], "PREVIOUS_SESSION_ONLY")

    def test_group_order_excludes_warmups_and_keeps_first_slot(self):
        backup = {"workoutSessions": [{"id": 9, "finishedAtEpochMs": BASE}, {"id": 8, "finishedAtEpochMs": BASE - 1}],
                  "sessionSets": [set_row(1, session_id=9, order=2), set_row(2, session_id=9, order=1),
                                  set_row(3, session_id=9, order=1, kind="WARMUP"), set_row(1, session_id=8)]}
        grouped = ap.group_recent_sessions(backup, 1, "WEIGHT_REPS")
        self.assertEqual([x["sessionId"] for x in grouped], [9, 8])
        self.assertEqual([x["exerciseOrderIndex"] for x in grouped], [1, 0])
        self.assertEqual([x["setNumber"] for x in grouped[0]["sets"]], [2])


class ReportTests(unittest.TestCase):
    def fixture(self) -> dict:
        sessions = [session(1, BASE), session(2, BASE + 1000)]
        sets = []
        for entry in sessions:
            sets.extend(entry["sets"])
        return {"schemaVersion": 24, "exportedAtEpochMs": BASE + 2000,
                "equipment": [{"id": 1, "name": "Barra", "loadIncrementKg": 1.5}],
                "exercises": [{"id": 1, "name": "Supino", "equipmentId": 1, "trackingType": "WEIGHT_REPS"}],
                "trainingPlans": [{"id": 1, "name": "ABC", "isActive": True}],
                "workoutTemplates": [{"id": 1, "planId": 1, "name": "Treino A", "orderIndex": 0}],
                "workoutExercises": [{"id": 1, "workoutTemplateId": 1, "exerciseId": 1, "orderIndex": 0,
                                      "targetSets": 3, "targetReps": 10, "restSeconds": 60}],
                "workoutSessions": [{"id": s["sessionId"], "workoutTemplateId": 1,
                                     "finishedAtEpochMs": s["finishedAtEpochMs"], "readiness": "READY"} for s in sessions],
                "sessionSets": sets}

    def test_report_has_signals_replay_and_active_plan_next(self):
        report = ap.analyze_backup(self.fixture())
        self.assertEqual(report["activePlanName"], "ABC")
        self.assertEqual(report["overview"]["completedSessions"], 2)
        self.assertEqual(report["overview"]["sessionsWithReadiness"], 2)
        self.assertEqual(len(report["replay"]), 2)
        self.assertEqual(report["nextSession"][0]["guidance"], "INCREASE_LOAD")
        self.assertAlmostEqual(report["replay"][-1]["jumpPercent"], 7.5)
        self.assertIn("Cooldowns locais", ap.render_report(report, "md"))
        self.assertIn("carga", ap.render_report(report, "md"))
        self.assertIn("PRÓXIMO", ap.render_report(report, "table"))
        self.assertEqual(json.loads(ap.render_report(report, "json"))["activePlanName"], "ABC")
        self.assertIn("Supino", ap.render_report(report, "table"))

    def test_filter_and_only_next(self):
        report = ap.analyze_backup(self.fixture(), exercise_filter="BARRA", only_next=True)
        self.assertEqual(report["replay"], [])
        self.assertEqual(len(report["nextSession"]), 1)
        self.assertNotIn("Replay cronológico", ap.render_report(report, "md", only_next=True))

    def test_prescribed_rest_fallback_applies_when_sets_lack_rest(self):
        sets = session(1, BASE, rest=None, rest_gap_seconds=200)["sets"]
        for s in sets:
            s["restSeconds"] = None
        grouped = {**session(1, BASE), "sets": sets, "prescribedRestSeconds": None}
        result = ap.evaluate_sessions("WEIGHT_REPS", 3, 10, [grouped], now_epoch_ms=BASE, prescribed_rest_seconds=60)
        self.assertEqual(result["consolidationReason"], "EXCESSIVE_REST")

    def test_null_tracking_type_bool_increment_and_zero_weight_base_load(self):
        backup = self.fixture()
        for s in backup["sessionSets"]:
            s["trackingTypeSnapshot"] = None
            s["restSeconds"] = None
        backup["equipment"][0]["loadIncrementKg"] = True
        backup["workoutExercises"][0]["restSeconds"] = 60
        backup["sessionSets"][0]["weightKg"] = 0.0
        grouped = ap.group_recent_sessions(backup, 1, "WEIGHT_REPS")
        self.assertEqual(len(grouped), 2)
        report = ap.analyze_backup(backup)
        self.assertEqual(report["nextSession"][0]["baseLoadKg"], 20.0)


if __name__ == "__main__":
    unittest.main()
