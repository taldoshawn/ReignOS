// SPDX-License-Identifier: Apache-2.0
use super::*;

#[test]
fn fields_are_exact_and_unit_checked() {
    let data = "SwapCached: 55 kB\nCached: 4 kB\n";
    assert_eq!(
        kib_fields(data, ["Cached", "SwapCached", "Missing"]),
        [Some(4), Some(55), None]
    );
    for invalid in [
        "Cached: 3",
        "Cached: -1 kB",
        "Cached: 15 B",
        "Cached: 2 kB x",
        "Cached: 3 kB\nCached: 4 kB",
        "Cached: 3 B\nCached: 4 kB",
        "Cached: 1 kB\nCached: 2 kB\nCached: 3 kB",
        "Cached: 18446744073709551616 kB",
    ] {
        assert_eq!(kib_fields(invalid, ["Cached"]), [None]);
    }
}
#[test]
fn memory_handles_missing_and_inconsistent_counters() {
    let mut out = Record(String::new());
    assert!(memory(&mut out, "MemFree: 12 kB", false).is_err());
    assert!(memory(&mut out, "MemTotal: 0 kB", true).is_err());
    assert!(memory(&mut out, "MemTotal: 12 kB\nMemTotal: 12 kB", true).is_err());
    memory(
        &mut out,
        "MemTotal: 14 kB\nMemAvailable: 17 kB\nSwapTotal: 0 kB\nSwapFree: 1 kB",
        true,
    )
    .unwrap();
    for key in [
        "mem_available_kib",
        "mem_unavailable_kib",
        "swap_used_kib",
        "mem_free_kib",
        "target_both",
        "kernel_reclaimable_kib",
    ] {
        assert!(out.0.contains(&format!("\"{key}\":null")));
    }
}
#[test]
fn memory_preserves_reclaimable_estimate() {
    let mut out = Record(String::new());
    let raw = "MemTotal: 1000 kB\nMemAvailable: 625 kB\nMemFree: 300 kB\n\
               SwapTotal: 15 kB\nSwapFree: 0 kB";
    memory(&mut out, raw, false).unwrap();
    assert!(out.0.contains("\"mem_unavailable_kib\":375"));
    assert!(out.0.contains("\"swap_used_kib\":15"));
    assert!(!out.0.contains("target_"));
}

#[test]
fn budget_compares_decimal_bytes_without_rounding_towards_a_pass() {
    for (available, unavailable, enough, within, short, over) in [
        (1_953_125_u64, 976_562_u64, true, true, 0, 0),
        (1_953_124, 976_562, false, true, 1, 0),
        (1_953_125, 976_563, true, false, 0, 1),
        (1_953_124, 976_563, false, false, 1, 1),
    ] {
        let mut out = Record(String::new());
        let raw = format!(
            "MemTotal: {} kB\nMemAvailable: {available} kB\nMemFree: 100 kB\n\
             KReclaimable: 24 kB\nSReclaimable: 12 kB",
            available + unavailable
        );
        memory(&mut out, &raw, true).unwrap();
        for key in [
            format!("\"target_available_2gb\":{enough}"),
            format!("\"target_unavailable_1gb\":{within}"),
            format!("\"target_both\":{}", enough && within),
            format!("\"available_shortfall_kib\":{short},"),
            format!("\"unavailable_excess_kib\":{over},"),
            format!("\"estimated_unavailable_kib\":{unavailable},"),
        ] {
            assert!(out.0.contains(&key), "{}", out.0);
        }
        assert!(out.0.contains("\"kernel_reclaimable_kib\":24"));
        assert!(out.0.contains("\"slab_reclaimable_kib\":12"));
    }
}

#[test]
fn no_estimate_from_free_or_cache_when_available_is_missing() {
    let mut out = Record(String::new());
    memory(
        &mut out,
        "MemTotal: 3145728 kB\nMemFree: 2097152 kB\nCached: 102400 kB",
        true,
    )
    .unwrap();
    for key in [
        "target_available_2gb",
        "target_unavailable_1gb",
        "target_both",
        "available_shortfall_kib",
        "unavailable_excess_kib",
        "estimated_unavailable_kib",
    ] {
        assert!(out.0.contains(&format!("\"{key}\":null")));
    }
}

#[test]
fn memory_cli_bounds_and_defaults() {
    assert_eq!(parse(&["memory".into()]), Some(Action::Memory(1, 0)));
    assert_eq!(
        parse(&["memory".into(), "3600".into(), "60000".into()]),
        Some(Action::Memory(3600, 60000))
    );
    assert!(parse(&["memory".into(), "1".into()]).is_none());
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
        assert!(parse(&["memory".into(), n.into(), ms.into()]).is_none());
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

#[test]
fn frames_exclude_impossible_duration_without_hiding_slow_frames() {
    // The API 35 launcher dump contained a corrupted completion timestamp.
    let log = "Uptime: 61011 Realtime: 61011\n---PROFILEDATA---\n\
               Flags,IntendedVsync,FrameCompleted,FrameDeadline\n\
               0,52762549892,72904454231818944,52779216558\n\
               0,1000000000,12000000000,1016000000\n\
               0,61010999999,61014999999,61015999999\n---PROFILEDATA---\n";
    let summary = frames::analyze(log.as_bytes()).unwrap();
    for field in [
        "\"frames\":2,",
        "\"excluded\":1,",
        "\"beyond_uptime\":1,",
        "\"with_deadline\":2,",
        "\"finished_after_deadline\":1,",
        "\"p95_ms\":11000,",
    ] {
        assert!(summary.contains(field), "{summary}");
    }
}

#[test]
fn frames_check_optional_uptime_without_overflow() {
    let section =
        "---PROFILEDATA---\nFlags,IntendedVsync,FrameCompleted\n0,3,4000005\n---PROFILEDATA---\n";
    assert!(frames::analyze(format!("Uptime: 1\n{section}").as_bytes()).is_err());
    for header in ["", "Uptime: invalid", "Uptime: 9223372036854775807"] {
        let log = format!("Uptime: 1\n{section}{header}\n{section}");
        if header.is_empty() {
            assert!(frames::analyze(log.as_bytes()).is_err());
        } else {
            let summary = frames::analyze(log.as_bytes()).unwrap();
            assert!(summary.contains("\"beyond_uptime\":1,"));
        }
    }
}
