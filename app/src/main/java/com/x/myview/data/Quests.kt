package com.x.myview.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/** The numbers quests are measured against. Day numbers are today only; the rest only ever grow. */
class QuestMetrics(
    val day: Long,
    val steps: Int,
    val waterMl: Int,
    val habitsDone: Int,
    val reps: Int,
    val runKmToday: Float,
    val moods: Int,
    val focusMin: Int,
    val breaths: Int,
    val weightLogs: Int,
    val sleepLogs: Int,
)

enum class QuestKind(val title: String, val unit: String, val perDay: Boolean, val targets: List<Int>, val route: String) {
    STEPS("Walk", "steps", true, listOf(1000, 2000, 3000), "steps"),
    WATER("Drink water", "ml", true, listOf(300, 500, 750), "tab:3"),
    HABITS("Tick habits", "habits", true, listOf(1, 2), "tab:1"),
    REPS("Do reps", "reps", true, listOf(20, 30, 50), "tab:2"),
    MOVE("Run, walk or ride", "m", true, listOf(500, 1000, 2000), "run"),
    MOOD("Log your mood", "log", false, listOf(1), "mood"),
    FOCUS("Focus", "min", false, listOf(10, 15, 25), "focus"),
    BREATHE("Breathe", "session", false, listOf(1), "breathe"),
    WEIGHT("Log your weight", "log", false, listOf(1), "weight"),
    SLEEP("Log your sleep", "log", false, listOf(1), "sleep"),
}

class Quest(
    val kind: QuestKind,
    val target: Int,
    val xp: Int,
    val baseline: Int,
    val baseDay: Long,
    val done: Boolean,
)

class QuestState(
    val quests: List<Quest> = emptyList(),
    val issuedAt: Long = 0L,
    val bonusXp: Int = 0,
    val totalDone: Int = 0,
    val openStreak: Int = 0,
    val bestOpenStreak: Int = 0,
    /** True from the moment a new pack was issued until the pop-up has been shown. */
    val fresh: Boolean = false,
)

/**
 * A new pack of three quests every 6 hours, handed out when the app is opened. Progress is counted from the
 * moment the pack was issued. Finished quests add bonus XP to the level. Everything stays on the phone.
 */
object QuestStore {
    const val EVERY_MS = 6L * 60 * 60 * 1000
    private const val PREFS = "myview_quests"
    private val _state = MutableStateFlow(QuestState())
    val state: StateFlow<QuestState> = _state.asStateFlow()
    @Volatile private var loaded = false

    @Synchronized
    fun init(ctx: Context) {
        if (loaded) return
        loaded = true
        val p = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _state.value = QuestState(
            quests = decode(p.getString("quests", null)),
            issuedAt = p.getLong("issuedAt", 0L),
            bonusXp = p.getInt("bonusXp", 0),
            totalDone = p.getInt("totalDone", 0),
            openStreak = p.getInt("openStreak", 0),
            bestOpenStreak = p.getInt("bestOpenStreak", 0),
        )
    }

