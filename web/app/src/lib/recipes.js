// @ts-check
/**
 * Recipe helpers — mirror Android Recipe / RecipeIngredient / SubRecipes.
 *
 * AvenCals: a recipe is defined by its ingredients, each in raw grams (or ml).
 * `quantityScale` stays the single source of every total; the amount shown is
 * `baseQuantityG * quantityScale` (÷ `gramsPerMl` for ml). Logging writes ONE
 * diary entry whose constituents are the ingredients (editable by grams in the
 * entry form), like Android `Recipe.toNamedMealEntry`.
 */
import { foodEntries, recipes as recipesStore } from "./db.js";
import { guessMealTypeFromPrefs } from "./meal-schedule.js";
import { ALL_MICRO_KEYS } from "./home-nutrients.js";

/** @typedef {import('./chompass-core/models.js').Recipe} Recipe */
/** @typedef {import('./chompass-core/models.js').RecipeIngredient} RecipeIngredient */
/** @typedef {import('./chompass-core/models.js').FoodEntry} FoodEntry */
/** @typedef {import('./chompass-core/models.js').FoodConstituent} FoodConstituent */

export const UNIT_GRAMS = "g";
export const UNIT_ML = "ml";
/** Nominal grams of one "serving" for ingredients without a known weight (Android LEGACY_PORTION_GRAMS). */
export const LEGACY_PORTION_GRAMS = 100;

const ML_UNITS = new Set(["ml", "millilitre", "milliliter", "millilitres", "milliliters"]);

/** @param {FoodEntry} entry @returns {RecipeIngredient} */
export function ingredientFromFoodEntry(entry) {
  /** @type {Record<string, number|null>} */
  const baseMicros = {};
  for (const key of ALL_MICRO_KEYS) {
    const v = /** @type {Record<string, unknown>} */ (entry)[key];
    baseMicros[key] = v == null ? null : Number(v);
  }
  const selected = String(entry.selectedServingUnit ?? "").trim().toLowerCase();
  const mlOption = (entry.servingUnitOptions ?? []).find(
    (o) => ML_UNITS.has(String(o.unit).trim().toLowerCase()) && Number(o.gramsPerUnit) > 0,
  );
  const grams = Number(entry.quantityG);
  return {
    id: crypto.randomUUID(),
    name: entry.name,
    emoji: /** @type {any} */ (entry).emoji ?? null,
    baseCalories: entry.calories,
    baseProteinG: entry.proteinG,
    baseCarbsG: entry.carbsG,
    baseFatG: entry.fatG,
    quantityScale: 1,
    // Legacy single-field names kept for older recipe rows
    baseFiberG: entry.fiberG ?? null,
    baseSugarG: entry.sugarG ?? null,
    baseSodiumMg: entry.sodiumMg ?? null,
    baseQuantityG: grams > 0 ? grams : null,
    unit: ML_UNITS.has(selected) ? UNIT_ML : UNIT_GRAMS,
    gramsPerMl: mlOption ? Number(mlOption.gramsPerUnit) : null,
    baseMicros,
  };
}

/** @param {RecipeIngredient} ing */
function gramsPerMlOf(ing) {
  const v = Number(ing.gramsPerMl);
  return v > 0 ? v : 1;
}

/** True when the ingredient is edited by weight (base weight known). @param {RecipeIngredient} ing */
export function hasWeight(ing) {
  return Number(ing.baseQuantityG) > 0;
}

/** Current weight in grams, or null when unknown. @param {RecipeIngredient} ing */
export function ingredientGrams(ing) {
  return hasWeight(ing) ? Number(ing.baseQuantityG) * (ing.quantityScale ?? 1) : null;
}

/**
 * AvenCals: total weight of a recipe in grams, or null when it has no
 * ingredient or any ingredient has no known weight.
 * @param {{ingredients: RecipeIngredient[]}} recipe
 * @returns {number|null}
 */
export function recipeTotalGrams(recipe) {
  const ings = recipe?.ingredients ?? [];
  if (!ings.length || !ings.every(hasWeight)) return null;
  return ings.reduce((sum, ing) => sum + (ingredientGrams(ing) ?? 0), 0);
}

