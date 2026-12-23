package com.repknot.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/**
 * A loopback stand-in for the backend, so sync behaviour runs without the synthetic account:
 * sign-in, empty reference data, workout history, and `push_session` with the replay, receipt and
 * conflict order of the SQL function. It does not replace [SharedSessionIntegrationTest].
 */
class FakeBackend : AutoCloseable {
    private class Stored(var payload: JsonObject, var revision: Long, var clientRevision: Long, val number: Long) {
        val receipts = mutableMapOf<Long, Long>()
    }
    private val sessions = linkedMapOf<String, Stored>()
    private val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    /** The next push is saved, but its reply never reaches the phone. */
    @Volatile var loseNextReply = false
    /** Every push is refused, as the server refuses data it cannot store. */
    @Volatile var refuse = false

    init {
        thread(isDaemon = true) {
            while (!server.isClosed) {
                val socket = runCatching { server.accept() }.getOrNull() ?: continue
                thread(isDaemon = true) { runCatching { serve(socket) } }
            }
        }
    }

    suspend fun signedIn(): CloudAccount {
        val cloud = CloudAccount("http://127.0.0.1:${server.localPort}", "test-key")
        cloud.signIn("fake@example.com", "synthetic")
        withTimeout(10_000) { cloud.state.first { it is CloudState.SignedIn } }
        return cloud
    }

    /** Another writer changes the server's copy. */
    @Synchronized fun edit(id: String, notes: String) {
        val stored = sessions.getValue(id)
        stored.payload = JsonObject(stored.payload + ("notes" to JsonPrimitive(notes)))
        stored.revision++
    }

    @Synchronized fun has(id: String) = id in sessions

    private fun serve(socket: Socket) = socket.use {
        val input = it.getInputStream().buffered()
        fun line(): String {
            val bytes = java.io.ByteArrayOutputStream()
            while (true) { val byte = input.read(); if (byte < 0 || byte == '\n'.code) break; bytes.write(byte) }
            return bytes.toString("UTF-8").trimEnd('\r')
        }
        val path = line().split(' ')[1]
        var length = 0
        while (true) {
            val header = line()
            if (header.isEmpty()) break
            if (header.startsWith("content-length:", ignoreCase = true)) length = header.substringAfter(':').trim().toInt()
        }
        val body = ByteArray(length)
        var read = 0
        while (read < length) { val count = input.read(body, read, length - read); if (count < 0) break; read += count }
        val (status, response, range) = route(path.substringBefore('?'), body.decodeToString())
        val bytes = response.encodeToByteArray()
        it.getOutputStream().apply {
            write(("HTTP/1.1 $status x\r\nContent-Type: application/json\r\nContent-Range: $range\r\n" +
                "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n").encodeToByteArray())
            write(bytes)
            flush()
        }
    }

    @Synchronized private fun route(path: String, body: String): Triple<Int, String, String> = when {
        path == "/auth/v1/token" -> Triple(200, """{"access_token":"fake","refresh_token":"fake","token_type":"bearer","expires_in":3600,
            "user":{"id":"00000000-0000-4000-8000-000000000001","aud":"authenticated","email":"fake@example.com"}}""", "*/0")
        path == "/rest/v1/rpc/push_session" -> push(codec.parseToJsonElement(body).jsonObject)
        path == "/rest/v1/workout_sessions" -> Triple(200, JsonArray(sessions.values.map { snapshot(it, counts = true) }).toString(),
            if (sessions.isEmpty()) "*/0" else "0-${sessions.size - 1}/${sessions.size}")
        path.startsWith("/rest/") -> Triple(200, "[]", "*/0")
        else -> Triple(200, "{}", "*/0")
    }

    private fun push(params: JsonObject): Triple<Int, String, String> {
        if (refuse) return Triple(400, """{"code":"22023","message":"refused"}""", "*/0")
        val payload = params.getValue("payload").jsonObject
        val id = payload.getValue("id").jsonPrimitive.content
        val local = params.getValue("local_revision").jsonPrimitive.long
        val base = params["base_revision"]?.jsonPrimitive?.longOrNull
        val stored = sessions[id]
        fun reply(status: String, row: Stored?) = Triple(200, buildJsonObject {
            put("status", status); put("session", row?.let { snapshot(it, counts = false) } ?: JsonNull)
        }.toString(), "*/0")
        val row = if (stored == null) {
            if (base != null) return reply("conflict", null)
            Stored(payload, 1, local, sessions.size + 1L).also { sessions[id] = it }
        } else {
            if (stored.clientRevision >= local)
                return reply(if (stored.receipts[local] == stored.revision) "replay" else "conflict", stored)
            if (stored.revision != base) return reply("conflict", stored)
            stored.also { it.payload = payload; it.revision++; it.clientRevision = local }
        }
        row.receipts[local] = row.revision
        if (loseNextReply) { loseNextReply = false; return Triple(503, """{"message":"reply lost"}""", "*/0") }
        return reply("applied", row)
    }

    private fun snapshot(row: Stored, counts: Boolean): JsonObject {
        fun count(size: Int) = buildJsonArray { add(buildJsonObject { put("count", size) }) }
        val exercises = row.payload.getValue("exercises").jsonArray.map { it.jsonObject }.mapIndexed { index, exercise ->
            val sets = exercise.getValue("sets").jsonArray
            JsonObject(exercise - "exercise" + mapOf("position" to JsonPrimitive(index), "exercise_id" to exercise.getValue("exercise")) +
                if (counts) mapOf("set_count" to count(sets.size)) else emptyMap())
        }
        return JsonObject(row.payload + mapOf("revision" to JsonPrimitive(row.revision),
            "client_revision" to JsonPrimitive(row.clientRevision), "number" to JsonPrimitive(row.number),
            "source" to JsonPrimitive("android"), "exercises" to JsonArray(exercises)) +
            if (counts) mapOf("exercise_count" to count(exercises.size)) else emptyMap())
    }

    override fun close() = server.close()
}
