package app.chompass.ui.home

import app.chompass.ui.icons.AvenIcons
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chompass.R
import app.chompass.models.ActiveBurnShade
import app.chompass.models.ActiveDayClassifier
import app.chompass.models.BudgetClassCopy
import app.chompass.models.ActiveCalorieSource
import app.chompass.models.EnergyFormat
import app.chompass.models.GoalDerivation
import app.chompass.models.GoalFormulaReference
import app.chompass.models.HomeCalorieDisplay
import app.chompass.models.HomeCalorieDisplayMode
import app.chompass.models.HomeCalorieHeroLayout
import app.chompass.models.LocaleFormat
import app.chompass.models.NutritionConstants
import app.chompass.ui.components.ChompassDialog
import app.chompass.ui.components.ChompassDialogActions
import app.chompass.ui.components.energyText
import app.chompass.ui.components.energyUnitLabel
import app.chompass.ui.navigation.LocalLaunchFillEpoch
import app.chompass.ui.navigation.LocalEnergyUnit
import app.chompass.ui.components.pressScale
import app.chompass.ui.components.AnimatedNumberText
import app.chompass.ui.components.rememberHatchBrush
import app.chompass.ui.theme.AppMotion
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.CapsuleShape
import app.chompass.ui.theme.heroGradientEnd
import app.chompass.ui.progress.LegendSwatch
import app.chompass.ui.theme.tabular

// ── Calorie hero ─────────────────────────────────────────────────────

/**
 * The Home calorie hero: the selected kcal value in display numerals over a
 * 10dp progress capsule (accent fill, soft glow), with the goal and remaining
 * labels beneath. Changes animate — counter swap and fill springs via the
 * AppMotion specs in the composables below.
 */
private data class CalorieHeroInput(
    val current: Int,
    val baseGoal: Int,
    val planned: Int,
    val activeCalories: Int,
    val displayMode: HomeCalorieDisplayMode,
    val activeCalorieSource: ActiveCalorieSource?,
    val showActiveCalories: Boolean,
    val liveActiveBurn: Int,
    val burnShade: ActiveBurnShade?,
    val displayTarget: Int,
    val budgetClass: ActiveDayClassifier.ActiveDayClassification? = null,
    val restingBurn: Int?,
    val freezeProgress: Boolean,
    val dayTypeLabel: String?,
    val dayTypeColor: Color?,
    val onDayTypeClick: (() -> Unit)?,
    val untracked: Boolean,
    val onUntrackedClick: (() -> Unit)?,
    val recalcDetailsAvailable: Boolean,
    val onShowRecalcDetails: (() -> Unit)?,
    val goalDerivation: GoalDerivation?,
    val preview: Boolean,
    /** AvenCals: tapping the burn caption opens the day's active burn list. */
    val onActiveCaloriesClick: (() -> Unit)? = null,
)

@Composable
internal fun CalorieHero(
    current: Int,
    baseGoal: Int,
    /** Planned (not yet eaten) kcal; drawn as a fainter arc under the logged fill. */
    planned: Int = 0,
    activeCalories: Int,
    displayMode: HomeCalorieDisplayMode,
    activeCalorieSource: ActiveCalorieSource? = null,
    /** When true, Settings asks to surface today's active burn in the hero. */
    showActiveCalories: Boolean = false,
    /** Today's live active burn (measured + manual), mode-independent — the
     *  caption number. Unlike [activeCalories] it is non-zero in STATIC mode. */
    liveActiveBurn: Int = 0,
    /**
     * Energy-balance shades for the arc (live active vs the day's active norm).
     * Non-null for ADD_ACTIVE with a live measured source (Health Connect or
     * debug), including the measured-0 morning; PAL-estimate/manual-only days
     * keep the legacy budget tail.
     */
    burnShade: ActiveBurnShade? = null,
    /** Resting (basal) burn so far, when known. Feeds the budget sheet's burned-today total. */
    restingBurn: Int? = null,
    freezeProgress: Boolean = false,
    /** #60: today's day-type label ("Training day"); null hides the chip. */
    dayTypeLabel: String? = null,
    dayTypeColor: androidx.compose.ui.graphics.Color? = null,
    /** Opens the day-type quick-switch sheet; chip hidden when null (previews). */
    onDayTypeClick: (() -> Unit)? = null,
    untracked: Boolean = false,
    onUntrackedClick: (() -> Unit)? = null,
    /** True when a goal-change explanation exists; shows the ⓘ dialog's recalc-details link. */
    recalcDetailsAvailable: Boolean = false,
    /** Opens the recalc details sheet (closes the ⓘ budget dialog first). */
    onShowRecalcDetails: (() -> Unit)? = null,
    /** Standing goal derivation for the ⓘ dialog's formula-baseline block. */
    goalDerivation: GoalDerivation? = null,
    displayTarget: Int,
    budgetClass: ActiveDayClassifier.ActiveDayClassification? = null,
    layout: HomeCalorieHeroLayout? = null,
    /** Sample render inside pickers/previews: frozen progress, no budget sheet. */
    preview: Boolean = false,
    /** AvenCals: opens the day's active burn list (add / edit / delete). */
    onActiveCaloriesClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val input = CalorieHeroInput(
        current = current,
        baseGoal = baseGoal,
        planned = planned,
        activeCalories = activeCalories,
        displayMode = displayMode,
        activeCalorieSource = activeCalorieSource,
        showActiveCalories = showActiveCalories,
        liveActiveBurn = liveActiveBurn,
        burnShade = burnShade,
        restingBurn = restingBurn,
        freezeProgress = freezeProgress || preview,
        dayTypeLabel = dayTypeLabel,
        dayTypeColor = dayTypeColor,
        onDayTypeClick = onDayTypeClick,
        untracked = untracked,
        onUntrackedClick = onUntrackedClick,
        recalcDetailsAvailable = recalcDetailsAvailable,
        onShowRecalcDetails = onShowRecalcDetails,
        goalDerivation = goalDerivation,
        displayTarget = displayTarget,
        budgetClass = budgetClass,
        preview = preview,
        onActiveCaloriesClick = onActiveCaloriesClick.takeUnless { preview },
    )
    when (layout) {
        HomeCalorieHeroLayout.COMPACT_HORIZONTAL -> CompactHorizontalCalorieHero(input, modifier)
        HomeCalorieHeroLayout.SIDE_GAUGE -> SideGaugeCalorieHero(input, modifier)
        HomeCalorieHeroLayout.COMPACT_ARC -> CompactArcCalorieHero(input, modifier)
        HomeCalorieHeroLayout.HIDDEN -> Unit
        null -> DefaultCalorieHero(input, modifier)
    }
}

/** Derived state shared by every hero variant (one budget read per layout). */
private data class CalorieHeroDerived(
    val effectiveGoal: Int,
    /** Number the arc end / goal line reads against (expected day when shading). */
    val target: Int,
    val remaining: Int,
    val fillRatio: Float,
    val plannedFillRatio: Float,
    val shadesActive: Boolean,
    /** Planned kcal for the "+X planned" caption; 0 hides caption, segment, and legend row. */
    val planned: Int,
    /** Eaten past the target: "X over" replaces "X left" (C8, R8). 0 under the target. */
    val over: Int = 0,
    /** Hatched share at the end of the gauge when over: over / eaten (0 under the target). */
    val overFraction: Float = 0f,
)

private fun calorieHeroDerived(input: CalorieHeroInput): CalorieHeroDerived = with(input) {
    val effectiveGoal = HomeCalorieDisplay.effectiveGoal(displayMode, baseGoal, activeCalories)
    val shade = burnShade
    val shadesActive = shade != null && shade.projectedActive > 0 &&
        displayMode == HomeCalorieDisplayMode.ADD_ACTIVE
    // The budget already decided the arc end. Do not recompute it from the
    // full-day typical.
    val target = displayTarget.coerceAtLeast(0)
    val fillRatio = if (target > 0) {
        (current.coerceAtLeast(0).toFloat() / target).coerceIn(0f, 1f)
    } else {
        0f
    }
    val plannedFillRatio = if (planned <= 0 || target <= 0) {
        0f
    } else {
        ((current + planned).coerceAtLeast(0).toFloat() / target).coerceIn(0f, 1f)
    }.coerceAtLeast(fillRatio)
    CalorieHeroDerived(
        effectiveGoal = effectiveGoal,
        target = target,
        remaining = (target - current).coerceAtLeast(0),
        fillRatio = fillRatio,
        plannedFillRatio = plannedFillRatio,
        shadesActive = shadesActive,
        planned = planned,
        over = if (target > 0) (current - target).coerceAtLeast(0) else 0,
        overFraction = if (target > 0 && current > target) {
            ((current - target).toFloat() / current).coerceIn(0f, 1f)
        } else {
            0f
        },
    )
}

/** Shared fill animation: launch-epoch restart + spring; frozen heroes snap. */
@Composable
private fun rememberArcAnimation(
    ratio: Float,
    freezeProgress: Boolean,
): Animatable<Float, AnimationVector1D> {
    val epoch = LocalLaunchFillEpoch.current
    var lastEpoch by rememberSaveable { mutableIntStateOf(0) }
    val animatedRatio = remember { Animatable(if (lastEpoch == epoch) ratio else 0f) }
    LaunchedEffect(epoch, ratio) {
        if (freezeProgress) {
            animatedRatio.snapTo(ratio)
            return@LaunchedEffect
        }
        val spec = AppMotion.fillSpring<Float>()
        if (lastEpoch != epoch) {
            animatedRatio.snapTo(0f)
            animatedRatio.animateTo(ratio, spec)
            lastEpoch = epoch
        } else {
            animatedRatio.animateTo(ratio, spec)
        }
    }
    return animatedRatio
}

private data class HeroBandTargets(
    val eaten: Float,
    val planned: Float,
    val base: Float,
    val typical: Float,
    val live: Float,
)

/** Settled band fractions. Shades off means typical and live spring toward zero. */
private fun heroBandTargets(
    eaten: Float,
    planned: Float,
    shadesActive: Boolean,
    shade: ActiveBurnShade?,
    baseGoal: Int,
    target: Int,
    displayMode: HomeCalorieDisplayMode,
): HeroBandTargets {
    val end = target
    val base = when {
        shadesActive && shade != null && end > 0 ->
            (baseGoal.toFloat() / end).coerceIn(0f, 1f)
        displayMode == HomeCalorieDisplayMode.ADD_ACTIVE && target > baseGoal && target > 0 ->
            (baseGoal.toFloat() / target).coerceIn(0f, 1f)
        else -> 0f
    }
    // Dim band is the classified projection, not the full-day typical.
    val typical = if (shadesActive && shade != null && end > 0) {
        (shade.projectedActive.coerceAtLeast(0).toFloat() / end).coerceIn(0f, 1f)
    } else {
        0f
    }
    val live = if (shadesActive && shade != null && end > 0) {
        (shade.live.coerceAtLeast(0).toFloat() / end).coerceIn(0f, 1f)
    } else {
        0f
    }
    return HeroBandTargets(eaten, planned, base, typical, live)
}

