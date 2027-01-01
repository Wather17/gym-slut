#!/usr/bin/env python3
"""Replay progression suggestions from an exported Gym Slut backup.

Rules mirror app/src/main/java/com/gymslut/app/core/workout/ProgressionSuggestionEngine.kt.
Keep the constants and decision order in sync with that engine. Local DataStore cooldowns
are intentionally absent from backups and therefore are not simulated here.
"""

from __future__ import annotations

import argparse
import datetime as dt
import json
import math
import pathlib
import sys
import zipfile
from decimal import Decimal, ROUND_HALF_UP
from typing import Any
from zoneinfo import ZoneInfo, ZoneInfoNotFoundError

LONG_BREAK_DAYS = 14
MILLIS_PER_DAY = 86_400_000
LARGE_JUMP_THRESHOLD = 0.10
MIN_VALID_REST_SECONDS = 10.0
MAX_VALID_REST_SECONDS = 600.0
ESTIMATED_SET_EXECUTION_SECONDS = 45.0
ORDER_SHIFT_THRESHOLD = 2
LOAD_MATCH_EPSILON_KG = 0.01
MAX_BACKUP_BYTES = 10 * 1024 * 1024
MAX_ZIP_ENTRIES = 500


def parse_iso_utc(value: str) -> dt.datetime:
    parsed = dt.datetime.fromisoformat(value.replace("Z", "+00:00"))
    if parsed.tzinfo is None:
        parsed = parsed.replace(tzinfo=dt.timezone.utc)
    return parsed.astimezone(dt.timezone.utc)


def load_backup(path: pathlib.Path) -> dict[str, Any]:
    """Read backup.json or a JSON backup, rejecting unsafe/oversized ZIP entries."""
    if not path.is_file():
        raise ValueError(f"Arquivo não encontrado: {path}")
    suffix = path.suffix.lower()
    if suffix == ".zip":
        try:
            with zipfile.ZipFile(path) as archive:
                entries = archive.infolist()
                if len(entries) > MAX_ZIP_ENTRIES:
                    raise ValueError("O ZIP excede o limite de 500 entradas.")
                for entry in entries:
                    name = entry.filename
                    if not name or name.startswith("/") or "\\" in name or ".." in name:
                        raise ValueError(f"Caminho ZIP não permitido: {name!r}.")
                    if entry.is_dir():
                        if name not in ("media/", "media/equipment/", "media/exercises/"):
                            raise ValueError(f"Diretório ZIP não permitido: {name!r}.")
                    elif name != "backup.json" and not name.startswith("media/"):
                        raise ValueError(f"Entrada ZIP não permitida: {name!r}.")
                matches = [info for info in entries if info.filename == "backup.json"]
                if not matches:
                    raise ValueError("O ZIP não contém a entrada backup.json na raiz.")
                if len(matches) != 1:
                    raise ValueError("O ZIP contém entradas backup.json duplicadas.")
                info = matches[0]
                if info.is_dir() or info.file_size > MAX_BACKUP_BYTES:
                    raise ValueError("backup.json excede o limite de 10 MiB.")
                with archive.open(info) as stream:
                    raw = stream.read(MAX_BACKUP_BYTES + 1)
                if len(raw) > MAX_BACKUP_BYTES:
                    raise ValueError("backup.json excede o limite de 10 MiB.")
        except (zipfile.BadZipFile, RuntimeError) as exc:
            raise ValueError("O arquivo .zip é inválido ou corrompido.") from exc
    elif suffix == ".json":
        if path.stat().st_size > MAX_BACKUP_BYTES:
            raise ValueError("O arquivo JSON excede o limite de 10 MiB.")
        raw = path.read_bytes()
    else:
        raise ValueError("Use um backup .zip ou backup.json.")
    try:
        payload = json.loads(raw.decode("utf-8"))
    except (UnicodeDecodeError, json.JSONDecodeError) as exc:
        raise ValueError("O backup não contém JSON UTF-8 válido.") from exc
    if not isinstance(payload, dict):
        raise ValueError("A raiz do backup JSON precisa ser um objeto.")
    return payload


def _list(backup: dict[str, Any], key: str) -> list[dict[str, Any]]:
    value = backup.get(key, [])
    return [item for item in value if isinstance(item, dict)] if isinstance(value, list) else []


def _number(value: Any, default: float = 0.0) -> float:
    try:
        result = float(value)
        return result if math.isfinite(result) else default
    except (TypeError, ValueError):
        return default


