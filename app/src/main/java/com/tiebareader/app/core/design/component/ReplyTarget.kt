package com.tiebareader.app.core.design.component

data class ReplyComposerTarget(
    val title: String,
    val hint: String? = null,
    val quoteAuthor: String? = null,
    val quoteText: String? = null,
    val allowImages: Boolean = false,
)

fun newFloorTarget(): ReplyComposerTarget = ReplyComposerTarget(
    title = "发一层楼",
    hint = "将作为本帖的新楼层发布",
    allowImages = true,
)

fun floorReplyTarget(
    floor: Int,
    author: String,
    quoteText: String?,
    quoteAuthor: String = author,
): ReplyComposerTarget = ReplyComposerTarget(
    title = "回复 $floor 楼 · @$author",
    hint = "将作为 $floor 楼的楼中楼显示",
    quoteAuthor = quoteAuthor,
    quoteText = quoteText,
    allowImages = false,
)

fun subpostReplyTarget(
    parentFloor: Int,
    author: String,
    quoteText: String?,
): ReplyComposerTarget = ReplyComposerTarget(
    title = "回复 @$author",
    hint = "将作为 $parentFloor 楼的楼中楼显示",
    quoteAuthor = author,
    quoteText = quoteText,
    allowImages = false,
)
