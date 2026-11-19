package com.tiebareader.app.core.design

import com.tiebareader.app.core.model.ContentBlock
import com.tiebareader.app.core.model.TiebaEmoticon
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val timeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

fun formatCount(value: Int): String = when {
    value >= 100_000_000 -> "${(value / 100_000_000.0).formatOne()}亿"
    value >= 10_000 -> "${(value / 10_000.0).formatOne()}万"
    else -> value.toString()
}

private fun Double.formatOne(): String {
    val rounded = (this * 10).toInt() / 10.0
    return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> "${gb.formatSize()} GB"
        mb >= 1.0 -> "${mb.formatSize()} MB"
        kb >= 1.0 -> "${kb.formatSize()} KB"
        else -> "$bytes B"
    }
}

private fun Double.formatSize(): String {
    val rounded = kotlin.math.round(this * 10) / 10.0
    return if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString()
}

fun formatTime(epochSeconds: Long?): String {
    if (epochSeconds == null || epochSeconds <= 0) return ""
    val instant = Instant.ofEpochSecond(epochSeconds)
    val now = Instant.now()
    val seconds = now.epochSecond - epochSeconds
    return when {
        seconds in 0..59 -> "刚刚"
        seconds in 60..3599 -> "${seconds / 60} 分钟前"
        seconds in 3600..86_399 -> "${seconds / 3600} 小时前"
        seconds in 86_400..604_799 -> "${seconds / 86_400} 天前"
        else -> timeFormatter.format(instant.atZone(ZoneId.systemDefault()))
    }
}

fun displayForumName(name: String?): String {
    val clean = name.orEmpty().trim()
    if (clean.isEmpty()) return "贴吧"
    return if (clean.endsWith("吧")) clean else "$clean 吧".replace("  ", "")
}

fun threadLink(threadId: Long): String = "https://tieba.baidu.com/p/$threadId"

fun List<ContentBlock>.contentPreviewText(): String = joinToString(" ") { block ->
    when (block) {
        is ContentBlock.Text -> block.text
        is ContentBlock.Link -> block.text
        is ContentBlock.Mention -> "@${block.name}"
        is ContentBlock.Emoticon -> TiebaEmoticon.label(block)
        is ContentBlock.Image -> "[图片]"
        is ContentBlock.Video -> "[视频]"
        is ContentBlock.Voice -> "[语音]"
    }
}.replace(Regex("\\s+"), " ").trim()
