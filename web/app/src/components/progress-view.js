// @ts-check
import { weights, foodEntries, profile as profileStore, bodyFat, bodyComposition, water, nicotine, caffeine, prefs, goalJournal, untrackedDays } from "../lib/db.js";
import { dailyTargets, estimatedSkeletalMuscleMassKgFromBody } from "../lib/chompass-core/formulas.js";
import { journalAverage } from "../lib/chompass-core/macro-plan.js";
import { phaseAdherence } from "../lib/chompass-core/goal-phase-edit.js";
import { computeWeightForecast, suggestAdaptiveCalories } from "../lib/chompass-core/forecast.js";
import {
  computeWeightTrend,
  resolveProgressRangeId,
} from "../lib/chompass-core/weight-trend.js";
import { lineChartSvg, barChartSvg } from "../lib/charts.js";
import { openConfirm, openInput, openSplitDecimalWheelDialog } from "../lib/ui/dialog.js";
import { t, formatNumber } from "../lib/i18n/index.js";
import { energyQuantity, energyUnitFromPrefs, energyUnitLabel, formatEnergy } from "../lib/energy-format.js";
import {
  mergeOptionalGoals,
  nutrientDef,
  normalizeAveragesSelection,
  AVERAGES_CANDIDATES,
} from "../lib/home-nutrients.js";
import { escapeAttr, escapeHtml } from "../lib/ui/html.js";
import { shiftDate, todayIso } from "../lib/date.js";
import { addIcon, arrowDownward, arrowUpward, chevronRight, listAlt } from "../lib/icons.js";
import { trackerDailyAverage } from "../lib/chompass-core/tracker-averages.js";

const RANGES = [
  { id: "1W", labelKey: "progress.range_1w", days: 7 },
  { id: "1M", labelKey: "progress.range_1m", days: 30 },
  { id: "3M", labelKey: "progress.range_3m", days: 90 },
  { id: "6M", labelKey: "progress.range_6m", days: 180 },
  { id: "1Y", labelKey: "progress.range_1y", days: 365 },
  { id: "All", labelKey: "progress.range_all", days: 3650 },
];
const RANGE_IDS = RANGES.map((r) => r.id);

/** How far a weigh-in may sit from a composition row and still supply the TBW% denominator. */
const TBW_WEIGHT_JOIN_MS = 12 * 60 * 60 * 1000;

/**
 * TBW-PCT (display only): the newest composition row with body water, divided by
 * the nearest weigh-in within ±12 h. Null when no weigh-in is close enough — the
 * badge simply does not render. Mirrors Android totalBodyWaterPercent.
 * @param {Array<{date: string, totalBodyWaterKg?: number|null}>} compEntries
 * @param {Array<{date: string, weightKg: number}>} allWeights
 * @returns {number|null}
 */
function totalBodyWaterPercent(compEntries, allWeights) {
  for (const entry of compEntries.slice().reverse()) {
    const water = entry.totalBodyWaterKg;
    if (typeof water !== "number" || !Number.isFinite(water) || water <= 0) continue;
    const at = Date.parse(entry.date);
    let best = null;
    for (const w of allWeights) {
      const gap = Math.abs(Date.parse(w.date) - at);
      if (!best || gap < best.gap) best = { gap, weightKg: w.weightKg };
    }
    if (best && best.gap <= TBW_WEIGHT_JOIN_MS && best.weightKg > 0) {
      return (water / best.weightKg) * 100;
    }
  }
  return null;
}

const ICONS = {
  add: addIcon,
  down: arrowDownward,
  up: arrowUpward,
  listAlt: listAlt,
  chevron: chevronRight,
};

/**
 * Android MacroProgressRow: colored label + "63g / 75g" + 8dp progress bar.
 * Accent comes from the shared `.macro-row--<tubeCss>` classes (main.css)
 * via the `--tube-color` custom property, so every nutrient reuses the
 * Home-tube palette.
 */
function macroRow(label, current, goal, tubeCss, unit = "g") {
  const pct = goal > 0 ? Math.min(100, (current / goal) * 100) : 0;
  const cur = Math.round(current);
  const g = Math.round(goal);
  return `
    <div class="macro-progress macro-row--${tubeCss}">
      <div class="macro-progress__head">
        <span style="color:var(--tube-color)">${label}</span>
        <span>${cur}${unit} / ${g}${unit}</span>
      </div>
      <div class="macro-progress__track"><div class="macro-progress__fill" style="width:${Math.max(2, pct)}%;background:var(--tube-color)"></div></div>
    </div>`;
}

export class ProgressView extends HTMLElement {
  constructor() {
    super();
    /** @type {string | null} */
    this.rangeId = null;
    /** @type {"weight" | "body_fat"} */
    this.bodyMetric = "weight";
    this.showWeightHistory = false;
    this.showBodyFatHistory = false;
    this.showCompositionHistory = false;
    /** @type {HTMLElement | null} */
    this._tipEl = null;
    /** @type {AbortController | null} */
    this._chartTipsAC = null;
  }

  connectedCallback() {
    this.render();
  }

