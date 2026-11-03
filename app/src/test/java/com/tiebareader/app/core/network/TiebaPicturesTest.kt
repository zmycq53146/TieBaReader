package com.tiebareader.app.core.network

import org.junit.Assert.assertEquals
import org.junit.Test

class TiebaPicturesTest {
    @Test
    fun appendsPictureTagsToContent() {
        val content = TiebaPictures.appendTags(
            "hello",
            listOf(UploadedPicture("pic-1", 640, 480)),
        )

        assertEquals("hello\n#(pic,pic-1,640,480)", content)
    }

    @Test
    fun appendsMultiplePictureTags() {
        val content = TiebaPictures.appendTags(
            "hello",
            listOf(
                UploadedPicture("pic-1", 640, 480),
                UploadedPicture("pic-2", 100, 200),
            ),
        )

        assertEquals("hello\n#(pic,pic-1,640,480)\n#(pic,pic-2,100,200)", content)
    }

    @Test
    fun usesOnlyTagsForBlankContent() {
        val content = TiebaPictures.appendTags(
            " ",
            listOf(UploadedPicture("pic-1", 640, 480)),
        )

        assertEquals("#(pic,pic-1,640,480)", content)
    }

    @Test
    fun keepsContentWhenThereAreNoPictures() {
        assertEquals("hello", TiebaPictures.appendTags("hello", emptyList()))
    }
}
