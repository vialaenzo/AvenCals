package app.chompass.services.health

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.BasalMetabolicRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import app.chompass.services.review.RecoveryDay
import app.chompass.services.review.SleepSpan
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * AvenCals « Bilan »: the Health Connect reads only the weekly review needs — sleep and resting
 * heart rate over a date range (the dashboard's [HealthConnectReader.readDailyWellness] only looks
 * back from today), each night's bounds for bed and wake times, and the scale's basal metabolic
 * rate. Every read is skipped without its permission and returns nothing on failure.
 */
internal class WeeklyReviewHealthReader(
    private val client: () -> HealthConnectClient?,
    private val granted: suspend () -> Set<String>,
    private val sleepRead: String,
    private val restingHrRead: String,
    private val bmrRead: String,
) {
    suspend fun readRecoveryDays(from: LocalDate, toInclusive: LocalDate, zone: ZoneId): List<RecoveryDay> {
        val c = client() ?: return emptyList()
        val g = granted()
        val metrics = buildSet {
            if (sleepRead in g) add(SleepSessionRecord.SLEEP_DURATION_TOTAL)
            if (restingHrRead in g) add(RestingHeartRateRecord.BPM_AVG)
        }
        if (metrics.isEmpty()) return emptyList()
        val out = mutableListOf<RecoveryDay>()
        var day = from
        while (!day.isAfter(toInclusive)) {
            val start = day.atStartOfDay(zone).toInstant()
            val end = day.plusDays(1).atStartOfDay(zone).toInstant()
            val result = runCatching {
                c.aggregate(AggregateRequest(metrics = metrics, timeRangeFilter = TimeRangeFilter.between(start, end)))
            }.getOrNull()
            val sleep = result?.get(SleepSessionRecord.SLEEP_DURATION_TOTAL)?.toMinutes()?.toInt()?.takeIf { it > 0 }
            val hr = result?.get(RestingHeartRateRecord.BPM_AVG)?.toInt()?.takeIf { it > 0 }
            if (sleep != null || hr != null) out += RecoveryDay(day, sleep, hr)
            day = day.plusDays(1)
        }
        return out
    }

    suspend fun readSleepSpans(from: Instant, to: Instant): List<SleepSpan> {
        val c = client() ?: return emptyList()
        if (sleepRead !in granted()) return emptyList()
        val out = mutableListOf<SleepSpan>()
        var pageToken: String? = null
        do {
            val response = runCatching {
                c.readRecords(
                    ReadRecordsRequest(
                        recordType = SleepSessionRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(from, to),
                        pageToken = pageToken,
                    ),
                )
            }.getOrNull() ?: break
            response.records.mapTo(out) { SleepSpan(it.startTime, it.endTime) }
            pageToken = response.pageToken
        } while (pageToken != null)
        return out
    }

    /** Newest basal metabolic rate written in the window (by the scale app), kcal/day. */
    suspend fun readLatestBmr(from: Instant, to: Instant): Int? {
        val c = client() ?: return null
        if (bmrRead !in granted()) return null
        val records = runCatching {
            c.readRecords(
                ReadRecordsRequest(
                    recordType = BasalMetabolicRateRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(from, to),
                    ascendingOrder = false,
                    pageSize = 20,
                ),
            ).records
        }.getOrNull().orEmpty()
        return records.maxByOrNull { it.time }?.basalMetabolicRate?.inKilocaloriesPerDay
            ?.roundToInt()?.takeIf { it > 0 }
    }
}
