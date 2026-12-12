package app.chompass.ui.home

import androidx.compose.ui.semantics.heading

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.semantics.Role
import app.chompass.ui.components.AvenSheetBody
import app.chompass.ui.components.AvenField
import app.chompass.ui.components.AvenBadge
import app.chompass.ui.components.AvenBadgeTone
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.CapsuleShape
import app.chompass.ui.icons.AvenIcons
import app.chompass.ui.components.SplitDecimalWheelPicker

import app.chompass.ui.components.NumericWheelPicker
import app.chompass.ui.components.ChompassSheetLazyColumn
import app.chompass.ui.components.ChompassBottomSheet
import app.chompass.ui.components.ChompassDialog
import app.chompass.ui.components.rememberChompassSheetState
import app.chompass.ui.components.FoodReviewPositionalThreshold
import app.chompass.ui.components.FoodReviewVelocityThreshold
import app.chompass.ui.components.MagnitudeDrafts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chompass.R
import app.chompass.models.FoodEntry
import app.chompass.models.FoodSource
import app.chompass.models.offersFavoriteSave
import app.chompass.models.microsCompositionSignature
import app.chompass.models.microsStaleFor
import app.chompass.models.MacroValueFormatter
import app.chompass.models.LocaleFormat
import app.chompass.models.EnergyUnit
import app.chompass.models.EnergyFormat
import app.chompass.models.MealType
import app.chompass.models.CurrentMealCatalog
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.layout.ContentScale
import app.chompass.ui.theme.AvenType
import app.chompass.ui.util.clockTimePattern
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import app.chompass.models.MicronutrientField
import app.chompass.models.ResolvedDayTargets
import app.chompass.models.ServingUnitOption
import app.chompass.models.UserProfile
import app.chompass.models.OptionalNutrientGoals
import app.chompass.services.FoodPhotoSession
import app.chompass.services.ai.FoodAnalysis
import app.chompass.services.ai.PartialFoodAnalysis
import app.chompass.services.ai.applyTo
import app.chompass.services.ai.toMicronutrients
import app.chompass.services.ai.AiError
import app.chompass.services.ai.userMessage
import app.chompass.ui.theme.AppColors
import kotlin.math.roundToInt
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import java.time.Instant
import app.chompass.ui.components.rememberDecodedBitmap
import app.chompass.ui.components.energyText
import app.chompass.ui.components.energyUnitLabel
import app.chompass.ui.navigation.LocalEnergyUnit
import app.chompass.ui.components.macroGramsText
import app.chompass.ui.components.pressScale
import app.chompass.ui.theme.AppMotion
import app.chompass.ui.components.ChompassTextField
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import app.chompass.ui.components.ChompassSheetDefaults

private val EmptyFoodAnalysisPlaceholder = FoodAnalysis(
    name = "",
    calories = 0,
    protein = 0.0,
    carbs = 0.0,
    fat = 0.0,
    servingSizeGrams = null,
)

