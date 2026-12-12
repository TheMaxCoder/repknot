package com.repknot.data

import com.repknot.domain.ExerciseFinding
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import kotlinx.coroutines.delay
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Single-process prototype. Use a private non-backed-up file on an IO thread.
 * Access must sample local authorization, evidence and time, never a pre-fetch snapshot.
 * Storage failures propagate: don't show a cached result or acknowledge a failed write. */
internal class CoachReceiver(
    private val file: File,
    private val commit: (File, File) -> Unit = { temp, target ->
        Files.move(temp.toPath(), target.toPath(), ATOMIC_MOVE)
    },
    private val access: (CoachRequest) -> CoachAccess?,
) {
    private companion object {
        // A suspended fetch can outlive its receiver instance.
        val lock = Any()
    }

    fun register(request: CoachRequest): Boolean = transaction { slots ->
        val current = access(request)?.takeIf { it.request == request } ?: return@transaction false
        val pending = CoachSlot.pending(current) ?: return@transaction false
        if (slots.keys.any { it.account == request.account && it.requestId == request.requestId }) {
            return@transaction false
        }
        slots[request] = pending
        true
    }

    fun receive(request: CoachRequest, frame: String?) = update(request) { slot, current ->
        slot.receive(current, frame)
    }

    fun dismiss(request: CoachRequest) = update(request) { slot, current ->
        slot.dismiss(current)
    }

    fun withdraw(request: CoachRequest) = update(request) { slot, _ -> slot.withdraw(request) }

    fun visible(request: CoachRequest): ExerciseFinding? = transaction { slots ->
        val slot = slots[request] ?: return@transaction null
        val current = access(request)
        slots[request] = slot.reconcile(current)
        slot.visible(current)
    }

    /** Start at launch and restart after registration or clock/source changes.
     * Recompute deadlines after waking. Never hold the file lock while asleep. */
    suspend fun expireOffline(wait: suspend (Long) -> Unit = { delay(it) }) {
        while (true) {
            val seconds = reconcile() ?: return
            wait(seconds * 1000L)
        }
    }

    fun reconcile(): Long? = transaction { slots ->
        var earliest: Long? = null
        slots.replaceAll { request, slot ->
            val current = access(request)
            val next = slot.reconcile(current)
            if (current != null && next.ack?.receipt != Receipt.REVOKED) {
                earliest = minOf(earliest ?: Long.MAX_VALUE, request.expires - current.now)
            }
            next
        }
        earliest
    }

    /** Explicit sign-out/disable event, independent of a subsequent sign-in. */
    fun revokeAll() = transaction { slots ->
        slots.replaceAll { _, slot -> slot.reconcile(null) }
    }

    private fun update(
        request: CoachRequest,
        transition: (CoachSlot, CoachAccess) -> CoachSlot,
    ): CoachAck? = transaction { slots ->
        val current = access(request)?.takeIf { it.request == request && it.valid() }
        val slot = slots[request] ?: return@transaction null
        if (current == null) {
            slots[request] = slot.reconcile(null)
            return@transaction null
        }
        val next = transition(slot, current)
        slots[request] = next
        next.ack
    }

    private fun <T> transaction(block: (MutableMap<CoachRequest, CoachSlot>) -> T): T = synchronized(lock) {
        val saved = try {
            Json.decodeFromString<List<CoachSlot>>(Files.readAllBytes(file.toPath()).decodeToString())
        } catch (_: NoSuchFileException) {
            emptyList()
        }
        val slots = saved.associateByTo(linkedMapOf()) { it.request }
        check(slots.size == saved.size)
        val result = block(slots)
        val updated = slots.values.toList()
        if (updated != saved) {
            val temp = File.createTempFile("coach-", ".tmp", file.absoluteFile.parentFile)
            try {
                FileOutputStream(temp).use {
                    it.write(Json.encodeToString(updated).encodeToByteArray())
                    it.fd.sync()
                }
                commit(temp, file)
            } finally {
                temp.delete()
            }
        }
        result
    }
}
