package com.pocketnode.server.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

object DeviceHealthMonitor {
  fun snapshot(context: Context): JSONObject {
    val batIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = batIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
    val status = batIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val mi = ActivityManager.MemoryInfo()
    am.getMemoryInfo(mi)
    val availMb = mi.availMem / (1024 * 1024)

    val thermalOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
      pm.currentThermalStatus < PowerManager.THERMAL_STATUS_SEVERE
    } else true

    return JSONObject()
      .put("ok", true)
      .put("battery_pct", pct)
      .put("charging", charging)
      .put("ram_avail_mb", availMb)
      .put("low_memory", mi.lowMemory)
      .put("thermal_ok", thermalOk)
  }

  fun pushTelemetryAsync(context: Context) {
    val snap = snapshot(context)
    thread(isDaemon = true) {
      runCatching {
        val body = JSONObject()
          .put("device_battery_pct", snap.getInt("battery_pct").toString())
          .put("device_ram_avail_mb", snap.getLong("ram_avail_mb").toString())
          .put("device_thermal_ok", if (snap.getBoolean("thermal_ok")) "1" else "0")
          .toString()
        val conn = (URL("http://127.0.0.1:8000/api/v1/device/telemetry").openConnection() as HttpURLConnection).apply {
          requestMethod = "POST"
          connectTimeout = 2000
          readTimeout = 2000
          setRequestProperty("Content-Type", "application/json")
          doOutput = true
          outputStream.use { it.write(body.toByteArray()) }
        }
        conn.responseCode
        conn.disconnect()
      }
    }
  }
}
