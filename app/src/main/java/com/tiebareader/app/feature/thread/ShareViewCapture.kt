package com.tiebareader.app.feature.thread

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.tiebareader.app.core.share.ShareBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val TAG = "ShareCapture"

internal suspend fun captureComposableJpegs(
    context: Context,
    widthPx: Int,
    content: @Composable () -> Unit,
): List<ByteArray> = withContext(Dispatchers.Main.immediate) {
    val activity = context.findActivity() ?: return@withContext emptyList()
    val parent = activity.window.decorView as? ViewGroup ?: return@withContext emptyList()
    val width = widthPx.coerceAtLeast(1)
    val view = ComposeView(activity).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        alpha = 0f
        translationX = 100000f
        setContent(content)
    }
    parent.addView(view, FrameLayout.LayoutParams(width, FrameLayout.LayoutParams.WRAP_CONTENT))
    try {
        var stableHeight = 0
        var stableCount = 0
        var attempts = 0
        while (attempts < 16 && stableCount < 2) {
            attempts += 1
            measureFull(view, width)
            withFrameNanos { }
            val height = view.measuredHeight
            if (height > 0 && height == stableHeight) {
                stableCount += 1
            } else {
                stableHeight = height
                stableCount = 0
            }
            if (stableCount < 2) delay(40)
        }
        measureFull(view, width)
        if (view.measuredWidth <= 0 || view.measuredHeight <= 0) return@withContext emptyList()
        val bitmaps = drawViewSlices(view)
        if (bitmaps.none { it.hasInk() }) {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
            Log.e(TAG, "view capture produced a blank bitmap")
            return@withContext emptyList()
        }
        withContext(Dispatchers.Default) { ShareBitmap.packJpegs(bitmaps) }
    } catch (error: Throwable) {
        Log.e(TAG, "view capture failed", error)
        emptyList()
    } finally {
        parent.removeView(view)
    }
}

private fun measureFull(view: View, width: Int) {
    view.measure(
        View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
    )
    view.layout(0, 0, view.measuredWidth, view.measuredHeight)
}

private fun drawViewSlices(view: View, maxHeight: Int = ShareBitmap.MAX_SLICE_HEIGHT): List<Bitmap> {
    val width = view.measuredWidth
    val height = view.measuredHeight
    if (width <= 0 || height <= 0) return emptyList()
    val slices = mutableListOf<Bitmap>()
    var top = 0
    while (top < height) {
        val sliceHeight = minOf(maxHeight, height - top)
        val bitmap = Bitmap.createBitmap(width, sliceHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        canvas.translate(0f, -top.toFloat())
        view.draw(canvas)
        slices += bitmap
        top += sliceHeight
    }
    return slices
}

private fun Bitmap.hasInk(): Boolean {
    if (width <= 0 || height <= 0) return false
    val stepX = (width / 12).coerceAtLeast(1)
    val stepY = (height / 12).coerceAtLeast(1)
    var y = 0
    while (y < height) {
        var x = 0
        while (x < width) {
            if (getPixel(x, y) != Color.WHITE) return true
            x += stepX
        }
        y += stepY
    }
    return false
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
