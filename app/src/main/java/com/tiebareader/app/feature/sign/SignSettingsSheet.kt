package com.tiebareader.app.feature.sign

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tiebareader.app.core.design.component.HorizontalDivider
import com.tiebareader.app.core.model.SignPace

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignSettingsSheet(
    state: SignManageUiState,
    onDismiss: () -> Unit,
    onRandomOrderChange: (Boolean) -> Unit,
    onSkipSignedChange: (Boolean) -> Unit,
    onPaceChange: (SignPace) -> Unit,
    onRestEnabledChange: (Boolean) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "签到设置",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "调整签到顺序与节奏，修改会立即保存",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SettingsSection("签到顺序") {
                SwitchRow(
                    title = "随机顺序",
                    subtitle = "打乱签到顺序，降低风控风险",
                    checked = state.randomOrder,
                    onCheckedChange = onRandomOrderChange,
                )
                HorizontalDivider()
                SwitchRow(
                    title = "跳过已签到",
                    subtitle = "今日已签到的贴吧不再重复签到",
                    checked = state.skipSigned,
                    onCheckedChange = onSkipSignedChange,
                )
            }

            SettingsSection("签到节奏") {
                Column(
                    Modifier.padding(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SignPace.entries.forEach { pace ->
                            FilterChip(
                                selected = pace == state.pace,
                                onClick = { onPaceChange(pace) },
                                label = { Text(pace.label) },
                            )
                        }
                    }
                    Text(
                        buildString {
                            append(
                                "间隔约 ${state.pace.minDelayMs.formatDelaySeconds()}~" +
                                    "${state.pace.maxDelayMs.formatDelaySeconds()} 秒",
                            )
                            if (state.restEnabled) {
                                append(
                                    " · 每 ${state.pace.restEvery} 个休息 " +
                                        "${state.pace.restMinMs.formatDelaySeconds()}~" +
                                        "${state.pace.restMaxMs.formatDelaySeconds()} 秒",
                                )
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider()
                SwitchRow(
                    title = "节奏休息",
                    subtitle = if (state.restEnabled) {
                        "每 ${state.pace.restEvery} 个休息 " +
                            "${state.pace.restMinMs.formatDelaySeconds()}~" +
                            "${state.pace.restMaxMs.formatDelaySeconds()} 秒"
                    } else {
                        "关闭后连续签到，不插入长休息"
                    },
                    checked = state.restEnabled,
                    onCheckedChange = onRestEnabledChange,
                )
            }

            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("完成")
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 2.dp),
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
