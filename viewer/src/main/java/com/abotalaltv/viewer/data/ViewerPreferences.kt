package com.abotalaltv.viewer.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.viewerDataStore by preferencesDataStore(name = "abotalal_viewer_prefs")

data class StoredViewerSession(
    val serverUrl: String = "",
    val sessionToken: String = "",
    val phoneNumber: String = "",
    val displayName: String = ""
)

class ViewerPreferences(private val context: Context) {

    companion object {
        private val KEY_SERVER_URL = stringPreferencesKey("saved_server_url")
        private val KEY_SESSION_TOKEN = stringPreferencesKey("saved_session_token")
        private val KEY_PHONE = stringPreferencesKey("saved_phone")
        private val KEY_NAME = stringPreferencesKey("saved_display_name")
    }

    suspend fun getSnapshot(): StoredViewerSession {
        return context.viewerDataStore.data.map { p ->
            StoredViewerSession(
                serverUrl = p[KEY_SERVER_URL].orEmpty(),
                sessionToken = p[KEY_SESSION_TOKEN].orEmpty(),
                phoneNumber = p[KEY_PHONE].orEmpty(),
                displayName = p[KEY_NAME].orEmpty()
            )
        }.first()
    }

    suspend fun saveServerUrl(url: String) {
        context.viewerDataStore.edit { it[KEY_SERVER_URL] = url }
    }

    suspend fun saveSession(token: String, phone: String = "", displayName: String = "") {
        context.viewerDataStore.edit {
            it[KEY_SESSION_TOKEN] = token
            if (phone.isNotBlank()) it[KEY_PHONE] = phone
            if (displayName.isNotBlank()) it[KEY_NAME] = displayName
        }
    }

    suspend fun clearAuthSessionKeepServer() {
        context.viewerDataStore.edit {
            it.remove(KEY_SESSION_TOKEN)
            it.remove(KEY_PHONE)
            it.remove(KEY_NAME)
        }
    }
}
