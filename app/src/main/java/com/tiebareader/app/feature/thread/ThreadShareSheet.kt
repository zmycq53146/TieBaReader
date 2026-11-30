package com.tiebareader.app.feature.thread

import android.graphics.drawable.ColorDrawable
import android.util.Log
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.data.blocksPost
import com.tiebareader.app.core.design.component.LoadingDots
import com.tiebareader.app.core.design.theme.LocalAppSettings
import com.tiebareader.app.core.design.theme.LocalTabVisible
import com.tiebareader.app.core.design.theme.TiebaReaderTheme
import com.tiebareader.app.core.model.Post
import com.tiebareader.app.core.model.ThemeMode
import com.tiebareader.app.core.model.ThreadPage
import com.tiebareader.app.core.model.ThreadReplySort
import com.tiebareader.app.core.share.LocalShareCaptureHost
import com.tiebareader.app.core.share.LocalShareImageTracker
import com.tiebareader.app.core.share.MediaShare
import com.tiebareader.app.core.share.ShareBitmap
import com.tiebareader.app.core.share.ShareCaptureHost
import com.tiebareader.app.core.share.ShareImageTracker
import com.tiebareader.app.core.share.ThreadShareCard
import com.tiebareader.app.core.share.prefetchShareImages
import com.tiebareader.app.feature.home.userMessage
import kotlinx.coroutines.launch

sealed interface ThreadShareRequest {
    data class Floor(val floor: Int) : ThreadShareRequest
    data object Thread : ThreadShareRequest
}

private enum class ShareExport {
    Share,
    Save,
}

private const val TAG = "ThreadShare"
private val Scrim = Color(0x99000000)
private val BottomPanel = Color(0xFF1A1C21)
private val BottomText = Color(0xFFF5F6FA)
private val BottomMuted = Color(0xFFD5D8E2)

