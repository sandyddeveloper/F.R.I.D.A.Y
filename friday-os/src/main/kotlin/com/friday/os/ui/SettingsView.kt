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
 * Friday OS Settings screen with Config -> Dashboard section toggles
 * persisted to F.R.I.D.A.Y. Server SQLite DB (/api/v1/dashboard/config) and local prefs.
 */
class SettingsView(
  private val ctx: Context,
  private val onBack: () -> Unit,
  private val onOpenDashboard: () -> Unit,
  private val onOpenPairing: () -> Unit,
  private val onOpenProfile: () -> Unit,
  private val onPetToggled: (Boolean) -> Unit
) {
  private val dp = { v: Int -> FridayOsTheme.dp(ctx, v) }
  private val prefs = ctx.getSharedPreferences("friday_os_prefs", Context.MODE_PRIVATE)

  val root = LinearLayout(ctx).apply {
    orientation = LinearLayout.VERTICAL
    setBackgroundColor(Color.parseColor(FridayOsTheme.BLACK))
    setPadding(dp(20), dp(12), dp(20), dp(14))
    visibility = View.GONE
  }

  private val listCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
  private var syncStatusText = "Synced with Server DB"

  data class DashToggleSpec(val id: String, val key: String, val title: String, val subtitle: String)

  private val dashboardToggles = listOf(
    DashToggleSpec("expenses", "dash_show_expenses", "Expenses", "Show monthly spend & recent expenses card"),
    DashToggleSpec("tasks", "dash_show_tasks", "Tasks", "Show pending & due to-do tasks card"),
    DashToggleSpec("gym", "dash_show_gym", "Gym & Fitness", "Show workout count & latest session card"),
    DashToggleSpec("plans", "dash_show_plans", "Plans & Briefing", "Show daily briefing, routines & approvals card"),
    DashToggleSpec("memories", "dash_show_memories", "Memory Notes", "Show saved facts & project notes card"),
    DashToggleSpec("home", "dash_show_home", "Home & Devices", "Show TV, laptop & connected devices card")
  )

  init {
    root.addView(FridayV1Client.buildHeader(ctx, "Settings", onBack, "Dashboard") { onOpenDashboard() })
    val scroll = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false; addView(listCol) }
    root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
  }

  fun open() {
    root.visibility = View.VISIBLE
    root.bringToFront()
    render()
    FridayV1Client.request(ctx, "GET", "/api/v1/dashboard/config") { res ->
      val cards = res?.optJSONObject("cards") ?: return@request
      val ed = prefs.edit()
      dashboardToggles.forEach { spec ->
        if (cards.has(spec.id)) ed.putBoolean(spec.key, cards.optBoolean(spec.id, true))
      }
      ed.apply()
      syncStatusText = "Synced with Server DB"
      render()
    }
  }

  private fun saveConfigToDb() {
    syncStatusText = "Saving to Server DB..."
    render()
    val cardsJson = JSONObject()
    dashboardToggles.forEach { spec ->
      cardsJson.put(spec.id, prefs.getBoolean(spec.key, true))
    }
    FridayV1Client.request(ctx, "POST", "/api/v1/dashboard/config", JSONObject().put("cards", cardsJson)) { res ->
      syncStatusText = if (res?.optBoolean("ok", false) == true) "Saved to Server DB" else "Saved locally (server offline)"
      render()
    }
  }

  private fun render() {
    listCol.removeAllViews()

    // Section: Config -> Dashboard
    listCol.addView(TextView(ctx).apply {
      text = "CONFIG  •  DASHBOARD"; textSize = 12f; typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.parseColor(FridayOsTheme.LIME))
      setPadding(dp(4), dp(4), 0, dp(4))
    })
    listCol.addView(TextView(ctx).apply {
      text = "Only enabled cards are saved and shown on your Dashboard ($syncStatusText)."
      textSize = 13f; setTextColor(Color.parseColor("#A1A1AA"))
      setPadding(dp(4), 0, 0, dp(12))
    })

    dashboardToggles.forEach { spec ->
      val isOn = prefs.getBoolean(spec.key, true)
      val row = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        background = FridayOsTheme.glass(ctx, "#241E202B", "#38FFFFFF", 20)
        setPadding(dp(18), dp(14), dp(16), dp(14))
      }
      val txtCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
      txtCol.addView(TextView(ctx).apply {
        text = spec.title; textSize = 16f; typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.parseColor(FridayOsTheme.WHITE))
      })
      txtCol.addView(TextView(ctx).apply {
        text = spec.subtitle; textSize = 12f
        setTextColor(Color.parseColor("#A1A1AA"))
        setPadding(0, dp(3), 0, 0)
      })

      val togglePill = TextView(ctx).apply {
        text = if (isOn) "ON" else "OFF"
        textSize = 13f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        setTextColor(Color.parseColor(if (isOn) FridayOsTheme.BLACK else "#A1A1AA"))
        background = FridayOsTheme.pill(ctx, if (isOn) FridayOsTheme.LIME else "#2A2A34", 18)
        setPadding(dp(18), dp(10), dp(18), dp(10)); minHeight = dp(42)
      }
      val toggleAction = {
        val next = !prefs.getBoolean(spec.key, true)
        prefs.edit().putBoolean(spec.key, next).apply()
        saveConfigToDb()
      }
      togglePill.setOnClickListener { toggleAction() }
      row.setOnClickListener { toggleAction() }

      row.addView(txtCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(12) })
      row.addView(togglePill)
      listCol.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })
    }

    // Section: OS Pet
    val petOn = prefs.getBoolean("pet_enabled", true)
    val petRow = LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
      background = FridayOsTheme.glass(ctx, "#241E202B", "#38FFFFFF", 20)
      setPadding(dp(18), dp(14), dp(16), dp(14))
    }
    val petTxt = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    petTxt.addView(TextView(ctx).apply { text = "Hero Companion"; textSize = 16f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE) })
    petTxt.addView(TextView(ctx).apply { text = "Spider-Man, Iron Man, Batman, Hulk & Thor"; textSize = 12f; setTextColor(Color.parseColor("#A1A1AA")) })
    val petPill = TextView(ctx).apply {
      text = if (petOn) "ON" else "OFF"; textSize = 13f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
      setTextColor(Color.parseColor(if (petOn) FridayOsTheme.BLACK else "#A1A1AA"))
      background = FridayOsTheme.pill(ctx, if (petOn) FridayOsTheme.LIME else "#2A2A34", 18)
      setPadding(dp(18), dp(10), dp(18), dp(10)); minHeight = dp(42)
    }
    val flipPet = {
      val next = !prefs.getBoolean("pet_enabled", true)
      prefs.edit().putBoolean("pet_enabled", next).apply()
      onPetToggled(next)
      render()
    }
    petPill.setOnClickListener { flipPet() }
    petRow.setOnClickListener { flipPet() }
    petRow.addView(petTxt, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(12) })
    petRow.addView(petPill)
    listCol.addView(petRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4); bottomMargin = dp(8) })

    // Hero Companion Style selector (Spidey / Iron Man / Batman / Hulk / Thor)
    val rawStyle = prefs.getString("pet_style", "spidey") ?: "spidey"
    val curStyle = if (rawStyle in setOf("spidey", "ironman", "batman", "hulk", "thor")) rawStyle else "spidey"
    val styleRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    listOf("spidey" to "Spidey", "ironman" to "IronMan", "batman" to "Batman", "hulk" to "Hulk", "thor" to "Thor").forEachIndexed { idx, (id, label) ->
      val on = curStyle == id
      val chip = TextView(ctx).apply {
        text = label; textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; isSingleLine = true
        setTextColor(Color.parseColor(if (on) FridayOsTheme.BLACK else "#A1A1AA"))
        background = if (on) FridayOsTheme.pill(ctx, FridayOsTheme.VIOLET, 16) else FridayOsTheme.glass(ctx, "#241E202B", "#30FFFFFF", 16)
        setPadding(dp(4), dp(10), dp(4), dp(10)); minHeight = dp(42)
        setOnClickListener { prefs.edit().putString("pet_style", id).apply(); render() }
      }
      styleRow.addView(chip, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
        if (idx > 0) leftMargin = dp(6)
      })
    }
    listCol.addView(styleRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })

    // Section: General
    listCol.addView(TextView(ctx).apply {
      text = "GENERAL"; textSize = 12f; typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.parseColor(FridayOsTheme.VIOLET))
      setPadding(dp(4), dp(14), 0, dp(10))
    })

    fun addActionRow(title: String, sub: String, bgHex: String, onClick: () -> Unit) {
      val card = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        background = FridayOsTheme.pill(ctx, bgHex, 20)
        setPadding(dp(18), dp(16), dp(18), dp(16))
        setOnClickListener { onClick() }
      }
      val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
      col.addView(TextView(ctx).apply { text = title; textSize = 16f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.parseColor(FridayOsTheme.BLACK)) })
      col.addView(TextView(ctx).apply { text = sub; textSize = 12f; setTextColor(Color.parseColor("#27272A")) })
      card.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
      card.addView(TextView(ctx).apply { text = ">"; textSize = 18f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.parseColor(FridayOsTheme.BLACK)) })
      listCol.addView(card, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })
    }

    addActionRow("Server & Key Pairing", "Connect F.R.I.D.A.Y. Server or Laptop 6-digit key", FridayOsTheme.VIOLET, onOpenPairing)
    addActionRow("Edit Profile", "Update your name, avatar & preferences", FridayOsTheme.WHITE, onOpenProfile)
  }
}
