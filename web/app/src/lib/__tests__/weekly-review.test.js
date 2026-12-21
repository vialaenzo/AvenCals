// @ts-check
// AvenCals « Bilan »: sync 1.8 weekly reviews on the PWA side.
import { test } from "node:test";
import assert from "node:assert/strict";
import { loadParityFixture } from "../parity-fixtures.js";
import { exportSyncDocument, parseSyncDocument, SYNC_IMPORT_VERSIONS } from "../chompass-core/sync-format.js";
import { mergeSyncDocuments } from "../chompass-core/sync-merge.js";
import {
  dayBars,
  deltaTone,
  goalProgress,
  goalRows,
  latestStepGoal,
  liveWeeklyReviewsFromSync,
  mondayCurve,
  paceDiff,
  recoveryRows,
  reviewUnits,
} from "../weekly-review.js";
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
  /** @param {string} iso */
  dayMonth: (iso) => iso.slice(5),
  /** @param {string} key @param {number} count @param {Record<string, any>} [vars] */
  tp: (key, count, vars = {}) => fmt.t(`${key}_${count === 1 ? "one" : "other"}`, { count, ...vars }),
  weightUnit: /** @type {"kg"} */ ("kg"),
};

test("pace, deltas and goal progress read like Android", () => {
  assert.equal(paceDiff(-0.6, -0.5), 0);
  assert.equal(paceDiff(-1.0, -0.5), 1);
  assert.equal(paceDiff(0.1, -0.5), -1);
  assert.equal(paceDiff(0.6, 0.25), 1);
  assert.equal(paceDiff(-0.5, null), null);
  assert.deepEqual(deltaTone(-0.6, true, 0.05), { dir: "down", tone: "good" });
  assert.deepEqual(deltaTone(90, true, 25), { dir: "up", tone: "warn" });
  assert.deepEqual(deltaTone(10, false, 25), { dir: "flat", tone: "flat" });
  assert.equal(goalProgress(84, 80, 75)?.toFixed(3), "0.444");
  assert.equal(goalProgress(84, 86, 75), 0);
  assert.equal(goalProgress(null, 80, 75), null);
});

test("the Bilan page's data: day bars, Monday curve, recovery and goal rows", () => {
  const doc = parseSyncDocument(loadParityFixture("sync-weekly-review-sample.json"));
  const [full, sparse] = liveWeeklyReviewsFromSync(doc.weekly_reviews);
  const bars = dayBars(full.review);
  assert.equal(bars.target, 2000);
  assert.deepEqual(bars.days.map((d) => d.state), ["off", "off", "off", "none", "off", "off", "in"]);
  assert.equal(bars.days[3].kcal, null);
  assert.equal(bars.days[1].steps, 9100);
  assert.ok(bars.days.every((d) => d.share > 0 && d.share <= 1));
  assert.deepEqual(dayBars(sparse.review).days, []);

  const rows = [full, sparse, row("2026-11-30", "2026-12-01T07:00:00Z", 80.6), row("2026-11-23", "2026-11-24T07:00:00Z", 81.3)]
    .sort((a, b) => b.monday.localeCompare(a.monday));
  const curve = mondayCurve(rows, full.monday);
  assert.equal(curve[curve.length - 1].monday, full.monday);
  assert.ok(curve.every((p, i) => i === 0 || p.monday > curve[i - 1].monday));
  assert.equal(curve[0].kg, 81.3);
  assert.deepEqual(mondayCurve(rows, "2026-11-23").map((p) => p.kg), [81.3]);

  const recovery = recoveryRows(full.review, fmt);
  assert.deepEqual(recovery.map((r) => r.icon), ["bedtime", "monitorHeart"]);
  assert.equal(recovery[0].value, "7 h 30");
  assert.match(recovery[0].detail ?? "", /bed 00:00 · up 07:30/);
  const goals = goalRows(full.review, fmt);
  assert.deepEqual(goals.map((r) => r.label), ["Calorie goal", "Macro goals", "Logging streak"]);
  assert.equal(goals[0].detail, "was 2100 kcal · Le poids baisse au rythme prévu.");
  assert.equal(goals[2].value, "12 days");
  assert.equal(goals[2].detail, "up to Sunday 12-13");
  assert.deepEqual(recoveryRows(sparse.review, fmt), []);

  const lb = reviewUnits({ ...fmt, weightUnit: "lb" });
  assert.equal(lb.weight(80), "176.4 lb");
  assert.equal(reviewUnits(fmt).weightDelta(-0.6), "\u22120.6 kg");
  assert.equal(reviewUnits(fmt).pace(380), "6:20 /km");
});

test("the step goal of « Pas » is the newest weekly review's that has one", () => {
  const row = (monday, stepGoal) => ({ id: `review-${monday}`, updated_at: `${monday}T08:00:00Z`, monday, review: { monday, weekStart: monday, weekEnd: monday, computedAt: `${monday}T08:00:00Z`, activity: stepGoal == null ? {} : { stepGoal } } });
  // Newest Monday first, as stored.
  assert.equal(latestStepGoal([row("2026-12-14", null), row("2026-12-07", 8000), row("2026-11-30", 10000)]), 8000);
  assert.equal(latestStepGoal([row("2026-12-14", 0), row("2026-12-07", "abc")]), null);
  assert.equal(latestStepGoal([]), null);
  assert.equal(latestStepGoal(undefined), null);
});
