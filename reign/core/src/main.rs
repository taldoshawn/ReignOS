// SPDX-License-Identifier: Apache-2.0
//! One-shot, read-only Linux/Android diagnostics.
#![forbid(unsafe_code)]

use std::{
    env,
    fmt::{self, Write as _},
    fs::File,
    io::{self, Read, Write},
    process::ExitCode,
    thread,
    time::{Duration, Instant, SystemTime, UNIX_EPOCH},
};

mod frames;

const HELP: &str = "reignctl snapshot | sample COUNT INTERVAL_MS | memory [COUNT INTERVAL_MS] | frames < gfxinfo.txt | --help
Read-only JSON Lines. COUNT: 1..3600, INTERVAL_MS: 250..60000.
memory: compare MemAvailable and estimated unavailable RAM with 2 GB minimum and 1 GB maximum (decimal).
Unavailable optional measurements are null.";
const LIMIT: u64 = 64 * 1024;

fn read(path: &str) -> io::Result<String> {
    let mut data = String::new();
    File::open(path)?
        .take(LIMIT + 1)
        .read_to_string(&mut data)?;
    if data.len() as u64 > LIMIT {
        Err(io::ErrorKind::InvalidData.into())
    } else {
        Ok(data)
    }
}

// Only hard-coded field names and typed numbers or booleans reach this serializer.
struct Record(String);
impl Record {
    fn add(&mut self, key: &'static str, value: Option<impl fmt::Display>) {
        write!(self.0, ",\"{}\":", key).unwrap();
        match value {
            Some(number) => write!(self.0, "{number}").unwrap(),
            None => self.0.push_str("null"),
        }
    }
}

// Linux procfs spells KiB as "kB". Scan each sample once, without a heap map.
fn kib_fields<const N: usize>(data: &str, keys: [&str; N]) -> [Option<u64>; N] {
    let mut values = [None; N];
    let mut seen = [false; N];
    for (key, raw) in data.lines().filter_map(|line| line.split_once(':')) {
        let Some(i) = keys.iter().position(|&name| name == key) else {
            continue;
        };
        let mut fields = raw.split_ascii_whitespace();
        values[i] = match (seen[i], fields.next(), fields.next(), fields.next()) {
            (false, Some(value), Some("kB"), None) => value.parse().ok(),
            _ => None,
        };
        seen[i] = true;
    }
    values
}

fn pressure(data: &str, mode: &str, key: &str) -> Option<f64> {
    let mut words = data
        .lines()
        .map(str::split_whitespace)
        .find(|fields| fields.clone().next() == Some(mode))?;
    let value = words
        .find_map(|word| word.split_once('=').filter(|(k, _)| *k == key))?
        .1
        .parse::<f64>()
        .ok()?;
    (0.0..=100.0).contains(&value).then_some(value)
}

// The budgets are decimal GB, whereas procfs has a resolution of 1024 bytes.
// Round the lower bound up and the upper bound down, never towards a pass.
fn budgets(out: &mut Record, available: Option<u64>, unavailable: Option<u64>) {
    const MIN_AVAILABLE: u64 = 2_000_000_000_u64.div_ceil(1024);
    const MAX_UNAVAILABLE: u64 = 1_000_000_000 / 1024;
    let enough = available.map(|v| v >= MIN_AVAILABLE);
    let within = unavailable.map(|v| v <= MAX_UNAVAILABLE);
    out.add("estimated_unavailable_kib", unavailable);
    out.add("target_available_2gb", enough);
    out.add("target_unavailable_1gb", within);
    out.add("target_both", enough.zip(within).map(|(a, b)| a && b));
    out.add(
        "available_shortfall_kib",
        available.map(|v| MIN_AVAILABLE.saturating_sub(v)),
    );
    out.add(
        "unavailable_excess_kib",
        unavailable.map(|v| v.saturating_sub(MAX_UNAVAILABLE)),
    );
}

fn memory(out: &mut Record, data: &str, check_targets: bool) -> io::Result<()> {
    let fields = [
        ("mem_total_kib", "MemTotal"),
        ("mem_available_kib", "MemAvailable"),
        ("swap_total_kib", "SwapTotal"),
        ("swap_free_kib", "SwapFree"),
        ("mem_free_kib", "MemFree"),
        ("cached_kib", "Cached"),
        ("buffers_kib", "Buffers"),
        ("slab_kib", "Slab"),
        ("slab_reclaimable_kib", "SReclaimable"),
        ("kernel_stack_kib", "KernelStack"),
        ("page_tables_kib", "PageTables"),
        ("shmem_kib", "Shmem"),
        ("anon_pages_kib", "AnonPages"),
        ("active_file_kib", "Active(file)"),
        ("inactive_file_kib", "Inactive(file)"),
        ("unevictable_kib", "Unevictable"),
        ("slab_unreclaimable_kib", "SUnreclaim"),
        // KReclaimable includes SReclaimable. Do not add either to MemAvailable.
        ("kernel_reclaimable_kib", "KReclaimable"),
    ];
    let mut values = kib_fields(data, fields.map(|(_, key)| key));
    let [total, available, swap_total, swap_free, ..] = &mut values;
    let total = total.filter(|x| *x > 0).ok_or(io::ErrorKind::InvalidData)?;
    *available = available.filter(|x| *x <= total);
    let unavailable = available.map(|a| total - a);
    if check_targets {
        budgets(out, *available, unavailable);
    }
    out.add("mem_unavailable_kib", unavailable);
    out.add(
        "swap_used_kib",
        swap_total
            .zip(*swap_free)
            .and_then(|(total, free)| total.checked_sub(free)),
    );
    for ((field, _), value) in fields.into_iter().zip(values) {
        out.add(field, value);
    }
    Ok(())
}

