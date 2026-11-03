package com.tiebareader.app.feature.forum

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.InsertPhoto
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import com.tiebareader.app.core.design.component.CompactTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.data.AppSettings
import com.tiebareader.app.core.design.component.ComposerImageStrip
import com.tiebareader.app.core.design.component.EmoticonPicker
import com.tiebareader.app.core.design.component.EmptyState
import com.tiebareader.app.core.design.component.MAX_COMPOSER_IMAGES
import com.tiebareader.app.core.design.component.MAX_CONTENT_LENGTH
import com.tiebareader.app.core.design.displayForumName
import com.tiebareader.app.core.model.TiebaEmoticon
import com.tiebareader.app.core.network.TiebaPictures
import com.tiebareader.app.feature.home.userMessage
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
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val app = context.applicationContext as TiebaApplication
    val account by app.container.accountStore.account.collectAsStateWithLifecycle()
    val settings by app.container.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf(TextFieldValue("")) }
    var images by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var showEmoji by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var progressText by remember { mutableStateOf<String?>(null) }
    var showDiscard by remember { mutableStateOf(false) }
    val hasDraft = title.isNotBlank() || content.text.isNotBlank() || images.isNotEmpty()
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAX_COMPOSER_IMAGES),
    ) { picked ->
        if (picked.isNotEmpty()) {
            images = (images + picked).distinct().take(MAX_COMPOSER_IMAGES)
        }
    }

    fun insertEmoticon(name: String) {
        val insert = TiebaEmoticon.insertionText(name)
        val start = content.selection.start.coerceIn(0, content.text.length)
        val end = content.selection.end.coerceIn(start, content.text.length)
        val updated = content.text.replaceRange(start, end, insert)
        if (updated.length <= MAX_CONTENT_LENGTH) {
            content = TextFieldValue(updated, TextRange(start + insert.length))
        }
    }

    BackHandler(enabled = hasDraft && !sending) { showDiscard = true }
    if (showDiscard) {
        AlertDialog(
            onDismissRequest = { showDiscard = false },
            title = { Text("放弃本次编辑？") },
            text = { Text("当前内容尚未发布，返回后不会保留。") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscard = false
                    onBack()
                }) { Text("放弃") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscard = false }) { Text("继续编辑") }
            },
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CompactTopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (hasDraft && !sending) showDiscard = true else onBack()
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                title = { Text("发布到 ${displayForumName(forumName)}") },
                actions = {
                    TextButton(
                        enabled = title.isNotBlank() &&
                            (content.text.isNotBlank() || images.isNotEmpty()) &&
                            !sending &&
                            account != null &&
                            settings.writesEnabled,
                        onClick = {
                            val user = account ?: return@TextButton
                            scope.launch {
                                sending = true
                                progressText = null
                                runCatching {
                                    val pictures = TiebaPictures.uploadAll(
                                        client = app.container.client,
                                        account = user,
                                        forumName = forumName,
                                        context = context,
                                        uris = images,
                                        watermarkType = if (settings.imageWatermarkEnabled) {
                                            TiebaPictures.WATERMARK_FORUM
                                        } else {
                                            TiebaPictures.WATERMARK_NONE
                                        },
                                        onProgress = { current, total ->
                                            progressText = "正在上传图片 $current/$total"
                                        },
                                    )
                                    progressText = null
                                    app.container.client.newThread(
                                        account = user,
                                        forumId = forumId,
                                        forumName = forumName,
                                        title = title.trim(),
                                        content = content.text.trim(),
                                        pictures = pictures,
                                    )
                                }.onSuccess {
                                    sending = false
                                    Toast.makeText(context, "发布成功", Toast.LENGTH_SHORT).show()
                                    onBack()
                                }.onFailure {
                                    sending = false
                                    progressText = null
                                    snackbar.showSnackbar(it.userMessage())
                                }
                            }
                        },
                    ) {
                        Text(if (sending) "发布中…" else "发布")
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
                    "内容发布使用非官方接口，可能触发删帖或账号风控。失败时不会自动重试。图片会上传到贴吧图床。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 80) title = it },
                    label = { Text("标题") },
                    singleLine = true,
                    enabled = !sending,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = {
                        if (it.text.length <= MAX_CONTENT_LENGTH) {
                            content = it
                            showEmoji = false
                        }
                    },
                    label = { Text("正文") },
                    minLines = 8,
                    enabled = !sending,
                    modifier = Modifier.fillMaxWidth(),
                    supportingText = {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Text("${content.text.length} / $MAX_CONTENT_LENGTH")
                        }
                    },
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        enabled = !sending,
                        onClick = {
                            showEmoji = !showEmoji
                            if (showEmoji) {
                                focusManager.clearFocus()
                                keyboard?.hide()
                            }
                        },
                    ) {
                        Icon(Icons.Outlined.EmojiEmotions, contentDescription = "插入表情")
                    }
                    IconButton(
                        enabled = !sending && images.size < MAX_COMPOSER_IMAGES,
                        onClick = {
                            picker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    ) {
                        Icon(Icons.Outlined.InsertPhoto, contentDescription = "插入图片")
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        when {
                            sending -> progressText ?: "发送中…"
                            images.isNotEmpty() -> "已选 ${images.size} 张图片"
                            else -> "最多 $MAX_COMPOSER_IMAGES 张图片"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
                if (images.isNotEmpty()) {
                    ComposerImageStrip(
                        images = images,
                        onRemove = { index ->
                            images = images.filterIndexed { current, _ -> current != index }
                        },
                    )
                }
                if (showEmoji) {
                    EmoticonPicker(
                        onPick = ::insertEmoticon,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp),
                    )
                }
            }
        }
    }
}
