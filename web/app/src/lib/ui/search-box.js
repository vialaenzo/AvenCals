// @ts-check
// Search field of the add / food sheets (design system step 7, R12): the
// `.search-field` pill with a leading icon that changes state — the search
// glyph at rest, a spinner while a remote source answers — and a clear button
// as soon as there is text.

import { closeIcon, searchIcon } from "../icons.js";
import { t } from "../i18n/index.js";
import { escapeAttr } from "./html.js";

/**
 * @param {{ attrs: string, placeholder: string, value?: string, extraClass?: string }} opts
 *   attrs: the input's own attributes (data hooks, autocomplete…), already escaped.
 */
export function searchBoxHtml({ attrs, placeholder, value = "", extraClass = "" }) {
  const label = escapeAttr(placeholder);
  return `<div class="search-box${extraClass ? ` ${extraClass}` : ""}" data-search-box>
    <span class="search-box__icon" aria-hidden="true">${searchIcon}</span>
    <input type="search" class="search-field" ${attrs} placeholder="${label}" aria-label="${label}" value="${escapeAttr(value)}" />
    <button type="button" class="search-box__clear" data-search-clear aria-label="${escapeAttr(t("diary.note_clear"))}"${value ? "" : " hidden"}>${closeIcon}</button>
  </div>`;
}

/**
 * Refresh the icon state: spinner while `loading`, clear button when `query`.
 * @param {ParentNode} root
 * @param {string} query
 * @param {boolean} loading
 */
export function paintSearchState(root, query, loading) {
  const box = root.querySelector("[data-search-box]");
  if (!box) return;
  box.classList.toggle("is-loading", loading);
  const clear = box.querySelector("[data-search-clear]");
  if (clear instanceof HTMLElement) clear.hidden = !query;
}

/**
 * Wire the clear button: empties the field, runs `onInput` like a keystroke
 * would, and gives the focus back to the field.
 * @param {ParentNode} root
 * @param {() => void} onInput
 */
export function bindSearchClear(root, onInput) {
  const box = root.querySelector("[data-search-box]");
  const input = box?.querySelector("input");
  box?.querySelector("[data-search-clear]")?.addEventListener("click", () => {
    if (!(input instanceof HTMLInputElement)) return;
    input.value = "";
    onInput();
    input.focus();
  });
}
