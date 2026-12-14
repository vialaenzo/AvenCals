package app.chompass.services.opengym

import android.content.Context
import java.io.InputStream
import java.util.Locale

/** What the burn estimate and the detail sheet need to know about one exercise. */
data class ExerciseInfo(
    val id: String,
    val nameEn: String,
    val nameFr: String? = null,
    /** OpenGym category (`strength`, `calisthenics`, `cardio`…); null for a custom exercise. */
    val category: String? = null,
    val bodyPart: String? = null,
    val equipment: String? = null,
) {
    /** French name when the app runs in French and one exists, else the English one. */
    fun displayName(locale: Locale = Locale.getDefault()): String =
        if (locale.language == "fr" && !nameFr.isNullOrBlank()) nameFr else nameEn
}

/**
 * The bundled, text-only extract of the OpenGym catalogue
 * (`assets/opengym/opengym_exercises.tsv`, see third_party/opengym/SNAPSHOT.md).
 * ~6 500 rows, parsed once on first use.
 */
class OpenGymCatalogue internal constructor(private val rows: Map<String, ExerciseInfo>) {

    val size: Int get() = rows.size

    /** Catalogue exercise, else the workout's custom exercise, else just the id. */
    fun lookup(id: String, custom: Map<String, OpenGymCustomExercise> = emptyMap()): ExerciseInfo =
        rows[id]
            ?: custom[id]?.let { ExerciseInfo(it.id, it.name, bodyPart = it.bodyPart, equipment = it.equipment) }
            ?: ExerciseInfo(id, id)

    companion object {
        const val ASSET = "opengym/opengym_exercises.tsv"

        @Volatile private var cached: OpenGymCatalogue? = null

        /** Loads once per process (call off the main thread). */
        fun get(context: Context): OpenGymCatalogue =
            cached ?: synchronized(this) {
                cached ?: context.applicationContext.assets.open(ASSET).use(::parse).also { cached = it }
            }

        internal fun parse(input: InputStream): OpenGymCatalogue {
            val rows = HashMap<String, ExerciseInfo>(8192)
            input.bufferedReader(Charsets.UTF_8).useLines { lines ->
                val it = lines.iterator()
                if (!it.hasNext()) return@useLines
                val header = it.next().split('\t')
                val col = { name: String -> header.indexOf(name) }
                val iId = col("id"); val iCat = col("category"); val iBp = col("body_part")
                val iEq = col("equipment"); val iEn = col("name_en"); val iFr = col("name_fr")
                if (iId < 0 || iEn < 0) return@useLines
                while (it.hasNext()) {
                    val cells = it.next().split('\t')
                    fun cell(i: Int) = cells.getOrNull(i)?.takeIf { c -> c.isNotBlank() }
                    val id = cell(iId) ?: continue
                    rows[id] = ExerciseInfo(
                        id = id,
                        nameEn = cell(iEn) ?: id,
                        nameFr = cell(iFr),
                        category = cell(iCat),
                        bodyPart = cell(iBp),
                        equipment = cell(iEq),
                    )
                }
            }
            return OpenGymCatalogue(rows)
        }
    }
}
