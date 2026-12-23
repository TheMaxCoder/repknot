package com.repknot.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Count
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.json.*

internal suspend fun SupabaseClient.page(table: String, columns: String, offset: Long): Pair<String, Long?> {
    val result = from(table).select(Columns.raw(columns)) {
        count(Count.EXACT)
        order("id", Order.ASCENDING)
        range(offset, offset + 249)
    }
    return result.data to result.countOrNull()
}

// The server can cap a page below our requested size. A short page is not an end marker.
private suspend fun pages(fetch: suspend (Long) -> Pair<String, Long?>): List<JsonObject> {
    val rows = mutableListOf<JsonObject>()
    var total: Long? = null
    var last = ""
    do {
        val (body, count) = fetch(rows.size.toLong())
        check(count != null && (total == null || count == total)) { "Missing or changing download count" }
        total = count
        val page = codec.parseToJsonElement(body).jsonArray
        check(page.isNotEmpty() || count == 0L) { "Incomplete download page" }
        for (value in page) {
            val row = value.jsonObject
            val id = row.getValue("id").jsonPrimitive.content
            check(id > last) { "Overlapping download pages" }
            last = id
            rows.add(row)
        }
        check(rows.size <= count) { "Excess download rows" }
    } while (rows.size.toLong() != total)
    return rows
}

// Offset pagination can skip a row when a simultaneous insert and delete leave the
// count unchanged. Before replacing local rows, recheck multi-page snapshots.
internal suspend fun completeRows(fetch: suspend (Long) -> Pair<String, Long?>): List<JsonObject> {
    var multiple = false
    val rows = pages { offset ->
        if (offset > 0) multiple = true
        fetch(offset)
    }
    if (multiple) check(rows == pages(fetch)) { "Data changed during download" }
    return rows
}

/** The embedded rows under [name], checked against the server's count of them under [counts]. */
internal fun JsonObject.children(name: String, counts: String): JsonArray {
    val rows = getValue(name).jsonArray
    val expected = getValue(counts).jsonArray.single().jsonObject.getValue("count").jsonPrimitive.int
    check(rows.size == expected && rows.map { it.jsonObject.getValue("id") }.toSet().size == expected) {
        "Incomplete download details"
    }
    return rows
}

internal suspend fun SessionDao.refreshHistory(fetch: suspend (Long) -> Pair<String, Long?>) {
    val sessions = completeRows(fetch).map { row ->
        for (exercise in row.children("exercises", "exercise_count")) {
            exercise.jsonObject.children("sets", "set_count")
        }
        codec.decodeFromJsonElement<ServerSession>(row)
    }
    replaceCache(sessions)
}
