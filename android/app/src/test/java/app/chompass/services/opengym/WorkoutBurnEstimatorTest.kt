package app.chompass.services.opengym

import app.chompass.models.WeightEntry
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Test
import java.io.File
import java.time.Instant
import java.util.Locale

class WorkoutBurnEstimatorTest {

    private val catalogue: OpenGymCatalogue by lazy {
        File("src/main/assets/${OpenGymCatalogue.ASSET}").inputStream().use(OpenGymCatalogue::parse)
    }

    /** Latest session of four real programs, anonymised (names, ids, dates, notes removed). */
    private val sample: JsonObject by lazy {
        Json.parseToJsonElement(
            javaClass.getResourceAsStream("/opengym/workouts-sample.json")!!.bufferedReader().readText(),
        ).jsonObject
    }

    private fun burns(kg: Double = 78.0): Map<String, WorkoutBurn> {
        val custom = OpenGymWorkouts.customExercises(sample)
        return OpenGymWorkouts.parse(sample).associate { w ->
            w.name to WorkoutBurnEstimator.estimate(w, kg) { catalogue.lookup(it, custom) }
        }
    }

    @Test
    fun `bundled catalogue loads every exercise with a name`() {
        assertThat(catalogue.size).isAtLeast(6000)
        val squat = catalogue.lookup("0043")
        assertThat(squat.nameEn).isNotEmpty()
        assertThat(squat.category).isNotNull()
        // Alias rows (variantOf upstream) carry their parent's fields under their own id.
        assertThat(catalogue.lookup("0004").category).isEqualTo("calisthenics")
    }

    @Test
    fun `lookup falls back to the custom exercise then to the id`() {
        val custom = mapOf("cx1" to OpenGymCustomExercise("cx1", "Pull-ups pyramide", "back", "body weight"))
        assertThat(catalogue.lookup("cx1", custom).nameEn).isEqualTo("Pull-ups pyramide")
        assertThat(catalogue.lookup("nope").nameEn).isEqualTo("nope")
    }

    @Test
    fun `display name follows the app language`() {
        val info = ExerciseInfo("1", "push-up", "pompe")
        assertThat(info.displayName(Locale.FRENCH)).isEqualTo("pompe")
        assertThat(info.displayName(Locale.ENGLISH)).isEqualTo("push-up")
        assertThat(ExerciseInfo("2", "plank").displayName(Locale.FRENCH)).isEqualTo("plank")
    }

    @Test
    fun `parser keeps finished workouts and done sets only`() {
        val state = Json.parseToJsonElement(
            """{"workouts":[
              {"id":"a","name":"A","start":1000,"end":3601000,"entries":[
                {"id":"0043","sets":[{"w":80,"r":8,"done":true},{"w":80,"r":8,"done":false}],"target":{"restSec":120,"tempo":"3-0-1-0"}},
                {"id":"0001","sets":[{"w":0,"r":10,"done":false}]},
                {"id":"x","sets":[{"min":10,"speed":9,"done":true}]},
                {"id":"d","sets":[{"w":30,"r":6,"done":true,"type":"dropset","drops":[{"w":10,"r":10}]}]}]},
              {"id":"live","name":"en cours","start":5000,"end":null,"entries":[]}
            ]}""",
        ).jsonObject
        val workouts = OpenGymWorkouts.parse(state)
        assertThat(workouts.map { it.id }).containsExactly("a")
        val w = workouts.single()
        assertThat(w.durationSeconds).isEqualTo(3600)
        assertThat(w.entries.map { it.exerciseId }).containsExactly("0043", "x", "d").inOrder()
        assertThat(w.entries[0].sets).hasSize(1)
        assertThat(w.entries[0].restSeconds).isEqualTo(120.0)
        assertThat(w.entries[0].tempo).isEqualTo("3-0-1-0")
        assertThat(w.entries[1].sets.single().isTimed).isTrue()
        assertThat(w.entries[2].sets.single().totalReps).isEqualTo(16)
        assertThat(w.doneSets).isEqualTo(3)
    }

    @Test
    fun `parser tolerates a missing or malformed document`() {
        assertThat(OpenGymWorkouts.parse(null)).isEmpty()
        assertThat(OpenGymWorkouts.parse(Json.parseToJsonElement("""{"workouts":"x"}""").jsonObject)).isEmpty()
        assertThat(OpenGymWorkouts.customExercises(null)).isEmpty()
    }

    @Test
    fun `classifier maps catalogue fields and guesses custom exercises from their name`() {
        fun k(name: String, cat: String? = null, bp: String? = null, eq: String? = null, loaded: Boolean = false) =
            WorkoutBurnEstimator.classify(ExerciseInfo("i", name, category = cat, bodyPart = bp, equipment = eq), loaded)
        assertThat(k("barbell full squat", "strength", "upper legs", "barbell")).isEqualTo(ExerciseKind.HEAVY)
        assertThat(k("lever leg extension", "strength", "upper legs", "leverage machine")).isEqualTo(ExerciseKind.STRENGTH)
        assertThat(k("cable seated row", "strength", "back", "cable")).isEqualTo(ExerciseKind.STRENGTH)
        assertThat(k("push-up", "calisthenics", "chest", "body weight")).isEqualTo(ExerciseKind.CALISTHENICS)
        assertThat(k("weighted pull-up", "calisthenics", "back", "body weight", loaded = true)).isEqualTo(ExerciseKind.HEAVY)
        assertThat(k("weighted tricep dips", "strength", "upper arms", "weighted")).isEqualTo(ExerciseKind.HEAVY)
        assertThat(k("air bike", "calisthenics", "waist", "body weight")).isEqualTo(ExerciseKind.CORE)
        assertThat(k("wrist circles", "mobility")).isEqualTo(ExerciseKind.MOBILITY)
        assertThat(k("power clean", "olympic")).isEqualTo(ExerciseKind.OLYMPIC)
        // Custom exercises: no category, the name decides.
        assertThat(k("Rotations des coudes", bp = "upper arms", eq = "body weight")).isEqualTo(ExerciseKind.MOBILITY)
        assertThat(k("Dragon Flag", bp = "waist")).isEqualTo(ExerciseKind.CORE)
        assertThat(k("Dips négatifs", bp = "chest", eq = "body weight")).isEqualTo(ExerciseKind.CALISTHENICS)
        assertThat(k("Dips négatifs", bp = "chest", eq = "body weight", loaded = true)).isEqualTo(ExerciseKind.HEAVY)
        assertThat(k("Supine press", bp = "chest", eq = "leverage machine")).isEqualTo(ExerciseKind.STRENGTH)
        assertThat(k("Course tapis")).isEqualTo(ExerciseKind.CARDIO)
    }

