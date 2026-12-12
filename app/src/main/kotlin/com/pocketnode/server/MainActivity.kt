package com.pocketnode.server

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.pocketnode.server.server.ServerService
import com.pocketnode.server.system.ApplianceController
import com.pocketnode.server.ui.AiMonitorView
import com.pocketnode.server.ui.EmeraldAuraBackground
import com.pocketnode.server.ui.EmeraldOrbView
import com.pocketnode.server.ui.FridayHomeView
import com.pocketnode.server.ui.HistoryChartView
import com.pocketnode.server.ui.IconKind
import com.pocketnode.server.ui.OnboardingView
import com.pocketnode.server.ui.RingGaugeView
import com.pocketnode.server.ui.UiTheme
import com.pocketnode.server.ui.VectorIconView

class MainActivity : ComponentActivity() {
  private lateinit var appliance: ApplianceController
  private val handler = Handler(Looper.getMainLooper())
  private var lastBlackoutTap = 0L
  private var syncingUi = false

  private lateinit var endpointText: TextView
  private lateinit var pureBadge: TextView
  private lateinit var uptimeVal: TextView
  private lateinit var shellsVal: TextView
  private lateinit var archVal: TextView
  private lateinit var cpuVal: TextView
  private lateinit var ramVal: TextView
  private lateinit var storageVal: TextView
  private lateinit var batteryVal: TextView

  private lateinit var mainHistoryChart: HistoryChartView
  private lateinit var cpuChart: HistoryChartView
  private lateinit var ramRing: RingGaugeView
  private lateinit var storageRing: RingGaugeView
  private lateinit var batteryChart: HistoryChartView

  private lateinit var pairCard: LinearLayout
  private lateinit var pairDevText: TextView
  private lateinit var pairCodeText: TextView

  private lateinit var permRow: LinearLayout
  private lateinit var btnBatteryPerm: Button
  private lateinit var btnDndPerm: Button

  private lateinit var swPure: Switch
  private lateinit var swKiosk: Switch
  private lateinit var swLauncher: Switch
  private lateinit var swAutoBoot: Switch

  private lateinit var blackoutOverlay: FrameLayout
  private lateinit var blackoutIp: TextView
  private lateinit var blackoutMeta: TextView
  private lateinit var onboardingOverlay: ScrollView
  private lateinit var fridayHomeView: FridayHomeView
  private lateinit var aiMonitorView: AiMonitorView
  private var activeTab = "friday"

