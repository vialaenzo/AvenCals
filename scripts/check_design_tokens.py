#!/usr/bin/env python3
"""Guard the design-system color tokens (docs/design-system/, step 1).

1. The generated files (web/app/css/tokens.css, AvenTokens.kt) match
   docs/design-system/tokens/ (runs `design_tokens.py --check`).
2. Web: no color literal in web/app/css/main.css outside the brand-mark block,
   and every `var(--x)` used by the CSS or the views is defined somewhere (or
   carries a fallback).
3. Android: no new `Color(0x…)` outside ui/theme/. The files that still carry
   literals are pinned with their current count; lowering a count is welcome,
   raising one (or adding a file) fails.

Run from anywhere; stdlib only.
"""

from __future__ import annotations

import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
WEB = ROOT / "web/app"
MAIN_CSS = WEB / "css/main.css"
TOKENS_CSS = WEB / "css/tokens.css"
KOTLIN_SRC = ROOT / "android/app/src/main/java"

# Brand-mark values are logo colors pinned by check_brand_tokens.py, not UI roles.
BRAND_PROPS = re.compile(r"^\s*--(brand-peach|mark-[a-z-]+):")
HEX = re.compile(r"#[0-9a-fA-F]{3,8}\b")
VAR_USE = re.compile(r"var\(\s*--([a-zA-Z0-9-]+)\s*(,)?")
VAR_DEF = re.compile(r"(?<![a-zA-Z0-9-])--([a-zA-Z0-9-]+)\s*:")
JS_SET = re.compile(r"setProperty\(\s*['\"]--([a-zA-Z0-9-]+)")

# Android files allowed to keep color literals, with their count at step 1.
KOTLIN_LITERAL_BASELINE = {
    "app/chompass/ui/components/ChompassMark.kt": 2,  # brand mark
    "app/chompass/ui/settings/SettingsPrimitives.kt": 6,  # icon bubbles, step 9 (R18)
    "app/chompass/widget/WidgetTheme.kt": 17,  # Glance widgets, step 10 (R20)
    "com/health/openscale/core/data/Enums.kt": 4,  # vendored openScale code
}

failures: list[str] = []


def strip_css_comments(text: str) -> str:
    return re.sub(r"/\*.*?\*/", lambda m: "\n" * m.group(0).count("\n"), text, flags=re.S)


def check_generated() -> None:
    result = subprocess.run(
        [sys.executable, str(ROOT / "scripts/design_tokens.py"), "--check"],
        capture_output=True,
        text=True,
    )
    if result.returncode != 0:
        failures.append("generated tokens are stale or invalid:\n" + (result.stdout + result.stderr).strip())


def check_web_literals() -> None:
    for number, line in enumerate(strip_css_comments(MAIN_CSS.read_text()).splitlines(), start=1):
        if BRAND_PROPS.match(line):
            continue
        for literal in HEX.findall(line):
            failures.append(f"main.css:{number}: color literal {literal} (use a role from tokens.css)")


def check_web_variables() -> None:
    css = strip_css_comments(MAIN_CSS.read_text())
    sources = [css, TOKENS_CSS.read_text()]
    views = [p for p in (WEB / "src").rglob("*.js") if "__tests__" not in p.parts]
    views += [WEB / "index.html", WEB / "demo.html"]
    texts = {p: p.read_text() for p in views}
    defined: set[str] = set()
    for text in sources + list(texts.values()):
        defined.update(VAR_DEF.findall(text))
        defined.update(JS_SET.findall(text))
    uses = [("main.css", css)] + [(str(p.relative_to(WEB)), t) for p, t in texts.items()]
    for label, text in uses:
        for name, fallback in VAR_USE.findall(text):
            if name not in defined and not fallback:
                failures.append(f"{label}: var(--{name}) is never defined")


def check_kotlin_literals() -> None:
    for path in sorted(KOTLIN_SRC.rglob("*.kt")):
        relative = path.relative_to(KOTLIN_SRC).as_posix()
        if relative.startswith("app/chompass/ui/theme/"):
            continue
        count = path.read_text().count("Color(0x")
        allowed = KOTLIN_LITERAL_BASELINE.get(relative, 0)
        if count > allowed:
            failures.append(
                f"{relative}: {count} Color(0x…) literal(s), {allowed} allowed "
                "(read a role from AvenTheme.colors or MaterialTheme.colorScheme)"
            )


def main() -> int:
    check_generated()
    check_web_literals()
    check_web_variables()
    check_kotlin_literals()
    if failures:
        print("Design tokens check failed:")
        for failure in dict.fromkeys(failures):
            print(f"  - {failure}")
        return 1
    print("Design tokens OK (generated files, web literals and variables, Kotlin literals)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
