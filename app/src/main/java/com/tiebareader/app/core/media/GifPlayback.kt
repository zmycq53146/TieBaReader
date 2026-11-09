package com.tiebareader.app.core.media

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.tiebareader.app.core.data.AppSettings
import com.tiebareader.app.core.model.GifPolicy
import com.tiebareader.app.core.model.ImageContent
import com.tiebareader.app.core.model.ImageQuality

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

fun canPlayGif(context: Context, settings: AppSettings, image: ImageContent): Boolean {
    if (!image.isAnimated) return false
    val url = gifUrlOf(image) ?: return false
    return canPlayGif(
        isAnimated = true,
        hasUrl = url.isNotBlank(),
        cached = GifMemoryCache.contains(url),
        policy = settings.gifPolicy,
        dataSaver = settings.dataSaver,
        imageQuality = settings.imageQuality,
        onWifi = isOnWifi(context),
    )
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
