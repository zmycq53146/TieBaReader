package com.tiebareader.app.feature.sign

import androidx.lifecycle.ViewModel
import com.tiebareader.app.TiebaApplication
import kotlinx.coroutines.flow.StateFlow

class SignRunViewModel(app: TiebaApplication) : ViewModel() {
    private val controller = app.container.signTaskController
    val state: StateFlow<SignRunUiState> = controller.state

    fun setScreenVisible(visible: Boolean) = controller.setScreenVisible(visible)
    fun retryPrepare() = controller.retryPrepare()
    fun pause() = controller.pause()
    fun resume() = controller.resume()
    fun stop() = controller.stop()
    fun retryFailed() = controller.retryFailed()
    fun retryOne(forumId: Long) = controller.retryOne(forumId)
    fun consumeMessage() = controller.consumeMessage()
}
