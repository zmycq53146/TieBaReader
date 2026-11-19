package com.tiebareader.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.data.AppSettings
import com.tiebareader.app.core.design.formatBytes
import com.tiebareader.app.core.media.ImageCacheManager
import com.tiebareader.app.core.model.GifPolicy
import com.tiebareader.app.core.model.ImageQuality
import com.tiebareader.app.core.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class StorageStats(
    val searchCount: Int = 0,
    val imageCacheBytes: Long = 0L,
    val loading: Boolean = true,
)

class SettingsViewModel(private val app: TiebaApplication) : ViewModel() {
    val settings: StateFlow<AppSettings> = app.container.settings.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AppSettings(),
    )

    private val _storage = MutableStateFlow(StorageStats())
    val storage: StateFlow<StorageStats> = _storage.asStateFlow()

    private val _clearingImages = MutableStateFlow(false)
    val clearingImages: StateFlow<Boolean> = _clearingImages.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { app.container.settings.setTheme(mode) }
    fun setGifPolicy(policy: GifPolicy) = viewModelScope.launch { app.container.settings.setGifPolicy(policy) }
    fun setImageQuality(quality: ImageQuality) = viewModelScope.launch { app.container.settings.setImageQuality(quality) }
    fun setInteractions(enabled: Boolean) = viewModelScope.launch { app.container.settings.setInteractionsEnabled(enabled) }
    fun setWrites(enabled: Boolean) = viewModelScope.launch { app.container.settings.setWritesEnabled(enabled) }
    fun setAutoSign(enabled: Boolean) = viewModelScope.launch { app.container.settings.setAutoSignEnabled(enabled) }
    fun setAnimationLevel(level: Int) = viewModelScope.launch { app.container.settings.setAnimationLevel(level) }
    fun setHaptics(enabled: Boolean) = viewModelScope.launch { app.container.settings.setHapticsEnabled(enabled) }
    fun setCollapsePinnedThreads(enabled: Boolean) =
        viewModelScope.launch { app.container.settings.setCollapsePinnedThreads(enabled) }
    fun setDataSaver(enabled: Boolean) = viewModelScope.launch { app.container.settings.setDataSaver(enabled) }
    fun setAutoLoadOriginal(enabled: Boolean) =
        viewModelScope.launch { app.container.settings.setAutoLoadOriginal(enabled) }
    fun setImageWatermark(enabled: Boolean) =
        viewModelScope.launch { app.container.settings.setImageWatermarkEnabled(enabled) }

    fun refreshStorage() {
        _storage.update { it.copy(loading = true) }
        viewModelScope.launch {
            val stats = withContext(Dispatchers.IO) {
                StorageStats(
                    searchCount = app.container.searchHistory.history.value.size,
                    imageCacheBytes = ImageCacheManager.sizeBytes(app),
                    loading = false,
                )
            }
            _storage.value = stats
        }
    }

    fun clearSearchHistory() {
        val count = app.container.searchHistory.history.value.size
        app.container.searchHistory.clear()
        _storage.update { it.copy(searchCount = 0) }
        _message.value = if (count > 0) {
            "已清空搜索历史（$count 条）"
        } else {
            "搜索历史已经是空的"
        }
    }

    fun clearImageCache() {
        if (_clearingImages.value) return
        viewModelScope.launch {
            _clearingImages.value = true
            try {
                val before = withContext(Dispatchers.IO) { ImageCacheManager.sizeBytes(app) }
                val ok = ImageCacheManager.clear(app)
                val remaining = withContext(Dispatchers.IO) { ImageCacheManager.sizeBytes(app) }
                val released = (before - remaining).coerceAtLeast(0L)
                _storage.update { it.copy(imageCacheBytes = remaining, loading = false) }
                _message.value = when {
                    !ok -> "清除失败，请重试"
                    released > 0 -> "已清除图片缓存，释放 ${formatBytes(released)}"
                    before > 0 -> "已清除图片缓存"
                    else -> "图片缓存已经是空的"
                }
            } finally {
                _clearingImages.value = false
            }
        }
    }

    fun consumeMessage() {
        _message.value = null
    }
}
