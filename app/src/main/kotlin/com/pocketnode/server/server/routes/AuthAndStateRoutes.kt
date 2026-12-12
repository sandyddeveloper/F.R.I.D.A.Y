package com.pocketnode.server.server.routes

import com.pocketnode.server.PocketNodeApp
import com.pocketnode.server.server.EmbeddedServer
import com.pocketnode.server.server.ServerService
import com.pocketnode.server.server.ShellSessionManager
import com.pocketnode.server.system.ApplianceController
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receiveText
import io.ktor.server.response.header
import io.ktor.server.response.respondText
import io.ktor.server.response.respondTextWriter
import io.ktor.server.routing.Routing
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

fun Routing.registerAuthAndStateRoutes(
  port: Int,
  appliance: ApplianceController,
  shellManager: ShellSessionManager,
  pendingPairs: ConcurrentHashMap<String, EmbeddedServer.PendingPair>,
  rng: SecureRandom,
  addCors: (ApplicationCall) -> Unit,
  isAuthorized: (ApplicationCall) -> Boolean,
  buildStateJson: () -> JSONObject,
  onApplianceUpdated: (String, String) -> Unit
) {
  val app = PocketNodeApp.instance

  get("/") {
    addCors(call)
    call.respondText(
      JSONObject().put("ok", true).put("service", "GravityPro Pure Server").toString(),
      ContentType.Application.Json
    )
  }

  get("/api/health") {
    addCors(call)
    val ip = appliance.getLocalIpAddress()
    val json = JSONObject().apply {
      put("ok", true)
      put("app", "GravityPro Server")
      put("version", "1.0.0")
      put("deviceName", app.db.getSetting("deviceName", "GravityPro"))
      put("ip", ip)
      put("port", port)
      put("wsUrl", "ws://$ip:$port/ws/shell")
      put("publicRelayUrl", app.db.getSetting("publicRelayUrl", ""))
      put("pureServerMode", app.db.getBoolean("pureServerMode", true))
      put("activeShells", shellManager.activeCount())
    }
    call.respondText(json.toString(), ContentType.Application.Json)
  }

  post("/api/pair/request") {
    addCors(call)
    val body = runCatching { JSONObject(call.receiveText()) }.getOrNull() ?: JSONObject()
    val deviceName = body.optString("deviceName", "Desktop Terminal").take(64)
    val platform = body.optString("platform", "desktop").take(32)
    val requestId = "pair_${System.currentTimeMillis()}_${rng.nextInt(9999)}"
    val code = "%06d".format(rng.nextInt(1_000_000))
    val expiresAt = System.currentTimeMillis() + 120_000L
    pendingPairs[requestId] = EmbeddedServer.PendingPair(requestId, code, deviceName, platform, expiresAt)
    app.db.log("pair", "Pairing requested by '$deviceName' — code: $code")
    val res = JSONObject().put("ok", true).put("requestId", requestId).put("expiresAt", expiresAt)
    call.respondText(res.toString(), ContentType.Application.Json)
  }

  post("/api/pair/confirm") {
    addCors(call)
    val body = runCatching { JSONObject(call.receiveText()) }.getOrNull() ?: JSONObject()
    val requestId = body.optString("requestId", "")
    val code = body.optString("code", "").trim()
    val pending = pendingPairs[requestId]
    if (pending == null || pending.expiresAt < System.currentTimeMillis()) {
      pendingPairs.remove(requestId)
      call.respondText(
        JSONObject().put("ok", false).put("error", "Pairing request expired or invalid").toString(),
        ContentType.Application.Json,
        HttpStatusCode.BadRequest
      )
      return@post
    }
    if (pending.code != code) {
      call.respondText(
        JSONObject().put("ok", false).put("error", "Invalid 6-digit pairing code").toString(),
        ContentType.Application.Json,
        HttpStatusCode.Unauthorized
      )
      return@post
    }
    pendingPairs.remove(requestId)
    val device = app.db.createPairedDevice(pending.deviceName, pending.platform)
    val res = JSONObject().apply {
      put("ok", true); put("token", device.token); put("deviceId", device.id); put("deviceName", device.name)
    }
    call.respondText(res.toString(), ContentType.Application.Json)
  }

  post("/api/auth/login") {
    addCors(call)
    val body = runCatching { JSONObject(call.receiveText()) }.getOrNull() ?: JSONObject()
    val username = body.optString("username", "").trim()
    val password = body.optString("password", "")
    val deviceName = body.optString("deviceName", "GravityPro Desktop").take(64)
    val platform = body.optString("platform", "desktop").take(32)
    if (!app.db.verifyRootCredentials(username, password)) {
      app.db.log("auth", "Failed root login attempt for '$username' from $deviceName")
      call.respondText(
        JSONObject().put("ok", false).put("error", "Invalid root username or password").toString(),
        ContentType.Application.Json,
        HttpStatusCode.Unauthorized
      )
      return@post
    }
    val device = app.db.createPairedDevice("$username@$deviceName", platform)
    val res = JSONObject().apply {
      put("ok", true); put("token", device.token); put("deviceId", device.id); put("deviceName", device.name); put("username", username)
    }
    call.respondText(res.toString(), ContentType.Application.Json)
  }

  get("/api/state") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false,\"error\":\"Unauthorized\"}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@get
    }
    call.respondText(buildStateJson().toString(), ContentType.Application.Json)
  }

  post("/api/appliance") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false,\"error\":\"Unauthorized\"}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@post
    }
    val body = runCatching { JSONObject(call.receiveText()) }.getOrNull() ?: JSONObject()
    val keys = listOf("pureServerMode", "kioskPinLock", "oledBlackout", "autoStartOnBoot", "publicRelayUrl", "deviceName")
    for (k in keys) {
      if (body.has(k)) {
        val v = body.get(k).toString()
        app.db.setSetting(k, v)
        onApplianceUpdated(k, v)
        app.db.log("appliance", "Updated $k = $v")
      }
    }
    call.respondText(buildStateJson().toString(), ContentType.Application.Json)
  }

  delete("/api/devices/{id}") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@delete
    }
    val ok = app.db.revokeDevice(call.parameters["id"] ?: "")
    call.respondText(JSONObject().put("ok", ok).toString(), ContentType.Application.Json)
  }

  get("/api/ai/runtime") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@get
    }
    val rt = ServerService.instance?.aiRuntime
    val res = JSONObject().apply {
      put("ok", true)
      put("status", rt?.status ?: "idle")
      put("stage", rt?.stage ?: "Not initialized")
      put("aiFolder", rt?.aiRootDir()?.absolutePath ?: "")
      put("ollamaRunning", rt?.isOllamaRunning() ?: false)
      put("gatewayRunning", rt?.isGatewayRunning() ?: false)
    }
    call.respondText(res.toString(), ContentType.Application.Json)
  }

  post("/api/ai/start") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@post
    }
    ServerService.instance?.aiRuntime?.ensureInitializedAndStart()
    call.respondText("{\"ok\":true}", ContentType.Application.Json)
  }

  post("/api/ai/stop") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@post
    }
    ServerService.instance?.aiRuntime?.stopAll()
    call.respondText("{\"ok\":true}", ContentType.Application.Json)
  }

  get("/api/events") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@get
    }
    call.response.header("Cache-Control", "no-cache")
    call.respondTextWriter(ContentType.Text.EventStream) {
      while (true) {
        write("event: state\n")
        write("data: ${buildStateJson()}\n\n")
        flush()
        delay(1500)
      }
    }
  }
}
