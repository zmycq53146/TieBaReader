package com.tiebareader.app.feature.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.data.FavoriteForumEntity
import com.tiebareader.app.core.data.RecentForumEntity
import com.tiebareader.app.core.model.Account
import com.tiebareader.app.core.model.Forum
import com.tiebareader.app.feature.home.userMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FollowUiState(
    val forums: List<Forum> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
)

class FollowViewModel(private val app: TiebaApplication) : ViewModel() {
    private val _state = MutableStateFlow(FollowUiState())
    val state: StateFlow<FollowUiState> = _state.asStateFlow()
    private var refreshJob: Job? = null
    private val avatarRefreshAttempted = mutableSetOf<String>()

    val recentForums: StateFlow<List<RecentForumEntity>> = app.container.forumLocalRepository.recent.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        emptyList(),
    )
    val favorites: StateFlow<List<FavoriteForumEntity>> = app.container.forumLocalRepository.favorites.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        emptyList(),
    )

    init {
        viewModelScope.launch {
            app.container.accountStore.account
                .distinctUntilChangedBy { it?.uid }
                .collect { account ->
                    refreshJob?.cancel()
                    if (account == null) {
                        _state.value = FollowUiState()
                    } else {
                        _state.value = FollowUiState(loading = true)
                        refresh(account)
                    }
                }
        }
    }

    fun refresh() {
        app.container.accountStore.account.value?.let { account ->
            refreshJob?.cancel()
            refresh(account)
        }
    }

    fun toggleFavorite(forum: Forum) {
        viewModelScope.launch { app.container.forumLocalRepository.toggleFavorite(forum) }
    }

    fun removeFavorites(names: Collection<String>) {
        viewModelScope.launch { app.container.forumLocalRepository.removeFavorites(names) }
    }

    /**
     * 收藏里缓存的是收藏当时的吧头像地址，链接可能已过期。图片加载失败时按需重新拉一次吧信息，
     * 拿到新地址后写回数据库，收藏头像即可自愈（匿名状态也可用）。
     */
    fun refreshFavoriteAvatar(name: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || !avatarRefreshAttempted.add(cleanName)) return
        viewModelScope.launch {
            runCatching {
                app.container.client.forumInfo(app.container.accountStore.account.value, cleanName)
            }.onSuccess { forum ->
                app.container.forumLocalRepository.syncFavoriteMeta(forum)
            }
        }
    }

    private fun refresh(account: Account) {
        refreshJob = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { app.container.client.followedForums(account) }
                .onSuccess { forums ->
                    _state.update { it.copy(forums = forums, loading = false, error = null) }
                    app.container.forumLocalRepository.syncFavoriteMeta(forums)
                }
                .onFailure { error -> _state.update { it.copy(loading = false, error = error.userMessage()) } }
        }
    }
}