private class HeroBandAnims(
    val eaten: Animatable<Float, AnimationVector1D>,
    val planned: Animatable<Float, AnimationVector1D>,
    val base: Animatable<Float, AnimationVector1D>,
    val typical: Animatable<Float, AnimationVector1D>,
    val live: Animatable<Float, AnimationVector1D>,
    val targets: HeroBandTargets,
    private val freezeProgress: Boolean,
) {
    fun eatenNow(): Float = if (freezeProgress) targets.eaten else eaten.value
    fun plannedNow(): Float = if (freezeProgress) targets.planned else planned.value
    fun baseNow(): Float = if (freezeProgress) targets.base else base.value
    fun typicalNow(): Float = if (freezeProgress) targets.typical else typical.value
    fun liveNow(): Float = if (freezeProgress) targets.live else live.value
}

@Composable
private fun rememberHeroBandAnims(
    targets: HeroBandTargets,
    freezeProgress: Boolean,
): HeroBandAnims = HeroBandAnims(
    eaten = rememberArcAnimation(targets.eaten, freezeProgress),
    planned = rememberArcAnimation(targets.planned, freezeProgress),
    base = rememberArcAnimation(targets.base, freezeProgress),
    typical = rememberArcAnimation(targets.typical, freezeProgress),
    live = rememberArcAnimation(targets.live, freezeProgress),
    targets = targets,
    freezeProgress = freezeProgress,
)

/**
 * Gauge roles (design system v2, C8 / R8), one meaning per hue across every
 * layout: neutral track, `kcal` ramp for the eaten fill, `kcal-planned` ghost,
 * `energy-active-fill` for the activity-earned zone, the Health Connect bands
 * from `hc-estimate` (projected burn) and `hc-now` (live burn), `success` for
 * a burn above the typical day, hatched `error` past the target. The flame and
 * the burn caption read `energy-active` (peach), never the protein hue.
 */
private class HeroColors(
    val track: Color,
    val progress: Color,
    val progressEnd: Color,
    val planned: Color,
    val bonus: Color,
    val typical: Color,
    val liveBurn: Color,
    /** Live burn on the arcs' outer ring: plain `hc-now` over the screen. */
    val ringLive: Color,
    val success: Color,
    val muted: Color,
    val over: Color,
)

@Composable
private fun heroColors(): HeroColors {
    val c = AvenTheme.colors
    // Mockup track: `on-surface` at 10 % (the prototype wins over the README).
    val track = c.onSurface.copy(alpha = 0.10f)
    return HeroColors(
        track = track,
        progress = c.kcal,
        progressEnd = heroGradientEnd(c.kcal),
        planned = c.kcalPlanned,
        bonus = c.energyActiveFill.copy(alpha = 0.35f),
        typical = c.hcEstimate,
        // Opaque like the old live shade: the consumed re-pass reads over it.
        liveBurn = c.hcNow.compositeOver(track),
        ringLive = c.hcNow,
        success = c.success,
        muted = c.onSurfaceVariant,
        over = c.error,
    )
}

/** "766 left", or "120 over" past the target (C8, R8). */
@Composable
private fun remainingCaptionText(d: CalorieHeroDerived): String {
    val unit = LocalEnergyUnit.current
    return if (d.over > 0) {
        stringResource(R.string.home_calories_over, LocaleFormat.integer(EnergyFormat.quantity(d.over, unit)))
    } else {
        stringResource(R.string.home_calories_left, LocaleFormat.integer(EnergyFormat.quantity(d.remaining, unit)))
    }
}

/** Over-goal mark beside the caption: the state never rests on color alone. */
@Composable
private fun OverGoalIcon(size: Dp, modifier: Modifier = Modifier) {
    Icon(
        AvenIcons.Outlined.Error,
        contentDescription = null,
        tint = AvenTheme.colors.error,
        modifier = modifier.size(size),
    )
}

/**
 * Planned fill-end→planned-end band over the 0.35 ghost. 0.50 sits above the
 * ghost and below the 0.55 consumed-over-burn overlay so the same primary hue
 * never collides with either stack (0.55 over the `hc-*` bands is burn;
 * 0.50-on-ghost is planned). The burn bands are peach, a different hue.
 */
private const val PlannedSegmentAlpha = 0.50f

/** Animated bar bands below half a pixel are gone; the next stack may draw. */
private const val BarBandMinPx = 0.5f

/** Dash and gap of the arc's activity zone (mockup `stroke-dasharray="2 4"`). */
private val ActiveZoneDash = 2.dp
private val ActiveZoneGap = 4.dp

/** Health Connect ring: 4 wide, centred 5 + 2 past the main stroke's outer edge. */
private val HcRingStroke = 4.dp
private val HcRingGap = 5.dp

/**
 * The hero's 180° arc as one shared canvas: a circle at 2:1 or a shallow
 * ellipse on wider canvases. The oval spans the width minus the stroke and
 * exactly twice the height, so the diameter sits on the canvas's bottom edge.
 * Fills, the planned ghost, the activity zone and the Health Connect ring are
 * angle-based and identical for every variant; only the canvas size and
 * stroke differ. Paint order follows the mockup (`A.gauge`): track, dashed
 * activity zone, Health Connect ring (outside the stroke, so it may paint
 * past the canvas edge), planned, eaten, hatched over-goal end.
 */
