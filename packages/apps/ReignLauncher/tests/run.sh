#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
javac -encoding UTF-8 --release 8 -Xlint:all -Werror -d "$work" \
    src/org/reignos/launcher/{AppIndex,HomeLayout}.java tests/HomeTest.java \
    ../ReignMonitor/src/org/reignos/monitor/RootPolicy.java tests/RootPolicyTest.java
java -cp "$work" org.reignos.launcher.HomeTest
java -cp "$work" org.reignos.monitor.RootPolicyTest
