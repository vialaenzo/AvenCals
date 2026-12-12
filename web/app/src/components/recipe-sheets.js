// @ts-check
/**
 * AvenCals: recipe editor and "review before logging" sheets (mirror of the
 * Android RecipeBuilderSheet / RecipeLogSheet). A recipe is defined by its
 * ingredients in raw grams (or ml); logging writes one diary entry whose
 * constituents stay editable by grams in the entry form.
 */
import { openSheet } from "../lib/ui/sheet.js";
import { openConfirm, openInput } from "../lib/ui/dialog.js";
import { escapeHtml, escapeAttr } from "../lib/ui/html.js";
import { showToast } from "../lib/ui/toast.js";
import { formatNumber, t } from "../lib/i18n/index.js";
import { energyQuantity, energyUnitFromPrefs, energyUnitLabel, formatEnergy } from "../lib/energy-format.js";
import { mealLabel } from "../lib/meal-label.js";
import { guessMealTypeFromPrefs } from "../lib/meal-schedule.js";
import { formatQuantity, parseQuantity } from "../lib/chompass-core/serving-units.js";
import { filterHistoryTemplates, historyTemplates, listFavorites } from "../lib/saved-meals.js";
import { lookupBarcode } from "../lib/off-client.js";
import { createOffSearch } from "../lib/ui/off-search.js";
import { nutritionSummaryHtml } from "../lib/ui/nutrition-summary.js";
import { bindSearchClear, paintSearchState, searchBoxHtml } from "../lib/ui/search-box.js";
import {
  UNIT_GRAMS,
  UNIT_ML,
  deleteRecipe,
  duplicateRecipe,
  hasWeight,
  ingredientAmount,
  ingredientFromFoodEntry,
  listRecipes,
  logRecipe,
  recipeTotalGrams,
  recipeTotals,
  saveRecipe,
  scaledIngredient,
  subRecipeCandidates,
  subRecipeIngredient,
  withAmount,
  withKnownWeight,
  withUnit,
} from "../lib/recipes.js";
import { addIcon, closeIcon, removeIcon } from "../lib/icons.js";

/** @typedef {import('../lib/chompass-core/models.js').Recipe} Recipe */
/** @typedef {import('../lib/chompass-core/models.js').RecipeIngredient} RecipeIngredient */

const MEALS = ["breakfast", "lunch", "dinner", "snack"];
const MAX_RESULTS = 8;

/** @param {any} v @returns {any} */
const clone = (v) => JSON.parse(JSON.stringify(v));

/** @param {{calories: number, proteinG: number, carbsG: number, fatG: number}} n @param {any} unit */
/**
 * Design v3 totals card body (mockup « Nouvelle recette »).
 * @param {{ calories: number, proteinG: number, carbsG: number, fatG: number }} n
 * @param {any} unit
 */
function totalsCardHtml(n, unit) {
  return nutritionSummaryHtml({
    kcal: formatNumber(energyQuantity(Math.round(n.calories), unit)),
    unit: energyUnitLabel(unit),
    protein: String(Math.round(n.proteinG)),
    carbs: String(Math.round(n.carbsG)),
    fat: String(Math.round(n.fatG)),
  });
}

function macroLine(n, unit) {
  return `${formatEnergy(Math.round(n.calories), unit)} · ${Math.round(n.proteinG)}P / ${Math.round(n.carbsG)}C / ${Math.round(n.fatG)}F`;
}

/**
 * AvenCals: "150 g", or "no weight" when the food has none (it is then added
 * with a portion multiplier instead of grams).
 * @param {unknown} grams
 */
function weightText(grams) {
  const g = Number(grams);
  return g > 0 ? `${formatQuantity(Math.round(g * 10) / 10)} g` : t("food.no_weight");
}

/** @param {string} selected */
function mealOptions(selected) {
  return MEALS.map(
    (m) => `<option value="${m}"${m === selected ? " selected" : ""}>${escapeHtml(mealLabel(m))}</option>`,
  ).join("");
}

/**
 * Ingredient rows: weighted ones take an amount in g/ml, older ones keep a
 * ×0.25 portion stepper.
 * @param {RecipeIngredient[]} ingredients @param {any} unit
 */
