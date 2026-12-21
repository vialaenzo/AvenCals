// @ts-check
// AvenCals: sync 1.7 Health Connect activity days on the PWA side.
import { test } from "node:test";
import assert from "node:assert/strict";
import { loadParityFixture } from "../parity-fixtures.js";
import { exportSyncDocument, parseSyncDocument, SYNC_IMPORT_VERSIONS } from "../chompass-core/sync-format.js";
import { mergeSyncDocuments } from "../chompass-core/sync-merge.js";
import { activeBurnBreakdown, formatPace, liveHealthActivityFromSync, measuredActiveByDay, measuredActivityForDay, percentOfDay, stepsBreakdown, watchWorkoutMinutes, watchWorkoutPaceSecondsPerKm, watchWorkoutsFromRow } from "../health-activity.js";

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
    workouts: [],
  });
  // A morning with nothing measured yet is a real 0, without total or steps.
  assert.deepEqual(measuredActivityForDay(rows, "2026-12-15"), {
    activeKcal: 0,
    totalKcal: null,
    steps: null,
    readAt: "2026-12-15T13:00:00Z",
    workouts: [],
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

test("watch workouts ride the day row and read back for display", () => {
  const doc = parseSyncDocument(loadParityFixture("sync-health-activity-sample.json"));
  const rows = liveHealthActivityFromSync(doc.health_activity_days);
  const day = measuredActivityForDay(rows, "2026-12-14");
  assert.deepEqual(day.workouts, [
    {
      id: "hc-session-run-1",
      start: "2026-12-14T17:42:00Z",
      end: "2026-12-14T17:58:00Z",
      type: "running",
      title: null,
      activeKcal: 182,
      steps: 1850,
      distanceM: 2512,
      avgHr: 152,
      maxHr: 174,
    },
  ]);
  // 16 min for 2.512 km: 6:22 /km.
  assert.equal(formatPace(watchWorkoutPaceSecondsPerKm(day.workouts[0])), "6:22 /km");
  // Display only: the day's totals are what the phone measured, workouts change nothing.
  assert.equal(day.activeKcal, 388);
  assert.equal(day.steps, 8120);
  assert.deepEqual(measuredActivityForDay(rows, "2026-12-13").workouts, []);
  // The PWA re-exports the row, workouts included, unchanged.
  const again = exportSyncDocument({ healthActivity: rows });
  assert.deepEqual(again.health_activity_days.find((r) => r.date === "2026-12-14").workouts, doc.health_activity_days.find((r) => r.date === "2026-12-14").workouts);
});

test("watch workouts: unknown types fall back, malformed items are dropped", () => {
  const list = watchWorkoutsFromRow({
    workouts: [
      { id: "b", start: "2026-12-14T19:00:00Z", end: "2026-12-14T19:30:00Z", type: "paddle", title: "  " },
      { id: "a", start: "2026-12-14T07:00:00Z", end: "2026-12-14T07:20:00Z", type: "walking", steps: -3 },
      { id: "bad", start: "hier", end: "2026-12-14T07:20:00Z", type: "running" },
      null,
    ],
  });
  assert.deepEqual(list.map((w) => [w.id, w.type, w.title, w.steps]), [
    ["a", "walking", null, null],
    ["b", "other", null, null],
  ]);
  assert.deepEqual(watchWorkoutsFromRow({}), []);
});

test("the day total is what was added plus what was measured, workouts counted once", () => {
  const doc = parseSyncDocument(loadParityFixture("sync-health-activity-sample.json"));
  const measured = measuredActivityForDay(liveHealthActivityFromSync(doc.health_activity_days), "2026-12-14");
  // 388 measured, of which a 182 kcal run; 215 added by hand (an OpenGym workout).
  const burn = activeBurnBreakdown([{ calories: 215 }], measured);
  assert.deepEqual(burn, { addedKcal: 215, measuredKcal: 388, restKcal: 206, totalKcal: 603 });
  assert.equal(watchWorkoutMinutes(measured.workouts[0]), 16);
});

test("the day total without a reading, without workouts, and with workouts past the day", () => {
  // No phone reading: only the added burns.
  assert.deepEqual(activeBurnBreakdown([{ calories: 120 }, { calories: 80 }], null), {
    addedKcal: 200,
    measuredKcal: 0,
    restKcal: 0,
    totalKcal: 200,
  });
  // No workout: the whole measured burn is the rest of the day.
  assert.equal(activeBurnBreakdown([], { activeKcal: 310, workouts: [] }).restKcal, 310);
  // Slices that add up past the day total leave no rest and never raise the total.
  const w = (kcal) => ({ id: `w${kcal}`, start: "2026-12-14T07:00:00Z", end: "2026-12-14T07:20:00Z", type: "running", title: null, activeKcal: kcal, steps: null, distanceM: null, avgHr: null, maxHr: null });
  assert.deepEqual(activeBurnBreakdown([], { activeKcal: 200, workouts: [w(180), w(45), w(null)] }), {
    addedKcal: 0,
    measuredKcal: 200,
    restKcal: 0,
    totalKcal: 200,
  });
});

test("the day's steps split between the watch workouts and the rest of the day", () => {
  const doc = parseSyncDocument(loadParityFixture("sync-health-activity-sample.json"));
  const measured = measuredActivityForDay(liveHealthActivityFromSync(doc.health_activity_days), "2026-12-14");
  // 8 120 steps that day, 1 850 of them during the run.
  const b = stepsBreakdown(measured.workouts, measured.steps);
  assert.equal(b.daySteps, 8120);
  assert.deepEqual(b.workouts.map((w) => w.id), ["hc-session-run-1"]);
  assert.equal(b.workoutSteps, 1850);
  assert.equal(b.restSteps, 6270);
  assert.equal(percentOfDay(b.workoutSteps, b.daySteps), 23);
  assert.equal(percentOfDay(b.restSteps, b.daySteps), 77);
});

test("steps: workouts without steps are left out and the share never exceeds the day", () => {
  const w = (id, steps) => ({ id, start: "2026-12-14T07:00:00Z", end: "2026-12-14T07:20:00Z", type: "running", title: null, activeKcal: null, steps, distanceM: null, avgHr: null, maxHr: null });
  const ride = stepsBreakdown([w("ride", null), w("swim", 0), w("run", 400)], 8000);
  assert.deepEqual(ride.workouts.map((x) => x.id), ["run"]);
  assert.equal(ride.restSteps, 7600);
  const over = stepsBreakdown([w("a", 400), w("b", 300)], 500);
  assert.equal(over.workoutSteps, 500);
  assert.equal(over.restSteps, 0);
  assert.equal(percentOfDay(400, 500), 80);
  // No day total (the phone sent none): nothing to split, no percentage.
  assert.deepEqual(stepsBreakdown([], null), { daySteps: 0, workouts: [], workoutSteps: 0, restSteps: 0 });
  assert.equal(percentOfDay(100, 0), null);
});
