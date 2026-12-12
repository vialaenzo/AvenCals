package app.chompass.ui.onboarding

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import app.chompass.ui.theme.AvenRadius
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.tabular
import app.chompass.ui.icons.AvenIcons
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.chompass.R
import app.chompass.models.AIProvider
import app.chompass.models.CalorieSafety
import app.chompass.models.EnergyFormat
import app.chompass.models.UserProfile
import app.chompass.ui.components.ChompassTextField
import app.chompass.ui.components.PlanEditDialog
import app.chompass.ui.components.PlanField
import app.chompass.ui.components.OptionPickerSheet
import app.chompass.ui.components.energyText
import app.chompass.ui.components.energyUnitLabel
import app.chompass.ui.navigation.LocalEnergyUnit
import app.chompass.ui.theme.AppColors
import app.chompass.ui.theme.AppMotion
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenPlanHeroNumber
import app.chompass.ui.theme.CapsuleShape

@Composable
internal fun ProviderStep(
    provider: AIProvider,
    model: String,
    apiKey: String,
    apiKeyTesting: Boolean,
    apiKeyTestMessage: String,
    apiKeyTestOk: Boolean?,
    onDeviceAvailable: Boolean,
    onProviderChange: (AIProvider) -> Unit,
    onModelChange: (String) -> Unit,
    onKeyChange: (String) -> Unit,
    onTestKey: () -> Unit,
) {
    // Sparkles hero, AI Studio recommended card, expandable setup guide (Gemini only),
    // and BYOK card. Key is optional — empty cloud keys go through the skip dialog.
    var selectorSheet by remember { mutableStateOf<ProviderSelectorSheet?>(null) }
    var howtoExpanded by remember { mutableStateOf(false) }
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    val providerChoices = remember(onDeviceAvailable) {
        AIProvider.values()
            .filter { it != AIProvider.CUSTOM_OPENAI && (it != AIProvider.ON_DEVICE || onDeviceAvailable) }
            .sortedBy { it.group.ordinal }
    }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier
                .size(120.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = AvenIcons.Outlined.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            stringResource(R.string.onboarding_provider_title),
            style = AvenType.titleScreen,
            fontWeight = FontWeight.Bold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.onboarding_provider_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        // Recommended provider card — tap selects Google AI Studio (Gemini).
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier
                .fillMaxWidth()
                .selectable(
                    selected = provider == AIProvider.GEMINI,
                    onClick = { onProviderChange(AIProvider.GEMINI) },
                    role = Role.RadioButton,
                )
        ) {
            Row(
                Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AvenIcons.Filled.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.onboarding_provider_recommended_title),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        stringResource(R.string.onboarding_provider_recommended_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        // Collapsible how-to — only relevant while Gemini / AI Studio is selected.
        if (provider == AIProvider.GEMINI) {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val howtoStateLabel = stringResource(
                        if (howtoExpanded) R.string.cd_expanded else R.string.cd_collapsed,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { howtoExpanded = !howtoExpanded }
                            .semantics(mergeDescendants = true) {
                                stateDescription = howtoStateLabel
                            }
                    ) {
                        Text(
                            stringResource(R.string.onboarding_provider_howto_title),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = AvenIcons.Outlined.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (howtoExpanded) {
                        AiSetupRow(
                            number = "1",
                            text = stringResource(R.string.onboarding_provider_step_1),
                            onClick = { uriHandler.openUri("https://aistudio.google.com/apikey") }
                        )
                        AiSetupRow("2", stringResource(R.string.onboarding_provider_step_2))
                        AiSetupRow("3", stringResource(R.string.onboarding_provider_step_3))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        // BYOK setup: provider, model, and optional API key.
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(vertical = 4.dp)) {
                OnboardingSelectorRow(
                    label = stringResource(R.string.settings_ai_provider),
                    value = stringResource(provider.displayNameRes),
                    onClick = { selectorSheet = ProviderSelectorSheet.PROVIDER }
                )
                HorizontalDivider(Modifier.padding(horizontal = 14.dp))
                OnboardingSelectorRow(
                    label = stringResource(R.string.settings_ai_model),
                    value = model.ifEmpty { stringResource(R.string.settings_ai_model_unset) },
                    onClick = { selectorSheet = ProviderSelectorSheet.MODEL }
                )
                if (provider.requiresApiKey) {
                    HorizontalDivider(Modifier.padding(horizontal = 14.dp))
                    ChompassTextField(
                        value = apiKey,
                        onValueChange = onKeyChange,
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        placeholder = stringResource(provider.apiKeyPlaceholderRes),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .padding(bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TextButton(
                            onClick = onTestKey,
                            enabled = !apiKeyTesting && apiKey.isNotBlank()
                        ) {
                            if (apiKeyTesting) {
                                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                stringResource(
                                    if (apiKeyTesting) R.string.onboarding_key_checking
                                    else R.string.onboarding_api_key_test,
                                ),
                            )
                        }
                        if (apiKeyTestMessage.isNotEmpty()) {
                            Text(
                                apiKeyTestMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = when (apiKeyTestOk) {
                                    true -> AppColors.SuccessLight
                                    false -> MaterialTheme.colorScheme.error
                                    null -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.onboarding_ai_free_tier_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            stringResource(R.string.onboarding_provider_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.onboarding_privacy_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(
                when (provider) {
                    AIProvider.ON_DEVICE -> R.string.onboarding_privacy_note_ondevice
                    AIProvider.OLLAMA -> R.string.onboarding_privacy_note_ollama
                    else -> R.string.onboarding_privacy_note_cloud
                }
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }

    when (selectorSheet) {
        ProviderSelectorSheet.PROVIDER -> OptionPickerSheet(
            title = stringResource(R.string.sheet_ai_provider),
            items = providerChoices,
            label = { stringResource(it.displayNameRes) },
            subtitle = { stringResource(it.subtitleRes) },
            selected = { it == provider },
            onSelect = { onProviderChange(it); selectorSheet = null },
            onDismiss = { selectorSheet = null }
        )
        ProviderSelectorSheet.MODEL -> OptionPickerSheet(
            title = stringResource(R.string.sheet_model),
            items = provider.models,
            label = { it },
            subtitle = { model ->
                when (provider.modelTiers[model]) {
                    "paid" -> stringResource(R.string.ai_model_tier_paid)
                    "varies" -> stringResource(R.string.ai_model_tier_varies)
                    else -> null
                }
            },
            selected = { it == model },
            onSelect = { onModelChange(it); selectorSheet = null },
            onDismiss = { selectorSheet = null },
            footer = if (provider.supportsCustomModelName) stringResource(R.string.sheet_model_footer) else null,
            customPlaceholder = if (provider.supportsCustomModelName) stringResource(R.string.sheet_any_model_id) else null,
            onCustomSubmit = if (provider.supportsCustomModelName) {
                { onModelChange(it); selectorSheet = null }
            } else null
        )
        null -> Unit
    }
}

/** Which onboarding BYOK picker sheet is open. */
private enum class ProviderSelectorSheet { PROVIDER, MODEL }

@Composable
private fun AiSetupRow(number: String, text: String, onClick: (() -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    ) {
        Box(
            Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Text(
                number,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (onClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
        )
    }
}

/**
 * Settings-style tappable selector row used by the BYOK provider/model pickers in
 * onboarding: label on the left, the current value in the accent colour, and a
 * trailing chevron. Tapping opens the shared [OptionPickerSheet] bottom sheet.
 */
@Composable
private fun OnboardingSelectorRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = AvenIcons.Outlined.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * iOS BuildingPlanStepView: animated percentage counter, gradient progress bar,
 * and a five-item checklist that ticks off over ~4 seconds, then auto-advances.
 */
@Composable
internal fun BuildingPlanStep(vm: OnboardingViewModel, onComplete: () -> Unit) {
    val items = listOf(
        stringResource(R.string.onboarding_building_calories) to AvenIcons.Outlined.LocalFireDepartment,
        stringResource(R.string.onboarding_building_carbs) to AvenIcons.Outlined.Restaurant,
        stringResource(R.string.onboarding_building_protein) to AvenIcons.Outlined.FitnessCenter,
        stringResource(R.string.onboarding_building_fats) to AvenIcons.Outlined.Bolt,
        stringResource(R.string.onboarding_building_health_score) to AvenIcons.Filled.Favorite
    )
    var checkedCount by remember { mutableIntStateOf(0) }
    var percent by remember { mutableIntStateOf(0) }
    var aiDone by remember { mutableStateOf(false) }
    var skipped by remember { mutableStateOf(false) }
    val targetProgress = checkedCount / items.size.toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = AppMotion.fillSpring(),
        label = "plan_progress"
    )

    // Compute the plan with AI in parallel with the animation (seeds the Plan Ready targets;
    // leaves them null on failure so the formula values are used).
    LaunchedEffect(Unit) { vm.buildPlanWithAI { aiDone = true } }

    LaunchedEffect(Unit) {
        val percentSteps = listOf(20, 40, 60, 80, 100)
        for (i in 0 until items.size) {
            kotlinx.coroutines.delay(700)
            checkedCount = i + 1
            percent = percentSteps[i]
        }
        kotlinx.coroutines.delay(400)
        // Advance only once the AI plan calc has also finished.
        while (!aiDone) kotlinx.coroutines.delay(100)
        if (!skipped) onComplete()
    }

    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            stringResource(R.string.onboarding_building_percent_format, percent),
            style = AvenType.numHero,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.onboarding_building_setting_up),
            style = AvenType.titleSheet,
            fontWeight = FontWeight.Bold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(10.dp)
                .clip(CapsuleShape)
                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f))
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animatedProgress)
                    .clip(CapsuleShape)
                    .background(
                        MaterialTheme.colorScheme.primary
                    )
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            stringResource(R.string.onboarding_building_finalizing),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(28.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                stringResource(R.string.onboarding_building_recommendation),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            items.forEachIndexed { index, (label, _) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.onboarding_building_bullet),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(label, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.weight(1f))
                    if (index < checkedCount) {
                        Icon(
                            imageVector = AvenIcons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        // Skip: advance now. Safe — buildPlanWithAI leaves plan targets null
        // until it finishes and Plan Ready renders formula values meanwhile;
        // the AI build continues in the background as before.
        TextButton(
            onClick = {
                if (!skipped) {
                    skipped = true
                    onComplete()
                }
            }
        ) {
            Text(stringResource(R.string.onboarding_building_skip))
        }
    }
}

/**
 * iOS planReadyStep: large gradient-filled calorie number with "daily calories"
 * caption, and three macro cards (Protein, Carbs, Fat) below. Each value is tappable —
 * opens an edit dialog whose value lands in customCalories/customProtein/customCarbs/customFat
 * on the profile that ProfileRepository persists at the end of onboarding.
 */
@Composable
internal fun PlanReadyStep(state: OnboardingState, vm: OnboardingViewModel) {
    PlanReadyStep(state = state, profile = vm.previewProfile(state)) { field, value ->
        when (field) {
            PlanField.CALORIES -> vm.setCustomCalories(value)
            PlanField.PROTEIN -> vm.setCustomProtein(value)
            PlanField.CARBS -> vm.setCustomCarbs(value)
            PlanField.FAT -> vm.setCustomFat(value)
        }
    }
}

/** [PlanReadyStep] on a resolved [profile]; [onCustom] sets (or clears, null) a target. */
@Composable
internal fun PlanReadyStep(state: OnboardingState, profile: UserProfile, onCustom: (PlanField, Int?) -> Unit) {
    var editing by remember { mutableStateOf<PlanField?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        StepHeader(
            stringResource(R.string.onboarding_plan_title),
            subtitle = stringResource(R.string.onboarding_plan_subtitle)
        )
        // Adaptive Goals is on by default for new installs — say so up front
        // (Android-only line, in the mockup's muted `body`).
        Text(
            stringResource(R.string.onboarding_plan_adaptive_note),
            style = AvenType.body,
            color = AvenTheme.colors.onSurfaceVariant,
        )
        // Hero (mockup « Votre plan »): kcal in `num-hero` at 56 / 60 in `kcal`,
        // « kcal par jour » in muted `body` 2 below; 28 above, 24 below.
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = 28.dp - AvenSpace.s8, bottom = AvenSpace.s24 - AvenSpace.s8)
                .clip(MaterialTheme.shapes.medium)
                .clickable { editing = PlanField.CALORIES }
                .padding(AvenSpace.s8),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AvenSpace.s2),
        ) {
            Text(
                "${EnergyFormat.quantity(profile.effectiveCalories, LocalEnergyUnit.current)}",
                style = AvenPlanHeroNumber,
                color = AvenTheme.colors.kcal,
            )
            Text(
                stringResource(R.string.onboarding_plan_daily_calories),
                style = AvenType.body,
                color = AvenTheme.colors.onSurfaceVariant,
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8)
        ) {
            MacroCard(
                label = stringResource(R.string.macro_protein),
                value = profile.effectiveProtein,
                color = AvenTheme.colors.macroProtein,
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().clickable { editing = PlanField.PROTEIN }
            )
            MacroCard(
                label = stringResource(R.string.macro_carbs),
                value = profile.effectiveCarbs,
                color = AvenTheme.colors.macroCarbsText,
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().clickable { editing = PlanField.CARBS }
            )
            MacroCard(
                label = stringResource(R.string.macro_fat),
                value = profile.effectiveFat,
                color = AvenTheme.colors.macroFat,
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().clickable { editing = PlanField.FAT }
            )
        }
        editing?.let { field ->
            PlanEditDialog(
                field = field,
                currentValue = when (field) {
                    PlanField.CALORIES -> profile.effectiveCalories
                    PlanField.PROTEIN -> profile.effectiveProtein
                    PlanField.CARBS -> profile.effectiveCarbs
                    PlanField.FAT -> profile.effectiveFat
                },
                onDismiss = { editing = null },
                onSave = { newValue ->
                    onCustom(field, newValue)
                    editing = null
                },
                onReset = if (when (field) {
                        PlanField.CALORIES -> state.customCalories != null
                        PlanField.PROTEIN -> state.customProtein != null
                        PlanField.CARBS -> state.customCarbs != null
                        PlanField.FAT -> state.customFat != null
                    }
                ) {
                    {
                        onCustom(field, null)
                        editing = null
                    }
                } else null
            )
        }
        if (profile.effectiveCalories < CalorieSafety.floorKcal(profile.bmr) ||
            profile.rawDailyCalories < profile.dailyCalories
        ) {
            // A real caution (below the safe floor, or the pace capped), so the
            // banner keeps the warning stripe; the general health and accuracy
            // notice of the mockup's neutral banner is the DISCLAIMERS step.
            val paceCapped = profile.rawDailyCalories < profile.dailyCalories
            OnboardingBanner(
                icon = AvenIcons.Outlined.Bolt,
                warning = true,
                modifier = Modifier.padding(top = AvenSpace.s16),
            ) {
                if (!paceCapped) {
                    BannerText(stringResource(R.string.onboarding_plan_doctor_title), emphasized = true)
                }
                BannerText(
                    if (paceCapped) stringResource(R.string.onboarding_pace_capped, EnergyFormat.quantity(profile.dailyCalories, LocalEnergyUnit.current), energyUnitLabel())
                    else stringResource(R.string.onboarding_plan_doctor_message, energyText(1200))
                )
            }
        }
        Spacer(Modifier.height(AvenSpace.s16))
    }
}

/**
 * Final onboarding step: safety + accuracy notices get their own screen so they
 * are not clipped under the plan targets and footer CTA.
 */
@Composable
internal fun DisclaimersStep() {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        StepHeader(
            stringResource(R.string.onboarding_disclaimers_title),
            subtitle = stringResource(R.string.onboarding_disclaimers_subtitle)
        )
        // Design v3: the mockup's neutral `.a-banner` (« avertissement santé et
        // précision »), one per notice, 12 apart.
        Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s12)) {
            OnboardingBanner(icon = AvenIcons.Filled.Favorite, verticalAlignment = Alignment.Top) {
                BannerText(stringResource(R.string.onboarding_safety_title), emphasized = true)
                BannerText(stringResource(R.string.onboarding_safety_body))
                BannerText(stringResource(R.string.onboarding_safety_low_bf))
                BannerText(stringResource(R.string.onboarding_safety_not_medical))
                BannerText(stringResource(R.string.onboarding_safety_water))
                BannerText(stringResource(R.string.onboarding_safety_settings_hint))
            }
            OnboardingBanner(icon = AvenIcons.Outlined.Lock, verticalAlignment = Alignment.Top) {
                BannerText(stringResource(R.string.onboarding_privacy_title), emphasized = true)
                BannerText(stringResource(R.string.onboarding_privacy_cloud_title), emphasized = true)
                BannerText(stringResource(R.string.onboarding_privacy_cloud_lead))
                listOf(
                    R.string.onboarding_privacy_cloud_food,
                    R.string.onboarding_privacy_cloud_whatif,
                    R.string.onboarding_privacy_cloud_goals
                ).forEach { res -> BannerText(stringResource(res)) }
                BannerText(stringResource(R.string.onboarding_privacy_ondevice_title), emphasized = true)
                BannerText(stringResource(R.string.onboarding_privacy_ondevice_body))
            }
            OnboardingBanner(icon = AvenIcons.Outlined.Info, verticalAlignment = Alignment.Top) {
                BannerText(stringResource(R.string.onboarding_accuracy_title), emphasized = true)
                BannerText(stringResource(R.string.onboarding_accuracy_body))
            }
        }
        Spacer(Modifier.height(AvenSpace.s16))
    }
}

@Composable
private fun MacroCard(
    label: String,
    value: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    // Design v3 (mockup « Votre plan »): flat `surface-container` tile with a
    // hairline, label in the macro's tone, value in `num-lg`, « g / jour » in
    // muted `caption` under it; 14 / 8 padding, 4 between the lines.
    val shape = RoundedCornerShape(AvenRadius.lg)
    Column(
        modifier
            .clip(shape)
            .background(AvenTheme.colors.surfaceContainer)
            .border(AvenSize.hairline, AvenTheme.colors.outlineVariant, shape)
            .padding(vertical = 14.dp, horizontal = AvenSpace.s8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AvenSpace.s4),
    ) {
        Text(
            label,
            style = AvenType.label,
            color = color,
        )
        Text(
            "$value",
            style = AvenType.numLg.tabular(),
            color = AvenTheme.colors.onSurface,
        )
        Text(
            stringResource(R.string.onboarding_plan_grams_per_day),
            style = AvenType.caption,
            color = AvenTheme.colors.onSurfaceVariant,
        )
    }
}
