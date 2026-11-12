package com.tiebareader.app.core.network

import com.tiebareader.app.core.model.ContentBlock
import com.tiebareader.app.core.model.ImageContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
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
