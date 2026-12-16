// @ts-check
// AvenCals « Bilan »: the weekly reviews the Android phone computes (sync 1.8, `weekly_reviews`).
// The PWA has no Health Connect: it keeps the rows the sync brings, shows them on its Bilan
// tab and sends them back unchanged. A row's `review` is the snapshot as the phone stores it
// (camelCase keys); a key equal to its default (null, 0, false, empty) may be absent.
import { prefs } from "./db.js";

/**
 * @typedef {{
 *   id: string,
 *   updated_at: string,
 *   deleted_at?: string|null,
 *   monday: string,
 *   review: WeeklyReview,
 * }} WeeklyReviewRow
 */

/**
 * @typedef {{
 *   monday: string,
 *   weekStart: string,
 *   weekEnd: string,
 *   computedAt: string,
 *   summary?: string[],
 *   body?: Record<string, any>,
 *   food?: Record<string, any>,
 *   activity?: Record<string, any>,
 *   recovery?: Record<string, any>,
 *   goals?: Record<string, any>,
 * }} WeeklyReview
 */

const ISO_DAY = /^\d{4}-\d{2}-\d{2}$/;

/**
 * Well-formed live rows, one per Monday (the newest computation wins), newest Monday first.
 * @param {any[]} rows
 * @returns {WeeklyReviewRow[]}
 */
export function liveWeeklyReviewsFromSync(rows) {
  /** @type {Map<string, WeeklyReviewRow>} */
  const byMonday = new Map();
  for (const row of rows ?? []) {
    if (!row || typeof row !== "object" || row.deleted_at) continue;
    if (typeof row.id !== "string" || typeof row.updated_at !== "string") continue;
    if (typeof row.monday !== "string" || !ISO_DAY.test(row.monday)) continue;
    const r = row.review;
    if (!r || typeof r !== "object" || r.monday !== row.monday) continue;
    if (typeof r.weekStart !== "string" || typeof r.weekEnd !== "string") continue;
    const prev = byMonday.get(row.monday);
    if (!prev || prev.updated_at < row.updated_at) byMonday.set(row.monday, row);
  }
  return [...byMonday.values()].sort((a, b) => (a.monday < b.monday ? 1 : a.monday > b.monday ? -1 : 0));
}

/**
 * The stored rows (as synced), newest Monday first.
 * @returns {Promise<WeeklyReviewRow[]>}
 */
export async function loadWeeklyReviewRows() {
  const p = await prefs.load();
  return Array.isArray(p.weeklyReviews) ? p.weeklyReviews : [];
}
