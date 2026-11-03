package com.tiebareader.app.feature.thread

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.model.Subpost
import com.tiebareader.app.core.model.SubpostPage
import com.tiebareader.app.core.network.TiebaException
import com.tiebareader.app.feature.home.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SubpostsUiState(
    val page: SubpostPage? = null,
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val hasMore: Boolean = true,
    val currentPage: Int = 1,
    val replySending: Boolean = false,
    val message: String? = null,
)

class SubpostsViewModel(
    private val app: TiebaApplication,
    private val threadId: Long,
    private val postId: ULong,
    private val forumId: Long,
    private val forumName: String,
) : ViewModel() {
    private val _state = MutableStateFlow(SubpostsUiState())
    val state: StateFlow<SubpostsUiState> = _state.asStateFlow()
    private var job: kotlinx.coroutines.Job? = null

    init {
        load(1)
    }

    fun loadMore() {
        if (job?.isActive == true || !_state.value.hasMore) return
        _state.update { it.copy(loadingMore = true) }
        load(_state.value.currentPage + 1)
    }

    fun retry() {
        _state.update { it.copy(loading = true, error = null) }
        load(1)
    }

    suspend fun reply(content: String, targetSubpost: Subpost? = null): Result<Unit> {
        val account = app.container.accountStore.account.value
            ?: return Result.failure(TiebaException.LoginRequired())
        val settings = app.container.settings.current()
        if (!settings.writesEnabled) return Result.failure(TiebaException.FeatureDisabled("发帖与回复"))
        if (!settings.interactionsEnabled) return Result.failure(TiebaException.FeatureDisabled("账号互动"))
        val page = _state.value.page ?: return Result.failure(TiebaException.Decode(IllegalStateException("楼层尚未加载")))
        _state.update { it.copy(replySending = true) }
        return runCatching {
            app.container.client.reply(
                account = account,
                forumId = forumId,
                forumName = forumName,
                threadId = threadId,
                content = content,
                postId = postId,
                replyUid = targetSubpost?.author?.id ?: page.parentPost.author.id,
                quoteSubpostId = targetSubpost?.id,
            )
        }.also { result ->
            _state.update {
                it.copy(
                    replySending = false,
                    message = result.exceptionOrNull()?.userMessage() ?: "回复已发送",
                )
            }
            if (result.isSuccess) {
                _state.update { it.copy(page = null, loading = true) }
                load(1)
            }
        }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    private fun load(pageNumber: Int) {
        job = viewModelScope.launch {
            runCatching {
                app.container.client.subposts(
                    app.container.accountStore.account.value,
                    threadId,
                    postId,
                    forumId,
                    pageNumber,
                )
            }.onSuccess { page ->
                _state.update {
                    val existing = it.page
                    it.copy(
                        page = if (existing == null || pageNumber == 1) page else existing.copy(
                            subposts = existing.subposts + page.subposts.filter { new -> existing.subposts.none { old -> old.id == new.id } },
                            currentPage = page.currentPage,
                            hasMore = page.hasMore,
                        ),
                        loading = false,
                        loadingMore = false,
                        error = null,
                        hasMore = page.hasMore,
                        currentPage = page.currentPage.takeIf { value -> value > 0 } ?: pageNumber,
                    )
                }
            }.onFailure { error ->
                _state.update { it.copy(loading = false, loadingMore = false, error = error.userMessage()) }
            }
        }
    }
}
