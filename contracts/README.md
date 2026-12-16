# Wire-format contracts (Android ↔ PWA)

Versioned JSON Schemas for cross-app interchange. Fixtures in
[`testdata/parity/`](../testdata/parity/) must validate against these.

| Schema | Format | Consumers |
|--------|--------|-----------|
| [`diary-1.6.schema.json`](diary-1.6.schema.json) | Diary export `format_version` **1.6** | `DiaryExporter` / `DiaryImporter`, `web/.../diary-format.js` |
| [`diary-1.5.schema.json`](diary-1.5.schema.json) | Diary export **1.5** (legacy; still accepted on import) | same |
| [`diary-1.4.schema.json`](diary-1.4.schema.json) | Diary export **1.4** (legacy; still accepted on import) | same |
| [`diary-1.3.schema.json`](diary-1.3.schema.json) | Diary export `format_version` **1.3** (legacy; still accepted on import) | same |
| [`diary-1.2.schema.json`](diary-1.2.schema.json) | Diary export **1.2** (legacy; still accepted on import) | same |
| [`diary-1.1.schema.json`](diary-1.1.schema.json) | Diary export **1.1** (legacy; still accepted on import) | same |
| [`body-metrics-1.0.schema.json`](body-metrics-1.0.schema.json) | Body metrics `kind=body_metrics` **1.0** | `BodyMetricsExporter` / `BodyMetricsImporter`, `body-metrics-format.js` |
| [`meal-share-v3.schema.json`](meal-share-v3.schema.json) | Meal share payload `v` **3** | `MealShare.kt`, `web/.../meal-share.js` |
| [`meal-share-v2.schema.json`](meal-share-v2.schema.json) | Meal share **v2** (legacy; still accepted on import) | same |
| [`meal-share-v1.schema.json`](meal-share-v1.schema.json) | Meal share `v` **1** (legacy; still accepted on import) | same |
| [`sync-1.7.schema.json`](sync-1.7.schema.json) | User-hosted sync `kind=sync` **1.7** (Health Connect activity days; stamped only when present) | `SyncDocument` / `SyncRepository`, `web/.../sync-format.js` |
| [`sync-1.8.schema.json`](sync-1.8.schema.json) | User-hosted sync `kind=sync` **1.8** (weekly reviews; stamped only when present) | `SyncDocument` / `SyncRepository`, `web/.../sync-format.js` |
| [`sync-1.6.schema.json`](sync-1.6.schema.json) | User-hosted sync `kind=sync` **1.6** (manual active burns; stamped only when present) | `SyncDocument` / `SyncRepository`, `web/.../sync-format.js` |
| [`sync-1.3.schema.json`](sync-1.3.schema.json) | User-hosted sync `kind=sync` **1.3** | `SyncDocument` / `SyncRepository`, `web/.../sync-format.js` |
| [`sync-1.2.schema.json`](sync-1.2.schema.json) | Sync **1.2** (legacy; still accepted on import) | same |
| [`sync-1.1.schema.json`](sync-1.1.schema.json) | Sync **1.1** (legacy; still accepted on import) | same |
| [`sync-1.0.schema.json`](sync-1.0.schema.json) | Sync **1.0** (legacy; still accepted on import) | same |

## New in sync 1.8 (AvenCals)

Optional `weekly_reviews[]`: the « Bilan » weekly reviews the Android phone computed,
`{id: "review-YYYY-MM-DD", updated_at, deleted_at: null, monday, review}`. `review` is
the snapshot exactly as the phone stores it (camelCase keys, `WeeklyReview`): the week
Monday–Sunday before `monday` plus that Monday's weigh-in (the first one from
the Monday to the Wednesday after, else the latest of the week before), with body, food, activity,
recovery and goal figures and up to three summary lines already localized in the phone
language. Keys equal to their default (null, 0, false, empty) may be absent. Computed
snapshots, not user records: no revisions kind, never tombstoned; `updated_at` is the
computation time, so the newest computation of a Monday wins the merge. A review is
recomputed from its Monday to the Wednesday and frozen from the Thursday on; `version`
(absent = 1) names the rules, and a review with older rules is recomputed once. Version 3
adds `days` (the seven days, Monday first: `kcal`, `targetKcal`, `untracked`, `steps`) for the
day-by-day bars, `food.previousAvgKcal` / `previousProteinAvgG`, `body.startWeightKg` (first
weigh-in, the start of the goal bar) and `activity.workouts.byType`. Android also takes back
the Mondays it lacks (reinstall: Health Connect keeps about 30 days); the PWA keeps
every row, shows them on its « Bilan » tab and sends them back unchanged. The 1.8 stamp
is emitted only when the array has rows (it supersedes 1.7).