/** Current amount in the ingredient's unit (g, or ml through gramsPerMl), or null. @param {RecipeIngredient} ing */
export function ingredientAmount(ing) {
  const g = ingredientGrams(ing);
  if (g == null) return null;
  return ing.unit === UNIT_ML ? g / gramsPerMlOf(ing) : g;
}

/**
 * Sets the amount in the ingredient's unit. Ignored when the weight is unknown
 * or the value is not a positive number.
 * @param {RecipeIngredient} ing @param {number} value @returns {RecipeIngredient}
 */
export function withAmount(ing, value) {
  if (!hasWeight(ing) || !Number.isFinite(value) || value <= 0) return ing;
  const grams = ing.unit === UNIT_ML ? value * gramsPerMlOf(ing) : value;
  return { ...ing, quantityScale: grams / Number(ing.baseQuantityG) };
}

/**
 * AvenCals: "Set weight" for an ingredient without one. The user weighs the
 * current amount (base × quantityScale) as `grams`; the base weight follows,
 * so the ingredient edits by grams from now on with the same nutrition.
 * @param {RecipeIngredient} ing @param {number} grams
 */
export function withKnownWeight(ing, grams) {
  const scale = Number(ing.quantityScale ?? 1);
  if (!Number.isFinite(grams) || grams <= 0 || !(scale > 0)) return ing;
  return { ...ing, baseQuantityG: grams / scale, unit: /** @type {"g"} */ (UNIT_GRAMS) };
}

/** Switches g ↔ ml, keeping the same weight. @param {RecipeIngredient} ing @param {string} unit */
export function withUnit(ing, unit) {
  return unit === UNIT_ML || unit === UNIT_GRAMS ? { ...ing, unit: /** @type {"g"|"ml"} */ (unit) } : ing;
}

/** @param {RecipeIngredient} ing */
function baseMicrosOf(ing) {
  return (
    ing.baseMicros || {
      fiberG: ing.baseFiberG ?? null,
      sugarG: ing.baseSugarG ?? null,
      sodiumMg: ing.baseSodiumMg ?? null,
    }
  );
}

/** Values of one ingredient at its current amount. @param {RecipeIngredient} ing */
export function scaledIngredient(ing) {
  const s = ing.quantityScale ?? 1;
  const source = baseMicrosOf(ing);
  /** @type {Record<string, number|null>} */
  const micros = {};
  for (const key of ALL_MICRO_KEYS) {
    const v = source[key];
    micros[key] = v == null ? null : Number(v) * s;
  }
  return {
    calories: Math.round(ing.baseCalories * s),
    proteinG: ing.baseProteinG * s,
    carbsG: ing.baseCarbsG * s,
    fatG: ing.baseFatG * s,
    micros,
  };
}

/** True when imported recipe-level nutrition (Mealie) replaces the ingredient sum. @param {Recipe} r */
export function hasNutritionOverride(r) {
  return r.nutritionCalories != null || r.nutritionProtein != null || r.nutritionCarbs != null || r.nutritionFat != null;
}

/** Recipe totals: the imported override when present, else the ingredient sum. @param {Recipe} r */
export function recipeTotals(r) {
  const rows = r.ingredients.map(scaledIngredient);
  return {
    calories: r.nutritionCalories ?? rows.reduce((a, x) => a + x.calories, 0),
    proteinG: r.nutritionProtein ?? rows.reduce((a, x) => a + x.proteinG, 0),
    carbsG: r.nutritionCarbs ?? rows.reduce((a, x) => a + x.carbsG, 0),
    fatG: r.nutritionFat ?? rows.reduce((a, x) => a + x.fatG, 0),
  };
}

