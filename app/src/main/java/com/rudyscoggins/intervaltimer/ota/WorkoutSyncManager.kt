package com.rudyscoggins.intervaltimer.ota

import com.rudyscoggins.intervaltimer.data.SyncResult
import com.rudyscoggins.intervaltimer.data.TimerRepository
import com.rudyscoggins.intervaltimer.model.IntervalTimer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

@Serializable
data class RemotePresetsPayload(
    val schemaVersion: Int = 1,
    val workouts: List<IntervalTimer> = emptyList()
)

class WorkoutSyncManager(private val repository: TimerRepository) {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun sync(includeDismissed: Boolean = false): Result<SyncResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val connection = (URL(PRESETS_URL).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    useCaches = false
                    setRequestProperty("Cache-Control", "no-cache")
                    setRequestProperty("Accept", "application/json")
                }
                try {
                    val code = connection.responseCode
                    if (code !in 200..299) {
                        error("HTTP $code fetching workouts")
                    }
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    val payload = json.decodeFromString<RemotePresetsPayload>(body)
                    repository.mergeRemotePresets(
                        remoteWorkouts = payload.workouts,
                        includeDismissed = includeDismissed
                    )
                } finally {
                    connection.disconnect()
                }
            }
        }

    companion object {
        const val PRESETS_URL =
            "https://raw.githubusercontent.com/rudyscoggins/intervaltimer/master/workouts/presets.json"
    }
}
