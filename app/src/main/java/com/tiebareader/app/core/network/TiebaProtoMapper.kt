package com.tiebareader.app.core.network

import android.util.Log
import com.tiebareader.app.BuildConfig
import com.tiebareader.app.core.model.ContentBlock
import com.tiebareader.app.core.model.Forum
import com.tiebareader.app.core.model.ForumLevel
import com.tiebareader.app.core.model.ForumPage
import com.tiebareader.app.core.model.ImageContent
import com.tiebareader.app.core.model.Post
import com.tiebareader.app.core.model.Subpost
import com.tiebareader.app.core.model.SubpostPage
import com.tiebareader.app.core.model.ThreadPage
import com.tiebareader.app.core.model.ThreadSummary
import com.tiebareader.app.core.model.UserProfile
import com.tiebareader.app.core.model.UserSummary
import com.tiebareader.app.core.model.UserThreadsPage
import java.net.URI
import okhttp3.HttpUrl.Companion.toHttpUrl
import tieba.ErrorOuterClass.Error
import tieba.GetLevelInfo.GetLevelInfoResponse
import tieba.MediaOuterClass.Media
import tieba.PbContentOuterClass.PbContent
import tieba.PostOuterClass.Post as ProtoPost
import tieba.SubPostListOuterClass.SubPostList
import tieba.ThreadInfoOuterClass.ThreadInfo
import tieba.UserOuterClass.User
import tieba.frsPage.FrsPage
import tieba.pbFloor.PbFloorResponseOuterClass
import tieba.pbPage.PbPageResponseOuterClass
import tiebapure.profile.UserProfile as ProfileProtocol

object TiebaProtoMapper {
    fun personalized(response: tieba.Personalized.PersonalizedResponse): List<ThreadSummary> {
        validate(response.error)
        if (!response.hasData()) return emptyList()
        return response.data.threadListList.filter(::isVisibleThread).map { thread(it, emptyMap()) }
    }

    fun forum(response: FrsPage.FrsPageResponse, forumName: String, page: Int): ForumPage {
        validate(response.error)
        if (!response.hasData()) return ForumPage(Forum(name = forumName), emptyList(), page, false)
        val users = response.data.userListList.associateBy(User::getId)
        val threads = response.data.threadListList.filter(::isVisibleThread).map { thread(it, users) }
        val resolved = threads.firstOrNull()
        return ForumPage(
            forum = Forum(
                id = resolved?.forumId ?: 0,
                name = forumName,
                displayName = displayForum(resolved?.forumName ?: forumName),
                avatarUrl = resolved?.forumAvatarUrl,
            ),
            threads = threads,
            currentPage = page,
            hasMore = response.data.threadListCount > 0,
        )
    }

    fun forumLevel(response: GetLevelInfoResponse): ForumLevel {
        validate(response.error)
        if (!response.hasData()) return ForumLevel()
        val data = response.data
        return ForumLevel(
            userLevel = data.userLevel,
            levelName = data.levelName,
            isFollowed = data.isLike != 0,
        )
    }

    fun threadPage(response: PbPageResponseOuterClass.PbPageResponse): ThreadPage {
        validate(response.error)
        if (!response.hasData()) throw emptyResponse()
        val data = response.data
        val users = data.userListList.associateBy(User::getId)
        val mappedThread = thread(data.thread, users)
        val forum = forum(data.forum).let {
            if (it.name.isBlank() && mappedThread.forumName != null) {
                it.copy(
                    id = mappedThread.forumId ?: it.id,
                    name = mappedThread.forumName.orEmpty(),
                    displayName = displayForum(mappedThread.forumName.orEmpty()),
                )
            } else it
        }
        val rawMain = when {
            data.hasFirstFloorPost() && data.firstFloorPost.id != 0L -> data.firstFloorPost
            else -> data.postListList.firstOrNull { it.floor == 1 && it.id != 0L }
        }
        val posts = data.postListList.filter(::isVisiblePost).map { post(it, users, mappedThread.id) }
        val mainPost = rawMain?.let { post(it, users, mappedThread.id) }
        return ThreadPage(
            thread = mappedThread,
            forum = forum,
            mainPost = mainPost,
            posts = posts,
            currentPage = data.page.currentPage,
            totalPage = data.page.totalPage,
            hasMore = data.page.currentPage < data.page.totalPage || data.page.hasMore != 0,
            isCollected = data.thread.collectStatus != 0,
        )
    }

