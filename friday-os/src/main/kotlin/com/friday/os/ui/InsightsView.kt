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
 * Human-friendly Personal Insights: Money (Expenses), Fitness (Workouts), and Smart Home.
 */
class InsightsView(private val ctx: Context, private val onBack: () -> Unit) {
  private val dp = { v: Int -> FridayOsTheme.dp(ctx, v) }
  val root = LinearLayout(ctx).apply {
    orientation = LinearLayout.VERTICAL
    setBackgroundColor(Color.parseColor(FridayOsTheme.BLACK))
    setPadding(dp(20), dp(12), dp(20), dp(14))
    visibility = View.GONE
  }

  private var activeTab = "finance"
  private val tabBtns = mutableMapOf<String, TextView>()
  private val contentCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

  init {
    root.addView(FridayV1Client.buildHeader(ctx, "Life Insights", onBack, "Refresh") { loadTab() })
    val tabs = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    listOf("finance" to "Money", "fitness" to "Fitness", "devhome" to "Home & Dev").forEachIndexed { idx, (id, label) ->
      val tv = TextView(ctx).apply {
        text = label; textSize = 14f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        setPadding(dp(12), dp(12), dp(12), dp(12)); minHeight = dp(46)
        setOnClickListener { activeTab = id; styleTabs(); loadTab() }
      }
      tabBtns[id] = tv
      tabs.addView(tv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { if (idx > 0) leftMargin = dp(8) })
    }
    root.addView(tabs, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) })
    val scroll = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false; addView(contentCol) }
    root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
    styleTabs()
  }

  fun open(tab: String = "finance") {
    activeTab = tab; styleTabs(); root.visibility = View.VISIBLE; root.bringToFront(); loadTab()
  }

  private fun styleTabs() {
    tabBtns.forEach { (id, tv) ->
      val on = id == activeTab
      tv.background = FridayOsTheme.pill(ctx, if (on) FridayOsTheme.LIME else "#1B1B22", 18)
      tv.setTextColor(Color.parseColor(if (on) FridayOsTheme.BLACK else "#A1A1AA"))
    }
  }

  private fun loadTab() {
    contentCol.removeAllViews()
    when (activeTab) {
      "finance" -> {
        val etAmt = EditText(ctx).apply {
          hint = "Amount (₹)"; setHintTextColor(Color.parseColor("#888894")); setTextColor(Color.WHITE); textSize = 15f
          background = FridayOsTheme.pill(ctx, "#1E1E26", 18, "#32323D"); setPadding(dp(16), dp(12), dp(16), dp(12)); minHeight = dp(48)
        }
        val etDesc = EditText(ctx).apply {
          hint = "What was it for? (e.g. Lunch)"; setHintTextColor(Color.parseColor("#888894")); setTextColor(Color.WHITE); textSize = 15f
          background = FridayOsTheme.pill(ctx, "#1E1E26", 18, "#32323D"); setPadding(dp(16), dp(12), dp(16), dp(12)); minHeight = dp(48)
        }
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(etAmt, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(etDesc, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.5f).apply { leftMargin = dp(8) })
        contentCol.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) })

        contentCol.addView(TextView(ctx).apply {
          text = "+ Add Expense"; textSize = 15f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setTextColor(Color.BLACK)
          background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 18); setPadding(dp(16), dp(13), dp(16), dp(13)); minHeight = dp(48)
          setOnClickListener {
            val a = etAmt.text.toString().toDoubleOrNull() ?: return@setOnClickListener
            val d = etDesc.text.toString().trim().ifEmpty { "Expense" }
            FridayV1Client.request(ctx, "POST", "/api/v1/finance", JSONObject().put("amount", a).put("description", d).put("category", "GENERAL")) { loadTab() }
          }
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) })

        FridayV1Client.request(ctx, "GET", "/api/v1/finance") { res ->
          val total = res?.optDouble("total_spent", 0.0) ?: 0.0
          contentCol.addView(TextView(ctx).apply {
            text = "Total Spent\n₹${total.toInt()}"; textSize = 24f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor(FridayOsTheme.BLACK))
            background = FridayOsTheme.pill(ctx, FridayOsTheme.VIOLET, 20); setPadding(dp(20), dp(16), dp(20), dp(16))
          }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })
          val arr = res?.optJSONArray("expenses")
          if (arr == null || arr.length() == 0) {
            contentCol.addView(FridayV1Client.emptyStateCard(ctx, "No expenses logged", "Add an expense above or say 'Spent 250 on lunch' in AI Hub."))
            return@request
          }
          for (i in 0 until arr.length()) {
            val e = arr.getJSONObject(i)
            contentCol.addView(TextView(ctx).apply {
              text = "₹${e.optDouble("amount").toInt()}  •  ${e.optString("description")} (${e.optString("category")})"
              textSize = 15f; setTextColor(Color.WHITE); background = FridayOsTheme.pill(ctx, "#1A1A22", 16); setPadding(dp(16), dp(14), dp(16), dp(14))
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) })
          }
        }
      }

      "fitness" -> {
        val etW = EditText(ctx).apply {
          hint = "Workout (e.g. Push Day 45m)"; setHintTextColor(Color.parseColor("#888894")); setTextColor(Color.WHITE); textSize = 15f
          background = FridayOsTheme.pill(ctx, "#1E1E26", 18, "#32323D"); setPadding(dp(16), dp(12), dp(16), dp(12)); minHeight = dp(48)
        }
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        row.addView(etW, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(TextView(ctx).apply {
          text = "+ Log"; textSize = 14f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setTextColor(Color.BLACK)
          background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 18); setPadding(dp(18), dp(12), dp(18), dp(12)); minHeight = dp(48)
          setOnClickListener {
            val t = etW.text.toString().trim().ifEmpty { "Workout" }
            FridayV1Client.request(ctx, "POST", "/api/v1/fitness", JSONObject().put("title", t).put("duration_min", 40)) { loadTab() }
          }
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(8) })
        contentCol.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) })

        FridayV1Client.request(ctx, "GET", "/api/v1/fitness") { res ->
          val arr = res?.optJSONArray("workouts")
          if (arr == null || arr.length() == 0) {
            contentCol.addView(FridayV1Client.emptyStateCard(ctx, "No workouts logged yet", "Log your session above to track weekly consistency."))
            return@request
          }
          for (i in 0 until arr.length()) {
            val w = arr.getJSONObject(i)
            contentCol.addView(TextView(ctx).apply {
              text = "${w.optString("title")}  •  ${w.optInt("duration_min")} min  •  ${w.optInt("calories")} kcal"
              textSize = 15f; setTextColor(Color.WHITE); background = FridayOsTheme.pill(ctx, "#1A1A22", 16); setPadding(dp(16), dp(14), dp(16), dp(14))
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) })
          }
        }
      }

      else -> {
        FridayV1Client.request(ctx, "GET", "/api/v1/home") { res ->
          val devs = res?.optJSONArray("devices")
          if (devs == null || devs.length() == 0) {
            contentCol.addView(FridayV1Client.emptyStateCard(ctx, "No home devices found", "Connect F.R.I.D.A.Y. Server to manage TV and connected devices."))
            return@request
          }
          for (i in 0 until devs.length()) {
            val d = devs.getJSONObject(i)
            val did = d.optString("id")
            val isOn = d.optString("state") == "ON"
            val next = if (isOn) "OFF" else "ON"
            val card = LinearLayout(ctx).apply {
              orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
              background = FridayOsTheme.pill(ctx, "#1A1A22", 18); setPadding(dp(18), dp(15), dp(16), dp(15))
            }
            card.addView(TextView(ctx).apply {
              text = "${d.optString("name")}\nStatus: ${d.optString("state")}"
              textSize = 15f; setTextColor(Color.WHITE)
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            card.addView(TextView(ctx).apply {
              text = if (isOn) "Turn Off" else "Turn On"
              textSize = 13f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setTextColor(Color.BLACK)
              background = FridayOsTheme.pill(ctx, if (isOn) FridayOsTheme.VIOLET else FridayOsTheme.LIME, 16)
              setPadding(dp(16), dp(11), dp(16), dp(11)); minHeight = dp(44)
              setOnClickListener { FridayV1Client.request(ctx, "POST", "/api/v1/home/toggle", JSONObject().put("device_id", did).put("state", next)) { loadTab() } }
            })
            contentCol.addView(card, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })
          }
        }
      }
    }
  }
}
