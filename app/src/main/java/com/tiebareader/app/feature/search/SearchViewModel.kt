package com.tiebareader.app.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.model.SearchForumResult
import com.tiebareader.app.core.model.SearchThreadResult
import com.tiebareader.app.core.model.SearchUserResult
import com.tiebareader.app.feature.home.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SearchTab(val label: String) {
    Threads("帖子"),
    Forums("吧"),
    Users("用户"),
}

data class SearchUiState(
    val query: String = "",
    val submittedQuery: String = "",
    val tab: SearchTab = SearchTab.Threads,
    val forumName: String? = null,
    val threads: List<SearchThreadResult> = emptyList(),
    val forums: List<SearchForumResult> = emptyList(),
    val users: List<SearchUserResult> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val hasMore: Boolean = false,
    val page: Int = 1,
) {
    val resultsEmpty: Boolean
        get() = !loading && error == null && submittedQuery.isNotBlank() && when (tab) {
            SearchTab.Threads -> threads.isEmpty()
            SearchTab.Forums -> forums.isEmpty()
            SearchTab.Users -> users.isEmpty()
        }
}

class SearchViewModel(
    private val app: TiebaApplication,
    private val initialForum: String? = null,
) : ViewModel() {
    private val _state = MutableStateFlow(SearchUiState(forumName = initialForum))
    val state: StateFlow<SearchUiState> = _state.asStateFlow()
    private var job: kotlinx.coroutines.Job? = null

    fun updateQuery(query: String) {
        _state.update { it.copy(query = query) }
    }

    fun submit(query: String = _state.value.query) {
        val clean = query.trim()
        if (clean.isBlank()) return
        _state.update {
            it.copy(
                query = clean,
                submittedQuery = clean,
                loading = true,
                error = null,
                page = 1,
                threads = if (it.tab == SearchTab.Threads) emptyList() else it.threads,
                forums = if (it.tab == SearchTab.Forums) emptyList() else it.forums,
                users = if (it.tab == SearchTab.Users) emptyList() else it.users,
            )
        }
        search(clean, _state.value.tab, 1)
    }

    fun setTab(tab: SearchTab) {
        if (tab == _state.value.tab) return
        _state.update { it.copy(tab = tab, error = null) }
        if (_state.value.submittedQuery.isNotBlank()) {
            val hasData = when (tab) {
                SearchTab.Threads -> _state.value.threads.isNotEmpty()
                SearchTab.Forums -> _state.value.forums.isNotEmpty()
                SearchTab.Users -> _state.value.users.isNotEmpty()
            }
            if (!hasData) {
                _state.update { it.copy(loading = true) }
                search(_state.value.submittedQuery, tab, 1)
            }
        }
    }

    fun loadMore() {
        if (job?.isActive == true || !_state.value.hasMore || _state.value.tab != SearchTab.Threads) return
        _state.update { it.copy(loadingMore = true) }
        search(_state.value.submittedQuery, SearchTab.Threads, _state.value.page + 1)
    }

    fun retry() {
        submit(_state.value.submittedQuery)
    }

    private fun search(query: String, tab: SearchTab, page: Int) {
        job?.cancel()
        job = viewModelScope.launch {
            runCatching {
                when (tab) {
                    SearchTab.Threads -> app.container.client.searchThreads(query, page, _state.value.forumName)
                    SearchTab.Forums -> app.container.client.searchForums(query, page)
                    SearchTab.Users -> app.container.client.searchUsers(query)
                }
            }.onSuccess { result ->
                _state.update { state ->
                    when (tab) {
                        SearchTab.Threads -> {
                            @Suppress("UNCHECKED_CAST")
                            val pageResult = result as com.tiebareader.app.core.model.SearchPage<SearchThreadResult>
                            state.copy(
                                threads = if (page == 1) pageResult.results else state.threads + pageResult.results,
                                loading = false,
                                loadingMore = false,
                                error = null,
                                hasMore = pageResult.hasMore,
                                page = page,
                            )
                        }
                        SearchTab.Forums -> {
                            @Suppress("UNCHECKED_CAST")
                            val pageResult = result as com.tiebareader.app.core.model.SearchPage<SearchForumResult>
                            state.copy(forums = pageResult.results, loading = false, loadingMore = false, error = null, hasMore = false, page = page)
                        }
                        SearchTab.Users -> {
                            @Suppress("UNCHECKED_CAST")
                            val pageResult = result as com.tiebareader.app.core.model.SearchPage<SearchUserResult>
                            state.copy(users = pageResult.results, loading = false, loadingMore = false, error = null, hasMore = false, page = page)
                        }
                    }
                }
            }.onFailure { error ->
                _state.update { it.copy(loading = false, loadingMore = false, error = error.userMessage()) }
            }
        }
    }
}
