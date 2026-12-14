package app.chompass.services.opengym

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import java.time.Instant

/** One finished OpenGym workout, as read from the token data document (`state.workouts`). */
data class OpenGymWorkout(
    val id: String,
    val name: String,
    val start: Instant,
    val end: Instant,
    val entries: List<OpenGymEntry>,
) {
    val durationSeconds: Long get() = (end.epochSecond - start.epochSecond).coerceAtLeast(0)

    /** Completed sets across all exercises (the card's « 22 séries »). */
    val doneSets: Int get() = entries.sumOf { it.sets.size }
}

/** One exercise of a workout: its catalogue (or custom) id and the sets actually done. */
data class OpenGymEntry(
    val exerciseId: String,
    val sets: List<OpenGymSet>,
    /** Planned rest between sets, when the routine set one. */
    val restSeconds: Double? = null,
    /** Tempo as written in OpenGym (`4-0-1-0`), when the routine set one. */
    val tempo: String? = null,
)

/** A done set: reps × load, plus drop-set reps; or a timed cardio block. */
data class OpenGymSet(
    val reps: Int = 0,
    val weightKg: Double = 0.0,
    val dropReps: Int = 0,
    val minutes: Double? = null,
    val speedKmh: Double? = null,
) {
    val isTimed: Boolean get() = minutes != null
    val totalReps: Int get() = reps + dropReps
}

/** A user-made exercise (`state.customEx`): same descriptive fields as the catalogue. */
data class OpenGymCustomExercise(
    val id: String,
    val name: String,
    val bodyPart: String?,
    val equipment: String?,
)

/** Reads workouts and custom exercises out of the OpenGym document. Lenient: bad rows are skipped. */
object OpenGymWorkouts {

    /** Finished workouts only (start and end set, end after start), oldest first. */
    fun parse(state: JsonObject?): List<OpenGymWorkout> {
        val rows = state?.get("workouts") as? JsonArray ?: return emptyList()
        return rows.mapNotNull { (it as? JsonObject)?.let(::parseWorkout) }.sortedBy { it.start }
    }

    fun customExercises(state: JsonObject?): Map<String, OpenGymCustomExercise> {
        val rows = state?.get("customEx") as? JsonArray ?: return emptyMap()
        return rows.mapNotNull { row ->
            val o = row as? JsonObject ?: return@mapNotNull null
            val id = o.string("id") ?: return@mapNotNull null
            OpenGymCustomExercise(id, o.string("n") ?: id, o.string("bp"), o.string("eq"))
        }.associateBy { it.id }
    }

    private fun parseWorkout(o: JsonObject): OpenGymWorkout? {
        val id = o.string("id") ?: return null
        val start = o.long("start") ?: return null
        val end = o.long("end") ?: return null
        if (end <= start) return null
        val entries = (o["entries"] as? JsonArray).orEmpty().mapNotNull { e ->
            val eo = e as? JsonObject ?: return@mapNotNull null
            val exId = eo.string("id") ?: return@mapNotNull null
            val target = eo["target"] as? JsonObject
            val sets = (eo["sets"] as? JsonArray).orEmpty().mapNotNull { s ->
                val so = s as? JsonObject ?: return@mapNotNull null
                if (so.bool("done") != true) return@mapNotNull null
                val drops = (so["drops"] as? JsonArray).orEmpty()
                    .sumOf { d -> ((d as? JsonObject)?.double("r") ?: 0.0).toInt() }
                OpenGymSet(
                    reps = (so.double("r") ?: 0.0).toInt().coerceAtLeast(0),
                    weightKg = (so.double("w") ?: 0.0).coerceAtLeast(0.0),
                    dropReps = drops.coerceAtLeast(0),
                    minutes = so.double("min"),
                    speedKmh = so.double("speed"),
                )
            }
            if (sets.isEmpty()) null
            else OpenGymEntry(exId, sets, target?.double("restSec"), target?.string("tempo"))
        }
        return OpenGymWorkout(
            id = id,
            name = o.string("name").orEmpty(),
            start = Instant.ofEpochMilli(start),
            end = Instant.ofEpochMilli(end),
            entries = entries,
        )
    }

    private fun JsonObject.prim(key: String): JsonPrimitive? = (this[key] as? JsonElement) as? JsonPrimitive
    private fun JsonObject.string(key: String): String? = prim(key)?.contentOrNull?.takeIf { it.isNotBlank() }
    private fun JsonObject.long(key: String): Long? = prim(key)?.let { it.longOrNull ?: it.doubleOrNull?.toLong() }
    private fun JsonObject.double(key: String): Double? = prim(key)?.doubleOrNull
    private fun JsonObject.bool(key: String): Boolean? = prim(key)?.booleanOrNull
}
