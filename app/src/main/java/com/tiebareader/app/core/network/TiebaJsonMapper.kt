package com.tiebareader.app.core.network

import com.tiebareader.app.core.model.ContentBlock
import com.tiebareader.app.core.model.Forum
import com.tiebareader.app.core.model.ForumPage
import com.tiebareader.app.core.model.ImageContent
import com.tiebareader.app.core.model.MessageItem
import com.tiebareader.app.core.model.Post
import com.tiebareader.app.core.model.SearchForumResult
import com.tiebareader.app.core.model.SearchPage
import com.tiebareader.app.core.model.SearchThreadResult
import com.tiebareader.app.core.model.SearchUserResult
import com.tiebareader.app.core.model.SubpostPage
import com.tiebareader.app.core.model.ThreadPage
import com.tiebareader.app.core.model.ThreadSummary
import com.tiebareader.app.core.model.TiebaEmoticon
import com.tiebareader.app.core.model.UserSummary
import org.json.JSONArray
import org.json.JSONObject

object TiebaJsonMapper {
    fun forum(payload: String, forumName: String, page: Int): ForumPage {
        val root = json(payload)
        validate(root)
        val users = root.optJSONArray("user_list").objects().associate { it.long("id") to user(it) }
        val array = root.optJSONArray("thread_list") ?: JSONArray()
        val threads = array.objects().mapNotNull { item ->
            val id = item.long("id").takeIf { it != 0L } ?: item.long("tid")
            if (id == 0L || item.int("is_deleted") == 1 || item.has("ad_info") || item.int("is_ad") == 1) return@mapNotNull null
            val authorId = item.long("author_id")
            val blocks = mutableListOf<ContentBlock>()
            val abstract = item.textOrJoinedArray("abstract")
            if (abstract.isNotBlank()) blocks += TiebaEmoticon.expandText(abstract)
            item.optJSONArray("media").objects().mapNotNull(::forumImage).forEach(blocks::add)
            if (item.has("video_info")) blocks += ContentBlock.Video(null, null)
            ThreadSummary(
                id = id,
                forumId = item.long("forum_id").takeIf { it != 0L },
                title = item.string("title"),
                author = users[authorId] ?: item.optJSONObject("author")?.let(::user) ?: UserSummary(),
                forumName = forumName,
                replyCount = item.int("reply_num"),
                viewCount = item.int("view_num"),
                likeCount = item.intAny("agree_num", "agreeNum"),
                firstPostId = item.ulong("first_post_id").takeIf { it != 0uL } ?: item.ulong("pid").takeIf { it != 0uL },
                createdAtEpochSeconds = item.long("create_time").takeIf { it != 0L },
                lastReplyAtEpochSeconds = item.long("last_time_int").takeIf { it != 0L },
                blocks = blocks,
                isTop = item.int("is_top") == 1,
                isGood = item.int("is_good") == 1,
                hasVideo = blocks.any { it is ContentBlock.Video },
            )
        }
        val forum = root.optJSONObject("forum")
        return ForumPage(
            forum = Forum(
                id = forum?.long("id") ?: 0,
                name = forumName,
                displayName = displayForum(forum?.string("name").orEmpty().ifBlank { forumName }),
                avatarUrl = TiebaRemoteUrl.normalize(forum?.string("avatar")),
                memberCount = forum?.long("member_num")?.toInt() ?: 0,
                threadCount = forum?.long("post_num")?.toInt() ?: 0,
            ),
            threads = threads,
            currentPage = page,
            hasMore = array.length() > 0,
        )
    }

    fun forumInfo(payload: String, fallbackName: String): Forum {
        val root = json(payload)
        validate(root)
        val forum = root.optJSONObject("forum")
            ?: throw TiebaException.Decode(IllegalStateException("贴吧信息响应缺少 forum"))
        val name = forum.string("name").ifBlank { fallbackName }
        return Forum(
            id = forum.long("id"),
            name = name,
            displayName = displayForum(name),
            avatarUrl = TiebaRemoteUrl.normalize(forum.string("avatar")),
            memberCount = forum.long("member_num").toInt(),
            threadCount = forum.long("post_num").toInt(),
            introduction = forum.string("slogan").ifBlank { forum.string("desc") },
            isFollowed = forum.int("is_like") == 1,
        )
    }

