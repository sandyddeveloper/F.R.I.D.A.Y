package com.friday.os.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * Advanced Server Widgets dashboard:
 * Live 60s CPU+RAM chart + 7 detailed telemetry widgets + recent server DB logs.
 */
class ToolRunnerView(
  private val ctx: Context,
  private val onBack: () -> Unit,
  private val onOpenPairing: () -> Unit
) {
  val root: LinearLayout = LinearLayout(ctx).apply {
    orientation = LinearLayout.VERTICAL
    setBackgroundColor(Color.parseColor(FridayOsTheme.BLACK))
    setPadding(dp(18), dp(14), dp(18), dp(16))
    visibility = View.GONE
  }

  private val statusPillTv: TextView
  private val cpuLegendTv: TextView
  private val ramLegendTv: TextView
  private val mainChart: OsLiveChartView
  private val cpuSpark: OsLiveChartView
  private val tempSpark: OsLiveChartView
  private val memBar: OsBarView
  private val storageBar: OsBarView
  private val batBar: OsBarView

  private val uptimeValTv: TextView
  private val uptimeSubTv: TextView
  private val shellsValTv: TextView
  private val shellsSubTv: TextView
  private val memoryValTv: TextView
  private val memorySubTv: TextView
  private val storageValTv: TextView
  private val storageSubTv: TextView
  private val cpuValTv: TextView
  private val cpuSubTv: TextView
  private val tempValTv: TextView
  private val tempBadgeTv: TextView
  private val batteryValTv: TextView
  private val batterySubTv: TextView
  private var peakCpu = 0

  private val handler = Handler(Looper.getMainLooper())
  private val ticker = object : Runnable {
    override fun run() {
      if (root.visibility == View.VISIBLE) {
        fetchAndRender()
        handler.postDelayed(this, 2000L)
      }
    }
  }

  private fun dp(v: Int): Int = FridayOsTheme.dp(ctx, v)

  init {
    val top = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val backBtn = FrameLayout(ctx).apply {
      background = FridayOsTheme.circle(ctx, FridayOsTheme.WHITE)
      setOnClickListener { close() }
      addView(OsIconView(ctx, OsIcon.BACK, FridayOsTheme.BLACK), FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
    }
    val refBtn = FrameLayout(ctx).apply {
      background = FridayOsTheme.circle(ctx, FridayOsTheme.WHITE)
      setOnClickListener { fetchAndRender() }
      addView(OsIconView(ctx, OsIcon.REFRESH, FridayOsTheme.BLACK), FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
    }
    top.addView(backBtn, LinearLayout.LayoutParams(dp(40), dp(40)))
    top.addView(TextView(ctx).apply {
      text = "Server Widgets"
      setTextColor(Color.WHITE); textSize = 18f; typeface = Typeface.create("sans-serif-black", Typeface.BOLD); gravity = Gravity.CENTER
    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    top.addView(refBtn, LinearLayout.LayoutParams(dp(40), dp(40)))
    root.addView(top, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(10)
    })

    statusPillTv = TextView(ctx).apply {
      text = "Connecting to F.R.I.D.A.Y Server..."
      setTextColor(Color.parseColor(FridayOsTheme.BLACK)); textSize = 12f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
      background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 99); setPadding(dp(14), dp(8), dp(14), dp(8))
      setOnClickListener { onOpenPairing() }
    }
    root.addView(statusPillTv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(12)
    })

    val scroll = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false }
    val grid = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

    // 0. Live 60s Dual-Series Chart Card (CPU + RAM)
    val chartCard = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      background = FridayOsTheme.pill(ctx, "#1A1A20", 24, "#2B2B34")
      setPadding(dp(16), dp(14), dp(16), dp(14))
    }
    val chHead = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    chHead.addView(TextView(ctx).apply {
      text = "LIVE TELEMETRY (60S)"; setTextColor(Color.parseColor("#A1A1AA")); textSize = 10f; typeface = Typeface.DEFAULT_BOLD
    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    val cpuDot = View(ctx).apply { background = FridayOsTheme.circle(ctx, FridayOsTheme.LIME) }
    chHead.addView(cpuDot, LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(5) })
    cpuLegendTv = TextView(ctx).apply {
      text = "CPU 0%"; setTextColor(Color.parseColor(FridayOsTheme.LIME)); textSize = 11f; typeface = Typeface.DEFAULT_BOLD
      setPadding(0, 0, dp(12), 0)
    }
    chHead.addView(cpuLegendTv)
    val ramDot = View(ctx).apply { background = FridayOsTheme.circle(ctx, FridayOsTheme.VIOLET) }
    chHead.addView(ramDot, LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(5) })
    ramLegendTv = TextView(ctx).apply {
      text = "RAM 0%"; setTextColor(Color.parseColor(FridayOsTheme.VIOLET)); textSize = 11f; typeface = Typeface.DEFAULT_BOLD
    }
    chHead.addView(ramLegendTv)
    chartCard.addView(chHead)
    mainChart = OsLiveChartView(ctx, FridayOsTheme.LIME, FridayOsTheme.VIOLET, showGrid = true)
    chartCard.addView(mainChart, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(88)).apply { topMargin = dp(8) })
    grid.addView(chartCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(10)
    })

    // Helper for clean Neo-Brutalist widget cards
    fun card(bg: String, stroke: String? = null): LinearLayout = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      background = FridayOsTheme.pill(ctx, bg, 24, stroke)
      setPadding(dp(16), dp(14), dp(16), dp(14))
    }

    fun label(txt: String, hex: String) = TextView(ctx).apply {
      text = txt; setTextColor(Color.parseColor(hex)); textSize = 10f; typeface = Typeface.DEFAULT_BOLD
    }

    fun bigVal(init: String, hex: String) = TextView(ctx).apply {
      text = init; setTextColor(Color.parseColor(hex)); textSize = 25f; typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
      setPadding(0, dp(2), 0, dp(2))
    }

    fun subTxt(init: String, hex: String) = TextView(ctx).apply {
      text = init; setTextColor(Color.parseColor(hex)); textSize = 11f
    }

    // Row 1: 1. Server Uptime (Lime) + 2. Shells & Peers (White)
    val row1 = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    val cUp = card(FridayOsTheme.LIME).apply {
      addView(label("1 · SERVER UPTIME", "#27272A"))
      uptimeValTv = bigVal("—", FridayOsTheme.BLACK); addView(uptimeValTv)
      uptimeSubTv = subTxt("Waiting for server...", "#27272A"); addView(uptimeSubTv)
    }
    val cSh = card(FridayOsTheme.WHITE).apply {
      addView(label("2 · ACTIVE SHELLS", "#52525B"))
      shellsValTv = bigVal("0", FridayOsTheme.BLACK); addView(shellsValTv)
      shellsSubTv = subTxt("0 paired devices", "#52525B"); addView(shellsSubTv)
    }
    row1.addView(cUp, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply { marginEnd = dp(10) })
    row1.addView(cSh, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
    grid.addView(row1, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })

    // Row 2: 3. Memory (Violet) + 4. Storage Used (White)
    val row2 = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    memBar = OsBarView(ctx, "#8B3DFF", FridayOsTheme.BLACK)
    val cMem = card(FridayOsTheme.VIOLET).apply {
      addView(label("3 · MEMORY (RAM)", "#18181B"))
      memoryValTv = bigVal("0%", FridayOsTheme.BLACK); addView(memoryValTv)
      addView(memBar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(8)).apply { topMargin = dp(4); bottomMargin = dp(6) })
      memorySubTv = subTxt("0 / 0 MB", "#18181B"); addView(memorySubTv)
    }
    storageBar = OsBarView(ctx, "#E4E4E7", FridayOsTheme.BLACK)
    val cSto = card(FridayOsTheme.WHITE).apply {
      addView(label("4 · STORAGE USED", "#52525B"))
      storageValTv = bigVal("0%", FridayOsTheme.BLACK); addView(storageValTv)
      addView(storageBar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(8)).apply { topMargin = dp(4); bottomMargin = dp(6) })
      storageSubTv = subTxt("0 / 0 GB", "#52525B"); addView(storageSubTv)
    }
    row2.addView(cMem, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply { marginEnd = dp(10) })
    row2.addView(cSto, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
    grid.addView(row2, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })

    // Row 3: 5. CPU Load Sparkline (Dark) + 6. Server Temperature Sparkline (Lime)
    val row3 = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    cpuSpark = OsLiveChartView(ctx, FridayOsTheme.LIME, null, showGrid = false)
    val cCpu = card("#1A1A20", "#2B2B34").apply {
      addView(label("5 · CPU LOAD", "#A1A1AA"))
      cpuValTv = bigVal("0%", FridayOsTheme.LIME); addView(cpuValTv)
      addView(cpuSpark, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(34)).apply { topMargin = dp(2); bottomMargin = dp(4) })
      cpuSubTv = subTxt("Peak: 0%", "#A1A1AA"); addView(cpuSubTv)
    }
    tempSpark = OsLiveChartView(ctx, FridayOsTheme.BLACK, null, showGrid = false)
    val cTmp = card(FridayOsTheme.LIME).apply {
      val tHead = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
      tHead.addView(label("6 · SERVER TEMP", "#27272A"), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
      tempBadgeTv = TextView(ctx).apply {
        text = "COOL"; setTextColor(Color.parseColor(FridayOsTheme.LIME)); textSize = 9f; typeface = Typeface.DEFAULT_BOLD
        background = FridayOsTheme.pill(ctx, FridayOsTheme.BLACK, 99); setPadding(dp(8), dp(2), dp(8), dp(2))
      }
      tHead.addView(tempBadgeTv)
      addView(tHead)
      tempValTv = bigVal("0°C", FridayOsTheme.BLACK); addView(tempValTv)
      addView(tempSpark, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(34)).apply { topMargin = dp(2) })
    }
    row3.addView(cCpu, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply { marginEnd = dp(10) })
    row3.addView(cTmp, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
    grid.addView(row3, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })

    // 7. Server Battery & Power (Full-width Violet)
    batBar = OsBarView(ctx, "#8B3DFF", FridayOsTheme.LIME)
    val cBat = card(FridayOsTheme.VIOLET).apply {
      val bRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
      val leftB = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
      leftB.addView(label("7 · SERVER BATTERY & POWER", "#18181B"))
      batteryValTv = bigVal("0%", FridayOsTheme.BLACK); leftB.addView(batteryValTv)
      bRow.addView(leftB, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
      batterySubTv = subTxt("Checking power...", "#18181B"); bRow.addView(batterySubTv)
      addView(bRow)
      addView(batBar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(8)).apply { topMargin = dp(6) })
    }
    grid.addView(cBat, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

    scroll.addView(grid)
    root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
  }

  fun open(@Suppress("UNUSED_PARAMETER") toolId: String = "widgets") {
    root.animate().cancel()
    root.visibility = View.VISIBLE
    root.alpha = 0f
    root.translationX = dp(44).toFloat()
    root.bringToFront()
    root.animate().alpha(1f).translationX(0f).setDuration(260L)
      .setInterpolator(android.view.animation.DecelerateInterpolator(1.8f)).start()
    handler.removeCallbacks(ticker)
    handler.post(ticker)
  }

  fun close() {
    handler.removeCallbacks(ticker)
    onBack()
  }

  private fun fetchAndRender() {
    val prefs = ctx.getSharedPreferences("friday_os_prefs", Context.MODE_PRIVATE)
    val hostRaw = prefs.getString("server_host", "127.0.0.1:8765")?.trim().orEmpty().ifEmpty { "127.0.0.1:8765" }
    val base = if (hostRaw.startsWith("http")) hostRaw.trimEnd('/') else "http://$hostRaw"
    val key = prefs.getString("server_key", "")?.trim().orEmpty()

    thread {
      val res = runCatching {
        val c = (URL("$base/api/state").openConnection() as HttpURLConnection).apply {
          connectTimeout = 2000; readTimeout = 3000
          if (key.isNotEmpty()) {
            setRequestProperty("X-Server-Token", key)
            setRequestProperty("Authorization", "Bearer $key")
          }
        }
        val code = c.responseCode
        val raw = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.readText().orEmpty()
        code to raw
      }.getOrNull()

      root.post {
        if (res == null) {
          statusPillTv.text = "Offline ($hostRaw) — Tap to pair"
          statusPillTv.background = FridayOsTheme.pill(ctx, FridayOsTheme.VIOLET, 99)
          return@post
        }
        val (code, body) = res
        if (code == 401) {
          statusPillTv.text = "Unauthorized — Tap to enter Server Key"
          statusPillTv.background = FridayOsTheme.pill(ctx, FridayOsTheme.VIOLET, 99)
          return@post
        }
        if (code !in 200..299) return@post

        val rootJson = runCatching { JSONObject(body) }.getOrNull() ?: return@post
        val t = rootJson.optJSONObject("telemetry") ?: return@post
        val settings = rootJson.optJSONObject("settings")
        val pureOn = settings?.optString("pureServerMode", "true") == "true"

        statusPillTv.text = "Connected · $hostRaw · ${if (pureOn) "PURE LOCK" else "STANDARD"}"
        statusPillTv.background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 99)

        val upSec = t.optLong("uptimeSec", 0L)
        uptimeValTv.text = formatUptime(upSec)
        uptimeSubTv.text = "${t.optString("ip", "127.0.0.1")} · ${t.optString("arch", "arm64")}"

        val shells = t.optInt("activeShells", 0)
        val peers = rootJson.optJSONArray("pairedDevices")?.length() ?: 0
        shellsValTv.text = shells.toString()
        shellsSubTv.text = "$peers paired devices"

        val ramUsed = t.optDouble("ramUsedMb", 0.0)
        val ramTot = t.optDouble("ramTotalMb", 1.0).coerceAtLeast(1.0)
        val ramPct = ((ramUsed / ramTot) * 100.0).toFloat()
        val ramFree = (ramTot - ramUsed).coerceAtLeast(0.0).toInt()
        memoryValTv.text = "${ramPct.toInt()}%"
        memBar.setPercent(ramPct)
        memorySubTv.text = "${ramUsed.toInt()}/${ramTot.toInt()} MB · ${ramFree} MB free"

        val stFree = t.optDouble("storageFreeGb", 0.0)
        val stTot = t.optDouble("storageTotalGb", 1.0).coerceAtLeast(1.0)
        val stUsed = (stTot - stFree).coerceAtLeast(0.0)
        val stPct = ((stUsed / stTot) * 100.0).toFloat()
        storageValTv.text = "${stPct.toInt()}%"
        storageBar.setPercent(stPct)
        storageSubTv.text = "${String.format("%.1f", stUsed)}/${String.format("%.1f", stTot)} GB · ${String.format("%.1f", stFree)} GB free"

        val cpuPct = t.optDouble("cpuPercent", 0.0).toFloat()
        if (cpuPct.toInt() > peakCpu) peakCpu = cpuPct.toInt()
        cpuValTv.text = "${cpuPct.toInt()}%"
        cpuSubTv.text = "Peak: $peakCpu% · ${t.optString("arch", "arm64")}"

        val tempC = t.optDouble("batteryTempC", 0.0).toFloat()
        tempValTv.text = "${String.format("%.1f", tempC)}°C"
        tempBadgeTv.text = when {
          tempC >= 41f -> "HOT"
          tempC >= 36f -> "WARM"
          else -> "COOL"
        }

        val bat = t.optInt("batteryPercent", 0)
        val chg = t.optBoolean("isCharging", false)
        val exempt = t.optBoolean("batteryExempt", false)
        val dnd = t.optBoolean("dndPolicyGranted", false)
        batteryValTv.text = "$bat%"
        batBar.setPercent(bat.toFloat())
        batterySubTv.text = "${if (chg) "Charging" else "On battery"} · 24/7:${if (exempt) "ON" else "OFF"} · DND:${if (dnd) "ON" else "OFF"}"

        mainChart.pushSample(cpuPct, ramPct)
        cpuSpark.pushSample(cpuPct)
        tempSpark.pushSample(((tempC - 20f) / 30f * 100f).coerceIn(5f, 100f))
        cpuLegendTv.text = "CPU ${cpuPct.toInt()}%"
        ramLegendTv.text = "RAM ${ramPct.toInt()}%"
      }
    }
  }

  private fun formatUptime(sec: Long): String {
    val h = sec / 3600; val m = (sec % 3600) / 60; val s = sec % 60
    return when {
      h > 0 -> "${h}h ${m}m"
      m > 0 -> "${m}m ${s}s"
      else -> "${s}s"
    }
  }
}