fn battery(out: &mut Record, mut read_value: impl FnMut(&str) -> Option<i64>) {
    let uv = read_value("voltage_now").filter(|v| *v > 0);
    let ua = read_value("current_now");
    out.add("battery_voltage_uv", uv);
    out.add("battery_current_ua", ua);
    // Net battery power. Preserve the sign reported by this particular driver.
    out.add(
        "battery_power_mw",
        uv.zip(ua)
            .and_then(|(v, i)| v.checked_mul(i))
            .map(|p| p / 1_000_000_000),
    );
    out.add("battery_temp_deci_c", read_value("temp"));
    out.add(
        "battery_capacity_pct",
        read_value("capacity").filter(|c| (0..=100).contains(c)),
    );
}

fn snapshot(out: &mut Record, memory_only: bool) -> io::Result<()> {
    out.0.clear();
    out.0.push_str("{\"schema\":1");
    if memory_only {
        out.0.push_str(",\"source\":\"memory\"");
    }
    out.add(
        "unix_ms",
        SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .ok()
            .map(|t| t.as_millis()),
    );
    memory(out, &read("/proc/meminfo")?, memory_only)?;
    let psi = read("/proc/pressure/memory").unwrap_or_default();
    for (field, mode, key) in [
        ("psi_some_avg10_pct", "some", "avg10"),
        ("psi_full_avg10_pct", "full", "avg10"),
        ("psi_some_avg60_pct", "some", "avg60"),
        ("psi_full_avg60_pct", "full", "avg60"),
        ("psi_some_avg300_pct", "some", "avg300"),
        ("psi_full_avg300_pct", "full", "avg300"),
    ] {
        out.add(field, pressure(&psi, mode, key));
    }
    let zram = read("/sys/block/zram0/mm_stat").unwrap_or_default();
    let mut values = zram.split_whitespace();
    for field in [
        "zram0_original_bytes",
        "zram0_compressed_bytes",
        "zram0_physical_bytes",
    ] {
        out.add(field, values.next().and_then(|s| s.parse::<u64>().ok()));
    }
    let stats = read("/proc/vmstat").unwrap_or_default();
    for key in ["pgmajfault", "pswpin", "pswpout", "oom_kill"] {
        out.add(
            key,
            stats.lines().find_map(|l| {
                let (name, value) = l.split_once(' ')?;
                (name == key).then(|| value.trim().parse::<u64>().ok())?
            }),
        );
    }
    // Keep schema 1 compatible with rust-benchmark.py without polling battery
    // drivers on a memory-only run.
    battery(out, |name| {
        if memory_only {
            return None;
        }
        read(&format!("/sys/class/power_supply/battery/{name}"))
            .ok()?
            .trim()
            .parse()
            .ok()
    });
    let smaps = read("/proc/self/smaps_rollup").unwrap_or_default();
    let [pss, rss, clean, dirty] =
        kib_fields(&smaps, ["Pss", "Rss", "Private_Clean", "Private_Dirty"]);
    out.add("self_pss_kib", pss);
    out.add("self_rss_kib", rss);
    out.add(
        "self_uss_kib",
        clean.zip(dirty).and_then(|(a, b)| a.checked_add(b)),
    );
    out.0.push('}');
    Ok(())
}

#[derive(Debug, PartialEq)]
enum Action {
    Help,
    Frames,
    Sample(u32, u64),
    Memory(u32, u64),
}

fn parse(args: &[String]) -> Option<Action> {
    match args {
        [a] if a == "--help" || a == "-h" => Some(Action::Help),
        [a] if a == "frames" => Some(Action::Frames),
        [a] if a == "snapshot" => Some(Action::Sample(1, 0)),
        [a] if a == "memory" => Some(Action::Memory(1, 0)),
        [a, count, interval] if a == "sample" || a == "memory" => {
            let count = count.parse().ok()?;
            let interval = interval.parse().ok()?;
            if !(1..=3600).contains(&count) || !(250..=60000).contains(&interval) {
                return None;
            }
            Some(if a == "memory" {
                Action::Memory(count, interval)
            } else {
                Action::Sample(count, interval)
            })
        }
        _ => None,
    }
}

fn run(action: Action) -> io::Result<()> {
    let mut stdout = io::stdout().lock();
    match action {
        Action::Frames => writeln!(stdout, "{}", frames::analyze(io::stdin().lock())?)?,
        Action::Help => writeln!(stdout, "{HELP}")?,
        Action::Sample(n, interval) | Action::Memory(n, interval) => {
            let mut out = Record(String::with_capacity(2048));
            for i in 0..n {
                let start = Instant::now();
                snapshot(&mut out, matches!(action, Action::Memory(..)))?;
                writeln!(stdout, "{}", out.0)?;
                stdout.flush()?;
                if i + 1 < n {
                    thread::sleep(Duration::from_millis(interval).saturating_sub(start.elapsed()));
                }
            }
        }
    }
    Ok(())
}

fn main() -> ExitCode {
    let Some(action) = env::args_os()
        .skip(1)
        .map(|a| a.into_string().ok())
        .collect::<Option<Vec<_>>>()
        .and_then(|args| parse(&args))
    else {
        eprintln!("{HELP}");
        return ExitCode::from(2);
    };
    match run(action) {
        Ok(()) => ExitCode::SUCCESS,
        Err(e) if e.kind() == io::ErrorKind::BrokenPipe => ExitCode::SUCCESS,
        Err(e) => {
            eprintln!("reignctl: diagnostic failed: {e}");
            ExitCode::FAILURE
        }
    }
}

#[cfg(test)]
mod tests;