@Composable
private fun CalorieArcCanvas(
    modifier: Modifier,
    stroke: Dp,
    fillRatio: Float,
    plannedFillRatio: Float,
    freezeProgress: Boolean,
    trackColor: Color,
    progressColor: Color,
    progressEndColor: Color,
    plannedColor: Color,
    bonusColor: Color,
    typicalColor: Color,
    liveBurnColor: Color,
    successColor: Color,
    overColor: Color,
    shadesActive: Boolean,
    shade: ActiveBurnShade?,
    baseGoal: Int,
    effectiveGoal: Int,
    displayMode: HomeCalorieDisplayMode,
    semanticsDescription: String? = null,
    /** Hatched share at the arc end past the target (0 = none). */
    overFraction: Float = 0f,
) {
    val overBrush = rememberHatchBrush(overColor)
    val bands = rememberHeroBandAnims(
        heroBandTargets(
            eaten = fillRatio,
            planned = plannedFillRatio,
            shadesActive = shadesActive,
            shade = shade,
            baseGoal = baseGoal,
            target = effectiveGoal,
            displayMode = displayMode,
        ),
        freezeProgress,
    )
    // Accent ramp for the eaten stroke: the theme color at the base, 20%
    // toward white at the tip, so the hero reads as the theme color with
    // depth instead of one flat band on every accent. Built once per color
    // pair: the shader resolves against each draw's bounds, so every frame
    // reuses the same brush.
    val eatenBrush = remember(progressColor, progressEndColor) {
        Brush.horizontalGradient(listOf(progressColor, progressEndColor))
    }
    Canvas(
        modifier = modifier.semantics {
            // TalkBack tracks the spring. The description stays the settled day.
            progressBarRangeInfo = ProgressBarRangeInfo(bands.eatenNow(), 0f..1f, 0)
            semanticsDescription?.let { contentDescription = it }
        }
    ) {
        val eatenFrac = bands.eatenNow()
        val plannedFrac = bands.plannedNow()
        val baseFrac = bands.baseNow()
        val typicalFrac = bands.typicalNow()
        val liveFrac = bands.liveNow()
        val strokePx = stroke.toPx()
        val inset = strokePx / 2f
        val arcSize = Size(size.width - strokePx, 2 * size.height - strokePx)
        val topLeft = Offset(inset, inset)
        val aMid = arcSize.width / 2f
        fun bandPx(fraction: Float) = (Math.PI * aMid * fraction).toFloat()
        drawArc(
            color = trackColor,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )
        // Activity-earned zone, base goal → arc end (mockup `A.gauge`):
        // `energy-active-fill` at 35 %, dashed 2 / 4 with round ends. Drawn
        // under planned and eaten, so intake covers it as it grows. With the
        // round caps the dashes merge into one softly scalloped band, as in
        // the mockup's SVG (one path, so the alpha is not stacked).
        if (bandPx(baseFrac) > BarBandMinPx) {
            val zoneStart = 180f * baseFrac
            val zoneSweep = (180f - zoneStart).coerceAtLeast(0f)
            if (zoneSweep > 0f) {
                drawArc(
                    color = bonusColor,
                    startAngle = 180f + zoneStart,
                    sweepAngle = zoneSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(
                        width = strokePx,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(ActiveZoneDash.toPx(), ActiveZoneGap.toPx()),
                        ),
                    ),
                )
            }
        }
        // Health Connect bands on a thin ring outside the stroke (mockup: 4
        // wide, 5 past the stroke's outer edge), from the base goal: the live
        // burn in `hc-now`, the rest of the projected burn in `hc-estimate`,
        // any burn past the projection in `success`. Shade sweeps spring to
        // zero instead of popping off.
        if (bandPx(typicalFrac) > BarBandMinPx || bandPx(liveFrac) > BarBandMinPx) {
            val ringOffset = strokePx / 2f + HcRingGap.toPx()
            val ringTopLeft = Offset(topLeft.x - ringOffset, topLeft.y - ringOffset)
            val ringSize = Size(arcSize.width + 2 * ringOffset, arcSize.height + 2 * ringOffset)
            val ringStroke = Stroke(width = HcRingStroke.toPx(), cap = StrokeCap.Round)
            fun ringArc(color: Color, from: Float, to: Float) {
                val a = from.coerceIn(0f, 180f)
                val b = to.coerceIn(0f, 180f)
                if (b - a <= 0f) return
                drawArc(
                    color = color,
                    startAngle = 180f + a,
                    sweepAngle = b - a,
                    useCenter = false,
                    topLeft = ringTopLeft,
                    size = ringSize,
                    style = ringStroke,
                )
            }
            val baseAngle = 180f * baseFrac
            val typicalEnd = baseAngle + 180f * typicalFrac
            val liveEnd = baseAngle + 180f * liveFrac
            val liveWithin = minOf(liveEnd, typicalEnd)
            ringArc(typicalColor, liveWithin, typicalEnd)
            ringArc(liveBurnColor, baseAngle, liveWithin)
            ringArc(successColor, typicalEnd, liveEnd)
        }
        val eatenDegrees = 180f * eatenFrac
        if (plannedFrac > eatenFrac) {
            val plannedDraw = plannedFrac.coerceIn(0f, 1f)
            drawArc(
                color = plannedColor,
                startAngle = 180f,
                sweepAngle = 180f * plannedDraw,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            val plannedSweep = (180f * plannedDraw - eatenDegrees).coerceAtLeast(0f)
            if (plannedSweep > 0f) {
                // Round far cap. The start cap sits under the eaten stroke
                // drawn next, so the join stays one profile instead of a
                // square cut at the eaten tip.
                drawArc(
                    color = progressColor.copy(alpha = PlannedSegmentAlpha),
                    startAngle = 180f + eatenDegrees,
                    sweepAngle = plannedSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
        drawArc(
            brush = eatenBrush,
            startAngle = 180f,
            sweepAngle = eatenDegrees,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )
        // Past the target the arc is full: its last over/eaten share turns
        // into hatched `error` (R8), growing with the eaten spring.
        if (overFraction > 0f && eatenFrac > 0f) {
            val overSweep = 180f * overFraction.coerceIn(0f, 1f) * eatenFrac
            drawArc(
                brush = overBrush,
                startAngle = 360f - overSweep,
                sweepAngle = overSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
    }
}

/**
 * Slide-and-fade figure. Frozen heroes stay on plain [Text];
 * [AnimatedNumberText] already forces `softWrap = false`.
 */
@Composable
private fun HeroFigureText(
    text: String,
    animate: Boolean,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    color: Color = Color.Unspecified,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    autoSize: TextAutoSize? = null,
    contentDescription: String? = null,
) {
    if (animate) {
        AnimatedNumberText(
            value = text,
            modifier = modifier,
            style = style,
            fontSize = fontSize,
            fontWeight = fontWeight,
            color = color,
            maxLines = maxLines,
            overflow = overflow,
            autoSize = autoSize,
            contentDescription = contentDescription,
        )
    } else {
        Text(
            text = text,
            modifier = if (contentDescription == null) {
                modifier
            } else {
                modifier.semantics { this.contentDescription = contentDescription }
            },
            style = style.tabular(),
            fontSize = fontSize,
            fontWeight = fontWeight,
            color = color,
            maxLines = maxLines,
            overflow = overflow,
            softWrap = softWrap,
            autoSize = autoSize,
        )
    }
}

/**
 * "of <goal>" + ⓘ on one compact line. The whole line is the touch target so
 * the slim bowl stack keeps a sane tap area without a 48dp icon slot.
 *
 * @param large the default arc's line (mockup): `body` text and an 18dp ⓘ
 *   in a 40dp box; the compact layouts keep `caption` and a 16dp ⓘ.
 */
@Composable
private fun BudgetGoalLine(
    goalText: String,
    color: Color,
    tint: Color,
    onOpen: () -> Unit,
    description: String? = null,
    modifier: Modifier = Modifier,
    maxTextWidth: Dp = Dp.Unspecified,
    animateNumbers: Boolean = false,
    classLabel: String? = null,
    large: Boolean = false,
) {
    val onClickLabel = stringResource(R.string.home_calorie_budget_info)
    val src = remember { MutableInteractionSource() }
    val textModifier = if (maxTextWidth == Dp.Unspecified) {
        Modifier
    } else {
        Modifier.widthIn(max = maxTextWidth)
    }
    val goalStyle = if (large) AvenType.body else AvenType.caption
    val goalAutoSize = TextAutoSize.StepBased(
        minFontSize = 8.sp,
        maxFontSize = goalStyle.fontSize,
        stepSize = 0.5.sp,
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .pressScale(src)
            .clickable(
                interactionSource = src,
                indication = null,
                onClickLabel = onClickLabel,
                role = Role.Button,
                onClick = onOpen,
            )
            .semantics(mergeDescendants = true) { description?.let { contentDescription = it } },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (large) 2.dp else 3.dp),
        ) {
            if (animateNumbers) {
                HeroFigureText(
                    text = goalText,
                    animate = true,
                    modifier = textModifier,
                    style = goalStyle,
                    color = color,
                    maxLines = 1,
                    autoSize = goalAutoSize,
                )
            } else {
                Text(
                    goalText,
                    style = goalStyle,
                    color = color,
                    maxLines = 1,
                    autoSize = goalAutoSize,
                    modifier = textModifier,
                )
            }
            if (large) {
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        AvenIcons.Outlined.Info,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else {
                Icon(
                    AvenIcons.Outlined.Info,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        if (!classLabel.isNullOrBlank()) {
            Text(
                classLabel,
                style = AvenType.overline,
                fontWeight = FontWeight.Medium,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = textModifier,
            )
        }
    }
}

/** Spoken goal line. Speaks the number on screen when the arc is not sedentary + live. */
@Composable
private fun calorieBudgetDescription(input: CalorieHeroInput): String? = with(input) {
    if (displayMode != HomeCalorieDisplayMode.ADD_ACTIVE) return@with null
    val unit = LocalEnergyUnit.current
    val label = budgetClassLabel(budgetClass)
    val decomposed = HomeCalorieDisplay.effectiveGoal(displayMode, baseGoal, activeCalories)
    val shownTarget = displayTarget.coerceAtLeast(0)
    if (budgetClass != null || shownTarget != decomposed) {
        val shown = stringResource(
            R.string.home_calorie_of_goal,
            LocaleFormat.integer(EnergyFormat.quantity(shownTarget, unit)),
            energyUnitLabel(),
        )
        return if (label != null) "$shown. $label" else shown
    }
    val integratesBurn = activeCalories > 0 && displayMode != HomeCalorieDisplayMode.STATIC
    val base = stringResource(
        R.string.home_calorie_budget_a11y,
        EnergyFormat.quantity(decomposed, unit),
        EnergyFormat.quantity(baseGoal, unit),
        EnergyFormat.quantity(activeCalories, unit),
        energyUnitLabel(),
    )
    if (integratesBurn && activeCalorieSource == ActiveCalorieSource.ESTIMATED) {
        base + ". " + stringResource(R.string.home_calorie_active_estimated_a11y)
    } else {
        base
    }
}

@Composable
private fun budgetClassLabel(cue: ActiveDayClassifier.ActiveDayClassification?): String? {
    if (cue == null) return null
    val res = BudgetClassCopy.labelRes(cue.step, cue.kind)
    val arg = BudgetClassCopy.labelArg(cue.step, cue.kind, cue.dayTypeName)
    return if (arg != null) stringResource(res, arg) else stringResource(res)
}

/** "+X planned" using the same formatted quantity as the eaten number. */
@Composable
private fun plannedCaptionText(planned: Int): String? {
    if (planned <= 0) return null
    val unit = LocalEnergyUnit.current
    return stringResource(
        R.string.home_planned_caption,
        LocaleFormat.integer(EnergyFormat.quantity(planned, unit)),
    )
}

@Composable
private fun PlannedCaptionText(
    text: String,
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
    maxTextWidth: Dp,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.Medium,
    animate: Boolean = false,
) {
    val autoSize = TextAutoSize.StepBased(
        minFontSize = 8.sp,
        maxFontSize = fontSize,
        stepSize = 0.5.sp,
    )
    if (animate) {
        HeroFigureText(
            text = text,
            animate = true,
            modifier = modifier.widthIn(max = maxTextWidth),
            fontSize = fontSize,
            fontWeight = fontWeight,
            color = color,
            maxLines = 1,
            autoSize = autoSize,
        )
    } else {
        Text(
            text = text,
            modifier = modifier.widthIn(max = maxTextWidth),
            fontSize = fontSize,
            fontWeight = fontWeight,
            color = color,
            maxLines = 1,
            autoSize = autoSize,
        )
    }
}

/**
 * Caption and ring speech compare live burn to the projection the arc draws,
 * not to a day-type full-day typical the ring has not stepped toward.
 */
private fun shadeSpokenAsProjection(
    burn: ActiveBurnShade,
    cue: ActiveDayClassifier.ActiveDayClassification?,
): ActiveBurnShade {
    if (cue == null || burn.projectedActive <= 0) return burn
    return burn.copy(
        typical = burn.projectedActive,
        typicalIsDayType = false,
        typicalDayTypeName = null,
    )
}

@Composable
private fun burnShadeA11y(burn: ActiveBurnShade): String {
    val unit = LocalEnergyUnit.current
    val liveQ = EnergyFormat.quantity(burn.live, unit)
    val typicalQ = EnergyFormat.quantity(burn.typical, unit)
    val overQ = EnergyFormat.quantity(burn.live - burn.typical, unit)
    val over = HomeCalorieDisplay.isActiveBurnOverTypical(burn.live, burn.typical)
    val dayType = burn.typicalDayTypeName.takeIf { burn.typicalIsDayType && !it.isNullOrBlank() }
    return if (over) {
        stringResource(R.string.home_active_burn_over_a11y, liveQ, overQ)
    } else if (dayType != null) {
        stringResource(R.string.home_active_burn_progress_day_type_a11y, liveQ, typicalQ, dayType)
    } else {
        stringResource(R.string.home_active_burn_progress_a11y, liveQ, typicalQ)
    }
}

@Composable
private fun calorieArcContextDescription(input: CalorieHeroInput, d: CalorieHeroDerived): String? {
    if (d.planned <= 0 && !d.shadesActive) return null
    val parts = ArrayList<String>(2)
    plannedCaptionText(d.planned)?.let { parts += it }
    if (d.shadesActive) {
        input.burnShade?.let {
            parts += burnShadeA11y(shadeSpokenAsProjection(it, input.budgetClass))
        }
    }
    return parts.joinToString(". ").ifEmpty { null }
}

/**
 * Burn caption: live against the projection when classifying, else the shade or the bare count.
 *
 * @param pill the default arc's legend (mockup `.a-act`): a full-radius pill of
 *   `energy-active` at 12 %, 44 high, flame 18 and `label` text.
 */
@Composable
private fun CalorieBurnCaption(
    input: CalorieHeroInput,
    shadesActive: Boolean,
    modifier: Modifier = Modifier,
    maxWidth: Dp = Dp.Unspecified,
    animateNumbers: Boolean = false,
    pill: Boolean = false,
) {
    val bounded = if (maxWidth == Dp.Unspecified) modifier else modifier.widthIn(max = maxWidth)
    val openLabel = stringResource(R.string.cd_open_manual_active)
    val chrome = if (pill) {
        bounded
            .heightIn(min = BurnPillMinHeight)
            .clip(CapsuleShape)
            .background(AvenTheme.colors.energyActive.copy(alpha = 0.12f))
    } else {
        bounded
    }
    val clickable = input.onActiveCaloriesClick?.let { open ->
        chrome.clickable(onClickLabel = openLabel, role = Role.Button, onClick = open)
    } ?: chrome
    val capped = if (pill) clickable.padding(horizontal = AvenSpace.s8) else clickable
    with(input) {
        val shade = burnShade
        val cue = budgetClass
        if (shade != null && cue != null && shade.projectedActive > 0) {
            BurnShadeCaption(
                burn = shadeSpokenAsProjection(shade, cue),
                modifier = capped,
                center = maxWidth != Dp.Unspecified,
                animateNumbers = animateNumbers,
                pill = pill,
            )
        } else if (shadesActive && shade != null) {
            BurnShadeCaption(
                burn = shade,
                modifier = capped,
                center = maxWidth != Dp.Unspecified,
                animateNumbers = animateNumbers,
                pill = pill,
            )
        } else if (showActiveCalories && liveActiveBurn > 0) {
            BurnCaption(
                active = liveActiveBurn,
                modifier = capped,
                animateNumbers = animateNumbers,
                pill = pill,
            )
        }
    }
}

/**
 * Bowl interior at the burn-caption line. The centered arcs have no parent
 * width, so a long locale paints past the stroke unless the row is capped
 * here. 200dp sits inside the 260dp arc's chord; 156dp inside the 200dp arc.
 */
private val DefaultArcBurnCaptionBudget = 200.dp

/** Height of the default arc's active-burn pill (mockup `.a-act`, 44). */
private val BurnPillMinHeight = 44.dp
private val CompactArcBurnCaptionBudget = 156.dp

/**
 * Default centered arc (mockup `home()`): a row above the arc with the day-type
 * chip on the left and « N left » on the right, then the 260dp arc with the
 * eaten number 52 below its top and « of N kcal ⓘ » under it near the arc
 * base, then the `1fr · auto · 1fr` legend: the active-burn pill on the kcal
 * axis, « +X planned » in the right column.
 */
@Composable
private fun DefaultCalorieHero(input: CalorieHeroInput, modifier: Modifier = Modifier) {
    with(input) {
        val unit = LocalEnergyUnit.current
        val d = calorieHeroDerived(input)

        val budgetDescription = calorieBudgetDescription(input)
        val plannedCaption = plannedCaptionText(d.planned)
        val ringA11y = calorieArcContextDescription(input, d)
        val unitLabel = energyUnitLabel()
        var showBudgetSheet by remember { mutableStateOf(false) }
        // Ring color roles: see [HeroColors]. The eaten `kcal` fill is ramped
        // 20% toward white along the stroke; planned keeps the `kcal` hue
        // (ghost + 0.50 fill-end→planned-end), never its own.
        val hc = heroColors()
        val muted = hc.muted
        val showDayTypeChip = dayTypeLabel != null && onDayTypeClick != null
        val showUntrackedChip = onUntrackedClick != null
        val eatenA11y = stringResource(R.string.home_calories_eaten_a11y, energyText(current))
        val goalText = stringResource(
            R.string.home_calorie_of_goal,
            LocaleFormat.integer(EnergyFormat.quantity(d.target, unit)),
            unitLabel,
        )

        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Chip(s) on the left, « N left » on the right, tops aligned.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (dayTypeLabel != null && onDayTypeClick != null) {
                        DayTypeChip(
                            label = dayTypeLabel,
                            color = dayTypeColor,
                            onClick = onDayTypeClick,
                            height = DefaultHeroChipHeight,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    if (onUntrackedClick != null) {
                        UntrackedChip(
                            untracked = untracked,
                            onClick = onUntrackedClick,
                            height = DefaultHeroChipHeight,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
                if (showDayTypeChip || showUntrackedChip) Spacer(Modifier.width(12.dp))
                RemainingLabel(
                    d = d,
                    animate = !freezeProgress,
                    // Level with the 32dp chip's label when a chip is there.
                    modifier = if (showDayTypeChip || showUntrackedChip) {
                        Modifier.heightIn(min = DefaultHeroChipHeight)
                    } else {
                        Modifier
                    },
                )
            }

            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .width(DefaultArcWidth),
                contentAlignment = Alignment.TopCenter,
            ) {
                CalorieArcCanvas(
                    modifier = Modifier
                        .width(DefaultArcWidth)
                        .aspectRatio(2f),
                    stroke = AvenSize.gaugeStroke,
                    fillRatio = d.fillRatio,
                    plannedFillRatio = d.plannedFillRatio,
                    freezeProgress = freezeProgress,
                    trackColor = hc.track,
                    progressColor = hc.progress,
                    progressEndColor = hc.progressEnd,
                    plannedColor = hc.planned,
                    bonusColor = hc.bonus,
                    typicalColor = hc.typical,
                    liveBurnColor = hc.ringLive,
                    successColor = hc.success,
                    overColor = hc.over,
                    shadesActive = d.shadesActive,
                    shade = burnShade,
                    baseGoal = baseGoal,
                    effectiveGoal = d.effectiveGoal,
                    displayMode = displayMode,
                    semanticsDescription = ringA11y,
                    overFraction = d.overFraction,
                )
                // Bowl stack (mockup `.ctr`, top 52): the eaten number, then the
                // goal line whose 40dp ⓘ target brings it down to the arc base.
                Column(
                    modifier = Modifier.padding(top = 52.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    HeroFigureText(
                        text = LocaleFormat.integer(EnergyFormat.quantity(current, unit)),
                        animate = !freezeProgress,
                        modifier = Modifier.widthIn(max = 160.dp),
                        contentDescription = eatenA11y,
                        style = AvenType.numHero,
                        // Over the goal the number turns neutral; the hatch and
                        // the « over » label carry the state.
                        color = if (d.over > 0) AvenTheme.colors.onSurface else hc.progress,
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(minFontSize = 30.sp, maxFontSize = AvenType.numHero.fontSize, stepSize = 1.sp),
                    )
                    if (budgetDescription != null) {
                        BudgetGoalLine(
                            goalText = goalText,
                            color = muted,
                            tint = muted,
                            onOpen = { if (!preview) showBudgetSheet = true },
                            description = budgetDescription,
                            maxTextWidth = 180.dp,
                            animateNumbers = !freezeProgress,
                            classLabel = budgetClassLabel(budgetClass),
                            large = true,
                        )
                    } else {
                        Box(
                            modifier = Modifier.heightIn(min = DefaultGoalLineHeight),
                            contentAlignment = Alignment.Center,
                        ) {
                            HeroFigureText(
                                text = goalText,
                                animate = !freezeProgress,
                                modifier = Modifier.widthIn(max = 200.dp),
                                style = AvenType.body,
                                color = muted,
                                maxLines = 1,
                                autoSize = TextAutoSize.StepBased(
                                    minFontSize = 8.sp,
                                    maxFontSize = AvenType.body.fontSize,
                                    stepSize = 0.5.sp,
                                ),
                            )
                        }
                    }
                }
            }

            // Legend (mockup `.a-legend3`, 1fr · auto · 1fr): the active pill on
            // the kcal axis, « +X planned » at the start of the right column.
            val burnCaptionVisible = d.shadesActive || (showActiveCalories && liveActiveBurn > 0)
            if (burnCaptionVisible || plannedCaption != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, start = 16.dp, end = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(Modifier.weight(1f))
                    if (burnCaptionVisible) {
                        CalorieBurnCaption(
                            input = input,
                            shadesActive = d.shadesActive,
                            maxWidth = DefaultArcBurnCaptionBudget,
                            animateNumbers = !freezeProgress,
                            pill = true,
                        )
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        plannedCaption?.let { caption ->
                            PlannedCaptionText(
                                text = caption,
                                color = muted,
                                fontSize = AvenType.caption.fontSize,
                                maxTextWidth = 120.dp,
                                animate = !freezeProgress,
                            )
                        }
                    }
                }
            }
        }
        if (showBudgetSheet) {
            BudgetExplanationDialog(
                goal = baseGoal,
                active = activeCalories,
                typical = burnShade?.typical,
                typicalIsDayType = burnShade?.typicalIsDayType == true,
                typicalDayTypeName = burnShade?.typicalDayTypeName,
                blendedTypical = burnShade?.blendedTypical,
                source = activeCalorieSource,
                burnedToday = restingBurn?.let { it + liveActiveBurn },
                onDismiss = { showBudgetSheet = false },
                recalcDetailsAvailable = recalcDetailsAvailable && onShowRecalcDetails != null,
                onShowRecalcDetails = onShowRecalcDetails,
                goalDerivation = goalDerivation,
                budgetClass = budgetClass,
                planned = planned,
            )
        }
    }
}

/** Width of the default arc (mockup `size: 260`). */
private val DefaultArcWidth = 260.dp

/** Day-type chip of the default hero (mockup `.a-chip`, 32). */
private val DefaultHeroChipHeight = 32.dp

/** Goal line under the number: the 40dp ⓘ target (mockup `.a-hit` 40). */
private val DefaultGoalLineHeight = 40.dp

/**
 * « 766 left » (mockup: `label` in `on-surface-variant`, the number in
 * `on-surface`), or the error icon and « 120 over » in `error` past the
 * target. The number sits where the string puts its placeholder, so locales
 * that lead with the word keep their order.
 */
@Composable
private fun RemainingLabel(
    d: CalorieHeroDerived,
    animate: Boolean,
    modifier: Modifier = Modifier,
) {
    val unit = LocalEnergyUnit.current
    val over = d.over > 0
    val number = LocaleFormat.integer(EnergyFormat.quantity(if (over) d.over else d.remaining, unit))
    val template = stringResource(
        if (over) R.string.home_calories_over else R.string.home_calories_left,
        RemainingNumberSlot,
    )
    val prefix = template.substringBefore(RemainingNumberSlot)
    val suffix = template.substringAfter(RemainingNumberSlot, missingDelimiterValue = "")
    val colors = AvenTheme.colors
    val wordColor = if (over) colors.error else colors.onSurfaceVariant
    val numberColor = if (over) colors.error else colors.onSurface
    val spoken = template.replace(RemainingNumberSlot, number)
    Row(
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (over) {
            OverGoalIcon(18.dp)
            Spacer(Modifier.width(4.dp))
        }
        if (prefix.isNotEmpty()) {
            Text(prefix, style = AvenType.label, color = wordColor, maxLines = 1)
        }
        HeroFigureText(
            text = number,
            animate = animate,
            style = AvenType.label,
            color = numberColor,
            maxLines = 1,
        )
        if (suffix.isNotEmpty()) {
            Text(suffix, style = AvenType.label, color = wordColor, maxLines = 1)
        }
    }
}

/** Placeholder the remaining string is formatted with, then split on. */
private const val RemainingNumberSlot = "\uE000"

/** Side-gauge hero: half-arc bowl on the left, numbers and captions on the right. */
@Composable
private fun SideGaugeCalorieHero(input: CalorieHeroInput, modifier: Modifier = Modifier) {
    with(input) {
        val unit = LocalEnergyUnit.current
        val d = calorieHeroDerived(input)

        val budgetDescription = calorieBudgetDescription(input)
        val plannedCaption = plannedCaptionText(d.planned)
        val ringA11y = calorieArcContextDescription(input, d)
        val unitLabel = energyUnitLabel()
        val eatenA11y = stringResource(R.string.home_calories_eaten_a11y, energyText(current))
        var showBudgetSheet by remember { mutableStateOf(false) }
        val hc = heroColors()
        val muted = hc.muted

        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .aspectRatio(2f),
            ) {
                CalorieArcCanvas(
                    modifier = Modifier.matchParentSize(),
                    stroke = 10.dp,
                    fillRatio = d.fillRatio,
                    plannedFillRatio = d.plannedFillRatio,
                    freezeProgress = freezeProgress,
                    trackColor = hc.track,
                    progressColor = hc.progress,
                    progressEndColor = hc.progressEnd,
                    plannedColor = hc.planned,
                    bonusColor = hc.bonus,
                    typicalColor = hc.typical,
                    liveBurnColor = hc.ringLive,
                    successColor = hc.success,
                    overColor = hc.over,
                    shadesActive = d.shadesActive,
                    shade = burnShade,
                    baseGoal = baseGoal,
                    effectiveGoal = d.effectiveGoal,
                    displayMode = displayMode,
                    semanticsDescription = ringA11y,
                    overFraction = d.overFraction,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                HeroFigureText(
                    text = LocaleFormat.integer(EnergyFormat.quantity(current, unit)),
                    animate = !freezeProgress,
                    modifier = Modifier.widthIn(max = 140.dp),
                    contentDescription = eatenA11y,
                    style = AvenType.numLg,
                    color = hc.progress,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = 20.sp,
                        maxFontSize = AvenType.numLg.fontSize,
                        stepSize = 1.sp,
                    ),
                )
                // Goal directly under the number, as in the centered hero.
                if (displayMode == HomeCalorieDisplayMode.ADD_ACTIVE) {
                    BudgetGoalLine(
                        goalText = stringResource(
                            R.string.home_calorie_of_goal,
                            LocaleFormat.integer(EnergyFormat.quantity(d.target, unit)),
                            unitLabel,
                        ),
                        color = muted,
                        tint = muted,
                        onOpen = { if (!preview) showBudgetSheet = true },
                        description = budgetDescription,
                        maxTextWidth = 180.dp,
                        animateNumbers = !freezeProgress,
                        classLabel = budgetClassLabel(budgetClass),
                    )
                } else {
                    HeroFigureText(
                        text = stringResource(
                            R.string.home_calorie_of_goal,
                            LocaleFormat.integer(EnergyFormat.quantity(d.target, unit)),
                            unitLabel,
                        ),
                        animate = !freezeProgress,
                        modifier = Modifier.widthIn(max = 180.dp),
                        fontSize = AvenType.caption.fontSize,
                        color = muted,
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 8.sp,
                            maxFontSize = AvenType.caption.fontSize,
                            stepSize = 0.5.sp,
                        ),
                    )
                }
                // FlowRow: the capture row keeps its chips beside the caption at 1x
                // and wraps them under it at 1.3x instead of squeezing the caption.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    // The flame now means active burn only (C8): the remaining
                    // caption carries no icon, the over state an error mark.
                    if (d.over > 0) OverGoalIcon(16.dp)
                    HeroFigureText(
                        text = remainingCaptionText(d),
                        animate = !freezeProgress,
                        modifier = Modifier.widthIn(max = 130.dp),
                        fontSize = AvenType.body.fontSize,
                        fontWeight = FontWeight.SemiBold,
                        color = if (d.over > 0) hc.over else hc.progress,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 9.sp,
                            maxFontSize = AvenType.body.fontSize,
                            stepSize = 0.5.sp,
                        ),
                    )
                    plannedCaption?.let { caption ->
                        PlannedCaptionText(
                            text = caption,
                            color = muted,
                            fontSize = AvenType.caption.fontSize,
                            maxTextWidth = 130.dp,
                            animate = !freezeProgress,
                        )
                    }
                    if (dayTypeLabel != null && onDayTypeClick != null) {
                        DayTypeChip(label = dayTypeLabel, color = dayTypeColor, onClick = onDayTypeClick)
                    }
                    if (onUntrackedClick != null) {
                        UntrackedChip(untracked = untracked, onClick = onUntrackedClick)
                    }
                }
                CalorieBurnCaption(
                    input = input,
                    shadesActive = d.shadesActive,
                    animateNumbers = !freezeProgress,
                )
            }
        }
        if (showBudgetSheet) {
            BudgetExplanationDialog(
                goal = baseGoal,
                active = activeCalories,
                typical = burnShade?.typical,
                typicalIsDayType = burnShade?.typicalIsDayType == true,
                typicalDayTypeName = burnShade?.typicalDayTypeName,
                blendedTypical = burnShade?.blendedTypical,
                source = activeCalorieSource,
                burnedToday = restingBurn?.let { it + liveActiveBurn },
                onDismiss = { showBudgetSheet = false },
                recalcDetailsAvailable = recalcDetailsAvailable && onShowRecalcDetails != null,
                onShowRecalcDetails = onShowRecalcDetails,
                goalDerivation = goalDerivation,
                budgetClass = budgetClass,
                planned = planned,
            )
        }
    }
}

/** Shrunken centered arc: the tall hero's composition at 200dp with a 12dp stroke. */
@Composable
private fun CompactArcCalorieHero(input: CalorieHeroInput, modifier: Modifier = Modifier) {
    with(input) {
        val unit = LocalEnergyUnit.current
        val d = calorieHeroDerived(input)

        val budgetDescription = calorieBudgetDescription(input)
        val plannedCaption = plannedCaptionText(d.planned)
        val ringA11y = calorieArcContextDescription(input, d)
        val unitLabel = energyUnitLabel()
        val eatenA11y = stringResource(R.string.home_calories_eaten_a11y, energyText(current))
        var showBudgetSheet by remember { mutableStateOf(false) }
        val hc = heroColors()
        val muted = hc.muted

        BoxWithConstraints(
            modifier = modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 12.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            // 200dp arc (r=100): the caption line's bottom leaves a narrower
            // wedge than the 260dp hero, so the corner caps scale with it.
            val sideMargin = ((maxWidth - 200.dp) / 2).coerceIn(0.dp, 200.dp)
            val cornerWidth = sideMargin + 40.dp
            val showDayTypeChip = dayTypeLabel != null && onDayTypeClick != null
            val showUntrackedChip = onUntrackedClick != null
            val showsChips = showDayTypeChip || showUntrackedChip
            // Exactly one chip: hang its 48dp touch target into the empty wedge
            // (topBand) without growing the arc box; two stack at natural height.
            val singleChip = showDayTypeChip != showUntrackedChip

            CalorieArcCanvas(
                modifier = Modifier
                    .width(200.dp)
                    .aspectRatio(2f),
                stroke = AvenSize.gaugeStrokeCompact,
                fillRatio = d.fillRatio,
                plannedFillRatio = d.plannedFillRatio,
                freezeProgress = freezeProgress,
                trackColor = hc.track,
                progressColor = hc.progress,
                progressEndColor = hc.progressEnd,
                plannedColor = hc.planned,
                bonusColor = hc.bonus,
                typicalColor = hc.typical,
                liveBurnColor = hc.ringLive,
                successColor = hc.success,
                overColor = hc.over,
                shadesActive = d.shadesActive,
                shade = burnShade,
                baseGoal = baseGoal,
                effectiveGoal = d.effectiveGoal,
                displayMode = displayMode,
                semanticsDescription = ringA11y,
                overFraction = d.overFraction,
            )

            if (showsChips) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 16.dp)
                        .widthIn(max = (cornerWidth - 16.dp).coerceAtLeast(40.dp))
                        .then(if (singleChip) Modifier.topBand(24.dp) else Modifier),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (dayTypeLabel != null && onDayTypeClick != null) {
                        DayTypeChip(
                            label = dayTypeLabel,
                            color = dayTypeColor,
                            onClick = onDayTypeClick,
                            modifier = if (showUntrackedChip) Modifier
                            else Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                    if (onUntrackedClick != null) {
                        UntrackedChip(
                            untracked = untracked,
                            onClick = onUntrackedClick,
                            modifier = if (showDayTypeChip) Modifier
                            else Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                HeroFigureText(
                    text = LocaleFormat.integer(EnergyFormat.quantity(current, unit)),
                    animate = !freezeProgress,
                    modifier = Modifier.widthIn(max = 120.dp),
                    contentDescription = eatenA11y,
                    style = AvenType.numLg,
                    color = hc.progress,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = 20.sp,
                        maxFontSize = AvenType.numLg.fontSize,
                        stepSize = 1.sp,
                    ),
                )
                Box(
                    modifier = Modifier.heightIn(min = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (budgetDescription != null) {
                        BudgetGoalLine(
                            goalText = stringResource(
                                R.string.home_calorie_of_goal,
                                LocaleFormat.integer(EnergyFormat.quantity(d.target, unit)),
                                unitLabel,
                            ),
                            color = muted,
                            tint = muted,
                            onOpen = { if (!preview) showBudgetSheet = true },
                            description = budgetDescription,
                            maxTextWidth = 130.dp,
                            animateNumbers = !freezeProgress,
                            classLabel = budgetClassLabel(budgetClass),
                        )
                    } else {
                        HeroFigureText(
                            text = stringResource(
                                R.string.home_calorie_of_goal,
                                LocaleFormat.integer(EnergyFormat.quantity(d.target, unit)),
                                unitLabel,
                            ),
                            animate = !freezeProgress,
                            modifier = Modifier.widthIn(max = 150.dp),
                            fontSize = AvenType.caption.fontSize,
                            fontWeight = FontWeight.Medium,
                            color = muted,
                            maxLines = 1,
                            autoSize = TextAutoSize.StepBased(
                                minFontSize = 8.sp,
                                maxFontSize = AvenType.caption.fontSize,
                                stepSize = 0.5.sp,
                            ),
                        )
                    }
                }
                CalorieBurnCaption(
                    input = input,
                    shadesActive = d.shadesActive,
                    maxWidth = CompactArcBurnCaptionBudget,
                    animateNumbers = !freezeProgress,
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 16.dp)
                    .height(44.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    // The flame now means active burn only (C8).
                    if (d.over > 0) {
                        OverGoalIcon(12.dp, Modifier.padding(top = 2.dp))
                    }
                    HeroFigureText(
                        text = remainingCaptionText(d),
                        animate = !freezeProgress,
                        modifier = Modifier.widthIn(max = (cornerWidth - 15.dp).coerceAtLeast(40.dp)),
                        fontSize = AvenType.caption.fontSize,
                        fontWeight = FontWeight.SemiBold,
                        color = if (d.over > 0) hc.over else hc.progress,
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 8.sp,
                            maxFontSize = AvenType.caption.fontSize,
                            stepSize = 0.5.sp,
                        ),
                    )
                }
                plannedCaption?.let { caption ->
                    PlannedCaptionText(
                        text = caption,
                        color = muted,
                        fontSize = AvenType.caption.fontSize,
                        maxTextWidth = (cornerWidth - 16.dp).coerceAtLeast(40.dp),
                        animate = !freezeProgress,
                    )
                }
            }
        }
        if (showBudgetSheet) {
            BudgetExplanationDialog(
                goal = baseGoal,
                active = activeCalories,
                typical = burnShade?.typical,
                typicalIsDayType = burnShade?.typicalIsDayType == true,
                typicalDayTypeName = burnShade?.typicalDayTypeName,
                blendedTypical = burnShade?.blendedTypical,
                source = activeCalorieSource,
                burnedToday = restingBurn?.let { it + liveActiveBurn },
                onDismiss = { showBudgetSheet = false },
                recalcDetailsAvailable = recalcDetailsAvailable && onShowRecalcDetails != null,
                onShowRecalcDetails = onShowRecalcDetails,
                goalDerivation = goalDerivation,
                budgetClass = budgetClass,
                planned = planned,
            )
        }
    }
}

@Composable
private fun CompactHorizontalCalorieHero(input: CalorieHeroInput, modifier: Modifier = Modifier) {
    with(input) {
        val unit = LocalEnergyUnit.current
        val d = calorieHeroDerived(input)
        val bands = rememberHeroBandAnims(
            heroBandTargets(
                eaten = d.fillRatio,
                planned = d.plannedFillRatio,
                shadesActive = d.shadesActive,
                shade = burnShade,
                baseGoal = baseGoal,
                target = d.target,
                displayMode = displayMode,
            ),
            freezeProgress,
        )
        val eatenAnim = bands.eaten
        val plannedAnim = bands.planned
        val baseAnim = bands.base
        val typicalAnim = bands.typical
        val liveAnim = bands.live
        val baseTarget = bands.targets.base
        val typicalTarget = bands.targets.typical
        val liveTarget = bands.targets.live
        // Same roles as the arcs (see [HeroColors]).
        val hc = heroColors()
        val trackColor = hc.track
        val progressColor = hc.progress
        val progressEndColor = hc.progressEnd
        val activeColor = hc.typical
        val liveColor = hc.liveBurn
        val muted = hc.muted
        val successColor = hc.success
        val overBrush = rememberHatchBrush(hc.over)
        val unitLabel = energyUnitLabel()
        val eatenA11y = stringResource(R.string.home_calories_eaten_a11y, energyText(current))
        val budgetDescription = calorieBudgetDescription(input)
        val plannedCaption = plannedCaptionText(d.planned)
        val ringA11y = calorieArcContextDescription(input, d)
        var showBudgetSheet by remember { mutableStateOf(false) }

        val eatenBrush = remember(progressColor, progressEndColor) {
            Brush.horizontalGradient(listOf(progressColor, progressEndColor))
        }

        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .semantics {
                        // TalkBack tracks the spring. The description stays the
                        // settled day, same as the arcs.
                        val eatenNow = if (freezeProgress) d.fillRatio else eatenAnim.value
                        progressBarRangeInfo = ProgressBarRangeInfo(eatenNow, 0f..1f, 0)
                        ringA11y?.let { contentDescription = it }
                    }
            ) {
                val eatenFrac = if (freezeProgress) d.fillRatio else eatenAnim.value
                val plannedFrac = if (freezeProgress) d.plannedFillRatio else plannedAnim.value
                val baseFrac = if (freezeProgress) baseTarget else baseAnim.value
                val typicalFrac = if (freezeProgress) typicalTarget else typicalAnim.value
                val liveFrac = if (freezeProgress) liveTarget else liveAnim.value
                val radius = size.height / 2f
                drawRoundRect(trackColor, cornerRadius = CornerRadius(radius, radius))
                if (plannedFrac > eatenFrac) {
                    drawRoundRect(
                        hc.planned,
                        size = Size(size.width * plannedFrac, size.height),
                        cornerRadius = CornerRadius(radius, radius),
                    )
                    val fillX = size.width * eatenFrac
                    val plannedX = size.width * plannedFrac
                    val segW = plannedX - fillX
                    if (segW > 0f) {
                        // Square left meets the eaten bar at full height.
                        // Round right is the planned end.
                        drawPath(
                            Path().apply {
                                addRoundRect(
                                    RoundRect(
                                        rect = Rect(fillX, 0f, plannedX, size.height),
                                        topRight = CornerRadius(radius, radius),
                                        bottomRight = CornerRadius(radius, radius),
                                    ),
                                )
                            },
                            progressColor.copy(alpha = PlannedSegmentAlpha),
                        )
                    }
                }
                val eatenRight = size.width * eatenFrac
                val plannedFollows = plannedFrac > eatenFrac && eatenRight > 0f
                if (plannedFollows) {
                    // Square right end meets the planned stretch at full height.
                    // A round tip here leaves corner wedges against that edge.
                    drawPath(
                        Path().apply {
                            addRoundRect(
                                RoundRect(
                                    rect = Rect(0f, 0f, eatenRight, size.height),
                                    topLeft = CornerRadius(radius, radius),
                                    bottomLeft = CornerRadius(radius, radius),
                                ),
                            )
                        },
                        eatenBrush,
                    )
                } else {
                    drawRoundRect(
                        brush = eatenBrush,
                        size = Size(eatenRight, size.height),
                        cornerRadius = CornerRadius(radius, radius),
                    )
                }
                // Shade widths spring to zero instead of popping off. While
                // either band is still visible, keep that stack and skip the
                // flat zone so the shared base boundary glides across the swap.
                val baseX = size.width * baseFrac
                val typicalPx = size.width * typicalFrac
                val livePx = size.width * liveFrac
                var boundaryX: Float? = null
                if (typicalPx > BarBandMinPx || livePx > BarBandMinPx) {
                    val typicalW = typicalPx.coerceAtMost((size.width - baseX).coerceAtLeast(0f))
                    val liveW = livePx
                    val withinTypicalW = liveW.coerceAtMost(typicalW)
                    val overW = (liveW - typicalW).coerceAtLeast(0f)
                        .coerceAtMost((size.width - baseX - typicalW).coerceAtLeast(0f))
                    // Estimated-active zone: fixed dim segment [base → base+typical].
                    // Round at the zone start; when the over-typical stretch
                    // follows, the right edge squares off and tucks up to half
                    // a cap underneath it so the shared boundary is one flush
                    // edge — with no stretch following, the rounded right end
                    // is the zone end.
                    if (typicalW > 0f) {
                        if (overW > 0f) {
                            drawPath(
                                Path().apply {
                                    addRoundRect(
                                        RoundRect(
                                            rect = Rect(
                                                baseX,
                                                0f,
                                                baseX + typicalW + kotlin.math.min(radius, overW),
                                                size.height,
                                            ),
                                            topLeft = CornerRadius(radius, radius),
                                            bottomLeft = CornerRadius(radius, radius),
                                        ),
                                    )
                                },
                                activeColor,
                            )
                        } else {
                            drawRoundRect(
                                activeColor,
                                topLeft = Offset(baseX, 0f),
                                size = Size(typicalW, size.height),
                                cornerRadius = CornerRadius(radius, radius),
                            )
                        }
                    }
                    // Live-active shade grows from the base boundary through the
                    // typical zone, shading over the estimated zone. The right
                    // end is round only when it is the zone end; when the
                    // over-typical stretch follows, it meets that band flush.
                    if (withinTypicalW > 0f) {
                        if (overW > 0f) {
                            drawPath(
                                Path().apply {
                                    addRoundRect(
                                        RoundRect(
                                            rect = Rect(baseX, 0f, baseX + withinTypicalW, size.height),
                                            topLeft = CornerRadius(radius, radius),
                                            bottomLeft = CornerRadius(radius, radius),
                                        ),
                                    )
                                },
                                liveColor,
                            )
                        } else {
                            drawRoundRect(
                                liveColor,
                                topLeft = Offset(baseX, 0f),
                                size = Size(withinTypicalW, size.height),
                                cornerRadius = CornerRadius(radius, radius),
                            )
                        }
                    }
                    // Over-typical stretch turns success color; the bar end is the
                    // expected-day target, so the live tip lands at the bar end.
                    // Square left edge joins the estimated zone flush over its
                    // tucked-under extension; the rounded right end is the zone
                    // end.
                    if (overW > 0f) {
                        drawPath(
                            Path().apply {
                                addRoundRect(
                                    RoundRect(
                                        rect = Rect(baseX + typicalW, 0f, baseX + typicalW + overW, size.height),
                                        topRight = CornerRadius(radius, radius),
                                        bottomRight = CornerRadius(radius, radius),
                                    ),
                                )
                            },
                            successColor,
                        )
                    }
                    boundaryX = baseX
                } else if (baseX > BarBandMinPx) {
                    // Flat activity-earned zone, only once the shade stack has
                    // shrunk away. The same base animatable is the boundary.
                    drawRoundRect(
                        hc.bonus,
                        topLeft = Offset(baseX, 0f),
                        size = Size((size.width - baseX).coerceAtLeast(0f), size.height),
                        cornerRadius = CornerRadius(radius, radius),
                    )
                    boundaryX = baseX
                }
                boundaryX?.let { zoneStart ->
                    // Consumed stretch of the activity zone: the same span the
                    // arc tints, drawn as a full round rect. Both ends are
                    // round — the left keeps the zone-start cap, the right is
                    // the eaten tip's own cap shape — so a partial eat inside
                    // a band ends round, never square.
                    val span = consumedShadeOverlaySpan(
                        zoneStart = zoneStart,
                        eatenEnd = size.width * eatenFrac,
                        arcEnd = size.width,
                    )
                    if (span != null) {
                        drawRoundRect(
                            progressColor.copy(alpha = 0.55f),
                            topLeft = Offset(span.start, 0f),
                            size = Size(span.sweep, size.height),
                            cornerRadius = CornerRadius(radius, radius),
                        )
                    }
                }
                // Past the target the bar is full: its last over/eaten share
                // turns into hatched `error` (R8), square on the left.
                if (d.overFraction > 0f && eatenFrac > 0f) {
                    val overW = size.width * d.overFraction * eatenFrac
                    drawPath(
                        Path().apply {
                            addRoundRect(
                                RoundRect(
                                    rect = Rect(size.width - overW, 0f, size.width, size.height),
                                    topRight = CornerRadius(radius, radius),
                                    bottomRight = CornerRadius(radius, radius),
                                ),
                            )
                        },
                        overBrush,
                    )
                }
            }
            // FlowRow: one line at 1x, wraps instead of squeezing to zero width
            // when localized labels grow at 1.3x on a narrow screen.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                HeroFigureText(
                    text = LocaleFormat.integer(EnergyFormat.quantity(current, unit)),
                    animate = !freezeProgress,
                    modifier = Modifier.widthIn(max = 90.dp),
                    contentDescription = eatenA11y,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = progressColor,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = 14.sp,
                        maxFontSize = 22.sp,
                        stepSize = 1.sp,
                    ),
                )
                // One tap target for the budget sheet: the goal line itself.
                if (budgetDescription != null) {
                    BudgetGoalLine(
                        goalText = stringResource(
                            R.string.home_calorie_of_goal,
                            LocaleFormat.integer(EnergyFormat.quantity(d.target, unit)),
                            unitLabel,
                        ),
                        color = muted,
                        tint = muted,
                        onOpen = { if (!preview) showBudgetSheet = true },
                        description = budgetDescription,
                        maxTextWidth = 140.dp,
                        animateNumbers = !freezeProgress,
                        classLabel = budgetClassLabel(budgetClass),
                    )
                } else {
                    HeroFigureText(
                        text = stringResource(
                            R.string.home_calorie_of_goal,
                            LocaleFormat.integer(EnergyFormat.quantity(d.target, unit)),
                            unitLabel,
                        ),
                        animate = !freezeProgress,
                        modifier = Modifier.widthIn(max = 140.dp),
                        fontSize = AvenType.body.fontSize,
                        color = muted,
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 8.sp,
                            maxFontSize = AvenType.body.fontSize,
                            stepSize = 0.5.sp,
                        ),
                    )
                }
                // The flame now means active burn only (C8).
                if (d.over > 0) OverGoalIcon(16.dp)
                HeroFigureText(
                    text = remainingCaptionText(d),
                    animate = !freezeProgress,
                    modifier = Modifier.widthIn(max = 120.dp),
                    fontSize = AvenType.body.fontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = if (d.over > 0) hc.over else progressColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = 9.sp,
                        maxFontSize = AvenType.body.fontSize,
                        stepSize = 0.5.sp,
                    ),
                )
                // Planned caption parity with the arc heroes: only drawn when planned > 0.
                plannedCaption?.let { caption ->
                    PlannedCaptionText(
                        text = caption,
                        color = muted,
                        fontSize = AvenType.body.fontSize,
                        maxTextWidth = 120.dp,
                        animate = !freezeProgress,
                    )
                }
                // Chips are capped so their labels shrink instead of pushing the
                // row past the width on narrow screens at 1.3x.
                if (dayTypeLabel != null && onDayTypeClick != null) {
                    Box(Modifier.widthIn(max = 110.dp)) {
                        DayTypeChip(label = dayTypeLabel, color = dayTypeColor, onClick = onDayTypeClick)
                    }
                }
                if (onUntrackedClick != null) {
                    Box(Modifier.widthIn(max = 110.dp)) {
                        UntrackedChip(untracked = untracked, onClick = onUntrackedClick)
                    }
                }
            }
            // Burn caption parity with the arc heroes: only drawn when the user
            // asked for the live burn, so it costs nothing otherwise.
            CalorieBurnCaption(
                input = input,
                shadesActive = d.shadesActive,
                animateNumbers = !freezeProgress,
            )
        }
        if (showBudgetSheet) {
            BudgetExplanationDialog(
                goal = baseGoal,
                active = activeCalories,
                typical = burnShade?.typical,
                typicalIsDayType = burnShade?.typicalIsDayType == true,
                typicalDayTypeName = burnShade?.typicalDayTypeName,
                blendedTypical = burnShade?.blendedTypical,
                source = activeCalorieSource,
                burnedToday = restingBurn?.let { it + liveActiveBurn },
                onDismiss = { showBudgetSheet = false },
                recalcDetailsAvailable = recalcDetailsAvailable && onShowRecalcDetails != null,
                onShowRecalcDetails = onShowRecalcDetails,
                goalDerivation = goalDerivation,
                budgetClass = budgetClass,
                planned = planned,
            )
        }
    }
}

