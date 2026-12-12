package com.pocketnode.server.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.pocketnode.server.ai.AiGatewayClient
import com.pocketnode.server.server.ServerService
import org.json.JSONObject
import kotlin.concurrent.thread

class AiMonitorView(private val ctx: Context) {
  val root: ScrollView
  private lateinit var statusBadge: TextView
  private lateinit var stageTv: TextView
  private lateinit var folderTv: TextView
  private lateinit var etModel: EditText

  private lateinit var accuracyRing: RingGaugeView
  private lateinit var tpsSubTv: TextView
  private lateinit var avgMsTv: TextView
  private lateinit var reqCountTv: TextView
  private lateinit var btnBench: Button

  private lateinit var tokTotalTv: TextView
  private lateinit var tokBreakdownTv: TextView
  private lateinit var tokChart: HistoryChartView

  private lateinit var keysSummaryTv: TextView
  private lateinit var etKeyName: EditText
  private lateinit var keysListCol: LinearLayout

  private lateinit var pillOllama: TextView
  private lateinit var pillGateway: TextView
  private lateinit var pillModelState: TextView
  private lateinit var activeModelTv: TextView
  private lateinit var modelsListCol: LinearLayout
  private lateinit var btnTurbo: Button
  private lateinit var btnBalanced: Button
  private lateinit var btnQuality: Button
  private var pullingModel: String? = null

