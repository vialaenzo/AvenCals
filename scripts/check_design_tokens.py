#!/usr/bin/env python3
"""Guard the design-system tokens (docs/design-system/, steps 1 and 2).

1. The generated files (web/app/css/tokens.css, AvenTokens.kt) match
   docs/design-system/tokens/ (runs `design_tokens.py --check`).
2. Web: no color literal in web/app/css/main.css outside the brand-mark block,
   and every `var(--x)` used by the CSS or the views is defined somewhere (or
   carries a fallback).
3. Android: no new `Color(0x…)` outside ui/theme/. The files that still carry
   literals are pinned with their current count; lowering a count is welcome,
   raising one (or adding a file) fails.
4. Type (step 2): every `font-size` of main.css and of the views' inline styles
   reads a `--t-<style>-size` token (icon glyphs, emoji and SVG user units are
   marked `/* glyph: … */`), and `font:` is `inherit` or a `--t-<style>`. On
   Android no `fontSize = N.sp` outside ui/theme/ (read `AvenType`), with the
   same per-file baseline as the color literals.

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

FONT_SIZE = re.compile(r"font-size\s*:\s*([^;\"'`}]+)")
FONT_SHORTHAND = re.compile(r"(?<![-\w])font\s*:\s*([^;\"'`}]+)")
TYPE_SIZE_OK = re.compile(r"^var\(--t-[a-z-]+-size\)$|^inherit$")
TYPE_FONT_OK = re.compile(r"^var\(--t-[a-z-]+\)$|^inherit$")
GLYPH_MARK = "/* glyph:"
KT_FONT_SIZE = re.compile(r"\bfontSize\s*(?::\s*[\w.<>?]+\s*)?=\s*([^,\n]*)")
KT_SP_LITERAL = re.compile(r"\b\d+(?:\.\d+)?\.sp\b")

# Android files allowed to keep a literal font size, with their count at step 2.
KOTLIN_FONT_SIZE_BASELINE = {
    "app/chompass/ui/components/ChompassMark.kt": 1,  # wordmark (brand)
    "app/chompass/ui/components/MagnitudePicker.kt": 1,  # wheel input, step 4
    "app/chompass/ui/components/WheelPicker.kt": 4,  # wheel rows and input, step 4
    "app/chompass/ui/home/ConstituentsSection.kt": 2,  # emoji glyph
    "app/chompass/ui/home/EditFoodEntrySheet.kt": 2,  # emoji glyphs
    "app/chompass/ui/home/FoodResultSheet.kt": 1,  # emoji glyph
    "app/chompass/ui/home/HighlightScreenshotContent.kt": 1,  # emoji glyph
    "app/chompass/ui/home/HomeFoodLog.kt": 2,  # emoji glyph
    "app/chompass/ui/home/HomeNutrientPicker.kt": 2,  # dense 10/11 sp pills, step 6
    "app/chompass/ui/home/ImportSharedMealSheet.kt": 1,  # emoji glyph
    "app/chompass/ui/home/ProgressiveMealSheet.kt": 1,  # emoji glyph
    "app/chompass/ui/home/RecipeBuilderSheet.kt": 1,  # emoji glyph
    "app/chompass/ui/home/SavedMealsSheet.kt": 1,  # emoji glyph
    "app/chompass/widget/AllMetricsAppWidget.kt": 2,  # Glance widgets, step 10 (R20)
    "app/chompass/widget/CalorieAppWidget.kt": 3,
    "app/chompass/widget/ProteinAppWidget.kt": 2,
    "app/chompass/widget/WaterAppWidget.kt": 4,
    "app/chompass/widget/WidgetPrimitives.kt": 1,
}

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


def check_web_type() -> None:
    lines = MAIN_CSS.read_text().splitlines()
    stripped = strip_css_comments("\n".join(lines)).splitlines()
    for number, (raw, line) in enumerate(zip(lines, stripped), start=1):
        for value in FONT_SIZE.findall(line):
            if not TYPE_SIZE_OK.match(value.strip()) and GLYPH_MARK not in raw:
                failures.append(f"main.css:{number}: font-size {value.strip()} (use var(--t-<style>-size), see tokens.css)")
        for value in FONT_SHORTHAND.findall(line):
            if not TYPE_FONT_OK.match(value.strip()):
                failures.append(f"main.css:{number}: font: {value.strip()} (use var(--t-<style>) or inherit)")
    for path in sorted((WEB / "src").rglob("*.js")):
        if "__tests__" in path.parts:
            continue
        for number, line in enumerate(path.read_text().splitlines(), start=1):
            for value in FONT_SIZE.findall(line):
                if not TYPE_SIZE_OK.match(value.strip()):
                    failures.append(
                        f"{path.relative_to(WEB)}:{number}: font-size {value.strip()} (use var(--t-<style>-size))"
                    )


def check_kotlin_font_sizes() -> None:
    for path in sorted(KOTLIN_SRC.rglob("*.kt")):
        relative = path.relative_to(KOTLIN_SRC).as_posix()
        if relative.startswith("app/chompass/ui/theme/"):
            continue
        count = sum(len(KT_SP_LITERAL.findall(m.group(1))) for m in KT_FONT_SIZE.finditer(path.read_text()))
        allowed = KOTLIN_FONT_SIZE_BASELINE.get(relative, 0)
        if count > allowed:
            failures.append(
                f"{relative}: {count} literal font size(s), {allowed} allowed "
                "(use style = AvenType.<style> or AvenType.<style>.fontSize)"
            )


def main() -> int:
    check_generated()
    check_web_literals()
    check_web_variables()
    check_kotlin_literals()
    check_web_type()
    check_kotlin_font_sizes()
    if failures:
        print("Design tokens check failed:")
        for failure in dict.fromkeys(failures):
            print(f"  - {failure}")
        return 1
    print("Design tokens OK (generated files, web literals, variables and type sizes, Kotlin literals and font sizes)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