/**
 * Reports a fixed [height] band while letting the measured content hang past
 * it: the single-chip wedge keeps a 48dp touch target without growing the
 * arc box.
 */
private fun Modifier.topBand(height: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(
        constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity),
    )
    layout(placeable.width, height.roundToPx()) { placeable.place(0, 0) }
}

/**
 * Day chips of the heroes (mockup `.a-chip.fill`): a full-radius
 * `surface-container-high` pill, `label-sm` in `on-surface`, a leading mark
 * and, for the day type, a trailing `arrow_drop_down`. The default arc passes
 * [height] 32 (the mockup); the compact layouts keep a slimmer pill in their
 * wedges. No minimumInteractiveComponentSize: it would center the pill in a
 * 48dp slot and drop it below the remaining caption; Compose still widens the
 * touch target to 48dp.
 */
@Composable
private fun HeroChip(
    label: String,
    a11y: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = Dp.Unspecified,
    maxWidth: Dp = 140.dp,
    leading: (@Composable () -> Unit)? = null,
    dropDown: Boolean = false,
) {
    val colors = AvenTheme.colors
    val chipInteraction = remember { MutableInteractionSource() }
    val compact = height == Dp.Unspecified
    Surface(
        onClick = onClick,
        shape = CapsuleShape,
        color = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
        interactionSource = chipInteraction,
        modifier = modifier
            .pressScale(chipInteraction)
            .widthIn(max = maxWidth)
            .then(if (compact) Modifier else Modifier.height(height))
            .semantics { contentDescription = a11y },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
            modifier = Modifier.padding(
                start = if (compact) 8.dp else 12.dp,
                end = if (dropDown) {
                    if (compact) 4.dp else 8.dp
                } else {
                    if (compact) 8.dp else 12.dp
                },
                top = if (compact) 3.dp else 0.dp,
                bottom = if (compact) 3.dp else 0.dp,
            ),
        ) {
            leading?.invoke()
            Text(
                label,
                style = AvenType.labelSm,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                // Wedge-capped in the compact arcs: shrink the label instead of
                // ellipsizing it at 1.3x.
                autoSize = TextAutoSize.StepBased(
                    minFontSize = 8.sp,
                    maxFontSize = AvenType.labelSm.fontSize,
                    stepSize = 0.5.sp,
                ),
                modifier = Modifier.weight(1f, fill = false),
            )
            if (dropDown) {
                Icon(
                    AvenIcons.Filled.ArrowDropDown,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(if (compact) 16.dp else 18.dp),
                )
            }
        }
    }
}