    private fun decode(text: String?): List<Quest> {
        if (text.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(text)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                val kind = QuestKind.values().firstOrNull { it.name == o.optString("k") } ?: return@mapNotNull null
                Quest(kind, o.getInt("t"), o.getInt("x"), o.optInt("b", 0), o.optLong("d", 0L), o.optBoolean("done", false))
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encode(list: List<Quest>): String = JSONArray().also { a ->
        list.forEach {
            a.put(JSONObject().put("k", it.kind.name).put("t", it.target).put("x", it.xp).put("b", it.baseline).put("d", it.baseDay).put("done", it.done))
        }
    }.toString()

    private fun save(ctx: Context, s: QuestState) {
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("quests", encode(s.quests))
            .putLong("issuedAt", s.issuedAt)
            .putInt("bonusXp", s.bonusXp)
            .putInt("totalDone", s.totalDone)
            .putInt("openStreak", s.openStreak)
            .putInt("bestOpenStreak", s.bestOpenStreak)
            .apply()
    }

    /** The current value of one measure, plus the number it is compared against. */
    fun value(kind: QuestKind, m: QuestMetrics): Int = when (kind) {
        QuestKind.STEPS -> m.steps
        QuestKind.WATER -> m.waterMl
        QuestKind.HABITS -> m.habitsDone
        QuestKind.REPS -> m.reps
        QuestKind.MOVE -> (m.runKmToday * 1000f).toInt()
        QuestKind.MOOD -> m.moods
        QuestKind.FOCUS -> m.focusMin
        QuestKind.BREATHE -> m.breaths
        QuestKind.WEIGHT -> m.weightLogs
        QuestKind.SLEEP -> m.sleepLogs
    }

    fun progress(q: Quest, m: QuestMetrics): Int {
        val base = if (q.kind.perDay && q.baseDay != m.day) 0 else q.baseline
        return (value(q.kind, m) - base).coerceIn(0, q.target)
    }

    private fun xpFor(kind: QuestKind, targetIndex: Int): Int = (15 + targetIndex * 10) + if (kind == QuestKind.MOVE) 10 else 0

    private fun newPack(m: QuestMetrics, seed: Long): List<Quest> {
        val rnd = Random(seed)
        return QuestKind.values().toList().shuffled(rnd).take(3).map { kind ->
            val idx = rnd.nextInt(kind.targets.size)
            Quest(kind, kind.targets[idx], xpFor(kind, idx), value(kind, m), m.day, false)
        }
    }

    /**
     * Call once per app start, after the screens have loaded their data. Counts the open streak (days in a row the
     * app was opened) and hands out a new pack if the last one is 6 hours old.
     */
    @Synchronized
    fun onAppOpen(ctx: Context, m: QuestMetrics, now: Long = System.currentTimeMillis()) {
        init(ctx)
        val p = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        var s = _state.value
        val lastOpenDay = p.getLong("lastOpenDay", 0L)
        var streak = s.openStreak
        if (lastOpenDay != m.day) {
            streak = if (lastOpenDay == m.day - 1) streak + 1 else 1
            p.edit().putLong("lastOpenDay", m.day).apply()
        }
        s = QuestState(s.quests, s.issuedAt, s.bonusXp, s.totalDone, streak, maxOf(s.bestOpenStreak, streak), s.fresh)
        if (s.quests.isEmpty() || now - s.issuedAt >= EVERY_MS) {
            s = QuestState(newPack(m, now), now, s.bonusXp, s.totalDone, s.openStreak, s.bestOpenStreak, fresh = true)
        }
        _state.value = s
        save(ctx, s)
    }

    /** Marks quests that reached their target. Returns how many were finished just now. */
    @Synchronized
    fun update(ctx: Context, m: QuestMetrics): Int {
        init(ctx)
        val s = _state.value
        if (s.quests.isEmpty()) return 0
        var gained = 0
        var finished = 0
        val next = s.quests.map { q ->
            if (!q.done && progress(q, m) >= q.target) {
                gained += q.xp
                finished++
                Quest(q.kind, q.target, q.xp, q.baseline, q.baseDay, true)
            } else q
        }
        if (finished == 0) return 0
        val ns = QuestState(next, s.issuedAt, s.bonusXp + gained, s.totalDone + finished, s.openStreak, s.bestOpenStreak, s.fresh)
        _state.value = ns
        save(ctx, ns)
        return finished
    }

    fun markShown() {
        val s = _state.value
        if (s.fresh) _state.value = QuestState(s.quests, s.issuedAt, s.bonusXp, s.totalDone, s.openStreak, s.bestOpenStreak, false)
    }

    /** Milliseconds until the next pack can be handed out (0 = on the next app open). */
    fun nextInMs(now: Long = System.currentTimeMillis()): Long = (_state.value.issuedAt + EVERY_MS - now).coerceAtLeast(0L)

    // ---- backup ----
    fun toJson(ctx: Context): JSONObject {
        init(ctx)
        val s = _state.value
        return JSONObject().put("bonusXp", s.bonusXp).put("totalDone", s.totalDone).put("bestOpenStreak", s.bestOpenStreak)
    }

    @Synchronized
    fun restore(ctx: Context, o: JSONObject) {
        init(ctx)
        val s = _state.value
        val ns = QuestState(
            s.quests, s.issuedAt, o.optInt("bonusXp", s.bonusXp).coerceAtLeast(0), o.optInt("totalDone", s.totalDone).coerceAtLeast(0),
            s.openStreak, maxOf(s.bestOpenStreak, o.optInt("bestOpenStreak", 0)), s.fresh,
        )
        _state.value = ns
        save(ctx, ns)
    }
}
