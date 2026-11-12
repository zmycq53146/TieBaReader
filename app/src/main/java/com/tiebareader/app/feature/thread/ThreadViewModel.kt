package com.tiebareader.app.feature.thread

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.data.HistoryRepository
import com.tiebareader.app.core.data.blocksPost
import com.tiebareader.app.core.model.LikeObjectType
import com.tiebareader.app.core.model.Post
import com.tiebareader.app.core.model.ThreadPage
import com.tiebareader.app.core.model.ThreadReplySort
import com.tiebareader.app.core.network.TiebaException
import com.tiebareader.app.core.network.TiebaPictures
import com.tiebareader.app.feature.home.userMessage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReadingPosition(
    val postId: ULong,
    val floor: Int,
    val page: Int = 0,
)

data class ThreadUiState(
    val threadId: Long,
    val page: ThreadPage? = null,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val hasMore: Boolean = true,
    val sort: ThreadReplySort = ThreadReplySort.Ascending,
    val onlyThreadAuthor: Boolean = false,
    val likingPostId: ULong? = null,
    val replySending: Boolean = false,
    val replyProgress: String? = null,
    val message: String? = null,
    val currentPage: Int = 1,
    val savedPosition: ReadingPosition? = null,
    val pendingRestore: ReadingPosition? = null,
) {
    val showSkeleton: Boolean get() = loading && page == null
}

