package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _syncEnabled = MutableStateFlow(prefs.getBoolean(KEY_SYNC_ENABLED, true))
    val syncEnabled: StateFlow<Boolean> = _syncEnabled.asStateFlow()

    private val _lastSyncMillis = MutableStateFlow(prefs.getLong(KEY_LAST_SYNC_MILLIS, 0L))
    val lastSyncMillis: StateFlow<Long> = _lastSyncMillis.asStateFlow()

    private val _widgetBgOpacity = MutableStateFlow(
        prefs.getInt(KEY_WIDGET_BG_OPACITY, DEFAULT_WIDGET_BG_OPACITY).coerceIn(0, 100)
    )
    val widgetBgOpacity: StateFlow<Int> = _widgetBgOpacity.asStateFlow()

    // Keep strong reference because SharedPreferences holds listeners weakly
    private val changeListener = SharedPreferences.OnSharedPreferenceChangeListener { shared, key ->
        when (key) {
            KEY_SYNC_ENABLED -> _syncEnabled.value = shared.getBoolean(KEY_SYNC_ENABLED, true)
            KEY_LAST_SYNC_MILLIS -> _lastSyncMillis.value = shared.getLong(KEY_LAST_SYNC_MILLIS, 0L)
            KEY_WIDGET_BG_OPACITY -> {
                _widgetBgOpacity.value = shared.getInt(KEY_WIDGET_BG_OPACITY, DEFAULT_WIDGET_BG_OPACITY).coerceIn(0, 100)
            }
        }
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(changeListener)
    }

    fun setSyncEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SYNC_ENABLED, enabled).apply()
        _syncEnabled.value = enabled
    }

    fun setLastSyncMillis(millis: Long) {
        prefs.edit().putLong(KEY_LAST_SYNC_MILLIS, millis).apply()
        _lastSyncMillis.value = millis
    }

    fun getWidgetBgOpacity(): Int =
        prefs.getInt(KEY_WIDGET_BG_OPACITY, DEFAULT_WIDGET_BG_OPACITY).coerceIn(0, 100)

    fun setWidgetBgOpacity(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        prefs.edit().putInt(KEY_WIDGET_BG_OPACITY, clamped).apply()
        _widgetBgOpacity.value = clamped
    }

    fun getLastOpenedTabName(): String? = prefs.getString(KEY_LAST_TAB, null)

    fun setLastOpenedTabName(tabName: String) {
        prefs.edit().putString(KEY_LAST_TAB, tabName).apply()
    }

    fun getLastAuthUid(): String? = prefs.getString(KEY_LAST_AUTH_UID, null)

    fun setLastAuthUid(uid: String?) {
        if (uid.isNullOrBlank()) {
            prefs.edit().remove(KEY_LAST_AUTH_UID).apply()
        } else {
            prefs.edit().putString(KEY_LAST_AUTH_UID, uid).apply()
        }
    }

    companion object {
        const val DEFAULT_WIDGET_BG_OPACITY = 85
        private const val PREFS_NAME = "import_pro_prefs"
        private const val KEY_SYNC_ENABLED = "sync_enabled"
        private const val KEY_LAST_SYNC_MILLIS = "last_sync_millis"
        private const val KEY_WIDGET_BG_OPACITY = "widget_bg_opacity"
        private const val KEY_LAST_TAB = "last_opened_tab"
        private const val KEY_LAST_AUTH_UID = "last_auth_uid"
    }
}