  async render() {
    const [allWeights, allEntries, allBf, allComp, prof, appPrefs, journal, untrackedRows, waterLogs, nicotineLogs, caffeineLogs] = await Promise.all([
      weights.all(),
      foodEntries.all(),
      bodyFat.all(),
      bodyComposition.all(),
      profileStore.load(),
      prefs.load(),
      goalJournal.all(),
      untrackedDays.all(),
      water.all(),
      nicotine.all(),
      caffeine.all(),
    ]);
    const untrackedSet = new Set(untrackedRows.map((r) => r.date));
    this.rangeId = resolveProgressRangeId(
      this.rangeId ?? appPrefs.progressRangeId,
      appPrefs.progressDefaultRangeId,
      RANGE_IDS,
    );
    const activeRange = RANGES.find((r) => r.id === this.rangeId) ?? RANGES[0];
    const startIso = shiftDate(todayIso(), -(activeRange.days - 1));
    const weightUnit = appPrefs.weightUnit === "lb" ? "lb" : "kg";
    const energyUnit = energyUnitFromPrefs(appPrefs);
    const toDisplay = (kg) => (weightUnit === "lb" ? kg * 2.20462 : kg);
    const fromDisplay = (v) => (weightUnit === "lb" ? v / 2.20462 : v);

    const filteredWeights = allWeights
      .filter((w) => w.date.slice(0, 10) >= startIso)
      .slice()
      .sort((a, b) => a.date.localeCompare(b.date));
    const weightPoints = filteredWeights.map((w) => ({
      label: shortDate(w.date),
      value: toDisplay(w.weightKg),
      id: w.id,
      raw: w,
      day: w.date.slice(0, 10),
    }));

    const trendKg = computeWeightTrend(
      filteredWeights.map((w) => ({ date: w.date, weightKg: w.weightKg })),
    );
    const trendPoints = trendKg.map((p) => ({
      label: shortDate(`${p.date}T12:00:00.000Z`),
      value: toDisplay(p.valueKg),
      day: p.date,
    }));
    const hasTrend = trendPoints.length > 0;

    const bfPoints = allBf
      .filter((w) => w.date.slice(0, 10) >= startIso)
      .slice()
      .sort((a, b) => a.date.localeCompare(b.date))
      .map((w) => ({
        label: shortDate(w.date),
        value: w.bodyFatPercent > 1 ? w.bodyFatPercent : w.bodyFatPercent * 100,
        id: w.id,
        raw: w,
        day: w.date.slice(0, 10),
      }));

    const totalsByDate = new Map();
    for (const e of allEntries) {
      if (e.date < startIso) continue;
      if (untrackedSet.has(e.date)) continue;
      const acc = totalsByDate.get(e.date) ?? {
        calories: 0,
        proteinG: 0,
        carbsG: 0,
        fatG: 0,
      };
      acc.calories += e.calories;
      acc.proteinG += e.proteinG;
      acc.carbsG += e.carbsG;
      acc.fatG += e.fatG;
      // #75: every averages-candidate nutrient sums too, so the card can
      // follow the Customize Progress selection (null micros count as zero).
      for (const n of AVERAGES_CANDIDATES) {
        acc[n.key] = (acc[n.key] ?? 0) + (e[n.key] ?? 0);
      }
      totalsByDate.set(e.date, acc);
    }
    // Match Android: one bar per logged non-zero day (no calendar zero-padding).
    const today = todayIso();
    const trackerAverage = (logs) => trackerDailyAverage(logs, startIso, today, untrackedSet);
    const trackerRows = [];
    const hiddenTrackers = new Set(appPrefs.progressHiddenTrackedItems ?? []);
    if (appPrefs.showWater === true || waterLogs.length) {
      if (!hiddenTrackers.has("water")) {
        trackerRows.push({
          label: t("diary.water"),
          unit: "ml",
          ...trackerAverage(waterLogs.map((log) => ({ date: log.date, amount: log.amountMl }))),
        });
      }
    }
    if (appPrefs.showNicotine === true || nicotineLogs.length) {
      if (!hiddenTrackers.has("nicotine")) {
        trackerRows.push({
          label: t("diary.nicotine"),
          unit: "",
          ...trackerAverage(nicotineLogs.map((log) => ({ date: log.date, amount: log.count ?? 1 }))),
        });
      }
    }
    if (appPrefs.showCaffeine === true || caffeineLogs.length) {
      if (!hiddenTrackers.has("caffeine")) {
        trackerRows.push({
          label: t("diary.caffeine"),
          unit: "mg",
          ...trackerAverage([
            ...caffeineLogs.map((log) => ({ date: log.date, amount: log.mg })),
            ...allEntries.map((entry) => ({ date: entry.date, amount: entry.caffeineMg })),
          ]),
        });
      }
    }
    const calorieEntries = [...totalsByDate.entries()]
      .filter(([, t]) => t.calories !== 0)
      .sort(([a], [b]) => a.localeCompare(b));
    const calorieBars = calorieEntries.map(([d, t]) => ({ label: shortDate(d), value: t.calories }));
    const completeCalorieEntries = calorieEntries.filter(([d]) => d < today);
    // Macro day types (#60): goal lines switch from "current target" to the
    // journaled range average (MACRO-CYCLE-D, gaps skipped); falls back to the
    // live base targets when nothing is journaled (plan off = today's behavior).
    const baseTargets = prof ? dailyTargets(prof) : null;
    const rangeAverage = baseTargets
      ? journalAverage(journal, startIso, today) ?? baseTargets
      : null;
    const targets = rangeAverage;
    const goalWeight = prof?.goalWeightKg != null ? toDisplay(prof.goalWeightKg) : null;

    const currentW = weightPoints.length ? weightPoints[weightPoints.length - 1].value : null;
    const firstW = weightPoints.length ? weightPoints[0].value : null;
    const avgW =
      weightPoints.length > 0 ? weightPoints.reduce((s, p) => s + p.value, 0) / weightPoints.length : null;
    const netChange = currentW != null && firstW != null ? currentW - firstW : null;

    const forecast = prof ? computeWeightForecast({ weights: allWeights, foods: allEntries, profile: prof, untrackedDates: [...untrackedSet] }) : null;
    const adaptive =
      prof && appPrefs.adaptiveGoals
        ? suggestAdaptiveCalories({ profile: prof, weights: allWeights, foods: allEntries, untrackedDates: [...untrackedSet] })
        : null;

    const completeMacroDays = [...totalsByDate.entries()]
      .filter(([d]) => d < today)
      .map(([, t]) => t);
    // Goal phases (Progress v2): per-phase adherence lines (avg Δ/day · net
    // over the window), mirroring Android's PhaseAdherenceRow. A day counts
    // when it is inside the phase window with logged intake and a journaled
    // goal; untracked days and today are excluded (same rollup as Android).
    const goalPhases = prof?.goalPhases ?? [];
    const signedEnergy = (v) =>
      `${v > 0 ? "+" : ""}${formatNumber(energyQuantity(v, energyUnit), { maximumFractionDigits: 0 })} ${energyUnitLabel(energyUnit)}`;
    const phaseRows = goalPhases.map((phase) => {
      const r = phaseAdherence(
        phase,
        totalsByDate,
        journal,
        prof?.macroPlan ?? null,
        baseTargets,
        untrackedSet,
        today,
        startIso,
        today,
      );
      const detail =
        r.avgDelta == null
          ? t("goal_phases.overlap_days", { count: String(r.overlapDays) })
          : `${t("goal_phases.adherence_format", { delta: signedEnergy(r.avgDelta), net: signedEnergy(r.netKcal ?? 0) })} · ${t("goal_phases.overlap_days", { count: String(r.overlapDays) })}`;
      return { phase, detail };
    });
    const nutrientGoals = mergeOptionalGoals(appPrefs.optionalNutrientGoals);
    // #75: which non-macro nutrients the averages card shows (canonical order).
    const averagesSelection = normalizeAveragesSelection(
      appPrefs.progressNutrientAveragesSelection,
    );
    const macroAvg = (key) =>
      completeMacroDays.length
        ? completeMacroDays.reduce((s, d) => s + d[key], 0) / completeMacroDays.length
        : 0;


    // Chart + history only when logged BF entries exist (Android never draws an
    // empty BF plot). Profile body-fat alone is not enough to show this card.
    const hasBodyFatLogs = allBf.length > 0;
    if (!hasBodyFatLogs) this.showBodyFatHistory = false;

    const profileBfPct =
      prof?.bodyFatPercentage != null
        ? prof.bodyFatPercentage > 1
          ? prof.bodyFatPercentage
          : prof.bodyFatPercentage * 100
        : null;
    const currentBf = bfPoints.length
      ? bfPoints[bfPoints.length - 1].value
      : profileBfPct;
    const firstBf = bfPoints.length ? bfPoints[0].value : null;
    const avgBf =
      bfPoints.length > 0 ? bfPoints.reduce((s, p) => s + p.value, 0) / bfPoints.length : null;
    const netBf = currentBf != null && firstBf != null ? currentBf - firstBf : null;

    const goalBf =
      prof?.goalBodyFatPercentage != null
        ? prof.goalBodyFatPercentage > 1
          ? prof.goalBodyFatPercentage
          : prof.goalBodyFatPercentage * 100
        : null;
    const avgCalories = completeCalorieEntries.length
      ? Math.round(
          completeCalorieEntries.reduce((s, [, t]) => s + t.calories, 0) /
            completeCalorieEntries.length,
        )
      : null;

    const adherenceTarget = targets?.calories ?? null;
    const adherenceDeltas = adherenceTarget != null ? completeCalorieEntries.map(([, d]) => d.calories - adherenceTarget) : [];
    const adherence = adherenceDeltas.length
      ? {
          pct: Math.floor((adherenceDeltas.filter((d) => Math.abs(d) <= 100).length * 100) / adherenceDeltas.length),
          under: adherenceDeltas.filter((d) => d < -100).length,
          over: adherenceDeltas.filter((d) => d > 100).length,
        }
      : null;

    // Scale composition (bone / water / muscle / lean / visceral): one block per
    // metric with readings in range, plus the derived TBW% badge. Renders nothing
    // at all when the user has no scale-composition data — no empty cards.
    const COMPOSITION_METRICS = [
      { key: "boneMassKg", labelKey: "progress.scale_bone_mass" },
      { key: "totalBodyWaterKg", labelKey: "progress.scale_water" },
      { key: "muscleMassKg", labelKey: "progress.scale_muscle" },
      { key: "leanMassKg", labelKey: "progress.scale_lean" },
      { key: "visceralFatRating", labelKey: "progress.scale_visceral", isMass: false },
    ];
    const filteredComp = allComp
      .filter((c) => c.date.slice(0, 10) >= startIso)
      .slice()
      .sort((a, b) => a.date.localeCompare(b.date));
    const compBlocks = COMPOSITION_METRICS.map((metric) => {
      const points = filteredComp
        .filter((c) => typeof c[metric.key] === "number" && Number.isFinite(c[metric.key]))
        .map((c) => ({ label: shortDate(c.date), value: c[metric.key], day: c.date.slice(0, 10) }));
      return { metric, points };
    }).filter(({ points }) => points.length > 0);
    // Health Connect has no muscle-mass record type, so a scale that measures muscle
    // cannot sync it. Fall back to the Lee estimate from the profile only when the
    // scale never delivered a real reading.
    const hasMuscleReading = allComp.some(
      (c) => typeof c.muscleMassKg === "number" && Number.isFinite(c.muscleMassKg),
    );
    const estimatedMuscleKg =
      !hasMuscleReading && prof
        ? estimatedSkeletalMuscleMassKgFromBody({
            weightKg: prof.weightKg,
            heightCm: prof.heightCm,
            age: prof.age,
            sex: prof.sex,
          })
        : null;
    // Muscle as a share of body weight, the way a scale's "muscle %" is reported.
    // Hidden outside 10-70 % — the import boundary uses the same ceiling, so an
    // impossible fraction means a bad weight/estimate rather than an odd user.
    const estimatedMusclePct =
      estimatedMuscleKg != null && prof?.weightKg > 0
        ? Math.round((estimatedMuscleKg / prof.weightKg) * 100)
        : null;
    const estimatedMusclePctShown =
      estimatedMusclePct != null && estimatedMusclePct >= 10 && estimatedMusclePct <= 70
        ? estimatedMusclePct
        : null;
    if (compBlocks.length === 0) this.showCompositionHistory = false;
    const compositionSection = compBlocks.length === 0
      ? ""
      : `
      <div class="card card--glass">
        <div class="progress-head">
          <h2 class="progress-title">${t("progress.scale_metrics")}</h2>
        </div>
        <p class="legend-hint">${t("progress.scale_metrics_note")}</p>
        ${compBlocks
          .map(({ metric, points }) => {
            const unit = metric.isMass ? weightUnit : "";
            const latest = points[points.length - 1].value;
            const net = latest - points[0].value;
            const shown = metric.isMass ? toDisplay(latest) : latest;
            const shownNet = metric.isMass ? toDisplay(net) : net;
            // TBW-PCT: derived display value, joined to the nearest weigh-in ±12 h.
            const tbw = metric.key === "totalBodyWaterKg" ? totalBodyWaterPercent(filteredComp, allWeights) : null;
            return `
            <div class="progress-head progress-head--sub">
              <h3 class="progress-title">${t(metric.labelKey)}</h3>
              <button type="button" class="progress-log-btn" data-log-comp="${metric.key}">${ICONS.add}${t(metric.labelKey)}</button>
            </div>
            ${tbw != null ? `<p class="legend-hint">${t("progress.scale_tbw_percent", { pct: tbw.toFixed(1) })}</p>` : ""}
            <div class="stat-badges">
              <div class="stat-badge"><span class="stat-badge__label">${t("progress.stat_current")}</span><strong>${fmt(shown)} ${unit}</strong></div>
              <div class="stat-badge"><span class="stat-badge__label">${t("progress.stat_net_change")}</span><strong>${fmt(shownNet, true)} ${unit}</strong></div>
            </div>
            ${lineChartSvg(points, {
              color: "var(--primary)",
              unit,
              rangeLabel: yearSpanLabel(points),
            })}`;
          })
          .join("")}
        ${
          estimatedMuscleKg != null
            ? `
        <div class="progress-head progress-head--sub">
          <h3 class="progress-title">${t("progress.scale_muscle_estimated")}</h3>
        </div>
        <p class="legend-hint">${t("progress.scale_muscle_estimated_note")}</p>
        <div class="stat-badges">
          <div class="stat-badge"><span class="stat-badge__label">${t("progress.stat_current")}</span><strong>${fmt(toDisplay(estimatedMuscleKg))} ${weightUnit}${estimatedMusclePctShown != null ? ` · ${estimatedMusclePctShown}%` : ""}</strong></div>
        </div>`
            : ""
        }
        <button type="button" class="history-link" data-toggle-comph>
          <span class="history-link__icon">${ICONS.listAlt}</span>
          <span class="history-link__text">
            <strong>${t("progress.scale_metrics_history")}</strong>
            <span>${t("progress.history_count_format", { count: filteredComp.length })}</span>
          </span>
          <span class="history-link__chevron">${ICONS.chevron}</span>
        </button>
        ${
          this.showCompositionHistory
            ? `<div class="history-list">
                ${filteredComp
                  .slice()
                  .reverse()
                  .map((c) => {
                    const parts = COMPOSITION_METRICS.flatMap((m) => {
                      const v = c[m.key];
                      if (typeof v !== "number") return [];
                      const shown = m.isMass ? toDisplay(v) : v;
                      return [`${t(m.labelKey)} ${fmt(shown)}${m.isMass ? ` ${weightUnit}` : ""}`];
                    });
                    return `
                  <div class="history-item">
                    <span>${shortDate(c.date)} · ${parts.join(" · ")}</span>
                    <button type="button" data-del-comp="${c.id}">${t("action.delete")}</button>
                  </div>`;
                  })
                  .join("")}
              </div>`
            : ""
        }
      </div>`;

    // Mockup « Corps »: the change reads good when it moves toward the goal
    // (or down, with no goal), warning otherwise.
    const weightChangeGood =
      netChange == null || currentW == null
        ? true
        : goalWeight != null
          ? Math.abs(currentW - goalWeight) <= Math.abs(currentW - netChange - goalWeight)
          : netChange <= 0;

    const weightSection = `
      <div class="progress-head">
        <h2 class="progress-title">${t("progress.weight")}</h2>
        <button type="button" class="progress-log-btn" data-log-weight>${ICONS.add}${t("progress.log_weight")}</button>
      </div>
      ${
        weightPoints.length === 0
          ? `<p class="progress-empty">${t("progress.log_first_weight")}</p>`
          : `
      <div class="stat-badges">
        <div class="stat-badge"><span class="stat-badge__label">${t("progress.stat_current")}</span><strong>${fmt(currentW)} ${weightUnit}</strong>${
          netChange != null && netChange !== 0
            ? `<span class="stat-badge__delta stat-badge__delta--${weightChangeGood ? "good" : "warn"}" aria-label="${escapeAttr(`${t("progress.stat_net_change")} ${fmt(netChange, true)} ${weightUnit}`)}">${netChange < 0 ? ICONS.down : ICONS.up}${fmt(Math.abs(netChange))} ${weightUnit}</span>`
            : ""
        }</div>
        <div class="stat-badge"><span class="stat-badge__label">${t("progress.stat_goal")}</span><strong>${goalWeight != null ? `${fmt(goalWeight)} ${weightUnit}` : "—"}</strong></div>
        <div class="stat-badge"><span class="stat-badge__label">${t("progress.stat_average")}</span><strong>${fmt(avgW)} ${weightUnit}</strong></div>
      </div>
      <div class="chart-legend">
        <span class="legend-swatch"><span class="swatch-dot"></span>${t("progress.weight_raw_legend")}</span>
        ${hasTrend ? `<span class="legend-swatch"><span class="swatch-line"></span>${t("progress.weight_trend_legend")}</span>` : ""}
      </div>
      ${!hasTrend ? `<p class="legend-hint">${t("progress.weight_trend_need_more")}</p>` : ""}
      ${lineChartSvg(
        weightPoints.map(({ label, value, day }) => ({ label, value, day })),
        {
          color: "var(--primary)",
          unit: weightUnit,
          goal: goalWeight,
          showGoalLine: appPrefs.progressShowGoalRule !== false,
          trend: hasTrend ? trendPoints.map(({ label, value, day }) => ({ label, value, day })) : null,
          rangeLabel: yearSpanLabel(weightPoints),
          grid: true,
        }
      )}
      ${
        this.showWeightHistory
          ? `<div class="history-list">
              ${allWeights
                .slice()
                .sort((a, b) => b.date.localeCompare(a.date))
                .map(
                  (w) => `
                <div class="history-item">
                  <span>${shortDate(w.date)} · <strong>${fmt(toDisplay(w.weightKg))} ${weightUnit}</strong></span>
                  <button type="button" data-del-weight="${w.id}" aria-label="Delete weight">Delete</button>
                </div>`
                )
                .join("")}
            </div>`
          : ""
      }`
      }
    `;

    const bodyFatSection = hasBodyFatLogs
      ? `
      <div class="progress-head">
        <h2 class="progress-title">${t("progress.metric_body_fat")}</h2>
        <button type="button" class="progress-log-btn" data-log-bf>${ICONS.add}${t("progress.log_body_fat")}</button>
      </div>
      ${
        bfPoints.length === 0
          ? `<p class="progress-empty">${t("progress.log_first_body_fat")}</p>`
          : `
      <div class="stat-badges">
        <div class="stat-badge"><span class="stat-badge__label">${t("progress.stat_current")}</span><strong>${fmt(currentBf)}%</strong></div>
        <div class="stat-badge"><span class="stat-badge__label">${t("progress.stat_goal")}</span><strong>${goalBf != null ? `${fmt(goalBf)}%` : "—"}</strong></div>
        <div class="stat-badge"><span class="stat-badge__label">${t("progress.stat_net_change")}</span><strong>${fmt(netBf, true)}%</strong></div>
        <div class="stat-badge"><span class="stat-badge__label">${t("progress.stat_average")}</span><strong>${fmt(avgBf)}%</strong></div>
      </div>
      ${lineChartSvg(
        bfPoints.map(({ label, value }) => ({ label, value })),
        { color: "var(--macro-fat)", unit: "%", rangeLabel: yearSpanLabel(bfPoints) }
      )}
      ${
        this.showBodyFatHistory
          ? `<div class="history-list">
              ${allBf
                .slice()
                .sort((a, b) => b.date.localeCompare(a.date))
                .map((w) => {
                  const pct = w.bodyFatPercent > 1 ? w.bodyFatPercent : w.bodyFatPercent * 100;
                  return `
                <div class="history-item">
                  <span>${shortDate(w.date)} · <strong>${pct.toFixed(1)}%</strong></span>
                  <button type="button" data-del-bf="${w.id}" aria-label="Delete body fat">Delete</button>
                </div>`;
                })
                .join("")}
            </div>`
          : ""
      }`
      }
    `
      : `
      <div class="btn-row">
        <button type="button" class="btn btn--ghost" data-log-bf>${t("progress.log_body_fat")}</button>
      </div>`;

    this.innerHTML = `
      <h1 class="screen-title">${t("progress.title")}</h1>
      <div class="seg range-seg" role="group" aria-label="${t("progress.title")}">
        ${RANGES.map(
          (r) =>
            `<button type="button" class="${r.id === this.rangeId ? "is-active" : ""}" data-range="${r.id}" aria-pressed="${r.id === this.rangeId}">${t(r.labelKey)}</button>`
        ).join("")}
      </div>
      <div class="chart-tip" hidden data-chart-tip></div>

      ${
        hasBodyFatLogs
          ? `<div class="metric-toggle seg" role="group" aria-label="${t("progress.body_fat")}">
        <button type="button" class="metric-toggle__segment${this.bodyMetric === "weight" ? " is-active" : ""}" data-metric="weight" aria-pressed="${this.bodyMetric === "weight"}">${t("progress.weight")}</button>
        <button type="button" class="metric-toggle__segment${this.bodyMetric === "body_fat" ? " is-active" : ""}" data-metric="body_fat" aria-pressed="${this.bodyMetric === "body_fat"}">${t("progress.metric_body_fat")}</button>
      </div>`
          : ""
      }

      <div class="card card--glass">
        ${this.bodyMetric === "body_fat" ? bodyFatSection : weightSection}
      </div>

      ${compositionSection}

      ${allWeights.length ? `
      <button type="button" class="history-link" data-toggle-wh>
        <span class="history-link__icon">${ICONS.listAlt}</span>
        <span class="history-link__text">
          <strong>${t("progress.weight_history")}</strong>
          <span>${t("progress.history_count_format", { count: allWeights.length })}</span>
        </span>
        <span class="history-link__chevron">${ICONS.chevron}</span>
      </button>` : ""}

      ${hasBodyFatLogs && allBf.length ? `
      <button type="button" class="history-link" data-toggle-bfh>
        <span class="history-link__icon">${ICONS.listAlt}</span>
        <span class="history-link__text">
          <strong>${t("progress.body_fat_history")}</strong>
          <span>${t("progress.history_count_format", { count: allBf.length })}</span>
        </span>
        <span class="history-link__chevron">${ICONS.chevron}</span>
      </button>` : ""}

      <div class="card card--glass">
        <div class="progress-head">
          <h2 class="progress-title">${t("diary.calories")}</h2>
          ${avgCalories != null ? `<span class="progress-avg">${t("progress.avg_format", { avg: formatNumber(energyQuantity(avgCalories, energyUnit)), unit: energyUnitLabel(energyUnit) })}</span>` : ""}
        </div>
        ${
          calorieBars.length === 0
            ? `<p class="progress-empty">${t("progress.no_food")}</p>`
            : `${barChartSvg(calorieBars, { target: targets?.calories ?? null, energyUnit })}
              ${
                targets?.calories != null
                  ? `<div class="chart-legend chart-legend--below">
                <span class="legend-swatch"><span class="swatch-line swatch-line--goal"></span>${t("progress.stat_goal")}</span>
              </div>`
                  : ""
              }`
        }
      </div>

      ${
        adherence
          ? `<div class="card card--glass progress-adherence">
        <div class="progress-head">
          <h2 class="progress-title">${t("progress.adherence_title")}</h2>
          <span class="progress-adherence__pct">${formatNumber(adherence.pct)} %</span>
        </div>
        <div class="progress-adherence__bar" role="presentation"><i style="--pct: ${adherence.pct}%"></i></div>
        <p class="progress-subtitle">${t("progress.adherence_band", { p1: String(adherence.pct), p2: String(adherence.under), p3: String(adherence.over) })}</p>
      </div>`
          : ""
      }

      ${
        phaseRows.length
          ? `<div class="card card--glass">
        <h2 class="progress-title progress-title--card">${t("goal_phases.title")}</h2>
        ${phaseRows
          .map(
            ({ phase, detail }) => `
          <div class="day-type-row">
            <div class="day-type-row__text">
              <strong>${escapeHtml(phase.name)}</strong>
              <span class="day-type-row__sub">${escapeHtml(detail)}</span>
            </div>
          </div>`,
          )
          .join("")}
      </div>`
          : ""
      }

      ${
        targets
          ? `<div class="card card--glass">
        <h2 class="progress-title progress-title--card">${t("progress.macro_averages")}</h2>
        ${macroRow(t("onboarding.plan.protein"), macroAvg("proteinG"), targets.proteinG, "protein")}
        ${macroRow(t("onboarding.plan.carbs"), macroAvg("carbsG"), targets.carbsG, "carbs")}
        ${macroRow(t("onboarding.plan.fat"), macroAvg("fatG"), targets.fatG, "fat")}
      </div>`
          : ""
      }
      ${
        targets && appPrefs.progressNutrientAverages && averagesSelection.length
          ? `<div class="card card--glass">
        <h2 class="progress-title progress-title--card">${t("progress.nutrient_averages")}</h2>
        ${averagesSelection
          .map((key) => {
            const n = /** @type {NonNullable<ReturnType<typeof nutrientDef>>} */ (nutrientDef(key));
            return macroRow(n.label, macroAvg(key), nutrientGoals[key], n.tubeCss, n.unit);
          })
          .join("")}
      </div>`
          : ""
      }
      ${
        trackerRows.length
          ? `<div class="card card--glass">
        <h2 class="progress-title">${t("progress.trackers_title")}</h2>
        <p class="progress-subtitle">${t("progress.trackers_subtitle")}</p>
        <div class="stat-badges">
          ${trackerRows
            .map(
              (row) => `<div class="stat-badge"><strong>${
                row.loggedDays ? `${formatNumber(row.average, { maximumFractionDigits: 0 })} ${row.unit}`.trim() : "—"
              }</strong>${row.label}</div>`,
            )
            .join("")}
        </div>
      </div>`
          : ""
      }



      ${
        forecast
          ? `<div class="card card--glass">
              <h2 class="progress-title progress-title--card">Weight forecast</h2>
              <p class="forecast-line num">
                Predicted ${forecast.predictedWeeklyChangeKg >= 0 ? "+" : ""}${forecast.predictedWeeklyChangeKg.toFixed(2)} kg/wk
                ${forecast.observedWeeklyChangeKg != null ? ` · observed ${forecast.observedWeeklyChangeKg >= 0 ? "+" : ""}${forecast.observedWeeklyChangeKg.toFixed(2)} kg/wk` : ""}
              </p>
              <p class="forecast-meta num">
                30d ≈ ${toDisplay(forecast.predictedWeight30dKg).toFixed(1)} ${weightUnit}
                ${forecast.daysToGoal != null ? ` · ~${forecast.daysToGoal} days to goal` : ""}
                ${forecast.trendsDisagree ? " · trends disagree" : ""}
              </p>
              ${
                adaptive
                  ? `<p class="forecast-advice">${escapeHtml(adaptive.message)}</p>
                     ${
                       adaptive.changed && adaptive.updatedCalories != null
                         ? `<button type="button" class="btn btn--primary forecast-apply" data-apply-adapt="${adaptive.updatedCalories}">Apply ${formatEnergy(adaptive.updatedCalories, energyUnit)}</button>`
                         : ""
                     }`
                  : ""
              }
            </div>`
          : ""
      }

      <a class="settings-link" href="#/measurements">Body measurements <span>Tape / Navy / RFM</span></a>
    `;

    this.querySelectorAll("[data-range]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        this.rangeId = btn.getAttribute("data-range") || "1W";
        await prefs.save({ progressRangeId: this.rangeId });
        this.render();
      });
    });
    this.querySelectorAll("[data-metric]").forEach((btn) => {
      btn.addEventListener("click", () => {
        this.bodyMetric = btn.getAttribute("data-metric") === "body_fat" ? "body_fat" : "weight";
        this.render();
      });
    });
    this.bindChartTips();
    this.querySelector("[data-log-weight]")?.addEventListener("click", async () => {
      // Design v3 (mockup « Enregistrer le poids »): whole + tenth wheels,
      // the ranges of Android's AddWeightDialog (30–250 kg, 60–500 lb).
      const lb = weightUnit === "lb";
      const v = await openSplitDecimalWheelDialog({
        title: t("progress.log_weight"),
        label: t("progress.weight"),
        decimalLabel: `${t("progress.weight")} · ${formatNumber(0.1)} ${weightUnit}`,
        value: currentW != null ? currentW : lb ? 160 : 70,
        min: lb ? 60 : 30,
        max: lb ? 500 : 250,
        unit: weightUnit,
        cancelLabel: t("action.cancel"),
        confirmLabel: t("action.save"),
      });
      if (v == null || !(v > 0)) return;
      await weights.put({ id: crypto.randomUUID(), date: new Date().toISOString(), weightKg: fromDisplay(v) });
      this.render();
    });
    this.querySelector("[data-log-bf]")?.addEventListener("click", async () => {
      const raw = await openInput({
        title: t("progress.log_body_fat"),
        label: t("progress.body_fat"),
        value: "",
        unit: "%",
        inputMode: "decimal",
        type: "number",
        confirmLabel: "Save",
      });
      if (raw == null) return;
      const v = Number(raw);
      if (!(v > 0) || v > 100) return;
      await bodyFat.put({
        id: crypto.randomUUID(),
        date: new Date().toISOString(),
        bodyFatPercent: v / 100,
      });
      this.render();
    });
    this.querySelectorAll("[data-log-comp]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        const key = btn.getAttribute("data-log-comp") || "";
        const metric = COMPOSITION_METRICS.find((m) => m.key === key);
        if (!metric) return;
        const raw = await openInput({
          title: t(metric.labelKey),
          label: t(metric.labelKey),
          value: "",
          unit: metric.isMass ? weightUnit : "",
          inputMode: "decimal",
          type: "number",
          confirmLabel: t("action.save"),
        });
        if (raw == null) return;
        const v = Number(raw);
        if (!(v > 0)) return;
        const valueKg = metric.isMass ? fromDisplay(v) : v;
        // Per-day upsert, mirroring BodyCompositionRepository.upsert: a second
        // metric logged the same day lands on that day's single row.
        const dayKey = new Date().toISOString().slice(0, 10);
        const existing = (await bodyComposition.all()).find((c) => c.date.slice(0, 10) === dayKey);
        await bodyComposition.put({
          ...(existing ?? { id: crypto.randomUUID(), date: new Date().toISOString() }),
          [metric.key]: valueKg,
        });
        this.render();
      });
    });
    this.querySelector("[data-toggle-comph]")?.addEventListener("click", () => {
      this.showCompositionHistory = !this.showCompositionHistory;
      this.render();
    });
    this.querySelectorAll("[data-del-comp]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        const ok = await openConfirm({
          title: t("progress.delete_scale_title"),
          message: t("progress.delete_scale_confirm"),
          confirmLabel: t("action.delete"),
          danger: true,
        });
        if (!ok) return;
        await bodyComposition.delete(btn.getAttribute("data-del-comp"));
        this.render();
      });
    });
    this.querySelector("[data-toggle-wh]")?.addEventListener("click", () => {
      this.showWeightHistory = !this.showWeightHistory;
      this.render();
    });
    this.querySelector("[data-toggle-bfh]")?.addEventListener("click", () => {
      this.showBodyFatHistory = !this.showBodyFatHistory;
      this.render();
    });
    this.querySelectorAll("[data-del-weight]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        const ok = await openConfirm({
          title: t("progress.delete_weight_title"),
          message: t("progress.delete_weight_confirm"),
          confirmLabel: t("action.delete"),
          danger: true,
        });
        if (!ok) return;
        await weights.delete(btn.getAttribute("data-del-weight"));
        this.render();
      });
    });
    this.querySelectorAll("[data-del-bf]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        const ok = await openConfirm({
          title: t("progress.delete_bf_title"),
          message: t("progress.delete_bf_confirm"),
          confirmLabel: t("action.delete"),
          danger: true,
        });
        if (!ok) return;
        await bodyFat.delete(btn.getAttribute("data-del-bf"));
        this.render();
      });
    });
    this.querySelector("[data-apply-adapt]")?.addEventListener("click", async () => {
      if (!prof) return;
      const kcal = Number(this.querySelector("[data-apply-adapt]")?.getAttribute("data-apply-adapt"));
      await profileStore.save({ ...prof, customCalories: kcal });
      this.render();
    });
  }

  bindChartTips() {
    const tip = /** @type {HTMLElement | null} */ (this.querySelector("[data-chart-tip]"));
    if (!tip) return;
    this.querySelectorAll(".chart-hit").forEach((el) => {
      const show = (ev) => {
        const text = el.getAttribute("data-tip");
        if (!text) return;
        tip.hidden = false;
        tip.textContent = text;
        const pev = /** @type {PointerEvent} */ (ev);
        tip.style.left = `${Math.min(window.innerWidth - 160, Math.max(8, pev.clientX - 40))}px`;
        tip.style.top = `${Math.max(8, pev.clientY - 44)}px`;
      };
      el.addEventListener("pointerdown", show);
      el.addEventListener("click", show);
    });
    // Re-render would stack host-level listeners: abort the previous
    // render's controller before adding a fresh one.
    this._chartTipsAC?.abort();
    const ac = new AbortController();
    this._chartTipsAC = ac;
    this.addEventListener(
      "pointerdown",
      (ev) => {
        if (!(/** @type {Element} */ (ev.target).closest(".chart-hit"))) tip.hidden = true;
      },
      { capture: true, signal: ac.signal }
    );
  }

  disconnectedCallback() {
    this._chartTipsAC?.abort();
  }
}

