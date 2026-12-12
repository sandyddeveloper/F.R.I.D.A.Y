package com.pocketnode.server.server.routes

import com.pocketnode.server.PocketNodeApp
import com.pocketnode.server.db.TodoStore
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondText
import io.ktor.server.routing.Routing
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import org.json.JSONObject

fun Routing.registerTodoRoutes(
  addCors: (ApplicationCall) -> Unit,
  isAuthorized: (ApplicationCall) -> Boolean
) {
  val store = TodoStore(PocketNodeApp.instance.db)

  get("/api/todos") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false,\"error\":\"Unauthorized\"}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@get
    }
    val arr = store.listJson()
    val now = System.currentTimeMillis()
    var pending = 0
    var dueNow = 0
    for (i in 0 until arr.length()) {
      val t = arr.getJSONObject(i)
      if (!t.optBoolean("done", false)) {
        pending++
        val rem = t.optLong("remindAt", 0L)
        if (rem in 1..now) dueNow++
      }
    }
    val res = JSONObject().put("ok", true).put("todos", arr).put("pendingCount", pending).put("dueCount", dueNow)
    call.respondText(res.toString(), ContentType.Application.Json)
  }

  post("/api/todos") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false,\"error\":\"Unauthorized\"}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@post
    }
    val body = runCatching { JSONObject(call.receiveText()) }.getOrNull() ?: JSONObject()
    val created = store.create(body)
    if (created == null) {
      call.respondText("{\"ok\":false,\"error\":\"title required\"}", ContentType.Application.Json, HttpStatusCode.BadRequest)
      return@post
    }
    call.respondText(JSONObject().put("ok", true).put("todo", created).toString(), ContentType.Application.Json)
  }

  patch("/api/todos/{id}") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false,\"error\":\"Unauthorized\"}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@patch
    }
    val id = call.parameters["id"].orEmpty()
    val body = runCatching { JSONObject(call.receiveText()) }.getOrNull() ?: JSONObject()
    val updated = store.update(id, body)
    if (updated == null) {
      call.respondText("{\"ok\":false,\"error\":\"Todo not found\"}", ContentType.Application.Json, HttpStatusCode.NotFound)
      return@patch
    }
    call.respondText(JSONObject().put("ok", true).put("todo", updated).toString(), ContentType.Application.Json)
  }

  delete("/api/todos/{id}") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false,\"error\":\"Unauthorized\"}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@delete
    }
    val id = call.parameters["id"].orEmpty()
    val ok = store.delete(id)
    call.respondText(JSONObject().put("ok", ok).toString(), ContentType.Application.Json)
  }
}
