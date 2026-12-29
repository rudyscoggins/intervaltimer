package com.rudyscoggins.intervaltimer.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rudyscoggins.intervaltimer.model.IntervalTimer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "interval_timer_prefs")

data class SyncResult(
    val addedCount: Int,
    val updatedCount: Int,
    val totalRemote: Int
)

class TimerRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val TIMERS_JSON = stringPreferencesKey("timers_json")
        val SYNCED_PRESET_VERSIONS = stringPreferencesKey("synced_preset_versions_json")
        val DISMISSED_PRESET_IDS = stringSetPreferencesKey("dismissed_preset_ids")
        val BRO_MODE = booleanPreferencesKey("bro_mode")
    }

    val timersFlow: Flow<List<IntervalTimer>> = context.dataStore.data.map { prefs ->
        decodeTimers(prefs[Keys.TIMERS_JSON])
    }

    val broModeFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.BRO_MODE] ?: false
    }

    suspend fun ensureDefaultsSeeded() {
        context.dataStore.edit { prefs ->
            val currentTimers = decodeTimers(prefs[Keys.TIMERS_JSON]).toMutableList()
            val syncedVersions = decodeSyncedVersions(prefs[Keys.SYNCED_PRESET_VERSIONS]).toMutableMap()
            val dismissed = prefs[Keys.DISMISSED_PRESET_IDS] ?: emptySet()

            var changed = false
            for (preset in DefaultPresets.ALL) {
                val alreadySynced = syncedVersions.containsKey(preset.id)
                val alreadyExists = currentTimers.any { it.id == preset.id }
                if (!alreadySynced && !alreadyExists && preset.id !in dismissed) {
                    currentTimers.add(preset)
                    syncedVersions[preset.id] = preset.presetVersion ?: 1
                    changed = true
                }
            }

            if (changed) {
                prefs[Keys.TIMERS_JSON] = json.encodeToString(currentTimers)
                prefs[Keys.SYNCED_PRESET_VERSIONS] = json.encodeToString(syncedVersions)
            }
        }
    }

    suspend fun addTimer(timer: IntervalTimer) {
        context.dataStore.edit { prefs ->
            val list = decodeTimers(prefs[Keys.TIMERS_JSON]).toMutableList()
            list.add(timer)
            prefs[Keys.TIMERS_JSON] = json.encodeToString(list)
        }
    }

    suspend fun updateTimer(timer: IntervalTimer) {
        context.dataStore.edit { prefs ->
            val list = decodeTimers(prefs[Keys.TIMERS_JSON]).map { existing ->
                if (existing.id == timer.id) timer else existing
            }
            prefs[Keys.TIMERS_JSON] = json.encodeToString(list)
        }
    }

    suspend fun deleteTimer(timerId: String) {
        context.dataStore.edit { prefs ->
            val list = decodeTimers(prefs[Keys.TIMERS_JSON])
            val target = list.find { it.id == timerId }
            val filtered = list.filterNot { it.id == timerId }
            prefs[Keys.TIMERS_JSON] = json.encodeToString(filtered)

            if (target?.presetVersion != null) {
                val dismissed = (prefs[Keys.DISMISSED_PRESET_IDS] ?: emptySet()).toMutableSet()
                dismissed.add(timerId)
                prefs[Keys.DISMISSED_PRESET_IDS] = dismissed
            }
        }
    }

    suspend fun setBroMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BRO_MODE] = enabled
        }
    }

    suspend fun mergeRemotePresets(
        remoteWorkouts: List<IntervalTimer>,
        includeDismissed: Boolean = false
    ): SyncResult {
        var added = 0
        var updated = 0

        context.dataStore.edit { prefs ->
            val currentTimers = decodeTimers(prefs[Keys.TIMERS_JSON]).toMutableList()
            val syncedVersions = decodeSyncedVersions(prefs[Keys.SYNCED_PRESET_VERSIONS]).toMutableMap()
            val dismissed = (prefs[Keys.DISMISSED_PRESET_IDS] ?: emptySet()).toMutableSet()

            for (remote in remoteWorkouts) {
                val remoteVersion = remote.presetVersion ?: 1
                val existingIndex = currentTimers.indexOfFirst { it.id == remote.id }
                val previousVersion = syncedVersions[remote.id] ?: 0

                if (existingIndex >= 0) {
                    if (remoteVersion > previousVersion) {
                        currentTimers[existingIndex] = remote.copy(presetVersion = remoteVersion)
                        syncedVersions[remote.id] = remoteVersion
                        updated++
                    }
                } else {
                    val isDismissed = remote.id in dismissed
                    if (!isDismissed || includeDismissed) {
                        currentTimers.add(remote.copy(presetVersion = remoteVersion))
                        syncedVersions[remote.id] = remoteVersion
                        dismissed.remove(remote.id)
                        added++
                    }
                }
            }

            prefs[Keys.TIMERS_JSON] = json.encodeToString(currentTimers)
            prefs[Keys.SYNCED_PRESET_VERSIONS] = json.encodeToString(syncedVersions)
            prefs[Keys.DISMISSED_PRESET_IDS] = dismissed
        }

        return SyncResult(
            addedCount = added,
            updatedCount = updated,
            totalRemote = remoteWorkouts.size
        )
    }

    private fun decodeTimers(raw: String?): List<IntervalTimer> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<IntervalTimer>>(raw)
        }.getOrDefault(emptyList())
    }

    private fun decodeSyncedVersions(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            json.decodeFromString<Map<String, Int>>(raw)
        }.getOrDefault(emptyMap())
    }
}
