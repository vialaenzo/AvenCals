package app.chompass.data

import android.app.Application
import app.chompass.models.ManualActiveEntry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * Active burn sheet (design v3): « Défaire » puts a deleted entry back with
 * its id and on its row, a blank name takes the localized default, and the
 * creation time survives storage while older entries decode without one.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class ManualActiveRepositoryTest {
    private val day = LocalDate.parse("2026-12-12")

    /** The DataStore outlives a test in the same process: start each one empty. */
    private fun store(): PreferencesStore = PreferencesStore(RuntimeEnvironment.getApplication()).also {
        runBlocking { it.setManualActiveEntries(emptyList()) }
    }

    private fun entry(name: String, kcal: Int) =
        ManualActiveEntry.forDay(day, name, kcal, createdAtMillis = 1_765_000_000_000L)

    @Test
    fun `restore re-inserts with the same id at the former index`() = runBlocking {
        val prefs = store()
        val repo = ManualActiveRepository(prefs)
        val walk = entry("Walk", 180)
        val ride = entry("Ride", 320)
        val swim = entry("Swim", 250)
        listOf(walk, ride, swim).forEach { repo.add(it) }

        val index = repo.delete(ride.id)
        assertEquals(1, index)
        assertEquals(listOf(walk, swim), prefs.manualActiveEntries.first())

        repo.restore(ride, index)
        assertEquals(listOf(walk, ride, swim), prefs.manualActiveEntries.first())
    }

    @Test
    fun `restore is a no-op when the id is still there and appends without an index`() = runBlocking {
        val prefs = store()
        val repo = ManualActiveRepository(prefs)
        val walk = entry("Walk", 180)
        val ride = entry("Ride", 320)
        repo.add(walk)

        repo.restore(walk, 0)
        assertEquals(listOf(walk), prefs.manualActiveEntries.first())

        repo.restore(ride)
        assertEquals(listOf(walk, ride), prefs.manualActiveEntries.first())
    }

    @Test
    fun `delete of an unknown id returns -1`() = runBlocking {
        val prefs = store()
        assertEquals(-1, ManualActiveRepository(prefs).delete("missing"))
    }

    @Test
    fun `blank name takes the given default name`() = runBlocking {
        val prefs = store()
        val repo = ManualActiveRepository(prefs)
        val added = ManualActiveEntry.forDay(day, "   ", 200, defaultName = "Dépense active")
        assertEquals("Dépense active", added.name)
        repo.add(added)

        repo.update(added.id, "", 210, defaultName = "Dépense active")
        val stored = prefs.manualActiveEntries.first().single()
        assertEquals("Dépense active", stored.name)
        assertEquals(210, stored.calories)
        assertEquals("Walk", ManualActiveEntry.forDay(day, " Walk ", 10, defaultName = "Dépense active").name)
        assertEquals(ManualActiveEntry.FALLBACK_NAME, ManualActiveEntry.normalizedName("", ""))
    }

    @Test
    fun `creation time is stored and older entries decode without one`() = runBlocking {
        val prefs = store()
        val repo = ManualActiveRepository(prefs)
        val walk = entry("Walk", 180)
        repo.add(walk)
        assertEquals(1_765_000_000_000L, prefs.manualActiveEntries.first().single().createdAtMillis)

        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
        val legacy = json.decodeFromString(
            ManualActiveEntry.serializer(),
            """{"id":"a","date":"2026-12-01","name":"Walk","calories":180}""",
        )
        assertNull(legacy.createdAtMillis)
        // A null time is not written, so the stored shape of old entries is unchanged.
        assertFalse(json.encodeToString(ManualActiveEntry.serializer(), legacy).contains("createdAtMillis"))
    }
}
