// @ts-check
import { test, mock } from "node:test";
import assert from "node:assert/strict";
import { offSearchHitsFrom, searchOffProducts, resetLookupCooldown } from "../off-client.js";

/** AvenCals: Open Food Facts search by name (search-a-licious), used by the web recipe editor. */

test("offSearchHitsFrom maps hits, brands and per-100 g macros, skipping unusable rows", () => {
  const hits = offSearchHitsFrom({
    hits: [
      {
        code: "3017620422003",
        product_name: "Nutella",
        brands: ["xx:ferrero", "nutella"],
        nutriments: { "energy-kcal_100g": 539, proteins_100g: 6.3, carbohydrates_100g: 57.5, fat_100g: 30.9 },
      },
      { code: "", product_name: "no code" },
      { code: "123", product_name: "", generic_name: "" },
      { code: "456", generic_name: "Flocons d'avoine", brands: "Quaker, PepsiCo", nutriments: { "energy-kcal_100g": "372" } },
    ],
  });
  assert.equal(hits.length, 2);
  assert.deepEqual(hits[0], {
    code: "3017620422003",
    name: "Nutella",
    brand: "Ferrero",
    kcal100: 539,
    protein100: 6.3,
    carbs100: 57.5,
    fat100: 30.9,
  });
  assert.equal(hits[1].name, "Flocons d'avoine");
  assert.equal(hits[1].brand, "Quaker");
  assert.equal(offSearchHitsFrom({ hits: [{ code: "1", product_name: "x", brands: ["xx:bauck-hof"] }] })[0].brand, "Bauck Hof");
  assert.equal(hits[1].kcal100, 372);
  assert.equal(hits[1].protein100, null);
  assert.deepEqual(offSearchHitsFrom(null), []);
});

test("searchOffProducts: short query skips the network; 429 trips the cooldown; failures never throw", async () => {
  resetLookupCooldown();
  const fetchMock = mock.method(globalThis, "fetch", async () => new Response("", { status: 429 }));
  try {
    assert.deepEqual(await searchOffProducts("ab"), { hits: [], unreachable: false });
    assert.equal(fetchMock.mock.callCount(), 0);

    assert.deepEqual(await searchOffProducts("avoine"), { hits: [], unreachable: true });
    assert.equal(fetchMock.mock.callCount(), 1);
    assert.match(String(fetchMock.mock.calls[0].arguments[0]), /^https:\/\/search\.openfoodfacts\.org\/search\?q=avoine&/);

    // Cooldown: no further request.
    assert.deepEqual(await searchOffProducts("lait"), { hits: [], unreachable: true });
    assert.equal(fetchMock.mock.callCount(), 1);

    resetLookupCooldown();
    fetchMock.mock.mockImplementation(async () => {
      throw new TypeError("network down");
    });
    assert.deepEqual(await searchOffProducts("lait"), { hits: [], unreachable: true });
  } finally {
    fetchMock.mock.restore();
    resetLookupCooldown();
  }
});
