package app.chompass.services.opengym

import app.chompass.models.WeightEntry
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * AvenCals weigh-ins → OpenGym's body weight (`state.bodyweight`, rows
 * `{d: "YYYY-MM-DD", w: kg, t: epoch ms}`).
 *
 * One row per day: the day's last AvenCals weigh-in, to 0.1 kg. AvenCals wins
 * on a day both have (the scale is the source); days only OpenGym has are left
 * as they are, and nothing is ever removed there.
 */
object OpenGymBodyweight {

    /** Same weight when within this (OpenGym keeps one decimal). */
    private const val SAME_KG = 0.05

    /**
     * The `bodyweight` array to send, or null when there is nothing to change
     * (or the token cannot see body weight: [current] is not an array).
     */
    fun merge(current: JsonElement?, weights: List<WeightEntry>, zone: ZoneId): JsonArray? {
        val rows = (current as? JsonArray)?.toMutableList() ?: return null
        val days = weights
            .groupBy { it.date.atZone(zone).toLocalDate().toString() }
            .mapValues { (_, list) -> list.maxBy { it.date } }
            .toSortedMap()
        if (days.isEmpty()) return null

        val indexByDay = HashMap<String, Int>()
        rows.forEachIndexed { i, row ->
            val d = ((row as? JsonObject)?.get("d") as? JsonPrimitive)?.contentOrNull
            if (d != null && d !in indexByDay) indexByDay[d] = i
        }
        var changed = false
        var appended = false
        for ((day, entry) in days) {
            val kg = (entry.weightKg * 10).roundToInt() / 10.0
            val at = entry.date.toEpochMilli()
            val i = indexByDay[day]
            if (i == null) {
                rows += buildJsonObject { put("d", day); put("w", kg); put("t", at) }
                appended = true
                changed = true
                continue
            }
            val old = rows[i] as JsonObject
            val oldKg = (old["w"] as? JsonPrimitive)?.doubleOrNull
            if (oldKg != null && abs(oldKg - kg) < SAME_KG) continue
            rows[i] = JsonObject(old + mapOf("w" to JsonPrimitive(kg), "t" to JsonPrimitive(at)))
            changed = true
        }
        if (!changed) return null
        val out = if (appended) {
            rows.sortedWith(compareBy(nullsLast()) { ((it as? JsonObject)?.get("d") as? JsonPrimitive)?.contentOrNull })
        } else rows
        return JsonArray(out)
    }
}
