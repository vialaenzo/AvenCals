// @ts-check
// AvenCals « Bilan » tab: the weekly reviews the phone computed and synced (sync 1.8).
// A row of Mondays picks the review (the history); the review reads top to bottom —
// summary, body, food, activity, recovery, goals. Lines without data are left out.
import { prefs, LOCAL_CHANGE_EVENT } from "../lib/db.js";
import { t, formatNumber, formatDate } from "../lib/i18n/index.js";
import { escapeAttr, escapeHtml } from "../lib/ui/html.js";
import { loadWeeklyReviewRows, reviewSections } from "../lib/weekly-review.js";

/** @param {string} iso */
const localDay = (iso) => new Date(`${iso}T12:00:00`);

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
        <h1 class="screen-title">${t("review.title")}</h1>
        <div class="card card--glass">
          <h2 class="progress-title progress-title--card">${t("review.empty_title")}</h2>
          <p class="review-muted">${escapeHtml(t("review.empty_text"))}</p>
        </div>`;
      return;
    }
    const row = rows.find((r) => r.monday === this.selectedMonday) ?? rows[0];
    const review = row.review;
    const sections = reviewSections(review, {
      t,
      num: (value, digits = 0) => formatNumber(value, { minimumFractionDigits: digits, maximumFractionDigits: digits }),
      shortDay: (iso) => formatDate(localDay(iso), { weekday: "short", day: "numeric", month: "short" }),
      weightUnit: appPrefs.weightUnit === "lb" ? "lb" : "kg",
    });
    const longDate = (/** @type {string} */ iso) => formatDate(localDay(iso), { dateStyle: "long" });
    const chips = rows
      .map((r) => {
        const on = r.monday === row.monday;
        const label = formatDate(localDay(r.monday), { day: "numeric", month: "short" });
        return `<button type="button" class="chip chip--filter" data-monday="${escapeAttr(r.monday)}" aria-pressed="${on}">${escapeHtml(label)}</button>`;
      })
      .join("");
    const summary = (review.summary ?? []).length
      ? `<div class="card card--glass">
          <h2 class="progress-title progress-title--card">${t("review.section_summary")}</h2>
          <ul class="review-summary">${(review.summary ?? []).map((l) => `<li>${escapeHtml(l)}</li>`).join("")}</ul>
        </div>`
      : "";
    const photo = review.body?.photoDate
      ? `<p class="review-muted">${escapeHtml(t("review.photo_on_phone"))}</p>`
      : "";
    const cards = sections
      .map(
        (s) => `<div class="card card--glass">
          <h2 class="progress-title progress-title--card">${t(s.titleKey)}</h2>
          <dl class="review-rows">
            ${s.rows
              .map(
                (r) => `<div class="review-row">
                  <dt>${escapeHtml(r.label)}</dt>
                  <dd class="review-row__value">${escapeHtml(r.value)}</dd>
                  ${r.detail ? `<dd class="review-row__detail">${escapeHtml(r.detail)}</dd>` : ""}
                </div>`,
              )
              .join("")}
          </dl>
          ${s.titleKey === "review.section_body" ? photo : ""}
        </div>`,
      )
      .join("");
    this.innerHTML = `
      <h1 class="screen-title">${t("review.title")}</h1>
      <div class="review-mondays" role="group" aria-label="${escapeAttr(t("review.history"))}">${chips}</div>
      <p class="review-muted review-week">${escapeHtml(t("review.week_range", { start: longDate(review.weekStart), end: longDate(review.weekEnd) }))}</p>
      ${summary}
      ${cards}`;
    this.querySelectorAll("[data-monday]").forEach((el) =>
      el.addEventListener("click", () => {
        this.selectedMonday = /** @type {HTMLElement} */ (el).dataset.monday ?? null;
        this.render();
      }),
    );
  }
}

customElements.define("review-view", ReviewView);
