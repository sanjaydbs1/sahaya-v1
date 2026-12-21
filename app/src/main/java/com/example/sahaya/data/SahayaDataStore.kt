package com.example.sahaya.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "sahaya_prefs")

data class QuickContact(
    val name: String,
    val number: String,
    val photoPath: String? = null
)

data class SahayaPrefs(
    val quickContacts: List<QuickContact> = emptyList(),
    val selectedApps: List<Pair<String, String>> = emptyList(),
    val directCallEnabled: Boolean = true
)

object SahayaDataStore {
    private val KEY_CONTACTS = stringPreferencesKey("quick_contacts_json")
    private val KEY_APPS = stringPreferencesKey("selected_apps_json")
    private val KEY_DIRECT_CALL = booleanPreferencesKey("direct_call_enabled")

    fun load(context: Context): Flow<SahayaPrefs> = context.dataStore.data.map { prefs ->
        val contactsJson = prefs[KEY_CONTACTS] ?: "[]"
        val contacts = mutableListOf<QuickContact>()
        try {
            val arr = JSONArray(contactsJson)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                contacts.add(
                    QuickContact(
                        name = obj.optString("name", ""),
                        number = obj.optString("number", ""),
                        photoPath = obj.optString("photoPath").ifBlank { null }
                    )
                )
            }
        } catch (_: Exception) {}

        val appsJson = prefs[KEY_APPS] ?: "[]"
        val apps = mutableListOf<Pair<String, String>>()
        try {
            val arr = JSONArray(appsJson)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                apps.add(obj.optString("package", "") to obj.optString("label", ""))
            }
        } catch (_: Exception) {}

        SahayaPrefs(
            quickContacts = contacts,
            selectedApps = apps,
            directCallEnabled = prefs[KEY_DIRECT_CALL] ?: true
        )
    }

    suspend fun save(
        context: Context,
        quickContacts: List<QuickContact>,
        selectedApps: List<Pair<String, String>>,
        directCallEnabled: Boolean
    ) {
        val contactsArr = JSONArray().apply {
            quickContacts.take(3).forEach { c ->
                put(JSONObject().apply {
                    put("name", c.name)
                    put("number", c.number)
                    put("photoPath", c.photoPath ?: "")
                })
            }
        }

        val appsArr = JSONArray().apply {
            selectedApps.take(3).forEach { (pkg, label) ->
                put(JSONObject().apply {
                    put("package", pkg)
                    put("label", label)
                })
            }
        }

        context.dataStore.edit { prefs ->
            prefs[KEY_CONTACTS] = contactsArr.toString()
            prefs[KEY_APPS] = appsArr.toString()
            prefs[KEY_DIRECT_CALL] = directCallEnabled
        }
    }
}
