#!/usr/bin/env python3
"""Build the OpenGym exercise table bundled with the Android app.

OpenGym workouts store only an exercise id per entry. To name each exercise and
estimate its burn, AvenCals ships a slim, text-only extract of the OpenGym
catalogue (see third_party/opengym/SNAPSHOT.md): id, category, body part,
equipment, English name, French name. Never the pictures or animations, which
are licensed to OpenGym alone.

Usage:
    python3 -I scripts/build_opengym_exercise_catalogue.py <openGym>/catalogue <commit-sha>

Writes android/app/src/main/assets/opengym/opengym_exercises.tsv and its
manifest. Output is sorted by id so a rebuild at the same pin is byte-identical.
"""
import hashlib
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT_DIR = ROOT / "android/app/src/main/assets/opengym"
TSV = "opengym_exercises.tsv"
COLUMNS = ["id", "category", "body_part", "equipment", "name_en", "name_fr"]


def clean(value):
    """One TSV cell: no tabs or newlines, empty for a missing value."""
    if value is None:
        return ""
    return " ".join(str(value).replace("\t", " ").split())


def main():
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    catalogue = pathlib.Path(sys.argv[1])
    commit = sys.argv[2]
    fr_path = catalogue / "i18n/fr.json"
    fr = json.loads(fr_path.read_text(encoding="utf-8")) if fr_path.exists() else {}

    entries = {}
    for path in sorted((catalogue / "exercises").glob("*.json")):
        ex = json.loads(path.read_text(encoding="utf-8"))
        if ex.get("id"):
            entries[str(ex["id"])] = ex

    def resolve(ex_id):
        """An alias row (`variantOf`) takes its parent's fields; the id stays its own."""
        seen = set()
        while ex_id in entries and entries[ex_id].get("variantOf") and ex_id not in seen:
            seen.add(ex_id)
            ex_id = str(entries[ex_id]["variantOf"])
        return ex_id

    rows = []
    for ex_id in entries:
        source_id = resolve(ex_id)
        ex = entries.get(source_id)
        if not ex or not ex.get("name"):
            continue
        name_en = clean(ex.get("name"))
        name_fr = clean((fr.get(ex_id) or fr.get(source_id) or {}).get("name"))
        rows.append([
            ex_id,
            clean(ex.get("category")),
            clean(ex.get("bodyPart")),
            clean(ex.get("equipment")),
            name_en,
            "" if name_fr == name_en else name_fr,
        ])
    rows.sort(key=lambda r: r[0])

    body = "\t".join(COLUMNS) + "\n" + "".join("\t".join(r) + "\n" for r in rows)
    data = body.encode("utf-8")
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    (OUT_DIR / TSV).write_bytes(data)
    manifest = {
        "source": "https://github.com/DuarteSantos8/openGym/tree/" + commit + "/catalogue",
        "commit": commit,
        "license": "AGPL-3.0-only (exercises marked exercisedb upstream: MIT); see third_party/opengym/",
        "columns": COLUMNS,
        "rows": len(rows),
        "sha256": hashlib.sha256(data).hexdigest(),
    }
    (OUT_DIR / "opengym_exercises.manifest.json").write_text(
        json.dumps(manifest, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"{len(rows)} exercises, {len(data) / 1024:.0f} KiB")


if __name__ == "__main__":
    main()
