package com.tiebareader.app.core.data

import com.tiebareader.app.core.model.ContentBlock
import com.tiebareader.app.core.model.Post
import com.tiebareader.app.core.model.ThreadSummary

private fun Collection<BlockEntity>.blockedUsers(): Set<Long> =
    filter { it.type == "user" }.mapNotNull { it.value.toLongOrNull() }.toSet()

private fun Collection<BlockEntity>.blockedForums(): Set<String> =
    filter { it.type == "forum" }.map { it.value.lowercase() }.toSet()

private fun Collection<BlockEntity>.blockedKeywords(): List<String> =
    filter { it.type == "keyword" }.map { it.value.lowercase() }

fun Collection<BlockEntity>.blocksThread(thread: ThreadSummary): Boolean {
    if (thread.author.id in blockedUsers()) return true
    if (!thread.forumName.isNullOrBlank() && thread.forumName.lowercase() in blockedForums()) return true
    val haystack = "${thread.title} ${thread.previewText}".lowercase()
    return blockedKeywords().any { haystack.contains(it) }
}

fun Collection<BlockEntity>.blocksPost(post: Post): Boolean {
    if (post.author.id in blockedUsers()) return true
    val text = post.blocks.joinToString(" ") { block ->
        when (block) {
            is ContentBlock.Text -> block.text
            is ContentBlock.Link -> block.text
            is ContentBlock.Mention -> block.name
            is ContentBlock.Emoticon -> block.name ?: block.code
            else -> ""
        }
    }.lowercase()
    return blockedKeywords().any { text.contains(it) }
}
