package com.tiebareader.app.feature.thread

import com.tiebareader.app.core.model.ContentBlock
import com.tiebareader.app.core.model.Post
import com.tiebareader.app.core.model.ThreadPage
import com.tiebareader.app.core.model.ThreadReplySort
import com.tiebareader.app.core.model.TiebaEmoticon

const val SHARE_PAGE_SIZE = 15
const val MAX_SHARE_FLOORS = 30
const val MAX_SHARE_PAGE_REQUESTS = 8

data class ShareRange(
    val from: Int,
    val to: Int,
    val clampedToMax: Boolean,
)

data class ShareLoadResult(
    val posts: List<Post>,
    val fromFloor: Int,
    val toFloor: Int,
    val includeTitle: Boolean,
    val notice: String?,
)

data class ShareFetchedPage(
    val page: Int,
    val totalPage: Int,
    val hasMore: Boolean,
    val floors: List<Int>,
)

fun clampShareRange(from: Int, to: Int, maxFloors: Int = MAX_SHARE_FLOORS): ShareRange {
    val start = from.coerceAtLeast(1)
    val end = to.coerceAtLeast(start)
    val span = end - start + 1
    val limited = if (span > maxFloors) start + maxFloors - 1 else end
    return ShareRange(start, limited, span > maxFloors)
}

fun pageForFloor(floor: Int): Int = ((floor.coerceAtLeast(1) - 1) / SHARE_PAGE_SIZE) + 1

fun floorsCover(floors: Collection<Int>, from: Int, to: Int): Boolean {
    if (floors.isEmpty() || from > to) return false
    return floors.min() <= from && floors.max() >= to
}

fun sharePostsOf(page: ThreadPage): List<Post> {
    val main = page.mainPost
    return if (main == null) page.posts else listOf(main) + page.posts.filter { it.id != main.id }
}

fun cachedSharePosts(
    page: ThreadPage,
    sort: ThreadReplySort,
    onlyThreadAuthor: Boolean,
): List<Post> {
    if (onlyThreadAuthor || sort != ThreadReplySort.Ascending) return emptyList()
    return sharePostsOf(page)
}

fun selectFloors(
    posts: List<Post>,
    from: Int,
    to: Int,
    includeOpening: Boolean,
): List<Post> {
    val start = from.coerceAtLeast(1)
    val end = to.coerceAtLeast(1)
    val byFloor = LinkedHashMap<Int, Post>()
    posts.forEach { post ->
        if (post.floor > 0) byFloor.putIfAbsent(post.floor, post)
    }
    val chosen = mutableListOf<Post>()
    if (includeOpening) byFloor[1]?.let { chosen += it }
    if (start <= end) {
        byFloor.values
            .filter { it.floor in start..end }
            .sortedBy { it.floor }
            .forEach { post ->
                if (chosen.none { it.floor == post.floor || it.id == post.id }) chosen += post
            }
    }
    return chosen.sortedBy { it.floor }
}

fun shareImageUrls(posts: List<Post>): List<String> {
    val urls = LinkedHashSet<String>()
    posts.forEach { post ->
        post.author.portraitUrl?.takeIf { it.isNotBlank() }?.let(urls::add)
        post.blocks.forEach { block ->
            when (block) {
                is ContentBlock.Image -> (block.content.thumbnailUrl ?: block.content.originalUrl)
                    ?.takeIf { it.isNotBlank() }
                    ?.let(urls::add)
                is ContentBlock.Emoticon -> TiebaEmoticon.imageUrl(block)
                    ?.takeIf { it.isNotBlank() }
                    ?.let(urls::add)
                is ContentBlock.Video -> block.coverUrl?.takeIf { it.isNotBlank() }?.let(urls::add)
                else -> Unit
            }
        }
    }
    return urls.toList()
}

