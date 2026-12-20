package com.example.sahaya.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.sahaya.ui.confirm.PromptLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sahayaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sahaya_preferences"
)

data class SahayaSettings(
    val promptLanguage: PromptLanguage = PromptLanguage.EN,
    val useDirectCall: Boolean = false,
    val enabledWidgetPackages: List<String> = emptyList()
)

class SahayaPreferences(private val context: Context) {

    private val appContext = context.applicationContext

    val settingsFlow: Flow<SahayaSettings> = appContext.sahayaDataStore.data.map { prefs ->
        val languageCode = prefs[KEY_PROMPT_LANGUAGE] ?: PromptLanguage.EN.code
        val rawPackages = prefs[KEY_ENABLED_WIDGET_PACKAGES].orEmpty()
        val packages = rawPackages
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(6)
        SahayaSettings(
            promptLanguage = PromptLanguage.fromCode(languageCode),
            useDirectCall = prefs[KEY_USE_DIRECT_CALL] ?: false,
            enabledWidgetPackages = packages
        )
    }

    suspend fun setPromptLanguage(language: PromptLanguage) {
        appContext.sahayaDataStore.edit { prefs ->
            prefs[KEY_PROMPT_LANGUAGE] = language.code
        }
    }

    suspend fun setUseDirectCall(enabled: Boolean) {
        appContext.sahayaDataStore.edit { prefs ->
            prefs[KEY_USE_DIRECT_CALL] = enabled
        }
    }

    suspend fun toggleWidgetPackage(packageName: String, enabled: Boolean) {
        appContext.sahayaDataStore.edit { prefs ->
            val current = prefs[KEY_ENABLED_WIDGET_PACKAGES]
                .orEmpty()
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toMutableList()

            if (enabled) {
                if (packageName !in current && current.size < 6) {
                    current.add(packageName)
                }
            } else {
                current.remove(packageName)
            }
            prefs[KEY_ENABLED_WIDGET_PACKAGES] = current.joinToString(",")
        }
    }

    companion object {
        private val KEY_PROMPT_LANGUAGE = stringPreferencesKey("prompt_language")
        private val KEY_USE_DIRECT_CALL = booleanPreferencesKey("use_direct_call")
        private val KEY_ENABLED_WIDGET_PACKAGES = stringPreferencesKey("enabled_widget_packages")
    }
}
