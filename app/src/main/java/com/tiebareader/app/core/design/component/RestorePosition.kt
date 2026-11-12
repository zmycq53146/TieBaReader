package com.tiebareader.app.core.design.component

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.tiebareader.app.core.design.theme.LocalAnimationLevel
import com.tiebareader.app.core.design.theme.LocalHapticsEnabled
import kotlinx.coroutines.delay

@Composable
fun RestorePositionPill(
    label: String,
    visible: Boolean,
    listState: LazyListState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hideDelayMillis: Long = 5_000L,
) {
    val hapticsEnabled = LocalHapticsEnabled.current
    val view = LocalView.current
    val animationLevel = LocalAnimationLevel.current
    var dismissed by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (visible) dismissed = false
    }

    val shown = visible && !dismissed

    LaunchedEffect(shown, hideDelayMillis) {
        if (shown) {
            delay(hideDelayMillis)
            dismissed = true
        }
    }

    LaunchedEffect(shown) {
        if (!shown) return@LaunchedEffect
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            if (scrolling) dismissed = true
        }
    }

    val enterMs = if (animationLevel == 0) 0 else 200
    val exitMs = if (animationLevel == 0) 0 else 250

    AnimatedVisibility(
        visible = shown,
        modifier = modifier,
        enter = fadeIn(tween(enterMs)) +
            scaleIn(animationSpec = tween(enterMs), initialScale = 0.85f) +
            slideInVertically(animationSpec = tween(enterMs)) { it / 2 },
        exit = fadeOut(tween(exitMs)) +
            scaleOut(animationSpec = tween(exitMs), targetScale = 0.85f) +
            slideOutVertically(animationSpec = tween(exitMs)) { it / 2 },
    ) {
        Button(
            onClick = {
                if (hapticsEnabled) {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
                dismissed = true
                onClick()
            },
            modifier = Modifier.height(48.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
            contentPadding = PaddingValues(horizontal = 16.dp),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 6.dp,
                pressedElevation = 8.dp,
                focusedElevation = 8.dp,
                hoveredElevation = 8.dp,
                disabledElevation = 0.dp,
            ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Rounded.History,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }
}
