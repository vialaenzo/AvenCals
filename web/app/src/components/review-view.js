// @ts-check
// AvenCals « Bilan » tab: the weekly reviews the phone computed and synced (sync 1.8), with the
// layout of the « AvenCals prototype mobile » mockup, like Android's ReviewScreen. The arrows walk
// back through the Mondays; the page opens on the Monday's weigh-in (goal bar, Monday curve),
// then calories, protein and steps against the week before, then composition, food (the week as
// bars, macro lines), activity, recovery and goals. Whatever has no data is left out.
import { prefs, LOCAL_CHANGE_EVENT } from "../lib/db.js";
import { t, tp, formatNumber, formatDate } from "../lib/i18n/index.js";
import { escapeAttr, escapeHtml } from "../lib/ui/html.js";
import * as icons from "../lib/icons.js";
import {
  SEP,
  WEIGH_IN_DAYS_AFTER,
  dayBars,
  deltaTone,
  goalProgress,
  goalRows,
  loadWeeklyReviewRows,
  mondayCurve,
  paceDiff,
  recoveryRows,
  reviewUnits,
} from "../lib/weekly-review.js";

/** @param {string} iso */
const localDay = (iso) => new Date(`${iso}T12:00:00`);
/** @param {string} iso @param {number} days */
const addDays = (iso, days) => {
  const d = localDay(iso);
  d.setDate(d.getDate() + days);
  return d;
};

/** @param {string} name */
const icon = (name) => /** @type {Record<string, string>} */ (/** @type {unknown} */ (icons))[name] ?? "";

/**
 * A change with its arrow, `success` the good way, `warning` the other, muted « = » when flat.
 * @param {number} value
 * @param {string} text
 * @param {boolean} goodWhenDown
 * @param {number} flat
 */
function delta(value, text, goodWhenDown, flat) {
  const d = deltaTone(value, goodWhenDown, flat);
  const arrow = d.dir === "down" ? icons.arrowDownward : d.dir === "up" ? icons.arrowUpward : "";
  return `<span class="review-delta review-delta--${d.tone}">${arrow}<span>${d.tone === "flat" ? "=" : escapeHtml(text)}</span></span>`;
}

/** @param {string} title @param {string} [trailing] */
function groupHeader(title, trailing = "") {
  return `<div class="review-ghd"><h2 class="review-ghd__title">${escapeHtml(title)}</h2>${trailing ? `<span class="review-ghd__aside">${escapeHtml(trailing)}</span>` : ""}</div>`;
}

/**
 * One list row: the bubble, label and detail, value on the right.
 * @param {{ icon: string, tone?: string, label: string, value?: string|null, detail?: string|null, extra?: string }} r
 */
function listRow(r) {
  return `<div class="track-row review-row${r.tone ? ` review-row--${r.tone}` : ""}">
    <span class="track-row__bubble" aria-hidden="true">${icon(r.icon)}</span>
    <div class="track-row__body review-row__body">
      <div class="review-row__text">
        <span class="review-row__label">${escapeHtml(r.label)}</span>
        ${r.detail ? `<span class="review-row__detail">${escapeHtml(r.detail)}</span>` : ""}
        ${r.extra ?? ""}
      </div>
      ${r.value ? `<span class="review-row__value">${escapeHtml(r.value)}</span>` : ""}
    </div>
  </div>`;
}

/** Macro line of the Home (R23): label, value / goal, the bar. */
function macroRow(key, label, value, target) {
  const pct = target > 0 ? Math.min(100, (value / target) * 100) : 0;
  const goal = target > 0 ? `<span class="macro-line__goal">/ ${formatNumber(Math.round(target))} g</span>` : "";
  return `<div class="macro-row macro-row--${key}">
    <div class="macro-row__meta">
      <span class="macro-row__label">${escapeHtml(label)}</span>
      <span class="macro-line__amounts"><span class="macro-line__value">${formatNumber(Math.round(value))}</span> ${goal}</span>
    </div>
    ${target > 0 ? `<div class="macro-row__track" aria-hidden="true"><span class="macro-row__fill" data-width="${pct.toFixed(1)}%"></span></div>` : ""}
  </div>`;
}

