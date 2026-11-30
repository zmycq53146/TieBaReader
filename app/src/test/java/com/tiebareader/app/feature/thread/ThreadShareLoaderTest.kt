package com.tiebareader.app.feature.thread

import com.tiebareader.app.core.model.ContentBlock
import com.tiebareader.app.core.model.Forum
import com.tiebareader.app.core.model.ImageContent
import com.tiebareader.app.core.model.Post
import com.tiebareader.app.core.model.ThreadPage
import com.tiebareader.app.core.model.ThreadSummary
import com.tiebareader.app.core.model.UserSummary
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreadShareLoaderTest {
    @Test
    fun clampKeepsShortRange() {
        val range = clampShareRange(5, 10)
        assertEquals(5, range.from)
        assertEquals(10, range.to)
        assertFalse(range.clampedToMax)
    }

    @Test
    fun clampLimitsToThirtyFloors() {
        val range = clampShareRange(1, 50)
        assertEquals(1, range.from)
        assertEquals(30, range.to)
        assertTrue(range.clampedToMax)
    }

    @Test
    fun selectFloorsSortsAndDedupesOpening() {
        val posts = listOf(post(3), post(1), post(2), post(1, id = 99))
        val selected = selectFloors(posts, from = 1, to = 3, includeOpening = true)
        assertEquals(listOf(1, 2, 3), selected.map { it.floor })
        assertEquals(1, selected.count { it.floor == 1 })
    }

    @Test
    fun selectFloorsPrependsFloorOneWhenRangeStartsLater() {
        val posts = listOf(post(8), post(1), post(5))
        val selected = selectFloors(posts, from = 5, to = 8, includeOpening = true)
        assertEquals(listOf(1, 5, 8), selected.map { it.floor })
    }

    @Test
    fun selectFloorsOmitsOpeningWhenUnchecked() {
        val posts = listOf(post(1), post(5), post(8))
        val selected = selectFloors(posts, from = 5, to = 8, includeOpening = false)
        assertEquals(listOf(5, 8), selected.map { it.floor })
    }

    @Test
    fun selectFloorsSkipsMissingFloors() {
        val selected = selectFloors(listOf(post(2), post(4)), from = 2, to = 5, includeOpening = false)
        assertEquals(listOf(2, 4), selected.map { it.floor })
    }

    @Test
    fun nextPageUsesCachePrefix() {
        assertNull(
            nextSharePage(
                neededFrom = 1,
                neededTo = 10,
                fetched = emptyList(),
                visited = emptySet(),
                cachedFloors = (1..15).toList(),
            ),
        )
        assertEquals(
            2,
            nextSharePage(
                neededFrom = 1,
                neededTo = 30,
                fetched = emptyList(),
                visited = emptySet(),
                cachedFloors = (1..15).toList(),
            ),
        )
    }

    @Test
    fun nextPageWalksForwardThenStops() {
        val first = ShareFetchedPage(page = 2, totalPage = 4, hasMore = true, floors = (16..30).toList())
        assertEquals(
            3,
            nextSharePage(20, 40, listOf(first), emptySet()),
        )
        val done = ShareFetchedPage(page = 1, totalPage = 1, hasMore = false, floors = (1..12).toList())
        assertNull(nextSharePage(1, 30, listOf(done), setOf(1)))
    }

    @Test
    fun nextPageStepsBackwardWhenFirstPageStartsTooLate() {
        val late = ShareFetchedPage(page = 3, totalPage = 5, hasMore = true, floors = (40..50).toList())
        assertEquals(2, nextSharePage(10, 20, listOf(late), visited = setOf(3)))
    }

    @Test
    fun loadUsesCacheWhenRangeIsCovered() = runBlocking {
        var fetches = 0
        val result = loadShareFloors(
            fetchPage = {
                fetches += 1
                error("should not fetch")
            },
            cached = (1..15).map { post(it) },
            fromFloor = 1,
            toFloor = 10,
            includeOpening = true,
        )
        assertEquals(0, fetches)
        assertEquals((1..10).toList(), result.posts.map { it.floor })
        assertTrue(result.includeTitle)
    }

    @Test
    fun loadFetchesUntilThreadEndsAndReportsBothLimits() = runBlocking {
        val result = loadShareFloors(
            fetchPage = { page -> threadPage(page, if (page == 1) 1..15 else 16..20, hasMore = page < 2, total = 2) },
            cached = emptyList(),
            fromFloor = 1,
            toFloor = 40,
            includeOpening = true,
        )
        assertEquals((1..20).toList(), result.posts.map { it.floor })
        assertEquals(20, result.toFloor)
        val notice = result.notice.orEmpty()
        assertTrue(notice.contains("30"))
        assertTrue(notice.contains("20"))
    }

    @Test
    fun loadSkipsBlockedFloorWithoutDroppingTheRange() = runBlocking {
        val result = loadShareFloors(
            fetchPage = { error("should not fetch") },
            cached = (1..3).map { post(it) },
            blocked = { it.floor == 2 },
            fromFloor = 1,
            toFloor = 3,
            includeOpening = false,
        )
        assertEquals(listOf(1, 3), result.posts.map { it.floor })
        assertEquals(3, result.toFloor)
        assertNull(result.notice)
    }

    @Test
    fun imageUrlsPreferThumbnailsCoversAndPortraits() {
        val urls = shareImageUrls(
            listOf(
                post(
                    floor = 1,
                    blocks = listOf(
                        ContentBlock.Image(ImageContent("https://img/thumb", "https://img/full")),
                        ContentBlock.Emoticon(code = "x", imageUrl = "https://img/emoji"),
                        ContentBlock.Video(coverUrl = "https://img/cover", webUrl = null),
                    ),
                    portrait = "https://img/avatar",
                ),
            ),
        )
        assertEquals(
            listOf("https://img/avatar", "https://img/thumb", "https://img/emoji", "https://img/cover"),
            urls,
        )
    }

    private fun post(
        floor: Int,
        id: Int = floor,
        blocks: List<ContentBlock> = listOf(ContentBlock.Text("f$floor")),
        portrait: String? = null,
    ) = Post(
        id = id.toULong(),
        threadId = 1,
        floor = floor,
        author = UserSummary(id = floor.toLong(), name = "u$floor", portraitUrl = portrait),
        blocks = blocks,
    )

    private fun threadPage(page: Int, floors: IntRange, hasMore: Boolean, total: Int): ThreadPage {
        val posts = floors.map { post(it) }
        return ThreadPage(
            thread = ThreadSummary(id = 9, title = "title"),
            forum = Forum(name = "bar"),
            mainPost = posts.firstOrNull { it.floor == 1 },
            posts = posts,
            currentPage = page,
            totalPage = total,
            hasMore = hasMore,
        )
    }
}
