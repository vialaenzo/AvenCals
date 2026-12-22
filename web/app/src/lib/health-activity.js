// @ts-check
// AvenCals: the Health Connect activity the Android phone measured per day (sync 1.7,
// `health_activity_days`). The PWA has no Health Connect: it keeps the rows the sync brings,
// sends them back unchanged, and uses the viewed day's active kcal as the measured burn.
import { prefs } from "./db.js";

/**
 * @typedef {{
 *   id: string,
 *   updated_at: string,
 *   deleted_at?: string|null,
 *   date: string,
 *   active_kcal: number,
 *   total_kcal?: number|null,
 *   steps?: number|null,
 *   source?: string,
 *   workouts?: any[],
 * }} HealthActivityRow
 */

/**
 * @typedef {{
 *   id: string,
 *   start: string,
 *   end: string,
 *   type: string,
 *   title: string|null,
 *   activeKcal: number|null,
 *   steps: number|null,
 *   distanceM: number|null,
 *   avgHr: number|null,
 *   maxHr: number|null,
 * }} WatchWorkout
 */

const WORKOUT_TYPES = new Set(["running", "walking", "cycling", "swimming", "hiking", "strength", "other"]);

/**
 * Seconds per kilometre for an on-foot workout with a distance (run, walk, hike), else null —
 * mirrors Android WatchWorkout.paceSecondsPerKm.
 * @param {WatchWorkout} w
 * @returns {number|null}
 */
export function watchWorkoutPaceSecondsPerKm(w) {
  if (!["running", "walking", "hiking"].includes(w.type)) return null;
  if (!w.distanceM || w.distanceM < 100) return null;
  const seconds = (Date.parse(w.end) - Date.parse(w.start)) / 1000;
  if (!(seconds > 0)) return null;
  return Math.floor((seconds * 1000) / w.distanceM);
}

/** "5:21 /km" from seconds per kilometre. @param {number} secondsPerKm */
export function formatPace(secondsPerKm) {
  return `${Math.floor(secondsPerKm / 60)}:${String(secondsPerKm % 60).padStart(2, "0")} /km`;
}

/** Whole minutes of a watch workout. @param {WatchWorkout} w */
export function watchWorkoutMinutes(w) {
  return Math.max(0, Math.round((Date.parse(w.end) - Date.parse(w.start)) / 60000));
}

/**
 * What « Dépense active » adds up for a day (mirrors Android activeBurnBreakdown): the burns
 * the user added plus the burn the phone measured. The watch workouts are a share of the
 * measured burn, so the total counts them once: added + measured, never + workouts.
 * @param {{ calories: number }[]} entries the day's manual entries
 * @param {{ activeKcal: number, workouts: WatchWorkout[] }|null} measured the phone's reading
 * @returns {{ addedKcal: number, measuredKcal: number, restKcal: number, totalKcal: number }}
 */
export function activeBurnBreakdown(entries, measured) {
  const addedKcal = (entries ?? []).reduce((sum, e) => sum + Math.max(0, Math.round(Number(e.calories) || 0)), 0);
  const measuredKcal = Math.max(0, Math.round(Number(measured?.activeKcal) || 0));
  // Capped: workouts that overlap, or a rounding of each slice, must not eat past the day total.
  const inWorkouts = Math.min(
    measuredKcal,
    (measured?.workouts ?? []).reduce((sum, w) => sum + Math.max(0, w.activeKcal ?? 0), 0),
  );
  return { addedKcal, measuredKcal, restKcal: measuredKcal - inWorkouts, totalKcal: addedKcal + measuredKcal };
}

/**
 * The day's steps split between the watch workouts and the rest of the day (mirrors Android
 * stepsBreakdown). Both come from the same deduplicated counts: a workout's steps are a
 * share of the day, never added to it. Workouts without steps (a ride, a swim) are left out.
 * @param {WatchWorkout[]} workouts oldest first
 * @param {number|null|undefined} daySteps
 * @returns {{ daySteps: number, workouts: WatchWorkout[], workoutSteps: number, restSteps: number }}
 */
