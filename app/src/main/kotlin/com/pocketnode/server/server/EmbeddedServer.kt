package com.pocketnode.server.server

import com.pocketnode.server.PocketNodeApp
import com.pocketnode.server.server.routes.registerAuthAndStateRoutes
import com.pocketnode.server.server.routes.registerFridayV1Routes
import com.pocketnode.server.server.routes.registerFsAndProjectRoutes
import com.pocketnode.server.server.routes.registerTodoRoutes
import com.pocketnode.server.system.ApplianceController
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.header
import io.ktor.server.response.respondText
import io.ktor.server.routing.options
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.isActive
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

class EmbeddedServer(
  private val port: Int,
  private val appliance: ApplianceController,
  private val shellManager: ShellSessionManager,
  private val projectManager: ProjectManager,
  private val onApplianceUpdated: (key: String, value: String) -> Unit
) {
  data class PendingPair(
    val requestId: String,
    val code: String,
    val deviceName: String,
    val platform: String,
    val expiresAt: Long
  )

  private val rng = SecureRandom()
  private val pendingPairs = ConcurrentHashMap<String, PendingPair>()
  private var engine: EmbeddedServer<*, *>? = null

  fun start() {
    if (engine != null) return
    val app = PocketNodeApp.instance
    val server = embeddedServer(CIO, host = "0.0.0.0", port = port) {
      install(WebSockets)

      routing {
        options("/{...}") {
          addCors(call)
          call.respondText("", status = HttpStatusCode.NoContent)
        }

        registerAuthAndStateRoutes(
          port = port,
          appliance = appliance,
          shellManager = shellManager,
          pendingPairs = pendingPairs,
          rng = rng,
          addCors = ::addCors,
          isAuthorized = ::isAuthorized,
          buildStateJson = ::buildStateJson,
          onApplianceUpdated = onApplianceUpdated
        )

        registerFsAndProjectRoutes(
          projectManager = projectManager,
          addCors = ::addCors,
          isAuthorized = ::isAuthorized
        )

        registerTodoRoutes(
          addCors = ::addCors,
          isAuthorized = ::isAuthorized
        )

        registerFridayV1Routes(
          context = app,
          addCors = ::addCors,
          isAuthorized = ::isAuthorized
        )

        webSocket("/ws/shell") {
          val token = call.request.queryParameters["token"] ?: ""
          val isLocal = call.request.local.remoteHost in setOf("127.0.0.1", "::1", "localhost")
          val clientLabel = if (isLocal && token.isBlank()) {
            "Local Mobile Console"
          } else {
            val dev = app.db.findDeviceByToken(token)
            if (dev == null) {
              close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "Unauthorized"))
              return@webSocket
            }
            app.db.touchDevice(token)
            call.request.queryParameters["client"] ?: dev.name
          }

          val sessionId = "sh_${System.currentTimeMillis()}_${rng.nextInt(9999)}"
          app.db.log("shell", "Opened shell $sessionId ($clientLabel)")
          shellManager.openSession(
            sessionId = sessionId,
            clientName = clientLabel,
            onOutput = { text ->
              val msg = JSONObject().put("type", "output").put("data", text).toString()
              runCatching { send(Frame.Text(msg)) }
            },
            onClosed = {
              val msg = JSONObject().put("type", "output").put("data", "\r\n[session closed]\r\n").toString()
              runCatching { send(Frame.Text(msg)) }
            }
          )

          try {
            for (frame in incoming) {
              if (!isActive) break
              if (frame is Frame.Text) {
                val obj = runCatching { JSONObject(frame.readText()) }.getOrNull() ?: continue
                when (obj.optString("type")) {
                  "input" -> shellManager.writeInput(sessionId, obj.optString("data", ""))
                  "signal" -> shellManager.sendSignal(sessionId, obj.optString("data", "SIGINT"))
                }
              }
            }
          } finally {
            shellManager.closeSession(sessionId)
            app.db.log("shell", "Closed shell $sessionId")
          }
        }
      }
    }
    engine = server
    server.start(wait = false)
  }

  fun stop() {
    shellManager.closeAll()
    engine?.stop(300, 800)
    engine = null
  }

  private fun addCors(call: ApplicationCall) {
    call.response.header(HttpHeaders.AccessControlAllowOrigin, "*")
    call.response.header(HttpHeaders.AccessControlAllowMethods, "GET, POST, PUT, PATCH, DELETE, OPTIONS")
    call.response.header(HttpHeaders.AccessControlAllowHeaders, "Content-Type, X-Server-Token, Authorization")
  }

  private fun isAuthorized(call: ApplicationCall): Boolean {
    val host = call.request.local.remoteHost
    if (host == "127.0.0.1" || host == "::1" || host == "localhost") return true
    val authBearer = call.request.headers["Authorization"]?.removePrefix("Bearer ")?.trim().orEmpty()
    val token = (call.request.headers["X-Server-Token"] ?: call.request.queryParameters["token"] ?: authBearer).trim()
    if (token.isEmpty()) return false
    val db = PocketNodeApp.instance.db
    if (token == db.getOrCreateServerKey()) return true
    db.findDeviceByToken(token) ?: return false
    db.touchDevice(token)
    return true
  }

  private fun buildStateJson(): JSONObject {
    val db = PocketNodeApp.instance.db
    val now = System.currentTimeMillis()
    pendingPairs.entries.removeIf { it.value.expiresAt < now }

    val devicesArr = JSONArray().apply {
      db.listPairedDevices().forEach { d ->
        put(JSONObject().apply {
          put("id", d.id); put("name", d.name); put("platform", d.platform)
          put("createdAt", d.createdAt); put("lastSeenAt", d.lastSeenAt)
        })
      }
    }

    val pendingArr = JSONArray().apply {
      pendingPairs.values.forEach { p ->
        put(JSONObject().apply {
          put("requestId", p.requestId); put("code", p.code); put("deviceName", p.deviceName)
          put("platform", p.platform); put("expiresAt", p.expiresAt)
        })
      }
    }

    val shellsArr = JSONArray().apply { shellManager.listSessions().forEach { put(JSONObject(it)) } }

    val logsArr = JSONArray().apply {
      db.recentLogs().forEach { l ->
        put(JSONObject().apply { put("id", l.id); put("ts", l.ts); put("category", l.category); put("message", l.message) })
      }
    }

    return JSONObject().apply {
      put("ok", true)
      put("telemetry", JSONObject(appliance.getTelemetry(shellManager.activeCount())))
      put("settings", JSONObject(db.allSettings()))
      put("pairedDevices", devicesArr)
      put("pendingPairs", pendingArr)
      put("activeShells", shellsArr)
      put("logs", logsArr)
    }
  }

  fun getPendingPairsSnapshot(): List<PendingPair> {
    val now = System.currentTimeMillis()
    pendingPairs.entries.removeIf { it.value.expiresAt < now }
    return pendingPairs.values.toList()
  }
}