    fun subposts(
        response: PbFloorResponseOuterClass.PbFloorResponse,
        requestedThreadId: Long,
        requestedPage: Int,
    ): SubpostPage {
        validate(response.error)
        if (!response.hasData() || !response.data.hasPost()) throw emptyResponse()
        val data = response.data
        val users = buildMap {
            data.subpostListList.forEach { if (it.hasAuthor() && it.author.id > 0) put(it.author.id, it.author) }
            if (data.post.hasAuthor() && data.post.author.id > 0) put(data.post.author.id, data.post.author)
        }
        val threadId = data.thread.id.takeIf { it > 0 } ?: requestedThreadId
        return SubpostPage(
            parentPost = post(data.post, users, threadId),
            subposts = data.subpostListList.map { subpost(it, users) },
            currentPage = data.page.currentPage.takeIf { it > 0 } ?: requestedPage,
            totalPage = data.page.totalPage,
            hasMore = data.page.currentPage < data.page.totalPage || data.page.hasMore != 0,
        )
    }

    fun userProfile(
        response: ProfileProtocol.UserProfileResponse,
        fallback: UserSummary,
        isCurrentUser: Boolean,
    ): UserProfile {
        validate(response.error)
        if (!response.hasData() || !response.data.hasUser()) throw emptyResponse()
        val proto = response.data.user
        val mapped = user(proto, fallback.id)
        val resolved = mapped.copy(
            name = firstNonBlank(mapped.name, fallback.name),
            displayName = firstNonBlank(mapped.displayName, fallback.displayName, mapped.name),
            portraitUrl = TiebaRemoteUrl.portrait(firstNonBlank(mapped.portraitUrl, fallback.portraitUrl)),
            level = mapped.level.takeIf { it > 0 } ?: fallback.level,
            ipLocation = mapped.ipLocation ?: fallback.ipLocation,
        )
        val forums = proto.likeForumList.mapNotNull {
            val name = it.forumName.trim()
            if (name.isEmpty()) null else Forum(id = it.forumId, name = name, displayName = displayForum(name))
        }
        return UserProfile(
            user = resolved,
            isCurrentUser = isCurrentUser,
            isFollowed = proto.hasConcerned != 0,
            intro = firstNonBlank(proto.displayIntro, proto.intro),
            location = firstNonBlank(proto.ipAddress, proto.ip),
            sex = when (proto.sex.takeIf { it != 0 } ?: proto.gender) {
                1 -> "男"
                2 -> "女"
                else -> ""
            },
            tiebaAge = proto.tbAge,
            agreeCount = maxOf(proto.totalAgreeNum.toInt(), proto.agreeNum),
            followingCount = proto.concernNum.coerceAtLeast(0),
            followerCount = proto.fansNum.coerceAtLeast(0),
            threadCount = proto.threadNum.coerceAtLeast(0),
            followedForumCount = maxOf(proto.myLikeNum, forums.size),
            followedForums = forums,
        )
    }

    fun userThreads(response: ProfileProtocol.UserThreadsResponse, page: Int): UserThreadsPage {
        validate(response.error)
        if (!response.hasData()) return UserThreadsPage(emptyList(), page, false)
        val raw = response.data.postListList
        return UserThreadsPage(
            threads = raw.mapNotNull(::userThread),
            currentPage = page,
            hasMore = response.data.hidePost == 0 && raw.isNotEmpty(),
        )
    }

