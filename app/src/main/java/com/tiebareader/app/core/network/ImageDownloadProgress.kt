package com.tiebareader.app.core.network

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.ForwardingSource
import okio.buffer

private const val PROGRESS_INTERVAL_MS = 100L

data class ImageDownloadProgress(
    val bytesRead: Long,
    val totalBytes: Long,
) {
    val fraction: Float?
        get() = if (totalBytes > 0L) {
            (bytesRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            null
        }
}

object ImageDownloadProgressTracker {
    const val HEADER = "X-Tieba-Image-Progress"

    private const val MAX_ENTRIES = 8
    private val _progress = MutableStateFlow<Map<String, ImageDownloadProgress>>(emptyMap())
    val progress: StateFlow<Map<String, ImageDownloadProgress>> = _progress.asStateFlow()

    fun update(key: String, bytesRead: Long, totalBytes: Long) {
        _progress.update { current ->
            val next = current + (key to ImageDownloadProgress(bytesRead, totalBytes))
            if (next.size <= MAX_ENTRIES) {
                next
            } else {
                next.entries.toList().takeLast(MAX_ENTRIES).associate { it.key to it.value }
            }
        }
    }

    fun clear(key: String) {
        _progress.update { it - key }
    }
}

class ImageDownloadProgressInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val key = request.header(ImageDownloadProgressTracker.HEADER) ?: return chain.proceed(request)
        val response = chain.proceed(
            request.newBuilder().removeHeader(ImageDownloadProgressTracker.HEADER).build(),
        )
        val body = response.body ?: return response
        val totalBytes = body.contentLength()
        var bytesRead = 0L
        var lastReportedAt = 0L
        val wrapped = object : ResponseBody() {
            override fun contentType(): MediaType? = body.contentType()
            override fun contentLength(): Long = body.contentLength()
            override fun source(): BufferedSource = object : ForwardingSource(body.source()) {
                override fun read(sink: Buffer, byteCount: Long): Long {
                    val read = super.read(sink, byteCount)
                    if (read == -1L) {
                        ImageDownloadProgressTracker.update(
                            key = key,
                            bytesRead = if (totalBytes > 0L) totalBytes else bytesRead,
                            totalBytes = totalBytes,
                        )
                    } else {
                        bytesRead += read
                        val now = System.currentTimeMillis()
                        if (now - lastReportedAt >= PROGRESS_INTERVAL_MS) {
                            lastReportedAt = now
                            ImageDownloadProgressTracker.update(key, bytesRead, totalBytes)
                        }
                    }
                    return read
                }
            }.buffer()
        }
        return response.newBuilder().body(wrapped).build()
    }
}
