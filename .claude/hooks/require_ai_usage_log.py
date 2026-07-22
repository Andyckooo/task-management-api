#!/usr/bin/env python3
"""PreToolUse gate on Bash: blocks a real `git commit` unless docs/AI_USAGE.md is
part of that same commit.

Asks git's index rather than tracking whether the file was edited recently: the
index is what actually decides the commit's contents, so this tests the real rule
from CLAUDE.md -- the log entry lands in the commit it describes -- instead of a
proxy for it. No state is kept between hook runs.
"""
import json
import re
import subprocess
import sys

LOG_FILE = "docs/AI_USAGE.md"

# Anchored at a command boundary, so the words `git commit` inside a quoted
# string or another tool's argument do not trip the gate.
COMMIT_RE = re.compile(r"(?:^|[;&|(]|\n)\s*git\s+commit(?!-graph)\b")

# `-a` / `--all` stages tracked edits at commit time, bypassing the index.
COMMIT_ALL_RE = re.compile(r"\s(?:--all\b|-[a-zA-Z]*a[a-zA-Z]*\b)")


def is_real_commit(command: str) -> bool:
    match = COMMIT_RE.search(command)
    if not match:
        return False
    # Only a --dry-run belonging to *this* invocation makes it a non-commit.
    return "--dry-run" not in command[match.end():]


def git_lists_log(*args: str) -> bool:
    result = subprocess.run(["git", *args], capture_output=True, text=True)
    return LOG_FILE in result.stdout.splitlines()


def log_is_in_commit(command: str) -> bool:
    if git_lists_log("diff", "--cached", "--name-only"):
        return True
    return bool(COMMIT_ALL_RE.search(command)) and git_lists_log("diff", "--name-only")


def main() -> None:
    data = json.load(sys.stdin)
    command = (data.get("tool_input") or {}).get("command") or ""

    if not is_real_commit(command) or log_is_in_commit(command):
        return

    print(json.dumps({
        "hookSpecificOutput": {
            "hookEventName": "PreToolUse",
            "permissionDecision": "deny",
            "permissionDecisionReason": (
                f"Blocked: {LOG_FILE} is not part of this commit. "
                "Run /commit-message first (or /log-ai-usage directly) - it analyzes the "
                f"staged/pending diff (not a past commit), appends the entry and runs "
                f"`git add {LOG_FILE}` so the log lands in this same commit. "
                "Then retry `git commit`."
            ),
        }
    }))


if __name__ == "__main__":
    main()
