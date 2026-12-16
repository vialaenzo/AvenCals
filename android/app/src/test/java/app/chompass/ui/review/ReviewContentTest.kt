package app.chompass.ui.review

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.chompass.ui.theme.AppThemeColor
import app.chompass.models.ReviewActivity
import app.chompass.models.ReviewBody
import app.chompass.models.ReviewFood
import app.chompass.models.ReviewGoals
import app.chompass.models.ReviewRecovery
import app.chompass.models.ReviewWorkouts
import app.chompass.models.WeeklyReview
import app.chompass.ui.theme.ChompassTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class, qualifiers = "fr-w411dp-h2400dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReviewContentTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val review = WeeklyReview(
        monday = "2026-12-14", weekStart = "2026-12-07", weekEnd = "2026-12-13", computedAt = "2026-12-14T09:00:00Z",
        summary = listOf("−0,6 kg depuis lundi dernier, au rythme choisi", "2 120 kcal par jour en moyenne, 4 jours sur 5 dans l'objectif"),
        body = ReviewBody(weightKg = 80.0, weightDate = "2026-12-14", previousWeightKg = 80.6, fourWeeksWeightKg = 82.0, goalWeightKg = 75.0, targetWeeklyKg = -0.5, bodyFatPct = 19.0, fatMassKg = 15.2, previousFatMassKg = 16.1, leanMassKg = 64.8, previousLeanMassKg = 64.5, bmrAppKcal = 1770, bmrScaleKcal = 1720),
        food = ReviewFood(daysLogged = 5, daysUntracked = 1, avgKcal = 2120, avgTargetKcal = 2000, daysInTarget = 4, proteinAvgG = 138, proteinTargetG = 140, proteinPerKg = 1.73, proteinDaysHit = 3, carbsAvgG = 200, carbsTargetG = 220, fatAvgG = 60, fatTargetG = 65, energyBalanceKcal = -1900, theoreticalChangeKg = -0.25),
        activity = ReviewActivity(stepsAvg = 8286, stepsTotal = 58000, previousStepsAvg = 7000, stepGoal = 8000, daysOverStepGoal = 4, activeAvgKcal = 400, previousActiveAvgKcal = 300, workouts = ReviewWorkouts(count = 2, durationMin = 75, distanceM = 10200, activeKcal = 640, avgRunPaceSecPerKm = 362, bestRunPaceSecPerKm = 341, avgHeartRate = 151), openGymCount = 2, openGymKcal = 360),
        recovery = ReviewRecovery(sleepAvgMin = 450, previousSleepAvgMin = 430, bedtimeAvgMin = 1440, wakeAvgMin = 450, restingHrAvg = 56, previousRestingHrAvg = 57),
        goals = ReviewGoals(caloriesBefore = 2100, caloriesAfter = 2000, adjustmentReason = "Le poids baisse au rythme prévu.", proteinG = 140, carbsG = 220, fatG = 65, streakDays = 12),
    )

    @Test
    fun showsTheReviewAndItsHistory() {
        composeRule.setContent {
            ChompassTheme(darkTheme = true, themeColor = AppThemeColor.TEAL) {
                ReviewContent(reviews = listOf(review, review.copy(monday = "2026-12-07", weekStart = "2026-11-30", weekEnd = "2026-12-06")), useMetric = true, onOpenPhotos = {})
            }
        }
        composeRule.onNodeWithText("Corps").assertIsDisplayed()
        composeRule.onNodeWithText("80,0 kg").assertIsDisplayed()
    }

    @Test
    fun emptyStateWithoutReviews() {
        composeRule.setContent {
            ChompassTheme(darkTheme = true, themeColor = AppThemeColor.TEAL) {
                ReviewContent(reviews = emptyList(), useMetric = true, onOpenPhotos = {})
            }
        }
        composeRule.onNodeWithText("Pas encore de bilan").assertIsDisplayed()
    }
}
