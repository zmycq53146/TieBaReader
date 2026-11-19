package com.tiebareader.app.core.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SearchHistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("search_history", Context.MODE_PRIVATE)
    private val _history = MutableStateFlow(read())
    val history: StateFlow<List<String>> = _history.asStateFlow()

    fun add(keyword: String) {
        val clean = keyword.trim()
        if (clean.isEmpty()) return
        val updated = (listOf(clean) + _history.value.filterNot { it == clean }).take(12)
        prefs.edit().putString(KEY, updated.joinToString("\n")).apply()
        _history.value = updated
    }

    fun remove(keyword: String) {
        val updated = _history.value.filterNot { it == keyword }
        prefs.edit().putString(KEY, updated.joinToString("\n")).apply()
        _history.value = updated
    }

    fun clear() {
        prefs.edit().remove(KEY).apply()
        _history.value = emptyList()
    }

    private fun read(): List<String> = prefs.getString(KEY, null)
        ?.split('\n')
        ?.filter(String::isNotBlank)
        .orEmpty()

    private companion object {
        const val KEY = "keywords"
    }
}
