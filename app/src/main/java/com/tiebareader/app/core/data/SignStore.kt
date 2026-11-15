package com.tiebareader.app.core.data

import android.content.Context
import com.tiebareader.app.core.model.SignPace
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class SignStore(context: Context) {
    private val prefs = context.getSharedPreferences("sign_state", Context.MODE_PRIVATE)
    private val _signedUpdates = MutableStateFlow(0)
    val signedUpdates: StateFlow<Int> = _signedUpdates.asStateFlow()

    fun signedToday(uid: String?): Set<Long> {
        val accountUid = uid?.takeIf { it.isNotBlank() } ?: return emptySet()
        migrateLegacySignedIfNeeded(accountUid)
        val today = todayKey()
        return prefs.getString(signedKey(accountUid), null)
            ?.split(',')
            ?.mapNotNull { entry ->
                val parts = entry.split('|')
                if (parts.size == 2 && parts[1] == today) parts[0].toLongOrNull() else null
            }
            ?.toSet()
            .orEmpty()
    }

    fun markSigned(uid: String?, forumId: Long) {
        val accountUid = uid?.takeIf { it.isNotBlank() } ?: return
        migrateLegacySignedIfNeeded(accountUid)
        val today = todayKey()
        val key = signedKey(accountUid)
        val retained = prefs.getString(key, null)
            ?.split(',')
            ?.filter { it.isNotBlank() && it.substringAfter('|', "") == today }
            .orEmpty()
        val updated = (retained + "$forumId|$today").distinct().joinToString(",")
        prefs.edit().putString(key, updated).apply()
        _signedUpdates.update { it + 1 }
    }

    fun hasSelection(uid: String?): Boolean {
        val accountUid = uid?.takeIf { it.isNotBlank() } ?: return false
        migrateLegacySelectedIfNeeded(accountUid)
        return prefs.contains(selectedKey(accountUid))
    }

    fun selectedIds(uid: String?): Set<Long> {
        val accountUid = uid?.takeIf { it.isNotBlank() } ?: return emptySet()
        migrateLegacySelectedIfNeeded(accountUid)
        return prefs.getString(selectedKey(accountUid), null)
            ?.split(',')
            ?.mapNotNull(String::toLongOrNull)
            ?.toSet()
            .orEmpty()
    }

    fun saveSelectedIds(uid: String?, ids: Set<Long>) {
        val accountUid = uid?.takeIf { it.isNotBlank() } ?: return
        prefs.edit()
            .putString(selectedKey(accountUid), ids.joinToString(","))
            .remove(KEY_SELECTED)
            .apply()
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

    private fun migrateLegacySignedIfNeeded(uid: String) {
        val scopedKey = signedKey(uid)
        if (prefs.contains(scopedKey) || !prefs.contains(KEY_SIGNED)) return
        val legacy = prefs.getString(KEY_SIGNED, null)
        prefs.edit()
            .apply {
                if (legacy != null) putString(scopedKey, legacy)
                remove(KEY_SIGNED)
            }
            .apply()
    }

    private fun migrateLegacySelectedIfNeeded(uid: String) {
        val scopedKey = selectedKey(uid)
        if (prefs.contains(scopedKey) || !prefs.contains(KEY_SELECTED)) return
        val legacy = prefs.getString(KEY_SELECTED, null)
        prefs.edit()
            .apply {
                if (legacy != null) putString(scopedKey, legacy)
                remove(KEY_SELECTED)
            }
            .apply()
    }

    private fun signedKey(uid: String): String = "${KEY_SIGNED}_$uid"

    private fun selectedKey(uid: String): String = "${KEY_SELECTED}_$uid"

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
