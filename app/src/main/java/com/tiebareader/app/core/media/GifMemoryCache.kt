package com.tiebareader.app.core.media

import android.util.LruCache
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object GifMemoryCache {
    private const val MAX_BYTES = 32 * 1024 * 1024

    private val cache = object : LruCache<String, ByteArray>(MAX_BYTES) {
        override fun sizeOf(key: String, value: ByteArray): Int = value.size
    }

    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    fun get(url: String): ByteArray? = cache.get(url)

    fun contains(url: String): Boolean = cache.get(url) != null

    fun put(url: String, bytes: ByteArray) {
        if (url.isBlank() || bytes.isEmpty()) return
        cache.put(url, bytes)
        _version.value += 1
    }

    fun clear() {
        cache.evictAll()
        _version.value += 1
    }
}