def group_recent_sessions(
    backup: dict[str, Any], exercise_id: int, tracking_type: str,
    *, before_finished_at: int | None = None, through_session_id: int | None = None, limit: int = 3,
) -> list[dict[str, Any]]:
    """Mirror SessionDao ordering and ProgressionSuggestionEngine.groupRecentSessions."""
    sessions = {int(s.get("id", -1)): s for s in _list(backup, "workoutSessions")}
    rows = []
    for raw in _list(backup, "sessionSets"):
        session_id = raw.get("sessionId")
        session = sessions.get(session_id) if isinstance(session_id, int) else None
        finished = session.get("finishedAtEpochMs") if session else None
        if (raw.get("exerciseId") != exercise_id or raw.get("completed") is not True
                or (raw.get("trackingTypeSnapshot") or "WEIGHT_REPS") != tracking_type
                or raw.get("setType", "WORKING") == "WARMUP" or not isinstance(finished, int)):
            continue
        if before_finished_at is not None:
            if finished > before_finished_at or (
                finished == before_finished_at and through_session_id is not None
                and int(session_id) > through_session_id
            ):
                continue
        rows.append((raw, session, finished))
    rows.sort(key=lambda item: (-item[2], -int(item[0].get("sessionId", -1)),
                                int(item[0].get("exerciseOrderIndex", 0)),
                                int(item[0].get("setNumber", 0)), int(item[0].get("id", 0))))
    grouped: dict[int, list[tuple[dict[str, Any], dict[str, Any], int]]] = {}
    for item in rows:
        sid = int(item[0].get("sessionId", -1))
        if sid not in grouped and len(grouped) >= limit:
            break
        grouped.setdefault(sid, []).append(item)
    result = []
    for sid, bucket in list(grouped.items())[:limit]:
        first_order = min(int(item[0].get("exerciseOrderIndex", 0)) for item in bucket)
        slot = [item for item in bucket if int(item[0].get("exerciseOrderIndex", 0)) == first_order]
        slot.sort(key=lambda item: (int(item[0].get("setNumber", 0)), int(item[0].get("id", 0))))
        result.append({"sessionId": sid, "sets": [item[0] for item in slot],
                       "finishedAtEpochMs": bucket[0][2], "exerciseOrderIndex": first_order,
                       "prescribedRestSeconds": next((x[0].get("restSeconds") for x in slot
                                                       if x[0].get("restSeconds") is not None), None),
                       "readiness": bucket[0][1].get("readiness")})
    return result


def prescribed_sets(session: dict[str, Any], target_sets: int) -> list[dict[str, Any]]:
    working = [s for s in session["sets"] if s.get("completed") is True and s.get("setType", "WORKING") == "WORKING"]
    return sorted(working, key=lambda s: (int(s.get("setNumber", 0)), int(s.get("id", 0))))[:max(0, target_sets)]


def has_discomfort(sets: list[dict[str, Any]]) -> bool:
    return any(s.get("completed") is True and s.get("setType", "WORKING") == "WORKING"
               and s.get("hasDiscomfort", False) for s in sets)


def has_low_rir(sets: list[dict[str, Any]]) -> bool:
    return any(s.get("completed") is True and s.get("setType", "WORKING") == "WORKING"
               and s.get("rir") == 0 for s in sets)


def rest_intervals(sets: list[dict[str, Any]], fallback: int | None) -> list[dict[str, Any]]:
    working = sorted((s for s in sets if s.get("completed") is True and s.get("setType", "WORKING") == "WORKING"),
                     key=lambda s: (int(s.get("setNumber", 0)), int(s.get("id", 0))))
    out = []
    for prev, current in zip(working, working[1:]):
        a, b = prev.get("completedAtEpochMs"), current.get("completedAtEpochMs")
        if not isinstance(a, int) or not isinstance(b, int):
            continue
        interval = (b - a) / 1000.0
        if interval < MIN_VALID_REST_SECONDS or interval > MAX_VALID_REST_SECONDS:
            continue
        target = current.get("restSeconds") if current.get("restSeconds") is not None else fallback
        if not isinstance(target, (int, float)) or target <= 0:
            continue
        estimated = interval - ESTIMATED_SET_EXECUTION_SECONDS
        out.append({"setNumber": current.get("setNumber"), "intervalSeconds": round(interval, 1),
                    "estimatedRestSeconds": round(estimated, 1), "targetRestSeconds": target,
                    "excessive": estimated > max(target * 1.5, target + 60.0)})
    return out


