package com.friday.os.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject

/**
 * Human-friendly Assistants, Approval Queue, and Activity History.
 */
class AgentsAndApprovalsView(private val ctx: Context, private val onBack: () -> Unit) {
  private val dp = { v: Int -> FridayOsTheme.dp(ctx, v) }
  val root = LinearLayout(ctx).apply {
    orientation = LinearLayout.VERTICAL
    setBackgroundColor(Color.parseColor(FridayOsTheme.BLACK))
    setPadding(dp(20), dp(12), dp(20), dp(14))
    visibility = View.GONE
  }

  private var activeTab = "agents"
  private val listCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
  private val tabButtons = mutableMapOf<String, TextView>()

  init {
    root.addView(FridayV1Client.buildHeader(ctx, "Assistants", onBack, "Refresh") { loadData() })
    val tabs = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    listOf("agents" to "Assistants", "approvals" to "Approvals", "logs" to "Activity").forEachIndexed { idx, (id, label) ->
      val btn = TextView(ctx).apply {
        text = label; textSize = 14f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        setPadding(dp(12), dp(12), dp(12), dp(12)); minHeight = dp(46)
        setOnClickListener { activeTab = id; styleTabs(); loadData() }
      }
      tabButtons[id] = btn
      tabs.addView(btn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
        if (idx > 0) leftMargin = dp(8)
      })
    }
    root.addView(tabs, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) })
    val scroll = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false; addView(listCol) }
    root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
    styleTabs()
  }

  fun open(initialTab: String = "agents") {
    activeTab = initialTab; styleTabs(); root.visibility = View.VISIBLE; root.bringToFront(); loadData()
  }

  private fun styleTabs() {
    tabButtons.forEach { (id, tv) ->
      val on = id == activeTab
      tv.background = FridayOsTheme.pill(ctx, if (on) FridayOsTheme.VIOLET else "#1B1B22", 18)
      tv.setTextColor(Color.parseColor(if (on) FridayOsTheme.BLACK else "#A1A1AA"))
    }
  }

  private fun loadData() {
    when (activeTab) {
      "agents" -> FridayV1Client.request(ctx, "GET", "/api/v1/agents") { res ->
        listCol.removeAllViews()
        val arr = res?.optJSONArray("agents")
        if (arr == null || arr.length() == 0) {
          listCol.addView(FridayV1Client.emptyStateCard(ctx, "Server not reachable", "Connect F.R.I.D.A.Y. Server to view your 7 assistants."))
          return@request
        }
        for (i in 0 until arr.length()) {
          val a = arr.getJSONObject(i)
          val id = a.optString("id")
          val dark = i % 2 == 0
          val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = FridayOsTheme.pill(ctx, if (dark) "#1A1A22" else FridayOsTheme.WHITE, 20)
            setPadding(dp(18), dp(16), dp(16), dp(16))
          }
          val left = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
          left.addView(TextView(ctx).apply {
            text = a.optString("name"); textSize = 17f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(if (dark) FridayOsTheme.LIME else FridayOsTheme.BLACK))
          })
          left.addView(TextView(ctx).apply {
            text = "${a.optString("description")}\nCompleted ${a.optInt("runs_count")} times"
            textSize = 13f
            setTextColor(Color.parseColor(if (dark) "#B4B4BE" else "#52525B"))
            setPadding(0, dp(4), 0, 0)
          })
          val runBtn = TextView(ctx).apply {
            text = "Run"; textSize = 13f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
            setTextColor(Color.parseColor(FridayOsTheme.BLACK))
            background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 16)
            setPadding(dp(16), dp(11), dp(16), dp(11)); minHeight = dp(44)
            setOnClickListener {
              FridayV1Client.request(ctx, "POST", "/api/v1/agents/$id/run", JSONObject()) { loadData() }
            }
          }
          card.addView(left, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(12) })
          card.addView(runBtn)
          listCol.addView(card, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })
        }
      }

      "approvals" -> FridayV1Client.request(ctx, "GET", "/api/v1/approvals") { res ->
        listCol.removeAllViews()
        val arr = res?.optJSONArray("approvals")
        if (arr == null || arr.length() == 0) {
          listCol.addView(FridayV1Client.emptyStateCard(ctx, "All caught up", "Sensitive actions like sending messages or transfers will appear here for your approval."))
          return@request
        }
        for (i in 0 until arr.length()) {
          val ap = arr.getJSONObject(i)
          val aid = ap.optString("id")
          val status = ap.optString("status")
          val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = FridayOsTheme.pill(ctx, "#1A1A22", 20, "#30303D")
            setPadding(dp(18), dp(16), dp(18), dp(16))
          }
          card.addView(TextView(ctx).apply {
            text = "${ap.optString("agent_id").replaceFirstChar { it.uppercase() }} Assistant • $status"
            textSize = 13f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(FridayOsTheme.VIOLET))
          })
          card.addView(TextView(ctx).apply {
            text = ap.optString("title"); textSize = 16f; setTextColor(Color.parseColor(FridayOsTheme.WHITE))
            setPadding(0, dp(6), 0, dp(12))
          })
          if (status == "PENDING") {
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            val approve = TextView(ctx).apply {
              text = "Approve"; textSize = 14f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
              setTextColor(Color.parseColor(FridayOsTheme.BLACK))
              background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 16)
              setPadding(dp(14), dp(12), dp(14), dp(12)); minHeight = dp(46)
              setOnClickListener { FridayV1Client.request(ctx, "POST", "/api/v1/approvals/$aid", JSONObject().put("decision", "APPROVE")) { loadData() } }
            }
            val reject = TextView(ctx).apply {
              text = "Decline"; textSize = 14f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
              setTextColor(Color.parseColor(FridayOsTheme.WHITE))
              background = FridayOsTheme.pill(ctx, "#2A151B", 16, FridayOsTheme.PINK)
              setPadding(dp(14), dp(12), dp(14), dp(12)); minHeight = dp(46)
              setOnClickListener { FridayV1Client.request(ctx, "POST", "/api/v1/approvals/$aid", JSONObject().put("decision", "REJECT")) { loadData() } }
            }
            row.addView(approve, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(reject, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(10) })
            card.addView(row)
          }
          listCol.addView(card, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })
        }
      }

      else -> FridayV1Client.request(ctx, "GET", "/api/v1/logs") { res ->
        listCol.removeAllViews()
        val arr = res?.optJSONArray("logs")
        if (arr == null || arr.length() == 0) {
          listCol.addView(FridayV1Client.emptyStateCard(ctx, "No recent activity", "Actions performed by your assistants will be logged here."))
          return@request
        }
        for (i in 0 until arr.length()) {
          val l = arr.getJSONObject(i)
          val row = TextView(ctx).apply {
            text = "${l.optString("agent_id").replaceFirstChar { it.uppercase() }} • ${l.optString("tool_name")} (${l.optString("status")})"
            textSize = 14f; setTextColor(Color.parseColor(FridayOsTheme.WHITE))
            background = FridayOsTheme.pill(ctx, "#1A1A22", 16)
            setPadding(dp(16), dp(13), dp(16), dp(13))
          }
          listCol.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) })
        }
      }
    }
  }
}