/** « Not tracked » / « Mark day » chip; a tracked-off day leads with the `untracked` dash. */
@Composable
private fun UntrackedChip(
    untracked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = Dp.Unspecified,
) {
    val untrackedColor = AvenTheme.colors.untracked
    HeroChip(
        label = stringResource(
            if (untracked) R.string.home_untracked_chip else R.string.home_mark_untracked_chip,
        ),
        a11y = stringResource(
            if (untracked) R.string.home_untracked_chip_a11y else R.string.home_mark_untracked_chip_a11y,
        ),
        onClick = onClick,
        modifier = modifier,
        height = height,
        leading = if (untracked) {
            {
                Box(
                    Modifier
                        .size(width = 10.dp, height = 2.dp)
                        .background(untrackedColor, CapsuleShape),
                )
            }
        } else {
            null
        },
    )
}

/** Today's day type (#60): its color as an 8dp dot, the name, a drop-down arrow. */
@Composable
private fun DayTypeChip(
    label: String,
    color: Color? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = Dp.Unspecified,
) {
    HeroChip(
        label = label,
        a11y = stringResource(R.string.home_day_type_chip_a11y, label),
        onClick = onClick,
        modifier = modifier,
        height = height,
        maxWidth = if (height == Dp.Unspecified) 140.dp else 220.dp,
        leading = color?.let { dot ->
            { Box(Modifier.size(8.dp).background(dot, CapsuleShape)) }
        },
        dropDown = true,
    )
}

