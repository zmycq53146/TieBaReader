package com.tiebareader.app.core.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.Log
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import com.tiebareader.app.core.design.component.staticImageDecoderFactory
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware

object ShareBitmap {
    const val MAX_SLICE_HEIGHT = 8192
    const val JPEG_QUALITY = 85

    suspend fun captureJpegs(layers: List<GraphicsLayer>): List<ByteArray> {
        val parts = mutableListOf<Bitmap>()
        for (layer in layers) {
            if (layer.size.width <= 0 || layer.size.height <= 0) continue
            val bitmap = runCatching { layer.toImageBitmap().asAndroidBitmap() }
                .onFailure { Log.e("ShareBitmap", "导出分享图失败", it) }
                .getOrNull() ?: continue
            if (bitmap.width <= 0 || bitmap.height <= 0) continue
            parts += softwareCopy(bitmap)
        }
        return withContext(Dispatchers.Default) { packJpegs(parts) }
    }

    fun softwareCopy(source: Bitmap): Bitmap {
        if (source.config == Bitmap.Config.HARDWARE) {
            return source.copy(Bitmap.Config.ARGB_8888, false) ?: error("无法复制图片")
        }
        val width = source.width.coerceAtLeast(1)
        val height = source.height.coerceAtLeast(1)
        val copy = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(copy)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(source, 0f, 0f, null)
        return copy
    }

    fun packJpegs(parts: List<Bitmap>, maxHeight: Int = MAX_SLICE_HEIGHT): List<ByteArray> {
        if (parts.isEmpty()) return emptyList()
        val slices = mutableListOf<ByteArray>()
        val bucket = mutableListOf<Bitmap>()
        var height = 0
        fun flush() {
            if (bucket.isEmpty()) return
            val stitched = stitch(bucket)
            bucket.forEach { bitmap ->
                if (!bitmap.isRecycled) bitmap.recycle()
            }
            bucket.clear()
            height = 0
            slices += jpeg(stitched)
            if (!stitched.isRecycled) stitched.recycle()
        }
        for (part in parts) {
            val fitted = fitHeight(part, maxHeight)
            if (height > 0 && height + fitted.height > maxHeight) flush()
            bucket += fitted
            height += fitted.height
        }
        flush()
        return slices
    }

    suspend fun writeJpegs(context: Context, jpegs: List<ByteArray>, baseName: String): List<File> =
        withContext(Dispatchers.IO) {
            val dir = MediaShare.prepareCacheDir(context)
            val stamp = System.currentTimeMillis()
            jpegs.mapIndexed { index, bytes ->
                val suffix = if (jpegs.size == 1) "" else "_${index + 1}"
                File(dir, "${baseName}_${stamp}$suffix.jpg").apply { writeBytes(bytes) }
            }
        }

    suspend fun saveJpegs(context: Context, jpegs: List<ByteArray>, baseName: String): Boolean {
        if (jpegs.isEmpty()) return false
        val stamp = System.currentTimeMillis()
        var ok = true
        jpegs.forEachIndexed { index, bytes ->
            val suffix = if (jpegs.size == 1) "" else "_${index + 1}"
            val saved = MediaSave.saveImage(
                context,
                bytes,
                "${baseName}_${stamp}$suffix.jpg",
                "image/jpeg",
            )
            if (!saved) ok = false
        }
        return ok
    }

    private fun fitHeight(bitmap: Bitmap, maxHeight: Int): Bitmap {
        if (bitmap.height in 1..maxHeight && bitmap.width > 0) return bitmap
        val scale = maxHeight.toFloat() / bitmap.height.coerceAtLeast(1)
        val width = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, width, maxHeight.coerceAtLeast(1), true)
        if (scaled !== bitmap && !bitmap.isRecycled) bitmap.recycle()
        return scaled
    }

    private fun stitch(parts: List<Bitmap>): Bitmap {
        val width = parts.maxOf { it.width }.coerceAtLeast(1)
        val height = parts.sumOf { it.height }.coerceAtLeast(1)
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        var top = 0f
        parts.forEach { part ->
            canvas.drawBitmap(part, 0f, top, paint)
            top += part.height
        }
        return out
    }

    private fun jpeg(bitmap: Bitmap): ByteArray {
        val stream = ByteArrayOutputStream()
        check(bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)) { "无法导出图片" }
        return stream.toByteArray()
    }
}

suspend fun prefetchShareImages(context: Context, urls: List<String>) {
    val distinct = urls.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    if (distinct.isEmpty()) return
    val loader = SingletonImageLoader.get(context)
    distinct.chunked(4).forEach { chunk ->
        coroutineScope {
            chunk.map { url ->
                async {
                    runCatching {
                        loader.execute(
                            ImageRequest.Builder(context)
                                .data(url)
                                .allowHardware(false)
                                .decoderFactory(staticImageDecoderFactory())
                                .build(),
                        )
                    }
                }
            }.awaitAll()
        }
    }
}
