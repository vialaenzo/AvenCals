package app.chompass.ui.onboarding

import app.chompass.ui.icons.AvenIcons
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.chompass.AppContainer
import app.chompass.R
import app.chompass.models.CalorieSafety
import app.chompass.models.WeightGoal
import java.time.LocalDate
import java.time.Period
import app.chompass.services.ondevice.OnDeviceCapability
import app.chompass.ui.components.AvenButton
import app.chompass.ui.components.AvenButtonVariant
import app.chompass.ui.components.ChompassConfirmDialog
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme

/** Back arrow of the progress header (prototype: 22 in a 48 target). */
private val BackIconSize = 22.dp

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(container: AppContainer, onComplete: () -> Unit) {
    val vm: OnboardingViewModel = viewModel(factory = OnboardingViewModel.Factory(container))
    val ui by vm.ui.collectAsState()
    val context = LocalContext.current
    val onDeviceAvailable = remember(context) { OnDeviceCapability.isSupported(context) }
    var showAiSkipDialog by remember { mutableStateOf(false) }
    var showMinorDialog by remember { mutableStateOf(false) }

    // No background of its own: the app's ambient background (drawn by the nav
    // host behind every route) shows through, as in the mockup.
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            // Shrink for the keyboard so the API-key field (Provider step) and the
            // footer CTA stay reachable while typing instead of being covered.
            .imePadding()
    ) {
        // Every step but Welcome has the progress header. BUILDING_PLAN keeps it
        // so the plan build has an exit: back returns to Provider and cancels
        // the in-flight AI calc (rerun fresh if the user advances again).
        if (ui.step != OnboardingStep.WELCOME) {
            OnboardingProgressHeader(step = ui.step, onBack = { vm.back() })
        }

        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = AvenSpace.s16)) {
            when (ui.step) {
                OnboardingStep.WELCOME -> WelcomeStep()
                OnboardingStep.GENDER -> GenderStep(selected = ui.gender, onSelect = vm::setGender)
                OnboardingStep.BIRTHDAY -> BirthdayStep(current = ui.birthday, onChange = vm::setBirthday)
                OnboardingStep.HEIGHT_WEIGHT -> HeightWeightStep(
                    cm = ui.heightCm,
                    kg = ui.weightKg,
                    heightMetric = ui.heightMetric,
                    weightMetric = ui.weightMetric,
                    onHeightChange = vm::setHeight,
                    onWeightChange = vm::setWeight,
                    onToggle = vm::setUseMetric
                )
                OnboardingStep.BODY_FAT -> BodyFatStep(
                    bodyFat = ui.bodyFatPercentage,
                    goalBodyFat = ui.goalBodyFatPercentage,
                    onChange = vm::setBodyFat,
                    onGoalChange = vm::setGoalBodyFat
                )
                OnboardingStep.ACTIVITY -> ActivityStep(
                    selected = ui.activity,
                    onSelect = vm::setActivity
                )
                OnboardingStep.GOAL -> {
                    // WHO BMI bands suggest the starting goal; the badge marks it,
                    // selection default stays MAINTAIN (never preselects).
                    val bmi = if (ui.heightCm > 0 && ui.weightKg > 0.0) {
                        ui.weightKg / Math.pow(ui.heightCm / 100.0, 2.0)
                    } else {
                        null
                    }
                    val suggested = bmi?.let {
                        when {
                            it < 18.5 -> WeightGoal.GAIN
                            it < 25.0 -> WeightGoal.MAINTAIN
                            else -> WeightGoal.LOSE
                        }
                    }
                    GoalStep(
                        selected = ui.goal,
                        onSelect = vm::setGoal,
                        suggested = suggested,
                        bmi = bmi,
                    )
                }
                OnboardingStep.DIET_MODE -> DietModeStep(
                    selected = ui.dietMode,
                    ketoCarbMode = ui.ketoCarbMode,
                    ketoCarbManualTarget = ui.ketoCarbManualTarget,
                    onSelect = vm::setDietMode,
                    onKetoCarbModeSelect = vm::setKetoCarbMode,
                    onKetoCarbManualTargetChange = vm::setKetoCarbManualTarget
                )
                OnboardingStep.GOAL_WEIGHT -> GoalWeightStep(
                    current = ui.goalWeightKg,
                    goal = ui.goal,
                    heightMetric = ui.heightMetric,
                    weightMetric = ui.weightMetric,
                    onChange = vm::setGoalWeight,
                    onToggle = vm::setUseMetric
                )
                OnboardingStep.GOAL_SPEED -> {
                    val draft = vm.previewProfile(ui)
                    GoalSpeedStep(
                        weeklyKg = ui.weeklyChangeKg,
                        goal = ui.goal,
                        useMetric = ui.weightMetric,
                        currentKg = ui.weightKg,
                        targetKg = ui.goalWeightKg,
                        onSelect = vm::setWeeklyChange,
                        paceCappedTarget = draft.takeIf { it.rawDailyCalories < it.dailyCalories }?.dailyCalories,
                    )
                }
                OnboardingStep.NOTIFICATIONS -> NotificationsStep(
                    enabled = ui.notificationsEnabled,
                    ongoingSummaryEnabled = ui.ongoingSummaryEnabled,
                    onToggle = vm::setNotificationsEnabled,
                    onOngoingToggle = vm::setOngoingSummaryEnabled
                )
                OnboardingStep.HEALTH_CONNECT -> HealthConnectStep(
                    container = container,
                    enabled = ui.healthConnectEnabled,
                    onToggle = vm::setHealthConnectEnabled
                )
                OnboardingStep.HOME_LOOK -> HomeLookStep(
                    display = ui.homeDisplay,
                    onCalorieMode = vm::setHomeCalorieDisplayMode,
                    onShowActiveCalories = vm::setHomeShowActiveCalories,
                    onShowSteps = vm::setHomeShowSteps,
                    onStepGoal = vm::setHomeStepGoal,
                    onTopNutrients = vm::setHomeTopNutrients,
                    onFoodLogChips = vm::setFoodLogMacroChips,
                    onCalorieLayout = vm::setHomeCalorieHeroLayout,
                    onNutrientCardLayout = vm::setHomeMacroCardLayout,
                    onFoodLogLayout = vm::setHomeFoodLogLayout,
                )
                OnboardingStep.PROVIDER -> ProviderStep(
                    provider = ui.aiProvider,
                    model = ui.aiModel,
                    apiKey = ui.apiKey,
                    apiKeyTesting = ui.apiKeyTesting,
                    apiKeyTestMessage = ui.apiKeyTestMessage,
                    apiKeyTestOk = ui.apiKeyTestOk,
                    onDeviceAvailable = onDeviceAvailable,
                    onProviderChange = vm::setAiProvider,
                    onModelChange = vm::setAiModel,
                    onKeyChange = vm::setApiKey,
                    onTestKey = { vm.testApiKey(advanceOnSuccess = false) },
                )
                OnboardingStep.BUILDING_PLAN -> BuildingPlanStep(vm = vm, onComplete = vm::next)
                OnboardingStep.PLAN_READY -> PlanReadyStep(state = ui, vm = vm)
                OnboardingStep.DISCLAIMERS -> DisclaimersStep()
            }
        }

        // Call to action (prototype `cta()`): the shared primary pill, 52 high,
        // with its glow; Provider adds « Skip for now » as a text button.
        OnboardingFooter {
            when (ui.step) {
                OnboardingStep.WELCOME -> OnboardingPrimaryButton(
                    text = stringResource(R.string.action_get_started),
                    onClick = { vm.next() },
                )
                // Auto-advancing animation; no CTA. Reserve the same footer
                // height so layout doesn't jump when we land on this step.
                OnboardingStep.BUILDING_PLAN -> Spacer(Modifier.height(OnboardingCtaSlot))
                // Final step: completes onboarding after the user has room to
                // read safety + accuracy notices (kept off the crowded plan screen).
                OnboardingStep.DISCLAIMERS -> OnboardingPrimaryButton(
                    text = stringResource(R.string.action_get_started),
                    onClick = { vm.complete(onComplete) },
                )
                OnboardingStep.PROVIDER -> {
                    OnboardingPrimaryButton(
                        text = stringResource(R.string.action_continue),
                        onClick = {
                            if (ui.needsAiSkipConfirm) showAiSkipDialog = true
                            else vm.next()
                        },
                        enabled = ui.canAdvance,
                    )
                    AvenButton(
                        text = stringResource(R.string.onboarding_skip_ai),
                        onClick = { showAiSkipDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        variant = AvenButtonVariant.Text,
                    )
                }
                else -> OnboardingPrimaryButton(
                    text = stringResource(R.string.action_continue),
                    onClick = {
                        app.chompass.ui.components.MagnitudeDrafts.commitAll()
                        val age = Period.between(ui.birthday, LocalDate.now()).years
                        if (ui.step == OnboardingStep.BIRTHDAY && age < CalorieSafety.ADULT_MIN_AGE) {
                            showMinorDialog = true
                        } else vm.next()
                    },
                    enabled = ui.canAdvance,
                )
            }
        }
    }

    if (showMinorDialog) {
        ChompassConfirmDialog(
            title = stringResource(R.string.onboarding_minor_title),
            message = stringResource(R.string.onboarding_minor_message),
            confirmText = stringResource(R.string.onboarding_minor_continue),
            onConfirm = { showMinorDialog = false; vm.next() },
            onDismissRequest = { showMinorDialog = false },
        )
    }
    if (showAiSkipDialog) {
        ChompassConfirmDialog(
            title = stringResource(R.string.onboarding_skip_ai_title),
            message = stringResource(
                if (onDeviceAvailable) R.string.onboarding_skip_ai_body
                else R.string.onboarding_skip_ai_later_body
            ),
            confirmText = stringResource(R.string.onboarding_skip_ai_confirm),
            onConfirm = {
                showAiSkipDialog = false
                vm.skipAiSetup(useOnDevice = onDeviceAvailable)
            },
            onDismissRequest = { showAiSkipDialog = false },
        )
    }
}

