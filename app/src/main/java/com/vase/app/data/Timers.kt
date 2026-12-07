package com.vase.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.time.LocalDate

object Timers {
    lateinit var doom: DoomTimer
        private set
    lateinit var action: ActionTimer
        private set

    /** Bumped on every start/stop so the UI refreshes instantly instead of on the next tick. */
    var lastChange by mutableLongStateOf(0L)
        private set

    fun init(context: Context) {
        val prefs = context.getSharedPreferences("vase_timers", Context.MODE_PRIVATE)
        doom = DoomTimer(prefs)
        action = ActionTimer(prefs)
    }

    private fun touch() {
        lastChange = System.currentTimeMillis()
    }

    fun startDoom() { doom.start(System.currentTimeMillis()); touch() }
    fun stopDoom() { doom.stop(); touch() }
    fun startAction() { action.start(System.currentTimeMillis()); touch() }
    fun pauseAction() { action.pause(System.currentTimeMillis()); touch() }
}

private fun today(): String = LocalDate.now().toString()

/**
 * Doom mode: one continuous hour per day. Once started it runs on wall-clock time
 * (leaving the app doesn't pause it). When the hour is up, or it's stopped early,
 * it stays locked until midnight.
 */
class DoomTimer(private val prefs: SharedPreferences) {

    sealed interface State {
        data object Ready : State
        data class Running(val remainingMs: Long) : State
        data object Locked : State
    }

    private fun normalize(now: Long) {
        if (prefs.getString(K_DAY, null) == today()) return
        val start = prefs.getLong(K_START, 0L)
        val stopped = prefs.getBoolean(K_STOPPED, false)
        // A session that started before midnight is allowed to finish its hour.
        val stillRunning = start != 0L && !stopped && now < start + SESSION_MS
        if (stillRunning) return
        prefs.edit()
            .putString(K_DAY, today())
            .putLong(K_START, 0L)
            .putBoolean(K_STOPPED, false)
            .apply()
    }

    fun state(now: Long): State {
        normalize(now)
        val start = prefs.getLong(K_START, 0L)
        val stopped = prefs.getBoolean(K_STOPPED, false)
        return when {
            start == 0L -> State.Ready
            stopped || now >= start + SESSION_MS -> State.Locked
            else -> State.Running(start + SESSION_MS - now)
        }
    }

    fun start(now: Long) {
        normalize(now)
        if (prefs.getLong(K_START, 0L) == 0L) {
            prefs.edit().putString(K_DAY, today()).putLong(K_START, now).putBoolean(K_STOPPED, false).apply()
        }
    }

    fun stop() {
        prefs.edit().putBoolean(K_STOPPED, true).apply()
    }

    companion object {
        const val SESSION_MS = 60L * 60L * 1000L
        private const val K_DAY = "doom_day"
        private const val K_START = "doom_start"
        private const val K_STOPPED = "doom_stopped"
    }
}

/**
 * Action mode: a count-up timer with a daily goal of one hour. It never locks;
 * it can be paused and resumed as often as needed. Daily totals are kept for the streak.
 */
class ActionTimer(private val prefs: SharedPreferences) {

    private fun history(): JSONObject =
        runCatching { JSONObject(prefs.getString(K_HISTORY, null) ?: "{}") }.getOrElse { JSONObject() }

    private fun normalize(now: Long) {
        val day = prefs.getString(K_DAY, null)
        val t = today()
        if (day == t) return
        val runningSince = prefs.getLong(K_RUNNING, 0L)
        val elapsed = if (runningSince != 0L) (now - runningSince).coerceAtLeast(0L) else 0L
        val total = prefs.getLong(K_ACCUM, 0L) + elapsed
        val h = history()
        if (day != null && total > 0L) h.put(day, total)
        prefs.edit()
            .putString(K_DAY, t)
            .putLong(K_ACCUM, 0L)
            .putLong(K_RUNNING, if (runningSince != 0L) now else 0L)
            .putString(K_HISTORY, h.toString())
            .apply()
    }

    fun todayMs(now: Long): Long {
        normalize(now)
        val runningSince = prefs.getLong(K_RUNNING, 0L)
        val elapsed = if (runningSince != 0L) (now - runningSince).coerceAtLeast(0L) else 0L
        return prefs.getLong(K_ACCUM, 0L) + elapsed
    }

    fun isRunning(now: Long): Boolean {
        normalize(now)
        return prefs.getLong(K_RUNNING, 0L) != 0L
    }

    fun start(now: Long) {
        normalize(now)
        if (prefs.getLong(K_RUNNING, 0L) == 0L) prefs.edit().putLong(K_RUNNING, now).apply()
    }

    fun pause(now: Long) {
        normalize(now)
        val runningSince = prefs.getLong(K_RUNNING, 0L)
        if (runningSince == 0L) return
        val total = prefs.getLong(K_ACCUM, 0L) + (now - runningSince).coerceAtLeast(0L)
        val h = history()
        h.put(today(), total)
        prefs.edit()
            .putLong(K_ACCUM, total)
            .putLong(K_RUNNING, 0L)
            .putString(K_HISTORY, h.toString())
            .apply()
    }

    /** Consecutive days (ending today, or yesterday if today's goal isn't reached yet) with a full hour. */
    fun streak(now: Long): Int {
        val h = history()
        var count = if (todayMs(now) >= GOAL_MS) 1 else 0
        var day = LocalDate.now().minusDays(1)
        while (h.optLong(day.toString(), 0L) >= GOAL_MS) {
            count++
            day = day.minusDays(1)
        }
        return count
    }

    companion object {
        const val GOAL_MS = 60L * 60L * 1000L
        private const val K_DAY = "action_day"
        private const val K_ACCUM = "action_accum"
        private const val K_RUNNING = "action_running_since"
        private const val K_HISTORY = "action_history"
    }
}
