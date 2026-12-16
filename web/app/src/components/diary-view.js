// @ts-check
import { formatPace, loadHealthActivityDays, measuredActiveByDay, measuredActivityForDay, watchWorkoutPaceSecondsPerKm } from "../lib/health-activity.js";
import { SYNC_APPLIED_EVENT } from "../lib/sync.js";
import { foodEntries, profile as profileStore, water, dailyNotes, nicotine, caffeine, prefs, goalJournal, untrackedDays } from "../lib/db.js";
import { dailyTargets, estimatedDailyActiveCalories } from "../lib/chompass-core/formulas.js";
import { CAFFEINE_KIND_MG, CAFFEINE_QUICK_KINDS, NICOTINE_QUICK_KINDS, dailyNoteIdFor } from "../lib/chompass-core/models.js";
import { displayUnit, entryServingEcho, formatQuantity } from "../lib/chompass-core/serving-units.js";
import { computeFastingState, nextFastStartMillis, FastingPhase } from "../lib/chompass-core/fasting-state.js";
import { microOrNull } from "../lib/chompass-core/constituents.js";
import { openSheet } from "../lib/ui/sheet.js";
import { initWheel, openConfirm, openInfo, openInput, openWheelDialog, readWheelValue, setWheelValue, wheelColumnHtml } from "../lib/ui/dialog.js";
import {
  historyTemplates,
  frequentFoodGroups,
  listFavorites,
  filterHistoryTemplates,
  sortHistoryTemplates,
  toggleFavorite,
  isFavorite,
  duplicatedForLogging,
  toPrefill,
} from "../lib/saved-meals.js";
import { weekDates as weekDatesForPrefs, guessMealTypeFromPrefs } from "../lib/meal-schedule.js";
import { duplicateRecipe, listRecipes, newRecipe, recipeTotals, saveRecipe } from "../lib/recipes.js";
import { openRecipeEditor, openRecipeReview } from "./recipe-sheets.js";
import { createOffSearch } from "../lib/ui/off-search.js";
import { mealShareText } from "../lib/meal-share.js";
import {
  normalizeHomeTopNutrients,
  normalizeFoodLogChips,
  sumNutrient,
  nutrientGoal,
  nutrientDef,
  nutritionGoalPercent,
  nutritionGoalText,
  macroLineStatus,
  overflowFraction,
  formatMacroChipLine,
  formatFoodPills,
  sumMealChipValues,
  NUTRITION_DETAIL_MICROS,
  mergeOptionalGoals,
} from "../lib/home-nutrients.js";
import { createSpeechCapture } from "../lib/speech.js";
import { t, formatNumber } from "../lib/i18n/index.js";
import { energyQuantity, energyToKcal, energyUnitFromPrefs, energyUnitLabel, formatEnergy } from "../lib/energy-format.js";
import {
  consumeResumeProgressiveCapture,
  consumeShowProgressiveMealSheet,
  discardProgressiveMeal,
  draftTotals,
  getProgressiveMeal,
  hasProgressiveMealItems,
  progressiveMealItemCount,
  progressiveMealToFoodEntries,
  removeProgressiveMealItem,
  setShowProgressiveMealSheet,
  updateProgressiveMealMeta,
} from "../lib/progressive-meal.js";
import {
  addActiveGaugeTarget,
  addManualActiveEntry,
  deleteManualActiveEntry,
  makeManualActiveEntry,
  manualActiveKcalForDate,
  loadManualActiveEntries,
  resolveGaugeTarget,
  resolveWebActiveBurn,
  updateManualActiveEntry,
} from "../lib/manual-active.js";
import {
  computeDayTypeActiveStats,
  resolveActiveTypical,
  sumManualByDay,
  mergeDayTotals,
} from "../lib/chompass-core/day-type-active.js";
import { setDayAssignment } from "../lib/chompass-core/macro-plan-edit.js";
import { resolveDay, resolveDayJournaled } from "../lib/chompass-core/macro-plan.js";
import { refreshGoalJournal, recordManualSwitchGoalJournal } from "../lib/goal-journal-store.js";
import { escapeHtml, escapeAttr } from "../lib/ui/html.js";
import { clampDiaryDate, DIARY_FUTURE_WEEKS, shiftDate, todayIso } from "../lib/date.js";
import { gapReport } from "../lib/chompass-core/entry-gaps.js";
import { pinEntryAiMode } from "./entry-form.js";
import { maybeShowFillGapsBanner } from "./fill-gaps-view.js";
import { FILL_GAPS_ENABLED } from "../lib/fill-gaps.js";
import {
  addIcon,
  bookmark,
  check,
  chevronLeft,
  chevronRight,
  closeIcon,
  contentCopy,
  deleteIcon,
  description,
  directionsRun,
  edit as editIcon,
  errorIcon,
  flame,
  info as infoIcon,
  mic,
  moreVert,
  photoCamera,
  addCircle,
  autoAwesome,
  coffee as coffeeIcon,
  moreHoriz,
  qrCodeScanner,
  searchIcon,
  smokingRooms,
  timer as timerIcon,
  waterDrop,
} from "../lib/icons.js";
import { bindSearchClear, paintSearchState, searchBoxHtml } from "../lib/ui/search-box.js";
import { showToast, showUndoToast } from "../lib/ui/toast.js";
import { MEAL_ORDER, mealLabel } from "../lib/meal-label.js";

// nutritionGoalPercent / nutritionGoalText live in lib/home-nutrients.js,
// shared with entry-form constituent rows.
/** Saved-meals sheet tab labels (catalog key names). */
const SEGMENT_LABELS = { RECENTS: "add_food.hero_recents", FREQUENT: "add_food.frequent", FAVORITES: "add_food.favorites", RECIPES: "diary.tab_recipes" };

/** @param {Array<{mealType?: string}>} entries */
function mealOrderFor(entries) {
  const present = [...new Set(entries.map((e) => e.mealType).filter(Boolean))];
  const known = MEAL_ORDER.filter((m) => present.includes(m));
  const extra = present.filter((m) => !MEAL_ORDER.includes(m)).sort();
  return known.concat(extra);
}
const WATER_PRESETS = [250, 500, 750];

const HOME_DATE_KEY = "chompass-home-date";

/** Local-only fasting timer card (docs/local/PLAN_FASTING_TRACKER.md mirror).
 *  State derivation lives in chompass-core/fasting-state.js — an exact mirror
 *  of Android's refreshFastingTick + FastingViews; this function only renders. */
function fastingCard(p) {
  const now = Date.now();
  const s = computeFastingState(p, now);
  const { phase, goal, autoEffective, anchor, elapsed, eatElapsed, goalMillis, reached, autoStarted } = s;
  // Clock-time labels only in an effective auto cycle (Android: autoMode &&
  // nextFastStartMillis != null); manual mode stays relative.
  const clock = autoEffective && anchor != null;
  const timeStr = (ms) =>
    new Date(ms).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" });
  let status;
  if (phase === FastingPhase.FASTING) {
    status = reached
      ? t("diary.fasting_goal_reached")
      : goal > 0
        ? t("diary.fasting_goal_hint", { elapsed: fmtFastDuration(elapsed), goal })
        : fmtFastDuration(elapsed);
  } else if (phase === FastingPhase.EATING) {
    const remaining = fmtFastDuration(Math.max(0, (anchor ?? now) - now));
    status = clock
      ? t("diary.fasting_fast_starts_at", { time: timeStr(anchor), remaining })
      : t("diary.fasting_fast_starts_in", { remaining });
  } else {
    status = clock
      ? t("diary.fasting_next_fast_at", { time: timeStr(anchor) })
      : t("diary.fasting_idle");
  }
  const showBar = (phase === FastingPhase.FASTING && goal > 0) || phase === FastingPhase.EATING;
  const pct = showBar
    ? Math.min(100, ((phase === FastingPhase.FASTING ? elapsed / goalMillis : eatElapsed / Math.max(1, (anchor ?? now) - now + eatElapsed)) * 100))
    : 0;
  const showButtons = s.showStart || s.showStop;
  let hint = "";
  if (phase === FastingPhase.FASTING && goal > 0 && !reached) {
    hint = `<div class="water-row__hint">${t("diary.fasting_window_opens_in", { remaining: fmtFastDuration(Math.max(0, goalMillis - elapsed)) })}</div>`;
  } else if (phase === FastingPhase.EATING) {
    const remaining = fmtFastDuration(Math.max(0, (anchor ?? now) - now));
    hint = `<div class="water-row__hint">${
      clock
        ? t("diary.fasting_fast_starts_at", { time: timeStr(anchor), remaining })
        : t("diary.fasting_fast_starts_in", { remaining })
    }</div>`;
  }
  return `<div class="water-row fasting-row">
      <div class="water-row__top">
        <div class="water-row__meta"><strong>${t("diary.fasting")}${autoStarted && phase === FastingPhase.FASTING ? ` <span class="fasting-auto-tag">${t("diary.fasting_auto")}</span>` : ""}</strong><br/><span class="water-row__meta-sub">${status}</span></div>
        <div class="water-presets">
          ${
            showButtons
              ? phase === FastingPhase.FASTING
                ? `<button type="button" class="chip" data-fasting-stop>${t("diary.fasting_stop")}</button>`
                : `<button type="button" class="chip" data-fasting-start>${t("diary.fasting_start")}</button>`
              : ""
          }
        </div>
      </div>
      ${
        showBar
          ? `<div class="water-bar" role="progressbar" aria-valuemin="0" aria-valuemax="${phase === FastingPhase.FASTING ? goal : s.eat}" aria-valuenow="${(phase === FastingPhase.FASTING ? elapsed / 3_600_000 : eatElapsed / 3_600_000).toFixed(1)}" aria-label="${t("diary.fasting")}">
              <span data-width="${pct.toFixed(1)}%"></span>
            </div>${hint}`
          : ""
      }
    </div>`;
}

/**
 * One row of the « Suivis » list (design v3, mockup `A.trackRow`, E2): a 36
 * bubble in the tracker's tone at 18 %, then the tracker's own row.
 * @param {string} kind water | nicotine | caffeine | fasting
 * @param {string} icon
 * @param {string} body
 */
function trackRow(kind, icon, body) {
  return `<div class="track-row track-row--${kind}"><span class="track-row__bubble" aria-hidden="true">${icon}</span><div class="track-row__body">${body}</div></div>`;
}

/** "14h 20m" / "45m" / "2h" — elapsed label shared by the fasting card. */
function fmtFastDuration(millis) {
  const totalMinutes = Math.max(0, Math.floor(millis / 60_000));
  const hours = Math.floor(totalMinutes / 60);
  const minutes = totalMinutes % 60;
  if (hours > 0 && minutes > 0) return `${hours}h ${minutes}m`;
  if (hours > 0) return `${hours}h`;
  return `${minutes}m`;
}

/** Lazy-load the photo AI flow (camera + AI stack) only when used — the demo
 *  hero never opens the real camera, so the whole photo-ai-flow →
 *  camera-capture → food-analyze chain stays out of its bundle. */
function openPhotoAiFlow(date) {
  return import("../lib/ui/photo-ai-flow.js").then(({ startPhotoAiFlow }) =>
    startPhotoAiFlow({ date }),
  );
}

/** Demo hero mode (web/app/demo.html): mock plate camera instead of capture. */
const DEMO = typeof window !== "undefined" && Boolean(/** @type {any} */ (window).CHOMPASS_DEMO);

const ICONS = {
  photo: photoCamera,
  note: editIcon,
  manual: description,
  barcode: `<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M3 5h2v14H3V5zm3 0h1v14H6V5zm2 0h3v14H8V5zm4 0h1v14h-1V5zm2 0h3v14h-3V5zm4 0h1v14h-1V5zm2 0h2v14h-2V5z"/></svg>`,
  recents: `<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M13 3a9 9 0 1 0 8.94 10h-2.02A7 7 0 1 1 13 5v5.59l3.3 3.3 1.4-1.42L15 10.17V3h-2z"/></svg>`,
  frequent: `<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M7 7h10v2H7V7zm0 4h10v2H7v-2zm0 4h7v2H7v-2zM5 3h14c1.1 0 2 .9 2 2v14l-4-2H5c-1.1 0-2-.9-2-2V5c0-1.1.9-2 2-2z"/></svg>`,
  favorites: bookmark,
  copy: contentCopy,
  recipe: `<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M8 4h8v2H8V4zm0 4h8v2H8V8zm0 4h5v2H8v-2zm-4 8h16v2H4v-2zM6 2v20h2V2H6zm10 0v20h2V2h-2z"/></svg>`,
  voice: mic,
  active: directionsRun,
  breakfast: `<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M18 2H6v6h12V2zm0 8H6c-1.1 0-2 .9-2 2v8c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2v-8c0-1.1-.9-2-2-2zM8 16H6v-2h2v2zm4 0h-2v-2h2v2zm4 0h-2v-2h2v2z"/></svg>`,
  lunch: `<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M11 9H9V2H7v7H5V2H3v7c0 2.12 1.66 3.84 3.75 3.97V22h2.5v-9.03C11.34 12.84 13 11.12 13 9V2h-2v7zm5-3v8h2.5v8H21V2c-2.76 0-5 2.24-5 4z"/></svg>`,
  dinner: `<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M8.1 13.34 3.91 9.16a4.008 4.008 0 0 1 0-5.66l7.05 7.05-2.86 2.79zm6.78-.02c1.58.92 3.68.55 5.05-.81s1.74-3.46.81-5.05l-3.14 3.14L14.2 8.2l3.14-3.14c-1.58-.92-3.68-.55-5.05.81s-1.74 3.46-.81 5.05l-7.06 7.05 1.41 1.41 5.05-5.05L15 18.95l1.41-1.41-1.53-4.22z"/></svg>`,
  snack: `<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M12 6c1.11 0 2-.9 2-2 0-.38-.1-.73-.29-1.03L12 0l-1.71 2.97c-.19.3-.29.65-.29 1.03 0 1.1.9 2 2 2zm4.6 9.99c-.84-.33-1.4-.99-1.58-1.82-.03-.15-.05-.3-.05-.46 0-.84.41-1.58 1.04-2.04C16.66 11.2 17 10.39 17 9.5c0-1.52-.98-2.81-2.34-3.28C14.21 5.91 13.14 5.75 12 5.75s-2.21.16-2.66.47C7.98 6.69 7 7.98 7 9.5c0 .89.34 1.7.99 2.17.63.46 1.04 1.2 1.04 2.04 0 .16-.02.31-.05.46-.18.83-.74 1.49-1.58 1.82C5.85 16.66 5 17.95 5 19.5V21h14v-1.5c0-1.55-.85-2.84-2.4-3.51z"/></svg>`,
};

/**
 * @param {string} selectedIso
 * @param {boolean|string} [weekStart] true/"monday", false/"sunday", or "saturday"
 */
function weekDates(selectedIso, weekStart = true) {
  return weekDatesForPrefs(selectedIso, weekStart);
}

function clampDate(iso) {
  return clampDiaryDate(iso);
}

function loadHomeDate() {
  try {
    const saved = sessionStorage.getItem(HOME_DATE_KEY);
    if (saved && /^\d{4}-\d{2}-\d{2}$/.test(saved)) return clampDate(saved);
  } catch {
    /* private mode */
  }
  return todayIso();
}

/** @param {string} iso */
function saveHomeDate(iso) {
  try {
    sessionStorage.setItem(HOME_DATE_KEY, iso);
  } catch {
    /* ignore */
  }
}

/** Android clockTimePattern: locale-aware time, lowercased (e.g. "2:00 pm"). */
function formatEntryTime(time) {
  if (!time) return "";
  const m = /^(\d{1,2}):(\d{2})/.exec(String(time));
  if (!m) return escapeHtml(String(time));
  const d = new Date(2000, 0, 1, Number(m[1]), Number(m[2]));
  return escapeHtml(d.toLocaleTimeString(undefined, { hour: "numeric", minute: "2-digit" }).toLowerCase());
}

/** Android serving grams: "24g" or "24.5g". */
function formatGrams(g) {
  const n = Number(g);
  if (!Number.isFinite(n)) return "";
  return Number.isInteger(n) ? `${n}g` : `${n.toFixed(1)}g`;
}

/** Localized cup / tbsp / tsp labels for displayUnit (same set as entry-form). */
function culinaryUnitLabels() {
  return {
    cup: [t("unit.cup"), t("unit.cup_plural")],
    tbsp: [t("unit.tbsp"), t("unit.tbsp")],
    tsp: [t("unit.tsp"), t("unit.tsp")],
  };
}

/**
 * Diary-card serving echo (Codeberg #65): the logged choice ("2 oz", "1 bowl")
 * when it still matches a non-gram option, else null (callers keep today's
 * grams line).
 * @param {import('../lib/chompass-core/models.js').FoodEntry} entry
 */
