#!/usr/bin/env python3
"""Guard the design-system tokens (docs/design-system/, steps 1 to 10).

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
5. Shape, space and glass (step 3): every `border-radius` of main.css reads a
   `--radius-<step>` (or 0, 50%, inherit), every padding / margin / gap reads
   `--space-<n>` (structural offsets carry `/* layout: … */`), every
   `backdrop-filter` is `var(--glass-filter)`, and main.css does not redefine
   a tokens.css name (only `--radius-card`, the pending 7.10 alias). On Android
   no `RoundedCornerShape(N.dp)` nor `cornerRadius = N.dp` outside ui/theme/
   (read AvenRadius, AvenCardRadius, MaterialTheme.shapes or CapsuleShape).
   Android dp paddings are not linted yet (too many, migrated screen by screen).
6. Components (step 4): main.css never removes the focus ring (`outline: none`
   or `outline: 0` only with a `/* focus: … */` note naming the replacement);
   each shared component (`.btn`, `.chip`, `.seg`, `.switch`, `.select-card`,
   `.field__help`) has a single base rule; no new ad-hoc chip class (a class
   containing "chip" outside the pinned list: use `.chip` and a modifier).
   Android: no raw Material `Switch`, `FilterChip`, `FilledTonalButton` or
   `FloatingActionButton` outside ui/components/AvenControls.kt (use AvenSwitch,
   AvenFilterChip, AvenButton, AvenFab), and every `OutlinedTextField` passes
   `colors =` (avenTextFieldColors(): `outline` border, C15).
7. Sheets, dialogs and messages (step 5): on the web, only the shared
   template (src/lib/ui/sheet.js, dialog.js) styles a sheet or dialog
   container: a selector reaching `.sheet__panel`, `.sheet__body`,
   `.sheet__scrim`, `.sheet__handle`, `.dialog__panel` or `.dialog__scrim`
   uses the template's own classes and states only (no `.my-sheet
   .sheet__panel`), `--glass-sheet`, `--glass-dialog`, `--scrim` and
   `--shadow-sheet` are read by template rules only, and `.banner` has one
   base rule. On Android no raw `ModalBottomSheet`, `AlertDialog`,
   `BasicAlertDialog`, `Dialog`, `DatePickerDialog`, `TimePickerDialog`,
   `SnackbarHost`, `Snackbar` or `DropdownMenu` call outside the template
   files (ChompassSheet, ChompassDialog, ChompassSnackbar,
   SheetGlassDropdownMenu); the containers that cannot go through the
   template (full-screen camera, system date and time pickers) are pinned per
   file. Sheet and dialog titles (`AvenType.titleSheet`,
   `typography.titleLarge`) pass `maxLines` (R15: two lines, then an
   ellipsis), with a per-file baseline for the non-title uses of those styles.
8. Home (step 6): no 🔥 emoji in the Home sources (the active burn is the
   `local_fire_department` icon in `energy-active`, R8); the gauge, the week
   strip and the burn caption never read the protein blue (`--macro-protein`,
   `--tertiary`, `--teal`; Android `colorScheme.tertiary`, C8); the web
   tracker and nutrient bars are `var(--size-bar)` high (R9), and the Android
   tracker cards draw `AvenTrackerBar`, not a raw `LinearProgressIndicator`.
9. Add food and food sheets (step 7): E11 stays done (the web add sheet has
   no water zone, `data-sheet-water`; AddFoodSheet.kt and
   AddFoodSearchSection.kt take no tracker parameter, and HomeScreen.kt still
   hands the quick-log rows to the water, nicotine and caffeine history
   sheets, so no tracker loses its quick log). The web food-sheet views carry
   no static inline `style="…"` (custom properties `--x` aside: use the
   shared classes, `.sheet-hint`, `.empty-state`, `.recents-list`…), with
   diary-view.js pinned for its day-type sheet. The Android food sheets call
   no raw `TextButton`, `OutlinedButton` or `AssistChip` and add no ad-hoc
   `.background(… .copy(alpha = …))` fill: per-file baselines, lower welcome.
10. Icons, widgets and finishing (step 10): the deprecated step-1 aliases
   (`--teal`, `--bg`, `--muted`, `--line`…) are neither defined nor read on
   the web, and the dead `AppColors` compatibility values do not come back on
   Android. The web chrome draws no UI glyph or emoji (⋮ ✕ ✎ ⧉ ⓘ ⌕ ⇄ ★ ▾ ▸ › ↑ ↓
   ✓ 🔥 🖼…): it imports a Material Symbols Rounded icon from src/lib/icons.js
   (food emojis stay); the remaining 24-unit inline SVGs (bottom bar, meal and
   pace icons) are pinned per file. Reduced motion: tokens.css caps
   `--duration-*` at 120 ms, main.css keeps the catch-all that cuts every
   animation and transition, and a script that animates (`.animate(`, smooth
   scrolling) checks `prefers-reduced-motion`. Glance widgets read
   `WidgetTheme` (AvenTokens roles, `radius-xl`, `space-*`, `AvenType` sizes)
   and the disabled water widget uses `disabled-content`.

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
# A size the design names outside the scale (the 13 px segmented label under
# 300 px of bar) carries `/* type: … */`.
TYPE_MARK = "/* type:"
KT_FONT_SIZE = re.compile(r"\bfontSize\s*(?::\s*[\w.<>?]+\s*)?=\s*([^,\n]*)")
KT_SP_LITERAL = re.compile(r"\b\d+(?:\.\d+)?\.sp\b")

# Step 3: radii, spacing and glass. Structural offsets that are not spacing
# (centering margins, reserves for fixed chrome, the wordmark) carry
# `/* layout: … */` on their line.
LAYOUT_MARK = "/* layout:"
RADIUS_DECL = re.compile(r"(?<![-\w])border(?:-[a-z]+)*-radius\s*:\s*([^;\"'`}]+)")
RADIUS_OK = re.compile(r"^(0|50%|inherit|var\(--radius-(?:xs|sm|md|lg|xl|2xl|full|card)\))$")
SPACE_DECL = re.compile(
    r"(?<![-\w])(?:(?:padding|margin|scroll-padding|scroll-margin)(?:-[a-z]+)*|gap|row-gap|column-gap)\s*:\s*([^;\"'`}]+)"
)
TOKEN_FN = re.compile(r"(?:var|env)\([^()]*\)")
LENGTH = re.compile(r"(?<![\w.-])-?(?:\d*\.)?\d+(?:px|rem|em|%|vh|vw|ch)\b")
LENGTH_ZERO = re.compile(r"(?<![\w.-])-?0(?:\.0+)?(?:px|rem|em|%)\b")
BACKDROP_DECL = re.compile(r"(?<![-\w])(?:-webkit-)?backdrop-filter\s*:\s*([^;\"'`}]+)")
# Custom properties owned by tokens.css. main.css only aliases screen cards
# (`--radius-card`, question 7.10) onto the scale.
ROOT_TOKEN_DEF = re.compile(r"(?<![a-zA-Z0-9-])--((?:radius|space|size|glass|duration|easing)-[a-z0-9-]+)\s*:\s*([^;]+)")
RADIUS_CARD_OK = re.compile(r"^var\(--radius-(?:lg|xl)\)$")
# Android: RoundedCornerShape(…N.dp…) and `cornerRadius = N.dp` outside ui/theme/.
KT_ROUNDED = re.compile(r"\bRoundedCornerShape\(([^()]*)\)")
KT_RADIUS_LITERAL = re.compile(r"(?<![\w.])(?!0\.dp\b)(?!0\.0\.dp\b)\d+(?:\.\d+)?\.dp\b")
KT_CORNER_ARG = re.compile(r"\bcornerRadius\s*=\s*\d+(?:\.\d+)?\.dp\b")
# Files allowed to keep a literal corner radius, with their count at step 3.
KOTLIN_RADIUS_BASELINE: dict[str, int] = {}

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
}

# Android files allowed to keep color literals, with their count at step 1.
KOTLIN_LITERAL_BASELINE = {
    "app/chompass/ui/components/ChompassMark.kt": 2,  # brand mark
    "app/chompass/ui/settings/SettingsPrimitives.kt": 6,  # icon bubbles, step 9 (R18)
    "app/chompass/widget/WidgetTheme.kt": 2,  # snapshot accent hex -> Color (R20)
    "com/health/openscale/core/data/Enums.kt": 4,  # vendored openScale code
}

# Step 6: Home sources that must not carry the flame emoji (R8).
HOME_SOURCES = [
    WEB / "src/components/diary-view.js",
    MAIN_CSS,
    KOTLIN_SRC / "app/chompass/ui/home/HomeCalorieHero.kt",
    KOTLIN_SRC / "app/chompass/ui/home/HomeScreen.kt",
    KOTLIN_SRC / "app/chompass/ui/components/MacroCard.kt",
    KOTLIN_SRC / "app/chompass/ui/components/WeekStrip.kt",
]
# Web rules of the gauge, the burn caption and the week strip (C8).
HOME_ENERGY_SELECTOR = re.compile(r"\.(?:calorie-ring|calorie-bar|calorie-hero|gauge-burn|gauge-legend|week-day)")
PROTEIN_BLUE = re.compile(r"var\(--(macro-protein|tertiary|teal)\b")
# R9: one bar thickness for trackers and nutrient lines.
WEB_BAR_RULES = (".water-bar", ".macro-row__track")
KT_TERTIARY = re.compile(r"\bcolorScheme\.tertiary\b")
KOTLIN_C8_FILES = (
    "app/chompass/ui/home/HomeCalorieHero.kt",
    "app/chompass/ui/components/WeekStrip.kt",
)
KOTLIN_TRACKER_FILES = (
    "app/chompass/ui/home/WaterViews.kt",
    "app/chompass/ui/home/FastingViews.kt",
    "app/chompass/ui/home/NicotineViews.kt",
    "app/chompass/ui/home/CaffeineViews.kt",
)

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
            if not TYPE_SIZE_OK.match(value.strip()) and GLYPH_MARK not in raw and TYPE_MARK not in raw:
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


def css_lines() -> list[tuple[int, str, str]]:
    """(number, raw line, line without comments) for main.css."""
    lines = MAIN_CSS.read_text().splitlines()
    stripped = strip_css_comments("\n".join(lines)).splitlines()
    return [(n, raw, line) for n, (raw, line) in enumerate(zip(lines, stripped), start=1)]


def check_web_shape_and_space() -> None:
    for number, raw, line in css_lines():
        if LAYOUT_MARK in raw:
            continue
        for value in RADIUS_DECL.findall(line):
            for part in value.split():
                if not RADIUS_OK.match(part):
                    failures.append(
                        f"main.css:{number}: border-radius {value.strip()} (use var(--radius-<step>) from tokens.css)"
                    )
                    break
        for value in SPACE_DECL.findall(line):
            literal = LENGTH.search(LENGTH_ZERO.sub("", TOKEN_FN.sub("", value)))
            if literal:
                failures.append(
                    f"main.css:{number}: spacing {value.strip()} (use var(--space-<n>) from tokens.css, "
                    "or mark a structural offset /* layout: … */)"
                )
        for value in BACKDROP_DECL.findall(line):
            if value.strip() != "var(--glass-filter)":
                failures.append(f"main.css:{number}: backdrop-filter {value.strip()} (use var(--glass-filter))")
        for name, value in ROOT_TOKEN_DEF.findall(line):
            if name == "radius-card" and RADIUS_CARD_OK.match(value.strip()):
                continue
            failures.append(f"main.css:{number}: --{name} is a tokens.css name (do not redefine it in main.css)")


def check_kotlin_radii() -> None:
    for path in sorted(KOTLIN_SRC.rglob("*.kt")):
        relative = path.relative_to(KOTLIN_SRC).as_posix()
        if relative.startswith("app/chompass/ui/theme/"):
            continue
        text = path.read_text()
        count = sum(len(KT_RADIUS_LITERAL.findall(m.group(1))) for m in KT_ROUNDED.finditer(text))
        count += len(KT_CORNER_ARG.findall(text))
        allowed = KOTLIN_RADIUS_BASELINE.get(relative, 0)
        if count > allowed:
            failures.append(
                f"{relative}: {count} literal corner radi(us/i), {allowed} allowed "
                "(use AvenRadius.<step>, AvenCardRadius, MaterialTheme.shapes or CapsuleShape)"
            )


# Step 4: components.
FOCUS_MARK = "/* focus:"
OUTLINE_OFF = re.compile(r"(?<![-\w])outline\s*:\s*(?:none|0)\s*(?:;|$|})")
CSS_RULE = re.compile(r"([^{}]+)\{")
# Shared components: one base rule each (selector exactly as written here).
COMPONENT_BASES = (".btn", ".chip", ".seg", ".switch", ".select-card", ".field__help, .field-hint")
# Bare legacy names that must not get a base rule of their own again.
LEGACY_BASES = (".field-hint",)
CHIP_CLASS = re.compile(r"\.([a-z0-9_-]*chip[a-z0-9_-]*)")
# Classes containing "chip" at step 4: the shared one and its modifiers, plus
# layout hooks that only position a `.chip` or are not chips (relog cards,
# macro text spans, the hero rows). A new one fails: use `.chip--<variant>`.
WEB_CHIP_CLASSES = {
    "chip", "chip--filter", "chip--ghost", "chip--active", "chip--macro", "chip--daytype", "chip--planned",
    "chip-row", "range-chips", "day-type-chip", "day-type-chip-row",
    "add-food-relog-chip", "add-food-relog-chip__add", "add-food-relog-chip__emoji",
    "add-food-relog-chip__kcal", "add-food-relog-chip__text",
    "macro-chip", "macro-chip--carbs", "macro-chip--fat", "macro-chip--fiber", "macro-chip--protein",
    "macro-chip--sugar",
}
CONTROLS_FILE = "app/chompass/ui/components/AvenControls.kt"
# Material controls whose defaults read the step-1 projection: wrapped once.
KT_RAW_CONTROL = re.compile(r"(?<![\w.])(?:androidx\.compose\.material3\.)?(Switch|FilterChip|FilledTonalButton|FloatingActionButton)\(")
KT_OUTLINED_FIELD = re.compile(r"(?<![\w.])(?:androidx\.compose\.material3\.)?OutlinedTextField\(")


def kotlin_call_text(text: str, open_paren: int) -> str:
    depth = 0
    for index in range(open_paren, len(text)):
        if text[index] == "(":
            depth += 1
        elif text[index] == ")":
            depth -= 1
            if depth == 0:
                return text[open_paren:index + 1]
    return text[open_paren:]


def check_web_components() -> None:
    for number, raw, line in css_lines():
        if OUTLINE_OFF.search(line) and FOCUS_MARK not in raw:
            failures.append(
                f"main.css:{number}: outline removed without a replacement "
                "(keep the focus ring, or note the replacement with /* focus: … */)"
            )
    css = strip_css_comments(MAIN_CSS.read_text())
    selectors = [" ".join(m.group(1).split()) for m in CSS_RULE.finditer(css)]
    for base in COMPONENT_BASES:
        count = selectors.count(base)
        if count != 1:
            failures.append(f"main.css: {count} base rule(s) `{base} {{` (one shared component rule expected)")
    for legacy in LEGACY_BASES:
        if legacy in selectors:
            failures.append(f"main.css: `{legacy} {{` redefined (it is an alias of the shared rule, C4)")
    for name in sorted(set(CHIP_CLASS.findall(css)) - WEB_CHIP_CLASSES):
        failures.append(f"main.css: new chip class .{name} (use .chip with a modifier, C3)")


def check_kotlin_components() -> None:
    for path in sorted(KOTLIN_SRC.rglob("*.kt")):
        relative = path.relative_to(KOTLIN_SRC).as_posix()
        if not relative.startswith("app/chompass/") or relative == CONTROLS_FILE:
            continue
        text = path.read_text()
        for match in KT_RAW_CONTROL.finditer(text):
            if text[max(0, match.start() - 4):match.start()] == "fun ":
                continue
            line = text.count("\n", 0, match.start()) + 1
            wrapper = {
                "Switch": "AvenSwitch",
                "FilterChip": "AvenFilterChip",
                "FilledTonalButton": "AvenButton(variant = Tonal)",
                "FloatingActionButton": "AvenFab",
            }[match.group(1)]
            failures.append(f"{relative}:{line}: raw {match.group(1)}( (use {wrapper} from AvenControls.kt)")
        for match in KT_OUTLINED_FIELD.finditer(text):
            call = kotlin_call_text(text, match.end() - 1)
            if not re.search(r"(?<![\w.])colors\s*=", call):
                line = text.count("\n", 0, match.start()) + 1
                failures.append(
                    f"{relative}:{line}: OutlinedTextField without colors = (pass avenTextFieldColors(), C15)"
                )


# Step 5: sheets, dialogs and messages.
WEB_CONTAINER_CLASSES = {"sheet__panel", "sheet__body", "sheet__scrim", "sheet__handle", "dialog__panel", "dialog__scrim"}
# Classes and states a template selector may combine (sheet.js / dialog.js).
WEB_TEMPLATE_CLASSES = WEB_CONTAINER_CLASSES | {
    "sheet", "sheet--tall", "sheet__title", "sheet__bar", "dialog", "dialog__title",
    "is-open", "is-leaving", "is-scrolled",
}
WEB_TEMPLATE_VARS = re.compile(r"var\(--(glass-sheet|glass-dialog|scrim|shadow-sheet)\)")
CSS_RULE_BODY = re.compile(r"([^{}]+)\{([^{}]*)\}")
CSS_CLASS = re.compile(r"\.([a-zA-Z0-9_-]+)")
TEMPLATE_BASES = (".banner",)

# Android: the one template per container, and the files that hold it.
KT_RAW_CONTAINER = re.compile(
    r"(?<![\w.])(?:androidx\.compose\.material3\.|androidx\.compose\.ui\.window\.|android\.app\.)?"
    r"(ModalBottomSheet|AlertDialog|BasicAlertDialog|Dialog|DatePickerDialog|TimePickerDialog|SnackbarHost|Snackbar|DropdownMenu)\("
)
KOTLIN_CONTAINER_TEMPLATES = {
    "app/chompass/ui/components/ChompassSheet.kt": {"ModalBottomSheet": 1},
    "app/chompass/ui/components/ChompassPrimitives.kt": {"BasicAlertDialog": 1},
    "app/chompass/ui/components/ChompassSnackbar.kt": {"SnackbarHost": 1, "Snackbar": 1},
    "app/chompass/ui/home/FoodSheetPrimitives.kt": {"DropdownMenu": 1},
}
# Containers that cannot go through the template, pinned at step 5.
KOTLIN_CONTAINER_BASELINE = {
    "app/chompass/ui/components/InAppCameraCaptureDialog.kt": {"Dialog": 1},  # full-screen camera
    "app/chompass/ui/home/BarcodeScannerContent.kt": {"Dialog": 1},  # full-screen scanner
    "app/chompass/ui/home/EditFoodEntrySheet.kt": {"DatePickerDialog": 1, "TimePickerDialog": 1},  # system pickers (setting)
    "app/chompass/ui/settings/ExportDiarySheet.kt": {"DatePickerDialog": 1},  # Material range calendar
}
KT_TEXT_CALL = re.compile(r"(?<![\w.])Text\(")
KT_TITLE_STYLE = re.compile(r"style\s*=\s*(?:AvenType\.titleSheet|MaterialTheme\.typography\.titleLarge)\b")
# titleSheet / titleLarge texts that are not sheet or dialog titles (wheel
# rows, numbers, food names in a list), pinned at step 5.
KOTLIN_TITLE_BASELINE = {
    "app/chompass/ui/components/WheelPicker.kt": 1,  # wheel separator
    "app/chompass/ui/home/AddFoodSearchSection.kt": 1,
    "app/chompass/ui/home/HighlightScreenshotContent.kt": 1,
    "app/chompass/ui/home/HomeFoodLog.kt": 1,
    "app/chompass/ui/home/RecipeLogSheet.kt": 1,  # energy figure
    "app/chompass/ui/onboarding/OnboardingAiSteps.kt": 2,
    "app/chompass/ui/onboarding/OnboardingGoalSteps.kt": 1,
}
# Sheets read their ground from ChompassSheetDefaults, not surfaceContainerLow.
KOTLIN_SHEET_LOW_BASELINE = {
    "app/chompass/ui/home/DailyNoteSheet.kt": 1,  # Home row preview, not the sheet ground
}


def check_web_sheets() -> None:
    css = strip_css_comments(MAIN_CSS.read_text())
    selectors = [" ".join(m.group(1).split()) for m in CSS_RULE.finditer(css)]
    for base in TEMPLATE_BASES:
        count = selectors.count(base)
        if count != 1:
            failures.append(f"main.css: {count} base rule(s) `{base} {{` (one shared component rule expected)")
    for match in CSS_RULE_BODY.finditer(css):
        selector = " ".join(match.group(1).split())
        if selector.startswith("@"):
            continue
        line = css.count("\n", 0, match.start(2)) + 1
        parts = [p.strip() for p in selector.split(",")]
        template_rule = True
        for part in parts:
            classes = set(CSS_CLASS.findall(part))
            if not classes or not classes <= WEB_TEMPLATE_CLASSES:
                template_rule = False
            if classes & WEB_CONTAINER_CLASSES and not classes <= WEB_TEMPLATE_CLASSES:
                failures.append(
                    f"main.css:{line}: `{part}` styles a sheet or dialog container outside the template "
                    "(use the shared .sheet / .dialog rules and a content class)"
                )
        if not template_rule:
            for name in WEB_TEMPLATE_VARS.findall(match.group(2)):
                failures.append(
                    f"main.css:{line}: var(--{name}) outside the sheet / dialog template (`{selector}`)"
                )


def check_kotlin_sheets() -> None:
    for path in sorted(KOTLIN_SRC.rglob("*.kt")):
        relative = path.relative_to(KOTLIN_SRC).as_posix()
        if not relative.startswith("app/chompass/") or relative.startswith("app/chompass/ui/theme/"):
            continue
        text = path.read_text()
        counts: dict[str, int] = {}
        for match in KT_RAW_CONTAINER.finditer(text):
            if text[max(0, match.start() - 4):match.start()] == "fun ":
                continue
            counts[match.group(1)] = counts.get(match.group(1), 0) + 1
        allowed = {**KOTLIN_CONTAINER_BASELINE.get(relative, {}), **KOTLIN_CONTAINER_TEMPLATES.get(relative, {})}
        for name, count in sorted(counts.items()):
            if count > allowed.get(name, 0):
                failures.append(
                    f"{relative}: {count} raw {name}(, {allowed.get(name, 0)} allowed "
                    "(use ChompassBottomSheet, ChompassDialog / ChompassConfirmDialog / ChompassInfoDialog, "
                    "ChompassSnackbarHost or SheetGlassDropdownMenu)"
                )
        titles = 0
        for match in KT_TEXT_CALL.finditer(text):
            call = kotlin_call_text(text, match.end() - 1)
            if KT_TITLE_STYLE.search(call) and not re.search(r"(?<![\w.])maxLines\s*=", call):
                titles += 1
        allowed_titles = KOTLIN_TITLE_BASELINE.get(relative, 0)
        if titles > allowed_titles:
            failures.append(
                f"{relative}: {titles} sheet/dialog title(s) without maxLines, {allowed_titles} allowed "
                "(R15: maxLines = 2, overflow = TextOverflow.Ellipsis)"
            )
        if path.name.endswith("Sheet.kt"):
            low = text.count("surfaceContainerLow")
            allowed_low = KOTLIN_SHEET_LOW_BASELINE.get(relative, 0)
            if low > allowed_low:
                failures.append(
                    f"{relative}: {low} surfaceContainerLow, {allowed_low} allowed "
                    "(a sheet reads ChompassSheetDefaults.containerColor; rows use SheetPillRow)"
                )


def check_home() -> None:
    for path in HOME_SOURCES:
        for number, line in enumerate(path.read_text().splitlines(), 1):
            if "\U0001F525" in line:
                failures.append(
                    f"{path.relative_to(ROOT)}:{number}: flame emoji on Home "
                    "(use the local_fire_department icon in energy-active, R8)"
                )
    css = strip_css_comments(MAIN_CSS.read_text())
    for match in CSS_RULE_BODY.finditer(css):
        selector = " ".join(match.group(1).split())
        line = css.count("\n", 0, match.start(2)) + 1
        if HOME_ENERGY_SELECTOR.search(selector):
            for name in PROTEIN_BLUE.findall(match.group(2)):
                failures.append(
                    f"main.css:{line}: `{selector}` reads var(--{name}): the gauge, the burn caption and the "
                    "week strip use kcal, energy-active, hc-* or untracked (C8)"
                )
        if selector in WEB_BAR_RULES:
            height = re.search(r"(?<![-\w])height\s*:\s*([^;]+)", match.group(2))
            if not height or height.group(1).strip() != "var(--size-bar)":
                failures.append(f"main.css:{line}: `{selector}` must be var(--size-bar) high (R9)")
    for relative in KOTLIN_C8_FILES:
        text = (KOTLIN_SRC / relative).read_text()
        for match in KT_TERTIARY.finditer(text):
            line = text.count("\n", 0, match.start()) + 1
            failures.append(
                f"{relative}:{line}: colorScheme.tertiary is the protein blue; read AvenTheme.colors "
                "(kcal, energyActive, hcEstimate, hcNow, untracked), C8"
            )
    for relative in KOTLIN_TRACKER_FILES:
        text = (KOTLIN_SRC / relative).read_text()
        if "LinearProgressIndicator(" in text:
            failures.append(f"{relative}: tracker bar drawn with LinearProgressIndicator (use AvenTrackerBar, R9)")


WEB_FOOD_SHEETS = (
    "src/components/add-meal-view.js",
    "src/components/analyze-view.js",
    "src/components/barcode-scanner.js",
    "src/components/diary-view.js",
    "src/components/entry-form.js",
    "src/components/fill-gaps-view.js",
    "src/components/recipe-sheets.js",
    "src/lib/ui/analyze-overlay.js",
    "src/lib/ui/camera-capture.js",
    "src/lib/ui/off-search.js",
    "src/lib/ui/photo-ai-flow.js",
    "src/lib/ui/search-box.js",
    "src/lib/ui/voice-capture.js",
)
# Static inline styles still allowed per file (diary-view.js: the day-type
# sheet, not a food sheet; it moves with its own step).
WEB_FOOD_INLINE_BASELINE = {"src/components/diary-view.js": 4}
WEB_STATIC_STYLE = re.compile(r'style="(?!--)[^"$]*"')
KOTLIN_E11_FILES = ("app/chompass/ui/home/AddFoodSheet.kt", "app/chompass/ui/home/AddFoodSearchSection.kt")
KT_TRACKER_PARAM = re.compile(
    r"\b(waterTrackingEnabled|nicotineTrackingEnabled|caffeineTrackingEnabled|fastingEnabled|"
    r"trackersPillVisible|onWaterCustom|onNicotineCustom|onCaffeineCustom|onStartFast)\b"
)
KOTLIN_E11_HOME = "app/chompass/ui/home/HomeScreen.kt"
KOTLIN_QUICK_LOG_ROWS = ("WaterQuickLogRow(", "NicotineQuickLogRow(", "CaffeineQuickLogRow(")
KOTLIN_FOOD_SHEETS = (
    "AddFoodSearchSection", "AddFoodSections", "AddFoodSheet", "AnalysisQueueSheet",
    "BarcodeScannerContent", "BarcodeScannerSheet", "ConstituentsSection", "CopyFromDaySheet",
    "EditFavoriteSheet", "EditFoodEntrySheet", "FillGapsSheet", "FoodProductMetadataCard",
    "FoodResultSheet", "FoodSheetPrimitives", "ImportSharedMealSheet", "ManualActiveSheet",
    "MealieImportSheet", "NutritionDetailSheet", "ProgressiveMealSheet", "PromptHistorySheet",
    "RecipeBuilderSheet", "RecipeIngredientSearch", "RecipeLogSheet", "SavedMealsSheet",
    "TextInputSheet", "TrackerQuickLogRows", "VoiceInputSheet",
)
KT_RAW_SHEET_BUTTON = re.compile(r"(?<![\w.])(?:androidx\.compose\.material3\.)?(TextButton|OutlinedButton|AssistChip)\(")
KT_ALPHA_FILL = re.compile(r"\.background\([^)\n]*\.copy\(alpha")
# Pinned at step 7: lowering a count is welcome, raising one fails.
KOTLIN_FOOD_RAW_BUTTON_BASELINE = {
    "AnalysisQueueSheet": 3,
    "ConstituentsSection": 3,
    "FillGapsSheet": 1,
    "FoodResultSheet": 4,
    "MealieImportSheet": 2,
    "ProgressiveMealSheet": 1,
    "RecipeBuilderSheet": 4,
    "RecipeIngredientSearch": 1,
    "TextInputSheet": 1,
    "TrackerQuickLogRows": 2,
    "VoiceInputSheet": 1,
}
KOTLIN_FOOD_ALPHA_FILL_BASELINE = {
    "AddFoodSheet": 1,
    "AnalysisQueueSheet": 2,
    "BarcodeScannerContent": 2,
    "EditFoodEntrySheet": 2,
    "FillGapsSheet": 1,
    "FoodResultSheet": 3,
    "FoodSheetPrimitives": 1,
    "ManualActiveSheet": 1,
    "ProgressiveMealSheet": 2,
    "RecipeBuilderSheet": 1,
    "SavedMealsSheet": 1,
    "TrackerQuickLogRows": 1,
    "VoiceInputSheet": 2,
}


def check_food_sheets() -> None:
    diary = (WEB / "src/components/diary-view.js").read_text()
    if "data-sheet-water" in diary:
        failures.append("diary-view.js: the add sheet has a water zone again (E11: water logs from its Home card)")
    for relative in WEB_FOOD_SHEETS:
        text = (WEB / relative).read_text()
        count = len(WEB_STATIC_STYLE.findall(text))
        allowed = WEB_FOOD_INLINE_BASELINE.get(relative, 0)
        if count > allowed:
            failures.append(
                f"{relative}: {count} static inline style(s), {allowed} allowed (use the shared sheet classes)"
            )
    for relative in KOTLIN_E11_FILES:
        text = (KOTLIN_SRC / relative).read_text()
        for match in KT_TRACKER_PARAM.finditer(text):
            line = text.count("\n", 0, match.start()) + 1
            failures.append(
                f"{relative}:{line}: `{match.group(1)}` in the Add Food sheet (E11: trackers log from their Home card)"
            )
    home = (KOTLIN_SRC / KOTLIN_E11_HOME).read_text()
    for call in KOTLIN_QUICK_LOG_ROWS:
        if call not in home:
            failures.append(f"{KOTLIN_E11_HOME}: `{call[:-1]}` no longer shown (E11 moved it to the history sheet)")
    for name in KOTLIN_FOOD_SHEETS:
        relative = f"app/chompass/ui/home/{name}.kt"
        text = (KOTLIN_SRC / relative).read_text()
        raw = len(KT_RAW_SHEET_BUTTON.findall(text))
        if raw > KOTLIN_FOOD_RAW_BUTTON_BASELINE.get(name, 0):
            failures.append(
                f"{relative}: {raw} raw TextButton / OutlinedButton / AssistChip, "
                f"{KOTLIN_FOOD_RAW_BUTTON_BASELINE.get(name, 0)} allowed (use AvenButton or AvenFilterChip)"
            )
        fills = len(KT_ALPHA_FILL.findall(text))
        if fills > KOTLIN_FOOD_ALPHA_FILL_BASELINE.get(name, 0):
            failures.append(
                f"{relative}: {fills} ad-hoc `.background(… .copy(alpha = …))`, "
                f"{KOTLIN_FOOD_ALPHA_FILL_BASELINE.get(name, 0)} allowed (read an AvenTheme role or SheetPillFillAlpha)"
            )

PROGRESS_KT = KOTLIN_SRC / "app/chompass/ui/progress"
PROGRESS_WEB = [WEB / "src/components/progress-view.js", WEB / "src/components/measurements-view.js"]
CHARTS_JS = WEB / "src/lib/charts.js"


def check_progress() -> None:
    """Step 8: Progress reads real roles; charts never code a series by color alone."""
    for path in sorted(PROGRESS_KT.glob("*.kt")):
        text = path.read_text()
        for match in re.finditer(r"MaterialTheme\.colorScheme", text):
            line = text.count("\n", 0, match.start()) + 1
            failures.append(
                f"{path.relative_to(ROOT)}:{line}: Progress reads AvenTheme.colors, not the Material "
                "compatibility projection"
            )
    charts_kt = (PROGRESS_KT / "ProgressCharts.kt").read_text()
    if "drawUntrackedBands" in charts_kt and "rememberUntrackedBrush()" not in charts_kt:
        failures.append("ProgressCharts.kt: untracked bands must be hatched (rememberUntrackedBrush, 2.2)")
    if "overlaySeriesPathEffect(" not in charts_kt:
        failures.append("ProgressCharts.kt: overlay series need their stroke pattern (overlaySeriesPathEffect, 2.2)")
    charts = CHARTS_JS.read_text()
    if "macro-protein" in charts:
        failures.append("src/lib/charts.js: charts do not borrow the protein blue (trend is neutral and dashed)")
    if "hatchPatternSvg(" not in charts:
        failures.append("src/lib/charts.js: over-target bars must be hatched (hatchPatternSvg, 2.2)")
    for path in PROGRESS_WEB:
        text = path.read_text()
        for match in re.finditer(r'style="([^"]*)"', text):
            if all(part.strip().startswith("--") or part.strip().startswith(("width:", "background:var(--tube-color)", "color:var(--tube-color)")) or not part.strip()
                   for part in match.group(1).split(";")):
                continue
            line = text.count("\n", 0, match.start()) + 1
            failures.append(f"{path.relative_to(ROOT)}:{line}: static inline style in a Progress view (use a class)")
        if "macro-protein" in text:
            line = text.count("\n", 0, text.index("macro-protein")) + 1
            failures.append(f"{path.relative_to(ROOT)}:{line}: Progress does not color a non-protein series in protein blue")


SETTINGS_KT = KOTLIN_SRC / "app/chompass/ui/settings"
ONBOARDING_KT = KOTLIN_SRC / "app/chompass/ui/onboarding"
THEME_COLOR_KT = KOTLIN_SRC / "app/chompass/ui/theme/Color.kt"
AVEN_TOKENS_KT = KOTLIN_SRC / "app/chompass/ui/theme/AvenTokens.kt"
SETTINGS_JS = WEB / "src/components/settings-view.js"
ACCENT_JS = WEB / "src/lib/accent.js"
TOKENS_CSS = WEB / "css/tokens.css"
# Material compatibility reads still left in Settings / Onboarding (step 9 moved
# the shared rows, bubbles, danger zone and selection cards to AvenTheme.colors).
# The counts may only go down.
SETTINGS_MATERIAL_BASELINE = {SETTINGS_KT: 323, ONBOARDING_KT: 108}


def check_settings() -> None:
    """Step 9: Settings and Onboarding rows, danger zone, and the Violet/Indigo merge (E5)."""
    # E5: Indigo is merged into Violet ("purple"), and a saved "indigo" is migrated.
    if 'data-accent="indigo"' in TOKENS_CSS.read_text():
        failures.append("css/tokens.css: Indigo is merged into Violet (E5), no accent block of its own")
    if '"indigo" to AvenAccentTokens' in AVEN_TOKENS_KT.read_text() or re.search(
        r'^\s*"indigo" to ', AVEN_TOKENS_KT.read_text(), re.M
    ):
        failures.append("AvenTokens.kt: Indigo is merged into Violet (E5), no accent entry of its own")
    color_kt = THEME_COLOR_KT.read_text()
    if re.search(r"^\s*INDIGO\(", color_kt, re.M):
        failures.append("ui/theme/Color.kt: AppThemeColor.INDIGO is merged into PURPLE (E5)")
    if '"indigo" to PURPLE' not in color_kt:
        failures.append('ui/theme/Color.kt: a saved "indigo" accent must migrate to PURPLE (E5)')
    settings_js = SETTINGS_JS.read_text()
    if re.search(r'id:\s*"indigo"', settings_js):
        failures.append("src/components/settings-view.js: the accent picker no longer offers Indigo (E5)")
    if not ACCENT_JS.exists() or 'indigo: "purple"' not in ACCENT_JS.read_text():
        failures.append('src/lib/accent.js: a saved "indigo" accent must migrate to "purple" (E5)')
    # R18: settings bubbles are the primary-container SettingsIconBubble.
    for path in sorted(SETTINGS_KT.glob("*.kt")):
        text = path.read_text()
        for match in re.finditer(r"ChompassIconBubble\(", text):
            line = text.count("\n", 0, match.start()) + 1
            failures.append(f"{path.relative_to(ROOT)}:{line}: settings rows use SettingsIconBubble (R18)")
    health = (SETTINGS_KT / "SettingsHealthDataSection.kt").read_text()
    if "DangerSectionCard(title = stringResource(R.string.settings_danger_zone))" not in health:
        failures.append("SettingsHealthDataSection.kt: the danger zone is a DangerSectionCard (error-container)")
    if 'class="danger-zone"' not in settings_js:
        failures.append("src/components/settings-view.js: clear-all sits in the .danger-zone block")
    css = MAIN_CSS.read_text()
    icon_rule = re.search(r"\.settings-hub__icon \{[^}]*\}", css)
    if not icon_rule or "var(--primary-container)" not in icon_rule.group(0):
        failures.append("css/main.css: .settings-hub__icon is a primary-container bubble (R18)")
    onboarding = (ONBOARDING_KT / "OnboardingPrimitives.kt").read_text()
    if "selectionBorder(selected)" not in onboarding:
        failures.append("OnboardingPrimitives.kt: SelectionCard / ChoiceRow use the shared selection border")
    for folder, baseline in SETTINGS_MATERIAL_BASELINE.items():
        count = sum(path.read_text().count("MaterialTheme.colorScheme") for path in folder.glob("*.kt"))
        if count > baseline:
            failures.append(
                f"{folder.relative_to(ROOT)}: {count} MaterialTheme.colorScheme reads (baseline {baseline}); "
                "new code reads AvenTheme.colors"
            )


# Step 10: deprecated step-1 aliases, gone from main.css.
DEPRECATED_WEB_ALIASES = (
    "teal", "teal-deep", "teal-ink", "accent", "accent-light", "accent-text", "accent-ink", "bg",
    "bg-elevated", "text", "muted", "line", "over", "protein", "carbs", "fat", "fiber", "opacity-secondary",
)
DEPRECATED_ALIAS = re.compile(
    r"(?:var\(\s*|^\s*)--(" + "|".join(re.escape(n) for n in DEPRECATED_WEB_ALIASES) + r")\s*[,):]", re.M
)
# Dead AppColors compatibility values removed at step 10 (nothing read them).
DEAD_APP_COLORS = (
    "AppCardLight", "AppCardDark", "SurfaceContainerLowLight", "SurfaceContainerLowDark",
    "SurfaceContainerHighLight", "SurfaceContainerHighDark", "TranslucentSurfaceLight",
    "TranslucentSurfaceDark", "TranslucentFieldLight", "TranslucentFieldDark", "HairlineBorderLight",
    "HairlineBorderDark", "NavBarLight", "NavBarDark", "ActivePillLight", "ActivePillDark",
    "AppBackgroundOled", "AppCardOled", "SurfaceContainerLowOled", "SurfaceContainerHighOled", "NavBarOled",
    "ActivePillOled", "OnOled", "MutedOled", "HairlineBorderOled", "WarningOled", "SuccessOled",
)
# UI glyphs and emojis that are icons, never content (components/Icones). Food
# emojis (🍽 🍲…) and text arrows in sentences (before → after) are content.
UI_GLYPHS = re.compile("[⋮✕✖✎✏⧉ⓘ⌕⇄★☆▾▸▴▼▲›‹↑↓✓✔🔥🖼📷🎤🗑⚙]")
GLYPH_BUTTON = re.compile(r">\s*[×+\-]\s*</button>")
ICON_SOURCE_EXCLUDED = {"__tests__", "demo", "i18n", "chompass-core"}
# Inline 24-unit SVGs (the pre-R5 Material Icons) still in a view, pinned per file.
LEGACY_SVG_BASELINE = {
    "index.html": 3,  # bottom bar: filled home / insights / settings, active state pending
    "src/components/diary-view.js": 8,  # meal icons and four add-food tools drawn for the app
    "src/components/onboarding-view.js": 3,  # pace icons (walk, run, bolt)
    "src/lib/ui/voice-capture.js": 1,  # 28 px mic of the legacy voice sheet
}
ICONS_JS = WEB / "src/lib/icons.js"
WIDGET_KT = KOTLIN_SRC / "app/chompass/widget"


def is_comment(line: str) -> bool:
    stripped = line.strip()
    return stripped.startswith(("//", "*", "/*", "<!--"))


def check_finishing() -> None:
    """Step 10: icons (R5), reduced motion (C12), widgets (R20) and the alias clean-up."""
    css = strip_css_comments(MAIN_CSS.read_text())
    web_files = [p for p in (WEB / "src").rglob("*.js") if not ICON_SOURCE_EXCLUDED & set(p.parts)]
    web_files.append(WEB / "index.html")
    # The dev gallery (dev/components.html) shows the CSS states with plain
    # glyphs; it only has to stay off the removed aliases.
    alias_files = web_files + [WEB / "dev/components.html"]
    for label, text in [("css/main.css", css)] + [
        (str(p.relative_to(WEB)), p.read_text()) for p in alias_files if p.exists()
    ]:
        for match in DEPRECATED_ALIAS.finditer(text):
            line = text.count("\n", 0, match.start()) + 1
            failures.append(f"{label}:{line}: --{match.group(1)} is a removed step-1 alias (use its role)")
    # UI glyphs: views, shell and generated CSS content.
    for path in web_files:
        if not path.exists() or path == ICONS_JS:
            continue
        for number, line in enumerate(path.read_text().splitlines(), start=1):
            if is_comment(line):
                continue
            if UI_GLYPHS.search(line) or GLYPH_BUTTON.search(line):
                failures.append(
                    f"{path.relative_to(WEB)}:{number}: UI glyph or emoji as an icon (import one from src/lib/icons.js)"
                )
    for number, line in enumerate(css.splitlines(), start=1):
        if re.search(r"(?<![-\w])content\s*:", line) and UI_GLYPHS.search(line):
            failures.append(f"css/main.css:{number}: UI glyph in `content` (use an icon mask)")
    icons = ICONS_JS.read_text()
    for match in re.finditer(r"^export const (\w+) = (.*)$", icons, re.M):
        if not match.group(2).startswith("symbol("):
            failures.append(f"src/lib/icons.js: {match.group(1)} is not a Material Symbols Rounded path (symbol(…))")
    for path in web_files:
        if not path.exists():
            continue
        relative = path.relative_to(WEB).as_posix()
        count = path.read_text().count('viewBox="0 0 24 24"')
        allowed = LEGACY_SVG_BASELINE.get(relative, 0)
        if count > allowed:
            failures.append(
                f"{relative}: {count} inline 24-unit SVG icon(s), {allowed} allowed (use src/lib/icons.js)"
            )
    # Reduced motion (C12): nothing longer than 120 ms.
    tokens = TOKENS_CSS.read_text()
    reduced = re.search(r"@media \(prefers-reduced-motion: reduce\) \{\s*:root \{([^}]*)\}", tokens)
    if not reduced:
        failures.append("css/tokens.css: the reduced-motion block of --duration-* is missing")
    else:
        for name, value in re.findall(r"--duration-([a-z]+):\s*(\d+)ms", reduced.group(1)):
            if int(value) > 120:
                failures.append(f"css/tokens.css: reduced --duration-{name} is {value}ms (120 ms at most)")
    catch_all = re.search(
        r"@media \(prefers-reduced-motion: reduce\) \{\s*\*,\s*\*::before,\s*\*::after \{([^}]*)\}", css
    )
    if not catch_all or not all(
        rule in catch_all.group(1)
        for rule in ("animation-duration: 0.01ms !important", "transition-duration: 0.01ms !important")
    ):
        failures.append("css/main.css: the reduced-motion catch-all (animations and transitions cut) is missing")
    for path in (WEB / "src").rglob("*.js"):
        if ICON_SOURCE_EXCLUDED & set(path.parts):
            continue
        text = path.read_text()
        if (".animate(" in text or re.search(r"behavior:\s*['\"]smooth", text)) and "prefers-reduced-motion" not in text:
            failures.append(f"{path.relative_to(WEB)}: animates from script without checking prefers-reduced-motion")
    # Android: dead compatibility values stay gone; widgets read WidgetTheme.
    color_kt = THEME_COLOR_KT.read_text()
    for name in DEAD_APP_COLORS:
        if re.search(r"\bval " + name + r"\b", color_kt):
            failures.append(f"ui/theme/Color.kt: AppColors.{name} was removed at step 10 (read AvenTheme.colors)")
    widget_theme = (WIDGET_KT / "WidgetTheme.kt").read_text()
    if "AvenTokens" not in widget_theme or "surfaceContainer" not in widget_theme:
        failures.append("widget/WidgetTheme.kt: widgets read the AvenTokens roles (surface-container card, R20)")
    for path in sorted(WIDGET_KT.glob("*AppWidget.kt")):
        text = path.read_text()
        if re.search(r"\.cornerRadius\(\s*\d", text) or re.search(r"\.padding\(\s*\d+(?:\.\d+)?\.dp\s*\)", text):
            failures.append(f"{path.relative_to(ROOT)}: widget corners and padding read WidgetTheme (radius-xl, space-12)")
    if "disabledContentProvider" not in (WIDGET_KT / "WaterAppWidget.kt").read_text():
        failures.append("widget/WaterAppWidget.kt: the disabled state uses WidgetTheme.disabledContentProvider (R20)")


def main() -> int:
    check_generated()
    check_web_literals()
    check_web_variables()
    check_kotlin_literals()
    check_web_type()
    check_kotlin_font_sizes()
    check_web_shape_and_space()
    check_kotlin_radii()
    check_web_components()
    check_kotlin_components()
    check_web_sheets()
    check_kotlin_sheets()
    check_home()
    check_food_sheets()
    check_progress()
    check_settings()
    check_finishing()
    if failures:
        print("Design tokens check failed:")
        for failure in dict.fromkeys(failures):
            print(f"  - {failure}")
        return 1
    print(
        "Design tokens OK (generated files; web literals, variables, type sizes, radii, spacing, glass, "
        "focus ring, shared components, the sheet / dialog template, Home roles and bars and the food sheets' "
        "inline styles; Kotlin literals, font sizes, radii, wrapped controls, sheet / dialog containers, R15 "
        "titles, Home roles and bars, E11, the food sheets' buttons and fills, Progress roles and chart redundancy, "
        "Settings bubbles and danger zone, onboarding selection, E5 accent merge; step 10 icons, reduced motion, "
        "widgets and alias clean-up)"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