/**
 * Progress header (prototype `prog()`): a 48 back target with a 22 arrow, 8
 * apart from a 6 `.a-bar` (`on-surface` 10 %, `primary` fill), 16 from the
 * sides, 8 above and 20 below. The final step (DISCLAIMERS) drops the arrow.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun OnboardingProgressHeader(step: OnboardingStep, onBack: () -> Unit) {
    Column {
        Spacer(Modifier.height(AvenSpace.s8))
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = AvenSize.touch)
                .padding(horizontal = AvenSpace.s16),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8)
        ) {
            if (step != OnboardingStep.DISCLAIMERS) {
                IconButton(onClick = onBack, modifier = Modifier.size(AvenSize.touch)) {
                    Icon(
                        imageVector = AvenIcons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.onboarding_back),
                        tint = AvenTheme.colors.onSurface,
                        modifier = Modifier.size(BackIconSize)
                    )
                }
            }
            val totalSteps = OnboardingStep.entries.size
            val progress = step.ordinal.toFloat() / (totalSteps - 1).toFloat()
            androidx.compose.material3.LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.weight(1f).height(AvenSize.bar),
                color = AvenTheme.colors.primary,
                trackColor = AvenTheme.colors.onSurface.copy(alpha = 0.1f),
                strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
        Spacer(Modifier.height(AvenSpace.s20))
    }
}
