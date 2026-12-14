package app.chompass.services.opengym

import app.chompass.models.WeightEntry
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class OpenGymBodyweightTest {

    private val paris = ZoneId.of("Europe/Paris")
    private fun w(iso: String, kg: Double) = WeightEntry(date = Instant.parse(iso), weightKg = kg)
    private fun rows(json: String) = Json.parseToJsonElement(json)

    private fun summary(out: kotlinx.serialization.json.JsonArray?) =
        out?.map { (it as JsonObject).let { o -> o["d"]!!.jsonPrimitive.content to o["w"]!!.jsonPrimitive.content.toDouble() } }

    @Test
    fun `adds missing days, one row per day with its last weigh-in`() {
        val current = rows("""[{"d":"2026-10-19","w":74.3,"t":1}]""")
        val out = OpenGymBodyweight.merge(
            current,
            listOf(
                w("2026-12-13T06:30:00Z", 78.42),
                w("2026-12-13T20:00:00Z", 78.86), // later the same day: wins
                w("2026-12-14T06:30:00Z", 78.04),
            ),
            paris,
        )
        assertThat(summary(out)).containsExactly(
            "2026-10-19" to 74.3,
            "2026-12-13" to 78.9,
            "2026-12-14" to 78.0,
        ).inOrder()
        val added = out!![2] as JsonObject
        assertThat(added["t"]!!.jsonPrimitive.content.toLong()).isEqualTo(Instant.parse("2026-12-14T06:30:00Z").toEpochMilli())
    }

    @Test
    fun `AvenCals wins on a shared day, other OpenGym rows stay`() {
        val current = rows("""[{"d":"2024-12-18","w":72,"t":1},{"d":"2026-12-14","w":74.3,"t":2,"note":"x"}]""")
        val out = OpenGymBodyweight.merge(current, listOf(w("2026-12-14T06:30:00Z", 78.0)), paris)!!
        assertThat(summary(out)).containsExactly("2024-12-18" to 72.0, "2026-12-14" to 78.0).inOrder()
        // Other fields of the replaced row are kept.
        assertThat((out[1] as JsonObject)["note"]!!.jsonPrimitive.content).isEqualTo("x")
    }

    @Test
    fun `nothing to send when OpenGym already agrees`() {
        val current = rows("""[{"d":"2026-12-14","w":78.0,"t":2}]""")
        assertThat(OpenGymBodyweight.merge(current, listOf(w("2026-12-14T06:30:00Z", 78.02)), paris)).isNull()
        assertThat(OpenGymBodyweight.merge(current, emptyList(), paris)).isNull()
    }

    @Test
    fun `no body weight in the document means the token cannot see it`() {
        assertThat(OpenGymBodyweight.merge(null, listOf(w("2026-12-14T06:30:00Z", 78.0)), paris)).isNull()
    }

    @Test
    fun `the day follows the device time zone`() {
        // 23:30 UTC on the 13th is already the 14th in Paris.
        val out = OpenGymBodyweight.merge(rows("[]"), listOf(w("2026-12-13T23:30:00Z", 78.0)), paris)
        assertThat(summary(out)).containsExactly("2026-12-14" to 78.0)
    }
}
