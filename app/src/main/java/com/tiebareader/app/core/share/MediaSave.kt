package com.tiebareader.app.core.share

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object MediaSave {
    const val ALBUM_NAME = "TiebaReader"
    private val ALBUM_PATH = "${Environment.DIRECTORY_PICTURES}/$ALBUM_NAME"

    suspend fun saveImage(
        context: Context,
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveToMediaStore(context, bytes, fileName, mimeType)
            } else {
                saveToPublicPictures(context, bytes, fileName, mimeType)
            }
        }.getOrDefault(false)
    }

    private fun saveToMediaStore(
        context: Context,
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
    ): Boolean {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            put(MediaStore.Images.Media.RELATIVE_PATH, ALBUM_PATH)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        return try {
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: throw IllegalStateException("无法打开输出流")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            false
        }
    }

    private fun saveToPublicPictures(
        context: Context,
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
    ): Boolean {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            ALBUM_NAME,
        )
        if (!dir.exists() && !dir.mkdirs()) return false
        val file = uniqueFile(dir, fileName)
        file.writeBytes(bytes)
        MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(mimeType), null)
        return true
    }

    private fun uniqueFile(dir: File, fileName: String): File {
        val candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val base = fileName.substringBeforeLast('.', fileName)
        val extension = fileName.substringAfterLast('.', "")
        var index = 1
        while (true) {
            val suffix = if (extension.isBlank()) "" else ".$extension"
            val next = File(dir, "$base($index)$suffix")
            if (!next.exists()) return next
            index++
        }
    }
}
