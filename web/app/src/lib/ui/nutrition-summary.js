import { t } from "../i18n/index.js";
import { escapeHtml } from "./html.js";

/**
 * Design v3 nutrition card body (mockup « Vérifier l'aliment », « Nouvelle
 * recette »): kcal in `num-lg` in its tone, then protein / carbs / fat / fiber
 * in theirs. Used by the food review and the recipe editor.
 * @param {{ kcal: string, unit: string, protein: string, carbs: string, fat: string, fiber?: string }} v
 */
export function nutritionSummaryHtml(v) {
  const macro = (/** @type {string} */ cls, /** @type {string} */ label, /** @type {string} */ value) =>
    `<span class="entry-nutrition-card__macro entry-nutrition-card__macro--${cls}"><span class="entry-nutrition-card__label">${escapeHtml(label)}</span><span class="entry-nutrition-card__value">${escapeHtml(value || "0")} g</span></span>`;
  return `<div class="entry-nutrition-card__kcal"><span class="entry-nutrition-card__num">${escapeHtml(v.kcal || "0")}</span><span class="entry-nutrition-card__unit">${escapeHtml(v.unit)}</span></div>
    <div class="entry-nutrition-card__macros">
      ${macro("protein", t("entry.label_protein"), v.protein)}
      ${macro("carbs", t("entry.label_carbs"), v.carbs)}
      ${macro("fat", t("entry.label_fat"), v.fat)}
      ${v.fiber === undefined ? "" : macro("fiber", t("entry.label_fiber"), v.fiber)}
    </div>`;
}
