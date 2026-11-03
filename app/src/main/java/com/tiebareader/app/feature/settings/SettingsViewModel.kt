package com.tiebareader.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tiebareader.app.TiebaApplication
import com.tiebareader.app.core.data.AppSettings
import com.tiebareader.app.core.model.GifPolicy
import com.tiebareader.app.core.model.ImageQuality
import com.tiebareader.app.core.model.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val app: TiebaApplication) : ViewModel() {
    val settings: StateFlow<AppSettings> = app.container.settings.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AppSettings(),
    )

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
}
