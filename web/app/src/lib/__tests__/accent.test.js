// @ts-check
// Design E5: Violet and Indigo are merged. A saved "indigo" accent must silently
// become "purple" (Violet), and nothing may still offer or style Indigo.
import { test } from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { migrateAccent, RETIRED_ACCENTS } from "../accent.js";

const read = (/** @type {string} */ rel) => readFileSync(new URL(rel, import.meta.url), "utf8");

test("migrateAccent maps the retired Indigo accent to Violet (purple)", () => {
  assert.equal(migrateAccent("indigo"), "purple");
});

test("migrateAccent leaves current accents and empty values alone", () => {
  for (const id of ["system", "plum", "peach", "teal", "blue", "green", "purple", "pink", "orange", "neutral"]) {
    assert.equal(migrateAccent(id), id);
  }
  assert.equal(migrateAccent(undefined), undefined);
  assert.equal(migrateAccent(null), null);
  assert.equal(migrateAccent("toString"), "toString");
});

test("every retired accent points at an accent the stylesheet still defines", () => {
  const tokens = read("../../../css/tokens.css");
  for (const [retired, target] of Object.entries(RETIRED_ACCENTS)) {
    assert.ok(!tokens.includes(`data-accent="${retired}"`), `${retired} still has a token block`);
    assert.ok(tokens.includes(`data-accent="${target}"`), `${target} has no token block`);
  }
});

test("the accent picker no longer offers Indigo", () => {
  const settings = read("../../components/settings-view.js");
  assert.ok(!/id:\s*"indigo"/.test(settings));
  assert.ok(/id:\s*"purple"/.test(settings));
});

test("prefs.load migrates the saved accent", () => {
  const db = read("../db.js");
  assert.match(db, /migrateAccent\(merged\.accent\)/);
});
