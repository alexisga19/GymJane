package com.jane.gym

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

// El estado vive mientras viva el proceso, no solo la pantalla
class GymApp : Application() {
    val workout by lazy { Workout(this) }
    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("run", "Entrenamiento en curso", NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel("end", "Fin del descanso", NotificationManager.IMPORTANCE_HIGH)
            .apply { setSound(null, null) })
    }
}

fun Context.notice(channel: String, title: String, at: Long? = null, down: Boolean = false): Notification {
    val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    return Notification.Builder(this, channel)
        .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
        .setContentTitle(title).setContentText("Toca para volver").setContentIntent(open)
        .setShowWhen(at != null).setWhen(at ?: 0L).setUsesChronometer(at != null).setChronometerCountDown(down)
        .setOngoing(channel == "run").setAutoCancel(channel == "end").setOnlyAlertOnce(true)
        .build()
}

class GymService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val n = (application as GymApp).workout.ongoing()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)
        return START_NOT_STICKY
    }
}
