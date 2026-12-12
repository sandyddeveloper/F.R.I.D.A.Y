package com.pocketnode.server.server

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.pocketnode.server.MainActivity
import com.pocketnode.server.PocketNodeApp
import com.pocketnode.server.ai.AiRuntimeManager
import com.pocketnode.server.system.ApplianceController
import com.pocketnode.server.system.DeviceHealthMonitor
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class ServerService : Service() {
  private lateinit var appliance: ApplianceController
  private lateinit var shellManager: ShellSessionManager
  private lateinit var projectManager: ProjectManager
  lateinit var aiRuntime: AiRuntimeManager
    private set
  private var embeddedServer: EmbeddedServer? = null
  private val schedulerAlive = AtomicBoolean(true)

  override fun onCreate() {
    super.onCreate()
    instance = this
    appliance = ApplianceController(this)
    shellManager = ShellSessionManager()
    projectManager = ProjectManager()
    aiRuntime = AiRuntimeManager()

    createNotificationChannel()
    val app = PocketNodeApp.instance
    val port = app.db.getInt("port", 8765)
    val pureMode = app.db.getBoolean("pureServerMode", true)

    appliance.applyPureServerMode(pureMode)
    embeddedServer = EmbeddedServer(
      port = port,
      appliance = appliance,
      shellManager = shellManager,
      projectManager = projectManager,
      onApplianceUpdated = { key, value ->
        handleApplianceSettingChange(key, value)
      }
    ).also { it.start() }

    startForeground(NOTIF_ID, buildNotification(port))
    app.db.log("server", "GravityPro Server listening on ${appliance.getLocalIpAddress()}:$port")
    if (app.db.getBoolean("onboardingDone", false)) {
      aiRuntime.ensureInitializedAndStart()
    }
    startAutonomousLoop()
  }

  private fun startAutonomousLoop() {
    thread(isDaemon = true) {
      while (schedulerAlive.get()) {
        runCatching {
          DeviceHealthMonitor.pushTelemetryAsync(this)
          val conn = (URL("http://127.0.0.1:8000/api/v1/workflows/tick").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 2000
            readTimeout = 5000
          }
          conn.responseCode
          conn.disconnect()
        }
        Thread.sleep(15 * 60 * 1000L)
      }
    }
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    return START_STICKY
  }

  override fun onDestroy() {
    schedulerAlive.set(false)
    aiRuntime.stopAll()
    embeddedServer?.stop()
    appliance.releaseLocks()
    instance = null
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  fun getTelemetrySnapshot(): Map<String, Any> =
    appliance.getTelemetry(shellManager.activeCount())

  fun getPendingPairs(): List<EmbeddedServer.PendingPair> =
    embeddedServer?.getPendingPairsSnapshot() ?: emptyList()

  fun handleApplianceSettingChange(key: String, value: String) {
    val enabled = value.equals("true", ignoreCase = true)
    when (key) {
      "pureServerMode" -> appliance.applyPureServerMode(enabled)
      "oledBlackout", "kioskPinLock" -> onUiStateSync?.invoke(key, value)
    }
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val ch = NotificationChannel(
        CHANNEL_ID,
        "GravityPro Server",
        NotificationManager.IMPORTANCE_LOW
      ).apply {
        description = "Keeps GravityPro Pure Server running 24/7"
        setShowBadge(false)
      }
      val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      nm.createNotificationChannel(ch)
    }
  }

  private fun buildNotification(port: Int): Notification {
    val ip = appliance.getLocalIpAddress()
    val pi = PendingIntent.getActivity(
      this,
      0,
      Intent(this, MainActivity::class.java),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setContentTitle("GravityPro Pure Server Active")
      .setContentText("Listening on $ip:$port")
      .setSmallIcon(android.R.drawable.stat_sys_upload_done)
      .setOngoing(true)
      .setContentIntent(pi)
      .build()
  }

  companion object {
    private const val CHANNEL_ID = "pocketnode_server_channel"
    private const val NOTIF_ID = 1001
    var instance: ServerService? = null
      private set
    var onUiStateSync: ((key: String, value: String) -> Unit)? = null
  }
}