/** Diary constituent for one ingredient (Android RecipeIngredient.toConstituent). @param {RecipeIngredient} ing @returns {FoodConstituent} */
export function ingredientToConstituent(ing) {
  const n = scaledIngredient(ing);
  const grams = ingredientGrams(ing);
  /** @type {FoodConstituent} */
  const row = {
    name: ing.name,
    calories: n.calories,
    proteinG: n.proteinG,
    carbsG: n.carbsG,
    fatG: n.fatG,
    servingSizeGrams: 0,
    emoji: ing.emoji ?? null,
    servingUnitOptions: [],
    selectedServingUnit: null,
    selectedServingQuantity: null,
  };
  if (grams != null && ing.unit === UNIT_ML) {
    row.servingSizeGrams = grams;
    row.servingUnitOptions = [{ unit: UNIT_ML, gramsPerUnit: gramsPerMlOf(ing) }];
    row.selectedServingUnit = UNIT_ML;
    row.selectedServingQuantity = ingredientAmount(ing);
  } else if (grams != null) {
    row.servingSizeGrams = grams;
  } else {
    const s = ing.quantityScale ?? 1;
    row.servingSizeGrams = LEGACY_PORTION_GRAMS * s;
    row.servingUnitOptions = [{ unit: "serving", gramsPerUnit: LEGACY_PORTION_GRAMS }];
    row.selectedServingUnit = "serving";
    row.selectedServingQuantity = s;
  }
  for (const key of ALL_MICRO_KEYS) row[key] = n.micros[key];
  return row;
}

/** @param {FoodConstituent[]} rows @param {string} key */
function sumPresent(rows, key) {
  const present = rows.map((c) => c[key]).filter((v) => v != null);
  return present.length === 0 ? null : present.reduce((s, v) => s + Number(v), 0);
}

/**
 * The recipe as ONE named diary entry (Android Recipe.toNamedMealEntry).
 * With an imported nutrition override, rows keep 0 g so a diary amount edit
 * cannot replace the imported totals with the ingredient sum.
 * @param {Recipe} recipe
 * @param {{date: string, time: string, mealType: FoodEntry["mealType"]}} opts
 * @returns {FoodEntry}
 */
export function recipeToNamedMealEntry(recipe, opts) {
  const override = hasNutritionOverride(recipe);
  const constituents = recipe.ingredients.map((ing) => {
    const row = ingredientToConstituent(ing);
    return override
      ? { ...row, servingSizeGrams: 0, servingUnitOptions: [], selectedServingUnit: null, selectedServingQuantity: null }
      : row;
  });
  const totals = recipeTotals(recipe);
  const grams = constituents.reduce((s, c) => s + c.servingSizeGrams, 0);
  /** @type {FoodEntry} */
  const entry = {
    id: crypto.randomUUID(),
    name: recipe.name,
    mealType: opts.mealType,
    date: opts.date,
    time: opts.time,
    quantityG: grams > 0 ? grams : null,
    servingUnitOptions: [],
    selectedServingUnit: null,
    selectedServingQuantity: null,
    constituents,
    calories: Math.round(totals.calories),
    proteinG: totals.proteinG,
    carbsG: totals.carbsG,
    fatG: totals.fatG,
    source: "manual",
    note: null,
    grounding: null,
    recipeLogId: null,
    recipeId: recipe.id,
  };
  /** @type {any} */ (entry).emoji = recipe.emoji ?? null;
  for (const key of ALL_MICRO_KEYS) entry[key] = sumPresent(constituents, key);
  if (override) {
    if (recipe.nutritionFiber != null) entry.fiberG = recipe.nutritionFiber;
    if (recipe.nutritionSugar != null) entry.sugarG = recipe.nutritionSugar;
    if (recipe.nutritionSodium != null) entry.sodiumMg = recipe.nutritionSodium;
  }
  return entry;
}

function nowTime() {
  const now = new Date();
  return `${String(now.getHours()).padStart(2, "0")}:${String(now.getMinutes()).padStart(2, "0")}`;
}

/** @param {string|null|undefined} m @returns {m is FoodEntry["mealType"]} */
function isLoggableMeal(m) {
  return m === "breakfast" || m === "lunch" || m === "dinner" || m === "snack";
}

/**
 * Logs the recipe as one diary entry with its ingredients as constituents.
 * @param {Recipe} recipe
 * @param {string} date
 * @param {import('./db.js').AppPrefs} [appPrefs]
 * @param {string} [mealType] meal picked in the review sheet (default: the recipe's, else a guess)
 */
