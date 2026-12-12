package com.friday.os

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsetsController
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.friday.os.ui.AgentsAndApprovalsView
import com.friday.os.ui.AiHubView
import com.friday.os.ui.AutomationsView
import com.friday.os.ui.DashboardView
import com.friday.os.ui.FridayOsTheme
import com.friday.os.ui.InsightsView
import com.friday.os.ui.LapControllerView
import com.friday.os.ui.MemoryVaultView
import com.friday.os.ui.OsOnboardingFlows
import com.friday.os.ui.OsPetOverlayView
import com.friday.os.ui.OsProfileView
import com.friday.os.ui.OsScreens
import com.friday.os.ui.SettingsView
import com.friday.os.ui.TodoToolView
import com.friday.os.ui.ToolRunnerView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
  private var activeTab = "splash"
  private lateinit var hubUpdater: (String, String) -> Unit
  private lateinit var usageUpdater: (OsScreens.UsageSnapshot) -> Unit
  private lateinit var launcherLockUpdater: (Boolean) -> Unit
  private lateinit var toolRunner: ToolRunnerView
  private lateinit var todoTool: TodoToolView
  private lateinit var lapController: LapControllerView
  private lateinit var aiHubView: AiHubView
  private lateinit var agentsView: AgentsAndApprovalsView
  private lateinit var automationsView: AutomationsView
  private lateinit var memoryVaultView: MemoryVaultView
  private lateinit var insightsView: InsightsView
  private lateinit var settingsView: SettingsView
  private lateinit var dashboardView: DashboardView
  private var onAvatarPicked: ((Uri?) -> Unit)? = null
  private var pickedUri: Uri? = null
  private var syncBarsCallback: (() -> Unit)? = null

  private val voiceLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
    aiHubView.onVoiceResult(res.resultCode, res.data)
  }

  private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
    if (uri != null) {
      pickedUri = uri
      getSharedPreferences("friday_os_prefs", Context.MODE_PRIVATE).edit().putString("avatar_uri", uri.toString()).apply()
      onAvatarPicked?.invoke(uri)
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
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
      ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 102)
    }

    val prefs = getSharedPreferences("friday_os_prefs", Context.MODE_PRIVATE)
    val root = FrameLayout(this).apply { setBackgroundColor(Color.parseColor(FridayOsTheme.BLACK)) }
    val tabHost = FrameLayout(this)
    ViewCompat.setOnApplyWindowInsetsListener(tabHost) { v, insets ->
      val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
      v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
      insets
    }

    lateinit var selectTab: (String) -> Unit
    lateinit var hubView: View
    lateinit var onboardingView: View
    lateinit var pairingView: View
    lateinit var launcherView: View
    lateinit var usageView: View
    lateinit var profileView: View
    lateinit var profileRefresh: () -> Unit
    lateinit var onboardingPrefill: () -> Unit

    val splashView = OsOnboardingFlows.buildSplashView(this) {
      val done = prefs.getBoolean("onboarding_done", false)
      selectTab(if (done) "hub" else "onboarding")
    }

    val (onbV, onbImageCb, onbPrefill) = OsOnboardingFlows.buildOnboardingView(
      this,
      onPickImage = { pickImageLauncher.launch("image/*") },
      onContinue = { name, phone, email ->
        prefs.edit()
          .putString("user_name", name)
          .putString("user_phone", phone)
          .putString("user_email", email)
          .apply()
        val alreadyDone = prefs.getBoolean("onboarding_done", false)
        selectTab(if (alreadyDone) "profile" else "pairing")
      }
    )
    onboardingView = onbV
    onAvatarPicked = onbImageCb
    onboardingPrefill = onbPrefill

    pairingView = OsOnboardingFlows.buildPairingView(
      this,
      onPaired = { host, token, hostname ->
        prefs.edit()
          .putString("lap_host", host)
          .putString("lap_token", token)
          .putString("lap_hostname", hostname)
          .putBoolean("onboarding_done", true)
          .apply()
        Toast.makeText(this, "Connected to $hostname", Toast.LENGTH_SHORT).show()
        selectTab("hub")
      },
      onSkip = {
        prefs.edit().putBoolean("onboarding_done", true).apply()
        selectTab("hub")
      }
    )

    fun syncSystemBars(forceDark: Boolean = false) {
      val anyOverlayOpen = !forceDark && listOf(
        toolRunner.root, todoTool.root, lapController.root,
        aiHubView.root, agentsView.root, automationsView.root, memoryVaultView.root, insightsView.root,
        settingsView.root, dashboardView.root
      ).any { it.visibility == View.VISIBLE }
      val lightBg = !forceDark && !anyOverlayOpen && (activeTab == "hub" || activeTab == "onboarding")
      val bgHex = if (lightBg) FridayOsTheme.OFF_WHITE else FridayOsTheme.BLACK
      root.setBackgroundColor(Color.parseColor(bgHex))
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val lightFlag = if (lightBg) WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS else 0
        window.insetsController?.setSystemBarsAppearance(lightFlag, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS)
      }
    }
    syncBarsCallback = { syncSystemBars() }

    val openToolFn: (String) -> Unit = { id ->
      when (id) {
        "pair" -> selectTab("pairing")
        "todo" -> { todoTool.open(); syncSystemBars(forceDark = true) }
        "lap" -> { lapController.open(); syncSystemBars(forceDark = true) }
        "ai" -> { aiHubView.open(); syncSystemBars(forceDark = true) }
        "agents" -> { agentsView.open(); syncSystemBars(forceDark = true) }
        "automations" -> { automationsView.open(); syncSystemBars(forceDark = true) }
        "memory" -> { memoryVaultView.open(); syncSystemBars(forceDark = true) }
        "insights" -> { insightsView.open(); syncSystemBars(forceDark = true) }
        "settings" -> { settingsView.open(); syncSystemBars(forceDark = true) }
        "dashboard" -> { dashboardView.open(); syncSystemBars(forceDark = true) }
        else -> { toolRunner.open(id); syncSystemBars(forceDark = true) }
      }
    }

    val (hubV, hubFn) = OsScreens.buildHubScreen(
      this,
      onOpenTool = openToolFn,
      onOpenLauncher = { selectTab("launcher") },
      onOpenUsage = { selectTab("usage") },
      onOpenProfile = { selectTab("profile") }
    )
    hubView = hubV
    hubUpdater = hubFn

    val (profV, profRefresh) = OsProfileView.build(
      this,
      onBack = { selectTab("hub") },
      onEditProfile = { selectTab("onboarding") },
      onOpenPairing = { selectTab("pairing") }
    )
    profileView = profV
    profileRefresh = profRefresh

    val (launchV, launchLockFn) = OsScreens.buildLauncherScreen(
      this,
      onBack = { selectTab("hub") },
      onOpenTool = openToolFn,
      onOpenPairing = { selectTab("pairing") }
    )
    launcherView = launchV
    launcherLockUpdater = launchLockFn

    val (usageV, usageFn) = OsScreens.buildUsageScreen(
      this,
      onBack = { selectTab("hub") },
      onRefresh = { refreshLiveState() },
      onViewDetails = { toolRunner.open("widgets") }
    )
    usageView = usageV
    usageUpdater = usageFn

    toolRunner = ToolRunnerView(
      this,
      onBack = { closeOverlaySmooth(toolRunner.root) },
      onOpenPairing = { selectTab("pairing") }
    )
    todoTool = TodoToolView(
      this,
      onBack = { closeOverlaySmooth(todoTool.root) },
      onOpenPairing = { selectTab("pairing") }
    )
    lapController = LapControllerView(
      this,
      onBack = { closeOverlaySmooth(lapController.root) },
      onOpenPairing = { selectTab("pairing") }
    )
    aiHubView = AiHubView(
      this,
      onBack = { closeOverlaySmooth(aiHubView.root) },
      onLaunchVoice = { intent -> runCatching { voiceLauncher.launch(intent) } }
    )
    agentsView = AgentsAndApprovalsView(this, onBack = { closeOverlaySmooth(agentsView.root) })
    automationsView = AutomationsView(this, onBack = { closeOverlaySmooth(automationsView.root) })
    memoryVaultView = MemoryVaultView(this, onBack = { closeOverlaySmooth(memoryVaultView.root) })
    insightsView = InsightsView(this, onBack = { closeOverlaySmooth(insightsView.root) })
    val petOverlay = OsPetOverlayView(this).apply { visibility = View.GONE }
    settingsView = SettingsView(
      this,
      onBack = { closeOverlaySmooth(settingsView.root) },
      onOpenDashboard = { closeOverlaySmooth(settingsView.root); dashboardView.open(); syncSystemBars(forceDark = true) },
      onOpenPairing = { selectTab("pairing") },
      onOpenProfile = { selectTab("profile") },
      onPetToggled = { enabled -> petOverlay.visibility = if (enabled) View.VISIBLE else View.GONE }
    )
    dashboardView = DashboardView(
      this,
      onBack = { closeOverlaySmooth(dashboardView.root) },
      onOpenConfig = { closeOverlaySmooth(dashboardView.root); settingsView.open(); syncSystemBars(forceDark = true) },
      onOpenTool = openToolFn
    )

    listOf(
      splashView, onboardingView, pairingView, hubView, launcherView, usageView, profileView,
      toolRunner.root, todoTool.root, lapController.root,
      aiHubView.root, agentsView.root, automationsView.root, memoryVaultView.root, insightsView.root,
      settingsView.root, dashboardView.root
    ).forEach {
      tabHost.addView(it, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    }

    var currentView: View = splashView
    val decel = DecelerateInterpolator(1.8f)

    fun animateSwap(outgoing: View, incoming: View, forward: Boolean) {
      if (outgoing === incoming) return
      outgoing.animate().cancel()
      incoming.animate().cancel()
      val shift = resources.displayMetrics.density * 44f
      incoming.visibility = View.VISIBLE
      incoming.alpha = 0f
      incoming.translationX = if (forward) shift else -shift * 0.6f
      incoming.scaleX = if (forward) 0.97f else 1f
      incoming.scaleY = if (forward) 0.97f else 1f
      incoming.bringToFront()
      incoming.animate()
        .alpha(1f)
        .translationX(0f)
        .scaleX(1f)
        .scaleY(1f)
        .setDuration(300L)
        .setInterpolator(decel)
        .start()

      outgoing.animate()
        .alpha(0f)
        .translationX(if (forward) -shift * 0.5f else shift)
        .setDuration(230L)
        .setInterpolator(decel)
        .withEndAction {
          if (currentView !== outgoing) {
            outgoing.visibility = View.GONE
            outgoing.alpha = 1f
            outgoing.translationX = 0f
          }
        }
        .start()
      currentView = incoming
    }

    selectTab = { tab ->
      val prevTab = activeTab
      activeTab = tab
      if (toolRunner.root.visibility == View.VISIBLE) closeOverlaySmooth(toolRunner.root)
      if (todoTool.root.visibility == View.VISIBLE) closeOverlaySmooth(todoTool.root)
      if (lapController.root.visibility == View.VISIBLE) closeOverlaySmooth(lapController.root)
      if (aiHubView.root.visibility == View.VISIBLE) closeOverlaySmooth(aiHubView.root)
      if (agentsView.root.visibility == View.VISIBLE) closeOverlaySmooth(agentsView.root)
      if (automationsView.root.visibility == View.VISIBLE) closeOverlaySmooth(automationsView.root)
      if (memoryVaultView.root.visibility == View.VISIBLE) closeOverlaySmooth(memoryVaultView.root)
      if (insightsView.root.visibility == View.VISIBLE) closeOverlaySmooth(insightsView.root)
      if (settingsView.root.visibility == View.VISIBLE) closeOverlaySmooth(settingsView.root)
      if (dashboardView.root.visibility == View.VISIBLE) closeOverlaySmooth(dashboardView.root)
      val nextView = when (tab) {
        "splash" -> splashView
        "onboarding" -> onboardingView
        "pairing" -> pairingView
        "launcher" -> launcherView
        "usage" -> usageView
        "profile" -> profileView
        else -> hubView
      }
      val order = mapOf("splash" to 0, "onboarding" to 1, "pairing" to 2, "hub" to 3, "launcher" to 4, "usage" to 4, "profile" to 4)
      val forward = (order[tab] ?: 3) >= (order[prevTab] ?: 0)
      if (currentView === nextView) {
        nextView.visibility = View.VISIBLE
      } else {
        animateSwap(currentView, nextView, forward)
      }

      syncSystemBars()
      petOverlay.visibility = if (tab != "splash" && prefs.getBoolean("pet_enabled", true)) View.VISIBLE else View.GONE
      if (tab == "hub" || tab == "usage" || tab == "launcher") refreshLiveState()
      if (tab == "profile") profileRefresh()
      if (tab == "onboarding") onboardingPrefill()
    }

    root.addView(tabHost, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    root.addView(petOverlay, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    setContentView(root)
    listOf(onboardingView, pairingView, hubView, launcherView, usageView, profileView).forEach { it.visibility = View.GONE }
    splashView.visibility = View.VISIBLE
    currentView = splashView
    activeTab = "splash"

    onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
      override fun handleOnBackPressed() {
        when {
          aiHubView.root.visibility == View.VISIBLE -> closeOverlaySmooth(aiHubView.root)
          agentsView.root.visibility == View.VISIBLE -> closeOverlaySmooth(agentsView.root)
          automationsView.root.visibility == View.VISIBLE -> closeOverlaySmooth(automationsView.root)
          memoryVaultView.root.visibility == View.VISIBLE -> closeOverlaySmooth(memoryVaultView.root)
          insightsView.root.visibility == View.VISIBLE -> closeOverlaySmooth(insightsView.root)
          settingsView.root.visibility == View.VISIBLE -> closeOverlaySmooth(settingsView.root)
          dashboardView.root.visibility == View.VISIBLE -> closeOverlaySmooth(dashboardView.root)
          lapController.root.visibility == View.VISIBLE -> closeOverlaySmooth(lapController.root)
          todoTool.root.visibility == View.VISIBLE -> todoTool.close()
          toolRunner.root.visibility == View.VISIBLE -> closeOverlaySmooth(toolRunner.root)
          activeTab == "launcher" || activeTab == "usage" || activeTab == "profile" -> selectTab("hub")
          activeTab == "pairing" -> selectTab(if (prefs.getBoolean("onboarding_done", false)) "hub" else "onboarding")
          else -> finish()
        }
      }
    })
  }

  private fun closeOverlaySmooth(v: View) {
    if (v.visibility != View.VISIBLE) return
    v.animate().cancel()
    val shift = resources.displayMetrics.density * 48f
    v.animate()
      .alpha(0f)
      .translationX(shift)
      .setDuration(220L)
      .setInterpolator(DecelerateInterpolator(1.6f))
      .withEndAction {
        v.visibility = View.GONE
        v.alpha = 1f
        v.translationX = 0f
        syncBarsCallback?.invoke()
      }
      .start()
  }

  private fun refreshLiveState() {
    thread {
      val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
      val mi = ActivityManager.MemoryInfo()
      am.getMemoryInfo(mi)
      val usedGb = String.format("%.1f GB", (mi.totalMem - mi.availMem) / (1024.0 * 1024.0 * 1024.0))

      val prefs = getSharedPreferences("friday_os_prefs", Context.MODE_PRIVATE)
      val hostRaw = prefs.getString("server_host", "127.0.0.1:8765")?.trim().orEmpty().ifEmpty { "127.0.0.1:8765" }
      val base = if (hostRaw.startsWith("http")) hostRaw.trimEnd('/') else "http://$hostRaw"
      val key = prefs.getString("server_key", "")?.trim().orEmpty()
      val aiBase = base.replace(":8765", ":8000")

      val health = fetchJson("$aiBase/health", key)
      val v1Health = fetchJson("$base/api/v1/health", key)
      val aiOn = health?.optBoolean("ollama_online", false) == true || v1Health?.optBoolean("ok", false) == true
      val model = v1Health?.optString("active_model") ?: health?.optString("active_model", "offline") ?: "offline"
      val profile = v1Health?.optString("speed_profile", "turbo")?.replaceFirstChar { it.uppercase() } ?: if (aiOn) "Turbo" else "Standby"
      val memCount = v1Health?.optInt("memories_count", 0) ?: 0

      val stateRes = fetchJson("$base/api/state", key)
      val serverConnected = stateRes?.optBoolean("ok", false) == true
      val ramText = stateRes?.optJSONObject("telemetry")?.let { t ->
        val usedMb = t.optLong("ramUsedMb", 0L)
        if (usedMb > 0L) String.format("%.1f GB", usedMb / 1024.0) else usedGb
      } ?: usedGb

      val projRes = fetchJson("$base/api/projects", key)
      val arr = projRes?.optJSONArray("projects")
      var runningCount = 0
      if (arr != null) {
        for (i in 0 until arr.length()) {
          if (arr.getJSONObject(i).optBoolean("running", false)) runningCount++
        }
      }

      val lapHost = prefs.getString("lap_hostname", "")?.trim().orEmpty()
      val lapPaired = prefs.getString("lap_token", "")?.isNotEmpty() == true
      val lapText = if (lapPaired) lapHost.ifEmpty { "Paired" } else "Unpaired"
      val netText = if (serverConnected) hostRaw.substringBefore(":") else "Offline"

      // Dynamic proportional slice weights summing to 100%
      val wAi = if (aiOn) 38 else 14
      val wLap = if (lapPaired) 22 else 12
      val wApps = 14 + minOf(14, runningCount * 4)
      val wMem = 12 + minOf(14, memCount * 2)
      val wNet = if (serverConnected) 14 else 8
      val sum = (wAi + wLap + wApps + wMem + wNet).coerceAtLeast(1)
      val aiPct = (wAi * 100) / sum
      val lapPct = (wLap * 100) / sum
      val appsPct = (wApps * 100) / sum
      val memPct = (wMem * 100) / sum
      val netPct = (100 - aiPct - lapPct - appsPct - memPct).coerceAtLeast(1)

      runOnUiThread {
        launcherLockUpdater(serverConnected)
        hubUpdater("8 Apps", if (serverConnected) "Server Connected · $model" else "Laptop & AI Hub ready")
        usageUpdater(
          OsScreens.UsageSnapshot(
            ramText = ramText,
            modeText = profile,
            aiText = if (aiOn) model else "Offline",
            aiPct = aiPct,
            lapText = lapText,
            lapPct = lapPct,
            appsText = "$runningCount running",
            appsPct = appsPct,
            memText = "$memCount notes",
            memPct = memPct,
            netText = netText,
            netPct = netPct
          )
        )
      }
    }
  }

  private fun fetchJson(urlStr: String, key: String = ""): JSONObject? = runCatching {
    val c = (URL(urlStr).openConnection() as HttpURLConnection).apply {
      connectTimeout = 1500; readTimeout = 2000
      if (key.isNotEmpty()) {
        setRequestProperty("X-Server-Token", key)
        setRequestProperty("Authorization", "Bearer $key")
      }
    }
    if (c.responseCode in 200..299) JSONObject(c.inputStream.bufferedReader().readText()) else null
  }.getOrNull()
}
