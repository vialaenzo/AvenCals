// @ts-check
// AvenCals: the watch workouts the phone sent (sync 1.7), drawn as in the mockup — the
// « Mesuré par la montre » group of the « Dépense active » sheet, the detail of one
// workout, the « Pas » row of « Suivis » with its workouts nested under it, and the
// « Pas » sheet. Mirrors Android WatchWorkoutViews.kt, HomeMockupSections.kt and
// StepsDetailSheet.kt. Display only: a workout's kcal and steps are a share of the day's
// measured totals, never added to them.
import { t, tp, formatNumber } from "../lib/i18n/index.js";
import { energyQuantity, formatEnergy } from "../lib/energy-format.js";
import { escapeHtml, escapeAttr } from "../lib/ui/html.js";
import { openInfo } from "../lib/ui/dialog.js";
import { openSheet } from "../lib/ui/sheet.js";
import { formatPace, percentOfDay, stepsBreakdown, watchWorkoutMinutes, watchWorkoutPaceSecondsPerKm } from "../lib/health-activity.js";
import {
  chevronRight,
  directionsBike,
  directionsRun,
  directionsWalk,
  favorite,
  fitnessCenter,
  flame,
  hiking,
  moreHoriz,
  pool,
  schedule,
  speed,
  straighten,
  timer,
  watch,
} from "../lib/icons.js";

/** @typedef {import("../lib/health-activity.js").WatchWorkout} WatchWorkout */
/** @typedef {NonNullable<ReturnType<typeof import("../lib/health-activity.js").measuredActivityForDay>>} MeasuredDay */
/** @typedef {ReturnType<typeof import("../lib/health-activity.js").activeBurnBreakdown>} BurnBreakdown */

/** "07:12" in the browser's locale. @param {string} iso */
export function clockTime(iso) {
  return new Date(iso).toLocaleTimeString(undefined, { hour: "2-digit", minute: "2-digit" });
}

/** Same choices as Android workoutTypeIcon. @param {string} type */
export function watchWorkoutIcon(type) {
  switch (type) {
    case "walking":
      return directionsWalk;
    case "cycling":
      return directionsBike;
    case "swimming":
      return pool;
    case "hiking":
      return hiking;
    case "strength":
      return fitnessCenter;
    default:
      return directionsRun;
  }
}

/** The companion app's own title, else the localized type. @param {WatchWorkout} w */
export function watchWorkoutName(w) {
  return w.title ?? t(`manual_active.watch_type_${w.type}`);
}

/** "07:12 – 07:32 · 20 min". @param {WatchWorkout} w */
export function watchWorkoutTimeRange(w) {
  return t("manual_active.watch_time_range", {
    start: clockTime(w.start),
    end: clockTime(w.end),
    minutes: watchWorkoutMinutes(w),
  });
}

/** "3,2 km", one decimal. @param {number} meters */
export function formatKilometres(meters) {
  return `${formatNumber(Math.round(meters / 100) / 10)} km`;
}

/**
 * Header of a « Dépense active » group: the overline and the group's kcal (none when the
 * group stands alone and the total above already says it).
 * @param {string} label
 * @param {number|null} kcal
 * @param {"kcal"|"kj"} unit
 */
export function burnGroupHeaderHtml(label, kcal, unit) {
  return `<div class="manual-active-group"><span class="manual-active-group__label">${escapeHtml(label)}</span>${
    kcal != null ? `<span class="manual-active-group__kcal">${formatEnergy(kcal, unit)}</span>` : ""
  }</div>`;
}

/**
 * « Mesuré par la montre » under the added burns of the « Dépense active » sheet (mockup
 * `activeSheet()`): one row per watch workout (a button, see [bindWatchWorkoutRows]) and the
 * rest of the day's measured burn. Nothing without a measured burn or a workout.
 * @param {MeasuredDay|null} measured
 * @param {BurnBreakdown} burn
 * @param {"kcal"|"kj"} unit
 */
