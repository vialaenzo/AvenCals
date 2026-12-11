// @ts-check
import { escapeHtml, escapeAttr } from "./html.js";
import { chevronLeft } from "../icons.js";

/**
 * Shared subpage chrome: back chevron + sticky title.
 * @param {string} title
 * @param {{ backHref?: string }} [opts]
 */
export function subpageBar(title, opts = {}) {
  const backAttr = opts.backHref ? `data-back-href="${escapeAttr(opts.backHref)}"` : "data-back";
  return `
    <header class="subpage-bar">
      <button type="button" class="subpage-bar__back" ${backAttr} aria-label="Back">
        ${chevronLeft}
      </button>
      <h1 class="subpage-bar__title">${escapeHtml(title)}</h1>
    </header>`;
}

/**
 * Wire back buttons inside a host element.
 * @param {ParentNode} root
 * @param {string} [fallbackHash]
 */
export function bindSubpageBack(root, fallbackHash = "#/home") {
  root.querySelectorAll("[data-back], [data-back-href]").forEach((el) => {
    el.addEventListener("click", () => {
      const href = el.getAttribute("data-back-href");
      if (href) location.hash = href;
      else if (history.length > 1) history.back();
      else location.hash = fallbackHash;
    });
  });
}
