// @ts-check
import { test, mock } from "node:test";
import assert from "node:assert/strict";
import { createOffSearch, OFF_SEARCH_DEBOUNCE_MS } from "../ui/off-search.js";
import { resetLookupCooldown } from "../off-client.js";

/** AvenCals: shared Open Food Facts name search (recipe editor + add-food Recents tab). */

const wait = (ms) => new Promise((r) => setTimeout(r, ms));

test("createOffSearch: debounced search, only the last query hits the network, block lists the hits", async () => {
  resetLookupCooldown();
  const fetchMock = mock.method(globalThis, "fetch", async () =>
    Response.json({
      hits: [{ code: "123", product_name: "Flocons d'avoine", brands: ["xx:quaker"], nutriments: { "energy-kcal_100g": 372 } }],
    }),
  );
  try {
    let changes = 0;
    const off = createOffSearch(() => changes++);
    assert.equal(off.html("kcal"), "");

    off.schedule("av"); // too short: nothing scheduled
    off.schedule("avo");
    off.schedule("avoine");
    assert.match(off.html("kcal"), /recipe-off-status/); // "searching…" while waiting
    await wait(OFF_SEARCH_DEBOUNCE_MS + 100);

    assert.equal(fetchMock.mock.callCount(), 1);
    assert.match(String(fetchMock.mock.calls[0].arguments[0]), /q=avoine&/);
    assert.equal(changes, 1);
    const html = off.html("kcal");
    assert.match(html, /Open Food Facts/);
    assert.match(html, /data-off-pick="123"/);
    assert.match(html, /Flocons d&#39;avoine|Flocons d'avoine/);
    assert.match(html, /Quaker/);

    // Clearing the query hides the block.
    off.schedule("");
    assert.equal(off.html("kcal"), "");
  } finally {
    fetchMock.mock.restore();
    resetLookupCooldown();
  }
});

test("createOffSearch: unreachable Open Food Facts shows a status line, no hits", async () => {
  resetLookupCooldown();
  const fetchMock = mock.method(globalThis, "fetch", async () => {
    throw new TypeError("offline");
  });
  try {
    const off = createOffSearch(() => {});
    off.schedule("lait");
    await wait(OFF_SEARCH_DEBOUNCE_MS + 100);
    const html = off.html("kcal");
    assert.match(html, /recipe-off-status/);
    assert.doesNotMatch(html, /data-off-pick/);
  } finally {
    fetchMock.mock.restore();
    resetLookupCooldown();
  }
});
