package com.tiebareader.app.feature.sign

import com.tiebareader.app.core.model.Forum
import com.tiebareader.app.core.model.SignPace

enum class SignStatus {
    PENDING,
    SIGNING,
    SUCCESS,
    ALREADY,
    FAILED,
}

data class SignForumItem(
    val forum: Forum,
    val status: SignStatus = SignStatus.PENDING,
)

enum class SignFilter(val label: String) {
    All("全部"),
    Pending("未签到"),
    Signed("已签到"),
}

enum class SignPhase {
    LOADING,
    SIGNING,
    PAUSED,
    DONE,
}

data class SignManageUiState(
    val forums: List<Forum> = emptyList(),
    val selectedIds: Set<Long> = emptySet(),
    val signedToday: Set<Long> = emptySet(),
    val filter: SignFilter = SignFilter.All,
    val randomOrder: Boolean = true,
    val skipSigned: Boolean = true,
    val pace: SignPace = SignPace.Fast,
    val restEnabled: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
    val message: String? = null,
) {
    val visibleForums: List<Forum>
        get() = when (filter) {
            SignFilter.All -> forums
            SignFilter.Pending -> forums.filterNot { it.id in signedToday }
            SignFilter.Signed -> forums.filter { it.id in signedToday }
        }

    val targetIds: Set<Long>
        get() = if (skipSigned) selectedIds.filterNot { it in signedToday }.toSet() else selectedIds

    val estimatedSeconds: Int
        get() {
            val count = targetIds.size
            if (count == 0) return 0
            val rests = if (restEnabled) (count - 1) / pace.restEvery else 0
            return (count * pace.averageDelayMs / 1000.0 + rests * (pace.averageRestMs / 1000.0)).toInt()
        }
}

data class SignTaskConfig(
    val ids: List<Long>,
    val randomOrder: Boolean,
    val skipSigned: Boolean,
    val pace: SignPace,
    val restEnabled: Boolean,
)

data class SignRunUiState(
    val items: List<SignForumItem> = emptyList(),
    val phase: SignPhase = SignPhase.LOADING,
    val currentId: Long? = null,
    val nextDelayTotalMs: Long = 0L,
    val nextDelayRemainingMs: Long = 0L,
    val error: String? = null,
    val message: String? = null,
    val pace: SignPace = SignPace.Fast,
    val restEnabled: Boolean = false,
    val accountUid: String? = null,
    val accountName: String? = null,
    val hasUnreadResult: Boolean = false,
    val stoppedByUser: Boolean = false,
    val hasActiveTask: Boolean = false,
) {
    val nextDelaySeconds: Int
        get() = if (nextDelayRemainingMs <= 0L) 0 else ((nextDelayRemainingMs + 999L) / 1000L).toInt()
    val cooldownProgress: Float
        get() = if (nextDelayTotalMs <= 0L) {
            0f
        } else {
            (nextDelayRemainingMs.toFloat() / nextDelayTotalMs).coerceIn(0f, 1f)
        }
    val total: Int get() = items.size
    val doneCount: Int
        get() = items.count {
            it.status == SignStatus.SUCCESS || it.status == SignStatus.ALREADY || it.status == SignStatus.FAILED
        }
    val successCount: Int get() = items.count { it.status == SignStatus.SUCCESS }
    val alreadyCount: Int get() = items.count { it.status == SignStatus.ALREADY }
    val failedCount: Int get() = items.count { it.status == SignStatus.FAILED }
    val progress: Float get() = if (total == 0) 0f else doneCount.toFloat() / total
    val currentName: String? get() = currentId?.let { id -> items.firstOrNull { it.forum.id == id }?.forum?.title }
    val activeForum: Forum?
        get() = currentId?.let { id -> items.firstOrNull { it.forum.id == id }?.forum }
            ?: items.firstOrNull { it.status == SignStatus.PENDING }?.forum
    val isRunning: Boolean get() = hasActiveTask && (phase == SignPhase.LOADING || phase == SignPhase.SIGNING || phase == SignPhase.PAUSED)
}

fun Long.formatDelaySeconds(): String {
    val whole = this / 1000
    val tenth = (this % 1000) / 100
    return "$whole.$tenth"
}