    fun personalized(payload: String): List<ThreadSummary> {
        val root = json(payload)
        validate(root)
        val array = root.optJSONArray("thread_list") ?: JSONArray()
        val users = root.optJSONArray("user_list").objects().associate { it.long("id") to user(it) }
        return array.objects().mapNotNull { item ->
            val id = item.long("id").takeIf { it != 0L } ?: item.long("tid")
            if (id == 0L || item.int("is_deleted") == 1 || item.has("ad_info") || item.int("is_ad") == 1) return@mapNotNull null
            val authorId = item.long("author_id")
            val blocks = mutableListOf<ContentBlock>()
            val abstract = item.textOrJoinedArray("abstract")
            if (abstract.isNotBlank()) blocks += TiebaEmoticon.expandText(abstract)
            item.optJSONArray("media").objects().mapNotNull(::forumImage).forEach(blocks::add)
            ThreadSummary(
                id = id,
                forumId = item.long("fid").takeIf { it != 0L } ?: item.long("forum_id").takeIf { it != 0L },
                title = item.string("title"),
                author = users[authorId] ?: item.optJSONObject("author")?.let(::user) ?: UserSummary(),
                forumName = item.string("fname").ifBlank { item.string("forum_name") }.ifBlank { null },
                replyCount = item.int("reply_num"),
                viewCount = item.int("view_num"),
                likeCount = item.intAny("agree_num", "agreeNum"),
                firstPostId = item.ulong("first_post_id").takeIf { it != 0uL },
                createdAtEpochSeconds = item.long("create_time").takeIf { it != 0L },
                lastReplyAtEpochSeconds = item.long("last_time_int").takeIf { it != 0L },
                blocks = blocks,
                isTop = item.int("is_top") == 1,
                isGood = item.int("is_good") == 1,
                hasVideo = blocks.any { it is ContentBlock.Video },
            )
        }
    }

    fun threadPage(payload: String): ThreadPage {
        val root = json(payload)
        validate(root)
        val users = root.optJSONArray("user_list").objects().associate { it.long("id") to user(it) }
        val threadObject = root.optJSONObject("thread") ?: JSONObject()
        val forumObject = root.optJSONObject("forum") ?: root.optJSONObject("display_forum") ?: JSONObject()
        val threadId = threadObject.long("id").takeIf { it != 0L }
            ?: threadObject.long("thread_id").takeIf { it != 0L }
            ?: 0L
        val rawPosts = root.optJSONArray("post_list") ?: JSONArray()
        val posts = rawPosts.objects().mapNotNull { item -> jsonPost(item, threadId, users) }
        val firstPost = posts.firstOrNull { it.floor == 1 } ?: posts.firstOrNull()
        val forumName = forumObject.string("name").ifBlank { threadObject.optJSONObject("forum")?.string("name").orEmpty() }
        val author = resolveAuthor(threadObject.optJSONObject("author"), users)
            ?: firstPost?.author
            ?: UserSummary()
        val summary = ThreadSummary(
            id = threadId,
            forumId = threadObject.long("fid").takeIf { it != 0L },
            title = threadObject.string("title"),
            author = author,
            forumName = forumName.ifBlank { null },
            forumAvatarUrl = TiebaRemoteUrl.normalize(forumObject.string("avatar")),
            replyCount = threadObject.int("reply_num"),
            viewCount = threadObject.int("view_num"),
            likeCount = threadObject.intAny("agree_num", "agreeNum"),
            firstPostId = firstPost?.id,
            createdAtEpochSeconds = threadObject.long("create_time").takeIf { it != 0L },
            blocks = firstPost?.blocks.orEmpty(),
            hasVideo = firstPost?.blocks?.any { it is ContentBlock.Video } == true,
        )
        val pageObject = root.optJSONObject("page") ?: JSONObject()
        return ThreadPage(
            thread = summary,
            forum = Forum(
                id = forumObject.long("id"),
                name = forumName,
                displayName = displayForum(forumName),
                avatarUrl = TiebaRemoteUrl.normalize(forumObject.string("avatar")),
            ),
            mainPost = firstPost,
            posts = posts,
            currentPage = pageObject.int("current_page").takeIf { it > 0 } ?: 1,
            totalPage = pageObject.int("total_page").takeIf { it > 0 } ?: 1,
            hasMore = pageObject.int("has_more") == 1,
            isCollected = threadObject.int("collect_status") != 0,
        )
    }

