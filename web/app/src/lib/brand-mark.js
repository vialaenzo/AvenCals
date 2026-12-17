// @ts-check
/**
 * The AvenCals mark, « C qui devient A »: one stroke draws a C, rises to a point
 * and comes back down as the right leg of an A; a short crossbar closes the A.
 *
 * Geometry matches the Android Canvas (`ui/components/ChompassMark.kt`) and the
 * generated launcher/SVG assets (`scripts/assets/build_icon_mark.py`). The paint
 * stays in CSS: `--mark-paint` is the Ripened gradient on cream and its glow
 * variant on plum, so the same markup works on both grounds.
 */

/** Stroke + crossbar geometry in a 200-unit box. */
export const BRAND_MARK_GEOMETRY = Object.freeze({
  box: 200,
  stroke: "M116.7 161A50 50 0 1 1 98.4 71.1L110 30L164 170",
  strokeWidth: 24,
  bar: "M92 124H146",
  barWidth: 18,
});

/**
 * Mark SVG.
 *
 * `intro` plays the first-run sequence (the stroke draws the C up into the A,
 * then the crossbar) before the idle float; `idle` keeps the mark floating.
 * Both stop under `prefers-reduced-motion` (see main.css).
 *
 * @param {{ intro?: boolean, idle?: boolean, label?: string, className?: string }} [options]
 * @returns {string}
 */
export function brandMarkSvg(options = {}) {
  const { intro = false, idle = true, label = "", className = "" } = options;
  const g = BRAND_MARK_GEOMETRY;
  const classes = ["brand-mark", intro ? "brand-mark--intro" : "", idle ? "brand-mark--idle" : "", className]
    .filter(Boolean)
    .join(" ");
  const a11y = label ? `role="img" aria-label="${escapeAttr(label)}"` : 'aria-hidden="true" focusable="false"';
  return `<svg class="${classes}" viewBox="0 0 ${g.box} ${g.box}" ${a11y}>
    <path class="brand-mark__stroke" pathLength="1" d="${g.stroke}" />
    <path class="brand-mark__bar" pathLength="1" d="${g.bar}" />
  </svg>`;
}

/**
 * The « avencals » wordmark: the type of the original bitten-"o" wordmark,
 * split after « aven », with « cals » in the fixed brand peach.
 *
 * @param {string} [className]
 * @returns {string}
 */
export function brandWordmark(className = "") {
  const classes = ["wordmark", className].filter(Boolean).join(" ");
  return `<span class="${classes}" role="img" aria-label="AvenCals"><span aria-hidden="true">aven<span class="wordmark__tail">cals</span></span></span>`;
}

/**
 * Escape a value for a quoted attribute.
 * @param {unknown} value
 * @returns {string}
 */
function escapeAttr(value) {
  return String(value ?? "").replace(/[&<>"']/g, (c) =>
    /** @type {Record<string, string>} */ ({
      "&": "&amp;",
      "<": "&lt;",
      ">": "&gt;",
      '"': "&quot;",
      "'": "&#39;",
    })[c]
  );
}
