# OpenGym exercise catalogue (text extract)

AvenCals reads finished workouts from the user's own OpenGym server. A workout
stores only an exercise id per entry, so the app ships a slim, text-only extract
of the OpenGym catalogue to name each exercise and estimate its burn.

## Upstream pin

- Repository: `https://github.com/DuarteSantos8/openGym`, folder `catalogue/`
- Commit: `97f0c91925106f505838e22e7cdc9ce49a323deb` (2026-11-30)
- Bundled file: `android/app/src/main/assets/opengym/opengym_exercises.tsv`
  (manifest with row count and SHA-256 next to it)
- Generator: `scripts/build_opengym_exercise_catalogue.py`

## What is copied

Per exercise, and nothing else: id, category, body part, equipment, English
name, French name (`catalogue/i18n/fr.json`, empty when identical to the
English). Alias entries (`variantOf`) take their parent's fields under their
own id. Descriptions, instructions and muscles are left out.

**Never copied: the pictures and animations** (`catalogue/media/`). They are
licensed by Gym visual to OpenGym only and are covered by no open licence.

## Licences

- OpenGym's catalogue text (newer exercises, all translations): **AGPL-3.0**,
  full text in [`LICENSE`](LICENSE). AvenCals is GPL-3.0; GPL-3.0 section 13
  allows combining it with AGPL-3.0 work, and this extract stays under the
  AGPL. Its source is the upstream catalogue at the pin above plus the generator.
- Exercises marked `"textSource": "exercisedb"` upstream (names from
  [ExerciseDB v1](https://exercisedb.dev/) via
  [hasaneyldrm/exercises-dataset](https://github.com/hasaneyldrm/exercises-dataset)):
  **MIT**, notice below.

```
MIT License

Copyright (c) 2026 Hasan Emir Yıldırım

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation and data files (the "Software"),
to deal in the Software without restriction, including without limitation the
rights to use, copy, modify, merge, publish, distribute, sublicense, and/or
sell copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## Updating

Clone OpenGym at the new commit, run
`python3 -I scripts/build_opengym_exercise_catalogue.py <openGym>/catalogue <sha>`,
update the pin above, and rerun `OpenGymCatalogueTest`. Ids are permanent
upstream (never reused or deleted), so a stored workout keeps its name.
