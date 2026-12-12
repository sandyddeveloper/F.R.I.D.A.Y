package com.pocketnode.server.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Build
import java.security.MessageDigest
import java.security.SecureRandom

data class PairedDevice(
  val id: String,
  val name: String,
  val platform: String,
  val token: String,
  val createdAt: Long,
  val lastSeenAt: Long
)

data class AuditLog(
  val id: Long,
  val ts: Long,
  val category: String,
  val message: String
)

class ServerDb(context: Context) : SQLiteOpenHelper(context, "pocketnode.db", null, 1) {
  private val rng = SecureRandom()

  override fun onConfigure(db: SQLiteDatabase) {
    super.onConfigure(db)
    db.enableWriteAheadLogging()
  }

  override fun onCreate(db: SQLiteDatabase) {
    db.execSQL(
      """
      CREATE TABLE settings (
        k TEXT PRIMARY KEY,
        v TEXT NOT NULL
      )
      """.trimIndent()
    )
    db.execSQL(
      """
      CREATE TABLE paired_devices (
        id TEXT PRIMARY KEY,
        name TEXT NOT NULL,
        platform TEXT NOT NULL,
        token TEXT NOT NULL UNIQUE,
        created_at INTEGER NOT NULL,
        last_seen_at INTEGER NOT NULL
      )
      """.trimIndent()
    )
    db.execSQL(
      """
      CREATE TABLE audit_logs (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        ts INTEGER NOT NULL,
        category TEXT NOT NULL,
        message TEXT NOT NULL
      )
      """.trimIndent()
    )

    val defaults = mapOf(
      "port" to "8765",
      "pureServerMode" to "true",
      "kioskPinLock" to "false",
      "oledBlackout" to "false",
      "autoStartOnBoot" to "true",
      "publicRelayUrl" to "",
      "onboardingDone" to "false",
      "rootUsername" to "root",
      "rootPasswordHash" to "",
      "workspacePath" to "",
      "deviceName" to (Build.MODEL ?: "GravityPro-Android")
    )
    defaults.forEach { (k, v) ->
      db.insert("settings", null, ContentValues().apply {
        put("k", k)
        put("v", v)
      })
    }
  }

  override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

  fun getSetting(key: String, default: String = ""): String {
    readableDatabase.rawQuery("SELECT v FROM settings WHERE k = ?", arrayOf(key)).use { c ->
      return if (c.moveToFirst()) c.getString(0) else default
    }
  }

  fun setSetting(key: String, value: String) {
    writableDatabase.insertWithOnConflict(
      "settings",
      null,
      ContentValues().apply {
        put("k", key)
        put("v", value)
      },
      SQLiteDatabase.CONFLICT_REPLACE
    )
  }

  fun getOrCreateServerKey(): String {
    val existing = getSetting("serverKey", "").trim()
    if (existing.isNotEmpty()) return existing
    return rotateServerKey()
  }

  fun rotateServerKey(): String {
    val bytes = ByteArray(12)
    rng.nextBytes(bytes)
    val hex = bytes.joinToString("") { "%02x".format(it) }
    val key = "SRV-$hex"
    setSetting("serverKey", key)
    log("auth", "Generated new Server Key")
    return key
  }

  fun getBoolean(key: String, default: Boolean = false): Boolean =
    getSetting(key, default.toString()).equals("true", ignoreCase = true)

  fun getInt(key: String, default: Int): Int =
    getSetting(key, default.toString()).toIntOrNull() ?: default

  private fun sha256(input: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
  }

  fun setRootCredentials(username: String, password: String) {
    val cleanUser = username.trim().ifBlank { "root" }
    val salt = ByteArray(8).also { rng.nextBytes(it) }.joinToString("") { "%02x".format(it) }
    val hash = "$salt:${sha256("$salt:$password")}"
    setSetting("rootUsername", cleanUser)
    setSetting("rootPasswordHash", hash)
    log("auth", "Configured root user '$cleanUser'")
  }

