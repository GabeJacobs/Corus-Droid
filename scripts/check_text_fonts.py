"""Flag new explicit system typography in app UI, relative to HEAD or a base commit."""
from collections import Counter
from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
PATHS = ['app/src/main/java/*.kt']
STYLE = re.compile('\\b(?:FontFamily\\.(?:Default|SansSerif|Serif)|MaterialTheme\\.typography\\.)')


def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT).decode()


def uses(source):
    for number, line in enumerate(source.splitlines(), 1):
        if STYLE.search(line) and not line.strip().startswith("//") and "system-font:" not in line:
            yield number, line.strip()


def main(base):
    changed = git("diff", "--name-only", "--diff-filter=ACMR", "-z", base, "--", *PATHS)
    new = git("ls-files", "--others", "--exclude-standard", "-z", "--", *PATHS)
    tracked = set(git("ls-tree", "-r", "--name-only", "-z", base).split("\0"))
    failures = 0
    for path in sorted(set((changed + new).split("\0")) - {""}):
        before = git("show", f"{base}:{path}") if path in tracked else ""
        previous = Counter(line for _, line in uses(before))
        for number, line in uses((ROOT / path).read_text()):
            if previous[line]:
                previous[line] -= 1
            else:
                print(f"{path}:{number}: use Corus typography for text: {line}")
                failures += 1
    return int(bool(failures))


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "HEAD"))
