package app.chompass.services.opengym

import app.chompass.data.OpenGymRepository
import app.chompass.models.WeightEntry
import java.time.Instant
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Exercise families and their intensity, in METs from the Compendium of Physical
 * Activities (code in brackets), each meant over the exercise's whole block: the
 * sets and the rest between them, as the Compendium measures resistance training.
 */
enum class ExerciseKind(val met: Double, val defaultRestSeconds: Double) {
    /** Squat, deadlift and other heavy lower-body or full-body barbell lifts [02052]. */
    HEAVY(5.0, 150.0),
    /** Olympic lifts, powerlifting-style vigorous effort [02050]. */
    OLYMPIC(6.0, 150.0),
    /** Machines, dumbbells, cables: multiple exercises, 8–15 reps [02054]. */
    STRENGTH(3.5, 90.0),
    /** Push-ups, pull-ups, dips at body weight, moderate effort [02022]. */
    CALISTHENICS(3.8, 75.0),
    /** Jumps, burpees, combat drills, vigorous effort [02020]. */
    PLYOMETRIC(8.0, 60.0),
    /** Abs and holds: crunches, planks, light effort [02024]. */
    CORE(2.8, 45.0),
    /** Stretching, mobility, warm-up circles [02101]. */
    MOBILITY(2.3, 15.0),
    /** Hatha yoga [02150]. */
    YOGA(2.5, 15.0),
    /** Pilates [02105]. */
    PILATES(3.0, 30.0),
    /** Treadmill, bike, rower without a logged speed [mid of 01–12 codes]. */
    CARDIO(7.0, 0.0),
}

/** One exercise of the detail sheet: full calculation, before the low-estimate percentage. */
data class ExerciseBurn(
    val info: ExerciseInfo,
    val kind: ExerciseKind,
    val sets: List<OpenGymSet>,
    val kcal: Double,
) {
    /** What the sheet shows: rounded to 5 kcal. */
    val roundedKcal: Int get() = WorkoutBurnEstimator.roundTo5(kcal)
}

/** The estimate for one workout. Totals are sums of the rounded lines the sheet shows. */
data class WorkoutBurn(
    val workout: OpenGymWorkout,
    val weightKg: Double,
    val exercises: List<ExerciseBurn>,
    /** Time between exercises not covered by any set or planned rest (setting up, moving). */
    val transitionSeconds: Long,
    val transitionKcal: Double,
) {
    val roundedTransitionKcal: Int get() = WorkoutBurnEstimator.roundTo5(transitionKcal)

    /** Full calculation (100 %), as the detail sheet adds it up. */
    val fullKcal: Int get() = exercises.sumOf { it.roundedKcal } + roundedTransitionKcal

    /** What the card adds: [percent] of the full calculation, rounded down to 5 kcal. */
    fun addedKcal(percent: Int): Int = WorkoutBurnEstimator.lowEstimate(fullKcal, percent)
}

/**
 * Per-exercise burn estimate for an OpenGym workout, without heart rate:
 *
 * 1. each exercise gets a family ([classify]) and so a MET;
 * 2. its block lasts reps × seconds per rep (tempo, else 3 s) plus the rest between
 *    sets (the routine's, else the family's default, capped at 5 min);
 * 3. blocks are scaled down when they add up to more than the real workout time;
 * 4. remaining real time is counted as light activity (setting up, moving between
 *    stations), up to [MAX_TRANSITION_SECONDS];
 * 5. kcal = (MET − 1) × kg × hours: net of resting burn, which the budget already
 *    counts, with the AvenCals weigh-in closest to the workout.
 */
object WorkoutBurnEstimator {

    const val SECONDS_PER_REP = 3.0
    const val MAX_REST_SECONDS = 300.0
    const val TRANSITION_MET = 2.0
    const val MAX_TRANSITION_SECONDS = 45 * 60L

