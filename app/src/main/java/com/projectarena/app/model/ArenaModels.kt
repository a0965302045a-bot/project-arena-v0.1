package com.projectarena.app.model

import androidx.compose.ui.graphics.Color

enum class ArenaTab(val label: String) {
    HOME("戰場"),
    MIA("消失"),
    RECORDS("戰績")
}

enum class ObjectiveType(
    val id: String,
    val title: String,
    val shortTitle: String,
    val initialSpawnSec: Int,
    val respawnSec: Int,
    val warnBeforeSec: Int,
    val accentHex: Long
) {
    RED_BUFF("red_buff", "紅 Buff", "紅區", 30, 90, 15, 0xFFFF5C7A),
    BLUE_BUFF("blue_buff", "藍 Buff", "藍區", 30, 90, 15, 0xFF4CC9FF),
    ABYSSAL_DRAGON("dragon", "魔龍", "魔龍路", 120, 180, 20, 0xFFFFB84D),
    DARK_SLAYER("slayer", "凱撒", "凱撒路", 120, 180, 20, 0xFFB87CFF);

    val accentColor: Color
        get() = Color(accentHex)
}

enum class LaneRole(
    val id: String,
    val label: String,
    val accentHex: Long
) {
    SLAYER("slayer", "凱撒", 0xFFB87CFF),
    JUNGLE("jungle", "打野", 0xFFFF5C7A),
    MID("mid", "中路", 0xFF4CC9FF),
    DRAGON("dragon", "魔龍", 0xFFFFB84D),
    SUPPORT("support", "輔助", 0xFF4CE8B5);

    val accentColor: Color
        get() = Color(accentHex)
}

data class MiaLogEntry(
    val id: Long,
    val lane: LaneRole,
    val matchSec: Int
)

data class MatchRecord(
    val id: Long,
    val timestampMs: Long,
    val isWin: Boolean,
    val durationSec: Int,
    val kills: Int,
    val deaths: Int,
    val assists: Int,
    val heroName: String,
    val note: String
) {
    val kdaValue: Float
        get() = (kills + assists).toFloat() / deaths.coerceAtLeast(1).toFloat()
}

data class PersistedMatchSession(
    val isRunning: Boolean,
    val baseElapsedSec: Int,
    val savedEpochMs: Long,
    val objectiveNextSpawn: Map<ObjectiveType, Int>
)

fun formatMatchTime(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%02d:%02d".format(mins, secs)
}
