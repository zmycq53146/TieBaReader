package com.tiebareader.app.feature.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.data.blocksThread
import com.tiebareader.app.core.model.ThreadSummary
import com.tiebareader.app.core.network.TiebaException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val threads: List<ThreadSummary> = emptyList(),
    val hotForums: List<com.tiebareader.app.core.model.Forum> = emptyList(),
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val hasMore: Boolean = true,
) {
    val showSkeleton: Boolean get() = loading && threads.isEmpty()
    val showEmpty: Boolean get() = !loading && error == null && threads.isEmpty()
}

class HomeViewModel(private val app: TiebaApplication) : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState(loading = true))
    val state: StateFlow<HomeUiState> = _state.asStateFlow()
    private var page = 0
    private var loadingJob: Job? = null

    init {
        viewModelScope.launch {
            app.container.accountStore.account
                .map { it?.uid }
                .distinctUntilChanged()
                .collect {
                    reloadForAccountChange()
                }
        }
    }

    fun refresh() {
        if (loadingJob?.isActive == true) return
        page = 0
        _state.update { it.copy(refreshing = it.threads.isNotEmpty(), loading = it.threads.isEmpty(), error = null) }
        load(reset = true)
    }

    fun loadMore() {
        if (loadingJob?.isActive == true || !_state.value.hasMore) return
        _state.update { it.copy(loadingMore = true) }
        load(reset = false)
    }

    fun retry() = refresh()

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

    private fun reloadForAccountChange() {
        loadingJob?.cancel()
        page = 0
        _state.value = HomeUiState(loading = true)
        load(reset = true)
    }

    private fun load(reset: Boolean) {
        loadingJob = viewModelScope.launch {
            runCatching {
                val blocks = app.container.blockRepository.current()
                app.container.client.home(app.container.accountStore.account.value, page + 1)
                    .filterNot { thread -> blocks.blocksThread(thread) }
            }.onSuccess { incoming ->
                val deduped = if (reset) incoming else incoming.filter { item -> _state.value.threads.none { it.id == item.id } }
                if (incoming.isNotEmpty()) page += 1
                _state.update {
                    it.copy(
                        threads = if (reset) deduped else it.threads + deduped,
                        loading = false,
                        refreshing = false,
                        loadingMore = false,
                        error = null,
                        hasMore = incoming.size >= 10,
                    )
                }
            }.onFailure { error ->
                Log.e("HomeViewModel", "home load failed", error)
                val hot = runCatching { app.container.client.hotForums() }.getOrDefault(emptyList())
                _state.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        loadingMore = false,
                        error = error.userMessage(),
                        hotForums = if (it.threads.isEmpty()) hot else it.hotForums,
                        hasMore = it.hasMore && !reset,
                    )
                }
            }
        }
    }
}

fun Throwable.userMessage(): String = when (this) {
    is TiebaException.SessionExpired -> "登录已过期，请重新登录"
    is TiebaException.LoginRequired -> "请先登录"
    is TiebaException.FeatureDisabled -> message ?: "该功能已关闭"
    is TiebaException.Network -> "网络连接失败，请检查网络"
    is TiebaException.Http -> "服务器暂时不可用（$code）"
    is TiebaException.Api -> message ?: "贴吧接口返回错误"
    else -> message ?: "发生未知错误"
}