function ingredientRowsHtml(ingredients, unit) {
  if (!ingredients.length) return `<p class="empty-state recipe-empty">${t("recipe.no_ingredients")}</p>`;
  return ingredients
    .map((ing) => {
      const label = `${ing.emoji ? `${escapeHtml(ing.emoji)} ` : ""}${escapeHtml(ing.name)}${ing.subRecipeId ? " ↳" : ""}`;
      const amount = hasWeight(ing)
        ? `<input class="recipe-ing__amount" type="text" inputmode="decimal" data-amount value="${escapeAttr(formatQuantity(Math.round((ingredientAmount(ing) ?? 0) * 10) / 10))}" aria-label="${escapeAttr(t("recipe.amount_label", { name: ing.name }))}" />
           <button type="button" class="btn btn--ghost btn--sm recipe-ing__unit" data-unit>${ing.unit === UNIT_ML ? "ml" : "g"}</button>`
        : `<button type="button" class="btn btn--ghost btn--sm" data-step="-1" aria-label="−">${removeIcon}</button>
           <span class="recipe-ing__scale">×${escapeHtml(formatQuantity(ing.quantityScale ?? 1))} ${t("recipe.portion")}</span>
           <button type="button" class="btn btn--ghost btn--sm" data-step="1" aria-label="+">${addIcon}</button>`;
      return `
      <div class="recipe-ing" data-ing="${escapeAttr(ing.id)}">
        <div class="recipe-ing__text">
          <strong>${label}</strong>
          <span class="recents-meta" data-meta>${escapeHtml(macroLine(scaledIngredient(ing), unit))}</span>
          ${
            hasWeight(ing)
              ? ""
              : `<span class="recents-meta">${escapeHtml(t("food.no_weight"))}</span>
                 <button type="button" class="btn btn--ghost btn--sm recipe-ing__set-weight" data-set-weight>${escapeHtml(t("recipe.set_weight"))}</button>`
          }
        </div>
        <div class="recipe-ing__controls">
          ${amount}
          <button type="button" class="saved-row__edit" data-remove aria-label="${escapeAttr(t("action.delete"))}" title="${escapeAttr(t("action.delete"))}">${closeIcon}</button>
        </div>
      </div>`;
    })
    .join("");
}

/**
 * Binds the ingredient rows of `root` to `state.ingredients`.
 * @param {HTMLElement} root
 * @param {{ingredients: RecipeIngredient[]}} state
 * @param {any} unit
 * @param {() => void} onChange   totals changed (rows unchanged)
 * @param {() => void} rerender   row set or controls changed
 */
function bindIngredientRows(root, state, unit, onChange, rerender) {
  root.querySelectorAll("[data-ing]").forEach((row) => {
    const id = row.getAttribute("data-ing");
    const index = () => state.ingredients.findIndex((i) => i.id === id);
    const meta = /** @type {HTMLElement|null} */ (row.querySelector("[data-meta]"));
    row.querySelector("[data-amount]")?.addEventListener("input", (ev) => {
      const i = index();
      if (i < 0) return;
      const value = parseQuantity(/** @type {HTMLInputElement} */ (ev.target).value);
      if (value == null || value <= 0) return;
      state.ingredients[i] = withAmount(state.ingredients[i], value);
      if (meta) meta.textContent = macroLine(scaledIngredient(state.ingredients[i]), unit);
      onChange();
    });
    row.querySelector("[data-unit]")?.addEventListener("click", () => {
      const i = index();
      if (i < 0) return;
      state.ingredients[i] = withUnit(state.ingredients[i], state.ingredients[i].unit === UNIT_ML ? UNIT_GRAMS : UNIT_ML);
      rerender();
    });
    row.querySelectorAll("[data-step]").forEach((btn) =>
      btn.addEventListener("click", () => {
        const i = index();
        if (i < 0) return;
        const step = Number(btn.getAttribute("data-step")) * 0.25;
        const next = Math.max(0.25, (state.ingredients[i].quantityScale ?? 1) + step);
        state.ingredients[i] = { ...state.ingredients[i], quantityScale: next };
        rerender();
      }),
    );
    // AvenCals: weigh a weightless ingredient once; it then edits by grams.
    row.querySelector("[data-set-weight]")?.addEventListener("click", async () => {
      const i = index();
      if (i < 0) return;
      const raw = await openInput({
        title: t("recipe.set_weight"),
        label: t("recipe.set_weight_label", { name: state.ingredients[i].name }),
        unit: "g",
        inputMode: "decimal",
        confirmLabel: t("action.save"),
      });
      if (raw == null) return;
      const grams = parseQuantity(String(raw));
      const j = index();
      if (grams == null || grams <= 0 || j < 0) return;
      state.ingredients[j] = withKnownWeight(state.ingredients[j], grams);
      rerender();
    });
    row.querySelector("[data-remove]")?.addEventListener("click", () => {
      const i = index();
      if (i < 0) return;
      state.ingredients.splice(i, 1);
      rerender();
    });
  });
}

