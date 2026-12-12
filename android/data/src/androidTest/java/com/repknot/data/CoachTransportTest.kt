package com.repknot.data

import androidx.test.platform.app.InstrumentationRegistry
import com.repknot.domain.ReviewSignal
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Only scripts/coach-eval/android_transport.py supplies the two ephemeral loopback ports. */
class CoachTransportTest {
    private fun http(port: Int, path: String, token: String? = null, body: JSONObject? = null): String {
        check(android.os.Build.HARDWARE in setOf("ranchu", "goldfish"))
        val url = URL("http://10.0.2.2:$port/$path")
        val connection = url.openConnection(Proxy.NO_PROXY) as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            connection.setRequestProperty("Connection", "close")
            if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toString().encodeToByteArray()) }
            }
            check(connection.responseCode in 200..299) { "$path returned ${connection.responseCode}" }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    @Test fun authenticatedDelivery() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.containsKey("authPort") && args.containsKey("apiPort"))
        val auth = requireNotNull(args.getString("authPort")).toInt()
        val api = requireNotNull(args.getString("apiPort")).toInt()
        val credentials = JSONObject().put("email", "${UUID.randomUUID()}@example.invalid")
            .put("password", UUID.randomUUID().toString())
        val session = JSONObject(http(auth, "signup", body = credentials))
        val owner = session.getJSONObject("user").getString("id")
        val token = session.getString("access_token")
        val exercise = "30000000-0000-4000-a000-000000000001"
        val prior = "10000000-0000-4000-a000-000000000001"
        val latest = "10000000-0000-4000-a000-000000000002"
        val day = LocalDate.of(2025, 3, 9)
        http(api, "exercises", token, JSONObject().put("id", exercise).put("slug", "example")
            .put("name", "Example").put("default_unit", "kg"))

        fun upload(id: String, date: LocalDate, reps: Int, expected: String): SessionSnapshot {
            val set = JSONObject().put("unit", "kg").put("load", 23).put("reps", reps)
            val lift = JSONObject().put("exercise", "example").put("planned_sets", 1).put("sets", JSONArray().put(set))
            val payload = JSONObject().put("id", id).put("title", "Example").put("performed_on", date.toString())
                .put("exercises", JSONArray().put(lift))
            val result = JSONObject(http(api, "rpc/push_session", token, JSONObject().put("payload", payload)
                .put("local_revision", 1).put("base_revision", JSONObject.NULL)))
            assertEquals(expected, result.getString("status"))
            val remote = codec.decodeFromString<ServerSession>(result.getJSONObject("session").toString())
            val row = SessionRow(remote.id, remote.performedOn, "Example", null, "pushed", 1, 1,
                remote.revision, null, remote.number, null, uploadRequested = true)
            return SessionSnapshot(row, remote.exerciseRows(), remote.setRows())
        }

        val archive = listOf(upload(prior, day.minusDays(5), 4, "applied"), upload(latest, day, 6, "applied"))
        val request = CoachRequest(1, owner, latest, "07832315123efc4c736db9f37672e05ea97283963d85ed07a5bf08d9ec4d25e3",
            UUID.randomUUID().toString(), 100, 200)
        fun ticket() = JSONObject().put("request_id", request.requestId)
        fun fetch() = Json.decodeFromString<List<CoachInboxRow>>(
            http(api, "coach_inbox?request_id=eq.${request.requestId}", token)
        ).single()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = context.noBackupFilesDir.resolve("${request.requestId}.json")
        fun open() = CoachReceiver(file) { coachSnapshot(archive, day).access(it, owner, owner, true, 110) }
        try {
            assertTrue(open().register(request))
            http(api, "coach_requests", token, ticket().put("body", JSONObject(Json.encodeToString(request))))
            assertNull(open().refresh(request) { fetch() })
            // Stand in for a publisher sharing this disposable owner's account.
            val evidence = CoachEvidence(exercise, "KG", "UP", listOf(prior, latest))
            val frame = Json.encodeToString(CoachProposal(request, evidence))
            http(api, "coach_results", token, ticket().put("frame", frame))
            assertEquals(Receipt.RECEIVED, open().refresh(request) { fetch() }?.receipt)
            assertEquals(ReviewSignal.UP, open().visible(request)?.signal)
            http(api, "coach_withdrawals", token, ticket())
            assertEquals(Receipt.REVOKED, open().refresh(request) { fetch() }?.receipt)
            assertNull(open().visible(request))
            upload(latest, day, 6, "replay")
            http(auth, "logout", token, JSONObject())
            Unit
        } finally {
            file.delete()
        }
    }
}
