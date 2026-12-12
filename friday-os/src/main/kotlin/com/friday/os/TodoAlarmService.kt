package com.friday.os

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat

/**
 * Foreground alarm service that loops alarm audio (USAGE_ALARM, plays even in Silent mode)
 * and continuous vibration until the user taps Stop or Snooze 10m.
 */
class TodoAlarmService : Service() {
  private var player: MediaPlayer? = null
  private var vibrator: Vibrator? = null

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    val action = intent?.action.orEmpty()
    if (action == ACTION_STOP) {
      stopAlarmAndSelf()
      return START_NOT_STICKY
    }

    val id = intent?.getStringExtra("todo_id").orEmpty()
    val title = intent?.getStringExtra("todo_title").orEmpty().ifEmpty { "Scheduled task due" }
    val priority = intent?.getStringExtra("todo_priority").orEmpty().ifEmpty { "high" }

    ensureChannel(this)

    val openPi = PendingIntent.getActivity(
      this, 101,
      Intent(this, MainActivity::class.java).apply {
        this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra("open_tool", "todo")
      },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val stopPi = PendingIntent.getBroadcast(
      this, 102,
      Intent(this, TodoAlertReceiver::class.java).apply {
        this.action = TodoAlertReceiver.ACTION_STOP_ALARM
        putExtra("todo_id", id)
      },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val snoozePi = PendingIntent.getBroadcast(
      this, 103,
      Intent(this, TodoAlertReceiver::class.java).apply {
        this.action = TodoAlertReceiver.ACTION_SNOOZE_ALARM
        putExtra("todo_id", id)
        putExtra("todo_title", title)
        putExtra("todo_priority", priority)
      },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val notif = NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
      .setContentTitle("FRIDAY OS ALARM · ${priority.uppercase()}")
      .setContentText(title)
      .setPriority(NotificationCompat.PRIORITY_MAX)
      .setCategory(NotificationCompat.CATEGORY_ALARM)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setOngoing(true)
      .setAutoCancel(false)
      .setContentIntent(openPi)
      .addAction(0, "Stop", stopPi)
      .addAction(0, "Snooze 10m", snoozePi)
      .build()

    startForeground(NOTIF_ID, notif)
    startAlarmAudioAndVibration()
    return START_STICKY
  }

  private fun startAlarmAudioAndVibration() {
    stopMediaAndVib()
    runCatching {
      val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
      player = MediaPlayer().apply {
        setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        )
        setDataSource(this@TodoAlarmService, uri)
        isLooping = true
        prepare()
        start()
      }
    }

    runCatching {
      val pattern = longArrayOf(0L, 500L, 300L, 500L)
      val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
      } else {
        @Suppress("DEPRECATION")
        getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
      }
      vibrator = vib
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val attr = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
        @Suppress("DEPRECATION")
        vib.vibrate(VibrationEffect.createWaveform(pattern, 0), attr)
      } else {
        @Suppress("DEPRECATION")
        vib.vibrate(pattern, 0)
      }
    }
  }

  private fun stopMediaAndVib() {
    runCatching { player?.stop() }
    runCatching { player?.release() }
    player = null
    runCatching { vibrator?.cancel() }
    vibrator = null
  }

  private fun stopAlarmAndSelf() {
    stopMediaAndVib()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) stopForeground(STOP_FOREGROUND_REMOVE)
    else @Suppress("DEPRECATION") stopForeground(true)
    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    nm.cancel(NOTIF_ID)
    stopSelf()
  }

  override fun onDestroy() {
    stopMediaAndVib()
    super.onDestroy()
  }

  companion object {
    const val CHANNEL_ID = "friday_os_todo_alarm_v3"
    const val NOTIF_ID = 9042
    const val ACTION_STOP = "com.friday.os.STOP_TODO_ALARM"

    fun ensureChannel(ctx: Context) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val ch = NotificationChannel(CHANNEL_ID, "Friday OS Task Alarms", NotificationManager.IMPORTANCE_HIGH).apply {
          description = "Continuous alarm alerts for due To-Do tasks"
          setSound(null, null) // Sound handled by MediaPlayer USAGE_ALARM for silent-mode bypass
          enableVibration(false) // Continuous vibration handled by Vibrator USAGE_ALARM
          enableLights(true)
          lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(ch)
      }
    }

    fun stop(ctx: Context) {
      ctx.stopService(Intent(ctx, TodoAlarmService::class.java))
      val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      nm.cancel(NOTIF_ID)
    }
  }
}