## New in sync 1.7 (AvenCals)

Optional `health_activity_days[]`: the Health Connect activity the Android phone
measured per local day, `{id: "hc-activity-YYYY-MM-DD", updated_at, deleted_at: null,
date, active_kcal, total_kcal?, steps?, source: "health_connect"}`. Readings, not
user records: no revisions kind, never tombstoned; `updated_at` is the read time,
so the newest reading of a day wins the merge. The phone sends today and the 13
days before (from its last foreground read when Health Connect refuses a
background read); other clients keep every row and send them back unchanged.
The PWA uses the viewed day's `active_kcal` as the measured active burn in its
calorie gauge. A row may carry `workouts[]` `{id, start, end, type, title?,
active_kcal?, steps?, distance_m?, source}`: the sessions started on a watch that
day, shown read-only under « Dépense active »; their kcal and steps are a share of
the day's totals, never added. The 1.7 stamp is emitted only when the array has rows.

## New in sync 1.6

Optional `manual_active_entries[]`: the user's manual active burns, one record per
entry `{id, updated_at, deleted_at?, date, name, calories, created_at?}` with the
`manual_active` revisions kind. `date` is the local day the burn counts for;
`created_at` (UTC instant) is when it was logged. The 1.6 stamp is emitted only
when the array has rows, so documents without manual burns keep 1.3/1.4/1.5 and
older clients keep reading them. Ids are opaque strings (usually UUIDs).

## New in diary 1.5 / sync 1.3 / meal-share v3

Optional per-constituent micronutrients on each `constituents[]` row
(Codeberg #86). AI analysis requests 22 micros per row (no caffeine);
the wire mirrors the item-level set (23 keys). Diary & sync use the
unit-suffixed snake_case names (`sugar_g` … `caffeine_mg`); meal-share
uses the camelCase short names (`sugar` … `caffeine`), omitted when
null. Rows without micros stay exactly as in 1.4.

## New in diary 1.3 / sync 1.2

Day-level journaling (Codeberg #58a):

| Diary / sync | Purpose |
|--------------|---------|
| `days[].note` (diary) | Optional free-text note for the day (`null` when absent) |
| `daily_notes[]` (sync) | One record per day: `{id, updated_at, deleted_at?, date, text}`. Id is deterministic from the date (day count since 1970-01-01 in the low 48 bits), so merges collapse to last-write-wins per day |
| `caffeine_mg` (diary/sync items) | Optional caffeine in mg on each food item (Codeberg #55); `caffeine` in meal-share |

Tracker `kind` fields (`nicotine_entries[].kind`, `caffeine_entries[].kind`) are
free strings. Builtins use the storage keys (`cigarette`…`other`,
`coffee`…`other`); Android's preset catalogs (#55 follow-up) additionally
generate opaque `t_…` ids that round-trip verbatim. Clients without a matching
preset degrade unknown ids to their localized `other` kind (mg/count stay).

## New in diary 1.2 / sync 1.1 / meal-share v2

Item / food-record fields (diary & sync use **snake_case**; meal-share keeps **camelCase**):

| Diary / sync | Meal-share | Purpose |
|--------------|------------|---------|
| `serving_unit_options` | `servingUnitOptions` | `[{unit, grams_per_unit\|gramsPerUnit, quantity?}]`: enough to reconstruct grams |
| `selected_serving_unit` | `selectedServingUnit` | Active non-gram unit id |
| `selected_serving_quantity` | `selectedServingQuantity` | Quantity in that unit |
| `constituents` | `constituents` | Embedded multi-row meal breakdown on **one** diary entry (not separate rows). Empty `[]` = indivisible food. |

Constituent rows carry macros + `quantity_g` / `servingSizeGrams`, optional emoji, and the same serving-unit trio.

Schemas are a **structural / version** guard (`format_version` / `v` consts, required roots).
Root `additionalProperties: true` is intentional: clients may carry non-interchange
fields without breaking the other app. Field completeness is enforced by **strict
importers** plus **goldens** under `testdata/parity/`, not by locking every property
in the schema.

Bump the version constant **and** add a new schema file when the wire shape
changes. Run `devenv tasks run release:check-parity` (or
`./scripts/check_parity.sh`) before releasing.