function servingEchoText(entry) {
  const echo = entryServingEcho(entry);
  if (!echo) return null;
  return `${formatQuantity(echo.quantity)} ${displayUnit(
    echo.option,
    echo.quantity,
    t("unit.serving"),
    t("unit.serving_plural"),
    t("unit.package"),
    t("unit.package_plural"),
    culinaryUnitLabels()
  )}`;
}

/**
 * « Séances de la montre » under the « Dépense active » list (AvenCals, mirrors Android
 * WatchWorkoutsSection): read-only rows, then a note that the figures are already inside the
 * measured burn and the steps — nothing is added.
 * @param {ReturnType<typeof measuredActivityForDay>} measured
 * @param {"kcal"|"kj"} unit
 */
function watchWorkoutsHtml(measured, unit) {
  const workouts = measured?.workouts ?? [];
  if (!workouts.length) return "";
  /** @param {string} iso */
  const clock = (iso) => new Date(iso).toLocaleTimeString(undefined, { hour: "2-digit", minute: "2-digit" });
  const daySteps = measured?.steps ?? null;
  const rows = workouts
    .map((w) => {
      const minutes = Math.max(0, Math.round((Date.parse(w.end) - Date.parse(w.start)) / 60000));
      const parts = [t("manual_active.watch_time_range", { start: clock(w.start), end: clock(w.end), minutes })];
      if (w.distanceM) parts.push(`${formatNumber(Math.round(w.distanceM / 100) / 10)} km`);
      const pace = watchWorkoutPaceSecondsPerKm(w);
      if (pace != null) parts.push(formatPace(pace));
      if (w.steps) {
        parts.push(
          daySteps != null && daySteps >= w.steps
            ? t("manual_active.watch_steps_of_total", { steps: formatNumber(w.steps), total: formatNumber(daySteps) })
            : t("manual_active.watch_steps", { steps: formatNumber(w.steps) }),
        );
      }
      if (w.avgHr && w.maxHr) parts.push(t("manual_active.watch_heart_rate", { avg: w.avgHr, max: w.maxHr }));
      else if (w.avgHr) parts.push(t("manual_active.watch_heart_rate_avg", { avg: w.avgHr }));
      const name = w.title ?? t(`manual_active.watch_type_${w.type}`);
      return `
      <div class="manual-active-row manual-active-row--watch">
        <div class="manual-active-row__edit">
          <span class="manual-active-row__icon" aria-hidden="true">${directionsRun}</span>
          <span class="manual-active-row__name">${escapeHtml(name)}<span class="manual-active-row__meta">${escapeHtml(parts.join(" · "))}</span></span>
          ${w.activeKcal != null ? `<span class="manual-active-row__kcal">${formatEnergy(w.activeKcal, unit)}</span>` : ""}
        </div>
      </div>`;
    })
    .join("");
  return `
    <h3 class="manual-active-watch__title">${escapeHtml(t("manual_active.watch_title"))}</h3>
    <div class="manual-active-list">${rows}</div>
    <p class="add-food-hint">${escapeHtml(t("manual_active.watch_note", { kcal: formatEnergy(measured?.activeKcal ?? 0, unit) }))}</p>`;
}

/** Android BurnShadeCaption: "380/560 active" (live/typical), else "560 active". The over-typical suffix is Android-only. */
function burnCaptionText(zoneActive, burn) {
  if (!burn) return t("diary.burn_active", { amount: zoneActive });
  if (burn.live > 0 && burn.typical > 0) {
    if (burn.typicalIsDayType && burn.typicalDayTypeName) {
      return t("diary.burn_active_of_named", { live: burn.live, typical: burn.typical, name: burn.typicalDayTypeName });
    }
    return t("diary.burn_active_of", { live: burn.live, typical: burn.typical });
  }
  return t("diary.burn_active", { amount: Math.max(burn.typical, zoneActive) });
}

/**
 * Active burn caption (C8, R8): `local_fire_department` in `energy-active`,
 * never the flame emoji. A real button (it opens the day's activity list).
 * @returns {string} "" when the gauge has no activity zone
 */
function gaugeBurnButton(target, baseGoal = null, burn = null, extraClass = "") {
  const active = baseGoal && baseGoal > 0 && baseGoal < target ? Math.round(target - baseGoal) : 0;
  if (!active) return "";
  return `<button type="button" class="gauge-burn${extraClass}" data-open-active title="${escapeAttr(t("manual_active.open"))}">${flame}<span>${escapeHtml(burnCaptionText(active, burn))}</span></button>`;
}

/** "560 kcal over" (C8): the amount past the gauge's target, in the energy unit. */
function caloriesOverText(eaten, target, unit) {
  return t("diary.calories_over", { amount: formatNumber(energyQuantity(Math.round(eaten - target), unit)) });
}

/** Sub-arc of the 180° gauge between two fractions (0 = left end, 1 = right end). */
function semiArcPath(cx, cy, r, f0, f1) {
  const a0 = Math.PI * (1 + f0);
  const a1 = Math.PI * (1 + f1);
  const pt = (a) => `${(cx + r * Math.cos(a)).toFixed(1)} ${(cy + r * Math.sin(a)).toFixed(1)}`;
  return `M ${pt(a0)} A ${r.toFixed(1)} ${r.toFixed(1)} 0 0 1 ${pt(a1)}`;
}

/** Hatched `error` paint for the share of a gauge past its goal (R8: not colour alone). */
const GAUGE_HATCH = `<pattern id="calorie-ring-hatch" width="6" height="6" patternUnits="userSpaceOnUse" patternTransform="rotate(45)">
          <rect width="6" height="6" class="calorie-ring__hatch-bg" />
          <rect width="3" height="6" class="calorie-ring__hatch-fg" />
        </pattern>`;

const GAUGE_INFO_ICON = infoIcon;
/** @param {"kcal"|"kj"} [unit] */
function ringSvg(eaten, target, baseGoal = null, burn = null, unit = "kcal") {
  const width = 260;
  const stroke = 16; // size-gauge-stroke
  const r = (width - stroke) / 2;
  const topPad = 3;
  const baseFrac = baseGoal && baseGoal > 0 && target > 0 ? Math.min(1, baseGoal / target) : 1;
  const showActive = baseFrac < 1;
  const active = baseGoal && baseGoal < target ? Math.round(target - baseGoal) : 0;
  const height = Math.ceil(r + stroke + topPad);
  const cx = width / 2;
  const cy = height - stroke / 2;
  const halfC = Math.PI * r;
  // Over the goal the eaten arc stops at the goal's share of the intake and
  // the rest of the ring is hatched `error` (C8/R8).
  const overShare = overflowFraction(eaten, target);
  const pct = target > 0 ? Math.min(1, eaten / target) * (1 - overShare) : 0;
  const leftLabel = t("diary.calories_left", { amount: Math.max(0, Math.round(target - eaten)) });
  const arc = semiArcPath(cx, cy, r, 0, 1);

  // Activity-earned zone [baseGoal → target]: the estimate band (`hc-estimate`)
  // on the same budget axis. The progress fill sweeps over it, so eaten past
  // the boundary notch = dipping into the calories you burned.
  let tailMarkup = "";
  if (showActive) {
    const theta = (Math.PI * (180 + 180 * baseFrac)) / 180;
    const rIn = r - stroke / 2 + 2;
    const rOut = r + stroke / 2 - 2;
    const nxIn = (cx + rIn * Math.cos(theta)).toFixed(1);
    const nyIn = (cy + rIn * Math.sin(theta)).toFixed(1);
    const nxOut = (cx + rOut * Math.cos(theta)).toFixed(1);
    const nyOut = (cy + rOut * Math.sin(theta)).toFixed(1);
    const boundary =
      `<line class="calorie-ring__boundary" x1="${nxIn}" y1="${nyIn}" x2="${nxOut}" y2="${nyOut}" />`;
    tailMarkup = `
      <path class="calorie-ring__tail" d="${semiArcPath(cx, cy, r, baseFrac, 1)}" fill="none"
        stroke-width="${stroke}" stroke-linecap="round" />${boundary}`;
  }

  const overMarkup = overShare > 0
    ? `<path class="calorie-ring__over" d="${semiArcPath(cx, cy, r, 1 - overShare, 1)}" fill="none"
        stroke="url(#calorie-ring-hatch)" stroke-width="${stroke}" stroke-linecap="round" />`
    : "";
  // The over line carries the `error` icon, so it is HTML in the bowl.
  const statusLine = overShare > 0
    ? `<foreignObject x="0" y="115" width="${width}" height="20">
        <div class="calorie-ring__over-label">${errorIcon}<span>${escapeHtml(caloriesOverText(eaten, target, unit))}</span></div>
      </foreignObject>`
    : `<text x="50%" y="128" text-anchor="middle" class="calorie-ring__left">${leftLabel}</text>`;
  const ariaLeft = overShare > 0 ? caloriesOverText(eaten, target, unit) : leftLabel;
  const ariaBurn = showActive
    ? `, ${t("diary.aria_active_burn", { caption: burnCaptionText(active, burn) })}`
    : "";

  return `
    <svg class="calorie-ring calorie-ring--semi${overShare > 0 ? " is-over" : ""}" viewBox="0 0 ${width} ${height}" role="img"
      aria-label="${t("diary.ring_aria", { eaten: formatNumber(energyQuantity(Math.round(eaten), unit)), target: formatNumber(energyQuantity(Math.round(target), unit)), left: ariaLeft })}${ariaBurn}">
      <defs>
        <linearGradient id="calorie-ring-ramp" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0" class="calorie-ring__ramp-start" />
          <stop offset="1" class="calorie-ring__ramp-end" />
        </linearGradient>
        ${overShare > 0 ? GAUGE_HATCH : ""}
      </defs>
      <path class="calorie-ring__track" d="${arc}" fill="none" stroke-width="${stroke}" stroke-linecap="round" />
      ${tailMarkup}
      ${overMarkup}
      <path class="calorie-ring__progress" d="${arc}" fill="none"
        stroke="url(#calorie-ring-ramp)" stroke-width="${stroke}" stroke-linecap="round"
        stroke-dasharray="0 ${halfC.toFixed(1)}"
        data-dash="${(pct * halfC).toFixed(1)} ${halfC.toFixed(1)}" />
      <text x="50%" y="88" text-anchor="middle" class="calorie-ring__label">${formatNumber(energyQuantity(Math.round(eaten), unit))}</text>
      <text x="50%" y="108" text-anchor="middle" class="calorie-ring__sub">${t("diary.calories_of", { amount: formatEnergy(Math.round(target), unit) })}</text>
      ${statusLine}
    </svg>`;
}

/**
 * @param {"kcal"|"kj"} [unit]
 */
function calorieBar(eaten, target, baseGoal = null, burn = null, unit = "kcal") {
  const overShare = overflowFraction(eaten, target);
  const pct = overShare > 0 ? 100 : target > 0 ? Math.min(100, (eaten / target) * 100) : 0;
  const leftLabel = t("diary.calories_left", { amount: formatNumber(energyQuantity(Math.max(0, Math.round(target - eaten)), unit)) });
  const baseFrac = baseGoal && baseGoal > 0 && target > 0 ? Math.min(1, baseGoal / target) : 1;
  const showActive = baseFrac < 1;
  const burnMarkup = gaugeBurnButton(target, baseGoal, burn, " gauge-burn--bar");
  let tailMarkup = "";
  if (showActive) {
    const tailLeft = (baseFrac * 100).toFixed(1);
    tailMarkup = `
      <span class="calorie-bar__tail" style="left:${tailLeft}%"
        data-width="${((1 - baseFrac) * 100).toFixed(1)}%"></span>
      <span class="calorie-bar__boundary" style="left:${tailLeft}%"></span>`;
  }
  const status = overShare > 0
    ? `<span class="calorie-hero__left is-over">${errorIcon}<span>${escapeHtml(caloriesOverText(eaten, target, unit))}</span></span>`
    : `<span class="calorie-hero__left">${leftLabel}</span>`;
  return `
    <div class="calorie-hero calorie-hero--bar${overShare > 0 ? " is-over" : ""}" role="img"
      aria-label="${t("diary.ring_aria", { eaten: formatNumber(energyQuantity(Math.round(eaten), unit)), target: formatNumber(energyQuantity(Math.round(target), unit)), left: overShare > 0 ? caloriesOverText(eaten, target, unit) : leftLabel })}">
      <div class="calorie-hero__top">
        <div class="calorie-hero__nums">
          <span class="calorie-hero__caption">${t("diary.calories")}</span>
          <span class="calorie-hero__value">${formatNumber(energyQuantity(Math.round(eaten), unit))}</span>
          <span class="calorie-hero__sub">${t("diary.calories_of", { amount: formatEnergy(Math.round(target), unit) })}</span>
        </div>
        ${status}
      </div>
      <div class="calorie-bar" role="progressbar"
        aria-valuemin="0" aria-valuemax="${Math.round(target)}" aria-valuenow="${Math.round(eaten)}">
        <span data-width="${pct.toFixed(1)}%" style="--over-from:${((1 - overShare) * 100).toFixed(1)}%"></span>
        ${tailMarkup}
      </div>
      ${burnMarkup}
    </div>`;
}

/** "38 g" — a whole amount and its unit, kept together. */
function amountWithUnit(amount, unit) {
  return `${formatNumber(amount)} ${unit}`;
}

/**
 * Macro line status under the bar (R23): "38 g left", or "11 g over" in
 * `error` with its icon, or a `success` check when the goal / floor is met.
 * @param {ReturnType<typeof macroLineStatus>} status
 * @param {string} unit
 */
function macroStatusHtml(status, unit) {
  switch (status.kind) {
    case "left":
      return t("diary.macro_left", { amount: amountWithUnit(status.amount, unit) });
    case "over":
      return `${errorIcon}<span>${t("diary.macro_over", { amount: amountWithUnit(status.amount, unit) })}</span>`;
    case "met":
      return `${check}<span>${t("diary.macro_goal_reached")}</span>`;
    case "floor":
      return `${check}<span>${t("diary.macro_floor_met")}</span>`;
    default:
      return "";
  }
}

/**
 * Shared macro line model: fill share, overflow hatch start, state classes.
 * @param {string} key tube CSS key ("protein", "fat", …)
 */
function macroLineParts(key, value, target, unit) {
  const status = macroLineStatus(value, target, key === "fat");
  const overShare = status.kind === "over" ? overflowFraction(value, target) : 0;
  const pct = target > 0 ? Math.min(100, (value / target) * 100) : 0;
  const cls = `${status.kind === "over" ? " is-over" : ""}${status.kind === "met" || status.kind === "floor" ? " is-met" : ""}${status.kind === "none" ? " is-nogoal" : ""}`;
  const goal = target > 0 ? `<span class="macro-line__goal">/ ${amountWithUnit(Math.round(target), unit)}</span>` : "";
  return {
    cls,
    pct,
    overFrom: `${((1 - overShare) * 100).toFixed(1)}%`,
    value: `<span class="macro-line__value">${formatNumber(Math.round(value))}</span>`,
    goal,
    status: macroStatusHtml(status, unit),
  };
}

/** Macro line (R23, mockup `A.macroLine`): name, then "consumed / goal"; the bar; the status under it. */
function macroRow(key, label, value, target, unit = "g") {
  const m = macroLineParts(key, value, target, unit);
  return `
    <div class="macro-row macro-row--${key}${m.cls}" style="--over-from:${m.overFrom}">
      <div class="macro-row__meta">
        <span class="macro-row__label">${label}</span>
        <span class="macro-line__amounts">${m.value} ${m.goal}</span>
      </div>
      <div class="macro-row__track" aria-hidden="true">
        <span class="macro-row__fill" data-width="${m.pct.toFixed(1)}%"></span>
      </div>
      ${m.status ? `<span class="macro-line__status">${m.status}</span>` : ""}
    </div>`;
}

/**
 * @param {string[]} tubeKeys
 * @param {import('../lib/chompass-core/models.js').FoodEntry[]} entries
 * @param {ReturnType<typeof dailyTargets>|null} targets
 * @param {import('../lib/db.js').OptionalNutrientGoals} optionalGoals
 * @param {"row"} style
 * @param {number} [trackerCaffeineMg]
 */
function renderMacros(tubeKeys, entries, targets, optionalGoals, style, trackerCaffeineMg = 0) {
  return tubeKeys
    .map((key) => {
      const def = nutrientDef(key);
      if (!def) return "";
      const value = key === "caffeineMg"
        ? sumNutrient(entries, key) + trackerCaffeineMg
        : sumNutrient(entries, key);
      const goal = nutrientGoal(key, targets, optionalGoals);
      return macroRow(def.tubeCss, def.label, value, goal, def.unit);
    })
    .join("");
}

