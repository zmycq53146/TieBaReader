package com.tiebareader.app.feature.forum

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.data.blocksThread
import com.tiebareader.app.core.model.Forum
import com.tiebareader.app.core.model.ForumLevel
import com.tiebareader.app.core.model.ForumThreadCategory
import com.tiebareader.app.core.model.ThreadSummary
import com.tiebareader.app.core.network.TiebaException
import com.tiebareader.app.core.network.isAlreadySignedForum
import com.tiebareader.app.feature.home.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ForumUiState(
    val forumName: String,
    val forum: Forum = Forum(name = forumName),
    val threads: List<ThreadSummary> = emptyList(),
    val category: ForumThreadCategory = ForumThreadCategory.ReplyTime,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val hasMore: Boolean = true,
    val signing: Boolean = false,
    val isSignedToday: Boolean = false,
    val followBusy: Boolean = false,
    val message: String? = null,
    val limitedMode: Boolean = false,
    val forumLevel: ForumLevel? = null,
) {
    val showSkeleton: Boolean get() = loading && threads.isEmpty()
}

class ForumViewModel(
    private val app: TiebaApplication,
    forumName: String,
) : ViewModel() {
    private val _state = MutableStateFlow(ForumUiState(forumName = forumName.removeSuffix("吧")))
    val state: StateFlow<ForumUiState> = _state.asStateFlow()
    private var page = 0
    private var job: kotlinx.coroutines.Job? = null
    private var levelJob: kotlinx.coroutines.Job? = null
    private var levelKey: String? = null

    init {
        refresh()
        viewModelScope.launch {
            app.container.signStore.signedUpdates.collect {
                refreshSignedToday()
            }
        }
        viewModelScope.launch {
            app.container.accountStore.account.collect { account ->
                if (account == null) {
                    levelKey = null
                    _state.update { it.copy(forumLevel = null) }
                } else {
                    refreshForumLevel()
                }
            }
        }
    }

    fun refresh() {
        if (job?.isActive == true) return
        page = 0
        _state.update { it.copy(refreshing = it.threads.isNotEmpty(), loading = it.threads.isEmpty(), error = null) }
        load(reset = true)
    }

    fun loadMore() {
        if (job?.isActive == true || !_state.value.hasMore) return
        _state.update { it.copy(loadingMore = true) }
        load(reset = false)
    }

    fun setCategory(category: ForumThreadCategory) {
        if (category == _state.value.category) return
        _state.update { it.copy(category = category, threads = emptyList(), loading = true, hasMore = true) }
        page = 0
        load(reset = true)
    }

    fun sign() {
        val account = app.container.accountStore.account.value ?: return
        viewModelScope.launch {
            _state.update { it.copy(signing = true, message = null) }
            val settings = app.container.settings.current()
            if (!settings.interactionsEnabled) {
                _state.update { it.copy(signing = false, message = "账号互动已在设置中关闭") }
                return@launch
            }
            val forum = _state.value.forum
            runCatching { app.container.client.signForum(account, forum.id, forum.name) }
                .onSuccess {
                    markSignedToday()
                    _state.update { it.copy(signing = false, isSignedToday = true, message = "签到成功") }
                    refreshForumLevel(force = true)
                }
                .onFailure { error ->
                    if (error.isAlreadySignedForum()) {
                        markSignedToday()
                        _state.update { it.copy(signing = false, isSignedToday = true, message = "今日已签到") }
                    } else {
                        _state.update { state -> state.copy(signing = false, message = error.userMessage()) }
                    }
                }
        }
    }

    private fun markSignedToday() {
        val forumId = _state.value.forum.id
        val uid = app.container.accountStore.account.value?.uid
        if (forumId > 0) app.container.signStore.markSigned(uid, forumId)
    }

    private fun refreshSignedToday() {
        val forumId = _state.value.forum.id
        val uid = app.container.accountStore.account.value?.uid
        val signed = forumId > 0 && app.container.signStore.signedToday(uid).contains(forumId)
        _state.update { it.copy(isSignedToday = signed) }
    }

    private fun refreshForumLevel(force: Boolean = false) {
        val account = app.container.accountStore.account.value ?: return
        val forumId = _state.value.forum.id
        if (forumId <= 0) return
        val key = "${account.uid}:$forumId"
        if (!force && levelKey == key) return
        levelKey = key
        levelJob?.cancel()
        levelJob = viewModelScope.launch {
            runCatching { app.container.client.forumLevel(account, forumId) }
                .onSuccess { level ->
                    if (app.container.accountStore.account.value?.uid == account.uid &&
                        _state.value.forum.id == forumId
                    ) {
                        _state.update { it.copy(forumLevel = level) }
                    }
                }
                .onFailure {
                    if (levelKey == key) levelKey = null
                }
        }
    }

    fun toggleFollow() {
        val account = app.container.accountStore.account.value
        if (account == null) {
            _state.update { it.copy(message = "请先登录后再关注") }
            return
        }
        if (_state.value.followBusy) return
        viewModelScope.launch {
            val settings = app.container.settings.current()
            if (!settings.interactionsEnabled) {
                _state.update { it.copy(message = "账号互动已在设置中关闭") }
                return@launch
            }
            val target = !_state.value.forum.isFollowed
            _state.update { it.copy(followBusy = true, message = null) }
            runCatching {
                val fid = _state.value.forum.id.takeIf { it > 0 }
                    ?: app.container.client.forumInfo(account, _state.value.forumName).id
                if (fid <= 0) throw TiebaException.Api(-1, "未获取到贴吧信息，请稍后重试")
                app.container.client.followForum(account, fid, target)
            }.onSuccess {
                _state.update { state ->
                    state.copy(
                        followBusy = false,
                        forum = state.forum.copy(
                            isFollowed = target,
                            memberCount = (state.forum.memberCount + if (target) 1 else -1).coerceAtLeast(0),
                        ),
                        message = if (target) "关注成功" else "已取消关注",
                    )
                }
            }.onFailure { error ->
                _state.update { it.copy(followBusy = false, message = error.userMessage()) }
            }
        }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    fun blockForum(name: String) {
        viewModelScope.launch {
            app.container.blockRepository.add("forum", name)
            _state.update { state -> state.copy(threads = state.threads.filterNot { it.forumName == name }) }
        }
    }

    fun blockUser(id: Long) {
        viewModelScope.launch {
            app.container.blockRepository.add("user", id.toString())
            _state.update { state -> state.copy(threads = state.threads.filterNot { it.author.id == id }) }
        }
    }

    private suspend fun enrichForum(base: Forum): Forum {
        val account = app.container.accountStore.account.value
        val detail = runCatching {
            app.container.client.forumInfo(account, _state.value.forumName)
        }.getOrNull() ?: return base
        return base.copy(
            id = detail.id.takeIf { it > 0 } ?: base.id,
            name = base.name.ifBlank { detail.name },
            displayName = detail.displayName.ifBlank { base.displayName },
            avatarUrl = detail.avatarUrl ?: base.avatarUrl,
            memberCount = detail.memberCount.takeIf { it > 0 } ?: base.memberCount,
            threadCount = detail.threadCount.takeIf { it > 0 } ?: base.threadCount,
            introduction = detail.introduction.ifBlank { base.introduction },
            isFollowed = detail.isFollowed || base.isFollowed,
        )
    }

    private fun load(reset: Boolean) {
        job = viewModelScope.launch {
            runCatching {
                val blocks = app.container.blockRepository.current()
                app.container.client.forum(
                    app.container.accountStore.account.value,
                    _state.value.forumName,
                    page + 1,
                    _state.value.category,
                ).let { result ->
                    result.copy(threads = result.threads.filterNot { thread -> blocks.blocksThread(thread) })
                }
            }.onSuccess { result ->
                if (result.threads.isNotEmpty() || result.currentPage > 0) page = result.currentPage
                _state.update {
                    it.copy(
                        forum = result.forum,
                        threads = if (reset) result.threads else it.threads + result.threads.filter { item -> it.threads.none { old -> old.id == item.id } },
                        loading = false,
                        refreshing = false,
                        loadingMore = false,
                        error = null,
                        hasMore = result.hasMore,
                    )
                }
                refreshSignedToday()
                if (reset) {
                    val forum = enrichForum(result.forum)
                    _state.update { it.copy(forum = forum) }
                    refreshSignedToday()
                    refreshForumLevel()
                    app.container.forumLocalRepository.recordVisit(
                        name = forum.name.ifBlank { _state.value.forumName },
                        displayName = forum.displayName,
                        avatarUrl = forum.avatarUrl,
                    )
                }
            }.onFailure { error ->
                val fallback = runCatching {
                    app.container.client.searchThreads(
                        keyword = _state.value.forumName,
                        page = page + 1,
                        forumName = _state.value.forumName,
                    )
                }.getOrNull()
                if (fallback != null && fallback.results.isNotEmpty()) {
                    if (fallback.results.isNotEmpty()) page = page + 1
                    _state.update {
                        it.copy(
                            threads = if (reset) fallback.results.map { item -> item.thread }
                            else it.threads + fallback.results.map { item -> item.thread },
                            loading = false,
                            refreshing = false,
                            loadingMore = false,
                            error = null,
                            hasMore = fallback.hasMore,
                            limitedMode = true,
                        )
                    }
                    if (reset) {
                        val forum = enrichForum(_state.value.forum)
                        _state.update { it.copy(forum = forum) }
                        refreshSignedToday()
                        refreshForumLevel()
                    }
                } else {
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
}
