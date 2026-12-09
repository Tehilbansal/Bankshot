package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.game.model.Difficulty
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.bankshotSettingsStore: DataStore<Preferences> by preferencesDataStore(name = "bankshot_settings")

data class BankshotSettings(
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val selectedDifficulty: Difficulty = Difficulty.STANDARD,
    val hasSeenTutorial: Boolean = false
)

class SettingsRepository(context: Context) {

    private val dataStore = context.applicationContext.bankshotSettingsStore

    val settingsFlow: Flow<BankshotSettings> = dataStore.data.map { prefs ->
        BankshotSettings(
            soundEnabled = prefs[KEY_SOUND] ?: true,
            hapticsEnabled = prefs[KEY_HAPTICS] ?: true,
            selectedDifficulty = Difficulty.fromNameSafe(prefs[KEY_DIFFICULTY]),
            hasSeenTutorial = prefs[KEY_TUTORIAL_SEEN] ?: false
        )
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_SOUND] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_HAPTICS] = enabled }
    }

    suspend fun setSelectedDifficulty(difficulty: Difficulty) {
        dataStore.edit { it[KEY_DIFFICULTY] = difficulty.name }
    }

    suspend fun markTutorialSeen() {
        dataStore.edit { it[KEY_TUTORIAL_SEEN] = true }
    }

    private companion object {
        val KEY_SOUND = booleanPreferencesKey("sound_enabled")
        val KEY_HAPTICS = booleanPreferencesKey("haptics_enabled")
        val KEY_DIFFICULTY = stringPreferencesKey("selected_difficulty")
        val KEY_TUTORIAL_SEEN = booleanPreferencesKey("has_seen_tutorial")
    }
}
