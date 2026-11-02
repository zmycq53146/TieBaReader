package com.tiebalite.app.feature.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tiebalite.app.TiebaApplication
import com.tiebalite.app.core.data.FavoriteForumEntity
import com.tiebalite.app.core.data.RecentForumEntity
import com.tiebalite.app.core.model.Account
import com.tiebalite.app.core.model.Forum
import com.tiebalite.app.feature.home.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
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

    val recentForums: StateFlow<List<RecentForumEntity>> = app.container.forumLocalRepository.recent.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )
    val favorites: StateFlow<List<FavoriteForumEntity>> = app.container.forumLocalRepository.favorites.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )
    val favoriteNames: StateFlow<Set<String>> = favorites
        .map { entries -> entries.mapTo(HashSet()) { it.name } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    init {
        viewModelScope.launch {
            app.container.accountStore.account.collect { account ->
                if (account == null) {
                    _state.value = FollowUiState()
                } else {
                    refresh(account)
                }
            }
        }
    }

    fun refresh() {
        app.container.accountStore.account.value?.let(::refresh)
    }

    fun toggleFavorite(forum: Forum) {
        viewModelScope.launch { app.container.forumLocalRepository.toggleFavorite(forum) }
    }

    fun removeFavorites(names: Collection<String>) {
        viewModelScope.launch { app.container.forumLocalRepository.removeFavorites(names) }
    }

    private fun refresh(account: Account) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { app.container.client.followedForums(account) }
                .onSuccess { forums -> _state.update { it.copy(forums = forums, loading = false, error = null) } }
                .onFailure { error -> _state.update { it.copy(loading = false, error = error.userMessage()) } }
        }
    }
}