class ReviewView extends HTMLElement {
  constructor() {
    super();
    /** @type {string|null} */
    this.selectedMonday = null;
    this._onChange = () => this.render();
  }

  connectedCallback() {
    globalThis.addEventListener(LOCAL_CHANGE_EVENT, this._onChange);
    this.render();
  }

  disconnectedCallback() {
    globalThis.removeEventListener(LOCAL_CHANGE_EVENT, this._onChange);
  }

  async render() {
    const [rows, appPrefs] = await Promise.all([loadWeeklyReviewRows(), prefs.load()]);
    if (rows.length === 0) {
      this.innerHTML = `
        <div class="review-head"><h1 class="screen-title">${t("review.title")}</h1></div>
        <div class="card card--glass">
          <h2 class="progress-title progress-title--card">${t("review.empty_title")}</h2>
          <p class="review-muted">${escapeHtml(t("review.empty_text"))}</p>
        </div>`;
      return;
    }
    const index = Math.max(0, rows.findIndex((r) => r.monday === this.selectedMonday));
    const row = rows[index];
    const review = row.review;
    const f = {
      t,
      tp,
      num: (/** @type {number} */ value, digits = 0) => formatNumber(value, { minimumFractionDigits: digits, maximumFractionDigits: digits }),
      shortDay: (/** @type {string} */ iso) => formatDate(localDay(iso), { weekday: "short", day: "numeric", month: "short" }),
      dayMonth: (/** @type {string} */ iso) => formatDate(localDay(iso), { day: "numeric", month: "short" }),
      weightUnit: /** @type {"kg"|"lb"} */ (appPrefs.weightUnit === "lb" ? "lb" : "kg"),
    };
    const u = reviewUnits(f);
    const previous = rows.find((r) => r.monday === addDaysIso(review.monday, -7))?.review ?? null;

    this.innerHTML = `
      ${this.head(review, f)}
      ${this.picker(review, f, index < rows.length - 1, index > 0)}
      ${this.hero(review, rows, f, u)}
      ${this.tiles(review)}
      ${this.composition(review, previous, f, u)}
      ${this.food(review, f, u)}
      ${this.activity(review, u)}
      ${review.body?.photoDate ? `<p class="review-muted review-photo">${icons.photoCamera}<span>${escapeHtml(t("review.photo_on_phone"))}</span></p>` : ""}
      ${this.rows("review.section_recovery", recoveryRows(review, f))}
      ${this.rows("review.section_goals", goalRows(review, f))}`;

    this.querySelectorAll("[data-width]").forEach((el) => {
      if (el instanceof HTMLElement) el.style.width = el.getAttribute("data-width") || "0%";
    });
    this.querySelectorAll("[data-height]").forEach((el) => {
      if (el instanceof HTMLElement) el.style.height = el.getAttribute("data-height") || "0%";
    });
    this.querySelectorAll("[data-bottom]").forEach((el) => {
      if (el instanceof HTMLElement) el.style.bottom = el.getAttribute("data-bottom") || "0%";
    });
    this.drawCurve(mondayCurve(rows, review.monday), u);
    this.querySelector("[data-older]")?.addEventListener("click", () => {
      this.selectedMonday = rows[index + 1]?.monday ?? this.selectedMonday;
      this.render();
    });
    this.querySelector("[data-newer]")?.addEventListener("click", () => {
      this.selectedMonday = rows[index - 1]?.monday ?? this.selectedMonday;
      this.render();
    });
  }

  /** « Bilan » and the review's state: updated until its Wednesday, or frozen. */
  head(review, f) {
    const thursday = addDays(review.monday, WEIGH_IN_DAYS_AFTER + 1);
    const frozen = (review.version ?? 1) >= 3 && new Date(review.computedAt) >= thursday;
    const chip = frozen
      ? `<span class="review-state">${icons.lockIcon}<span>${escapeHtml(t("review.status_frozen"))}</span></span>`
      : `<span class="review-state">${icons.syncIcon}<span>${escapeHtml(t("review.status_open", { date: f.shortDay(addDaysIso(review.monday, WEIGH_IN_DAYS_AFTER)) }))}</span></span>`;
    return `<div class="review-head"><h1 class="screen-title">${t("review.title")}</h1>${chip}</div>`;
  }

