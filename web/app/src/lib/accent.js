// @ts-check

/**
 * Accent ids that no longer exist, mapped to the one that replaced them.
 * Design E5: Indigo is merged into Violet ("purple"), the two had the same hue
 * and indistinguishable dark tones. Mirrors `AppThemeColor.fromKey` on Android.
 */
export const RETIRED_ACCENTS = Object.freeze({ indigo: "purple" });

/**
 * The accent a saved preference resolves to today.
 * @param {string | undefined | null} accent
 * @returns {string | undefined | null}
 */
export function migrateAccent(accent) {
  if (typeof accent !== "string") return accent;
  return Object.prototype.hasOwnProperty.call(RETIRED_ACCENTS, accent)
    ? RETIRED_ACCENTS[/** @type {keyof typeof RETIRED_ACCENTS} */ (accent)]
    : accent;
}
