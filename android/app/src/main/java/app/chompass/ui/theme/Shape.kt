package app.chompass.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Material slots on the design-system radius scale ([AvenRadius], section 2.5):
 * extraSmall 4 (thin bars), small 8 (mini chips, badges), medium 12 (fields,
 * tiles, menus), large 16 (cards, grouped rows), extraLarge 28 (sheets, dialogs).
 */
val Shapes = Shapes(
    extraSmall = RoundedCornerShape(AvenRadius.xs),
    small = RoundedCornerShape(AvenRadius.sm),
    medium = RoundedCornerShape(AvenRadius.md),
    large = RoundedCornerShape(AvenRadius.lg),
    extraLarge = RoundedCornerShape(AvenRadius.xxl),
)

/**
 * Corner radius of screen cards (Home, Progress, Settings sections):
 * [AvenRadius.xl] (20) as in the mockup (question 7.10, decided). Change it
 * here only.
 */
internal val AvenCardRadius = AvenRadius.xl

/** Shape of a screen card: see [AvenCardRadius]. */
internal val AvenCardShape = RoundedCornerShape(AvenCardRadius)

/** Text fields and search bars: [AvenRadius.md] (12, R2). */
internal val AvenFieldShape = RoundedCornerShape(AvenRadius.md)

/** Mini chips and badges (`.a-badge`, `.a-mini`, `--r-mini`): [AvenRadius.sm] (8). */
internal val AvenMiniShape = RoundedCornerShape(AvenRadius.sm)

/** Straight edges where a grouped row meets its neighbour. */
internal val AvenSquareShape = RoundedCornerShape(0.dp)

/**
 * Fixed-height / pill-height containers: chips, pills, capsule input bars and,
 * since the design system v2 (R2), every button (`radius-full`).
 * Stays a perfect capsule even when the content grows (e.g. multiline input).
 * True circles (avatars, dots, badges, icon-only round buttons) keep
 * [CircleShape]; this token is for pill-height surfaces so shape language is
 * greppable in one place.
 *
 * Growable containers MUST use fixed M3 slots instead (sheets/dialogs
 * [Shapes.extraLarge], cards [AvenCardShape]); percent-based corner shapes are
 * forbidden on growable containers because the radius scales with the smaller
 * side — multi-row cards grew 100-180dp circular corners that clipped content
 * (precedent comment in FoodSheetPrimitives.kt SheetPillCard, 6.0.0 beta
 * device pass 2026-10-31).
 */
val CapsuleShape = CircleShape
