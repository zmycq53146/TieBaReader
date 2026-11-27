package com.tiebareader.app.core.model

data class UserSummary(
    val id: Long = 0,
    val name: String = "",
    val displayName: String = "",
    val portraitUrl: String? = null,
    val level: Int = 0,
    val ipLocation: String? = null,
) {
    val resolvedName: String get() = displayName.ifBlank { name.ifBlank { if (id > 0) "用户$id" else "未知用户" } }
}

data class Forum(
    val id: Long = 0,
    val name: String = "",
    val displayName: String = "",
    val avatarUrl: String? = null,
    val memberCount: Int = 0,
    val threadCount: Int = 0,
    val introduction: String = "",
    val isFollowed: Boolean = false,
) {
    val title: String get() = displayName.ifBlank { name }
}

data class ForumLevel(
    val userLevel: Int = 0,
    val levelName: String = "",
    val isFollowed: Boolean = false,
)

data class ImageContent(
    val thumbnailUrl: String?,
    val originalUrl: String?,
    val width: Int = 0,
    val height: Int = 0,
    val isAnimated: Boolean = false,
) {
    val bestUrl: String? get() = originalUrl ?: thumbnailUrl
    val hasOriginal: Boolean
        get() = !originalUrl.isNullOrBlank() && (originalUrl != thumbnailUrl || isAnimated)
    val aspectRatio: Float
        get() = if (width > 0 && height > 0) width.toFloat() / height else 4f / 3f
}

sealed interface ContentBlock {
    data class Text(val text: String) : ContentBlock
    data class Link(val text: String, val url: String?) : ContentBlock
    data class Emoticon(
        val code: String,
        val name: String? = null,
        val imageUrl: String? = null,
    ) : ContentBlock
    data class Mention(val name: String, val uid: Long?) : ContentBlock
    data class Image(val content: ImageContent) : ContentBlock
    data class Video(val coverUrl: String?, val webUrl: String?) : ContentBlock
    data class Voice(val durationSeconds: Int) : ContentBlock
}

data class ThreadSummary(
    val id: Long,
    val forumId: Long? = null,
    val title: String,
    val author: UserSummary = UserSummary(),
    val forumName: String? = null,
    val forumAvatarUrl: String? = null,
    val replyCount: Int = 0,
    val viewCount: Int = 0,
    val likeCount: Int = 0,
    val firstPostId: ULong? = null,
    val createdAtEpochSeconds: Long? = null,
    val lastReplyAtEpochSeconds: Long? = null,
    val blocks: List<ContentBlock> = emptyList(),
    val isTop: Boolean = false,
    val isGood: Boolean = false,
    val hasVideo: Boolean = false,
) {
    val images: List<ImageContent> get() = blocks.mapNotNull { (it as? ContentBlock.Image)?.content }
    val previewText: String get() = blocks.joinToString(" ") { block ->
        when (block) {
            is ContentBlock.Text -> block.text
            is ContentBlock.Link -> block.text
            is ContentBlock.Mention -> "@${block.name}"
            is ContentBlock.Emoticon -> TiebaEmoticon.label(block)
            is ContentBlock.Voice -> "[语音]"
            is ContentBlock.Video -> "[视频]"
            is ContentBlock.Image -> ""
        }
    }.replace(Regex("\\s+"), " ").trim()
}

data class Post(
    val id: ULong,
    val threadId: Long,
    val floor: Int,
    val author: UserSummary,
    val ipLocation: String? = null,
    val createdAtEpochSeconds: Long? = null,
    val blocks: List<ContentBlock> = emptyList(),
    val subpostCount: Int = 0,
    val likeCount: Int = 0,
    val isLiked: Boolean = false,
    val previewSubposts: List<Subpost> = emptyList(),
) {
    val images: List<ImageContent> get() = blocks.mapNotNull { (it as? ContentBlock.Image)?.content }
}

enum class LikeObjectType(val protocolValue: Int) {
    Post(1),
    Subpost(2),
    Thread(3),
}

