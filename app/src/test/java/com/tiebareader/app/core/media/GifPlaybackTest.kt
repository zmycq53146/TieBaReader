package com.tiebareader.app.core.media

import com.tiebareader.app.core.model.GifPolicy
import com.tiebareader.app.core.model.ImageContent
import com.tiebareader.app.core.model.ImageQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GifPlaybackTest {
    private fun allowed(
        isAnimated: Boolean = true,
        hasUrl: Boolean = true,
        cached: Boolean = false,
        policy: GifPolicy = GifPolicy.Always,
        dataSaver: Boolean = false,
        imageQuality: ImageQuality = ImageQuality.Smart,
        onWifi: Boolean = true,
    ): Boolean = canPlayGif(
        isAnimated = isAnimated,
        hasUrl = hasUrl,
        cached = cached,
        policy = policy,
        dataSaver = dataSaver,
        imageQuality = imageQuality,
        onWifi = onWifi,
    )

    @Test
    fun stillImagesNeverPlay() {
        assertFalse(allowed(isAnimated = false))
    }

    @Test
    fun missingUrlNeverPlays() {
        assertFalse(allowed(hasUrl = false))
    }

    @Test
    fun cachedGifAlwaysPlays() {
        assertTrue(allowed(cached = true, policy = GifPolicy.Never, dataSaver = true, imageQuality = ImageQuality.Saver))
        assertTrue(allowed(cached = true, policy = GifPolicy.Never, onWifi = false))
    }

    @Test
    fun dataSaverBlocksUncachedPlayback() {
        assertFalse(allowed(policy = GifPolicy.Always, dataSaver = true))
    }

    @Test
    fun saverQualityBlocksUncachedPlayback() {
        assertFalse(allowed(policy = GifPolicy.Always, imageQuality = ImageQuality.Saver))
    }

    @Test
    fun alwaysPolicyPlaysAnyNetwork() {
        assertTrue(allowed(policy = GifPolicy.Always, onWifi = false))
    }

    @Test
    fun wifiOnlyPolicyFollowsNetwork() {
        assertTrue(allowed(policy = GifPolicy.WifiOnly, onWifi = true))
        assertFalse(allowed(policy = GifPolicy.WifiOnly, onWifi = false))
    }

    @Test
    fun neverPolicyStaysStatic() {
        assertFalse(allowed(policy = GifPolicy.Never))
    }

    @Test
    fun gifUrlPrefersAnimatedOriginal() {
        val image = ImageContent(
            thumbnailUrl = "https://x.example/thumb.jpg",
            originalUrl = "https://x.example/anim.gif",
        )
        assertEquals("https://x.example/anim.gif", gifUrlOf(image))
    }

    @Test
    fun gifUrlFallsBackToGifThumbnail() {
        val image = ImageContent(
            thumbnailUrl = "https://x.example/anim.gif",
            originalUrl = "https://x.example/static.jpg",
        )
        assertEquals("https://x.example/anim.gif", gifUrlOf(image))
    }

    @Test
    fun gifUrlFallsBackToOriginalWhenNoGifExtension() {
        val image = ImageContent(
            thumbnailUrl = null,
            originalUrl = "https://x.example/image",
        )
        assertEquals("https://x.example/image", gifUrlOf(image))
    }

    @Test
    fun animatedImageWithSingleUrlCanLoadOriginal() {
        val image = ImageContent(
            thumbnailUrl = "https://x.example/anim.gif",
            originalUrl = "https://x.example/anim.gif",
            isAnimated = true,
        )
        assertTrue(image.hasOriginal)
    }

    @Test
    fun staticImageWithSameUrlHasNoOriginal() {
        val image = ImageContent(
            thumbnailUrl = "https://x.example/static.jpg",
            originalUrl = "https://x.example/static.jpg",
        )
        assertFalse(image.hasOriginal)
    }

    @Test
    fun cachedOriginalAlwaysAutoLoadsInViewer() {
        assertTrue(
            shouldAutoLoadOriginal(
                hasOriginal = true,
                cached = true,
                imageQuality = ImageQuality.Saver,
                dataSaver = true,
                autoLoadOriginal = false,
                onWifi = false,
            ),
        )
        assertFalse(
            shouldAutoLoadOriginal(
                hasOriginal = true,
                cached = false,
                imageQuality = ImageQuality.Smart,
                dataSaver = false,
                autoLoadOriginal = false,
                onWifi = false,
            ),
        )
    }

    @Test
    fun cachedGifAlwaysAutoPlaysInViewer() {
        assertTrue(shouldAutoPlayGif(policy = GifPolicy.Never, onWifi = false, cached = true))
        assertTrue(shouldAutoPlayGif(policy = GifPolicy.WifiOnly, onWifi = false, cached = true))
        assertFalse(shouldAutoPlayGif(policy = GifPolicy.WifiOnly, onWifi = false, cached = false))
    }
}
