package com.tiebareader.app.feature.sign

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tiebareader.app.core.design.theme.LocalAnimationLevel
import com.tiebareader.app.core.design.theme.LocalSignColors
import com.tiebareader.app.core.model.Forum
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SignCooldownOrb(
    phase: SignPhase,
    cooldownProgress: Float,
    forum: Forum?,
    isCoolingDown: Boolean,
    modifier: Modifier = Modifier,
    diameter: Dp = 128.dp,
) {
    val level = LocalAnimationLevel.current
    val colors = LocalSignColors.current
    val outline = MaterialTheme.colorScheme.outline

    val ringBrush = Brush.sweepGradient(
        listOf(colors.ringStart, colors.ringMid, colors.ringEnd, colors.ringMid, colors.ringStart),
    )
    val doneBrush = Brush.sweepGradient(
        listOf(colors.successSoft, colors.success, colors.successSoft, colors.success),
    )
    val glyphBrush = Brush.linearGradient(listOf(colors.glyphStart, colors.glyphEnd))

    val animatedProgress by animateFloatAsState(
        targetValue = cooldownProgress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 160, easing = LinearEasing),
        label = "cooldownProgress",
    )

    val isDone = phase == SignPhase.DONE
    val isSigningRequest = phase == SignPhase.SIGNING && !isCoolingDown
    val isDimmed = phase == SignPhase.PAUSED

    val breathScale: Float
    val spinAngle: Float
    if (level == 0) {
        breathScale = 1f
        spinAngle = 0f
    } else {
        val transition = rememberInfiniteTransition(label = "orb")
        breathScale = transition.animateFloat(
            initialValue = 1f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "breath",
        ).value
        spinAngle = transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "spin",
        ).value
    }

    val appear = remember { Animatable(if (level == 0) 1f else 0.92f) }
    val appearAlpha = remember { Animatable(if (level == 0) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (level > 0) {
            launch { appear.animateTo(1f, tween(320, easing = FastOutSlowInEasing)) }
            appearAlpha.animateTo(1f, tween(240))
        }
    }

    val contentKey = when {
        isDone -> "done"
        forum != null -> "forum"
        else -> "glyph"
    }

    Box(
        modifier
            .size(diameter)
            .scale(appear.value)
            .alpha(appearAlpha.value * if (isDimmed) 0.6f else 1f),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(diameter)) {
            val strokeWidth = 7.dp.toPx()
            val inset = strokeWidth / 2f + 3.dp.toPx()
            val radius = this.size.minDimension / 2f - inset
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val arcTopLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2f, radius * 2f)
            val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)

            drawCircle(
                color = if (isDone) colors.success.copy(alpha = 0.14f) else colors.ringTrack,
                radius = radius,
                style = Stroke(strokeWidth),
            )

            when {
                isDone -> {
                    drawArc(
                        brush = doneBrush,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = stroke,
                    )
                }
                isSigningRequest -> {
                    rotate(spinAngle, center) {
                        drawArc(
                            brush = ringBrush,
                            startAngle = -90f,
                            sweepAngle = 110f,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = stroke,
                        )
                    }
                }
                else -> {
                    val sweep = 360f * animatedProgress
                    if (sweep > 0.5f) {
                        drawArc(
                            brush = ringBrush,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = stroke,
                        )
                        val tipAngle = Math.toRadians((-90f + sweep).toDouble())
                        val tip = Offset(
                            center.x + radius * cos(tipAngle).toFloat(),
                            center.y + radius * sin(tipAngle).toFloat(),
                        )
                        if (level > 0) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(colors.ringGlow.copy(alpha = 0.55f), Color.Transparent),
                                    center = tip,
                                    radius = strokeWidth * 2.4f,
                                ),
                                radius = strokeWidth * 2.4f,
                                center = tip,
                            )
                            drawCircle(color = colors.ringGlow, radius = strokeWidth * 0.55f, center = tip)
                        }
                    }
                }
            }
        }

        val centerScale = if (isSigningRequest) breathScale else 1f
        Box(Modifier.scale(centerScale), contentAlignment = Alignment.Center) {
            if (level == 0) {
                OrbContentBody(contentKey, forum, glyphBrush, colors.success, outline, level)
            } else {
                Crossfade(
                    targetState = contentKey,
                    animationSpec = tween(durationMillis = 220),
                    label = "orbCenter",
                ) { key ->
                    OrbContentBody(key, forum, glyphBrush, colors.success, outline, level)
                }
            }
        }
    }
}

@Composable
private fun OrbContentBody(
    key: String,
    forum: Forum?,
    glyphBrush: Brush,
    doneColor: Color,
    outline: Color,
    level: Int,
) {
    when (key) {
        "done" -> DoneBody(doneColor, level)
        "forum" -> AvatarBody(forum, outline, level)
        else -> GlyphBody(glyphBrush)
    }
}

@Composable
private fun GlyphBody(brush: Brush) {
    Text(
        text = "贴",
        style = TextStyle(
            fontSize = 42.sp,
            fontWeight = FontWeight.Bold,
            brush = brush,
        ),
    )
}

@Composable
private fun AvatarBody(forum: Forum?, outline: Color, level: Int) {
    if (level == 0) {
        forum?.let { AvatarRing(it, outline) }
        return
    }
    AnimatedContent(
        targetState = forum,
        transitionSpec = {
            (scaleIn(initialScale = 0.86f, animationSpec = tween(260)) + fadeIn(tween(220))) togetherWith
                (scaleOut(targetScale = 1.10f, animationSpec = tween(200)) + fadeOut(tween(160))) using
                SizeTransform(clip = false)
        },
        label = "orbAvatar",
    ) { target ->
        target?.let { AvatarRing(it, outline) }
    }
}

@Composable
private fun AvatarRing(forum: Forum, outline: Color) {
    Box(
        Modifier
            .size(92.dp)
            .clip(CircleShape)
            .border(1.dp, outline.copy(alpha = 0.14f), CircleShape),
    ) {
        SignAvatarCircle(forum, 92.dp)
    }
}

@Composable
private fun DoneBody(color: Color, level: Int) {
    val scale = remember { Animatable(if (level == 0) 1f else 0.6f) }
    LaunchedEffect(Unit) {
        if (level > 0) {
            scale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
        }
    }
    Icon(
        imageVector = Icons.Rounded.Check,
        contentDescription = null,
        tint = color,
        modifier = Modifier
            .size(46.dp)
            .scale(scale.value),
    )
}
