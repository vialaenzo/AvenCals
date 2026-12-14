package app.chompass.data

import android.app.Application
import android.content.Context
import app.chompass.services.opengym.OpenGymCatalogue
import app.chompass.services.opengym.OpenGymClient
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * Home card state (mockup proposition 1): a finished workout from yesterday or
 * today waits until « Ajouter » or « Ignorer »; adding makes it a linked burn,
 * deleting that burn brings the card back; only the session total is editable.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class OpenGymWorkoutRepositoryTest {

    private val now = Instant.parse("2026-12-14T20:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val catalogue by lazy {
        File("src/main/assets/${OpenGymCatalogue.ASSET}").inputStream().use(OpenGymCatalogue::parse)
    }

    private fun ms(iso: String) = Instant.parse(iso).toEpochMilli()

    /** Today 17:00–18:30, yesterday 18:00–19:00, three days ago (cached, not offered), one unfinished. */
    private val state = Json.parseToJsonElement(
        """{
          "workouts": [
            {"id":"old","name":"Ancienne","start":${ms("2026-12-11T17:00:00Z")},"end":${ms("2026-12-11T18:00:00Z")},
             "entries":[{"id":"0043","sets":[{"w":80,"r":8,"done":true}]}]},
            {"id":"yest","name":"Haut du corps","start":${ms("2026-12-13T18:00:00Z")},"end":${ms("2026-12-13T19:00:00Z")},
             "entries":[{"id":"0043","sets":[{"w":60,"r":10,"done":true},{"w":60,"r":10,"done":true}]}]},
            {"id":"today","name":"Jambes","start":${ms("2026-12-14T17:00:00Z")},"end":${ms("2026-12-14T18:30:00Z")},
             "entries":[
               {"id":"0043","sets":[{"w":80,"r":8,"done":true},{"w":80,"r":8,"done":true},{"w":80,"r":8,"done":true},{"w":80,"r":8,"done":true}],"target":{"restSec":150}},
               {"id":"cx1","sets":[{"w":0,"r":12,"done":true},{"w":0,"r":12,"done":true}]}]},
            {"id":"live","name":"En cours","start":${ms("2026-12-14T19:30:00Z")},"end":null,"entries":[]}
          ],
          "customEx": [{"id":"cx1","n":"Fentes marchées","bp":"upper legs","eq":"body weight"}]
        }""",
    ).jsonObject

    private class Env(val prefs: PreferencesStore, val openGym: OpenGymRepository, val manual: ManualActiveRepository)

    private fun env(connected: Boolean = true): Env = runBlocking {
        val app: Context = RuntimeEnvironment.getApplication()
        val prefs = PreferencesStore(app)
        prefs.setManualActiveEntries(emptyList())
        prefs.clearOpenGymLocalStateImpl()
        prefs.setOpenGymDetectWorkoutsImpl(true)
        prefs.setOpenGymLowEstimatePercentImpl(75)
        val keyStore = KeyStore(app, app.getSharedPreferences("opengym-test", Context.MODE_PRIVATE))
        if (connected) {
            keyStore.setOpenGymToken("ogt_test")
            prefs.setOpenGymBaseUrlImpl("https://gym.example.ts.net")
        } else {
            keyStore.setOpenGymToken(null)
            prefs.setOpenGymBaseUrlImpl("")
        }
        Env(prefs, OpenGymRepository(prefs, keyStore), ManualActiveRepository(prefs))
    }

    private var fetches = 0

    private fun repo(e: Env, fail: Boolean = false) = OpenGymWorkoutRepository(
        prefs = e.prefs,
        openGym = e.openGym,
        manualActive = e.manual,
        catalogue = { catalogue },
        fetchSnapshot = {
            fetches++
            if (fail) throw OpenGymClient.Failure.Unreachable(java.io.IOException("offline"))
            OpenGymClient.Snapshot(state, 3, null)
        },
        clock = clock,
    )

    @Test
    fun `refresh offers yesterday and today, newest first`() = runBlocking {
        val r = repo(env())
        assertNull(r.refresh())
        val pending = r.pending.first()
        assertEquals(listOf("today", "yest"), pending.map { it.workout.id })
        // Three days old: kept for the detail sheet, not offered.
        assertTrue(r.detected.first().any { it.workout.id == "old" })
        val today = pending.first()
        assertEquals(6, today.workout.doneSets) // 4 squat sets + 2 lunge sets
        assertTrue(today.calculatedKcal > 0)
        assertEquals(0, today.calculatedKcal % 5)
        assertFalse(today.manualTotal)
    }

    @Test
    fun `refresh is throttled and silent offline`() = runBlocking {
        val e = env()
        val r = repo(e)
        r.refresh()
        r.refresh()
        assertEquals(1, fetches)
        r.refresh(force = true)
        assertEquals(2, fetches)

        val offline = repo(e, fail = true)
        assertTrue(offline.refresh(force = true) is OpenGymClient.Failure.Unreachable)
        // The cache from the last good read stays: the card is still there.
        assertEquals(2, offline.pending.first().size)
    }

    @Test
    fun `nothing is offered or read when not connected or detection is off`() = runBlocking {
        val off = env(connected = false)
        val r = repo(off)
        r.refresh(force = true)
        assertEquals(0, fetches)
        assertTrue(r.pending.first().isEmpty())

        val e = env()
        val r2 = repo(e)
        r2.refresh()
        e.prefs.setOpenGymDetectWorkoutsImpl(false)
        assertTrue(r2.pending.first().isEmpty())
    }

    @Test
    fun `add links a burn on the workout day, deleting it brings the card back`() = runBlocking {
        val e = env()
        val r = repo(e)
        r.refresh()
        val yest = r.pending.first().first { it.workout.id == "yest" }
        r.add(yest, "Séance OpenGym")
        r.add(yest, "Séance OpenGym") // no duplicate

        val entries = e.manual.entries.first()
        assertEquals(1, entries.size)
        val entry = entries.single()
        assertEquals("2026-12-13", entry.date)
        assertEquals("Haut du corps", entry.name)
        assertEquals(yest.calculatedKcal, entry.calories)
        assertEquals("yest", entry.openGym!!.workoutId)
        assertEquals(2, entry.openGym!!.sets)
        assertEquals(ms("2026-12-13T19:00:00Z"), entry.createdAtMillis)
        assertEquals(listOf("today"), r.pending.first().map { it.workout.id })

        e.manual.delete(entry.id)
        assertEquals(listOf("today", "yest"), r.pending.first().map { it.workout.id })
    }

    @Test
    fun `ignore hides the card until undone`() = runBlocking {
        val e = env()
        val r = repo(e)
        r.refresh()
        r.ignore("today")
        assertEquals(listOf("yest"), r.pending.first().map { it.workout.id })
        assertTrue(r.detected.first().first { it.workout.id == "today" }.ignored)
        r.unignore("today")
        assertEquals(listOf("today", "yest"), r.pending.first().map { it.workout.id })
    }

    @Test
    fun `typed total wins over the calculation until reset`() = runBlocking {
        val e = env()
        val r = repo(e)
        r.refresh()
        val today = r.pending.first().first()
        r.setTotal(today, 240)
        val typed = r.pending.first().first()
        assertEquals(240, typed.kcal)
        assertTrue(typed.manualTotal)

        r.add(typed, "Séance OpenGym")
        val added = r.detected.first().first { it.workout.id == "today" }
        assertEquals(240, added.entry!!.calories)
        assertTrue(added.manualTotal)

        r.setTotal(added, null) // « Revenir au calcul »
        val reset = r.detected.first().first { it.workout.id == "today" }
        assertEquals(reset.calculatedKcal, reset.entry!!.calories)
        assertFalse(reset.manualTotal)
    }

    @Test
    fun `a new percentage moves untouched added burns only`() = runBlocking {
        val e = env()
        val r = repo(e)
        r.refresh()
        val (today, yest) = r.pending.first()
        r.add(today, "Séance OpenGym")
        r.setTotal(yest, 150)
        r.add(r.pending.first().single(), "Séance OpenGym")

        e.prefs.setOpenGymLowEstimatePercentImpl(100)
        r.recalculateAdded()
        val after = r.detected.first().associateBy { it.workout.id }
        assertEquals(after.getValue("today").burn.fullKcal, after.getValue("today").entry!!.calories)
        assertEquals(150, after.getValue("yest").entry!!.calories)
    }

    @Test
    fun `disconnect forgets the cache but keeps added burns`() = runBlocking {
        val e = env()
        val r = repo(e)
        r.refresh()
        r.add(r.pending.first().first(), "Séance OpenGym")
        e.openGym.disconnect()
        assertTrue(r.detected.first().isEmpty())
        assertEquals("", e.prefs.openGymWorkoutCacheImpl.first())
        assertNotNull(e.manual.entries.first().single().openGym)
    }
}
