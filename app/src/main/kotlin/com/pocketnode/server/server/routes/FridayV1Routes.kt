package com.pocketnode.server.server.routes

import android.content.Context
import com.pocketnode.server.system.DeviceHealthMonitor
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

fun Route.registerFridayV1Routes(
  context: Context,
  addCors: (ApplicationCall) -> Unit,
  isAuthorized: (ApplicationCall) -> Boolean
) {
  suspend fun proxyToFastApi(call: ApplicationCall, method: String) {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false,\"error\":\"Unauthorized\"}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return
    }
    val tail = call.parameters.getAll("path")?.joinToString("/") ?: ""
    val qs = call.request.queryParameters.entries()
      .flatMap { (k, vs) -> vs.map { v -> "$k=${java.net.URLEncoder.encode(v, "UTF-8")}" } }
      .joinToString("&")
    val targetUrl = "http://127.0.0.1:8000/api/v1/$tail" + if (qs.isNotEmpty()) "?$qs" else ""
    val body = if (method == "POST") runCatching { call.receiveText() }.getOrDefault("{}") else null

    val (code, ctype, bytes) = withContext(Dispatchers.IO) {
      runCatching {
        val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
          requestMethod = method
          connectTimeout = 5000
          readTimeout = 30000
          setRequestProperty("Content-Type", "application/json")
          if (body != null) {
            doOutput = true
            outputStream.use { it.write(body.toByteArray()) }
          }
        }
        val status = conn.responseCode
        val ct = conn.contentType ?: "application/json"
        val stream = if (status in 200..299) conn.inputStream else conn.errorStream
        val raw = stream?.readBytes() ?: "{\"ok\":false}".toByteArray()
        conn.disconnect()
        Triple(status, ct, raw)
      }.getOrElse { e ->
        Triple(503, "application/json", "{\"ok\":false,\"error\":\"AI Gateway unavailable: ${e.message?.replace("\"", "'")}\"}".toByteArray())
      }
    }
    call.respondBytes(bytes, ContentType.parse(ctype), HttpStatusCode.fromValue(code))
  }

  get("/api/v1/device/native") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false,\"error\":\"Unauthorized\"}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@get
    }
    val json = DeviceHealthMonitor.snapshot(context)
    DeviceHealthMonitor.pushTelemetryAsync(context)
    call.respondText(json.toString(), ContentType.Application.Json)
  }

  get("/api/v1/{path...}") { proxyToFastApi(call, "GET") }
  post("/api/v1/{path...}") { proxyToFastApi(call, "POST") }
  delete("/api/v1/{path...}") { proxyToFastApi(call, "DELETE") }
}
