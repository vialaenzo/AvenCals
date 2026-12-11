# Design system v2 — jetons

Source de vérité des couleurs de l'app (Android et PWA). Le livrable complet (sections, composants, maquettes) vient de Claude Design. Ce dossier ne garde que ce que le code consomme.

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

- `web/app/css/tokens.css` : `:root` sombre par défaut, clair selon le système ou `data-theme="light"`, un bloc par `data-accent`.
- `android/.../ui/theme/AvenTokens.kt` : `AvenTokens.Dark/Light/Oled` et `AvenTokens.accents`.

Ne jamais modifier ces fichiers à la main. `scripts/check_design_tokens.py` (CI et `check_parity.sh`) vérifie aussi :

- qu'aucune couleur littérale n'apparaît dans `main.css` hors du bloc du logo ;
- qu'aucune `var(--x)` n'est indéfinie ;
- qu'aucun nouveau `Color(0x…)` n'apparaît hors de `ui/theme/`.

## Utiliser

- **Web** : un rôle, jamais une valeur. Par exemple `var(--surface-container)`, `var(--on-surface-variant)` ou `var(--primary)`. Les anciens noms (`--teal`, `--bg`, `--muted`, `--line`…) restent des alias dépréciés jusqu'à l'étape 10. Attention : l'ancienne `--surface` (surface surélevée) s'appelle désormais `--surface-container-high`, et `--surface` désigne le fond de page.
- **Android** : `AvenTheme.colors` donne tous les rôles du thème actif. Le `ColorScheme` Material en est une projection de compatibilité : son `surface` reste la carte et son `background` la page, jusqu'à l'étape des composants. `AppColors.Protein/Carbs/Fat/Fiber/Sugar` suivent l'accent et le thème.

## Plan de migration

1. Jetons de couleur et nommage (cette étape).
2. Typographie.
3. Verre et élévation.
4. Composants.
5. Fiches.
6. Accueil.
7. Écrans secondaires.
8. Graphiques.
9. Réglages et logo.
10. Icônes, widgets et nettoyage des alias.
