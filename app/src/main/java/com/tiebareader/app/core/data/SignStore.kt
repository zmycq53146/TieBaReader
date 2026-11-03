package com.tiebareader.app.core.data

import android.content.Context
import com.tiebareader.app.core.model.SignPace
import java.time.LocalDate

class SignStore(context: Context) {
    private val prefs = context.getSharedPreferences("sign_state", Context.MODE_PRIVATE)

    fun signedToday(): Set<Long> {
        val today = todayKey()
        return prefs.getString(KEY_SIGNED, null)
            ?.split(',')
            ?.mapNotNull { entry ->
                val parts = entry.split('|')
                if (parts.size == 2 && parts[1] == today) parts[0].toLongOrNull() else null
            }
            ?.toSet()
            .orEmpty()
    }

    fun markSigned(forumId: Long) {
        val today = todayKey()
        val retained = prefs.getString(KEY_SIGNED, null)
            ?.split(',')
            ?.filter { it.isNotBlank() && it.substringAfter('|', "") == today }
            .orEmpty()
        val updated = (retained + "$forumId|$today").distinct().joinToString(",")
        prefs.edit().putString(KEY_SIGNED, updated).apply()
    }

    fun hasSelection(): Boolean = prefs.contains(KEY_SELECTED)

    fun selectedIds(): Set<Long> = prefs.getString(KEY_SELECTED, null)
        ?.split(',')
        ?.mapNotNull(String::toLongOrNull)
        ?.toSet()
        .orEmpty()

    fun saveSelectedIds(ids: Set<Long>) {
        prefs.edit().putString(KEY_SELECTED, ids.joinToString(",")).apply()
    }

    fun randomOrder(): Boolean = prefs.getBoolean(KEY_RANDOM_ORDER, true)

    fun setRandomOrder(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_RANDOM_ORDER, enabled).apply()
    }

    fun skipSigned(): Boolean = prefs.getBoolean(KEY_SKIP_SIGNED, true)

    fun setSkipSigned(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SKIP_SIGNED, enabled).apply()
    }

    fun pace(): SignPace = prefs.getString(KEY_PACE, null)
        ?.let { name -> runCatching { SignPace.valueOf(name) }.getOrNull() }
        ?: SignPace.Fast

    fun setPace(pace: SignPace) {
        prefs.edit().putString(KEY_PACE, pace.name).apply()
    }

    fun restEnabled(): Boolean = prefs.getBoolean(KEY_REST_ENABLED, false)

    fun setRestEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REST_ENABLED, enabled).apply()
    }

    private fun todayKey(): String = LocalDate.now().toString()

    private companion object {
        const val KEY_SIGNED = "signed"
        const val KEY_SELECTED = "selected"
        const val KEY_RANDOM_ORDER = "random_order"
        const val KEY_SKIP_SIGNED = "skip_signed"
        const val KEY_PACE = "pace"
        const val KEY_REST_ENABLED = "rest_enabled"
    }
}
