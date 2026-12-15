// @ts-check
// AvenCals: sync 1.7 Health Connect activity days on the PWA side.
import { test } from "node:test";
import assert from "node:assert/strict";
import { loadParityFixture } from "../parity-fixtures.js";
import { exportSyncDocument, parseSyncDocument, SYNC_IMPORT_VERSIONS } from "../chompass-core/sync-format.js";
import { mergeSyncDocuments } from "../chompass-core/sync-merge.js";
import { liveHealthActivityFromSync, measuredActiveByDay, measuredActivityForDay } from "../health-activity.js";

/** @param {string} date @param {number} active @param {string} readAt */
const row = (date, active, readAt) => ({
  id: `hc-activity-${date}`,
  updated_at: readAt,
  deleted_at: null,
  date,
  active_kcal: active,
  total_kcal: 2400,
  steps: 8000,
  source: "health_connect",
});

test("health activity parity fixture parses and reads per day", () => {
  assert.ok(SYNC_IMPORT_VERSIONS.has("1.7"));
  const doc = parseSyncDocument(loadParityFixture("sync-health-activity-sample.json"));
  const rows = liveHealthActivityFromSync(doc.health_activity_days);
  assert.equal(rows.length, 3);
  assert.deepEqual(measuredActivityForDay(rows, "2026-12-13"), {
    activeKcal: 512,
    totalKcal: 2731,
    steps: 11240,
    readAt: "2026-12-14T08:00:00Z",
  });
  // A morning with nothing measured yet is a real 0, without total or steps.
  assert.deepEqual(measuredActivityForDay(rows, "2026-12-15"), {
    activeKcal: 0,
    totalKcal: null,
    steps: null,
    readAt: "2026-12-15T13:00:00Z",
  });
  assert.equal(measuredActivityForDay(rows, "2026-12-01"), null);
  assert.equal(measuredActiveByDay(rows)["2026-12-14"], 388);
});

test("pre-1.7 documents parse with no activity days", () => {
  const doc = parseSyncDocument(loadParityFixture("sync-manual-active-sample.json"));
  assert.deepEqual(doc.health_activity_days, []);
});

test("the PWA re-exports the phone's rows unchanged and stamps 1.7", () => {
  const rows = [row("2026-12-14", 388, "2026-12-15T07:30:00Z")];
  const doc = exportSyncDocument({ healthActivity: rows });
  assert.equal(doc.export.format_version, "1.7");
  assert.deepEqual(doc.health_activity_days, rows);
  assert.equal(exportSyncDocument({}).export.format_version, "1.3");
});

test("merge keeps older days and the newest reading of a day", () => {
  const local = exportSyncDocument({ healthActivity: [row("2026-12-15", 120, "2026-12-15T09:00:00Z")] });
  const remote = exportSyncDocument({
    healthActivity: [row("2026-11-30", 300, "2026-11-30T21:00:00Z"), row("2026-12-15", 410, "2026-12-15T13:00:00Z")],
  });
  const merged = mergeSyncDocuments(local, remote);
  assert.equal(merged.export.format_version, "1.7");
  const live = liveHealthActivityFromSync(merged.health_activity_days);
  assert.deepEqual(live.map((r) => [r.date, r.active_kcal]), [
    ["2026-11-30", 300],
    ["2026-12-15", 410],
  ]);
});

test("malformed or tombstoned rows are dropped", () => {
  const live = liveHealthActivityFromSync([
    { ...row("2026-12-14", 10, "2026-12-15T00:00:00Z"), deleted_at: "2026-12-15T00:00:00Z" },
    { ...row("bad-date", 10, "2026-12-15T00:00:00Z") },
    { ...row("2026-12-13", -5, "2026-12-15T00:00:00Z") },
    null,
  ]);
  assert.deepEqual(live, []);
});
