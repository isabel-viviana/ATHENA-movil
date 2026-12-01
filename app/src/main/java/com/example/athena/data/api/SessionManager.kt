package com.example.athena.data.api

import android.content.Context
import android.content.SharedPreferences
import com.example.athena.data.models.UserDto
import com.google.gson.Gson

class SessionManager(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    companion object {
        private const val PREF_NAME = "athena_session_prefs"
        private const val KEY_TOKEN = "auth_token"
        private const val KEY_USER = "auth_user"
        private const val KEY_BASE_URL = "custom_base_url"
        private const val KEY_QB_BASE_URL = "custom_qb_base_url"

        @Volatile
        private var INSTANCE: SessionManager? = null

        fun getInstance(context: Context): SessionManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: SessionManager(context).also { INSTANCE = it }
            }
        }
    }

    fun saveToken(token: String) {
        prefs.edit().putString(KEY_TOKEN, token).apply()
    }

    fun getToken(): String? {
        val raw = prefs.getString(KEY_TOKEN, null)
        if (raw == "demo_token_athena") {
            clearSession()
            return null
        }
        return raw
    }

    fun saveUser(user: UserDto) {
        val json = gson.toJson(user)
        prefs.edit().putString(KEY_USER, json).apply()
    }

    fun getUser(): UserDto? {
        val json = prefs.getString(KEY_USER, null) ?: return null
        return try {
            gson.fromJson(json, UserDto::class.java)
        } catch (e: Exception) {
            null
        }
    }

    fun saveBaseUrl(url: String) {
        prefs.edit().putString(KEY_BASE_URL, url).apply()
    }

    fun getBaseUrl(): String? {
        return prefs.getString(KEY_BASE_URL, null)
    }

    fun saveQuestionBankBaseUrl(url: String) {
        prefs.edit().putString(KEY_QB_BASE_URL, url).apply()
    }

    fun getQuestionBankBaseUrl(): String? {
        return prefs.getString(KEY_QB_BASE_URL, null)
    }

    fun isLoggedIn(): Boolean {
        return !getToken().isNullOrBlank()
    }

    fun clearSession() {
        prefs.edit().remove(KEY_TOKEN).remove(KEY_USER).apply()
    }
}
