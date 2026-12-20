#!/usr/bin/env python3
"""Read-only cross-account status check, without changing branches or starting jobs."""
from pathlib import Path
import json
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
REPO = "taldoshawn/ReignOS"
DOCS = "AGENTS HANDOFF PROGRESS ARCHITECTURE TASKS DECISIONS KNOWN_ISSUES BUILD".split()


def command(*args):
    return subprocess.check_output(args, cwd=ROOT, text=True, timeout=90).strip()


def pending(runs, handoff):
    """Find unfinished work and unrecorded failures in the history window."""
    for run in runs:
        if run["status"] != "completed":
            yield "acompanhar", run
        elif run["conclusion"] != "success" and not re.search(r"(?<!\d)" + str(run["databaseId"]) + r"(?!\d)", handoff):
            yield "conferir histórico", run


def actions():
    def query(limit, *filters):
        return json.loads(command("gh", "run", "list", "--repo", REPO, "--limit", str(limit),
                                  "--branch", "main", "--json",
                                  "databaseId,workflowName,headSha,status,conclusion,url", *filters))

    recent = query(20)
    # Long kernel jobs can leave the recent window during quick component tests.
    by_id = {r["databaseId"]: r for r in recent}
    for path in sorted((ROOT / ".github/workflows").glob("*.yml")):
        name = path.read_text().splitlines()[0].removeprefix("name: ").strip()
        if not any(r["workflowName"] == name for r in recent):
            for run in query(1, "--workflow", path.name):
                by_id[run["databaseId"]] = run
    for status in ("in_progress", "queued"):
        for run in query(100, "--status", status):
            by_id[run["databaseId"]] = run
    return list(by_id.values())


def main():
    docs = {key: (ROOT / (key + ".md")).read_text() for key in DOCS}
    print(docs["HANDOFF"].split("# Retomada")[0], flush=True)
    remote = command("git", "remote", "get-url", "origin")
    if not re.fullmatch(r"(?:https://github.com/|git@github.com:)taldoshawn/ReignOS(?:\.git)?", remote, re.I):
        sys.exit("Origin diferente do projeto. Verifique a pasta.")
    print(command("git", "status", "-sb"))
    print(command("git", "log", "-8", "--oneline"))
    head = command("git", "rev-parse", "HEAD")
    main_sha = command("git", "ls-remote", "--exit-code", "origin", "refs/heads/main").split()[0]
    print("main remota", main_sha)
    runs = actions()
    seen = set()
    for run in runs:
        name = run["workflowName"]
        if name not in seen:
            print(name, run["headSha"][:10], run["conclusion"] or run["status"], run["url"])
            seen.add(name)
    history = "\n".join(docs.values()) + (ROOT / "docs/TEST_RESULTS.md").read_text()
    for label, run in pending(runs, history):
        print(label, run["url"])
    if head != main_sha or command("git", "status", "--porcelain") or command("git", "branch", "--show-current") != "main":
        sys.exit("Reconcilie a árvore local e main sem descartar alterações antes de editar.")


if __name__ == "__main__":
    try:
        main()
    except (OSError, subprocess.SubprocessError, ValueError) as exc:
        sys.exit(f"Não foi possível conferir a retomada: {exc}")
