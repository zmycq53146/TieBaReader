package com.tiebareader.app.core.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.tiebareader.app.core.model.ImageContent
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

private const val SHARE_DIR = "shared_media"
private const val CACHE_MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000
private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36"

object MediaShare {
    suspend fun shareImage(
        context: Context,
        client: OkHttpClient,
        image: ImageContent,
        url: String? = image.bestUrl,
    ): Boolean {
        val file = prepareShareFile(context, client, image, url) ?: return false
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeTypeOf(file, image.isAnimated)
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(context.contentResolver, file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "分享图片").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        return true
    }

    suspend fun downloadBytes(client: OkHttpClient, url: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                response.body.bytes()
            }
        }.getOrNull()
    }

    suspend fun prepareShareFile(
        context: Context,
        client: OkHttpClient,
        image: ImageContent,
        url: String? = image.bestUrl,
    ): File? {
        val sourceUrl = url?.takeIf { it.isNotBlank() } ?: return null
        val dir = File(context.cacheDir, SHARE_DIR).apply { mkdirs() }
        cleanupOldFiles(dir)

        val hash = md5(sourceUrl)
        dir.listFiles()?.firstOrNull { it.name.startsWith("$hash.") && it.length() > 0 }?.let { return it }

        val bytes = downloadBytes(client, sourceUrl) ?: return null
        val extension = extensionOf(bytes, image.isAnimated, sourceUrl)
        val target = File(dir, "$hash.$extension")
        withContext(Dispatchers.IO) {
            val temp = File(dir, "$hash.tmp")
            temp.writeBytes(bytes)
            if (!temp.renameTo(target)) {
                target.writeBytes(bytes)
                temp.delete()
            }
        }
        return target
    }

    fun prepareCacheDir(context: Context): File {
        val dir = File(context.cacheDir, SHARE_DIR).apply { mkdirs() }
        cleanupOldFiles(dir)
        return dir
    }

    fun shareFiles(context: Context, files: List<File>, mimeType: String, title: String) {
        if (files.isEmpty()) return
        val authority = "${context.packageName}.fileprovider"
        val uris = files.map { FileProvider.getUriForFile(context, authority, it) }
        val clip = ClipData.newUri(context.contentResolver, files.first().name, uris.first())
        uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uris.first())
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            }
        }.apply {
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = clip
            },
        )
    }

    fun clearSharedCache(context: Context) {
        runCatching { File(context.cacheDir, SHARE_DIR).deleteRecursively() }
    }

    fun sharedCacheSize(context: Context): Long = runCatching {
        File(context.cacheDir, SHARE_DIR)
            .walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }.getOrDefault(0L)

    fun mimeTypeOf(file: File, animated: Boolean): String = when (file.extension.lowercase()) {
        "gif" -> "image/gif"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "jpg", "jpeg" -> "image/jpeg"
        else -> if (animated) "image/gif" else "image/*"
    }

    fun mimeTypeOf(extension: String): String = when (extension.lowercase()) {
        "gif" -> "image/gif"
        "png" -> "image/png"
        "webp" -> "image/webp"
        else -> "image/jpeg"
    }

    fun extensionOf(bytes: ByteArray, animated: Boolean, url: String): String {
        if (bytes.size >= 12) {
            if (bytes[0] == 0x47.toByte() && bytes[1] == 0x49.toByte() && bytes[2] == 0x46.toByte()) return "gif"
            if (bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte()) return "png"
            if (bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()) return "jpg"
            if (bytes[0] == 0x52.toByte() && bytes[1] == 0x49.toByte() &&
                bytes[2] == 0x46.toByte() && bytes[3] == 0x46.toByte()
            ) {
                return "webp"
            }
        }
        if (animated) return "gif"
        return when (url.substringBefore('?').substringAfterLast('.', "").lowercase()) {
            "png" -> "png"
            "webp" -> "webp"
            "gif" -> "gif"
            "jpeg", "jpg" -> "jpg"
            else -> "jpg"
        }
    }

    private fun cleanupOldFiles(dir: File) {
        val cutoff = System.currentTimeMillis() - CACHE_MAX_AGE_MS
        runCatching {
            dir.listFiles()?.forEach { file ->
                if (file.lastModified() < cutoff) file.delete()
            }
        }
    }

    private fun md5(text: String): String =
        MessageDigest.getInstance("MD5").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
}
