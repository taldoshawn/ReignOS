#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Measure client overhead locally or compare two recorded JSONL traces."""

import argparse
import json
import math
import statistics
import subprocess
import time
from pathlib import Path

BINARY = Path(__file__).resolve().parents[1] / "reign/core/target/release/reignctl"
METRICS = (
    "mem_available_kib", "mem_unavailable_kib", "swap_used_kib",
    "zram0_physical_bytes", "psi_some_avg10_pct", "psi_full_avg10_pct",
    "battery_power_mw", "battery_temp_deci_c", "self_pss_kib", "self_rss_kib",
    "self_uss_kib",
)


def stats(values):
    ordered = sorted(values)
    count = len(ordered)
    if not count:
        return {"n": 0, "median": None, "p95": None}
    return {
        "n": count,
        "median": statistics.median(ordered),
        "p95": ordered[math.ceil(count * 0.95) - 1],
    }


def decode(line):
    row = json.loads(line)
    if not isinstance(row, dict) or row.get("schema") != 1:
        raise ValueError("expected a reignctl schema 1 snapshot")
    for key in (*METRICS, "mem_total_kib", "unix_ms"):
        if key not in row:
            raise ValueError(f"missing {key}")
        value = row[key]
        if value is None and key in METRICS:
            continue
        if type(value) not in (int, float) or not math.isfinite(value):
            raise ValueError(f"invalid {key}")
        if key not in ("battery_power_mw", "battery_temp_deci_c") and value < 0:
            raise ValueError(f"negative {key}")
    available = row["mem_available_kib"]
    if not row["mem_total_kib"] or available is None:
        raise ValueError("MemTotal and MemAvailable required for comparison")
    if row["mem_total_kib"] - available != row["mem_unavailable_kib"]:
        raise ValueError("inconsistent MemAvailable")
    return row


def load(path):
    rows = []
    with path.open("rb") as stream:
        for line in stream:
            if len(rows) >= 3600 or len(line) > 65536:
                raise ValueError("trace exceeds limits")
            row = decode(line)
            if rows and row["unix_ms"] <= rows[-1]["unix_ms"]:
                raise ValueError("expected increasing timestamps")
            rows.append(row)
    if len(rows) < 2:
        raise ValueError("at least two samples per trace are required")
    return rows


def describe(rows):
    return {
        key: stats(row[key] for row in rows if row[key] is not None)
        for key in METRICS
    }


def compare(baseline, candidate):
    if len(baseline) != len(candidate):
        raise ValueError("different sample counts")
    if len({row["mem_total_kib"] for row in baseline + candidate}) != 1:
        raise ValueError("different MemTotal; check device and reserved memory")
    durations = [rows[-1]["unix_ms"] - rows[0]["unix_ms"] for rows in (baseline, candidate)]
    if max(durations) > min(durations) * 1.1:
        raise ValueError("capture durations differ by more than 10%")
    before, after = describe(baseline), describe(candidate)
    return {
        "duration_ms": durations,
        "baseline": before, "candidate": after,
        "median_delta_candidate_minus_baseline": {
            key: after[key]["median"] - before[key]["median"]
            if before[key]["n"] == after[key]["n"] == len(candidate) else None
            for key in METRICS
        },
    }


def overhead(count, binary):
    elapsed, rows = [], []
    for _ in range(count):
        start = time.perf_counter_ns()
        output = subprocess.check_output([binary, "snapshot"], timeout=5)
        elapsed.append((time.perf_counter_ns() - start) / 1_000_000)
        rows.append(decode(output))
    info = describe(rows)
    return {
        "binary_bytes": binary.stat().st_size,
        "wall_ms_including_spawn": stats(elapsed),
        **{key: info[key] for key in METRICS if key.startswith("self_")},
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="action", required=True)
    benchmark = commands.add_parser("overhead")
    benchmark.add_argument("--count", type=int, default=30)
    benchmark.add_argument("--binary", type=Path, default=BINARY)
    diff = commands.add_parser("compare")
    diff.add_argument("baseline", type=Path)
    diff.add_argument("candidate", type=Path)
    args = parser.parse_args()
    try:
        if args.action == "overhead":
            if not 1 <= args.count <= 1000:
                parser.error("--count must be between 1 and 1000")
            report = overhead(args.count, args.binary.resolve())
        else:
            report = compare(load(args.baseline), load(args.candidate))
        print(json.dumps(report, allow_nan=False, indent=2))
    except (ValueError, OSError, OverflowError, subprocess.SubprocessError) as exc:
        parser.error(str(exc))


if __name__ == "__main__":
    main()