  /** ‹ Lundi 14 déc. › with the week it covers. */
  picker(review, f, hasOlder, hasNewer) {
    return `<div class="review-picker">
      <button type="button" class="day-nav-btn" data-older aria-label="${escapeAttr(t("review.previous_monday"))}" ${hasOlder ? "" : "disabled"}>${icons.chevronLeft}</button>
      <div class="review-picker__label">
        <span class="review-picker__monday">${escapeHtml(t("review.monday", { date: f.dayMonth(review.monday) }))}</span>
        <span class="review-picker__week">${escapeHtml(t("review.week_short", { start: f.dayMonth(review.weekStart), end: f.dayMonth(review.weekEnd) }))}</span>
      </div>
      <button type="button" class="day-nav-btn" data-newer aria-label="${escapeAttr(t("review.next_monday"))}" ${hasNewer ? "" : "disabled"}>${icons.chevronRight}</button>
    </div>`;
  }

  /** The weigh-in, pace chip, 1 and 4 week changes, goal bar and Monday curve. */
  hero(review, rows, f, u) {
    const b = review.body ?? {};
    const kg = b.weightKg;
    if (kg == null) {
      return `<section class="card card--glass review-hero review-hero--empty">
        ${icons.monitorWeight}
        <p class="review-hero__empty-title">${escapeHtml(t("review.no_weigh_in_title"))}</p>
        <p class="review-muted">${escapeHtml(t("review.no_weigh_in_text"))}</p>
      </section>`;
    }
    const down = (b.targetWeeklyKg ?? -1) <= 0;
    const pace = b.previousWeightKg != null ? paceDiff(kg - b.previousWeightKg, b.targetWeeklyKg) : null;
    const paceChip = pace == null ? "" : `<span class="review-pace review-pace--${pace >= 0 ? "good" : "warn"}">${escapeHtml(t(pace === 0 ? "review.pace_on" : pace === 1 ? "review.pace_faster" : "review.pace_slower"))}</span>`;
    const change = (/** @type {string} */ label, /** @type {number|null|undefined} */ then) =>
      then == null ? "" : `<span class="review-hero__change"><span class="review-muted">${escapeHtml(label)}</span>${delta(kg - then, u.weightAbs(kg - then), down, 0.05)}</span>`;
    const progress = goalProgress(b.startWeightKg, kg, b.goalWeightKg);
    const goal = b.goalWeightKg != null
      ? `<div class="review-goal">
          ${progress != null ? `<div class="review-goal__track" role="progressbar" aria-valuemin="0" aria-valuemax="100" aria-valuenow="${Math.round(progress * 100)}"><span data-width="${(progress * 100).toFixed(1)}%"></span></div>` : ""}
          <div class="review-goal__labels">
            <span>${b.startWeightKg != null ? escapeHtml(t("review.goal_start", { value: u.weight(b.startWeightKg) })) : ""}</span>
            <span class="review-goal__left">${escapeHtml(t("review.left_to_goal", { value: u.weightAbs(kg - b.goalWeightKg) }))}</span>
            <span>${escapeHtml(t("review.goal_end", { value: u.weight(b.goalWeightKg) }))}</span>
          </div>
        </div>`
      : "";
    const curve = mondayCurve(rows, review.monday);
    const weeks = curve.length >= 2 ? Math.max(1, Math.round((localDay(curve[curve.length - 1].monday).getTime() - localDay(curve[0].monday).getTime()) / (7 * 864e5))) : 0;
    const curveBlock = curve.length >= 2
      ? `<div class="review-curve">
          <div class="review-curve__scale"><span></span><span></span></div>
          <svg class="review-curve__svg" role="img" aria-label="${escapeAttr(t("review.curve_description", { count: curve.length }))}"></svg>
        </div>
        <div class="review-curve__labels"><span>${escapeHtml(tp("review.curve_from", weeks))}</span><span>${escapeHtml(t("review.curve_now"))}</span></div>`
      : "";
    return `<section class="card card--glass review-hero">
      <div class="review-hero__top">
        <div>
          ${b.weightDate ? `<span class="review-muted">${escapeHtml(t("review.weigh_in_of", { date: f.shortDay(b.weightDate) }))}</span>` : ""}
          <div class="review-hero__weight"><span class="review-hero__value">${escapeHtml(f.num(u.toUnit(kg), 1))}</span><span class="review-hero__unit">${u.unit}</span></div>
        </div>
        <div class="review-hero__side">
          ${paceChip}
          <div class="review-hero__changes">${change(t("review.one_week"), b.previousWeightKg)}${change(t("review.four_weeks"), b.fourWeeksWeightKg)}</div>
        </div>
      </div>
      ${goal}
      ${curveBlock}
    </section>`;
  }

