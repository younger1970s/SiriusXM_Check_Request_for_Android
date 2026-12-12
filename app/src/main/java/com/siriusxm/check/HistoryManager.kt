package com.siriusxm.check

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class HistoryItem(
    val id: String,
    val planName: String,
    val endDate: String,
    val timestamp: Long = System.currentTimeMillis()
)

object HistoryManager {
    private const val PREFS_NAME = "sxm_history"
    private const val KEY_HISTORY = "history_list"
    private val gson = Gson()

    fun getHistory(context: Context): List<HistoryItem> {
        val json = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_HISTORY, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<HistoryItem>>() {}.type
            gson.fromJson(json, type) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun addHistory(context: Context, id: String, planName: String, endDate: String) {
        val cleanId = id.trim().uppercase()
        if (cleanId.isEmpty()) return
        val current = getHistory(context).toMutableList()
        
        // Remove duplicate if exists
        current.removeAll { it.id.uppercase() == cleanId }
        
        // Add to top
        current.add(0, HistoryItem(cleanId, planName, if (endDate.isBlank()) "Unknown" else endDate))
        
        // Cap at 15
        val capped = current.take(15)
        
        val json = gson.toJson(capped)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString(KEY_HISTORY, json).apply()
    }

    fun clearHistory(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().remove(KEY_HISTORY).apply()
    }
}