fun nextSharePage(
    neededFrom: Int,
    neededTo: Int,
    fetched: List<ShareFetchedPage>,
    visited: Set<Int>,
    cachedFloors: List<Int> = emptyList(),
): Int? {
    val known = cachedFloors + fetched.flatMap { it.floors }
    if (floorsCover(known, neededFrom, neededTo)) return null
    if (fetched.isEmpty()) {
        val start = if (
            cachedFloors.isNotEmpty() &&
            cachedFloors.min() <= neededFrom &&
            cachedFloors.max() < neededTo
        ) {
            pageForFloor(cachedFloors.max() + 1)
        } else {
            pageForFloor(neededFrom)
        }
        return start.takeIf { it >= 1 && it !in visited }
    }
    val minFloor = known.minOrNull()
    val maxFloor = known.maxOrNull()
    val minPage = fetched.minOf { it.page }
    val maxPage = fetched.maxOf { it.page }
    val highest = fetched.maxBy { it.page }
    if (minFloor != null && minFloor > neededFrom) {
        val previous = minPage - 1
        if (previous >= 1 && previous !in visited) return previous
    }
    if (maxFloor != null && maxFloor < neededTo && highest.hasMore) {
        val next = maxPage + 1
        val total = fetched.maxOf { it.totalPage }
        if (next !in visited && (total <= 0 || next <= total)) return next
    }
    if (neededFrom <= 1 && known.none { it == 1 } && 1 !in visited) return 1
    return null
}

suspend fun loadShareFloors(
    fetchPage: suspend (Int) -> ThreadPage,
    cached: List<Post>,
    blocked: (Post) -> Boolean = { false },
    fromFloor: Int,
    toFloor: Int,
    includeOpening: Boolean,
): ShareLoadResult {
    val range = clampShareRange(fromFloor, toFloor)
    val neededFrom = if (includeOpening) minOf(1, range.from) else range.from
    val neededTo = range.to
    val pool = cached.filterNot(blocked).toMutableList()
    var seenMax = cached.maxOfOrNull { it.floor } ?: 0
    var reachedEnd = false
    var fetchFailed = false
    if (!floorsCover(cached.map { it.floor }, neededFrom, neededTo)) {
        val fetched = mutableListOf<ShareFetchedPage>()
        val visited = mutableSetOf<Int>()
        var guard = 0
        while (guard++ < MAX_SHARE_PAGE_REQUESTS) {
            val page = nextSharePage(neededFrom, neededTo, fetched, visited, cached.map { it.floor }) ?: break
            visited += page
            val threadPage = try {
                fetchPage(page)
            } catch (error: Throwable) {
                fetchFailed = true
                if (pool.isEmpty() && seenMax == 0) throw error
                break
            }
            val slice = sharePostsOf(threadPage)
            val responsePage = threadPage.currentPage.takeIf { it > 0 } ?: page
            visited += responsePage
            fetched += ShareFetchedPage(
                page = responsePage,
                totalPage = threadPage.totalPage,
                hasMore = threadPage.hasMore,
                floors = slice.map { it.floor },
            )
            seenMax = maxOf(seenMax, slice.maxOfOrNull { it.floor } ?: 0)
            if (!threadPage.hasMore) reachedEnd = true
            pool += slice.filterNot(blocked)
        }
    }
    val notes = mutableListOf<String>()
    if (range.clampedToMax) notes += "一次最多 $MAX_SHARE_FLOORS 层"
    if (fetchFailed) notes += "部分楼层加载失败"
    var end = range.to
    if (reachedEnd && seenMax > 0 && seenMax < end) {
        notes += "帖子只到 $seenMax 楼"
        end = seenMax
    }
    val selected = if (range.from > end) {
        if (includeOpening) selectFloors(pool, 1, 1, includeOpening = true) else emptyList()
    } else {
        selectFloors(pool, range.from, end, includeOpening)
    }
    return ShareLoadResult(
        posts = selected,
        fromFloor = range.from,
        toFloor = end,
        includeTitle = includeOpening,
        notice = notes.joinToString("，").ifBlank { null },
    )
}
