package com.example.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.LauncherPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class WakeUpAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val repo = LauncherPreferencesRepository(context.applicationContext)
                val prefs = repo.preferencesFlow.first()
                when (action) {
                    Intent.ACTION_BOOT_COMPLETED -> {
                        if (prefs.wakeUpAlarmEnabled) {
                            WakeUpAlarmScheduler.schedule(
                                context = context.applicationContext,
                                hour = prefs.wakeUpAlarmHour,
                                minute = prefs.wakeUpAlarmMinute,
                            )
                        }
                    }

                    WakeUpAlarmScheduler.ACTION_WAKE_UP_ALARM -> {
                        if (prefs.wakeUpAlarmEnabled) {
                            postAlarmNotification(context.applicationContext)
                            WakeUpAlarmScheduler.schedule(
                                context = context.applicationContext,
                                hour = prefs.wakeUpAlarmHour,
                                minute = prefs.wakeUpAlarmMinute,
                            )
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postAlarmNotification(context: Context) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                WakeUpAlarmScheduler.CHANNEL_ID,
                context.getString(R.string.wake_up_alarm_notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                enableVibration(true)
                setSound(
                    alarmSound,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
            }
            notificationManager.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            WakeUpAlarmScheduler.NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, WakeUpAlarmScheduler.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(context.getString(R.string.wake_up_alarm_notification_title))
            .setContentText(context.getString(R.string.wake_up_alarm_notification_body))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setSound(alarmSound)
            .setContentIntent(contentPendingIntent)
            .build()

        runCatching {
            notificationManager.notify(WakeUpAlarmScheduler.NOTIFICATION_ID, notification)
        }
    }
}
