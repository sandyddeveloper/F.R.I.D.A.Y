package com.pocketnode.server.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.pocketnode.server.ai.AiGatewayClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * Minimalist F.R.I.D.A.Y home & editorial chat experience.
 */
class FridayHomeView(private val ctx: Context) {
  val root: FrameLayout = FrameLayout(ctx)
  private val heroLayer: LinearLayout
  private val chatLayer: LinearLayout
  private val orbView: EmeraldOrbView
  private val chatOrbMini: EmeraldOrbView
  private val footerMetaTv: TextView
  private val chatScroll: ScrollView
  private val chatContent: LinearLayout
  private val chatStatusTv: TextView
  private val etPrompt: EditText
  private val btnSend: Button
  private var sending = false

  private fun dp(v: Int): Int = UiTheme.dp(ctx, v)

  init {
    // 1. HERO ORB SCREEN
    heroLayer = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      gravity = Gravity.CENTER_HORIZONTAL
      setPadding(dp(28), dp(24), dp(28), dp(12))
    }

    heroLayer.addView(TextView(ctx).apply {
      text = "F.R.I.D.A.Y  ·  Santhosh Raj"
      setTextColor(Color.parseColor("#8FA396"))
      textSize = 13f
      gravity = Gravity.CENTER
      letterSpacing = 0.02f
    }, LinearLayout.LayoutParams(
      LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(18) })

    heroLayer.addView(TextView(ctx).apply {
      text = "What can I do for\nyou today?"
      setTextColor(Color.parseColor("#F4F7F5"))
      textSize = 30f
      typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
      gravity = Gravity.CENTER
      setLineSpacing(dp(4).toFloat(), 1.0f)
    }, LinearLayout.LayoutParams(
      LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(10) })

    heroLayer.addView(View(ctx), LinearLayout.LayoutParams(1, 0, 1f))

    orbView = EmeraldOrbView(ctx).apply {
      setOnClickListener { openChat(focusInput = false) }
    }
    heroLayer.addView(orbView, LinearLayout.LayoutParams(dp(256), dp(256)))

    heroLayer.addView(View(ctx), LinearLayout.LayoutParams(1, 0, 1f))

