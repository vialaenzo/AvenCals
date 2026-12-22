// @ts-check
// AvenCals: the watch workouts the phone sent (sync 1.7), drawn as in the mockup — the
// « Mesuré par la montre » group of the « Dépense active » sheet, the detail of one
// workout, the « Pas » row of « Suivis », and the « Activités physiques » tracker with the
// day's activities nested under it and its sheet. Mirrors Android WatchWorkoutViews.kt,
// HomeMockupSections.kt and ActivityTrackerViews.kt. Display only: a workout's kcal and
// steps are a share of the day's measured totals, never added to them.
import { t, tp, formatNumber } from "../lib/i18n/index.js";
import { energyQuantity, energyUnitLabel, formatEnergy } from "../lib/energy-format.js";
import { escapeHtml, escapeAttr } from "../lib/ui/html.js";
import { openInfo } from "../lib/ui/dialog.js";
import { openSheet } from "../lib/ui/sheet.js";
import { ACTIVITY_KINDS, formatPace, stepsBreakdown, watchWorkoutMinutes, watchWorkoutPaceSecondsPerKm } from "../lib/health-activity.js";
import {
  chevronRight,
  directionsBike,
  directionsRun,
  directionsWalk,
  editNote,
  favorite,
  fitnessCenter,
  flame,
  hiking,
  pool,
  schedule,
  speed,
  sprint,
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
 * « Pas » as a row of « Suivis »: the label, steps / goal and the bar in the steps tone.
 * "" when the phone sent no steps for the day.
 * @param {MeasuredDay|null} measured
 * @param {number|null} goal the phone's step goal, null when unknown
 */
export function stepsTrackRowHtml(measured, goal) {
  const steps = measured?.steps ?? 0;
  if (!(steps > 0)) return "";
  const pct = goal ? Math.min(100, (steps / goal) * 100) : 0;
  return `<div class="track-row track-row--steps">
      <span class="track-row__bubble" aria-hidden="true">${directionsWalk}</span>
      <div class="track-row__body steps-row">
        <div class="steps-row__top">
          <span class="steps-row__label">${escapeHtml(t("steps.title"))}</span>
          <span class="steps-row__count"><strong>${formatNumber(steps)}</strong>${goal ? ` / ${formatNumber(goal)}` : ""}</span>
        </div>
        ${
          goal
            ? `<div class="water-bar" role="progressbar" aria-valuemin="0" aria-valuemax="${goal}" aria-valuenow="${Math.min(steps, goal)}" aria-label="${escapeAttr(t("steps.title"))}"><span data-width="${pct.toFixed(1)}%"></span></div>`
            : ""
        }
      </div>
    </div>`;
}

/** @typedef {ReturnType<typeof import("../lib/health-activity.js").dayActivities>} DayActivities */
/** @typedef {DayActivities["items"][number]} DayActivity */

/** « 1 h 29 min » / « 45 min ». @param {number} minutes */
export function activityDuration(minutes) {
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  if (h > 0 && m > 0) return t("activities.duration_h_m", { h, m });
  return h > 0 ? t("activities.duration_h", { h }) : t("activities.duration_m", { m });
}

/** @param {DayActivity} a */
function activityName(a) {
  return a.workout ? watchWorkoutName(a.workout) : (a.entry?.name ?? "");
}

/** @param {DayActivity} a */
function activityIcon(a) {
  if (a.workout) return watchWorkoutIcon(a.workout.type);
  return a.kind === "opengym" ? fitnessCenter : editNote;
}

/** « 214 » and its unit, as two spans. @param {number} kcal @param {"kcal"|"kj"} unit */
function activityKcalHtml(kcal, unit) {
  return `<strong>${formatNumber(energyQuantity(kcal, unit))}</strong> ${escapeHtml(energyUnitLabel(unit))}`;
}

/**
 * « Activités physiques » as a row of « Suivis » (mockup `activitiesRow()`): the bubble and
 * the row are one button to the tracker's sheet (label, how many activities and how long,
 * chevron), and the day's activities hang under it on a tree line — the least to read
 * (type, duration or logging time, kcal), each a button, then « Reste de la journée ».
 * @param {DayActivities} day
 * @param {"kcal"|"kj"} unit
 */
export function activitiesTrackRowHtml(day, unit) {
  const kid = (/** @type {string} */ attrs, /** @type {string} */ icon, /** @type {string} */ name, /** @type {string} */ meta, /** @type {number|null} */ kcal, /** @type {string} */ title) => `
        <button type="button" class="track-kid" role="listitem" ${attrs} title="${escapeAttr(title)}">
          <span class="track-kid__icon" aria-hidden="true">${icon}</span>
          <span class="track-kid__name">${escapeHtml(name)}</span>
          <span class="track-kid__meta">${escapeHtml(meta)}</span>
          ${kcal != null ? `<span class="track-kid__steps">${activityKcalHtml(kcal, unit)}</span>` : ""}
          <span class="track-kid__chevron" aria-hidden="true">${chevronRight}</span>
        </button>`;
  const kids = day.items.map((a) =>
    kid(
      `data-activity="${a.kind}" data-id="${escapeAttr(a.id)}"`,
      activityIcon(a),
      activityName(a),
      a.minutes != null ? activityDuration(a.minutes) : a.timeMillis != null ? clockTime(new Date(a.timeMillis).toISOString()) : "",
      a.kcal,
      t("activities.open_one"),
    ),
  );
  if (day.restKcal > 0) kids.push(kid(`data-activity="rest"`, watch, t("manual_active.rest_of_day"), "", day.restKcal, t("activities.open_active_burn")));
  const value = day.items.length
    ? `<strong>${formatNumber(day.items.length)}</strong>${day.totalMinutes > 0 ? ` · ${escapeHtml(activityDuration(day.totalMinutes))}` : ""}`
    : escapeHtml(t("activities.none_today"));
  return `<div class="track-row track-row--activities track-row--tree">
      <button type="button" class="track-row__open" data-open-activities title="${escapeAttr(t("activities.open"))}">
        <span class="track-row__bubble" aria-hidden="true">${sprint}</span>
        <span class="track-row__body steps-row">
          <span class="steps-row__top">
            <span class="steps-row__label">${escapeHtml(t("activities.title"))}</span>
            <span class="steps-row__count">${value}</span>
            <span class="steps-row__chevron" aria-hidden="true">${chevronRight}</span>
          </span>
        </span>
      </button>
      ${kids.length ? `<div class="track-kids" role="list" aria-label="${escapeAttr(t("activities.title"))}">${kids.join("")}</div>` : ""}
    </div>`;
}

/**
 * Body of the « Activités physiques » sheet (mockup `activitiesSheet()`): how many
 * activities, their duration, kcal, distance and steps, then each one in detail and the
 * rest of the day.
 * @param {DayActivities} day
 * @param {MeasuredDay|null} measured
 * @param {"kcal"|"kj"} unit
 */
export function activitiesSheetHtml(day, measured, unit) {
  const fact = (/** @type {string} */ icon, /** @type {string} */ label, /** @type {string} */ value) =>
    `<div class="workout-fact"><span class="workout-fact__label">${icon}${escapeHtml(label)}</span><span class="workout-fact__value">${escapeHtml(value)}</span></div>`;
  const workoutSteps = stepsBreakdown(day.workouts, measured?.steps ?? 0).workoutSteps;
  const count = day.items.length;
  const summary = `
    <div class="activities-card">
      <div class="activities-card__count"><strong>${formatNumber(count)}</strong> ${escapeHtml(tp("activities.that_day", count))}</div>
      <div class="workout-facts">
        ${fact(timer, t("manual_active.watch_fact_duration"), activityDuration(day.totalMinutes))}
        ${fact(flame, t("manual_active.watch_fact_burn"), formatEnergy(day.listedKcal, unit))}
        ${day.distanceM > 0 ? fact(straighten, t("manual_active.watch_fact_distance"), formatKilometres(day.distanceM)) : ""}
        ${workoutSteps > 0 ? fact(directionsWalk, t("activities.fact_workout_steps"), formatNumber(workoutSteps)) : ""}
      </div>
    </div>`;
  const row = (/** @type {string} */ attrs, /** @type {string} */ icon, /** @type {string} */ name, /** @type {string[]} */ lines, /** @type {number|null} */ kcal, /** @type {string} */ title, neutral = false) => `
      <div class="manual-active-row manual-active-row--watch">
        <button type="button" class="manual-active-row__edit activity-row${neutral ? " activity-row--rest" : ""}" ${attrs} title="${escapeAttr(title)}">
          <span class="track-row__bubble" aria-hidden="true">${icon}</span>
          <span class="manual-active-row__name">${escapeHtml(name)}${lines.filter(Boolean).map((l) => `<span class="manual-active-row__meta">${escapeHtml(l)}</span>`).join("")}</span>
          ${kcal != null ? `<span class="activity-row__kcal">${activityKcalHtml(kcal, unit)}</span>` : ""}
          <span class="manual-active-row__chevron" aria-hidden="true">${chevronRight}</span>
        </button>
      </div>`;
  const rows = day.items.map((a) => {
    /** @type {string[]} */
    let lines = [];
    if (a.workout) {
      const w = a.workout;
      const pace = watchWorkoutPaceSecondsPerKm(w);
      lines = [
        watchWorkoutTimeRange(w),
        [t("activities.source_watch"), w.distanceM ? formatKilometres(w.distanceM) : "", pace != null ? formatPace(pace) : "", w.steps ? `${formatNumber(w.steps)} ${t("steps.unit")}` : ""].filter(Boolean).join(" · "),
      ];
    } else if (a.kind === "opengym") {
      lines = [
        `${clockTime(new Date(a.startMillis ?? 0).toISOString())} – ${clockTime(new Date(a.endMillis ?? 0).toISOString())} · ${activityDuration(a.minutes ?? 0)}`,
        [t("activities.source_opengym"), a.sets ? tp("activities.sets", a.sets) : ""].filter(Boolean).join(" · "),
      ];
    } else {
      lines = [a.timeMillis != null ? t("activities.logged_at", { time: clockTime(new Date(a.timeMillis).toISOString()) }) : t("activities.source_manual")];
    }
    return row(`data-activity="${a.kind}" data-id="${escapeAttr(a.id)}"`, activityIcon(a), activityName(a), lines, a.kcal, t("activities.open_one"));
  });
  if (day.restKcal > 0) {
    rows.push(row(`data-activity="rest"`, watch, t("manual_active.rest_of_day"), [`${t("activities.source_watch")} · ${t("manual_active.rest_of_day_detail")}`], day.restKcal, t("activities.open_active_burn"), true));
  }
  const body = rows.length
    ? `${summary}<div class="manual-active-list">${rows.join("")}</div>`
    : `<div class="activities-card activities-card--empty"><span class="track-row__bubble" aria-hidden="true">${sprint}</span><strong>${escapeHtml(t("activities.empty_title"))}</strong><span>${escapeHtml(t("activities.empty_hint"))}</span></div>`;
  return `<div class="manual-active-day activities-sheet">
    ${body}
    <p class="add-food-hint manual-active-note">${escapeHtml(t("activities.note"))}</p>
    <button type="button" class="btn btn--text activities-sheet__link" data-activity="rest">${escapeHtml(t("activities.open_active_burn"))}</button>
  </div>`;
}

/**
 * Makes every `[data-activity]` button under [root] open what the activity has: a watch
 * workout's detail (a dialog, over what is on screen), or « Dépense active » for an OpenGym
 * workout, a hand-logged burn and the rest of the day — the PWA has no sheet of its own
 * for them. `before` runs first for those (the tracker's sheet closes itself).
 * @param {ParentNode} root
 * @param {{ measured: MeasuredDay|null, unit: "kcal"|"kj", onOpenActiveBurn: () => void, before?: () => void }} ctx
 */
export function bindActivityRows(root, ctx) {
  root.querySelectorAll("[data-activity]").forEach((btn) => {
    btn.addEventListener("click", () => {
      if (btn.getAttribute("data-activity") === "watch") {
        const w = (ctx.measured?.workouts ?? []).find((x) => x.id === btn.getAttribute("data-id"));
        if (w) openWatchWorkoutDialog(w, ctx.measured, ctx.unit);
        return;
      }
      ctx.before?.();
      ctx.onOpenActiveBurn();
    });
  });
}

/**
 * Opens the « Activités physiques » sheet (« Fermer » · the tracker's name).
 * @param {DayActivities} day
 * @param {{ measured: MeasuredDay|null, unit: "kcal"|"kj", onOpenActiveBurn: () => void }} ctx
 */
export function openActivitiesSheet(day, ctx) {
  const sheet = openSheet({ title: t("activities.title"), cancelLabel: t("action.close"), body: activitiesSheetHtml(day, ctx.measured, ctx.unit) });
  bindActivityRows(sheet.body, { ...ctx, before: () => sheet.close() });
  return sheet;
}

/**
 * Wires the « Activités physiques » row of « Suivis »: the row opens the sheet, a nested
 * activity what it has.
 * @param {ParentNode} root
 * @param {DayActivities} day
 * @param {{ measured: MeasuredDay|null, unit: "kcal"|"kj", onOpenActiveBurn: () => void }} ctx
 */
export function bindActivitiesTrackRow(root, day, ctx) {
  const row = root.querySelector(".track-row--activities");
  if (!row) return;
  row.querySelector("[data-open-activities]")?.addEventListener("click", () => openActivitiesSheet(day, ctx));
  bindActivityRows(row, ctx);
}

/** Name and description keys of each family the tracker can list, in [ACTIVITY_KINDS] order. */
const ACTIVITY_KIND_TEXT = {
  watch: ["manual_active.watch_title", "activities.kind_watch_desc", "activities.source_watch"],
  opengym: ["activities.kind_opengym", "activities.kind_opengym_desc", "activities.source_opengym"],
  manual: ["activities.kind_manual", "activities.kind_manual_desc", "activities.short_manual"],
  rest: ["manual_active.rest_of_day", "activities.kind_rest_desc", "manual_active.rest_of_day"],
};

/**
 * What the tracker lists, in a few words, under its name in Settings: « Tout le contenu est
 * affiché », the families still shown (« Montre, OpenGym »), or « Aucun contenu choisi ».
 * @param {string[]|null|undefined} hidden
 */
export function activitiesContentSummary(hidden) {
  const hide = new Set(hidden ?? []);
  const shown = ACTIVITY_KINDS.filter((k) => !hide.has(k));
  if (shown.length === ACTIVITY_KINDS.length) return t("activities.content_all");
  if (!shown.length) return t("activities.content_none");
  return shown.map((k) => t(ACTIVITY_KIND_TEXT[/** @type {keyof typeof ACTIVITY_KIND_TEXT} */ (k)][2])).join(", ");
}

/**
 * The choice of what « Activités physiques » lists (mockup `actsContentSheet()`): one switch
 * per family, all on by default. Each change calls `onChange` with the families left out.
 * @param {string[]|null|undefined} hidden
 * @param {(hidden: string[]) => void} onChange
 */
export function openActivitiesContentSheet(hidden, onChange) {
  const hide = new Set(hidden ?? []);
  const rows = ACTIVITY_KINDS.map((k) => {
    const [name, desc] = ACTIVITY_KIND_TEXT[/** @type {keyof typeof ACTIVITY_KIND_TEXT} */ (k)];
    return `
      <label class="activities-content__row">
        <span class="activities-content__text"><span>${escapeHtml(t(name))}</span><span class="manual-active-row__meta">${escapeHtml(t(desc))}</span></span>
        <input type="checkbox" class="switch" role="switch" data-activity-kind="${k}" ${hide.has(k) ? "" : "checked"} />
      </label>`;
  }).join("");
  const sheet = openSheet({
    title: t("activities.title"),
    cancelLabel: t("action.close"),
    body: `<div class="manual-active-day">
      <p class="activities-content__intro">${escapeHtml(t("activities.content_intro"))}</p>
      <div class="manual-active-list">${rows}</div>
      <p class="add-food-hint manual-active-note">${escapeHtml(t("activities.content_note"))}</p>
    </div>`,
  });
  sheet.body.querySelectorAll("[data-activity-kind]").forEach((input) => {
    input.addEventListener("change", () => {
      const next = [...sheet.body.querySelectorAll("[data-activity-kind]")]
        .filter((el) => el instanceof HTMLInputElement && !el.checked)
        .map((el) => el.getAttribute("data-activity-kind") ?? "");
      onChange(next);
    });
  });
  return sheet;
}