  init {
    root = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false }
    val content = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(16), dp(14), dp(16), dp(28))
    }

    // 1. Runtime & Folder Card
    val rtCard = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
      background = UiTheme.cardBg(ctx, "#0F1D15", "#244231", 26); setPadding(dp(18), dp(20), dp(18), dp(18))
    }
    val rtTop = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    rtTop.addView(TextView(ctx).apply { text = "F.R.I.D.A.Y ENGINE"; setTextColor(Color.parseColor("#8FA396")); textSize = 10f; typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.08f }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    statusBadge = TextView(ctx).apply { text = "IDLE"; setTextColor(Color.parseColor("#6EE7B7")); textSize = 10f; typeface = Typeface.DEFAULT_BOLD; background = UiTheme.flatCardBg(ctx, "#102D1E", "#10B981", 99); setPadding(dp(12), dp(4), dp(12), dp(4)) }
    rtTop.addView(statusBadge)
    rtCard.addView(rtTop, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
    rtCard.addView(EmeraldOrbView(ctx), LinearLayout.LayoutParams(dp(64), dp(64)).apply { topMargin = dp(8) })
    stageTv = TextView(ctx).apply { text = "F.R.I.D.A.Y Engine"; setTextColor(Color.parseColor("#F4F7F5")); textSize = 18f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(2)) }
    rtCard.addView(stageTv)
    folderTv = TextView(ctx).apply { text = "On-device inference  ·  Santhosh Raj"; setTextColor(Color.parseColor("#7E9185")); textSize = 12f; gravity = Gravity.CENTER }
    rtCard.addView(folderTv)

    val rtBtns = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, dp(16), 0, dp(4)) }
    fun addCircleAction(kind: IconKind, active: Boolean, onClick: () -> Unit) {
      val b = FrameLayout(ctx).apply {
        background = UiTheme.circleBg(ctx, if (active) "#113322" else "#121B16", if (active) "#10B981" else "#203328")
        setOnClickListener { onClick() }
        addView(VectorIconView(ctx, kind, if (active) "#34D399" else "#C8D6CE"), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
      }
      rtBtns.addView(b, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginStart = dp(7); marginEnd = dp(7) })
    }
    addCircleAction(IconKind.PLAY, true) { ServerService.instance?.aiRuntime?.ensureInitializedAndStart(); toast("Starting AI Engine"); refresh() }
    addCircleAction(IconKind.STOP, false) { ServerService.instance?.aiRuntime?.stopAll(); toast("Stopping AI Engine"); refresh() }
    addCircleAction(IconKind.BOLT, false) { toast("Running benchmark..."); thread { AiGatewayClient.runBenchmark(etModel.text.toString().trim()); root.post { refresh() } } }
    addCircleAction(IconKind.REFRESH, false) { refresh() }
    rtCard.addView(rtBtns)
    UiTheme.addSegmentedBar(ctx, rtCard, 4, 5)

    val modelRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(14), 0, 0) }
    etModel = UiTheme.input(ctx, "qwen2.5:1.5b", "qwen2.5:1.5b").apply { minHeight = dp(44); setPadding(dp(14), dp(8), dp(14), dp(8)) }
    val btnPull = Button(ctx).apply {
      text = "Pull & Use"; isAllCaps = false; textSize = 12f; typeface = Typeface.DEFAULT_BOLD
      gravity = Gravity.CENTER; setPadding(dp(16), 0, dp(16), 0)
      setTextColor(Color.parseColor("#04120A")); background = emeraldPillDrawable(ctx, 22)
      setOnClickListener {
        val m = etModel.text.toString().trim()
        if (m.isNotEmpty() && pullingModel == null) {
          pullingModel = m
          text = "Pulling..."
          isEnabled = false
          toast("Pulling $m (this takes 1-5 min)...")
          thread {
            val res = AiGatewayClient.pullModel(m)
            root.post {
              pullingModel = null
              text = "Pull & Use"
              isEnabled = true
              toast(if (res != null) "Installed $m!" else "Pull failed for $m")
              refresh()
            }
          }
        }
      }
    }
    modelRow.addView(etModel, LinearLayout.LayoutParams(0, dp(44), 1f).apply { marginEnd = dp(10) })
    modelRow.addView(btnPull, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(44)))
    rtCard.addView(modelRow)
    content.addView(rtCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })

    // 1b. Model & Service Status Widget
    val modCard = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL; background = UiTheme.cardBg(ctx); setPadding(dp(14), dp(12), dp(14), dp(12))
    }
    val pillRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    fun makePill(txt: String) = TextView(ctx).apply {
      text = txt; textSize = 10f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
      setTextColor(Color.parseColor("#9CA3AF")); background = UiTheme.cardBg(ctx, "#06070A", "#27272A", 8)
      setPadding(dp(8), dp(5), dp(8), dp(5))
    }
    pillOllama = makePill("OLLAMA: ---")
    pillGateway = makePill("GATEWAY: ---")
    pillModelState = makePill("MODEL: ---")
    pillRow.addView(pillOllama, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) })
    pillRow.addView(pillGateway, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) })
    pillRow.addView(pillModelState, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    modCard.addView(pillRow)

    activeModelTv = TextView(ctx).apply {
      text = "Active Model: qwen2.5:1.5b"; setTextColor(Color.WHITE); textSize = 12f; typeface = Typeface.MONOSPACE
      setPadding(0, dp(10), 0, dp(6))
    }
    modCard.addView(activeModelTv)
    modelsListCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    modCard.addView(modelsListCol)

    val profRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(10), 0, 0) }
    fun makeProfBtn(label: String, id: String) = Button(ctx).apply {
      text = label; isAllCaps = false; textSize = 12f; typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.parseColor("#7E9185")); background = UiTheme.flatCardBg(ctx, "#0B130E", "#192C20", 99)
      setPadding(dp(6), 0, dp(6), 0)
      setOnClickListener { toast("Profile: $label"); thread { AiGatewayClient.setSpeedProfile(id); root.post { refresh() } } }
    }
    btnTurbo = makeProfBtn("Turbo", "turbo")
    btnBalanced = makeProfBtn("Balanced", "balanced")
    btnQuality = makeProfBtn("Quality", "quality")
    profRow.addView(btnTurbo, LinearLayout.LayoutParams(0, dp(32), 1f).apply { marginEnd = dp(6) })
    profRow.addView(btnBalanced, LinearLayout.LayoutParams(0, dp(32), 1f).apply { marginEnd = dp(6) })
    profRow.addView(btnQuality, LinearLayout.LayoutParams(0, dp(32), 1f))
    modCard.addView(profRow)
    content.addView(modCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })

    // 2. Accuracy Ring + Avg Response / Benchmark Row
    val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    UiTheme.addRingCard(ctx, row, "ACCURACY", "0.0 tok/s", "#25E27C", true).let {
      tpsSubTv = it.first; accuracyRing = it.second
    }

    val respCard = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; background = UiTheme.cardBg(ctx)
      setPadding(dp(14), dp(16), dp(14), dp(14))
    }
    respCard.addView(TextView(ctx).apply {
      text = "AVG RESPONSE"; setTextColor(Color.parseColor("#8FA396")); textSize = 10f; typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.08f
    })
    avgMsTv = TextView(ctx).apply {
      text = "0 ms"; setTextColor(Color.parseColor("#6EE7B7")); textSize = 22f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
      setPadding(0, dp(14), 0, dp(4))
    }
    respCard.addView(avgMsTv)
    reqCountTv = TextView(ctx).apply {
      text = "0 requests"; setTextColor(Color.parseColor("#8FA396")); textSize = 11f; typeface = Typeface.MONOSPACE
      setPadding(0, 0, 0, dp(12))
    }
    respCard.addView(reqCountTv)
    btnBench = Button(ctx).apply {
      text = "Run Benchmark"; isAllCaps = false; textSize = 11f; typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.parseColor("#D1E5D8")); background = UiTheme.flatCardBg(ctx, "#121D17", "#233C2D", 99)
      setOnClickListener {
        text = "Running..."; isEnabled = false
        thread {
          AiGatewayClient.runBenchmark(etModel.text.toString().trim())
          root.post { text = "Run Benchmark"; isEnabled = true; refresh() }
        }
      }
    }
    respCard.addView(btnBench, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(34)))
    row.addView(respCard, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
    content.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })

    // 3. Token Usage History Chart
    val tokCard = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL; background = UiTheme.cardBg(ctx); setPadding(dp(14), dp(12), dp(14), dp(12))
    }
    val tokHead = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    tokHead.addView(TextView(ctx).apply {
      text = "TOKEN USAGE HISTORY"; setTextColor(Color.parseColor("#8A919E")); textSize = 10f; typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.08f
    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    tokTotalTv = TextView(ctx).apply { text = "0 tokens"; setTextColor(Color.WHITE); textSize = 12f; typeface = Typeface.MONOSPACE }
    tokHead.addView(tokTotalTv)
    tokCard.addView(tokHead)
    tokBreakdownTv = TextView(ctx).apply {
      text = "Prompt: 0 • Completion: 0"; setTextColor(Color.parseColor("#9CA3AF")); textSize = 11f; typeface = Typeface.MONOSPACE
      setPadding(0, dp(2), 0, dp(6))
    }
    tokCard.addView(tokBreakdownTv)
    tokChart = HistoryChartView(ctx, "#25E27C", null, showGrid = true)
    tokCard.addView(tokChart, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(72)))
    content.addView(tokCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })

    // 4. Unlimited F.I.R.D.A.Y- API Keys Vault
    val keysCard = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL; background = UiTheme.cardBg(ctx); setPadding(dp(14), dp(14), dp(14), dp(14))
    }
    val kHead = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    kHead.addView(TextView(ctx).apply {
      text = "AI API KEYS  ·  FOR AI ACCESS"; setTextColor(Color.parseColor("#8FA396")); textSize = 10f; typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.08f
    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    keysSummaryTv = TextView(ctx).apply {
      text = "0 Active / 0 Total"; setTextColor(Color.parseColor("#34D399")); textSize = 11f; typeface = Typeface.MONOSPACE
    }
    kHead.addView(keysSummaryTv)
    keysCard.addView(kHead)

    val addKeyRow = LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(10), 0, dp(10))
    }
    etKeyName = UiTheme.input(ctx, "", "Key label (e.g. ChatApp)").apply {
      minHeight = dp(44); setPadding(dp(12), dp(8), dp(12), dp(8))
    }
    val btnAddKey = Button(ctx).apply {
      text = "+ Create"; isAllCaps = false; textSize = 12f; typeface = Typeface.DEFAULT_BOLD
      gravity = Gravity.CENTER; setPadding(dp(14), 0, dp(14), 0)
      setTextColor(Color.parseColor("#04120A")); background = emeraldPillDrawable(ctx, 22)
      setOnClickListener {
        val label = etKeyName.text.toString().trim().ifEmpty { "App Key" }
        etKeyName.setText("")
        thread {
          AiGatewayClient.createKey(label)
          root.post { refresh() }
        }
      }
    }
    addKeyRow.addView(etKeyName, LinearLayout.LayoutParams(0, dp(44), 1f).apply { marginEnd = dp(10) })
    addKeyRow.addView(btnAddKey, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(44)))
    keysCard.addView(addKeyRow)

    keysListCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    keysCard.addView(keysListCol)
    content.addView(keysCard)

    root.addView(content)
  }

  private fun dp(v: Int): Int = UiTheme.dp(ctx, v)

  private fun toast(msg: String) {
    Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
  }

  fun refresh() {
    val rt = ServerService.instance?.aiRuntime
    if (rt != null) {
      val online = rt.isGatewayRunning() && rt.isOllamaRunning()
      stageTv.text = if (online) "F.R.I.D.A.Y Engine" else rt.stage
      folderTv.text = if (online) "On-device inference  ·  Santhosh Raj" else "Initializing runtime"
      statusBadge.text = if (online) "ONLINE" else rt.status.uppercase()
      statusBadge.setTextColor(Color.parseColor(if (online) "#6EE7B7" else "#9CAEA3"))
    }

    thread {
      val metrics = AiGatewayClient.fetchMetrics()
      val keysRes = AiGatewayClient.fetchKeys()
      root.post {
        if (metrics != null) renderMetrics(metrics)
        if (keysRes != null) renderKeys(keysRes)
      }
    }
  }

  private fun renderMetrics(m: JSONObject) {
    val acc = m.optDouble("accuracy_pct", 0.0).toFloat()
    val tps = m.optDouble("avg_tok_per_sec", 0.0)
    val avgMs = m.optDouble("avg_response_ms", 0.0)
    val ttftMs = m.optDouble("avg_ttft_ms", 0.0)
    val prof = m.optString("speed_profile", "balanced")
    val reqs = m.optInt("total_requests", 0)
    val pTok = m.optLong("prompt_tokens", 0L)
    val cTok = m.optLong("completion_tokens", 0L)
    val totTok = m.optLong("total_tokens", 0L)

    accuracyRing.setPercent(acc)
    tpsSubTv.text = "$tps tok/s"
    avgMsTv.text = "${avgMs.toInt()} ms"
    reqCountTv.text = "TTFT ${ttftMs.toInt()}ms • $reqs reqs"
    listOf(btnTurbo to "turbo", btnBalanced to "balanced", btnQuality to "quality").forEach { (b, id) ->
      val sel = prof == id
      b.background = UiTheme.flatCardBg(ctx, if (sel) "#123321" else "#0B130E", if (sel) "#10B981" else "#192C20", 99)
      b.setTextColor(Color.parseColor(if (sel) "#6EE7B7" else "#7E9185"))
    }
    tokTotalTv.text = "$totTok tokens"
    tokBreakdownTv.text = "Prompt: $pTok • Completion: $cTok"

    val hist = m.optJSONArray("token_history")
    if (hist != null && hist.length() > 0) {
      val latest = hist.optDouble(hist.length() - 1, 0.0).toFloat()
      tokChart.pushSample((latest / 20f).coerceIn(0f, 100f))
    }

    val ollamaOn = m.optBoolean("ollama_online", false)
    val activeModel = m.optString("active_model", "qwen2.5:7b")
    val modelsArr = m.optJSONArray("models")
    val installed = mutableListOf<String>()
    if (modelsArr != null) {
      for (i in 0 until modelsArr.length()) installed.add(modelsArr.optString(i))
    }
    val isInstalled = installed.any { it == activeModel || it.startsWith("$activeModel:") }

    val ps = m.optJSONObject("pull_state")
    val psActive = ps?.optBoolean("active", false) == true
    val psModel = ps?.optString("model", "") ?: ""
    val psPct = ps?.optDouble("percent", 0.0) ?: 0.0
    val psComp = ps?.optDouble("completed_mb", 0.0) ?: 0.0
    val psTot = ps?.optDouble("total_mb", 0.0) ?: 0.0
    val psStatus = ps?.optString("status", "") ?: ""
    val psErr = ps?.optString("error", "") ?: ""

    pillOllama.text = if (ollamaOn) "OLLAMA: ONLINE" else "OLLAMA: OFFLINE"
    pillOllama.setTextColor(Color.parseColor(if (ollamaOn) "#34D399" else "#FCA5A5"))
    pillGateway.text = "GATEWAY: ONLINE"
    pillGateway.setTextColor(Color.parseColor("#34D399"))
    pillModelState.text = when {
      psActive -> "PULLING ${psPct.toInt()}%"
      isInstalled -> "INSTALLED"
      else -> "NOT PULLED"
    }
    pillModelState.setTextColor(Color.parseColor(if (isInstalled) "#34D399" else if (psActive) "#A5B4FC" else "#FCD34D"))

    val pullHint = when {
      psActive -> " • Pulling $psModel: ${psPct}% (${psComp.toInt()}/${psTot.toInt()} MB) [$psStatus]"
      psStatus == "error" && psErr.isNotEmpty() -> " • Pull err: $psErr"
      pullingModel != null -> " • Starting pull for $pullingModel..."
      else -> ""
    }
    activeModelTv.text = "Active: $activeModel$pullHint"

    modelsListCol.removeAllViews()
    if (installed.isEmpty()) {
      val emptyTv = TextView(ctx).apply {
        text = "No models installed yet. Tap a model below to pull:"; setTextColor(Color.parseColor("#FCD34D"))
        textSize = 11f; setPadding(0, 0, 0, dp(6))
      }
      modelsListCol.addView(emptyTv)
      val quickRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
      for (preset in listOf("qwen2.5:1.5b", "qwen2.5:3b", "qwen2.5:7b")) {
        val qb = Button(ctx).apply {
          text = preset; isAllCaps = false; textSize = 11f; setTextColor(Color.parseColor("#A5B4FC"))
          background = UiTheme.cardBg(ctx, "#12151F", "#2A3040", 8); setPadding(dp(8), 0, dp(8), 0)
          setOnClickListener {
            etModel.setText(preset)
            if (pullingModel == null) {
              pullingModel = preset; toast("Pulling $preset...")
              thread { AiGatewayClient.pullModel(preset); root.post { pullingModel = null; refresh() } }
            }
          }
        }
        quickRow.addView(qb, LinearLayout.LayoutParams(0, dp(34), 1f).apply { marginEnd = dp(6) })
      }
      modelsListCol.addView(quickRow)
    } else {
      for (mod in installed) {
        val row = LinearLayout(ctx).apply {
          orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
          background = UiTheme.cardBg(ctx, "#06070A", if (mod == activeModel) "#10B981" else "#1F2430", 8)
          setPadding(dp(10), dp(6), dp(10), dp(6))
        }
        row.addView(TextView(ctx).apply {
          text = if (mod == activeModel) "● $mod (ACTIVE)" else mod
          setTextColor(Color.parseColor(if (mod == activeModel) "#34D399" else "#E4E4E7"))
          textSize = 12f; typeface = Typeface.MONOSPACE
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        if (mod != activeModel) {
          val useBtn = Button(ctx).apply {
            text = "Use"; isAllCaps = false; textSize = 11f; setTextColor(Color.WHITE)
            background = UiTheme.cardBg(ctx, "#1E2238", "#6366F1", 6); setPadding(dp(10), 0, dp(10), 0)
            setOnClickListener {
              etModel.setText(mod)
              thread { AiGatewayClient.setActiveModel(mod); root.post { refresh() } }
            }
          }
          row.addView(useBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(30)))
        }
        modelsListCol.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
          bottomMargin = dp(6)
        })
      }
    }
  }

  private fun renderKeys(res: JSONObject) {
    val active = res.optInt("active_count", 0)
    val total = res.optInt("total_count", 0)
    keysSummaryTv.text = "$active Active / $total Total"

    val arr = res.optJSONArray("keys") ?: return
    keysListCol.removeAllViews()
    for (i in 0 until arr.length()) {
      val k = arr.getJSONObject(i)
      val id = k.getString("id")
      val name = k.getString("name")
      val fullKey = k.getString("key")
      val masked = k.getString("key_masked")
      val isActive = k.optBoolean("is_active", true)
      val reqs = k.optInt("total_requests", 0)
      val toks = k.optLong("total_tokens", 0L)

      val item = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = UiTheme.flatCardBg(ctx, "#080E0B", if (isActive) "#1F3B2B" else "#1A221D", 18)
        setPadding(dp(14), dp(12), dp(14), dp(12))
      }
      val top = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
      top.addView(TextView(ctx).apply {
        text = name; setTextColor(Color.WHITE); textSize = 13f; typeface = Typeface.DEFAULT_BOLD
      }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
      val sw = Switch(ctx).apply {
        isChecked = isActive
        setOnCheckedChangeListener { _, checked ->
          thread { AiGatewayClient.toggleKey(id, checked); root.post { refresh() } }
        }
      }
      top.addView(sw)
      item.addView(top)

      item.addView(TextView(ctx).apply {
        text = masked; setTextColor(Color.parseColor("#6EE7B7")); textSize = 12f; typeface = Typeface.MONOSPACE
      })
      item.addView(TextView(ctx).apply {
        text = "$reqs reqs · $toks tokens"; setTextColor(Color.parseColor("#8FA396")); textSize = 11f
        setPadding(0, dp(2), 0, dp(8))
      })

      val actions = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
      val btnCopy = Button(ctx).apply {
        text = "Copy API Key"; isAllCaps = false; textSize = 11f; typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.parseColor("#04120A"))
        background = emeraldPillDrawable(ctx, 99)
        setOnClickListener {
          val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
          cm.setPrimaryClip(ClipData.newPlainText("F.I.R.D.A.Y API Key", fullKey))
          toast("Copied $name")
        }
      }
      val btnDel = Button(ctx).apply {
        text = "Revoke"; isAllCaps = false; textSize = 11f; setTextColor(Color.parseColor("#FCA5A5"))
        background = UiTheme.flatCardBg(ctx, "#1A1113", "#EF4444", 99)
        setOnClickListener {
          thread { AiGatewayClient.deleteKey(id); root.post { refresh() } }
        }
      }
      actions.addView(btnCopy, LinearLayout.LayoutParams(0, dp(32), 1f).apply { marginEnd = dp(8) })
      actions.addView(btnDel, LinearLayout.LayoutParams(dp(84), dp(32)))
      item.addView(actions)

      keysListCol.addView(item, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
        bottomMargin = dp(8)
      })
    }
  }
}
