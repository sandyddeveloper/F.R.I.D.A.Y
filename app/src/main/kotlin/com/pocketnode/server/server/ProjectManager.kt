package com.pocketnode.server.server

import android.util.Base64
import com.pocketnode.server.PocketNodeApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipInputStream

class ProjectManager {
  data class RunningProject(
    val name: String,
    val process: Process,
    val readerJob: Job,
    val startedAt: Long = System.currentTimeMillis()
  )

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val running = ConcurrentHashMap<String, RunningProject>()
  private val logsMap = ConcurrentHashMap<String, ArrayDeque<String>>()

  private fun projectsRoot(): File =
    File(PocketNodeApp.instance.homeDir, "projects").apply { mkdirs() }

  fun sanitizeName(raw: String): String =
    raw.trim().lowercase().replace(Regex("[^a-z0-9_-]"), "-").trim('-').ifBlank { "app" }

  fun projectDir(name: String): File = File(projectsRoot(), sanitizeName(name))

  fun deployFiles(
    rawName: String,
    mode: String,
    startCmd: String,
    port: Int,
    files: List<Pair<String, ByteArray>>
  ): JSONObject {
    val name = sanitizeName(rawName)
    stopProject(name)
    val dir = projectDir(name)
    if (dir.exists()) dir.deleteRecursively()
    dir.mkdirs()

    var totalBytes = 0L
    for ((relRaw, bytes) in files) {
      val cleanRel = relRaw.replace('\\', '/').trimStart('/')
      if (cleanRel.isBlank() || cleanRel.contains("..")) continue
      val out = File(dir, cleanRel).canonicalFile
      if (!out.path.startsWith(dir.canonicalPath)) continue
      out.parentFile?.mkdirs()
      out.writeBytes(bytes)
      totalBytes += bytes.size
      if (out.name.endsWith(".sh") || !out.name.contains('.')) {
        runCatching { out.setExecutable(true, false) }
      }
    }

    saveMeta(dir, name, mode, startCmd, port, files.size, totalBytes)
    PocketNodeApp.instance.db.log("deploy", "Deployed project '$name' (${files.size} files, $mode)")
    if (mode == "process" && startCmd.isNotBlank()) {
      startProject(name)
    }
    return projectInfoJson(dir)
  }

