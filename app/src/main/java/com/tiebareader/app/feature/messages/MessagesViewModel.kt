package com.tiebareader.app.feature.messages

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.model.MessageItem
import com.tiebareader.app.feature.home.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    init {
        load(true)
    }

    fun setTab(isReply: Boolean) {
        if (_state.value.isReply == isReply) return
        _state.update { it.copy(isReply = isReply, messages = emptyList()) }
        load(isReply)
    }

    fun refresh() = load(_state.value.isReply)

    private fun load(isReply: Boolean) {
        val account = app.container.accountStore.account.value ?: return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { app.container.client.messages(account, isReply, 0) }
                .onSuccess { list ->
                    _state.update {
                        if (it.isReply == isReply) it.copy(messages = list, loading = false, error = null) else it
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
