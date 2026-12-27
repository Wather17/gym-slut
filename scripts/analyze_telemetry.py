#!/usr/bin/env python3
"""Analyze exported gym-slut usage telemetry JSON (v1/v2) or CSV (v1)."""

from __future__ import annotations

import argparse
import csv
import datetime as dt
import json
import pathlib
import sys
from collections import defaultdict
from typing import Any
from zoneinfo import ZoneInfo

MIN_DAYS_BEFORE_JUDGING = 14
RARE_RATE_THRESHOLD = 0.10
FREQUENT_RATE_THRESHOLD = 0.35
FOREGROUND_EVENT_ID = "app.foreground.opened"


def parse_iso_utc(raw: str) -> dt.datetime:
    normalized = raw.replace("Z", "+00:00")
    parsed = dt.datetime.fromisoformat(normalized)
    if parsed.tzinfo is None:
        return parsed.replace(tzinfo=dt.timezone.utc)
    return parsed.astimezone(dt.timezone.utc)


def load_export(path: pathlib.Path) -> tuple[list[tuple[str, dt.datetime]], dict[str, Any]]:
    raw_text = path.read_text(encoding="utf-8")
    if path.suffix.lower() == ".csv":
        events: list[tuple[str, dt.datetime]] = []
        reader = csv.DictReader(raw_text.splitlines())
        for row in reader:
            if row.get("record_type") != "event":
                continue
            event_id = (row.get("event_id") or "").strip()
            ts = (row.get("occurred_at_utc") or "").strip()
            if event_id and ts:
                events.append((event_id, parse_iso_utc(ts)))
        return events, {"exportSchemaVersion": 1, "catalog": {}}

    data = json.loads(raw_text)
    events = [
        (e["eventId"], parse_iso_utc(e["occurredAtUtc"]))
        for e in data.get("events", [])
        if e.get("eventId") and e.get("occurredAtUtc")
    ]
    catalog: dict[str, dict[str, Any]] = {}
    for ws in data.get("windowSummaries", []):
        for es in ws.get("eventSummaries", []):
            eid = es.get("eventId")
            if eid and eid not in catalog:
                catalog[eid] = {
                    "featureGroup": es.get("featureGroup", "UNKNOWN"),
                    "kind": es.get("kind", "UNKNOWN"),
                    "trackedSinceIsoDate": es.get("trackedSinceIsoDate"),
                }
        if catalog:
            break
    meta = {
        "exportSchemaVersion": data.get("exportSchemaVersion", 1),
        "catalogVersion": data.get("catalogVersion"),
        "timeZoneId": data.get("timeZoneId"),
        "generatedAtUtc": data.get("generatedAtUtc"),
        "catalog": catalog,
    }
    return events, meta


def classify_status(
    count: int,
    distinct_days: int,
    rate: float | None,
    too_early: bool,
) -> str:
    if count == 0:
        return "TOO_EARLY" if too_early else "UNUSED"
    if rate is not None:
        if rate < RARE_RATE_THRESHOLD:
            return "RARE"
        if rate < FREQUENT_RATE_THRESHOLD:
            return "OCCASIONAL"
        return "FREQUENT"
    if distinct_days <= 1:
        return "RARE"
    if distinct_days < 4:
        return "OCCASIONAL"
    return "FREQUENT"


def analyze_events(
    events: list[tuple[str, dt.datetime]],
    meta: dict[str, Any],
    window_days: int,
    tz_name: str,
    now_utc: dt.datetime | None = None,
) -> dict[str, Any]:
    zone = ZoneInfo(tz_name)
    if now_utc is None:
        if meta.get("generatedAtUtc"):
            now_utc = parse_iso_utc(meta["generatedAtUtc"])
        elif events:
            now_utc = max(ts for _, ts in events)
        else:
            now_utc = dt.datetime.now(dt.timezone.utc)
    today_local = now_utc.astimezone(zone).date()

    current_start = (
        today_local - dt.timedelta(days=window_days - 1) if window_days > 0 else None
    )
    prev_end = current_start - dt.timedelta(days=1) if current_start else None
    prev_start = (
        prev_end - dt.timedelta(days=window_days - 1)
        if prev_end and window_days > 0
        else None
    )

    current_by_event: dict[str, list[dt.datetime]] = defaultdict(list)
    current_days_by_event: dict[str, set[dt.date]] = defaultdict(set)
    prev_count_by_event: dict[str, int] = defaultdict(int)
    active_days: set[dt.date] = set()

    for event_id, ts_utc in events:
        ev_date = ts_utc.astimezone(zone).date()
        if ev_date > today_local:
            continue
        if current_start is None or ev_date >= current_start:
            current_by_event[event_id].append(ts_utc)
            current_days_by_event[event_id].add(ev_date)
            active_days.add(ev_date)
        elif prev_start and prev_end and prev_start <= ev_date <= prev_end:
            prev_count_by_event[event_id] += 1

    fg_days = len(current_days_by_event.get(FOREGROUND_EVENT_ID, set()))
    catalog: dict[str, dict[str, Any]] = meta.get("catalog") or {}
    all_event_ids = sorted(set(catalog.keys()) | set(current_by_event.keys()) | set(prev_count_by_event.keys()))

    rows: list[dict[str, Any]] = []
    for eid in all_event_ids:
        cat = catalog.get(eid, {})
        ts_list = current_by_event.get(eid, [])
        count = len(ts_list)
        distinct_days = len(current_days_by_event.get(eid, set()))
        rate = (distinct_days / fg_days) if fg_days > 0 else None
        tracked_since = cat.get("trackedSinceIsoDate")
        too_early = False
        if tracked_since:
            try:
                start_date = dt.date.fromisoformat(tracked_since)
                too_early = (today_local - start_date).days < MIN_DAYS_BEFORE_JUDGING
            except ValueError:
                too_early = False
        status = classify_status(count, distinct_days, rate, too_early)
        prev_count = prev_count_by_event.get(eid, 0) if window_days > 0 else None
        trend = (count - prev_count) if prev_count is not None else None
        last_days = (
            max(0, (today_local - max(ts_list).astimezone(zone).date()).days)
            if ts_list
            else None
        )
        rows.append(
            {
                "eventId": eid,
                "featureGroup": cat.get("featureGroup", "UNKNOWN"),
                "count": count,
                "distinctActiveDays": distinct_days,
                "usageRate": rate,
                "previousWindowCount": prev_count,
                "trendDelta": trend,
                "daysSinceLastUse": last_days,
                "status": status,
            }
        )

    rows.sort(key=lambda r: (-r["distinctActiveDays"], -r["count"], r["eventId"]))
    return {
        "schemaVersion": meta.get("exportSchemaVersion", 1),
        "catalogVersion": meta.get("catalogVersion"),
        "timeZoneId": tz_name,
        "windowDays": window_days,
        "referenceDateLocal": today_local.isoformat(),
        "totalEvents": sum(len(v) for v in current_by_event.values()),
        "totalActiveDays": len(active_days),
        "foregroundActiveDays": fg_days,
        "rows": rows,
    }