export function measuredBurnHtml(measured, burn, unit) {
  const workouts = measured?.workouts ?? [];
  if (burn.measuredKcal <= 0 && !workouts.length) return "";
  const rows = workouts
    .map(
      (w) => `
      <div class="manual-active-row manual-active-row--watch">
        <button type="button" class="manual-active-row__edit" data-watch="${escapeAttr(w.id)}" title="${escapeAttr(t("manual_active.watch_open"))}">
          <span class="manual-active-row__icon" aria-hidden="true">${watchWorkoutIcon(w.type)}</span>
          <span class="manual-active-row__name">${escapeHtml(watchWorkoutName(w))}<span class="manual-active-row__meta">${escapeHtml(watchWorkoutTimeRange(w))}</span></span>
          ${w.activeKcal != null ? `<span class="manual-active-row__kcal">${formatEnergy(w.activeKcal, unit)}</span>` : ""}
          <span class="manual-active-row__chevron" aria-hidden="true">${chevronRight}</span>
        </button>
      </div>`,
    )
    .join("");
  // The measured burn outside the workouts; the whole day's when there is no workout.
  const rest =
    burn.restKcal > 0
      ? `
      <div class="manual-active-row manual-active-row--watch">
        <div class="manual-active-row__edit">
          <span class="manual-active-row__icon" aria-hidden="true">${watch}</span>
          <span class="manual-active-row__name">${escapeHtml(t(workouts.length ? "manual_active.rest_of_day" : "manual_active.whole_day"))}<span class="manual-active-row__meta">${escapeHtml(t(workouts.length ? "manual_active.rest_of_day_detail" : "manual_active.whole_day_detail"))}</span></span>
          <span class="manual-active-row__kcal">${formatEnergy(burn.restKcal, unit)}</span>
          ${workouts.length ? `<span class="manual-active-row__chevron" aria-hidden="true"></span>` : ""}
        </div>
      </div>`
      : "";
  return `<div class="manual-active-day__group">
    ${burnGroupHeaderHtml(t("manual_active.group_measured"), burn.measuredKcal > 0 ? burn.measuredKcal : null, unit)}
    <div class="manual-active-list">${rows}${rest}</div>
    ${workouts.length && burn.measuredKcal > 0 ? `<p class="add-food-hint manual-active-note">${escapeHtml(t("manual_active.watch_in_total_note"))}</p>` : ""}
  </div>`;
}

/**
 * The « Total du jour » line of the sheet: added + measured, with the sum spelled out when
 * both parts exist (« 285 ajoutés par vous + 366 mesurés par la montre »).
 * @param {BurnBreakdown} burn
 * @param {"kcal"|"kj"} unit
 */
export function dayTotalHtml(burn, unit) {
  const split =
    burn.addedKcal > 0 && burn.measuredKcal > 0
      ? `<p class="manual-active-total__split">${escapeHtml(
          t("manual_active.day_total_split", {
            added: formatNumber(energyQuantity(burn.addedKcal, unit)),
            measured: formatNumber(energyQuantity(burn.measuredKcal, unit)),
          }),
        )}</p>`
      : "";
  return `<div class="manual-active-day__total"><div class="manual-active-total"><span class="manual-active-total__day">${escapeHtml(t("manual_active.day_total"))}</span><span class="manual-active-total__kcal">${formatEnergy(burn.totalKcal, unit)}</span></div>${split}</div>`;
}

/**
 * Everything the phone sent about one watch workout (mockup `watchDlg()`, Android
 * WatchWorkoutDialog): time, duration, distance, pace, steps of the day's total, burn and
 * heart rate, each only when known, then that nothing is added on top of the day's totals.
 * @param {WatchWorkout} w
 * @param {MeasuredDay|null} measured the day the workout belongs to
 * @param {"kcal"|"kj"} unit
 * @returns {Promise<void>}
 */
