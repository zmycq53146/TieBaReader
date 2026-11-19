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

    private val animatedUrls = mutableSetOf<String>()
    private val loadedUrls = mutableSetOf<String>()
    private val staticUrls = mutableSetOf<String>()
    private val aspectRatios = mutableMapOf<String, Float>()

    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    fun get(url: String): ByteArray? = cache.get(url)

    fun contains(url: String): Boolean = cache.get(url) != null

    @Synchronized
    fun sizeBytes(): Long = cache.size().toLong()

    @Synchronized
    fun isAnimated(url: String?): Boolean =
        !url.isNullOrBlank() && (url in animatedUrls || cache.get(url) != null)

    @Synchronized
    fun isKnown(url: String?): Boolean =
        !url.isNullOrBlank() && (url in animatedUrls || url in staticUrls || cache.get(url) != null)

    @Synchronized
    fun isLoaded(url: String?): Boolean =
        !url.isNullOrBlank() && (url in loadedUrls || cache.get(url) != null)

    @Synchronized
    fun markLoaded(url: String) {
        if (url.isBlank()) return
        if (loadedUrls.add(url)) _version.value += 1
    }

    @Synchronized
    fun putAspect(url: String, aspect: Float) {
        if (url.isBlank() || aspect <= 0f) return
        aspectRatios[url] = aspect
    }

    @Synchronized
    fun getAspect(url: String?): Float? =
        if (url.isNullOrBlank()) null else aspectRatios[url]

    @Synchronized
    fun markAnimated(url: String, loaded: Boolean = false) {
        if (url.isBlank()) return
        val changed = animatedUrls.add(url)
        val loadChanged = loaded && loadedUrls.add(url)
        staticUrls -= url
        if (changed || loadChanged) _version.value += 1
    }

    @Synchronized
    fun markStatic(url: String) {
        if (url.isBlank() || url in animatedUrls) return
        if (staticUrls.add(url)) _version.value += 1
    }

    @Synchronized
    fun put(url: String, bytes: ByteArray) {
        if (url.isBlank() || bytes.isEmpty()) return
        cache.put(url, bytes)
        animatedUrls += url
        loadedUrls += url
        staticUrls -= url
        _version.value += 1
    }

    @Synchronized
    fun clear() {
        cache.evictAll()
        animatedUrls.clear()
        loadedUrls.clear()
        staticUrls.clear()
        aspectRatios.clear()
        _version.value += 1
    }
}
