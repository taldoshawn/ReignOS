#!/usr/bin/env bash
# SPDX-License-Identifier: Apache-2.0
set -euo pipefail
cd "$(dirname "$0")/../reign/core"
export CARGO_TARGET_DIR="$PWD/target"
cargo fmt -- --check
cargo clippy --offline --locked --all-targets -- -D warnings
cargo test --offline --locked
cargo build --offline --locked --release
python3 - <<'PY'
import json
import subprocess
import runpy

exe = "target/release/reignctl"
for args, count in [(["snapshot"], 1), (["sample", "2", "250"], 2)]:
    lines = subprocess.check_output([exe, *args], timeout=5).splitlines()
    assert len(lines) == count
    for line in lines:
        sample = json.loads(line)
        assert sample["schema"] == 1 and sample["mem_total_kib"] > 0
        if sample["mem_available_kib"] is not None:
            assert sample["mem_total_kib"] == sample["mem_available_kib"] + sample["mem_unavailable_kib"]
        assert "psi_some_avg10_pct" in sample and "battery_power_mw" in sample
for args in [[], ["sample", "5000", "10"], ["snapshot", "/etc/passwd"]]:
    result = subprocess.run([exe, *args], capture_output=True, timeout=2)
    assert result.returncode == 2 and result.stderr and not result.stdout
bench = runpy.run_path("../../scripts/rust-benchmark.py")
rows = [bench["decode"](line) for line in lines]
comparison = bench["compare"](rows, rows)
delta = comparison["median_delta_candidate_minus_baseline"]
assert delta["mem_available_kib"] == 0
assert bench["stats"]([1, 4, 3, 2]) == {"n": 4, "median": 2.5, "p95": 4}
try:
    bench["compare"](rows, rows[:-1])
except ValueError:
    pass
else:
    raise AssertionError("accepted different sample counts")
print("reignctl: host CLI, JSON and benchmark checks passed")
PY
sha256sum target/release/reignctl
