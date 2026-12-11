// @ts-check
// AvenCals: Open Food Facts search by name, shared by the recipe editor's
// ingredient search and the add-food sheet (Recents tab). Owns the debounce,
// the in-flight request, the result block markup and the pick → product
// lookup; callers keep their own local results and decide what a picked
// product becomes.

import { lookupBarcode, searchOffProducts } from "../off-client.js";
import { formatEnergy } from "../energy-format.js";
import { t } from "../i18n/index.js";
import { escapeHtml, escapeAttr } from "./html.js";
import { showToast } from "./toast.js";

/** Pause after the last keystroke before asking Open Food Facts (shared, rate-limited API). */
export const OFF_SEARCH_DEBOUNCE_MS = 450;

/**
 * @param {() => void} onChange called when results, loading or picking state change (repaint the block).
 */
export function createOffSearch(onChange) {
  /** @type {{query: string, hits: import('../off-client.js').OffSearchHit[], loading: boolean, unreachable: boolean, picking: string|null}} */
  const st = { query: "", hits: [], loading: false, unreachable: false, picking: null };
  /** @type {ReturnType<typeof setTimeout>|undefined} */
  let timer;
  /** @type {AbortController|null} */
  let abort = null;
  let current = "";

  return {
    /** True while a search waits for Open Food Facts (the field shows a spinner). */
    isLoading() {
      return st.loading;
    },

    /** Search `query` after the debounce (3+ characters); cancels any earlier search. */
    schedule(/** @type {string} */ query) {
      clearTimeout(timer);
      abort?.abort();
      current = String(query ?? "").trim();
      const wanted = current;
      if (wanted.length < 3) {
        Object.assign(st, { query: "", hits: [], loading: false, unreachable: false });
        return;
      }
      st.loading = true;
      timer = setTimeout(async () => {
        abort = new AbortController();
        const res = await searchOffProducts(wanted, { signal: abort.signal });
        if (current !== wanted) return; // typed on meanwhile
        Object.assign(st, { query: wanted, hits: res.hits, loading: false, unreachable: res.unreachable });
        onChange();
      }, OFF_SEARCH_DEBOUNCE_MS);
    },

    /**
     * The "Open Food Facts" block (heading, hits, status) for the current
     * query, or "" when there is nothing to show.
     * @param {"kcal"|"kj"|string} unit
     */
    html(unit) {
      const hits = st.query === current ? st.hits : [];
      const rows = hits
        .map((h) => {
          const per100 =
            h.kcal100 == null
              ? ""
              : `${formatEnergy(Math.round(h.kcal100), /** @type {any} */ (unit))} / 100 g · ${Math.round(h.protein100 ?? 0)}P / ${Math.round(h.carbs100 ?? 0)}C / ${Math.round(h.fat100 ?? 0)}F`;
          const meta = [h.brand, per100].filter(Boolean).join(" · ");
          return `<button type="button" data-off-pick="${escapeAttr(h.code)}"${st.picking ? " disabled" : ""}><strong>${escapeHtml(h.name)}</strong>${st.picking === h.code ? " …" : ""}<br/><span class="recents-meta">${escapeHtml(meta)}</span></button>`;
        })
        .join("");
      const status = st.loading
        ? `<p class="recents-meta recipe-off-status">${t("recipe.off_searching")}</p>`
        : st.unreachable && st.query === current
          ? `<p class="recents-meta recipe-off-status">${t("recipe.off_unreachable")}</p>`
          : "";
      // "Open Food Facts" is a brand name: not translated.
      return rows || status ? `<p class="recipe-off-title">Open Food Facts</p>${rows}${status}` : "";
    },

    /**
     * Wire the hit buttons painted by html(): a pick resolves the full product
     * (servings, micronutrients, cache) through the barcode lookup.
     * @param {ParentNode} root
     * @param {(product: Record<string, unknown>) => void} onProduct
     */
    bind(root, onProduct) {
      root.querySelectorAll("[data-off-pick]").forEach((btn) =>
        btn.addEventListener("click", async () => {
          const code = String(btn.getAttribute("data-off-pick") ?? "");
          if (!code || st.picking) return;
          st.picking = code;
          onChange();
          const product = await lookupBarcode(code).catch(() => null);
          st.picking = null;
          if (!product) {
            showToast(t("recipe.barcode_not_found"));
            onChange();
            return;
          }
          onProduct(product);
        }),
      );
    },
  };
}
