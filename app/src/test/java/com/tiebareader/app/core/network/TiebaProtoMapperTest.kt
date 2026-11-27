package com.tiebareader.app.core.network

import com.tiebareader.app.core.model.Account
import com.tiebareader.app.core.model.ContentBlock
import com.tiebareader.app.core.model.ImageContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import tieba.GetLevelInfo
import tieba.MediaOuterClass.Media
import tieba.PbContentOuterClass.PbContent
import tieba.ThreadInfoOuterClass.ThreadInfo

class TiebaProtoMapperTest {
    @Test
    fun animatedContentDoesNotRequireGifExtension() {
        val content = PbContent.newBuilder()
            .setType(20)
            .setCdnSrc("https://imgsrc.baidu.com/forum/preview.jpg")
            .setOriginSrc("https://tiebapic.baidu.com/forum/pic/item/static")
            .setDynamic("https://tiebapic.baidu.com/forum/pic/item/animated")
            .build()
        val thread = ThreadInfo.newBuilder().setId(1).addFirstPostContent(content).build()

        val image = imageOf(thread)

        assertTrue(image.isAnimated)
        assertEquals("https://tiebapic.baidu.com/forum/pic/item/animated", image.originalUrl)
    }

    @Test
    fun staticMediaWithRepeatedDynamicThumbnailIsNotAnimated() {
        val preview = "https://imgsrc.baidu.com/forum/preview.jpg"
        val original = "https://tiebapic.baidu.com/forum/pic/item/static.jpg"
        val media = Media.newBuilder()
            .setType(3)
            .setBigPic(preview)
            .setOriginPic(original)
            .setDynamicPic(preview)
            .build()
        val thread = ThreadInfo.newBuilder().setId(1).addMedia(media).build()

        val image = imageOf(thread)

        assertFalse(image.isAnimated)
        assertEquals(original, image.originalUrl)
    }

    @Test
    fun forumLevelRequestKeepsForumIdAndAccountOnWireFields() {
        val builder = TiebaRequestBuilder(
            TiebaDeviceProfile(
                clientId = "test-client",
                osVersion = "14",
                model = "test-model",
                brand = "test-brand",
                screenWidthPixels = 1080,
                screenHeightPixels = 2400,
                screenDensity = 3.0,
                androidId = "0123456789abcdef",
            ),
        )
        val account = Account(
            uid = "42",
            name = "tester",
            portraitUrl = null,
            bduss = "test-bduss",
            stoken = "test-stoken",
        )

        val request = TiebaProtoFactory(builder).forumLevel(account, 123456L)
        val decoded = GetLevelInfo.GetLevelInfoRequest.parseFrom(request.toByteArray())

        assertEquals(123456L, decoded.data.getForumId())
        assertEquals("test-bduss", decoded.data.common.getBDUSS())
        assertEquals("test-stoken", decoded.data.common.getStoken())
    }

    @Test
    fun forumLevelResponseDecodesHandWrittenWireFixture() {
        val levelName = "资深吧友"
        val encodedName = levelName.toByteArray(Charsets.UTF_8)
        assertEquals(12, encodedName.size)
        val payload = byteArrayOf(
            0x0A, 0x12, // data, 18 bytes
            0x10, 0x01, // is_like = 1
            0x18, 0x0C, // user_level = 12
            0x22, 0x0C, // level_name, 12 bytes
        ) + encodedName

        val response = GetLevelInfo.GetLevelInfoResponse.parseFrom(payload)
        val level = TiebaProtoMapper.forumLevel(response)

        assertEquals(12, level.userLevel)
        assertEquals(levelName, level.levelName)
        assertTrue(level.isFollowed)
    }

    @Test
    fun duplicateMediaKeepsAnimatedMetadata() {
        val preview = "https://imgsrc.baidu.com/forum/preview.jpg"
        val content = PbContent.newBuilder()
            .setType(3)
            .setCdnSrc(preview)
            .setOriginSrc("https://tiebapic.baidu.com/forum/pic/item/static")
            .build()
        val media = Media.newBuilder()
            .setType(20)
            .setBigPic(preview)
            .setOriginPic("https://tiebapic.baidu.com/forum/pic/item/static")
            .setDynamicPic("https://tiebapic.baidu.com/forum/pic/item/animated")
            .build()
        val thread = ThreadInfo.newBuilder()
            .setId(1)
            .addFirstPostContent(content)
            .addMedia(media)
            .build()

        val images = TiebaProtoMapper.thread(thread, emptyMap()).blocks.filterIsInstance<ContentBlock.Image>()
        val image = images.single().content

        assertTrue(image.isAnimated)
        assertEquals(preview, image.thumbnailUrl)
        assertEquals("https://tiebapic.baidu.com/forum/pic/item/animated", image.originalUrl)
    }

    private fun imageOf(thread: ThreadInfo): ImageContent =
        TiebaProtoMapper.thread(thread, emptyMap()).blocks.filterIsInstance<ContentBlock.Image>().single().content
}
