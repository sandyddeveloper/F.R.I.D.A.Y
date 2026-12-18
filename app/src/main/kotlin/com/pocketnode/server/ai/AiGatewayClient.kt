package com.pocketnode.server.ai

import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object AiGatewayClient {
  private const val BASE = "http://127.0.0.1:8000"

  fun fetchMetrics(): JSONObject? = sendJson("GET", "$BASE/api/metrics", null, readTimeoutMs = 3000)

  fun fetchKeys(): JSONObject? = sendJson("GET", "$BASE/api/keys", null, readTimeoutMs = 3000)

  fun createKey(name: String): JSONObject? =
    sendJson("POST", "$BASE/api/keys", JSONObject().put("name", name))

  fun toggleKey(id: String, isActive: Boolean): JSONObject? =
    sendJson("PATCH", "$BASE/api/keys/$id", JSONObject().put("is_active", isActive))

  fun deleteKey(id: String): JSONObject? =
    sendJson("DELETE", "$BASE/api/keys/$id", null)

  fun setActiveModel(model: String): JSONObject? =
    sendJson("POST", "$BASE/api/config", JSONObject().put("active_model", model))

  fun setSpeedProfile(profile: String): JSONObject? =
    sendJson("POST", "$BASE/api/config", JSONObject().put("speed_profile", profile))

  fun pullModel(model: String): JSONObject? =
    sendJson("POST", "$BASE/api/models/pull", JSONObject().put("model", model), readTimeoutMs = 300_000)

  fun runBenchmark(model: String = ""): JSONObject? =
    sendJson("POST", "$BASE/api/benchmark/run", JSONObject().put("model", model), readTimeoutMs = 180_000)

  private fun sendJson(
    method: String,
    urlStr: String,
    body: JSONObject?,
    readTimeoutMs: Int = 10_000
  ): JSONObject? = runCatching {
    val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
      requestMethod = method
      connectTimeout = 2500
      readTimeout = readTimeoutMs
      if (body != null) {
        doOutput = true
        setRequestProperty("Content-Type", "application/json")
      }
    }
    try {
      if (body != null) {
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
      }
      if (conn.responseCode in 200..299) {
        JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
      } else null
    } finally {
      conn.disconnect()
    }
  }.getOrNull()
}
