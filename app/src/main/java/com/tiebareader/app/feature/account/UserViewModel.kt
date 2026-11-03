package com.tiebareader.app.feature.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.model.ThreadSummary
import com.tiebareader.app.core.model.UserProfile
import com.tiebareader.app.core.model.UserSummary
import com.tiebareader.app.feature.home.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UserUiState(
    val userId: Long,
    val profile: UserProfile? = null,
    val threads: List<ThreadSummary> = emptyList(),
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val hasMore: Boolean = false,
    val page: Int = 1,
)

class UserViewModel(
    private val app: TiebaApplication,
    private val userId: Long,
    private val fallbackName: String,
) : ViewModel() {
    private val _state = MutableStateFlow(UserUiState(userId))
    val state: StateFlow<UserUiState> = _state.asStateFlow()
    private var job: kotlinx.coroutines.Job? = null

    init {
        load(1, true)
    }

    fun retry() {
        load(1, true)
    }

    fun loadMore() {
        if (job?.isActive == true || !_state.value.hasMore) return
        _state.update { it.copy(loadingMore = true) }
        load(_state.value.page + 1, false)
    }

    private fun load(page: Int, reset: Boolean) {
        job = viewModelScope.launch {
            _state.update { if (reset) it.copy(loading = true, error = null) else it }
            val fallback = UserSummary(id = userId, name = fallbackName, displayName = fallbackName)
            val account = app.container.accountStore.account.value
            val profileResult = runCatching { app.container.client.userProfile(account, fallback) }
            val threadsResult = runCatching { app.container.client.userThreads(account, userId, page) }
            profileResult.onSuccess { profile ->
                threadsResult.onSuccess { threads ->
                    _state.update {
                        it.copy(
                            profile = profile,
                            threads = if (reset) threads.threads else it.threads + threads.threads,
                            loading = false,
                            loadingMore = false,
                            error = null,
                            hasMore = threads.hasMore,
                            page = page,
                        )
                    }
                }.onFailure { error ->
                    _state.update { it.copy(loading = false, loadingMore = false, error = error.userMessage(), profile = profile) }
                }
            }.onFailure { error ->
                _state.update { it.copy(loading = false, loadingMore = false, error = error.userMessage()) }
            }
        }
    }
}
