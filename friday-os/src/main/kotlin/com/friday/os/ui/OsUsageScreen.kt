package com.friday.os.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Dynamic System & Tool Usage screen with live donut slices and server/device telemetry.
 */
object OsUsageScreen {
  private fun dp(ctx: Context, v: Int): Int = FridayOsTheme.dp(ctx, v)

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

  fun build(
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