def _clean(session: dict[str, Any], require_low_rir: bool) -> bool:
    return not has_discomfort(session["sets"]) and (not require_low_rir or not has_low_rir(session["sets"]))


def _count_streak(recent: list[dict[str, Any]], latest_order: int | None, required: int,
                  qualifies: Any, clean: Any) -> int:
    count, newer = 0, None
    for index, session in enumerate(recent):
        order = session.get("exerciseOrderIndex")
        if index > 0 and latest_order is not None and order is not None and abs(order - latest_order) >= ORDER_SHIFT_THRESHOLD:
            continue
        if not clean(session) or not qualifies(session):
            break
        older = session.get("finishedAtEpochMs")
        if newer is not None and older is not None and newer - older >= LONG_BREAK_DAYS * MILLIS_PER_DAY:
            break
        count += 1
        newer = older if older is not None else newer
        if count >= required:
            break
    return count


def _load_increment(weight: float) -> float:
    return 1.0 if weight < 15 else 2.0 if weight < 40 else 2.5 if weight < 100 else 5.0


def evaluate_sessions(
    tracking_type: str, target_sets: int, target_reps: int, recent_sessions: list[dict[str, Any]],
    *, target_reps_min: int | None = None, target_duration_seconds: int | None = None,
    custom_load_increment_kg: float | None = None, now_epoch_ms: int | None = None,
    current_exercise_order_index: int | None = None, prescribed_rest_seconds: int | None = None,
) -> dict[str, Any] | None:
    """Evaluate a newest-first group using the Kotlin engine's decision order."""
    if not recent_sessions:
        return None
    latest = recent_sessions[0]
    latest_sets = prescribed_sets(latest, target_sets)
    if not latest_sets and tracking_type != "CARDIO_TIME_DISTANCE":
        return None
    finished = latest.get("finishedAtEpochMs")
    long_break = isinstance(finished, int) and now_epoch_ms is not None and now_epoch_ms - finished >= LONG_BREAK_DAYS * MILLIS_PER_DAY
    old_order = latest.get("exerciseOrderIndex")
    order_changed = current_exercise_order_index is not None and old_order is not None and abs(current_exercise_order_index - old_order) >= ORDER_SHIFT_THRESHOLD
    result: dict[str, Any] = {"guidance": "KEEP_WORKING", "consolidationReason": None,
                              "consolidatedSessions": None, "requiredSessions": None,
                              "suggestedWeightKg": None, "suggestedReps": None,
                              "suggestedDurationSeconds": None, "orderChangedContext": order_changed,
                              "readiness": latest.get("readiness")}
    def set_result(guidance: str, reason: str | None = None, count: int | None = None,
                   required: int | None = None, **suggested: Any) -> dict[str, Any]:
        return {**result, "guidance": guidance, "consolidationReason": reason,
                "consolidatedSessions": count, "requiredSessions": required, **suggested}
    if tracking_type == "CARDIO_TIME_DISTANCE":
        return set_result("PREVIOUS_SESSION_ONLY")
    if tracking_type == "WEIGHT_REPS":
        valid = [s for s in latest_sets if _number(s.get("weightKg")) > 0]
        base = min((_number(s.get("weightKg")) for s in valid), default=None)
        full = len(latest_sets) >= target_sets and len(valid) >= target_sets
        if has_discomfort(latest["sets"]):
            return set_result("CONSOLIDATE", "DISCOMFORT_REPORTED", 0, 1,
                              suggestedWeightKg=base, suggestedReps=target_reps)
        if not full or any(int(s.get("reps", 0)) < target_reps for s in valid):
            if full and base is not None and target_reps_min is not None and target_reps_min < target_reps:
                return set_result("INCREASE_REPS", suggestedWeightKg=base,
                                  suggestedReps=min(min(int(s.get("reps", 0)) for s in valid) + 1, target_reps))
            return set_result("KEEP_WORKING", suggestedWeightKg=base, suggestedReps=target_reps)
        if base is None:
            return None
        custom = (
            float(custom_load_increment_kg)
            if isinstance(custom_load_increment_kg, (int, float))
            and not isinstance(custom_load_increment_kg, bool)
            and math.isfinite(custom_load_increment_kg)
            and custom_load_increment_kg > 0
            else None
        )
        increment = custom if custom is not None else _load_increment(base)
        required = 3 if increment / base >= LARGE_JUMP_THRESHOLD else 2
        if long_break:
            return set_result("CONSOLIDATE", "LONG_BREAK", 0, 1, suggestedWeightKg=base, suggestedReps=target_reps)
        latest_rest_fallback = (
            latest.get("prescribedRestSeconds")
            if latest.get("prescribedRestSeconds") is not None
            else prescribed_rest_seconds
        )
        rest = rest_intervals(latest["sets"], latest_rest_fallback)
        if any(item["excessive"] for item in rest):
            return set_result("CONSOLIDATE", "EXCESSIVE_REST", 0, required, suggestedWeightKg=base, suggestedReps=target_reps)
        if has_low_rir(latest["sets"]):
            return set_result("CONSOLIDATE", "LOW_RIR", 0, required, suggestedWeightKg=base, suggestedReps=target_reps)
        def qualifies(s: dict[str, Any]) -> bool:
            p = prescribed_sets(s, target_sets)
            loads = [_number(item.get("weightKg")) for item in p]
            return len(p) >= target_sets and all(load > 0 and int(item.get("reps", 0)) >= target_reps for load, item in zip(loads, p)) and bool(loads) and abs(min(loads) - base) <= LOAD_MATCH_EPSILON_KG
        def clean(s: dict[str, Any]) -> bool:
            return _clean(s, True) and not any(x["excessive"] for x in rest_intervals(s["sets"], s.get("prescribedRestSeconds")))
        count = _count_streak(recent_sessions, old_order, required, qualifies, clean)
        if count >= required:
            suggested = (float((Decimal(str(base)) + Decimal(str(custom))).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP))
                         if custom is not None else round((base + increment) * 2) / 2)
            return set_result("INCREASE_LOAD", count=count, required=required,
                              suggestedWeightKg=suggested, suggestedReps=target_reps_min if target_reps_min and 1 <= target_reps_min <= target_reps else target_reps)
        return set_result("CONSOLIDATE", "NEEDS_MORE_SESSIONS", count, required, suggestedWeightKg=base, suggestedReps=target_reps)
    if tracking_type == "BODYWEIGHT_REPS":
        if has_discomfort(latest["sets"]):
            return set_result("CONSOLIDATE", "DISCOMFORT_REPORTED", 0, 1, suggestedReps=target_reps)
        if len(latest_sets) < target_sets or any(int(s.get("reps", 0)) < target_reps for s in latest_sets):
            return set_result("KEEP_WORKING", suggestedReps=target_reps)
        if long_break:
            return set_result("CONSOLIDATE", "LONG_BREAK", 0, 1, suggestedReps=target_reps)
        if has_low_rir(latest["sets"]):
            return set_result("CONSOLIDATE", "LOW_RIR", 0, 2, suggestedReps=target_reps)
        required = 2
        count = _count_streak(recent_sessions, old_order, required,
                              lambda s: len(prescribed_sets(s, target_sets)) >= target_sets and all(int(x.get("reps", 0)) >= target_reps for x in prescribed_sets(s, target_sets)),
                              lambda s: _clean(s, True))
        return set_result("INCREASE_REPS" if count >= required else "CONSOLIDATE",
                          None if count >= required else "NEEDS_MORE_SESSIONS", count, required,
                          suggestedReps=target_reps + 1 if count >= required else target_reps)
    if tracking_type == "DURATION":
        if target_duration_seconds is None:
            return set_result("PREVIOUS_SESSION_ONLY")
        if has_discomfort(latest["sets"]):
            return set_result("CONSOLIDATE", "DISCOMFORT_REPORTED", 0, 1, suggestedDurationSeconds=target_duration_seconds)
        if len(latest_sets) < target_sets or any(int(s.get("durationSeconds") or 0) < target_duration_seconds for s in latest_sets):
            return set_result("KEEP_WORKING", suggestedDurationSeconds=target_duration_seconds)
        if long_break:
            return set_result("CONSOLIDATE", "LONG_BREAK", 0, 1, suggestedDurationSeconds=target_duration_seconds)
        required = 2
        count = _count_streak(recent_sessions, old_order, required,
                              lambda s: len(prescribed_sets(s, target_sets)) >= target_sets and all(int(x.get("durationSeconds") or 0) >= target_duration_seconds for x in prescribed_sets(s, target_sets)),
                              lambda s: _clean(s, False))
        return set_result("INCREASE_DURATION" if count >= required else "CONSOLIDATE",
                          None if count >= required else "NEEDS_MORE_SESSIONS", count, required,
                          suggestedDurationSeconds=target_duration_seconds + 5 if count >= required else target_duration_seconds)
    raise ValueError(f"trackingType desconhecido: {tracking_type}")


