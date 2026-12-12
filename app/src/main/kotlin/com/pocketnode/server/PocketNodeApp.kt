package com.pocketnode.server

import android.app.Application
import com.pocketnode.server.db.ServerDb
import java.io.File

class PocketNodeApp : Application() {
  lateinit var db: ServerDb
    private set

  lateinit var homeDir: File
    private set

  lateinit var workspaceDir: File
    private set

  override fun onCreate() {
    super.onCreate()
    instance = this
    homeDir = File(filesDir, "home").apply { mkdirs() }
    workspaceDir = File(homeDir, "workspace").apply { mkdirs() }
    File(homeDir, "bin").mkdirs()

    db = ServerDb(this)
    if (db.getSetting("workspacePath", "").isBlank()) {
      db.setSetting("workspacePath", workspaceDir.absolutePath)
    }
    syncShellRc()
    db.log("system", "GravityPro Server initialized")
  }

  fun activeWorkspaceDir(): File {
    val custom = db.getSetting("workspacePath", "").trim()
    if (custom.isNotBlank()) {
      val f = File(custom)
      if ((f.exists() || f.mkdirs()) && f.isDirectory && f.canWrite()) {
        return f
      }
    }
    return workspaceDir
  }

  fun syncShellRc() {
    val ws = activeWorkspaceDir().absolutePath
    val user = db.getSetting("rootUsername", "root").ifBlank { "root" }
    File(homeDir, ".profile").writeText(
      "export HOME=\"${homeDir.absolutePath}\"\n" +
        "export WORKSPACE=\"$ws\"\n" +
        "export USER=\"$user\"\n" +
        "export TERM=\"xterm-256color\"\n"
    )
    File(homeDir, ".mkshrc").writeText(
      "export HOME=\"${homeDir.absolutePath}\"\n" +
        "export WORKSPACE=\"$ws\"\n" +
        "export USER=\"$user\"\n" +
        "export TERM=\"xterm-256color\"\n" +
        "PS1='$user@gravitypro:\${PWD##*/} \$ '\n" +
        "alias ll='ls -la'\n" +
        "alias disk='df -h /data'\n" +
        "alias sysinfo='echo \"Model: \$(getprop ro.product.model) | Android: \$(getprop ro.build.version.release) | Arch: \$(uname -m)\"; uptime; df -h /data'\n" +
        "alias netinfo='echo \"WiFi IP: \$(getprop dhcp.wlan0.ipaddress)\"; echo \"Gateway: \$(getprop dhcp.wlan0.gateway)\"; echo \"DNS: \$(getprop net.dns1)\"'\n" +
        "alias ports='cat /proc/net/tcp /proc/net/tcp6 2>/dev/null | head -n 25'\n"
    )
  }

  companion object {
    lateinit var instance: PocketNodeApp
      private set
  }
}