    fun thread(proto: ThreadInfo, usersById: Map<Long, User>): ThreadSummary {
        val author = user(if (proto.hasAuthor()) proto.author else User.getDefaultInstance(), proto.authorId, usersById[proto.authorId])
        val blocks = dedupeImages(blocks(proto.firstPostContentList)).toMutableList()
        proto.mediaList.mapNotNull(::image).forEach { candidate ->
            addOrMergeImage(blocks, candidate)
        }
        val forumId = proto.forumId.takeIf { it != 0L }
            ?: proto.forumInfo.id.takeIf { proto.hasForumInfo() && it != 0L }
        return ThreadSummary(
            id = proto.id.takeIf { it != 0L } ?: proto.threadId,
            forumId = forumId,
            title = proto.title,
            author = author,
            forumName = firstNonBlank(proto.forumName, proto.forumInfo.name.takeIf { proto.hasForumInfo() }).ifBlank { null },
            forumAvatarUrl = TiebaRemoteUrl.normalize(proto.forumInfo.avatar.takeIf { proto.hasForumInfo() }),
            replyCount = proto.replyNum,
            viewCount = proto.viewNum,
            likeCount = if (proto.agree.agreeNum != 0L) proto.agree.agreeNum.toInt() else proto.agreeNum,
            firstPostId = proto.firstPostId.takeIf { it > 0 }?.toULong(),
            createdAtEpochSeconds = proto.createTime.takeIf { it != 0 }?.toLong(),
            lastReplyAtEpochSeconds = proto.lastTimeInt.takeIf { it != 0 }?.toLong(),
            blocks = blocks,
            isTop = proto.isTop != 0,
            isGood = proto.isGood != 0,
            hasVideo = proto.hasVideoInfo() || blocks.any { it is ContentBlock.Video },
        )
    }

    private fun userThread(item: ProfileProtocol.UserThreadItem): ThreadSummary? {
        if (item.threadId == 0L) return null
        val content = dedupeImages(
            blocks(item.firstPostContentList).ifEmpty { blocks(item.richAbstractList) },
        ).toMutableList()
        if (content.isEmpty()) {
            val fallback = item.abstractThreadList.joinToString("") { it.text }.ifBlank { item.contentThread }
            if (fallback.isNotBlank()) content += textBlocks(fallback)
        }
        item.mediaList.mapNotNull(::image).forEach { candidate ->
            addOrMergeImage(content, candidate)
        }
        val title = item.title.ifBlank { blocks(item.richTitleList).joinToString("") { plainText(it) } }
        return ThreadSummary(
            id = item.threadId,
            forumId = item.forumId.takeIf { it != 0L },
            title = title,
            author = UserSummary(
                id = item.userId,
                name = item.userName,
                displayName = firstNonBlank(item.nameShow, item.userName, "用户${item.userId}"),
                portraitUrl = TiebaRemoteUrl.portrait(item.userPortrait),
                ipLocation = item.ip.ifBlank { null },
            ),
            forumName = item.forumName.ifBlank { null },
            replyCount = item.replyNum,
            viewCount = item.viewNum,
            likeCount = item.agreeNum,
            firstPostId = item.postId.takeIf { it != 0L }?.toULong(),
            createdAtEpochSeconds = item.createTime.takeIf { it != 0 }?.toLong(),
            blocks = content,
        )
    }

