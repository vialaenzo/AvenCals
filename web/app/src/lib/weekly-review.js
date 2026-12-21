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
 *   days?: { date: string, kcal?: number|null, targetKcal?: number|null, untracked?: boolean, steps?: number|null }[],
 *   version?: number,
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
 * The step goal of the newest weekly review that has one, or null. The PWA has no step goal
 * of its own: the phone's goal reaches it inside the reviews (sync 1.8).
 * @param {WeeklyReviewRow[]|null|undefined} rows newest Monday first
 * @returns {number|null}
 */
export function latestStepGoal(rows) {
  for (const row of rows ?? []) {
    const goal = Number(row?.review?.activity?.stepGoal);
    if (Number.isFinite(goal) && goal > 0) return Math.round(goal);
  }
  return null;
}

/**
 * The stored rows (as synced), newest Monday first.
 * @returns {Promise<WeeklyReviewRow[]>}
 */
export async function loadWeeklyReviewRows() {
  const p = await prefs.load();
  return Array.isArray(p.weeklyReviews) ? p.weeklyReviews : [];
}

/**
 * @typedef {{ icon: string, tone?: string, label: string, value?: string|null, detail?: string|null }} ReviewRow
 * @typedef {{
 *   t: (key: string, vars?: Record<string, any>) => string,
 *   tp: (key: string, count: number, vars?: Record<string, any>) => string,
 *   num: (value: number, digits?: number) => string,
 *   shortDay: (iso: string) => string,
 *   dayMonth: (iso: string) => string,
 *   weightUnit: "kg"|"lb",
 * }} ReviewFormat
 */

export const LB_PER_KG = 2.2046226218;
export const MINUS = "−";
export const SEP = " · ";
/** A logged day within this share of its calorie target counts as « in target » (Android TARGET_TOLERANCE). */
export const TARGET_TOLERANCE = 0.1;
/** Days after the Monday still counted as its weigh-in (Android WEIGH_IN_DAYS_AFTER). */
export const WEIGH_IN_DAYS_AFTER = 2;

/**
 * Real change against the chosen pace, as Android `WeeklyReviewCalculator.paceDiff`: 0 within
 * 0.2 kg of it, 1 further in the goal's direction (faster), −1 behind (slower); null without a pace.
 * @param {number} deltaKg
 * @param {number|null|undefined} targetWeeklyKg
 * @returns {-1|0|1|null}
 */
export function paceDiff(deltaKg, targetWeeklyKg) {
  if (targetWeeklyKg == null || targetWeeklyKg === 0) return null;
  const gap = deltaKg - targetWeeklyKg;
  if (Math.abs(gap) <= 0.2) return 0;
  const faster = targetWeeklyKg < 0 ? gap < 0 : gap > 0;
  return faster ? 1 : -1;
}

/**
 * How a change reads: arrow direction and tone (`good`, `warn`, or `flat` under [flat]).
 * @param {number} value
 * @param {boolean} goodWhenDown
 * @param {number} flat
 * @returns {{ dir: "up"|"down"|"flat", tone: "good"|"warn"|"flat" }}
 */
export function deltaTone(value, goodWhenDown, flat) {
  if (Math.abs(value) < flat) return { dir: "flat", tone: "flat" };
  const good = goodWhenDown ? value <= 0 : value >= 0;
  return { dir: value < 0 ? "down" : "up", tone: good ? "good" : "warn" };
}

/**
 * Share of the way from the first weigh-in to the goal weight, 0–1; null without both ends.
 * @param {number|null|undefined} start
 * @param {number} current
 * @param {number|null|undefined} goal
 */
export function goalProgress(start, current, goal) {
  if (start == null || goal == null || Math.abs(start - goal) <= 0.05) return null;
  return Math.min(1, Math.max(0, (start - current) / (start - goal)));
}

/**
 * Weigh-ins of the last Mondays up to [monday] (at most 9), oldest first.
 * @param {WeeklyReviewRow[]} rows newest first
 * @param {string} monday
 * @returns {{ monday: string, kg: number }[]}
 */
export function mondayCurve(rows, monday) {
  return rows
    .filter((r) => r.monday <= monday)
    .slice(0, 9)
    .map((r) => ({ monday: r.monday, kg: r.review.body?.weightKg }))
    .filter((p) => typeof p.kg === "number")
    .map((p) => ({ monday: p.monday, kg: /** @type {number} */ (p.kg) }))
    .reverse();
}

/**
 * The week's bars: each day's height share of the tallest value and its state — `in` within
 * ±10 % of its target, `over` above it, `off` otherwise, `none` when nothing was logged.
 * @param {WeeklyReview} review
 * @returns {{ target: number|null, max: number, days: { date: string, kcal: number|null, state: "in"|"off"|"over"|"none", share: number, steps: number|null }[] }}
 */
export function dayBars(review) {
  const days = Array.isArray(review.days) ? review.days : [];
  const targets = days.map((d) => d.targetKcal).filter((v) => typeof v === "number" && v > 0);
  const target = review.food?.avgTargetKcal ?? (targets.length ? Math.round(targets.reduce((a, b) => a + b, 0) / targets.length) : null);
  const max = Math.max(1, ...days.map((d) => (typeof d.kcal === "number" ? d.kcal : 0)), target ? Math.round(target * 1.25) : 0);
  return {
    target,
    max,
    days: days.map((d) => {
      const kcal = typeof d.kcal === "number" ? d.kcal : null;
      const t = d.targetKcal ?? target;
      /** @type {"in"|"off"|"over"|"none"} */
      let state = "none";
      if (kcal != null) {
        state = t && kcal > t * (1 + TARGET_TOLERANCE) ? "over" : t && Math.abs(kcal - t) <= t * TARGET_TOLERANCE ? "in" : "off";
      }
      return { date: d.date, kcal, state, share: kcal != null ? kcal / max : 0.5, steps: typeof d.steps === "number" ? d.steps : null };
    }),
  };
}