/**
 * Progressive Log sheet: opens while AI analysis runs (partial fields stream in),
 * then unlocks editing and Log when [analysisReady]. Visually shares primitives
 * with [EditFoodEntrySheet].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodResultSheet(
    analysis: FoodAnalysis? = null,
    imageBytes: ByteArray? = null,
    preferGramsByDefault: Boolean = false,
    profile: UserProfile? = null,
    /** #60: the viewed day's resolved targets for the What-if totals/goals. */
    resolved: ResolvedDayTargets? = null,
    /** #86: user's optional micro goals, shown as "(N%)" on ingredient micros. */
    optionalGoals: OptionalNutrientGoals? = null,
    dayEntries: List<FoodEntry> = emptyList(),
    source: FoodSource = FoodSource.TEXT_INPUT,
    /** True when the user already entered exact grams on tip strip / prior note. */
    portionPreConfirmed: Boolean = false,
    /** True when a weigh-as-you-go draft already has ingredients. */
    progressiveMealActive: Boolean = false,
    /**
     * Meal slot the review starts on. Callers pass [reviewSlotFor] so Saved
     * Meals follow the log-time slot when suggestions are on (Codeberg #102)
     * and keep the stored slot when they are off. Null / blank falls back to
     * the time-of-day guess.
     */
    initialMealType: String? = null,
    mealTimesEnabled: Boolean = true,
    logTimeOverride: LocalTime? = null,
    useSystemDateTimePickers: Boolean = false,
    onLogTimeOverride: (LocalTime?) -> Unit = {},
    mealTypeFromSavedMeal: Boolean = false,
    analysisPhase: EntryAnalysisPhase? = null,
    partial: PartialFoodAnalysis? = null,
    /** False while AI (or unit inference) is in flight — fields and Log stay locked. */
    analysisReady: Boolean = analysis != null,
    imageCount: Int = if (imageBytes != null) 1 else 0,
    onWhatIfSuggestion: (suspend (FoodEntry) -> String)? = null,
    onReanalyzeWithTip: ((note: String?, confirmedPortionGrams: Double?) -> Unit)? = null,
    /** Add another photo for re-analyze; receives current tip note/grams to preserve. */
    onAddPhoto: ((note: String?, confirmedPortionGrams: Double?) -> Unit)? = null,
    onSave: (
        name: String,
        servingGrams: Double?,
        scale: Double,
        mealType: String,
        selectedServingUnit: String?,
        selectedServingQuantity: Double?,
        editedAnalysis: FoodAnalysis,
        logTime: LocalTime,
    ) -> Unit,
    /**
     * Save this review to favorites without a diary row. Only passed for a
     * fresh barcode or photo review — the text action slot would otherwise
     * collide with the progressive "add next" action.
     */
    onSaveFavorite: ((
        name: String,
        servingGrams: Double?,
        scale: Double,
        mealType: String,
        selectedServingUnit: String?,
        selectedServingQuantity: Double?,
        editedAnalysis: FoodAnalysis,
        logTime: LocalTime,
    ) -> Unit)? = null,
    /**
     * Fix the reviewed saved template in the library (Codeberg #142): same
     * 8-arg shape as [onSaveFavorite], but writes through to the stored
     * template instead of creating a diary row. Only passed when the review
     * came from a saved food.
     */
    onSaveToLibrary: ((
        name: String,
        servingGrams: Double?,
        scale: Double,
        mealType: String,
        selectedServingUnit: String?,
        selectedServingQuantity: Double?,
        editedAnalysis: FoodAnalysis,
        logTime: LocalTime,
    ) -> Unit)? = null,
    /** Hide this saved food from Add Food suggestions (reversible in Settings). */
    onHideFromSuggestions: (() -> Unit)? = null,
    /**
     * Commit this review into the progressive meal draft.
     * [resumeCapture] true → reopen camera; false → show the meal sheet.
     */
    onAddToProgressiveMeal: ((
        name: String,
        servingGrams: Double?,
        scale: Double,
        mealType: String,
        selectedServingUnit: String?,
        selectedServingQuantity: Double?,
        editedAnalysis: FoodAnalysis,
        resumeCapture: Boolean,
        logTime: LocalTime,
    ) -> Unit)? = null,
    onDismiss: () -> Unit,
    isSaving: Boolean = false,
    inferringUnits: Boolean = false,
) {
    val placeholderName = stringResource(R.string.entry_analysis_placeholder_name)
    val effectiveAnalysis = analysis
        ?: partial?.toPreviewAnalysis()
        ?: EmptyFoodAnalysisPlaceholder
    val bitmap = rememberDecodedBitmap(imageBytes)
    // Codeberg #14: hoisted so the bottom-edge sheet-drag blocker can read it.
    val listState = rememberLazyListState()
    var name by remember { mutableStateOf(effectiveAnalysis.name) }
    // The entry's recorded serving, if any: null means macros are absolute
    // portion totals and weight edits must not scale them (Codeberg #10
    // follow-up). Serving-less entries that still carry a unit quantity get a
    // derived portion base so amount edits scale (Codeberg #89).
    val recordedServing = ServingUnitOption.recordedPortionGrams(
        recordedServingGrams = effectiveAnalysis.servingSizeGrams,
        selectedUnit = effectiveAnalysis.selectedServingUnit,
        selectedQuantity = effectiveAnalysis.selectedServingQuantity,
        options = effectiveAnalysis.servingUnitOptions,
    )
    val entryBaseServing = recordedServing ?: 100.0
    // var so per-entry serving edits (custom unit name / grams) persist to save.
    var servingUnitOptions by remember(effectiveAnalysis.servingUnitOptions, effectiveAnalysis.servingSizeGrams) {
        mutableStateOf(ServingUnitOption.normalizedOptions(effectiveAnalysis.servingUnitOptions, entryBaseServing))
    }
    val initialServingUnit = if (preferGramsByDefault) {
        ServingUnitOption.grams.unit
    } else {
        effectiveAnalysis.selectedServingUnit
    }
    // Keys intentionally exclude servingUnitOptions (Codeberg #59): the state
    // is mutated per serving edit, and re-deriving the selection here would
    // clobber the id the serving card just committed (e.g. pin an edited
    // grams unit back to "g", keeping the gram-append branch active and
    // accumulating typed prefixes as wheel entries). Entry switches still
    // re-run via effectiveAnalysis; analysis-unit arrival is handled by the
    // guarded LaunchedEffect below.
    var selectedServingUnitId by remember(effectiveAnalysis, preferGramsByDefault) {
        mutableStateOf(ServingUnitOption.initialUnitId(initialServingUnit, servingUnitOptions))
    }
    var servingGrams by remember(effectiveAnalysis) { mutableStateOf(entryBaseServing) }
    var baseServingGrams by remember(effectiveAnalysis) { mutableStateOf(entryBaseServing) }
    // True once the user changed the serving (weight/quantity): on an entry
    // without a recorded serving the corrected weight then records as the new
    // serving without scaling macros (Codeberg #10 follow-up).
    var servingTouched by remember(effectiveAnalysis) { mutableStateOf(false) }
    // Streaming-sync gates: once the user edited a field, a later streamed
    // partial (or the completed analysis landing late) must not clobber it.
    var nameTouched by remember(effectiveAnalysis) { mutableStateOf(false) }
    var caloriesTouched by remember(effectiveAnalysis) { mutableStateOf(false) }
    var proteinTouched by remember(effectiveAnalysis) { mutableStateOf(false) }
    var carbsTouched by remember(effectiveAnalysis) { mutableStateOf(false) }
    var fatTouched by remember(effectiveAnalysis) { mutableStateOf(false) }
    var microsTouched by remember(effectiveAnalysis) { mutableStateOf(false) }
    var editableConstituents by remember(effectiveAnalysis) { mutableStateOf(effectiveAnalysis.constituents) }
    val analysisMicrosSignature = remember(effectiveAnalysis) {
        microsCompositionSignature(effectiveAnalysis.constituents)
    }
    var constituentsExpanded by remember(effectiveAnalysis) {
        mutableStateOf(false)
    }
    var servingQuantityText by remember(effectiveAnalysis, servingUnitOptions, preferGramsByDefault) {
        mutableStateOf(
            ServingUnitOption.initialQuantityText(
                totalGrams = entryBaseServing,
                selectedUnitId = selectedServingUnitId,
                selectedQuantity = effectiveAnalysis.selectedServingQuantity,
                options = servingUnitOptions
            )
        )
    }
    val selectedServingOption = ServingUnitOption.optionMatching(selectedServingUnitId, servingUnitOptions)
    // Quantity changes resolve live: each picker value rewrites the draft and
    // immediately converts it to grams, so the Total row and locked macros
    // track the wheel while scrolling. Typed mode still commits only on Done,
    // so intermediate digits never reach the draft; the MagnitudeDrafts
    // registration and the collapse / unit-switch flushes remain as safety
    // nets for anything that lands unresolved.
    val resolveServingDraft = {
        val option = ServingUnitOption.optionMatching(selectedServingUnitId, servingUnitOptions)
        val currentQuantity = if (option.gramsPerUnit > 0) servingGrams / option.gramsPerUnit else servingGrams
        val parsed = ServingUnitOption.applyDeltaInput(servingQuantityText, currentQuantity)
        if (parsed != null && parsed > 0) {
            servingGrams = parsed * option.gramsPerUnit
            servingTouched = true
            if (servingQuantityText.trim().startsWith("+") || servingQuantityText.trim().startsWith("-")) {
                servingQuantityText = ServingUnitOption.formatQuantity(parsed)
            }
        }
        Unit
    }
    DisposableEffect(effectiveAnalysis) {
        val unregister = MagnitudeDrafts.register(resolveServingDraft)
        onDispose { unregister() }
    }
    var nutritionUnlocked by remember { mutableStateOf(false) }
    val scale = ServingUnitOption.servingScale(
        servingGrams = servingGrams,
        baseServingGrams = baseServingGrams,
        scaleWithAmount = !nutritionUnlocked,
    )
    var mealType by remember {
        mutableStateOf(
            initialMealType?.takeIf { it.isNotBlank() }
                ?: if (mealTimesEnabled) MealType.currentMealId else MealType.OTHER.id,
        )
    }
    var mealTypeTouched by remember { mutableStateOf(mealTypeFromSavedMeal) }
    var showLogTimePicker by remember { mutableStateOf(false) }
    val logTimeContext = LocalContext.current
    val logTimeFormatter = remember(logTimeContext) {
        DateTimeFormatter.ofPattern(clockTimePattern(logTimeContext))
    }
    var logTime by remember {
        mutableStateOf(logTimeOverride ?: LocalTime.now().withSecond(0).withNano(0))
    }
    var logTimeTouched by remember { mutableStateOf(false) }
    LaunchedEffect(logTimeOverride) {
        logTime = reviewLogTimeAfterOverride(logTime, logTimeOverride, logTimeTouched)
    }
    var moreNutritionExpanded by remember { mutableStateOf(false) }
    var macrosExpanded by remember { mutableStateOf(false) }
    var editableCalories by remember(effectiveAnalysis) { mutableStateOf(effectiveAnalysis.calories) }
    var editableProtein by remember(effectiveAnalysis) { mutableStateOf(effectiveAnalysis.protein) }
    var editableCarbs by remember(effectiveAnalysis) { mutableStateOf(effectiveAnalysis.carbs) }
    var editableFat by remember(effectiveAnalysis) { mutableStateOf(effectiveAnalysis.fat) }
    var editableMicros by remember(effectiveAnalysis) { mutableStateOf(effectiveAnalysis.toMicronutrients()) }
    var mealMenuExpanded by remember { mutableStateOf(false) }
    var servingMenuExpanded by remember { mutableStateOf(false) }
    var tipExpanded by remember { mutableStateOf(false) }
    var tipNote by remember(imageBytes) { mutableStateOf("") }
    var tipWeightText by remember(imageBytes) { mutableStateOf("") }
    var wasReady by remember { mutableStateOf(analysisReady) }

    // Sync streamed partials / completed analysis into editable fields.
    // A field the user already edited keeps its value: tokens keep arriving
    // after the sheet unlocks, and a blanket rewrite clobbered manual edits.
    LaunchedEffect(analysis, partial) {
        val sourceAnalysis = analysis ?: partial?.toPreviewAnalysis() ?: return@LaunchedEffect
        if (!nameTouched) name = sourceAnalysis.name
        // Same honest-portion decision as the initial composition above
        // (Codeberg #89): a serving-less entry with a unit selection scales
        // from quantity × grams-per-unit, not from a 100 g fallback
        // (Codeberg #128 — relogged favorites rescaled from 100 g).
        val sourceBase = ServingUnitOption.recordedPortionGrams(
            recordedServingGrams = sourceAnalysis.servingSizeGrams,
            selectedUnit = sourceAnalysis.selectedServingUnit,
            selectedQuantity = sourceAnalysis.selectedServingQuantity,
            options = sourceAnalysis.servingUnitOptions,
        ) ?: 100.0
        if (!servingTouched) {
            servingGrams = sourceBase
            baseServingGrams = sourceBase
        }
        editableConstituents = sourceAnalysis.constituents
        if (!caloriesTouched) editableCalories = sourceAnalysis.calories
        if (!proteinTouched) editableProtein = sourceAnalysis.protein
        if (!carbsTouched) editableCarbs = sourceAnalysis.carbs
        if (!fatTouched) editableFat = sourceAnalysis.fat
        if (!microsTouched) editableMicros = sourceAnalysis.toMicronutrients()
        if (!servingTouched) {
            val options = ServingUnitOption.normalizedOptions(
                sourceAnalysis.servingUnitOptions,
                sourceBase,
            )
            selectedServingUnitId = ServingUnitOption.initialUnitId(
                if (preferGramsByDefault) ServingUnitOption.grams.unit else sourceAnalysis.selectedServingUnit,
                options,
            )
            servingQuantityText = ServingUnitOption.initialQuantityText(
                totalGrams = sourceBase,
                selectedUnitId = selectedServingUnitId,
                selectedQuantity = sourceAnalysis.selectedServingQuantity,
                options = options,
            )
        }
    }
    LaunchedEffect(analysisReady) {
        if (analysisReady && !wasReady) {
            nutritionUnlocked = false
            tipExpanded = false
            macrosExpanded = false
        }
        if (!analysisReady) {
            nutritionUnlocked = false
            mealMenuExpanded = false
            servingMenuExpanded = false
            macrosExpanded = false
        }
        wasReady = analysisReady
    }

    LaunchedEffect(effectiveAnalysis.servingUnitOptions, inferringUnits) {
        if (!inferringUnits && effectiveAnalysis.servingUnitOptions.isNotEmpty()) {
            val options = ServingUnitOption.normalizedOptions(
                effectiveAnalysis.servingUnitOptions,
                entryBaseServing,
            )
            if (selectedServingUnitId !in options.map { it.id }) {
                selectedServingUnitId = ServingUnitOption.initialUnitId(effectiveAnalysis.selectedServingUnit, options)
                servingQuantityText = ServingUnitOption.initialQuantityText(
                    totalGrams = servingGrams,
                    selectedUnitId = selectedServingUnitId,
                    selectedQuantity = effectiveAnalysis.selectedServingQuantity,
                    options = options,
                )
            }
        }
    }

    val sheetSurface = ChompassSheetDefaults.containerColor
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val dismissKeyboard = {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }
    val emDashText = stringResource(R.string.nutrition_em_dash)
    val math = remember(scale, emDashText) { FoodEntryEditMath(scale, emDashText) }
    val canOfferTip = analysisReady && onReanalyzeWithTip != null && imageBytes != null
    val canAddPhoto = analysisReady && onAddPhoto != null && imageCount < FoodPhotoSession.MAX_IMAGES

    // Commit paths recompute the scale derivatives from the live grams: the
    // sticky bar flushes a pending serving draft (MagnitudeDrafts.commitAll)
    // in the same frame, after the last composition computed `scale`/`math`.
    fun saveScale(): Double = ServingUnitOption.servingScale(
        servingGrams = servingGrams,
        baseServingGrams = baseServingGrams,
        scaleWithAmount = !nutritionUnlocked,
    )
    fun saveQuantity(): Double? = ServingUnitOption.parseQuantity(servingQuantityText)?.takeIf { it > 0 }
    fun editedAnalysis(scale: Double = saveScale(), math: FoodEntryEditMath = FoodEntryEditMath(scale, emDashText)) = editableMicros.scaled(scale).applyTo(
        effectiveAnalysis.copy(
            name = name.trim().ifEmpty { effectiveAnalysis.name.ifEmpty { placeholderName } },
            calories = math.scaledInt(editableCalories),
            protein = math.scaledMacro(editableProtein),
            carbs = math.scaledMacro(editableCarbs),
            fat = math.scaledMacro(editableFat),
            servingSizeGrams = ServingUnitOption.persistedServingGrams(recordedServing, servingTouched, servingGrams),
            servingUnitOptions = servingUnitOptions,
            grounding = effectiveAnalysis.grounding?.copy(userCorrected = true),
            constituents = app.chompass.services.ai.ConstituentReconcile.scaleAll(
                editableConstituents,
                scale,
            ),
        )
    )
    fun previewEntry(scale: Double = saveScale(), math: FoodEntryEditMath = FoodEntryEditMath(scale, emDashText)) = editableMicros.scaled(scale).applyTo(
        FoodEntry(
            name = name.trim().ifEmpty { effectiveAnalysis.name.ifEmpty { placeholderName } },
            calories = math.scaledInt(editableCalories),
            protein = math.scaledMacro(editableProtein),
            carbs = math.scaledMacro(editableCarbs),
            fat = math.scaledMacro(editableFat),
            timestamp = Instant.now(),
            imageFilename = null,
            emoji = effectiveAnalysis.emoji,
            source = source,
            mealType = mealType,
            servingSizeGrams = ServingUnitOption.persistedServingGrams(recordedServing, servingTouched, servingGrams),
            servingUnitOptions = servingUnitOptions,
            selectedServingUnit = if (servingUnitOptions.isEmpty()) null else selectedServingOption.unit,
            selectedServingQuantity = if (servingUnitOptions.isEmpty()) null else saveQuantity(),
            constituents = app.chompass.services.ai.ConstituentReconcile.scaleAll(
                editableConstituents,
                scale,
            ),
            productMetadata = effectiveAnalysis.productMetadata,
        )
    )
    var whatIfEntry by remember { mutableStateOf<FoodEntry?>(null) }

    val busyPrimaryLabel = when {
        inferringUnits -> stringResource(R.string.entry_analysis_busy_units)
        analysisPhase == EntryAnalysisPhase.CallingAi && partial?.hasAnyField == true ->
            stringResource(R.string.entry_analysis_busy_filling)
        !analysisReady -> stringResource(R.string.entry_analysis_busy_analyzing)
        isSaving -> stringResource(R.string.action_logging)
        progressiveMealActive -> stringResource(R.string.progressive_meal_add_to_meal)
        else -> stringResource(R.string.action_log)
    }

    // Codeberg #30: block top-edge drag dismissal only while the user is
    // editing typed input: focus, or name/tip-note content that differs from
    // the analysis. Read-only scrolls keep drag-from-content dismissal, but
    // the sheet's raised thresholds (maintainer decision 2026-08-18) make
    // that a deliberate pull/flick, not a scroll gesture.
    var inputFocused by remember { mutableStateOf(false) }
    val typedContentChanged = name.trim() != effectiveAnalysis.name.trim() ||
        tipNote.isNotBlank()

    ChompassBottomSheet(
        onDismiss = { if (!isSaving) onDismiss() },
        sheetState = rememberChompassSheetState(
            busy = isSaving || !analysisReady,
            // Maintainer decision 2026-08-18: stock m3 1.4 thresholds dismiss
            // on a gentle swipe (velocity 125 dp/s). Raised twice on device:
            // a read-only scroll gesture must spring back; dismissal needs a
            // ~65% pull or a firm flick. Typing is still fully protected by
            // the gate.
            positionalThreshold = FoodReviewPositionalThreshold,
            velocityThreshold = FoodReviewVelocityThreshold,
        ),
        containerColor = sheetSurface,
        // Codeberg #14: zero the chrome insets — the default contentWindowInsets
        // feeds the same layout feedback loop with the footer's
        // navigationBarsPadding/imePadding as #6 did on EditFoodEntrySheet
        // (M3 consumeWindowInsets(0,0,0,max(0,offset)) -> footer padding ->
        // content re-measure -> anchors move -> offset re-based). Removing it
        // kills the coupling; the footer still pads itself from the raw insets.
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        fun commitLog() {
            if (isSaving || !analysisReady || analysis == null) return
            val persistedServing = ServingUnitOption.persistedServingGrams(recordedServing, servingTouched, servingGrams)
            if (progressiveMealActive && onAddToProgressiveMeal != null) {
                onAddToProgressiveMeal(
                    name.trim().ifEmpty { analysis.name },
                    persistedServing,
                    saveScale(),
                    mealType,
                    if (servingUnitOptions.isEmpty()) null else selectedServingOption.unit,
                    if (servingUnitOptions.isEmpty()) null else saveQuantity(),
                    editedAnalysis(),
                    false,
                    logTime,
                )
            } else {
                onSave(
                    name.trim().ifEmpty { analysis.name },
                    persistedServing,
                    saveScale(),
                    mealType,
                    if (servingUnitOptions.isEmpty()) null else selectedServingOption.unit,
                    if (servingUnitOptions.isEmpty()) null else saveQuantity(),
                    editedAnalysis(),
                    logTime,
                )
            }
        }
        fun commitAddNext() {
            if (isSaving || !analysisReady || analysis == null || onAddToProgressiveMeal == null) return
            onAddToProgressiveMeal(
                name.trim().ifEmpty { analysis.name },
                ServingUnitOption.persistedServingGrams(recordedServing, servingTouched, servingGrams),
                saveScale(),
                mealType,
                if (servingUnitOptions.isEmpty()) null else selectedServingOption.unit,
                if (servingUnitOptions.isEmpty()) null else saveQuantity(),
                editedAnalysis(),
                true,
                logTime,
            )
        }
        fun commitSaveFavorite() {
            if (isSaving || !analysisReady || analysis == null) return
            val save = onSaveFavorite ?: return
            save(
                name.trim().ifEmpty { analysis.name },
                ServingUnitOption.persistedServingGrams(recordedServing, servingTouched, servingGrams),
                saveScale(),
                mealType,
                if (servingUnitOptions.isEmpty()) null else selectedServingOption.unit,
                if (servingUnitOptions.isEmpty()) null else saveQuantity(),
                editedAnalysis(),
                logTime,
            )
        }
        fun commitSaveLibrary() {
            if (isSaving || !analysisReady || analysis == null) return
            val save = onSaveToLibrary ?: return
            save(
                name.trim().ifEmpty { analysis.name },
                ServingUnitOption.persistedServingGrams(recordedServing, servingTouched, servingGrams),
                saveScale(),
                mealType,
                if (servingUnitOptions.isEmpty()) null else selectedServingOption.unit,
                if (servingUnitOptions.isEmpty()) null else saveQuantity(),
                editedAnalysis(),
                logTime,
            )
        }

        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
        ) {
            SheetReviewToolbar(
                title = stringResource(R.string.sheet_review_food),
                onCancel = { if (!isSaving) onDismiss() },
            )

            WithoutOverscroll {
                ChompassSheetLazyColumn(
                    listState = listState,
                    // `.a-sbody` on the sheet's own glass (no opaque plane
                    // over it): 20 on the sides, 16 between the blocks.
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = AvenSheetBody.horizontal)
                        .onFocusChanged { inputFocused = it.isFocused },
                    // Codeberg #14: block bottom-edge overscroll vs sheet
                    // drag-to-dismiss (the layer-3 shake); the top edge is
                    // gated (Codeberg #30): blocked while editing, else
                    // drag-from-content dismissal stays (raised thresholds).
                    blockTopEdge = inputFocused || typedContentChanged,
                    verticalArrangement = AvenSheetBody.arrangement,
                    contentPadding = PaddingValues(top = AvenSheetBody.top, bottom = AvenSheetBody.bottom),
                ) {
            // Status strip while AI runs — also announces when editing unlocks.
            if (!analysisReady || !wasReady) item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (!analysisReady) {
                        analysisPhase?.let { phase ->
                            EntryAnalysisStepRow(currentPhase = phase)
                            Text(
                                entryAnalysisPhaseLabel(
                                    phase,
                                    fillingFields = partial?.hasAnyField == true,
                                ),
                                style = AvenType.body,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                            )
                        } ?: run {
                            if (inferringUnits) {
                                Text(
                                    stringResource(R.string.entry_analysis_inferring_units),
                                    style = AvenType.body,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                        if (imageBytes != null) {
                            Text(
                                stringResource(R.string.entry_analysis_status_helper),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else if (!wasReady) {
                        // One-shot announce when the gate opens (wasReady flips in LaunchedEffect).
                        Text(
                            stringResource(R.string.entry_analysis_ready),
                            style = AvenType.body,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                }
            }

            // Head (mockup `reviewSheet`): the 80 thumbnail (the photo when
            // there is one; a barcode pack shot letterboxed and linked to its
            // Open Food Facts page), the name, and where the values come from.
            item {
                val packShot = source == FoodSource.BARCODE
                val productUrl = effectiveAnalysis.productMetadata?.barcode
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { "https://world.openfoodfacts.org/product/$it" }
                val uriHandler = LocalUriHandler.current
                ReviewFoodHeader(
                    emoji = effectiveAnalysis.emoji ?: "🍽",
                    name = name,
                    image = bitmap?.asImageBitmap(),
                    imageFit = packShot,
                    imageDescription = if (packShot && bitmap != null) {
                        stringResource(R.string.off_attribution)
                    } else {
                        null
                    },
                    onThumbnailClick = if (packShot && productUrl != null && bitmap != null) {
                        { uriHandler.openUri(productUrl) }
                    } else {
                        null
                    },
                    badges = {
                        ReviewSourceBadge(
                            sourceKind = effectiveAnalysis.grounding?.sourceKind,
                            fromBarcode = source == FoodSource.BARCODE,
                        )
                    },
                )
            }
            // How sure the anchoring is, under the head (Android extra).
            effectiveAnalysis.grounding?.let { grounding ->
                val confidence = effectiveAnalysis.groundingConfidence
                if (confidence != null || grounding.validationNotes.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s4)) {
                            confidence?.let { conf ->
                                Text(
                                    text = stringResource(
                                        R.string.grounding_confidence_summary,
                                        (conf.identity * 100).toInt(),
                                        (conf.portion * 100).toInt(),
                                        (conf.nutrientSource * 100).toInt(),
                                    ),
                                    style = AvenType.caption,
                                    color = AvenTheme.colors.onSurfaceVariant,
                                )
                            }
                            if (grounding.validationNotes.isNotEmpty()) {
                                Text(
                                    text = stringResource(
                                        R.string.grounding_validation_notes,
                                        grounding.validationNotes.joinToString(" · "),
                                    ),
                                    style = AvenType.caption,
                                    color = AvenTheme.colors.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // Early streaming spinner before any validated fields arrive.
            if (!analysisReady && analysis == null && (partial == null || !partial.hasAnyField)) {
                item {
                    Box(
                        Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }
            }

            if (canOfferTip || canAddPhoto) {
                item {
                    EntryAnalysisTipStrip(
                        expanded = tipExpanded,
                        onExpandedChange = { tipExpanded = it },
                        note = tipNote,
                        onNoteChange = { tipNote = it },
                        weightText = tipWeightText,
                        onWeightChange = { tipWeightText = it },
                        canOfferTip = canOfferTip,
                        canAddPhoto = canAddPhoto,
                        onApplyTip = {
                            val grams = parsePositiveGrams(tipWeightText)
                            onReanalyzeWithTip?.invoke(
                                tipNote.takeIf { it.isNotBlank() },
                                grams,
                            )
                            tipExpanded = false
                        },
                        onAddPhoto = {
                            val grams = parsePositiveGrams(tipWeightText)
                            val tip = tipNote.takeIf { it.isNotBlank() }
                                ?: effectiveAnalysis.customNote?.takeIf { it.isNotBlank() }
                            onAddPhoto?.invoke(tip, grams)
                        },
                    )
                }
            }

            if (analysisReady || analysis != null || (partial?.hasAnyField == true)) {
            // « Détails » (mockup): Name, Portion / Quantity (wheels), Meal,
            // then the log time (Android extra).
            item { SheetSectionHeader(stringResource(R.string.sheet_food_details)) }
            item {
                AvenField(
                    value = name,
                    onValueChange = { if (analysisReady) { name = it; nameTouched = true } },
                    label = stringResource(R.string.sheet_name),
                    placeholder = if (!analysisReady) placeholderName else null,
                    enabled = analysisReady,
                    readOnly = !analysisReady,
                )
            }
            item {
                ServingQuantityCard(
                    quantityText = servingQuantityText,
                    onQuantityChange = { newValue ->
                        if (analysisReady) {
                            servingQuantityText = newValue
                            resolveServingDraft()
                        }
                    },
                    selectedUnitId = selectedServingUnitId,
                    onSelectedUnitChange = { optionId ->
                        if (!analysisReady) return@ServingQuantityCard
                        resolveServingDraft()
                        selectedServingUnitId = optionId
                        val option = ServingUnitOption.optionMatching(optionId, servingUnitOptions)
                        val quantity = ServingUnitOption.quantityForGrams(servingGrams, option)
                        servingQuantityText = ServingUnitOption.formatQuantity(quantity)
                    },
                    servingSizeGrams = servingGrams,
                    unitOptions = servingUnitOptions,
                    menuExpanded = servingMenuExpanded && analysisReady,
                    onMenuExpandedChange = { if (analysisReady) servingMenuExpanded = it },
                    gramUnit = stringResource(R.string.unit_g),
                    isLoadingUnits = inferringUnits,
                    enabled = analysisReady,
                    onUnitOptionsChange = { options, newId ->
                        if (!analysisReady) return@ServingQuantityCard
                        resolveServingDraft()
                        val gramsBefore = servingGrams
                        servingUnitOptions = options
                        selectedServingUnitId = newId
                        val option = ServingUnitOption.optionMatching(newId, options)
                        val quantity = ServingUnitOption.quantityForGrams(gramsBefore, option)
                        servingQuantityText = ServingUnitOption.formatQuantity(quantity)
                    },
                    onQuantityEditingDone = resolveServingDraft,
                )
            }
            if (nutritionUnlocked) {
                item {
                    Text(
                        stringResource(R.string.sheet_serving_unlocked_hint),
                        style = AvenType.body,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(horizontal = 18.dp),
                    )
                }
            }

            item {
                SheetMealPickerRow(
                    mealType = mealType,
                    onMealTypeChange = { m ->
                        mealType = m
                        mealTypeTouched = true
                    },
                    includeOther = !mealTimesEnabled,
                    enabled = analysisReady,
                )
            }
            item {
                SheetValueRow(
                    label = stringResource(R.string.label_time),
                    value = logTime.format(logTimeFormatter),
                    onClick = { if (analysisReady) showLogTimePicker = true },
                )
            }

            item {
                SheetSectionHeaderWithLock(
                    title = stringResource(R.string.sheet_nutrition),
                    unlocked = nutritionUnlocked && analysisReady,
                    onToggle = {
                        if (!analysisReady) return@SheetSectionHeaderWithLock
                        resolveServingDraft()
                        if (!nutritionUnlocked) {
                            val baked = FoodEntryEditMath(saveScale(), emDashText).bakeScale(
                                editableCalories,
                                editableProtein,
                                editableCarbs,
                                editableFat,
                                editableMicros,
                                editableConstituents,
                                servingGrams,
                            )
                            editableCalories = baked.calories
                            editableProtein = baked.protein
                            editableCarbs = baked.carbs
                            editableFat = baked.fat
                            editableMicros = baked.micros
                            editableConstituents = baked.constituents
                            baseServingGrams = baked.baseServingGrams
                            nutritionUnlocked = true
                        } else {
                            baseServingGrams = servingGrams
                            nutritionUnlocked = false
                            dismissKeyboard()
                        }
                    }
                )
            }
            item {
                val unit = LocalEnergyUnit.current
                val kcalSummary = "${math.scaledInt(EnergyFormat.quantity(editableCalories, unit))}"
                val proteinSummary = MacroValueFormatter.string(math.scaledMacro(editableProtein))
                val carbsSummary = MacroValueFormatter.string(math.scaledMacro(editableCarbs))
                val fatSummary = MacroValueFormatter.string(math.scaledMacro(editableFat))
                val fiberSummary = math.displayD(math.scaledD(editableMicros.fiber))
                val macrosRowsVisible = !analysisReady || macrosExpanded
                Column {
                    // `.a-card.flat` (mockup): kcal large in its tone, then
                    // the four macros in theirs; tapping still opens the
                    // editable rows (Android, like the web's card).
                    SheetFlatCard(
                        onClick = {
                            if (analysisReady) {
                                if (macrosExpanded) MagnitudeDrafts.commitAll()
                                macrosExpanded = !macrosExpanded
                            }
                        },
                        stateDescription = stringResource(
                            if (macrosRowsVisible) R.string.cd_expanded else R.string.cd_collapsed,
                        ),
                    ) {
                        ReviewNutritionSummary(
                            kcal = kcalSummary,
                            energyUnit = energyUnitLabel(),
                            protein = proteinSummary,
                            carbs = carbsSummary,
                            fat = fatSummary,
                            fiber = fiberSummary,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            if (macrosRowsVisible) AvenIcons.Filled.KeyboardArrowDown
                            else AvenIcons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = AvenTheme.colors.onSurfaceVariant,
                            modifier = Modifier.size(AvenSize.iconSm),
                        )
                    }
                    AnimatedVisibility(
                        visible = macrosRowsVisible,
                        enter = expandVertically(expandFrom = Alignment.Top, animationSpec = AppMotion.spatialSpring()),
                        exit = shrinkVertically(shrinkTowards = Alignment.Top, animationSpec = AppMotion.spatialSpring()),
                    ) {
                        Column(Modifier.padding(top = AvenSpace.s16)) {
                            SheetPillCard {
                                ReviewNutritionValueRow(
                                    label = stringResource(R.string.nutrition_label_calories),
                                    displayValue = kcalSummary,
                                    editValue = kcalSummary,
                                    unit = energyUnitLabel(),
                                    unlocked = nutritionUnlocked && analysisReady,
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    onEdit = { editableCalories = EnergyFormat.toKcal(math.baseDoubleFromText(it).roundToInt(), unit); caloriesTouched = true }
                                )
                                SheetHairline()
                                ReviewNutritionValueRow(
                                    label = stringResource(R.string.nutrition_label_protein),
                                    displayValue = proteinSummary,
                                    editValue = proteinSummary,
                                    unit = stringResource(R.string.unit_g),
                                    unlocked = nutritionUnlocked && analysisReady,
                                    accentColor = AppColors.Protein,
                                    onEdit = { editableProtein = math.baseDoubleFromText(it); proteinTouched = true }
                                )
                                SheetHairline()
                                ReviewNutritionValueRow(
                                    label = stringResource(R.string.nutrition_label_carbs),
                                    displayValue = carbsSummary,
                                    editValue = carbsSummary,
                                    unit = stringResource(R.string.unit_g),
                                    unlocked = nutritionUnlocked && analysisReady,
                                    accentColor = AppColors.Carbs,
                                    onEdit = { editableCarbs = math.baseDoubleFromText(it); carbsTouched = true }
                                )
                                SheetHairline()
                                ReviewNutritionValueRow(
                                    label = stringResource(R.string.nutrition_label_fat),
                                    displayValue = fatSummary,
                                    editValue = fatSummary,
                                    unit = stringResource(R.string.unit_g),
                                    unlocked = nutritionUnlocked && analysisReady,
                                    accentColor = AppColors.Fat,
                                    onEdit = { editableFat = math.baseDoubleFromText(it); fatTouched = true }
                                )
                                SheetHairline()
                                ReviewNutritionValueRow(
                                    label = stringResource(R.string.nutrition_label_fiber),
                                    displayValue = fiberSummary,
                                    editValue = math.editD(math.scaledD(editableMicros.fiber)),
                                    unit = stringResource(R.string.unit_g),
                                    unlocked = nutritionUnlocked && analysisReady,
                                    accentColor = AppColors.Fiber,
                                    onEdit = {
                                        editableMicros = editableMicros.with(
                                            MicronutrientField.FIBER,
                                            math.baseOptionalFromText(it),
                                        )
                                        microsTouched = true
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Secondary: ingredients, micros, what-if — after the Log path.
                        item {
                ConstituentsSection(
                    rows = app.chompass.services.ai.ConstituentReconcile.scaleAll(
                        editableConstituents,
                        scale,
                    ),
                    optionalGoals = optionalGoals,
                    expanded = constituentsExpanded,
                    onExpandedChange = { if (analysisReady) constituentsExpanded = it },
                    onRowsChange = { displayRows ->
                        if (!analysisReady) return@ConstituentsSection
                        val commit = commitConstituentDisplayEdit(displayRows, scale)
                        editableConstituents = commit.bases
                        if (commit.baseAggregate != null) {
                            editableCalories = commit.baseAggregate.calories
                            editableProtein = commit.baseAggregate.protein
                            editableCarbs = commit.baseAggregate.carbs
                            editableFat = commit.baseAggregate.fat
                            caloriesTouched = true
                            proteinTouched = true
                            carbsTouched = true
                            fatTouched = true
                        }
                        if (commit.baseSum > 0) {
                            baseServingGrams = commit.baseSum
                            servingGrams = commit.displaySum
                            servingTouched = true
                            servingQuantityText = ServingUnitOption.formatQuantity(
                                if (selectedServingOption.gramsPerUnit > 0) {
                                    commit.displaySum / selectedServingOption.gramsPerUnit
                                } else {
                                    commit.displaySum
                                },
                            )
                        }
                    },
                )
            }

            item {
                SheetPillRow(onClick = { if (analysisReady) moreNutritionExpanded = !moreNutritionExpanded }) {
                    Text(stringResource(R.string.sheet_more_nutrition), style = AvenType.bodyLg, modifier = Modifier.weight(1f))
                    Icon(
                        if (moreNutritionExpanded) AvenIcons.Filled.KeyboardArrowDown
                        else AvenIcons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (moreNutritionExpanded && analysisReady) {
                item {
                    SheetPillCard {
                        val stale = microsStaleFor(analysisMicrosSignature, editableConstituents)
                        if (stale) {
                            StaleCompositionNote()
                        }
                        MicronutrientField.MoreNutrition.forEachIndexed { idx, field ->
                            if (idx > 0 || stale) SheetHairline()
                            val value = math.scaledD(editableMicros[field])
                            ReviewNutritionValueRow(
                                label = stringResource(field.labelRes),
                                displayValue = math.displayD(value),
                                editValue = math.editD(value),
                                unit = stringResource(field.unitRes),
                                unlocked = nutritionUnlocked && analysisReady,
                                dim = true,
                                onEdit = {
                                    editableMicros = editableMicros.with(field, math.baseOptionalFromText(it))
                                    microsTouched = true
                                }
                            )
                        }
                    }
                }
            }

            if (onWhatIfSuggestion != null && analysisReady) {
                item {
                    SheetPillRow(onClick = { whatIfEntry = previewEntry() }) {
                        Text(stringResource(R.string.action_what_if), style = AvenType.bodyLg, modifier = Modifier.weight(1f))
                        Icon(
                            AvenIcons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            // Codeberg #142: hide this saved food from suggestions. No confirm —
            // reversible from the Settings library browser.
            if (onHideFromSuggestions != null) {
                item {
                    SheetPillRow(onClick = { onHideFromSuggestions() }) {
                        Text(stringResource(R.string.action_hide_from_suggestions), style = AvenType.bodyLg, modifier = Modifier.weight(1f))
                        Icon(
                            AvenIcons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            // Product information (OFF barcode enrichment): after the Log path
            // like the other informational sections above.
            effectiveAnalysis.productMetadata?.takeIf { it.hasDisplayDetails }?.let { metadata ->
                item { SheetSectionHeader(stringResource(R.string.product_information)) }
                item { FoodProductMetadataCard(metadata) }
            }
            } // analysisReady || analysis != null || partial has fields
            }
            } // WithoutOverscroll

            if (mealTypeFromSavedMeal) {
                Text(
                    stringResource(R.string.saved_meal_review_hint),
                    style = AvenType.body,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                )
            }

            SheetStickyPrimaryBar(
                primaryLabel = busyPrimaryLabel,
                primaryEnabled = analysisReady && !isSaving && analysis != null,
                onPrimary = { commitLog() },
                // A fresh barcode or photo review offers Save to favorites
                // in the text slot; with a progressive meal in progress that
                // slot is "add next" and favorites save is not offered.
                textActionLabel = when {
                    onAddToProgressiveMeal != null && analysisReady && !isSaving ->
                        stringResource(R.string.progressive_meal_add_next)
                    // Reviewed saved template → fix it in the library (Codeberg #142).
                    onSaveToLibrary != null && analysisReady && !isSaving ->
                        stringResource(R.string.action_save_to_library)
                    onSaveFavorite != null && source.offersFavoriteSave() && analysisReady && !isSaving ->
                        stringResource(R.string.action_save_to_favorites)
                    else -> null
                },
                onTextAction = when {
                    onAddToProgressiveMeal != null && analysisReady -> {
                        { commitAddNext() }
                    }
                    onSaveToLibrary != null && analysisReady -> {
                        { commitSaveLibrary() }
                    }
                    onSaveFavorite != null && source.offersFavoriteSave() && analysisReady -> {
                        { commitSaveFavorite() }
                    }
                    else -> null
                },
            )
        }
    }

    whatIfEntry?.let { entry ->
        WhatIfMealImpactDialog(
            entry = entry,
            dayEntries = dayEntries,
            profile = profile,
            resolved = resolved,
            onDismiss = { whatIfEntry = null },
            onSuggest = onWhatIfSuggestion
        )
    }

    if (showLogTimePicker) {
        FoodLogTimePicker(
            initialTime = logTime,
            useSystem = useSystemDateTimePickers,
            onConfirm = { time ->
                logTime = time
                logTimeTouched = true
                onLogTimeOverride(time)
                if (mealTimesEnabled && !mealTypeFromSavedMeal && !mealTypeTouched) {
                    mealType = CurrentMealCatalog.value.mealIdAt(time)
                }
                showLogTimePicker = false
            },
            onDismiss = { showLogTimePicker = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EntryAnalysisTipStrip(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    note: String,
    onNoteChange: (String) -> Unit,
    weightText: String,
    onWeightChange: (String) -> Unit,
    canOfferTip: Boolean,
    canAddPhoto: Boolean,
    onApplyTip: () -> Unit,
    onAddPhoto: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (canOfferTip) {
                TextButton(
                    onClick = { onExpandedChange(!expanded) },
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Text(
                        stringResource(R.string.entry_analysis_tip_cta),
                        color = MaterialTheme.colorScheme.primary,
                        style = AvenType.body,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (canAddPhoto) {
                TextButton(
                    onClick = onAddPhoto,
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Text(
                        stringResource(R.string.entry_analysis_add_photo),
                        color = MaterialTheme.colorScheme.primary,
                        style = AvenType.body,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (expanded && canOfferTip) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    stringResource(R.string.context_note_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                var showGuide by remember { mutableStateOf(false) }
                PhotoAccuracyInfoButton(onClick = { showGuide = true })
                if (showGuide) {
                    PhotoAccuracyGuideDialog(onDismiss = { showGuide = false })
                }
            }
            ChompassTextField(
                value = note,
                onValueChange = onNoteChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 88.dp),
                placeholder = stringResource(R.string.context_note_placeholder),
            )
            Text(
                stringResource(R.string.context_note_weight_section),
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChompassTextField(
                    value = weightText,
                    onValueChange = { onWeightChange(it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }) },
                    placeholder = stringResource(R.string.context_note_weight_placeholder),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    stringResource(R.string.context_note_weight_unit),
                    style = AvenType.bodyLg,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(
                onClick = onApplyTip,
                enabled = note.isNotBlank() || parsePositiveGrams(weightText) != null,
            ) {
                Text(
                    stringResource(R.string.entry_analysis_tip_apply),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
internal fun SheetSectionHeaderWithLock(
    title: String,
    unlocked: Boolean,
    onToggle: () -> Unit
) {
    // Same section title as [SheetSectionHeader] (`.a-sec`), the lock at the
    // end of the line in its 48 target.
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = AvenSpace.s4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title.uppercase(java.util.Locale.getDefault()),
            style = AvenType.overline,
            color = AvenTheme.colors.onSurface,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        IconButton(
            onClick = onToggle,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Icon(
                if (unlocked) AvenIcons.Filled.LockOpen else AvenIcons.Filled.Lock,
                contentDescription = stringResource(
                    if (unlocked) R.string.nutrition_lock_editing
                    else R.string.nutrition_unlock_editing
                ),
                tint = if (unlocked) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun ReviewNutritionValueRow(
    label: String,
    displayValue: String,
    editValue: String,
    unit: String,
    unlocked: Boolean,
    dim: Boolean = false,
    accentColor: Color? = null,
    onEdit: (String) -> Unit
) {
    var draft by remember { mutableStateOf(editValue) }
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(unlocked) {
        if (unlocked) draft = editValue
    }
    val labelColor = accentColor?.let {
        if (dim) it.copy(alpha = 0.7f) else it
    } ?: if (dim) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val valueColor = accentColor ?: MaterialTheme.colorScheme.onSurface
    val currentValue = draft.replace(',', '.').toDoubleOrNull() ?: 0.0
    // Use split integer wheel for calories — faster for the 0..cap energy range
    val isCalories = unit == stringResource(R.string.unit_kcal) || unit == stringResource(R.string.unit_kj) || label.contains("Calorie", ignoreCase = true)
    // kcal keeps its 5000 cap; kJ wheels span the converted equivalent.
    val calorieWheelMax = EnergyUnit.energyWheelMax(LocalEnergyUnit.current)

    Column(Modifier.fillMaxWidth()) {
        // Summary row - tap to expand/collapse when unlocked
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .clickable(enabled = unlocked) { expanded = !expanded }
                .background(Color.Transparent, MaterialTheme.shapes.medium),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label,
                style = AvenType.bodyLg,
                color = labelColor,
                modifier = Modifier.weight(1f)
            )
            if (unlocked) {
                Text(
                    String.format("%.1f %s", currentValue, unit),
                    style = AvenType.bodyLg,
                    fontWeight = FontWeight.SemiBold,
                    color = valueColor
                )
                Spacer(Modifier.width(8.dp))
                val rotation by animateFloatAsState(
                    targetValue = if (expanded) 180f else 0f,
                    animationSpec = AppMotion.pressSpring()
                )
                Icon(
                    AvenIcons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    modifier = Modifier
                        .graphicsLayer { rotationZ = rotation }
                )
            } else {
                Text(
                    displayValue,
                    style = AvenType.bodyLg,
                    fontWeight = FontWeight.SemiBold,
                    color = valueColor
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    unit,
                    style = AvenType.body,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(36.dp)
                )
            }
        }

        // Expanded wheel picker (Morphe: tweened disclosure, expand from top)
        AnimatedVisibility(
            visible = expanded && unlocked,
            enter = expandVertically(expandFrom = Alignment.Top, animationSpec = AppMotion.spatialSpring()),
            exit = shrinkVertically(shrinkTowards = Alignment.Top, animationSpec = AppMotion.spatialSpring()),
        ) {
            if (isCalories) {
                val currentCalories = currentValue.roundToInt().coerceIn(0, calorieWheelMax)
                NumericWheelPicker(
                    value = currentCalories,
                    onValueChange = { newVal ->
                        val formatted = newVal.toString()
                        draft = formatted
                        onEdit(formatted)
                    },
                    min = 0,
                    max = calorieWheelMax,
                    unit = unit,
                    step = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(bottom = 16.dp),
                )
            } else {
                SplitDecimalWheelPicker(
                    value = currentValue,
                    onValueChange = { newVal ->
                        val formatted = String.format("%.1f", newVal)
                        draft = formatted
                        onEdit(formatted)
                    },
                    min = 0,
                    max = 9999,
                    unit = unit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(bottom = 16.dp)
                )

            }
        }
    }
}

private data class WhatIfTotals(
    val calories: Int,
    val protein: Double,
    val carbs: Double,
    val fat: Double
) {
    operator fun plus(other: WhatIfTotals) = WhatIfTotals(
        calories = calories + other.calories,
        protein = protein + other.protein,
        carbs = carbs + other.carbs,
        fat = fat + other.fat
    )
}

private fun List<FoodEntry>.whatIfTotals() = WhatIfTotals(
    calories = sumOf { it.calories },
    protein = sumOf { it.protein },
    carbs = sumOf { it.carbs },
    fat = sumOf { it.fat }
)

private fun FoodEntry.whatIfTotals() = WhatIfTotals(
    calories = calories,
    protein = protein,
    carbs = carbs,
    fat = fat
)

@Composable
internal fun WhatIfMealImpactDialog(
    entry: FoodEntry,
    dayEntries: List<FoodEntry>,
    profile: UserProfile?,
    resolved: ResolvedDayTargets? = null,
    onDismiss: () -> Unit,
    onSuggest: (suspend (FoodEntry) -> String)?,
    initialSuggestion: String? = null,
) {
    val before = remember(dayEntries) { dayEntries.whatIfTotals() }
    val after = remember(before, entry) { before + entry.whatIfTotals() }
    var loading by remember(entry.id) { mutableStateOf(initialSuggestion == null) }
    var suggestion by remember(entry.id) { mutableStateOf(initialSuggestion) }
    var error by remember(entry.id) { mutableStateOf<String?>(null) }

    val onboardingFallback = stringResource(R.string.finish_onboarding_hint)
    val suggestionError = stringResource(R.string.error_ai_suggestion)
    val context = LocalContext.current
    LaunchedEffect(entry.id) {
        if (initialSuggestion != null) return@LaunchedEffect
        loading = true
        suggestion = null
        error = null
        runCatching { onSuggest?.invoke(entry) ?: onboardingFallback }
            .onSuccess { suggestion = it.ifBlank { null } }
            .onFailure { error = (it as? AiError)?.userMessage(context) ?: suggestionError }
        loading = false
    }

    ChompassDialog(onDismissRequest = onDismiss) {
        Text(
            stringResource(R.string.what_if_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Column(
                // Codeberg #17: cap the content height so the dialog fits small
                // screens (M3 AlertDialog never scrolls) — the content scrolls
                // internally when the AI text is long. 60% of the screen
                // height leaves room for title + buttons on any device.
                modifier = Modifier
                    .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.6f).dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    stringResource(R.string.what_if_subtitle),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 19.sp
                )
                SheetPillCard {
                    WhatIfImpactRow(
                        label = stringResource(R.string.nutrition_label_calories),
                        added = "+${energyText(entry.calories)}",
                        total = resolved?.let {
                            "${LocaleFormat.integer(EnergyFormat.quantity(after.calories, LocalEnergyUnit.current))} / ${LocaleFormat.integer(EnergyFormat.quantity(it.targets.calories, LocalEnergyUnit.current))} ${energyUnitLabel()}"
                        } ?: profile?.let {
                            "${LocaleFormat.integer(EnergyFormat.quantity(after.calories, LocalEnergyUnit.current))} / ${LocaleFormat.integer(EnergyFormat.quantity(it.effectiveCalories, LocalEnergyUnit.current))} ${energyUnitLabel()}"
                        } ?: energyText(after.calories),
                        accentColor = MaterialTheme.colorScheme.primary
                    )
                    SheetHairline()
                    WhatIfImpactRow(
                        label = stringResource(R.string.nutrition_label_protein),
                        added = "+${macroGramsText(entry.protein)}",
                        total = resolved?.let { "${macroGramsText(after.protein)} / ${macroGramsText(it.targets.proteinG.toDouble())}" }
                            ?: profile?.let { "${macroGramsText(after.protein)} / ${macroGramsText(it.effectiveProtein.toDouble())}" }
                            ?: macroGramsText(after.protein),
                        accentColor = AppColors.Protein
                    )
                    SheetHairline()
                    WhatIfImpactRow(
                        label = stringResource(R.string.nutrition_label_carbs),
                        added = "+${macroGramsText(entry.carbs)}",
                        total = resolved?.let { "${macroGramsText(after.carbs)} / ${macroGramsText(it.targets.carbsG.toDouble())}" }
                            ?: profile?.let { "${macroGramsText(after.carbs)} / ${macroGramsText(it.effectiveCarbs.toDouble())}" }
                            ?: macroGramsText(after.carbs),
                        accentColor = AppColors.Carbs
                    )
                    SheetHairline()
                    WhatIfImpactRow(
                        label = stringResource(R.string.nutrition_label_fat),
                        added = "+${macroGramsText(entry.fat)}",
                        total = resolved?.let { "${macroGramsText(after.fat)} / ${macroGramsText(it.targets.fatG.toDouble())}" }
                            ?: profile?.let { "${macroGramsText(after.fat)} / ${macroGramsText(it.effectiveFat.toDouble())}" }
                            ?: macroGramsText(after.fat),
                        accentColor = AppColors.Fat
                    )
                }

                SheetPillCard {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            stringResource(R.string.what_if_ai_suggestion),
                            style = AvenType.body,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (loading) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    stringResource(R.string.what_if_loading),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Text(
                                suggestion ?: error ?: stringResource(R.string.what_if_no_suggestion),
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 19.sp
                            )
                        }
                    }
                }
            }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_done), color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun WhatIfImpactRow(
    label: String,
    added: String,
    total: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = AvenType.body, fontWeight = FontWeight.SemiBold, color = accentColor)
            Text(
                added,
                style = AvenType.body,
                color = accentColor,
                fontWeight = FontWeight.Medium
            )
        }
        Text(
            total,
            style = AvenType.body,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Stress layout for screenshot previews: the two side-by-side result-sheet
 * actions (tip CTA + add-photo) with long localized labels must ellipsize,
 * never squeeze the second button to zero width (letter-by-letter stacking).
 */
@Composable
internal fun ResultSheetTipStripStressPreviewContent() {
    Column(Modifier.padding(12.dp)) {
        EntryAnalysisTipStrip(
            expanded = false,
            onExpandedChange = {},
            note = "",
            onNoteChange = {},
            weightText = "",
            onWeightChange = {},
            canOfferTip = true,
            canAddPhoto = true,
            onApplyTip = {},
            onAddPhoto = {},
        )
    }
}

/**
 * Design v3 head of the review and edit sheets (mockup `reviewSheet`): an 80
 * thumbnail (`radius-lg`, `surface-container-high`) with the food's emoji, or
 * its photo when there is one ([image]: cropped, or letterboxed with
 * [imageFit] for a pack shot), then the name in `title-section` (it follows
 * the Name field) over the [badges] row (6 apart). [onThumbnailClick] makes
 * the thumbnail a button (open the product page, change the icon).
 */
@Composable
internal fun ReviewFoodHeader(
    emoji: String,
    name: String,
    modifier: Modifier = Modifier,
    image: androidx.compose.ui.graphics.ImageBitmap? = null,
    imageFit: Boolean = false,
    imageDescription: String? = null,
    onThumbnailClick: (() -> Unit)? = null,
    onThumbnailClickLabel: String? = null,
    thumbnailEnabled: Boolean = true,
    /** Drawn over the thumbnail (the edit sheet's « remove photo » ✕). */
    thumbnailOverlay: (@Composable androidx.compose.foundation.layout.BoxScope.() -> Unit)? = null,
    badges: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = AvenTheme.colors
    val thumbInteraction = remember { MutableInteractionSource() }
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .size(ReviewThumbnail)
                .pressScale(thumbInteraction, enabled = onThumbnailClick != null && thumbnailEnabled)
                .clip(MaterialTheme.shapes.large)
                .background(colors.surfaceContainerHigh)
                .then(
                    if (onThumbnailClick != null) {
                        Modifier.clickable(
                            interactionSource = thumbInteraction,
                            indication = LocalIndication.current,
                            enabled = thumbnailEnabled,
                            onClickLabel = onThumbnailClickLabel,
                            role = Role.Button,
                            onClick = onThumbnailClick,
                        )
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (image != null) {
                androidx.compose.foundation.Image(
                    bitmap = image,
                    contentDescription = imageDescription,
                    contentScale = if (imageFit) ContentScale.Fit else ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(emoji, fontSize = 46.sp)
            }
            thumbnailOverlay?.invoke(this)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (name.isNotBlank()) {
                Text(
                    name,
                    style = AvenType.titleSection,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (badges != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = badges,
                )
            }
        }
    }
}

/** Thumbnail of [ReviewFoodHeader] (80). */
private val ReviewThumbnail = 80.dp

/**
 * Where a reviewed food's values come from, as a badge (`.a-badge`): `ok`
 * « Ancré · USDA / Open Food Facts / … » (`verified`) for a food anchored in
 * a database, the label or the user's history; `warn` for a model estimate
 * that no database confirmed. A barcode product without grounding reads
 * Open Food Facts. Nothing when the source is unknown.
 */
@Composable
internal fun ReviewSourceBadge(
    sourceKind: app.chompass.models.NutrientSourceKind?,
    fromBarcode: Boolean,
) {
    val kind = sourceKind
        ?: if (fromBarcode) app.chompass.models.NutrientSourceKind.OPEN_FOOD_FACTS else return
    val text = stringResource(
        when (kind) {
            app.chompass.models.NutrientSourceKind.USDA -> R.string.grounding_badge_usda
            app.chompass.models.NutrientSourceKind.OPEN_FOOD_FACTS -> R.string.grounding_badge_off
            app.chompass.models.NutrientSourceKind.SWISS -> R.string.grounding_badge_swiss
            app.chompass.models.NutrientSourceKind.HISTORY -> R.string.grounding_badge_history
            app.chompass.models.NutrientSourceKind.NUTRITION_LABEL -> R.string.grounding_badge_label
            app.chompass.models.NutrientSourceKind.MODEL_ESTIMATE -> R.string.grounding_badge_estimate
        },
    )
    AvenBadge(
        text = text,
        tone = if (kind == app.chompass.models.NutrientSourceKind.MODEL_ESTIMATE) {
            AvenBadgeTone.Warn
        } else {
            AvenBadgeTone.Ok
        },
    )
}

/** The review's nutrition card (mockup): kcal in `num-lg` and `kcal`, then the four macros. */
@Composable
internal fun ReviewNutritionSummary(
    kcal: String,
    energyUnit: String,
    protein: String,
    carbs: String,
    fat: String,
    fiber: String,
    modifier: Modifier = Modifier,
) {
    val colors = AvenTheme.colors
    val grams = stringResource(R.string.unit_g)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(kcal, style = AvenType.numLg, color = colors.kcal, maxLines = 1)
            Text(
                energyUnit,
                style = AvenType.caption,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(bottom = AvenSpace.s4),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(AvenSpace.s16)) {
            listOf(
                Triple(R.string.nutrition_label_protein, protein, colors.macroProtein),
                Triple(R.string.nutrition_label_carbs, carbs, colors.macroCarbsText),
                Triple(R.string.nutrition_label_fat, fat, colors.macroFat),
                Triple(R.string.nutrition_label_fiber, fiber, colors.macroFiber),
            ).forEach { (label, value, tone) ->
                Column {
                    Text(stringResource(label), style = AvenType.labelSm, color = tone, maxLines = 1)
                    Text("$value $grams", style = AvenType.numSm, color = colors.onSurface, maxLines = 1)
                }
            }
        }
    }
}
