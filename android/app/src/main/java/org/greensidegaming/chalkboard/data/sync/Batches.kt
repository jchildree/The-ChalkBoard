package org.greensidegaming.chalkboard.data.sync

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import retrofit2.Response

// The server takes 500 entries per array and 1 MiB per body; stay under both.
private const val MAX_BATCH_COUNT = 500
private const val MAX_BATCH_BYTES = 900_000

/** Splits in order. Always returns at least one batch, so a pull with nothing to push still happens. */
fun <T> batches(items: List<T>, sizeOf: (T) -> Int): List<List<T>> {
    val out = mutableListOf(mutableListOf<T>())
    var bytes = 0
    for (item in items) {
        val size = sizeOf(item) + 1
        if (out.last().isNotEmpty() && (out.last().size == MAX_BATCH_COUNT || bytes + size > MAX_BATCH_BYTES)) {
            out.add(mutableListOf())
            bytes = 0
        }
        out.last().add(item)
        bytes += size
    }
    return out
}

inline fun <reified T> jsonBytes(value: T): Int = Json.encodeToString(value).toByteArray().size

/**
 * Sends one request per batch and returns the first failure, else the last response. Every request
 * must carry the same `since`: the last response then holds all the changes the earlier ones did.
 */
suspend fun <T, R> pushSized(items: List<T>, sizeOf: (T) -> Int, send: suspend (List<T>) -> Response<R>): Response<R> {
    val all = batches(items, sizeOf)
    for (batch in all.dropLast(1)) {
        val response = send(batch)
        if (!response.isSuccessful) return response
    }
    return send(all.last())
}

suspend inline fun <reified T, R> pushInBatches(items: List<T>, noinline send: suspend (List<T>) -> Response<R>): Response<R> =
    pushSized(items, { jsonBytes(it) }, send)
