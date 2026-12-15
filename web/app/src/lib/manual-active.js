// @ts-check
/**
 * Manual active burn entries (Android ManualActiveEntry). Stored in prefs; each
 * add/edit/delete stamps a sync revision so they ride sync 1.6.
 */

import { notifyLocalChange, prefs } from "./db.js";

/**
 * @typedef {Object} ManualActiveEntry
 * @property {string} id
 * @property {string} date  YYYY-MM-DD
 * @property {string} name
 * @property {number} calories
 */

/**
 * Stamp the sync revision of a manual active burn (kind "manual_active").
 * @param {string} id
 * @param {boolean} deleted
 */
async function stampRevision(id, deleted) {
  const p = await prefs.load();
  const now = new Date().toISOString();
  const revisions = { ...(p.syncRevisions ?? {}) };
  revisions[id] = { updatedAt: now, deletedAt: deleted ? now : null, kind: "manual_active" };
  await prefs.save({ syncRevisions: revisions });
  notifyLocalChange();
}

/**
 * @param {string} date
 * @param {string} name
 * @param {number} calories
 * @returns {ManualActiveEntry}
 */
export function makeManualActiveEntry(date, name, calories) {
  return {
    id: crypto.randomUUID(),
    date,
    name: String(name || "").trim() || "Activity",
    calories: Math.max(0, Math.round(Number(calories) || 0)),
  };
}

/** @returns {Promise<ManualActiveEntry[]>} */
export async function loadManualActiveEntries() {
  const p = await prefs.load();
  const list = p.manualActiveEntries;
  return Array.isArray(list) ? list : [];
}

/**
 * @param {string} date
 * @returns {Promise<number>}
 */
export async function manualActiveKcalForDate(date) {
  const entries = await loadManualActiveEntries();
  return entries
    .filter((e) => e.date === date)
    .reduce((s, e) => s + (Number(e.calories) || 0), 0);
}

/**
 * @param {ManualActiveEntry} entry
 */
export async function addManualActiveEntry(entry) {
  if (!entry || entry.calories <= 0) return;
  const current = await loadManualActiveEntries();
  await prefs.save({
    manualActiveEntries: [
      ...current,
      { ...entry, name: entry.name.trim() || "Activity" },
    ],
  });
  await stampRevision(entry.id, false);
}

/**
 * @param {string} id
 * @param {string} name
 * @param {number} calories
 */
export async function updateManualActiveEntry(id, name, calories) {
  const kcal = Math.max(0, Math.round(Number(calories) || 0));
  if (!id || kcal <= 0) return;
  const current = await loadManualActiveEntries();
  await prefs.save({
    manualActiveEntries: current.map((e) =>
      e.id === id
        ? { ...e, name: String(name || "").trim() || "Activity", calories: kcal }
        : e
    ),
  });
  await stampRevision(id, false);
}

/** @param {string} id */
export async function deleteManualActiveEntry(id) {
  if (!id) return;
  const current = await loadManualActiveEntries();
  if (!current.some((e) => e.id === id)) return;
  await prefs.save({
    manualActiveEntries: current.filter((e) => e.id !== id),
  });
  await stampRevision(id, true);
}

/**
 * Resolve ADD_ACTIVE burn (estimate + manual, or the phone's measured burn + manual).
 * Mirrors Android HomeCalorieDisplay.resolveActiveBurn for the web path: a measured burn
 * (sync 1.7, AvenCals) wins over the estimate, and a measured 0 is a valid "no activity yet"
 * burn that keeps the gauge on the sedentary budget.
 * @param {number} estimatedDailyActive
 * @param {number} manualKcal
 * @param {number|null} [measuredKcal] the phone's Health Connect active kcal for the day
 * @returns {{ calories: number, source: "measured"|"estimated"|"manual" }|null}
 */
export function resolveWebActiveBurn(estimatedDailyActive, manualKcal, measuredKcal = null) {
  const manual = Math.max(0, Math.round(manualKcal) || 0);
  if (measuredKcal != null && Number.isFinite(measuredKcal)) {
    return { calories: Math.max(0, Math.round(measuredKcal)) + manual, source: "measured" };
  }
  const estimated = Math.max(0, Math.round(estimatedDailyActive) || 0);
  const total = estimated + manual;
  if (total <= 0) return null;
  return {
    calories: total,
    source: estimated > 0 ? "estimated" : "manual",
  };
}

/**
 * Effective calorie gauge target for ADD_ACTIVE mode.
 * @param {number} fullTarget  dailyTargets.calories
 * @param {number} sedentaryBudget
 * @param {{ calories: number }|null} burn
 */
export function addActiveGaugeTarget(fullTarget, sedentaryBudget, burn) {
  if (!burn || burn.calories <= 0) return Math.max(0, fullTarget);
  return Math.max(0, sedentaryBudget) + burn.calories;
}

/**
 * Gauge target with the full-credit toggle. Mirrors Android
 * HomeCalorieDisplay.resolveGaugeBudget's ADD_ACTIVE paths. Hold-back
 * (fullCredit false) delegates to [addActiveGaugeTarget] unchanged. Full
 * credit keeps the full goal and adds only the manual eat-back plus a
 * measured burn (the phone's, via sync 1.7); the estimate already inside the
 * full goal is never stacked on top. A measured burn's calories include the
 * manual kcal, counted once.
 * @param {number} fullTarget  dailyTargets.calories
 * @param {number} sedentaryBudget
 * @param {{ calories: number, source?: string }|null} burn
 * @param {number} manualKcal
 * @param {boolean} fullCredit
 */
export function resolveGaugeTarget(fullTarget, sedentaryBudget, burn, manualKcal, fullCredit) {
  if (!fullCredit) return addActiveGaugeTarget(fullTarget, sedentaryBudget, burn);
  const manual = Math.max(0, Math.round(manualKcal) || 0);
  const measured = burn && burn.source === "measured" ? Math.max(0, burn.calories - manual) : 0;
  return Math.max(0, fullTarget) + manual + measured;
}
