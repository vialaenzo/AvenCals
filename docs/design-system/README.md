# Design system v2 — jetons

Source de vérité des couleurs et de la typographie de l'app (Android et PWA). Le livrable complet (sections, composants, maquettes) vient de Claude Design. Ce dossier ne garde que ce que le code consomme.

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

- `web/app/css/tokens.css` : `:root` sombre par défaut, clair selon le système ou `data-theme="light"`, un bloc par `data-accent`, puis les styles de texte (`--t-<style>`, `--t-<style>-size/-line/-weight/-tracking`, classes `.t-<style>` et `.num`).
- `android/.../ui/theme/AvenTokens.kt` : `AvenTokens.Dark/Light/Oled`, `AvenTokens.accents` et l'objet `AvenType` (un `TextStyle` par style).

Ne jamais modifier ces fichiers à la main. `scripts/check_design_tokens.py` (CI et `check_parity.sh`) vérifie aussi :

- qu'aucune couleur littérale n'apparaît dans `main.css` hors du bloc du logo ;
- qu'aucune `var(--x)` n'est indéfinie ;
- qu'aucun nouveau `Color(0x…)` n'apparaît hors de `ui/theme/` ;
- qu'aucune taille de police n'est écrite en dur : sur le web, chaque `font-size` de `main.css` et des styles en ligne des vues lit un `var(--t-<style>-size)` (les glyphes, emoji et unités SVG portent le commentaire `/* glyph: … */`) ; sur Android, pas de `fontSize = N.sp` hors de `ui/theme/` (les fichiers restants sont épinglés avec leur compte, comme les couleurs).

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

## Plan de migration

1. Jetons de couleur et nommage.
2. Typographie (cette étape).
3. Verre et élévation.
4. Composants.
5. Fiches.
6. Accueil.
7. Écrans secondaires.
8. Graphiques.
9. Réglages et logo.
10. Icônes, widgets et nettoyage des alias.
