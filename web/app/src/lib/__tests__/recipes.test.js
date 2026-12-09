// @ts-check
import { describe, it } from "node:test";
import assert from "node:assert/strict";
import {
  ingredientFromFoodEntry,
  ingredientAmount,
  ingredientGrams,
  withAmount,
  withUnit,
  recipeTotals,
  recipeTotalGrams,
  withKnownWeight,
  entriesToLinkToRecipes,
  scaledIngredient,
  recipeToNamedMealEntry,
  duplicateRecipe,
  subRecipeIngredient,
  refreshParents,
  subRecipeCandidates,
} from "../recipes.js";
import { foodEntryToSyncWire, foodEntryFromSyncWire } from "../chompass-core/sync-format.js";

/** @returns {import('../chompass-core/models.js').RecipeIngredient} */
function ing(name, kcalPer100, grams, extra = {}) {
  return withAmount(
    {
      id: crypto.randomUUID(),
      name,
      baseCalories: kcalPer100,
      baseProteinG: 10,
      baseCarbsG: 50,
      baseFatG: 5,
      quantityScale: 1,
      baseQuantityG: 100,
      unit: "g",
      gramsPerMl: null,
      baseMicros: { ironMg: 1 },
      ...extra,
    },
    grams,
  );
}

/** @returns {import('../chompass-core/models.js').Recipe} */
function recipe(name, ingredients, extra = {}) {
  return { id: crypto.randomUUID(), name, mealType: "breakfast", ingredients, createdAt: "2026-12-09T10:00:00Z", ...extra };
}

describe("recipe ingredient amounts", () => {
  it("edits grams and ml through quantityScale", () => {
    const oats = ing("Oats", 379, 45);
    assert.equal(ingredientGrams(oats), 45);
    assert.ok(Math.abs((oats.quantityScale ?? 0) - 0.45) < 1e-9);
    const milk = withAmount(withUnit(ing("Milk", 64, 100, { gramsPerMl: 1.03 }), "ml"), 120);
    assert.ok(Math.abs((ingredientAmount(milk) ?? 0) - 120) < 1e-9);
    assert.ok(Math.abs((ingredientGrams(milk) ?? 0) - 123.6) < 1e-9);
    assert.equal(withAmount(oats, -3), oats);
  });

  it("builds an ingredient from a diary entry with its ml density", () => {
    const i = ingredientFromFoodEntry(
      /** @type {any} */ ({
        name: "Lait",
        calories: 66,
        proteinG: 3.5,
        carbsG: 5,
        fatG: 3.6,
        quantityG: 103,
        selectedServingUnit: "ml",
        servingUnitOptions: [{ unit: "ml", gramsPerUnit: 1.03 }],
      }),
    );
    assert.equal(i.baseQuantityG, 103);
    assert.equal(i.unit, "ml");
    assert.equal(i.gramsPerMl, 1.03);
  });
});

describe("recipe logging", () => {
  it("logs one entry whose constituents are the ingredients in grams", () => {
    const r = recipe("Porridge", [ing("Oats", 379, 45), withAmount(withUnit(ing("Milk", 64, 100), "ml"), 120)]);
    const e = recipeToNamedMealEntry(r, { date: "2026-12-09", time: "08:00", mealType: "lunch" });
    assert.equal(e.name, "Porridge");
    assert.equal(e.mealType, "lunch");
    assert.equal(e.constituents?.length, 2);
    assert.equal(e.constituents?.[0].servingSizeGrams, 45);
    assert.equal(e.constituents?.[1].selectedServingUnit, "ml");
    assert.equal(e.quantityG, 165);
    assert.equal(e.calories, Math.round(379 * 0.45) + Math.round(64 * 1.2));
    assert.ok(Math.abs((e.ironMg ?? 0) - (0.45 + 1.2)) < 1e-9);
    assert.equal(e.recipeLogId, null);
    assert.equal(e.recipeId, r.id, "entry remembers its recipe");
    const back = foodEntryFromSyncWire(JSON.parse(JSON.stringify(foodEntryToSyncWire(e, "2026-12-09T08:00:00Z"))));
    assert.equal(back.recipeId, r.id, "recipe_id survives sync");
  });

  it("keeps imported totals and 0 g rows when the recipe has a nutrition override", () => {
    const r = recipe("Mealie", [ing("x", 100, 100)], { nutritionCalories: 500, nutritionProtein: 20 });
    assert.equal(recipeTotals(r).calories, 500);
    const e = recipeToNamedMealEntry(r, { date: "2026-12-09", time: "08:00", mealType: "dinner" });
    assert.equal(e.calories, 500);
    assert.equal(e.proteinG, 20);
    assert.equal(e.constituents?.[0].servingSizeGrams, 0);
  });
});

