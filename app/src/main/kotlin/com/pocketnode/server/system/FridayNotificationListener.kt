package com.pocketnode.server.system

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class FridayNotificationListener : NotificationListenerService() {
  override fun onNotificationPosted(sbn: StatusBarNotification?) {
    val pkg = sbn?.packageName ?: return
    if (pkg == packageName) return
    val extras = sbn.notification?.extras
    val title = extras?.getCharSequence("android.title")?.toString()?.take(60) ?: pkg
    thread(isDaemon = true) {
      runCatching {
        val body = JSONObject()
          .put("event_type", "PHONE_NOTIFICATION")
          .put("source", pkg)
          .put("payload", JSONObject().put("title", title).put("package", pkg))
          .toString()
        val conn = (URL("http://127.0.0.1:8000/api/v1/events").openConnection() as HttpURLConnection).apply {
          requestMethod = "POST"
          connectTimeout = 2000
          readTimeout = 2000
          setRequestProperty("Content-Type", "application/json")
          doOutput = true
          outputStream.use { it.write(body.toByteArray()) }
        }
        conn.responseCode
        conn.disconnect()
      }
    }
  }
}
