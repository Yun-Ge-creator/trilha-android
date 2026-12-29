package dev.community.dionative.data.remote

import dev.community.dionative.domain.model.CapturedApiCall
import dev.community.dionative.domain.model.ScrapedCourseSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

/**
 * In-memory reactive store feeding the hidden "Diagnóstico / Inspetor de API" screen
 * with real fetch/XHR calls and DOM scraper snapshots captured from authenticated DIO pages.
 */
class ApiInspectorBus {

    private val idGenerator = AtomicLong(1L)

    private val _capturedCalls = MutableStateFlow<List<CapturedApiCall>>(emptyList())
    val capturedCalls: StateFlow<List<CapturedApiCall>> = _capturedCalls.asStateFlow()

    private val _lastScrapedSnapshot = MutableStateFlow<ScrapedCourseSnapshot?>(null)
    val lastScrapedSnapshot: StateFlow<ScrapedCourseSnapshot?> = _lastScrapedSnapshot.asStateFlow()

    fun recordApiCall(
        method: String,
        url: String,
        statusCode: Int,
        responseBody: String,
        source: String
    ) {
        val entry = CapturedApiCall(
            id = idGenerator.getAndIncrement(),
            timestampEpochMs = System.currentTimeMillis(),
            method = method.uppercase(),
            url = url,
            statusCode = statusCode,
            responseBody = responseBody.take(MAX_BODY_CHARS),
            source = source
        )
        _capturedCalls.update { current ->
            (listOf(entry) + current).take(MAX_ENTRIES)
        }
    }

    fun recordScrapedSnapshot(snapshot: ScrapedCourseSnapshot) {
        _lastScrapedSnapshot.value = snapshot
    }

    fun clear() {
        _capturedCalls.value = emptyList()
    }

    companion object {
        private const val MAX_ENTRIES = 80
        private const val MAX_BODY_CHARS = 32_000
    }
}
