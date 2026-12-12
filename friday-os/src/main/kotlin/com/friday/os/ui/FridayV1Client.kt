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

  fun request(
    ctx: Context,
    method: String,
    path: String,
    body: JSONObject? = null,
    onDone: (JSONObject?) -> Unit
  ) {
    thread(isDaemon = true) {
      val (base, key) = serverBase(ctx)
      val res = runCatching {
        val conn = (URL("$base$path").openConnection() as HttpURLConnection).apply {
          requestMethod = method
          connectTimeout = 4000
          readTimeout = 25000
          setRequestProperty("Content-Type", "application/json")
          if (key.isNotEmpty()) {
            setRequestProperty("X-Server-Token", key)
            setRequestProperty("Authorization", "Bearer $key")
          }
          if (body != null && (method == "POST" || method == "PUT")) {
            doOutput = true
            outputStream.use { it.write(body.toString().toByteArray()) }
          }
        }
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: "{}"
        conn.disconnect()
        JSONObject(text)
      }.getOrNull()
      mainHandler.post { onDone(res) }
    }
  }

  fun buildHeader(ctx: Context, title: String, onBack: () -> Unit, rightLabel: String? = null, onRight: (() -> Unit)? = null): LinearLayout {
    val dp = { v: Int -> FridayOsTheme.dp(ctx, v) }
    return LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER_VERTICAL
      setPadding(0, dp(4), 0, dp(14))
      addView(FrameLayout(ctx).apply {
        background = FridayOsTheme.circle(ctx, FridayOsTheme.WHITE)
        setOnClickListener { onBack() }
        addView(OsIconView(ctx, OsIcon.BACK, FridayOsTheme.BLACK), FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER))
      }, LinearLayout.LayoutParams(dp(46), dp(46)))

      addView(TextView(ctx).apply {
        text = title; textSize = 21f; typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.parseColor(FridayOsTheme.WHITE)); gravity = Gravity.CENTER
      }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

      if (rightLabel != null && onRight != null) {
        addView(TextView(ctx).apply {
          text = rightLabel; textSize = 13f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
          setTextColor(Color.parseColor(FridayOsTheme.BLACK))
          background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 20)
          setPadding(dp(16), dp(10), dp(16), dp(10))
          minHeight = dp(44)
          setOnClickListener { onRight() }
        })
      } else {
        addView(TextView(ctx), LinearLayout.LayoutParams(dp(46), dp(46)))
      }
    }
  }

  fun emptyStateCard(ctx: Context, title: String, subtitle: String, actionLabel: String? = null, onAction: (() -> Unit)? = null): LinearLayout {
    val dp = { v: Int -> FridayOsTheme.dp(ctx, v) }
    return LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      gravity = Gravity.CENTER_HORIZONTAL
      background = FridayOsTheme.pill(ctx, "#18181F", 22, "#2D2D38")
      setPadding(dp(22), dp(26), dp(22), dp(26))
      addView(TextView(ctx).apply {
        text = title; textSize = 17f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        setTextColor(Color.parseColor(FridayOsTheme.WHITE))
      })
      addView(TextView(ctx).apply {
        text = subtitle; textSize = 14f; gravity = Gravity.CENTER
        setTextColor(Color.parseColor("#A1A1AA"))
        setPadding(0, dp(8), 0, if (actionLabel != null) dp(16) else 0)
      })
      if (actionLabel != null && onAction != null) {
        addView(TextView(ctx).apply {
          text = actionLabel; textSize = 14f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
          setTextColor(Color.parseColor(FridayOsTheme.BLACK))
          background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 20)
          setPadding(dp(20), dp(12), dp(20), dp(12))
          minHeight = dp(46)
          setOnClickListener { onAction() }
        })
      }
    }
  }
}