export async function logRecipe(recipe, date, appPrefs, mealType) {
  const meal = isLoggableMeal(mealType)
    ? mealType
    : isLoggableMeal(recipe.mealType)
      ? recipe.mealType
      : /** @type {FoodEntry["mealType"]} */ (guessMealTypeFromPrefs(appPrefs));
  const entry = recipeToNamedMealEntry(recipe, { date, time: nowTime(), mealType: meal });
  await foodEntries.put(entry);
  return entry.id;
}

export async function listRecipes() {
  const all = await recipesStore.all();
  return all.slice().sort((a, b) => String(b.createdAt).localeCompare(String(a.createdAt)));
}

/**
 * Saves a recipe and refreshes every recipe that uses it as a sub-recipe.
 * @param {Recipe} recipe
 */
export async function saveRecipe(recipe) {
  const all = await recipesStore.all();
  const { list, changed } = refreshParents(all, recipe);
  await recipesStore.put(recipe);
  for (const r of list) if (changed.has(r.id)) await recipesStore.put(r);
}

/** @param {string} id */
export async function deleteRecipe(id) {
  return recipesStore.delete(id);
}

/**
 * Independent copy: new ids (recipe + ingredients), fresh createdAt, no import source.
 * @param {Recipe} recipe @param {string} name @returns {Recipe}
 */
export function duplicateRecipe(recipe, name) {
  return {
    ...recipe,
    id: crypto.randomUUID(),
    name,
    createdAt: new Date().toISOString(),
    source: null,
    ingredients: recipe.ingredients.map((i) => ({ ...i, id: crypto.randomUUID() })),
  };
}

/** @param {string} [mealType] @returns {Recipe} */
export function newRecipe(mealType) {
  return {
    id: crypto.randomUUID(),
    name: "",
    mealType: /** @type {any} */ (isLoggableMeal(mealType) ? mealType : "snack"),
    ingredients: [],
    createdAt: new Date().toISOString(),
  };
}

/**
 * @param {string} name
 * @param {FoodEntry[]} entries
 * @param {string} [mealType]
 */
export function recipeFromEntries(name, entries, mealType) {
  return {
    id: crypto.randomUUID(),
    name,
    mealType: mealType ?? entries[0]?.mealType ?? "snack",
    ingredients: entries.map(ingredientFromFoodEntry),
    createdAt: new Date().toISOString(),
  };
}

// ---------------------------------------------------------------------------
// Sub-recipes (Android SubRecipes)

/**
 * Snapshot of a recipe as one ingredient at the whole recipe: total raw weight
 * (when every ingredient has one and no override applies) and total nutrition.
 * @param {Recipe} recipe @returns {RecipeIngredient}
 */
export function subRecipeIngredient(recipe) {
  const entry = recipeToNamedMealEntry(recipe, { date: "1970-01-01", time: "00:00", mealType: "snack" });
  const weighed =
    !hasNutritionOverride(recipe) && recipe.ingredients.length > 0 && recipe.ingredients.every(hasWeight);
  const weight = weighed ? recipe.ingredients.reduce((s, i) => s + (ingredientGrams(i) ?? 0), 0) : 0;
  const ing = ingredientFromFoodEntry({ ...entry, servingUnitOptions: [], selectedServingUnit: null });
  return {
    ...ing,
    name: recipe.name,
    emoji: recipe.emoji ?? null,
    baseQuantityG: weight > 0 ? weight : null,
    unit: UNIT_GRAMS,
    gramsPerMl: null,
    subRecipeId: recipe.id,
  };
}

/**
 * Re-snapshots every ingredient of `parent` linked to `sub`, keeping its id and
 * amount (same grams when both weights are known, else the same multiplier).
 * @param {Recipe} parent @param {Recipe} sub @returns {Recipe}
 */
export function refreshedParent(parent, sub) {
  if (!parent.ingredients.some((i) => i.subRecipeId === sub.id)) return parent;
  const fresh = subRecipeIngredient(sub);
  return {
    ...parent,
    ingredients: parent.ingredients.map((old) => {
      if (old.subRecipeId !== sub.id) return old;
      const oldGrams = ingredientGrams(old);
      const base = { ...fresh, id: old.id };
      return oldGrams != null && hasWeight(base)
        ? withAmount(base, oldGrams)
        : { ...base, quantityScale: old.quantityScale ?? 1 };
    }),
  };
}

