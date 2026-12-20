// SPDX-License-Identifier: Apache-2.0
//! Read Android HWUI FrameStats by column name. No assumption of fixed refresh rate.
use super::Record;
use std::io::{self, Read};

const MAX_BYTES: u64 = 4 * 1024 * 1024;

fn invalid(msg: &str) -> io::Error {
    io::Error::new(io::ErrorKind::InvalidData, msg)
}

pub fn analyze(input: impl Read) -> io::Result<String> {
    let mut raw = String::new();
    input.take(MAX_BYTES + 1).read_to_string(&mut raw)?;
    if raw.len() as u64 > MAX_BYTES {
        return Err(invalid("FrameStats exceeds 4 MiB"));
    }
    let mut durations = Vec::new();
    let (mut rejected, mut deadlines, mut late) = (0u32, 0u32, 0u32);
    let mut uptime_ns = None;
    let mut beyond_uptime = 0u32;
    let mut section = false;
    let mut columns = None;
    for line in raw.lines().map(str::trim) {
        if line == "---PROFILEDATA---" {
            section = !section;
            columns = None;
            continue;
        }
        // gfxinfo reports milliseconds, HWUI timestamps are nanoseconds. A
        // duration cannot exceed the entire uptime. Do not cap slow frames
        // by refresh rate or compare absolute end times to the dump start.
        if !section {
            if let Some(header) = line.strip_prefix("Uptime:") {
                uptime_ns = header
                    .split_whitespace()
                    .next()
                    .and_then(|s| s.parse::<i64>().ok())
                    .filter(|&ms| ms > 0)
                    .and_then(|ms| ms.checked_add(1))
                    .and_then(|ms| ms.checked_mul(1_000_000));
            }
            continue;
        }
        if line.is_empty() {
            continue;
        }
        let fields: Vec<_> = line.split(',').take(96).map(str::trim).collect();
        let Some((flags, start, end, deadline)) = columns else {
            let index = |key| fields.iter().position(|v| *v == key);
            let required = |key| index(key).ok_or_else(|| invalid("missing FrameStats column"));
            columns = Some((
                required("Flags")?,
                required("IntendedVsync")?,
                required("FrameCompleted")?,
                index("FrameDeadline"),
            ));
            continue;
        };
        let read = |i: usize| fields.get(i)?.parse::<i64>().ok();
        let (Some(0), Some(begin), Some(finish)) = (read(flags), read(start), read(end)) else {
            rejected += 1;
            continue;
        };
        if begin <= 0 || finish <= begin || finish == i64::MAX {
            rejected += 1;
            continue;
        }
        if uptime_ns.is_some_and(|bound| finish - begin > bound) {
            rejected += 1;
            beyond_uptime += 1;
            continue;
        }
        if let Some(limit) = deadline
            .and_then(read)
            .filter(|v| *v > begin && *v != i64::MAX)
        {
            deadlines += 1;
            late += u32::from(finish > limit);
        }
        durations.push(finish - begin);
    }
    if section || durations.is_empty() {
        return Err(invalid("incomplete FrameStats or no eligible HWUI frames"));
    }
    durations.sort_unstable();
    let n = durations.len();
    let mut out = Record(String::from("{\"schema\":1,\"source\":\"hwui\""));
    out.add("frames", Some(n));
    out.add("excluded", Some(rejected));
    out.add("beyond_uptime", Some(beyond_uptime));
    out.add("with_deadline", Some(deadlines));
    out.add("finished_after_deadline", (deadlines != 0).then_some(late));
    for (key, p) in [("p50_ms", 50), ("p95_ms", 95), ("p99_ms", 99)] {
        out.add(key, Some(durations[(n * p).div_ceil(100) - 1] as f64 / 1e6));
    }
    out.0.push('}');
    Ok(out.0)
}
