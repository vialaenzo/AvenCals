package app.chompass.ui.review

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.chompass.AppContainer
import app.chompass.R
import app.chompass.models.LocaleFormat
import app.chompass.models.WeeklyReview
import app.chompass.services.ProgressPhotoStore
import app.chompass.services.review.WeeklyReviewCalculator
import app.chompass.services.review.WeeklyReviewService
import app.chompass.ui.components.AvenFilterChip
import app.chompass.ui.components.ChompassSurface
import app.chompass.ui.components.contentMaxWidth
import app.chompass.ui.navigation.BottomNavScrollPadding
import app.chompass.ui.theme.AvenRadius
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * AvenCals « Bilan » tab: the weekly reviews, newest Monday first. A chip row picks the Monday
 * (the history); the review reads top to bottom — summary, body, food, activity, recovery, goals.
 * Every line without data is hidden, and a section with no line is hidden too.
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

/** The Bilan tab without its data source: [reviews] null while loading. */
@Composable
internal fun ReviewContent(
    reviews: List<WeeklyReview>?,
    useMetric: Boolean,
    onOpenPhotos: () -> Unit,
) {
    var selectedMonday by rememberSaveable { mutableStateOf<String?>(null) }
    val list = reviews.orEmpty()
    val review = list.firstOrNull { it.monday == selectedMonday } ?: list.firstOrNull()
    val sections = review?.let { reviewSections(it, useMetric) }.orEmpty()

    Scaffold(containerColor = Color.Transparent) { padding ->
        LazyColumn(
            modifier = Modifier.contentMaxWidth().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = BottomNavScrollPadding),
            verticalArrangement = Arrangement.spacedBy(AvenSpace.s12),
        ) {
            item {
                Text(
                    stringResource(R.string.nav_review),
                    style = AvenType.titleScreen,
                    fontWeight = FontWeight.Bold,
                    color = AvenTheme.colors.onSurface,
                )
            }
            if (reviews != null && list.isEmpty()) {
                item { EmptyReview() }
                return@LazyColumn
            }
            if (review == null) return@LazyColumn
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
                    items(list, key = { it.monday }) { r ->
                        AvenFilterChip(
                            selected = r.monday == review.monday,
                            onClick = { selectedMonday = r.monday },
                            label = { Text(mondayLabel(r.monday)) },
                        )
                    }
                }
            }
            item {
                Text(
                    stringResource(R.string.review_week_range, longDate(review.weekStart), longDate(review.weekEnd)),
                    style = AvenType.caption,
                    color = AvenTheme.colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = AvenSpace.s4),
                )
            }
            if (review.summary.isNotEmpty()) item { SummaryCard(review.summary) }
            sections.forEach { section ->
                item(key = section.titleRes) {
                    SectionCard(stringResource(section.titleRes), section.rows) {
                        if (section.titleRes == R.string.review_section_body) {
                            PhotoStrip(review, onOpenPhotos)
                        }
                    }
                }
            }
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

@Composable
private fun SummaryCard(lines: List<String>) {
    ChompassSurface(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
            SectionTitle(stringResource(R.string.review_section_summary))
            lines.forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
                    Box(
                        Modifier
                            .padding(top = 8.dp)
                            .height(6.dp)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(50))
                            .background(AvenTheme.colors.primary),
                    )
                    Text(line, style = AvenType.body, color = AvenTheme.colors.onSurface)
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = AvenType.titleSection,
        color = AvenTheme.colors.onSurface,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun SectionCard(title: String, rows: List<ReviewRow>, extra: @Composable () -> Unit = {}) {
    ChompassSurface(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s12)) {
            SectionTitle(title)
            rows.forEach { row -> RowLine(row) }
            extra()
        }
    }
}

@Composable
private fun RowLine(row: ReviewRow) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                row.label,
                style = AvenType.body,
                color = AvenTheme.colors.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(row.value, style = AvenType.numSm, color = AvenTheme.colors.onSurface)
        }
        row.detail?.let {
            Text(it, style = AvenType.caption, color = AvenTheme.colors.onSurfaceVariant)
        }
    }
}

/** This Monday's photo next to the ones 1, 4 and 8 weeks before (when taken). */
@Composable
private fun PhotoStrip(review: WeeklyReview, onOpenPhotos: () -> Unit) {
    val context = LocalContext.current
    val monday = LocalDate.parse(review.monday)
    val tiles by produceState<List<Pair<Int, Bitmap?>>?>(null, review.monday) {
        value = withContext(Dispatchers.IO) {
            val photos = runCatching { ProgressPhotoStore.list(context) }.getOrDefault(emptyList())
            reviewPhotoWeeks(monday, photos.map { it.takenAt.toLocalDate() }).map { (weeks, date) ->
                weeks to date?.let { d ->
                    photos.filter { it.takenAt.toLocalDate() == d }.maxByOrNull { it.takenAt }
                        ?.let { ProgressPhotoStore.loadBitmap(it.thumbnail) }
                }
            }
        }
    }
    val shown = tiles ?: return
    if (shown.none { it.second != null }) {
        Text(
            stringResource(R.string.review_no_photo),
            style = AvenType.caption,
            color = AvenTheme.colors.onSurfaceVariant,
        )
        return
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
        shown.forEach { (weeks, bitmap) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(3f / 4f)
                        .clip(RoundedCornerShape(AvenRadius.md))
                        .background(AvenTheme.colors.surfaceContainerHigh)
                        .clickable(onClick = onOpenPhotos),
                ) {
                    bitmap?.let {
                        Image(
                            it.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                }
                Text(
                    if (weeks == 0) stringResource(R.string.review_photo_this_monday) else stringResource(R.string.review_photo_weeks_before, weeks),
                    style = AvenType.caption,
                    color = AvenTheme.colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * The photo of each compared Monday — this one, and 1, 4 and 8 weeks before — with the weigh-in
 * rule (Monday to Wednesday, else the week before), or null when none was taken.
 */
internal fun reviewPhotoWeeks(monday: LocalDate, photoDays: List<LocalDate>): List<Pair<Int, LocalDate?>> =
    listOf(0, 1, 4, 8).map { weeks ->
        weeks to WeeklyReviewCalculator.mondayDay(photoDays, monday.minusWeeks(weeks.toLong()))
    }

private fun mondayLabel(iso: String): String =
    LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("d MMM", LocaleFormat.displayLocale()))

private fun longDate(iso: String): String =
    LocalDate.parse(iso).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(LocaleFormat.displayLocale()))