@Composable
fun ThreadShareSheet(
    request: ThreadShareRequest,
    page: ThreadPage,
    sort: ThreadReplySort,
    onlyThreadAuthor: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as TiebaApplication
    val scope = rememberCoroutineScope()
    val tracker = remember { ShareImageTracker() }
    val host = remember { ShareCaptureHost() }
    val pageCache = remember { mutableMapOf<Int, ThreadPage>() }
    val visibility = remember { MutableTransitionState(false) }
    var started by remember { mutableStateOf(false) }
    var fromText by remember {
        mutableStateOf(if (request is ThreadShareRequest.Floor) request.floor.toString() else "1")
    }
    var toText by remember {
        mutableStateOf(if (request is ThreadShareRequest.Floor) request.floor.toString() else "1")
    }
    var includeOpening by remember { mutableStateOf(request !is ThreadShareRequest.Floor) }
    var loaded by remember { mutableStateOf<ShareLoadResult?>(null) }
    var loading by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf<ShareExport?>(null) }
    var clampNotice by remember { mutableStateOf<String?>(null) }
    var rangeError by remember { mutableStateOf<String?>(null) }
    var loadNotice by remember { mutableStateOf<String?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var laidOut by remember { mutableStateOf(false) }
    var allowIncomplete by remember { mutableStateOf(false) }
    var cardWidthPx by remember { mutableIntStateOf(0) }
    var maxFloor by remember(page.thread.id) {
        mutableStateOf(sharePostsOf(page).maxOfOrNull { it.floor }?.takeIf { it > 0 })
    }
    val fromFloor = fromText.toIntOrNull()
    val toFloor = toText.toIntOrNull()

    LaunchedEffect(Unit) {
        visibility.targetState = true
        started = true
    }
    LaunchedEffect(visibility.isIdle, visibility.currentState, visibility.targetState) {
        if (started && visibility.isIdle && !visibility.targetState && !visibility.currentState) onDismiss()
    }

    LaunchedEffect(page.thread.id, page.totalPage, page.hasMore) {
        val target = page.totalPage.coerceAtLeast(1)
        if (target <= 1 && !page.hasMore) return@LaunchedEffect
        val tail = runCatching { loadSharePage(app, page, pageCache, target) }.getOrNull() ?: return@LaunchedEffect
        val further = tail.totalPage.takeIf { it > target }?.let { last ->
            runCatching { loadSharePage(app, page, pageCache, last) }.getOrNull()
        }
        val best = listOfNotNull(
            maxFloor,
            sharePostsOf(tail).maxOfOrNull { it.floor },
            further?.let { sharePostsOf(it).maxOfOrNull { post -> post.floor } },
        ).maxOrNull()
        if (best != null && best > 0) maxFloor = best
    }

    LaunchedEffect(fromFloor, toFloor, includeOpening, page.thread.id) {
        if (fromFloor == null || toFloor == null || fromFloor < 1 || toFloor < 1) return@LaunchedEffect
        if (toFloor < fromFloor) {
            rangeError = "结束楼需要大于等于起始楼"
            return@LaunchedEffect
        }
        rangeError = null
        val range = clampShareRange(fromFloor, toFloor)
        if (range.to != toFloor) {
            clampNotice = "一次最多 $MAX_SHARE_FLOORS 层"
            toText = range.to.toString()
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(300)
        loading = true
        loadError = null
        status = null
        try {
            val blocks = app.container.blockRepository.current()
            val result = loadShareFloors(
                fetchPage = { number -> loadSharePage(app, page, pageCache, number) },
                cached = cachedSharePosts(page, sort, onlyThreadAuthor),
                blocked = { blocks.blocksPost(it) },
                fromFloor = range.from,
                toFloor = range.to,
                includeOpening = includeOpening,
            )
            runCatching { prefetchShareImages(context, shareImageUrls(result.posts)) }
            loaded = result
            loadNotice = result.notice
            val seenMax = result.posts.maxOfOrNull { it.floor }
            if (seenMax != null && seenMax > (maxFloor ?: 0)) maxFloor = seenMax
            if (result.toFloor != toFloor && result.toFloor >= fromFloor) {
                toText = result.toFloor.toString()
            }
        } catch (error: Throwable) {
            loaded = null
            loadError = error.userMessage()
        } finally {
            loading = false
        }
    }

    LaunchedEffect(loaded?.posts, includeOpening) {
        laidOut = false
        if (loaded?.posts.isNullOrEmpty()) return@LaunchedEffect
        withFrameNanos { }
        withFrameNanos { }
        laidOut = true
    }
    LaunchedEffect(loaded?.posts, includeOpening) {
        allowIncomplete = false
        kotlinx.coroutines.delay(3_000)
        allowIncomplete = true
    }

    val posts = loaded?.posts.orEmpty()
    val imagesReady = tracker.pendingCount == 0 || allowIncomplete
    val canExport = exporting == null && !loading && posts.isNotEmpty() && laidOut && imagesReady && rangeError == null
    val preparing = loading || (posts.isNotEmpty() && !imagesReady && !allowIncomplete)

    fun requestDismiss() {
        if (exporting != null) return
        visibility.targetState = false
    }

    fun export(action: ShareExport) {
        if (exporting != null) return
        if (!canExport) {
            val message = when {
                loading || preparing -> "图片还在准备"
                posts.isEmpty() -> "这个范围没有可分享的楼层"
                else -> "现在还不能导出"
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            exporting = action
            status = null
            val widthPx = cardWidthPx.takeIf { it > 0 } ?: context.resources.displayMetrics.widthPixels
            val layerJpegs = runCatching { ShareBitmap.captureJpegs(host.ordered()) }
                .onFailure { Log.e(TAG, "layer capture failed", it) }
                .getOrDefault(emptyList())
            val jpegs = layerJpegs.ifEmpty {
                runCatching {
                    captureComposableJpegs(context, widthPx) {
                        SharePreviewCard(
                            page = page,
                            posts = posts,
                            includeOpening = includeOpening,
                            tracker = tracker,
                        )
                    }
                }.onFailure { Log.e(TAG, "view capture failed", it) }.getOrDefault(emptyList())
            }
            val message = runCatching {
                if (jpegs.isEmpty()) error("empty")
                val baseName = "tieba_${page.thread.id}"
                if (action == ShareExport.Save) {
                    if (!ShareBitmap.saveJpegs(context, jpegs, baseName)) error("save")
                    "已保存到相册"
                } else {
                    val files = ShareBitmap.writeJpegs(context, jpegs, baseName)
                    if (files.isEmpty()) error("write")
                    MediaShare.shareFiles(context, files, "image/jpeg", "分享图片")
                    null
                }
            }.fold(
                onSuccess = { it },
                onFailure = { error ->
                    Log.e(TAG, "export failed", error)
                    if (action == ShareExport.Save) "保存失败" else "分享失败"
                },
            )
            exporting = null
            status = message
            if (message != null) Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    Dialog(
        onDismissRequest = ::requestDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false,
        ),
    ) {
        val dialogView = LocalView.current
        SideEffect {
            (dialogView.parent as? DialogWindowProvider)?.window?.let { window ->
                window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
                window.setDimAmount(0f)
            }
        }
        AnimatedVisibility(
            visibleState = visibility,
            enter = slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(180)),
            exit = slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(160)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(Scrim)
                    .imePadding(),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = ::requestDismiss, enabled = exporting == null) {
                        Icon(Icons.Outlined.Close, contentDescription = "关闭", tint = Color.White)
                    }
                    Text(
                        "分享图",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        maxFloor?.let { "最大 $it 楼" } ?: "最大楼层获取中",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(end = 16.dp),
                    )
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    when {
                        loading && posts.isEmpty() -> LoadingDots()
                        loadError != null && posts.isEmpty() -> Text(loadError.orEmpty(), color = Color.White)
                        posts.isEmpty() -> Text("这个范围没有可分享的楼层", color = Color.White)
                        else -> Box(
                            Modifier
                                .widthIn(max = 480.dp)
                                .fillMaxWidth()
                                .onGloballyPositioned { cardWidthPx = it.size.width }
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
                        ) {
                            SharePreviewCard(
                                page = page,
                                posts = posts,
                                includeOpening = includeOpening,
                                tracker = tracker,
                                host = host,
                            )
                        }
                    }
                }
                ShareControls(
                    fromText = fromText,
                    toText = toText,
                    onFromText = {
                        fromText = it.filter(Char::isDigit).take(6)
                        clampNotice = null
                    },
                    onToText = {
                        toText = it.filter(Char::isDigit).take(6)
                        clampNotice = null
                    },
                    includeOpening = includeOpening,
                    onIncludeOpening = { includeOpening = it },
                    maxFloor = maxFloor,
                    message = listOfNotNull(
                        clampNotice,
                        rangeError,
                        loadNotice,
                        loadError?.takeIf { posts.isNotEmpty() },
                        if (preparing) "正在准备图片…" else null,
                        status,
                    ).distinct().joinToString("，"),
                    canExport = canExport || exporting != null,
                    exporting = exporting,
                    onSave = { export(ShareExport.Save) },
                    onShare = { export(ShareExport.Share) },
                )
            }
        }
    }
}

