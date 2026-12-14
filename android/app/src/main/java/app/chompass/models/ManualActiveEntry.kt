package app.chompass.models

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.util.UUID

/** User-logged active burn (walk/ride/etc.) without Health Connect. */
@Serializable
data class ManualActiveEntry(
    val id: String = UUID.randomUUID().toString(),
    /** ISO local date YYYY-MM-DD */
    val date: String,
    val name: String,
    val calories: Int,
    /**
     * When the entry was logged (epoch milliseconds), shown as the row's time.
     * Null for entries saved before the field existed: they show no time. The
     * JSON omits it while null and older builds ignore it (`ignoreUnknownKeys`).
     */
    val createdAtMillis: Long? = null,
    /**
     * Set when the burn is an OpenGym workout added from the Home card: the
     * workout it came from, so the card does not come back while the entry
     * exists and the row can open the workout's detail. Null for hand-logged burns.
     */
    val openGym: OpenGymLink? = null,
) {
    fun localDate(): LocalDate = LocalDate.parse(date)

    companion object {
        /**
         * Name stored when the user leaves it blank and the caller gives no
         * localized default (the UI passes « Dépense active » / "Active burn").
         */
        const val FALLBACK_NAME = "Active burn"

        /** [name] trimmed, or [defaultName] (then [FALLBACK_NAME]) when blank. */
        fun normalizedName(name: String, defaultName: String = FALLBACK_NAME): String =
            name.trim().ifEmpty { defaultName.trim().ifEmpty { FALLBACK_NAME } }

        fun forDay(
            date: LocalDate,
            name: String,
            calories: Int,
            defaultName: String = FALLBACK_NAME,
            createdAtMillis: Long = System.currentTimeMillis(),
        ): ManualActiveEntry =
            ManualActiveEntry(
                date = date.toString(),
                name = normalizedName(name, defaultName),
                calories = calories.coerceAtLeast(0),
                createdAtMillis = createdAtMillis,
            )
    }
}

/** Where an OpenGym-sourced [ManualActiveEntry] came from (sync wire: `opengym`). */
@Serializable
data class OpenGymLink(
    val workoutId: String,
    val startMillis: Long,
    val endMillis: Long,
    /** Completed sets, for the row and the detail header. */
    val sets: Int = 0,
    /** True once the user typed the total: « Revenir au calcul » clears it. */
    val manualTotal: Boolean = false,
)
