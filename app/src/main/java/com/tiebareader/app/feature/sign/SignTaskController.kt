package com.tiebareader.app.feature.sign

import com.tiebareader.app.core.model.Account
import com.tiebareader.app.core.model.Forum
import com.tiebareader.app.core.network.TiebaException
import com.tiebareader.app.core.network.isAlreadySignedForum
import com.tiebareader.app.feature.home.userMessage
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SignTaskController(
    private val scope: CoroutineScope,
    private val fetchFollowedForums: suspend (Account) -> List<Forum>,
    private val signForum: suspend (Account, Long, String) -> Unit,
    private val fetchTbs: suspend (Account) -> String,
    private val onAccountTbsRefreshed: (Account, String) -> Unit,
    private val signedToday: (String?) -> Set<Long>,
    private val markSigned: (String?, Long) -> Unit,
    private val interactionsEnabled: suspend () -> Boolean,
    private val currentAccount: () -> Account?,
    private val onTaskActiveChanged: (Boolean) -> Unit,
    private val elapsedRealtimeMs: () -> Long,
    private val randomDelayMs: (Long, Long) -> Long = { from, until -> Random.nextLong(from, until) },
) {
    private val _state = MutableStateFlow(SignRunUiState())
    val state: StateFlow<SignRunUiState> = _state.asStateFlow()

    private val paused = MutableStateFlow(false)
    private var job: Job? = null
    private var taskAccount: Account? = null
    private var lastConfig: SignTaskConfig? = null
    @Volatile
    private var screenVisible: Boolean = false

    fun isScreenVisible(): Boolean = screenVisible

    fun setScreenVisible(visible: Boolean) {
        screenVisible = visible
        if (visible) {
            _state.update { it.copy(hasUnreadResult = false) }
        }
    }

    fun dismissUnreadResult() {
        _state.update { it.copy(hasUnreadResult = false) }
    }

    fun start(account: Account?, config: SignTaskConfig): Boolean {
        if (_state.value.isRunning) return false
        lastConfig = config
        if (config.ids.isEmpty()) {
            _state.update {
                SignRunUiState(
                    phase = SignPhase.DONE,
                    pace = config.pace,
                    restEnabled = config.restEnabled,
                    message = "没有需要签到的贴吧",
                    hasActiveTask = false,
                )
            }
            return false
        }
        if (account == null) {
            _state.update {
                SignRunUiState(
                    phase = SignPhase.DONE,
                    pace = config.pace,
                    restEnabled = config.restEnabled,
                    message = "请先登录",
                    hasActiveTask = false,
                )
            }
            return false
        }

        job?.cancel()
        paused.value = false
        taskAccount = account
        _state.value = SignRunUiState(
            phase = SignPhase.LOADING,
            pace = config.pace,
            restEnabled = config.restEnabled,
            accountUid = account.uid,
            accountName = account.name,
            hasActiveTask = true,
        )
        onTaskActiveChanged(true)

        job = scope.launch {
            if (!interactionsEnabled()) {
                finishWithTermination(message = "账号互动已在设置中关闭", stoppedByUser = false)
                return@launch
            }

            runCatching { fetchFollowedForums(account) }
                .onSuccess { forums ->
                    val byId = forums.associateBy { it.id }
                    val selected = config.ids.mapNotNull { byId[it] }
                    val signed = signedToday(account.uid)
                    var targets = if (config.skipSigned) selected.filterNot { it.id in signed } else selected
                    if (config.randomOrder) targets = targets.shuffled()
                    val items = targets.map { SignForumItem(it, SignStatus.PENDING) }
                    if (items.isEmpty()) {
                        _state.update {
                            it.copy(
                                items = emptyList(),
                                phase = SignPhase.DONE,
                                message = "选中的贴吧今日都已签到",
                                hasUnreadResult = !screenVisible,
                                hasActiveTask = false,
                            )
                        }
                        onTaskActiveChanged(false)
                    } else {
                        _state.update { it.copy(items = items, phase = SignPhase.SIGNING) }
                        executeSigningLoop(config)
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            phase = SignPhase.DONE,
                            error = error.userMessage(),
                            hasUnreadResult = !screenVisible,
                            hasActiveTask = false,
                        )
                    }
                    onTaskActiveChanged(false)
                }
        }
        return true
    }

    fun retryPrepare() {
        val config = lastConfig ?: return
        if (_state.value.isRunning) return
        start(taskAccount ?: currentAccount(), config)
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

    fun stop(reason: String? = null, stoppedByUser: Boolean = true) {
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
                stoppedByUser = stoppedByUser,
                hasActiveTask = false,
                hasUnreadResult = wasRunning && !screenVisible && !stoppedByUser,
                message = reason ?: if (wasRunning) "已停止签到" else state.message,
            )
        }
        onTaskActiveChanged(false)
    }

    fun retryFailed() {
        if (_state.value.isRunning || job?.isActive == true) return
        if (_state.value.items.none { it.status == SignStatus.FAILED }) return
        val config = lastConfig ?: return
        val account = taskAccount ?: currentAccount() ?: return
        taskAccount = account
        paused.value = false
        _state.update { state ->
            state.copy(
                items = state.items.map {
                    if (it.status == SignStatus.FAILED) it.copy(status = SignStatus.PENDING) else it
                },
                phase = SignPhase.SIGNING,
                stoppedByUser = false,
                hasUnreadResult = false,
                hasActiveTask = true,
                message = null,
            )
        }
        onTaskActiveChanged(true)
        job = scope.launch { executeSigningLoop(config) }
    }

    fun retryOne(forumId: Long) {
        if (_state.value.isRunning || job?.isActive == true) return
        val exists = _state.value.items.any { it.forum.id == forumId && it.status == SignStatus.FAILED }
        if (!exists) return
        val config = lastConfig ?: return
        val account = taskAccount ?: currentAccount() ?: return
        taskAccount = account
        paused.value = false
        _state.update { state ->
            state.copy(
                items = state.items.map {
                    if (it.forum.id == forumId) it.copy(status = SignStatus.PENDING) else it
                },
                phase = SignPhase.SIGNING,
                stoppedByUser = false,
                hasUnreadResult = false,
                hasActiveTask = true,
                message = null,
            )
        }
        onTaskActiveChanged(true)
        job = scope.launch { executeSigningLoop(config) }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    private suspend fun executeSigningLoop(config: SignTaskConfig) {
        var account = taskAccount ?: return
        if (!interactionsEnabled()) {
            finishWithTermination(message = "账号互动已在设置中关闭", stoppedByUser = false)
            return
        }

        if (account.tbs.isBlank()) {
            val refreshed = runCatching { fetchTbs(account) }.getOrNull().orEmpty()
            if (refreshed.isNotBlank()) {
                account = account.copy(tbs = refreshed)
                taskAccount = account
                onAccountTbsRefreshed(account, refreshed)
            }
        }

        var processed = 0
        var consecutiveFailures = 0
        var tbsRefreshedInRun = false
        val pace = config.pace

        while (currentCoroutineContext().isActive) {
            if (!interactionsEnabled()) {
                finishWithTermination(message = "账号互动已在设置中关闭", stoppedByUser = false)
                return
            }
            val next = _state.value.items.firstOrNull { it.status == SignStatus.PENDING } ?: break
            if (processed > 0) {
                val delayMs = if (config.restEnabled && processed % pace.restEvery == 0) {
                    randomDelayMs(pace.restMinMs, pace.restMaxMs)
                } else {
                    randomDelayMs(pace.minDelayMs, pace.maxDelayMs)
                }
                if (!waitWithCountdown(delayMs)) return
            }
            while (paused.value) delay(PAUSE_POLL_MS)
            if (!currentCoroutineContext().isActive) return

            updateStatus(next.forum.id, SignStatus.SIGNING)
            var result = runCatching { signForum(account, next.forum.id, next.forum.name) }
            var error = result.exceptionOrNull()

            if (error != null && !tbsRefreshedInRun && error.shouldRefreshTbs()) {
                tbsRefreshedInRun = true
                val refreshed = runCatching { fetchTbs(account) }.getOrNull().orEmpty()
                if (refreshed.isNotBlank() && refreshed != account.tbs) {
                    account = account.copy(tbs = refreshed)
                    taskAccount = account
                    onAccountTbsRefreshed(account, refreshed)
                    result = runCatching { signForum(account, next.forum.id, next.forum.name) }
                    error = result.exceptionOrNull()
                }
            }

            when {
                result.isSuccess -> {
                    markSigned(account.uid, next.forum.id)
                    updateStatus(next.forum.id, SignStatus.SUCCESS)
                    consecutiveFailures = 0
                }
                error is TiebaException.SessionExpired -> {
                    updateStatus(next.forum.id, SignStatus.FAILED)
                    finishWithTermination(message = "登录已过期，请重新登录", stoppedByUser = false)
                    return
                }
                error != null && error.isAlreadySignedForum() -> {
                    markSigned(account.uid, next.forum.id)
                    updateStatus(next.forum.id, SignStatus.ALREADY)
                    consecutiveFailures = 0
                }
                else -> {
                    updateStatus(next.forum.id, SignStatus.FAILED)
                    consecutiveFailures++
                    if (error is TiebaException.Network) {
                        if (!waitWithCountdown(NETWORK_RETRY_DELAY_MS)) return
                    }
                }
            }

            processed++
            if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES) {
                finishWithTermination(message = "连续签到失败，已自动停止", stoppedByUser = false)
                return
            }
        }
        finishNormally()
    }

    private fun finishNormally() {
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
                stoppedByUser = false,
                hasActiveTask = false,
                hasUnreadResult = !screenVisible,
                message = text,
            )
        }
        onTaskActiveChanged(false)
    }

    private fun finishWithTermination(message: String, stoppedByUser: Boolean) {
        _state.update {
            it.copy(
                phase = SignPhase.DONE,
                currentId = null,
                nextDelayTotalMs = 0L,
                nextDelayRemainingMs = 0L,
                stoppedByUser = stoppedByUser,
                hasActiveTask = false,
                hasUnreadResult = !screenVisible && !stoppedByUser,
                message = message,
            )
        }
        onTaskActiveChanged(false)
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
        var elapsedBeforePause = 0L
        var segmentStart = elapsedRealtimeMs()
        _state.update { it.copy(nextDelayTotalMs = total, nextDelayRemainingMs = total) }
        var lastRemaining = total

        while (true) {
            if (!currentCoroutineContext().isActive) {
                _state.update { it.copy(nextDelayTotalMs = 0L, nextDelayRemainingMs = 0L) }
                return false
            }
            if (paused.value) {
                elapsedBeforePause += (elapsedRealtimeMs() - segmentStart).coerceAtLeast(0L)
                while (paused.value && currentCoroutineContext().isActive) {
                    delay(PAUSE_POLL_MS)
                }
                if (!currentCoroutineContext().isActive) {
                    _state.update { it.copy(nextDelayTotalMs = 0L, nextDelayRemainingMs = 0L) }
                    return false
                }
                segmentStart = elapsedRealtimeMs()
            }
            val elapsed = elapsedBeforePause + (elapsedRealtimeMs() - segmentStart).coerceAtLeast(0L)
            val remaining = (total - elapsed).coerceAtLeast(0L)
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

    private fun Throwable.shouldRefreshTbs(): Boolean {
        val api = this as? TiebaException.Api ?: return false
        val msg = api.message.orEmpty().lowercase()
        return api.code == 1 || "tbs" in msg || "校验" in msg || "验证" in msg
    }

    companion object {
        const val MAX_CONSECUTIVE_FAILURES = 3
        const val NETWORK_RETRY_DELAY_MS = 10_000L
        const val COUNTDOWN_TICK_MS = 100L
        const val PAUSE_POLL_MS = 200L
    }
}