    fun estimate(
        workout: OpenGymWorkout,
        weightKg: Double,
        lookup: (String) -> ExerciseInfo,
    ): WorkoutBurn {
        val kg = weightKg.coerceIn(30.0, 300.0)
        class Block(val info: ExerciseInfo, val kind: ExerciseKind, val entry: OpenGymEntry, val seconds: Double, val timedSeconds: Double, val timedKcal: Double)

        val blocks = workout.entries.map { entry ->
            val info = lookup(entry.exerciseId)
            val kind = classify(info, loaded = entry.sets.any { !it.isTimed && it.weightKg > 0 })
            val rest = entry.restSeconds?.coerceIn(0.0, MAX_REST_SECONDS) ?: kind.defaultRestSeconds
            val perRep = tempoSeconds(entry.tempo) ?: SECONDS_PER_REP
            val repSets = entry.sets.filterNot { it.isTimed }
            val work = repSets.sumOf { it.totalReps } * perRep
            val seconds = if (repSets.isEmpty()) 0.0 else work + rest * (repSets.size - 1) + rest * 0.5
            val timed = entry.sets.filter { it.isTimed }
            val timedSeconds = timed.sumOf { (it.minutes ?: 0.0).coerceAtLeast(0.0) * 60 }
            val timedKcal = timed.sumOf { set ->
                net(cardioMet(set.speedKmh, kind)) * kg * (set.minutes ?: 0.0).coerceAtLeast(0.0) / 60
            }
            Block(info, kind, entry, seconds, timedSeconds, timedKcal)
        }
        val duration = workout.durationSeconds.toDouble()
        val planned = blocks.sumOf { it.seconds + it.timedSeconds }
        val scale = if (planned > 0 && duration > 0) minOf(1.0, duration / planned) else 1.0

        val exercises = blocks.map { b ->
            val kcal = net(b.kind.met) * kg * b.seconds * scale / 3600 + b.timedKcal * scale
            ExerciseBurn(b.info, b.kind, b.entry.sets, kcal)
        }
        val transition = (duration - planned * scale).coerceAtLeast(0.0).toLong()
            .coerceAtMost(MAX_TRANSITION_SECONDS)
        val transitionKcal = net(TRANSITION_MET) * kg * transition / 3600
        return WorkoutBurn(workout, kg, exercises, transition, transitionKcal)
    }

    /** [percent] (clamped to the settings range) of [fullKcal], rounded down to 5 kcal. */
    fun lowEstimate(fullKcal: Int, percent: Int): Int {
        val p = OpenGymRepository.clampPercent(percent)
        return (floor(fullKcal.coerceAtLeast(0) * p / 100.0 / 5.0) * 5).toInt()
    }

    fun roundTo5(kcal: Double): Int = ((kcal.coerceAtLeast(0.0) / 5.0).roundToInt() * 5)

    /** The AvenCals weigh-in closest in time to [at] (before or after), else [fallbackKg]. */
    fun weightAt(entries: List<WeightEntry>, at: Instant, fallbackKg: Double?): Double? =
        entries.minByOrNull { abs(it.date.epochSecond - at.epochSecond) }?.weightKg ?: fallbackKg

    /** Seconds per rep from an OpenGym tempo (`4-0-1-0`, `x` = explosive ≈ 1 s), 1–12 s. */
    internal fun tempoSeconds(tempo: String?): Double? {
        val parts = tempo?.split('-')?.map { it.trim().lowercase() }?.filter { it.isNotEmpty() } ?: return null
        if (parts.isEmpty()) return null
        var total = 0.0
        for (p in parts) total += if (p == "x") 1.0 else p.toDoubleOrNull() ?: return null
        return if (total > 0) total.coerceIn(1.0, 12.0) else null
    }

    /** ACSM walking / running equations from the logged speed; the family's MET without one. */
    internal fun cardioMet(speedKmh: Double?, kind: ExerciseKind): Double {
        val base = if (kind == ExerciseKind.CARDIO) kind.met else ExerciseKind.CARDIO.met
        val v = speedKmh?.takeIf { it > 0 } ?: return base
        val metersPerMin = v * 1000 / 60
        val vo2 = if (v >= 7.5) 0.2 * metersPerMin + 3.5 else 0.1 * metersPerMin + 3.5
        return (vo2 / 3.5).coerceIn(2.0, 16.0)
    }

    private fun net(met: Double) = (met - 1.0).coerceAtLeast(0.0)