def _event_row(backup: dict[str, Any], exercise: dict[str, Any], prescription: dict[str, Any], recent: list[dict[str, Any]], now: int) -> dict[str, Any] | None:
    target_sets = int(prescription.get("targetSets") or 0)
    target_reps = int(prescription.get("targetReps") or 0)
    evaluated = evaluate_sessions(exercise.get("trackingType") or "WEIGHT_REPS", target_sets,
                                  target_reps, recent,
                                  target_reps_min=prescription.get("targetRepsMin"),
                                  target_duration_seconds=prescription.get("targetDurationSeconds"),
                                  custom_load_increment_kg=next((e.get("loadIncrementKg") for e in _list(backup, "equipment") if e.get("id") == exercise.get("equipmentId")), None),
                                  now_epoch_ms=now, current_exercise_order_index=prescription.get("orderIndex"),
                                  prescribed_rest_seconds=prescription.get("restSeconds"))
    if evaluated is None:
        return None
    current = recent[0]
    working = prescribed_sets(current, target_sets)
    evaluated["exerciseId"] = exercise.get("id")
    evaluated["exerciseName"] = exercise.get("name") or (current["sets"][0].get("exerciseNameSnapshot") if current["sets"] else "(sem nome)")
    evaluated["equipmentName"] = next((e.get("name") for e in _list(backup, "equipment") if e.get("id") == exercise.get("equipmentId")), "")
    evaluated["sessionId"] = current.get("sessionId")
    evaluated["finishedAtEpochMs"] = current.get("finishedAtEpochMs")
    evaluated["baseLoadKg"] = min((_number(s.get("weightKg")) for s in working if _number(s.get("weightKg")) > 0), default=None)
    evaluated["jumpPercent"] = (
        (evaluated["suggestedWeightKg"] - evaluated["baseLoadKg"]) / evaluated["baseLoadKg"] * 100
        if evaluated.get("guidance") == "INCREASE_LOAD" and evaluated["baseLoadKg"] not in (None, 0)
        else None
    )
    if evaluated.get("consolidationReason"):
        evaluated["gateDetail"] = evaluated["consolidationReason"]
    elif evaluated.get("guidance") == "KEEP_WORKING":
        evaluated["gateDetail"] = "prescrição alvo ainda não atingida"
    elif evaluated.get("guidance") == "PREVIOUS_SESSION_ONLY":
        evaluated["gateDetail"] = "tracking sem sugestão de progressão automática"
    else:
        evaluated["gateDetail"] = "gates aprovados"
    evaluated["logged"] = {"workingSets": len(working), "minimumReps": min((int(s.get("reps", 0)) for s in working), default=None),
                            "minimumWeightKg": min((_number(s.get("weightKg")) for s in working), default=None),
                            "minimumDurationSeconds": min((int(s.get("durationSeconds") or 0) for s in working), default=None),
                            "minimumDistanceKm": min((_number(s.get("distanceKm")) for s in working if s.get("distanceKm") is not None), default=None)}
    rest_fallback = (
        current.get("prescribedRestSeconds")
        if current.get("prescribedRestSeconds") is not None
        else prescription.get("restSeconds")
    )
    evaluated["restIntervals"] = rest_intervals(current["sets"], rest_fallback)
    return evaluated


