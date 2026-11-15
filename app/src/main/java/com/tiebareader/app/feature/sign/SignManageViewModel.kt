package com.tiebareader.app.feature.sign

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.model.SignPace
import com.tiebareader.app.feature.home.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SignManageViewModel(private val app: TiebaApplication) : ViewModel() {
    private val signStore = app.container.signStore
    private val controller = app.container.signTaskController
    private val _state = MutableStateFlow(SignManageUiState())
    val state: StateFlow<SignManageUiState> = _state.asStateFlow()
    val taskState: StateFlow<SignRunUiState> = controller.state

    init {
        reload()
        viewModelScope.launch {
            signStore.signedUpdates.collect {
                refreshSignedToday()
            }
        }
    }

    fun reload() {
        val account = app.container.accountStore.account.value
        if (account == null) {
            _state.update { it.copy(loading = false, error = "请先登录") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { app.container.client.followedForums(account) }
                .onSuccess { forums ->
                    val knownIds = forums.mapTo(HashSet()) { it.id }
                    val signed = signStore.signedToday(account.uid)
                    val selection = if (signStore.hasSelection(account.uid)) {
                        signStore.selectedIds(account.uid).intersect(knownIds)
                    } else {
                        forums.filterNot { it.id in signed }.mapTo(HashSet()) { it.id }
                    }
                    _state.update {
                        it.copy(
                            forums = forums,
                            signedToday = signed,
                            selectedIds = selection,
                            randomOrder = signStore.randomOrder(),
                            skipSigned = signStore.skipSigned(),
                            pace = signStore.pace(),
                            restEnabled = signStore.restEnabled(),
                            loading = false,
                            error = null,
                        )
                    }
                }
                .onFailure { error ->
                    _state.update { it.copy(loading = false, error = error.userMessage()) }
                }
        }
    }

    fun refreshSignedToday() {
        val signed = signStore.signedToday(app.container.accountStore.account.value?.uid)
        _state.update { it.copy(signedToday = signed) }
    }

    fun setFilter(filter: SignFilter) {
        _state.update { it.copy(filter = filter) }
    }

    fun toggle(forumId: Long) {
        _state.update {
            it.copy(
                selectedIds = if (forumId in it.selectedIds) it.selectedIds - forumId else it.selectedIds + forumId,
            )
        }
    }

    fun selectAll() {
        _state.update { it.copy(selectedIds = it.forums.mapTo(HashSet()) { forum -> forum.id }) }
    }

    fun invertSelection() {
        _state.update {
            val allIds = it.forums.mapTo(HashSet()) { forum -> forum.id }
            it.copy(selectedIds = allIds - it.selectedIds)
        }
    }

    fun setRandomOrder(enabled: Boolean) {
        signStore.setRandomOrder(enabled)
        _state.update { it.copy(randomOrder = enabled) }
    }

    fun setSkipSigned(enabled: Boolean) {
        signStore.setSkipSigned(enabled)
        _state.update { it.copy(skipSigned = enabled) }
    }

    fun setPace(pace: SignPace) {
        signStore.setPace(pace)
        _state.update { it.copy(pace = pace) }
    }

    fun setRestEnabled(enabled: Boolean) {
        signStore.setRestEnabled(enabled)
        _state.update { it.copy(restEnabled = enabled) }
    }

    fun persistSelection() {
        signStore.saveSelectedIds(app.container.accountStore.account.value?.uid, _state.value.selectedIds)
    }

    fun startSign(): Boolean {
        val current = _state.value
        val account = app.container.accountStore.account.value
        persistSelection()
        return controller.start(
            account = account,
            config = SignTaskConfig(
                ids = current.targetIds.sorted(),
                randomOrder = current.randomOrder,
                skipSigned = current.skipSigned,
                pace = current.pace,
                restEnabled = current.restEnabled,
            ),
        )
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }
}