  private val refreshTask = object : Runnable {
    override fun run() {
      refreshTelemetry()
      handler.postDelayed(this, 1500)
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    WindowCompat.setDecorFitsSystemWindows(window, false)
    window.statusBarColor = Color.TRANSPARENT
    window.navigationBarColor = Color.TRANSPARENT
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      window.isStatusBarContrastEnforced = false
      window.isNavigationBarContrastEnforced = false
    }
    appliance = ApplianceController(this)

    requestEssentialPermissions()
    ContextCompat.startForegroundService(this, Intent(this, ServerService::class.java))

    setContentView(buildNativeRackUi())
    applyImmersiveAndWindowFlags()
    refreshTelemetry()

    ServerService.onUiStateSync = { key, value ->
      runOnUiThread {
        applyImmersiveAndWindowFlags()
        if (key == "kioskPinLock") {
          if (value.equals("true", true)) runCatching { startLockTask() }
          else runCatching { stopLockTask() }
        }
        refreshTelemetry()
      }
    }

    onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
      override fun handleOnBackPressed() {
        if (!PocketNodeApp.instance.db.getBoolean("pureServerMode", true)) finish()
      }
    })
  }

  override fun onResume() {
    super.onResume()
    handler.post(refreshTask)
  }

  override fun onPause() {
    handler.removeCallbacks(refreshTask)
    super.onPause()
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus) applyImmersiveAndWindowFlags()
  }

  override fun onDestroy() {
    ServerService.onUiStateSync = null
    super.onDestroy()
  }

  private fun dp(v: Int): Int = UiTheme.dp(this, v)

  private fun buildNativeRackUi(): View {
    val root = FrameLayout(this)
    root.addView(EmeraldAuraBackground(this), FrameLayout.LayoutParams(
      FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
    ))
    val mainCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    ViewCompat.setOnApplyWindowInsetsListener(mainCol) { v, insets ->
      val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
      v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
      insets
    }

    // Top Header (transparent over emerald aura)
    val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(22), dp(16), dp(22), dp(8)) }
    val dot = View(this).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#10B981")) } }
    header.addView(dot, LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(10) })
    header.addView(TextView(this).apply {
      text = "F.R.I.D.A.Y"
      setTextColor(Color.parseColor("#F4F7F5"))
      textSize = 15f
      typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
      letterSpacing = 0.08f
    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    val btnBlackout = FrameLayout(this).apply {
      background = UiTheme.circleBg(this@MainActivity, "#0C1510", "#1C2F24")
      setOnClickListener { PocketNodeApp.instance.db.setSetting("oledBlackout", "true"); applyImmersiveAndWindowFlags(); refreshTelemetry() }
      addView(VectorIconView(this@MainActivity, IconKind.MOON, "#9CAEA3"), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
    }
    header.addView(btnBlackout, LinearLayout.LayoutParams(dp(38), dp(38)))
    mainCol.addView(header)

    val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
    val content = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(16), dp(14), dp(16), dp(28))
    }

    // Pairing Banner
    pairCard = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      background = UiTheme.cardBg(this@MainActivity, "#0E2418", "#10B981", 26)
      setPadding(dp(18), dp(16), dp(18), dp(16))
      visibility = View.GONE
    }
    val pairHead = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    pairHead.addView(TextView(this).apply {
      text = "DESKTOP PAIRING CODE"
      setTextColor(Color.parseColor("#6EE7B7"))
      textSize = 10f
      typeface = Typeface.DEFAULT_BOLD
      letterSpacing = 0.1f
    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    pairDevText = TextView(this).apply { setTextColor(Color.WHITE); textSize = 12f; typeface = Typeface.DEFAULT_BOLD }
    pairHead.addView(pairDevText)
    pairCard.addView(pairHead)
    pairCodeText = TextView(this).apply {
      text = "0 0 0 0 0 0"; setTextColor(Color.WHITE); textSize = 28f
      typeface = Typeface.MONOSPACE; gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(4))
    }
    pairCard.addView(pairCodeText)
    pairCard.addView(TextView(this).apply {
      text = "Enter this code in GravityPro Desktop"
      setTextColor(Color.parseColor("#9CA3AF")); textSize = 11f; gravity = Gravity.CENTER
    })
    content.addView(pairCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(12)
    })

    // Hero Endpoint Card
    val hero = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      background = UiTheme.cardBg(this@MainActivity, "#0E1C14", "#224230", 26)
      setPadding(dp(18), dp(18), dp(18), dp(18))
    }
    val heroTop = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.TOP }
    val epCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    epCol.addView(TextView(this).apply { text = "LISTEN ENDPOINT"; setTextColor(Color.parseColor("#8FA396")); textSize = 10f; letterSpacing = 0.1f })
    endpointText = TextView(this).apply { text = "0.0.0.0:8765"; setTextColor(Color.WHITE); textSize = 21f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD) }
    epCol.addView(endpointText)
    heroTop.addView(epCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    pureBadge = TextView(this).apply {
      text = "PURE LOCK"; setTextColor(Color.parseColor("#6EE7B7")); textSize = 10f; typeface = Typeface.DEFAULT_BOLD
      background = UiTheme.flatCardBg(this@MainActivity, "#102D1E", "#10B981", 99)
      setPadding(dp(12), dp(5), dp(12), dp(5))
    }
    heroTop.addView(pureBadge)
    hero.addView(heroTop)
    val metaRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(14), 0, 0) }
    uptimeVal = UiTheme.addMetaCol(this, metaRow, "UPTIME", "0s")
    shellsVal = UiTheme.addMetaCol(this, metaRow, "SHELLS", "0")
    archVal = UiTheme.addMetaCol(this, metaRow, "ARCH", "arm64")
    hero.addView(metaRow)
    UiTheme.addSegmentedBar(this, hero, 4, 5)
    content.addView(hero, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })

    UiTheme.addServerKeyCard(this, content)

    // Permissions Strip
    permRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; visibility = View.GONE }
    btnBatteryPerm = Button(this).apply {
      text = "Allow 24/7 Run"; isAllCaps = false; textSize = 12f; setTextColor(Color.parseColor("#D1E5D8"))
      background = UiTheme.flatCardBg(this@MainActivity, "#111A15", "#243D2E", 24)
      setOnClickListener { runCatching { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply { data = Uri.parse("package:$packageName") }) } }
    }
    btnDndPerm = Button(this).apply {
      text = "Allow DND Silence"; isAllCaps = false; textSize = 12f; setTextColor(Color.parseColor("#D1E5D8"))
      background = UiTheme.flatCardBg(this@MainActivity, "#111A15", "#243D2E", 24)
      setOnClickListener { runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) } }
    }
    permRow.addView(btnBatteryPerm, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(8) })
    permRow.addView(btnDndPerm, LinearLayout.LayoutParams(0, dp(42), 1f))
    content.addView(permRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })

    // Live 60s History Graph Card
    val histCard = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL; background = UiTheme.cardBg(this@MainActivity); setPadding(dp(16), dp(14), dp(16), dp(14))
    }
    val histHead = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    histHead.addView(TextView(this).apply {
      text = "LIVE TELEMETRY (60S)"; setTextColor(Color.parseColor("#8FA396")); textSize = 10f; typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.08f
    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    histHead.addView(TextView(this).apply { text = "● CPU   ● RAM"; setTextColor(Color.parseColor("#34D399")); textSize = 10f; typeface = Typeface.MONOSPACE })
    histCard.addView(histHead)
    mainHistoryChart = HistoryChartView(this, "#25E27C", "#6EE7B7", showGrid = true)
    histCard.addView(mainHistoryChart, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(90)).apply { topMargin = dp(8) })
    content.addView(histCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })

    // Row 1: Round Donut Charts (Memory & Storage Used)
    val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    UiTheme.addRingCard(this, row1, "MEMORY", "0 / 0 MB", "#25E27C", true).let { ramVal = it.first; ramRing = it.second }
    UiTheme.addRingCard(this, row1, "STORAGE USED", "0 / 0 GB", "#6EE7B7", false).let { storageVal = it.first; storageRing = it.second }
    content.addView(row1, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })

    // Row 2: Sparkline Cards (CPU & Power)
    val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    UiTheme.addMetricCard(this, row2, "CPU LOAD", "0%", "#25E27C", true).let { cpuVal = it.first; cpuChart = it.second }
    UiTheme.addMetricCard(this, row2, "POWER / TEMP", "0%", "#6EE7B7", false).let { batteryVal = it.first; batteryChart = it.second }
    content.addView(row2, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })

    // Appliance Lockdown
    val controls = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL; background = UiTheme.cardBg(this@MainActivity); setPadding(dp(16), dp(14), dp(16), dp(10))
    }
    controls.addView(TextView(this).apply {
      text = "APPLIANCE LOCKDOWN"; setTextColor(Color.parseColor("#8A919E")); textSize = 10f; typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.1f; setPadding(0, 0, 0, dp(8))
    })
    swPure = UiTheme.addToggleRow(this, controls, "Pure Server Mode", "Silence calls/DND, hold CPU & Wi-Fi locks", { syncingUi }) { on ->
      PocketNodeApp.instance.db.setSetting("pureServerMode", on.toString())
      ServerService.instance?.handleApplianceSettingChange("pureServerMode", on.toString())
      applyImmersiveAndWindowFlags()
    }
    swKiosk = UiTheme.addToggleRow(this, controls, "Kiosk Screen Pinning", "Lock device to GravityPro Server only", { syncingUi }) { on ->
      PocketNodeApp.instance.db.setSetting("kioskPinLock", on.toString())
      if (on) runCatching { startLockTask() } else runCatching { stopLockTask() }
    }
    swLauncher = UiTheme.addToggleRow(this, controls, "Dedicated Home Launcher", "Replace normal phone home screen with server", { syncingUi }) { on ->
      appliance.setPureLauncherEnabled(on)
      if (on) runCatching { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
    }
    swAutoBoot = UiTheme.addToggleRow(this, controls, "Auto-Start on Boot", "Boot directly into active server mode", { syncingUi }) { on ->
      PocketNodeApp.instance.db.setSetting("autoStartOnBoot", on.toString())
    }
    content.addView(controls)
    scroll.addView(content)
    val tabHost = FrameLayout(this)
    tabHost.addView(scroll, FrameLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT))

    aiMonitorView = AiMonitorView(this)
    aiMonitorView.root.visibility = View.GONE
    tabHost.addView(aiMonitorView.root, FrameLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT))

    fridayHomeView = FridayHomeView(this)
    tabHost.addView(fridayHomeView.root, FrameLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT))
    mainCol.addView(tabHost, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

    // Minimalist 3-icon floating bottom dock with crisp Canvas vector icons
    val navBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(28), dp(8), dp(28), dp(14)) }
    val iconRack = VectorIconView(this, IconKind.SERVER, "#6F8277")
    val iconAi = VectorIconView(this, IconKind.SLIDERS, "#6F8277")
    val orbIndicator = View(this).apply { background = UiTheme.flatCardBg(this@MainActivity, "#10B981", "#10B981", 99) }
    val selectTabFn: (String) -> Unit = { tab ->
      activeTab = tab
      scroll.visibility = if (tab == "rack") View.VISIBLE else View.GONE
      fridayHomeView.root.visibility = if (tab == "friday") View.VISIBLE else View.GONE
      aiMonitorView.root.visibility = if (tab == "ai") View.VISIBLE else View.GONE
      iconRack.setTint(if (tab == "rack") "#34D399" else "#6F8277")
      iconAi.setTint(if (tab == "ai") "#34D399" else "#6F8277")
      orbIndicator.visibility = if (tab == "friday") View.VISIBLE else View.INVISIBLE
      if (tab == "ai") aiMonitorView.refresh() else if (tab == "friday") fridayHomeView.refreshStatus()
    }
    val btnTabRack = FrameLayout(this).apply {
      setOnClickListener { selectTabFn("rack") }
      addView(iconRack, FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
    }
    val btnTabOrb = FrameLayout(this).apply {
      setOnClickListener { selectTabFn("friday") }
      addView(EmeraldOrbView(this@MainActivity), FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER))
    }
    val orbCol = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
      addView(btnTabOrb, LinearLayout.LayoutParams(dp(48), dp(44)))
      addView(orbIndicator, LinearLayout.LayoutParams(dp(22), dp(2.5f.toInt().coerceAtLeast(3))).apply { topMargin = dp(2) })
    }
    val btnTabAi = FrameLayout(this).apply {
      setOnClickListener { selectTabFn("ai") }
      addView(iconAi, FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
    }
    navBar.addView(btnTabRack, LinearLayout.LayoutParams(0, dp(48), 1f))
    navBar.addView(orbCol, LinearLayout.LayoutParams(0, dp(50), 1f))
    navBar.addView(btnTabAi, LinearLayout.LayoutParams(0, dp(48), 1f))
    selectTabFn("friday")
    mainCol.addView(navBar)
    root.addView(mainCol)

    // OLED Blackout Overlay
    blackoutOverlay = FrameLayout(this).apply {
      setBackgroundColor(Color.BLACK); visibility = View.GONE
      setOnClickListener {
        val now = System.currentTimeMillis()
        if (now - lastBlackoutTap < 350) {
          PocketNodeApp.instance.db.setSetting("oledBlackout", "false")
          applyImmersiveAndWindowFlags(); refreshTelemetry()
        }
        lastBlackoutTap = now
      }
    }
    val boCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; alpha = 0.48f }
    boCol.addView(TextView(this).apply { text = "GRAVITYPRO PURE SERVER"; setTextColor(Color.parseColor("#A1A1AA")); textSize = 11f; letterSpacing = 0.18f; gravity = Gravity.CENTER })
    blackoutIp = TextView(this).apply { text = "0.0.0.0:8765"; setTextColor(Color.parseColor("#E4E4E7")); textSize = 18f; typeface = Typeface.MONOSPACE; gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(4)) }
    boCol.addView(blackoutIp)
    blackoutMeta = TextView(this).apply { text = "UPTIME 0s"; setTextColor(Color.parseColor("#71717A")); textSize = 11f; typeface = Typeface.MONOSPACE; gravity = Gravity.CENTER }
    boCol.addView(blackoutMeta)
    boCol.addView(TextView(this).apply { text = "Double-tap anywhere to wake"; setTextColor(Color.parseColor("#52525B")); textSize = 11f; gravity = Gravity.CENTER; setPadding(0, dp(18), 0, 0) })
    blackoutOverlay.addView(boCol, FrameLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    root.addView(blackoutOverlay)

    onboardingOverlay = OnboardingView.build(this) {
      onboardingOverlay.visibility = View.GONE
      ServerService.instance?.aiRuntime?.ensureInitializedAndStart()
      refreshTelemetry()
    }
    onboardingOverlay.visibility = if (PocketNodeApp.instance.db.getBoolean("onboardingDone", false)) View.GONE else View.VISIBLE
    root.addView(onboardingOverlay, FrameLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT))
    return root
  }

  private fun refreshTelemetry() {
    val svc = ServerService.instance
    val db = PocketNodeApp.instance.db
    val port = db.getInt("port", 8765)
    val t = svc?.getTelemetrySnapshot() ?: appliance.getTelemetry(0)

    val ip = t["ip"]?.toString() ?: "0.0.0.0"
    val uptimeSec = (t["uptimeSec"] as? Number)?.toLong() ?: 0L
    val shells = (t["activeShells"] as? Number)?.toInt() ?: 0
    endpointText.text = "$ip:$port"
    blackoutIp.text = "$ip:$port"
    uptimeVal.text = UiTheme.formatUptime(uptimeSec)
    shellsVal.text = shells.toString()
    archVal.text = t["arch"]?.toString() ?: "arm64"
    blackoutMeta.text = "UPTIME ${UiTheme.formatUptime(uptimeSec)} • $shells SHELLS"

    val cpuPct = (t["cpuPercent"] as? Number)?.toFloat() ?: 0f
    val ramUsed = (t["ramUsedMb"] as? Number)?.toFloat() ?: 0f
    val ramTotal = ((t["ramTotalMb"] as? Number)?.toFloat() ?: 1f).coerceAtLeast(1f)
    val ramPct = (ramUsed / ramTotal) * 100f
    val stFree = (t["storageFreeGb"] as? Number)?.toFloat() ?: 0f
    val stTotal = ((t["storageTotalGb"] as? Number)?.toFloat() ?: 1f).coerceAtLeast(1f)
    val stUsed = (stTotal - stFree).coerceAtLeast(0f)
    val stUsedPct = (stUsed / stTotal) * 100f
    val batPct = (t["batteryPercent"] as? Number)?.toFloat() ?: 0f

    cpuVal.text = "${cpuPct.toInt()}%"
    ramVal.text = "${ramUsed.toInt()} / ${ramTotal.toInt()} MB"
    storageVal.text = "${String.format("%.1f", stUsed)} / ${String.format("%.1f", stTotal)} GB"
    val charging = if (t["isCharging"] == true) " ⚡" else ""
    batteryVal.text = "${batPct.toInt()}%$charging (${t["batteryTempC"] ?: 0}°C)"

    mainHistoryChart.pushSample(cpuPct, ramPct)
    cpuChart.pushSample(cpuPct)
    ramRing.setPercent(ramPct)
    storageRing.setPercent(stUsedPct)
    batteryChart.pushSample(batPct)

    val needBat = t["batteryExempt"] == false
    val needDnd = t["dndPolicyGranted"] == false
    btnBatteryPerm.visibility = if (needBat) View.VISIBLE else View.GONE
    btnDndPerm.visibility = if (needDnd) View.VISIBLE else View.GONE
    permRow.visibility = if (needBat || needDnd) View.VISIBLE else View.GONE

    val pending = svc?.getPendingPairs() ?: emptyList()
    if (pending.isNotEmpty()) {
      pairCard.visibility = View.VISIBLE
      pairDevText.text = pending[0].deviceName
      pairCodeText.text = pending[0].code.toCharArray().joinToString(" ")
    } else {
      pairCard.visibility = View.GONE
    }

    syncingUi = true
    val pureOn = db.getBoolean("pureServerMode", true)
    pureBadge.text = if (pureOn) "PURE LOCK" else "STANDARD"
    swPure.isChecked = pureOn
    swKiosk.isChecked = db.getBoolean("kioskPinLock", false)
    swLauncher.isChecked = t["pureLauncherEnabled"] == true
    swAutoBoot.isChecked = db.getBoolean("autoStartOnBoot", true)
    syncingUi = false

    blackoutOverlay.visibility = if (db.getBoolean("oledBlackout", false)) View.VISIBLE else View.GONE
    if (activeTab == "ai") aiMonitorView.refresh()
  }

  private fun applyImmersiveAndWindowFlags() {
    val db = PocketNodeApp.instance.db
    val pureMode = db.getBoolean("pureServerMode", true)
    val oledBlackout = db.getBoolean("oledBlackout", false)
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    window.attributes = window.attributes.apply {
      screenBrightness = if (oledBlackout) 0.01f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      window.insetsController?.let { c ->
        c.setSystemBarsAppearance(0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS)
        if (pureMode) {
          c.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
          c.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
          c.show(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
        }
      }
    } else {
      @Suppress("DEPRECATION")
      window.decorView.systemUiVisibility = if (pureMode) {
        (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
          or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
      } else {
        (View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
      }
    }
  }

  private fun requestEssentialPermissions() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
      ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
    }
  }
}
