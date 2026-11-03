package com.tiebareader.app.feature.sign

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.model.SignPace
import com.tiebareader.app.core.network.TiebaException
import com.tiebareader.app.core.network.isAlreadySignedForum
import com.tiebareader.app.feature.home.userMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

class SignRunViewModel(
    private val app: TiebaApplication,
    private val ids: List<Long>,
    private val randomOrder: Boolean,
    private val skipSigned: Boolean,
    private val pace: SignPace,
    private val restEnabled: Boolean,
) : ViewModel() {
    private val signStore = app.container.signStore
    private val _state = MutableStateFlow(SignRunUiState())
    val state: StateFlow<SignRunUiState> = _state.asStateFlow()
    private val paused = MutableStateFlow(false)
    private var job: Job? = null

    init {
        prepare()
    }

    fun prepare() {
        if (ids.isEmpty()) {
            _state.update { it.copy(phase = SignPhase.DONE, message = "没有需要签到的贴吧") }
            return
        }
        val account = app.container.accountStore.account.value
        if (account == null) {
            _state.update { it.copy(phase = SignPhase.DONE, message = "请先登录") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(phase = SignPhase.LOADING, error = null) }
            runCatching { app.container.client.followedForums(account) }
                .onSuccess { forums ->
                    val byId = forums.associateBy { it.id }
                    val selected = ids.mapNotNull { byId[it] }
                    val signed = signStore.signedToday()
                    var targets = if (skipSigned) selected.filterNot { it.id in signed } else selected
                    if (randomOrder) targets = targets.shuffled()
                    val items = targets.map { SignForumItem(it, SignStatus.PENDING) }
                    if (items.isEmpty()) {
                        _state.update {
                            it.copy(items = emptyList(), phase = SignPhase.DONE, message = "选中的贴吧今日都已签到")
                        }
                    } else {
                        _state.update { it.copy(items = items, phase = SignPhase.SIGNING) }
                        startSigning()
                    }
                }
                .onFailure { error ->
                    _state.update { it.copy(phase = SignPhase.DONE, error = error.userMessage()) }
                }
        }
    }

    fun pause() {
        if (_state.value.phase != SignPhase.SIGNING) return
        paused.value = true
        _state.update { it.copy(phase = SignPhase.PAUSED) }
    }

    fun resume() {
        if (_state.value.phase != SignPhase.PAUSED) return
        paused.value = false
        _state.update { it.copy(phase = SignPhase.SIGNING) }
    }

    fun stop() {
        val wasRunning = _state.value.isRunning
        job?.cancel()
        job = null
        paused.value = false
        _state.update { state ->
            state.copy(
                items = state.items.map {
                    if (it.status == SignStatus.SIGNING) it.copy(status = SignStatus.PENDING) else it
                },
                phase = SignPhase.DONE,
                currentId = null,
                nextDelayTotalMs = 0L,
                nextDelayRemainingMs = 0L,
                message = if (wasRunning) "已停止签到" else state.message,
            )
        }
    }

    fun retryFailed() {
        if (job?.isActive == true) return
        if (_state.value.items.none { it.status == SignStatus.FAILED }) return
        _state.update { state ->
            state.copy(
                items = state.items.map {
                    if (it.status == SignStatus.FAILED) it.copy(status = SignStatus.PENDING) else it
                },
                phase = SignPhase.SIGNING,
                message = null,
            )
        }
        startSigning()
    }

    fun retryOne(forumId: Long) {
        if (job?.isActive == true) return
        val exists = _state.value.items.any { it.forum.id == forumId && it.status == SignStatus.FAILED }
        if (!exists) return
        _state.update { state ->
            state.copy(
                items = state.items.map {
                    if (it.forum.id == forumId) it.copy(status = SignStatus.PENDING) else it
                },
                phase = SignPhase.SIGNING,
                message = null,
            )
        }
        startSigning()
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    private fun startSigning() {
        if (job?.isActive == true) return
        val account = app.container.accountStore.account.value ?: return
        job = viewModelScope.launch {
            val settings = app.container.settings.current()
            if (!settings.interactionsEnabled) {
                _state.update { it.copy(phase = SignPhase.DONE, message = "账号互动已在设置中关闭") }
                return@launch
            }

            var processed = 0
            var consecutiveFailures = 0
            while (currentCoroutineContext().isActive) {
                val next = _state.value.items.firstOrNull { it.status == SignStatus.PENDING } ?: break
                if (processed > 0) {
                    val delayMs = if (restEnabled && processed % pace.restEvery == 0) {
                        Random.nextLong(pace.restMinMs, pace.restMaxMs)
                    } else {
                        Random.nextLong(pace.minDelayMs, pace.maxDelayMs)
                    }
                    if (!waitWithCountdown(delayMs)) break
                }
                while (paused.value) delay(200)
                if (!currentCoroutineContext().isActive) break

                updateStatus(next.forum.id, SignStatus.SIGNING)
                val result = runCatching {
                    app.container.client.signForum(account, next.forum.id, next.forum.name)
                }
                val error = result.exceptionOrNull()

                when {
                    result.isSuccess -> {
                        signStore.markSigned(next.forum.id)
                        updateStatus(next.forum.id, SignStatus.SUCCESS)
                        consecutiveFailures = 0
                    }
                    error is TiebaException.SessionExpired -> {
                        updateStatus(next.forum.id, SignStatus.FAILED)
                        _state.update {
                            it.copy(phase = SignPhase.DONE, currentId = null, message = "登录已过期，请重新登录")
                        }
                        return@launch
                    }
                    error != null && error.isAlreadySignedForum() -> {
                        signStore.markSigned(next.forum.id)
                        updateStatus(next.forum.id, SignStatus.ALREADY)
                        consecutiveFailures = 0
                    }
                    else -> {
                        updateStatus(next.forum.id, SignStatus.FAILED)
                        consecutiveFailures++
                        if (error is TiebaException.Network) {
                            waitWithCountdown(NETWORK_RETRY_DELAY_MS)
                        }
                    }
                }

                processed++
                if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES) {
                    _state.update {
                        it.copy(phase = SignPhase.DONE, currentId = null, message = "连续签到失败，已自动停止")
                    }
                    return@launch
                }
            }
            finish()
        }
    }

    private fun finish() {
        val state = _state.value
        if (state.phase == SignPhase.DONE) return
        val succeeded = state.successCount + state.alreadyCount
        val failed = state.failedCount
        val text = buildString {
            append("签到完成：成功 $succeeded 个")
            if (failed > 0) append("，失败 $failed 个")
        }
        _state.update {
            it.copy(
                phase = SignPhase.DONE,
                currentId = null,
                nextDelayTotalMs = 0L,
                nextDelayRemainingMs = 0L,
                message = text,
            )
        }
    }

    private fun updateStatus(forumId: Long, status: SignStatus) {
        _state.update { state ->
            state.copy(
                currentId = if (status == SignStatus.SIGNING) forumId else null,
                items = state.items.map {
                    if (it.forum.id == forumId) it.copy(status = status) else it
                },
            )
        }
    }

    private suspend fun waitWithCountdown(millis: Long): Boolean {
        val total = millis.coerceAtLeast(1L)
        val startedAt = SystemClock.elapsedRealtime()
        _state.update { it.copy(nextDelayTotalMs = total, nextDelayRemainingMs = total) }
        var lastRemaining = total
        while (true) {
            if (!currentCoroutineContext().isActive) {
                _state.update { it.copy(nextDelayTotalMs = 0L, nextDelayRemainingMs = 0L) }
                return false
            }
            val remaining = (total - (SystemClock.elapsedRealtime() - startedAt)).coerceAtLeast(0L)
            if (remaining != lastRemaining) {
                lastRemaining = remaining
                _state.update { it.copy(nextDelayRemainingMs = remaining) }
            }
            if (remaining <= 0L) break
            delay(COUNTDOWN_TICK_MS)
        }
        _state.update { it.copy(nextDelayTotalMs = 0L, nextDelayRemainingMs = 0L) }
        return true
    }

    private companion object {
        const val MAX_CONSECUTIVE_FAILURES = 3
        const val NETWORK_RETRY_DELAY_MS = 10_000L
        const val COUNTDOWN_TICK_MS = 100L
    }
}