export function openWatchWorkoutDialog(w, measured, unit) {
  /** @type {{ icon: string, label: string, value: string, suffix?: string, wide?: boolean }[]} */
  const facts = [
    { icon: schedule, label: t("manual_active.watch_fact_time"), value: `${clockTime(w.start)} – ${clockTime(w.end)}` },
    { icon: timer, label: t("manual_active.watch_fact_duration"), value: t("manual_active.watch_minutes", { minutes: watchWorkoutMinutes(w) }) },
  ];
  if (w.distanceM) facts.push({ icon: straighten, label: t("manual_active.watch_fact_distance"), value: formatKilometres(w.distanceM) });
  const pace = watchWorkoutPaceSecondsPerKm(w);
  if (pace != null) facts.push({ icon: speed, label: t("manual_active.watch_fact_pace"), value: formatPace(pace) });
  if (w.steps) {
    const daySteps = measured?.steps ?? null;
    facts.push({
      icon: directionsWalk,
      label: t("manual_active.watch_fact_steps"),
      value: formatNumber(w.steps),
      suffix: daySteps != null && daySteps >= w.steps ? t("manual_active.watch_of_day_total", { total: formatNumber(daySteps) }) : undefined,
    });
  }
  if (w.activeKcal != null) facts.push({ icon: flame, label: t("manual_active.watch_fact_burn"), value: formatEnergy(w.activeKcal, unit) });
  // Two columns: a cell left alone on its row takes the whole row.
  if (facts.length % 2 === 1) facts[facts.length - 1].wide = true;
  if (w.avgHr) {
    facts.push({
      icon: favorite,
      label: t("manual_active.watch_fact_heart_rate"),
      value: w.maxHr ? t("manual_active.watch_heart_rate", { avg: w.avgHr, max: w.maxHr }) : t("manual_active.watch_heart_rate_avg", { avg: w.avgHr }),
      wide: true,
    });
  }
  const cells = facts
    .map(
      (f) =>
        `<div class="workout-fact${f.wide ? " workout-fact--wide" : ""}"><span class="workout-fact__label">${f.icon}${escapeHtml(f.label)}</span><span class="workout-fact__value">${escapeHtml(f.value)}${
          f.suffix ? `<span class="workout-fact__suffix"> ${escapeHtml(f.suffix)}</span>` : ""
        }</span></div>`,
    )
    .join("");
  const measuredKcal = measured?.activeKcal ?? 0;
  const note = [
    t("manual_active.watch_source_note"),
    measuredKcal > 0 ? t("manual_active.watch_counted_note", { kcal: formatEnergy(measuredKcal, unit) }) : t("manual_active.watch_counted_steps_note"),
  ].join(" ");
  const name = watchWorkoutName(w);
  return openInfo({
    title: name,
    // The lead shows the name beside the bubble; the dialog's own title keeps naming it.
    leadHtml: `<div class="workout-dialog__lead"><span class="dialog__bubble" aria-hidden="true">${watchWorkoutIcon(w.type)}</span><div class="workout-dialog__heading"><span class="workout-dialog__overline">${escapeHtml(t("manual_active.watch_overline"))}</span><span class="workout-dialog__name" aria-hidden="true">${escapeHtml(name)}</span></div></div>`,
    bodyHtml: `<div class="workout-dialog__body"><div class="workout-facts">${cells}</div><p class="workout-dialog__note">${escapeHtml(note)}</p></div>`,
    doneLabel: t("action.close"),
  });
}

/**
 * Makes every `[data-watch]` button under [root] open its workout's detail.
 * @param {ParentNode} root
 * @param {MeasuredDay|null} measured
 * @param {"kcal"|"kj"} unit
 */
export function bindWatchWorkoutRows(root, measured, unit) {
  root.querySelectorAll("[data-watch]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const w = (measured?.workouts ?? []).find((x) => x.id === btn.getAttribute("data-watch"));
      if (w) openWatchWorkoutDialog(w, measured, unit);
    });
  });
}

/**
 * « Pas » as a row of « Suivis » (mockup `stepsRow()`): the bubble and the row are one
 * button to the day's steps sheet (label, steps / goal, chevron, bar), and the watch
 * workouts that counted steps hang under it on a tree line — the least to read (type,
 * duration, steps), each a button to its detail. "" when the phone sent no steps.
 * @param {MeasuredDay|null} measured
 * @param {number|null} goal the phone's step goal, null when unknown
 */
