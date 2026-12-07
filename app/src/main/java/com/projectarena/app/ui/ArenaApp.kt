package com.projectarena.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.projectarena.app.data.LocalStorage
import com.projectarena.app.model.ArenaTab
import com.projectarena.app.model.LaneRole
import com.projectarena.app.model.MatchRecord
import com.projectarena.app.model.MiaLogEntry
import com.projectarena.app.model.ObjectiveType
import com.projectarena.app.model.PersistedMatchSession
import com.projectarena.app.model.formatMatchTime
import com.projectarena.app.ui.theme.ArenaColors
import com.projectarena.app.ui.theme.LiquidGlassCard
import com.projectarena.app.ui.theme.LiquidGlassPill
import com.projectarena.app.util.HapticHelper
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val MIA_DURATION_SEC = 15

@Composable
fun ProjectArenaApp() {
    val context = LocalContext.current
    val storage = remember { LocalStorage(context) }

    val initialSession = remember { storage.loadSession() }
    var currentTab by remember { mutableStateOf(ArenaTab.HOME) }
    var isRunning by remember { mutableStateOf(initialSession.isRunning) }
    var matchSec by remember { mutableIntStateOf(initialSession.baseElapsedSec) }
    var hapticEnabled by remember { mutableStateOf(storage.isHapticEnabled()) }

    val objectiveNextSpawn = remember {
        mutableStateMapOf<ObjectiveType, Int>().apply {
            ObjectiveType.entries.forEach { type ->
                put(type, initialSession.objectiveNextSpawn[type] ?: type.initialSpawnSec)
            }
        }
    }

    val activeMiaRemaining = remember { mutableStateMapOf<LaneRole, Int>() }
    val miaLogs = remember { mutableStateListOf<MiaLogEntry>() }

    val records = remember {
        mutableStateListOf<MatchRecord>().apply {
            addAll(storage.loadRecords())
        }
    }

    var draftIsWin by remember { mutableStateOf(true) }
    var draftKills by remember { mutableStateOf("5") }
    var draftDeaths by remember { mutableStateOf("2") }
    var draftAssists by remember { mutableStateOf("7") }
    var draftHero by remember { mutableStateOf("") }
    var draftNote by remember { mutableStateOf("") }
    var bannerAlert by remember { mutableStateOf<String?>(null) }
    var lastAlertTimestamp by remember { mutableLongStateOf(0L) }

    fun persistCurrentSession() {
        storage.saveSession(
            PersistedMatchSession(
                isRunning = isRunning,
                baseElapsedSec = matchSec,
                savedEpochMs = System.currentTimeMillis(),
                objectiveNextSpawn = objectiveNextSpawn.toMap()
            )
        )
    }

    fun triggerAlert(message: String, strong: Boolean = false) {
        bannerAlert = message
        lastAlertTimestamp = System.currentTimeMillis()
        if (hapticEnabled) {
            HapticHelper.pulse(context, if (strong) 120L else 55L)
        }
    }

    fun toggleMia(lane: LaneRole) {
        if (activeMiaRemaining.containsKey(lane)) {
            activeMiaRemaining.remove(lane)
        } else {
            activeMiaRemaining[lane] = MIA_DURATION_SEC
            miaLogs.add(
                0,
                MiaLogEntry(
                    id = System.currentTimeMillis() + lane.ordinal,
                    lane = lane,
                    matchSec = matchSec
                )
            )
            if (miaLogs.size > 40) {
                miaLogs.removeAt(miaLogs.lastIndex)
            }
            triggerAlert("敵方 ${lane.label} 消失！注意支援", strong = false)
        }
    }

    fun markObjectiveCleared(type: ObjectiveType) {
        objectiveNextSpawn[type] = matchSec + type.respawnSec
        persistCurrentSession()
        triggerAlert("${type.title} 已紀錄擊殺，${type.respawnSec} 秒後重生", strong = false)
    }

    fun resetMatch() {
        isRunning = false
        matchSec = 0
        ObjectiveType.entries.forEach { type ->
            objectiveNextSpawn[type] = type.initialSpawnSec
        }
        activeMiaRemaining.clear()
        miaLogs.clear()
        bannerAlert = null
        storage.clearSession()
    }

    DisposableEffect(Unit) {
        onDispose { persistCurrentSession() }
    }

    val shouldTick = isRunning || activeMiaRemaining.isNotEmpty()
    LaunchedEffect(shouldTick) {
        if (!shouldTick) return@LaunchedEffect
        while (true) {
            delay(1000L)
            if (isRunning) {
                matchSec += 1
                ObjectiveType.entries.forEach { type ->
                    val target = objectiveNextSpawn[type] ?: type.initialSpawnSec
                    val remaining = target - matchSec
                    if (remaining == type.warnBeforeSec) {
                        triggerAlert("${type.title} 即將於 ${type.warnBeforeSec} 秒後刷新", strong = false)
                    } else if (remaining == 0) {
                        triggerAlert("${type.title} 已刷新！", strong = true)
                    }
                }
                if (matchSec % 10 == 0) persistCurrentSession()
            }
            if (activeMiaRemaining.isNotEmpty()) {
                val lanes = activeMiaRemaining.keys.toList()
                for (lane in lanes) {
                    val left = (activeMiaRemaining[lane] ?: 0) - 1
                    if (left <= 0) activeMiaRemaining.remove(lane) else activeMiaRemaining[lane] = left
                }
            }
            if (bannerAlert != null && System.currentTimeMillis() - lastAlertTimestamp > 4500L) {
                bannerAlert = null
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ArenaColors.DeepBgTop, ArenaColors.DeepBgMid, ArenaColors.DeepBgBottom)
                )
            )
    ) {
        Box(
            modifier = Modifier
                .size(280.dp)
                .background(Brush.radialGradient(colors = listOf(ArenaColors.CyanGlow.copy(alpha = 0.16f), Color.Transparent)))
        )
        Box(
            modifier = Modifier
                .size(280.dp)
                .align(Alignment.BottomEnd)
                .background(Brush.radialGradient(colors = listOf(ArenaColors.VioletGlow.copy(alpha = 0.14f), Color.Transparent)))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            TopHeaderBar(
                hapticEnabled = hapticEnabled,
                onToggleHaptic = {
                    hapticEnabled = !hapticEnabled
                    storage.setHapticEnabled(hapticEnabled)
                    if (hapticEnabled) HapticHelper.pulse(context, 40L)
                }
            )

            bannerAlert?.let { msg ->
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    cornerRadius = 16.dp,
                    accentColor = ArenaColors.AmberWarn,
                    highlightBorder = true,
                    contentPadding = 12.dp
                ) {
                    Text(text = msg, color = ArenaColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (currentTab) {
                    ArenaTab.HOME -> HomeDashboard(
                        matchSec = matchSec,
                        isRunning = isRunning,
                        objectiveNextSpawn = objectiveNextSpawn,
                        activeMiaRemaining = activeMiaRemaining,
                        onToggleRun = {
                            isRunning = !isRunning
                            persistCurrentSession()
                            if (hapticEnabled) HapticHelper.pulse(context, 35L)
                        },
                        onAdjustTime = { delta ->
                            matchSec = (matchSec + delta).coerceAtLeast(0)
                            persistCurrentSession()
                        },
                        onResetMatch = { resetMatch() },
                        onMarkObjectiveCleared = { markObjectiveCleared(it) },
                        onToggleMia = { toggleMia(it) },
                        onQuickSaveRecord = { currentTab = ArenaTab.RECORDS }
                    )

                    ArenaTab.MIA -> MiaTrackerScreen(
                        activeMiaRemaining = activeMiaRemaining,
                        miaLogs = miaLogs,
                        onToggleMia = { toggleMia(it) },
                        onClearLogs = {
                            activeMiaRemaining.clear()
                            miaLogs.clear()
                        }
                    )

                    ArenaTab.RECORDS -> RecordsScreen(
                        records = records,
                        currentMatchSec = matchSec,
                        draftIsWin = draftIsWin,
                        draftKills = draftKills,
                        draftDeaths = draftDeaths,
                        draftAssists = draftAssists,
                        draftHero = draftHero,
                        draftNote = draftNote,
                        onDraftWinChange = { draftIsWin = it },
                        onDraftKillsChange = { draftKills = it.filter(Char::isDigit).take(2) },
                        onDraftDeathsChange = { draftDeaths = it.filter(Char::isDigit).take(2) },
                        onDraftAssistsChange = { draftAssists = it.filter(Char::isDigit).take(2) },
                        onDraftHeroChange = { draftHero = it.take(16) },
                        onDraftNoteChange = { draftNote = it.take(40) },
                        onAddRecord = {
                            val newRecord = MatchRecord(
                                id = System.currentTimeMillis(),
                                timestampMs = System.currentTimeMillis(),
                                isWin = draftIsWin,
                                durationSec = matchSec,
                                kills = draftKills.toIntOrNull() ?: 0,
                                deaths = draftDeaths.toIntOrNull() ?: 0,
                                assists = draftAssists.toIntOrNull() ?: 0,
                                heroName = draftHero.trim(),
                                note = draftNote.trim()
                            )
                            records.add(0, newRecord)
                            storage.saveRecords(records)
                            draftHero = ""
                            draftNote = ""
                            triggerAlert("戰績已儲存至本地", strong = false)
                        },
                        onDeleteRecord = { targetId ->
                            records.removeAll { it.id == targetId }
                            storage.saveRecords(records)
                        }
                    )
                }
            }

            BottomGlassNavBar(
                currentTab = currentTab,
                activeMiaCount = activeMiaRemaining.size,
                onSelectTab = { currentTab = it }
            )
        }
    }
}