    fun subposts(payload: String, requestedThreadId: Long, requestedPage: Int): SubpostPage {
        val root = json(payload)
        validate(root)
        val users = root.optJSONArray("user_list").objects().associate { it.long("id") to user(it) }
        val parentObject = root.optJSONObject("post") ?: root.optJSONObject("post_info")
        val parent = parentObject?.let { jsonPost(it, requestedThreadId, users) }
            ?: throw TiebaException.Decode(IllegalStateException("楼中楼缺少父楼层"))
        val list = root.optJSONArray("subpost_list")
            ?: root.optJSONObject("sub_post_list")?.optJSONArray("sub_post_list")
            ?: JSONArray()
        val pageObject = root.optJSONObject("page") ?: JSONObject()
        val subposts = list.objects().mapNotNull { item ->
            val post = jsonPost(item, requestedThreadId, users) ?: return@mapNotNull null
            com.tiebareader.app.core.model.Subpost(
                id = post.id,
                floor = post.floor,
                author = post.author,
                ipLocation = post.ipLocation,
                createdAtEpochSeconds = post.createdAtEpochSeconds,
                blocks = post.blocks,
                likeCount = post.likeCount,
                isLiked = post.isLiked,
            )
        }
        return SubpostPage(
            parentPost = parent,
            subposts = subposts,
            currentPage = pageObject.int("current_page").takeIf { it > 0 } ?: requestedPage,
            totalPage = pageObject.int("total_page").takeIf { it > 0 } ?: 1,
            hasMore = pageObject.int("has_more") == 1,
        )
    }

    fun hotForums(payload: String): List<Forum> {
        val root = json(payload)
        val data = root.optJSONObject("data") ?: root
        return data.optJSONArray("recomm_forum").objects().mapNotNull { item ->
            val id = item.long("forum_id")
            val name = item.string("forum_name").trim()
            if (id <= 0 || name.isEmpty()) return@mapNotNull null
            Forum(
                id = id,
                name = name,
                displayName = displayForum(name),
                avatarUrl = TiebaRemoteUrl.normalize(item.string("avatar")),
                memberCount = item.int("hot_num"),
            )
        }
    }

    private fun resolveAuthor(authorObject: JSONObject?, users: Map<Long, UserSummary>): UserSummary? {
        val author = authorObject?.let(::user) ?: return null
        if (author.level > 0) return author
        val fallback = users[author.id] ?: return author
        return if (fallback.level > 0) author.copy(level = fallback.level) else author
    }

    private fun jsonPost(item: JSONObject, threadId: Long, users: Map<Long, UserSummary>): Post? {
        val id = item.ulong("id").takeIf { it != 0uL } ?: return null
        val authorId = item.long("author_id")
        val author = resolveAuthor(item.optJSONObject("author"), users)
            ?: users[authorId]
            ?: UserSummary(id = authorId)
        val subList = item.optJSONObject("sub_post_list")?.optJSONArray("sub_post_list") ?: JSONArray()
        val preview = subList.objects().mapNotNull { sub -> jsonPost(sub, threadId, users) }.map { post ->
            com.tiebareader.app.core.model.Subpost(
                id = post.id,
                floor = post.floor,
                author = post.author,
                ipLocation = post.ipLocation,
                createdAtEpochSeconds = post.createdAtEpochSeconds,
                blocks = post.blocks,
                likeCount = post.likeCount,
                isLiked = post.isLiked,
            )
        }
        return Post(
            id = id,
            threadId = threadId,
            floor = item.int("floor"),
            author = author,
            ipLocation = author.ipLocation,
            createdAtEpochSeconds = item.long("time").takeIf { it != 0L },
            blocks = jsonBlocks(item.optJSONArray("content")),
            subpostCount = item.int("sub_post_number").takeIf { it > 0 } ?: preview.size,
            likeCount = item.optJSONObject("agree")?.int("agree_num") ?: 0,
            isLiked = item.optJSONObject("agree")?.int("has_agree") == 1,
            previewSubposts = preview,
        )
    }

