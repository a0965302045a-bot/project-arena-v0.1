package com.projectarena.app.data

import android.content.Context
import com.projectarena.app.model.MatchRecord
import com.projectarena.app.model.ObjectiveType
import com.projectarena.app.model.PersistedMatchSession
import org.json.JSONArray
import org.json.JSONObject

class LocalStorage(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isHapticEnabled(): Boolean = prefs.getBoolean(KEY_HAPTIC_ENABLED, true)

    fun setHapticEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTIC_ENABLED, enabled).apply()
    }

    fun saveSession(session: PersistedMatchSession) {
        val obj = JSONObject().apply {
            put("isRunning", session.isRunning)
            put("baseElapsedSec", session.baseElapsedSec)
            put("savedEpochMs", session.savedEpochMs)
            val targets = JSONObject()
            session.objectiveNextSpawn.forEach { (type, sec) ->
                targets.put(type.id, sec)
            }
            put("targets", targets)
        }
        prefs.edit().putString(KEY_MATCH_SESSION, obj.toString()).apply()
    }

    fun loadSession(): PersistedMatchSession {
        val raw = prefs.getString(KEY_MATCH_SESSION, null) ?: return defaultSession()
        return try {
            val obj = JSONObject(raw)
            val isRunning = obj.optBoolean("isRunning", false)
            val baseElapsed = obj.optInt("baseElapsedSec", 0).coerceAtLeast(0)
            val savedEpoch = obj.optLong("savedEpochMs", 0L)
            val targetsJson = obj.optJSONObject("targets")
            val targetMap = ObjectiveType.entries.associateWith { type ->
                targetsJson?.optInt(type.id, type.initialSpawnSec) ?: type.initialSpawnSec
            }
            val recoveredElapsed = if (isRunning && savedEpoch > 0L) {
                val deltaSec = ((System.currentTimeMillis() - savedEpoch) / 1000L).toInt().coerceIn(0, 7200)
                baseElapsed + deltaSec
            } else {
                baseElapsed
            }
            PersistedMatchSession(
                isRunning = isRunning,
                baseElapsedSec = recoveredElapsed,
                savedEpochMs = System.currentTimeMillis(),
                objectiveNextSpawn = targetMap
            )
        } catch (_: Exception) {
            defaultSession()
        }
    }

    fun clearSession() {
        prefs.edit().remove(KEY_MATCH_SESSION).apply()
    }

    fun loadRecords(): List<MatchRecord> {
        val raw = prefs.getString(KEY_MATCH_RECORDS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val result = ArrayList<MatchRecord>(arr.length())
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                result.add(
                    MatchRecord(
                        id = item.optLong("id", System.currentTimeMillis() + i),
                        timestampMs = item.optLong("ts", System.currentTimeMillis()),
                        isWin = item.optBoolean("win", true),
                        durationSec = item.optInt("dur", 0),
                        kills = item.optInt("k", 0),
                        deaths = item.optInt("d", 0),
                        assists = item.optInt("a", 0),
                        heroName = item.optString("hero", ""),
                        note = item.optString("note", "")
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveRecords(records: List<MatchRecord>) {
        val trimmed = if (records.size > MAX_RECORDS) records.take(MAX_RECORDS) else records
        val arr = JSONArray()
        for (record in trimmed) {
            arr.put(
                JSONObject().apply {
                    put("id", record.id)
                    put("ts", record.timestampMs)
                    put("win", record.isWin)
                    put("dur", record.durationSec)
                    put("k", record.kills)
                    put("d", record.deaths)
                    put("a", record.assists)
                    put("hero", record.heroName)
                    put("note", record.note)
                }
            )
        }
        prefs.edit().putString(KEY_MATCH_RECORDS, arr.toString()).apply()
    }

    private fun defaultSession(): PersistedMatchSession {
        return PersistedMatchSession(
            isRunning = false,
            baseElapsedSec = 0,
            savedEpochMs = System.currentTimeMillis(),
            objectiveNextSpawn = ObjectiveType.entries.associateWith { it.initialSpawnSec }
        )
    }

    companion object {
        private const val PREFS_NAME = "project_arena_local_v1"
        private const val KEY_MATCH_SESSION = "match_session"
        private const val KEY_MATCH_RECORDS = "match_records"
        private const val KEY_HAPTIC_ENABLED = "haptic_enabled"
        private const val MAX_RECORDS = 200
    }
}