def analyze_backup(backup: dict[str, Any], *, now_epoch_ms: int | None = None,
                   exercise_filter: str | None = None, only_next: bool = False) -> dict[str, Any]:
    exercises = {int(x.get("id", -1)): x for x in _list(backup, "exercises")}
    templates = {int(x.get("id", -1)): x for x in _list(backup, "workoutTemplates")}
    sessions = {int(x.get("id", -1)): x for x in _list(backup, "workoutSessions")}
    prescriptions = _list(backup, "workoutExercises")
    equipment = {int(x.get("id", -1)): x for x in _list(backup, "equipment")}
    finished = [s.get("finishedAtEpochMs") for s in sessions.values() if isinstance(s.get("finishedAtEpochMs"), int)]
    exported = backup.get("exportedAtEpochMs")
    now = now_epoch_ms if now_epoch_ms is not None else (exported if isinstance(exported, int) else max(finished, default=0))
    if now <= 0:
        now = int(dt.datetime.now(dt.timezone.utc).timestamp() * 1000)
    query = (exercise_filter or "").casefold()
    def matches(ex: dict[str, Any]) -> bool:
        appliance = equipment.get(ex.get("equipmentId"), {}).get("name", "")
        return not query or query in str(ex.get("name", "")).casefold() or query in str(appliance).casefold()
    prescriptions_by_template: dict[int, list[dict[str, Any]]] = {}
    for p in prescriptions:
        prescriptions_by_template.setdefault(int(p.get("workoutTemplateId", -1)), []).append(p)
    for values in prescriptions_by_template.values():
        values.sort(key=lambda p: (int(p.get("orderIndex", 0)), int(p.get("id", 0))))
    replay = []
    if not only_next:
        ordered_sessions = sorted((s for s in sessions.values() if isinstance(s.get("finishedAtEpochMs"), int)),
                                  key=lambda s: (int(s["finishedAtEpochMs"]), int(s.get("id", 0))))
        for session in ordered_sessions:
            template_id = session.get("workoutTemplateId")
            session_prescriptions = prescriptions_by_template.get(template_id, [])
            for p in session_prescriptions:
                ex = exercises.get(p.get("exerciseId"))
                if ex is None or not matches(ex):
                    continue
                recent = group_recent_sessions(backup, int(ex["id"]), ex.get("trackingType", "WEIGHT_REPS"),
                                               before_finished_at=int(session["finishedAtEpochMs"]),
                                               through_session_id=int(session["id"]))
                if not recent or recent[0].get("sessionId") != session.get("id"):
                    continue
                row = _event_row(backup, ex, p, recent, int(session["finishedAtEpochMs"]))
                if row:
                    replay.append(row)
    active = next((p for p in _list(backup, "trainingPlans") if p.get("isActive") is True), None)
    next_rows = []
    if active:
        for template in sorted((t for t in templates.values() if t.get("planId") == active.get("id")), key=lambda t: (int(t.get("orderIndex", 0)), int(t.get("id", 0)))):
            for p in prescriptions_by_template.get(int(template["id"]), []):
                ex = exercises.get(p.get("exerciseId"))
                if ex is None or not matches(ex):
                    continue
                recent = group_recent_sessions(backup, int(ex["id"]), ex.get("trackingType", "WEIGHT_REPS"))
                row = _event_row(backup, ex, p, recent, now)
                if row:
                    row["isNextSession"] = True
                    row["workoutName"] = template.get("name")
                    next_rows.append(row)
                else:
                    next_rows.append({"exerciseId": ex.get("id"), "exerciseName": ex.get("name"), "workoutName": template.get("name"), "guidance": "NO_SUGGESTION", "consolidationReason": "NO_COMPLETED_WORKING_SETS", "gateDetail": "NO_COMPLETED_WORKING_SETS", "isNextSession": True})
    all_sessions = list(sessions.values())
    all_sets = _list(backup, "sessionSets")
    completed = [s for s in all_sessions if isinstance(s.get("finishedAtEpochMs"), int)]
    def signal_count(name: str, predicate: Any) -> int:
        return sum(1 for item in all_sets if predicate(item)) if name != "readiness" else sum(1 for s in completed if s.get("readiness") is not None)
    types = {"INCREASE_LOAD": 0, "INCREASE_REPS": 0, "INCREASE_DURATION": 0,
             "CONSOLIDATE": 0, "KEEP_WORKING": 0, "PREVIOUS_SESSION_ONLY": 0}
    reasons: dict[str, int] = {}
    for row in replay:
        types[row["guidance"]] = types.get(row["guidance"], 0) + 1
        reason = row.get("consolidationReason")
        if reason:
            reasons[reason] = reasons.get(reason, 0) + 1
    period = [int(s["finishedAtEpochMs"]) for s in completed]
    return {"schemaVersion": backup.get("schemaVersion"), "nowEpochMs": now,
            "activePlanName": active.get("name") if active else None,
            "overview": {"completedSessions": len(completed), "totalSessions": len(all_sessions), "totalSets": len(all_sets),
                         "periodStartEpochMs": min(period) if period else None, "periodEndEpochMs": max(period) if period else None,
                         "equipmentWithCustomLoadIncrement": sum(1 for e in equipment.values() if e.get("loadIncrementKg") is not None),
                         "setsWithRir": signal_count("rir", lambda x: x.get("rir") is not None),
                         "warmupSets": signal_count("warmup", lambda x: x.get("setType", "WORKING") == "WARMUP"),
                         "setsWithDiscomfort": signal_count("discomfort", lambda x: x.get("hasDiscomfort") is True),
                         "sessionsWithReadiness": signal_count("readiness", lambda x: False),
                         "exercisesMissingTargetRepsMin": sum(1 for p in prescriptions if p.get("targetRepsMin") is None)},
            "guidanceCounts": types, "consolidationReasonCounts": dict(sorted(reasons.items())),
            "replay": replay, "nextSession": next_rows,
            "limitations": [
                "O backup não guarda a prescrição de cada sessão; o replay usa a prescrição exportada no template vinculado à sessão.",
                "Cooldowns locais do DataStore não são exportados e não são simulados.",
            ]}