    val keyboardBtn = LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER
      setPadding(dp(18), dp(10), dp(18), dp(10))
      setOnClickListener { openChat(focusInput = true) }
    }
    keyboardBtn.addView(VectorIconView(ctx, IconKind.KEYBOARD, "#9CAEA3"), LinearLayout.LayoutParams(dp(20), dp(20)).apply {
      marginEnd = dp(8)
    })
    keyboardBtn.addView(TextView(ctx).apply {
      text = "Use Keyboard"
      setTextColor(Color.parseColor("#9CAEA3"))
      textSize = 14f
    })
    heroLayer.addView(keyboardBtn)

    footerMetaTv = TextView(ctx).apply {
      text = "Ready  ·  qwen2.5:1.5b  ·  Turbo"
      setTextColor(Color.parseColor("#5F7166"))
      textSize = 12f
      gravity = Gravity.CENTER
    }
    heroLayer.addView(footerMetaTv, LinearLayout.LayoutParams(
      LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(6); bottomMargin = dp(8) })

    // 2. EDITORIAL CHAT COMPOSER
    chatLayer = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      visibility = View.GONE
      setPadding(dp(22), dp(16), dp(22), dp(14))
    }

    val topBar = LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER_VERTICAL
    }
    val btnBack = VectorIconView(ctx, IconKind.BACK, "#E4EDE7").apply {
      setOnClickListener { closeChat() }
    }
    topBar.addView(btnBack, LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(8) })

    chatOrbMini = EmeraldOrbView(ctx)
    topBar.addView(chatOrbMini, LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(10) })

    val titleCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    titleCol.addView(TextView(ctx).apply {
      text = "F.R.I.D.A.Y"
      setTextColor(Color.parseColor("#F4F7F5"))
      textSize = 16f
      typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    })
    chatStatusTv = TextView(ctx).apply {
      text = "Santhosh Raj  ·  Turbo"
      setTextColor(Color.parseColor("#7D8F84"))
      textSize = 12f
    }
    titleCol.addView(chatStatusTv)
    topBar.addView(titleCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    chatLayer.addView(topBar, LinearLayout.LayoutParams(
      LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = dp(14) })

    chatScroll = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false }
    chatContent = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    chatContent.addView(TextView(ctx).apply {
      text = "I am F.R.I.D.A.Y AI, created by Santhosh Raj. How can I help?"
      setTextColor(Color.parseColor("#B5C4BA"))
      textSize = 19f
      setLineSpacing(dp(4).toFloat(), 1.05f)
      setPadding(0, dp(8), 0, dp(16))
    })
    chatScroll.addView(chatContent)
    chatLayer.addView(chatScroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

    etPrompt = EditText(ctx).apply {
      hint = "Message F.R.I.D.A.Y..."
      setHintTextColor(Color.parseColor("#5C6C62"))
      setTextColor(Color.parseColor("#F4F7F5"))
      textSize = 15f
      background = UiTheme.flatCardBg(ctx, "#0B120E", "#1B2C22", 24)
      setPadding(dp(18), dp(14), dp(18), dp(14))
      maxLines = 3
    }
    chatLayer.addView(etPrompt, LinearLayout.LayoutParams(
      LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(10); bottomMargin = dp(10) })

    btnSend = Button(ctx).apply {
      text = "Send"
      isAllCaps = false
      textSize = 15f
      typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
      setTextColor(Color.parseColor("#04120A"))
      background = emeraldPillDrawable(ctx, 28)
      setOnClickListener { sendMessage() }
    }
    chatLayer.addView(btnSend, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(50)))

    root.addView(heroLayer, FrameLayout.LayoutParams(
      FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
    ))
    root.addView(chatLayer, FrameLayout.LayoutParams(
      FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
    ))
  }

  fun openChat(focusInput: Boolean) {
    heroLayer.visibility = View.GONE
    chatLayer.visibility = View.VISIBLE
    if (focusInput) {
      etPrompt.requestFocus()
      etPrompt.post {
        val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showSoftInput(etPrompt, InputMethodManager.SHOW_IMPLICIT)
      }
    }
  }

  fun closeChat() {
    val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
    imm?.hideSoftInputFromWindow(etPrompt.windowToken, 0)
    chatLayer.visibility = View.GONE
    heroLayer.visibility = View.VISIBLE
  }

  fun refreshStatus() {
    thread {
      val m = AiGatewayClient.fetchMetrics()
      root.post {
        if (m != null) {
          val on = m.optBoolean("ollama_online", false)
          val model = m.optString("active_model", "qwen2.5:1.5b")
          val prof = m.optString("speed_profile", "turbo").replaceFirstChar { it.uppercase() }
          val state = if (on) "Ready" else "Starting"
          footerMetaTv.text = "$state  ·  $model  ·  $prof"
          chatStatusTv.text = "Santhosh Raj  ·  $model  ·  $prof"
        }
      }
    }
  }

  private fun appendBubble(text: String, isUser: Boolean, meta: String? = null) {
    chatContent.addView(TextView(ctx).apply {
      this.text = text
      setTextColor(Color.parseColor(if (isUser) "#F4F7F5" else "#B8C7BD"))
      textSize = if (isUser) 18f else 17f
      typeface = if (isUser) Typeface.create("sans-serif-medium", Typeface.BOLD) else Typeface.DEFAULT
      setLineSpacing(dp(3).toFloat(), 1.05f)
      setPadding(0, dp(6), 0, if (meta != null) dp(4) else dp(12))
    })
    if (meta != null) {
      chatContent.addView(TextView(ctx).apply {
        this.text = meta
        setTextColor(Color.parseColor("#34D399"))
        textSize = 11f
        setPadding(0, 0, 0, dp(14))
      })
    }
    chatScroll.post { chatScroll.fullScroll(View.FOCUS_DOWN) }
  }

  private fun sendMessage() {
    if (sending) return
    val prompt = etPrompt.text.toString().trim()
    if (prompt.isEmpty()) return
    etPrompt.setText("")
    appendBubble(prompt, isUser = true)
    sending = true
    btnSend.text = "Thinking..."
    btnSend.isEnabled = false
    orbView.setThinking(true)
    chatOrbMini.setThinking(true)

    thread {
      val result = callLocalFriday(prompt)
      root.post {
        sending = false
        btnSend.text = "Send"
        btnSend.isEnabled = true
        orbView.setThinking(false)
        chatOrbMini.setThinking(false)
        appendBubble(result.first, isUser = false, meta = result.second)
      }
    }
  }

  private fun callLocalFriday(prompt: String): Pair<String, String?> {
    return runCatching {
      val keysRes = AiGatewayClient.fetchKeys()
      val arr = keysRes?.optJSONArray("keys")
      var keyVal = ""
      if (arr != null) {
        for (i in 0 until arr.length()) {
          val k = arr.getJSONObject(i)
          if (k.optInt("is_active", 1) == 1) {
            keyVal = k.optString("key_value", "")
            break
          }
        }
      }
      if (keyVal.isEmpty()) {
        keyVal = AiGatewayClient.createKey("Phone UI")?.optJSONObject("key")?.optString("key_value", "") ?: ""
      }

      val conn = (URL("http://127.0.0.1:8000/v1/chat/completions").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 5000
        readTimeout = 90_000
        doOutput = true
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("Authorization", "Bearer $keyVal")
      }
      val payload = JSONObject().apply {
        put("model", "F.R.I.D.A.Y")
        put("stream", false)
        put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
      }
      OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }
      val code = conn.responseCode
      val stream = if (code in 200..299) conn.inputStream else conn.errorStream
      val raw = stream?.bufferedReader()?.readText().orEmpty()
      if (code !in 200..299) {
        return "Gateway error ($code): $raw" to null
      }
      val json = JSONObject(raw)
      val reply = json.optJSONArray("choices")?.optJSONObject(0)
        ?.optJSONObject("message")?.optString("content", "")
        ?.ifBlank { "No response" } ?: "No response"
      val perf = json.optJSONObject("perf")
      val meta = if (perf != null) {
        val sec = perf.optDouble("latency_ms", 0.0) / 1000.0
        val tps = perf.optDouble("tok_per_sec", 0.0)
        "${String.format("%.2fs", sec)}  ·  $tps tok/s"
      } else null
      reply to meta
    }.getOrElse { e ->
      "Error: ${e.message ?: "Unable to reach F.R.I.D.A.Y Engine"}" to null
    }
  }
}
