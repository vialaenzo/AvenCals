// @ts-check
/**
 * The AvenCals mark, « A en couverts »: a fork and a knife cross near the top
 * and their handles spread into the legs of an A; a short crossbar closes the A.
 *
 * Geometry matches the Android Canvas (`ui/components/ChompassMark.kt`) and the
 * generated launcher/SVG assets (`scripts/assets/build_icon_mark.py`). The paint
 * stays in CSS: `--mark-paint` is the Ripened gradient on cream and its glow
 * variant on plum, so the same markup works on both grounds.
 */

/** Fork, knife and crossbar geometry in a 200-unit box. */
export const BRAND_MARK_GEOMETRY = Object.freeze({
  box: 200,
  /** The handles: the A's left (fork) and right (knife) legs. */
  forkHandle: "M110.6 69.7L51.2 172.6",
  knifeHandle: "M99.6 87.3L148.8 172.6",
  handleWidth: 19,
  /** The fork's three tines, one stroke (the middle tine is traced up and back). */
  forkHead: "M123.8 22.4L108 49.9Q100 63.6 110.6 69.7L134.4 28.5L110.6 69.7Q121.2 75.8 129.1 62.1L144.9 34.6",
  tineWidth: 9,
  /** The blade, filled; its outline is stroked too, which rounds the tip. */
  knifeBlade: "M108.2 82.3L74.3 23.5C62.7 39.4 73 61.2 80.9 75L90.9 92.3Z",
  bladeEdgeWidth: 5.5,
  /** The A's crossbar, between the two handles. */
  bar: "M69.3 141.3H130.7",
  barWidth: 18,
});

/**
 * Mark SVG.
 *
 * `intro` plays the first-run sequence (the fork and the knife draw, the blade
 * fills, then the crossbar) before the idle float; `idle` keeps the mark floating.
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
    <path class="brand-mark__leg" pathLength="1" stroke-width="${g.handleWidth}" d="${g.forkHandle}" />
    <path class="brand-mark__leg" pathLength="1" stroke-width="${g.handleWidth}" d="${g.knifeHandle}" />
    <path class="brand-mark__leg" pathLength="1" stroke-width="${g.tineWidth}" d="${g.forkHead}" />
    <path class="brand-mark__leg brand-mark__blade" pathLength="1" stroke-width="${g.bladeEdgeWidth}" d="${g.knifeBlade}" />
    <path class="brand-mark__bar" pathLength="1" stroke-width="${g.barWidth}" d="${g.bar}" />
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
