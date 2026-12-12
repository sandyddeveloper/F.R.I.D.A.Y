package com.friday.os

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * Schedules and handles To-Do alarms, launching TodoAlarmService for continuous sound/vibration
 * and handling Stop / Snooze 10m actions directly from the notification.
 */
class TodoAlertReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val id = intent.getStringExtra("todo_id").orEmpty()
    val title = intent.getStringExtra("todo_title").orEmpty().ifEmpty { "Scheduled task due" }
    val priority = intent.getStringExtra("todo_priority").orEmpty().ifEmpty { "high" }

    when (intent.action) {
      ACTION_STOP_ALARM -> {
        TodoAlarmService.stop(context)
      }
      ACTION_SNOOZE_ALARM -> {
        TodoAlarmService.stop(context)
        val nextMs = System.currentTimeMillis() + 10 * 60_000L
        if (id.isNotEmpty()) {
          scheduleAlert(context, id, title, priority, nextMs)
          updateServerSnooze(context, id, nextMs)
        }
      }
      else -> {
        showNotification(context, id, title, priority)
      }
    }
  }

  private fun updateServerSnooze(ctx: Context, id: String, nextMs: Long) {
    val prefs = ctx.getSharedPreferences("friday_os_prefs", Context.MODE_PRIVATE)
    val hostRaw = prefs.getString("server_host", "127.0.0.1:8765")?.trim().orEmpty().ifEmpty { "127.0.0.1:8765" }
    val base = if (hostRaw.startsWith("http")) hostRaw.trimEnd('/') else "http://$hostRaw"
    val key = prefs.getString("server_key", "")?.trim().orEmpty()
    thread {
      runCatching {
        val c = (URL("$base/api/todos/$id").openConnection() as HttpURLConnection).apply {
          requestMethod = "PATCH"; connectTimeout = 2500; readTimeout = 3000; doOutput = true
          setRequestProperty("Content-Type", "application/json")
          if (key.isNotEmpty()) {
            setRequestProperty("X-Server-Token", key)
            setRequestProperty("Authorization", "Bearer $key")
          }
        }
        OutputStreamWriter(c.outputStream, Charsets.UTF_8).use {
          it.write(JSONObject().put("remindAt", nextMs).toString())
        }
        c.responseCode
      }
    }
  }

  companion object {
    const val ACTION_STOP_ALARM = "com.friday.os.ACTION_STOP_ALARM"
    const val ACTION_SNOOZE_ALARM = "com.friday.os.ACTION_SNOOZE_ALARM"

    fun ensureChannel(ctx: Context) {
      TodoAlarmService.ensureChannel(ctx)
    }

    fun showNotification(ctx: Context, todoId: String, title: String, priority: String) {
      val svcIntent = Intent(ctx, TodoAlarmService::class.java).apply {
        putExtra("todo_id", todoId)
        putExtra("todo_title", title)
        putExtra("todo_priority", priority)
      }
      ContextCompat.startForegroundService(ctx, svcIntent)
    }

    fun scheduleAlert(ctx: Context, todoId: String, title: String, priority: String, triggerAtMs: Long) {
      if (triggerAtMs <= System.currentTimeMillis()) return
      val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
      val intent = Intent(ctx, TodoAlertReceiver::class.java).apply {
        putExtra("todo_id", todoId)
        putExtra("todo_title", title)
        putExtra("todo_priority", priority)
      }
      val pi = PendingIntent.getBroadcast(
        ctx, todoId.hashCode(), intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
      runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
          am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
        } else {
          am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
        }
      }.onFailure {
        runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi) }
      }
    }

    fun cancelAlert(ctx: Context, todoId: String) {
      val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
      val pi = PendingIntent.getBroadcast(
        ctx, todoId.hashCode(), Intent(ctx, TodoAlertReceiver::class.java),
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
      )
      if (pi != null) am.cancel(pi)
    }
  }
}