export function stepsBreakdown(workouts, daySteps) {
  const day = Math.max(0, Math.round(Number(daySteps) || 0));
  const counted = (workouts ?? []).filter((w) => (w.steps ?? 0) > 0);
  // Capped at the day total, like the kcal slices of activeBurnBreakdown.
  const workoutSteps = Math.min(day, counted.reduce((sum, w) => sum + (w.steps ?? 0), 0));
  return { daySteps: day, workouts: counted, workoutSteps, restSteps: day - workoutSteps };
}

/** Families the « Activités physiques » tracker can leave out (prefs `activitiesHidden`). */
export const ACTIVITY_KINDS = ["watch", "opengym", "manual", "rest"];

/**
 * @typedef {{ id: string, date: string, name: string, calories: number, createdAtMillis?: number|null, opengym?: any }} ActivityEntry
 * @typedef {{
 *   kind: "watch"|"opengym"|"manual",
 *   id: string,
 *   timeMillis: number|null,
 *   minutes: number|null,
 *   kcal: number|null,
 *   workout?: WatchWorkout,
 *   entry?: ActivityEntry,
 *   startMillis?: number,
 *   endMillis?: number,
 *   sets?: number,
 * }} DayActivity
 */

/**
 * What the « Activités physiques » tracker lists for a day (mirrors Android dayActivities):
 * the watch workouts, the added OpenGym workouts and the hand-logged burns in the day's
 * order, then the rest of the day's measured burn. Each family in `hidden` is left out.
 * Display only: the figures are those of « Dépense active ».
 * @param {string[]|null|undefined} hidden families left out, from [ACTIVITY_KINDS]
 * @param {ActivityEntry[]} entries the day's manual entries (OpenGym ones carry `opengym`)
 * @param {{ activeKcal: number, workouts: WatchWorkout[] }|null} measured the phone's reading
 * @returns {{ items: DayActivity[], restKcal: number, totalMinutes: number, listedKcal: number, distanceM: number, workouts: WatchWorkout[] }}
 */
export function dayActivities(hidden, entries, measured) {
  const hide = new Set(hidden ?? []);
  /** @type {DayActivity[]} */
  const items = [];
  if (!hide.has("watch")) {
    for (const w of measured?.workouts ?? []) {
      items.push({ kind: "watch", id: w.id, timeMillis: Date.parse(w.start), minutes: watchWorkoutMinutes(w), kcal: w.activeKcal, workout: w });
    }
  }
  for (const entry of entries ?? []) {
    const start = Date.parse(String(entry.opengym?.started_at ?? ""));
    const end = Date.parse(String(entry.opengym?.ended_at ?? ""));
    const kcal = Math.max(0, Math.round(Number(entry.calories) || 0));
    if (entry.opengym && !Number.isNaN(start) && !Number.isNaN(end)) {
      if (hide.has("opengym")) continue;
      const sets = Number(entry.opengym.sets);
      items.push({
        kind: "opengym",
        id: entry.id,
        timeMillis: start,
        minutes: Math.max(0, Math.floor((end - start) / 60000)),
        kcal,
        entry,
        startMillis: start,
        endMillis: end,
        sets: Number.isFinite(sets) && sets > 0 ? Math.round(sets) : 0,
      });
    } else if (!hide.has("manual")) {
      const logged = Number(entry.createdAtMillis);
      items.push({ kind: "manual", id: entry.id, timeMillis: Number.isFinite(logged) && logged > 0 ? logged : null, minutes: null, kcal, entry });
    }
  }
  // The day's order; a burn without a logging time goes last (the sort is stable).
  items.sort((a, b) => (a.timeMillis ?? Infinity) - (b.timeMillis ?? Infinity));
  // The rest is what was measured outside ALL the watch workouts, listed or not.
  const restKcal = hide.has("rest") ? 0 : activeBurnBreakdown(entries ?? [], measured).restKcal;
  const workouts = items.flatMap((it) => (it.workout ? [it.workout] : []));
  return {
    items,
    restKcal,
    totalMinutes: items.reduce((sum, it) => sum + (it.minutes ?? 0), 0),
    listedKcal: items.reduce((sum, it) => sum + (it.kcal ?? 0), 0) + restKcal,
    distanceM: workouts.reduce((sum, w) => sum + (w.distanceM ?? 0), 0),
    workouts,
  };
}

