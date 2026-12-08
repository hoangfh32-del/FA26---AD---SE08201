package com.example.aistudymentor.data.local

import android.content.Context
import com.example.aistudymentor.BuildConfig
import java.time.LocalDate

class PrefsManager(context: Context) {
    private val prefs = context.getSharedPreferences("ai_study_mentor_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_LOGGED_IN_USER_ID = "logged_in_user_id"
        private const val KEY_DAILY_LIMIT = "daily_limit"
        private const val KEY_GEMINI_MODEL = "gemini_model"
        private const val KEY_CUSTOM_API_KEY = "custom_api_key"
        private const val KEY_TOTAL_API_CALLS = "total_api_calls"
        private const val KEY_TOTAL_CACHE_HITS = "total_cache_hits"
        private const val KEY_CHILD_SAFE_DEFAULT = "child_safe_default"
        private const val KEY_MINIMIZE_DATA = "minimize_data_collection"
    }

    var loggedInUserId: Long
        get() = prefs.getLong(KEY_LOGGED_IN_USER_ID, -1L)
        set(value) = prefs.edit().putLong(KEY_LOGGED_IN_USER_ID, value).apply()

    var dailyLimit: Int
        get() = prefs.getInt(KEY_DAILY_LIMIT, 20)
        set(value) = prefs.edit().putInt(KEY_DAILY_LIMIT, value.coerceIn(1, 500)).apply()

    var geminiModel: String
        get() = prefs.getString(KEY_GEMINI_MODEL, "gemini-3.5-flash-lite") ?: "gemini-3.5-flash-lite"
        set(value) = prefs.edit().putString(KEY_GEMINI_MODEL, value.trim()).apply()

    var apiKey: String
        get() {
            val saved = prefs.getString(KEY_CUSTOM_API_KEY, "") ?: ""
            return saved.ifBlank { BuildConfig.GEMINI_API_KEY }
        }
        set(value) = prefs.edit().putString(KEY_CUSTOM_API_KEY, value.trim()).apply()

    var totalApiCalls: Int
        get() = prefs.getInt(KEY_TOTAL_API_CALLS, 0)
        set(value) = prefs.edit().putInt(KEY_TOTAL_API_CALLS, value).apply()

    var totalCacheHits: Int
        get() = prefs.getInt(KEY_TOTAL_CACHE_HITS, 0)
        set(value) = prefs.edit().putInt(KEY_TOTAL_CACHE_HITS, value).apply()

    var minimizeDataCollection: Boolean
        get() = prefs.getBoolean(KEY_MINIMIZE_DATA, false)
        set(value) = prefs.edit().putBoolean(KEY_MINIMIZE_DATA, value).apply()

    fun getTodayUsageCount(userId: Long): Int {
        val today = LocalDate.now().toString()
        return prefs.getInt("usage_${userId}_$today", 0)
    }

    fun incrementTodayUsageCount(userId: Long): Int {
        val today = LocalDate.now().toString()
        val key = "usage_${userId}_$today"
        val next = prefs.getInt(key, 0) + 1
        prefs.edit().putInt(key, next).apply()
        return next
    }

    fun clearSession() {
        prefs.edit().remove(KEY_LOGGED_IN_USER_ID).apply()
    }
}