    @Test
    fun `tempo sets seconds per rep`() {
        assertThat(WorkoutBurnEstimator.tempoSeconds("4-0-1-0")).isEqualTo(5.0)
        assertThat(WorkoutBurnEstimator.tempoSeconds("3-1-x-1")).isEqualTo(6.0)
        assertThat(WorkoutBurnEstimator.tempoSeconds("lent")).isNull()
        assertThat(WorkoutBurnEstimator.tempoSeconds(null)).isNull()
        assertThat(WorkoutBurnEstimator.tempoSeconds("10-5-10-5")).isEqualTo(12.0)
    }

    @Test
    fun `low estimate is the percentage rounded down to 5 kcal`() {
        assertThat(WorkoutBurnEstimator.lowEstimate(350, 75)).isEqualTo(260)
        assertThat(WorkoutBurnEstimator.lowEstimate(285, 75)).isEqualTo(210)
        assertThat(WorkoutBurnEstimator.lowEstimate(350, 100)).isEqualTo(350)
        assertThat(WorkoutBurnEstimator.lowEstimate(350, 20)).isEqualTo(175) // clamped to 50 %
        assertThat(WorkoutBurnEstimator.lowEstimate(-10, 75)).isEqualTo(0)
    }

    @Test
    fun `weight is the closest AvenCals weigh-in, before or after`() {
        val at = Instant.parse("2026-12-10T18:00:00Z")
        val entries = listOf(
            WeightEntry(date = Instant.parse("2026-12-01T07:00:00Z"), weightKg = 77.0),
            WeightEntry(date = Instant.parse("2026-12-11T07:00:00Z"), weightKg = 78.2),
            WeightEntry(date = Instant.parse("2026-12-14T07:00:00Z"), weightKg = 78.9),
        )
        assertThat(WorkoutBurnEstimator.weightAt(entries, at, 70.0)).isEqualTo(78.2)
        assertThat(WorkoutBurnEstimator.weightAt(emptyList(), at, 70.0)).isEqualTo(70.0)
        assertThat(WorkoutBurnEstimator.weightAt(emptyList(), at, null)).isNull()
    }

    @Test
    fun `real programs land in the validated ranges at 78 kg`() {
        val b = burns()
        // Full calculation, then what the card adds at 75 %.
        fun check(name: String, full: IntRange, added: IntRange) {
            val burn = b.getValue(name)
            assertThat(burn.fullKcal).isIn(full)
            assertThat(burn.addedKcal(75)).isIn(added)
        }
        check("Haut du corps force", 240..300, 180..225)
        check("Bas du corps force", 240..300, 180..225)
        check("Bas du corps amplitude", 280..380, 210..285)
        check("Poids du corps", 260..340, 195..255)
    }

    @Test
    fun `detail lines add up to the total and are rounded to 5`() {
        b@ for (burn in burns().values) {
            assertThat(burn.exercises).isNotEmpty()
            assertThat(burn.fullKcal).isEqualTo(burn.exercises.sumOf { it.roundedKcal } + burn.roundedTransitionKcal)
            burn.exercises.forEach { assertThat(it.roundedKcal % 5).isEqualTo(0) }
            assertThat(burn.transitionSeconds).isAtMost(WorkoutBurnEstimator.MAX_TRANSITION_SECONDS)
        }
        // Heavy lifts weigh more than isolation work in the same session.
        val lower = burns().getValue("Bas du corps amplitude").exercises
        val squat = lower.first { it.kind == ExerciseKind.HEAVY }
        val machine = lower.first { it.kind == ExerciseKind.STRENGTH }
        assertThat(squat.kcal).isGreaterThan(machine.kcal)
    }

    @Test
    fun `burn scales with body weight`() {
        val light = burns(60.0).getValue("Bas du corps force").fullKcal
        val heavy = burns(90.0).getValue("Bas du corps force").fullKcal
        assertThat(heavy.toDouble() / light).isWithin(0.1).of(1.5)
    }

    @Test
    fun `timed cardio uses the logged speed`() {
        val start = Instant.parse("2026-12-10T18:00:00Z")
        val run = OpenGymWorkout(
            "r", "Course", start, start.plusSeconds(1800),
            listOf(OpenGymEntry("x", listOf(OpenGymSet(minutes = 30.0, speedKmh = 10.0)))),
        )
        val burn = WorkoutBurnEstimator.estimate(run, 70.0) { ExerciseInfo(it, "treadmill run", category = "cardio") }
        // ACSM running at 10 km/h ≈ 10.5 MET → (10.5 − 1) × 70 kg × 0.5 h ≈ 330 kcal.
        assertThat(burn.fullKcal).isIn(310..350)
        assertThat(burn.transitionSeconds).isEqualTo(0)
    }
}