describe("duplicate and sub-recipes", () => {
  it("duplicates with new ids and no source", () => {
    const r = recipe("A", [ing("x", 100, 50)], { source: "mealie:a" });
    const c = duplicateRecipe(r, "A (copie)");
    assert.notEqual(c.id, r.id);
    assert.notEqual(c.ingredients[0].id, r.ingredients[0].id);
    assert.equal(c.source, null);
    assert.equal(c.name, "A (copie)");
  });

  it("snapshots, refreshes parents keeping grams, and refuses cycles", () => {
    const batter = recipe("Pâte", [ing("Farine", 364, 250), ing("Lait", 64, 500)]);
    const snap = subRecipeIngredient(batter);
    assert.equal(snap.subRecipeId, batter.id);
    assert.equal(ingredientGrams(snap), 750);
    const crepes = recipe("Crêpes", [withAmount(snap, 150)]);
    const brunch = recipe("Brunch", [subRecipeIngredient(crepes)]);

    const newBatter = { ...batter, ingredients: [ing("Farine", 364, 350), ing("Lait", 64, 500)] };
    const { list, changed } = refreshParents([batter, crepes, brunch], newBatter);
    assert.deepEqual([...changed].sort(), [crepes.id, brunch.id].sort());
    const row = list[1].ingredients[0];
    assert.ok(Math.abs((ingredientGrams(row) ?? 0) - 150) < 1e-9);
    assert.equal(row.baseQuantityG, 850);

    assert.deepEqual(subRecipeCandidates(batter, [batter, crepes, brunch]), []);
    assert.deepEqual(
      subRecipeCandidates(brunch, [batter, crepes, brunch]).map((r) => r.name),
      ["Pâte", "Crêpes"],
    );
  });
});

describe("recipeTotalGrams (AvenCals)", () => {
  it("sums ingredient grams, null when one has no weight or none", () => {
    const weighted = (g, scale = 1) => ({ id: String(g), name: "x", baseQuantityG: g, quantityScale: scale, baseCalories: 0, baseProteinG: 0, baseCarbsG: 0, baseFatG: 0 });
    assert.equal(recipeTotalGrams({ ingredients: [weighted(100), weighted(50, 2)] }), 200);
    assert.equal(recipeTotalGrams({ ingredients: [weighted(100), { ...weighted(0), baseQuantityG: null }] }), null);
    assert.equal(recipeTotalGrams({ ingredients: [] }), null);
  });
});

describe("withKnownWeight (AvenCals)", () => {
  it("turns a weightless ingredient into a weighted one, same nutrition", () => {
    const ing = { id: "a", name: "Assiette de pâtes", baseQuantityG: null, quantityScale: 0.5, baseCalories: 600, baseProteinG: 20, baseCarbsG: 100, baseFatG: 10 };
    const before = scaledIngredient(ing);
    const w = withKnownWeight(ing, 175);
    assert.equal(w.baseQuantityG, 350);
    assert.equal(ingredientGrams(w), 175);
    assert.deepEqual(scaledIngredient(w), before);
    assert.equal(withKnownWeight(ing, 0), ing);
  });
});

describe("entriesToLinkToRecipes (AvenCals)", () => {
  const c = [{ name: "Oats" }];
  it("links old recipe entries by name, skips linked / plain / unmatched / ambiguous", () => {
    const recipes = [{ id: "r1", name: "Porridge" }, { id: "r2", name: "Crêpes" }, { id: "r3", name: "crêpes " }];
    const entries = [
      { id: "a", name: "  porridge ", constituents: c, recipeId: null },
      { id: "b", name: "Porridge", constituents: c, recipeId: "x" },
      { id: "c", name: "Porridge", constituents: [] },
      { id: "d", name: "Pancakes", constituents: c },
      { id: "e", name: "Crêpes", constituents: c },
    ];
    const linked = entriesToLinkToRecipes(entries, recipes);
    assert.deepEqual(linked.map((e) => [e.id, e.recipeId]), [["a", "r1"]]);
  });
});
