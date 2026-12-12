"""Generate AvenIcons.kt (Material Symbols Rounded) and rewrite Icons.* call sites.

usage (from the repo root):
  python3 scripts/android_icons/fetch_symbols.py . <cache dir> scripts/android_icons/overrides.txt
  python3 scripts/android_icons/generate.py . <cache dir> scripts/android_icons/overrides.txt --write

Collects every `Icons.<set>.<Name>` (Material Icons, rewritten to AvenIcons) and
`AvenIcons.<set>.<Name>` used under android/app/src, then writes
ui/icons/AvenIcons.kt from the downloaded SVGs. overrides.txt maps a Compose
name to its Material Symbols name where the snake_case conversion differs.
"""
import re
import sys
from pathlib import Path

root, sym_dir, overrides_file = Path(sys.argv[1]), Path(sys.argv[2]), sys.argv[3]
write = "--write" in sys.argv

OVERRIDES = {}
for line in open(overrides_file):
    line = line.strip()
    if line and not line.startswith("#"):
        k, v = line.split()
        OVERRIDES[k] = v
# Compose names that mean "the outline form": always the fill 0 symbol.
ALWAYS_OUTLINE = {n for n in OVERRIDES if n.endswith(("Outline", "Border")) or n == "MicNone"}


def snake(name):
    if name in OVERRIDES:
        return OVERRIDES[name]
    s = re.sub(r"(?<=[a-z0-9])(?=[A-Z])", "_", name)
    s = re.sub(r"(?<=[A-Za-z])(?=[0-9])", "_", s)
    return s.lower()


SRC = root / "android/app/src"
kt_files = [p for p in SRC.rglob("*.kt")]
USE = re.compile(r"(?<![A-Za-z0-9_.])Icons\.((?:AutoMirrored\.)?(?:Filled|Outlined|Default))\.([A-Za-z0-9_]+)")
AVEN_USE = re.compile(r"(?<![A-Za-z0-9_])AvenIcons\.((?:AutoMirrored\.)?(?:Filled|Outlined))\.([A-Za-z0-9_]+)")
IMPORT = re.compile(r"^import androidx\.compose\.material\.icons\.(automirrored\.)?(filled|outlined)\.([A-Za-z0-9_]+)\n", re.M)
WILDCARD = re.compile(r"^import androidx\.compose\.material\.icons\.(automirrored\.)?(filled|outlined)\.\*\n", re.M)
ICONS_IMPORT = "import androidx.compose.material.icons.Icons\n"

variants = {}  # (group, name) -> fill
for p in kt_files:
    t = p.read_text()
    assert not WILDCARD.search(t), f"wildcard icon import in {p}"
    assert "androidx.compose.material.icons.Icons." not in t, f"qualified icon use in {p}"
    for group, name in USE.findall(t) + AVEN_USE.findall(t):
        group = "Filled" if group == "Default" else group
        fill = 0 if (group.endswith("Outlined") or name in ALWAYS_OUTLINE) else 1
        variants[(group, name)] = fill


def svg_path(name, fill):
    f = sym_dir / f"{snake(name)}_fill{fill}.svg"
    s = f.read_text()
    paths = re.findall(r'<path[^>]* d="([^"]+)"', s)
    assert len(paths) == 1, f
    vb = re.search(r'viewBox="([^"]+)"', s)
    if vb:
        x, y, w, h = (float(v) for v in vb.group(1).split())
    else:
        x, y, w, h = 0.0, 0.0, 24.0, 24.0
    assert x == 0 and w == h, f
    return paths[0], w, y


def num(v):
    return str(int(v)) + "f" if v == int(v) else f"{v}f"


groups = {}
for (group, name), fill in sorted(variants.items()):
    groups.setdefault(group, []).append((name, fill))

out = []
out.append('''package app.chompass.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

// GENERATED from google/material-design-icons (symbols/web/<name>/materialsymbolsrounded,
// weight 400, 24 px): do not edit by hand. Regenerate with
// scripts/android_icons/generate.py when an icon is added.

/**
 * The app's icon set on Android: Material Symbols Rounded, the family of the web
 * (src/lib/icons.js) and of the mockup (design system R5). Same shape as the Material
 * Icons it replaces: [AvenIcons.Filled] are the filled symbols (fill 1, an active or
 * selected state), [AvenIcons.Outlined] the outline ones (fill 0, at rest); the
 * `AutoMirrored` sets flip in right-to-left layouts. Names whose Material Icons form
 * was an outline (FavoriteBorder, CheckCircleOutline…) stay outlines in every set.
 */
object AvenIcons {''')


def emit(indent, entries, mirrored, prefix):
    lines = []
    for name, fill in entries:
        d, vp, top = svg_path(name, fill)
        lines.append(f'{indent}val {name}: ImageVector by lazy {{ symbol("{prefix}.{name}", "{d}", {num(vp)}, {num(top)}{", autoMirror = true" if mirrored else ""}) }}')
    return lines


for group in ("Filled", "Outlined"):
    if group in groups:
        out.append(f"    object {group} {{")
        out += emit("        ", groups[group], False, group)
        out.append("    }")
        out.append("")
mirrored = [g for g in ("AutoMirrored.Filled", "AutoMirrored.Outlined") if g in groups]
if mirrored:
    out.append("    object AutoMirrored {")
    for g in mirrored:
        sub = g.split(".")[1]
        out.append(f"        object {sub} {{")
        out += emit("            ", groups[g], True, g)
        out.append("        }")
    out.append("    }")
if out[-1] == "":
    out.pop()
out.append("}")
out.append('''
/**
 * One symbol: a single path on a [viewport]-unit square grid whose top edge sits at
 * [top] (Material Symbols draw on `0 -960 960 960`, a few older ones on `0 0 24 24`),
 * filled black and tinted by Icon.
 */
private fun symbol(
    name: String,
    pathData: String,
    viewport: Float,
    top: Float,
    autoMirror: Boolean = false,
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = viewport,
    viewportHeight = viewport,
    autoMirror = autoMirror,
)
    .addGroup(translationY = -top)
    .addPath(pathData = addPathNodes(pathData), fill = SolidColor(Color.Black))
    .clearGroup()
    .build()
''')
gen = "\n".join(out)
target = root / "android/app/src/main/java/app/chompass/ui/icons/AvenIcons.kt"

changed = 0
for p in kt_files:
    t = p.read_text()
    if not USE.search(t) and not IMPORT.search(t):
        continue
    n = USE.sub(lambda m: f"AvenIcons.{'Filled' if m.group(1) == 'Default' else m.group(1)}.{m.group(2)}", t)
    n = IMPORT.sub("", n)
    if not re.search(r"(?<![A-Za-z0-9_])Icons\.", n.replace("AvenIcons.", "")):
        n = n.replace(ICONS_IMPORT, "")
    if "AvenIcons." in n and "import app.chompass.ui.icons.AvenIcons\n" not in n:
        m = re.search(r"^import .*\n", n, re.M)
        n = n[:m.start()] + "import app.chompass.ui.icons.AvenIcons\n" + n[m.start():]
    if n != t:
        changed += 1
        if write:
            p.write_text(n)

print(f"{len(variants)} variants in {len(groups)} sets, {changed} files to rewrite, generated {len(gen)} chars")
if write:
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(gen)
