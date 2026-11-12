package com.tiebareader.app.feature.media

import com.tiebareader.app.core.media.isAnimatedImage
import com.tiebareader.app.core.model.ImageContent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MediaViewerRequest(
    val images: List<ImageContent>,
    val initialIndex: Int,
)

class MediaViewerController {
    private val _request = MutableStateFlow<MediaViewerRequest?>(null)
    val request: StateFlow<MediaViewerRequest?> = _request.asStateFlow()

    fun open(images: List<ImageContent>, index: Int) {
        if (images.isEmpty()) return
        val resolved = images.map { image ->
            if (isAnimatedImage(image)) image.copy(isAnimated = true) else image
        }
        _request.value = MediaViewerRequest(resolved, index.coerceIn(0, images.lastIndex))
    }

    fun close() {
        _request.value = null
    }
}