    private fun jsonBlocks(array: JSONArray?): List<ContentBlock> {
        if (array == null) return emptyList()
        return array.objects().flatMap { content ->
            when (content.string("type")) {
                "0", "9", "27" -> TiebaEmoticon.expandText(content.string("text"))
                "1" -> listOf(ContentBlock.Link(content.string("text"), TiebaRemoteUrl.normalize(content.string("link"))))
                "2", "11" -> listOfNotNull(jsonEmoticon(content))
                "3", "20" -> {
                    val animatedType = content.string("type") == "20"
                    val thumb = TiebaRemoteUrl.normalize(
                        listOf("cdn_src", "cdn_src_active", "big_cdn_src", "big_src", "origin_src", "src", "dynamic")
                            .map { key -> content.string(key) }.firstOrNull { it.isNotBlank() },
                    )
                    val staticOriginal = TiebaRemoteUrl.normalize(
                        listOf("origin_src", "big_cdn_src", "big_src", "cdn_src", "src")
                            .map { key -> content.string(key) }.firstOrNull { it.isNotBlank() },
                    )
                    val dynamicUrl = TiebaRemoteUrl.normalize(content.string("dynamic"))
                    val animatedUrl = dynamicUrl?.takeIf {
                        animatedType || (it != thumb && it != staticOriginal && it.contains(".gif", ignoreCase = true))
                    }
                    val original = animatedUrl ?: staticOriginal
                    if (thumb == null && original == null) emptyList() else listOf(
                        ContentBlock.Image(
                            ImageContent(
                                thumbnailUrl = thumb,
                                originalUrl = original,
                                width = content.int("width"),
                                height = content.int("height"),
                                isAnimated = animatedType || animatedUrl != null ||
                                    thumb.orEmpty().contains(".gif", ignoreCase = true) ||
                                    original.orEmpty().contains(".gif", ignoreCase = true),
                            ),
                        ),
                    )
                }
                "4" -> listOf(ContentBlock.Mention(content.string("text"), content.string("uid").toLongOrNull()))
                "5" -> listOf(ContentBlock.Video(
                    coverUrl = TiebaRemoteUrl.normalize(content.string("src")),
                    webUrl = TiebaRemoteUrl.normalize(content.string("text")),
                ))
                "10" -> listOf(ContentBlock.Voice(content.int("during_time")))
                else -> TiebaEmoticon.expandText(content.string("text"))
            }
        }
    }

    private fun jsonEmoticon(content: JSONObject): ContentBlock.Emoticon? {
        val code = content.string("c")
        val name = content.string("text").trim('[', ']').trim()
        val imageUrl = TiebaRemoteUrl.normalize(
            listOf("src", "cdn_src", "big_src", "big_cdn_src", "dynamic", "origin_src")
                .map { key -> content.string(key) }
                .firstOrNull { it.isNotBlank() },
        )
        if (code.isEmpty() && name.isEmpty() && imageUrl == null) return null
        return ContentBlock.Emoticon(
            code = code,
            name = name.ifEmpty { null },
            imageUrl = imageUrl,
        )
    }