def render_report(report: dict[str, Any], fmt: str) -> str:
    rows = report["rows"]
    window_label = f"{report['windowDays']}d" if report["windowDays"] > 0 else "all"
    top_used = [r for r in rows if r["count"] > 0][:15]
    declining = sorted(
        [r for r in rows if (r["trendDelta"] or 0) < 0],
        key=lambda r: (r["trendDelta"], r["eventId"]),
    )
    candidates = [r for r in rows if r["status"] in ("UNUSED", "RARE")]
    too_early = [r for r in rows if r["status"] == "TOO_EARLY"]

    if fmt == "table":
        lines = [
            f"Window: {window_label} | TZ: {report['timeZoneId']} | Ref: {report['referenceDateLocal']}",
            f"Total events: {report['totalEvents']} | Active days: {report['totalActiveDays']} | Foreground days: {report['foregroundActiveDays']}",
            "",
            f"{'EVENT':42} {'GROUP':18} {'CNT':>5} {'DAYS':>5} {'TREND':>6} {'STATUS':>10}",
            "-" * 92,
        ]
        for r in rows:
            trend = f"{r['trendDelta']:+d}" if r["trendDelta"] is not None else "-"
            lines.append(
                f"{r['eventId'][:42]:42} {r['featureGroup'][:18]:18} {r['count']:>5} {r['distinctActiveDays']:>5} {trend:>6} {r['status']:>10}"
            )
        return "\n".join(lines) + "\n"

    def bullet_section(title: str, items: list[dict[str, Any]]) -> list[str]:
        out = [f"## {title} ({len(items)})"]
        if not items:
            out.append("- Nenhum item.")
            return out
        for r in items:
            rate_str = f", taxa={r['usageRate']*100:.0f}%" if r["usageRate"] is not None else ""
            trend_str = f", delta={r['trendDelta']:+d}" if r["trendDelta"] is not None else ""
            out.append(
                f"- `{r['eventId']}` ({r['featureGroup']}): {r['count']} eventos, {r['distinctActiveDays']} dias{rate_str}{trend_str} [{r['status']}]"
            )
        return out

    lines = [
        f"# Relatório de Telemetria (`gym-slut`)",
        "",
        f"- Janela: **{window_label}** (referência `{report['referenceDateLocal']}`, fuso `{report['timeZoneId']}`)",
        f"- Schema export: `v{report['schemaVersion']}`"
        + (f" | Catálogo: `v{report['catalogVersion']}`" if report.get("catalogVersion") else ""),
        f"- Eventos na janela: **{report['totalEvents']}** | Dias ativos: **{report['totalActiveDays']}** | Dias foreground: **{report['foregroundActiveDays']}**",
        "",
    ]
    lines += bullet_section("Top Usadas", top_used) + [""]
    lines += bullet_section("Em Queda (vs janela anterior)", declining) + [""]
    lines += bullet_section("Candidatas a Corte (UNUSED / RARE)", candidates) + [""]
    lines += bullet_section("Coleta Recente (TOO_EARLY)", too_early) + [""]
    return "\n".join(lines)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Analyze gym-slut usage telemetry JSON/CSV exports.")
    parser.add_argument("file", type=pathlib.Path, help="Path to exported .json or .csv telemetry file")
    parser.add_argument("--window-days", type=int, default=90, help="Rolling window in days (0 = all time)")
    parser.add_argument("--tz", default="America/Sao_Paulo", help="IANA timezone name")
    parser.add_argument("--format", choices=("md", "table"), default="md", help="Output format")
    parser.add_argument("--now", default=None, help="Optional ISO UTC reference instant")
    args = parser.parse_args(argv)

    events, meta = load_export(args.file)
    now_utc = parse_iso_utc(args.now) if args.now else None
    report = analyze_events(events, meta, window_days=args.window_days, tz_name=args.tz, now_utc=now_utc)
    sys.stdout.write(render_report(report, args.format))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
