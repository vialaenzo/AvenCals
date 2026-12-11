package app.chompass.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Design-system step 3: radii, spaces, glass and motion (AvenRadius, AvenSpace,
 * AvenGlass, AvenMotion, generated from docs/design-system/tokens/tokens.json)
 * and the existing theme objects that now read them.
 */
class AvenDimensTest {
    @Test
    fun radiusScale_matchesSection25() {
        assertEquals(
            listOf(4.dp, 8.dp, 12.dp, 16.dp, 20.dp, 28.dp),
            listOf(AvenRadius.xs, AvenRadius.sm, AvenRadius.md, AvenRadius.lg, AvenRadius.xl, AvenRadius.xxl),
        )
    }

    @Test
    fun materialSlots_comeFromTheScale() {
        assertEquals(RoundedCornerShape(4.dp), Shapes.extraSmall)
        assertEquals(RoundedCornerShape(8.dp), Shapes.small)
        assertEquals(RoundedCornerShape(12.dp), Shapes.medium)
        assertEquals(RoundedCornerShape(16.dp), Shapes.large)
        assertEquals(RoundedCornerShape(28.dp), Shapes.extraLarge)
        // Fields at 12 (R2); screen cards at `radius-xl` (20, design v3, 7.10 decided).
        assertEquals(RoundedCornerShape(12.dp), AvenFieldShape)
        assertEquals(20.dp, AvenCardRadius)
    }

    @Test
    fun spaceScale_isTheOnlyOneAndAppSpacingReadsIt() {
        assertEquals(
            listOf(2.dp, 4.dp, 8.dp, 12.dp, 16.dp, 20.dp, 24.dp, 32.dp, 40.dp),
            listOf(
                AvenSpace.s2, AvenSpace.s4, AvenSpace.s8, AvenSpace.s12, AvenSpace.s16,
                AvenSpace.s20, AvenSpace.s24, AvenSpace.s32, AvenSpace.s40,
            ),
        )
        assertEquals(
            listOf(4.dp, 8.dp, 12.dp, 16.dp, 20.dp, 24.dp),
            listOf(AppSpacing.Xs, AppSpacing.Sm, AppSpacing.Md, AppSpacing.Lg, AppSpacing.Xl, AppSpacing.Xxl),
        )
    }

    @Test
    fun glassStrengths_followSection27() {
        assertEquals(listOf(12f, 18f, 24f), GlassStrength.entries.map { it.blurRadiusDp })
        assertEquals(listOf(0.82f, 0.88f, 0.94f), GlassStrength.entries.map { it.sheetAlpha })
        assertEquals(listOf(0.86f, 0.91f, 0.96f), GlassStrength.entries.map { it.dialogAlpha })
        assertEquals(GlassStrength.MEDIUM, GlassStrength.DEFAULT)
        assertEquals(1f, AvenGlass.alphaOff, 0f)
    }

    @Test
    fun motion_followsSection28() {
        assertEquals(100, AppMotion.TweenInstantMs)
        assertEquals(180, AppMotion.TweenFastMs)
        assertEquals(220, AppMotion.TweenDefaultMs)
        assertEquals(260, AppMotion.TweenSheetMs)
        assertEquals(300, AppMotion.TweenNavMs)
        assertEquals(120, AvenMotion.durationBaseReduced)
        assertEquals(0.96f, AppMotion.PressScale, 0f)
        assertEquals(0.85f, AvenMotion.springGaugeDamping, 0f)
        assertEquals(55f, AvenMotion.springGaugeStiffness, 0f)
    }
}
