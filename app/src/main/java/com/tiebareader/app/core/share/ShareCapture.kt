package com.tiebareader.app.core.share

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.layer.GraphicsLayer
import coil3.compose.AsyncImagePainter

class ShareImageTracker {
    private val pending = mutableStateMapOf<String, Int>()

    val pendingCount: Int
        get() = pending.values.sum()

    fun watch(key: String) {
        pending[key] = (pending[key] ?: 0) + 1
    }

    fun settle(key: String) {
        val left = (pending[key] ?: return) - 1
        if (left <= 0) pending.remove(key) else pending[key] = left
    }
}

class ShareCaptureHost {
    private val layers = mutableStateMapOf<Int, GraphicsLayer>()

    fun set(index: Int, layer: GraphicsLayer) {
        layers[index] = layer
    }

    fun remove(index: Int, layer: GraphicsLayer) {
        if (layers[index] === layer) layers.remove(index)
    }

    fun ordered(): List<GraphicsLayer> = layers.entries.sortedBy { it.key }.map { it.value }
}

val LocalShareImageTracker = staticCompositionLocalOf<ShareImageTracker?> { null }
val LocalShareCaptureHost = staticCompositionLocalOf<ShareCaptureHost?> { null }

@Composable
fun TrackShareImage(model: Any?, state: AsyncImagePainter.State) {
    val tracker = LocalShareImageTracker.current ?: return
    val key = model?.toString()?.takeIf { it.isNotBlank() } ?: return
    val settled = remember(key) { booleanArrayOf(false) }
    DisposableEffect(tracker, key) {
        tracker.watch(key)
        onDispose {
            if (!settled[0]) tracker.settle(key)
        }
    }
    LaunchedEffect(tracker, key, state) {
        if (settled[0]) return@LaunchedEffect
        if (state is AsyncImagePainter.State.Success || state is AsyncImagePainter.State.Error) {
            settled[0] = true
            tracker.settle(key)
        }
    }
}
