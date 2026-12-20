// SPDX-License-Identifier: Apache-2.0
use super::*;

#[test]
fn fields_are_exact_and_unit_checked() {
    let data = "SwapCached: 55 kB\nCached: 4 kB\n";
    assert_eq!(kib(data, "Cached"), Some(4));
    for invalid in [
        "Cached: 3",
        "Cached: -1 kB",
        "Cached: 15 B",
        "Cached: 2 kB x",
        "Cached: 3 kB\nCached: 4 kB",
    ] {
        assert!(kib(invalid, "Cached").is_none());
    }
}
#[test]
fn memory_handles_missing_and_inconsistent_counters() {
    let mut out = Record(String::new());
    assert!(memory(&mut out, "MemFree: 12 kB").is_err());
    memory(
        &mut out,
        "MemTotal: 14 kB\nMemAvailable: 17 kB\nSwapTotal: 0 kB\nSwapFree: 1 kB",
    )
    .unwrap();
    for key in [
        "mem_available_kib",
        "mem_unavailable_kib",
        "swap_used_kib",
        "mem_free_kib",
    ] {
        assert!(out.0.contains(&format!("\"{key}\":null")));
    }
}
#[test]
fn memory_preserves_reclaimable_estimate() {
    let mut out = Record(String::new());
    memory(&mut out,"MemTotal: 1000 kB\nMemAvailable: 625 kB\nMemFree: 300 kB\nSwapTotal: 15 kB\nSwapFree: 0 kB").unwrap();
    assert!(out.0.contains("\"mem_unavailable_kib\":375"));
    assert!(out.0.contains("\"swap_used_kib\":15"));
}
#[test]
fn psi_rejects_invalid_values_and_handles_field_order() {
    let data = "some avg60=2.3 avg10=3.25\nfull avg10=1.2 total=999";
    assert_eq!(pressure(data, "some", "avg10"), Some(3.25));
    assert_eq!(pressure(data, "full", "avg10"), Some(1.2));
    for invalid in [
        "",
        "partial avg10=15",
        "some avg10=NaN",
        "some avg10=101",
        "some avg10=-7",
    ] {
        assert_eq!(pressure(invalid, "some", "avg10"), None);
    }
}
#[test]
fn signed_net_battery_power() {
    let mut out = Record(String::new());
    battery(&mut out, |name| match name {
        "voltage_now" => Some(4_000_000),
        "current_now" => Some(-1_500_000),
        _ => None,
    });
    assert!(out.0.contains("\"battery_power_mw\":-6000"));
    assert!(out.0.contains("\"battery_temp_deci_c\":null"));
}
#[test]
fn battery_limits_and_overflow() {
    let mut out = Record(String::new());
    battery(&mut out, |_| Some(i64::MAX));
    assert!(out.0.contains("\"battery_power_mw\":null"));
    assert!(out.0.contains("\"battery_capacity_pct\":null"));
}
#[test]
fn sample_bounds() {
    for (n, ms) in [
        ("0", "1000"),
        ("20", "249"),
        ("3601", "250"),
        ("1", "60001"),
        ("-1", "300"),
    ] {
        assert!(parse(&["sample".into(), n.into(), ms.into()]).is_none());
    }
    assert_eq!(
        parse(&["sample".into(), "1".into(), "250".into()]),
        Some(Action::Sample(1, 250))
    );
    assert!(parse(&["snapshot".into(), "extra".into()]).is_none());
}

#[test]
fn frames_exclude_special_and_broken_rows() {
    let log = b"header\n---PROFILEDATA---\nFlags,FrameDeadline,FrameCompleted,IntendedVsync,\n0,9000000,8000000,1000000,\n0,18000000,20000000,10000000,\n0,12,5,5,\n1,12,15,10,\n---PROFILEDATA---\n";
    let summary = frames::analyze(&log[..]).unwrap();
    for expected in [
        "\"frames\":2",
        "\"excluded\":2",
        "\"finished_after_deadline\":1",
        "\"p50_ms\":7,",
        "\"p95_ms\":10,",
    ] {
        assert!(summary.contains(expected), "{summary}");
    }
}

#[test]
fn frames_reject_incomplete_input_and_keep_missing_deadline_null() {
    let log = "---PROFILEDATA---\nFlags,IntendedVsync,FrameCompleted\n0,3,5\n";
    assert!(frames::analyze(log.as_bytes()).is_err());
    assert!(frames::analyze(b"nothing".as_slice()).is_err());
    let log = format!("{log}---PROFILEDATA---\n");
    let summary = frames::analyze(log.as_bytes()).unwrap();
    assert!(summary.contains("\"finished_after_deadline\":null"));
}