def _format_weight(value: Any) -> str:
    return "-" if value is None else f"{value:g} kg"


def _format_event(row: dict[str, Any], zone: ZoneInfo) -> str:
    at = dt.datetime.fromtimestamp(row["finishedAtEpochMs"] / 1000, tz=dt.timezone.utc).astimezone(zone).isoformat(timespec="minutes")
    logged = row.get("logged", {})
    suggestion = _format_weight(row.get("suggestedWeightKg"))
    if row.get("suggestedReps") is not None:
        suggestion += f", {row['suggestedReps']} reps"
    if row.get("suggestedDurationSeconds") is not None:
        suggestion += f", {row['suggestedDurationSeconds']} s"
    load_detail = ""
    if row.get("baseLoadKg") is not None and row.get("suggestedWeightKg") is not None:
        load_detail = f"; carga {_format_weight(row['baseLoadKg'])} → {_format_weight(row['suggestedWeightKg'])}"
        if row.get("jumpPercent") is not None:
            load_detail += f" ({row['jumpPercent']:.1f}%)"
    reasons = ", motivos=" + row["consolidationReason"] if row.get("consolidationReason") else ""
    rest = "; descanso efetivo: " + ", ".join(
        f"#{x['setNumber']} {x['estimatedRestSeconds']:g}s/{x['targetRestSeconds']}s alvo" for x in row.get("restIntervals", [])
    ) if row.get("restIntervals") else ""
    return (f"- {at} · sessão `{row['sessionId']}` · **{row['exerciseName']}**: `{row['guidance']}`{reasons}; "
            f"sugestão {suggestion}{load_detail}; streak {row.get('consolidatedSessions') or 0}/{row.get('requiredSessions') or '-'}{rest}; "
            f"registrado: {logged.get('minimumWeightKg') if logged.get('minimumWeightKg') is not None else '-'} kg / "
            f"{logged.get('minimumReps') if logged.get('minimumReps') is not None else '-'} reps / "
            f"{logged.get('minimumDurationSeconds') if logged.get('minimumDurationSeconds') is not None else '-'} s / "
            f"{logged.get('minimumDistanceKm') if logged.get('minimumDistanceKm') is not None else '-'} km")