/** Food thumbnail of a suggestion row: the food's emoji on a 44 tile (SuggestionRow). */
function foodThumb(emoji) {
  return `<span class="food-thumb" aria-hidden="true">${escapeHtml(String(emoji || "🍽"))}</span>`;
}

/**
 * @param {import('../lib/chompass-core/models.js').FoodEntry[]} mealEntries
 * @param {string} mealType
 * @param {string[]} chipKeys
 * @param {"kcal"|"kj"} [unit]
 */
function mealCard(mealType, mealEntries, chipKeys, unit = "kcal") {
  const totals = sumMealChipValues(mealEntries, chipKeys);
  const icon = ICONS[mealType] || ICONS.snack;
  return `
    <section class="meal-card card card--glass">
      <button type="button" class="meal-card__header" data-meal-nutrition="${escapeAttr(mealType)}" aria-label="${escapeAttr(`${mealLabel(mealType)} · ${t("diary.nutrition_detail")}`)}">
        <span class="meal-card__icon meal-card__icon--${escapeAttr(mealType)}">${icon}</span>
        <div class="meal-card__titles">
          <h2 class="meal-card__title">${mealLabel(mealType)}</h2>
          <p class="meal-card__summary">
            <span class="meal-card__kcal">${formatEnergy(Math.round(totals.calories), unit)}</span>
            <span class="meal-card__summary-sep"> · </span>${formatMacroChipLine(totals, chipKeys)}
          </p>
        </div>
      </button>
      <div class="meal-card__list">
        ${mealEntries
          .map((e) => {
            // Serving echoes the logged unit when resolvable (#65), else grams.
            // AvenCals: a unit echo also gives the weight ("2 slices (60g)").
            const echo = servingEchoText(e);
            const grams = Number(e.quantityG) > 0 ? formatGrams(e.quantityG) : null;
            const serving = echo != null ? `${echo}${grams ? ` (${escapeHtml(grams)})` : ""}` : grams != null ? escapeHtml(grams) : null;
            return `
          <div class="food-swipe" data-entry-id="${e.id}">
            <div class="food-swipe__behind food-swipe__behind--fav" aria-hidden="true">${ICONS.favorites}<span>${t("diary.favorite")}</span></div>
            <div class="food-swipe__behind food-swipe__behind--del" aria-hidden="true"><span>${t("action.delete")}</span>${deleteIcon}</div>
            <div class="food-item">
              <button type="button" class="food-item__main" data-edit>
                <span class="food-item__text">
                  <span class="food-item__top">
                    <span class="food-item__name">${escapeHtml(e.name)}</span>
                    ${e.time ? `<span class="food-item__meta-time">${formatEntryTime(e.time)}</span>` : ""}
                  </span>
                  <span class="food-item__kcalrow">
                    <span class="food-item__cals">${formatEnergy(Math.round(e.calories), unit)}</span>
                    ${serving != null ? `<span class="food-item__meta-sep"> · </span><span class="food-item__serving">${serving}</span>` : ""}
                  </span>
                  <span class="food-item__pills">${formatFoodPills(e, chipKeys)}</span>
                </span>
              </button>
              <button type="button" class="food-item__menu" data-menu aria-label="${escapeAttr(t("diary.more_actions", { name: e.name }))}">${moreVert}</button>
            </div>
          </div>`;
          })
          .join("")}
      </div>
    </section>`;
}

export class DiaryView extends HTMLElement {
  constructor() {
    super();
    this.date = loadHomeDate();
    this.fabOpen = false;
    /** @type {import('../lib/chompass-core/models.js').FoodEntry|null} */
    this._undoEntry = null;
    /** @type {ReturnType<typeof openSheet> | null} */
    this._sheet = null;
    /** @type {string|null} */
    this._renderedDay = null;
    /** @type {(() => void)|null} */
    this._onSyncApplied = null;
  }

  connectedCallback() {
    this.render();
    // AvenCals: a background WebDAV sync (open, tab focus, after a change) may bring
    // entries from the phone; redraw the day. Same guard as the minute ticks.
    this._onSyncApplied = () => this.render();
    window.addEventListener(SYNC_APPLIED_EVENT, this._onSyncApplied);
    // Day-rollover journal trigger (#60): a CYCLE/WEEKDAYS switch lands at
    // midnight while the app is open (a PWA has no background alarms); the
    // refresh core is a no-op when nothing changed.
    this._dayRolloverTick = setInterval(async () => {
      const day = todayIso();
      if (day === this._renderedDay) return;
      await refreshGoalJournal().catch(() => null);
      this.render();
    }, 60_000);
    // Local-only fasting timer (mirrors the Android tracker): roll the elapsed
    // label over each minute while a fast is running (re-render is cheap), and
    // drive auto-cycle transitions (PWA has no background alarms).
    this._fastingTick = setInterval(async () => {
      const p = this._appPrefs;
      const active = p?.showFasting === true && (p?.fastingStartedAt != null || p?.fastingEatHours > 0 || p?.fastingAutoWindows === true);
      if (!active) return;
      await this.fastingHeal();
      this.render();
    }, 60_000);
  }

  disconnectedCallback() {
    if (this._onSyncApplied) window.removeEventListener(SYNC_APPLIED_EVENT, this._onSyncApplied);
    clearInterval(this._fastingTick);
    clearInterval(this._dayRolloverTick);
    this._sheet?.close();
    this._sheet = null;
  }

  /** @param {string} iso */
  setDate(iso) {
    this.date = clampDate(iso);
    saveHomeDate(this.date);
  }

  async render() {
    // The 60s fasting/day-rollover ticks re-render every minute; a full render
    // rebuilds the day-note textarea from the stored note and would wipe
    // unsaved typing. Skip while the user is in the note: the tick's store
    // healing still ran, and the next render after blur or any interaction
    // catches the UI up.
    const activeNoteInput = this.querySelector("[data-note-input]");
    if (activeNoteInput && document.activeElement === activeNoteInput) return;
    const [entries, prof, waterLogs, appPrefs, manualKcal, noteLogs, journal, allManual, untrackedRows] = await Promise.all([
      foodEntries.byDate(this.date),
      profileStore.load(),
      water.byDate(this.date),
      prefs.load(),
      manualActiveKcalForDate(this.date),
      dailyNotes.byDate(this.date),
      goalJournal.all(),
      loadManualActiveEntries(),
      untrackedDays.all(),
    ]);
    const untrackedRow = untrackedRows.find((r) => r.date === this.date) ?? null;
    this._renderedDay = todayIso();
    const note = noteLogs[0] ?? null;
    const nicotineLogs = await nicotine.byDate(this.date);
    const caffeineLogs = await caffeine.byDate(this.date);

    const totals = entries.reduce(
      (acc, e) => {
        acc.calories += e.calories;
        acc.proteinG += e.proteinG;
        acc.carbsG += e.carbsG;
        acc.fatG += e.fatG;
        return acc;
      },
      { calories: 0, proteinG: 0, carbsG: 0, fatG: 0 }
    );

    // Macro day types (#60): today's (or the viewed past day's) targets resolve
    // journal-first (frozen actuals) with live plan resolution as fallback.
    const baseTargets = prof ? dailyTargets(prof) : null;
    const dayResolved = baseTargets
      ? resolveDayJournaled(journal, prof?.macroPlan ?? null, baseTargets, this.date, todayIso())
      : null;
    const targets = dayResolved ? dayResolved.targets : null;
    const dayTypeChip =
      dayResolved && (prof?.macroPlan?.enabled || dayResolved.profileName)
        ? `<button type="button" class="chip day-type-chip" data-day-type>${escapeHtml(
            dayResolved.profileName ?? t("day_types.chip_none"),
          )}</button>`
        : "";
    const untrackedChip = `<button type="button" class="chip untracked-chip" data-untracked>${escapeHtml(
      untrackedRow ? t("untracked.chip") : t("untracked.chip_mark"),
    )}</button>`;
    let calorieTarget = targets?.calories ?? 0;
    /** @type {{ goal: number, active: number, live: number, typical: number, typicalIsDayType?: boolean, typicalDayTypeName?: string|null, source: string, measuredAt?: string|null, awaiting: false } | { goal: number, awaiting: true } | null} */
    let gaugeInfo = null;
    if (prof && targets && appPrefs.calorieGaugeMode === "add_active") {
      const { sedentaryBudget, estimatedDailyActive } = estimatedDailyActiveCalories(prof, targets.calories);
      // AvenCals: the phone's Health Connect days (sync 1.7). The viewed day's reading wins
      // over the estimate, and past readings feed the typical burn, as on Android.
      const hcRows = await loadHealthActivityDays();
      const stats = computeDayTypeActiveStats(
        journal,
        mergeDayTotals(measuredActiveByDay(hcRows), sumManualByDay(allManual)),
        this.date,
      );
      const typicalRes = resolveActiveTypical(dayResolved?.profileId, stats, 0, estimatedDailyActive);
      const typical = typicalRes.kcal;
      const measured = measuredActivityForDay(hcRows, this.date);
      const burn = resolveWebActiveBurn(typical, manualKcal, measured ? measured.activeKcal : null);
      // Full credit stacks the manual eat-back and a measured burn on the full
      // goal; hold-back delegates to addActiveGaugeTarget. Without a measured
      // burn the numbers coincide — the estimate already sits inside the full goal.
      calorieTarget = resolveGaugeTarget(
        targets.calories,
        sedentaryBudget,
        burn,
        manualKcal,
        appPrefs.calorieGaugeFullCredit === true,
      );
      gaugeInfo = burn
        ? {
            goal: sedentaryBudget,
            active: burn.calories,
            // Measured: the phone's reading + manual logs so far; else the manual logs.
            live: burn.source === "measured" ? burn.calories : Math.round(manualKcal),
            typical,
            typicalIsDayType: typicalRes.typicalIsDayType,
            typicalDayTypeName: dayResolved?.profileName ?? null,
            source: burn.source,
            measuredAt: burn.source === "measured" && measured ? measured.readAt : null,
            awaiting: false,
          }
        : { goal: sedentaryBudget, awaiting: true };
    }
    // Manual burns are deliberate "eat back" logs: they raise that day's
    // target even in static mode, which only excludes automatic burn
    // (Health Connect / activity estimate).
    else if (targets && manualKcal > 0) {
      calorieTarget = targets.calories + Math.round(manualKcal);
    }

    const waterMl = waterLogs.reduce((s, w) => s + w.amountMl, 0);
    const energyUnit = energyUnitFromPrefs(appPrefs);
    const waterGoal = appPrefs.waterGoalMl ?? 2000;
    const waterPct = waterGoal > 0 ? Math.min(100, (waterMl / waterGoal) * 100) : 0;
    const showWater = appPrefs.showWater === true;
    const nicotineCount = nicotineLogs.reduce((s, n) => s + (n.count ?? 1), 0);
    const nicotineLimit = appPrefs.nicotineDailyLimit ?? 0;
    const nicotinePct = nicotineLimit > 0 ? Math.min(100, (nicotineCount / nicotineLimit) * 100) : 0;
    const nicotineOver = overflowFraction(nicotineCount, nicotineLimit);
    const showNicotine = appPrefs.showNicotine === true;
    const showFasting = appPrefs.showFasting === true;
    // Caffeine hero total mirrors Android: tracker logs + food-entry caffeine.
    const trackerCaffeineMg = caffeineLogs.reduce((s, c) => s + (Number(c.mg) || 0), 0);
    const caffeineMg =
      trackerCaffeineMg +
      entries.reduce((s, e) => s + (e.caffeineMg ?? 0), 0);
    const caffeineLimit = appPrefs.optionalNutrientGoals?.caffeineMg ?? 400;
    const caffeinePct = caffeineLimit > 0 ? Math.min(100, (caffeineMg / caffeineLimit) * 100) : 0;
    const caffeineOver = overflowFraction(caffeineMg, caffeineLimit);
    const showCaffeine = appPrefs.showCaffeine === true;
    const showNotes = appPrefs.showNotes === true;
    // #38 (Android parity): in ADD_ACTIVE the ring target can sit above the
    // stored base (manual kcal stacked on the estimate); scale the macro
    // goals to the ring so cards and gauge never disagree. Typical days
    // (estimate only) scale to exactly 1; keto targets stay fixed.
    let macroTargets = targets;
    if (targets && !prof?.ketoMode && calorieTarget > targets.calories) {
      const s = calorieTarget / targets.calories;
      macroTargets = {
        ...targets,
        proteinG: Math.round(targets.proteinG * s),
        carbsG: Math.round(targets.carbsG * s),
        fatG: Math.round(targets.fatG * s),
      };
    }
    const tubeKeys = normalizeHomeTopNutrients(appPrefs.homeTopNutrients);
    const chipKeys = normalizeFoodLogChips(appPrefs.foodLogMacroChips);
    const optionalGoals = mergeOptionalGoals(appPrefs.optionalNutrientGoals);
    const weekStart =
      appPrefs.weekStartDay || (appPrefs.weekStartsOnMonday === false ? "sunday" : "monday");
    const today = todayIso();
    // Week pager window: ±2 weeks around the viewed day (five 7-day pages).
    // The old 53-page strip rendered 371 buttons on every render, flooded
    // the a11y tree, and made keyboard users tab through all of them before
    // the food rows; a centered window keeps scroll context at 35 tabs.
    const WEEK_PAGES_EACH_SIDE = 2;
    const selectedWeekStart = weekDates(this.date, weekStart)[0];
    const untrackedDates = new Set(untrackedRows.map((r) => r.date));
    const selectedWeekIndex = WEEK_PAGES_EACH_SIDE;

    /** @type {string[][]} */
    const weekPages = [];
    for (let i = -WEEK_PAGES_EACH_SIDE; i <= WEEK_PAGES_EACH_SIDE; i++) {
      const start = shiftDate(selectedWeekStart, i * 7);
      weekPages.push(
        Array.from({ length: 7 }, (_, d) => shiftDate(start, d))
      );
    }

    const nextDisabled = this.date >= shiftDate(today, DIARY_FUTURE_WEEKS * 7) ? "disabled" : "";
    const macrosMobile = targets
      ? `<div class="macro-card">
          <div class="macro-rows macro-rows--${tubeKeys.length}">
            ${renderMacros(tubeKeys, entries, macroTargets, optionalGoals, "row", trackerCaffeineMg)}
          </div>
          <button type="button" class="home-hero__more" data-nutrition-detail>${t("diary.view_more")}${chevronRight}</button>
        </div>`
      : "";
    const macrosDesktop = targets
      ? `<div class="macro-rows macro-rows--${tubeKeys.length}">
          ${renderMacros(tubeKeys, entries, macroTargets, optionalGoals, "row", trackerCaffeineMg)}
        </div>`
      : "";
    const gaugeInfoLabel = t("diary.calorie_budget_info");
    // Android keeps the info affordance in every gauge mode — it explains the budget.
    const gaugeInfoBtnMobile = `<button type="button" class="gauge-info-btn" data-gauge-info aria-label="${gaugeInfoLabel}">${GAUGE_INFO_ICON}</button>`;
    const gaugeInfoBtnDesktop = `<button type="button" class="gauge-info-btn gauge-info-btn--inline" data-gauge-info aria-label="${gaugeInfoLabel}">${GAUGE_INFO_ICON}</button>`;
    const gaugeBaseGoal = gaugeInfo && "active" in gaugeInfo ? gaugeInfo.goal : calorieTarget;
    const gaugeBurn =
      gaugeInfo && "active" in gaugeInfo
        ? { live: gaugeInfo.live, typical: gaugeInfo.typical }
        : null;
    const gaugeMobile = targets
      ? ringSvg(totals.calories, calorieTarget, gaugeBaseGoal, gaugeBurn, energyUnit)
      : `<p class="empty-state">${t("diary.empty_no_profile")}</p>`;
    // The burn caption sits on the kcal number's axis; the side columns keep it there
    // whatever the chip or a future "+N planned" puts beside it.
    const burnMobile = targets ? gaugeBurnButton(calorieTarget, gaugeBaseGoal, gaugeBurn) : "";
    const gaugeLegendMobile = burnMobile
      ? `<div class="gauge-legend"><span aria-hidden="true"></span>${burnMobile}<span aria-hidden="true"></span></div>`
      : "";
    const gaugeDesktop = targets
      ? calorieBar(totals.calories, calorieTarget, gaugeBaseGoal, gaugeBurn, energyUnit)
      : `<p class="empty-state">${t("diary.empty_no_profile")}</p>`;

    const progressiveCount = progressiveMealItemCount();
    const progressiveChip =
      progressiveCount > 0
        ? `<button type="button" class="chip progressive-meal-chip" data-progressive-meal>
             ${escapeHtml(t("progressive_meal.continue", { count: String(progressiveCount) }))}
           </button>`
        : "";

    this.innerHTML = `
      <div class="week-nav">
        <button type="button" class="day-nav-btn day-nav-btn--week" data-day-delta="-1" aria-label="${t("diary.prev_day")}">${chevronLeft}</button>
        <div class="week-pager" data-week-pager aria-label="${t("diary.week_calendar")}">
          ${weekPages
            .map(
              (days, pageIdx) => `
            <div class="week-page" data-week-page="${pageIdx}">
              <div class="week-strip" role="group" aria-label="${t("diary.week_of", { date: new Date(`${days[0]}T00:00:00`).toLocaleDateString(undefined, { month: "short", day: "numeric" }) })}">
                ${days
                  .map((iso) => {
                    const d = new Date(`${iso}T00:00:00`);
                    const selected = iso === this.date ? " is-selected" : "";
                    const isToday = iso === today ? " is-today" : "";
                    const future = iso > shiftDate(today, DIARY_FUTURE_WEEKS * 7);
                    const untracked = untrackedDates.has(iso);
                    const dayName = d.toLocaleDateString(undefined, { weekday: "long", month: "long", day: "numeric" });
                    return `
                      <button type="button" class="week-day${selected}${isToday}${untracked ? " is-untracked" : ""}" data-date="${iso}"
                        aria-pressed="${iso === this.date}" aria-label="${escapeAttr(untracked ? `${dayName}, ${t("untracked.chip")}` : dayName)}" ${future ? "disabled" : ""}>
                        <span class="week-day__dow" aria-hidden="true">${d.toLocaleDateString(undefined, { weekday: "narrow" })}</span>
                        <span class="week-day__num" aria-hidden="true">${d.getDate()}</span>
                        <span class="week-day__mark" aria-hidden="true"></span>
                      </button>`;
                  })
                  .join("")}
              </div>
            </div>`
            )
            .join("")}
        </div>
        <button type="button" class="day-nav-btn day-nav-btn--week" data-day-delta="1" aria-label="${t("diary.next_day")}" ${nextDisabled}>${chevronRight}</button>
      </div>

      <div class="home-hero" data-day-swipe>
        <div class="home-hero--mobile">
          <div class="home-hero__top">${dayTypeChip}</div>
          <div class="home-hero__day-nav">
            <button type="button" class="day-nav-btn" data-day-delta="-1" aria-label="${t("diary.prev_day")}">${chevronLeft}</button>
            <div class="home-hero__gauge-wrap">
              <button type="button" class="calorie-hero calorie-hero--tap calorie-hero--tap-arc" data-nutrition-detail aria-label="${t("diary.open_nutrition_detail")}">
                ${gaugeMobile}
              </button>
              ${gaugeInfoBtnMobile}
            </div>
            <button type="button" class="day-nav-btn" data-day-delta="1" aria-label="${t("diary.next_day")}" ${nextDisabled}>${chevronRight}</button>
          </div>
          ${gaugeLegendMobile}
          ${macrosMobile}
        </div>
        <div class="home-hero--desktop">
          <div class="home-hero__bar-wrap">
            <!-- div (not button): the calorie bar contains block content; a
                 nested button would break HTML parsing and escape this
                 container (visible on mobile). Mobile hero uses a real button
                 since it only wraps SVG. -->
            <div class="calorie-hero--tap calorie-hero--tap-bar" data-nutrition-detail role="button" tabindex="0" aria-label="${t("diary.open_nutrition_detail")}">
              ${gaugeDesktop}
            </div>
            ${gaugeInfoBtnDesktop}
          </div>
          <div class="day-type-chip-row">${dayTypeChip}</div>
          ${macrosDesktop}
        </div>
      </div>

      ${showWater || showNicotine || showCaffeine || showFasting ? `<section class="home-group" aria-labelledby="home-trackers-title"><h2 class="home-group__title" id="home-trackers-title">${t("diary.trackers_title")}</h2><div class="track-list">` : ""}
      ${
        showWater
          ? trackRow("water", waterDrop, `<div class="water-row">
              <div class="water-row__top">
                <div class="water-row__meta">${t("diary.water_intake_line", { count: `<strong>${waterMl} ml</strong>`, goal: waterGoal })}</div>
                <div class="water-presets">
                  ${WATER_PRESETS.map((ml) => `<button type="button" class="chip" data-water="${ml}">+${ml}</button>`).join("")}
                  <button type="button" class="chip" data-water-custom>${t("diary.custom")}</button>
                  ${waterLogs.length ? `<button type="button" class="chip chip--ghost" data-water-undo title="${t("diary.remove_last")}">${t("diary.undo")}</button>` : ""}
                </div>
              </div>
              <div class="water-bar" role="progressbar" aria-valuemin="0" aria-valuemax="${waterGoal}" aria-valuenow="${waterMl}" aria-label="${t("diary.water_intake_aria")}">
                <span data-width="${waterPct.toFixed(1)}%"></span>
              </div>
            </div>`)
          : ""
      }

      ${
        showNicotine
          ? trackRow("nicotine", smokingRooms, `<div class="water-row nicotine-row${nicotineOver > 0 ? " is-over" : ""}" style="--over-from:${((1 - nicotineOver) * 100).toFixed(1)}%">
              <div class="water-row__top">
                <div class="water-row__meta">${
                  nicotineLimit > 0
                    ? t("diary.nicotine_limit_line", { count: `<strong>${nicotineCount}</strong>`, limit: nicotineLimit })
                    : t("diary.nicotine_logged_line", { count: `<strong>${nicotineCount}</strong>` })
                }</div>
                <div class="water-presets">
                  ${(appPrefs.nicotineQuickKinds ?? NICOTINE_QUICK_KINDS).map((kind) => `<button type="button" class="chip" data-nicotine="${kind}">${t(`diary.chip_${kind}`)}</button>`).join("")}
                  <button type="button" class="chip" data-nicotine-custom>${t("diary.custom")}</button>
                  ${nicotineLogs.length ? `<button type="button" class="chip chip--ghost" data-nicotine-undo title="${t("diary.remove_last")}">${t("diary.undo")}</button>` : ""}
                </div>
              </div>
              ${
                nicotineLimit > 0
                  ? `<div class="water-bar" role="progressbar" aria-valuemin="0" aria-valuemax="${nicotineLimit}" aria-valuenow="${nicotineCount}" aria-label="${t("diary.nicotine_intake_aria")}">
                      <span data-width="${nicotinePct.toFixed(1)}%"></span>
                    </div>`
                  : ""
              }
            </div>`)
          : ""
      }

      ${
        showCaffeine
          ? trackRow("caffeine", coffeeIcon, `<div class="water-row caffeine-row${caffeineOver > 0 ? " is-over" : ""}" style="--over-from:${((1 - caffeineOver) * 100).toFixed(1)}%">
              <div class="water-row__top">
                <div class="water-row__meta">${
                  caffeineLimit > 0
                    ? t("diary.caffeine_limit_line", { count: `<strong>${caffeineMg}</strong>`, limit: caffeineLimit })
                    : t("diary.caffeine_logged_line", { count: `<strong>${caffeineMg}</strong>` })
                }</div>
                <div class="water-presets">
                  ${(appPrefs.caffeineQuickKinds ?? CAFFEINE_QUICK_KINDS).map((kind) => `<button type="button" class="chip" data-caffeine="${kind}">${t(`diary.chip_${kind}`)}</button>`).join("")}
                  <button type="button" class="chip" data-caffeine-custom>${t("diary.custom")}</button>
                  ${caffeineLogs.length ? `<button type="button" class="chip chip--ghost" data-caffeine-undo title="${t("diary.remove_last")}">${t("diary.undo")}</button>` : ""}
                </div>
              </div>
              ${
                caffeineLimit > 0
                  ? `<div class="water-bar" role="progressbar" aria-valuemin="0" aria-valuemax="${caffeineLimit}" aria-valuenow="${caffeineMg}" aria-label="${t("diary.caffeine_intake_aria")}">
                      <span data-width="${caffeinePct.toFixed(1)}%"></span>
                    </div>`
                  : ""
              }
            </div>`)
          : ""
      }

      ${showFasting ? trackRow("fasting", timerIcon, fastingCard(appPrefs)) : ""}
      ${showWater || showNicotine || showCaffeine || showFasting ? `</div></section>` : ""}

      ${progressiveChip ? `<div class="progressive-meal-bar">${progressiveChip}</div>` : ""}

      ${
        showNotes
          ? this._noteEditing || note
            ? `<section class="home-group"><div class="card card--glass note-row">
              <div class="note-row__top">
                <strong>${t("diary.note_title")}</strong>
              </div>
              <textarea class="note-row__input" data-note-input maxlength="1000" rows="3" placeholder="${t("diary.note_empty")}">${note ? escapeHtml(note.text) : ""}</textarea>
              <div class="note-row__actions">
                ${note ? `<button type="button" class="chip chip--ghost" data-note-clear>${t("diary.note_clear")}</button>` : ""}
                <button type="button" class="chip" data-note-save>${t("diary.note_save")}</button>
              </div>
            </div></section>`
            : `<section class="home-group"><button type="button" class="note-row__empty note-card" data-note-empty>${ICONS.note}<span>${t("diary.note_empty")}</span></button></section>`
          : ""
      }

      ${
        entries.length === 0
          ? `<p class="empty-state">${t("diary.empty")}</p>`
          : `<section class="home-group" aria-labelledby="home-food-title"><h2 class="home-group__title" id="home-food-title">${t("diary.todays_food")}</h2>${mealOrderFor(entries)
              .map((mealType) => mealCard(mealType, entries.filter((e) => e.mealType === mealType), chipKeys, energyUnit))
              .join("")}</section>`
      }

      <button class="fab" aria-label="${t("a11y.add_food")}" aria-expanded="${this.fabOpen}" data-action="fab">${addIcon}</button>
    `;

    this._gaugeInfo = gaugeInfo;
    this._gaugeGoal = calorieTarget;
    this._appPrefs = appPrefs;
    this.bindInteractions(entries, appPrefs, macroTargets, optionalGoals, waterLogs, nicotineLogs, caffeineLogs);
    this.animateFills();
    requestAnimationFrame(() => this.scrollWeekPagerTo(selectedWeekIndex));
    this.afterHomeRender(appPrefs);
  }