/**
 * A row's watch workouts (sync 1.7 `workouts`, AvenCals), well formed and oldest first.
 * Display only: their kcal and steps are a share of the day's totals, never added.
 * @param {any} row
 * @returns {WatchWorkout[]}
 */
export function watchWorkoutsFromRow(row) {
  const list = Array.isArray(row?.workouts) ? row.workouts : [];
  /** @param {any} v */
  const count = (v) => (v != null && Number.isFinite(Number(v)) && Number(v) >= 0 ? Math.round(Number(v)) : null);
  return list
    .filter((w) => w && typeof w.id === "string" && !Number.isNaN(Date.parse(w.start)) && !Number.isNaN(Date.parse(w.end)))
    .map((w) => ({
      id: w.id,
      start: w.start,
      end: w.end,
      type: WORKOUT_TYPES.has(w.type) ? w.type : "other",
      title: typeof w.title === "string" && w.title.trim() ? w.title.trim() : null,
      activeKcal: count(w.active_kcal),
      steps: count(w.steps),
      distanceM: count(w.distance_m),
      avgHr: count(w.avg_hr) || null,
      maxHr: count(w.max_hr) || null,
    }))
    .sort((a, b) => Date.parse(a.start) - Date.parse(b.start));
}

const ISO_DAY = /^\d{4}-\d{2}-\d{2}$/;

/**
 * Rows worth keeping from a sync document: one per day, well formed, never tombstoned.
 * @param {any[]} rows
 * @returns {HealthActivityRow[]}
 */
export function liveHealthActivityFromSync(rows) {
  /** @type {Map<string, HealthActivityRow>} */
  const byDate = new Map();
  for (const row of rows ?? []) {
    if (!row || typeof row !== "object" || row.deleted_at) continue;
    if (typeof row.id !== "string" || typeof row.updated_at !== "string") continue;
    if (typeof row.date !== "string" || !ISO_DAY.test(row.date)) continue;
    const active = Number(row.active_kcal);
    if (!Number.isFinite(active) || active < 0) continue;
    const prev = byDate.get(row.date);
    if (!prev || prev.updated_at < row.updated_at) byDate.set(row.date, row);
  }
  return [...byDate.values()].sort((a, b) => (a.date < b.date ? -1 : a.date > b.date ? 1 : 0));
}

/**
 * The phone's reading for a day, or null when it sent none.
 * @param {HealthActivityRow[]} rows
 * @param {string} date YYYY-MM-DD
 * @returns {{ activeKcal: number, totalKcal: number|null, steps: number|null, readAt: string, workouts: WatchWorkout[] }|null}
 */
export function measuredActivityForDay(rows, date) {
  const row = (rows ?? []).find((r) => r.date === date);
  if (!row) return null;
  const total = Number(row.total_kcal);
  const steps = Number(row.steps);
  return {
    activeKcal: Math.max(0, Math.round(Number(row.active_kcal) || 0)),
    totalKcal: row.total_kcal != null && Number.isFinite(total) ? Math.round(total) : null,
    steps: row.steps != null && Number.isFinite(steps) ? Math.round(steps) : null,
    readAt: row.updated_at,
    workouts: watchWorkoutsFromRow(row),
  };
}

/** @returns {Promise<HealthActivityRow[]>} */
export async function loadHealthActivityDays() {
  const p = await prefs.load();
  return Array.isArray(p.healthActivityDays) ? p.healthActivityDays : [];
}

/**
 * Active kcal per day from the phone's readings, for the day-type averages.
 * @param {HealthActivityRow[]} rows
 * @returns {Record<string, number>}
 */
export function measuredActiveByDay(rows) {
  /** @type {Record<string, number>} */
  const out = Object.create(null);
  for (const r of rows ?? []) out[r.date] = Math.max(0, Math.round(Number(r.active_kcal) || 0));
  return out;
}
