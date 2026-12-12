package com.friday.os.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject

/**
 * Human-friendly Memory Vault: Easy search, category filters, one-tap save, and helpful empty state.
 */
class MemoryVaultView(private val ctx: Context, private val onBack: () -> Unit) {
  private val dp = { v: Int -> FridayOsTheme.dp(ctx, v) }
  val root = LinearLayout(ctx).apply {
    orientation = LinearLayout.VERTICAL
    setBackgroundColor(Color.parseColor(FridayOsTheme.BLACK))
    setPadding(dp(20), dp(12), dp(20), dp(14))
    visibility = View.GONE
  }

  private val etQuery = EditText(ctx).apply {
    hint = "Write a note or search..."
    setHintTextColor(Color.parseColor("#888894"))
    setTextColor(Color.parseColor(FridayOsTheme.WHITE)); textSize = 15f
    background = FridayOsTheme.pill(ctx, "#1E1E26", 20, "#32323D")
    setPadding(dp(16), dp(12), dp(16), dp(12))
    minHeight = dp(48)
  }
  private val listCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
  private var activeType = ""
  private val filterBtns = mutableMapOf<String, TextView>()

  init {
    root.addView(FridayV1Client.buildHeader(ctx, "Memory Vault", onBack, "Show All") {
      etQuery.setText(""); activeType = ""; styleFilters(); searchMemories("")
    })

    root.addView(etQuery, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })

    val btnRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    val findBtn = TextView(ctx).apply {
      text = "Search Notes"; textSize = 14f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
      setTextColor(Color.parseColor(FridayOsTheme.BLACK))
      background = FridayOsTheme.pill(ctx, FridayOsTheme.VIOLET, 18)
      setPadding(dp(14), dp(12), dp(14), dp(12)); minHeight = dp(46)
      setOnClickListener { searchMemories(etQuery.text.toString().trim()) }
    }
    val saveBtn = TextView(ctx).apply {
      text = "+ Save Note"; textSize = 14f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
      setTextColor(Color.parseColor(FridayOsTheme.BLACK))
      background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 18)
      setPadding(dp(14), dp(12), dp(14), dp(12)); minHeight = dp(46)
      setOnClickListener {
        val txt = etQuery.text.toString().trim()
        if (txt.isNotEmpty()) {
          etQuery.setText("")
          FridayV1Client.request(ctx, "POST", "/api/v1/memories", JSONObject().put("content", txt).put("memory_type", activeType.ifEmpty { "FACT" })) {
            searchMemories("")
          }
        }
      }
    }
    btnRow.addView(findBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    btnRow.addView(saveBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(10) })
    root.addView(btnRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })

    val fScroll = HorizontalScrollView(ctx).apply { isHorizontalScrollBarEnabled = false }
    val fRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    listOf("" to "All", "FACT" to "Facts", "PROJECT" to "Projects", "DECISION" to "Decisions", "PROFILE" to "Profile").forEachIndexed { idx, (code, label) ->
      val tv = TextView(ctx).apply {
        text = label; textSize = 13f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        setPadding(dp(16), dp(9), dp(16), dp(9)); minHeight = dp(40)
        setOnClickListener { activeType = code; styleFilters(); searchMemories(etQuery.text.toString().trim()) }
      }
      filterBtns[code] = tv
      fRow.addView(tv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { if (idx > 0) leftMargin = dp(8) })
    }
    fScroll.addView(fRow)
    root.addView(fScroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })
    styleFilters()

    val scroll = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false; addView(listCol) }
    root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
  }

  fun open() {
    root.visibility = View.VISIBLE
    root.bringToFront()
    searchMemories("")
  }

  private fun styleFilters() {
    filterBtns.forEach { (code, tv) ->
      val on = code == activeType
      tv.background = FridayOsTheme.pill(ctx, if (on) FridayOsTheme.LIME else "#1B1B22", 16)
      tv.setTextColor(Color.parseColor(if (on) FridayOsTheme.BLACK else "#A1A1AA"))
    }
  }

  private fun searchMemories(q: String) {
    val enc = java.net.URLEncoder.encode(q, "UTF-8")
    val typeParam = if (activeType.isNotEmpty()) "&memory_type=$activeType" else ""
    FridayV1Client.request(ctx, "GET", "/api/v1/memories/search?q=$enc$typeParam") { res ->
      listCol.removeAllViews()
      val arr = res?.optJSONArray("items")
      if (arr == null || arr.length() == 0) {
        listCol.addView(FridayV1Client.emptyStateCard(
          ctx,
          "No saved notes yet",
          "Type anything above and tap + Save Note, or save a quick sample below.",
          "Save Sample Note"
        ) {
          FridayV1Client.request(ctx, "POST", "/api/v1/memories", JSONObject().put("content", "Friday OS runs 100% locally on my phone").put("memory_type", "FACT")) {
            searchMemories("")
          }
        })
        return@request
      }
      for (i in 0 until arr.length()) {
        val m = arr.getJSONObject(i)
        val mid = m.optString("id")
        val card = LinearLayout(ctx).apply {
          orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
          background = FridayOsTheme.glass(ctx, "#241E202B", "#38FFFFFF", 18)
          setPadding(dp(16), dp(14), dp(14), dp(14))
        }
        val left = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        left.addView(TextView(ctx).apply {
          text = m.optString("memory_type")
          textSize = 11f; typeface = Typeface.DEFAULT_BOLD
          setTextColor(Color.parseColor(FridayOsTheme.LIME))
        })
        left.addView(TextView(ctx).apply {
          text = m.optString("content"); textSize = 15f
          setTextColor(Color.parseColor(FridayOsTheme.WHITE))
          setPadding(0, dp(4), 0, 0)
        })
        val delBtn = TextView(ctx).apply {
          text = "Delete"; textSize = 12f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
          setTextColor(Color.parseColor(FridayOsTheme.PINK))
          background = FridayOsTheme.pill(ctx, "#2A151D", 14)
          setPadding(dp(12), dp(9), dp(12), dp(9)); minHeight = dp(40)
          setOnClickListener {
            FridayV1Client.request(ctx, "DELETE", "/api/v1/memories/$mid") { searchMemories(q) }
          }
        }
        card.addView(left, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(10) })
        card.addView(delBtn)
        listCol.addView(card, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })
      }
    }
  }
}
