package com.tiebalite.app.feature.forum

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tiebalite.app.TiebaApplication
import com.tiebalite.app.core.data.blocksThread
import com.tiebalite.app.core.model.Forum
import com.tiebalite.app.core.model.ForumThreadCategory
import com.tiebalite.app.core.model.ThreadSummary
import com.tiebalite.app.feature.home.userMessage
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
    val message: String? = null,
    val limitedMode: Boolean = false,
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

    init {
        refresh()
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
                .onSuccess { _state.update { it.copy(signing = false, message = "签到成功") } }
                .onFailure { error -> _state.update { state -> state.copy(signing = false, message = error.userMessage()) } }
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
