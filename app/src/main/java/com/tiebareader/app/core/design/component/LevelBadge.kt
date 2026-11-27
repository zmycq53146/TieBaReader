package com.tiebareader.app.core.design.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tiebareader.app.core.design.theme.LocalDarkTheme

/**
 * 贴吧吧内等级徽章。等级来自当前吧的 User.level_id，只在大于 0 时显示。
 */
@Composable
fun LevelBadge(
    level: Int,
    modifier: Modifier = Modifier,
) {
    if (level <= 0) return
    val content = levelContentColor(level)
    Text(
        text = "Lv.$level",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = content,
        maxLines = 1,
        overflow = TextOverflow.Clip,
        modifier = modifier
            .semantics { contentDescription = "本吧等级 $level" }
            .clip(RoundedCornerShape(4.dp))
            .background(content.copy(alpha = 0.16f))
            .padding(horizontal = 4.dp, vertical = 1.dp),
    )
}

@Composable
private fun levelContentColor(level: Int): Color {
    val dark = LocalDarkTheme.current
    return when {
        level <= 3 -> if (dark) Color(0xFF81C784) else Color(0xFF2E7D32)
        level <= 9 -> if (dark) Color(0xFF64B5F6) else Color(0xFF1565C0)
        level <= 15 -> if (dark) Color(0xFFFFD54F) else Color(0xFFB26A00)
        else -> if (dark) Color(0xFFFF8A65) else Color(0xFFC62828)
    }
}