    private fun post(proto: ProtoPost, usersById: Map<Long, User>, threadId: Long): Post {
        val author = user(if (proto.hasAuthor()) proto.author else User.getDefaultInstance(), proto.authorId, usersById[proto.authorId])
        return Post(
            id = proto.id.toULong(),
            threadId = threadId.takeIf { it != 0L } ?: proto.tid,
            floor = proto.floor,
            author = author,
            ipLocation = author.ipLocation ?: proto.lbsInfo.name.ifBlank { null },
            createdAtEpochSeconds = proto.time.takeIf { it != 0 }?.toLong(),
            blocks = blocks(proto.contentList),
            subpostCount = proto.subPostNumber,
            likeCount = when {
                proto.agree.agreeNum != 0L -> proto.agree.agreeNum.toInt()
                proto.postZan.zanNum != 0L -> proto.postZan.zanNum.toInt()
                else -> proto.zan.num
            },
            isLiked = proto.agree.hasAgree != 0,
            previewSubposts = proto.subPostList.subPostListList.map { subpost(it, usersById) },
        )
    }

    private fun subpost(proto: SubPostList, usersById: Map<Long, User>): Subpost {
        val author = user(if (proto.hasAuthor()) proto.author else User.getDefaultInstance(), proto.authorId, usersById[proto.authorId])
        return Subpost(
            id = proto.id.toULong(),
            floor = proto.floor,
            author = author,
            ipLocation = author.ipLocation ?: proto.location.name.ifBlank { null },
            createdAtEpochSeconds = proto.time.takeIf { it != 0 }?.toLong(),
            blocks = blocks(proto.contentList),
            likeCount = proto.agree.agreeNum.toInt(),
            isLiked = proto.agree.hasAgree != 0,
        )
    }

    private fun blocks(contents: List<PbContent>): List<ContentBlock> = contents.flatMap(::blocks)

    private fun blocks(content: PbContent): List<ContentBlock> = when (content.type) {
        0, 9, 27 -> textBlocks(content.text)
        1 -> listOf(ContentBlock.Link(content.text, TiebaRemoteUrl.normalize(content.link)))
        2, 11 -> emoticon(content)?.let(::listOf).orEmpty()
        3, 20 -> image(content)?.let(::listOf).orEmpty()
        4 -> listOf(ContentBlock.Mention(content.text, content.uid.takeIf { it != 0L }))
        5 -> listOf(
            ContentBlock.Video(
                coverUrl = TiebaRemoteUrl.normalize(firstNonBlank(content.src, content.cdnSrc)),
                webUrl = TiebaRemoteUrl.normalize(content.text),
            ),
        )
        10 -> listOf(ContentBlock.Voice(content.duringTime.toInt()))
        else -> {
            if (BuildConfig.DEBUG && content.text.contains('[') && content.text.contains(']')) {
                Log.d(
                    "TiebaContent",
                    "unhandled type=${content.type} c=${content.c} text=${content.text} src=${content.src}",
                )
            }
            textBlocks(content.text)
        }
    }

    private fun textBlocks(text: String): List<ContentBlock> =
        if (text.isBlank()) emptyList() else com.tiebareader.app.core.model.TiebaEmoticon.expandText(text)

    private fun emoticon(content: PbContent): ContentBlock.Emoticon? {
        val code = content.c.trim()
        val name = content.text.trim().trim('[', ']').trim()
        val imageUrl = TiebaRemoteUrl.normalize(
            firstNonBlank(content.src, content.cdnSrc, content.bigSrc, content.bigCdnSrc, content.dynamic, content.originSrc),
        )
        if (code.isEmpty() && name.isEmpty() && imageUrl == null) return null
        return ContentBlock.Emoticon(
            code = code,
            name = name.ifEmpty { null },
            imageUrl = imageUrl,
        )
    }

