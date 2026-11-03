package com.tiebareader.app.core.data

import android.content.Context

class SearchHistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("search_history", Context.MODE_PRIVATE)

    fun history(): List<String> = prefs.getString(KEY, null)
        ?.split('\n')
        ?.filter(String::isNotBlank)
        .orEmpty()

    fun add(keyword: String) {
        val clean = keyword.trim()
        if (clean.isEmpty()) return
        val updated = (listOf(clean) + history().filterNot { it == clean }).take(12)
        prefs.edit().putString(KEY, updated.joinToString("\n")).apply()
    }

    fun remove(keyword: String) {
        val updated = history().filterNot { it == keyword }
        prefs.edit().putString(KEY, updated.joinToString("\n")).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY).apply()
    }

    private companion object {
        const val KEY = "keywords"
    }
}
