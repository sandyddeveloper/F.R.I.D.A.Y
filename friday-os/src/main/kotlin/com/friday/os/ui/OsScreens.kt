package com.friday.os.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * 1:1 implementation of the 3-screen neo-brutalist zine-collage design for Friday OS.
 */
object OsScreens {
  private fun dp(ctx: Context, v: Int): Int = FridayOsTheme.dp(ctx, v)

  fun buildHubScreen(
    ctx: Context,
    onOpenTool: (String) -> Unit,
    onOpenLauncher: () -> Unit,
    onOpenUsage: () -> Unit,
    onOpenProfile: () -> Unit
  ): Pair<View, (String, String) -> Unit> {
    val scroll = ScrollView(ctx).apply {
      setBackgroundColor(Color.parseColor(FridayOsTheme.OFF_WHITE))
      isVerticalScrollBarEnabled = false
    }
    val col = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      clipChildren = false
      setPadding(dp(ctx, 20), dp(ctx, 14), dp(ctx, 20), dp(ctx, 24))
    }

    // Top Bar: Avatar + Bell + Menu (matches center phone)
    val top = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val avatarBox = FrameLayout(ctx).apply {
      background = FridayOsTheme.circle(ctx, FridayOsTheme.BLACK)
      clipToOutline = true
      setOnClickListener { onOpenProfile() }
    }
    val avatarLetter = TextView(ctx).apply {
      text = "F"; setTextColor(Color.parseColor(FridayOsTheme.LIME)); textSize = 18f; typeface = Typeface.DEFAULT_BOLD
      gravity = Gravity.CENTER
    }
    val avatarImg = ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP; visibility = View.GONE }
    avatarBox.addView(avatarLetter, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    avatarBox.addView(avatarImg, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    val prefs = ctx.getSharedPreferences("friday_os_prefs", Context.MODE_PRIVATE)
    val savedName = prefs.getString("user_name", "")?.trim().orEmpty()
    if (savedName.isNotEmpty()) avatarLetter.text = savedName.first().uppercase()
    prefs.getString("avatar_uri", null)?.let { uriStr ->
      runCatching {
        ctx.contentResolver.openInputStream(Uri.parse(uriStr))?.use { inp ->
          BitmapFactory.decodeStream(inp)?.let { bmp ->
            avatarImg.setImageBitmap(bmp); avatarImg.visibility = View.VISIBLE; avatarLetter.visibility = View.GONE
          }
        }
      }
    }
    top.addView(avatarBox, LinearLayout.LayoutParams(dp(ctx, 44), dp(ctx, 44)))
    top.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))

    val menuBtn = FrameLayout(ctx).apply {
      background = FridayOsTheme.circle(ctx, FridayOsTheme.WHITE); elevation = 4f
      setOnClickListener { onOpenTool("settings") }
      addView(OsIconView(ctx, OsIcon.MENU, FridayOsTheme.BLACK), FrameLayout.LayoutParams(dp(ctx, 26), dp(ctx, 26), Gravity.CENTER))
    }
    top.addView(menuBtn, LinearLayout.LayoutParams(dp(ctx, 44), dp(ctx, 44)))
    col.addView(top, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 16)
    })

    // Tilted Acid-Lime Hero Card + Torn Violet Sticker + Smiley Sticker
    val heroWrap = FrameLayout(ctx).apply { clipChildren = false }
    val limeCard = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 24)
      elevation = 14f
      setPadding(dp(ctx, 22), dp(ctx, 32), dp(ctx, 22), dp(ctx, 20))
      rotation = -3.2f
      setOnClickListener { onOpenLauncher() }
    }
    val midRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    midRow.addView(CardChipView(ctx), LinearLayout.LayoutParams(dp(ctx, 36), dp(ctx, 28)).apply { marginEnd = dp(ctx, 12) })
    midRow.addView(TextView(ctx).apply {
      text = "FRIDAY"
      setTextColor(Color.parseColor(FridayOsTheme.BLACK))
      textSize = 36f
      typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
      letterSpacing = -0.02f
    })
    limeCard.addView(midRow)

    val botCardRow = LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL; gravity = Gravity.BOTTOM; setPadding(0, dp(ctx, 28), 0, 0)
    }
    botCardRow.addView(TextView(ctx).apply {
      text = "YOUR TOOLS\nYOUR RULES"
      setTextColor(Color.parseColor("#27272A")); textSize = 10f; typeface = Typeface.DEFAULT_BOLD
    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    botCardRow.addView(TextView(ctx).apply {
      text = "PRO"
      setTextColor(Color.parseColor(FridayOsTheme.BLACK)); textSize = 14f; typeface = Typeface.DEFAULT_BOLD
    })
    limeCard.addView(botCardRow)

    heroWrap.addView(limeCard, FrameLayout.LayoutParams(
      FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(ctx, 22); bottomMargin = dp(ctx, 10) })

    // Torn purple sticker on top-left
    val sticker = TextView(ctx).apply {
      text = "TOOLS FOR A\nCOOLER YOU"
      setTextColor(Color.parseColor(FridayOsTheme.BLACK))
      textSize = 10f
      typeface = Typeface.DEFAULT_BOLD
      gravity = Gravity.CENTER
      background = TornStickerDrawable(FridayOsTheme.VIOLET, 9f)
      elevation = 18f
      setPadding(dp(ctx, 14), dp(ctx, 8), dp(ctx, 14), dp(ctx, 8))
      rotation = -11f
    }
    heroWrap.addView(sticker, FrameLayout.LayoutParams(
      FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START
    ).apply { marginStart = dp(ctx, 4) })

    // White smiley sticker on top-right
    val smiley = SmileyStickerView(ctx).apply { elevation = 18f; rotation = 10f }
    heroWrap.addView(smiley, FrameLayout.LayoutParams(
      dp(ctx, 58), dp(ctx, 58), Gravity.TOP or Gravity.END
    ).apply { topMargin = dp(ctx, 2); marginEnd = dp(ctx, 6) })

    col.addView(heroWrap, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 18)
    })

    // Balance / Active Tools + Torn Black Stamp
    val statRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val statCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    statCol.addView(TextView(ctx).apply {
      text = "TOTAL TOOLS  ·  ONLINE"
      setTextColor(Color.parseColor("#52525B")); textSize = 11f; typeface = Typeface.DEFAULT_BOLD
    })
    val bigTv = TextView(ctx).apply {
      val s = SpannableString("3 Apps.00")
      s.setSpan(RelativeSizeSpan(0.5f), 6, 9, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      text = s
      setTextColor(Color.parseColor(FridayOsTheme.BLACK))
      textSize = 36f
      typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
    }
    statCol.addView(bigTv)
    val subStatusTv = TextView(ctx).apply {
      text = "Connected · qwen2.5:1.5b"
      setTextColor(Color.parseColor("#71717A")); textSize = 12f
    }
    statCol.addView(subStatusTv)
    statRow.addView(statCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

    val blackStamp = TextView(ctx).apply {
      text = "CODE\nFAST\nSHIP\nCLEAN"
      setTextColor(Color.WHITE); textSize = 11f; typeface = Typeface.DEFAULT_BOLD
      background = TornStickerDrawable(FridayOsTheme.BLACK, 8f)
      elevation = 8f
      setPadding(dp(ctx, 14), dp(ctx, 10), dp(ctx, 14), dp(ctx, 10))
      rotation = -6f
    }
    statRow.addView(blackStamp)
    col.addView(statRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 20)
    })

    // 3 White Action Tiles (Shell | Deploy | Usage)
    val qRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    fun addQuickTile(label: String, icon: OsIcon, hasMargin: Boolean, onClick: () -> Unit) {
      val tile = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        background = FridayOsTheme.pill(ctx, FridayOsTheme.WHITE, 18); elevation = 4f
        setPadding(dp(ctx, 6), dp(ctx, 14), dp(ctx, 6), dp(ctx, 14))
        setOnClickListener { onClick() }
      }
      tile.addView(OsIconView(ctx, icon, FridayOsTheme.BLACK), LinearLayout.LayoutParams(dp(ctx, 36), dp(ctx, 36)).apply {
        bottomMargin = dp(ctx, 8)
      })
      tile.addView(TextView(ctx).apply {
        text = label; setTextColor(Color.parseColor(FridayOsTheme.BLACK)); textSize = 13f; typeface = Typeface.DEFAULT_BOLD
        isSingleLine = true; gravity = Gravity.CENTER
      })
      qRow.addView(tile, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
        if (hasMargin) marginEnd = dp(ctx, 8)
      })
    }
    addQuickTile("Tools", OsIcon.DEPLOY, true) { onOpenLauncher() }
    addQuickTile("Dash", OsIcon.GRID, true) { onOpenTool("dashboard") }
    addQuickTile("Laptop", OsIcon.TERMINAL, true) { onOpenTool("lap") }
    addQuickTile("Stats", OsIcon.CHART, false) { onOpenUsage() }
    col.addView(qRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 18)
    })

    // Electric-Violet Bottom Banner with Zine Mascot Cutout
    val bannerWrap = FrameLayout(ctx).apply {
      background = FridayOsTheme.pill(ctx, FridayOsTheme.VIOLET, 24)
      setOnClickListener { onOpenTool("ai") }
    }
    val bannerTxt = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(ctx, 20), dp(ctx, 20), dp(ctx, 130), dp(ctx, 20))
    }
    bannerTxt.addView(TextView(ctx).apply {
      text = "F.I.R.D.A.Y\nAI HUB"
      setTextColor(Color.parseColor(FridayOsTheme.BLACK))
      textSize = 26f
      typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
      setLineSpacing(-4f, 0.95f)
    })
    bannerTxt.addView(TextView(ctx).apply {
      text = "Voice + 7 Autonomous Agents\nLocal SQLite & Memory"
      setTextColor(Color.parseColor("#18181B")); textSize = 12f
      setPadding(0, dp(ctx, 8), 0, 0)
    })
    bannerWrap.addView(bannerTxt)
    bannerWrap.addView(BannerMascotView(ctx), FrameLayout.LayoutParams(
      dp(ctx, 128), dp(ctx, 130), Gravity.BOTTOM or Gravity.END
    ).apply { marginEnd = dp(ctx, 6) })
    bannerWrap.setOnClickListener { onOpenTool("ai") }
    col.addView(bannerWrap)

    scroll.addView(col)
    val updater: (String, String) -> Unit = { count, meta ->
      val s = SpannableString("$count.00")
      s.setSpan(RelativeSizeSpan(0.45f), count.length, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      bigTv.text = s
      subStatusTv.text = meta
    }
    return scroll to updater
  }

  fun buildLauncherScreen(
    ctx: Context,
    onBack: () -> Unit,
    onOpenTool: (String) -> Unit,
    onOpenPairing: () -> Unit
  ): Pair<View, (Boolean) -> Unit> {
    val scroll = ScrollView(ctx).apply {
      setBackgroundColor(Color.parseColor(FridayOsTheme.BLACK))
      isVerticalScrollBarEnabled = false
    }
    val col = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      clipChildren = false
      setPadding(dp(ctx, 22), dp(ctx, 16), dp(ctx, 22), dp(ctx, 24))
    }

    val top = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val backBtn = FrameLayout(ctx).apply {
      background = FridayOsTheme.circle(ctx, FridayOsTheme.WHITE)
      setOnClickListener { onBack() }
      addView(OsIconView(ctx, OsIcon.BACK, FridayOsTheme.BLACK), FrameLayout.LayoutParams(dp(ctx, 24), dp(ctx, 24), Gravity.CENTER))
    }
    top.addView(backBtn, LinearLayout.LayoutParams(dp(ctx, 40), dp(ctx, 40)))
    col.addView(top, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 12)
    })

    val full = "What tool\ndo you want\nto launch?"
    val span = SpannableString(full).apply {
      val idx = full.indexOf("launch?")
      setSpan(ForegroundColorSpan(Color.parseColor(FridayOsTheme.VIOLET)), idx, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      setSpan(StyleSpan(Typeface.ITALIC), idx, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    col.addView(TextView(ctx).apply {
      text = span; setTextColor(Color.WHITE); textSize = 34f
      typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
      setLineSpacing(0f, 0.98f); setPadding(0, 0, 0, dp(ctx, 20))
    })

    // Hero AI Hub card
    val aiHero = LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
      background = FridayOsTheme.pill(ctx, FridayOsTheme.VIOLET, 26)
      setPadding(dp(ctx, 18), dp(ctx, 18), dp(ctx, 18), dp(ctx, 18))
      setOnClickListener { onOpenTool("ai") }
    }
    val aiBadge = FrameLayout(ctx).apply {
      background = FridayOsTheme.circle(ctx, FridayOsTheme.BLACK)
      addView(OsIconView(ctx, OsIcon.DEPLOY, FridayOsTheme.LIME), FrameLayout.LayoutParams(dp(ctx, 26), dp(ctx, 26), Gravity.CENTER))
    }
    aiHero.addView(aiBadge, LinearLayout.LayoutParams(dp(ctx, 48), dp(ctx, 48)).apply { marginEnd = dp(ctx, 14) })
    val aiTxt = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    aiTxt.addView(TextView(ctx).apply { text = "AI Hub"; setTextColor(Color.parseColor(FridayOsTheme.BLACK)); textSize = 19f; typeface = Typeface.DEFAULT_BOLD })
    aiTxt.addView(TextView(ctx).apply { text = "Chat or speak with F.I.R.D.A.Y."; setTextColor(Color.parseColor("#18181B")); textSize = 13f })
    aiHero.addView(aiTxt, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    col.addView(aiHero, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(ctx, 12) })

    // 2-column spacious grid for all core tools
    fun makeGridCard(title: String, sub: String, bgHex: String, icon: OsIcon, toolId: String): LinearLayout =
      LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = FridayOsTheme.pill(ctx, bgHex, 24)
        setPadding(dp(ctx, 16), dp(ctx, 16), dp(ctx, 16), dp(ctx, 16))
        setOnClickListener { onOpenTool(toolId) }
        val badge = FrameLayout(ctx).apply {
          background = FridayOsTheme.circle(ctx, FridayOsTheme.BLACK)
          addView(OsIconView(ctx, icon, FridayOsTheme.WHITE), FrameLayout.LayoutParams(dp(ctx, 22), dp(ctx, 22), Gravity.CENTER))
        }
        addView(badge, LinearLayout.LayoutParams(dp(ctx, 42), dp(ctx, 42)).apply { bottomMargin = dp(ctx, 12) })
        addView(TextView(ctx).apply { text = title; setTextColor(Color.parseColor(FridayOsTheme.BLACK)); textSize = 16f; typeface = Typeface.DEFAULT_BOLD })
        addView(TextView(ctx).apply { text = sub; setTextColor(Color.parseColor("#27272A")); textSize = 12f; setPadding(0, dp(ctx, 3), 0, 0) })
      }

    fun addGridRow(left: LinearLayout, right: LinearLayout) {
      val r = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
      r.addView(left, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply { marginEnd = dp(ctx, 10) })
      r.addView(right, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
      col.addView(r, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(ctx, 10) })
    }

    addGridRow(
      makeGridCard("Assistants", "7 Agents & Approvals", FridayOsTheme.WHITE, OsIcon.TERMINAL, "agents"),
      makeGridCard("Automations", "Daily Routines", FridayOsTheme.LIME, OsIcon.CHART, "automations")
    )
    addGridRow(
      makeGridCard("Memory Vault", "Notes & Facts", FridayOsTheme.LIME, OsIcon.DEPLOY, "memory"),
      makeGridCard("Life Insights", "Money, Fitness, Home", FridayOsTheme.WHITE, OsIcon.CHART, "insights")
    )
    addGridRow(
      makeGridCard("Lap Controller", "Control your laptop", FridayOsTheme.WHITE, OsIcon.TERMINAL, "lap"),
      makeGridCard("Server Widgets", "Live phone metrics", FridayOsTheme.VIOLET, OsIcon.DEPLOY, "widgets")
    )

    // To-Do card (dynamically locked until server is connected)
    var serverConnected = false
    val todoWrap = FrameLayout(ctx).apply { clipChildren = false }
    val todoPill = LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
      background = FridayOsTheme.pill(ctx, "#1B1B22", 34, "#30303A")
      setPadding(dp(ctx, 16), dp(ctx, 18), dp(ctx, 12), dp(ctx, 18))
      setOnClickListener {
        if (serverConnected) onOpenTool("todo") else onOpenPairing()
      }
    }
    val todoIcon = OsIconView(ctx, OsIcon.LOCK, FridayOsTheme.LIME)
    val todoBadge = FrameLayout(ctx).apply {
      background = FridayOsTheme.circle(ctx, FridayOsTheme.BLACK)
      addView(todoIcon, FrameLayout.LayoutParams(dp(ctx, 28), dp(ctx, 28), Gravity.CENTER))
    }
    todoPill.addView(todoBadge, LinearLayout.LayoutParams(dp(ctx, 52), dp(ctx, 52)).apply { marginEnd = dp(ctx, 14) })
    val todoTxtCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    val todoTitleTv = TextView(ctx).apply {
      text = "To-Do"; setTextColor(Color.WHITE); textSize = 18f; typeface = Typeface.DEFAULT_BOLD
    }
    val todoSubTv = TextView(ctx).apply {
      text = "Connect F.R.I.D.A.Y Server to unlock"; setTextColor(Color.parseColor("#A1A1AA")); textSize = 12f
    }
    todoTxtCol.addView(todoTitleTv); todoTxtCol.addView(todoSubTv)
    todoPill.addView(todoTxtCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    todoPill.addView(View(ctx), LinearLayout.LayoutParams(dp(ctx, 74), dp(ctx, 52)))
    todoWrap.addView(todoPill)

    val todoStamp = TextView(ctx).apply {
      text = "LOCKED"; setTextColor(Color.parseColor(FridayOsTheme.BLACK)); textSize = 10f; typeface = Typeface.DEFAULT_BOLD
      gravity = Gravity.CENTER; background = TornStickerDrawable(FridayOsTheme.LIME, 8f)
      setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6)); rotation = -8f
    }
    todoWrap.addView(todoStamp, FrameLayout.LayoutParams(
      FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL or Gravity.END
    ).apply { marginEnd = dp(ctx, 8) })
    col.addView(todoWrap, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 12)
    })

    val foot = LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, dp(ctx, 18), 0, dp(ctx, 8))
    }
    foot.addView(TextView(ctx).apply {
      text = "BUILD YOUR\nSTACK"
      setTextColor(Color.WHITE); textSize = 16f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
    })
    foot.addView(OsIconView(ctx, OsIcon.ARROW_RIGHT, FridayOsTheme.LIME), LinearLayout.LayoutParams(dp(ctx, 32), dp(ctx, 24)).apply {
      marginStart = dp(ctx, 14)
    })
    col.addView(foot)

    scroll.addView(col)
    val updateLockState: (Boolean) -> Unit = { connected ->
      serverConnected = connected
      if (connected) {
        todoPill.background = FridayOsTheme.pill(ctx, FridayOsTheme.VIOLET, 34)
        todoIcon.setTint(FridayOsTheme.WHITE)
        todoTitleTv.setTextColor(Color.parseColor(FridayOsTheme.BLACK))
        todoSubTv.text = "Synced tasks, alerts & full CRUD"
        todoSubTv.setTextColor(Color.parseColor("#27272A"))
        todoStamp.text = "SYNC\nALERT"
        todoStamp.background = TornStickerDrawable(FridayOsTheme.LIME, 8f)
      } else {
        todoPill.background = FridayOsTheme.pill(ctx, "#1B1B22", 34, "#30303A")
        todoIcon.setTint(FridayOsTheme.LIME)
        todoTitleTv.setTextColor(Color.WHITE)
        todoSubTv.text = "Connect F.R.I.D.A.Y Server to unlock"
        todoSubTv.setTextColor(Color.parseColor("#A1A1AA"))
        todoStamp.text = "LOCKED"
        todoStamp.background = TornStickerDrawable(FridayOsTheme.LIME, 8f)
      }
    }
    return scroll to updateLockState
  }

  data class UsageSnapshot(
    val ramText: String,
    val modeText: String,
    val aiText: String,
    val aiPct: Int,
    val lapText: String,
    val lapPct: Int,
    val appsText: String,
    val appsPct: Int,
    val memText: String,
    val memPct: Int,
    val netText: String,
    val netPct: Int
  )

  fun buildUsageScreen(
    ctx: Context,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onViewDetails: () -> Unit
  ): Pair<View, (UsageSnapshot) -> Unit> {
    val scroll = ScrollView(ctx).apply {
      setBackgroundColor(Color.parseColor(FridayOsTheme.BLACK))
      isVerticalScrollBarEnabled = false
    }
    val col = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(ctx, 20), dp(ctx, 16), dp(ctx, 20), dp(ctx, 24))
    }

    val top = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val backBtn = FrameLayout(ctx).apply {
      background = FridayOsTheme.circle(ctx, FridayOsTheme.WHITE)
      setOnClickListener { onBack() }
      addView(OsIconView(ctx, OsIcon.BACK, FridayOsTheme.BLACK), FrameLayout.LayoutParams(dp(ctx, 24), dp(ctx, 24), Gravity.CENTER))
    }
    val refBtn = FrameLayout(ctx).apply {
      background = FridayOsTheme.circle(ctx, FridayOsTheme.WHITE)
      setOnClickListener { onRefresh() }
      addView(OsIconView(ctx, OsIcon.REFRESH, FridayOsTheme.BLACK), FrameLayout.LayoutParams(dp(ctx, 24), dp(ctx, 24), Gravity.CENTER))
    }
    top.addView(backBtn, LinearLayout.LayoutParams(dp(ctx, 42), dp(ctx, 42)))
    top.addView(TextView(ctx).apply {
      text = "System & Tool Usage"; setTextColor(Color.WHITE); textSize = 17f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    top.addView(refBtn, LinearLayout.LayoutParams(dp(ctx, 42), dp(ctx, 42)))
    col.addView(top, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 14)
    })

    val donutChart = OsDonutChart(ctx)
    val donutBox = FrameLayout(ctx)
    donutBox.addView(donutChart, FrameLayout.LayoutParams(dp(ctx, 250), dp(ctx, 250), Gravity.CENTER))
    val centerCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
    centerCol.addView(TextView(ctx).apply { text = "Total"; setTextColor(Color.parseColor(FridayOsTheme.MUTED_LIGHT)); textSize = 13f })
    val centerValTv = TextView(ctx).apply {
      text = "4.2 GB"; setTextColor(Color.WHITE); textSize = 30f; typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
    }
    centerCol.addView(centerValTv)
    val centerPillTv = TextView(ctx).apply {
      text = "Turbo"; setTextColor(Color.parseColor(FridayOsTheme.LIME)); textSize = 11f; typeface = Typeface.DEFAULT_BOLD
      background = FridayOsTheme.pill(ctx, "#222E14", 99); setPadding(dp(ctx, 12), dp(ctx, 4), dp(ctx, 12), dp(ctx, 4))
    }
    centerCol.addView(centerPillTv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      topMargin = dp(ctx, 6)
    })
    donutBox.addView(centerCol, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    col.addView(donutBox, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 256)).apply {
      bottomMargin = dp(ctx, 14)
    })

    fun addRow(name: String, colorHex: String, icon: OsIcon, initVal: String, initPct: String): Pair<TextView, TextView> {
      val row = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(ctx, 10), 0, dp(ctx, 10))
      }
      val badge = FrameLayout(ctx).apply {
        background = FridayOsTheme.circle(ctx, colorHex)
        addView(OsIconView(ctx, icon, FridayOsTheme.BLACK), FrameLayout.LayoutParams(dp(ctx, 24), dp(ctx, 24), Gravity.CENTER))
      }
      row.addView(badge, LinearLayout.LayoutParams(dp(ctx, 44), dp(ctx, 44)).apply { marginEnd = dp(ctx, 14) })
      row.addView(TextView(ctx).apply {
        text = name; setTextColor(Color.WHITE); textSize = 15f; typeface = Typeface.DEFAULT_BOLD
      }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
      val valTv = TextView(ctx).apply {
        text = initVal; setTextColor(Color.WHITE); textSize = 14f; typeface = Typeface.DEFAULT_BOLD
        setPadding(0, 0, dp(ctx, 14), 0)
      }
      val pctTv = TextView(ctx).apply {
        text = "$initPct  >"; setTextColor(Color.parseColor("#A1A1AA")); textSize = 13f
      }
      row.addView(valTv)
      row.addView(pctTv)
      col.addView(row)
      return valTv to pctTv
    }

    val (aiRowTv, aiPctTv) = addRow("F.R.I.D.A.Y AI", FridayOsTheme.LIME, OsIcon.AI, "Syncing...", "--%")
    val (termRowTv, termPctTv) = addRow("Laptop Link", FridayOsTheme.PINK, OsIcon.TERMINAL, "Unpaired", "--%")
    val (webRowTv, webPctTv) = addRow("Web & Apps", FridayOsTheme.VIOLET, OsIcon.DEPLOY, "0 apps", "--%")
    val (memRowTv, memPctTv) = addRow("Memory Vault", FridayOsTheme.ORANGE, OsIcon.VAULT, "0 notes", "--%")
    val (netRowTv, netPctTv) = addRow("Network", FridayOsTheme.BLUE, OsIcon.API, "Offline", "--%")

    col.addView(TextView(ctx).apply {
      text = "View activity details"
      setTextColor(Color.parseColor("#D4D4D8"))
      textSize = 13f
      gravity = Gravity.CENTER
      paintFlags = paintFlags or Paint.UNDERLINE_TEXT_FLAG
      setPadding(0, dp(ctx, 18), 0, dp(ctx, 8))
      setOnClickListener { onViewDetails() }
    })

    scroll.addView(col)
    val updater: (UsageSnapshot) -> Unit = { snap ->
      centerValTv.text = snap.ramText
      centerPillTv.text = snap.modeText
      aiRowTv.text = snap.aiText; aiPctTv.text = "${snap.aiPct}%  >"
      termRowTv.text = snap.lapText; termPctTv.text = "${snap.lapPct}%  >"
      webRowTv.text = snap.appsText; webPctTv.text = "${snap.appsPct}%  >"
      memRowTv.text = snap.memText; memPctTv.text = "${snap.memPct}%  >"
      netRowTv.text = snap.netText; netPctTv.text = "${snap.netPct}%  >"
      donutChart.setSlices(listOf(
        OsDonutChart.Slice(snap.aiPct.toFloat(), FridayOsTheme.LIME),
        OsDonutChart.Slice(snap.lapPct.toFloat(), FridayOsTheme.PINK),
        OsDonutChart.Slice(snap.appsPct.toFloat(), FridayOsTheme.VIOLET),
        OsDonutChart.Slice(snap.memPct.toFloat(), FridayOsTheme.ORANGE),
        OsDonutChart.Slice(snap.netPct.toFloat(), FridayOsTheme.BLUE)
      ))
    }
    return scroll to updater
  }
}
