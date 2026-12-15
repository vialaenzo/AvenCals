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
 * }} HealthActivityRow
 */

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
 * @returns {{ activeKcal: number, totalKcal: number|null, steps: number|null, readAt: string }|null}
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
