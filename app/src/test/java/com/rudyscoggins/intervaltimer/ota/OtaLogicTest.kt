package com.rudyscoggins.intervaltimer.ota

import com.rudyscoggins.intervaltimer.model.calculateTotalTime
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OtaLogicTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun comparesSemanticVersionsAccurately() {
        assertTrue(AppUpdateManager.isNewerVersion("v1.0.1", "1.0.0"))
        assertTrue(AppUpdateManager.isNewerVersion("v1.1.0", "1.0.9"))
        assertTrue(AppUpdateManager.isNewerVersion("v2.0.0", "1.9.9"))
        assertTrue(AppUpdateManager.isNewerVersion("1.2.0", "1.1.5-dev"))
        assertFalse(AppUpdateManager.isNewerVersion("v1.0.0", "1.0.0"))
        assertFalse(AppUpdateManager.isNewerVersion("v0.9.9", "1.0.0"))
        assertFalse(AppUpdateManager.isNewerVersion("v1.0", "1.0.0"))
    }

    @Test
    fun repositoryPresetsJsonIsValidAndMatchesShoulderPt() {
        val candidates = listOf(
            File("../workouts/presets.json"),
            File("workouts/presets.json")
        )
        val presetsFile = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate workouts/presets.json from ${File(".").absolutePath}")

        val payload = json.decodeFromString<RemotePresetsPayload>(presetsFile.readText())
        assertEquals(1, payload.schemaVersion)
        assertTrue(payload.workouts.isNotEmpty())

        val shoulderPt = payload.workouts.firstOrNull { it.id == "nov-2026-shoulder-pt" }
            ?: error("Missing nov-2026-shoulder-pt in workouts/presets.json")

        assertEquals(1, shoulderPt.presetVersion)
        assertEquals(45, shoulderPt.steps?.size)
        assertEquals(410, calculateTotalTime(shoulderPt))
    }

    @Test
    fun parsesGitHubReleaseJsonCorrectly() {
        val sample = """
            {
              "tag_name": "v1.2.0",
              "name": "Interval Timer v1.2.0",
              "body": "Added new PT preset and Live Update polish.",
              "assets": [
                {
                  "name": "IntervalTimer-v1.2.0.apk",
                  "browser_download_url": "https://example.com/IntervalTimer-v1.2.0.apk",
                  "size": 12345678
                }
              ]
            }
        """.trimIndent()

        val release = json.decodeFromString<GitHubRelease>(sample)
        assertEquals("v1.2.0", release.tagName)
        assertEquals(1, release.assets.size)
        assertEquals("IntervalTimer-v1.2.0.apk", release.assets.first().name)
    }
}
