package com.tiebareader.app.core.media

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.tiebareader.app.core.data.AppSettings
import com.tiebareader.app.core.model.GifPolicy
import com.tiebareader.app.core.model.ImageContent
import com.tiebareader.app.core.model.ImageQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

fun gifUrlOf(image: ImageContent): String? {
    val original = image.originalUrl?.takeIf { it.isNotBlank() }
    val thumbnail = image.thumbnailUrl?.takeIf { it.isNotBlank() }
    if (original != null && original.contains(".gif", ignoreCase = true)) return original
    if (thumbnail != null && thumbnail.contains(".gif", ignoreCase = true)) return thumbnail
    return original ?: thumbnail
}

fun canPlayGif(
    isAnimated: Boolean,
    hasUrl: Boolean,
    cached: Boolean,
    policy: GifPolicy,
    dataSaver: Boolean,
    imageQuality: ImageQuality,
    onWifi: Boolean,
): Boolean {
    if (!isAnimated || !hasUrl) return false
    if (cached) return true
    if (dataSaver || imageQuality == ImageQuality.Saver) return false
    return when (policy) {
        GifPolicy.Always -> true
        GifPolicy.WifiOnly -> onWifi
        GifPolicy.Never -> false
    }
}

fun isAnimatedImage(image: ImageContent): Boolean =
    image.isAnimated || GifMemoryCache.isAnimated(gifUrlOf(image))

fun canPlayGif(context: Context, settings: AppSettings, image: ImageContent): Boolean {
    if (!isAnimatedImage(image)) return false
    val url = gifUrlOf(image) ?: return false
    return canPlayGif(
        isAnimated = true,
        hasUrl = url.isNotBlank(),
        cached = GifMemoryCache.isLoaded(url),
        policy = settings.gifPolicy,
        dataSaver = settings.dataSaver,
        imageQuality = settings.imageQuality,
        onWifi = isOnWifi(context),
    )
}

object GifTypeDetector {
    private val lock = Mutex()
    private val pending = mutableSetOf<String>()

    suspend fun detect(client: OkHttpClient, url: String?) {
        if (url.isNullOrBlank() || GifMemoryCache.isKnown(url)) return
        val started = lock.withLock { pending.add(url) }
        if (!started) return
        try {
            val mime = withContext(Dispatchers.IO) {
                runCatching {
                    val request = Request.Builder()
                        .url(url)
                        .head()
                        .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36")
                        .build()
                    client.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            response.header("Content-Type")?.substringBefore(';')?.trim()?.lowercase()
                        } else {
                            null
                        }
                    }
                }.getOrNull()
            }
            when {
                mime == "image/gif" -> GifMemoryCache.markAnimated(url)
                mime?.startsWith("image/") == true -> GifMemoryCache.markStatic(url)
            }
        } finally {
            lock.withLock { pending -= url }
        }
    }
}

fun isOnWifi(context: Context): Boolean {
    val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val capabilities = manager.activeNetwork?.let(manager::getNetworkCapabilities) ?: return false
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
}

fun shouldAutoPlayGif(context: Context, policy: GifPolicy): Boolean = when (policy) {
    GifPolicy.Always -> true
    GifPolicy.Never -> false
    GifPolicy.WifiOnly -> isOnWifi(context)
}
