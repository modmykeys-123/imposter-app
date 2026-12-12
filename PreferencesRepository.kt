package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.config.ServerConfig
import com.example.model.LocalPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "imposter_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val NICKNAME = stringPreferencesKey("nickname")
        val SERVER_URL = stringPreferencesKey("server_url")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val LAST_ROOM_CODE = stringPreferencesKey("last_room_code")
        val LAST_PLAYER_ID = stringPreferencesKey("last_player_id")
        val LAST_PLAYER_TOKEN = stringPreferencesKey("last_player_token")
    }

    val preferencesFlow: Flow<LocalPreferences> = context.dataStore.data.map { prefs ->
        LocalPreferences(
            nickname = prefs[Keys.NICKNAME] ?: "",
            serverUrl = prefs[Keys.SERVER_URL] ?: ServerConfig.DEFAULT_SERVER_URL,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            lastRoomCode = prefs[Keys.LAST_ROOM_CODE],
            lastPlayerId = prefs[Keys.LAST_PLAYER_ID],
            lastPlayerToken = prefs[Keys.LAST_PLAYER_TOKEN]
        )
    }

    suspend fun getSnapshot(): LocalPreferences = preferencesFlow.first()

    suspend fun setNickname(nickname: String) {
        context.dataStore.edit { it[Keys.NICKNAME] = nickname }
    }

    suspend fun setServerUrl(url: String) {
        context.dataStore.edit { it[Keys.SERVER_URL] = url.trim().removeSuffix("/") }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun saveRoomSession(roomCode: String, playerId: String, playerToken: String) {
        context.dataStore.edit {
            it[Keys.LAST_ROOM_CODE] = roomCode
            it[Keys.LAST_PLAYER_ID] = playerId
            it[Keys.LAST_PLAYER_TOKEN] = playerToken
        }
    }

    suspend fun clearRoomSession() {
        context.dataStore.edit {
            it.remove(Keys.LAST_ROOM_CODE)
            it.remove(Keys.LAST_PLAYER_ID)
            it.remove(Keys.LAST_PLAYER_TOKEN)
        }
    }
}
