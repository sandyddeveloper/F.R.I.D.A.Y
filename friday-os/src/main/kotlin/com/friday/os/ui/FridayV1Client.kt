package com.friday.os.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * Shared HTTP client & Neo-Brutalist mobile UI helpers for F.R.I.D.A.Y. v1 APIs.
 */
object FridayV1Client {
  private val mainHandler = Handler(Looper.getMainLooper())

  fun serverBase(ctx: Context): Pair<String, String> {
    val prefs = ctx.getSharedPreferences("friday_os_prefs", Context.MODE_PRIVATE)
    val hostRaw = prefs.getString("server_host", "127.0.0.1:8765")?.trim().orEmpty().ifEmpty { "127.0.0.1:8765" }
    val base = if (hostRaw.startsWith("http")) hostRaw.trimEnd('/') else "http://$hostRaw"
    val key = prefs.getString("server_key", "")?.trim().orEmpty()
    return base to key
  }

  fun requestJson(
    method: String,
    urlStr: String,
    body: JSONObject? = null,
    headers: Map<String, String> = emptyMap(),
    connectTimeoutMs: Int = 2500,
    readTimeoutMs: Int = 4000,
    includeErrorStream: Boolean = false
  ): JSONObject? = runCatching {
    val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
      requestMethod = method
      connectTimeout = connectTimeoutMs
      readTimeout = readTimeoutMs
      headers.forEach { (k, v) -> if (v.isNotEmpty()) setRequestProperty(k, v) }
      if (body != null) {
        doOutput = true
        setRequestProperty("Content-Type", "application/json")
      }
    }
    try {
      if (body != null) {
        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
      }
      val ok = conn.responseCode in 200..299
      val stream = if (ok) conn.inputStream else if (includeErrorStream) conn.errorStream else null
      val text = stream?.bufferedReader()?.use { it.readText() } ?: return@runCatching null
      JSONObject(text)
    } finally {
      conn.disconnect()
    }
  }.getOrNull()

  fun request(
    ctx: Context,
    method: String,
    path: String,
    body: JSONObject? = null,
    onDone: (JSONObject?) -> Unit
  ) {
    thread(isDaemon = true) {
      val (base, key) = serverBase(ctx)
      val hdrs = if (key.isNotEmpty()) mapOf("X-Server-Token" to key, "Authorization" to "Bearer $key") else emptyMap()
      val res = requestJson(
        method = method,
        urlStr = "$base$path",
        body = body,
        headers = hdrs,
        connectTimeoutMs = 4000,
        readTimeoutMs = 25000,
        includeErrorStream = true
      )
      mainHandler.post { onDone(res) }
    }
  }

  fun buildHeader(ctx: Context, title: String, onBack: () -> Unit, rightLabel: String? = null, onRight: (() -> Unit)? = null): LinearLayout {
    val dp = { v: Int -> FridayOsTheme.dp(ctx, v) }
    return LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER_VERTICAL
      setPadding(0, dp(4), 0, dp(14))
      addView(FridayOsMotion.pressable(FrameLayout(ctx).apply {
        background = FridayOsTheme.glassPill(ctx, 99)
        setOnClickListener { onBack() }
        addView(OsIconView(ctx, OsIcon.BACK, FridayOsTheme.TEXT_PRIMARY), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
      }), LinearLayout.LayoutParams(dp(42), dp(42)))

      addView(TextView(ctx).apply {
        text = title; textSize = 18f; typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.parseColor(FridayOsTheme.TEXT_PRIMARY)); gravity = Gravity.CENTER
      }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

      if (rightLabel != null && onRight != null) {
        addView(FridayOsMotion.pressable(TextView(ctx).apply {
          text = rightLabel; textSize = 12f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
          setTextColor(Color.parseColor(FridayOsTheme.ON_EMERALD))
          background = FridayOsTheme.emeraldPill(ctx, 99)
          setPadding(dp(14), dp(8), dp(14), dp(8))
          minHeight = dp(40)
          setOnClickListener { onRight() }
        }))
      } else {
        addView(TextView(ctx), LinearLayout.LayoutParams(dp(42), dp(42)))
      }
    }
  }

  fun emptyStateCard(ctx: Context, title: String, subtitle: String, actionLabel: String? = null, onAction: (() -> Unit)? = null): LinearLayout {
    val dp = { v: Int -> FridayOsTheme.dp(ctx, v) }
    return LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      gravity = Gravity.CENTER_HORIZONTAL
      background = FridayOsTheme.glassCard(ctx, 16)
      setPadding(dp(22), dp(26), dp(22), dp(26))
      addView(TextView(ctx).apply {
        text = title; textSize = 17f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        setTextColor(Color.parseColor(FridayOsTheme.TEXT_PRIMARY))
      })
      addView(TextView(ctx).apply {
        text = subtitle; textSize = 14f; gravity = Gravity.CENTER
        setTextColor(Color.parseColor(FridayOsTheme.TEXT_SECONDARY))
        setPadding(0, dp(8), 0, if (actionLabel != null) dp(16) else 0)
      })
      if (actionLabel != null && onAction != null) {
        addView(FridayOsMotion.pressable(TextView(ctx).apply {
          text = actionLabel; textSize = 14f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
          setTextColor(Color.parseColor(FridayOsTheme.ON_EMERALD))
          background = FridayOsTheme.emeraldPill(ctx, 99)
          setPadding(dp(20), dp(12), dp(20), dp(12))
          minHeight = dp(44)
          setOnClickListener { onAction() }
        }))
      }
    }
  }
}