    fun searchThreads(payload: String): SearchPage<SearchThreadResult> {
        val root = json(payload)
        validate(root)
        val data = root.optJSONObject("data") ?: JSONObject()
        val list = data.optJSONArray("post_list") ?: data.optJSONArray("thread_list") ?: JSONArray()
        val results = list.objects().mapNotNull { item ->
            val threadId = item.longAny("tid", "thread_id", "id")
            if (threadId == 0L) return@mapNotNull null
            val user = item.optJSONObject("user")?.let(::searchUser) ?: UserSummary()
            val forum = item.optJSONObject("forum_info")
            val matched = item.string("content").ifBlank { item.optJSONObject("post_info")?.string("content").orEmpty() }
            val blocks = if (matched.isBlank()) emptyList() else TiebaEmoticon.expandText(matched)
            SearchThreadResult(
                thread = ThreadSummary(
                    id = threadId,
                    forumId = item.longAny("forum_id").takeIf { it != 0L },
                    title = item.string("title").ifBlank { item.optJSONObject("main_post")?.string("title").orEmpty() },
                    author = user,
                    forumName = item.string("forum_name").ifBlank { forum?.string("forum_name").orEmpty() }.ifBlank { null },
                    replyCount = item.int("post_num"),
                    likeCount = item.int("like_num"),
                    firstPostId = item.ulong("pid").takeIf { it != 0uL },
                    createdAtEpochSeconds = item.long("time").takeIf { it != 0L },
                    blocks = blocks,
                ),
                matchedPostId = item.ulong("pid").takeIf { it != 0uL },
                matchedText = matched,
            )
        }
        return SearchPage(
            results = results,
            currentPage = data.optInt("current_page", 1).coerceAtLeast(1),
            hasMore = data.optInt("has_more", 0) == 1,
        )
    }

    fun searchForums(payload: String): SearchPage<SearchForumResult> {
        val root = json(payload)
        validate(root)
        val data = root.optJSONObject("data") ?: JSONObject()
        val items = candidates(data.opt("exactMatch")) + candidates(data.opt("fuzzyMatch"))
        val results = items.distinctBy { it.longAny("forum_id", "id") to it.string("forum_name") }.mapNotNull {
            val name = it.string("forum_name").ifBlank { it.string("name") }.trim()
            val id = it.longAny("forum_id", "id")
            if (name.isEmpty()) return@mapNotNull null
            SearchForumResult(
                Forum(
                    id = id,
                    name = name,
                    displayName = displayForum(it.string("forum_name_show").ifBlank { name }),
                    avatarUrl = TiebaRemoteUrl.normalize(it.string("avatar")),
                    memberCount = it.longAny("concern_num_ori", "member_num").toInt(),
                    threadCount = it.longAny("post_num_ori", "post_num").toInt(),
                    introduction = it.string("intro").ifBlank { it.string("slogan") },
                ),
            )
        }
        return SearchPage(results, 1, false)
    }

    fun searchUsers(payload: String): SearchPage<SearchUserResult> {
        val root = json(payload)
        validate(root)
        val data = root.optJSONObject("data") ?: JSONObject()
        val items = candidates(data.opt("exactMatch")) + candidates(data.opt("fuzzyMatch"))
        val results = items.distinctBy { it.longAny("user_id", "uid", "id") to it.string("user_name") }
            .map { SearchUserResult(searchUser(it)) }
        return SearchPage(results, 1, false)
    }

    fun replyMessages(payload: String, isReply: Boolean): List<MessageItem> {
        val root = json(payload)
        validate(root)
        val data = root.optJSONObject("data") ?: root
        val list = data.optJSONArray("reply_list")
            ?: data.optJSONArray("at_list")
            ?: data.optJSONArray("message_list")
            ?: JSONArray()
        return list.objects().mapNotNull { item ->
            val user = item.optJSONObject("user")?.let(::searchUser) ?: UserSummary()
            val content = item.string("content").ifBlank {
                item.optJSONArray("content").objects().joinToString("") { it.string("text") }
            }
            val threadId = item.longAny("thread_id", "tid")
            if (content.isBlank() && threadId == 0L) return@mapNotNull null
            MessageItem(
                id = item.string("id").ifBlank { "${threadId}_${item.long("post_id")}_${item.long("time")}" },
                title = item.string("title"),
                content = content,
                userName = user.resolvedName,
                userPortrait = user.portraitUrl,
                threadId = threadId.takeIf { it != 0L },
                postId = item.ulong("post_id").takeIf { it != 0uL },
                forumName = item.string("forum_name").ifBlank { null },
                time = item.longAny("time", "create_time").takeIf { it != 0L },
                isReply = isReply,
            )
        }
    }