  fun deployZip(
    rawName: String,
    mode: String,
    startCmd: String,
    port: Int,
    zipBytes: ByteArray
  ): JSONObject {
    val name = sanitizeName(rawName)
    stopProject(name)
    val dir = projectDir(name)
    if (dir.exists()) dir.deleteRecursively()
    dir.mkdirs()

    var count = 0
    var totalBytes = 0L
    ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        if (!entry.isDirectory) {
          val cleanRel = entry.name.replace('\\', '/').trimStart('/')
          if (cleanRel.isNotBlank() && !cleanRel.contains("..")) {
            val out = File(dir, cleanRel).canonicalFile
            if (out.path.startsWith(dir.canonicalPath)) {
              out.parentFile?.mkdirs()
              val data = zis.readBytes()
              out.writeBytes(data)
              totalBytes += data.size
              count++
              if (out.name.endsWith(".sh") || !out.name.contains('.')) {
                runCatching { out.setExecutable(true, false) }
              }
            }
          }
        }
        zis.closeEntry()
        entry = zis.nextEntry
      }
    }

    saveMeta(dir, name, mode, startCmd, port, count, totalBytes)
    PocketNodeApp.instance.db.log("deploy", "Deployed ZIP project '$name' ($count files, $mode)")
    if (mode == "process" && startCmd.isNotBlank()) {
      startProject(name)
    }
    return projectInfoJson(dir)
  }

  private fun saveMeta(
    dir: File,
    name: String,
    mode: String,
    startCmd: String,
    port: Int,
    fileCount: Int,
    totalBytes: Long
  ) {
    val meta = JSONObject().apply {
      put("name", name)
      put("mode", mode)
      put("startCmd", startCmd)
      put("port", port)
      put("fileCount", fileCount)
      put("totalBytes", totalBytes)
      put("deployedAt", System.currentTimeMillis())
    }
    File(dir, ".gravitypro.json").writeText(meta.toString())
  }

  fun listProjects(): JSONArray {
    val arr = JSONArray()
    val dirs = projectsRoot().listFiles()?.filter { it.isDirectory }?.sortedBy { it.name } ?: emptyList()
    for (d in dirs) {
      arr.put(projectInfoJson(d))
    }
    return arr
  }

  private fun projectInfoJson(dir: File): JSONObject {
    val metaFile = File(dir, ".gravitypro.json")
    val meta = runCatching { JSONObject(metaFile.readText()) }.getOrNull() ?: JSONObject()
    val name = meta.optString("name", dir.name)
    val mode = meta.optString("mode", "static")
    val isRunning = running.containsKey(name)
    return JSONObject().apply {
      put("name", name)
      put("mode", mode)
      put("startCmd", meta.optString("startCmd", ""))
      put("port", meta.optInt("port", 0))
      put("fileCount", meta.optInt("fileCount", 0))
      put("totalBytes", meta.optLong("totalBytes", 0L))
      put("deployedAt", meta.optLong("deployedAt", dir.lastModified()))
      put("running", isRunning)
      put("sitePath", "/sites/$name/")
    }
  }

  fun startProject(rawName: String): Boolean {
    val name = sanitizeName(rawName)
    val dir = projectDir(name)
    if (!dir.exists()) return false
    stopProject(name)

    val meta = runCatching { JSONObject(File(dir, ".gravitypro.json").readText()) }.getOrNull() ?: return false
    val cmd = meta.optString("startCmd", "").trim()
    val port = meta.optInt("port", 0)
    if (cmd.isBlank()) return false

    val prootPb = ServerService.instance?.aiRuntime?.buildProjectProcessBuilder(dir, cmd, port)
    val pb = prootPb ?: ProcessBuilder("/system/bin/sh", "-c", cmd).apply {
      directory(dir)
      environment()["HOME"] = PocketNodeApp.instance.homeDir.absolutePath
      if (port > 0) environment()["PORT"] = port.toString()
    }
    pb.redirectErrorStream(true)

    val proc = pb.start()
    val q = logsMap.getOrPut(name) { ArrayDeque() }
    synchronized(q) {
      q.clear()
      q.addLast("[gravitypro] started: $cmd")
    }

    val job = scope.launch {
      try {
        proc.inputStream.bufferedReader().useLines { lines ->
          lines.forEach { line ->
            if (!isActive) return@forEach
            synchronized(q) {
              if (q.size >= 200) q.removeFirst()
              q.addLast(line)
            }
          }
        }
      } catch (_: Throwable) {
      } finally {
        running.remove(name)
        synchronized(q) {
          q.addLast("[gravitypro] process exited")
        }
      }
    }
    running[name] = RunningProject(name, proc, job)
    PocketNodeApp.instance.db.log("deploy", "Started project '$name'")
    return true
  }

  fun stopProject(rawName: String): Boolean {
    val name = sanitizeName(rawName)
    val rp = running.remove(name) ?: return false
    rp.readerJob.cancel()
    runCatching { rp.process.destroyForcibly() }
    PocketNodeApp.instance.db.log("deploy", "Stopped project '$name'")
    return true
  }

  fun deleteProject(rawName: String): Boolean {
    val name = sanitizeName(rawName)
    stopProject(name)
    logsMap.remove(name)
    val dir = projectDir(name)
    val ok = dir.exists() && dir.deleteRecursively()
    if (ok) PocketNodeApp.instance.db.log("deploy", "Deleted project '$name'")
    return ok
  }

  fun getLogs(rawName: String): List<String> {
    val name = sanitizeName(rawName)
    val q = logsMap[name] ?: return emptyList()
    synchronized(q) { return q.toList() }
  }

  fun resolveStaticFile(rawName: String, relPath: String): File? {
    val name = sanitizeName(rawName)
    val dir = projectDir(name).canonicalFile
    if (!dir.exists()) return null
    val clean = relPath.trimStart('/', '\\')
    val candidate = if (clean.isBlank()) File(dir, "index.html") else File(dir, clean)
    val canonical = candidate.canonicalFile
    if (!canonical.path.startsWith(dir.path)) return null
    if (canonical.exists() && canonical.isFile) return canonical
    if (canonical.exists() && canonical.isDirectory) {
      val idx = File(canonical, "index.html")
      if (idx.exists() && idx.isFile) return idx
    }
    val fallback = File(dir, "index.html")
    if (clean.isNotBlank() && !clean.contains('.') && fallback.exists()) return fallback
    return null
  }
}
