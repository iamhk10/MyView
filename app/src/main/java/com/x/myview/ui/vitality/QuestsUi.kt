package com.x.myview.ui.vitality

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.x.myview.data.Quest
import com.x.myview.data.QuestKind
import com.x.myview.data.QuestMetrics
import com.x.myview.data.QuestStore
import com.x.myview.data.db.KIND_REPS
import com.x.myview.ui.MainViewModel
import com.x.myview.ui.PendingRoute
import com.x.myview.ui.components.MiniBar
import com.x.myview.ui.screens.BackHeader
import com.x.myview.ui.theme.VitalityAmber
import com.x.myview.ui.theme.VitalityGreen
import com.x.myview.ui.theme.VitalityOrange
import kotlinx.coroutines.delay
import java.util.Locale

/** The numbers quests are measured against, collected from everything the app already records. */
@Composable
fun rememberQuestMetrics(vm: MainViewModel): QuestMetrics {
    val today by vm.today.collectAsState()
    val steps by vm.steps.collectAsState()
    val water by vm.waterLogs.collectAsState()
    val habitDone by vm.habitDone.collectAsState()
    val exercises by vm.exercises.collectAsState()
    val exLogs by vm.exerciseLogs.collectAsState()
    val moods by vm.moodLogs.collectAsState()
    val focus by vm.focusMinutes.collectAsState()
    val breath by vm.breathSessions.collectAsState()
    val weights by vm.weightLogs.collectAsState()
    val sleep by vm.sleepLogs.collectAsState()
    val runs = rememberRuns()
    val repIds = exercises.filter { it.kind == KIND_REPS }.map { it.id }.toSet()
    return QuestMetrics(
        day = today,
        steps = steps[today] ?: 0,
        waterMl = water.filter { it.day == today }.sumOf { it.ml },
        habitsDone = habitDone.values.count { today in it },
        reps = exLogs.filter { it.day == today && it.exerciseId in repIds }.sumOf { it.amount },
        runKmToday = (runs.filter { dayOf(it.startedAt) == today }.sumOf { it.distanceM.toDouble() } / 1000.0).toFloat(),
        moods = moods.size,
        focusMin = focus.values.sum(),
        breaths = breath.values.sum(),
        weightLogs = weights.size,
        sleepLogs = sleep.size,
    )
}

fun questLabel(q: Quest): String {
    val n = q.target
    return when (q.kind) {
        QuestKind.STEPS -> "Walk ${java.text.NumberFormat.getIntegerInstance().format(n)} steps"
        QuestKind.WATER -> "Drink $n ml of water"
        QuestKind.HABITS -> "Tick $n habit" + if (n > 1) "s" else ""
        QuestKind.REPS -> "Do $n reps"
        QuestKind.MOVE -> "Run, walk or ride " + String.format(Locale.US, "%.1f", n / 1000f).removeSuffix(".0") + " km"
        QuestKind.MOOD -> "Log your mood"
        QuestKind.FOCUS -> "Focus for $n minutes"
        QuestKind.BREATHE -> "Finish a breathing session"
        QuestKind.WEIGHT -> "Log your weight"
        QuestKind.SLEEP -> "Log your sleep"
    }
}

private fun progressText(q: Quest, p: Int): String = when (q.kind) {
    QuestKind.MOVE -> String.format(Locale.US, "%.1f / %.1f km", p / 1000f, q.target / 1000f)
    QuestKind.MOOD, QuestKind.BREATHE, QuestKind.WEIGHT, QuestKind.SLEEP -> if (p >= q.target) "Done" else "Not yet"
    else -> "$p / ${q.target}"
}

private fun goTo(route: String, onOpen: (String) -> Unit) {
    if (route.startsWith("tab:")) PendingRoute.route.value = route else onOpen(route)
}

