package app.chompass.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

/**
 * Central motion tokens, beside [AppSpacing]: a spec
 * change lands everywhere at once. The design-system values (section 2.8:
 * durations, easings, gauge / move / press springs) come from the generated
 * [AvenMotion]; the brand-mark timeline and the ring springs stay local.
 *
 * Four springs, two durations, one easing pair — the whole vocabulary:
 *  - The two fill springs are the app's existing tuned idiom, previously
 *    inlined as literals at every Animatable site (ring, macro cards, hero arc).
 *  - The press and spatial springs cover interaction feedback; they implement
 *    the two-spring interaction idiom studied in
 *    `docs/local/MORPHE_DESIGN_ANALYSIS.md` §1.2–§1.3. Parameter values are
 *    reimplemented there from scratch (the reference app is GPL-3.0; only
 *    numbers and techniques transfer, never code).
 *
 * Durations are raw milliseconds for `tween(...)` call sites; easings are the
 * two Material curves the tweens pair with.
 */
object AppMotion {
    /** Steady-state fill (`spring-gauge`): macro cards and the hero arc animate toward progress on this. */
    fun <T> fillSpring(): SpringSpec<T> =
        spring(dampingRatio = AvenMotion.springGaugeDamping, stiffness = AvenMotion.springGaugeStiffness)

    /** Launch replay of the activity ring: the slow first-run spec (response ≈ 1.2s). */
    fun <T> fillFirstRunSpring(): SpringSpec<T> = spring(dampingRatio = 0.75f, stiffness = 30f)

    /** Ring updates after launch: faster than [fillSpring] so corrections don't lag (response ≈ 0.6s). */
    fun <T> ringUpdateSpring(): SpringSpec<T> = spring(dampingRatio = 0.85f, stiffness = 110f)

    /** Press feedback (`spring-press`): sinks quickly, settles with a small bounce on release. */
    fun <T> pressSpring(): SpringSpec<T> =
        spring(dampingRatio = AvenMotion.springPressDamping, stiffness = AvenMotion.springPressStiffness)

    /** Scale of a pressed surface (`spring-press`). */
    const val PressScale = AvenMotion.springPressScale

    /** Selection, layout settle and the bottom-bar indicator (`spring-move`): soft reach, no overshoot. */
    fun <T> spatialSpring(): SpringSpec<T> =
        spring(dampingRatio = AvenMotion.springMoveDamping, stiffness = AvenMotion.springMoveStiffness)

    /** State layer, check mark (ms, `duration-instant`). */
    const val TweenInstantMs = AvenMotion.durationInstant

    /** Fast fade duration (ms, `duration-fast`), used inside spring-driven exits. */
    const val TweenFastMs = AvenMotion.durationFast

    /** Default UI transition duration (ms, `duration-base`) for color/fade/slide changes. */
    const val TweenDefaultMs = AvenMotion.durationBase

    /** Sheet rise (ms, `duration-sheet`). */
    const val TweenSheetMs = AvenMotion.durationSheet

    /** Shared-Z page transition duration (ms, `duration-slow`). */
    const val TweenNavMs = AvenMotion.durationSlow

    /** Short fade split inside nav transitions (ms): outgoing window / incoming delay. */
    const val NavFadeShortMs = 90

    /** Ambient record/listening pulse duration (ms). */
    const val TweenPulseMs = 800

    // --- Brand mark intro (welcome step) -----------------------------------
    // Timeline transcribed from docs/brand/logo-system.html §"mark motion":
    // the ring draws, the needle spins three turns and settles into the bite,
    // the dial flinches, then the needle sways ±2.4° forever.

    /** Settle time before the ring starts drawing (ms). */
    const val MarkIntroDelayMs = 120

    /** Ring trim-in duration (ms). */
    const val MarkDrawMs = 900

    /** Needle spin start offset (ms). */
    const val MarkNeedleDelayMs = 180

    /** Needle spin duration (ms): −1080° → overshoot → settle. */
    const val MarkNeedleMs = 1450

    /** Chomp start offset (ms) — lands after the needle passes the bite. */
    const val MarkChompDelayMs = 1080

    /** Chomp squash-and-stretch duration (ms). */
    const val MarkChompMs = 550

    /** Delay before the idle sway starts on a first-run mark (ms). */
    const val MarkSwayStartMs = 2100

    /** Idle sway loop length (ms). */
    const val MarkSwayMs = 7000

    /** General mark ease-out (emphasised decelerate, `easing-exit`). */
    val MarkEasing: Easing = AvenMotion.easingExit

    /** Ring draw ease: steady in and out, so the trim never snaps. */
    val MarkDrawEasing = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

    /** Chomp + ring-pulse ease: the study's overshoot curve (`easing-bounce`), what makes the bite feel fleshy. */
    val MarkChompEasing: Easing = AvenMotion.easingBounce

    /** Fade the mark in when it enters (study `cp-markIn`, .45 s ease). */
    const val MarkInMs = 450

    /** Idle float: the whole mark rises and settles on this loop (study `float`, 7 s). */
    const val MarkFloatMs = 7000

    /** Float travel as a fraction of the mark's own side (study: 10 px on its ~360 px hero). */
    const val MarkFloatRise = 0.028f

    /** CSS `ease`: the mark-in fade. */
    val MarkInEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

    /** CSS `ease-in-out`: the idle float. */
    val MarkFloatEasing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

    /** Default curve (`easing-standard`) for container/position transitions and fades. */
    val EasingStandard: Easing = AvenMotion.easingStandard

    /** Enter curve (`easing-exit`: sheets, menus, pages arriving). */
    val EasingDecelerate: Easing = AvenMotion.easingExit

    /** Overshoot (`easing-bounce`): add-sheet tiles, the rotating "+". */
    val EasingBounce: Easing = AvenMotion.easingBounce
}
