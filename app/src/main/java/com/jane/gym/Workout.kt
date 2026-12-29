package com.jane.gym

import android.app.*
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.*
import androidx.compose.runtime.*
import kotlinx.coroutines.*

enum class Phase { SETUP, WORK, REST, READY, DONE, CARDIO }
data class SetLog(val exercise: Int, val work: Long, var rest: Long = 0)
data class Session(val n: Int, val complex: Boolean, val sets: List<SetLog>, val total: Long,
    val cardio: Long, val exGoal: Int, val setGoal: Int, val restGoal: Int, val exMin: Int)

fun fmt(ms: Long): String = "%02d:%02d".format(ms / 60000, ms / 1000 % 60)

class Workout(private val app: Application) {
    private val nm = app.getSystemService(NotificationManager::class.java)
    private val lock = app.getSystemService(PowerManager::class.java)
        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "gym:rest").apply { setReferenceCounted(false) }
    private var shown = Phase.SETUP
    var exercises by mutableIntStateOf(5)
    var sets by mutableIntStateOf(4)
    var restSec by mutableIntStateOf(90)
    var exMin by mutableIntStateOf(10)
    var withCardio by mutableStateOf(false)
    var complex by mutableStateOf(true)
    var phase by mutableStateOf(Phase.SETUP)
    var ex by mutableIntStateOf(1)
    var set by mutableIntStateOf(1)
    var now by mutableLongStateOf(SystemClock.elapsedRealtime())
    var mark = 0L          // inicio de la serie, descanso o cardio
    var start = 0L         // inicio del entrenamiento
    private var goalEx = 5
    private val logs = mutableListOf<SetLog>()
    val history = mutableStateListOf<Session>()
    val saved = mutableStateListOf<Int>()

    init { MainScope().launch { while (isActive) {
        now = SystemClock.elapsedRealtime()
        if (phase == Phase.REST && now - mark >= restSec * 1000L) { phase = Phase.READY; alert(); nm.notify(2, app.notice("end", "¡DESCANSO TERMINADO!")) }
        sync()
        delay(100)
    } } }

    fun ongoing(): Notification {
        val since = System.currentTimeMillis() - (SystemClock.elapsedRealtime() - mark)
        return when (phase) {
            Phase.WORK -> app.notice("run", "SERIE EN CURSO", since)
            Phase.CARDIO -> app.notice("run", "CARDIO", since)
            Phase.REST -> app.notice("run", "DESCANSO", since + restSec * 1000L, true)
            else -> app.notice("run", "LISTA PARA SEGUIR")
        }
    }

    // Actualiza la notificación y mantiene despierto el CPU durante el descanso
    private fun sync() {
        if (phase == shown) return
        shown = phase
        if (phase == Phase.SETUP) return
        if (phase == Phase.REST) lock.acquire(restSec * 1000L + 5000)
        if (phase != Phase.READY) nm.cancel(2)
        nm.notify(1, ongoing())
    }

    private fun clock() = SystemClock.elapsedRealtime().also { now = it }
    // Evita que un doble toque salte una fase
    private fun tooSoon() = SystemClock.elapsedRealtime() - lastTap < 800
    private var lastTap = 0L

    fun guideMs() = (exMin * 60L - (sets - 1) * restSec) * 1000 / sets

    fun startSet() {
        if (tooSoon()) return
        val t = clock(); lastTap = t
        if (phase == Phase.SETUP) { start = t; ex = 1; set = 1; goalEx = exercises; logs.clear()
            app.startForegroundService(Intent(app, GymService::class.java)) }
        else logs.lastOrNull()?.rest = t - mark
        mark = t; phase = Phase.WORK
    }

    fun endSet() {
        if (tooSoon()) return
        val t = clock(); lastTap = t
        logs.add(SetLog(ex, t - mark)); mark = t
        phase = Phase.REST
        if (!complex || set < sets) set++
        else if (ex < exercises) { ex++; set = 1 }
        else phase = Phase.DONE
    }

    fun extraSet() {
        if (phase == Phase.DONE) phase = Phase.READY else ex--
        set = logs.count { it.exercise == ex } + 1
    }
    fun extraExercise() { exercises++; ex++; set = 1; phase = Phase.READY }

    fun startCardio() {
        val t = clock()
        logs.lastOrNull()?.rest = t - mark
        mark = t; phase = Phase.CARDIO
    }

    fun finish() {
        val t = clock()
        var cardio = 0L
        when (phase) {
            Phase.WORK -> logs.add(SetLog(ex, t - mark))
            Phase.CARDIO -> cardio = t - mark
            else -> logs.lastOrNull()?.rest = t - mark
        }
        history.add(Session(history.size + 1, complex, logs.toList(), t - start, cardio,
            goalEx, sets, restSec, exMin))
        exercises = goalEx; phase = Phase.SETUP
        app.stopService(Intent(app, GymService::class.java))
        nm.cancel(2)
        if (lock.isHeld) lock.release()
    }

    private fun alert() {
        val v = app.getSystemService(Vibrator::class.java)
        v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 600, 200, 600, 200, 600), -1),
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        val tone = ToneGenerator(AudioManager.STREAM_ALARM, 100)
        tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 2000)
        Handler(Looper.getMainLooper()).postDelayed({ tone.release() }, 2500)
    }
}