/** Pop-up that appears when the app is opened and a new pack of quests has been handed out. */
@Composable
fun QuestDialog(onClose: () -> Unit, onOpen: () -> Unit) {
    val state by QuestStore.state.collectAsState()
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(30.dp)
    Dialog(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().clip(shape).background(scheme.surfaceContainerHigh)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(listOf(Color(0xFF7C5CFF), Color(0xFFE63D6B), Color(0xFFFF9A3D))))
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(64.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Bolt, null, tint = Color(0xFFE63D6B), modifier = Modifier.size(36.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("New quests!", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("Finish them in 6 hours for bonus XP", color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodySmall)
                }
            }
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.quests.forEach { q ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(VitalityOrange, CircleShape))
                        Spacer(Modifier.width(10.dp))
                        Text(questLabel(q), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("+${q.xp} XP", style = MaterialTheme.typography.labelLarge, color = VitalityOrange, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = onOpen,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VitalityOrange, contentColor = Color.White),
                    shape = RoundedCornerShape(26.dp),
                ) { Text("Let's go", fontWeight = FontWeight.Bold) }
                TextButton(onClick = onClose, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Later") }
            }
        }
    }
}

/** Home card: how many quests are done and when the next pack comes. */
@Composable
fun QuestHomeCard(vm: MainViewModel, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val state by QuestStore.state.collectAsState()
    val m = rememberQuestMetrics(vm)
    val scheme = MaterialTheme.colorScheme
    val done = state.quests.count { it.done }
    val total = state.quests.size
    VCard(modifier.fillMaxWidth(), onClick = { onOpen("quests") }) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            VBadge(Icons.Rounded.Bolt, Color(0xFFE63D6B), 44)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Quests", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (total == 0) {
                    Text("Your first quests arrive when you open the app", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                } else {
                    Text("$done of $total done  •  +${state.quests.filter { it.done }.sumOf { it.xp }} XP", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    val next = state.quests.firstOrNull { !it.done }
                    if (next != null) {
                        MiniBar(QuestStore.progress(next, m).toFloat() / next.target.coerceAtLeast(1), VitalityOrange, Modifier.padding(top = 6.dp), height = 4.dp)
                    }
                }
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant)
        }
    }
}

@Composable
fun QuestsScreen(vm: MainViewModel, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val state by QuestStore.state.collectAsState()
    val m = rememberQuestMetrics(vm)
    val scheme = MaterialTheme.colorScheme
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(30_000L)
            value = System.currentTimeMillis()
        }
    }
    val left = (state.issuedAt + QuestStore.EVERY_MS - now).coerceAtLeast(0L)
    val leftText = if (state.quests.isEmpty()) "on next open" else if (left <= 0L) "next time you open the app" else "${left / 3_600_000}h ${(left / 60_000) % 60}m"

    Column(Modifier.fillMaxSize()) {
        BackHeader("Quests", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            Box(
                Modifier
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF7C5CFF), Color(0xFFE63D6B), Color(0xFFFF9A3D))))
                    .padding(20.dp),
            ) {
                Column {
                    Text("New quests in", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge)
                    Text(leftText, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        Stat("${state.totalDone}", "quests done")
                        Stat("+${state.bonusXp}", "bonus XP")
                        Stat("${state.openStreak}", "day streak")
                    }
                }
            }
            Text(
                "A new pack of three quests is handed out every 6 hours when you open MyView. Progress counts from the moment the pack arrives.",
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            state.quests.forEach { q ->
                val p = QuestStore.progress(q, m)
                val shownP = if (q.done) q.target else p
                VCard(Modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth(), onClick = if (q.done) null else ({ goTo(q.kind.route, onOpen) })) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        VBadge(if (q.done) Icons.Rounded.CheckCircle else Icons.Rounded.Bolt, if (q.done) VitalityGreen else VitalityOrange, 44)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(questLabel(q), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                if (q.done) "Completed" else progressText(q, shownP),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                            MiniBar(shownP.toFloat() / q.target.coerceAtLeast(1), if (q.done) VitalityGreen else VitalityOrange, Modifier.padding(top = 6.dp), height = 5.dp)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text("+${q.xp} XP", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (q.done) VitalityGreen else VitalityAmber)
                    }
                }
            }
            if (state.quests.isEmpty()) {
                Text("No quests yet. Close and reopen the app to receive your first pack.", modifier = Modifier.padding(24.dp), textAlign = TextAlign.Center, color = scheme.onSurfaceVariant)
            }
            VCard(Modifier.padding(horizontal = 16.dp, vertical = 5.dp).fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    VBadge(Icons.Rounded.LocalFireDepartment, VitalityOrange, 44)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Open streak: ${state.openStreak} days", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Best: ${state.bestOpenStreak} days. Open MyView every day to keep it going.", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column {
        Text(value, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
    }
}