  /** Draw the Monday curve at the SVG's own width. */
  drawCurve(points, u) {
    const svg = this.querySelector(".review-curve__svg");
    if (!(svg instanceof SVGElement) || points.length < 2) return;
    const values = points.map((p) => u.toUnit(p.kg));
    const lo = Math.min(...values);
    const hi = Math.max(...values);
    const scale = this.querySelectorAll(".review-curve__scale span");
    if (scale.length === 2) {
      scale[0].textContent = formatNumber(hi, { minimumFractionDigits: 1, maximumFractionDigits: 1 });
      scale[1].textContent = formatNumber(lo, { minimumFractionDigits: 1, maximumFractionDigits: 1 });
    }
    const w = Math.max(120, svg.clientWidth || 280);
    const h = 64;
    const pad = 6;
    const first = localDay(points[0].monday).getTime();
    const span = Math.max(1, localDay(points[points.length - 1].monday).getTime() - first);
    const x = (/** @type {string} */ m) => pad + ((localDay(m).getTime() - first) / span) * (w - 2 * pad);
    const y = (/** @type {number} */ v) => pad + ((hi - v) / (hi - lo || 1)) * (h - 2 * pad);
    const pts = points.map((p, i) => [x(p.monday), y(values[i])]);
    svg.setAttribute("viewBox", `0 0 ${w} ${h}`);
    svg.setAttribute("height", String(h));
    svg.innerHTML =
      `<polyline points="${pts.map((p) => p.map((n) => n.toFixed(1)).join(",")).join(" ")}" fill="none" class="review-curve__line"/>` +
      pts.map((p, i) => `<circle cx="${p[0].toFixed(1)}" cy="${p[1].toFixed(1)}" r="${i === pts.length - 1 ? 5 : 3}" class="review-curve__dot"/>`).join("");
  }

  /** Calories, protein and steps per day, with their change against the week before. */
  tiles(review) {
    const fd = review.food ?? {};
    const a = review.activity ?? {};
    if (fd.avgKcal == null && fd.proteinAvgG == null && a.stepsAvg == null) return "";
    const down = (review.body?.targetWeeklyKg ?? -1) <= 0;
    const tile = (/** @type {string} */ kind, /** @type {string} */ ic, /** @type {string} */ label, /** @type {number|null|undefined} */ v, /** @type {string} */ unit, /** @type {number|null|undefined} */ before, /** @type {boolean} */ goodDown, /** @type {number} */ flat, suffix = "") =>
      `<div class="review-tile review-tile--${kind}">
        <span class="review-tile__label">${ic}<span>${escapeHtml(label)}</span></span>
        <span class="review-tile__value"><strong>${v != null ? formatNumber(v) : "—"}</strong> <span>${escapeHtml(unit)}</span></span>
        ${v != null && before != null ? delta(v - before, formatNumber(Math.abs(v - before)) + suffix, goodDown, flat) : ""}
      </div>`;
    return `<div class="review-tiles">
        ${tile("kcal", icons.flame, t("review.calories"), fd.avgKcal, t("review.unit_kcal_day"), fd.previousAvgKcal, down, 25)}
        ${tile("protein", icons.egg, t("review.protein"), fd.proteinAvgG, t("review.unit_g_day"), fd.previousProteinAvgG, false, 2, " g")}
        ${tile("steps", icons.directionsWalk, t("review.steps"), a.stepsAvg, t("review.unit_per_day"), a.previousStepsAvg, false, 100)}
      </div>
      <p class="review-muted review-tiles__note">${escapeHtml(t("review.vs_week_before"))}</p>`;
  }