/**
 * After saving `saved`, refreshes the recipes using it, transitively.
 * @param {Recipe[]} all @param {Recipe} saved
 * @returns {{list: Recipe[], changed: Set<string>}}
 */
export function refreshParents(all, saved) {
  /** @type {Map<string, Recipe>} */
  const byId = new Map(all.map((r) => [r.id, r]));
  byId.set(saved.id, saved);
  /** @type {Set<string>} */
  const changed = new Set();
  /** @type {Set<string>} */
  const handled = new Set();
  const queue = [saved];
  while (queue.length) {
    const sub = /** @type {Recipe} */ (queue.shift());
    for (const parent of [...byId.values()]) {
      const key = `${parent.id}|${sub.id}`;
      if (parent.id === sub.id || handled.has(key)) continue;
      handled.add(key);
      const next = refreshedParent(parent, sub);
      if (next !== parent) {
        byId.set(parent.id, next);
        if (parent.id !== saved.id) changed.add(parent.id);
        queue.push(next);
      }
    }
  }
  const list = all.map((r) => /** @type {Recipe} */ (byId.get(r.id)));
  if (!all.some((r) => r.id === saved.id)) list.push(saved);
  return { list, changed };
}

/**
 * True when `recipe` uses `targetId`, directly or through sub-recipes.
 * @param {Recipe} recipe @param {string} targetId @param {Map<string, Recipe>} byId @param {Set<string>} [seen]
 * @returns {boolean}
 */
export function usesRecipe(recipe, targetId, byId, seen = new Set()) {
  for (const ing of recipe.ingredients) {
    const subId = ing.subRecipeId;
    if (!subId) continue;
    if (subId === targetId) return true;
    if (seen.has(subId)) continue;
    seen.add(subId);
    const child = byId.get(subId);
    if (child && usesRecipe(child, targetId, byId, seen)) return true;
  }
  return false;
}

/**
 * Recipes that may become ingredients of `editing`: not itself, not empty, not
 * one that already uses it (no cycles).
 * @param {Recipe} editing @param {Recipe[]} all
 */
export function subRecipeCandidates(editing, all) {
  const byId = new Map(all.map((r) => [r.id, r]));
  return all.filter((r) => r.id !== editing.id && r.ingredients.length > 0 && !usesRecipe(r, editing.id, byId));
}

/**
 * AvenCals: diary entries logged from a recipe before `recipeId` existed open
 * as a plain food. This links them back: an entry with no recipeId, with
 * constituents, whose name is exactly a saved recipe's name (trimmed, case
 * ignored) gets that recipe's id. A name shared by several recipes is left
 * alone. Pure; returns the updated entries only. Mirrors Android
 * RecipeEntryBackfill.
 * @template {{name: string, recipeId?: string|null, constituents?: unknown[]|null}} E
 * @param {E[]} entries
 * @param {{id: string, name: string}[]} recipes
 * @returns {E[]}
 */
export function entriesToLinkToRecipes(entries, recipes) {
  /** @type {Map<string, {id: string, name: string}|null>} */
  const byName = new Map();
  for (const r of recipes) {
    const key = String(r.name ?? "").trim().toLowerCase();
    if (!key) continue;
    byName.set(key, byName.has(key) ? null : r);
  }
  /** @type {E[]} */
  const out = [];
  for (const e of entries) {
    if (e.recipeId || !Array.isArray(e.constituents) || !e.constituents.length) continue;
    const recipe = byName.get(String(e.name ?? "").trim().toLowerCase());
    if (recipe) out.push({ ...e, recipeId: recipe.id });
  }
  return out;
}

/**
 * Runs {@link entriesToLinkToRecipes} on the whole diary at app start
 * (idempotent; each updated row is touched for sync by foodEntries.put).
 * @returns {Promise<number>} how many entries were linked
 */
export async function backfillRecipeIds() {
  const linked = entriesToLinkToRecipes(await foodEntries.all(), await listRecipes());
  for (const e of linked) await foodEntries.put(e);
  return linked.length;
}