  /** @param {Awaited<ReturnType<typeof prefs.load>>} appPrefs */
  afterHomeRender(appPrefs) {
    // Fill-missing Home banner: AI on + non-empty scan + once-per-day +
    // sticky per-scan dismissal (gate logic in lib/fill-gaps.js).
    void maybeShowFillGapsBanner(appPrefs);
    if (consumeResumeProgressiveCapture()) {
      // Codeberg #78: Add next ingredient opens the full Add Food sheet.
      void this.openAddFoodSheet(appPrefs);
      return;
    }
    if (consumeShowProgressiveMealSheet()) {
      this.openProgressiveMealSheet(appPrefs);
    }
  }

  /** @param {number} pageIndex */
  scrollWeekPagerTo(pageIndex) {
    const pager = /** @type {HTMLElement | null} */ (this.querySelector("[data-week-pager]"));
    const page = /** @type {HTMLElement | null} */ (this.querySelector(`[data-week-page="${pageIndex}"]`));
    if (!pager || !page) return;
    pager.scrollLeft = page.offsetLeft;
  }

  /**
   * @param {import('../lib/chompass-core/models.js').FoodEntry[]} entries
   * @param {Awaited<ReturnType<typeof prefs.load>>} appPrefs
   * @param {ReturnType<typeof dailyTargets>|null} targets
   * @param {import('../lib/db.js').OptionalNutrientGoals} optionalGoals
   * @param {{id: string, date: string, amountMl: number}[]} waterLogs
   * @param {{id: string, date: string, kind: string, mg: number}[]} nicotineLogs
   * @param {{id: string, date: string, kind: string, mg: number}[]} caffeineLogs
   */
  bindInteractions(entries, appPrefs, targets, optionalGoals, waterLogs, nicotineLogs, caffeineLogs) {
    this.querySelectorAll("[data-date]").forEach((el) => {
      el.addEventListener("click", () => {
        const iso = el.getAttribute("data-date") || this.date;
        if (iso > todayIso()) return;
        this.setDate(iso);
        this.render();
      });
    });
    this.querySelectorAll("[data-water]").forEach((el) => {
      el.addEventListener("click", () => this.addWater(Number(el.getAttribute("data-water"))));
    });
    this.querySelector("[data-day-type]")?.addEventListener("click", () => this.openDayTypeSheet());
    // AvenCals: the active burn caption opens the day's activity list.
    this.querySelectorAll("[data-open-active]").forEach((el) =>
      el.addEventListener("click", () => this.openManualActiveSheet()),
    );
    this.querySelector("[data-untracked]")?.addEventListener("click", () => this.openUntrackedSheet());
    this.querySelector("[data-water-custom]")?.addEventListener("click", () => this.customWater());
    this.querySelector("[data-water-undo]")?.addEventListener("click", () => this.undoLastWater(waterLogs));
    this.querySelector("[data-note-empty]")?.addEventListener("click", () => {
      this._noteEditing = true;
      this.render();
    });
    this.querySelector("[data-note-save]")?.addEventListener("click", () => this.saveDailyNote());
    this.querySelector("[data-note-clear]")?.addEventListener("click", () => this.clearDailyNote());
    this.querySelectorAll("[data-nicotine]").forEach((el) => {
      el.addEventListener("click", () => this.addNicotine(String(el.getAttribute("data-nicotine"))));
    });
    this.querySelector("[data-nicotine-custom]")?.addEventListener("click", () => this.customNicotine());
    this.querySelector("[data-nicotine-undo]")?.addEventListener("click", () => this.undoLastNicotine(nicotineLogs));
    this.querySelectorAll("[data-caffeine]").forEach((el) => {
      el.addEventListener("click", () => this.addCaffeine(String(el.getAttribute("data-caffeine"))));
    });
    this.querySelector("[data-caffeine-custom]")?.addEventListener("click", () => this.customCaffeine());
    this.querySelector("[data-caffeine-undo]")?.addEventListener("click", () => this.undoLastCaffeine(caffeineLogs));
    this.querySelector("[data-fasting-start]")?.addEventListener("click", () => this.fastingStart());
    this.querySelector("[data-fasting-stop]")?.addEventListener("click", () => this.fastingStop());
    this.querySelectorAll("[data-nutrition-detail]").forEach((el) => {
      el.addEventListener("click", () => {
        const trackerMg = caffeineLogs.reduce((s, c) => s + (Number(c.mg) || 0), 0);
        this.openNutritionDetail(entries, targets, optionalGoals, undefined, trackerMg);
      });
    });
    this.querySelectorAll("[data-meal-nutrition]").forEach((el) => {
      el.addEventListener("click", () => {
        const mealType = el.getAttribute("data-meal-nutrition") || "";
        const mealEntries = entries.filter((e) => e.mealType === mealType);
        this.openNutritionDetail(mealEntries, targets, optionalGoals, mealLabel(mealType), 0);
      });
    });
    // The desktop hero is a div (block content), not a <button>: give the
    // keyboard the same Enter/Space activation a real button would have.
    this.querySelectorAll('[data-nutrition-detail][role="button"]').forEach((el) => {
      el.addEventListener("keydown", (/** @type {KeyboardEvent} */ ev) => {
        if (ev.key !== "Enter" && ev.key !== " ") return;
        ev.preventDefault();
        if (el instanceof HTMLElement) el.click();
      });
    });
    this.querySelectorAll("[data-gauge-info]").forEach((el) => {
      el.addEventListener("click", (ev) => {
        ev.stopPropagation();
        this.openGaugeInfo();
      });
    });
    this.querySelector('[data-action="fab"]')?.addEventListener("click", () => this.openAddFoodSheet(appPrefs));
    this.querySelector("[data-progressive-meal]")?.addEventListener("click", () => {
      setShowProgressiveMealSheet(true);
      this.openProgressiveMealSheet(appPrefs);
    });

    this.querySelectorAll("[data-day-delta]").forEach((el) => {
      el.addEventListener("pointerdown", (ev) => ev.stopPropagation());
      el.addEventListener("click", () => {
        const delta = Number(el.getAttribute("data-day-delta"));
        if (!Number.isFinite(delta) || delta === 0) return;
        this.setDate(shiftDate(this.date, delta));
        this.render();
      });
    });

    this.querySelectorAll(".food-swipe").forEach((row) => {
      const id = row.getAttribute("data-entry-id");
      const entry = entries.find((e) => e.id === id);
      if (!entry) return;
      const item = row.querySelector(".food-item");
      row.querySelector("[data-edit]")?.addEventListener("click", () => this.openEntryForm(entry));
      row.querySelector("[data-menu]")?.addEventListener("click", (ev) => {
        ev.stopPropagation();
        this.openFoodMenu(entry);
      });
      if (item instanceof HTMLElement) this.bindFoodSwipe(row, item, entry);
    });

    this.bindDaySwipe(this.querySelector("[data-day-swipe]"));
  }