  /** Body fat, lean mass, water and bone, then the two basal metabolic rates. */
  composition(review, previous, f, u) {
    const b = review.body ?? {};
    const pb = previous?.body ?? {};
    const stat = (/** @type {string} */ label, /** @type {string} */ value, /** @type {string} */ unit, d = "") =>
      `<div class="stat-badge"><span>${escapeHtml(label)}</span><strong>${escapeHtml(value)} <small>${escapeHtml(unit)}</small></strong>${d}</div>`;
    const stats = [];
    if (b.bodyFatPct != null) stats.push(stat(t("review.body_fat"), f.num(b.bodyFatPct, 1), "%", b.previousBodyFatPct != null ? delta(b.bodyFatPct - b.previousBodyFatPct, `${f.num(Math.abs(b.bodyFatPct - b.previousBodyFatPct), 1)} %`, true, 0.05) : ""));
    if (b.leanMassKg != null) stats.push(stat(t("review.lean_mass"), f.num(u.toUnit(b.leanMassKg), 1), u.unit, b.previousLeanMassKg != null ? delta(b.leanMassKg - b.previousLeanMassKg, u.weightAbs(b.leanMassKg - b.previousLeanMassKg), false, 0.05) : ""));
    if (b.bodyWaterKg != null) stats.push(stat(t("review.body_water"), f.num(u.toUnit(b.bodyWaterKg), 1), u.unit, pb.bodyWaterKg != null ? delta(b.bodyWaterKg - pb.bodyWaterKg, u.weightAbs(b.bodyWaterKg - pb.bodyWaterKg), false, 0.05) : ""));
    if (b.boneMassKg != null) stats.push(stat(t("review.bone_mass"), f.num(u.toUnit(b.boneMassKg), 1), u.unit));
    const app = b.bmrAppKcal;
    const scale = b.bmrScaleKcal;
    if (!stats.length && app == null && scale == null) return "";
    const bmr = app != null || scale != null
      ? listRow({
          icon: "bolt",
          label: t("review.bmr"),
          value: u.kcal(app ?? scale),
          detail: app != null && scale != null ? t("review.bmr_both", { app: formatNumber(app), scale: formatNumber(scale) }) : t(app != null ? "review.bmr_app" : "review.bmr_scale_only"),
        })
      : "";
    return `<section class="review-group">
      ${groupHeader(t("review.section_composition"), b.weightDate ? t("review.scale_on", { date: f.shortDay(b.weightDate) }) : "")}
      <div class="card card--glass review-card">
        ${stats.length ? `<div class="review-stats">${stats.join("")}</div>` : ""}
        ${bmr ? `<div class="review-bmr">${bmr}</div>` : ""}
      </div>
    </section>`;
  }