@Composable
private fun BurnCaption(
    active: Int,
    modifier: Modifier = Modifier,
    animateNumbers: Boolean = false,
    pill: Boolean = false,
) {
    // Active burn reads `energy-active` (peach) with its flame (C8, R8).
    val burnColor = AvenTheme.colors.energyActive
    val activeQ = EnergyFormat.quantity(active, LocalEnergyUnit.current)
    val a11y = stringResource(R.string.home_active_burn_a11y, activeQ)
    val caption = stringResource(R.string.home_active_burn_caption, activeQ)
    val textStyle = if (pill) AvenType.label else AvenType.caption.copy(fontWeight = FontWeight.SemiBold)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (pill) 4.dp else 5.dp),
        modifier = modifier.semantics { contentDescription = a11y }
    ) {
        Icon(
            AvenIcons.Outlined.LocalFireDepartment,
            contentDescription = null,
            tint = burnColor,
            modifier = Modifier.size(if (pill) 18.dp else 14.dp)
        )
        if (animateNumbers) {
            HeroFigureText(
                text = caption,
                animate = true,
                style = textStyle,
                color = burnColor,
                maxLines = Int.MAX_VALUE,
            )
        } else {
            Text(
                caption,
                style = textStyle,
                color = burnColor,
            )
        }
    }
}