export function stepsTrackRowHtml(measured, goal) {
  const steps = measured?.steps ?? 0;
  if (!(steps > 0)) return "";
  const { workouts } = stepsBreakdown(measured?.workouts ?? [], steps);
  const pct = goal ? Math.min(100, (steps / goal) * 100) : 0;
  const kids = workouts.length
    ? `<div class="track-kids" role="list" aria-label="${escapeAttr(t("manual_active.watch_title"))}">${workouts
        .map(
          (w) => `
        <button type="button" class="track-kid" role="listitem" data-watch="${escapeAttr(w.id)}" title="${escapeAttr(t("manual_active.watch_open"))}">
          <span class="track-kid__icon" aria-hidden="true">${watchWorkoutIcon(w.type)}</span>
          <span class="track-kid__name">${escapeHtml(watchWorkoutName(w))}</span>
          <span class="track-kid__meta">${escapeHtml(t("manual_active.watch_minutes", { minutes: watchWorkoutMinutes(w) }))}</span>
          <span class="track-kid__steps"><strong>${formatNumber(w.steps ?? 0)}</strong> ${escapeHtml(t("steps.unit"))}</span>
          <span class="track-kid__chevron" aria-hidden="true">${chevronRight}</span>
        </button>`,
        )
        .join("")}</div>`
    : "";
  return `<div class="track-row track-row--steps${kids ? " track-row--tree" : ""}">
      <button type="button" class="track-row__open" data-open-steps title="${escapeAttr(t("steps.open"))}">
        <span class="track-row__bubble" aria-hidden="true">${directionsWalk}</span>
        <span class="track-row__body steps-row">
          <span class="steps-row__top">
            <span class="steps-row__label">${escapeHtml(t("steps.title"))}</span>
            <span class="steps-row__count"><strong>${formatNumber(steps)}</strong>${goal ? ` / ${formatNumber(goal)}` : ""}</span>
            <span class="steps-row__chevron" aria-hidden="true">${chevronRight}</span>
          </span>
          ${
            goal
              ? `<span class="water-bar steps-row__bar" role="progressbar" aria-valuemin="0" aria-valuemax="${goal}" aria-valuenow="${Math.min(steps, goal)}" aria-label="${escapeAttr(t("steps.title"))}"><span data-width="${pct.toFixed(1)}%"></span></span>`
              : ""
          }
        </span>
      </button>
      ${kids}
    </div>`;
}

/** « 3 264 pas » over « 50 % du jour ». @param {number} steps @param {number} daySteps */
function stepsShareHtml(steps, daySteps) {
  const pct = percentOfDay(steps, daySteps);
  return `<span class="steps-share"><span class="steps-share__count"><strong>${formatNumber(steps)}</strong> ${escapeHtml(t("steps.unit"))}</span>${
    pct != null ? `<span class="steps-share__pct">${escapeHtml(t("steps.percent_of_day", { percent: pct }))}</span>` : ""
  }</span>`;
}

/**
 * Body of the « Pas » sheet (mockup `stepsSheet()`): the day against the goal with a bar
 * split between the workouts, the rest of the day and what is left, then each workout in
 * detail and the rest of the day.
 * @param {MeasuredDay|null} measured
 * @param {number|null} goal
 * @param {"kcal"|"kj"} unit
 */
