package com.friday.os.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Stitch #1 Home Hub and #2 Tool Launcher in Dark Emerald-Noir Frosted Glassmorphism.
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
      background = FridayOsTheme.emeraldNoirBg()
      isVerticalScrollBarEnabled = false
    }
    val col = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(ctx, 20), dp(ctx, 16), dp(ctx, 20), dp(ctx, 28))
    }

    // Top Header: Avatar + GOOD MORNING / Name + Settings glass pill
    val top = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val avatarWrap = FridayOsMotion.pressable(LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
      setOnClickListener { onOpenProfile() }
    })
    val avatarBox = FrameLayout(ctx).apply {
      background = FridayOsTheme.glassPill(ctx, 99)
      clipToOutline = true
    }
    val prefs = ctx.getSharedPreferences("friday_os_prefs", Context.MODE_PRIVATE)
    val savedName = prefs.getString("user_name", "")?.trim().orEmpty().ifEmpty { "Santhosh Raj" }
    val avatarLetter = TextView(ctx).apply {
      text = savedName.first().uppercase()
      setTextColor(Color.parseColor(FridayOsTheme.EMERALD_ACCENT))
      textSize = 16f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
    }
    val avatarImg = ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP; visibility = View.GONE }
    avatarBox.addView(avatarLetter, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    avatarBox.addView(avatarImg, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    prefs.getString("avatar_uri", null)?.let { uriStr ->
      runCatching {
        ctx.contentResolver.openInputStream(Uri.parse(uriStr))?.use { inp ->
          BitmapFactory.decodeStream(inp)?.let { bmp ->
            avatarImg.setImageBitmap(bmp); avatarImg.visibility = View.VISIBLE; avatarLetter.visibility = View.GONE
          }
        }
      }
    }
    avatarWrap.addView(avatarBox, LinearLayout.LayoutParams(dp(ctx, 44), dp(ctx, 44)).apply { marginEnd = dp(ctx, 12) })
    val nameCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    nameCol.addView(TextView(ctx).apply {
      text = "GOOD MORNING"; setTextColor(Color.parseColor(FridayOsTheme.TEXT_SECONDARY))
      textSize = 10f; typeface = Typeface.MONOSPACE; letterSpacing = 0.08f
    })
    nameCol.addView(TextView(ctx).apply {
      text = savedName; setTextColor(Color.parseColor(FridayOsTheme.TEXT_PRIMARY))
      textSize = 15f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    })
    avatarWrap.addView(nameCol)
    top.addView(avatarWrap, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

    val settingsBtn = FridayOsMotion.pressable(FrameLayout(ctx).apply {
      background = FridayOsTheme.glassPill(ctx, 99)
      setOnClickListener { onOpenTool("settings") }
      addView(OsIconView(ctx, OsIcon.MENU, FridayOsTheme.TEXT_PRIMARY), FrameLayout.LayoutParams(dp(ctx, 20), dp(ctx, 20), Gravity.CENTER))
    })
    top.addView(settingsBtn, LinearLayout.LayoutParams(dp(ctx, 44), dp(ctx, 44)))
    col.addView(top, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 20)
    })

    // Hero Greeting + Quick Action Pills
    col.addView(TextView(ctx).apply {
      text = "F.R.I.D.A.Y. is ready"
      setTextColor(Color.parseColor(FridayOsTheme.TEXT_PRIMARY))
      textSize = 28f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
      letterSpacing = -0.02f
    })
    col.addView(TextView(ctx).apply {
      text = "Meet your smart AI companion · 7 agents"
      setTextColor(Color.parseColor(FridayOsTheme.TEXT_SECONDARY))
      textSize = 13f; setPadding(0, dp(ctx, 4), 0, dp(ctx, 12))
    })

    val chipScroll = HorizontalScrollView(ctx).apply { isHorizontalScrollBarEnabled = false }
    val chipRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    fun addHeroChip(label: String, onClick: () -> Unit) {
      val chip = FridayOsMotion.pressable(TextView(ctx).apply {
        text = label; setTextColor(Color.parseColor(FridayOsTheme.TEXT_PRIMARY))
        textSize = 12f; typeface = Typeface.DEFAULT_BOLD
        background = FridayOsTheme.glassPill(ctx, 99)
        setPadding(dp(ctx, 14), dp(ctx, 9), dp(ctx, 14), dp(ctx, 9))
        setOnClickListener { onClick() }
      })
      chipRow.addView(chip, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
        marginEnd = dp(ctx, 8)
      })
    }
    addHeroChip("Resume last task") { onOpenTool("ai") }
    addHeroChip("Open Launcher") { onOpenLauncher() }
    addHeroChip("Lap Remote") { onOpenTool("lap") }
    chipScroll.addView(chipRow)
    col.addView(chipScroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 16)
    })

    // 3D Emerald Particle Sphere + Voice CTA Card
    val sphereCard = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
      background = FridayOsTheme.glassCard(ctx, 24)
      setPadding(dp(ctx, 18), dp(ctx, 14), dp(ctx, 18), dp(ctx, 18))
    }
    val sphere = ParticleSphereView(ctx).apply {
      setOnClickListener { pulse() }
    }
    sphereCard.addView(sphere, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 164)))
    sphereCard.addView(TextView(ctx).apply {
      text = "Discover something new with your voice."
      setTextColor(Color.parseColor(FridayOsTheme.TEXT_SECONDARY)); textSize = 13f; gravity = Gravity.CENTER
      setPadding(0, dp(ctx, 4), 0, dp(ctx, 12))
    })
    val talkBtn = FridayOsMotion.pressable(TextView(ctx).apply {
      text = "Let's Talk"; setTextColor(Color.parseColor(FridayOsTheme.ON_EMERALD))
      textSize = 14f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
      background = FridayOsTheme.emeraldPill(ctx, 99)
      setPadding(dp(ctx, 28), dp(ctx, 12), dp(ctx, 28), dp(ctx, 12))
      setOnClickListener { onOpenTool("ai") }
    })
    sphereCard.addView(talkBtn)
    col.addView(sphereCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 14)
    })

    // 2-Column Glass Cards: Tool Launcher | Personal Bento
    val twoCol = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    fun addFeatureTile(title: String, sub: String, icon: OsIcon, marginRight: Boolean, onClick: () -> Unit) {
      val card = FridayOsMotion.pressable(LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = FridayOsTheme.glassCard(ctx, 16)
        setPadding(dp(ctx, 16), dp(ctx, 16), dp(ctx, 16), dp(ctx, 16))
        setOnClickListener { onClick() }
      })
      card.addView(OsIconView(ctx, icon, FridayOsTheme.EMERALD_ACCENT), LinearLayout.LayoutParams(dp(ctx, 24), dp(ctx, 24)).apply {
        bottomMargin = dp(ctx, 12)
      })
      card.addView(TextView(ctx).apply {
        text = title; setTextColor(Color.parseColor(FridayOsTheme.TEXT_PRIMARY))
        textSize = 15f; typeface = Typeface.DEFAULT_BOLD
      })
      card.addView(TextView(ctx).apply {
        text = sub; setTextColor(Color.parseColor(FridayOsTheme.MUTED)); textSize = 12f
        setPadding(0, dp(ctx, 2), 0, 0)
      })
      twoCol.addView(card, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
        if (marginRight) marginEnd = dp(ctx, 12)
      })
    }
    addFeatureTile("Tool Launcher", "8 OS modules", OsIcon.GRID, true) { onOpenLauncher() }
    addFeatureTile("Personal Bento", "Daily rings & sync", OsIcon.CHART, false) { onOpenTool("dashboard") }
    col.addView(twoCol, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 18)
    })

    // Recent Activities Header
    val actHead = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    actHead.addView(TextView(ctx).apply {
      text = "Recent Activities"; setTextColor(Color.parseColor(FridayOsTheme.TEXT_PRIMARY))
      textSize = 15f; typeface = Typeface.DEFAULT_BOLD
    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    actHead.addView(FridayOsMotion.pressable(TextView(ctx).apply {
      text = "See all"; setTextColor(Color.parseColor(FridayOsTheme.EMERALD_ACCENT)); textSize = 12f
      setOnClickListener { onOpenUsage() }
    }))
    col.addView(actHead, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 10)
    })

    val lapRowTv = TextView(ctx).apply {
      text = "friday-lap · Tap to pair laptop"; setTextColor(Color.parseColor(FridayOsTheme.TEXT_PRIMARY))
      textSize = 13f; typeface = Typeface.DEFAULT_BOLD
    }
    val sysRowTv = TextView(ctx).apply {
      text = "System healthy · Checking server..."; setTextColor(Color.parseColor(FridayOsTheme.TEXT_SECONDARY))
      textSize = 13f
    }
    fun addActivityRow(icon: OsIcon, labelTv: TextView, onClick: () -> Unit) {
      val row = FridayOsMotion.pressable(LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        background = FridayOsTheme.glassCard(ctx, 16)
        setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
        setOnClickListener { onClick() }
      })
      row.addView(OsIconView(ctx, icon, FridayOsTheme.EMERALD_ACCENT), LinearLayout.LayoutParams(dp(ctx, 20), dp(ctx, 20)).apply {
        marginEnd = dp(ctx, 12)
      })
      row.addView(labelTv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
      row.addView(OsIconView(ctx, OsIcon.ARROW_RIGHT, FridayOsTheme.MUTED), LinearLayout.LayoutParams(dp(ctx, 16), dp(ctx, 16)))
      col.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
        bottomMargin = dp(ctx, 8)
      })
    }
    addActivityRow(OsIcon.TERMINAL, lapRowTv) { onOpenTool("lap") }
    addActivityRow(OsIcon.DEPLOY, sysRowTv) { onOpenUsage() }

    scroll.addView(col)
    val updater: (String, String) -> Unit = { bigCount, meta ->
      val lapHost = prefs.getString("lap_host", "")?.trim().orEmpty()
      lapRowTv.text = if (lapHost.isNotEmpty()) "friday-lap paired · $lapHost" else "friday-lap · Tap to pair laptop"
      sysRowTv.text = "$bigCount · $meta"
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
      background = FridayOsTheme.emeraldNoirBg()
      isVerticalScrollBarEnabled = false
    }
    val col = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(ctx, 20), dp(ctx, 16), dp(ctx, 20), dp(ctx, 28))
    }

    // Top Header
    val top = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val backBtn = FridayOsMotion.pressable(FrameLayout(ctx).apply {
      background = FridayOsTheme.glassPill(ctx, 99)
      setOnClickListener { onBack() }
      addView(OsIconView(ctx, OsIcon.BACK, FridayOsTheme.TEXT_PRIMARY), FrameLayout.LayoutParams(dp(ctx, 20), dp(ctx, 20), Gravity.CENTER))
    })
    top.addView(backBtn, LinearLayout.LayoutParams(dp(ctx, 42), dp(ctx, 42)).apply { marginEnd = dp(ctx, 12) })
    val titleCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    titleCol.addView(TextView(ctx).apply {
      text = "Tool Launcher"; setTextColor(Color.parseColor(FridayOsTheme.TEXT_PRIMARY))
      textSize = 18f; typeface = Typeface.DEFAULT_BOLD
    })
    titleCol.addView(TextView(ctx).apply {
      text = "8 OS MODULES"; setTextColor(Color.parseColor(FridayOsTheme.MUTED))
      textSize = 10f; typeface = Typeface.MONOSPACE; letterSpacing = 0.08f
    })
    top.addView(titleCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    val statusPill = TextView(ctx).apply {
      text = "OFFLINE"; setTextColor(Color.parseColor(FridayOsTheme.ON_SAND))
      textSize = 10f; typeface = Typeface.MONOSPACE
      background = FridayOsTheme.sandPill(ctx, 99)
      setPadding(dp(ctx, 10), dp(ctx, 5), dp(ctx, 10), dp(ctx, 5))
    }
    top.addView(statusPill)
    col.addView(top, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 18)
    })

    var serverConnected = false
    lateinit var todoTagTv: TextView
    lateinit var todoSubTv: TextView

    fun makeModuleCard(tag: String, title: String, sub: String, icon: OsIcon, toolId: String, isTodo: Boolean = false): FrameLayout {
      val card = FridayOsMotion.pressable(FrameLayout(ctx).apply {
        background = FridayOsTheme.glassCard(ctx, 16)
        clipToOutline = true
        setOnClickListener {
          if (isTodo && !serverConnected) onOpenPairing() else onOpenTool(toolId)
        }
      }, scaleDown = 0.96f)
      // Large subtle 88px watermark icon bottom-right
      card.addView(OsIconView(ctx, icon, FridayOsTheme.EMERALD_ACCENT).apply { alpha = 0.10f },
        FrameLayout.LayoutParams(dp(ctx, 64), dp(ctx, 64), Gravity.BOTTOM or Gravity.END).apply {
          rightMargin = dp(ctx, -6); bottomMargin = dp(ctx, -6)
        })
      val inner = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(ctx, 16), dp(ctx, 16), dp(ctx, 16), dp(ctx, 16))
      }
      val headRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
      headRow.addView(OsIconView(ctx, icon, FridayOsTheme.EMERALD_ACCENT), LinearLayout.LayoutParams(dp(ctx, 22), dp(ctx, 22)))
      headRow.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
      val tagTv = TextView(ctx).apply {
        text = tag; setTextColor(Color.parseColor(FridayOsTheme.EMERALD_ACCENT))
        textSize = 10f; typeface = Typeface.MONOSPACE
        background = FridayOsTheme.glassPill(ctx, 99)
        setPadding(dp(ctx, 8), dp(ctx, 3), dp(ctx, 8), dp(ctx, 3))
      }
      if (isTodo) todoTagTv = tagTv
      headRow.addView(tagTv)
      inner.addView(headRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
        bottomMargin = dp(ctx, 14)
      })
      inner.addView(TextView(ctx).apply {
        text = title; setTextColor(Color.parseColor(FridayOsTheme.TEXT_PRIMARY))
        textSize = 15f; typeface = Typeface.DEFAULT_BOLD
      })
      val subTv = TextView(ctx).apply {
        text = sub; setTextColor(Color.parseColor(FridayOsTheme.MUTED)); textSize = 12f
        setPadding(0, dp(ctx, 2), 0, 0)
      }
      if (isTodo) todoSubTv = subTv
      inner.addView(subTv)
      card.addView(inner)
      return card
    }

    fun addRow(a: FrameLayout, b: FrameLayout) {
      val r = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
      r.addView(a, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply { marginEnd = dp(ctx, 12) })
      r.addView(b, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
      col.addView(r, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
        bottomMargin = dp(ctx, 12)
      })
    }

    addRow(
      makeModuleCard("VOICE", "AI Hub", "7-agent chat", OsIcon.AI, "ai"),
      makeModuleCard("2 L2", "Assistants", "Approvals", OsIcon.BELL, "agents")
    )
    addRow(
      makeModuleCard("4 RUNS", "Automations", "Workflows", OsIcon.REFRESH, "automations"),
      makeModuleCard("FTS5", "Memory Vault", "Long-term facts", OsIcon.VAULT, "memory")
    )
    addRow(
      makeModuleCard("SYNCED", "Life Insights", "Spend & gym", OsIcon.CHART, "insights"),
      makeModuleCard("30D", "Lap Controller", "friday-lap", OsIcon.TERMINAL, "lap")
    )
    addRow(
      makeModuleCard("LIVE", "Server Widgets", "Live telemetry", OsIcon.DEPLOY, "widgets"),
      makeModuleCard("LOCKED", "To-Do", "Connect server", OsIcon.CHECK, "todo", isTodo = true)
    )

    scroll.addView(col)
    val updateLockState: (Boolean) -> Unit = { connected ->
      serverConnected = connected
      if (connected) {
        statusPill.text = "ONLINE"
        statusPill.setTextColor(Color.parseColor(FridayOsTheme.ON_EMERALD))
        statusPill.background = FridayOsTheme.emeraldPill(ctx, 99)
        todoTagTv.text = "SYNCED"
        todoTagTv.setTextColor(Color.parseColor(FridayOsTheme.EMERALD_ACCENT))
        todoTagTv.background = FridayOsTheme.glassPill(ctx, 99)
        todoSubTv.text = "Alarms & tasks"
      } else {
        statusPill.text = "OFFLINE"
        statusPill.setTextColor(Color.parseColor(FridayOsTheme.ON_SAND))
        statusPill.background = FridayOsTheme.sandPill(ctx, 99)
        todoTagTv.text = "LOCKED"
        todoTagTv.setTextColor(Color.parseColor(FridayOsTheme.ON_SAND))
        todoTagTv.background = FridayOsTheme.sandPill(ctx, 99)
        todoSubTv.text = "Connect server"
      }
    }
    return scroll to updateLockState
  }
}
