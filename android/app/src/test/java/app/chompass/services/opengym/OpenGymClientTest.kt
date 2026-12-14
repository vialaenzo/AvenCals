package app.chompass.services.opengym

import app.chompass.data.OpenGymRepository
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class OpenGymClientTest {
    private lateinit var server: MockWebServer
    private val client = OkHttpClient()
    private val token = "ogt_abc123"

    @Before fun setUp() {
        server = MockWebServer().apply { start() }
    }

    @After fun tearDown() {
        server.shutdown()
    }

    private val base get() = server.url("/").toString()

    @Test
    fun meReadsProfileAndScopes() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """{"user":{"id":"u1","name":"Sam"},"token":{"id":"t1","name":"AvenCals","scopes":{"workouts":"view","plans":"off","bodyweight":"apply","measurements":"off","notes":"off"},"exp":null}}""",
            ),
        )
        val account = OpenGymClient.me(base, token, allowInsecureHttp = false, client = client)
        assertEquals("Sam", account.profileName)
        assertEquals("AvenCals", account.tokenName)
        assertTrue(account.canReadWorkouts)
        assertTrue(account.canWriteBodyweight)
        assertNull(account.expiresAtMillis)
        val request = server.takeRequest()
        assertEquals("/api/token/me", request.path)
        assertEquals("Bearer $token", request.getHeader("Authorization"))
    }

    @Test
    fun viewOnlyBodyweightCannotWrite() {
        val account = OpenGymClient.parseAccount(
            """{"user":{"name":""},"token":{"name":"x","scopes":{"workouts":"view","bodyweight":"view"},"exp":1999999999000}}""",
        )
        assertTrue(account.canReadWorkouts)
        assertFalse(account.canWriteBodyweight)
        assertEquals(1999999999000L, account.expiresAtMillis)
    }

    @Test
    fun rejectedTokenIsReportedAsSuch() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":"token not accepted"}"""))
        try {
            OpenGymClient.me(base, token, allowInsecureHttp = false, client = client)
            fail("expected TokenRejected")
        } catch (e: OpenGymClient.Failure.TokenRejected) {
            // expected
        }
    }

    @Test
    fun dataReturnsStateAndRevision() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"state":{"workouts":[{"id":"w1"}],"bodyweight":[]},"rev":42,"wid":"abc"}"""))
        val snap = OpenGymClient.data(base, token, allowInsecureHttp = false, client = client)
        assertEquals(42, snap.rev)
        assertEquals("abc", snap.wid)
        assertTrue(snap.state!!.containsKey("workouts"))
    }

    @Test
    fun putSendsBaseRevisionAndReturnsTheNewOne() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"ok":true,"rev":43}"""))
        val base0 = OpenGymClient.Snapshot(state = null, rev = 42, wid = "abc")
        val state = buildJsonObject { put("targetW", 78) }
        val rev = OpenGymClient.put(base, token, state, base0, allowInsecureHttp = false, client = client)
        assertEquals(43, rev)
        val body = server.takeRequest().body.readUtf8()
        assertTrue(body, body.contains("\"baseRev\":42"))
        assertTrue(body, body.contains("\"baseWid\":\"abc\""))
    }

    @Test
    fun putConflictCarriesTheServersDocument() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(409).setBody("""{"error":"conflict","rev":44,"state":{"bodyweight":[]}}"""))
        try {
            OpenGymClient.put(base, token, buildJsonObject { }, OpenGymClient.Snapshot(null, 42, null), false, client)
            fail("expected Conflict")
        } catch (e: OpenGymClient.Failure.Conflict) {
            assertEquals(44, e.current.rev)
            assertTrue(e.current.state!!.containsKey("bodyweight"))
        }
    }

    @Test
    fun plainHttpToARemoteHostIsBlockedUnlessAllowed() = runBlocking {
        try {
            OpenGymClient.me("http://opengym.example.org", token, allowInsecureHttp = false, client = client)
            fail("expected InsecureHttp")
        } catch (e: OpenGymClient.Failure.InsecureHttp) {
            // expected
        }
    }

    @Test
    fun rootUrlNormalizesWhatPeopleType() {
        assertEquals("https://gym.example.org", OpenGymClient.rootUrl("gym.example.org/"))
        assertEquals("https://gym.example.org", OpenGymClient.rootUrl("  https://gym.example.org  "))
        assertEquals("http://192.168.1.5:8090", OpenGymClient.rootUrl("http://192.168.1.5:8090/"))
        assertNull(OpenGymClient.rootUrl("   "))
    }

    @Test
    fun lowEstimatePercentStaysOnTheGrid() {
        assertEquals(75, OpenGymRepository.clampPercent(75))
        assertEquals(50, OpenGymRepository.clampPercent(10))
        assertEquals(100, OpenGymRepository.clampPercent(140))
        assertEquals(80, OpenGymRepository.clampPercent(78))
    }

    @Test
    fun snapshotParsesWithoutState() {
        val snap = OpenGymClient.parseSnapshot("""{"state":null,"rev":0}""")
        assertNull(snap.state)
        assertEquals(0, snap.rev)
        assertNull(snap.wid)
        assertEquals("0", buildJsonObject { put("rev", snap.rev) }["rev"]!!.jsonPrimitive.content)
    }
}