/**
 * Recipe editor: name, meal, ingredients by grams, add by search over the
 * user's foods (history + favorites), recipes (sub-recipes) or a barcode.
 * @param {{recipe: Recipe, isNew: boolean, appPrefs: import('../lib/db.js').AppPrefs, onChanged?: () => void, onLog?: (r: Recipe) => void}} opts
 */
export function openRecipeEditor(opts) {
  const unit = energyUnitFromPrefs(opts.appPrefs);
  /** @type {Recipe} */
  const draft = clone(opts.recipe);
  if (!MEALS.includes(draft.mealType)) draft.mealType = /** @type {any} */ (guessMealTypeFromPrefs(opts.appPrefs));
  /** @type {import('../lib/chompass-core/models.js').FoodEntry[]} */
  let foods = [];
  /** @type {Recipe[]} */
  let candidates = [];
  let query = "";

  const sheet = openSheet({
    title: opts.isNew ? t("recipe.new") : t("recipe.edit"),
    className: "recipe-sheet",
    size: "tall",
    body: `
      <div class="recipe-editor">
        <div class="field">
          <label for="recipe-name">${t("recipe.name")}</label>
          <input id="recipe-name" type="text" data-name value="${escapeAttr(draft.name)}" autocomplete="off" />
        </div>
        <div class="field">
          <label for="recipe-meal">${t("recipe.meal")}</label>
          <select id="recipe-meal" data-meal>${mealOptions(draft.mealType)}</select>
        </div>
        <p class="add-food-section">${t("recipe.ingredients")}</p>
        <div data-rows></div>
        <p class="add-food-section">${t("recipe.add_ingredient")}</p>
        ${searchBoxHtml({ attrs: 'data-search autocomplete="off"', placeholder: t("recipe.search_placeholder"), extraClass: "saved-meals-search" })}
        <div class="recents-list sheet-recents" data-results></div>
        <div class="recipe-barcode">
          <input type="text" class="recipe-barcode__input" inputmode="numeric" data-barcode placeholder="${escapeAttr(t("recipe.barcode_placeholder"))}" aria-label="${escapeAttr(t("recipe.barcode_placeholder"))}" />
          <button type="button" class="btn btn--tonal btn--sm" data-barcode-go>${t("recipe.barcode_add")}</button>
        </div>
        <div class="entry-nutrition-card entry-nutrition-card--static"><span class="entry-nutrition-card__body" data-totals></span></div>
        <div class="recipe-actions">
          <button type="button" class="btn btn--primary" data-save>${t("action.save")}</button>
          <button type="button" class="btn btn--ghost" data-log>${t("recipe.log_add")}</button>
          ${
            opts.isNew
              ? ""
              : `<button type="button" class="btn btn--ghost" data-duplicate>${t("recipe.duplicate")}</button>
                 <button type="button" class="btn btn--ghost recipe-actions__danger" data-delete>${t("action.delete")}</button>`
          }
        </div>
      </div>`,
  });
  const root = sheet.body;
  const q = (/** @type {string} */ sel) => /** @type {HTMLElement} */ (root.querySelector(sel));
  const nameInput = /** @type {HTMLInputElement} */ (q("[data-name]"));

  const current = () => ({ ...draft, name: nameInput.value.trim(), mealType: /** @type {any} */ (/** @type {HTMLSelectElement} */ (q("[data-meal]")).value) });

  const updateTotals = () => {
    q("[data-totals]").innerHTML = totalsCardHtml(recipeTotals(draft), unit);
    const canSave = nameInput.value.trim().length > 0;
    /** @type {HTMLButtonElement} */ (q("[data-save]")).disabled = !canSave;
    /** @type {HTMLButtonElement} */ (q("[data-log]")).disabled = !canSave || draft.ingredients.length === 0;
  };
  const renderRows = () => {
    const rows = q("[data-rows]");
    rows.innerHTML = ingredientRowsHtml(draft.ingredients, unit);
    bindIngredientRows(rows, draft, unit, updateTotals, renderRows);
    updateTotals();
  };

  // Open Food Facts results below the local ones (searched after a pause in typing).
  const off = createOffSearch(() => renderResults());

  const add = (/** @type {RecipeIngredient} */ ing) => {
    draft.ingredients.push(ing);
    query = "";
    /** @type {HTMLInputElement} */ (q("[data-search]")).value = "";
    off.schedule(query);
    renderResults();
    renderRows();
  };

  const renderResults = () => {
    paintSearchState(root, query, off.isLoading());
    const box = q("[data-results]");
    const needle = query.trim().toLowerCase();
    if (needle.length < 2) {
      box.innerHTML = "";
      return;
    }
    /** @type {Array<{label: string, meta: string, pick: () => void}>} */
    const results = [];
    const recipeNames = new Set(candidates.map((r) => r.name.trim().toLowerCase()));
    for (const r of candidates.filter((c) => c.name.toLowerCase().includes(needle))) {
      results.push({ label: `${r.emoji ? `${r.emoji} ` : ""}${r.name}`, meta: `${t("diary.tab_recipes")} · ${macroLine(recipeTotals(r), unit)} · ${weightText(recipeTotalGrams(r))}`, pick: () => add(subRecipeIngredient(r)) });
    }
    for (const e of filterHistoryTemplates(foods, query)) {
      if (recipeNames.has(e.name.trim().toLowerCase())) continue;
      results.push({ label: e.name, meta: `${macroLine(e, unit)} · ${weightText(e.quantityG)}`, pick: () => add(ingredientFromFoodEntry(e)) });
    }
    const shown = results.slice(0, MAX_RESULTS);
    const localHtml = shown
      .map(
        (r, i) => `<button type="button" data-pick="${i}"><strong>${escapeHtml(r.label)}</strong><br/><span class="recents-meta">${escapeHtml(r.meta)}</span></button>`,
      )
      .join("");
    const offBlock = off.html(unit);
    box.innerHTML = (localHtml || (offBlock ? "" : `<p class="empty-state">${t("diary.nothing")}</p>`)) + offBlock;
    box.querySelectorAll("[data-pick]").forEach((btn) =>
      btn.addEventListener("click", () => shown[Number(btn.getAttribute("data-pick"))]?.pick()),
    );
    off.bind(box, (product) => add(ingredientFromFoodEntry(/** @type {any} */ (product))));
  };

  (async () => {
    const [history, favorites, all] = await Promise.all([historyTemplates(), listFavorites(), listRecipes()]);
    // Favorites first, then history; one row per food name.
    const seen = new Set();
    foods = [...favorites, ...history].filter((e) => {
      const k = e.name.trim().toLowerCase();
      if (seen.has(k)) return false;
      seen.add(k);
      return true;
    });
    candidates = subRecipeCandidates(draft, all);
    renderResults();
  })();

  nameInput.addEventListener("input", updateTotals);
  const onQuery = () => {
    query = /** @type {HTMLInputElement} */ (q("[data-search]")).value;
    off.schedule(query);
    renderResults();
  };
  q("[data-search]").addEventListener("input", onQuery);
  bindSearchClear(root, onQuery);
  q("[data-barcode-go]").addEventListener("click", async () => {
    const input = /** @type {HTMLInputElement} */ (q("[data-barcode]"));
    const code = input.value.trim();
    if (!code) return;
    const product = await lookupBarcode(code).catch(() => null);
    if (!product) {
      showToast(t("recipe.barcode_not_found"));
      return;
    }
    input.value = "";
    add(ingredientFromFoodEntry(/** @type {any} */ (product)));
  });
  q("[data-save]").addEventListener("click", async () => {
    const r = current();
    if (!r.name) return;
    await saveRecipe(r);
    sheet.close();
    opts.onChanged?.();
  });
  q("[data-log]").addEventListener("click", async () => {
    const r = current();
    if (!r.name || !r.ingredients.length) return;
    await saveRecipe(r);
    sheet.close();
    opts.onChanged?.();
    opts.onLog?.(r);
  });
  root.querySelector("[data-duplicate]")?.addEventListener("click", async () => {
    const r = current();
    if (!r.name) return;
    const copy = duplicateRecipe(r, t("recipe.copy_name", { name: r.name }));
    await saveRecipe(copy);
    sheet.close();
    opts.onChanged?.();
    openRecipeEditor({ ...opts, recipe: copy, isNew: false });
  });
  root.querySelector("[data-delete]")?.addEventListener("click", async () => {
    const ok = await openConfirm({
      title: t("recipe.delete_confirm", { name: draft.name }),
      message: "",
      confirmLabel: t("action.delete"),
      danger: true,
    });
    if (!ok) return;
    await deleteRecipe(draft.id);
    sheet.close();
    opts.onChanged?.();
  });

  renderRows();
  if (opts.isNew) nameInput.focus();
}