  animateFills() {
    requestAnimationFrame(() => {
      this.querySelectorAll("[data-width]").forEach((el) => {
        if (el instanceof HTMLElement) el.style.width = el.getAttribute("data-width") || "0%";
      });
      this.querySelectorAll("[data-height]").forEach((el) => {
        if (el instanceof HTMLElement) el.style.height = el.getAttribute("data-height") || "0%";
      });
      this.querySelectorAll(".calorie-ring__progress").forEach((el) => {
        if (el instanceof SVGElement) {
          const dash = el.getAttribute("data-dash");
          if (dash) el.setAttribute("stroke-dasharray", dash);
        }
      });
    });
  }

  openGaugeInfo() {
    const unit = energyUnitFromPrefs(this._appPrefs);
    const info = this._gaugeInfo;
    if (!info) {
      // Static mode: plain daily goal breakdown.
      openInfo({
        title: t("diary.calorie_budget_title"),
        message: t("diary.calorie_budget_goal", { goal: formatEnergy(this._gaugeGoal ?? 0, unit) }),
        doneLabel: t("action.done"),
      });
      return;
    }
    if ("active" in info) {
      const sourceLine =
        info.source === "measured"
          ? t("diary.calorie_budget_source_measured", {
              time: info.measuredAt
                ? new Date(info.measuredAt).toLocaleString(undefined, { dateStyle: "short", timeStyle: "short" })
                : "—",
            })
          : info.source === "estimated"
          ? t("diary.calorie_budget_source_estimated")
          : t("diary.calorie_budget_source_manual");
      openInfo({
        title: t("diary.calorie_budget_title"),
        bodyHtml: `
          <p class="dialog__message dialog__message--strong">${escapeHtml(
            t("diary.calorie_budget_goal_plus_active", {
              goal: formatNumber(energyQuantity(info.goal, unit)),
              active: formatNumber(energyQuantity(info.active, unit)),
            }),
          )}</p>
          <p class="dialog__message">${escapeHtml(sourceLine)}</p>`,
        doneLabel: t("action.done"),
      });
      return;
    }
    openInfo({
      title: t("diary.calorie_budget_title"),
      message: t("diary.calorie_budget_awaiting"),
      doneLabel: t("action.done"),
    });
  }

  /** @param {Element | null} region */
  bindDaySwipe(region) {
    if (!(region instanceof HTMLElement)) return;
    let startX = 0;
    let startY = 0;
    let tracking = false;
    /** @type {number | null} */
    let pointerId = null;

    region.addEventListener("pointerdown", (ev) => {
      const pev = /** @type {PointerEvent} */ (ev);
      if (pev.pointerType === "mouse" && pev.button !== 0) return;
      startX = pev.clientX;
      startY = pev.clientY;
      tracking = true;
      pointerId = pev.pointerId;
    });

    region.addEventListener("pointerup", (ev) => {
      const pev = /** @type {PointerEvent} */ (ev);
      if (!tracking || pev.pointerId !== pointerId) return;
      tracking = false;
      pointerId = null;
      const dx = pev.clientX - startX;
      const dy = pev.clientY - startY;
      if (Math.abs(dx) < 56 || Math.abs(dx) < Math.abs(dy) * 1.4) return;
      this.setDate(shiftDate(this.date, dx < 0 ? 1 : -1));
      this.render();
    });

    region.addEventListener("pointercancel", () => {
      tracking = false;
      pointerId = null;
    });
  }

  /**
   * Swipe-left → delete; swipe-right → favorite (Android parity). Duplicate stays in overflow.
   * @param {Element} row
   * @param {HTMLElement} item
   * @param {import('../lib/chompass-core/models.js').FoodEntry} entry
   */
  bindFoodSwipe(row, item, entry) {
    let startX = 0;
    let startY = 0;
    let dx = 0;
    let active = false;
    let horizontal = false;
    /** @type {number | null} */
    let pointerId = null;

    const reset = () => {
      item.style.transform = "";
      dx = 0;
      active = false;
      horizontal = false;
      pointerId = null;
      row.classList.remove("is-swiping-left", "is-swiping-right");
    };

    row.addEventListener("pointerdown", (ev) => {
      const pev = /** @type {PointerEvent} */ (ev);
      if (pev.pointerType === "mouse" && pev.button !== 0) return;
      if (/** @type {Element} */ (pev.target).closest("[data-menu]")) return;
      startX = pev.clientX;
      startY = pev.clientY;
      active = true;
      horizontal = false;
      dx = 0;
      pointerId = pev.pointerId;
      try {
        row.setPointerCapture(pev.pointerId);
      } catch {
        /* ignore */
      }
    });

    row.addEventListener("pointermove", (ev) => {
      const pev = /** @type {PointerEvent} */ (ev);
      if (!active || pev.pointerId !== pointerId) return;
      const moveX = pev.clientX - startX;
      const moveY = pev.clientY - startY;
      if (!horizontal) {
        if (Math.abs(moveX) < 10 && Math.abs(moveY) < 10) return;
        if (Math.abs(moveY) > Math.abs(moveX)) {
          active = false;
          return;
        }
        horizontal = true;
      }
      dx = moveX;
      item.style.transition = "none";
      item.style.transform = `translateX(${dx}px)`;
      row.classList.toggle("is-swiping-left", dx < 0);
      row.classList.toggle("is-swiping-right", dx > 0);
    });

    const end = async (ev) => {
      const pev = /** @type {PointerEvent} */ (ev);
      if (pev.pointerId !== pointerId && pointerId != null) return;
      if (!active && !horizontal) {
        reset();
        return;
      }
      item.style.transition = "";
      if (dx < -88) this.deleteEntry(entry);
      else if (dx > 88) {
        const nowFav = await toggleFavorite(entry);
        showToast(nowFav ? t("diary.added_to_favorites") : t("diary.removed_from_favorites"));
        reset();
      } else reset();
    };

    row.addEventListener("pointerup", end);
    row.addEventListener("pointercancel", () => reset());
  }

  async openUntrackedSheet() {
    const rows = await untrackedDays.all();
    const current = rows.find((r) => r.date === this.date) ?? null;
    const sheet = openSheet({
      title: t("untracked.sheet_title"),
      body: `
        <p>${escapeHtml(t("untracked.sheet_body", { date: this.date }))}</p>
        <label class="row">
          <span>${escapeHtml(t("untracked.toggle"))}</span>
          <input type="checkbox" data-untracked-on ${current ? "checked" : ""} />
        </label>
        <label class="row">
          <span>${escapeHtml(t("untracked.kcal_optional"))}</span>
          <input type="number" min="0" data-untracked-kcal value="${current?.kcal ?? ""}" />
        </label>
        <div class="btn-row"><button type="button" class="btn" data-untracked-save>${escapeHtml(t("untracked.save"))}</button></div>
      `,
    });
    sheet.body.querySelector("[data-untracked-save]")?.addEventListener("click", async () => {
      const on = /** @type {HTMLInputElement} */ (sheet.body.querySelector("[data-untracked-on]")).checked;
      const kcalRaw = /** @type {HTMLInputElement} */ (sheet.body.querySelector("[data-untracked-kcal]")).value;
      const kcal = kcalRaw === "" ? null : Number(kcalRaw);
      if (on) await untrackedDays.put({ date: this.date, kcal: Number.isFinite(kcal) ? kcal : null });
      else await untrackedDays.delete(this.date);
      sheet.close();
      this.render();
    });
  }

  /** Macro day types (#60): quick-switch sheet from the hero chip. */
  async openDayTypeSheet() {
    const prof = await profileStore.load();
    if (!prof) return;
    const unit = energyUnitFromPrefs(await prefs.load());
    const plan = prof.macroPlan ?? null;
    const today = todayIso();
    const base = dailyTargets(prof);
    const profiles = plan?.profiles ?? [];
    const active = resolveDay(plan, base, today);
    const tomorrow = resolveDay(plan, base, shiftDate(today, 1));
    const tomorrowLabel = tomorrow.profileName
      ? t("day_types.tomorrow_format", { name: tomorrow.profileName, kcal: formatNumber(energyQuantity(tomorrow.targets.calories, unit)), unit: energyUnitLabel(unit) })
      : t("day_types.tomorrow_base", { kcal: formatNumber(energyQuantity(base.calories, unit)), unit: energyUnitLabel(unit) });
    const hasOverride = plan?.dayAssignments?.[today] != null;
    const allManual = await loadManualActiveEntries();
    const journal = await goalJournal.all();
    const stats = computeDayTypeActiveStats(
      journal,
      mergeDayTotals(measuredActiveByDay(await loadHealthActivityDays()), sumManualByDay(allManual)),
      today,
    );
    const sheet = openSheet({
      title: t("day_types.sheet_title"),
      body: `
        <div class="sheet-actions" role="group" aria-label="${escapeAttr(t("day_types.sheet_title"))}">
          ${profiles
            .map((p) => {
              const typ = stats.byProfileId[p.id];
              const typLine =
                typ && typ.sampleCount >= 3
                  ? `<span style="display:block;font-size:var(--t-caption-size);color:var(--on-surface-variant);">${escapeHtml(
                      t("day_types.active_typical", { kcal: formatNumber(energyQuantity(typ.averageKcal, unit)), unit: energyUnitLabel(unit) }),
                    )}</span>`
                  : "";
              return `
            <button type="button" data-type-id="${escapeAttr(p.id)}" aria-pressed="${active.profileId === p.id}">
              ${escapeHtml(p.name)} · ${formatEnergy(p.calories, unit)}
              <span style="display:block;font-size:var(--t-caption-size);color:var(--on-surface-variant);">${p.proteinG}P / ${p.carbsG}C / ${p.fatG}F</span>
              ${typLine}
            </button>`;
            })
            .join("")}
          ${hasOverride ? `<button type="button" data-type-clear>${escapeHtml(t("day_types.follow_schedule"))}</button>` : ""}
        </div>
        <p style="margin:0.6rem 0 0;font-size:var(--t-caption-size);color:var(--on-surface-variant);">${escapeHtml(tomorrowLabel)}</p>
        <div class="btn-row" style="margin-top:0.6rem;">
          <button type="button" class="btn btn--ghost" data-type-edit>${escapeHtml(t("day_types.edit"))}</button>
        </div>`,
    });
    /** @param {string|null} profileId */
    const apply = async (profileId) => {
      if (!plan || !plan.enabled) return;
      if (profileId != null && profileId === active.profileId) return; // already active: no stray override
      const next = setDayAssignment(plan, today, profileId);
      await profileStore.save({ ...prof, macroPlan: next });
      await recordManualSwitchGoalJournal();
      sheet.close();
      this.render();
    };
    sheet.body.querySelectorAll("[data-type-id]").forEach((btn) => {
      btn.addEventListener("click", () => apply(btn.getAttribute("data-type-id")));
    });
    sheet.body.querySelector("[data-type-clear]")?.addEventListener("click", () => apply(null));
    sheet.body.querySelector("[data-type-edit]")?.addEventListener("click", () => {
      sheet.close();
      location.hash = "#/settings?section=daytypes";
    });
  }

  /** @param {import('../lib/chompass-core/models.js').FoodEntry} entry */
  async openFoodMenu(entry) {
    const appPrefs = await prefs.load();
    // Fill-missing gate (Android parity): the ⋮ item is per-entry `hasGaps`
    // (micro-only gaps included) while the mass surfaces use hasMacroGaps.
    const canFill = FILL_GAPS_ENABLED && appPrefs.aiFeaturesEnabled !== false && gapReport(entry).hasGaps;
    const sheet = openSheet({
      title: entry.name,
      body: `
        <div class="sheet-actions" role="menu">
          <button type="button" role="menuitem" data-act="edit">${t("action.edit")}</button>
          ${canFill ? `<button type="button" role="menuitem" data-act="fill">${t("diary.fill_missing")}</button>` : ""}
          <button type="button" role="menuitem" data-act="meal">${t("diary.menu_change_meal")}</button>
          <button type="button" role="menuitem" data-act="fav">${t("diary.favorite")}</button>
          <button type="button" role="menuitem" data-act="share">${t("diary.share")}</button>
          <button type="button" role="menuitem" data-act="dup">${t("diary.duplicate")}</button>
          <button type="button" role="menuitem" data-act="del" class="is-danger">${t("action.delete")}</button>
        </div>`,
    });

    sheet.body.querySelector('[data-act="edit"]')?.addEventListener("click", () => {
      sheet.close();
      this.openEntryForm(entry);
    });
    sheet.body.querySelector('[data-act="fill"]')?.addEventListener("click", () => {
      sheet.close();
      this.openEntryForm(entry, { pinAiMode: "fill" });
    });
    sheet.body.querySelector('[data-act="fav"]')?.addEventListener("click", async () => {
      sheet.close();
      const nowFav = await toggleFavorite(entry);
      showToast(nowFav ? t("diary.added_to_favorites") : t("diary.removed_from_favorites"));
    });
    sheet.body.querySelector('[data-act="share"]')?.addEventListener("click", async () => {
      sheet.close();
      await this.shareEntries([entry]);
    });
    sheet.body.querySelector('[data-act="dup"]')?.addEventListener("click", () => {
      sheet.close();
      this.duplicateEntry(entry);
    });
    sheet.body.querySelector('[data-act="del"]')?.addEventListener("click", async () => {
      sheet.close();
      const ok = await openConfirm({
        title: t("diary.delete_entry_title"),
        message: t("diary.delete_entry_confirm", { name: entry.name }),
        confirmLabel: t("action.delete"),
        danger: true,
      });
      if (ok) this.deleteEntry(entry);
    });
    sheet.body.querySelector('[data-act="meal"]')?.addEventListener("click", () => {
      sheet.close();
      this.openChangeMealSheet(entry);
    });
    // Refresh favorite label
    isFavorite(entry).then((fav) => {
      const btn = sheet.body.querySelector('[data-act="fav"]');
      if (btn) btn.textContent = fav ? t("diary.unfavorite") : t("diary.favorite");
    });
  }