    private val HEAVY_EQUIPMENT = setOf("barbell", "olympic barbell", "trap bar", "smith machine", "sled machine")
    private val HEAVY_BODY_PARTS = setOf("upper legs", "back", "full body")
    private val HEAVY_NAME = Regex("squat|deadlift|soulev|hip thrust|leg press|presse|lunge|fente|clean|snatch|épaulé|arraché", RegexOption.IGNORE_CASE)
    private val LOADED_PULL_PUSH = Regex("traction|pull|chin|dip|muscle", RegexOption.IGNORE_CASE)
    private val MOBILITY_NAME = Regex("étir|etir|stretch|mobilit|rotation|cercle|circle|échauff|echauff|warm.?up", RegexOption.IGNORE_CASE)
    private val CORE_NAME = Regex("planche|plank|gainage|crunch|abdo|sit.?up|relevé de|dragon flag|hollow|leg raise|l-sit", RegexOption.IGNORE_CASE)
    private val CARDIO_NAME = Regex("course|running|\\brun\\b|jog|vélo|velo|bike|cycl|rameur|rower|ellipti|corde à sauter|jump rope|tapis|treadmill|marche|walk", RegexOption.IGNORE_CASE)
    private val PLYO_NAME = Regex("saut|jump|burpee|box|plyo", RegexOption.IGNORE_CASE)
    private val CALISTHENICS_NAME = Regex("traction|pull.?up|chin.?up|dips|pompe|push.?up|muscle.?up|australian", RegexOption.IGNORE_CASE)

    /**
     * Exercise family from the catalogue category, body part and equipment; for a
     * custom exercise (no category), from its name. A body-weight pull or dip done
     * with added load ([loaded]) counts as heavy, other loaded body-weight moves as
     * strength.
     */
    fun classify(info: ExerciseInfo, loaded: Boolean = false): ExerciseKind {
        val names = listOfNotNull(info.nameEn, info.nameFr).joinToString(" ")
        val base = when (info.category) {
            "olympic" -> ExerciseKind.OLYMPIC
            "cardio" -> ExerciseKind.CARDIO
            "plyometrics", "combat" -> ExerciseKind.PLYOMETRIC
            "stretching", "mobility", "rehab" -> ExerciseKind.MOBILITY
            "yoga" -> ExerciseKind.YOGA
            "pilates" -> ExerciseKind.PILATES
            "isometric" -> ExerciseKind.CORE
            "calisthenics" -> if (info.bodyPart == "waist") ExerciseKind.CORE else ExerciseKind.CALISTHENICS
            "strength" -> strengthKind(info, names)
            else -> guessFromName(info, names)
        }
        if (loaded && base == ExerciseKind.CALISTHENICS) {
            return if (LOADED_PULL_PUSH.containsMatchIn(names)) ExerciseKind.HEAVY else ExerciseKind.STRENGTH
        }
        return base
    }

    private fun strengthKind(info: ExerciseInfo, names: String): ExerciseKind = when {
        info.bodyPart == "cardio" -> ExerciseKind.CARDIO
        info.bodyPart == "waist" -> ExerciseKind.CORE
        info.equipment == "body weight" -> ExerciseKind.CALISTHENICS
        // Weighted pull-ups and dips: same family as a loaded body-weight pull or dip.
        info.equipment == "weighted" && LOADED_PULL_PUSH.containsMatchIn(names) -> ExerciseKind.HEAVY
        info.bodyPart in HEAVY_BODY_PARTS &&
            (info.equipment in HEAVY_EQUIPMENT || HEAVY_NAME.containsMatchIn(names)) -> ExerciseKind.HEAVY
        else -> ExerciseKind.STRENGTH
    }

    private fun guessFromName(info: ExerciseInfo, names: String): ExerciseKind = when {
        MOBILITY_NAME.containsMatchIn(names) -> ExerciseKind.MOBILITY
        CORE_NAME.containsMatchIn(names) -> ExerciseKind.CORE
        CARDIO_NAME.containsMatchIn(names) || info.bodyPart == "cardio" -> ExerciseKind.CARDIO
        PLYO_NAME.containsMatchIn(names) -> ExerciseKind.PLYOMETRIC
        CALISTHENICS_NAME.containsMatchIn(names) -> ExerciseKind.CALISTHENICS
        else -> strengthKind(info, names)
    }
}
