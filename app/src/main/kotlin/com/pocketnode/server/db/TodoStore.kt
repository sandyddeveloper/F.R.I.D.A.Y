package com.pocketnode.server.db

import android.content.ContentValues
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Full-CRUD SQLite store for synced To-Do items & alerts across phone and paired laptop.
 */
class TodoStore(private val db: ServerDb) {
  private fun ensureTable() {
    db.writableDatabase.execSQL(
      """
      CREATE TABLE IF NOT EXISTS todos (
        id TEXT PRIMARY KEY,
        title TEXT NOT NULL,
        notes TEXT NOT NULL DEFAULT '',
        priority TEXT NOT NULL DEFAULT 'medium',
        category TEXT NOT NULL DEFAULT 'work',
        due_at INTEGER NOT NULL DEFAULT 0,
        remind_at INTEGER NOT NULL DEFAULT 0,
        done INTEGER NOT NULL DEFAULT 0,
        source_device TEXT NOT NULL DEFAULT 'phone',
        created_at INTEGER NOT NULL,
        updated_at INTEGER NOT NULL
      )
      """.trimIndent()
    )
  }

  fun listJson(): JSONArray {
    ensureTable()
    val arr = JSONArray()
    db.readableDatabase.rawQuery(
      "SELECT id, title, notes, priority, category, due_at, remind_at, done, source_device, created_at, updated_at " +
        "FROM todos ORDER BY done ASC, CASE priority WHEN 'high' THEN 0 WHEN 'medium' THEN 1 ELSE 2 END ASC, updated_at DESC",
      null
    ).use { c ->
      while (c.moveToNext()) {
        arr.put(
          JSONObject().apply {
            put("id", c.getString(0))
            put("title", c.getString(1))
            put("notes", c.getString(2))
            put("priority", c.getString(3))
            put("category", c.getString(4))
            put("dueAt", c.getLong(5))
            put("remindAt", c.getLong(6))
            put("done", c.getInt(7) == 1)
            put("sourceDevice", c.getString(8))
            put("createdAt", c.getLong(9))
            put("updatedAt", c.getLong(10))
          }
        )
      }
    }
    return arr
  }

  fun create(body: JSONObject): JSONObject? {
    ensureTable()
    val title = body.optString("title", "").trim()
    if (title.isEmpty()) return null
    val now = System.currentTimeMillis()
    val id = "td_${now}_${UUID.randomUUID().toString().take(6)}"
    val cv = ContentValues().apply {
      put("id", id)
      put("title", title.take(160))
      put("notes", body.optString("notes", "").trim().take(500))
      put("priority", body.optString("priority", "medium").lowercase().let { if (it in setOf("high", "medium", "low")) it else "medium" })
      put("category", body.optString("category", "work").lowercase().take(24))
      put("due_at", body.optLong("dueAt", 0L))
      put("remind_at", body.optLong("remindAt", 0L))
      put("done", if (body.optBoolean("done", false)) 1 else 0)
      put("source_device", body.optString("sourceDevice", "phone").take(40))
      put("created_at", now)
      put("updated_at", now)
    }
    db.writableDatabase.insert("todos", null, cv)
    db.log("todo", "Created: ${title.take(50)}")
    return getById(id)
  }

  fun update(id: String, body: JSONObject): JSONObject? {
    ensureTable()
    val existing = getById(id) ?: return null
    val now = System.currentTimeMillis()
    val cv = ContentValues().apply {
      if (body.has("title")) put("title", body.optString("title", existing.optString("title")).trim().take(160))
      if (body.has("notes")) put("notes", body.optString("notes", "").trim().take(500))
      if (body.has("priority")) put("priority", body.optString("priority", "medium").lowercase())
      if (body.has("category")) put("category", body.optString("category", "work").lowercase().take(24))
      if (body.has("dueAt")) put("due_at", body.optLong("dueAt", 0L))
      if (body.has("remindAt")) put("remind_at", body.optLong("remindAt", 0L))
      if (body.has("done")) put("done", if (body.optBoolean("done", false)) 1 else 0)
      put("updated_at", now)
    }
    db.writableDatabase.update("todos", cv, "id = ?", arrayOf(id))
    return getById(id)
  }

  fun delete(id: String): Boolean {
    ensureTable()
    val rows = db.writableDatabase.delete("todos", "id = ?", arrayOf(id))
    if (rows > 0) db.log("todo", "Deleted task $id")
    return rows > 0
  }

  private fun getById(id: String): JSONObject? {
    db.readableDatabase.rawQuery(
      "SELECT id, title, notes, priority, category, due_at, remind_at, done, source_device, created_at, updated_at FROM todos WHERE id = ?",
      arrayOf(id)
    ).use { c ->
      if (!c.moveToFirst()) return null
      return JSONObject().apply {
        put("id", c.getString(0))
        put("title", c.getString(1))
        put("notes", c.getString(2))
        put("priority", c.getString(3))
        put("category", c.getString(4))
        put("dueAt", c.getLong(5))
        put("remindAt", c.getLong(6))
        put("done", c.getInt(7) == 1)
        put("sourceDevice", c.getString(8))
        put("createdAt", c.getLong(9))
        put("updatedAt", c.getLong(10))
      }
    }
  }
}
