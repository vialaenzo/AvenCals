"""Download the Material Symbols Rounded SVGs (fill 0 and fill 1) of every icon
the Android app uses into a cache directory, for generate.py.

usage (from the repo root):
  python3 scripts/android_icons/fetch_symbols.py . <cache dir> scripts/android_icons/overrides.txt

Prints the icons it could not find: add their Material Symbols name to
overrides.txt and run it again.
"""
import os
import re
import sys
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

root, out, overrides_file = Path(sys.argv[1]), sys.argv[2], sys.argv[3]
os.makedirs(out, exist_ok=True)

OVERRIDES = {}
for line in open(overrides_file):
    line = line.strip()
    if line and not line.startswith("#"):
        k, v = line.split()
        OVERRIDES[k] = v


def snake(name: str) -> str:
    if name in OVERRIDES:
        return OVERRIDES[name]
    s = re.sub(r"(?<=[a-z0-9])(?=[A-Z])", "_", name)
    s = re.sub(r"(?<=[A-Za-z])(?=[0-9])", "_", s)
    return s.lower()


USE = re.compile(r"(?<![A-Za-z0-9_])(?:Aven)?Icons\.(?:AutoMirrored\.)?(?:Filled|Outlined|Default)\.([A-Za-z0-9_]+)")
names = sorted({m for p in (root / "android/app/src").rglob("*.kt") for m in USE.findall(p.read_text())})

BASE = "https://raw.githubusercontent.com/google/material-design-icons/master/symbols/web/{n}/materialsymbolsrounded/{n}{f}_24px.svg"


def fetch(name):
    n = snake(name)
    res = []
    for fill, suffix in (("fill0", ""), ("fill1", "_fill1")):
        path = f"{out}/{n}_{fill}.svg"
        if os.path.exists(path):
            res.append(True)
            continue
        try:
            with urllib.request.urlopen(BASE.format(n=n, f=suffix), timeout=30) as r:
                open(path, "wb").write(r.read())
            res.append(True)
        except Exception:
            res.append(False)
    return name, n, res


with ThreadPoolExecutor(16) as ex:
    results = list(ex.map(fetch, names))

missing = [(name, n, r) for name, n, r in results if not all(r)]
print(f"{len(names)} icons, {len(missing)} missing")
for name, n, r in missing:
    print(f"  {name} -> {n} {r}")
sys.exit(1 if missing else 0)
