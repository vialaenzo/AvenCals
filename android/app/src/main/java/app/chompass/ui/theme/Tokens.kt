package app.chompass.ui.theme

/**
 * Named spacing steps, kept for existing call sites. The values come from the
 * design-system space scale [AvenSpace] (section 2.6, generated in
 * AvenTokens.kt); new code can read [AvenSpace] directly. The PWA uses the same
 * scale as `--space-*` in `web/app/css/tokens.css`.
 */
object AppSpacing {
    /** 4.dp — icon-to-label gaps, tight intra-row spacing. */
    val Xs = AvenSpace.s4

    /** 8.dp — intra-group gaps, chip padding. */
    val Sm = AvenSpace.s8

    /** 12.dp — card-internal padding. */
    val Md = AvenSpace.s12

    /** 16.dp — screen gutters, section padding. */
    val Lg = AvenSpace.s16

    /** 20.dp — sheet gutters, hero padding. */
    val Xl = AvenSpace.s20

    /** 24.dp — section separation, large block gaps. */
    val Xxl = AvenSpace.s24
}
