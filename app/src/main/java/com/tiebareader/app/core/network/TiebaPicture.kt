package com.tiebareader.app.core.network

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.tiebareader.app.core.model.Account

data class PreparedImage(
    val bytes: ByteArray,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val isAnimated: Boolean,
    val extension: String,
)

data class UploadedPicture(
    val picId: String,
    val width: Int,
    val height: Int,
)

object TiebaPictures {
    const val WATERMARK_NONE = 0
    const val WATERMARK_FORUM = 2

    private const val MAX_IMAGE_BYTES = 5 * 1024 * 1024
    private const val MAX_IMAGE_SIDE = 1600

    suspend fun uploadAll(
        client: TiebaClient,
        account: Account,
        forumName: String,
        context: Context,
        uris: List<Uri>,
        watermarkType: Int,
        onProgress: ((current: Int, total: Int) -> Unit)? = null,
    ): List<UploadedPicture> {
        if (uris.isEmpty()) return emptyList()
        val results = mutableListOf<UploadedPicture>()
        uris.forEachIndexed { index, uri ->
            onProgress?.invoke(index + 1, uris.size)
            val prepared = prepareImage(context, uri)
            results += client.uploadPicture(account, forumName, prepared, watermarkType)
        }
        return results
    }

    fun appendTags(content: String, pictures: List<UploadedPicture>): String {
        if (pictures.isEmpty()) return content
        val tags = pictures.joinToString("\n") { picture ->
            "#(pic,${picture.picId},${picture.width},${picture.height})"
        }
        val body = content.trimEnd()
        return if (body.isEmpty()) tags else "$body\n$tags"
    }

    suspend fun prepareImage(
        context: Context,
        uri: Uri,
        maxBytes: Int = MAX_IMAGE_BYTES,
    ): PreparedImage = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val original = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw TiebaException.Api(-1, "无法读取所选图片")
        val mime = resolver.getType(uri)?.lowercase(Locale.ROOT).orEmpty().ifBlank { sniffMime(original) }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(original, 0, original.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw TiebaException.Api(-1, "不支持的图片格式")
        }
        val isGif = mime == "image/gif"
        if (original.size <= maxBytes) {
            return@withContext PreparedImage(
                bytes = original,
                mimeType = mime.ifBlank { "image/jpeg" },
                width = bounds.outWidth,
                height = bounds.outHeight,
                isAnimated = isGif,
                extension = extensionFor(mime),
            )
        }
        if (isGif) {
            throw TiebaException.Api(-1, "GIF 图片过大（最大 5 MB）")
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight)
        }
        var bitmap = BitmapFactory.decodeByteArray(original, 0, original.size, decodeOptions)
            ?: throw TiebaException.Api(-1, "不支持的图片格式")
        val longestSide = maxOf(bitmap.width, bitmap.height)
        if (longestSide > MAX_IMAGE_SIDE) {
            val scale = MAX_IMAGE_SIDE.toFloat() / longestSide
            bitmap = Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        }

        var quality = 90
        var result: PreparedImage? = null
        while (result == null) {
            val output = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
            val bytes = output.toByteArray()
            if (bytes.size <= maxBytes) {
                result = PreparedImage(
                    bytes = bytes,
                    mimeType = "image/jpeg",
                    width = bitmap.width,
                    height = bitmap.height,
                    isAnimated = false,
                    extension = "jpg",
                )
            } else if (quality > 45) {
                quality -= 15
            } else {
                val scale = 0.75f
                bitmap = Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true,
                )
                quality = 80
                if (bitmap.width <= 320 || bitmap.height <= 320) {
                    throw TiebaException.Api(-1, "图片过大，请选择更小的图片")
                }
            }
        }
        return@withContext result
    }

    private fun sampleSizeFor(width: Int, height: Int): Int {
        var sampleSize = 1
        val longestSide = maxOf(width, height)
        while (longestSide / sampleSize > MAX_IMAGE_SIDE * 2) {
            sampleSize *= 2
        }
        return sampleSize
    }

    private fun sniffMime(bytes: ByteArray): String = when {
        bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() -> "image/jpeg"
        bytes.size >= 8 && bytes.copyOfRange(0, 8).contentEquals(PNG_HEADER) -> "image/png"
        bytes.size >= 6 && bytes.copyOfRange(0, 3).contentEquals("GIF".toByteArray()) -> "image/gif"
        bytes.size >= 12 &&
            bytes.copyOfRange(0, 4).contentEquals("RIFF".toByteArray()) &&
            bytes.copyOfRange(8, 12).contentEquals("WEBP".toByteArray()) -> "image/webp"
        else -> "image/jpeg"
    }

    private fun extensionFor(mime: String): String = when (mime) {
        "image/png" -> "png"
        "image/gif" -> "gif"
        "image/webp" -> "webp"
        else -> "jpg"
    }

    private val PNG_HEADER = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
    )
}
