package app.chompass.ui.home

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import app.chompass.models.HomeCalorieDisplayMode
import app.chompass.models.HomeCalorieHeroLayout
import app.chompass.models.HomeMacroCardLayout
import app.chompass.ui.components.MacroCard
import app.chompass.ui.theme.AppColors
import app.chompass.ui.theme.AppThemeColor
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.ChompassTheme

/*
 * Design system v2, step 6 (Home): the five calorie gauge layouts in their
 * three states (under the goal, with planned food and an active burn, over the
 * goal) and the macro line states of the classic tubes (R23). Light and dark,
 * plum accent, like AvenControlsPreview.kt.
 */

@Composable
private fun HomePreviewFrame(content: @Composable () -> Unit) {
    ChompassTheme(themeColor = AppThemeColor.PLUM, useDynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(vertical = AvenSpace.s16),
                verticalArrangement = Arrangement.spacedBy(AvenSpace.s24),
            ) {
                content()
            }
        }
    }
}

/** One gauge layout in its three states. HIDDEN draws nothing, by design. */
@Composable
private fun GaugeStates(layout: HomeCalorieHeroLayout?) {
    HomePreviewFrame {
        // Under the goal.
        CalorieHero(
            current = 1234,
            baseGoal = 2000,
            activeCalories = 0,
            displayMode = HomeCalorieDisplayMode.STATIC,
            displayTarget = 2000,
            dayTypeLabel = "Entraînement",
            onDayTypeClick = {},
            onUntrackedClick = {},
            layout = layout,
            preview = true,
        )
        // Planned food + active burn added to the budget.
        CalorieHero(
            current = 1684,
            baseGoal = 1950,
            planned = 420,
            activeCalories = 320,
            displayMode = HomeCalorieDisplayMode.ADD_ACTIVE,
            displayTarget = 2270,
            showActiveCalories = true,
            liveActiveBurn = 320,
            onUntrackedClick = {},
            layout = layout,
            preview = true,
        )
        // Over the goal: hatched error stretch, "X over" with the error icon.
        CalorieHero(
            current = 2410,
            baseGoal = 2000,
            activeCalories = 0,
            displayMode = HomeCalorieDisplayMode.STATIC,
            displayTarget = 2000,
            onUntrackedClick = {},
            layout = layout,
            preview = true,
        )
    }
}

@Preview(name = "Gauge default light", showBackground = true, widthDp = 360)
@Preview(name = "Gauge default dark", showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun GaugeDefaultPreview() = GaugeStates(null)

@Preview(name = "Gauge side light", showBackground = true, widthDp = 360)
@Preview(name = "Gauge side dark", showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun GaugeSidePreview() = GaugeStates(HomeCalorieHeroLayout.SIDE_GAUGE)

@Preview(name = "Gauge compact arc light", showBackground = true, widthDp = 360)
@Preview(name = "Gauge compact arc dark", showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun GaugeCompactArcPreview() = GaugeStates(HomeCalorieHeroLayout.COMPACT_ARC)

@Preview(name = "Gauge bar light", showBackground = true, widthDp = 360)
@Preview(name = "Gauge bar dark", showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun GaugeBarPreview() = GaugeStates(HomeCalorieHeroLayout.COMPACT_HORIZONTAL)

@Preview(name = "Gauge hidden", showBackground = true, widthDp = 360)
@Composable
private fun GaugeHiddenPreview() = GaugeStates(HomeCalorieHeroLayout.HIDDEN)

/** The macro line states (R23) in one layout, four cards across like Home. */
@Composable
private fun MacroLineStates(layout: HomeMacroCardLayout?) {
    HomePreviewFrame {
        Row(
            modifier = Modifier.padding(horizontal = AvenSpace.s16),
            horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8),
        ) {
            // Left.
            MacroCard(
                label = "Protéines", shortLabel = "P", current = 92.0, goal = 130, unit = "g",
                accentColor = AppColors.Protein, freezeProgress = true, layout = layout,
                modifier = Modifier.weight(1f),
            )
            // Over: hatched end, "11 g over" in error with its icon.
            MacroCard(
                label = "Glucides", shortLabel = "G", current = 259.0, goal = 248, unit = "g",
                accentColor = AppColors.Carbs, freezeProgress = true, layout = layout,
                modifier = Modifier.weight(1f),
            )
            // Floor met (fat is a minimum).
            MacroCard(
                label = "Lipides", shortLabel = "L", current = 82.0, goal = 70, unit = "g",
                accentColor = AppColors.Fat, fatFloor = true, freezeProgress = true, layout = layout,
                modifier = Modifier.weight(1f),
            )
            // Goal reached.
            MacroCard(
                label = "Fibres", shortLabel = "F", current = 30.0, goal = 30, unit = "g",
                accentColor = AppColors.Fiber, freezeProgress = true, layout = layout,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.padding(horizontal = AvenSpace.s16),
            horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8),
        ) {
            // No goal: the value alone.
            MacroCard(
                label = "Sucres", shortLabel = "S", current = 41.0, goal = 0, unit = "g",
                accentColor = AppColors.Sugar, freezeProgress = true, layout = layout,
                modifier = Modifier.weight(1f),
            )
            // Planned food on top of the eaten amount.
            MacroCard(
                label = "Protéines", shortLabel = "P", current = 60.0, goal = 130, unit = "g",
                accentColor = AppColors.Protein, planned = 30.0, freezeProgress = true, layout = layout,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Preview(name = "Macro line tubes light", showBackground = true, widthDp = 360)
@Preview(name = "Macro line tubes dark", showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MacroLineTubesPreview() = MacroLineStates(HomeMacroCardLayout.CLASSIC)

@Preview(name = "Macro band light", showBackground = true, widthDp = 360)
@Preview(name = "Macro band dark", showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MacroBandPreview() = MacroLineStates(null)

@Preview(name = "Macro slim light", showBackground = true, widthDp = 360)
@Composable
private fun MacroSlimPreview() = MacroLineStates(HomeMacroCardLayout.SLIM_LINE)