    private fun image(content: PbContent): ContentBlock.Image? {
        val animatedType = content.type == 20
        val thumbnail = TiebaRemoteUrl.normalize(
            firstNonBlank(
                content.cdnSrc, content.cdnSrcActive, content.bigCdnSrc, content.bigSrc,
                content.src, content.originSrc, content.dynamic,
            ),
        )
        val staticOriginal = TiebaRemoteUrl.normalize(
            firstNonBlank(content.originSrc, content.bigCdnSrc, content.bigSrc, content.cdnSrc, content.src),
        )
        val dynamicUrl = TiebaRemoteUrl.normalize(content.dynamic)
        val animatedUrl = dynamicUrl?.takeIf {
            animatedType || (it != thumbnail && it != staticOriginal && isAnimated(it))
        }
        val original = animatedUrl ?: staticOriginal
        if (thumbnail == null && original == null) return null
        val size = parseSize(content.bsize, content.width, content.height)
        return ContentBlock.Image(
            ImageContent(
                thumbnailUrl = thumbnail,
                originalUrl = original,
                width = size.first,
                height = size.second,
                isAnimated = animatedType || animatedUrl != null || isAnimated(thumbnail) || isAnimated(original),
            ),
        )
    }

    private fun image(media: Media): ContentBlock.Image? {
        val animatedType = media.type == 20
        val thumbnail = TiebaRemoteUrl.normalize(
            firstNonBlank(media.bigPic, media.srcPic, media.originPic, media.dynamicPic),
        )
        val staticOriginal = TiebaRemoteUrl.normalize(
            firstNonBlank(media.originPic, media.bigPic, media.srcPic),
        )
        val dynamicUrl = TiebaRemoteUrl.normalize(media.dynamicPic)
        val animatedUrl = dynamicUrl?.takeIf {
            animatedType || (it != thumbnail && it != staticOriginal && isAnimated(it))
        }
        val original = animatedUrl ?: staticOriginal
        if (thumbnail == null && original == null) return null
        return ContentBlock.Image(
            ImageContent(
                thumbnailUrl = thumbnail,
                originalUrl = original,
                width = media.width,
                height = media.height,
                isAnimated = animatedType || animatedUrl != null || isAnimated(thumbnail) || isAnimated(original),
            ),
        )
    }

    private fun forum(proto: tieba.SimpleForumOuterClass.SimpleForum): Forum = Forum(
        id = proto.id,
        name = proto.name,
        displayName = displayForum(proto.name),
        avatarUrl = TiebaRemoteUrl.normalize(proto.avatar),
        memberCount = proto.memberNum,
        threadCount = proto.postNum,
    )

    private fun user(proto: User, fallbackId: Long = 0, fallback: User? = null): UserSummary {
        val id = proto.id.takeIf { it != 0L } ?: fallback?.id?.takeIf { it != 0L } ?: fallbackId
        val name = firstNonBlank(proto.name, fallback?.name, if (id == 0L) "未知用户" else "用户$id")
        return UserSummary(
            id = id,
            name = name,
            displayName = firstNonBlank(proto.nameShow, fallback?.nameShow, name),
            portraitUrl = TiebaRemoteUrl.portrait(firstNonBlank(proto.portrait, proto.portraith, fallback?.portrait)),
            level = proto.levelId.takeIf { it != 0 } ?: fallback?.levelId ?: 0,
            ipLocation = firstNonBlank(proto.ipAddress, proto.ip, fallback?.ipAddress, fallback?.ip).ifBlank { null },
        )
    }

    private fun validate(error: Error) {
        val message = firstNonBlank(error.userMsg, error.errorMsg)
        TiebaResponseValidator.validate(error.errorCode, message)
    }

    private fun isVisibleThread(thread: ThreadInfo): Boolean =
        (thread.id != 0L || thread.threadId != 0L) && thread.isDeleted == 0 && !thread.hasAlaInfo() && !thread.hasTwzhiboInfo()

    private fun isVisiblePost(post: ProtoPost): Boolean =
        post.id != 0L && post.isFold == 0 && !post.hasAdvertisement()

