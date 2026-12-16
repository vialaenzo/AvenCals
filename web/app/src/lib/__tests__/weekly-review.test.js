// @ts-check
// AvenCals « Bilan »: sync 1.8 weekly reviews on the PWA side.
import { test } from "node:test";
import assert from "node:assert/strict";
import { loadParityFixture } from "../parity-fixtures.js";
import { exportSyncDocument, parseSyncDocument, SYNC_IMPORT_VERSIONS } from "../chompass-core/sync-format.js";
import { mergeSyncDocuments } from "../chompass-core/sync-merge.js";
import { liveWeeklyReviewsFromSync } from "../weekly-review.js";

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
