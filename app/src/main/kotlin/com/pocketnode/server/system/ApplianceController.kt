package com.pocketnode.server.system

import android.app.ActivityManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import java.io.RandomAccessFile
import java.net.Inet4Address
import java.net.NetworkInterface

class ApplianceController(private val context: Context) {
  private val startTimeMs = System.currentTimeMillis()
  private var wakeLock: PowerManager.WakeLock? = null
  private var wifiLock: WifiManager.WifiLock? = null

  private var prevCpuTotal = 0L
  private var prevCpuIdle = 0L

  fun applyPureServerMode(enabled: Boolean) {
    if (enabled) {
      acquireLocks()
      enableSilenceAndDnd(true)
    } else {
      releaseLocks()
      enableSilenceAndDnd(false)
    }
  }

  @Suppress("DEPRECATION")
  fun acquireLocks() {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    if (wakeLock == null) {
      wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PocketNode::PureServerWakeLock").apply {
        setReferenceCounted(false)
      }
    }
    if (wakeLock?.isHeld == false) {
      wakeLock?.acquire()
    }

    val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    if (wifiLock == null) {
      val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        WifiManager.WIFI_MODE_FULL_LOW_LATENCY
      } else {
        WifiManager.WIFI_MODE_FULL_HIGH_PERF
      }
      wifiLock = wm.createWifiLock(mode, "PocketNode::PureServerWifiLock").apply {
        setReferenceCounted(false)
      }
    }
    if (wifiLock?.isHeld == false) {
      wifiLock?.acquire()
    }
  }

  fun releaseLocks() {
    runCatching {
      if (wakeLock?.isHeld == true) wakeLock?.release()
      if (wifiLock?.isHeld == true) wifiLock?.release()
    }
  }

  fun isDndPolicyGranted(): Boolean {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    return nm.isNotificationPolicyAccessGranted
  }

  fun isDndActive(): Boolean {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    return nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_NONE ||
      nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY
  }

  fun enableSilenceAndDnd(silence: Boolean) {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if (nm.isNotificationPolicyAccessGranted) {
      runCatching {
        nm.setInterruptionFilter(
          if (silence) NotificationManager.INTERRUPTION_FILTER_NONE
          else NotificationManager.INTERRUPTION_FILTER_ALL
        )
      }
    }
    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    runCatching {
      if (silence) {
        if (nm.isNotificationPolicyAccessGranted) {
          am.ringerMode = AudioManager.RINGER_MODE_SILENT
        }
        am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
      } else if (nm.isNotificationPolicyAccessGranted) {
        am.ringerMode = AudioManager.RINGER_MODE_NORMAL
      }
    }
  }

  fun isBatteryOptimizationIgnored(): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
  }

  fun isPureLauncherEnabled(): Boolean {
    val cn = ComponentName(context.packageName, "${context.packageName}.PureServerHomeAlias")
    val state = context.packageManager.getComponentEnabledSetting(cn)
    return state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
  }

  fun setPureLauncherEnabled(enabled: Boolean) {
    val cn = ComponentName(context.packageName, "${context.packageName}.PureServerHomeAlias")
    val newState = if (enabled) {
      PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    } else {
      PackageManager.COMPONENT_ENABLED_STATE_DISABLED
    }
    context.packageManager.setComponentEnabledSetting(
      cn,
      newState,
      PackageManager.DONT_KILL_APP
    )
  }

  fun getLocalIpAddress(): String {
    return runCatching {
      NetworkInterface.getNetworkInterfaces().toList()
        .filter { it.isUp && !it.isLoopback }
        .flatMap { it.inetAddresses.toList() }
        .filterIsInstance<Inet4Address>()
        .firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }
        ?.hostAddress ?: "127.0.0.1"
    }.getOrDefault("127.0.0.1")
  }

  fun getCpuPercent(): Int {
    return runCatching {
      RandomAccessFile("/proc/stat", "r").use { raf ->
        val line = raf.readLine() ?: return 0
        val parts = line.trim().split(Regex("\\s+"))
        if (parts.size < 5) return 0
        val user = parts[1].toLong()
        val nice = parts[2].toLong()
        val system = parts[3].toLong()
        val idle = parts[4].toLong()
        val iowait = parts.getOrNull(5)?.toLongOrNull() ?: 0L
        val irq = parts.getOrNull(6)?.toLongOrNull() ?: 0L
        val softirq = parts.getOrNull(7)?.toLongOrNull() ?: 0L
        val total = user + nice + system + idle + iowait + irq + softirq
        val dTotal = total - prevCpuTotal
        val dIdle = (idle + iowait) - prevCpuIdle
        prevCpuTotal = total
        prevCpuIdle = idle + iowait
        if (dTotal <= 0) 0 else (((dTotal - dIdle).toDouble() / dTotal.toDouble()) * 100.0).toInt().coerceIn(0, 100)
      }
    }.getOrDefault(0)
  }

  fun getTelemetry(activeShells: Int): Map<String, Any> {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    am.getMemoryInfo(memInfo)
    val totalRamMb = (memInfo.totalMem / (1024 * 1024)).toInt()
    val availRamMb = (memInfo.availMem / (1024 * 1024)).toInt()
    val usedRamMb = (totalRamMb - availRamMb).coerceAtLeast(0)

    val stat = StatFs(Environment.getDataDirectory().path)
    val totalStorageGb = ((stat.blockCountLong * stat.blockSizeLong) / (1024.0 * 1024.0 * 1024.0))
    val freeStorageGb = ((stat.availableBlocksLong * stat.blockSizeLong) / (1024.0 * 1024.0 * 1024.0))

    val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
    val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
    val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

    return linkedMapOf(
      "ip" to getLocalIpAddress(),
      "uptimeSec" to ((System.currentTimeMillis() - startTimeMs) / 1000L),
      "cpuPercent" to getCpuPercent(),
      "ramUsedMb" to usedRamMb,
      "ramTotalMb" to totalRamMb,
      "storageFreeGb" to String.format("%.1f", freeStorageGb).toDouble(),
      "storageTotalGb" to String.format("%.1f", totalStorageGb).toDouble(),
      "batteryPercent" to batteryPct,
      "batteryTempC" to String.format("%.1f", tempTenths / 10.0).toDouble(),
      "isCharging" to isCharging,
      "activeShells" to activeShells,
      "wakeLockHeld" to (wakeLock?.isHeld == true),
      "wifiLockHeld" to (wifiLock?.isHeld == true),
      "dndPolicyGranted" to isDndPolicyGranted(),
      "dndActive" to isDndActive(),
      "batteryExempt" to isBatteryOptimizationIgnored(),
      "pureLauncherEnabled" to isPureLauncherEnabled(),
      "androidVersion" to Build.VERSION.RELEASE,
      "model" to Build.MODEL,
      "arch" to (Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a")
    )
  }
}
