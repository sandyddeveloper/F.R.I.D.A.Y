package com.pocketnode.server.server

import com.pocketnode.server.PocketNodeApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedWriter
import java.io.OutputStreamWriter
import java.util.concurrent.ConcurrentHashMap

class ShellSessionManager {
  data class Session(
    val id: String,
    val clientName: String,
    val process: Process,
    val writer: BufferedWriter,
    val readerJob: Job,
    val createdAt: Long = System.currentTimeMillis()
  )

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val sessions = ConcurrentHashMap<String, Session>()

  fun activeCount(): Int = sessions.size

  fun listSessions(): List<Map<String, Any>> =
    sessions.values.map {
      mapOf(
        "id" to it.id,
        "clientName" to it.clientName,
        "createdAt" to it.createdAt
      )
    }

  fun openSession(
    sessionId: String,
    clientName: String,
    onOutput: suspend (String) -> Unit,
    onClosed: suspend () -> Unit
  ): Session {
    val app = PocketNodeApp.instance
    val wsDir = app.activeWorkspaceDir()
    val rootUser = app.db.getSetting("rootUsername", "root").ifBlank { "root" }
    val pb = ProcessBuilder("/system/bin/sh", "-i")
    pb.directory(wsDir)
    pb.redirectErrorStream(true)
    val env = pb.environment()
    env["HOME"] = app.homeDir.absolutePath
    env["WORKSPACE"] = wsDir.absolutePath
    env["USER"] = rootUser
    env["TERM"] = "xterm-256color"
    env["ENV"] = "${app.homeDir.absolutePath}/.mkshrc"
    env["PS1"] = "$rootUser@gravitypro:\${PWD##*/} \$ "
    env["PATH"] = "${app.homeDir.absolutePath}/bin:/system/bin:/system/xbin:/sbin:/vendor/bin"

    val process = pb.start()
    val writer = BufferedWriter(OutputStreamWriter(process.outputStream, Charsets.UTF_8))

    val readerJob = scope.launch {
      try {
        val input = process.inputStream
        val buf = ByteArray(4096)
        var strippedStartup = false
        while (isActive) {
          val read = input.read(buf)
          if (read == -1) break
          if (read > 0) {
            var text = String(buf, 0, read, Charsets.UTF_8)
            if (!strippedStartup) {
              text = text
                .replace("/system/bin/sh: can't find tty fd: No such device or address\n", "")
                .replace("/system/bin/sh: warning: won't have full job control\n", "")
              if (text.isNotEmpty()) strippedStartup = true
            }
            if (text.isNotEmpty()) onOutput(text)
          }
        }
      } catch (_: Throwable) {
      } finally {
        sessions.remove(sessionId)
        runCatching { process.destroy() }
        runCatching { onClosed() }
      }
    }

    val session = Session(sessionId, clientName, process, writer, readerJob)
    sessions[sessionId] = session
    return session
  }

  fun writeInput(sessionId: String, data: String) {
    val session = sessions[sessionId] ?: return
    runCatching {
      session.writer.write(data)
      session.writer.flush()
    }
  }

  fun sendSignal(sessionId: String, signal: String) {
    val session = sessions[sessionId] ?: return
    runCatching {
      when (signal.uppercase()) {
        "SIGINT" -> {
          session.writer.write("\u0003")
          session.writer.flush()
        }
        "SIGTERM", "SIGKILL" -> {
          session.process.destroyForcibly()
          closeSession(sessionId)
        }
      }
    }
  }

  fun closeSession(sessionId: String) {
    val session = sessions.remove(sessionId) ?: return
    session.readerJob.cancel()
    runCatching { session.writer.close() }
    runCatching { session.process.destroy() }
  }

  fun closeAll() {
    sessions.keys.toList().forEach { closeSession(it) }
  }
}
