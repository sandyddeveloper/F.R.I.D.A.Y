package com.friday.os.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject

/**
 * Human-friendly Routines & Automations screen.
 */
class AutomationsView(private val ctx: Context, private val onBack: () -> Unit) {
  private val dp = { v: Int -> FridayOsTheme.dp(ctx, v) }
  val root = LinearLayout(ctx).apply {
    orientation = LinearLayout.VERTICAL
    setBackgroundColor(Color.parseColor(FridayOsTheme.BLACK))
    setPadding(dp(20), dp(12), dp(20), dp(14))
    visibility = View.GONE
  }

  private val etName = EditText(ctx).apply {
    hint = "New routine (e.g. Evening Task Check)"
    setHintTextColor(Color.parseColor("#888894"))
    setTextColor(Color.parseColor(FridayOsTheme.WHITE)); textSize = 15f
    background = FridayOsTheme.pill(ctx, "#1E1E26", 20, "#32323D")
    setPadding(dp(16), dp(12), dp(16), dp(12)); minHeight = dp(48)
  }
  private val listCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

  init {
    root.addView(FridayV1Client.buildHeader(ctx, "Automations", onBack, "Run All") {
      FridayV1Client.request(ctx, "POST", "/api/v1/workflows/tick", JSONObject()) { loadWorkflows() }
    })
    val createRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    createRow.addView(etName, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    val addBtn = TextView(ctx).apply {
      text = "+ Add"; textSize = 14f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
      setTextColor(Color.parseColor(FridayOsTheme.BLACK))
      background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 20)
      setPadding(dp(18), dp(12), dp(18), dp(12)); minHeight = dp(48)
      setOnClickListener {
        val n = etName.text.toString().trim().ifEmpty { "Daily Briefing" }
        etName.setText("")
        FridayV1Client.request(ctx, "POST", "/api/v1/workflows", JSONObject().put("name", n).put("agent_id", "life").put("tool", "tasks.summary")) {
          loadWorkflows()
        }
      }
    }
    createRow.addView(addBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(8) })
    root.addView(createRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) })

    val scroll = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false; addView(listCol) }
    root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
  }

  fun open() {
    root.visibility = View.VISIBLE; root.bringToFront(); loadWorkflows()
  }

  private fun loadWorkflows() {
    FridayV1Client.request(ctx, "GET", "/api/v1/workflows") { res ->
      listCol.removeAllViews()
      val wfs = res?.optJSONArray("workflows")
      if (wfs == null || wfs.length() == 0) {
        listCol.addView(FridayV1Client.emptyStateCard(
          ctx,
          "No routines yet",
          "Create a routine above to let F.I.R.D.A.Y. check tasks, workouts, or spending automatically.",
          "Create Evening Check"
        ) {
          FridayV1Client.request(ctx, "POST", "/api/v1/workflows", JSONObject().put("name", "Evening Task Check").put("agent_id", "life").put("tool", "tasks.summary")) {
            loadWorkflows()
          }
        })
        return@request
      }
      for (i in 0 until wfs.length()) {
        val w = wfs.getJSONObject(i)
        val wid = w.optString("id")
        val card = LinearLayout(ctx).apply {
          orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
          background = FridayOsTheme.pill(ctx, FridayOsTheme.VIOLET, 20)
          setPadding(dp(18), dp(16), dp(16), dp(16))
        }
        val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        info.addView(TextView(ctx).apply { text = w.optString("name"); textSize = 17f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.parseColor(FridayOsTheme.BLACK)) })
        info.addView(TextView(ctx).apply { text = "${w.optString("agent_id").replaceFirstChar { it.uppercase() }} Assistant • Scheduled"; textSize = 13f; setTextColor(Color.parseColor("#221133")) })
        val runBtn = TextView(ctx).apply {
          text = "Run Now"; textSize = 13f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
          setTextColor(Color.parseColor(FridayOsTheme.LIME))
          background = FridayOsTheme.pill(ctx, FridayOsTheme.BLACK, 16)
          setPadding(dp(14), dp(11), dp(14), dp(11)); minHeight = dp(44)
          setOnClickListener { FridayV1Client.request(ctx, "POST", "/api/v1/workflows/$wid/run", JSONObject()) { loadWorkflows() } }
        }
        card.addView(info, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(10) })
        card.addView(runBtn)
        listCol.addView(card, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })
      }
    }
  }
}