  /** The week as bars against the goal, balance and highest / lowest day, macro lines. */
  food(review, f, u) {
    const fd = review.food ?? {};
    if (!(fd.daysLogged > 0) && !(fd.daysUntracked > 0)) return "";
    const bars = dayBars(review);
    const letter = (/** @type {string} */ iso) => formatDate(localDay(iso), { weekday: "narrow" }).toUpperCase();
    const chart = bars.days.length
      ? `<div class="review-food__head">
          <span class="review-muted">${fd.avgTargetKcal != null ? escapeHtml(t("review.goal_kcal", { value: formatNumber(fd.avgTargetKcal) })) : ""}</span>
          <span class="review-food__in">${escapeHtml(tp("review.days_in_target_short", fd.daysInTarget ?? 0))}</span>
        </div>
        <div class="review-bars" role="img" aria-label="${escapeAttr(bars.days.map((d) => `${letter(d.date)} ${d.kcal != null ? formatNumber(d.kcal) : "—"}`).join(", "))}">
          ${bars.days.map((d) => `<span class="review-bars__col"><span class="review-bars__bar review-bars__bar--${d.state}" data-height="${(d.share * 100).toFixed(1)}%"></span></span>`).join("")}
          ${bars.target ? `<span class="review-bars__goal" data-bottom="${((bars.target / bars.max) * 100).toFixed(1)}%"></span>` : ""}
        </div>
        <div class="review-bars__days">${bars.days.map((d) => `<span><span class="review-bars__letter">${escapeHtml(letter(d.date))}</span><span>${d.kcal != null ? formatNumber(d.kcal) : "—"}</span></span>`).join("")}</div>
        <div class="review-legend">
          <span><i class="review-legend__swatch review-legend__swatch--in"></i>${escapeHtml(t("review.legend_in_target"))}</span>
          <span><i class="review-legend__swatch review-legend__swatch--off"></i>${escapeHtml(t("review.legend_off_target"))}</span>
          <span><i class="review-legend__swatch review-legend__swatch--none"></i>${escapeHtml(t("review.legend_untracked"))}</span>
        </div>`
      : "";
    const stat = (/** @type {string} */ label, /** @type {string} */ value, /** @type {string} */ sub, /** @type {string} */ detail, tone = "") =>
      `<div class="stat-badge"><span>${escapeHtml(label)}</span><strong${tone ? ` class="review-stat--${tone}"` : ""}>${escapeHtml(value)} <small>${escapeHtml(sub)}</small></strong><span>${escapeHtml(detail)}</span></div>`;
    const stats = [];
    if (fd.energyBalanceKcal != null) {
      stats.push(stat(t("review.week_balance"), u.signedInt(fd.energyBalanceKcal), "kcal", fd.theoreticalChangeKg != null ? t("review.theoretical_change", { value: u.weightDelta(fd.theoreticalChangeKg) }) : "", fd.energyBalanceKcal <= 0 ? "good" : "warn"));
    }
    if (fd.highestDay && fd.lowestDay) {
      stats.push(stat(t("review.high_low"), formatNumber(fd.highestDay.kcal), `· ${formatNumber(fd.lowestDay.kcal)}`, `${f.shortDay(fd.highestDay.date)}${SEP}${f.shortDay(fd.lowestDay.date)}`));
    }
    const macros = [
      fd.proteinAvgG != null && macroRow("protein", t("review.protein"), fd.proteinAvgG, fd.proteinTargetG ?? 0),
      fd.carbsAvgG != null && macroRow("carbs", t("review.carbs"), fd.carbsAvgG, fd.carbsTargetG ?? 0),
      fd.fatAvgG != null && macroRow("fat", t("review.fat"), fd.fatAvgG, fd.fatTargetG ?? 0),
      fd.fiberAvgG != null && macroRow("fiber", t("review.fiber"), fd.fiberAvgG, 0),
    ].filter(Boolean).join("");
    const caption = [
      macros && t("review.daily_averages"),
      macros && fd.proteinTargetG != null && tp("review.protein_hit", fd.proteinDaysHit ?? 0, { total: fd.daysLogged ?? 0 }),
      macros && fd.proteinPerKg != null && t("review.g_per_kg", { value: f.num(fd.proteinPerKg, 1) }),
    ].filter(Boolean).join(SEP);
    const extras = [
      fd.caffeineAvgMg != null && `${t("review.caffeine")} ${t("review.per_day", { value: `${fd.caffeineAvgMg} mg` })}`,
      fd.nicotineAvgCount != null && `${t("review.nicotine")} ${t("review.per_day", { value: f.num(fd.nicotineAvgCount, 1) })}`,
      fd.daysUntracked > 0 && tp("review.days_untracked", fd.daysUntracked),
    ].filter(Boolean).join(SEP);
    return `<section class="review-group">
      ${groupHeader(t("review.section_food"), tp("review.days_logged_of_7", fd.daysLogged ?? 0))}
      <div class="card card--glass review-card">
        ${chart}
        ${stats.length ? `<div class="review-stats">${stats.join("")}</div>` : ""}
        ${macros ? `<div class="review-macros">${macros}</div>` : ""}
        ${caption ? `<p class="review-muted">${escapeHtml(caption)}</p>` : ""}
        ${extras ? `<p class="review-muted">${escapeHtml(extras)}</p>` : ""}
      </div>
    </section>`;
  }