/** Energy-balance caption: live active vs the day's active norm, plus the over-typical state. */
@Composable
private fun BurnShadeCaption(
    burn: ActiveBurnShade,
    modifier: Modifier = Modifier,
    center: Boolean = false,
    animateNumbers: Boolean = false,
    pill: Boolean = false,
) {
    // Active burn reads `energy-active` (peach) with its flame (C8, R8).
    val burnColor = AvenTheme.colors.energyActive
    val success = AvenTheme.colors.success
    val unit = LocalEnergyUnit.current
    val liveQ = EnergyFormat.quantity(burn.live, unit)
    val typicalQ = EnergyFormat.quantity(burn.typical, unit)
    val overQ = EnergyFormat.quantity(burn.live - burn.typical, unit)
    val over = HomeCalorieDisplay.isActiveBurnOverTypical(burn.live, burn.typical)
    val dayType = burn.typicalDayTypeName.takeIf { burn.typicalIsDayType && !it.isNullOrBlank() }
    val a11y = burnShadeA11y(burn)
    val progressText = if (dayType != null) {
        stringResource(R.string.home_active_burn_caption_progress_day_type, liveQ, typicalQ, dayType)
    } else {
        stringResource(R.string.home_active_burn_caption_progress, liveQ, typicalQ)
    }
    val textStyle = if (pill) AvenType.label else AvenType.caption.copy(fontWeight = FontWeight.SemiBold)
    val progressAutoSize = TextAutoSize.StepBased(
        minFontSize = 8.sp,
        maxFontSize = textStyle.fontSize,
        stepSize = 0.5.sp,
    )
    // weight needs a finite max. The arc passes widthIn; the side gauge and
    // the bar are already bounded by their parent. A long day-type name
    // shrinks, then ellipsizes, instead of painting past the arc.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(
            if (pill) 4.dp else 5.dp,
            if (center) Alignment.CenterHorizontally else Alignment.Start,
        ),
        modifier = modifier.semantics { contentDescription = a11y },
    ) {
        Icon(
            AvenIcons.Outlined.LocalFireDepartment,
            contentDescription = null,
            tint = burnColor,
            modifier = Modifier.size(if (pill) 18.dp else 14.dp),
        )
        if (animateNumbers) {
            HeroFigureText(
                text = progressText,
                animate = true,
                modifier = Modifier.weight(1f, fill = false),
                style = textStyle,
                color = burnColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
                autoSize = progressAutoSize,
            )
        } else {
            Text(
                progressText,
                style = textStyle,
                color = burnColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                autoSize = progressAutoSize,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        if (over) {
            val overText = stringResource(R.string.home_active_burn_over, overQ)
            if (animateNumbers) {
                HeroFigureText(
                    text = overText,
                    animate = true,
                    fontSize = AvenType.caption.fontSize,
                    fontWeight = FontWeight.Bold,
                    color = success,
                    maxLines = 1,
                    softWrap = false,
                )
            } else {
                Text(
                    overText,
                    style = AvenType.caption,
                    fontWeight = FontWeight.Bold,
                    color = success,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun BudgetExplanationDialog(
    goal: Int,
    active: Int,
    typical: Int? = null,
    typicalIsDayType: Boolean = false,
    typicalDayTypeName: String? = null,
    blendedTypical: Int? = null,
    source: ActiveCalorieSource?,
    burnedToday: Int? = null,
    onDismiss: () -> Unit,
    recalcDetailsAvailable: Boolean = false,
    onShowRecalcDetails: (() -> Unit)? = null,
    goalDerivation: GoalDerivation? = null,
    planned: Int = 0,
    budgetClass: ActiveDayClassifier.ActiveDayClassification? = null,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val unit = LocalEnergyUnit.current
    val unitLabel = energyUnitLabel()
    ChompassDialog(onDismissRequest = onDismiss) {
        Text(
            stringResource(R.string.home_calorie_budget_sheet_title),
            style = AvenType.titleSheet,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val classLabel = budgetClassLabel(budgetClass)
            if (budgetClass != null && classLabel != null) {
                Text(
                    classLabel,
                    style = AvenType.bodyLg,
                    fontWeight = FontWeight.SemiBold,
                    color = AvenTheme.colors.energyActive,
                )
                Text(
                    stringResource(BudgetClassCopy.sheetRes(budgetClass.step, budgetClass.hourlyReady)),
                    style = AvenType.body,
                    color = muted,
                )
            } else {
                Text(
                    stringResource(
                        R.string.home_calories_goal_plus_active,
                        LocaleFormat.integer(EnergyFormat.quantity(goal, unit)),
                        LocaleFormat.integer(EnergyFormat.quantity(typical ?: active, unit)),
                    ),
                    style = AvenType.bodyLg,
                    fontWeight = FontWeight.SemiBold,
                    color = AvenTheme.colors.energyActive,
                )
            }
            when (source) {
                ActiveCalorieSource.MEASURED -> Text(
                    stringResource(R.string.home_calorie_budget_source_measured),
                    style = AvenType.body,
                    color = muted,
                )
                ActiveCalorieSource.ESTIMATED -> Text(
                    stringResource(R.string.home_calorie_active_estimated_a11y),
                    style = AvenType.body,
                    color = muted,
                )
                ActiveCalorieSource.MANUAL -> Text(
                    stringResource(R.string.home_calorie_budget_source_manual),
                    style = AvenType.body,
                    color = muted,
                )
                ActiveCalorieSource.UNAVAILABLE, null -> {}
            }
            if (typicalIsDayType && typicalDayTypeName != null && typical != null && blendedTypical != null && blendedTypical > 0) {
                Text(
                    stringResource(
                        R.string.home_calorie_budget_day_type_typical,
                        typicalDayTypeName,
                        EnergyFormat.quantity(typical, unit),
                        EnergyFormat.quantity(blendedTypical, unit),
                        unitLabel,
                    ),
                    style = AvenType.body,
                    color = muted,
                )
            }
            if (burnedToday != null) {
                Text(
                    stringResource(R.string.home_budget_burned_today, EnergyFormat.quantity(burnedToday, unit), unitLabel),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 2.dp))
            Text(
                stringResource(R.string.home_budget_legend_title),
                style = AvenType.body,
                fontWeight = FontWeight.SemiBold,
                color = muted,
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
            ) {
                val eaten = MaterialTheme.colorScheme.primary
                val rampEnd = heroGradientEnd(eaten)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Canvas(Modifier.width(18.dp).height(3.dp)) {
                        drawLine(
                            brush = Brush.horizontalGradient(listOf(eaten, rampEnd)),
                            start = Offset(0f, size.height / 2f),
                            end = Offset(size.width, size.height / 2f),
                            strokeWidth = size.height,
                        )
                    }
                    Text(
                        stringResource(R.string.home_budget_legend_eaten),
                        style = AvenType.caption,
                        color = muted,
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 8.sp,
                            maxFontSize = AvenType.caption.fontSize,
                            stepSize = 0.5.sp,
                        ),
                        modifier = Modifier.widthIn(max = 280.dp),
                    )
                }
                if (planned > 0) {
                    LegendSwatch(
                        color = eaten.copy(alpha = PlannedSegmentAlpha),
                        label = stringResource(R.string.diary_planned),
                    )
                }
                // Same roles as the gauge (see [HeroColors]).
                val hc = heroColors()
                LegendSwatch(
                    color = hc.typical.compositeOver(hc.track),
                    label = stringResource(R.string.home_budget_legend_estimated_active),
                )
                LegendSwatch(
                    color = hc.liveBurn,
                    label = stringResource(R.string.home_budget_legend_live_burn),
                )
                LegendSwatch(
                    color = hc.success,
                    label = stringResource(R.string.home_budget_legend_over_typical),
                )
            }
            // Standing goal derivation (checkable chain): where today's target
            // came from — same baseline the recalc sheet shows, but computed
            // from the live profile so it is always current.
            goalDerivation?.let { d ->
                HorizontalDivider(Modifier.padding(vertical = 2.dp))
                Text(
                    stringResource(R.string.recalc_sheet_formula_baseline),
                    style = AvenType.body,
                    color = muted,
                )
                Text(
                    stringResource(
                        R.string.recalc_sheet_bmr_row,
                        LocaleFormat.integer(EnergyFormat.quantity(d.bmrKcal, unit)),
                        unitLabel,
                    ),
                    style = AvenType.body,
                    color = muted,
                )
                Text(
                    stringResource(
                        R.string.recalc_sheet_tdee_row,
                        GoalFormulaReference.formatMultiplier(d.activityMultiplier),
                        LocaleFormat.integer(EnergyFormat.quantity(d.tdeeKcal, unit)),
                        unitLabel,
                    ),
                    style = AvenType.body,
                    color = muted,
                )
                Text(
                    stringResource(
                        R.string.recalc_sheet_pace_row,
                        signedKcal(EnergyFormat.quantity(d.paceKcal, unit)),
                        unitLabel,
                    ),
                    style = AvenType.body,
                    color = muted,
                )
                Text(
                    stringResource(
                        R.string.recalc_sheet_formula_target_row,
                        LocaleFormat.integer(EnergyFormat.quantity(d.formulaTargetKcal, unit)),
                        unitLabel,
                    ),
                    style = AvenType.body,
                    color = muted,
                )
                if (d.formulaClamped) {
                    Text(
                        stringResource(
                            R.string.home_budget_clamped_row,
                            LocaleFormat.integer(EnergyFormat.quantity(d.rawTargetKcal, unit)),
                            LocaleFormat.integer(EnergyFormat.quantity(d.formulaTargetKcal, unit)),
                        ),
                        style = AvenType.body,
                        color = muted,
                    )
                    Text(
                        if (d.rawTargetKcal < d.formulaTargetKcal) {
                            stringResource(R.string.home_budget_clamped_floor_hint)
                        } else {
                            stringResource(
                                R.string.home_budget_clamped_ceiling_hint,
                                LocaleFormat.integer(EnergyFormat.quantity(d.ceilingKcal, unit)),
                            )
                        },
                        style = AvenType.body,
                        color = muted,
                    )
                }
                val bfAge = d.bfAgeDays
                if (bfAge != null && bfAge > NutritionConstants.BODY_FAT_RECENCY_DAYS) {
                    Text(
                        stringResource(R.string.home_budget_bf_stale, bfAge.toInt()),
                        style = AvenType.body,
                        color = muted,
                    )
                }
            }
            // Hero ⓘ → recalc details: one tappable row into the persisted goal-change
            // explanation (AI Recalculate or Adaptive) — closes this dialog first.
            if (recalcDetailsAvailable) {
                HorizontalDivider(Modifier.padding(vertical = 2.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onShowRecalcDetails?.invoke()
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        AvenIcons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.settings_recalc_details),
                        style = AvenType.body,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.weight(1f))
                    Icon(
                        AvenIcons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = muted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        ChompassDialogActions(
            primaryText = stringResource(R.string.action_done),
            onPrimary = onDismiss,
            dismissText = stringResource(R.string.action_cancel),
            onDismiss = onDismiss,
        )
    }
}

// ── Macro card ───────────────────────────────────────────────────────

// MacroCard lives in ui/components/MacroCard.kt; imported above.

@Composable
internal fun ViewMoreButton() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .padding(horizontal = 10.dp)
    ) {
        Text(
            stringResource(R.string.home_view_more),
            style = AvenType.body,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(5.dp))
        Icon(
            AvenIcons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
    }
}

/** Signed kcal for the derivation rows: "+250" / "-250" / "0" (mirrors RecalcResultSheet). */
private fun signedKcal(value: Int): String =
    if (value > 0) "+" + LocaleFormat.integer(value) else LocaleFormat.integer(value)

/**
 * Consumed overlay extent over the activity zone, shared by the arc and the
 * bar: the eaten extent clipped to the zone — [zoneStart, eatenEnd], with the
 * bar passing pixel x values and the arc ring degrees. Both surfaces draw the
 * span with round ends ([StrokeCap.Round] stroke on the arc, full round rect
 * on the bar), so the caps themselves cover the zone-start cap behind the
 * span and, ahead of it, the eaten tip and any band cap it has reached. A
 * partial eat never ends square, and no cap bookkeeping feeds the span.
 * Returns null before the zone is reached.
 */
internal data class ShadeOverlaySpan(val start: Float, val sweep: Float)

internal fun consumedShadeOverlaySpan(
    zoneStart: Float,
    eatenEnd: Float,
    arcEnd: Float,
): ShadeOverlaySpan? {
    if (eatenEnd <= zoneStart) return null
    val sweep = eatenEnd.coerceAtMost(arcEnd) - zoneStart
    if (sweep <= 0f) return null
    return ShadeOverlaySpan(zoneStart, sweep)
}