@Composable
private fun SharePreviewCard(
    page: ThreadPage,
    posts: List<Post>,
    includeOpening: Boolean,
    tracker: ShareImageTracker,
    host: ShareCaptureHost? = null,
) {
    CompositionLocalProvider(
        LocalShareImageTracker provides tracker,
        LocalShareCaptureHost provides host,
        LocalTabVisible provides false,
    ) {
        TiebaReaderTheme(
            themeMode = ThemeMode.Light,
            appSettings = LocalAppSettings.current,
        ) {
            ThreadShareCard(
                forumName = page.forum.name.ifBlank { page.forum.displayName },
                title = page.thread.title,
                threadId = page.thread.id,
                opAuthorId = page.thread.author.id,
                posts = posts,
                includeTitle = includeOpening,
            )
        }
    }
}

@Composable
private fun ShareControls(
    fromText: String,
    toText: String,
    onFromText: (String) -> Unit,
    onToText: (String) -> Unit,
    includeOpening: Boolean,
    onIncludeOpening: (Boolean) -> Unit,
    maxFloor: Int?,
    message: String,
    canExport: Boolean,
    exporting: ShareExport?,
    onSave: () -> Unit,
    onShare: () -> Unit,
) {
    TiebaReaderTheme(themeMode = ThemeMode.Dark, appSettings = LocalAppSettings.current) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .background(BottomPanel)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 14.dp, bottom = 12.dp),
        ) {
            Text(
                maxFloor?.let { "本帖最大 $it 楼" } ?: "正在获取最大楼层",
                color = BottomText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = fromText,
                    onValueChange = onFromText,
                    label = { Text("起始楼") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = toText,
                    onValueChange = onToText,
                    label = { Text("结束楼") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = includeOpening, onCheckedChange = onIncludeOpening)
                Text(
                    "附上标题和 1 楼",
                    color = BottomText,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable { onIncludeOpening(!includeOpening) },
                )
            }
            Text(
                "一次最多 $MAX_SHARE_FLOORS 层，过长会分成多张",
                style = MaterialTheme.typography.bodySmall,
                color = BottomMuted,
            )
            if (message.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(message, style = MaterialTheme.typography.bodySmall, color = BottomText)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onSave,
                    enabled = exporting == null,
                    modifier = Modifier.weight(1f).alpha(if (canExport) 1f else 0.55f),
                ) {
                    if (exporting == ShareExport.Save) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text("保存图片")
                    }
                }
                Button(
                    onClick = onShare,
                    enabled = exporting == null,
                    modifier = Modifier.weight(1f).alpha(if (canExport) 1f else 0.55f),
                ) {
                    if (exporting == ShareExport.Share) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text("分享")
                    }
                }
            }
        }
    }
}

private suspend fun loadSharePage(
    app: TiebaApplication,
    page: ThreadPage,
    cache: MutableMap<Int, ThreadPage>,
    number: Int,
): ThreadPage {
    cache[number]?.let { return it }
    val loaded = app.container.client.thread(
        account = app.container.accountStore.account.value,
        threadId = page.thread.id,
        page = number,
        forumId = page.thread.forumId ?: page.forum.id.takeIf { it > 0 },
        onlyThreadAuthor = false,
        sort = ThreadReplySort.Ascending,
    )
    cache[number] = loaded
    return loaded
}