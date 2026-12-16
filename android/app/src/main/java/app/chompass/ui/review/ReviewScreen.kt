package app.chompass.ui.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.chompass.AppContainer
import app.chompass.R
import app.chompass.models.LocaleFormat
import app.chompass.models.WeeklyReview
import app.chompass.services.review.WeeklyReviewCalculator
import app.chompass.services.review.WeeklyReviewService
import app.chompass.ui.components.AvenBadge
import app.chompass.ui.components.AvenBadgeTone
import app.chompass.ui.components.ChompassSurface
import app.chompass.ui.components.contentMaxWidth
import app.chompass.ui.icons.AvenIcons
import app.chompass.ui.navigation.BottomNavScrollPadding
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * AvenCals « Bilan » tab (design of the « AvenCals prototype mobile » mockup): the weekly
 * reviews, one Monday at a time, the arrows walking back through the history. It opens on the
 * Monday's weigh-in (goal bar, Monday curve), then the three key figures against the week
 * before, and the composition, food, activity, photos and goals groups, built from the Home
 * cards. Whatever has no data is hidden; a group with nothing left is hidden too.
 */
@Composable
fun ReviewScreen(
    container: AppContainer,
    onOpenPhotos: () -> Unit,
) {
    val reviews by container.prefs.weeklyReviews.collectAsState(initial = null)
    val useMetric by container.prefs.useMetric.collectAsState(initial = true)
    LaunchedEffect(Unit) { runCatching { WeeklyReviewService.refresh(container) } }
    ReviewContent(reviews = reviews, useMetric = useMetric, onOpenPhotos = onOpenPhotos)
}

/** The Bilan tab without its data source: [reviews] (newest first) null while loading. */
@Composable
internal fun ReviewContent(
    reviews: List<WeeklyReview>?,
    useMetric: Boolean,
    onOpenPhotos: () -> Unit,
    zone: ZoneId = ZoneId.systemDefault(),
) {
    var selectedMonday by rememberSaveable { mutableStateOf<String?>(null) }
    val list = reviews.orEmpty().sortedByDescending { it.monday }
    val index = list.indexOfFirst { it.monday == selectedMonday }.takeIf { it >= 0 } ?: 0
    val review = list.getOrNull(index)
    val previous = review?.let { r ->
        val before = LocalDate.parse(r.monday).minusWeeks(1).toString()
        list.firstOrNull { it.monday == before }
    }
    val recovery = review?.let { recoveryRows(it) }.orEmpty()
    val goals = review?.let { goalRows(it) }.orEmpty()

    Scaffold(containerColor = Color.Transparent) { padding ->
        LazyColumn(
            modifier = Modifier.contentMaxWidth().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = BottomNavScrollPadding),
            verticalArrangement = Arrangement.spacedBy(AvenSpace.s12),
        ) {
            item { Header(review, zone) }
            if (reviews != null && list.isEmpty()) {
                item { EmptyReview() }
                return@LazyColumn
            }
            if (review == null) return@LazyColumn
            item {
                MondayPicker(
                    review = review,
                    hasOlder = index < list.lastIndex,
                    hasNewer = index > 0,
                    onOlder = { selectedMonday = list[index + 1].monday },
                    onNewer = { selectedMonday = list[index - 1].monday },
                )
            }
            item(key = "weight-" + review.monday) { WeightHero(review, history = list.drop(index), metric = useMetric) }
            item(key = "tiles-" + review.monday) { KeyFigures(review) }
            if (hasComposition(review)) item(key = "composition-" + review.monday) { CompositionGroup(review, previous, useMetric) }
            if (hasFood(review)) item(key = "food-" + review.monday) { FoodGroup(review, useMetric) }
            if (hasActivity(review)) item(key = "activity-" + review.monday) { ActivityGroup(review, useMetric) }
            item(key = "photos-" + review.monday) { PhotosGroup(review, onOpenPhotos) }
            if (recovery.isNotEmpty()) item(key = "recovery-" + review.monday) { RowsGroup(R.string.review_section_recovery, recovery) }
            if (goals.isNotEmpty()) item(key = "goals-" + review.monday) { RowsGroup(R.string.review_section_goals, goals) }
        }
    }
}

/** « Bilan », and the state of the shown review: still updated until Wednesday, or frozen. */
@Composable
private fun Header(review: WeeklyReview?, zone: ZoneId) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.nav_review),
            style = AvenType.titleScreen,
            fontWeight = FontWeight.Bold,
            color = AvenTheme.colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (review != null) {
            if (WeeklyReviewService.isSettled(review, zone)) {
                AvenBadge(stringResource(R.string.review_status_frozen), tone = AvenBadgeTone.Neutral, icon = AvenIcons.Outlined.Lock)
            } else {
                val until = LocalDate.parse(review.monday).plusDays(WeeklyReviewCalculator.WEIGH_IN_DAYS_AFTER)
                AvenBadge(stringResource(R.string.review_status_open, shortDay(until.toString())), tone = AvenBadgeTone.Neutral, icon = AvenIcons.Outlined.Sync)
            }
        }
    }
}

/** ‹ Lundi 14 déc. › with the week it covers under it, like the day line of Home. */
@Composable
private fun MondayPicker(
    review: WeeklyReview,
    hasOlder: Boolean,
    hasNewer: Boolean,
    onOlder: () -> Unit,
    onNewer: () -> Unit,
) {
    val colors = AvenTheme.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onOlder, enabled = hasOlder, modifier = Modifier.alpha(if (hasOlder) 1f else 0.38f)) {
            Icon(AvenIcons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.review_previous_monday), tint = colors.onSurfaceVariant, modifier = Modifier.size(AvenSize.icon))
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                stringResource(R.string.review_monday, dayMonth(review.monday)),
                style = AvenType.titleSection,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.review_week_short, dayMonth(review.weekStart), dayMonth(review.weekEnd)),
                style = AvenType.caption,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        IconButton(onClick = onNewer, enabled = hasNewer, modifier = Modifier.alpha(if (hasNewer) 1f else 0.38f)) {
            Icon(AvenIcons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.review_next_monday), tint = colors.onSurfaceVariant, modifier = Modifier.size(AvenSize.icon))
        }
    }
}

@Composable
private fun EmptyReview() {
    ChompassSurface(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
            Text(stringResource(R.string.review_empty_title), style = AvenType.titleSection, color = AvenTheme.colors.onSurface)
            Text(stringResource(R.string.review_empty_text), style = AvenType.body, color = AvenTheme.colors.onSurfaceVariant)
        }
    }
}

/** « 14 déc. » */
internal fun dayMonth(iso: String): String =
    LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("d MMM", LocaleFormat.displayLocale()))
