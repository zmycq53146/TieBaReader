package com.tiebalite.app.feature.forum

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tiebalite.app.TiebaApplication
import com.tiebalite.app.core.data.AppSettings
import com.tiebalite.app.core.design.component.EmptyState
import com.tiebalite.app.core.design.displayForumName
import com.tiebalite.app.feature.home.userMessage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComposerScreen(
    forumId: Long,
    forumName: String,
    onBack: () -> Unit,
    onLogin: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as TiebaApplication
    val account by app.container.accountStore.account.collectAsStateWithLifecycle()
    val settings by app.container.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                title = { Text("发布到 ${displayForumName(forumName)}") },
                actions = {
                    IconButton(
                        enabled = title.isNotBlank() && content.isNotBlank() && !sending && account != null && settings.writesEnabled,
                        onClick = {
                            val user = account ?: return@IconButton
                            scope.launch {
                                sending = true
                                runCatching {
                                    app.container.client.newThread(user, forumId, forumName, title.trim(), content.trim())
                                }.onSuccess {
                                    sending = false
                                    snackbar.showSnackbar("发布成功")
                                    onBack()
                                }.onFailure {
                                    sending = false
                                    snackbar.showSnackbar(it.userMessage())
                                }
                            }
                        },
                    ) {
                        Icon(Icons.Outlined.Send, contentDescription = "发布")
                    }
                },
            )
        },
    ) { padding ->
        when {
            account == null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyState("需要登录", "登录后才能发布主题。")
                    Button(onClick = onLogin) { Text("去登录") }
                }
            }
            !settings.writesEnabled -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                EmptyState("发布功能已关闭", "请先在设置 → 实验功能中阅读风险提示并开启。")
            }
            else -> Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "内容发布使用非官方接口，可能触发删帖或账号风控。失败时不会自动重试。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 80) title = it },
                    label = { Text("标题") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { if (it.length <= 5000) content = it },
                    label = { Text("正文") },
                    minLines = 10,
                    modifier = Modifier.fillMaxWidth(),
                    supportingText = {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Text("${content.length} / 5000")
                        }
                    },
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f))
                    if (sending) {
                        Text("发送中…", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Text("图片上传将在后续版本开放", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                    }
                }
            }
        }
    }
}
