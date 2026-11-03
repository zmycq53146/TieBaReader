package com.tiebareader.app.core.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tiebareader.app.core.model.GifPolicy
import com.tiebareader.app.core.model.ImageQuality
import com.tiebareader.app.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "tieba_settings")

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val gifPolicy: GifPolicy = GifPolicy.WifiOnly,
    val imageQuality: ImageQuality = ImageQuality.Smart,
    val interactionsEnabled: Boolean = true,
    val writesEnabled: Boolean = false,
    val autoSignEnabled: Boolean = false,
    val animationLevel: Int = 2,
    val hapticsEnabled: Boolean = true,
    val collapsePinnedThreads: Boolean = true,
    val dataSaver: Boolean = false,
    val autoLoadOriginal: Boolean = false,
    val imageWatermarkEnabled: Boolean = false,
)

class SettingsStore(private val context: Context) {
    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { it.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setTheme(mode: ThemeMode) = edit(KEY_THEME, mode.name)
    suspend fun setGifPolicy(policy: GifPolicy) = edit(KEY_GIF, policy.name)
    suspend fun setImageQuality(quality: ImageQuality) = edit(KEY_IMAGE_QUALITY, quality.name)
    suspend fun setInteractionsEnabled(enabled: Boolean) = edit(KEY_INTERACTIONS, enabled)
    suspend fun setWritesEnabled(enabled: Boolean) = edit(KEY_WRITES, enabled)
    suspend fun setAutoSignEnabled(enabled: Boolean) = edit(KEY_AUTO_SIGN, enabled)
    suspend fun setAnimationLevel(level: Int) = edit(KEY_ANIMATION, level.coerceIn(0, 2))
    suspend fun setHapticsEnabled(enabled: Boolean) = edit(KEY_HAPTICS, enabled)
    suspend fun setCollapsePinnedThreads(enabled: Boolean) = edit(KEY_COLLAPSE_PINNED, enabled)
    suspend fun setDataSaver(enabled: Boolean) = edit(KEY_DATA_SAVER, enabled)
    suspend fun setAutoLoadOriginal(enabled: Boolean) = edit(KEY_AUTO_LOAD_ORIGINAL, enabled)
    suspend fun setImageWatermarkEnabled(enabled: Boolean) = edit(KEY_IMAGE_WATERMARK, enabled)

    private suspend fun <T> edit(key: Preferences.Key<T>, value: T) {
        context.settingsDataStore.edit { it[key] = value }
    }

    private fun Preferences.toSettings(): AppSettings = AppSettings(
        themeMode = enumOr(this[KEY_THEME], ThemeMode.System),
        gifPolicy = enumOr(this[KEY_GIF], GifPolicy.WifiOnly),
        imageQuality = enumOr(this[KEY_IMAGE_QUALITY], ImageQuality.Smart),
        interactionsEnabled = this[KEY_INTERACTIONS] ?: true,
        writesEnabled = this[KEY_WRITES] ?: false,
        autoSignEnabled = this[KEY_AUTO_SIGN] ?: false,
        animationLevel = (this[KEY_ANIMATION] ?: 2).coerceIn(0, 2),
        hapticsEnabled = this[KEY_HAPTICS] ?: true,
        collapsePinnedThreads = this[KEY_COLLAPSE_PINNED] ?: true,
        dataSaver = this[KEY_DATA_SAVER] ?: false,
        autoLoadOriginal = this[KEY_AUTO_LOAD_ORIGINAL] ?: false,
        imageWatermarkEnabled = this[KEY_IMAGE_WATERMARK] ?: false,
    )

    private inline fun <reified T : Enum<T>> enumOr(value: String?, fallback: T): T =
        value?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: fallback

    private companion object {
        val KEY_THEME = stringPreferencesKey("theme")
        val KEY_GIF = stringPreferencesKey("gif_policy")
        val KEY_IMAGE_QUALITY = stringPreferencesKey("image_quality")
        val KEY_INTERACTIONS = booleanPreferencesKey("interactions_enabled")
        val KEY_WRITES = booleanPreferencesKey("writes_enabled")
        val KEY_AUTO_SIGN = booleanPreferencesKey("auto_sign_enabled")
        val KEY_ANIMATION = androidx.datastore.preferences.core.intPreferencesKey("animation_level")
        val KEY_HAPTICS = booleanPreferencesKey("haptics_enabled")
        val KEY_COLLAPSE_PINNED = booleanPreferencesKey("collapse_pinned_threads")
        val KEY_DATA_SAVER = booleanPreferencesKey("data_saver")
        val KEY_AUTO_LOAD_ORIGINAL = booleanPreferencesKey("auto_load_original")
        val KEY_IMAGE_WATERMARK = booleanPreferencesKey("image_watermark_enabled")
    }
}
