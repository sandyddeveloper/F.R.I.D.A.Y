package com.friday.os.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * Full Laptop Controller tool for Friday OS:
 * Launch/control Antigravity, VS Code, Chrome, Browser, Terminal, Files, and System actions.
 */
class LapControllerView(
  private val ctx: Context,
  private val onBack: () -> Unit,
  private val onOpenPairing: () -> Unit
) {
  val root: LinearLayout = LinearLayout(ctx).apply {
    orientation = LinearLayout.VERTICAL
    setBackgroundColor(Color.parseColor(FridayOsTheme.BLACK))
    setPadding(dp(18), dp(14), dp(18), dp(14))
    visibility = View.GONE
  }

  private val statusPillTv: TextView
  private val appsPanel: LinearLayout
  private val termPanel: LinearLayout
  private val filesPanel: LinearLayout
  private val tabBtns = mutableMapOf<String, TextView>()
  private var activeMode = "apps"

  private val etUrl: EditText
  private val etCmd: EditText
  private val termOutTv: TextView
  private val filesPathTv: TextView
  private val filesListCol: LinearLayout
  private var currentDir = ""
  private var parentDir = ""

  private fun dp(v: Int): Int = FridayOsTheme.dp(ctx, v)

  init {
    val top = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val backBtn = FrameLayout(ctx).apply {
      background = FridayOsTheme.circle(ctx, FridayOsTheme.WHITE)
      setOnClickListener { onBack() }
      addView(OsIconView(ctx, OsIcon.BACK, FridayOsTheme.BLACK), FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
    }
    val refBtn = FrameLayout(ctx).apply {
      background = FridayOsTheme.circle(ctx, FridayOsTheme.WHITE)
      setOnClickListener { refreshStatus() }
      addView(OsIconView(ctx, OsIcon.REFRESH, FridayOsTheme.BLACK), FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
    }
    top.addView(backBtn, LinearLayout.LayoutParams(dp(40), dp(40)))
    top.addView(TextView(ctx).apply {
      text = "Lap Controller"; setTextColor(Color.WHITE); textSize = 18f
      typeface = Typeface.create("sans-serif-black", Typeface.BOLD); gravity = Gravity.CENTER
    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    top.addView(refBtn, LinearLayout.LayoutParams(dp(40), dp(40)))
    root.addView(top, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(10)
    })

    statusPillTv = TextView(ctx).apply {
      text = "Checking laptop..."; setTextColor(Color.parseColor(FridayOsTheme.BLACK))
      textSize = 12f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
      background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 99); setPadding(dp(14), dp(8), dp(14), dp(8))
      setOnClickListener { onOpenPairing() }
    }
    root.addView(statusPillTv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(10)
    })

    // Mode tabs: Apps | Terminal | Files
    val modeRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    listOf("apps" to "Apps & Browser", "terminal" to "Terminal", "files" to "Files").forEachIndexed { idx, (id, lbl) ->
      val tv = TextView(ctx).apply {
        text = lbl; textSize = 12f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setPadding(dp(8), dp(8), dp(8), dp(8))
        setOnClickListener { switchMode(id) }
      }
      tabBtns[id] = tv
      modeRow.addView(tv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { if (idx < 2) marginEnd = dp(6) })
    }
    root.addView(modeRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(12)
    })

    val bodyScroll = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false }
    val bodyHost = FrameLayout(ctx)

    // 1. APPS & BROWSER PANEL
    appsPanel = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    fun appCard(title: String, sub: String, bgHex: String, inkHex: String, appId: String): LinearLayout =
      LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = FridayOsTheme.pill(ctx, bgHex, 24, if (bgHex == "#1B1B22") "#2F2F3A" else null)
        setPadding(dp(16), dp(16), dp(16), dp(16))
        setOnClickListener {
          if (appId == "terminal_tab") switchMode("terminal")
          else if (appId == "files_tab") switchMode("files")
          else launchLapApp(appId, etUrl.text.toString().trim())
        }
        addView(TextView(ctx).apply {
          text = title; setTextColor(Color.parseColor(inkHex)); textSize = 17f; typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        })
        addView(TextView(ctx).apply {
          text = sub; setTextColor(Color.parseColor(if (inkHex == FridayOsTheme.BLACK) "#27272A" else "#A1A1AA")); textSize = 11f
          setPadding(0, dp(3), 0, 0)
        })
      }

    fun addAppRow(c1: LinearLayout, c2: LinearLayout) {
      val r = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
      r.addView(c1, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(10) })
      r.addView(c2, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
      appsPanel.addView(r, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
        bottomMargin = dp(10)
      })
    }

    addAppRow(
      appCard("Antigravity", "Launch AI IDE", FridayOsTheme.LIME, FridayOsTheme.BLACK, "antigravity"),
      appCard("VS Code", "Open editor", FridayOsTheme.WHITE, FridayOsTheme.BLACK, "vscode")
    )
    addAppRow(
      appCard("Chrome", "Open URL / tab", FridayOsTheme.VIOLET, FridayOsTheme.BLACK, "chrome"),
      appCard("Browser", "Default browser", FridayOsTheme.WHITE, FridayOsTheme.BLACK, "browser")
    )
    addAppRow(
      appCard("Terminal", "Laptop shell", "#1B1B22", FridayOsTheme.LIME, "terminal_tab"),
      appCard("Files", "Browse laptop", FridayOsTheme.LIME, FridayOsTheme.BLACK, "files_tab")
    )

    etUrl = EditText(ctx).apply {
      hint = "URL for Chrome / Browser (e.g. https://github.com)"
      setHintTextColor(Color.parseColor("#71717A")); setTextColor(Color.WHITE); textSize = 13f
      background = FridayOsTheme.pill(ctx, "#1B1B22", 18, "#2E2E36"); setPadding(dp(14), dp(11), dp(14), dp(11)); isSingleLine = true
    }
    appsPanel.addView(etUrl, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(10)
    })

    // Quick System Controls
    val sysRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    listOf("lock" to "Lock PC", "mute" to "Mute", "vol_up" to "Vol +", "vol_down" to "Vol -").forEachIndexed { idx, (act, lbl) ->
      val b = TextView(ctx).apply {
        text = lbl; setTextColor(Color.WHITE); textSize = 12f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        background = FridayOsTheme.pill(ctx, "#1E1E24", 99, "#2E2E38"); setPadding(dp(6), dp(10), dp(6), dp(10))
        setOnClickListener { sendSystem(act) }
      }
      sysRow.addView(b, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { if (idx < 3) marginEnd = dp(6) })
    }
    appsPanel.addView(sysRow)

    // 2. TERMINAL PANEL
    termPanel = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
    etCmd = EditText(ctx).apply {
      hint = "Laptop command (e.g. dir, git status, code .)"
      setText("hostname && whoami")
      setHintTextColor(Color.parseColor("#71717A")); setTextColor(Color.WHITE); textSize = 14f; typeface = Typeface.MONOSPACE
      background = FridayOsTheme.pill(ctx, "#1B1B22", 18, "#2E2E36"); setPadding(dp(14), dp(12), dp(14), dp(12)); maxLines = 3
    }
    termPanel.addView(etCmd, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(8)
    })
    val btnRunCmd = Button(ctx).apply {
      text = "Run on Laptop"; isAllCaps = false; textSize = 14f; typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.parseColor(FridayOsTheme.BLACK)); background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 24)
      setOnClickListener { execLapCmd() }
    }
    termPanel.addView(btnRunCmd, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46)).apply { bottomMargin = dp(10) })
    termOutTv = TextView(ctx).apply {
      text = "Ready to execute on laptop."; setTextColor(Color.parseColor("#E4E4E7")); textSize = 12f; typeface = Typeface.MONOSPACE
      background = FridayOsTheme.pill(ctx, "#17171B", 20, "#2A2A32"); setPadding(dp(14), dp(12), dp(14), dp(12))
      setTextIsSelectable(true)
    }
    termPanel.addView(termOutTv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

    // 3. FILES PANEL
    filesPanel = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
    val fHead = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    filesPathTv = TextView(ctx).apply {
      text = "Home"; setTextColor(Color.parseColor(FridayOsTheme.LIME)); textSize = 12f; typeface = Typeface.MONOSPACE
    }
    val btnUp = TextView(ctx).apply {
      text = "Up"; setTextColor(Color.parseColor(FridayOsTheme.BLACK)); textSize = 12f; typeface = Typeface.DEFAULT_BOLD
      background = FridayOsTheme.pill(ctx, FridayOsTheme.WHITE, 99); setPadding(dp(14), dp(6), dp(14), dp(6))
      setOnClickListener { if (parentDir.isNotEmpty()) loadFiles(parentDir) }
    }
    fHead.addView(filesPathTv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    fHead.addView(btnUp)
    filesPanel.addView(fHead, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(10)
    })
    filesListCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    filesPanel.addView(filesListCol)

    bodyHost.addView(appsPanel)
    bodyHost.addView(termPanel)
    bodyHost.addView(filesPanel)
    bodyScroll.addView(bodyHost)
    root.addView(bodyScroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
    switchMode("apps")
  }

  fun open() {
    root.animate().cancel()
    root.visibility = View.VISIBLE
    root.alpha = 0f
    root.translationX = dp(44).toFloat()
    root.bringToFront()
    root.animate().alpha(1f).translationX(0f).setDuration(260L)
      .setInterpolator(android.view.animation.DecelerateInterpolator(1.8f)).start()
    refreshStatus()
  }

  private fun switchMode(mode: String) {
    activeMode = mode
    appsPanel.visibility = if (mode == "apps") View.VISIBLE else View.GONE
    termPanel.visibility = if (mode == "terminal") View.VISIBLE else View.GONE
    filesPanel.visibility = if (mode == "files") View.VISIBLE else View.GONE
    tabBtns.forEach { (id, tv) ->
      val on = id == mode
      tv.background = FridayOsTheme.pill(ctx, if (on) FridayOsTheme.VIOLET else "#1E1E24", 99)
      tv.setTextColor(Color.parseColor(if (on) FridayOsTheme.BLACK else "#A1A1AA"))
    }
    if (mode == "files") loadFiles(currentDir)
  }

  private fun lapConfig(): Pair<String, String> {
    val p = ctx.getSharedPreferences("friday_os_prefs", Context.MODE_PRIVATE)
    return (p.getString("lap_host", "") ?: "") to (p.getString("lap_token", "") ?: "")
  }

  private fun refreshStatus() {
    val (host, tok) = lapConfig()
    if (host.isEmpty() || tok.isEmpty()) {
      statusPillTv.text = "Laptop not paired — Tap to enter 6-digit key"
      statusPillTv.background = FridayOsTheme.pill(ctx, FridayOsTheme.VIOLET, 99)
      return
    }
    thread {
      val res = lapReq("GET", host, tok, "/api/status", null)
      root.post {
        if (res != null && res.optBoolean("ok", false)) {
          val hn = res.optString("hostname", "Laptop")
          val ram = res.optInt("ramUsedPct", 0)
          statusPillTv.text = "Connected · $hn · RAM $ram%"
          statusPillTv.background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 99)
          if (currentDir.isEmpty()) currentDir = res.optString("homeDir", "")
        } else {
          statusPillTv.text = "Laptop offline ($host) — Tap to re-pair"
          statusPillTv.background = FridayOsTheme.pill(ctx, FridayOsTheme.VIOLET, 99)
        }
      }
    }
  }

  private fun launchLapApp(app: String, arg: String) {
    val (host, tok) = lapConfig()
    if (host.isEmpty() || tok.isEmpty()) { onOpenPairing(); return }
    thread {
      val res = lapReq("POST", host, tok, "/api/app", JSONObject().put("app", app).put("arg", arg))
      root.post {
        Toast.makeText(ctx, res?.optString("message") ?: "Laptop unreachable", Toast.LENGTH_SHORT).show()
      }
    }
  }

  private fun sendSystem(action: String) {
    val (host, tok) = lapConfig()
    if (host.isEmpty() || tok.isEmpty()) { onOpenPairing(); return }
    thread {
      val res = lapReq("POST", host, tok, "/api/system", JSONObject().put("action", action))
      root.post { Toast.makeText(ctx, res?.optString("message") ?: "Failed", Toast.LENGTH_SHORT).show() }
    }
  }

  private fun execLapCmd() {
    val (host, tok) = lapConfig()
    if (host.isEmpty() || tok.isEmpty()) { onOpenPairing(); return }
    val cmd = etCmd.text.toString().trim()
    if (cmd.isEmpty()) return
    termOutTv.text = "Running..."
    thread {
      val res = lapReq("POST", host, tok, "/api/exec", JSONObject().put("cmd", cmd))
      root.post {
        termOutTv.text = res?.optString("output")?.ifBlank { "(exit ${res.optInt("exitCode", 0)})" }
          ?: "Laptop unreachable"
      }
    }
  }

  private fun loadFiles(dir: String) {
    val (host, tok) = lapConfig()
    if (host.isEmpty() || tok.isEmpty()) return
    val q = if (dir.isNotEmpty()) "?path=${java.net.URLEncoder.encode(dir, "UTF-8")}" else ""
    thread {
      val res = lapReq("GET", host, tok, "/api/files$q", null)
      root.post {
        if (res == null || !res.optBoolean("ok", false)) return@post
        currentDir = res.optString("path", dir)
        parentDir = res.optString("parent", "")
        filesPathTv.text = currentDir
        filesListCol.removeAllViews()
        val arr = res.optJSONArray("entries") ?: return@post
        for (i in 0 until arr.length()) {
          val e = arr.getJSONObject(i)
          val isDir = e.optBoolean("isDir", false)
          val name = e.optString("name")
          val full = e.optString("fullPath")
          val row = TextView(ctx).apply {
            text = "${if (isDir) "[DIR] " else "      "}$name"
            setTextColor(Color.parseColor(if (isDir) FridayOsTheme.LIME else "#E4E4E7"))
            textSize = 13f; typeface = Typeface.MONOSPACE
            background = FridayOsTheme.pill(ctx, "#1B1B22", 14)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setOnClickListener {
              if (isDir) loadFiles(full)
              else launchLapApp("vscode", full)
            }
          }
          filesListCol.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(6)
          })
        }
      }
    }
  }

  private fun lapReq(method: String, host: String, tok: String, path: String, body: JSONObject?): JSONObject? = runCatching {
    val c = (URL("http://$host$path").openConnection() as HttpURLConnection).apply {
      requestMethod = method; connectTimeout = 2500; readTimeout = 15_000
      setRequestProperty("X-Lap-Token", tok)
      if (body != null) { doOutput = true; setRequestProperty("Content-Type", "application/json") }
    }
    if (body != null) OutputStreamWriter(c.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
    if (c.responseCode in 200..299) JSONObject(c.inputStream.bufferedReader().readText()) else null
  }.getOrNull()
}
