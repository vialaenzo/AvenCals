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
- `android/.../ui/theme/AvenTokens.kt` : `AvenTokens.Dark/Light/Oled`, `AvenTokens.accents`, l'objet `AvenType` (un `TextStyle` par style), puis `AvenRadius`, `AvenSpace`, `AvenSize`, `AvenOpacity`, `AvenGlass`, `AvenMotion` et les ombres `AvenShadowTokens.Dark/Light/Oled` (`shadow-*` : décalage vertical, flou, couleur, `inset` pour le reflet).

Ne jamais modifier ces fichiers à la main. `scripts/check_design_tokens.py` (CI et `check_parity.sh`) vérifie aussi :

- qu'aucune couleur littérale n'apparaît dans `main.css` hors du bloc du logo ;
- qu'aucune `var(--x)` n'est indéfinie ;
- qu'aucun nouveau `Color(0x…)` n'apparaît hors de `ui/theme/` ;
- qu'aucune taille de police n'est écrite en dur : sur le web, chaque `font-size` de `main.css` et des styles en ligne des vues lit un `var(--t-<style>-size)` (les glyphes, emoji et unités SVG portent le commentaire `/* glyph: … */`) ; sur Android, pas de `fontSize = N.sp` hors de `ui/theme/` (les fichiers restants sont épinglés avec leur compte, comme les couleurs) ;
- qu'aucun rayon ni espacement n'est écrit en dur dans `main.css` : chaque `border-radius` lit un `var(--radius-<palier>)` (ou `0`, `50%`, `inherit`), chaque `padding` / `margin` / `gap` un `var(--space-<n>)` ; les décalages de mise en page qui ne sont pas des espacements (centrage, réserves sous la barre, logo) portent `/* layout: … */` ;
- que chaque `backdrop-filter` de `main.css` vaut `var(--glass-filter)` et que `main.css` ne redéfinit aucun nom de `tokens.css` (sauf l'alias `--radius-card`) ;
- qu'aucun `RoundedCornerShape(N.dp)` ni `cornerRadius = N.dp` n'apparaît hors de `ui/theme/` sur Android.

## Utiliser

- **Web** : un rôle, jamais une valeur. Par exemple `var(--surface-container)`, `var(--on-surface-variant)` ou `var(--primary)`. Les anciens noms (`--teal`, `--bg`, `--muted`, `--line`…) ont été supprimés à l'étape 10 ; le lint refuse leur retour. Attention : l'ancienne `--surface` (surface surélevée) s'appelle désormais `--surface-container-high`, et `--surface` désigne le fond de page.
- **Android** : `AvenTheme.colors` donne tous les rôles du thème actif. Le `ColorScheme` Material en est une projection de compatibilité : son `surface` reste la carte, son `background` la page et son `outline` le séparateur. L'étape 4 l'a gardée (trop d'appels explicites et implicites à migrer sans compilateur) ; les composants de base lisent les vrais rôles dans `AvenTheme.colors`, les écrans suivront. `AppColors.Protein/Carbs/Fat/Fiber/Sugar` suivent l'accent et le thème.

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
- **Police** : Manrope (E1, décidé avec la maquette), un seul fichier variable sur les deux plateformes : `web/app/fonts/manrope-variable.woff2` derrière `--font-body` / `--font-display`, `res/font/manrope.ttf` derrière `AvenFontFamily` (`AvenFonts.kt`). Latin, latin étendu, cyrillique et grec ; l'arabe, le devanagari et le CJK passent à la police du système. Crédit dans `docs/ASSET_CREDITS.md`.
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

- **Cartes d'écran** : `radius-xl` (20) comme la maquette (question 7.10 tranchée), via l'alias `--radius-card` dans `main.css` et `AvenCardRadius` / `AvenCardShape` dans `Shape.kt`. Les lignes groupées restent à `radius-lg` (16, `--r-row` de la maquette) : sur Android, les cartes qui passent encore par `MaterialTheme.shapes.large` passent à `AvenCardShape` écran par écran.
- **Champs** à 12, **boutons** en pilule (`CapsuleShape` sur Android). Les emplacements Material (`MaterialTheme.shapes`) suivent l'échelle : extraSmall 4, small 8, medium 12, large 16, extraLarge 28.
- **Espacements** : `space-2`, `4`, `8`, `12`, `16`, `20`, `24`, `32`, `40`, rien d'autre. Sur le web ils sont en rem (`space-16` = 1rem) pour suivre la taille de texte du navigateur, comme la typographie ; les anciennes valeurs ont été ramenées au palier le plus proche (à égalité, le plus petit). Sur Android, `AvenSpace.s16` ; `AppSpacing` lit ces valeurs. Les `N.dp` d'Android et les styles en ligne des vues web ne sont pas encore vérifiés : ils passent sur l'échelle écran par écran dans les étapes suivantes.
- **Verre** : web `background: var(--glass-sheet | --glass-dialog | --glass-card | --nav-bar)` plus `backdrop-filter: var(--glass-filter)` (flou 18, saturation 1,2). Sans `backdrop-filter` ou avec `prefers-reduced-motion`, `tokens.css` rend chaque teinte opaque (`surface-container` ou `surface-container-high`) et coupe le flou ; le filet et `shadow-highlight` restent (C14). Android : `GlassStrength` lit `AvenGlass` (flou 12 / 18 / 24, opacités des fiches et dialogues) ; le trait `glassBlur` est coupé sous Android 12, en économie d'énergie et sans animations, ce qui rend fiches et dialogues opaques.
- **Élévation** : fiche `shadow-sheet` + `shadow-highlight`, dialogue `shadow-fab` + `shadow-highlight`, FAB `shadow-fab` + `shadow-glow`, barre de navigation flottante `shadow-fab` + `shadow-highlight`. Android : `AvenTheme.shadows` (thème actif) et `Modifier.avenDropShadow(forme, ombre)` / `avenInnerHighlight` (`ui/components/AvenShadow.kt`, sur `dropShadow` / `innerShadow` de Compose) ; `shadow-glow` se dessine avec le `primary` actif à l'opacité du jeton.
- **Mouvement** : web `var(--duration-instant | fast | base | sheet | slow)` et `var(--easing-standard | exit | bounce)`, raccourcis par `prefers-reduced-motion` (120 ms, sans rebond). Android : `AvenMotion`, lu par `AppMotion` (`TweenFastMs`, `TweenDefaultMs`, `TweenSheetMs`, `TweenNavMs`, `EasingStandard`, `EasingDecelerate` = `easing-exit`, `EasingBounce`, `fillSpring` = `spring-gauge`, `spatialSpring` = `spring-move`, `pressSpring` + `PressScale` = `spring-press`). Les animations décoratives (logo, scanner, boucles) gardent leurs durées.

## Composants

Une seule définition par composant ; la page `web/app/dev/components.html` (servie avec l'appli, ni liée ni mise en cache par le service worker) montre tous les états, et `AvenControlsPreview.kt` fait de même en `@Preview` sur Android.

| Composant | Web (`main.css`) | Android (`ui/components`) |
|---|---|---|
| Bouton | `.btn` (secondaire, contour), `.btn--primary`, `--tonal`, `--text`, `--danger`, `--sm`, `--block` ; chargement `aria-busy="true"` | `AvenButton(variant = Primary / Tonal / Secondary / Text / Danger / DangerText, loading, compact)` ; `ChompassPrimaryButton` le délègue |
| FAB | `.fab` (56, primary, `shadow-fab` + halo) | `AvenFab` : 56, `primary` / `on-primary`, icône de 28, `shadow-fab` + halo `shadow-glow` au lieu de l'élévation Material (un autre conteneur garde `shadow-fab` seul) ; sur l'Accueil, à 16 du bord droit et 96 au-dessus de l'encart système (`.fabs`) |
| Champ | `.input`, `.field input/select/textarea`, `.field__help`, `.field__error`, `.search-field` | `AvenField` (libellé au-dessus, maquette `.a-field`), `ChompassTextField(isError, supportingText)`, `avenTextFieldColors()` pour un `OutlinedTextField` brut |
| Puce | `.chip` (action), `.chip--filter`, sélection `aria-pressed` / `.is-active`, `.chip--macro`, `--daytype`, `--planned` | `AvenFilterChip` |
| Interrupteur, case, radio | `.switch` dans une ligne `.field--switch` (E3 tranché), cases et radios natives stylées | `AvenSwitch` ; `Checkbox` / `RadioButton` Material |
| Onglets segmentés | `.seg` ; chaque segment prend la largeur de son libellé ; sous 300 px de barre, 13 px et marge 4 (requête de conteneur) | `ChompassSegmentedTabs` (même règle, `segmentWidths`), `UnitToggle` |
| Carte de sélection | `.select-card`, `.select-card__check` | (étapes d'écran) |
| Roue, curseur | `.wheel` (ligne de 40, bande `primary-container` à 40 %), `input[type=range]` natif, `--slider-color` | `WheelFrame` (200 de haut, une bande `primary-container` à 70 % pour toutes les colonnes, fondus de 64) ; `WheelPicker`, `NumericWheelPicker`, `SplitDecimalWheelPicker`, `DateWheelPicker`… s'y posent ; `avenSliderColors()` |

- **Sélection** : `primary-container` / `on-primary-container`, ou `primary` pour un contrôle plein (interrupteur, case, radio).
- **Focus (C7)** : anneau de 2 (`--size-focus`) couleur `--focus`, décalé de 2, sur tout élément atteint au clavier (`:focus-visible`). Un `outline: none` ne passe le lint qu'avec un commentaire `/* focus: … */` qui nomme ce qui le remplace. Android : `Modifier.avenFocusRing`, déjà posé par `AvenButton` et les segments.
- **Cibles (C11)** : 48 dp sur Android, 44 px au moins sur le web. Un contrôle visuellement plus petit (puce, bouton compact, segment, flèches de date) agrandit sa zone de toucher par un `::after`.
- **États** : survol 8 %, appui 12 % (calque `currentColor` en `background-image`, d'où `background-color` pour les variantes) ; désactivé 38 % pour le contenu, 12 % pour le conteneur.
- **Lint** : une seule règle de base pour `.btn`, `.chip`, `.seg`, `.switch`, `.select-card`, `.field__help` ; pas de nouvelle classe « chip » hors de la liste figée ; sur Android, pas de `Switch`, `FilterChip`, `FilledTonalButton` ni `FloatingActionButton` Material hors d'`AvenControls.kt`, et tout `OutlinedTextField` passe `colors =`.

## Fiches, dialogues et messages

Un seul gabarit par conteneur, sur les deux plateformes. Les fiches et dialogues ne stylent plus leur conteneur : seulement leur contenu.

| Élément | Web | Android |
|---|---|---|
| Fiche (BottomSheet) | `openSheet({ title, body, size })` (`src/lib/ui/sheet.js`) : voile `--scrim`, panneau `--glass-sheet` + flou, `radius-2xl` en haut, filet, `shadow-sheet`, poignée 32 × 4 à 40 %, titre `title-sheet`, filet sous le titre dès que le corps défile (`.is-scrolled`). Taille auto (au plus 92 %) ou `size: "tall"` (92 %, hauteur stable pendant que les résultats changent : éditeur de recette). Dès 900 px, carte centrée de 32 rem aux quatre coins arrondis | `ChompassBottomSheet`, sa variante à pied fixe, `ChompassSheetDefaults` (fond `surfaceContainer`, voile `scrim`), poignée `ChompassSheetHandle` (32 × 4 à 40 %, 8 au-dessus, rien dessous), corps `AvenSheetBody` / `AvenSheetBodyColumn` |
| En-tête de fiche (E7) | `.sheet__header` (`openSheet` avec un `title`) : Annuler en texte à gauche, titre centré sur deux lignes, colonne de fin vide ; `cancel: false` quand le corps a déjà son Annuler (dictée) | `SheetReviewToolbar` : 56 de haut, Annuler en texte à gauche, titre centré sur deux lignes, action en texte à droite (ou colonne vide de la largeur d'Annuler), `pinned` pour le filet dessous ; `OptionPickerSheet` l'utilise, les autres fiches suivent écran par écran |
| Barre d'action collante | `.sheet__bar` : en bas du corps, sur verre, filet au-dessus ; action texte à gauche, pilule principale | `SheetStickyPrimaryBar` (même disposition, marges 12 / 16 / 16, `primaryLoading`, action destructive « Supprimer » en `error` tout à gauche avec `destructiveLabel`) |
| Ligne de fiche | `.sheet-row` : 56 de haut, `surface-container-high` à 72 %, filet, `radius-lg` | `SheetPillRow`, `SheetPillCard`, `SheetHairline` |
| Menu | `.sheet-actions` (lignes de 48, `body`, destructif en `error`, choix en `primary`) | `SheetGlassDropdownMenu` (`glass-menu`, rayon 12, 180 à 280) et `SheetGlassDropdownMenuItem(destructive)` |
| Dialogue | `mountDialog` (`src/lib/ui/dialog.js`) : 280 à 400, `radius-2xl`, marge 24, `--glass-dialog`, entrée échelle 0,95 + fondu. Quatre variantes : `openConfirm` (`alertdialog`), `openInput`, `openWheelDialog`, `openInfo` | `ChompassDialog`, `ChompassConfirmDialog(destructive)`, `ChompassInfoDialog`, `ChompassDialogTitle`, `ChompassDialogBubble`, `ChompassDialogActions` |
| Snackbar (E8) | `.toast` : 48 de haut au moins, `surface-container-highest`, `radius-lg`, filet, ombre `shadow-fab`, texte `.toast__text` qui s'étire, action texte `primary` à droite, `role="status"` | `ChompassSnackbarHost` : `surface-container-highest`, `radius-lg`, action `primary` |
| Bandeau | `.banner` (+ `--highlight`, `--warning`, `--error`, `__icon`, `__text`, `__actions`, `__close` 48) : installation, valeurs manquantes, mise à jour | `AvenBanner(variant)`, `AvenInlineSnackbar` |

- **Actions de dialogue** : à droite, espacées de 8 ; Annuler en bouton texte, l'action en pilule (`error` si elle détruit). Quand elles ne tiennent pas sur une ligne (allemand), elles s'empilent, l'action au-dessus.
- **Titres (R15)** : une fiche ou un dialogue a un titre sur deux lignes au plus, puis des points de suspension (`maxLines = 2` sur Android, `line-clamp: 2` sur le web).
- **Mouvement réduit** : fiches et dialogues apparaissent en fondu, sans glissement ni échelle.
- **Hors gabarit** (épinglés dans le lint) : la caméra et le scanner plein écran (`Dialog`), les sélecteurs système de date et d'heure (`EditFoodEntrySheet`, option de l'utilisateur) et le calendrier de plage de l'export (`DatePickerDialog` Material).
- **Tranchés avec la maquette** : E7 (en-tête commun de fiche) et E8 (snackbar web).
- **Lint** : sur le web, aucun sélecteur hors gabarit n'atteint `.sheet__panel`, `.sheet__body`, `.sheet__scrim`, `.sheet__handle`, `.dialog__panel` ni `.dialog__scrim`, et `--glass-sheet`, `--glass-dialog`, `--scrim`, `--shadow-sheet` ne sont lus que par le gabarit ; `.banner` a une seule règle de base. Sur Android, pas de `ModalBottomSheet`, `AlertDialog`, `BasicAlertDialog`, `Dialog`, `DatePickerDialog`, `TimePickerDialog`, `SnackbarHost`, `Snackbar` ni `DropdownMenu` brut hors des fichiers du gabarit (exceptions épinglées par fichier), tout titre `titleSheet` / `titleLarge` passe `maxLines`, et une fiche ne lit pas `surfaceContainerLow`.

## Accueil

L'écran d'accueil lit les rôles réels (`AvenTheme.colors` sur Android, rôles CSS sur le web), jamais le bleu des protéines pour l'énergie.

| Élément | Web (`diary-view.js`, `main.css`) | Android |
|---|---|---|
| Bande des jours | `.week-day` : cercle `size-day`, lettre `overline`, chiffre `num-sm` ; aujourd'hui = anneau 2 `primary`, sélection = disque `primary` ; jour marqué non suivi = tiret `untracked` (`.is-untracked`) ; chaque jour porte sa date complète | `WeekStrip` : chiffre en `label`, lettre toujours atténuée (même sélectionnée), aujourd'hui = anneau 2 `primary` autour d'un chiffre `on-surface`, point de type de 6 cerclé de 1 `surface`, jours à venir à 0,38 (toujours sélectionnables pour planifier), 4 entre les lignes |
| Jauge | arc mobile et barre bureau : piste `surface-container-highest`, mangé `kcal` (dégradé), zone d'activité `hc-estimate` ; au-delà de l'objectif, fin hachurée `error` + icône + « X en trop » (`diary.calories_over`) | `CalorieHero`, 5 dispositions : piste `onSurface` à 10 % (le code du prototype l'emporte), `kcal`, `kcalPlanned`, zone d'activité `energyActiveFill` à 35 % en tirets 2 / 4 sous le mangé, bandes Health Connect sur un anneau extérieur de 4 (`hcNow` puis `hcEstimate`, `success` au-delà de la projection) ; dépassement haché + icône + `home_calories_over` |
| Dépense active | `.gauge-burn` : flamme `local_fire_department` en `energy-active`, vrai bouton ; sur mobile, centré sous le chiffre par une légende `1fr · auto · 1fr` (`.gauge-legend`) | disposition par défaut : pastille `.a-act` (`energyActive` à 12 %, 44 de haut, flamme 18, `label`) au centre d'une légende `1fr · auto · 1fr` sous l'arc, « +X prévu » au début de la colonne de droite ; les dispositions compactes gardent la légende en `caption` |
| Ligne de macro (R23) | `macroLineStatus()` (`home-nutrients.js`) : consommé `num-sm` puis « / objectif » atténué ; sous la barre « X g restants », ou « X g dépassé » en `error` avec l'icône, ou coche `success` ; dépassement haché | tubes (`MacroCard` classique) ; la bande et les lignes fines gardent leurs signes « −84 / +12 / ✓ » (largeur de 69 dp), recolorés |
| Barres (R9) | `.water-bar`, `.macro-row__track` : `size-bar` (6), bouts `radius-xs` ; limite de caféine ou de nicotine dépassée = hachures + valeur `warning` | `AvenTrackerBar` (6, `radius-xs`, hachures `warning`) |
| Journal | en-tête : bulle 32 `surface-container-high`, titre `title-section` ; ligne : kcal `num-sm` en `kcal` ; glissés `error-container` + icône `delete`, `primary-container` + icône ; lettres de macros en `macro-*-text` (R21) | une carte liste `surface-container-low` par repas (`SectionCardWrapper` : un seul filet autour, filets pleine largeur entre les lignes) ; ligne `.a-food` (`FoodRow`, 10 / 12) : vignette 56 (72 en disposition classique), nom `body`, cœur 16, heure atténuée (+ « PRÉVU » `AvenMiniBadge`), kcal `num-sm` en `kcal` et portion atténuée, lettres de macros (`MacroLetters`, même rendu pour les autres puces choisies) ; en-tête de repas à 20 du bord, lettres « 27P » de `A.mac` ; mêmes fonds de glissé |
| Rythme (R14) | `.home-group` : 8 entre les cartes d'un groupe, 24 entre les groupes (jauge, suivis, note, journal) | mêmes valeurs dans `HomeScreen` |

- **Hachures** : web `repeating-linear-gradient(-45deg, …)` sur `--hatch` (motif SVG `#calorie-ring-hatch` pour l'arc), Android `rememberHatchBrush()` (`HatchBrush.kt`).
- **Aperçus** : `HomeGaugePreview.kt` montre les 5 dispositions de jauge (sous l'objectif, prévu + dépense active, dépassement) et les états de la ligne de macro, en clair et en sombre.
- **En attente** : E10 (arc sur le bureau) n'est pas tranché ; le web garde l'arc sur mobile et la barre sur bureau. E2 et E6 sont tranchés par la maquette (design v3, Accueil).
- **Lint** : pas d'emoji 🔥 dans les sources de l'Accueil ; la jauge, la légende et la bande des jours ne lisent ni `--macro-protein`, ni `--tertiary`, ni `--teal` (Android : pas de `colorScheme.tertiary` dans `HomeCalorieHero.kt` et `WeekStrip.kt`) ; `.water-bar` et `.macro-row__track` font `var(--size-bar)` ; les cartes de suivi Android dessinent `AvenTrackerBar`, pas de `LinearProgressIndicator`.

## Ajouter un aliment et fiches d'aliment

La fiche « Ajouter un aliment » et les fiches qu'elle ouvre (revue, modification, aliment enregistré, recette, repas enregistrés, composer un repas, avant l'analyse, décrire, historique, voix, scanner, file d'analyse, copier, coller, compléter, détails nutritionnels, imports) lisent les rôles réels. Leur comportement ne change pas.

| Élément | Web | Android |
|---|---|---|
| Recherche (R12) | `searchBoxHtml()` (`src/lib/ui/search-box.js`) : loupe, puis indicateur de chargement pendant la recherche Open Food Facts, bouton « Effacer » dès qu'il y a du texte (repas enregistrés, ingrédients de recette) | `AddFoodSearchField` : pilule `surface-container-high`, bord 1 `outline`, 2 `primary` au focus, 14 avant la loupe et 10 entre les parties ; micro de 22 quand le champ est vide, « Analyser » sur un disque `primary-container` ET « Effacer » dès qu'il y a du texte (« Effacer » seul sans IA) ; le champ garde ses quatre lignes au plus (Codeberg #191) |
| Outils | grille `.add-food-tile` : 64 de haut, icône 24 `primary`, libellé `label-sm` sur une ligne, au plus quatre par rangée, une tuile plus longue prend sa place et la rangée passe à la ligne ; rebond `tile-pop`, fondu seul (`tile-fade`) avec `prefers-reduced-motion` | Photo · Voir plus · Code-barres (`AddFoodToolTile`) : même tuile (icône 22, 6 entre les tuiles), largeur donnée par le libellé plus une part égale du reste (`segmentWidths`, comme les onglets), parts égales et points de suspension quand rien ne tient ; les outils et les onglets s'effacent pendant une recherche |
| Suivis (E11) | plus de zone eau dans la fiche : l'eau se note depuis sa carte de l'Accueil (+250 / +500 / +750, personnalisé, annuler) | plus de tuile ni de zone « Suivis » : eau, nicotine et caféine se notent depuis la fiche d'historique ouverte par leur carte de l'Accueil (`WaterQuickLogRow`, `NicotineQuickLogRow`, `CaffeineQuickLogRow`, mêmes préréglages et même « Personnalisé ») ; le jeûne démarre et s'arrête sur sa carte |
| Suggestions | liste groupée `.recents-list` (`surface-container-high` à 72 %, filet, `radius-lg`), lignes `.saved-row` : vignette 44 `radius-md`, nom `body`, kcal en `kcal`, `.empty-state--inline` quand il n'y a rien | `AddFoodSuggestionRow` (`sugRow`) : lignes d'UNE carte liste par source (`avenListCardItem`, la carte `.a-list` découpée en éléments paresseux, filets entre les lignes), 64 de haut, vignette 44 `surface-container-high`, nom `body`, légende « kcal (en `kcal`) · source · portion », `MacroLetters` sur chaque ligne ; appui sur la ligne = Vérifier, ⊕ nu (`add_circle` 26 `primary`, cible 48) = ajout immédiat, coche `success` 1,2 s et snackbar dans la fiche (un résultat de base ouvre Vérifier : sa portion reste à confirmer) ; titres de section `overline` à gauche, spinner de 12 et deux lignes squelette pendant la recherche, carte `low` avec une bulle `search_off` de 56 quand rien ne correspond ; puce Open Food Facts = puce de filtre sélectionnée avec coche |
| En-têtes et chiffres | `.entry-section__title`, `.nutrition-detail__heading` en `overline` | `SheetSectionHeader` en `overline`, capitales, `on-surface` ; `SheetNutritionRow` en `num-sm` |
| Détails nutritionnels (R23) | `.nutrition-detail__list` groupée ; protéines, glucides, lipides (plancher) et sucres portent « X g restants », « X g en trop » en `error` avec l'icône, ou la coche `success` | `NutritionDetailSheet` : même ligne sous le libellé (`nutritionLineStatus()`, même règle que `macroLineStatus()`), kcal en `kcal` |
| Textes d'aide | `.sheet-hint` (`--flush`, `--status`, `--inset`) et `.empty-state` remplacent les styles en ligne | — |

- **Jetons** : `size-icon-xs` (16), `size-tile` (64), `size-row-suggestion` (64).
- **Lint** : la fiche web n'a plus de `data-sheet-water` ; `AddFoodSheet.kt` et `AddFoodSearchSection.kt` ne prennent plus de paramètre de suivi, et `HomeScreen.kt` donne toujours les lignes de saisie rapide aux fiches d'historique. Les vues web des fiches d'aliment n'ont plus de `style="…"` statique (sauf les propriétés `--x` ; `diary-view.js` garde 4 styles pour la fiche du type de jour). Les fiches Android n'ajoutent ni `TextButton`, `OutlinedButton` ou `AssistChip` brut, ni fond `.background(… .copy(alpha = …))` : un plafond par fichier, à baisser.

## Progrès

L'écran Progrès (et Mesures corporelles sur le web) lit les rôles réels ; ses données et ses calculs ne changent pas. Règle de la section 2.2 : **aucune série n'est codée par la couleur seule**.

| Élément | Web (`progress-view.js`, `charts.js`, `main.css`) | Android (`ui/progress/`) |
|---|---|---|
| Ligne de période | `.seg.range-seg` (onglets segmentés de l'étape 4, `aria-pressed`) | `TimeRangePicker` = `ChompassSegmentedTabs` |
| Puces de séries | `.chip--filter` (inchangées) | `AvenFilterChip` ; légende sous le graphique : trait de 16 dp au motif de la série (`SeriesLegendSwatch`) |
| Axes, grille, infobulle | grille `--outline-variant`, libellés `--on-surface-variant` ; `.chart-tip` en `surface-container-highest`, `radius-sm`, `label-sm`, `shadow-fab` | grille `outlineVariant`, libellés `onSurfaceVariant`, repère d'inspection `outline` |
| Séries (redondance) | brut = trait plein + points (jusqu'à 40) ; tendance = tirets neutres `on-surface-variant` (plus le bleu des protéines) ; objectif = tirets `4 4` | courbes superposées : plein, tirets longs, pointillés, tiret-point (`overlaySeriesDashDp`) ; la pastille de légende reprend le motif |
| Calories | barres `kcal`, dépassement hachuré `error` (`hatchPatternSvg`) ; légende « Objectif » en tirets | barres `kcal`, dépassement hachuré `error` (`rememberHatchBrush`) ; règle d'objectif `onSurfaceVariant` en tirets ; légende « Objectif » + « Jour non suivi » hachuré |
| Non suivi | (le web n'affiche pas les jours non suivis sur ses graphiques) | bandes hachurées `untracked` (`rememberUntrackedBrush`, demi-alpha pour une semaine partielle), colonne hachurée sur le graphique des calories, tirets du couloir en `untracked` |
| StatBadge | tuile `surface-container-high`, `radius-md`, valeur `num-sm` (`num-md` dès 400 px), légende `caption` | tuile `surfaceContainerHigh`, `radius-md`, valeur `numMd` réduite pour tenir, légende `caption` |
| Cartes | titres `title-section` (`.progress-title--card`), textes `.progress-note`, Prévision et Phases sans style en ligne | lecture d'`AvenTheme.colors` partout (cartes, fiche de synchronisation de la balance, assiduité, moyennes, activité, mesures) |

- **Lint** : aucun `MaterialTheme.colorScheme` dans `ui/progress/` ; `ProgressCharts.kt` hachure les bandes non suivies et donne un motif à chaque série ; `charts.js` hachure le dépassement et ne lit pas `--macro-protein` ; `progress-view.js` et `measurements-view.js` n'ont plus de `style="…"` statique (sauf les propriétés `--x` et la couleur et la largeur des tubes).

## Réglages et onboarding

Les pages de Réglages et l'onboarding lisent les rôles réels pour leurs lignes, bulles, zone de danger et cartes de sélection. Leur comportement ne change pas.

| Élément | Web | Android |
|---|---|---|
| Ligne de réglage | `.settings-hub__row` : 56 au moins, survol 8 %, appui 12 %, anneau de focus à l'intérieur de la carte ; filets `outline-variant` décalés de 56 (alignés sur le texte) | `SettingRow`, `ToggleRow`, `BusyToggleRow`, `ToggleRowWithInfo` : 56 au moins ; `AvenSwitch` pour les bascules |
| Bulle d'icône (R18) | `.settings-hub__icon` : disque 28 `primary-container`, icône 18 `on-primary-container` | `SettingsIconBubble` (28, icône 18) ; une teinte sémantique (macro, désactivé) garde sa couleur sur un voile de 16 % ; l'écart après la bulle reste à 36 pour ne pas réduire les libellés (portes `OverflowGateTest`) |
| Libellé de section | `settings-view .section-label`, `.chart-title` : `overline` en capitales, `on-surface-variant` | `SettingsSectionLabel` : `overline`, `onSurfaceVariant` ; la casse reste celle des traductions |
| Zone de danger | `.danger-zone` : bloc `error-container` autour de « Tout effacer » (`.btn--danger`, dialogue de confirmation de l'étape 5) | `DangerSectionCard` (`error-container`, `radius` des cartes) + `DangerSettingRow` (texte `error`, sans bulle) ; mêmes dialogues de confirmation |
| Carte de sélection | `.select-card` (étape 4) pour les choix de l'onboarding | `SelectionCard`, `ChoiceRow` : `surface-container`, filet 1 `outline-variant` ; sélection = bordure 2 `primary`, voile `primary-container` à 40 %, coche pleine |
| Logo (R19) | Bienvenue : marque 112 sur un disque `primary-container` de 128 | même environnement (`WelcomeStep`) ; l'intro se fige déjà en mouvement réduit |

- **Accents (E5, décidé)** : Violet et Indigo sont fusionnés. Il reste 9 accents plus « Système ». L'identifiant conservé est `purple` (Violet) ; `indigo` n'a plus de bloc dans `tokens.css` ni d'entrée dans `AvenTokens.accents`, et le sélecteur ne le propose plus. Une préférence `indigo` enregistrée devient `purple` à la lecture : `migrateAccent` (`src/lib/accent.js`, réécrite une fois par `prefs.load`) sur le web, `AppThemeColor.fromKey` / `migrateKey` sur Android. L'alias de lanceur `LauncherIndigo` reste dans le manifeste, désactivé, pour qu'un appareil qui l'a encore garde une icône jusqu'au prochain changement d'alias, qui l'éteint.
- **Lint** : pas de bloc ni d'entrée d'accent `indigo`, migration présente sur les deux plateformes ; pas de `ChompassIconBubble` dans `ui/settings/` ; zone de danger en `DangerSectionCard` et `.danger-zone` ; `.settings-hub__icon` en `primary-container` ; cartes de sélection de l'onboarding sur la bordure partagée ; le nombre de `MaterialTheme.colorScheme` de `ui/settings/` (323) et `ui/onboarding/` (108) ne peut que baisser.
- **Tranché** : E3 (interrupteurs sur le web) suit la maquette (design v3, Réglages) : les réglages Activé / Désactivé sont des interrupteurs.

## Icônes, widgets et finitions

| Élément | Web | Android |
|---|---|---|
| Icônes (R5) | `src/lib/icons.js` : Material Symbols Rounded (contour, graisse 400, grille 24), une constante par icône, toujours `aria-hidden` ; le bouton garde son `aria-label` ou son texte. Classe `.icon` : 1,25 em, donc la taille de police du contrôle ; un composant qui veut une taille fixe la pose sur sa règle `svg`. Plus de glyphe d'interface (⋮ ✕ ✎ ⧉ ⌕ ⇄ ★ ▾ ▸ › ↑ ↓ ✓ 🖼 « + » « × ») dans les vues : menu de ligne, « Voir plus », fermetures de bandeau, caméra, photos, FAB, pas de recette, flèches des types de journée, coches d'analyse et du scanner. Le chevron des liens de Réglages est un masque CSS de la même icône | Material Icons (`Icons.Filled` / `Icons.Outlined`) inchangés : la bibliothèque Compose n'a pas de jeu « Rounded » en contour (voir plus bas) |
| Emojis | réservés aux aliments, repas et vignettes (🍽 🍲, emojis des aliments enregistrés) | idem |
| Widgets Glance (R20) | — | `WidgetTheme` lit `AvenTokens` (clair, sombre, OLED) : carte `surface-container` opaque, texte `on-surface` / `on-surface-variant`, `kcal` ; coins `radius-xl` (20), marge `space-12`, tailles `AvenType` (`caption`, `overline`, `title-section`) ; le widget Eau désactivé passe icône et titre en `on-surface` à 38 % (`disabledContentProvider`) |
| Alias | bloc des alias dépréciés de l'étape 1 retiré de `main.css` (`--teal*`, `--accent*`, `--bg*`, `--text`, `--muted`, `--line`, `--over`, `--protein`, `--carbs`, `--fat`, `--fiber`, `--opacity-secondary`) | valeurs `AppColors` que plus rien ne lisait retirées (`AppCard*`, `SurfaceContainerLow/High*`, `Translucent*`, `HairlineBorder*`, `NavBar*`, `ActivePill*`, les `*Oled` sauf `DividerOled`) |

- **Gardés exprès** : la projection Material `ColorScheme` d'Android (encore lue par des centaines d'appels, voir « Utiliser ») ; les accentuations de texte `--opacity-muted`, `--opacity-faint`, `--opacity-strong` de `main.css` (5 règles les lisent encore) ; `--radius-card` (question 7.10).
- **Mouvement réduit (C12), audit** :
  - web : `tokens.css` ramène `--duration-base/sheet/slow` à 120 ms et coupe le rebond ; `main.css` garde la règle générale qui coupe toute animation et toute transition (`0.01ms`, une seule itération), plus les cas qui ont besoin d'un état fixe (spinners d'analyse, scanner, caméra, logo au repos, barres et jauge sans transition, tuiles d'ajout en fondu) ; fiches et dialogues apparaissent en fondu sans glissement (`sheet.js`, `dialog.js` lisent `prefers-reduced-motion`). Aucun script n'anime avec `.animate()` ni ne fait défiler en douceur ;
  - Android : Compose applique l'échelle d'animation du système à toutes les animations (`MotionDurationScale`) ; `rememberSystemMotionPaused()` (animations retirées ou économie d'énergie) fige déjà le logo, le fond ambiant et le flou des fiches, et désormais la pulsation du micro (`VoiceInputSheet`). Le réglage d'app « mouvement du fond » (`ambientMotionEnabled`) reste celui du fond ambiant. Le spinner et les lignes squelette de la recherche restent animés (ce sont des indicateurs de chargement) mais suivent l'échelle du système.
- **Lint** : alias supprimés ni définis ni lus (web) et valeurs `AppColors` retirées absentes (Android) ; aucun glyphe ni emoji d'interface dans les vues, `index.html` et les `content` CSS (la galerie `dev/components.html` est exclue) ; chaque export d'`icons.js` passe par `symbol(…)` ; SVG 24 unités restants épinglés par fichier (barre du bas, icônes de repas et d'outils dessinées pour l'app, allures de l'onboarding, micro de la fiche vocale) ; durées réduites ≤ 120 ms et règle générale présente ; tout script qui anime lit `prefers-reduced-motion` ; widgets sur `WidgetTheme` (rôles, `radius-xl`, `space-12`) et état désactivé de l'eau en `disabled-content`.

## État de la migration

**Fait (étapes 1 à 10)** : jetons de couleur, typographie, rayons, espacements, verre et mouvement générés pour les deux plateformes ; composants de base, fiches, dialogues et messages sur un seul gabarit ; Accueil, Ajouter un aliment, Progrès, Réglages et onboarding sur les rôles réels ; icônes Material Symbols Rounded sur le web ; widgets Glance sur les rôles ; alias dépréciés supprimés ; audit du mouvement réduit ; chaque étape est gardée par `check_design_tokens.py`.

**Design v3, fondations** (maquette « AvenCals prototype mobile ») : Manrope (E1, retirée depuis : voir plus bas), cartes à 20 (7.10), en-tête commun de fiche (E7), snackbar web (E8), fond ambiant web (E9, deux halos de l'accent qui dérivent, figés en mouvement réduit), barre de navigation en pastille flottante sur les deux plateformes (icônes seules sur un indicateur 64 × 44 `nav-indicator`, le libellé reste le nom accessible ; le rail du bureau garde ses libellés).

**Design v3, barre, bouton + et fond Android** (maquette, `render()` et `.av .a-nav`) :

- **Barre flottante** (`ChompassFloatingPillBar`) : teinte `nav-bar` sous le verre (`surface-container-high` opaque quand le verre est coupé, comme `.no-glass`), filet `outline-variant`, reflet `shadow-highlight` et ombre `shadow-fab`. Icônes en contour au repos, pleines sur l'onglet actif posé sur l'indicateur 64 × 44 `nav-indicator` ; Progrès prend `show_chart` (`AvenIcons.AutoMirrored.*.ShowChart`) au lieu de `bar_chart`. La barre classique (réglage) suit la même règle contour / plein.
- **Bouton +** : voir `AvenFab` ci-dessus. Les éléments posés au-dessus de la barre (FAB, puces, snackbar) partent de `BottomOverlayPadding` = 96 au-dessus de l'encart système ; la snackbar et les puces restent au-dessus du bouton.
- **Fin de défilement** : `BottomNavScrollPadding` = 120 + encart système, comme le `padding-bottom` de `.view` (l'emprise de la barre, 16 + 64, plus 40 d'air) ; le journal de l'Accueil y ajoute `BottomFabScrollClearance` (64 : le bouton et 8 d'air).
- **Fond ambiant** (`AmbientBackground`) : les deux halos de la maquette (`.amb-live`) remplacent les huit gouttes « lampe à lave » et leur shader AGSL : `primary` 240 à 0,4 en haut à gauche, `secondary` 200 à 0,28 plus bas à droite, disque flouté de 48 (dégradé radial calculé une fois, tramé), champ à 0,5, dérive de 40 × 60 aller-retour en 18 et 23 s. Coupé en thème OLED, figé en économie d'énergie ou sans animations, arrêté en arrière-plan ; chaque halo a son calque et une image ne fait que le déplacer (environ 20 par seconde, sans allocation). Les réglages « Fond ambiant » restent : intensité et contraste règlent l'opacité, le contraste aussi la netteté du flou, saturation et vitesse inchangées, la palette Macros prend protéines et glucides, l'inclinaison et le décalage entre onglets restent. La réaction au toucher, absente de la maquette, est retirée.

**Design v3, icônes Android** : Material Symbols Rounded comme le web et la maquette (R5). `ui/icons/AvenIcons.kt` est généré par `scripts/android_icons/` depuis google/material-design-icons et garde la forme des Material Icons : `AvenIcons.Filled` (symbole plein, état actif), `AvenIcons.Outlined` (contour, au repos), `AvenIcons.AutoMirrored.*` (retournés en droite-à-gauche) ; les noms qui étaient des contours (`FavoriteBorder`, `CheckCircleOutline`…) restent des contours. `material-icons-extended` n'est plus une dépendance. Une icône nouvelle : l'écrire `AvenIcons.<jeu>.<Nom>`, puis relancer `fetch_symbols.py` et `generate.py`.

**Design v3, Accueil** (maquette « AvenCals prototype mobile ») : sous la jauge, une carte de lignes de macros (libellé dans sa teinte, consommé / objectif, barre de 6, puis « X g restants », « X g dépassé » en `error` avec son icône, ou la coche atteinte) avec « Voir plus » dans la carte ; puis le groupe « Suivis » (E2) : une seule carte liste `surface-container-low` où chaque suivi (pas, jeûne, eau, nicotine, caféine) est mené par une bulle de 36 dans sa teinte à 18 %, des filets entre les lignes ; la note du jour est une carte dans les deux états ; « Aliments du jour » est un titre de section. Android garde le choix de disposition des macros des Réglages (classique, ligne fine) ; la disposition par défaut est la carte de lignes. Le web montre la carte de lignes partout (E6) ; la puce du type de jour passe au-dessus de la jauge, à gauche.

**Design v3, Accueil (Android)** : la ligne de date pose les chevrons jour précédent / suivant (24 dans 48, `on-surface-variant`, suivant à 0,38 à la limite de navigation) aux bords et le jour au centre en `title-section` `on-surface` (« Aujourd'hui », sinon « Jeudi 11 décembre » avec la pastille de retour à aujourd'hui, propre à Android). La puce du type de jour et « N restantes » (`label`, nombre en `on-surface` ; dépassement en `error` avec l'icône) passent sur une ligne au-dessus de l'arc ; la puce est une `.a-chip.fill` de 32 (`surface-container-high`, point de 8 dans la couleur du type, `label-sm`, `arrow_drop_down` 18), la puce « Non suivi » suit le même gabarit avec le tiret `untracked`. Au centre de l'arc, le nombre est à 52 du haut (en `on-surface` au-delà de l'objectif), « sur N kcal » en `body` avec le ⓘ de 18 dans 40 (le ⓘ reste réservé au mode « ajouter l'activité », où le dialogue du budget a un sens). Les lignes « Suivis » suivent `A.trackRow` : libellé `body`, badge `.a-mini` (« AUTO », « AUTOMATIQUE »), valeur `num-sm` `on-surface` puis « / objectif unité » atténué (`warning` au-delà d'une limite), indication en `caption` atténuée, bouton du jeûne en secondaire compact ; l'eau, la nicotine et la caféine ont un + de 48 en `primary` qui note le premier préréglage de leur fiche (250 ml par défaut pour l'eau, sur le jour affiché ; nicotine et caféine se notent à l'heure actuelle, leur + n'apparaît donc que sur aujourd'hui). « Aliments du jour » titre le journal même plein ; un journal vide est une carte basse avec la bulle de 64, le message en `title-section` et « Ajouter un aliment » en tonal. Les groupes sont à 24 les uns des autres, les repas à 12. L'aperçu de l'onboarding et des Réglages (`HomeLookPreview`) montre la même page : carte de lignes de macros, groupe « Suivis », journal en carte liste. Les réglages par défaut ne changent pas (jauge en mode fixe, dépense active masquée, suivis désactivés).

**Design v3, Ajouter un aliment** : la PWA, puis Android, rejoignent la maquette. Le champ de recherche passe en premier (pastille `surface-container-high`, contour `outline`, 2 `primary` au focus ; Dicter quand il est vide, Analyser et Effacer dès qu'on tape) ; dessous, trois outils de 64 (Photo, Voir plus, Code-barres) ; puis les listes Récents / Fréquents / Favoris / Recettes dans la fiche elle-même, en cartes liste `radius-xl` avec un ajout rapide ⊕ par ligne. Une recherche montre vos aliments puis Open Food Facts, les outils et les onglets reviennent quand le champ est vidé. « Voir plus » ouvre les autres façons de journaliser (note, voix, saisie manuelle, copier un jour, dépense active). Les puces de ré-ajout et la grille de tuiles sont retirées. Android (rattrapage, la première passe n'avait touché que la PWA) : en-tête `.a-stb` (« Annuler », titre, 48) au lieu du titre centré, corps `.a-sbody` (20 sur les côtés, 16 entre les blocs), coins de 28 gardés quand la fiche est déployée, onglets sur une ligne (6 sur les côtés). Le geste suit la maquette : un appui sur la ligne ouvre Vérifier, le ⊕ ajoute tout de suite dans le repas du moment (avant : appui = journaliser, appui long = vérifier, « + » décoratif) ; l'appui long disparaît.

**Design v3, Vérifier / Modifier et Recette** : la revue d'un aliment s'ouvre sur une tête (vignette de 80, nom en `title-section` qui suit le champ Nom, badge « Open Food Facts » en `success` pour un produit à code-barres) ; ses valeurs se résument dans une carte nutrition (kcal en `num-lg` dans sa teinte, protéines / glucides / lipides / fibres dans les leurs). Android et le web déplient les champs éditables depuis cette carte (fermée quand l'aliment a déjà des valeurs). La recette montre ses totaux dans la même carte, Enregistrer passe en pleine largeur sur le web ; `lib/ui/nutrition-summary.js` porte le corps de carte commun. Android (rattrapage) : la tête (`ReviewFoodHeader`) est toujours là, photo ou emballage compris (la photo prend la vignette de 80, un emballage y est entier et ouvre sa page Open Food Facts), avec un badge `AvenBadge` de provenance (`ReviewSourceBadge` : `ok` « Ancré · USDA / Open Food Facts / Étiquette / … », `warn` pour une estimation du modèle ; la confiance et les notes de validation restent en légende dessous). « Détails » regroupe Nom (`AvenField`, libellé au-dessus), Quantité (roues), Repas (`SheetMealPickerRow` : valeur `body` `on-surface`, `expand_more` atténué) et l'heure (`SheetValueRow`) ; la carte nutrition est une `.a-card.flat` (`SheetFlatCard`, 14 / 16), le chevron atténué garde l'ouverture des valeurs modifiables. Le corps garde le verre de la fiche (plus de plan opaque à 96 %), 16 entre les blocs, titres de section `.a-sec` à 4 du bord. « Modifier l'aliment » reprend la même tête (badge « Recettes » `menu_book` pour une recette), le même champ Nom et la même rangée Repas, et gagne « Supprimer » en `error` à gauche d'« Enregistrer » : la ligne part tout de suite et l'Accueil propose « Annuler » comme après un balayage (la maquette ne confirme pas) ; l'erreur de l'IA passe en `error` avec son icône (`SheetErrorLine`). La recette Android suit la même maquette : « Annuler · Nouvelle recette » en tête, « Enregistrer » en pilule fixe (inactive tant que la recette n'a pas de nom) avec « Ajouter au journal » en action texte à sa gauche ; Nom en `AvenField` ; Repas en `SheetMealPickerRow` ; les ingrédients AVANT la recherche, dans une seule carte liste (`RecipeIngredientList` : vignette de 44 `radius-md` `surface-container-high`, légende atténuée « sans grammage · 120 kcal », lettres de macros, ✕ et pas ×0,25 dans des cibles de 48, quantité en grammes sous le texte) ; la recherche d'ingrédient est une pilule `.a-search` (loupe, Effacer, code-barres) dont les résultats tiennent dans une carte liste, vignette et ⊕ (`add_circle` 26) par ligne ; les totaux sont une `.a-card.flat` (`RecipeTotalsCard` : kcal en `num-lg` `kcal`, unité en légende, lettres de macros), la même dans la fiche « Ajouter au journal » d'une recette. L'avertissement « valeurs manquantes » passe en `warning` avec son icône. « Dupliquer » et « Supprimer la recette » (en `error`, avec la confirmation commune) restent en bas de la liste : trois actions ne tiennent pas dans la barre fixe à côté de la pilule sur 360 dp. Le pas « Portions » de la maquette n'est pas repris : une recette se journalise entière, un total « 1 portion » tromperait.

**Design v3, Dépense active et dialogues** : la fiche Dépense active pose la roue des kcal dans une carte plate (le web quitte son champ numérique pour la même roue qu'Android), « Ajouter au budget » en tonal pleine largeur, puis le total du jour (« Total du jour » en `title-section`, kcal en `num-md` `energy-active`) au-dessus d'une carte liste à filets (icône course, nom, kcal, corbeille). Une confirmation destructive s'ouvre sur une bulle de 40 en `error-container` avec la corbeille (`ChompassConfirmDialog(destructive = true)`, `openConfirm({ danger: true })`).

**Design v3, Progrès** : l'écran s'ouvre sur son titre (`title-screen`). Les tuiles de stats posent la légende en haut, la valeur en `num-md` dessous ; celle du poids actuel porte la variation sur la période (flèche, `success` quand elle va vers l'objectif, `warning` sinon), qui remplace la tuile « Variation nette » quand un objectif existe. « Enregistrer le poids » devient une pastille tonale. La carte Assiduité affiche la part de jours dans ±100 kcal de l'objectif (en `num-md` à droite, barre `success`) ; le web, qui ne l'avait pas, la calcule comme Android. Le poids se saisit sur deux roues (entiers et dixièmes sous une seule bande) sur le web comme sur Android ; les roues du web se mesurent en `offsetHeight` pour ne plus se décaler pendant l'animation d'ouverture.

**Design v3, Réglages** : E3 est tranché par la maquette (« App et affichage », lignes à interrupteur). Sur le web, les dix réglages Activé / Désactivé (suivis de l'accueil, notes, jeûne, fenêtres automatiques, objectifs adaptatifs, crédit complet de la jauge, repli IA, types de journée) passent d'une liste à un `.switch` dans une ligne `.field--switch` : libellé en `body` à gauche, interrupteur à droite, aide dessous. Un interrupteur décoché n'envoie rien dans le formulaire : la lecture se fait sur la présence du contrôle (crédit complet) ou sur `checked` (types de journée).

**Design v3, Onboarding** : à l'accueil, chaque avantage a une bulle de 40 en `primary-container` (le web abandonne ses cartes numérotées pour des lignes simples : cadenas, IA, synchronisation). Les cartes de choix de l'objectif portent une bulle de tête (`.select-card__lead`, tendance en baisse / stable / en hausse comme sur Android), qui passe en `primary-container` une fois choisie. Le plan affiche les kcal en `kcal` et trois tuiles plates `surface-container` à filet : libellé de la macro dans sa teinte, valeur en `num-lg`.

**Police : retour à la police système** (E1 annulé après la release 6.3.1.15) : l'app (Android `FontFamily.Default`, web `system-ui, …, Roboto, …`) reprend la police du système, Roboto sur Android ; Manrope n'y est plus embarquée ni chargée. Le site vitrine et le logotype gardent leurs polices. L'échelle typographique (tailles, graisses) ne change pas.

**Design v3, composants partagés (Android)** : les briques communes rejoignent la maquette avant les écrans.

- **Roues** : toutes passent par `WheelFrame` : 200 de haut (cinq lignes de 40), chaque ligne en `num-md`, seule la couleur change (`on-surface` sur la ligne choisie, `on-surface-variant` ailleurs) ; UNE bande `primary-container` à 70 % (le code du prototype l'emporte sur les 40 % du README), `radius-md`, à 8 des bords, partagée par toutes les colonnes (poids entier + dixièmes, heures : minutes, date, quantité + unité) ; fondus de 64 en haut et en bas (`fadeColor` : par défaut un masque alpha qui fond les lignes dans ce qu'il y a dessous, verre compris ; une couleur pleine peint le dégradé `--wheel-bg` de la maquette). L'unité (`WheelUnitLabel`, `label` en `on-surface-variant`, 40 au moins) suit les chiffres et le groupe est centré ; chaque colonne prend la largeur de son libellé le plus large (64 au moins). Séparateurs (`WheelSeparator`, virgule, deux-points) en `num-md`. La saisie au clavier (touche sur la ligne centrale) garde 48 de haut et passe en `num-md`. Haptique, accessibilité et lancer inchangés.
- **Cartes** : `ChompassSurface` est la `.a-card` : `surface-container`, filet 0,5 `outline-variant`, sans ombre, `radius-xl` (le paramètre `elevated`, jamais utilisé, disparaît). La maquette garde `shadow-card` en thème clair : Android ne la pose pas.
- **Listes** (`AvenLists.kt`) : `AvenListCard` (`.a-list` : une carte `surface-container`, ou `low`, rangées transparentes séparées par des filets `outline-variant` dessinés par la carte) et `AvenListRow` (`.a-srow` : 12 / 16 de marge, 56 de haut au moins, 12 entre tous les enfants ; bulle de tête `AvenBubble` de 28 en `primary-container`, titre `body`, sous-titre `caption` atténué, emplacement de fin, `AvenListChevron`).
- **Champ** : `AvenField` (`.a-field`) : libellé `caption` atténué au-dessus (6), champ de 48 `radius-md` `surface-container-high`, contour 1 `outline`, 2 `primary` au focus, 2 `error` en erreur, texte `body-lg`, suffixe atténué ; une ligne par défaut, 96 en multiligne.
- **Badges** : `AvenBadge` (`.a-badge`, 24, `radius-sm`, `label-sm`, icône 16) en tons `Neutral` (`surface-container-high`), `Ok` (`success-container` / `success`, `verified`), `Warn` (`warning`), `Error` (`error-container`) ; `AvenMiniBadge` (`.a-mini`, 20, `secondary-container`) ; forme `AvenMiniShape` dans `Shape.kt`.
- **Lettres de macros** : `MacroLetters` (`A.mac`, `MacroUi.kt`) écrit « 12P 30G 8L » : valeur en chiffres tabulaires, lettre en gras dans la teinte texte de la macro, lettres localisées (`macro_glyph_*` : P / G / L en français), un seul nom accessible avec les noms complets.
- **Fiches** : la poignée M3 (22 au-dessus et dessous) devient `ChompassSheetHandle` (32 × 4 à 40 %, 8 au-dessus, rien dessous) sur toutes les fiches ; `AvenSheetBody` (20 sur les côtés, 8 en haut, 20 en bas, 16 entre les blocs) et `AvenSheetBodyColumn` donnent l'espacement `.a-sbody`. `SheetReviewToolbar(pinned = true)` pose le filet sous la barre ; `SheetStickyPrimaryBar(destructiveLabel, onDestructive)` ajoute « Supprimer » en `error` à gauche (mode modification de la revue).
- **Dialogues** : `ChompassDialogBubble` (40, `error-container`, corbeille 22) ouvre toute confirmation destructive, 16 au-dessus du titre (le décalage de 28 de `ChompassConfirmDialog` est corrigé) ; les dialogues destructifs montés à la main (effacer le journal, tout supprimer, supprimer une recette, un aliment enregistré, un type de journée, une analyse, vider l'historique) la reçoivent. Annuler reçoit le focus initial au clavier, l'action reste une pilule `error` pleine.
- **Bouton tonal pleine largeur** : `AvenButton(text, onClick, Modifier.fillMaxWidth(), variant = Tonal, icon, iconSize = 18.dp)` ; seul `iconSize` manquait.

**Design v3 Android, Dépense active** (`ManualActiveSheet`, maquette `activeSheet()`) : fiche haute à barre épinglée (« Annuler » · « Dépense active » centré, filet) et corps `AvenSheetBody` (20 / 8 / 20, 16 entre les blocs). Dans l'ordre : sous-titre en `caption` atténué, nom facultatif en `AvenField` (libellé au-dessus), roue des kcal dans une `.a-card` (0 à 1 500 par 10, ouverte sur 260 ; 0 désactive l'ajout ; une entrée plus ancienne au-delà de 1 500 garde sa valeur en modification), « Ajouter au budget » tonal pleine largeur dans le corps (plus de barre collante), « Total du jour » toujours affiché (0 kcal compris, plus de date ni de texte vide), la liste du jour en `AvenListCard` / `AvenListRow` (course 22 en `energy-active`, nom `body` et heure de saisie en `caption` tabulaire atténué dessous, kcal `num-sm`, corbeille en contour 20 dans 48, nom accessible « Supprimer {nom} »), puis le message in-fiche. Ajouter laisse la fiche ouverte et vide le nom ; un nom laissé vide devient « Dépense active » (traduit) au lieu de « Activity ». Supprimer passe par `ChompassConfirmDialog(destructive = true)` sans texte, puis « « X » supprimée » 3 s, sans icône, avec « Défaire » qui remet l'entrée (même id, même place). Les entrées gardent leur heure de création (`createdAtMillis`, absente des anciennes entrées, qui n'affichent pas d'heure). Propre à Android et gardé : toucher une ligne ouvre la même fiche en modification (titre « Modifier la dépense active », « Enregistrer » ferme la fiche).

**En attente de décision** (rien n'est implémenté, le comportement actuel reste) :

| Id | Sujet | État actuel |
|---|---|---|
| E10 | Arc de la jauge sur le bureau | barre sur bureau |

**Reste à faire** :

- Passe de captures visuelles des étapes 8, 9 et 10 (reportée : aucune capture n'a été faite pour ces étapes).
- Web : barre du bas (icônes pleines, l'état actif plein / repos en contour de R5), icônes de repas et outils d'ajout dessinés pour l'app, allures de l'onboarding et micro de la fiche vocale gardent leurs SVG (épinglés).
- Notification permanente (R20) : pas encore alignée sur les rôles.
- Android : la projection `MaterialTheme.colorScheme` reste ; les plafonds de `ui/settings/`, `ui/onboarding/` et des fiches d'aliment doivent continuer de baisser.

## Plan de migration

1. Jetons de couleur et nommage.
2. Typographie.
3. Rayons, espacements, élévation, verre et mouvement.
4. Composants.
5. Fiches, dialogues et messages.
6. Accueil.
7. Ajouter un aliment et fiches d'aliment.
8. Progrès et graphiques.
9. Réglages, onboarding et logo.
10. Icônes, widgets et nettoyage des alias (dernière étape).
