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

/**
 * @typedef {{ label: string, value: string, detail?: string|null }} ReviewRow
 * @typedef {{ titleKey: string, rows: ReviewRow[] }} ReviewSection
 * @typedef {{
 *   t: (key: string, vars?: Record<string, any>) => string,
 *   num: (value: number, digits?: number) => string,
 *   shortDay: (iso: string) => string,
 *   weightUnit: "kg"|"lb",
 * }} ReviewFormat
 */

const LB_PER_KG = 2.2046226218;
const MINUS = "−";
const SEP = " · ";

/**
 * The review's sections with only the lines that have data, empty sections left out —
 * mirrors Android ReviewRows.kt so both apps show the same Bilan.
 * @param {WeeklyReview} review
 * @param {ReviewFormat} f
 * @returns {ReviewSection[]}
 */
export function reviewSections(review, f) {
  const { t, num } = f;
  const lb = f.weightUnit === "lb";
  const unit = lb ? "lb" : "kg";
  /** @param {number} kg */
  const weight = (kg) => `${num(lb ? kg * LB_PER_KG : kg, 1)} ${unit}`;
  /** @param {number} kg */
  const weightDelta = (kg) => {
    const v = lb ? kg * LB_PER_KG : kg;
    const r = Math.abs(v) < 0.05 ? 0 : v;
    return `${r > 0 ? "+" : r < 0 ? MINUS : ""}${num(Math.abs(r), 1)} ${unit}`;
  };
  /** @param {number} v */
  const signedInt = (v) => (v > 0 ? `+${num(v, 0)}` : v < 0 ? `${MINUS}${num(-v, 0)}` : "0");
  /** @param {number} kcal */
  const kcal = (kcal) => t("review.kcal", { value: num(kcal, 0) });
  /** @param {string} s */
  const perDay = (s) => t("review.per_day", { value: s });
  /** @param {(string|null|undefined|false)[]} parts */
  const join = (parts, sep = SEP) => parts.filter(Boolean).join(sep) || null;
  /** @param {number} m */
  const clock = (m) => {
    const x = ((m % 1440) + 1440) % 1440;
    return `${String(Math.floor(x / 60)).padStart(2, "0")}:${String(x % 60).padStart(2, "0")}`;
  };
  /** @param {number} m */
  const hm = (m) => `${Math.floor(m / 60)} h ${String(m % 60).padStart(2, "0")}`;
  /** @param {number} s */
  const pace = (s) => {
    const sec = lb ? Math.floor(s * 1.609344) : s;
    return `${Math.floor(sec / 60)}:${String(sec % 60).padStart(2, "0")} ${lb ? "/mi" : "/km"}`;
  };
  /** @param {number} m */
  const distance = (m) => (lb ? `${num(m / 1609.344, 1)} mi` : `${num(m / 1000, 1)} km`);
  /** @param {string} key @param {number} count @param {Record<string, any>} [vars] */
  const plural = (key, count, vars = {}) => t(`${key}_${count === 1 ? "one" : "other"}`, { count, ...vars });

  const b = review.body ?? {};
  const fd = review.food ?? {};
  const a = review.activity ?? {};
  const w = a.workouts ?? {};
  const r = review.recovery ?? {};
  const g = review.goals ?? {};

  /** @type {ReviewRow[]} */
  const body = [];
  if (b.weightKg != null) {
    body.push({
      label: t("review.weight"),
      value: weight(b.weightKg),
      detail: join([
        b.previousWeightKg != null && t("review.vs_last_monday", { value: weightDelta(b.weightKg - b.previousWeightKg) }),
        b.fourWeeksWeightKg != null && t("review.in_four_weeks", { value: weightDelta(b.weightKg - b.fourWeeksWeightKg) }),
        b.weightDate && b.weightDate !== review.monday && t("review.weighed_on", { date: f.shortDay(b.weightDate) }),
      ]),
    });
    if (b.goalWeightKg != null) {
      body.push({
        label: t("review.goal_weight"),
        value: weight(b.goalWeightKg),
        detail: join([
          t("review.left_to_goal", { value: weight(Math.abs(b.weightKg - b.goalWeightKg)) }),
          b.targetWeeklyKg && t("review.chosen_pace", { value: weightDelta(b.targetWeeklyKg) }),
        ]),
      });
    }
  }
  if (b.bodyFatPct != null) {
    body.push({
      label: t("review.body_fat"),
      value: `${num(b.bodyFatPct, 1)} %`,
      detail: join([
        b.fatMassKg != null && weight(b.fatMassKg),
        b.fatMassKg != null && b.previousFatMassKg != null && t("review.vs_last_monday", { value: weightDelta(b.fatMassKg - b.previousFatMassKg) }),
      ]),
    });
  }
  if (b.leanMassKg != null) {
    body.push({
      label: t("review.lean_mass"),
      value: weight(b.leanMassKg),
      detail: join([
        b.previousLeanMassKg != null && t("review.vs_last_monday", { value: weightDelta(b.leanMassKg - b.previousLeanMassKg) }),
        t(b.leanMassMeasured ? "review.lean_measured" : "review.lean_derived"),
      ]),
    });
  }
  if (b.bodyWaterKg != null) body.push({ label: t("review.body_water"), value: weight(b.bodyWaterKg) });
  if (b.boneMassKg != null) body.push({ label: t("review.bone_mass"), value: weight(b.boneMassKg) });
  if (b.bmrAppKcal != null) {
    body.push({
      label: t("review.bmr"),
      value: kcal(b.bmrAppKcal),
      detail: join([t("review.bmr_app"), b.bmrScaleKcal != null && t("review.bmr_scale", { value: num(b.bmrScaleKcal, 0) })]),
    });
  } else if (b.bmrScaleKcal != null) {
    body.push({ label: t("review.bmr"), value: kcal(b.bmrScaleKcal), detail: t("review.bmr_scale_only") });
  }

  /** @type {ReviewRow[]} */
  const food = [];
  const daysLogged = fd.daysLogged ?? 0;
  const daysUntracked = fd.daysUntracked ?? 0;
  if (fd.avgKcal != null) {
    food.push({
      label: t("review.calories"),
      value: perDay(kcal(fd.avgKcal)),
      detail: join([
        fd.avgTargetKcal != null && t("review.target", { value: kcal(fd.avgTargetKcal) }),
        plural("review.days_in_target", fd.daysInTarget ?? 0, { total: daysLogged }),
      ]),
    });
  }
  if (daysLogged > 0 || daysUntracked > 0) {
    food.push({
      label: t("review.days_logged"),
      value: t("review.x_of_7", { count: daysLogged }),
      detail: daysUntracked > 0 ? plural("review.days_untracked", daysUntracked) : null,
    });
  }
  if (fd.proteinAvgG != null) {
    food.push({
      label: t("review.protein"),
      value: t("review.g_per_day", { value: fd.proteinAvgG }),
      detail: join([
        fd.proteinPerKg != null && t("review.g_per_kg", { value: num(fd.proteinPerKg, 1) }),
        fd.proteinTargetG != null && plural("review.protein_target", fd.proteinDaysHit ?? 0, { target: fd.proteinTargetG }),
      ]),
    });
  }
  if (fd.carbsAvgG != null) {
    food.push({ label: t("review.carbs"), value: t("review.g_per_day", { value: fd.carbsAvgG }), detail: fd.carbsTargetG != null ? t("review.target", { value: `${fd.carbsTargetG} g` }) : null });
  }
  if (fd.fatAvgG != null) {
    food.push({ label: t("review.fat"), value: t("review.g_per_day", { value: fd.fatAvgG }), detail: fd.fatTargetG != null ? t("review.target", { value: `${fd.fatTargetG} g` }) : null });
  }
  if (fd.fiberAvgG != null) food.push({ label: t("review.fiber"), value: perDay(`${num(fd.fiberAvgG, 1)} g`) });
  if (fd.highestDay) food.push({ label: t("review.highest_day"), value: kcal(fd.highestDay.kcal), detail: f.shortDay(fd.highestDay.date) });
  if (fd.lowestDay) food.push({ label: t("review.lowest_day"), value: kcal(fd.lowestDay.kcal), detail: f.shortDay(fd.lowestDay.date) });
  if (fd.energyBalanceKcal != null) {
    food.push({
      label: t("review.energy_balance"),
      value: t("review.kcal", { value: signedInt(fd.energyBalanceKcal) }),
      detail: join([
        fd.theoreticalChangeKg != null && t("review.theoretical_change", { value: weightDelta(fd.theoreticalChangeKg) }),
        b.weightKg != null && b.previousWeightKg != null && t("review.real_change", { value: weightDelta(b.weightKg - b.previousWeightKg) }),
      ]),
    });
  }
  if (fd.caffeineAvgMg != null) food.push({ label: t("review.caffeine"), value: perDay(`${fd.caffeineAvgMg} mg`) });
  if (fd.nicotineAvgCount != null) food.push({ label: t("review.nicotine"), value: perDay(num(fd.nicotineAvgCount, 1)) });

  /** @type {ReviewRow[]} */
  const activity = [];
  if (a.stepsAvg != null) {
    activity.push({
      label: t("review.steps"),
      value: perDay(num(a.stepsAvg, 0)),
      detail: join([
        a.stepsTotal != null && t("review.total", { value: num(a.stepsTotal, 0) }),
        a.previousStepsAvg != null && t("review.vs_previous_week", { value: signedInt(a.stepsAvg - a.previousStepsAvg) }),
        a.stepGoal != null && plural("review.days_over_goal", a.daysOverStepGoal ?? 0, { goal: num(a.stepGoal, 0) }),
      ]),
    });
  }
  if (a.activeAvgKcal != null) {
    activity.push({
      label: t("review.active"),
      value: perDay(kcal(a.activeAvgKcal)),
      detail: a.previousActiveAvgKcal != null ? t("review.vs_previous_week", { value: signedInt(a.activeAvgKcal - a.previousActiveAvgKcal) }) : null,
    });
  }
  if ((w.count ?? 0) > 0) {
    const best = w.bestRunPaceSecPerKm != null && w.avgRunPaceSecPerKm != null && w.bestRunPaceSecPerKm < w.avgRunPaceSecPerKm
      ? t("review.best_pace", { value: pace(w.bestRunPaceSecPerKm) })
      : null;
    activity.push({
      label: t("review.watch_workouts"),
      value: num(w.count, 0),
      detail: join([
        `${w.durationMin ?? 0} min`,
        (w.distanceM ?? 0) > 0 && distance(w.distanceM),
        (w.activeKcal ?? 0) > 0 && kcal(w.activeKcal),
        w.avgRunPaceSecPerKm != null && join([t("review.run_pace", { value: pace(w.avgRunPaceSecPerKm) }), best], " "),
        w.avgHeartRate != null && t("manual_active.watch_heart_rate_avg", { avg: w.avgHeartRate }),
      ]),
    });
  }
  if ((a.openGymCount ?? 0) > 0) {
    activity.push({ label: t("review.opengym"), value: num(a.openGymCount, 0), detail: (a.openGymKcal ?? 0) > 0 ? kcal(a.openGymKcal) : null });
  }

  /** @type {ReviewRow[]} */
  const recovery = [];
  if (r.sleepAvgMin != null) {
    recovery.push({
      label: t("review.sleep"),
      value: hm(r.sleepAvgMin),
      detail: join([
        r.previousSleepAvgMin != null && t("review.vs_previous_week", { value: `${signedInt(r.sleepAvgMin - r.previousSleepAvgMin)} min` }),
        r.bedtimeAvgMin != null && t("review.bedtime", { value: clock(r.bedtimeAvgMin) }),
        r.wakeAvgMin != null && t("review.wake", { value: clock(r.wakeAvgMin) }),
      ]),
    });
  }
  if (r.restingHrAvg != null) {
    recovery.push({
      label: t("review.resting_hr"),
      value: `${r.restingHrAvg} bpm`,
      detail: r.previousRestingHrAvg != null ? t("review.vs_previous_week", { value: signedInt(r.restingHrAvg - r.previousRestingHrAvg) }) : null,
    });
  }

  /** @type {ReviewRow[]} */
  const goals = [];
  if (g.caloriesAfter != null) {
    const changed = g.caloriesBefore != null && g.caloriesBefore !== g.caloriesAfter;
    goals.push({
      label: t("review.calorie_goal"),
      value: kcal(g.caloriesAfter),
      detail: join([changed ? t("review.goal_changed", { value: kcal(g.caloriesBefore) }) : t("review.goal_unchanged"), g.adjustmentReason], "\n"),
    });
  }
  if (g.proteinG != null || g.carbsG != null || g.fatG != null) {
    goals.push({ label: t("review.macro_goals"), value: t("review.macros_value", { p: g.proteinG ?? 0, c: g.carbsG ?? 0, f: g.fatG ?? 0 }) });
  }
  if (g.streakDays != null) goals.push({ label: t("review.streak"), value: plural("review.days", g.streakDays) });

  return [
    { titleKey: "review.section_body", rows: body },
    { titleKey: "review.section_food", rows: food },
    { titleKey: "review.section_activity", rows: activity },
    { titleKey: "review.section_recovery", rows: recovery },
    { titleKey: "review.section_goals", rows: goals },
  ].filter((s) => s.rows.length > 0);
}
