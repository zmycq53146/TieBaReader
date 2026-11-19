package com.tiebareader.app.core.media

import android.content.Context
import coil3.SingletonImageLoader
import com.tiebareader.app.core.share.MediaShare
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 统一的图片缓存统计与清理入口，包含 Coil 磁盘/内存缓存、GIF 内存缓存和分享临时文件。 */
object ImageCacheManager {
    fun sizeBytes(context: Context): Long {
        val loader = SingletonImageLoader.get(context)
        val disk = runCatching { loader.diskCache?.size ?: 0L }.getOrDefault(0L)
        val memory = runCatching { loader.memoryCache?.size ?: 0L }.getOrDefault(0L)
        return disk + memory + GifMemoryCache.sizeBytes() + MediaShare.sharedCacheSize(context)
    }

    /** 返回清理是否成功（单个缓存清理失败不会中断其余清理）。 */
    suspend fun clear(context: Context): Boolean = withContext(Dispatchers.IO) {
        val loader = SingletonImageLoader.get(context.applicationContext)
        var ok = true
        if (!runCatching { loader.diskCache?.clear() }.isSuccess) ok = false
        if (!runCatching { loader.memoryCache?.clear() }.isSuccess) ok = false
        if (!runCatching { GifMemoryCache.clear() }.isSuccess) ok = false
        if (!runCatching { MediaShare.clearSharedCache(context.applicationContext) }.isSuccess) ok = false
        ok
    }
}
