package com.friday.os.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject
import java.util.Locale

/**
 * Human-friendly F.I.R.D.A.Y. AI Hub: Spacious chat, voice mic, TTS toggle, and clean action tags.
 */
class AiHubView(
  private val ctx: Context,
  private val onBack: () -> Unit,
  private val onLaunchVoice: (Intent) -> Unit
) {
  private val dp = { v: Int -> FridayOsTheme.dp(ctx, v) }
  val root = LinearLayout(ctx).apply {
    orientation = LinearLayout.VERTICAL
    setBackgroundColor(Color.parseColor(FridayOsTheme.BLACK))
    setPadding(dp(20), dp(12), dp(20), dp(14))
    visibility = View.GONE
  }

  private val chatCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
  private val scroll = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false }
  private val inputEt = EditText(ctx).apply {
    hint = "Message F.I.R.D.A.Y..."
    setHintTextColor(Color.parseColor("#888894"))
    setTextColor(Color.parseColor(FridayOsTheme.WHITE))
    textSize = 15f
    background = FridayOsTheme.pill(ctx, "#1E1E26", 24, "#343440")
    setPadding(dp(18), dp(13), dp(18), dp(13))
    minHeight = dp(50)
  }
  private val statusPill = TextView(ctx).apply {
    text = "F.I.R.D.A.Y. • Online"
    textSize = 13f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
    setTextColor(Color.parseColor(FridayOsTheme.BLACK))
    background = FridayOsTheme.pill(ctx, FridayOsTheme.VIOLET, 18)
    setPadding(dp(14), dp(9), dp(14), dp(9))
    minHeight = dp(40)
  }

  private var speakReplies = true
  private var tts: TextToSpeech? = null

  init {
    tts = TextToSpeech(ctx) { status ->
      if (status == TextToSpeech.SUCCESS) tts?.language = Locale.getDefault()
    }

    val voiceBtnLabel = TextView(ctx).apply {
      text = "Voice ON"
      textSize = 13f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
      setTextColor(Color.parseColor(FridayOsTheme.BLACK))
      background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 18)
      setPadding(dp(14), dp(9), dp(14), dp(9))
      minHeight = dp(40)
    }
    voiceBtnLabel.setOnClickListener {
      speakReplies = !speakReplies
      voiceBtnLabel.text = if (speakReplies) "Voice ON" else "Voice OFF"
    }

    root.addView(FridayV1Client.buildHeader(ctx, "AI Hub", onBack, "Clear") { loadHistory() })
    val topRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    topRow.addView(statusPill, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    topRow.addView(voiceBtnLabel, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(10) })
    root.addView(topRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })

    // Spacious horizontal quick-action chips
    val chipScroll = HorizontalScrollView(ctx).apply { isHorizontalScrollBarEnabled = false }
    val chips = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    listOf(
      "Daily Briefing" to "What needs my attention today?",
      "Log ₹250 Lunch" to "Spent 250 on lunch",
      "Save a Note" to "Remember Friday Server uses SQLite FTS5",
      "Evening Mode" to "Start evening mode"
    ).forEachIndexed { idx, (label, prompt) ->
      val chip = TextView(ctx).apply {
        text = label; textSize = 13f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        setTextColor(Color.parseColor(FridayOsTheme.LIME))
        background = FridayOsTheme.pill(ctx, "#1B1B22", 18, "#32323D")
        setPadding(dp(16), dp(10), dp(16), dp(10))
        minHeight = dp(42)
        setOnClickListener { sendMessage(prompt) }
      }
      chips.addView(chip, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
        if (idx > 0) leftMargin = dp(8)
      })
    }
    chipScroll.addView(chips)
    root.addView(chipScroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })

    scroll.addView(chatCol)
    root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

    val inputRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(12), 0, dp(4)) }
    inputRow.addView(inputEt, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    val micBtn = TextView(ctx).apply {
      text = "Mic"; textSize = 14f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
      setTextColor(Color.parseColor(FridayOsTheme.BLACK))
      background = FridayOsTheme.pill(ctx, FridayOsTheme.VIOLET, 22)
      setPadding(dp(16), dp(13), dp(16), dp(13))
      minHeight = dp(50)
      setOnClickListener {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
          putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
          putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to F.I.R.D.A.Y.")
        }
        onLaunchVoice(intent)
      }
    }
    val sendBtn = TextView(ctx).apply {
      text = "Send"; textSize = 14f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
      setTextColor(Color.parseColor(FridayOsTheme.BLACK))
      background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 22)
      setPadding(dp(18), dp(13), dp(18), dp(13))
      minHeight = dp(50)
      setOnClickListener {
        val msg = inputEt.text.toString().trim()
        if (msg.isNotEmpty()) { inputEt.setText(""); sendMessage(msg) }
      }
    }
    inputRow.addView(micBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(8) })
    inputRow.addView(sendBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(8) })
    root.addView(inputRow)
  }

  fun open() {
    root.visibility = View.VISIBLE
    root.bringToFront()
    loadHistory()
  }

  fun onVoiceResult(resultCode: Int, data: Intent?) {
    if (resultCode != Activity.RESULT_OK) return
    val text = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim().orEmpty()
    if (text.isNotEmpty()) sendMessage(text)
  }

  fun destroy() { tts?.shutdown() }

  private fun loadHistory() {
    FridayV1Client.request(ctx, "GET", "/api/v1/chat/history") { res ->
      chatCol.removeAllViews()
      val arr = res?.optJSONArray("messages")
      if (arr == null || arr.length() == 0) {
        addBubble("assistant", "Hi! I'm F.I.R.D.A.Y. Tap a quick chip above or type anything — log an expense, save a note, check workouts, or control your home.", null)
        return@request
      }
      for (i in 0 until arr.length()) {
        val m = arr.getJSONObject(i)
        val trace = runCatching { JSONObject(m.optString("trace_json", "{}")) }.getOrNull()
        addBubble(m.optString("role", "assistant"), m.optString("content", ""), trace)
      }
      scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }
  }

  private fun sendMessage(text: String) {
    addBubble("user", text, null)
    statusPill.text = "Thinking..."
    scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    FridayV1Client.request(ctx, "POST", "/api/v1/chat", JSONObject().put("message", text)) { res ->
      statusPill.text = "F.I.R.D.A.Y. • Online"
      if (res == null || !res.optBoolean("ok", false)) {
        addBubble("assistant", res?.optString("error") ?: "Couldn't reach F.R.I.D.A.Y. Server right now.", null)
        return@request
      }
      val reply = res.optString("reply", "Done.")
      addBubble("assistant", reply, res.optJSONObject("trace"))
      if (speakReplies) FridayVoicePlayer.speak(ctx, reply)
      scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }
  }

  private fun friendlyActionLabel(trace: JSONObject): String {
    val agent = trace.optString("agent", "life").replaceFirstChar { it.uppercase() }
    val tool = trace.optString("tool", "")
    val action = when (tool) {
      "finance.log" -> "Saved expense"
      "finance.summary" -> "Checked spending"
      "memories.save" -> "Saved to memory"
      "memories.search" -> "Searched memory"
      "fitness.log" -> "Logged workout"
      "fitness.summary" -> "Checked fitness"
      "home.toggle" -> "Updated home device"
      else -> "Completed"
    }
    return "$agent • $action"
  }

  private fun addBubble(role: String, content: String, trace: JSONObject?) {
    val isUser = role == "user"
    val card = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      background = if (isUser) FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 20) else FridayOsTheme.glass(ctx, "#261E202B", "#3AFFFFFF", 20)
      setPadding(dp(16), dp(14), dp(16), dp(14))
    }
    card.addView(TextView(ctx).apply {
      text = content; textSize = 15.5f
      setLineSpacing(dp(2).toFloat(), 1.15f)
      setTextColor(Color.parseColor(if (isUser) FridayOsTheme.BLACK else FridayOsTheme.WHITE))
    })
    if (!isUser && trace != null && trace.has("agent")) {
      card.addView(TextView(ctx).apply {
        text = friendlyActionLabel(trace)
        textSize = 12f; typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.parseColor(FridayOsTheme.VIOLET))
        setPadding(0, dp(8), 0, 0)
      })
    }
    chatCol.addView(card, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(10)
      if (isUser) leftMargin = dp(44) else rightMargin = dp(28)
    })
  }
}