def render_report(report: dict[str, Any], fmt: str, tz_name: str = "America/Sao_Paulo", only_next: bool = False) -> str:
    if fmt == "json":
        return json.dumps(report, ensure_ascii=False, sort_keys=True, indent=2) + "\n"
    zone = ZoneInfo(tz_name)
    def date(epoch: Any) -> str:
        return dt.datetime.fromtimestamp(epoch / 1000, tz=dt.timezone.utc).astimezone(zone).date().isoformat() if isinstance(epoch, int) else "-"
    overview = report["overview"]
    if fmt == "table":
        lines = [f"Plano ativo: {report['activePlanName'] or '-'} | Sessões: {overview['completedSessions']} | Séries: {overview['totalSets']}",
                 f"{'DATA':16} {'SESSÃO':>8} {'EXERCÍCIO':32} {'ORIENTAÇÃO':24} {'MOTIVO / GATE':30} SUGESTÃO"]
        records = report["nextSession"] if only_next else report["replay"] + report["nextSession"]
        for row in records:
            suggestion = _format_weight(row.get("suggestedWeightKg"))
            if row.get("suggestedReps") is not None: suggestion += f" / {row['suggestedReps']} reps"
            if row.get("suggestedDurationSeconds") is not None: suggestion += f" / {row['suggestedDurationSeconds']} s"
            reason = row.get("consolidationReason") or row.get("gateDetail") or "-"
            lines.append(f"{'PRÓXIMO' if row.get('isNextSession') else date(row.get('finishedAtEpochMs')):16} {str(row.get('sessionId', '-')):>8} {row.get('exerciseName', '-')[:32]:32} {row.get('guidance', '-')[:24]:24} {str(reason)[:30]:30} {suggestion}")
        return "\n".join(lines) + "\n"
    lines = ["# Auditoria de progressão (`gym-slut`)", "",
             f"- Schema: `{report.get('schemaVersion')}` | Referência: `{date(report['nowEpochMs'])}` ({tz_name})",
             f"- Plano ativo: **{report['activePlanName'] or 'nenhum'}**",
             f"- Período concluído: `{date(overview['periodStartEpochMs'])}` a `{date(overview['periodEndEpochMs'])}` | Sessões: **{overview['completedSessions']}** | Séries: **{overview['totalSets']}**", "",
             "## Sinais da Fase B", "",
             f"- Incremento de carga customizado em equipamentos: {overview['equipmentWithCustomLoadIncrement']}",
             f"- Séries com RIR: {overview['setsWithRir']} | aquecimento: {overview['warmupSets']} | desconforto: {overview['setsWithDiscomfort']}",
             f"- Sessões com prontidão: {overview['sessionsWithReadiness']} | prescrições sem `targetRepsMin`: {overview['exercisesMissingTargetRepsMin']}", ""]
    if not only_next:
        lines += ["## Replay cronológico", "", "Distribuição: " + ", ".join(f"`{k}` {v}" for k, v in sorted(report["guidanceCounts"].items())),
                  "Motivos de consolidação: " + (", ".join(f"`{k}` {v}" for k, v in report["consolidationReasonCounts"].items()) or "nenhum"), ""]
        lines += [_format_event(row, zone) for row in report["replay"]] or ["- Nenhuma sessão concluída com séries elegíveis."]
        lines.append("")
    lines += ["## Previsão da próxima sessão", ""]
    for row in report["nextSession"]:
        reason = f" — gate: `{row['consolidationReason']}`" if row.get("consolidationReason") else ""
        suggestion = _format_weight(row.get("suggestedWeightKg"))
        if row.get("suggestedReps") is not None: suggestion += f", {row['suggestedReps']} reps"
        if row.get("suggestedDurationSeconds") is not None: suggestion += f", {row['suggestedDurationSeconds']} s"
        load_detail = ""
        if row.get("baseLoadKg") is not None and row.get("suggestedWeightKg") is not None:
            load_detail = f"; carga base → sugerida {_format_weight(row['baseLoadKg'])} → {_format_weight(row['suggestedWeightKg'])}"
        if row.get("jumpPercent") is not None: load_detail += f" ({row['jumpPercent']:.1f}%)"
        lines.append(f"- **{row.get('workoutName', '-')}: {row.get('exerciseName', '-')}** — `{row['guidance']}`{reason}; gate: {row.get('gateDetail', '-')}; sugestão {suggestion}{load_detail}; streak {row.get('consolidatedSessions') or 0}/{row.get('requiredSessions') or '-'}.")
    if not report["nextSession"]: lines.append("- Plano ativo sem exercícios elegíveis, ou sem plano ativo.")
    lines += ["", "> Limites: o backup não guarda a prescrição de cada sessão; o replay usa a prescrição exportada do template vinculado. Cooldowns locais no DataStore não são exportados nem simulados.", ""]
    return "\n".join(lines)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Audita progressão a partir de um backup Gym Slut .zip ou .json.")
    parser.add_argument("file", type=pathlib.Path, help="Backup .zip ou backup.json exportado pelo app")
    parser.add_argument("--format", choices=("md", "table", "json"), default="md")
    parser.add_argument("--tz", default="America/Sao_Paulo", help="Fuso IANA para datas no relatório")
    parser.add_argument("--now", help="Instante ISO-UTC para prever a próxima sessão")
    parser.add_argument("--exercise", help="Filtra por nome de exercício ou aparelho, sem diferenciar caixa")
    parser.add_argument("--only-next", action="store_true", help="Omite o replay histórico")
    args = parser.parse_args(argv)
    try:
        ZoneInfo(args.tz)
        backup = load_backup(args.file)
        now = int(parse_iso_utc(args.now).timestamp() * 1000) if args.now else None
        report = analyze_backup(backup, now_epoch_ms=now, exercise_filter=args.exercise, only_next=args.only_next)
        sys.stdout.write(render_report(report, args.format, args.tz, args.only_next))
        return 0
    except (ValueError, TypeError, KeyError, OverflowError, OSError, zipfile.BadZipFile, ZoneInfoNotFoundError) as exc:
        print(f"Erro: {exc}", file=sys.stderr)
        return 2


if __name__ == "__main__":
    raise SystemExit(main())