/**
 * Number formatting shared by the rows and the page.
 * @param {ReviewFormat} f
 */
export function reviewUnits(f) {
  const { t, num } = f;
  const lb = f.weightUnit === "lb";
  const unit = lb ? "lb" : "kg";
  /** @param {number} kg */
  const toUnit = (kg) => (lb ? kg * LB_PER_KG : kg);
  return {
    unit,
    toUnit,
    /** @param {number} kg */
    weight: (kg) => `${num(toUnit(kg), 1)} ${unit}`,
    /** @param {number} kg */
    weightAbs: (kg) => `${num(Math.abs(toUnit(kg)), 1)} ${unit}`,
    /** @param {number} kg */
    weightDelta: (kg) => {
      const v = toUnit(kg);
      const r = Math.abs(v) < 0.05 ? 0 : v;
      return `${r > 0 ? "+" : r < 0 ? MINUS : ""}${num(Math.abs(r), 1)} ${unit}`;
    },
    /** @param {number} v */
    signedInt: (v) => (v > 0 ? `+${num(v, 0)}` : v < 0 ? `${MINUS}${num(-v, 0)}` : "0"),
    /** @param {number} kcal */
    kcal: (kcal) => t("review.kcal", { value: num(kcal, 0) }),
    /** @param {number} m */
    hm: (m) => `${Math.floor(m / 60)} h ${String(m % 60).padStart(2, "0")}`,
    /** @param {number} s seconds per km */
    pace: (s) => {
      const sec = lb ? Math.floor(s * 1.609344) : s;
      return `${Math.floor(sec / 60)}:${String(sec % 60).padStart(2, "0")} ${lb ? "/mi" : "/km"}`;
    },
    /** @param {number} m */
    distance: (m) => (lb ? `${num(m / 1609.344, 1)} mi` : `${num(m / 1000, 1)} km`),
    /** @param {string} key @param {number} count @param {Record<string, any>} [vars] */
    plural: (key, count, vars = {}) => f.tp(key, count, vars),
  };
}

/**
 * Sleep and resting heart rate, when the watch writes them.
 * @param {WeeklyReview} review
 * @param {ReviewFormat} f
 * @returns {ReviewRow[]}
 */
export function recoveryRows(review, f) {
  const { t } = f;
  const u = reviewUnits(f);
  const r = review.recovery ?? {};
  /** @param {number} m */
  const clock = (m) => {
    const x = ((m % 1440) + 1440) % 1440;
    return `${String(Math.floor(x / 60)).padStart(2, "0")}:${String(x % 60).padStart(2, "0")}`;
  };
  /** @type {ReviewRow[]} */
  const rows = [];
  if (r.sleepAvgMin != null) {
    rows.push({
      icon: "bedtime",
      label: t("review.sleep"),
      value: u.hm(r.sleepAvgMin),
      detail: [
        r.previousSleepAvgMin != null && t("review.vs_previous_week", { value: `${u.signedInt(r.sleepAvgMin - r.previousSleepAvgMin)} min` }),
        r.bedtimeAvgMin != null && t("review.bedtime", { value: clock(r.bedtimeAvgMin) }),
        r.wakeAvgMin != null && t("review.wake", { value: clock(r.wakeAvgMin) }),
      ].filter(Boolean).join(SEP) || null,
    });
  }
  if (r.restingHrAvg != null) {
    rows.push({
      icon: "monitorHeart",
      label: t("review.resting_hr"),
      value: `${r.restingHrAvg} bpm`,
      detail: r.previousRestingHrAvg != null ? t("review.vs_previous_week", { value: u.signedInt(r.restingHrAvg - r.previousRestingHrAvg) }) : null,
    });
  }
  return rows;
}

/**
 * This week's calorie target change and its reason, the macro targets and the streak.
 * @param {WeeklyReview} review
 * @param {ReviewFormat} f
 * @returns {ReviewRow[]}
 */
export function goalRows(review, f) {
  const { t } = f;
  const u = reviewUnits(f);
  const g = review.goals ?? {};
  /** @type {ReviewRow[]} */
  const rows = [];
  if (g.caloriesAfter != null) {
    const changed = g.caloriesBefore != null && g.caloriesBefore !== g.caloriesAfter;
    rows.push({
      icon: "tune",
      label: t("review.calorie_goal"),
      value: u.kcal(g.caloriesAfter),
      detail: [changed ? t("review.goal_changed", { value: u.kcal(g.caloriesBefore) }) : t("review.goal_unchanged"), g.adjustmentReason].filter(Boolean).join(SEP),
    });
  }
  if (g.proteinG != null || g.carbsG != null || g.fatG != null) {
    rows.push({ icon: "pieChart", label: t("review.macro_goals"), value: null, detail: t("review.macros_value", { p: g.proteinG ?? 0, c: g.carbsG ?? 0, f: g.fatG ?? 0 }) });
  }
  if (g.streakDays != null) {
    rows.push({
      icon: "flame",
      tone: "kcal",
      label: t("review.streak"),
      value: u.plural("review.days", g.streakDays),
      detail: t("review.streak_until", { date: f.dayMonth(review.weekEnd) }),
    });
  }
  return rows;
}