@Composable
private fun TopHeaderBar(hapticEnabled: Boolean, onToggleHaptic: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "PROJECT ARENA",
                    color = ArenaColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(ArenaColors.CyanGlow.copy(alpha = 0.18f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(text = "V0.1", color = ArenaColors.CyanGlow, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(text = "低記憶體模式 • 離線本地運作", color = ArenaColors.TextMuted, fontSize = 11.sp)
        }

        LiquidGlassPill(
            accentColor = if (hapticEnabled) ArenaColors.CyanGlow else ArenaColors.TextMuted,
            selected = hapticEnabled,
            onClick = onToggleHaptic
        ) {
            Text(
                text = if (hapticEnabled) "震動提醒 開" else "震動提醒 關",
                color = if (hapticEnabled) ArenaColors.TextPrimary else ArenaColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun HomeDashboard(
    matchSec: Int,
    isRunning: Boolean,
    objectiveNextSpawn: Map<ObjectiveType, Int>,
    activeMiaRemaining: Map<LaneRole, Int>,
    onToggleRun: () -> Unit,
    onAdjustTime: (Int) -> Unit,
    onResetMatch: () -> Unit,
    onMarkObjectiveCleared: (ObjectiveType) -> Unit,
    onToggleMia: (LaneRole) -> Unit,
    onQuickSaveRecord: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = if (isRunning) ArenaColors.CyanGlow else ArenaColors.VioletGlow,
                highlightBorder = isRunning
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "對局計時器", color = ArenaColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = when {
                                matchSec >= 900 -> "大後期 • 凱撒強化階段"
                                matchSec >= 480 -> "中後期 • 團戰節奏"
                                isRunning -> "計時中"
                                else -> "待命"
                            },
                            color = if (isRunning) ArenaColors.CyanGlow else ArenaColors.TextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = formatMatchTime(matchSec),
                        style = TextStyle(
                            color = ArenaColors.TextPrimary,
                            fontSize = 48.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            letterSpacing = 2.sp
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassPill(
                            modifier = Modifier.weight(1.4f),
                            accentColor = if (isRunning) ArenaColors.AmberWarn else ArenaColors.CyanGlow,
                            selected = true,
                            onClick = onToggleRun
                        ) {
                            Text(
                                text = if (isRunning) "暫停計時" else "開始對局",
                                color = ArenaColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp)
                            )
                        }

                        LiquidGlassPill(modifier = Modifier.weight(0.65f), onClick = { onAdjustTime(-5) }) {
                            Text(
                                text = "-5s",
                                color = ArenaColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp)
                            )
                        }

                        LiquidGlassPill(modifier = Modifier.weight(0.65f), onClick = { onAdjustTime(5) }) {
                            Text(
                                text = "+5s",
                                color = ArenaColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp)
                            )
                        }

                        LiquidGlassPill(modifier = Modifier.weight(0.75f), accentColor = ArenaColors.RoseAlert, onClick = onResetMatch) {
                            Text(
                                text = "重置",
                                color = ArenaColors.RoseAlert,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionLabel(title = "紅藍 Buff 計時（90 秒重生）", hint = "點擊卡片標記已擊殺")
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ObjectiveCard(
                    modifier = Modifier.weight(1f),
                    type = ObjectiveType.RED_BUFF,
                    matchSec = matchSec,
                    nextSpawnSec = objectiveNextSpawn[ObjectiveType.RED_BUFF] ?: ObjectiveType.RED_BUFF.initialSpawnSec,
                    onMarkCleared = { onMarkObjectiveCleared(ObjectiveType.RED_BUFF) }
                )
                ObjectiveCard(
                    modifier = Modifier.weight(1f),
                    type = ObjectiveType.BLUE_BUFF,
                    matchSec = matchSec,
                    nextSpawnSec = objectiveNextSpawn[ObjectiveType.BLUE_BUFF] ?: ObjectiveType.BLUE_BUFF.initialSpawnSec,
                    onMarkCleared = { onMarkObjectiveCleared(ObjectiveType.BLUE_BUFF) }
                )
            }
        }

        item {
            SectionLabel(title = "魔龍與凱撒提醒（180 秒重生）", hint = "02:00 首刷")
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ObjectiveCard(
                    modifier = Modifier.weight(1f),
                    type = ObjectiveType.ABYSSAL_DRAGON,
                    matchSec = matchSec,
                    nextSpawnSec = objectiveNextSpawn[ObjectiveType.ABYSSAL_DRAGON] ?: ObjectiveType.ABYSSAL_DRAGON.initialSpawnSec,
                    onMarkCleared = { onMarkObjectiveCleared(ObjectiveType.ABYSSAL_DRAGON) }
                )
                ObjectiveCard(
                    modifier = Modifier.weight(1f),
                    type = ObjectiveType.DARK_SLAYER,
                    matchSec = matchSec,
                    nextSpawnSec = objectiveNextSpawn[ObjectiveType.DARK_SLAYER] ?: ObjectiveType.DARK_SLAYER.initialSpawnSec,
                    onMarkCleared = { onMarkObjectiveCleared(ObjectiveType.DARK_SLAYER) }
                )
            }
        }

        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                accentColor = if (activeMiaRemaining.isNotEmpty()) ArenaColors.RoseAlert else ArenaColors.CyanGlow,
                highlightBorder = activeMiaRemaining.isNotEmpty()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "快速標記敵方消失 (MIA)", color = ArenaColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (activeMiaRemaining.isEmpty()) "點擊分路即刻警示" else "${activeMiaRemaining.size} 路消失中",
                            color = if (activeMiaRemaining.isEmpty()) ArenaColors.TextMuted else ArenaColors.RoseAlert,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LaneRole.entries.forEach { lane ->
                            val rem = activeMiaRemaining[lane]
                            val isActive = rem != null
                            LiquidGlassPill(
                                modifier = Modifier.weight(1f),
                                accentColor = if (isActive) ArenaColors.RoseAlert else lane.accentColor,
                                selected = isActive,
                                onClick = { onToggleMia(lane) }
                            ) {
                                Text(
                                    text = if (isActive) "${lane.label}\n${rem}s" else lane.label,
                                    color = ArenaColors.TextPrimary,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                accentColor = ArenaColors.EmeraldWin,
                contentPadding = 14.dp,
                onClick = onQuickSaveRecord
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(text = "對局結束？直接紀錄本場戰績", color = ArenaColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(text = "自動帶入目前對局時間 ${formatMatchTime(matchSec)}", color = ArenaColors.TextSecondary, fontSize = 11.sp)
                    }
                    Text(text = "前往紀錄 →", color = ArenaColors.EmeraldWin, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ObjectiveCard(
    modifier: Modifier = Modifier,
    type: ObjectiveType,
    matchSec: Int,
    nextSpawnSec: Int,
    onMarkCleared: () -> Unit
) {
    val remaining = nextSpawnSec - matchSec
    val isReady = remaining <= 0
    val isWarning = remaining in 1..type.warnBeforeSec

    LiquidGlassCard(
        modifier = modifier,
        cornerRadius = 20.dp,
        accentColor = if (isWarning) ArenaColors.AmberWarn else type.accentColor,
        highlightBorder = isReady || isWarning,
        contentPadding = 14.dp,
        onClick = onMarkCleared
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(type.accentColor))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = type.title, color = ArenaColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = when {
                        isReady -> "已刷新"
                        isWarning -> "即將刷新"
                        else -> "冷卻中"
                    },
                    color = when {
                        isReady -> ArenaColors.EmeraldWin
                        isWarning -> ArenaColors.AmberWarn
                        else -> ArenaColors.TextMuted
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (isReady) "READY" else formatMatchTime(remaining),
                style = TextStyle(
                    color = if (isReady) ArenaColors.EmeraldWin else ArenaColors.TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                )
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = if (isReady) "點此標記已擊殺" else "預計 ${formatMatchTime(nextSpawnSec)} 重生",
                color = ArenaColors.TextSecondary,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun MiaTrackerScreen(
    activeMiaRemaining: Map<LaneRole, Int>,
    miaLogs: List<MiaLogEntry>,
    onToggleMia: (LaneRole) -> Unit,
    onClearLogs: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = ArenaColors.RoseAlert,
                highlightBorder = activeMiaRemaining.isNotEmpty()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(text = "敵方消失手動追蹤", color = ArenaColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = "點擊分路標記消失（15 秒警戒倒數），再次點擊代表敵方已回線。", color = ArenaColors.TextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(14.dp))

                    LaneRole.entries.forEach { lane ->
                        val rem = activeMiaRemaining[lane]
                        val isActive = rem != null
                        LiquidGlassCard(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            cornerRadius = 16.dp,
                            accentColor = if (isActive) ArenaColors.RoseAlert else lane.accentColor,
                            highlightBorder = isActive,
                            contentPadding = 12.dp,
                            onClick = { onToggleMia(lane) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(if (isActive) ArenaColors.RoseAlert else lane.accentColor)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(text = "${lane.label} 位", color = ArenaColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Text(
                                    text = if (isActive) "消失中 • ${rem}s（點擊解除）" else "點擊標記消失",
                                    color = if (isActive) ArenaColors.RoseAlert else ArenaColors.TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel(title = "本場消失紀錄", hint = "共 ${miaLogs.size} 筆")
                if (miaLogs.isNotEmpty()) {
                    LiquidGlassPill(accentColor = ArenaColors.TextMuted, onClick = onClearLogs) {
                        Text(text = "清空紀錄", color = ArenaColors.TextSecondary, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                    }
                }
            }
        }

        if (miaLogs.isEmpty()) {
            item {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "尚無消失紀錄，點擊上方分路即可快速留存時間點。",
                        color = ArenaColors.TextMuted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                    )
                }
            }
        } else {
            items(miaLogs, key = { it.id }) { entry ->
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    accentColor = entry.lane.accentColor,
                    contentPadding = 12.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "${entry.lane.label} 敵方消失", color = ArenaColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "對局 ${formatMatchTime(entry.matchSec)}",
                            style = TextStyle(color = ArenaColors.TextSecondary, fontSize = 12.sp, fontFeatureSettings = "tnum")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordsScreen(
    records: List<MatchRecord>,
    currentMatchSec: Int,
    draftIsWin: Boolean,
    draftKills: String,
    draftDeaths: String,
    draftAssists: String,
    draftHero: String,
    draftNote: String,
    onDraftWinChange: (Boolean) -> Unit,
    onDraftKillsChange: (String) -> Unit,
    onDraftDeathsChange: (String) -> Unit,
    onDraftAssistsChange: (String) -> Unit,
    onDraftHeroChange: (String) -> Unit,
    onDraftNoteChange: (String) -> Unit,
    onAddRecord: () -> Unit,
    onDeleteRecord: (Long) -> Unit
) {
    val total = records.size
    val wins = records.count { it.isWin }
    val winRate = if (total == 0) 0 else (wins * 100) / total
    val avgKda = if (total == 0) 0f else records.map { it.kdaValue }.average().toFloat()
    val dateFormatter = remember { SimpleDateFormat("MM/dd HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), accentColor = ArenaColors.CyanGlow) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    StatColumn(label = "總場次", value = "$total", color = ArenaColors.TextPrimary)
                    StatColumn(label = "勝率", value = "$winRate%", color = ArenaColors.EmeraldWin)
                    StatColumn(label = "平均 KDA", value = "%.1f".format(avgKda), color = ArenaColors.CyanGlow)
                }
            }
        }

        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = if (draftIsWin) ArenaColors.EmeraldWin else ArenaColors.RoseAlert,
                highlightBorder = true
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "新增本地戰績", color = ArenaColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(text = "時長 ${formatMatchTime(currentMatchSec)}", color = ArenaColors.TextSecondary, fontSize = 12.sp)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiquidGlassPill(
                            modifier = Modifier.weight(1f),
                            accentColor = ArenaColors.EmeraldWin,
                            selected = draftIsWin,
                            onClick = { onDraftWinChange(true) }
                        ) {
                            Text(
                                text = "勝利 VICTORY",
                                color = ArenaColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp)
                            )
                        }
                        LiquidGlassPill(
                            modifier = Modifier.weight(1f),
                            accentColor = ArenaColors.RoseAlert,
                            selected = !draftIsWin,
                            onClick = { onDraftWinChange(false) }
                        ) {
                            Text(
                                text = "落敗 DEFEAT",
                                color = ArenaColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompactField(modifier = Modifier.weight(1f), value = draftKills, label = "擊殺 K", numeric = true, onValueChange = onDraftKillsChange)
                        CompactField(modifier = Modifier.weight(1f), value = draftDeaths, label = "死亡 D", numeric = true, onValueChange = onDraftDeathsChange)
                        CompactField(modifier = Modifier.weight(1f), value = draftAssists, label = "助攻 A", numeric = true, onValueChange = onDraftAssistsChange)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompactField(modifier = Modifier.weight(1f), value = draftHero, label = "使用英雄（選填）", numeric = false, onValueChange = onDraftHeroChange)
                        CompactField(modifier = Modifier.weight(1.2f), value = draftNote, label = "備註（選填）", numeric = false, onValueChange = onDraftNoteChange)
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    LiquidGlassPill(
                        modifier = Modifier.fillMaxWidth(),
                        accentColor = ArenaColors.CyanGlow,
                        selected = true,
                        onClick = onAddRecord
                    ) {
                        Text(
                            text = "儲存戰績到本地",
                            color = ArenaColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp)
                        )
                    }
                }
            }
        }

        item { SectionLabel(title = "歷史對局紀錄", hint = "僅存於本機") }

        if (records.isEmpty()) {
            item {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "尚未有本地戰績紀錄。",
                        color = ArenaColors.TextMuted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                    )
                }
            }
        } else {
            items(records, key = { it.id }) { record ->
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    accentColor = if (record.isWin) ArenaColors.EmeraldWin else ArenaColors.RoseAlert,
                    contentPadding = 14.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (record.isWin) "勝" else "敗",
                                    color = if (record.isWin) ArenaColors.EmeraldWin else ArenaColors.RoseAlert,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${record.kills} / ${record.deaths} / ${record.assists}",
                                    style = TextStyle(color = ArenaColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
                                )
                                if (record.heroName.isNotEmpty()) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(text = record.heroName, color = ArenaColors.CyanGlow, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Text(
                                text = "KDA %.1f".format(record.kdaValue),
                                style = TextStyle(color = ArenaColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = buildString {
                                    append(dateFormatter.format(Date(record.timestampMs)))
                                    if (record.durationSec > 0) {
                                        append(" • 時長 ")
                                        append(formatMatchTime(record.durationSec))
                                    }
                                    if (record.note.isNotEmpty()) {
                                        append(" • ")
                                        append(record.note)
                                    }
                                },
                                color = ArenaColors.TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            LiquidGlassPill(accentColor = ArenaColors.RoseAlert, onClick = { onDeleteRecord(record.id) }) {
                                Text(text = "移除", color = ArenaColors.RoseAlert, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactField(modifier: Modifier = Modifier, value: String, label: String, numeric: Boolean, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        singleLine = true,
        label = { Text(text = label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        textStyle = TextStyle(color = ArenaColors.TextPrimary, fontSize = 14.sp, fontFeatureSettings = if (numeric) "tnum" else null),
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ArenaColors.CyanGlow,
            unfocusedBorderColor = Color.White.copy(alpha = 0.20f),
            focusedTextColor = ArenaColors.TextPrimary,
            unfocusedTextColor = ArenaColors.TextPrimary,
            focusedContainerColor = Color.White.copy(alpha = 0.06f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.03f),
            cursorColor = ArenaColors.CyanGlow,
            focusedLabelColor = ArenaColors.CyanGlow,
            unfocusedLabelColor = ArenaColors.TextMuted
        )
    )
}

@Composable
private fun StatColumn(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = TextStyle(color = color, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"))
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, color = ArenaColors.TextSecondary, fontSize = 11.sp)
    }
}

@Composable
private fun SectionLabel(title: String, hint: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(text = title, color = ArenaColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text(text = hint, color = ArenaColors.TextMuted, fontSize = 11.sp)
    }
}

@Composable
private fun BottomGlassNavBar(currentTab: ArenaTab, activeMiaCount: Int, onSelectTab: (ArenaTab) -> Unit) {
    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        cornerRadius = 26.dp,
        accentColor = ArenaColors.CyanGlow,
        contentPadding = 6.dp
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ArenaTab.entries.forEach { tab ->
                val selected = tab == currentTab
                val title = if (tab == ArenaTab.MIA && activeMiaCount > 0) "${tab.label} ($activeMiaCount)" else tab.label
                LiquidGlassPill(
                    modifier = Modifier.weight(1f),
                    accentColor = if (tab == ArenaTab.MIA && activeMiaCount > 0) ArenaColors.RoseAlert else ArenaColors.CyanGlow,
                    selected = selected,
                    onClick = { onSelectTab(tab) }
                ) {
                    Text(
                        text = title,
                        color = if (selected) ArenaColors.TextPrimary else ArenaColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                    )
                }
            }
        }
    }
}
