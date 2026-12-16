// @ts-check
// AvenCals « Bilan »: sync 1.8 weekly reviews on the PWA side.
import { test } from "node:test";
import assert from "node:assert/strict";
import { loadParityFixture } from "../parity-fixtures.js";
import { exportSyncDocument, parseSyncDocument, SYNC_IMPORT_VERSIONS } from "../chompass-core/sync-format.js";
import { mergeSyncDocuments } from "../chompass-core/sync-merge.js";
import { liveWeeklyReviewsFromSync, reviewSections } from "../weekly-review.js";
import { en } from "../i18n/catalogs/en.js";

/** @param {string} monday @param {string} computedAt @param {number} weightKg */
const row = (monday, computedAt, weightKg = 80) => ({
  id: `review-${monday}`,
  updated_at: computedAt,
  deleted_at: null,
  monday,
  review: { monday, weekStart: "2026-12-07", weekEnd: "2026-12-13", computedAt, body: { weightKg } },
});

test("weekly review parity fixture parses, newest Monday first", () => {
  assert.ok(SYNC_IMPORT_VERSIONS.has("1.8"));
  const doc = parseSyncDocument(loadParityFixture("sync-weekly-review-sample.json"));
  const rows = liveWeeklyReviewsFromSync(doc.weekly_reviews);
  assert.deepEqual(rows.map((r) => r.monday), ["2026-12-14", "2026-12-07"]);
  assert.equal(rows[0].review.body?.bmrScaleKcal, 1720);
  assert.equal(rows[0].review.summary?.length, 3);
  // The sparse older review leaves its defaults out.
  assert.equal(rows[1].review.food, undefined);
});

test("malformed, deleted and stale rows are dropped", () => {
  const rows = liveWeeklyReviewsFromSync([
    row("2026-12-14", "2026-12-14T08:00:00Z", 80.2),
    row("2026-12-14", "2026-12-15T07:00:00Z", 80.0),
    { ...row("2026-12-07", "2026-12-08T07:00:00Z"), deleted_at: "2026-12-09T00:00:00Z" },
    { ...row("2026-11-30", "2026-12-01T07:00:00Z"), review: null },
    { id: "x", updated_at: "2026-12-01T00:00:00Z", monday: "nope", review: {} },
  ]);
  assert.equal(rows.length, 1);
  assert.equal(rows[0].review.body?.weightKg, 80.0);
});

test("weekly reviews stamp 1.8, ride unchanged and merge per Monday", () => {
  const doc = exportSyncDocument({
    foodEntries: [], favorites: [], weights: [], bodyFat: [], measurements: [], water: [], recipes: [],
    weeklyReviews: [row("2026-12-14", "2026-12-15T07:00:00Z")],
  });
  assert.equal(doc.export.format_version, "1.8");
  assert.deepEqual(doc.weekly_reviews[0], row("2026-12-14", "2026-12-15T07:00:00Z"));
  const without = exportSyncDocument({ foodEntries: [], favorites: [], weights: [], bodyFat: [], measurements: [], water: [], recipes: [] });
  assert.notEqual(without.export.format_version, "1.8");

  const remote = exportSyncDocument({
    foodEntries: [], favorites: [], weights: [], bodyFat: [], measurements: [], water: [], recipes: [],
    weeklyReviews: [row("2026-11-30", "2026-12-01T07:00:00Z"), row("2026-12-14", "2026-12-14T08:00:00Z", 80.2)],
  });
  const merged = mergeSyncDocuments(doc, remote);
  assert.equal(merged.export.format_version, "1.8");
  const live = liveWeeklyReviewsFromSync(merged.weekly_reviews);
  assert.deepEqual(live.map((r) => r.monday), ["2026-12-14", "2026-11-30"]);
  assert.equal(live[0].review.body?.weightKg, 80);
});

/** English catalog with `{name}` interpolation, like i18n t(). */
const fmt = {
  /** @param {string} key @param {Record<string, any>} [vars] */
  t: (key, vars = {}) => String(/** @type {any} */ (en)[key] ?? key).replace(/\{(\w+)\}/g, (_, k) => String(vars[k] ?? "")),
  /** @param {number} v @param {number} [d] */
  num: (v, d = 0) => v.toFixed(d),
  /** @param {string} iso */
  shortDay: (iso) => iso,
  weightUnit: /** @type {"kg"} */ ("kg"),
};

test("review sections mirror Android: only lines with data, plurals, units", () => {
  const doc = parseSyncDocument(loadParityFixture("sync-weekly-review-sample.json"));
  const [full, sparse] = liveWeeklyReviewsFromSync(doc.weekly_reviews);
  const sections = reviewSections(full.review, fmt);
  assert.deepEqual(sections.map((s) => s.titleKey), [
    "review.section_body", "review.section_food", "review.section_activity", "review.section_recovery", "review.section_goals",
  ]);
  const byLabel = Object.fromEntries(sections.flatMap((s) => s.rows).map((r) => [r.label, r]));
  assert.equal(byLabel.Weight.value, "80.0 kg");
  assert.equal(byLabel.Weight.detail, "\u22120.6 kg vs last Monday · \u22122.0 kg in 4 weeks");
  assert.equal(byLabel["Basal metabolic rate"].detail, "AvenCals · scale: 1720 kcal");
  assert.equal(byLabel.Calories.detail, "target 2000 kcal · 4 of 5 days within target");
  assert.equal(byLabel["Days logged"].detail, "1 marked untracked");
  assert.equal(byLabel["Energy balance"].value, "\u22121900 kcal");
  assert.equal(byLabel.Sleep.value, "7 h 30");
  assert.match(byLabel.Sleep.detail ?? "", /bed 00:00 · up 07:30/);
  assert.equal(byLabel["Logging streak"].value, "12 days");
  assert.equal(byLabel["Calorie goal"].detail, "was 2100 kcal\nLe poids baisse au rythme prévu.");

  // The sparse review keeps only its weight and steps.
  const thin = reviewSections(sparse.review, fmt);
  assert.deepEqual(thin.map((s) => s.rows.map((r) => r.label)), [["Weight"], ["Steps"]]);

  const lb = reviewSections(full.review, { ...fmt, weightUnit: "lb" });
  assert.equal(lb[0].rows[0].value, "176.4 lb");
});
