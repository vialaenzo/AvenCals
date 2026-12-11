# Design system v2 — jetons

Source de vérité des couleurs, de la typographie, des rayons, des espacements, du verre et du mouvement de l'app (Android et PWA). Le livrable complet (sections, composants, maquettes) vient de Claude Design. Ce dossier ne garde que ce que le code consomme.

| Fichier | Rôle |
|---|---|
| `tokens/tokens.json` | Jetons avec alias (`{role}`), une valeur par thème : `dark`, `light`, `oled`. |
| `tokens/avencals-ameliore.json` | Les mêmes jetons résolus par thème, plus le tableau des accents (rôles `primary*` et palette de macros nuancée, clair et sombre). |
| `tokens/avencals-actuel.json` | Relevé de l'existant avant la migration (référence, non lu par le code). |

## Générer

```sh
python3 scripts/design_tokens.py          # écrit les deux fichiers ci-dessous
python3 scripts/design_tokens.py --check  # échoue si un fichier généré n'est plus à jour
```

- `web/app/css/tokens.css` : `:root` sombre par défaut, clair selon le système ou `data-theme="light"`, un bloc par `data-accent`, puis les styles de texte (`--t-<style>`, `--t-<style>-size/-line/-weight/-tracking`, classes `.t-<style>` et `.num`), puis `--radius-*`, `--space-*`, `--size-*`, `--opacity-*`, `--glass-*`, `--duration-*` / `--easing-*` et le repli opaque du verre.
- `android/.../ui/theme/AvenTokens.kt` : `AvenTokens.Dark/Light/Oled`, `AvenTokens.accents`, l'objet `AvenType` (un `TextStyle` par style), puis `AvenRadius`, `AvenSpace`, `AvenSize`, `AvenOpacity`, `AvenGlass` et `AvenMotion`.

Ne jamais modifier ces fichiers à la main. `scripts/check_design_tokens.py` (CI et `check_parity.sh`) vérifie aussi :