function shortDate(iso) {
  const d = iso.includes("T") ? new Date(iso) : new Date(`${iso}T00:00:00`);
  return d.toLocaleDateString(undefined, { month: "short", day: "numeric" });
}

/**
 * Year-inclusive range label when the plotted span crosses calendar years
 * (e.g. the All range with 2y of history); otherwise undefined so charts keep
 * their compact "Aug 6 → Aug 6" style.
 * @param {{label: string, day?: string}[]} points
 */
function yearSpanLabel(points) {
  const day = (p) => p.day ?? p.label;
  if (points.length < 2) return undefined;
  const first = day(points[0]);
  const last = day(points[points.length - 1]);
  if (first.slice(0, 4) === last.slice(0, 4)) return undefined;
  const fmt = (iso) => {
    const d = iso.includes("T") ? new Date(iso) : new Date(`${iso}T00:00:00`);
    return d.toLocaleDateString(undefined, { year: "numeric", month: "short", day: "numeric" });
  };
  return `${fmt(first)} → ${fmt(last)}`;
}

function fmt(n, signed = false) {
  if (n == null || Number.isNaN(n)) return "—";
  const s = Math.abs(n - Math.round(n)) < 0.05 ? String(Math.round(n)) : n.toFixed(1);
  if (signed && n > 0) return `+${s}`;
  return s;
}

customElements.define("progress-view", ProgressView);
