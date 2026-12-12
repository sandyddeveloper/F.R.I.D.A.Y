package com.pocketnode.server.ai

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.pocketnode.server.PocketNodeApp

data class OllamaRuntimeConfig(
  val keepAlive: String = "-1",
  val flashAttention: String = "1",
  val kvCacheType: String = "q8_0",
  val numParallel: String = "1",
  val maxLoadedModels: String = "1",
  val maxQueue: String = "8"
) {
  fun toEnvExports(): String =
    "export OLLAMA_KEEP_ALIVE=$keepAlive " +
      "OLLAMA_FLASH_ATTENTION=$flashAttention " +
      "OLLAMA_KV_CACHE_TYPE=$kvCacheType " +
      "OLLAMA_NUM_PARALLEL=$numParallel " +
      "OLLAMA_MAX_LOADED_MODELS=$maxLoadedModels " +
      "OLLAMA_MAX_QUEUE=$maxQueue"
}

enum class AiSpeedProfile(
  val id: String,
  val contextSize: Int,
  val threadCount: Int,
  val maxTokens: Int,
  val batchSize: Int
) {
  TURBO("turbo", 512, 4, 96, 512),
  BALANCED("balanced", 1024, 4, 192, 256),
  QUALITY("quality", 2048, 4, 384, 256);

  companion object {
    fun fromId(id: String): AiSpeedProfile =
      entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: BALANCED
  }
}

object AiPerformanceManager {
  fun getBatteryTempC(): Float {
    val ctx = PocketNodeApp.instance
    val intent = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
    return tenths / 10f
  }

  fun getAvailRamMb(): Int {
    val am = PocketNodeApp.instance.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val info = ActivityManager.MemoryInfo()
    am.getMemoryInfo(info)
    return (info.availMem / (1024 * 1024)).toInt()
  }

  fun isThermalThrottled(): Boolean = getBatteryTempC() >= 42.0f

  fun recommendedProfile(): AiSpeedProfile {
    val availMb = getAvailRamMb()
    return when {
      isThermalThrottled() || availMb < 1800 -> AiSpeedProfile.TURBO
      availMb >= 3500 -> AiSpeedProfile.BALANCED
      else -> AiSpeedProfile.TURBO
    }
  }
}