data class Subpost(
    val id: ULong,
    val floor: Int,
    val author: UserSummary,
    val ipLocation: String? = null,
    val createdAtEpochSeconds: Long? = null,
    val blocks: List<ContentBlock> = emptyList(),
    val likeCount: Int = 0,
    val isLiked: Boolean = false,
)

data class ThreadPage(
    val thread: ThreadSummary,
    val forum: Forum,
    val mainPost: Post?,
    val posts: List<Post>,
    val currentPage: Int,
    val totalPage: Int,
    val hasMore: Boolean,
    val isCollected: Boolean = false,
)

data class SubpostPage(
    val parentPost: Post,
    val subposts: List<Subpost>,
    val currentPage: Int,
    val totalPage: Int,
    val hasMore: Boolean,
)

data class ForumPage(
    val forum: Forum,
    val threads: List<ThreadSummary>,
    val currentPage: Int,
    val hasMore: Boolean,
)

data class SearchThreadResult(
    val thread: ThreadSummary,
    val matchedPostId: ULong? = null,
    val matchedText: String = "",
)

data class SearchForumResult(
    val forum: Forum,
    val isExactMatch: Boolean = false,
)

data class SearchUserResult(
    val user: UserSummary,
    val isExactMatch: Boolean = false,
)

data class SearchPage<T>(
    val results: List<T>,
    val currentPage: Int = 1,
    val hasMore: Boolean = false,
)

data class UserProfile(
    val user: UserSummary,
    val isCurrentUser: Boolean = false,
    val isFollowed: Boolean = false,
    val intro: String = "",
    val location: String? = null,
    val sex: String = "",
    val tiebaAge: String = "",
    val agreeCount: Int = 0,
    val followingCount: Int = 0,
    val followerCount: Int = 0,
    val threadCount: Int = 0,
    val followedForumCount: Int = 0,
    val followedForums: List<Forum> = emptyList(),
)

data class UserThreadsPage(
    val threads: List<ThreadSummary>,
    val currentPage: Int,
    val hasMore: Boolean,
)

data class Account(
    val uid: String,
    val name: String,
    val portraitUrl: String?,
    val bduss: String,
    val stoken: String,
    val tbs: String = "",
) {
    val isLoggedIn: Boolean get() = bduss.isNotBlank()
}

data class MessageItem(
    val id: String,
    val title: String,
    val content: String,
    val userName: String,
    val userPortrait: String?,
    val threadId: Long?,
    val postId: ULong?,
    val forumName: String?,
    val time: Long?,
    val isReply: Boolean,
)

data class ChatMessage(
    val id: String,
    val title: String,
    val content: String,
    val userName: String,
    val userPortrait: String?,
    val threadId: Long?,
    val postId: ULong?,
    val forumName: String?,
    val time: Long?,
    val isReply: Boolean,
)

enum class ForumThreadCategory(val label: String, val sortType: Int, val isGood: Boolean = false) {
    ReplyTime("最新回复", 0),
    CreateTime("最新发帖", 1),
    Essence("精华", 0, isGood = true),
}

enum class ThreadReplySort(val label: String, val protocolValue: Int) {
    Ascending("正序", 1),
    Descending("倒序", 0),
}

enum class ThemeMode(val label: String) {
    System("跟随系统"),
    Light("浅色"),
    Dark("深色"),
}

enum class GifPolicy(val label: String) {
    WifiOnly("仅 Wi-Fi 自动播放"),
    Always("始终自动播放"),
    Never("从不自动播放"),
}

enum class ImageQuality(val label: String) {
    Smart("智能"),
    Saver("省流量"),
    Original("原图"),
}

enum class SignPace(
    val label: String,
    val minDelayMs: Long,
    val maxDelayMs: Long,
    val restEvery: Int,
    val restMinMs: Long,
    val restMaxMs: Long,
) {
    Fast("快速", 1000L, 3000L, 10, 6_000L, 12_000L),
    Normal("标准", 2500L, 6000L, 6, 10_000L, 20_000L),
    Safe("谨慎", 5000L, 12000L, 5, 20_000L, 40_000L);

    val averageDelayMs: Long get() = (minDelayMs + maxDelayMs) / 2
    val averageRestMs: Long get() = (restMinMs + restMaxMs) / 2
}
