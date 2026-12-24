package com.example.playback

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SleepTimer(
    private val scope: CoroutineScope,
    private val onFadeMultiplier: (Float) -> Unit,
    private val onTimerFinished: () -> Unit,
) {
    private var job: Job? = null

    private val _selectedMinutes = MutableStateFlow(0)
    val selectedMinutes: StateFlow<Int> = _selectedMinutes.asStateFlow()

    private val _remainingSeconds = MutableStateFlow(0)
    val remainingSeconds: StateFlow<Int> = _remainingSeconds.asStateFlow()

    fun setMinutes(minutes: Int) {
        job?.cancel()
        job = null
        onFadeMultiplier(1f)

        val safe = minutes.coerceAtLeast(0)
        _selectedMinutes.value = safe
        if (safe == 0) {
            _remainingSeconds.value = 0
            return
        }

        val totalSecs = safe * 60
        _remainingSeconds.value = totalSecs
        job = scope.launch {
            var remaining = totalSecs
            while (remaining > 0) {
                delay(1000L)
                remaining -= 1
                _remainingSeconds.value = remaining
                if (remaining in 1..FADE_WINDOW_SECS) {
                    val stepStart = remaining.toFloat() / FADE_WINDOW_SECS.toFloat()
                    onFadeMultiplier(stepStart.coerceIn(0f, 1f))
                }
            }
            onFadeMultiplier(0f)
            onTimerFinished()
            _selectedMinutes.value = 0
            _remainingSeconds.value = 0
            delay(250L)
            onFadeMultiplier(1f)
        }
    }

    fun cancel() {
        setMinutes(0)
    }

    private companion object {
        const val FADE_WINDOW_SECS = 5
    }
}
