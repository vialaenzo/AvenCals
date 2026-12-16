# Asset Credits

## Upstream

AvenCals is based on [Chompass](https://codeberg.org/fitguy/chompass) by fitguy (GPL-3.0-or-later), itself forked from [Fud AI](https://github.com/apoorvdarshan/fud-ai) by Apoorv Darshan (MIT License).

## Barcode nutrition

Barcode product lookups are powered by the [Open Food Facts](https://world.openfoodfacts.org) database, queried live via its public API. Open Food Facts data is available under the [Open Database License (ODbL)](https://opendatacommons.org/licenses/odbl/1-0/). Chompass does not bundle the database: nutrition facts are fetched per scanned barcode. The Add Food sheet can also query Open Food Facts live by product/brand search string when that source is on (on by default; switch it off in Settings or on the search's databases heading; same ODbL terms, query only: never diary data). Product photos shown in the barcode review sheet are fetched per barcode from Open Food Facts' image CDN (`images.openfoodfacts.org`) and are CC BY-SA 3.0; Chompass displays them privately on your device with in-app attribution (the "Data & photo: Open Food Facts" line links to the product page) and never redistributes them.

## Food databases (offline search)

The Add Food sheet reads two bundled offline databases, each under its own license: results keep a provenance badge so the source is never ambiguous:

- **USDA FoodData Central** (Foundation + FNDDS subset, CC0 / public domain): `android/app/src/main/assets/usda/usda_foods.sqlite`, rebuilt from the pinned FoodData Central bulk CSV release by `scripts/build_usda_food_index.py`. Cite USDA when redistributing.
- **Swiss Food Composition Database**: `android/app/src/main/assets/swiss/swiss_foods.sqlite`, built by `scripts/build_swiss_food_index.py`. Source: Federal authorities of the Swiss Confederation, [naehrwertdaten.ch](https://naehrwertdaten.ch). The four localized CSV files (en/de/fr/it) are downloaded into `build/swiss-sfdc/` (gitignored) from the mirror bundle shipped by the [Food You](https://github.com/maksimowiczm/FoodYou) open-source project (GPL-3.0): the underlying data is the official federal dataset, not Food You code. The mirror leaves vitamin A empty, so the builder also downloads the official XLSX per language (v7.1, `naehrwertdaten.ch` downloads) and merges `Vitamin A activity, RAE (µg)` by food name.

## Offline barcode packs (download)

The optional packs in Settings → Food & Entry → Offline product data are separate release assets on AvenCals' GitHub releases (tag `offline-index-<version>`, first built by Chompass), never bundled into the APK:

- **usda-gtins**: USDA FoodData Central branded foods (public domain), built by `scripts/build_usda_gtin_index.py` from the pinned FoodData Central bulk release. Cite USDA when redistributing.
- **off-de**: Open Food Facts Germany slice, built by `scripts/build_off_country_index.py` from the OFF product dataset. Open Food Facts data is available under the [Open Database License (ODbL)](https://opendatacommons.org/licenses/odbl/1-0/); a derived pack is distributed with its source link (recorded in each pack manifest).

## App icon

The Chompass mark — a bitten compass ring with a two-facet needle pointing into the bite — is original artwork by fitguy, distinct from upstream Fud AI artwork (which was provided by the original project owner). Geometry, palette, and motion are transcribed from the design study [`brand/logo-system.html`](brand/logo-system.html), which is the reference for the mark.

`scripts/assets/build_icon_mark.py` emits the three mark SVGs (light, noir, mask) plus the README banner `docs/brand/banner.svg` (its wordmark is outlined from `scripts/assets/fonts/manrope-600.woff2`, Manrope under the SIL Open Font License 1.1); `scripts/generate_icons.py` then emits the launcher density set, adaptive layers, splash marks, and the PWA/store-listing icons (via `resvg`). The script also writes a generated brand preview (`scripts/chompass_icon_master.png`); edit the SVG, not the PNG. The default brand is a cream `#FFF6EC` tile carrying the Ripened ring `#FFD9C2 → #FF9A6C → #E0685E → #8C2E4A` with the ink needle. Plum (the default accent) and Peach share that icon, so changing the default accent needs no asset regeneration.

On API 31+ the splash icon is an `AnimatedVectorDrawable` that follows the study's intro: the ring
trims in over 900 ms, the needle spins three turns (1.45 s) and the dial chomps at 1.08 s. Pre-31
keeps the static PNG, so an old device can never show an empty ring. The animation is decorative
only — it is never a gate on the first frame, so a fast launch may dismiss the splash mid-spin.

The noir (glow) variant is the dark-ground asset: app dark scheme, night splash, and the site
header/OG mark. Tiles come as a pair on Android: the launcher light tiles (brand, themed accents,
favicon, PWA, BIMI) carry the light mark on cream, and the Android night launcher
(`LauncherBrandDark`, `ic_launcher_brand_dark`) carries the RipenedGlow mark on the plum tile
(`#170E16`), enabled by `AndroidAppIconManager` when the system is in night mode and a brand-tile
alias owns the launcher. Accent tiles have no dark variants. The tab
icon (`favicon.svg` served first, plus `favicon.ico` / `img/favicon.png`) is the mark on the
cream tile with one tab-size simplification: the needle's two facets collapse into a solid ink
silhouette, because below ~32px the slivers just anti-alias into a smudge. The tile is opaque,
so one asset serves light and dark tab bars. The needleless ring glyph lives at `img/ring.svg`
(single Ripened mid tone `#E0685E`, t=0.68) for the repo README, where the transparent ring
floats on the host's light/dark theme.

On Android API 26+, home-screen icons use adaptive XML (`mipmap-anydpi-v26`) with a cream or theme-gradient background, a safe-zone foreground logo, and a monochrome layer so the system icon-shape mask and Material You themed icons apply. PWA and store listing icons remain pre-shaped squircles.

## Typeface

All app text (Android and PWA) uses [Manrope](https://github.com/googlefonts/manrope) by The Manrope Project Authors, licensed under the [SIL Open Font License 1.1](https://openfontlicense.org). Both platforms ship the variable file of [google/fonts `ofl/manrope`](https://github.com/google/fonts/tree/main/ofl/manrope) (`Manrope[wght].ttf`): as-is at `android/app/src/main/res/font/manrope.ttf`, and compressed to `web/app/fonts/manrope-variable.woff2` (same glyphs, WOFF2 only). Scripts Manrope does not cover (Arabic, Devanagari, CJK) fall back to the system font. The license text is `third_party/manrope/OFL.txt`.
