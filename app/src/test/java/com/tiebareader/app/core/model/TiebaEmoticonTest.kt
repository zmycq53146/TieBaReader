package com.tiebareader.app.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TiebaEmoticonTest {
    @Test
    fun resolvesClassicEmoticonFromCode() {
        val emoticon = ContentBlock.Emoticon(code = "image_emoticon25", name = "滑稽")

        assertEquals("https://tb2.bdstatic.com/tb/editor/images/client/image_emoticon25.png", TiebaEmoticon.imageUrl(emoticon))
        assertEquals("[滑稽]", TiebaEmoticon.label(emoticon))
    }

    @Test
    fun resolvesClassicEmoticonFromNameOnly() {
        val emoticon = ContentBlock.Emoticon(code = "", name = "笑眼")

        assertEquals("https://tb2.bdstatic.com/tb/editor/images/client/image_emoticon22.png", TiebaEmoticon.imageUrl(emoticon))
        assertEquals("[笑眼]", TiebaEmoticon.label(emoticon))
    }

    @Test
    fun resolvesBracketedName() {
        val emoticon = ContentBlock.Emoticon(code = "[吃瓜]")

        assertEquals("https://tb2.bdstatic.com/tb/editor/images/client/image_emoticon86.png", TiebaEmoticon.imageUrl(emoticon))
        assertEquals("[吃瓜]", TiebaEmoticon.label(emoticon))
    }

    @Test
    fun resolvesPackEmoticon() {
        val emoticon = ContentBlock.Emoticon(code = "bearchildren_05")

        assertEquals("https://tb2.bdstatic.com/tb/editor/images/bearchildren/bearchildren_05.gif", TiebaEmoticon.imageUrl(emoticon))
        assertEquals("[表情]", TiebaEmoticon.label(emoticon))
    }

    @Test
    fun keepsExplicitImageUrl() {
        val emoticon = ContentBlock.Emoticon(
            code = "unknown",
            name = "自定义",
            imageUrl = "https://example.com/emoticon.gif",
        )

        assertEquals("https://example.com/emoticon.gif", TiebaEmoticon.imageUrl(emoticon))
        assertEquals("[自定义]", TiebaEmoticon.label(emoticon))
    }

    @Test
    fun expandsInlineEmoticonMarkers() {
        val blocks = TiebaEmoticon.expandText("支持[笑眼]和#(滑稽)")

        assertEquals(ContentBlock.Text("支持"), blocks[0])
        assertEquals(ContentBlock.Emoticon("笑眼", "笑眼"), blocks[1])
        assertEquals(ContentBlock.Text("和"), blocks[2])
        assertEquals(ContentBlock.Emoticon("滑稽", "滑稽"), blocks[3])
    }

    @Test
    fun keepsUnknownBracketText() {
        val blocks = TiebaEmoticon.expandText("看[图片]")

        assertEquals(listOf(ContentBlock.Text("看[图片]")), blocks)
    }

    @Test
    fun buildsComposerInsertionText() {
        assertEquals("#(滑稽)", TiebaEmoticon.insertionText("滑稽"))
    }

    @Test
    fun exposesPickerItemsWithImageUrls() {
        val item = TiebaEmoticon.pickerItems.first { it.name == "滑稽" }

        assertEquals("https://tb2.bdstatic.com/tb/editor/images/client/image_emoticon25.png", item.imageUrl)
    }

    @Test
    fun fallsBackToPlainText() {
        val emoticon = ContentBlock.Emoticon(code = "unknown_code", name = "未知")

        assertNull(TiebaEmoticon.imageUrl(emoticon))
        assertEquals("[未知]", TiebaEmoticon.label(emoticon))
    }
}
