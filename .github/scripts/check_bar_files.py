"""Fails if a pull request changes any of the bank's bar files.

The bar is what every change is measured against. It changes only through
the bank's own process, never inside a delivery pull request.
Reads the changed paths, one per line, from stdin.
"""
import os
import sys

BAR = [
    "legacy/",                          # the legacy programs and their golden master
    "docs/modernisation-standard.md",
    ".github/CODEOWNERS",
    ".github/pull_request_template.md",
    ".github/scripts/",
    ".github/workflows/legacy.yml",
    ".github/workflows/platform.yml",
    ".github/workflows/statements.yml",
    ".github/workflows/change-record.yml",
    ".github/workflows/bar-guard.yml",
]


def is_bar(path):
    return any(path == p or (p.endswith("/") and path.startswith(p)) for p in BAR)


def main():
    changed = sorted({line.strip() for line in sys.stdin if line.strip()})
    hits = [p for p in changed if is_bar(p)]
    lines = [f"Changed files: {len(changed)}. Bar files changed: {len(hits)}."]
    lines += [f"- ❌ `{p}`" for p in hits]
    report = "\n".join(lines)
    print(report)
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        with open(summary, "a") as f:
            f.write("### Bar files\n\n" + report + "\n")
    sys.exit(1 if hits else 0)


if __name__ == "__main__":
    main()
