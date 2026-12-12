package com.pocketnode.server.server.routes

import android.util.Base64
import com.pocketnode.server.PocketNodeApp
import com.pocketnode.server.server.ProjectManager
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.Routing
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

fun Routing.registerFsAndProjectRoutes(
  projectManager: ProjectManager,
  addCors: (ApplicationCall) -> Unit,
  isAuthorized: (ApplicationCall) -> Boolean
) {
  val app = PocketNodeApp.instance

  fun resolveWorkspacePath(rel: String): File? {
    val root = app.activeWorkspaceDir().canonicalFile
    val clean = rel.trimStart('/', '\\')
    val target = if (clean.isBlank()) root else File(root, clean).canonicalFile
    return if (target.path.startsWith(root.path)) target else null
  }

  get("/api/fs/list") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@get
    }
    val rel = call.request.queryParameters["path"] ?: ""
    val target = resolveWorkspacePath(rel)
    if (target == null || !target.exists() || !target.isDirectory) {
      call.respondText("{\"ok\":false,\"error\":\"Directory not found\"}", ContentType.Application.Json, HttpStatusCode.NotFound)
      return@get
    }
    val wsRoot = app.activeWorkspaceDir().canonicalFile
    val entries = (target.listFiles() ?: emptyArray())
      .sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
      .map { f ->
        JSONObject().apply {
          put("name", f.name)
          put("path", f.relativeTo(wsRoot).path.replace('\\', '/'))
          put("isDir", f.isDirectory)
          put("size", if (f.isDirectory) 0L else f.length())
          put("modified", f.lastModified())
        }
      }
    val cwdRel = target.relativeTo(wsRoot).path.replace('\\', '/')
    val res = JSONObject().apply {
      put("ok", true); put("cwd", if (cwdRel == ".") "" else cwdRel); put("absPath", target.absolutePath); put("entries", JSONArray(entries))
    }
    call.respondText(res.toString(), ContentType.Application.Json)
  }

  get("/api/fs/read") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@get
    }
    val rel = call.request.queryParameters["path"] ?: ""
    val target = resolveWorkspacePath(rel)
    if (target == null || !target.exists() || !target.isFile) {
      call.respondText("{\"ok\":false,\"error\":\"File not found\"}", ContentType.Application.Json, HttpStatusCode.NotFound)
      return@get
    }
    if (target.length() > 10 * 1024 * 1024) {
      call.respondText("{\"ok\":false,\"error\":\"File exceeds 10MB limit\"}", ContentType.Application.Json, HttpStatusCode.PayloadTooLarge)
      return@get
    }
    val b64 = Base64.encodeToString(target.readBytes(), Base64.NO_WRAP)
    val res = JSONObject().apply {
      put("ok", true); put("name", target.name); put("path", rel); put("size", target.length()); put("contentB64", b64)
    }
    call.respondText(res.toString(), ContentType.Application.Json)
  }

  post("/api/fs/write") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@post
    }
    val body = runCatching { JSONObject(call.receiveText()) }.getOrNull() ?: JSONObject()
    val rel = body.optString("path", "")
    val target = resolveWorkspacePath(rel)
    if (target == null || rel.isBlank()) {
      call.respondText("{\"ok\":false,\"error\":\"Invalid path\"}", ContentType.Application.Json, HttpStatusCode.BadRequest)
      return@post
    }
    target.parentFile?.mkdirs()
    val bytes = if (body.has("contentB64")) Base64.decode(body.getString("contentB64"), Base64.DEFAULT)
    else body.optString("content", "").toByteArray(Charsets.UTF_8)
    target.writeBytes(bytes)
    app.db.log("fs", "Wrote ${bytes.size}B -> $rel")
    call.respondText(JSONObject().put("ok", true).put("path", rel).put("size", bytes.size).toString(), ContentType.Application.Json)
  }

  post("/api/fs/mkdir") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@post
    }
    val body = runCatching { JSONObject(call.receiveText()) }.getOrNull() ?: JSONObject()
    val rel = body.optString("path", "")
    val target = resolveWorkspacePath(rel)
    if (target == null || rel.isBlank()) {
      call.respondText("{\"ok\":false,\"error\":\"Invalid path\"}", ContentType.Application.Json, HttpStatusCode.BadRequest)
      return@post
    }
    target.mkdirs()
    call.respondText(JSONObject().put("ok", true).put("path", rel).toString(), ContentType.Application.Json)
  }

  delete("/api/fs/delete") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@delete
    }
    val rel = call.request.queryParameters["path"] ?: ""
    val target = resolveWorkspacePath(rel)
    if (target == null || rel.isBlank() || target == app.homeDir || target == app.activeWorkspaceDir()) {
      call.respondText("{\"ok\":false,\"error\":\"Cannot delete protected path\"}", ContentType.Application.Json, HttpStatusCode.BadRequest)
      return@delete
    }
    val ok = target.deleteRecursively()
    if (ok) app.db.log("fs", "Deleted $rel")
    call.respondText(JSONObject().put("ok", ok).toString(), ContentType.Application.Json)
  }

  get("/sites/{project}/{path...}") {
    addCors(call)
    val project = call.parameters["project"] ?: ""
    val rel = call.parameters.getAll("path")?.joinToString("/") ?: ""
    val file = projectManager.resolveStaticFile(project, rel)
    if (file == null) {
      call.respondText("Site or file not found", ContentType.Text.Plain, HttpStatusCode.NotFound)
      return@get
    }
    val ct = when (file.extension.lowercase()) {
      "html", "htm" -> ContentType.Text.Html
      "css" -> ContentType.Text.CSS
      "js", "mjs" -> ContentType.Application.JavaScript
      "json" -> ContentType.Application.Json
      "svg" -> ContentType.Image.SVG
      "png" -> ContentType.Image.PNG
      "jpg", "jpeg" -> ContentType.Image.JPEG
      "webp" -> ContentType.parse("image/webp")
      "wasm" -> ContentType.parse("application/wasm")
      else -> ContentType.Application.OctetStream
    }
    call.respondBytes(file.readBytes(), ct)
  }

  get("/api/projects") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@get
    }
    call.respondText(JSONObject().put("ok", true).put("projects", projectManager.listProjects()).toString(), ContentType.Application.Json)
  }

  post("/api/projects/deploy") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@post
    }
    val body = JSONObject(call.receiveText())
    val arr = body.optJSONArray("files") ?: JSONArray()
    val files = (0 until arr.length()).map { i ->
      val item = arr.getJSONObject(i)
      item.getString("path") to Base64.decode(item.getString("contentB64"), Base64.DEFAULT)
    }
    val info = projectManager.deployFiles(
      body.optString("name", "app"),
      body.optString("mode", "static"),
      body.optString("startCmd", ""),
      body.optInt("port", 0),
      files
    )
    call.respondText(JSONObject().put("ok", true).put("project", info).toString(), ContentType.Application.Json)
  }

  post("/api/projects/deploy-zip") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@post
    }
    val body = JSONObject(call.receiveText())
    val info = projectManager.deployZip(
      body.optString("name", "app"),
      body.optString("mode", "static"),
      body.optString("startCmd", ""),
      body.optInt("port", 0),
      Base64.decode(body.getString("zipB64"), Base64.DEFAULT)
    )
    call.respondText(JSONObject().put("ok", true).put("project", info).toString(), ContentType.Application.Json)
  }

  post("/api/projects/{name}/start") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@post
    }
    val ok = projectManager.startProject(call.parameters["name"] ?: "")
    call.respondText(JSONObject().put("ok", ok).toString(), ContentType.Application.Json)
  }

  post("/api/projects/{name}/stop") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@post
    }
    val ok = projectManager.stopProject(call.parameters["name"] ?: "")
    call.respondText(JSONObject().put("ok", ok).toString(), ContentType.Application.Json)
  }

  get("/api/projects/{name}/logs") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@get
    }
    val logs = projectManager.getLogs(call.parameters["name"] ?: "")
    call.respondText(JSONObject().put("ok", true).put("logs", JSONArray(logs)).toString(), ContentType.Application.Json)
  }

  delete("/api/projects/{name}") {
    addCors(call)
    if (!isAuthorized(call)) {
      call.respondText("{\"ok\":false}", ContentType.Application.Json, HttpStatusCode.Unauthorized)
      return@delete
    }
    val ok = projectManager.deleteProject(call.parameters["name"] ?: "")
    call.respondText(JSONObject().put("ok", ok).toString(), ContentType.Application.Json)
  }
}