class ThreadViewModel(
    private val app: TiebaApplication,
    private val threadId: Long,
    private val forumId: Long?,
    private val initialPostId: ULong?,
    private val initialPage: Int?,
    private val initialFloor: Int?,
) : ViewModel() {
    private val _state = MutableStateFlow(ThreadUiState(threadId = threadId))
    val state: StateFlow<ThreadUiState> = _state.asStateFlow()
    val isFavorite = app.container.favoriteRepository.observeExists(threadId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    private var job: kotlinx.coroutines.Job? = null
    private var saveJob: kotlinx.coroutines.Job? = null
    private var lastVisible: ReadingPosition? = null

    init {
        val jumpPost = initialPostId
        val floor = initialFloor ?: 0
        when {
            jumpPost != null -> reload(
                pageNumber = 1,
                pending = ReadingPosition(jumpPost, floor, initialPage ?: 0),
                jumpPostId = jumpPost,
            )
            floor > 1 -> reload(
                pageNumber = (initialPage ?: 1).coerceAtLeast(1),
                pending = ReadingPosition(0uL, floor, initialPage ?: 0),
            )
            else -> reload(pageNumber = 1, pending = null)
        }
        viewModelScope.launch {
            val entity = app.container.historyRepository.find(threadId) ?: return@launch
            val postId = entity.lastVisiblePostId ?: return@launch
            val floor = entity.lastVisibleFloor ?: 1
            if (floor <= 1) return@launch
            val newer = app.container.historyRepository.countNewer(threadId)
            if (newer >= HistoryRepository.RECENT_POSITION_KEEP) return@launch
            _state.update {
                it.copy(savedPosition = ReadingPosition(postId.toULong(), floor, entity.lastPage))
            }
        }
    }

    fun refresh() = reload(pageNumber = 1, pending = null)

    private fun reload(pageNumber: Int, pending: ReadingPosition?, jumpPostId: ULong? = null) {
        if (job?.isActive == true) {
            _state.update { it.copy(refreshing = false) }
            return
        }
        _state.update {
            it.copy(
                refreshing = it.page != null,
                loading = it.page == null,
                error = null,
                currentPage = pageNumber,
                pendingRestore = pending,
            )
        }
        load(pageNumber = pageNumber, reset = true, jumpPostId = jumpPostId)
    }

    fun loadMore() {
        if (job?.isActive == true || !_state.value.hasMore) return
        _state.update { it.copy(loadingMore = true) }
        load(pageNumber = _state.value.currentPage + 1, reset = false)
    }

    fun setSort(sort: ThreadReplySort) {
        if (sort == _state.value.sort) return
        _state.update {
            it.copy(sort = sort, page = it.page?.copy(posts = emptyList()), loading = true, hasMore = true, pendingRestore = null)
        }
        load(pageNumber = 1, reset = true)
    }

    fun setOnlyThreadAuthor(enabled: Boolean) {
        if (enabled == _state.value.onlyThreadAuthor) return
        _state.update {
            it.copy(onlyThreadAuthor = enabled, page = it.page?.copy(posts = emptyList()), loading = true, hasMore = true, pendingRestore = null)
        }
        load(pageNumber = 1, reset = true)
    }

    fun toggleFavorite() {
        val page = _state.value.page ?: return
        viewModelScope.launch {
            val saved = app.container.favoriteRepository.toggle(
                threadId = page.thread.id,
                title = page.thread.title,
                forumName = page.forum.name,
                authorName = page.thread.author.resolvedName,
            )
            _state.update { it.copy(message = if (saved) "已加入本地收藏" else "已取消收藏") }
        }
    }

    fun toggleLike(post: Post) {
        val account = app.container.accountStore.account.value ?: return
        if (_state.value.likingPostId != null) return
        viewModelScope.launch {
            val settings = app.container.settings.current()
            if (!settings.interactionsEnabled) {
                _state.update { it.copy(message = "账号互动已在设置中关闭") }
                return@launch
            }
            _state.update { it.copy(likingPostId = post.id) }
            val toLike = !post.isLiked
            val objectType = if (post.floor == 1) LikeObjectType.Thread else LikeObjectType.Post
            runCatching { app.container.client.agree(account, threadId, post.id, objectType, toLike) }
                .onSuccess {
                    _state.update { state ->
                        val page = state.page ?: return@update state
                        val delta = if (toLike) 1 else -1
                        state.copy(
                            likingPostId = null,
                            page = page.copy(
                                mainPost = page.mainPost?.let { item ->
                                    if (item.id == post.id) {
                                        item.copy(
                                            isLiked = toLike,
                                            likeCount = (item.likeCount + delta).coerceAtLeast(0),
                                        )
                                    } else {
                                        item
                                    }
                                },
                                posts = page.posts.map { item ->
                                    if (item.id == post.id) {
                                        item.copy(
                                            isLiked = toLike,
                                            likeCount = (item.likeCount + delta).coerceAtLeast(0),
                                        )
                                    } else {
                                        item
                                    }
                                },
                            ),
                        )
                    }
                }
                .onFailure { error ->
                    _state.update { state -> state.copy(likingPostId = null, message = error.userMessage()) }
                }
        }
    }

    suspend fun submitReply(
        content: String,
        postId: ULong? = null,
        replyUid: Long? = null,
        imageUris: List<Uri> = emptyList(),
    ): Result<Unit> {
        val account = app.container.accountStore.account.value
            ?: return Result.failure(TiebaException.LoginRequired())
        val settings = app.container.settings.current()
        if (!settings.writesEnabled) return Result.failure(TiebaException.FeatureDisabled("发帖与回复"))
        if (!settings.interactionsEnabled) return Result.failure(TiebaException.FeatureDisabled("账号互动"))
        val page = _state.value.page
            ?: return Result.failure(TiebaException.Decode(IllegalStateException("帖子尚未加载")))
        _state.update { it.copy(replySending = true, replyProgress = null) }
        return runCatching {
            val pictures = TiebaPictures.uploadAll(
                client = app.container.client,
                account = account,
                forumName = page.forum.name,
                context = app.container.appContext,
                uris = imageUris,
                watermarkType = if (settings.imageWatermarkEnabled) {
                    TiebaPictures.WATERMARK_FORUM
                } else {
                    TiebaPictures.WATERMARK_NONE
                },
                onProgress = { current, total ->
                    _state.update { it.copy(replyProgress = "正在上传图片 $current/$total") }
                },
            )
            _state.update { it.copy(replyProgress = null) }
            app.container.client.reply(
                account = account,
                forumId = page.forum.id,
                forumName = page.forum.name,
                threadId = threadId,
                content = content,
                postId = postId,
                replyUid = replyUid,
                pictures = pictures,
            )
        }.also { result ->
            _state.update {
                it.copy(
                    replySending = false,
                    replyProgress = null,
                    message = result.exceptionOrNull()?.userMessage() ?: "回复已发送",
                )
            }
            if (result.isSuccess) refresh()
        }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    fun noteReadingPosition(postId: ULong, floor: Int) {
        val position = ReadingPosition(postId, floor)
        if (position == lastVisible) return
        lastVisible = position
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(600)
            app.container.historyRepository.saveReadingPosition(threadId, position.postId.toLong(), position.floor)
        }
    }

    fun flushReadingPosition() {
        saveJob?.cancel()
        saveJob = null
        val position = lastVisible ?: return
        app.container.historyRepository.saveReadingPosition(threadId, position.postId.toLong(), position.floor)
    }

    fun restoreReadingPosition() {
        val position = _state.value.savedPosition ?: return
        if (job?.isActive == true) return
        reload(pageNumber = 1, pending = position, jumpPostId = position.postId)
    }

    fun consumeRestoreTarget() {
        _state.update { it.copy(pendingRestore = null) }
    }

    fun restoreFailed() {
        _state.update { it.copy(pendingRestore = null, message = it.error ?: "上次位置已失效") }
    }

    fun blockUser(id: Long) {
        viewModelScope.launch {
            app.container.blockRepository.add("user", id.toString())
            _state.update { state ->
                val page = state.page ?: return@update state
                state.copy(
                    page = page.copy(
                        mainPost = page.mainPost?.takeIf { it.author.id != id },
                        posts = page.posts.filterNot { it.author.id == id },
                    ),
                )
            }
        }
    }

    private fun load(pageNumber: Int, reset: Boolean, jumpPostId: ULong? = null) {
        job = viewModelScope.launch {
            runCatching {
                val blocks = app.container.blockRepository.current()
                app.container.client.thread(
                    account = app.container.accountStore.account.value,
                    threadId = threadId,
                    page = pageNumber,
                    forumId = forumId ?: _state.value.page?.thread?.forumId,
                    postId = when {
                        pageNumber != 1 -> null
                        jumpPostId != null -> jumpPostId
                        else -> initialPostId
                    },
                    onlyThreadAuthor = _state.value.onlyThreadAuthor,
                    sort = _state.value.sort,
                ).let { page ->
                    page.copy(
                        mainPost = page.mainPost?.takeIf { post -> !blocks.blocksPost(post) },
                        posts = page.posts.filterNot { post -> blocks.blocksPost(post) },
                    )
                }
            }.onSuccess { page ->
                val jump = jumpPostId
                if (reset && jump != null) {
                    val found = page.mainPost?.id == jump || page.posts.any { it.id == jump }
                    val fallbackPage = _state.value.pendingRestore?.page ?: 0
                    val loadedPage = page.currentPage.coerceAtLeast(pageNumber)
                    if (!found && fallbackPage > loadedPage) {
                        load(pageNumber = fallbackPage, reset = true)
                        return@onSuccess
                    }
                }
                _state.update {
                    if (reset) {
                        it.copy(
                            page = page,
                            loading = false,
                            refreshing = false,
                            loadingMore = false,
                            error = null,
                            hasMore = page.hasMore,
                            currentPage = page.currentPage.takeIf { value -> value > 0 } ?: pageNumber,
                        )
                    } else {
                        val existing = it.page
                        it.copy(
                            page = if (existing == null) {
                                page
                            } else {
                                existing.copy(
                                    posts = existing.posts + page.posts.filter { new ->
                                        existing.posts.none { old -> old.id == new.id }
                                    },
                                    currentPage = page.currentPage,
                                    hasMore = page.hasMore,
                                )
                            },
                            loading = false,
                            loadingMore = false,
                            error = null,
                            hasMore = page.hasMore,
                            currentPage = page.currentPage.takeIf { value -> value > 0 } ?: pageNumber,
                        )
                    }
                }
                val floor = page.posts.lastOrNull()?.floor ?: 1
                app.container.historyRepository.record(
                    threadId = threadId,
                    title = page.thread.title,
                    forumName = page.forum.name,
                    authorName = page.thread.author.resolvedName,
                    page = page.currentPage,
                    floor = floor,
                )
                app.container.forumLocalRepository.recordVisit(
                    name = page.forum.name,
                    displayName = page.forum.displayName,
                    avatarUrl = page.forum.avatarUrl,
                )
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        loadingMore = false,
                        error = error.userMessage(),
                    )
                }
            }
        }
    }
}
