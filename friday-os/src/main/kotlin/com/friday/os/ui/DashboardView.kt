package com.friday.os.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Personal Dashboard matching the dark bento + Daily Score ring + mood strip + 2-column ring cards layout,
 * dynamically filtered by Settings -> Config -> Dashboard toggles.
 */
class DashboardView(
  private val ctx: Context,
  private val onBack: () -> Unit,
  private val onOpenConfig: () -> Unit,
  private val onOpenTool: (String) -> Unit
) {
  private val dp = { v: Int -> FridayOsTheme.dp(ctx, v) }
  private val prefs = ctx.getSharedPreferences("friday_os_prefs", Context.MODE_PRIVATE)

  val root = LinearLayout(ctx).apply {
    orientation = LinearLayout.VERTICAL
    background = FridayOsTheme.emeraldNoirBg()
    setPadding(dp(18), dp(10), dp(18), dp(12))
    visibility = View.GONE
  }

  private val scrollCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
  private lateinit var scoreSubTv: TextView
  private lateinit var scoreRing: RingProgressView
  private val moodViews = mutableListOf<FrameLayout>()

  init {
    // 1. Top Header: Avatar + Welcome back, Name + Bell/Back + Config
    val userName = prefs.getString("user_name", "Santhosh")?.trim().orEmpty().ifEmpty { "Santhosh" }
    val header = LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
      setPadding(0, dp(4), 0, dp(16))
    }
    val backAvatar = FridayOsMotion.pressable(FrameLayout(ctx).apply {
      background = FridayOsTheme.glassPill(ctx, 99)
      setOnClickListener { onBack() }
      addView(OsIconView(ctx, OsIcon.BACK, FridayOsTheme.TEXT_PRIMARY), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
    })
    header.addView(backAvatar, LinearLayout.LayoutParams(dp(42), dp(42)).apply { rightMargin = dp(12) })

    val greetCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    greetCol.addView(TextView(ctx).apply { text = "FRIDAY_AI.DB SYNCED"; textSize = 10f; typeface = Typeface.MONOSPACE; setTextColor(Color.parseColor(FridayOsTheme.EMERALD_ACCENT)) })
    greetCol.addView(TextView(ctx).apply { text = "Personal Bento"; textSize = 17f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.parseColor(FridayOsTheme.TEXT_PRIMARY)) })
    header.addView(greetCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

    val refreshBtn = FridayOsMotion.pressable(FrameLayout(ctx).apply {
      background = FridayOsTheme.glassPill(ctx, 99)
      setOnClickListener { loadDashboard() }
      addView(OsIconView(ctx, OsIcon.REFRESH, FridayOsTheme.TEXT_PRIMARY), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
    })
    val cfgBtn = FridayOsMotion.pressable(FrameLayout(ctx).apply {
      background = FridayOsTheme.glassPill(ctx, 99)
      setOnClickListener { onOpenConfig() }
      addView(OsIconView(ctx, OsIcon.MENU, FridayOsTheme.TEXT_PRIMARY), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
    })
    header.addView(refreshBtn, LinearLayout.LayoutParams(dp(42), dp(42)).apply { rightMargin = dp(8) })
    header.addView(cfgBtn, LinearLayout.LayoutParams(dp(42), dp(42)))
    root.addView(header)

    val scroll = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false; addView(scrollCol) }
    root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
  }

  fun open() {
    root.visibility = View.VISIBLE
    root.bringToFront()
    loadDashboard()
    FridayV1Client.request(ctx, "GET", "/api/v1/dashboard/config") { res ->
      val cards = res?.optJSONObject("cards") ?: return@request
      prefs.edit()
        .putBoolean("dash_show_expenses", cards.optBoolean("expenses", true))
        .putBoolean("dash_show_tasks", cards.optBoolean("tasks", true))
        .putBoolean("dash_show_gym", cards.optBoolean("gym", true))
        .putBoolean("dash_show_plans", cards.optBoolean("plans", true))
        .putBoolean("dash_show_memories", cards.optBoolean("memories", true))
        .putBoolean("dash_show_home", cards.optBoolean("home", true))
        .apply()
      loadDashboard()
    }
  }

  private fun loadDashboard() {
    scrollCol.removeAllViews()
    moodViews.clear()

    // Hero Daily Score Glass Card (Stitch #7 BentoDashboard)
    val hero = FridayOsMotion.pressable(LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
      background = FridayOsTheme.glassCard(ctx, 20)
      setPadding(dp(20), dp(18), dp(18), dp(18))
      setOnClickListener { onOpenTool("todo") }
    })
    val heroTxt = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    heroTxt.addView(TextView(ctx).apply {
      text = "DAILY SCORE"; textSize = 10f; typeface = Typeface.MONOSPACE
      setTextColor(Color.parseColor(FridayOsTheme.EMERALD_ACCENT)); letterSpacing = 0.08f
    })
    heroTxt.addView(TextView(ctx).apply {
      text = "Personal Bento"; textSize = 20f; typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.parseColor(FridayOsTheme.TEXT_PRIMARY))
      setPadding(0, dp(2), 0, 0)
    })
    scoreSubTv = TextView(ctx).apply {
      text = "Syncing tasks & gym..."; textSize = 12f
      setTextColor(Color.parseColor(FridayOsTheme.TEXT_SECONDARY)); setPadding(0, dp(4), 0, 0)
    }
    heroTxt.addView(scoreSubTv)
    hero.addView(heroTxt, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

    scoreRing = RingProgressView(ctx, FridayOsTheme.EMERALD, "#1F3326", 0.0f, "0%", true)
    hero.addView(scoreRing, LinearLayout.LayoutParams(dp(74), dp(74)))
    scrollCol.addView(hero, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(16) })

    // Mood Selector Chips (Focused | Energized | Calm | Tired)
    scrollCol.addView(TextView(ctx).apply {
      text = "CURRENT MOOD"; textSize = 10f; typeface = Typeface.MONOSPACE
      setTextColor(Color.parseColor(FridayOsTheme.MUTED)); letterSpacing = 0.08f
      setPadding(0, 0, 0, dp(8))
    })

    val savedMood = prefs.getInt("today_mood", 0)
    val moodLabels = listOf("Focused", "Energized", "Calm", "Tired")
    val moodRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    moodLabels.forEachIndexed { idx, label ->
      val selected = idx == savedMood
      val chip = FridayOsMotion.pressable(TextView(ctx).apply {
        text = label; textSize = 12f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        setTextColor(Color.parseColor(if (selected) FridayOsTheme.ON_EMERALD else FridayOsTheme.TEXT_PRIMARY))
        background = if (selected) FridayOsTheme.emeraldPill(ctx, 99) else FridayOsTheme.glassPill(ctx, 99)
        setPadding(dp(8), dp(9), dp(8), dp(9))
        setOnClickListener {
          prefs.edit().putInt("today_mood", idx).apply()
          loadDashboard()
        }
      })
      moodRow.addView(chip, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
        if (idx < moodLabels.size - 1) rightMargin = dp(6)
      })
    }
    scrollCol.addView(moodRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(16) })

    // Dynamic 2-column Bento Cards from Settings -> Config -> Dashboard
    val enabled = mutableListOf<View>()
    if (prefs.getBoolean("dash_show_expenses", true)) enabled.add(buildExpenseTile())
    if (prefs.getBoolean("dash_show_tasks", true)) {
      enabled.add(buildTasksTile())
    } else {
      refreshDailyScoreOnly()
    }
    if (prefs.getBoolean("dash_show_gym", true)) enabled.add(buildGymTile())
    if (prefs.getBoolean("dash_show_plans", true)) enabled.add(buildPlansTile())
    if (prefs.getBoolean("dash_show_memories", true)) enabled.add(buildMemoryTile())
    if (prefs.getBoolean("dash_show_home", true)) enabled.add(buildHomeTile())

    if (enabled.isEmpty()) {
      scrollCol.addView(FridayV1Client.emptyStateCard(ctx, "All cards hidden", "Enable cards in Settings > Config > Dashboard.", "Open Config") { onOpenConfig() })
      return
    }

    for (i in enabled.indices step 2) {
      val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
      row.addView(enabled[i], LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply { rightMargin = dp(12) })
      if (i + 1 < enabled.size) {
        row.addView(enabled[i + 1], LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
      } else {
        row.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
      }
      scrollCol.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })
    }
  }

  private fun makeBentoTile(title: String, accentHex: String, icon: OsIcon, progress: Float, toolId: String): Triple<LinearLayout, TextView, TextView> {
    val card = FridayOsMotion.pressable(LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      background = FridayOsTheme.glassCard(ctx, 16)
      setPadding(dp(16), dp(16), dp(16), dp(16))
      setOnClickListener { onOpenTool(toolId) }
    })
    val topRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    topRow.addView(TextView(ctx).apply {
      text = title.uppercase(); textSize = 10f; typeface = Typeface.MONOSPACE
      setTextColor(Color.parseColor(FridayOsTheme.MUTED)); letterSpacing = 0.06f
    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    val ringWrap = FrameLayout(ctx)
    ringWrap.addView(RingProgressView(ctx, FridayOsTheme.EMERALD, "#1F3326", progress, "", false), FrameLayout.LayoutParams(dp(36), dp(36)))
    val inner = FrameLayout(ctx).apply {
      background = FridayOsTheme.circle(ctx, FridayOsTheme.SURFACE_CONTAINER)
      addView(OsIconView(ctx, icon, FridayOsTheme.EMERALD_ACCENT), FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER))
    }
    ringWrap.addView(inner, FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
    topRow.addView(ringWrap)
    card.addView(topRow)

    val bigTv = TextView(ctx).apply {
      text = "--"; textSize = 22f; typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.parseColor(FridayOsTheme.TEXT_PRIMARY)); setPadding(0, dp(8), 0, dp(2))
    }
    val subTv = TextView(ctx).apply {
      text = "Loading..."; textSize = 12f; setTextColor(Color.parseColor(FridayOsTheme.TEXT_SECONDARY))
    }
    card.addView(bigTv); card.addView(subTv)
    return Triple(card, bigTv, subTv)
  }

  private fun buildExpenseTile(): View {
    val (card, bigTv, subTv) = makeBentoTile("Expenses", FridayOsTheme.ORANGE, OsIcon.CHART, 0.65f, "insights")
    FridayV1Client.request(ctx, "GET", "/api/v1/finance") { res ->
      val total = res?.optDouble("total_spent", 0.0) ?: 0.0
      bigTv.text = "₹${total.toInt()}"
      val count = res?.optJSONArray("expenses")?.length() ?: 0
      subTv.text = if (count == 0) "Tap to add expense" else "$count entries logged"
    }
    return card
  }

  private fun refreshDailyScoreOnly() {
    FridayV1Client.request(ctx, "GET", "/api/todos") { res ->
      val arr = res?.optJSONArray("todos") ?: return@request
      var done = 0
      for (i in 0 until arr.length()) if (arr.getJSONObject(i).optBoolean("done", false)) done++
      val total = arr.length()
      val pct = if (total == 0) 100 else (done * 100) / total
      scoreSubTv.text = "$done/$total tasks completed"
      scoreRing.update(pct / 100f, "$pct%")
    }
  }

  private fun buildTasksTile(): View {
    val (card, bigTv, subTv) = makeBentoTile("Tasks", FridayOsTheme.BLUE, OsIcon.CHECK, 0.75f, "todo")
    FridayV1Client.request(ctx, "GET", "/api/todos") { res ->
      val arr = res?.optJSONArray("todos")
      if (arr == null) {
        bigTv.text = "0/0"; subTv.text = "Server offline"
        scoreSubTv.text = "Connect server for score"
        return@request
      }
      var done = 0
      for (i in 0 until arr.length()) if (arr.getJSONObject(i).optBoolean("done", false)) done++
      val total = arr.length()
      val pct = if (total == 0) 100 else (done * 100) / total
      bigTv.text = "$done/$total"
      subTv.text = if (total == 0) "No tasks yet" else "${total - done} remaining"
      scoreSubTv.text = "$done/$total tasks completed"
      scoreRing.update(pct / 100f, "$pct%")
    }
    return card
  }

  private fun buildGymTile(): View {
    val (card, bigTv, subTv) = makeBentoTile("Gym", FridayOsTheme.LIME, OsIcon.AI, 0.8f, "insights")
    FridayV1Client.request(ctx, "GET", "/api/v1/fitness") { res ->
      val arr = res?.optJSONArray("workouts")
      val n = arr?.length() ?: 0
      bigTv.text = "$n"
      subTv.text = if (n == 0) "Log first workout" else arr!!.getJSONObject(0).optString("title")
    }
    return card
  }

  private fun buildPlansTile(): View {
    val (card, bigTv, subTv) = makeBentoTile("Plans", FridayOsTheme.VIOLET, OsIcon.DEPLOY, 0.6f, "automations")
    FridayV1Client.request(ctx, "GET", "/api/v1/workflows") { res ->
      val n = res?.optJSONArray("workflows")?.length() ?: 0
      bigTv.text = "$n"
      subTv.text = if (n == 0) "Add a daily routine" else "Active routines"
    }
    return card
  }

  private fun buildMemoryTile(): View {
    val (card, bigTv, subTv) = makeBentoTile("Notes", FridayOsTheme.PINK, OsIcon.VAULT, 0.5f, "memory")
    FridayV1Client.request(ctx, "GET", "/api/v1/memories/search?q=") { res ->
      val n = res?.optJSONArray("items")?.length() ?: 0
      bigTv.text = "$n"
      subTv.text = if (n == 0) "Save facts & notes" else "Saved memories"
    }
    return card
  }

  private fun buildHomeTile(): View {
    val (card, bigTv, subTv) = makeBentoTile("Devices", FridayOsTheme.LIME, OsIcon.TERMINAL, 0.9f, "lap")
    FridayV1Client.request(ctx, "GET", "/api/v1/home") { res ->
      val devs = res?.optJSONArray("devices")
      val n = devs?.length() ?: 0
      bigTv.text = "$n"
      subTv.text = if (n == 0) "Laptop & TV" else "Connected devices"
    }
    return card
  }

  private class RingProgressView(
    ctx: Context,
    fgHex: String,
    bgHex: String,
    private var progress: Float,
    private var centerText: String,
    private val showText: Boolean
  ) : View(ctx) {
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = Color.parseColor(bgHex)
    }
    private val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = Color.parseColor(fgHex)
    }
    private val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor(fgHex); textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD
    }
    private val rect = RectF()

    fun update(p: Float, label: String) {
      progress = p.coerceIn(0f, 1f); centerText = label; invalidate()
    }

    override fun onDraw(canvas: Canvas) {
      val s = minOf(width, height).toFloat()
      if (s <= 0f) return
      val sw = if (showText) s * 0.11f else s * 0.12f
      bgPaint.strokeWidth = sw; fgPaint.strokeWidth = sw
      rect.set(sw, sw, s - sw, s - sw)
      canvas.drawArc(rect, 0f, 360f, false, bgPaint)
      canvas.drawArc(rect, -90f, 360f * progress, false, fgPaint)
      if (showText && centerText.isNotEmpty()) {
        txtPaint.textSize = s * 0.24f
        canvas.drawText(centerText, s / 2f, s / 2f - (txtPaint.descent() + txtPaint.ascent()) / 2f, txtPaint)
      }
    }
  }

  private class MoodFaceView(ctx: Context, private val idx: Int, colorHex: String) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
      strokeWidth = FridayOsTheme.dp(ctx, 2).toFloat(); color = Color.parseColor(colorHex)
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor(colorHex) }
    private val r = RectF()

    override fun onDraw(canvas: Canvas) {
      val s = minOf(width, height).toFloat(); val c = s / 2f
      canvas.drawCircle(c - s * 0.15f, c - s * 0.1f, s * 0.06f, fill)
      canvas.drawCircle(c + s * 0.15f, c - s * 0.1f, s * 0.06f, fill)
      r.set(c - s * 0.22f, c - s * 0.05f, c + s * 0.22f, c + s * 0.25f)
      when (idx) {
        0 -> canvas.drawArc(r, 10f, 160f, false, p)
        1 -> canvas.drawArc(r, 20f, 140f, false, p)
        2 -> canvas.drawLine(c - s * 0.18f, c + s * 0.12f, c + s * 0.18f, c + s * 0.12f, p)
        3 -> canvas.drawArc(r, 200f, 140f, false, p)
        else -> canvas.drawArc(r, 190f, 160f, false, p)
      }
    }
  }
}
