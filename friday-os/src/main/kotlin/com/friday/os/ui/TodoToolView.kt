package com.friday.os.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.friday.os.TodoAlarmService
import com.friday.os.TodoAlertReceiver
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

/**
 * Advanced To-Do tool with full CRUD synced to F.R.I.D.A.Y Server DB,
 * Neo-Brutalist due-now alert banner, and Android system notifications.
 */
class TodoToolView(
  private val ctx: Context,
  private val onBack: () -> Unit,
  private val onOpenPairing: () -> Unit
) {
  val root: LinearLayout = LinearLayout(ctx).apply {
    orientation = LinearLayout.VERTICAL
    background = FridayOsTheme.emeraldNoirBg()
    setPadding(dp(18), dp(14), dp(18), dp(14))
    visibility = View.GONE
  }

  private val alertCard: LinearLayout
  private val alertTitleTv: TextView
  private val alertSubTv: TextView
  private var dueAlertTodoId: String = ""

  private val summaryTv: TextView
  private val progressBar: OsBarView
  private val addBtn: TextView
  private val lockedCard: FrameLayout
  private val listScroll: ScrollView
  private val composerCard: LinearLayout
  private val etTitle: EditText
  private val etNotes: EditText
  private val btnSave: Button
  private val listCol: LinearLayout

  private var editingId: String? = null
  private var selPriority = "high"
  private var selCategory = "work"
  private var selRemindMin = 5
  private var activeFilter = "all"
  private var cachedTodos = JSONArray()
  private val notifiedIds = mutableSetOf<String>()

  private val priButtons = mutableMapOf<String, TextView>()
  private val catButtons = mutableMapOf<String, TextView>()
  private val remButtons = mutableMapOf<Int, TextView>()
  private val filterButtons = mutableMapOf<String, TextView>()

  private val handler = Handler(Looper.getMainLooper())
  private val syncTicker = object : Runnable {
    override fun run() {
      if (root.visibility == View.VISIBLE) {
        loadTodos()
        handler.postDelayed(this, 4000L)
      }
    }
  }

  private fun dp(v: Int): Int = FridayOsTheme.dp(ctx, v)

  init {
    TodoAlertReceiver.ensureChannel(ctx)

    // Top bar
    val top = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val backBtn = FridayOsMotion.pressable(FrameLayout(ctx).apply {
      background = FridayOsTheme.glassPill(ctx, 99)
      setOnClickListener { close() }
      addView(OsIconView(ctx, OsIcon.BACK, FridayOsTheme.TEXT_PRIMARY), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
    })
    addBtn = FridayOsMotion.pressable(TextView(ctx).apply {
      text = "+ New"; setTextColor(Color.parseColor(FridayOsTheme.ON_EMERALD)); textSize = 12f; typeface = Typeface.DEFAULT_BOLD
      gravity = Gravity.CENTER; background = FridayOsTheme.emeraldPill(ctx, 99)
      setPadding(dp(14), dp(8), dp(14), dp(8))
      setOnClickListener { toggleComposer(reset = true) }
    })
    top.addView(backBtn, LinearLayout.LayoutParams(dp(42), dp(42)))
    top.addView(TextView(ctx).apply {
      text = "To-Do & Alarms"; setTextColor(Color.parseColor(FridayOsTheme.TEXT_PRIMARY)); textSize = 18f
      typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    top.addView(addBtn)
    root.addView(top, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(12)
    })

    val (banner, bTitle, bSub) = TodoRowBuilder.buildAlertBanner(
      ctx,
      onDone = {
        TodoAlarmService.stop(ctx)
        if (dueAlertTodoId.isNotEmpty()) patchTodo(dueAlertTodoId, JSONObject().put("done", true))
      },
      onSnooze = {
        TodoAlarmService.stop(ctx)
        if (dueAlertTodoId.isNotEmpty()) {
          patchTodo(dueAlertTodoId, JSONObject().put("remindAt", System.currentTimeMillis() + 10 * 60_000L))
        }
      }
    )
    alertCard = banner; alertTitleTv = bTitle; alertSubTv = bSub
    root.addView(alertCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(10)
    })

    // Progress Header
    val progCard = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      background = FridayOsTheme.pill(ctx, "#1A1A20", 20, "#2B2B34")
      setPadding(dp(16), dp(12), dp(16), dp(12))
    }
    summaryTv = TextView(ctx).apply {
      text = "0 / 0 Completed"; setTextColor(Color.WHITE); textSize = 13f; typeface = Typeface.DEFAULT_BOLD
    }
    progCard.addView(summaryTv)
    progressBar = OsBarView(ctx, "#2E2E36", FridayOsTheme.LIME)
    progCard.addView(progressBar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(7)).apply { topMargin = dp(8) })
    root.addView(progCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(10)
    })

    // Filter Pills
    val fRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    listOf("all" to "All", "pending" to "Pending", "urgent" to "High", "done" to "Done").forEachIndexed { idx, (id, lbl) ->
      val b = TextView(ctx).apply {
        text = lbl; textSize = 12f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        setPadding(dp(8), dp(8), dp(8), dp(8))
        setOnClickListener { activeFilter = id; styleFilters(); renderList() }
      }
      filterButtons[id] = b
      fRow.addView(b, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
        if (idx < 3) marginEnd = dp(6)
      })
    }
    styleFilters()
    root.addView(fRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(10)
    })

    // Collapsible CRUD Composer Card
    composerCard = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      background = FridayOsTheme.pill(ctx, FridayOsTheme.OFF_WHITE, 24)
      setPadding(dp(16), dp(14), dp(16), dp(14))
      visibility = View.GONE
    }
    etTitle = EditText(ctx).apply {
      hint = "Task title..."; setHintTextColor(Color.parseColor("#71717A")); setTextColor(Color.parseColor(FridayOsTheme.BLACK))
      textSize = 15f; background = FridayOsTheme.pill(ctx, FridayOsTheme.WHITE, 16, "#E4E4E7")
      setPadding(dp(14), dp(10), dp(14), dp(10)); isSingleLine = true
    }
    composerCard.addView(etTitle, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(8)
    })
    etNotes = EditText(ctx).apply {
      hint = "Notes (optional)..."; setHintTextColor(Color.parseColor("#71717A")); setTextColor(Color.parseColor(FridayOsTheme.BLACK))
      textSize = 13f; background = FridayOsTheme.pill(ctx, FridayOsTheme.WHITE, 16, "#E4E4E7")
      setPadding(dp(14), dp(9), dp(14), dp(9)); maxLines = 2
    }
    composerCard.addView(etNotes, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(10)
    })

    // Priority + Category + Alert Timer rows
    val pRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    listOf("high" to "HIGH", "medium" to "MED", "low" to "LOW").forEachIndexed { i, (k, l) ->
      val tv = TextView(ctx).apply {
        text = l; textSize = 11f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setPadding(dp(8), dp(7), dp(8), dp(7))
        setOnClickListener { selPriority = k; styleComposerPills() }
      }
      priButtons[k] = tv
      pRow.addView(tv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { if (i < 2) marginEnd = dp(6) })
    }
    composerCard.addView(pRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) })

    val cRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    listOf("work" to "Work", "personal" to "Personal", "server" to "Server").forEachIndexed { i, (k, l) ->
      val tv = TextView(ctx).apply {
        text = l; textSize = 11f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setPadding(dp(8), dp(7), dp(8), dp(7))
        setOnClickListener { selCategory = k; styleComposerPills() }
      }
      catButtons[k] = tv
      cRow.addView(tv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { if (i < 2) marginEnd = dp(6) })
    }
    composerCard.addView(cRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) })

    val rRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    listOf(0 to "No Alert", 1 to "1m", 5 to "5m", 30 to "30m", 60 to "1h").forEachIndexed { i, (mins, lbl) ->
      val tv = TextView(ctx).apply {
        text = lbl; textSize = 11f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setPadding(dp(4), dp(7), dp(4), dp(7))
        setOnClickListener { selRemindMin = mins; styleComposerPills() }
      }
      remButtons[mins] = tv
      rRow.addView(tv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { if (i < 4) marginEnd = dp(4) })
    }
    composerCard.addView(rRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })
    styleComposerPills()

    btnSave = Button(ctx).apply {
      text = "Save To-Do"; isAllCaps = false; textSize = 14f; typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.parseColor(FridayOsTheme.BLACK)); background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 24)
      setOnClickListener { saveTodo() }
    }
    composerCard.addView(btnSave, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44)))
    root.addView(composerCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(10)
    })

    // Locked Gate Card (shown when server is not connected)
    lockedCard = FrameLayout(ctx).apply { clipChildren = false; visibility = View.GONE }
    val lockInner = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
      background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 26)
      setPadding(dp(22), dp(30), dp(22), dp(24)); rotation = -1.5f
    }
    val lockBadge = FrameLayout(ctx).apply {
      background = FridayOsTheme.circle(ctx, FridayOsTheme.BLACK)
      addView(OsIconView(ctx, OsIcon.LOCK, FridayOsTheme.LIME), FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER))
    }
    lockInner.addView(lockBadge, LinearLayout.LayoutParams(dp(60), dp(60)).apply { bottomMargin = dp(12) })
    lockInner.addView(TextView(ctx).apply {
      text = "To-Do Locked"
      setTextColor(Color.parseColor(FridayOsTheme.BLACK)); textSize = 24f; typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
    })
    lockInner.addView(TextView(ctx).apply {
      text = "Connect your F.R.I.D.A.Y Server to create, sync, and get alerts for tasks."
      setTextColor(Color.parseColor("#27272A")); textSize = 13f; gravity = Gravity.CENTER
      setPadding(0, dp(6), 0, dp(16))
    })
    val btnConnect = Button(ctx).apply {
      text = "Connect Server"; isAllCaps = false; textSize = 14f; typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.WHITE); background = FridayOsTheme.pill(ctx, FridayOsTheme.BLACK, 26)
      setOnClickListener { onOpenPairing() }
    }
    lockInner.addView(btnConnect, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48)))
    lockedCard.addView(lockInner, FrameLayout.LayoutParams(
      FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(16) })
    lockedCard.addView(TextView(ctx).apply {
      text = "SERVER\nREQUIRED"
      setTextColor(Color.parseColor(FridayOsTheme.BLACK)); textSize = 10f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
      background = TornStickerDrawable(FridayOsTheme.VIOLET, 8f)
      setPadding(dp(12), dp(6), dp(12), dp(6)); rotation = -8f
    }, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START))
    root.addView(lockedCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      topMargin = dp(12)
    })

    // Todo list scroll
    listScroll = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false }
    listCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    listScroll.addView(listCol)
    root.addView(listScroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
  }

  fun open() {
    root.animate().cancel()
    root.visibility = View.VISIBLE
    root.alpha = 0f
    root.translationX = dp(44).toFloat()
    root.bringToFront()
    root.animate().alpha(1f).translationX(0f).setDuration(260L)
      .setInterpolator(android.view.animation.DecelerateInterpolator(1.8f)).start()
    handler.removeCallbacks(syncTicker)
    handler.post(syncTicker)
  }

  fun close() {
    handler.removeCallbacks(syncTicker)
    onBack()
  }

  private fun toggleComposer(reset: Boolean) {
    if (reset) {
      editingId = null
      etTitle.setText("")
      etNotes.setText("")
      selPriority = "high"
      selCategory = "work"
      selRemindMin = 5
      btnSave.text = "Save To-Do"
      styleComposerPills()
      composerCard.visibility = if (composerCard.visibility == View.VISIBLE) View.GONE else View.VISIBLE
    } else {
      composerCard.visibility = View.VISIBLE
    }
  }

  private fun styleFilters() {
    filterButtons.forEach { (id, tv) ->
      val on = id == activeFilter
      tv.background = FridayOsTheme.pill(ctx, if (on) FridayOsTheme.VIOLET else "#1E1E24", 99)
      tv.setTextColor(Color.parseColor(if (on) FridayOsTheme.BLACK else "#A1A1AA"))
    }
  }

  private fun styleComposerPills() {
    priButtons.forEach { (k, tv) ->
      val on = k == selPriority
      tv.background = FridayOsTheme.pill(ctx, if (on) FridayOsTheme.BLACK else FridayOsTheme.WHITE, 99)
      tv.setTextColor(Color.parseColor(if (on) FridayOsTheme.LIME else FridayOsTheme.BLACK))
    }
    catButtons.forEach { (k, tv) ->
      val on = k == selCategory
      tv.background = FridayOsTheme.pill(ctx, if (on) FridayOsTheme.VIOLET else FridayOsTheme.WHITE, 99)
      tv.setTextColor(Color.parseColor(FridayOsTheme.BLACK))
    }
    remButtons.forEach { (m, tv) ->
      val on = m == selRemindMin
      tv.background = FridayOsTheme.pill(ctx, if (on) FridayOsTheme.LIME else FridayOsTheme.WHITE, 99)
      tv.setTextColor(Color.parseColor(FridayOsTheme.BLACK))
    }
  }

  private fun apiConfig(): Triple<String, String, String> {
    val prefs = ctx.getSharedPreferences("friday_os_prefs", Context.MODE_PRIVATE)
    val hostRaw = prefs.getString("server_host", "127.0.0.1:8765")?.trim().orEmpty().ifEmpty { "127.0.0.1:8765" }
    val base = if (hostRaw.startsWith("http")) hostRaw.trimEnd('/') else "http://$hostRaw"
    val key = prefs.getString("server_key", "")?.trim().orEmpty()
    val dev = prefs.getString("user_name", "FridayOS")?.trim().orEmpty().ifEmpty { "FridayOS" }
    return Triple(base, key, dev)
  }

  private fun loadTodos() {
    val (base, key, _) = apiConfig()
    thread {
      val res = requestJson("GET", "$base/api/todos", key, null)
      root.post {
        if (res != null && res.optBoolean("ok", false)) {
          lockedCard.visibility = View.GONE
          addBtn.visibility = View.VISIBLE
          listScroll.visibility = View.VISIBLE
          cachedTodos = res.optJSONArray("todos") ?: JSONArray()
          renderList()
          checkDueAlerts()
        } else {
          lockedCard.visibility = View.VISIBLE
          addBtn.visibility = View.INVISIBLE
          composerCard.visibility = View.GONE
          alertCard.visibility = View.GONE
          listScroll.visibility = View.GONE
        }
      }
    }
  }

  private fun saveTodo() {
    val title = etTitle.text.toString().trim()
    if (title.isEmpty()) {
      Toast.makeText(ctx, "Enter a task title", Toast.LENGTH_SHORT).show()
      return
    }
    val (base, key, dev) = apiConfig()
    val now = System.currentTimeMillis()
    val remindAt = if (selRemindMin > 0) now + selRemindMin * 60_000L else 0L
    val body = JSONObject()
      .put("title", title)
      .put("notes", etNotes.text.toString().trim())
      .put("priority", selPriority)
      .put("category", selCategory)
      .put("remindAt", remindAt)
      .put("dueAt", remindAt)
      .put("sourceDevice", dev)

    val id = editingId
    composerCard.visibility = View.GONE
    thread {
      val res = if (id == null) requestJson("POST", "$base/api/todos", key, body)
      else requestJson("PATCH", "$base/api/todos/$id", key, body)
      root.post {
        if (res == null || !res.optBoolean("ok", false)) {
          Toast.makeText(ctx, "Server not connected — cannot create task", Toast.LENGTH_SHORT).show()
        }
      }
      loadTodos()
    }
  }

  private fun patchTodo(id: String, body: JSONObject) {
    val (base, key, _) = apiConfig()
    thread {
      requestJson("PATCH", "$base/api/todos/$id", key, body)
      loadTodos()
    }
  }

  private fun deleteTodo(id: String) {
    TodoAlertReceiver.cancelAlert(ctx, id)
    val (base, key, _) = apiConfig()
    thread {
      requestJson("DELETE", "$base/api/todos/$id", key, null)
      loadTodos()
    }
  }

  private fun renderList() {
    listCol.removeAllViews()
    val total = cachedTodos.length()
    var doneCount = 0
    val shown = mutableListOf<JSONObject>()
    for (i in 0 until total) {
      val t = cachedTodos.getJSONObject(i)
      val isDone = t.optBoolean("done", false)
      if (isDone) doneCount++
      val pri = t.optString("priority", "medium")
      val match = when (activeFilter) {
        "pending" -> !isDone
        "urgent" -> !isDone && pri == "high"
        "done" -> isDone
        else -> true
      }
      if (match) shown.add(t)
    }

    summaryTv.text = "$doneCount / $total Completed"
    progressBar.setPercent(if (total > 0) (doneCount * 100f / total) else 0f)

    if (shown.isEmpty()) {
      listCol.addView(TextView(ctx).apply {
        text = "No tasks here. Tap + New to create one."
        setTextColor(Color.parseColor("#71717A")); textSize = 14f; gravity = Gravity.CENTER
        setPadding(0, dp(36), 0, dp(36))
      })
      return
    }

    val fmt = SimpleDateFormat("hh:mm a", Locale.getDefault())
    for (t in shown) {
      val wrap = TodoRowBuilder.buildCard(
        ctx = ctx,
        t = t,
        fmt = fmt,
        onToggleDone = { id, nextDone -> patchTodo(id, JSONObject().put("done", nextDone)) },
        onEdit = { id, title, notes, pri, cat ->
          editingId = id
          etTitle.setText(title)
          etNotes.setText(notes)
          selPriority = pri
          selCategory = cat
          selRemindMin = 0
          btnSave.text = "Update To-Do"
          styleComposerPills()
          toggleComposer(reset = false)
        },
        onDelete = { id -> deleteTodo(id) }
      )
      listCol.addView(wrap, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
        bottomMargin = dp(12)
      })
    }
  }

  private fun checkDueAlerts() {
    dueAlertTodoId = TodoRowBuilder.syncDueAlerts(ctx, cachedTodos, notifiedIds, alertCard, alertTitleTv, alertSubTv)
  }

  private fun requestJson(method: String, urlStr: String, key: String, body: JSONObject?): JSONObject? =
    TodoRowBuilder.requestJson(method, urlStr, key, body)
}
