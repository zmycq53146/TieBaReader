package com.tiebareader.app.feature.messages

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.model.MessageItem
import com.tiebareader.app.feature.home.userMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MessagesUiState(
    val isReply: Boolean = true,
    val messages: List<MessageItem> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
)

class MessagesViewModel(private val app: TiebaApplication) : ViewModel() {
    private val _state = MutableStateFlow(MessagesUiState())
    val state: StateFlow<MessagesUiState> = _state.asStateFlow()
    private var loadJob: Job? = null
    private var visible = false
    private var loadedKey: Pair<String, Boolean>? = null

    init {
        viewModelScope.launch {
            app.container.accountStore.account
                .map { it?.uid }
                .distinctUntilChanged()
                .collect { uid ->
                    loadJob?.cancel()
                    loadedKey = null
                    if (uid == null) {
                        _state.update { it.copy(messages = emptyList(), loading = false, error = null) }
                    } else {
                        _state.update { it.copy(messages = emptyList(), error = null) }
                        if (visible) {
                            load(_state.value.isReply)
                        }
                    }
                }
        }
    }

    fun setVisible(isVisible: Boolean) {
        visible = isVisible
        if (!isVisible) return
        val uid = app.container.accountStore.account.value?.uid ?: return
        val key = uid to _state.value.isReply
        if (loadedKey != key && loadJob?.isActive != true) {
            load(_state.value.isReply)
        }
    }

    fun setTab(isReply: Boolean) {
        if (_state.value.isReply == isReply) return
        _state.update { it.copy(isReply = isReply, messages = emptyList()) }
        load(isReply)
    }

    fun refresh() = load(_state.value.isReply)

    private fun load(isReply: Boolean) {
        val account = app.container.accountStore.account.value ?: return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { app.container.client.messages(account, isReply, 0) }
                .onSuccess { list ->
                    _state.update {
                        if (it.isReply == isReply) {
                            loadedKey = account.uid to isReply
                            it.copy(messages = list, loading = false, error = null)
                        } else {
                            it
                        }
                    }
                }
                .onFailure { error ->
                    _state.update {
                        if (it.isReply == isReply) it.copy(loading = false, error = error.userMessage()) else it
                    }
                }
        }
    }
}