  fun verifyRootCredentials(username: String, password: String): Boolean {
    val expectedUser = getSetting("rootUsername", "root")
    val stored = getSetting("rootPasswordHash", "")
    if (stored.isBlank() || !username.trim().equals(expectedUser, ignoreCase = false)) return false
    val parts = stored.split(":", limit = 2)
    if (parts.size != 2) return false
    val salt = parts[0]
    val expectedHash = parts[1]
    return sha256("$salt:$password") == expectedHash
  }

  fun allSettings(): Map<String, String> {
    val map = linkedMapOf<String, String>()
    readableDatabase.rawQuery("SELECT k, v FROM settings", null).use { c ->
      while (c.moveToNext()) {
        map[c.getString(0)] = c.getString(1)
      }
    }
    return map
  }

  fun createPairedDevice(name: String, platform: String): PairedDevice {
    val now = System.currentTimeMillis()
    val id = "dev_${now}_${rng.nextInt(9999)}"
    val bytes = ByteArray(24).also { rng.nextBytes(it) }
    val token = "pn_" + bytes.joinToString("") { "%02x".format(it) }
    writableDatabase.insert(
      "paired_devices",
      null,
      ContentValues().apply {
        put("id", id)
        put("name", name)
        put("platform", platform)
        put("token", token)
        put("created_at", now)
        put("last_seen_at", now)
      }
    )
    log("auth", "Paired desktop client '$name' ($platform)")
    return PairedDevice(id, name, platform, token, now, now)
  }

  fun findDeviceByToken(token: String): PairedDevice? {
    if (token.isBlank()) return null
    readableDatabase.rawQuery(
      "SELECT id, name, platform, token, created_at, last_seen_at FROM paired_devices WHERE token = ?",
      arrayOf(token)
    ).use { c ->
      if (!c.moveToFirst()) return null
      return PairedDevice(
        c.getString(0),
        c.getString(1),
        c.getString(2),
        c.getString(3),
        c.getLong(4),
        c.getLong(5)
      )
    }
  }

  fun touchDevice(token: String) {
    writableDatabase.update(
      "paired_devices",
      ContentValues().apply { put("last_seen_at", System.currentTimeMillis()) },
      "token = ?",
      arrayOf(token)
    )
  }

  fun listPairedDevices(): List<PairedDevice> {
    val list = mutableListOf<PairedDevice>()
    readableDatabase.rawQuery(
      "SELECT id, name, platform, token, created_at, last_seen_at FROM paired_devices ORDER BY last_seen_at DESC",
      null
    ).use { c ->
      while (c.moveToNext()) {
        list.add(
          PairedDevice(
            c.getString(0),
            c.getString(1),
            c.getString(2),
            c.getString(3),
            c.getLong(4),
            c.getLong(5)
          )
        )
      }
    }
    return list
  }

  fun revokeDevice(id: String): Boolean {
    val rows = writableDatabase.delete("paired_devices", "id = ?", arrayOf(id))
    if (rows > 0) log("auth", "Revoked paired device $id")
    return rows > 0
  }

  fun log(category: String, message: String) {
    writableDatabase.insert(
      "audit_logs",
      null,
      ContentValues().apply {
        put("ts", System.currentTimeMillis())
        put("category", category)
        put("message", message)
      }
    )
    writableDatabase.execSQL(
      "DELETE FROM audit_logs WHERE id NOT IN (SELECT id FROM audit_logs ORDER BY id DESC LIMIT 200)"
    )
  }

  fun recentLogs(limit: Int = 80): List<AuditLog> {
    val list = mutableListOf<AuditLog>()
    readableDatabase.rawQuery(
      "SELECT id, ts, category, message FROM audit_logs ORDER BY id DESC LIMIT ?",
      arrayOf(limit.toString())
    ).use { c ->
      while (c.moveToNext()) {
        list.add(AuditLog(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3)))
      }
    }
    return list
  }
}
