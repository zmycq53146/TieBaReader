package com.tiebareader.app.core.design

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object Adaptive {
    val RailBreakpoint: Dp = 600.dp
    val FeedMinColumnWidth: Dp = 280.dp
    val FeedMaxWidth: Dp = 1400.dp
    val ReadingMaxWidth: Dp = 760.dp
    val ThreadReadingMaxWidth: Dp = 640.dp
    val ToolRailWidth: Dp = 72.dp
    val BottomBarHeight: Dp = 64.dp
    val FeedImageMaxHeight: Dp = 320.dp
    val DetailImageMaxHeight: Dp = 520.dp
    const val TallImageAspectThreshold: Float = 1f / 3f

    fun sidePadding(
        availableWidth: Dp,
        maxContentWidth: Dp,
        minPadding: Dp = 12.dp,
    ): Dp {
        val centered = (availableWidth - maxContentWidth) / 2
        return if (centered > minPadding) centered else minPadding
    }
}
