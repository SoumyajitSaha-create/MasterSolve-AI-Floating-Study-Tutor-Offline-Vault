package com.example.util

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PomodoroState(
    val isRunning: Boolean = false,
    val isBreak: Boolean = false,
    val workMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val remainingSeconds: Int = 25 * 60,
    val completedSessions: Int = 0
) {
    val formattedTime: String
        get() {
            val mins = remainingSeconds / 60
            val secs = remainingSeconds % 60
            return String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
        }

    val compactBubbleBadge: String
        get() = "${(remainingSeconds + 59) / 60}m"
}

class PomodoroTimerEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickerJob: Job? = null

    private val _state = MutableStateFlow(PomodoroState())
    val state: StateFlow<PomodoroState> = _state.asStateFlow()

    fun configurePreset(workMinutes: Int, breakMinutes: Int) {
        tickerJob?.cancel()
        _state.value = PomodoroState(
            isRunning = false,
            isBreak = false,
            workMinutes = workMinutes,
            breakMinutes = breakMinutes,
            remainingSeconds = workMinutes * 60,
            completedSessions = _state.value.completedSessions
        )
    }

    fun toggleStartPause() {
        if (_state.value.isRunning) {
            pause()
        } else {
            start()
        }
    }

    fun start() {
        if (_state.value.isRunning) return
        _state.value = _state.value.copy(isRunning = true)
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (_state.value.isRunning) {
                delay(1000L)
                val curr = _state.value
                if (!curr.isRunning) break
                if (curr.remainingSeconds > 1) {
                    _state.value = curr.copy(remainingSeconds = curr.remainingSeconds - 1)
                } else {
                    val nextIsBreak = !curr.isBreak
                    val nextSeconds = if (nextIsBreak) curr.breakMinutes * 60 else curr.workMinutes * 60
                    val nextCompleted = if (!curr.isBreak) curr.completedSessions + 1 else curr.completedSessions
                    _state.value = curr.copy(
                        isBreak = nextIsBreak,
                        remainingSeconds = nextSeconds,
                        completedSessions = nextCompleted
                    )
                }
            }
        }
    }

    fun pause() {
        tickerJob?.cancel()
        _state.value = _state.value.copy(isRunning = false)
    }

    fun reset() {
        tickerJob?.cancel()
        val curr = _state.value
        _state.value = curr.copy(
            isRunning = false,
            isBreak = false,
            remainingSeconds = curr.workMinutes * 60
        )
    }
}