/**
 * Review before logging: adjust each ingredient's grams for this meal (or
 * remove it), pick the meal, optionally save the changes into the recipe.
 * @param {{recipe: Recipe, appPrefs: import('../lib/db.js').AppPrefs, date: string, onLogged?: () => void}} opts
 */
export function openRecipeReview(opts) {
  const unit = energyUnitFromPrefs(opts.appPrefs);
  /** @type {Recipe} */
  const draft = clone(opts.recipe);
  const original = JSON.stringify(opts.recipe.ingredients);
  const meal = MEALS.includes(opts.recipe.mealType) ? opts.recipe.mealType : guessMealTypeFromPrefs(opts.appPrefs);

  const sheet = openSheet({
    title: opts.recipe.name,
    className: "recipe-sheet",
    body: `
      <div class="recipe-editor">
        <div class="entry-nutrition-card entry-nutrition-card--static"><span class="entry-nutrition-card__body" data-totals></span></div>
        <div class="field">
          <label for="recipe-log-meal">${t("recipe.meal")}</label>
          <select id="recipe-log-meal" data-meal>${mealOptions(meal)}</select>
        </div>
        <p class="add-food-section">${t("recipe.ingredients")}</p>
        <div data-rows></div>
        <label class="recipe-update" data-update-wrap hidden>
          <input type="checkbox" data-update /> ${t("recipe.update_recipe")}
        </label>
        <div class="recipe-actions sheet__bar">
          <button type="button" class="btn btn--primary" data-log>${t("recipe.log_add")}</button>
        </div>
      </div>`,
  });
  const root = sheet.body;
  const q = (/** @type {string} */ sel) => /** @type {HTMLElement} */ (root.querySelector(sel));

  const updateTotals = () => {
    q("[data-totals]").innerHTML = totalsCardHtml(recipeTotals(draft), unit);
    const changed = JSON.stringify(draft.ingredients) !== original;
    q("[data-update-wrap]").hidden = !changed;
    /** @type {HTMLButtonElement} */ (q("[data-log]")).disabled = draft.ingredients.length === 0;
  };
  const renderRows = () => {
    const rows = q("[data-rows]");
    rows.innerHTML = ingredientRowsHtml(draft.ingredients, unit);
    bindIngredientRows(rows, draft, unit, updateTotals, renderRows);
    updateTotals();
  };

  q("[data-log]").addEventListener("click", async () => {
    if (!draft.ingredients.length) return;
    const mealType = /** @type {HTMLSelectElement} */ (q("[data-meal]")).value;
    const update = /** @type {HTMLInputElement} */ (q("[data-update]")).checked;
    if (update && JSON.stringify(draft.ingredients) !== original) {
      await saveRecipe({ ...opts.recipe, ingredients: draft.ingredients });
    }
    await logRecipe(draft, opts.date, opts.appPrefs, mealType);
    sheet.close();
    opts.onLogged?.();
  });

  renderRows();
}