export function stepsSheetHtml(measured, goal, unit) {
  const b = stepsBreakdown(measured?.workouts ?? [], measured?.steps ?? 0);
  const left = goal ? goal - b.daySteps : 0;
  const segments = [
    ...b.workouts.map((w) => `<span data-flex="${w.steps ?? 0}"></span>`),
    b.restSteps > 0 ? `<span class="steps-split__rest" data-flex="${b.restSteps}"></span>` : "",
    left > 0 ? `<span class="steps-split__todo" data-flex="${left}"></span>` : "",
  ].join("");
  const goalLine = !goal
    ? ""
    : left > 0
      ? tp("steps.to_goal", left, { steps: formatNumber(left) })
      : left < 0
        ? tp("steps.goal_passed", -left, { steps: formatNumber(-left) })
        : t("steps.goal_reached");
  const card = `
    <div class="steps-card">
      <div class="steps-card__top">
        <span class="steps-card__count"><strong>${formatNumber(b.daySteps)}</strong> ${escapeHtml(goal ? t("steps.of_goal", { goal: formatNumber(goal) }) : t("steps.unit"))}</span>
        ${goal ? `<span class="steps-card__pct">${escapeHtml(t("steps.percent", { percent: Math.round((b.daySteps * 100) / goal) }))}</span>` : ""}
      </div>
      ${segments ? `<div class="steps-split" role="img" aria-label="${escapeAttr(t("steps.split_aria", { workouts: formatNumber(b.workoutSteps), rest: formatNumber(b.restSteps) }))}">${segments}</div>` : ""}
      <div class="steps-key">
        ${b.workouts.length ? `<span class="steps-key__item"><i aria-hidden="true"></i>${escapeHtml(t("steps.in_workouts"))} <b>${formatNumber(b.workoutSteps)}</b></span>` : ""}
        <span class="steps-key__item steps-key__item--rest"><i aria-hidden="true"></i>${escapeHtml(t(b.workouts.length ? "manual_active.rest_of_day" : "manual_active.whole_day"))} <b>${formatNumber(b.restSteps)}</b></span>
      </div>
      ${goalLine ? `<p class="steps-card__goal">${escapeHtml(goalLine)}</p>` : ""}
    </div>`;
  const rows = b.workouts
    .map((w) => {
      const pace = watchWorkoutPaceSecondsPerKm(w);
      const measures = [
        w.distanceM ? formatKilometres(w.distanceM) : "",
        pace != null ? formatPace(pace) : "",
        w.activeKcal != null ? formatEnergy(w.activeKcal, unit) : "",
      ]
        .filter(Boolean)
        .join(" · ");
      return `
      <div class="manual-active-row manual-active-row--watch">
        <button type="button" class="manual-active-row__edit steps-workout" data-watch="${escapeAttr(w.id)}" title="${escapeAttr(t("manual_active.watch_open"))}">
          <span class="track-row__bubble" aria-hidden="true">${watchWorkoutIcon(w.type)}</span>
          <span class="manual-active-row__name">${escapeHtml(watchWorkoutName(w))}<span class="manual-active-row__meta">${escapeHtml(watchWorkoutTimeRange(w))}</span>${measures ? `<span class="manual-active-row__meta">${escapeHtml(measures)}</span>` : ""}</span>
          ${stepsShareHtml(w.steps ?? 0, b.daySteps)}
          <span class="manual-active-row__chevron" aria-hidden="true">${chevronRight}</span>
        </button>
      </div>`;
    })
    .join("");
  const list = b.workouts.length
    ? `<div class="manual-active-list">${rows}
      <div class="manual-active-row manual-active-row--watch">
        <div class="manual-active-row__edit steps-workout steps-workout--rest">
          <span class="track-row__bubble" aria-hidden="true">${moreHoriz}</span>
          <span class="manual-active-row__name">${escapeHtml(t("manual_active.rest_of_day"))}<span class="manual-active-row__meta">${escapeHtml(t("steps.rest_detail"))}</span></span>
          ${stepsShareHtml(b.restSteps, b.daySteps)}
          <span class="manual-active-row__chevron" aria-hidden="true"></span>
        </div>
      </div>
    </div>`
    : `<p class="add-food-hint manual-active-note">${escapeHtml(t("steps.no_workout"))}</p>`;
  return `<div class="manual-active-day steps-sheet">
    ${card}
    <div class="manual-active-day__group">
      <div class="steps-sheet__head"><h3 class="steps-sheet__title">${escapeHtml(t("manual_active.watch_title"))}</h3>${
        b.workouts.length
          ? `<span class="steps-sheet__sum">${escapeHtml(t("steps.workouts_summary", { steps: formatNumber(b.workoutSteps), minutes: b.workouts.reduce((sum, w) => sum + watchWorkoutMinutes(w), 0) }))}</span>`
          : ""
      }</div>
      ${list}
    </div>
    ${b.workouts.length ? `<p class="add-food-hint manual-active-note">${escapeHtml(t("steps.note"))}</p>` : ""}
  </div>`;
}

/**
 * Opens the « Pas » sheet (« Fermer » · « Pas »); a workout row opens its detail on top.
 * @param {MeasuredDay|null} measured
 * @param {number|null} goal
 * @param {"kcal"|"kj"} unit
 */
export function openStepsSheet(measured, goal, unit) {
  const sheet = openSheet({ title: t("steps.title"), cancelLabel: t("action.close"), body: stepsSheetHtml(measured, goal, unit) });
  // The split bar's parts are as wide as their steps.
  sheet.body.querySelectorAll("[data-flex]").forEach((el) => {
    if (el instanceof HTMLElement) el.style.flexGrow = el.getAttribute("data-flex") || "0";
  });
  bindWatchWorkoutRows(sheet.body, measured, unit);
  return sheet;
}

/**
 * Wires the « Pas » row of « Suivis »: the row opens the sheet, a nested workout its detail.
 * @param {ParentNode} root
 * @param {MeasuredDay|null} measured
 * @param {number|null} goal
 * @param {"kcal"|"kj"} unit
 */
export function bindStepsTrackRow(root, measured, goal, unit) {
  const row = root.querySelector(".track-row--steps");
  if (!row) return;
  row.querySelector("[data-open-steps]")?.addEventListener("click", () => openStepsSheet(measured, goal, unit));
  bindWatchWorkoutRows(row, measured, unit);
}