  /** Steps (bar and the days over the goal), active energy, one row per workout type, OpenGym. */
  activity(review, u) {
    const a = review.activity ?? {};
    const w = a.workouts ?? {};
    const parts = [];
    if (a.stepsAvg != null) {
      const goal = a.stepGoal;
      const days = Array.isArray(review.days) ? review.days : [];
      const dots = goal && days.length
        ? `<span class="review-dots">${days.map((d) => `<i class="${(d.steps ?? 0) >= goal ? "is-on" : ""}">${escapeHtml(formatDate(localDay(d.date), { weekday: "narrow" }).toUpperCase())}</i>`).join("")}</span>`
        : "";
      const detail = [
        a.stepsTotal != null && t("review.total", { value: formatNumber(a.stepsTotal) }),
        goal && tp("review.days_over_goal", a.daysOverStepGoal ?? 0, { goal: formatNumber(goal) }),
      ].filter(Boolean).join(SEP);
      parts.push(`<div class="track-row review-row review-row--steps">
        <span class="track-row__bubble" aria-hidden="true">${icons.directionsWalk}</span>
        <div class="track-row__body review-steps">
          <div class="review-steps__head"><span class="review-row__label">${escapeHtml(t("review.steps_per_day"))}</span><span class="macro-line__amounts"><span class="macro-line__value">${formatNumber(a.stepsAvg)}</span>${goal ? ` <span class="macro-line__goal">/ ${formatNumber(goal)}</span>` : ""}</span></div>
          ${goal ? `<div class="review-goal__track"><span data-width="${Math.min(100, (a.stepsAvg / goal) * 100).toFixed(1)}%"></span></div>` : ""}
          ${dots}
          ${detail ? `<span class="review-row__detail">${escapeHtml(detail)}</span>` : ""}
        </div>
      </div>`);
    }
    if (a.activeAvgKcal != null) {
      parts.push(listRow({
        icon: "flame",
        tone: "active",
        label: t("review.active"),
        detail: t("review.active_detail"),
        value: u.kcal(a.activeAvgKcal),
        extra: a.previousActiveAvgKcal != null ? delta(a.activeAvgKcal - a.previousActiveAvgKcal, formatNumber(Math.abs(a.activeAvgKcal - a.previousActiveAvgKcal)), false, 10) : "",
      }));
    }
    const types = Array.isArray(w.byType) ? w.byType : [];
    const typeIcon = (/** @type {string} */ type) => (type === "running" ? "directionsRun" : type === "walking" || type === "hiking" ? "directionsWalk" : type === "swimming" ? "waterDrop" : type === "cycling" ? "speed" : "fitnessCenter");
    if (types.length) {
      types.forEach((x) => parts.push(listRow({
        icon: typeIcon(x.type),
        label: `${t(`manual_active.watch_type_${x.type}`)}  × ${x.count}`,
        detail: [u.hm(x.durationMin ?? 0), x.distanceM > 0 && u.distance(x.distanceM), x.avgPaceSecPerKm != null && u.pace(x.avgPaceSecPerKm), x.avgHeartRate != null && t("manual_active.watch_heart_rate_avg", { avg: x.avgHeartRate })].filter(Boolean).join(SEP),
        value: x.activeKcal > 0 ? u.kcal(x.activeKcal) : null,
      })));
    } else if (w.count > 0) {
      parts.push(listRow({
        icon: "fitnessCenter",
        label: `${t("review.watch_workouts")}  × ${w.count}`,
        detail: [u.hm(w.durationMin ?? 0), w.distanceM > 0 && u.distance(w.distanceM)].filter(Boolean).join(SEP),
        value: w.activeKcal > 0 ? u.kcal(w.activeKcal) : null,
      }));
    }
    if (a.openGymCount > 0) {
      parts.push(listRow({ icon: "fitnessCenter", label: `${t("review.opengym")}  × ${a.openGymCount}`, value: a.openGymKcal > 0 ? u.kcal(a.openGymKcal) : null }));
    }
    if (!parts.length) return "";
    return `<section class="review-group">${groupHeader(t("review.section_activity"))}<div class="track-list">${parts.join("")}</div></section>`;
  }

  /** @param {string} titleKey @param {import("../lib/weekly-review.js").ReviewRow[]} rows */
  rows(titleKey, rows) {
    if (!rows.length) return "";
    return `<section class="review-group">${groupHeader(t(titleKey))}<div class="track-list">${rows.map(listRow).join("")}</div></section>`;
  }
}

/** @param {string} iso @param {number} days */
function addDaysIso(iso, days) {
  const d = addDays(iso, days);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}

customElements.define("review-view", ReviewView);