    private fun addOrMergeImage(blocks: MutableList<ContentBlock>, candidate: ContentBlock.Image) {
        val index = blocks.indexOfFirst { sameImage(it, candidate) }
        if (index < 0) {
            blocks += candidate
            return
        }
        val current = (blocks[index] as ContentBlock.Image).content
        val animatedUrl = if (candidate.content.isAnimated) {
            candidate.content.originalUrl ?: candidate.content.thumbnailUrl
        } else {
            null
        }
        blocks[index] = ContentBlock.Image(
            current.copy(
                thumbnailUrl = current.thumbnailUrl ?: candidate.content.thumbnailUrl,
                originalUrl = animatedUrl ?: current.originalUrl ?: candidate.content.originalUrl,
                width = current.width.takeIf { it > 0 } ?: candidate.content.width,
                height = current.height.takeIf { it > 0 } ?: candidate.content.height,
                isAnimated = current.isAnimated || candidate.content.isAnimated,
            ),
        )
    }

    private fun dedupeImages(blocks: List<ContentBlock>): List<ContentBlock> {
        val result = mutableListOf<ContentBlock>()
        blocks.forEach { block ->
            if (block is ContentBlock.Image) {
                addOrMergeImage(result, block)
            } else {
                result += block
            }
        }
        return result
    }

    private fun sameImage(left: ContentBlock, right: ContentBlock): Boolean {
        if (left !is ContentBlock.Image || right !is ContentBlock.Image) return false
        val a = listOfNotNull(left.content.thumbnailUrl, left.content.originalUrl)
        val b = listOfNotNull(right.content.thumbnailUrl, right.content.originalUrl)
        return a.any { x -> b.any { y -> sameImageUrl(x, y) } }
    }

    private fun sameImageUrl(a: String, b: String): Boolean {
        if (a == b) return true
        val nameA = imageFileName(a)
        val nameB = imageFileName(b)
        return nameA.isNotBlank() && nameA == nameB
    }

    private fun imageFileName(url: String): String =
        url.substringBefore('?')
            .substringBefore('#')
            .substringAfterLast('/')
            .substringBeforeLast('.')
            .lowercase()

    private fun plainText(block: ContentBlock): String = when (block) {
        is ContentBlock.Text -> block.text
        is ContentBlock.Link -> block.text
        is ContentBlock.Mention -> block.name
        is ContentBlock.Emoticon -> com.tiebareader.app.core.model.TiebaEmoticon.label(block)
        else -> ""
    }

    private fun parseSize(value: String, fallbackWidth: Int, fallbackHeight: Int): Pair<Int, Int> {
        val parts = value.split(',').mapNotNull { it.trim().toIntOrNull() }
        return (parts.getOrNull(0) ?: fallbackWidth) to (parts.getOrNull(1) ?: fallbackHeight)
    }

    private fun displayForum(name: String): String =
        if (name.isBlank() || name.endsWith("吧")) name else "$name 吧".replace("  ", "")

    private fun isAnimated(url: String?): Boolean =
        url?.lowercase()?.contains(".gif") == true

    private fun firstNonBlank(vararg values: String?): String =
        values.firstOrNull { !it.isNullOrBlank() }.orEmpty()

    private fun emptyResponse(): Throwable =
        TiebaException.Decode(IllegalStateException("贴吧返回了空响应"))
}

object TiebaRemoteUrl {
    private val portraitBase = "https://himg.bdimg.com/sys/portrait/item/".toHttpUrl()

    fun normalize(raw: String?): String? {
        var value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        if (value.startsWith("//")) value = "https:$value"
        if (value.startsWith("http://", ignoreCase = true)) value = "https://${value.substring(7)}"
        return try {
            val uri = URI(value)
            val host = uri.host?.lowercase().orEmpty()
            if (uri.scheme?.lowercase() != "https" || host.isEmpty()) null else uri.toASCIIString()
        } catch (_: Exception) {
            null
        }
    }

    fun portrait(raw: String?): String? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        if (value.startsWith("http://") || value.startsWith("https://") || value.startsWith("//")) {
            return normalize(value)
        }
        val token = value.substringBefore('?').trim()
        if (token.isEmpty()) return null
        return portraitBase.newBuilder().addPathSegment(token).build().toString()
    }
}