- qu'aucune couleur littérale n'apparaît dans `main.css` hors du bloc du logo ;
- qu'aucune `var(--x)` n'est indéfinie ;
- qu'aucun nouveau `Color(0x…)` n'apparaît hors de `ui/theme/` ;
- qu'aucune taille de police n'est écrite en dur : sur le web, chaque `font-size` de `main.css` et des styles en ligne des vues lit un `var(--t-<style>-size)` (les glyphes, emoji et unités SVG portent le commentaire `/* glyph: … */`) ; sur Android, pas de `fontSize = N.sp` hors de `ui/theme/` (les fichiers restants sont épinglés avec leur compte, comme les couleurs) ;
- qu'aucun rayon ni espacement n'est écrit en dur dans `main.css` : chaque `border-radius` lit un `var(--radius-<palier>)` (ou `0`, `50%`, `inherit`), chaque `padding` / `margin` / `gap` un `var(--space-<n>)` ; les décalages de mise en page qui ne sont pas des espacements (centrage, réserves sous la barre, logo) portent `/* layout: … */` ;
- que chaque `backdrop-filter` de `main.css` vaut `var(--glass-filter)` et que `main.css` ne redéfinit aucun nom de `tokens.css` (sauf l'alias `--radius-card`) ;
- qu'aucun `RoundedCornerShape(N.dp)` ni `cornerRadius = N.dp` n'apparaît hors de `ui/theme/` sur Android.

## Utiliser

- **Web** : un rôle, jamais une valeur. Par exemple `var(--surface-container)`, `var(--on-surface-variant)` ou `var(--primary)`. Les anciens noms (`--teal`, `--bg`, `--muted`, `--line`…) restent des alias dépréciés jusqu'à l'étape 10. Attention : l'ancienne `--surface` (surface surélevée) s'appelle désormais `--surface-container-high`, et `--surface` désigne le fond de page.
- **Android** : `AvenTheme.colors` donne tous les rôles du thème actif. Le `ColorScheme` Material en est une projection de compatibilité : son `surface` reste la carte et son `background` la page, jusqu'à l'étape des composants. `AppColors.Protein/Carbs/Fat/Fiber/Sugar` suivent l'accent et le thème.

## Typographie

13 styles nommés (section 2.4 du livrable) plus `mono` :

| Style | Taille / interligne | Graisse | Usage |
|---|---|---|---|
| `num-hero` | 44 / 48 | 700 | chiffre héros (kcal mangées) |
| `num-lg` | 28 / 32 | 700 | grandes valeurs, jauge compacte |
| `num-md` | 20 / 24 | 700 | valeurs de cartes (pas, eau, jeûne) |
| `num-sm` | 15 / 20 | 600 | kcal des lignes, valeurs de nutriments |
| `title-screen` | 28 / 34 | 700 | titre d'écran, onboarding |
| `title-sheet` | 20 / 26 | 700 | titre de fiche et de dialogue |
| `title-section` | 16 / 22 | 700 | titre de section ou de carte |
| `body-lg` | 16 / 24 | 500 | champs, paragraphes |
| `body` | 14 / 20 | 500 | texte courant, titres de lignes |
| `label` | 14 / 20 | 600 | boutons, onglets, menus |
| `label-sm` | 12 / 16 | 600 | puces, badges, barre du bas |
| `caption` | 12 / 16 | 500 | heure, portion, aide |
| `overline` | 11 / 14 | 700, +0,06 em | micro-libellés en capitales, axes |

- **Web** : `font-size: var(--t-body-size)` pour une taille seule, `font: var(--t-body)` ou la classe `.t-body` pour le style entier. Toute valeur qui change porte `font-variant-numeric: tabular-nums` (les `num-*` l'ont déjà, sinon la classe `.num`).
- **Android** : `Text(…, style = AvenType.body)`, ou `fontSize = AvenType.body.fontSize` quand le composant ne prend qu'une taille. `MaterialTheme.typography` est rempli depuis `AvenType` (`bodyLarge/Medium/Small`, `titleLarge/Medium`, `labelLarge/Medium/Small`, `headlineSmall`). Les `num*` ont `fontFeatureSettings = "tnum"` ; ailleurs, `style.tabular()`.
- **Police** : la famille reste celle du système (`--font-body`, `FontFamily.Default`) tant que Manrope (E1) n'est pas décidée ; seule l'échelle s'applique.
- **Longueur (R15)** : sur le web, les titres de fiche, de dialogue et de sous-page passent sur deux lignes au maximum puis une ellipse.

## Rayons, espacements, verre et mouvement

| Rayon | Valeur | Usage |
|---|---|---|
| `radius-xs` | 4 | barres fines, repères |
| `radius-sm` | 8 | mini puces, badges, info-bulles |
| `radius-md` | 12 | champs, tuiles, vignettes, menus |
| `radius-lg` | 16 | lignes groupées, snackbars, cartes internes |
| `radius-xl` | 20 | cartes d'écran (voir ci-dessous) |
| `radius-2xl` | 28 | fiches, dialogues |
| `radius-full` | 999 | boutons, puces, FAB, pilules |

- **Cartes d'écran** : la cible est `radius-xl` (20), mais la question 7.10 n'est pas tranchée. Elles lisent donc un alias qui vaut `radius-lg` (16) : `--radius-card` dans `main.css`, `AvenCardRadius` / `AvenCardShape` dans `Shape.kt`. Un seul endroit à changer par plateforme. Sur Android, les cartes qui passent par `MaterialTheme.shapes.large` devront aussi passer à `AvenCardShape` à ce moment-là.
- **Champs** à 12, **boutons** en pilule (`CapsuleShape` sur Android). Les emplacements Material (`MaterialTheme.shapes`) suivent l'échelle : extraSmall 4, small 8, medium 12, large 16, extraLarge 28.
- **Espacements** : `space-2`, `4`, `8`, `12`, `16`, `20`, `24`, `32`, `40`, rien d'autre. Sur le web ils sont en rem (`space-16` = 1rem) pour suivre la taille de texte du navigateur, comme la typographie ; les anciennes valeurs ont été ramenées au palier le plus proche (à égalité, le plus petit). Sur Android, `AvenSpace.s16` ; `AppSpacing` lit ces valeurs. Les `N.dp` d'Android et les styles en ligne des vues web ne sont pas encore vérifiés : ils passent sur l'échelle écran par écran dans les étapes suivantes.
- **Verre** : web `background: var(--glass-sheet | --glass-dialog | --glass-card | --nav-bar)` plus `backdrop-filter: var(--glass-filter)` (flou 18, saturation 1,2). Sans `backdrop-filter` ou avec `prefers-reduced-motion`, `tokens.css` rend chaque teinte opaque (`surface-container` ou `surface-container-high`) et coupe le flou ; le filet et `shadow-highlight` restent (C14). Android : `GlassStrength` lit `AvenGlass` (flou 12 / 18 / 24, opacités des fiches et dialogues) ; le trait `glassBlur` est coupé sous Android 12, en économie d'énergie et sans animations, ce qui rend fiches et dialogues opaques.
- **Élévation** : fiche `shadow-sheet` + `shadow-highlight`, dialogue `shadow-fab` + `shadow-highlight`.
- **Mouvement** : web `var(--duration-instant | fast | base | sheet | slow)` et `var(--easing-standard | exit | bounce)`, raccourcis par `prefers-reduced-motion` (120 ms, sans rebond). Android : `AvenMotion`, lu par `AppMotion` (`TweenFastMs`, `TweenDefaultMs`, `TweenSheetMs`, `TweenNavMs`, `EasingStandard`, `EasingDecelerate` = `easing-exit`, `EasingBounce`, `fillSpring` = `spring-gauge`, `spatialSpring` = `spring-move`, `pressSpring` + `PressScale` = `spring-press`). Les animations décoratives (logo, scanner, boucles) gardent leurs durées.

## Plan de migration

1. Jetons de couleur et nommage.
2. Typographie.
3. Rayons, espacements, élévation, verre et mouvement (cette étape).
4. Composants.
5. Fiches.
6. Accueil.
7. Écrans secondaires.
8. Graphiques.
9. Réglages et logo.
10. Icônes, widgets et nettoyage des alias.
