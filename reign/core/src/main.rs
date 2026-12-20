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

const HELP: &str = "reignctl snapshot | sample COUNT INTERVAL_MS | frames < gfxinfo.txt | --help
Read-only JSON Lines. COUNT: 1..3600, INTERVAL_MS: 250..60000.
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

// Only hard-coded field names and typed numbers reach this serializer.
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

fn kib(data: &str, key: &str) -> Option<u64> {
    let mut matching = data
        .lines()
        .filter_map(|line| line.split_once(':'))
        .filter(|(k, _)| *k == key);
    let mut fields = matching.next()?.1.split_whitespace();
    let value = fields.next()?.parse().ok()?;
    (fields.next() == Some("kB") && fields.next().is_none() && matching.next().is_none())
        .then_some(value)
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

fn memory(out: &mut Record, data: &str) -> io::Result<()> {
    let total = kib(data, "MemTotal")
        .filter(|x| *x > 0)
        .ok_or(io::ErrorKind::InvalidData)?;
    let available = kib(data, "MemAvailable").filter(|x| *x <= total);
    out.add("mem_total_kib", Some(total));
    out.add("mem_available_kib", available);
    out.add("mem_unavailable_kib", available.map(|a| total - a));
    for (field, key) in [
        ("mem_free_kib", "MemFree"),
        ("cached_kib", "Cached"),
        ("buffers_kib", "Buffers"),
        ("slab_kib", "Slab"),
        ("slab_reclaimable_kib", "SReclaimable"),
        ("kernel_stack_kib", "KernelStack"),
        ("page_tables_kib", "PageTables"),
        ("shmem_kib", "Shmem"),
        ("swap_total_kib", "SwapTotal"),
        ("swap_free_kib", "SwapFree"),
    ] {
        out.add(field, kib(data, key));
    }
    out.add(
        "swap_used_kib",
        kib(data, "SwapTotal")
            .zip(kib(data, "SwapFree"))
            .and_then(|(total, free)| total.checked_sub(free)),
    );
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

fn snapshot() -> io::Result<String> {
    let mut out = Record(String::from("{\"schema\":1"));
    out.add(
        "unix_ms",
        SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .ok()
            .map(|t| t.as_millis()),
    );
    memory(&mut out, &read("/proc/meminfo")?)?;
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
    battery(&mut out, |name| {
        read(&format!("/sys/class/power_supply/battery/{name}"))
            .ok()?
            .trim()
            .parse()
            .ok()
    });
    let smaps = read("/proc/self/smaps_rollup").unwrap_or_default();
    out.add("self_pss_kib", kib(&smaps, "Pss"));
    out.add("self_rss_kib", kib(&smaps, "Rss"));
    out.add(
        "self_uss_kib",
        kib(&smaps, "Private_Clean")
            .zip(kib(&smaps, "Private_Dirty"))
            .and_then(|(a, b)| a.checked_add(b)),
    );
    out.0.push('}');
    Ok(out.0)
}

#[derive(Debug, PartialEq)]
enum Action {
    Help,
    Frames,
    Sample(u32, u64),
}

fn parse(args: &[String]) -> Option<Action> {
    match args {
        [a] if a == "--help" || a == "-h" => Some(Action::Help),
        [a] if a == "frames" => Some(Action::Frames),
        [a] if a == "snapshot" => Some(Action::Sample(1, 0)),
        [a, count, interval] if a == "sample" => {
            let count = count.parse().ok()?;
            let interval = interval.parse().ok()?;
            ((1..=3600).contains(&count) && (250..=60000).contains(&interval))
                .then_some(Action::Sample(count, interval))
        }
        _ => None,
    }
}

fn run(action: Action) -> io::Result<()> {
    let mut stdout = io::stdout().lock();
    match action {
        Action::Frames => writeln!(stdout, "{}", frames::analyze(io::stdin().lock())?)?,
        Action::Help => writeln!(stdout, "{HELP}")?,
        Action::Sample(n, interval) => {
            for i in 0..n {
                let start = Instant::now();
                writeln!(stdout, "{}", snapshot()?)?;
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