    private fun candidates(value: Any?): List<JSONObject> = when (value) {
        is JSONArray -> value.objects()
        is JSONObject -> {
            val keys = value.keys().asSequence().toList()
            if (keys.any { it in setOf("id", "forum_id", "user_id", "uid", "name", "forum_name") }) {
                listOf(value)
            } else {
                keys.mapNotNull { value.optJSONObject(it) }
            }
        }
        else -> emptyList()
    }

    private fun forumImage(item: JSONObject): ContentBlock.Image? {
        val animatedType = item.int("type") == 20
        val thumbnail = TiebaRemoteUrl.normalize(
            item.string("src_pic").ifBlank {
                item.string("big_pic").ifBlank {
                    item.string("origin_pic").ifBlank { item.string("dynamic_pic") }
                }
            },
        )
        val staticOriginal = TiebaRemoteUrl.normalize(
            item.string("origin_pic").ifBlank { item.string("big_pic").ifBlank { item.string("src_pic") } },
        )
        val dynamicUrl = TiebaRemoteUrl.normalize(item.string("dynamic_pic"))
        val animatedUrl = dynamicUrl?.takeIf {
            animatedType || (it != thumbnail && it != staticOriginal && it.contains(".gif", ignoreCase = true))
        }
        val original = animatedUrl ?: staticOriginal
        if (thumbnail == null && original == null) return null
        return ContentBlock.Image(
            ImageContent(
                thumbnailUrl = thumbnail,
                originalUrl = original,
                width = item.int("width"),
                height = item.int("height"),
                isAnimated = animatedType || animatedUrl != null ||
                    thumbnail.orEmpty().contains(".gif", ignoreCase = true) ||
                    original.orEmpty().contains(".gif", ignoreCase = true),
            ),
        )
    }

    private fun user(item: JSONObject): UserSummary = UserSummary(
        id = item.long("id"),
        name = item.string("name"),
        displayName = item.string("name_show").ifBlank { item.string("nick").ifBlank { item.string("name") } },
        portraitUrl = TiebaRemoteUrl.portrait(item.string("portrait")),
        level = item.int("level_id"),
        ipLocation = item.string("ip").ifBlank { null },
    )

    private fun searchUser(item: JSONObject): UserSummary {
        val name = item.string("user_name").ifBlank { item.string("name") }
        return UserSummary(
            id = item.longAny("user_id", "uid", "id"),
            name = name,
            displayName = item.string("show_nickname").ifBlank { item.string("user_nickname").ifBlank { name } },
            portraitUrl = TiebaRemoteUrl.portrait(item.string("portrait")),
        )
    }

    private fun validate(root: JSONObject) {
        val code = root.optInt("error_code", root.optInt("no", 0))
        val message = root.optString("error_msg").ifBlank { root.optString("error") }
        TiebaResponseValidator.validate(code, message)
    }

    private fun json(payload: String): JSONObject = try {
        JSONObject(payload)
    } catch (error: Exception) {
        throw TiebaException.Decode(error)
    }

    private fun displayForum(name: String): String =
        if (name.isBlank() || name.endsWith("吧")) name else "$name 吧".replace("  ", "")

    private fun JSONObject.textOrJoinedArray(key: String): String {
        val value = opt(key) ?: return ""
        return when (value) {
            is String -> value
            is JSONArray -> value.objects().joinToString("") { it.string("text") }
            else -> value.toString()
        }
    }

    private fun JSONArray?.objects(): List<JSONObject> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optJSONObject(it) }
    }

    private fun JSONObject.string(key: String): String = optString(key, "").trim()
    private fun JSONObject.int(key: String): Int = string(key).toIntOrNull() ?: optInt(key, 0)
    private fun JSONObject.long(key: String): Long = string(key).toLongOrNull() ?: optLong(key, 0L)
    private fun JSONObject.ulong(key: String): ULong = string(key).toULongOrNull() ?: 0uL
    private fun JSONObject.longAny(vararg keys: String): Long =
        keys.firstNotNullOfOrNull { string(it).toLongOrNull() } ?: 0L
    private fun JSONObject.intAny(vararg keys: String): Int =
        keys.firstNotNullOfOrNull { string(it).toIntOrNull() } ?: 0
}