  /** @param {import('../lib/chompass-core/models.js').FoodEntry} entry */
  openChangeMealSheet(entry) {
    const sheet = openSheet({
      title: t("diary.menu_change_meal"),
      body: `
        <div class="sheet-actions" role="group" aria-label="${t("diary.meal_type")}">
          ${MEAL_ORDER.map(
            (m) =>
              `<button type="button" data-meal="${m}" aria-pressed="${entry.mealType === m}">
                ${mealLabel(m)}${entry.mealType === m ? ` · ${t("diary.current")}` : ""}
              </button>`
          ).join("")}
        </div>`,
    });
    sheet.body.querySelectorAll("[data-meal]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        const meal = /** @type {"breakfast"|"lunch"|"dinner"|"snack"} */ (btn.getAttribute("data-meal"));
        sheet.close();
        if (!meal || meal === entry.mealType) return;
        await foodEntries.put({ ...entry, mealType: meal });
        this.render();
      });
    });
  }

  /** @param {Awaited<ReturnType<typeof prefs.load>>} appPrefs */
  async openAddFoodSheet(appPrefs) {
    if (this._sheet) {
      this._sheet.close();
      this._sheet = null;
      this.fabOpen = false;
      this.querySelector(".fab")?.setAttribute("aria-expanded", "false");
      return;
    }

    this.fabOpen = true;
    this.querySelector(".fab")?.setAttribute("aria-expanded", "true");

    // Design v3 (mockup « Ajouter un aliment »), as on Android: one search
    // field first (saved foods, then Open Food Facts), three tools under it
    // (Photo, View More, Barcode), then the Recents / Frequent / Favorites /
    // Recipes lists in the sheet itself. E11 (decided): no trackers zone here;
    // they are logged from their Home rows.
    const speech = createSpeechCapture();
    const placeholder = t("add_food.search_placeholder");
    const tool = (action, label, icon) => `
      <button type="button" class="add-food-tool" data-add="${action}">
        ${icon}
        <span class="add-food-tool__label">${label}</span>
      </button>`;
    const body = `
      <div class="search-box add-food-search" data-search-box>
        <span class="search-box__icon" aria-hidden="true">${searchIcon}</span>
        <input type="search" class="search-field" data-add-search autocomplete="off" placeholder="${escapeAttr(placeholder)}" aria-label="${escapeAttr(placeholder)}" />
        <button type="button" class="add-food-search__act add-food-search__act--ai" data-add="analyze" aria-label="${escapeAttr(t("add_food.analyze"))}" hidden>${autoAwesome}</button>
        <button type="button" class="search-box__clear" data-search-clear aria-label="${escapeAttr(t("diary.note_clear"))}" hidden>${closeIcon}</button>
        ${speech.supported ? `<button type="button" class="add-food-search__act" data-add="voice" aria-label="${escapeAttr(t("add_food.voice"))}">${mic}</button>` : ""}
      </div>
      <div class="add-food-tools" data-add-tools>
        ${tool("photo", t("add_food.hero_photo"), photoCamera)}
        ${tool("more", t("diary.view_more"), moreHoriz)}
        ${tool("scan", t("add_food.barcode"), qrCodeScanner)}
      </div>
      <div class="saved-meals add-food-lists" data-saved-root><p class="empty-state">${t("diary.loading")}</p></div>
    `;

    const sheet = openSheet({
      title: t("diary.add_food"),
      body,
      onClose: () => {
        this._sheet = null;
        this.fabOpen = false;
        this.querySelector(".fab")?.setAttribute("aria-expanded", "false");
      },
    });
    this._sheet = sheet;

    const go = (hash) => {
      sheet.close();
      location.hash = hash;
    };
    const input = /** @type {HTMLInputElement|null} */ (sheet.body.querySelector("[data-add-search]"));
    const tools = /** @type {HTMLElement|null} */ (sheet.body.querySelector("[data-add-tools]"));
    const analyzeBtn = /** @type {HTMLElement|null} */ (sheet.body.querySelector('[data-add="analyze"]'));
    const voiceBtn = /** @type {HTMLElement|null} */ (sheet.body.querySelector('[data-add="voice"]'));

    const lists = await this.openSavedMealsSheet(null, appPrefs, undefined, {
      sheet,
      root: /** @type {HTMLElement} */ (sheet.body.querySelector("[data-saved-root]")),
    });
    const onQuery = () => {
      const q = input?.value ?? "";
      const searching = q.trim() !== "";
      if (tools) tools.hidden = searching;
      if (analyzeBtn) analyzeBtn.hidden = !searching;
      if (voiceBtn) voiceBtn.hidden = searching;
      lists?.setQuery(q);
    };
    input?.addEventListener("input", onQuery);
    bindSearchClear(sheet.body, onQuery);

    analyzeBtn?.addEventListener("click", () => {
      const q = (input?.value ?? "").trim();
      if (!q) return;
      go(`#/analyze?date=${this.date}&mode=note&prefill=${encodeURIComponent(q)}`);
    });
    voiceBtn?.addEventListener("click", () => {
      sheet.close();
      this.startVoiceNote();
    });
    sheet.body.querySelector('[data-add="photo"]')?.addEventListener("click", () => {
      sheet.close();
      if (DEMO) {
        // The hero demo has no real camera — the mock plate beat routes here.
        location.hash = `#/analyze?date=${this.date}&mode=photo`;
        return;
      }
      openPhotoAiFlow(this.date);
    });
    sheet.body.querySelector('[data-add="scan"]')?.addEventListener("click", () => go(`#/scan?date=${this.date}`));
    sheet.body.querySelector('[data-add="more"]')?.addEventListener("click", () => this.openMoreWaysSheet(sheet, speech.supported));
  }

  /**
   * « View More » of the Add food sheet: the ways to log that are not in its
   * tool row (note, voice, manual entry, copy from a day, active burn).
   * @param {ReturnType<typeof openSheet>} parentSheet
   * @param {boolean} voiceSupported
   */
  openMoreWaysSheet(parentSheet, voiceSupported) {
    const row = (action, label, icon) => `
      <button type="button" class="more-ways__row" data-more="${action}">
        <span class="more-ways__icon" aria-hidden="true">${icon}</span>
        <span class="more-ways__label">${label}</span>
        ${chevronRight}
      </button>`;
    const sheet = openSheet({
      title: t("add_food.more_section"),
      body: `<div class="more-ways">
        ${row("note", t("add_food.hero_note"), ICONS.note)}
        ${voiceSupported ? row("voice", t("add_food.voice"), ICONS.voice) : ""}
        ${row("manual", t("add_food.manual"), ICONS.manual)}
        ${row("copy", t("add_food.copy"), ICONS.copy)}
        ${row("active", t("manual_active.title_short"), ICONS.active)}
      </div>`,
    });
    const closeBoth = () => {
      sheet.close();
      parentSheet?.close();
    };
    const on = (action, fn) => sheet.body.querySelector(`[data-more="${action}"]`)?.addEventListener("click", fn);
    on("note", () => {
      closeBoth();
      location.hash = `#/analyze?date=${this.date}&mode=note`;
    });
    on("voice", () => {
      closeBoth();
      this.startVoiceNote();
    });
    on("manual", () => {
      closeBoth();
      location.hash = `#/entry/new?date=${this.date}`;
    });
    on("copy", () => {
      sheet.close();
      this.openCopyFromDaySheet(parentSheet);
    });
    on("active", () => {
      closeBoth();
      this.openManualActiveSheet();
    });
  }

  /**
   * @param {{ deletedName?: string }} [opts] deletedName: the activity just
   *   deleted, shown as a note at the top (a toast would sit under the sheet).
   */
  async openManualActiveSheet(opts = {}) {
    const unit = energyUnitFromPrefs(await prefs.load());
    const all = await loadManualActiveEntries();
    const today = all.filter((e) => e.date === this.date);
    // Design v3 (mockup « Dépense active »): name, the kcal wheel in a card,
    // « Ajouter au budget » tonal, then the day's total and its list card.
    const wheel = wheelColumnHtml({
      label: t("manual_active.kcal_hint"),
      min: energyQuantity(10, unit),
      max: energyQuantity(2000, unit),
      step: Math.max(1, Math.round(energyQuantity(10, unit) / 10) * 10),
      value: energyQuantity(100, unit),
      unit: energyUnitLabel(unit),
    });
    const total = today.reduce((sum, e) => sum + e.calories, 0);
    const dayLabel = new Date(`${this.date}T00:00:00`).toLocaleDateString(undefined, { day: "numeric", month: "short", year: "numeric" });
    const rows = today
      .map(
        (e) => `
      <div class="manual-active-row" data-id="${escapeHtml(e.id)}">
        <button type="button" class="manual-active-row__edit" data-edit="${escapeHtml(e.id)}">
          <span class="manual-active-row__icon" aria-hidden="true">${directionsRun}</span>
          <span class="manual-active-row__name">${escapeHtml(e.name)}</span>
          <span class="manual-active-row__kcal">${formatEnergy(e.calories, unit)}</span>
        </button>
        <button type="button" class="manual-active-row__del" data-del="${escapeHtml(e.id)}" aria-label="${escapeHtml(t("manual_active.delete"))}">${deleteIcon}</button>
      </div>`
      )
      .join("");
    // AvenCals: the phone's watch workouts for this day (sync 1.7), display only.
    const measured = measuredActivityForDay(await loadHealthActivityDays(), this.date);
    const watchHtml = watchWorkoutsHtml(measured, unit);
    const sheet = openSheet({
      title: t("manual_active.title_short"),
      body: `
        ${opts.deletedName ? `<p class="manual-active-deleted" role="status">${escapeHtml(t("manual_active.deleted", { name: opts.deletedName }))}</p>` : ""}
        <p class="add-food-hint">${escapeHtml(t("manual_active.subtitle"))}</p>
        <form class="entry-form manual-active-form" id="manual-active-form">
          <div class="field">
            <label for="active-name">${escapeHtml(t("manual_active.name_hint"))}</label>
            <input id="active-name" name="name" type="text" autocomplete="off" />
          </div>
          <div class="manual-active-wheel">${wheel.html}</div>
          <button type="submit" class="btn btn--tonal btn--block">${addIcon}${escapeHtml(t("manual_active.save"))}</button>
        </form>
        ${
          today.length
            ? `<div class="manual-active-total"><span class="manual-active-total__day">${escapeHtml(dayLabel)}</span><span class="manual-active-total__kcal">${formatEnergy(total, unit)}</span></div>
               <div class="manual-active-list">${rows}</div>`
            : `<p class="add-food-hint">${escapeHtml(t("manual_active.history_empty"))}</p>`
        }
        ${watchHtml}
      `,
    });
    const list = /** @type {HTMLElement|null} */ (sheet.body.querySelector("[data-wheel]"));
    if (list) requestAnimationFrame(() => initWheel(list, wheel.start));
    let editingId = null;
    sheet.body.querySelector("#manual-active-form")?.addEventListener("submit", async (ev) => {
      ev.preventDefault();
      const fd = new FormData(/** @type {HTMLFormElement} */ (ev.target));
      const kcal = energyToKcal(list ? readWheelValue(list) : 0, unit);
      if (!(kcal > 0)) return;
      const name = String(fd.get("name") || "");
      if (editingId) await updateManualActiveEntry(editingId, name, kcal);
      else await addManualActiveEntry(makeManualActiveEntry(this.date, name, kcal));
      sheet.close();
      this.render();
    });
    const note = sheet.body.querySelector(".manual-active-deleted");
    if (note) setTimeout(() => note.remove(), 3000);
    sheet.body.querySelectorAll("[data-del]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        const entry = today.find((e) => e.id === btn.getAttribute("data-del"));
        if (!entry) return;
        sheet.close();
        const ok = await openConfirm({
          title: t("manual_active.delete_title", { name: entry.name }),
          message: t("manual_active.delete_message"),
          confirmLabel: t("action.delete"),
          danger: true,
        });
        if (!ok) {
          this.openManualActiveSheet();
          return;
        }
        await deleteManualActiveEntry(entry.id);
        this.render();
        this.openManualActiveSheet({ deletedName: entry.name });
      });
    });
    sheet.body.querySelectorAll("[data-edit]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const id = btn.getAttribute("data-edit");
        const entry = today.find((e) => e.id === id);
        if (!entry) return;
        editingId = id;
        const nameEl = sheet.body.querySelector("#active-name");
        if (nameEl instanceof HTMLInputElement) nameEl.value = entry.name;
        if (list) setWheelValue(list, energyQuantity(entry.calories, unit));
      });
    });
  }

  openProgressiveMealSheet(appPrefs) {
    const unit = energyUnitFromPrefs(appPrefs);
    const draft = getProgressiveMeal();
    if (!draft || draft.items.length === 0) return;
    const totals = draftTotals(draft);
    const mealOptions = MEAL_ORDER.map(
      (m) =>
        `<option value="${m}" ${draft.mealType === m ? "selected" : ""}>${escapeHtml(t(`meal.${m}`))}</option>`
    ).join("");
    const rows = draft.items
      .map((item) => {
        // Same echo rule as saved rows (Codeberg #65): pending items keep
        // their analyzed unit when resolvable, else today's grams text.
        const serving = servingEchoText(item.analysis);
        return `
        <div class="progressive-meal-row sheet-row" data-item-id="${escapeAttr(item.id)}">
          <div class="progressive-meal-row__text">
            <span>${formatEnergy(Math.round(item.analysis.calories), unit)}${
          serving != null
            ? ` · ${escapeHtml(serving)}`
            : item.analysis.quantityG != null
              ? ` · ${Math.round(item.analysis.quantityG)} g`
              : ""
        }</span>
          </div>
          <button type="button" class="btn btn--ghost btn--sm" data-remove-item aria-label="${escapeAttr(t("progressive_meal.remove"))}">${closeIcon}</button>
        </div>`;
      })
      .join("");

    let openAddFoodOnClose = false;
    const sheet = openSheet({
      title: t("progressive_meal.title"),
      body: `
        <form class="entry-form" id="progressive-meal-form">
          <div class="field">
            <label for="pm-name">${escapeHtml(t("progressive_meal.name_placeholder"))}</label>
            <input id="pm-name" name="name" type="text" value="${escapeAttr(draft.name)}" placeholder="${escapeAttr(t("progressive_meal.name_placeholder"))}" />
            <p class="add-food-hint" id="pm-name-hint">${escapeHtml((draft.name || "").trim() ? t("progressive_meal.name_hint_named") : t("progressive_meal.name_hint_empty"))}</p>
          </div>
          <p class="add-food-hint">${escapeHtml(t("progressive_meal.ingredient_count", { count: String(draft.items.length) }))}</p>
          <div class="field">
            <label for="pm-meal">${escapeHtml(t("progressive_meal.meal_label"))}</label>
            <select id="pm-meal" name="mealType">${mealOptions}</select>
          </div>
          <div class="progressive-meal-list">${rows}</div>
          <div class="progressive-meal-totals">
            <p class="add-food-hint">${escapeHtml(t("progressive_meal.totals"))}</p>
            <p><strong>${formatEnergy(Math.round(totals.calories), unit)}</strong></p>
            <p>${Math.round(totals.proteinG)}P · ${Math.round(totals.carbsG)}C · ${Math.round(totals.fatG)}F</p>
          </div>
          <div class="btn-row">
            <button type="button" class="btn btn--primary" data-pm-log>${escapeHtml((draft.name || "").trim() ? t("progressive_meal.log") : t("progressive_meal.log_items"))}</button>
            <button type="button" class="btn btn--ghost" data-pm-add>${escapeHtml(t("progressive_meal.add_another"))}</button>
          </div>
          <button type="button" class="btn btn--danger" data-pm-discard>${escapeHtml(t("progressive_meal.discard"))}</button>
        </form>
      `,
      onClose: () => {
        if (openAddFoodOnClose) {
          openAddFoodOnClose = false;
          void this.openAddFoodSheet(appPrefs);
        }
      },
    });

    const syncMeta = () => {
      const nameInput = /** @type {HTMLInputElement|null} */ (sheet.body.querySelector("#pm-name"));
      const mealSel = /** @type {HTMLSelectElement|null} */ (sheet.body.querySelector("#pm-meal"));
      const named = Boolean((nameInput?.value ?? "").trim());
      updateProgressiveMealMeta(nameInput?.value ?? "", mealSel?.value || draft.mealType);
      const hint = sheet.body.querySelector("#pm-name-hint");
      if (hint) {
        hint.textContent = named ? t("progressive_meal.name_hint_named") : t("progressive_meal.name_hint_empty");
      }
      const logBtn = sheet.body.querySelector("[data-pm-log]");
      if (logBtn) {
        logBtn.textContent = named ? t("progressive_meal.log") : t("progressive_meal.log_items");
      }
    };

    sheet.body.querySelector("#pm-name")?.addEventListener("input", syncMeta);
    sheet.body.querySelector("#pm-name")?.addEventListener("change", syncMeta);
    sheet.body.querySelector("#pm-meal")?.addEventListener("change", syncMeta);

    sheet.body.querySelectorAll("[data-remove-item]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const row = btn.closest("[data-item-id]");
        const id = row?.getAttribute("data-item-id");
        if (!id) return;
        removeProgressiveMealItem(id);
        sheet.close();
        if (hasProgressiveMealItems()) {
          setShowProgressiveMealSheet(true);
          this.openProgressiveMealSheet(appPrefs);
        } else {
          this.render();
        }
      });
    });

    sheet.body.querySelector("[data-pm-log]")?.addEventListener("click", async () => {
      syncMeta();
      const current = getProgressiveMeal();
      if (!current || current.items.length === 0) return;
      const now = new Date();
      const time = `${String(now.getHours()).padStart(2, "0")}:${String(now.getMinutes()).padStart(2, "0")}`;
      const built = progressiveMealToFoodEntries(current, { date: this.date, time });
      for (const entry of built) {
        await foodEntries.put(entry);
      }
      discardProgressiveMeal();
      sheet.close();
      this.render();
    });

    sheet.body.querySelector("[data-pm-add]")?.addEventListener("click", () => {
      syncMeta();
      openAddFoodOnClose = true;
      sheet.close();
    });

    sheet.body.querySelector("[data-pm-discard]")?.addEventListener("click", () => {
      discardProgressiveMeal();
      sheet.close();
      this.render();
    });
  }

  async startVoiceNote() {
    const { openVoiceCaptureSheet } = await import("../lib/ui/voice-capture.js");
    const sheet = await openVoiceCaptureSheet({
      onResult: (text) => {
        location.hash = `#/analyze?date=${this.date}&mode=note&prefill=${encodeURIComponent(text)}`;
      },
      onCancel: () => {},
    });
    if (!sheet) {
      showToast(t("diary.voice_unsupported"));
    }
  }

  /**
   * @param {ReturnType<typeof openSheet>} parentSheet
   * @param {Awaited<ReturnType<typeof prefs.load>>} appPrefs
   * @param {"RECENTS"|"FREQUENT"|"FAVORITES"|"RECIPES"} [initialSegment]
   */
  /**
   * The saved-food lists (Recents with its search, Frequent, Favorites,
   * Recipes). Opens its own sheet, or with `embed` paints into `embed.root`
   * of a host sheet (the Add food sheet): the host owns the search field and
   * drives it through the returned `setQuery`.
   * @param {ReturnType<typeof openSheet>|null} parentSheet
   * @param {any} appPrefs
   * @param {string} [initialSegment]
   * @param {{ sheet: ReturnType<typeof openSheet>, root: HTMLElement }} [embed]
   * @returns {Promise<{ setQuery: (q: string) => void }>}
   */
  async openSavedMealsSheet(parentSheet, appPrefs, initialSegment, embed) {
    const unit = energyUnitFromPrefs(appPrefs);
    let segment = initialSegment || appPrefs.lastSavedMealsSegment || "RECENTS";
    const sortPref = appPrefs.lastSavedMealsSort;
    /** @type {"recent"|"name"|"size"} */
    let recentsSort = sortPref === "name" || sortPref === "size" ? sortPref : "recent";
    let recentsQuery = "";
    /** @type {import('../lib/chompass-core/models.js').FoodEntry[] | null} */
    let recentsCache = null;
    const sheet =
      embed?.sheet ??
      openSheet({
        title: t("diary.saved_meals"),
        body: `<div class="saved-meals" data-saved-root><p class="empty-state">${t("diary.loading")}</p></div>`,
      });
    const searching = () => !!embed && recentsQuery.trim() !== "";

    // AvenCals: the Recents search also finds products on Open Food Facts by
    // name, listed below your own foods; a pick opens the entry form like a
    // scanned barcode.
    const paintOff = () => {
      paintSearchState(sheet.body, recentsQuery, off.isLoading());
      const box = sheet.body.querySelector("[data-off-results]");
      if (!box) return;
      const block = off.html(unit);
      box.innerHTML = block;
      const empty = sheet.body.querySelector("p.empty-state[data-saved-list]");
      if (empty) /** @type {HTMLElement} */ (empty).hidden = !!block;
      off.bind(box, (product) => {
        sheet.close();
        parentSheet?.close();
        const prefill = { ...product, mealType: guessMealTypeFromPrefs(appPrefs), source: "barcode" };
        location.hash = `#/entry/new?date=${encodeURIComponent(this.date)}&prefill=${encodeURIComponent(JSON.stringify(prefill))}`;
      });
    };
    const off = createOffSearch(paintOff);

    const tabsHtml = () => `
        <div class="saved-tabs seg" role="tablist">
          ${["RECENTS", "FREQUENT", "FAVORITES", "RECIPES"]
            .map(
              (s) =>
                `<button type="button" role="tab" data-seg="${s}" aria-selected="${segment === s}">${t(SEGMENT_LABELS[s] ?? s)}</button>`,
            )
            .join("")}
        </div>`;

    const recentsMapped = (list) =>
      sortHistoryTemplates(filterHistoryTemplates(list, recentsQuery), recentsSort).map((e) => ({
        label: e.name,
        kcal: formatEnergy(Math.round(e.calories), unit),
        meta: `${Math.round(e.proteinG)}P / ${Math.round(e.carbsG)}C / ${Math.round(e.fatG)}F · ${Number(e.quantityG) > 0 ? formatGrams(e.quantityG) : t("food.no_weight")}`,
        entry: e,
      }));

    /** Rows the quick-add buttons point at, by index (embedded lists only). */
    /** @type {import('../lib/chompass-core/models.js').FoodEntry[]} */
    let quickEntries = [];
    const foodRowsHtml = (rows, listAttr = "") => {
      if (embed) quickEntries = rows.map((r) => r.entry);
      return rows.length
        ? `<div class="recents-list sheet-recents"${listAttr}>
                ${rows
                  .map(
                    (r, i) => `
                  <div class="saved-row">
                    <button type="button" class="saved-row__main" data-prefill='${escapeAttr(JSON.stringify(toPrefill(r.entry)))}'${r.entry.recipeId ? ` data-recipe-ref="${escapeAttr(r.entry.recipeId)}"` : ""}>
                      ${foodThumb(r.entry.emoji)}
                      <span class="saved-row__text">
                        <strong>${escapeHtml(r.label)}</strong>
                        <span class="recents-meta"><span class="food-kcal">${escapeHtml(r.kcal)}</span> · ${escapeHtml(r.meta)}</span>
                      </span>
                    </button>
                    ${
                      r.favEditId
                        ? `<button type="button" class="saved-row__edit" data-edit-favorite="${escapeAttr(r.favEditId)}" aria-label="${t("diary.edit_saved_food")}" title="${t("diary.edit_saved_food")}">${editIcon}</button>`
                        : ""
                    }
                    ${
                      embed
                        ? `<button type="button" class="saved-row__add" data-quick-add="${i}" aria-label="${escapeAttr(`${t("a11y.add_food")}, ${r.label}`)}">${addCircle}</button>`
                        : ""
                    }
                  </div>`,
                  )
                  .join("")}
              </div>`
        : `<p class="empty-state empty-state--inline"${listAttr}>${t("diary.nothing")}</p>`;
    };

    const bindPrefills = (root) => {
      root.querySelectorAll("[data-quick-add]").forEach((btn) => {
        btn.addEventListener("click", async () => {
          const entry = quickEntries[Number(btn.getAttribute("data-quick-add"))];
          if (!entry) return;
          sheet.close();
          parentSheet?.close();
          // A row logged from a still-saved recipe opens that recipe's review.
          const recipe = entry.recipeId ? (await listRecipes()).find((r) => r.id === entry.recipeId) : null;
          if (recipe) {
            openRecipeReview({ recipe, appPrefs, date: this.date, onLogged: () => this.render() });
            return;
          }
          const now = new Date();
          const time = `${String(now.getHours()).padStart(2, "0")}:${String(now.getMinutes()).padStart(2, "0")}`;
          await foodEntries.put(duplicatedForLogging(entry, this.date, time, guessMealTypeFromPrefs(appPrefs)));
          this.render();
        });
      });
      root.querySelectorAll("[data-prefill]").forEach((btn) => {
        btn.addEventListener("click", async () => {
          const raw = btn.getAttribute("data-prefill");
          if (!raw) return;
          // AvenCals: a row logged from a still-saved recipe opens its review.
          const recipeRef = btn.getAttribute("data-recipe-ref");
          const recipe = recipeRef ? (await listRecipes()).find((r) => r.id === recipeRef) : null;
          if (recipe) {
            sheet.close();
            parentSheet?.close();
            openRecipeReview({ recipe, appPrefs, date: this.date, onLogged: () => this.render() });
            return;
          }
          const prefill = JSON.parse(raw);
          sheet.close();
          parentSheet?.close();
          location.hash = `#/entry/new?date=${this.date}&fromSaved=1&prefill=${encodeURIComponent(JSON.stringify(prefill))}`;
        });
      });
    };

    const paintRecentsList = (root) => {
      const html = foodRowsHtml(recentsMapped(recentsCache ?? []), ` data-saved-list`);
      const existing = root.querySelector("[data-saved-list]");
      if (existing) existing.outerHTML = html;
      bindPrefills(root);
    };

    const renderTab = async () => {
      const root = embed?.root ?? sheet.body.querySelector("[data-saved-root]");
      if (!root) return;
      if (searching()) {
        // Searching from the host field: your own matches, then the databases;
        // the tabs come back when the field is cleared (mockup).
        if (!recentsCache) recentsCache = await historyTemplates();
        root.innerHTML = `
          <p class="add-food-sec">${t("add_food.hero_recents")}</p>
          ${foodRowsHtml(recentsMapped(recentsCache), ` data-saved-list`)}
          <div class="recents-list sheet-recents" data-off-results></div>`;
        paintOff();
        bindPrefills(root);
        return;
      }
      /** @type {Array<{label: string, kcal: string, meta: string, entry: import('../lib/chompass-core/models.js').FoodEntry, count?: number, favEditId?: string}>} */
      let rows = [];
      if (segment === "RECENTS") {
        if (!recentsCache) recentsCache = await historyTemplates();
        rows = recentsMapped(recentsCache);
      } else if (segment === "FREQUENT") {
        rows = (await frequentFoodGroups(90)).map((g) => ({
          label: g.template.name,
          kcal: formatEnergy(Math.round(g.template.calories), unit),
          meta: `${g.count}×`,
          entry: g.template,
          count: g.count,
        }));
      } else if (segment === "FAVORITES") {
        rows = (await listFavorites()).map((e) => ({
          label: e.name,
          kcal: formatEnergy(Math.round(e.calories), unit),
          meta: `${Math.round(e.proteinG)}P / ${Math.round(e.carbsG)}C / ${Math.round(e.fatG)}F · ${Number(e.quantityG) > 0 ? formatGrams(e.quantityG) : t("food.no_weight")}`,
          entry: e,
          favEditId: e.id,
        }));
      } else {
        const recipeList = await listRecipes();
        // AvenCals: create / edit (✎) recipes here; tapping one opens the
        // review sheet (grams per ingredient, meal) before logging.
        root.innerHTML = `
          ${tabsHtml()}
          <div class="recipe-tab-actions">
            <button type="button" class="btn btn--tonal btn--sm" data-recipe-new>${addIcon}${t("recipe.new")}</button>
          </div>
          ${
            recipeList.length
              ? `<div class="recents-list sheet-recents">
                  ${recipeList
                    .map(
                      (r) => `
                    <div class="saved-row">
                      <button type="button" class="saved-row__main" data-recipe-id="${escapeAttr(r.id)}">
                        ${foodThumb(r.emoji || "🍲")}
                        <span class="saved-row__text">
                          <strong>${escapeHtml(r.name)}</strong>
                          <span class="recents-meta">${t("diary.recipe_ingredients_kcal", { count: r.ingredients.length, kcal: formatNumber(energyQuantity(Math.round(recipeTotals(r).calories), unit)), unit: energyUnitLabel(unit) })}</span>
                        </span>
                      </button>
                      <button type="button" class="saved-row__edit" data-recipe-duplicate="${escapeAttr(r.id)}" aria-label="${escapeAttr(t("recipe.duplicate"))}" title="${escapeAttr(t("recipe.duplicate"))}">${contentCopy}</button>
                      <button type="button" class="saved-row__edit" data-recipe-edit="${escapeAttr(r.id)}" aria-label="${escapeAttr(t("recipe.edit"))}" title="${escapeAttr(t("recipe.edit"))}">${editIcon}</button>
                    </div>`,
                    )
                    .join("")}
                </div>`
              : `<p class="empty-state empty-state--inline">${t("diary.no_recipes")}</p>`
          }`;
        root.querySelectorAll("[data-seg]").forEach((btn) => {
          btn.addEventListener("click", async () => {
            segment = /** @type {any} */ (btn.getAttribute("data-seg"));
            await prefs.save({ lastSavedMealsSegment: segment });
            renderTab();
          });
        });
        const openReview = (/** @type {any} */ recipe) =>
          openRecipeReview({ recipe, appPrefs, date: this.date, onLogged: () => this.render() });
        root.querySelectorAll("[data-recipe-id]").forEach((btn) => {
          btn.addEventListener("click", async () => {
            const id = btn.getAttribute("data-recipe-id");
            const all = await listRecipes();
            const recipe = all.find((r) => r.id === id);
            if (!recipe) return;
            sheet.close();
            parentSheet?.close();
            openReview(recipe);
          });
        });
        const openEditor = (/** @type {any} */ recipe, /** @type {boolean} */ isNew) =>
          openRecipeEditor({
            recipe,
            isNew,
            appPrefs,
            onChanged: () => renderTab(),
            onLog: (r) => {
              sheet.close();
              parentSheet?.close();
              openReview(r);
            },
          });
        root.querySelector("[data-recipe-new]")?.addEventListener("click", () =>
          openEditor(newRecipe(guessMealTypeFromPrefs(appPrefs)), true),
        );
        // AvenCals: duplicate straight from the list (was only at the bottom of
        // the editor); the copy opens in the editor to rename / tweak it.
        root.querySelectorAll("[data-recipe-duplicate]").forEach((btn) => {
          btn.addEventListener("click", async () => {
            const id = btn.getAttribute("data-recipe-duplicate");
            const recipe = (await listRecipes()).find((r) => r.id === id);
            if (!recipe) return;
            const copy = duplicateRecipe(recipe, t("recipe.copy_name", { name: recipe.name }));
            await saveRecipe(copy);
            await renderTab();
            openEditor(copy, false);
          });
        });
        root.querySelectorAll("[data-recipe-edit]").forEach((btn) => {
          btn.addEventListener("click", async () => {
            const id = btn.getAttribute("data-recipe-edit");
            const recipe = (await listRecipes()).find((r) => r.id === id);
            if (recipe) openEditor(recipe, false);
          });
        });
        return;
      }

      const recentsChrome =
        segment === "RECENTS" && !embed
          ? `${searchBoxHtml({ attrs: "data-saved-search", placeholder: t("saved_meals.search_placeholder"), value: recentsQuery, extraClass: "saved-meals-search" })}
        <div class="saved-sort seg" role="group">
          ${["recent", "name", "size"]
            .map(
              (s) =>
                `<button type="button" data-sort="${s}" aria-pressed="${recentsSort === s}">${t(`saved_meals.sort_${s}`)}</button>`,
            )
            .join("")}
        </div>`
          : "";

      root.innerHTML = `
        ${tabsHtml()}
        ${recentsChrome}
        ${foodRowsHtml(rows, segment === "RECENTS" ? ` data-saved-list` : "")}
        ${segment === "RECENTS" ? `<div class="recents-list sheet-recents" data-off-results></div>` : ""}`;
      if (segment === "RECENTS") paintOff();

      root.querySelectorAll("[data-seg]").forEach((btn) => {
        btn.addEventListener("click", async () => {
          segment = /** @type {any} */ (btn.getAttribute("data-seg"));
          await prefs.save({ lastSavedMealsSegment: segment });
          renderTab();
        });
      });
      bindPrefills(root);
      const searchInput = /** @type {HTMLInputElement|null} */ (root.querySelector("[data-saved-search]"));
      const onQuery = () => {
        recentsQuery = searchInput?.value ?? "";
        off.schedule(recentsQuery);
        paintRecentsList(root);
        paintOff();
      };
      searchInput?.addEventListener("input", onQuery);
      bindSearchClear(root, onQuery);
      root.querySelectorAll("[data-sort]").forEach((btn) => {
        btn.addEventListener("click", async () => {
          const next = btn.getAttribute("data-sort");
          if (next !== "recent" && next !== "name" && next !== "size") return;
          recentsSort = next;
          await prefs.save({ lastSavedMealsSort: recentsSort });
          root.querySelectorAll("[data-sort]").forEach((el) => {
            el.setAttribute("aria-pressed", el.getAttribute("data-sort") === recentsSort ? "true" : "false");
          });
          paintRecentsList(root);
        });
      });
      // Codeberg #66: edit the saved food itself (library semantics) instead
      // of only prefilling a new diary row.
      root.querySelectorAll("[data-edit-favorite]").forEach((btn) => {
        btn.addEventListener("click", () => {
          const id = btn.getAttribute("data-edit-favorite");
          if (!id) return;
          sheet.close();
          parentSheet?.close();
          location.hash = `#/entry/favorite/${id}`;
        });
      });
    };

    await renderTab();
    return {
      setQuery: (q) => {
        const was = searching();
        recentsQuery = q;
        off.schedule(recentsQuery);
        if (was !== searching()) {
          renderTab();
          return;
        }
        const root = embed?.root;
        if (root && searching()) {
          paintRecentsList(root);
          paintOff();
        }
      },
    };
  }

  /** @param {ReturnType<typeof openSheet>} parentSheet */
  async openCopyFromDaySheet(parentSheet) {
    const all = await foodEntries.all();
    const dates = [...new Set(all.map((e) => e.date))].filter((d) => d !== this.date).sort().reverse().slice(0, 60);
    const sheet = openSheet({
      title: t("add_food.copy"),
      body: dates.length
        ? `<div class="recents-list sheet-recents">
            ${dates
              .map(
                (d) =>
                  `<button type="button" data-copy-date="${d}"><strong>${escapeHtml(d)}</strong><br/><span class="recents-meta">${t("diary.tap_to_choose")}</span></button>`
              )
              .join("")}
          </div>`
        : `<p class="empty-state empty-state--inline">${t("diary.no_other_days")}</p>`,
    });
    sheet.body.querySelectorAll("[data-copy-date]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        const date = btn.getAttribute("data-copy-date");
        if (!date) return;
        const dayEntries = await foodEntries.byDate(date);
        void this.openCopySelectSheet(parentSheet, dayEntries);
      });
    });
  }

  /**
   * @param {ReturnType<typeof openSheet>} parentSheet
   * @param {import('../lib/chompass-core/models.js').FoodEntry[]} dayEntries
   */
  async openCopySelectSheet(parentSheet, dayEntries) {
    const unit = energyUnitFromPrefs(await prefs.load());
    const sheet = openSheet({
      title: t("diary.select_foods"),
      body: `
        <div class="copy-select">
          ${dayEntries
            .map(
              (e) => `
            <label class="copy-select__row sheet-row">
              <input type="checkbox" data-copy-id="${e.id}" checked />
              <span><strong>${escapeHtml(e.name)}</strong><br/><span class="recents-meta">${formatEnergy(Math.round(e.calories), unit)} · ${mealLabel(e.mealType)}</span></span>
            </label>`
            )
            .join("")}
        </div>
        <div class="sheet__bar">
          <button type="button" class="btn btn--primary" data-copy-confirm>${t("diary.copy_to_today")}</button>
        </div>`,
    });
    sheet.body.querySelector("[data-copy-confirm]")?.addEventListener("click", async () => {
      const ids = [...sheet.body.querySelectorAll("[data-copy-id]:checked")].map((el) => el.getAttribute("data-copy-id"));
      const meal = guessMealTypeFromPrefs(await prefs.load());
      for (const e of dayEntries.filter((x) => ids.includes(x.id))) {
        await foodEntries.put(duplicatedForLogging(e, this.date, undefined, meal));
      }
      sheet.close();
      parentSheet?.close();
      this.render();
    });
  }

  /** @param {import('../lib/chompass-core/models.js').FoodEntry[]} entries */
  async shareEntries(entries) {
    const text = mealShareText(entries);
    try {
      if (navigator.share) {
        await navigator.share({ text, title: t("diary.share_title") });
        return;
      }
    } catch {
      /* fall through */
    }
    try {
      await navigator.clipboard.writeText(text);
      showToast(t("diary.share_copied"));
    } catch {
      showToast(t("diary.share_failed"));
    }
  }

  async customWater() {
    const raw = await openInput({
      title: t("diary.add_water"),
      label: t("diary.amount"),
      value: "200",
      unit: "ml",
      inputMode: "numeric",
      type: "number",
      confirmLabel: t("diary.add"),
    });
    if (raw == null) return;
    const ml = Number(raw);
    if (ml > 0) await this.addWater(ml);
  }

  /**
   * @param {{id: string, date: string, amountMl: number}[]} waterLogs
   */
  async undoLastWater(waterLogs) {
    if (!waterLogs.length) return;
    const last = waterLogs[waterLogs.length - 1];
    await water.delete(last.id);
    showToast(t("diary.removed_ml", { amount: last.amountMl }));
    this.render();
  }

  /**
   * Day note (Codeberg #58a): save the textarea for the selected day. A blank
   * note clears the day (mirrors Android NotesRepository.setNote). The id is
   * deterministic from the date so merges collapse to last-write-wins.
   */
  async saveDailyNote() {
    const input = /** @type {HTMLTextAreaElement|null} */ (this.querySelector("[data-note-input]"));
    const text = (input?.value ?? "").trim();
    const id = dailyNoteIdFor(this.date);
    if (!text) {
      await dailyNotes.delete(id);
    } else {
      await dailyNotes.put({ id, date: this.date, text: text.slice(0, 1000) });
    }
    this._noteEditing = false;
    this.render();
  }

  /** Removes the selected day's note. */
  async clearDailyNote() {
    await dailyNotes.delete(dailyNoteIdFor(this.date));
    this._noteEditing = false;
    this.render();
  }

  /**
   * Day or meal-slot nutrition detail — Android NutritionDetailSheet parity.
   * @param {import('../lib/chompass-core/models.js').FoodEntry[]} entries
   * @param {ReturnType<typeof dailyTargets>|null} targets
   * @param {import('../lib/db.js').OptionalNutrientGoals} optionalGoals
   * @param {string} [title]
   * @param {number} [trackerCaffeineMg]
   */
  openNutritionDetail(entries, targets, optionalGoals, title, trackerCaffeineMg = 0) {
    const fmt = (v) => (v === 0 ? "—" : v.toFixed(1));
    const unit = energyUnitFromPrefs(this._appPrefs);
    const cal = entries.reduce((s, e) => s + e.calories, 0);
    const macroRows = [
      ["kcal", t("diary.calories"), energyQuantity(cal, unit), energyQuantity(targets?.calories ?? 0, unit), energyUnitLabel(unit)],
      ["protein", t("onboarding.plan.protein"), sumNutrient(entries, "proteinG"), targets?.proteinG ?? 0, "g"],
      ["carbs", t("onboarding.plan.carbs"), sumNutrient(entries, "carbsG"), targets?.carbsG ?? 0, "g"],
      ["fat", t("onboarding.plan.fat"), sumNutrient(entries, "fatG"), targets?.fatG ?? 0, "g"],
    ];
    /**
     * R23 under a macro or the sugar row: "X g left", "X g over" in `error`
     * with its icon, or a `success` check (same line as the Home macros).
     * @param {number} value @param {number} goal @param {string} unitLabel @param {boolean} [floor]
     */
    const statusLine = (value, goal, unitLabel, floor = false) => {
      const status = macroLineStatus(value, goal, floor);
      const html = macroStatusHtml(status, unitLabel);
      return html ? `<span class="nutrition-detail__status is-${status.kind}">${html}</span>` : "";
    };
    const microRows = NUTRITION_DETAIL_MICROS.map((def) => {
      const value = def.key === "caffeineMg"
        ? sumNutrient(entries, def.key) + trackerCaffeineMg
        : sumNutrient(entries, def.key);
      const goal = def.displayOnly ? null : nutrientGoal(def.key, targets, optionalGoals);
      return { def, value, goal };
    });
    /** Constituent rows across the scoped entries (Codeberg #86). */
    const constituents = entries.flatMap((e) => e.constituents ?? []);
    /** Same expandable micros+% block as the entry-form constituent rows. */
    const constituentMicrosHtml = (c) => {
      // #86 Android parity: normalize (string/negative/oversized) at render and
      // always print a present value, including 0.0 — the meal-level em-dash
      // for zero applies to meal totals only, not ingredient rows.
      const present = NUTRITION_DETAIL_MICROS
        .map((def) => ({ def, value: microOrNull(/** @type {Record<string, unknown>} */ (c)[def.key]) }))
        .filter((m) => m.value != null);
      if (!present.length) return "";
      const items = present
        .map(({ def, value }) => {
          const goal = nutrientGoal(def.key, targets, optionalGoals);
          const percent = nutritionGoalPercent(/** @type {number} */ (value), goal);
          const pct = percent != null ? ` (${percent}%)` : "";
          return `
            <li class="nutrition-detail__row">
              <span class="nutrition-detail__label">${def.label}</span>
              <span class="nutrition-detail__value">${/** @type {number} */ (value).toFixed(1)} ${def.unit}</span>
              <span class="nutrition-detail__goal">${pct}</span>
            </li>`;
        })
        .join("");
      return `
        <details class="nutrition-detail__micros">
          <summary>${t("diary.detailed_nutrition")}</summary>
          <ul class="nutrition-detail__list">${items}</ul>
        </details>`;
    };

    const sheet = openSheet({
      title: title || t("diary.nutrition_detail"),
      body: `
        <section class="nutrition-detail">
          <h3 class="nutrition-detail__heading">${t("diary.macros")}</h3>
          <ul class="nutrition-detail__list">
            ${macroRows
              .map(([key, label, value, goal, rowUnit]) => {
                const v = /** @type {number} */ (value);
                const g = /** @type {number} */ (goal);
                const percent = nutritionGoalPercent(v, g);
                return `
              <li class="nutrition-detail__row nutrition-detail__row--${key}">
                <span class="nutrition-detail__label">${label}</span>
                <span class="nutrition-detail__value">${Math.round(v)} ${rowUnit}</span>
                <span class="nutrition-detail__goal">${nutritionGoalText(g, percent)}</span>
                ${key === "kcal" ? "" : statusLine(v, g, String(rowUnit), key === "fat")}
              </li>`;
              })
              .join("")}
          </ul>
          <h3 class="nutrition-detail__heading">${t("diary.detailed_nutrition")}</h3>
          <ul class="nutrition-detail__list">
            ${microRows
              .map(({ def, value, goal }) => {
                const percent = goal != null && goal > 0 ? nutritionGoalPercent(value, goal) : null;
                const goalText = goal != null && goal > 0 ? nutritionGoalText(goal, percent) : "";
                return `
              <li class="nutrition-detail__row">
                <span class="nutrition-detail__label">${def.label}</span>
                <span class="nutrition-detail__value">${fmt(value)} ${def.unit}</span>
                <span class="nutrition-detail__goal">${goalText}</span>
                ${def.key === "sugarG" && goal != null && goal > 0 ? statusLine(value, goal, def.unit) : ""}
              </li>`;
              })
              .join("")}
          </ul>
          ${
            constituents.length
              ? `
          <h3 class="nutrition-detail__heading">${t("entry.constituents.title")}</h3>
          <p class="nutrition-detail__note">${t("entry.constituents.estimates_note")}</p>
          <ul class="nutrition-detail__list">
            ${constituents
              .map(
                (c) => `
              <li class="nutrition-detail__row nutrition-detail__row--stacked">
                <span class="nutrition-detail__label">${escapeHtml(c.name)}${Number(c.servingSizeGrams) > 0 ? ` · ${escapeHtml(formatGrams(c.servingSizeGrams))}` : ""}</span>
                <span class="nutrition-detail__value">${escapeHtml(
                  t("entry.constituents.macros", {
                    calories: formatNumber(energyQuantity(Math.round(c.calories), unit)),
                    unit: energyUnitLabel(unit),
                    protein: formatQuantity(c.proteinG),
                    carbs: formatQuantity(c.carbsG),
                    fat: formatQuantity(c.fatG),
                  }),
                )}</span>
                ${constituentMicrosHtml(c)}
              </li>`,
              )
              .join("")}
          </ul>`
              : ""
          }
        </section>`,
    });
    void sheet;
  }

  async addWater(amountMl) {
    await water.put({ id: crypto.randomUUID(), date: this.date, amountMl });
    this.render();
  }

  // -- Intermittent fasting timer (local-only, mirrors the Android tracker) --

  /** Starts a new fast (no-op when one is already running). */
  async fastingStart() {
    const p = await prefs.load();
    if (p.fastingStartedAt != null) return;
    await prefs.save({ fastingStartedAt: Date.now(), fastingGoalNotified: false, fastingAutoStarted: false });
    this.render();
  }

  /** Ends the running fast, recording it as the last completed fast. */
  async fastingStop() {
    const p = await prefs.load();
    if (p.fastingStartedAt == null) return;
    await prefs.save({
      fastingStartedAt: null,
      fastingLastEndedAt: Date.now(),
      fastingLastFastStartedAt: p.fastingStartedAt,
      fastingGoalNotified: false,
      fastingAutoStarted: false,
    });
    this.render();
  }

  /**
   * Auto-cycle catch-up (PWA has no background alarms, so the minute ticker
   * drives the transitions while the page is open — same heal as Android's
   * FastingAutoPlanner). Returns true when a transition ran.
   */
  async fastingHeal() {
    const p = await prefs.load();
    if (p.showFasting !== true || p.fastingAutoWindows !== true) return false;
    const goal = p.fastingGoalHours ?? 0;
    // The cycle needs a goal length: without it an auto fast could never end.
    if (goal <= 0) return false;
    const now = Date.now();
    if (p.fastingStartedAt != null) {
      if (goal > 0 && now - p.fastingStartedAt >= goal * 3_600_000) {
        await prefs.save({
          fastingStartedAt: null,
          fastingLastEndedAt: p.fastingStartedAt + goal * 3_600_000,
          fastingLastFastStartedAt: p.fastingStartedAt,
          fastingGoalNotified: false,
          fastingAutoStarted: false,
        });
        return true;
      }
      return false;
    }
    // Schedule catch-up (mirrors Android heal): the auto-start was missed
    // when the last stop happened before the most recent start time and no
    // fast is running; start at the scheduled instant to stay on the clock.
    // A user who stopped eating *after* the start time is still in their
    // eating phase and waits for the next one; a fresh user (no history) is
    // opted into the self-driving cycle by enabling Auto fast windows, so the
    // fast picks up from the scheduled start too.
    const hour = p.fastingStartHour ?? 20;
    const minute = p.fastingStartMinute ?? 0;
    const todayT = nextFastStartMillis(hour, minute, now);
    const scheduled = now >= todayT ? todayT : todayT - 24 * 60 * 60_000;
    const lastEnded = p.fastingLastEndedAt;
    if ((lastEnded == null || lastEnded < scheduled) && now >= scheduled) {
      await prefs.save({ fastingStartedAt: scheduled, fastingGoalNotified: false, fastingAutoStarted: true });
      return true;
    }
    return false;
  }

  /** @param {string} kind */
  async addNicotine(kind) {
    await nicotine.put({ id: crypto.randomUUID(), date: this.date, kind, count: 1, mg: null });
    this.render();
  }

  async customNicotine() {
    // Android NicotineViews add sheet: count wheel (1-20) + optional mg wheel (0-30).
    const picked = await openWheelDialog({
      title: t("diary.add_nicotine"),
      confirmLabel: t("diary.add"),
      cancelLabel: t("action.cancel"),
      fields: [
        { label: t("diary.count"), value: 1, min: 1, max: 20 },
        { label: t("diary.nicotine_mg_optional"), value: 0, min: 0, max: 30, unit: "mg" },
      ],
    });
    if (!picked) return;
    const [count, mg] = picked;
    if (count > 0) {
      await nicotine.put({ id: crypto.randomUUID(), date: this.date, kind: "other", count, mg: mg > 0 ? mg : null });
      this.render();
    }
  }

  /**
   * @param {{id: string, date: string, count?: number}[]} nicotineLogs
   */
  async undoLastNicotine(nicotineLogs) {
    if (!nicotineLogs.length) return;
    const last = nicotineLogs[nicotineLogs.length - 1];
    await nicotine.delete(last.id);
    showToast(t("diary.removed_count", { count: last.count ?? 1 }));
    this.render();
  }

  /** @param {string} kind */
  async addCaffeine(kind) {
    const mg = CAFFEINE_KIND_MG[kind] ?? 0;
    if (mg <= 0) return;
    await caffeine.put({ id: crypto.randomUUID(), date: this.date, kind, mg });
    this.render();
  }

  async customCaffeine() {
    // Android CaffeineViews add sheet: mg wheel 0-500, step 5.
    const picked = await openWheelDialog({
      title: t("diary.add_caffeine"),
      confirmLabel: t("diary.add"),
      cancelLabel: t("action.cancel"),
      fields: [{ label: t("diary.caffeine_mg"), value: 95, min: 0, max: 500, step: 5, unit: "mg" }],
    });
    if (!picked) return;
    const mg = picked[0];
    if (mg > 0) {
      await caffeine.put({ id: crypto.randomUUID(), date: this.date, kind: "other", mg });
      this.render();
    }
  }

  /**
   * @param {{id: string, date: string, mg?: number}[]} caffeineLogs
   */
  async undoLastCaffeine(caffeineLogs) {
    if (!caffeineLogs.length) return;
    const last = caffeineLogs[caffeineLogs.length - 1];
    await caffeine.delete(last.id);
    showToast(t("diary.removed_mg", { amount: last.mg ?? 0 }));
    this.render();
  }

  /** @param {import('../lib/chompass-core/models.js').FoodEntry} entry */
  async duplicateEntry(entry) {
    await foodEntries.put(duplicatedForLogging(entry, this.date));
    this.render();
  }

  async deleteEntry(entry) {
    this._undoEntry = entry;
    await foodEntries.delete(entry.id);
    this.render();
    showUndoToast(t("toast.deleted"), async () => {
      if (this._undoEntry) await foodEntries.put(this._undoEntry);
      this._undoEntry = null;
      this.render();
    });
  }

  /**
   * @param {import('../lib/chompass-core/models.js').FoodEntry | null} entry
   * @param {{ pinAiMode?: "fill"|"reanalyze"|"recalculate" }} [options]
   */
  openEntryForm(entry, options = {}) {
    if (options.pinAiMode) pinEntryAiMode(options.pinAiMode);
    location.hash = entry ? `#/entry/${entry.id}?date=${this.date}` : `#/entry/new?date=${this.date}`;
  }
}

customElements.define("diary-view", DiaryView);
