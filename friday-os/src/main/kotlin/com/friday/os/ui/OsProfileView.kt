package com.friday.os.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * Profile screen in Neo-Brutalist Acid-Lime / Electric-Violet / Pitch-Black zine style,
 * combining user profile details with live data fetched from F.R.I.D.A.Y Server & AI APIs.
 */
object OsProfileView {
  private fun dp(ctx: Context, v: Int): Int = FridayOsTheme.dp(ctx, v)

  fun build(
    ctx: Context,
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenPairing: () -> Unit
  ): Pair<View, () -> Unit> {
    val scroll = ScrollView(ctx).apply {
      setBackgroundColor(Color.parseColor(FridayOsTheme.BLACK))
      isVerticalScrollBarEnabled = false
    }
    val col = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      clipChildren = false
      setPadding(dp(ctx, 20), dp(ctx, 16), dp(ctx, 20), dp(ctx, 28))
    }

    lateinit var refreshFn: () -> Unit

    // Top Bar
    val top = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val backBtn = FrameLayout(ctx).apply {
      background = FridayOsTheme.circle(ctx, FridayOsTheme.WHITE)
      setOnClickListener { onBack() }
      addView(OsIconView(ctx, OsIcon.BACK, FridayOsTheme.BLACK), FrameLayout.LayoutParams(dp(ctx, 22), dp(ctx, 22), Gravity.CENTER))
    }
    val refBtn = FrameLayout(ctx).apply {
      background = FridayOsTheme.circle(ctx, FridayOsTheme.WHITE)
      setOnClickListener { refreshFn() }
      addView(OsIconView(ctx, OsIcon.REFRESH, FridayOsTheme.BLACK), FrameLayout.LayoutParams(dp(ctx, 22), dp(ctx, 22), Gravity.CENTER))
    }
    top.addView(backBtn, LinearLayout.LayoutParams(dp(ctx, 40), dp(ctx, 40)))
    top.addView(TextView(ctx).apply {
      text = "Profile"
      setTextColor(Color.WHITE); textSize = 18f; typeface = Typeface.create("sans-serif-black", Typeface.BOLD); gravity = Gravity.CENTER
    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    top.addView(refBtn, LinearLayout.LayoutParams(dp(ctx, 40), dp(ctx, 40)))
    col.addView(top, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 16)
    })

    // Tilted Acid-Lime Profile Hero Card
    val heroWrap = FrameLayout(ctx).apply { clipChildren = false }
    val limeCard = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 26)
      setPadding(dp(ctx, 20), dp(ctx, 26), dp(ctx, 20), dp(ctx, 20))
      rotation = -1.8f
    }

    val profRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val avatarBox = FrameLayout(ctx).apply {
      background = FridayOsTheme.circle(ctx, FridayOsTheme.BLACK)
      clipToOutline = true
    }
    val avatarLetter = TextView(ctx).apply {
      text = "F"; setTextColor(Color.parseColor(FridayOsTheme.LIME)); textSize = 24f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
    }
    val avatarImg = ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP; visibility = View.GONE }
    avatarBox.addView(avatarLetter, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    avatarBox.addView(avatarImg, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    profRow.addView(avatarBox, LinearLayout.LayoutParams(dp(ctx, 64), dp(ctx, 64)).apply { marginEnd = dp(ctx, 14) })

    val infoCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    val nameTv = TextView(ctx).apply {
      text = "Friday User"; setTextColor(Color.parseColor(FridayOsTheme.BLACK)); textSize = 22f
      typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
    }
    val contactTv = TextView(ctx).apply {
      text = "No phone · No email"; setTextColor(Color.parseColor("#27272A")); textSize = 12f
    }
    infoCol.addView(nameTv)
    infoCol.addView(contactTv)
    profRow.addView(infoCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    limeCard.addView(profRow)

    heroWrap.addView(limeCard, FrameLayout.LayoutParams(
      FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(ctx, 14) })

    heroWrap.addView(TextView(ctx).apply {
      text = "FRIDAY OS\nMEMBER"
      setTextColor(Color.parseColor(FridayOsTheme.BLACK)); textSize = 10f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
      background = TornStickerDrawable(FridayOsTheme.VIOLET, 8f)
      setPadding(dp(ctx, 12), dp(ctx, 6), dp(ctx, 12), dp(ctx, 6)); rotation = -8f
    }, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START))
    col.addView(heroWrap, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 16)
    })

    // Helper for API info cards
    fun makeCard(bgHex: String, strokeHex: String? = null) = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      background = FridayOsTheme.pill(ctx, bgHex, 24, strokeHex)
      setPadding(dp(ctx, 18), dp(ctx, 16), dp(ctx, 18), dp(ctx, 16))
    }

    fun addKv(parent: LinearLayout, key: String, initVal: String, inkHex: String, subHex: String): TextView {
      val r = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(ctx, 5), 0, dp(ctx, 5)) }
      r.addView(TextView(ctx).apply {
        text = key; setTextColor(Color.parseColor(subHex)); textSize = 13f
      }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
      val v = TextView(ctx).apply {
        text = initVal; setTextColor(Color.parseColor(inkHex)); textSize = 13f; typeface = Typeface.DEFAULT_BOLD
      }
      r.addView(v)
      parent.addView(r)
      return v
    }

    // Card 1: Live Server Connection (White)
    val srvCard = makeCard(FridayOsTheme.WHITE)
    srvCard.addView(TextView(ctx).apply {
      text = "F.R.I.D.A.Y SERVER (LIVE API)"; setTextColor(Color.parseColor("#52525B")); textSize = 10f; typeface = Typeface.DEFAULT_BOLD
      setPadding(0, 0, 0, dp(ctx, 6))
    })
    val srvStatusTv = addKv(srvCard, "Status", "Checking...", FridayOsTheme.BLACK, "#52525B")
    val srvHostTv = addKv(srvCard, "Endpoint", "127.0.0.1:8765", FridayOsTheme.BLACK, "#52525B")
    val srvDeviceTv = addKv(srvCard, "Device / Mode", "—", FridayOsTheme.BLACK, "#52525B")
    val srvPeersTv = addKv(srvCard, "Paired Devices", "0", FridayOsTheme.BLACK, "#52525B")
    col.addView(srvCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 12)
    })

    // Card 2: F.R.I.D.A.Y AI Engine (Electric-Violet)
    val aiCard = makeCard(FridayOsTheme.VIOLET)
    aiCard.addView(TextView(ctx).apply {
      text = "F.R.I.D.A.Y AI ENGINE (LIVE API)"; setTextColor(Color.parseColor("#18181B")); textSize = 10f; typeface = Typeface.DEFAULT_BOLD
      setPadding(0, 0, 0, dp(ctx, 6))
    })
    val aiStatusTv = addKv(aiCard, "Engine", "Checking...", FridayOsTheme.BLACK, "#18181B")
    val aiModelTv = addKv(aiCard, "Active Model", "—", FridayOsTheme.BLACK, "#18181B")
    val aiProfileTv = addKv(aiCard, "Speed Profile", "—", FridayOsTheme.BLACK, "#18181B")
    val aiPerfTv = addKv(aiCard, "Avg Latency", "—", FridayOsTheme.BLACK, "#18181B")
    col.addView(aiCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 16)
    })

    // Bottom Actions
    val btnRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    val btnEdit = Button(ctx).apply {
      text = "Edit Profile"; isAllCaps = false; textSize = 14f; typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.parseColor(FridayOsTheme.BLACK))
      background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 26)
      setOnClickListener { onEditProfile() }
    }
    val btnPair = Button(ctx).apply {
      text = "Server & Key"; isAllCaps = false; textSize = 14f; typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.WHITE)
      background = FridayOsTheme.pill(ctx, "#1E1E24", 26, "#34343E")
      setOnClickListener { onOpenPairing() }
    }
    btnRow.addView(btnEdit, LinearLayout.LayoutParams(0, dp(ctx, 48), 1f).apply { marginEnd = dp(ctx, 10) })
    btnRow.addView(btnPair, LinearLayout.LayoutParams(0, dp(ctx, 48), 1f))
    col.addView(btnRow)

    refreshFn = {
      val prefs = ctx.getSharedPreferences("friday_os_prefs", Context.MODE_PRIVATE)
      val name = prefs.getString("user_name", "")?.trim().orEmpty().ifEmpty { "Friday User" }
      val phone = prefs.getString("user_phone", "")?.trim().orEmpty()
      val email = prefs.getString("user_email", "")?.trim().orEmpty()
      nameTv.text = name
      avatarLetter.text = name.first().uppercase()
      val parts = listOf(phone, email).filter { it.isNotEmpty() }
      contactTv.text = if (parts.isEmpty()) "Tap Edit Profile to add phone & email" else parts.joinToString("  ·  ")

      prefs.getString("avatar_uri", null)?.let { uriStr ->
        runCatching {
          ctx.contentResolver.openInputStream(Uri.parse(uriStr))?.use { inp ->
            BitmapFactory.decodeStream(inp)?.let { bmp ->
              avatarImg.setImageBitmap(bmp); avatarImg.visibility = View.VISIBLE; avatarLetter.visibility = View.GONE
            }
          }
        }
      }

      val hostRaw = prefs.getString("server_host", "127.0.0.1:8765")?.trim().orEmpty().ifEmpty { "127.0.0.1:8765" }
      val base = if (hostRaw.startsWith("http")) hostRaw.trimEnd('/') else "http://$hostRaw"
      val key = prefs.getString("server_key", "")?.trim().orEmpty()
      val aiBase = base.replace(":8765", ":8000")

      thread {
        val srvJson = fetchJson("$base/api/state", key)
        val aiMetrics = fetchJson("$aiBase/api/metrics", key)
        scroll.post {
          srvHostTv.text = hostRaw
          if (srvJson != null) {
            val t = srvJson.optJSONObject("telemetry")
            val s = srvJson.optJSONObject("settings")
            val peers = srvJson.optJSONArray("pairedDevices")?.length() ?: 0
            val pure = s?.optString("pureServerMode", "true") == "true"
            val devName = s?.optString("deviceName", "GravityPro") ?: "GravityPro"
            val ip = t?.optString("ip", "127.0.0.1") ?: "127.0.0.1"
            srvStatusTv.text = "CONNECTED ($ip)"
            srvDeviceTv.text = "$devName · ${if (pure) "PURE LOCK" else "STANDARD"}"
            srvPeersTv.text = "$peers paired"
          } else {
            srvStatusTv.text = "OFFLINE"
            srvDeviceTv.text = "—"
          }

          if (aiMetrics != null) {
            val online = aiMetrics.optBoolean("ollama_online", false)
            aiStatusTv.text = if (online) "ONLINE" else "STARTING"
            aiModelTv.text = aiMetrics.optString("active_model", "—")
            aiProfileTv.text = aiMetrics.optString("speed_profile", "turbo").uppercase()
            val avgMs = aiMetrics.optDouble("avg_response_ms", 0.0)
            val reqs = aiMetrics.optInt("total_requests", 0)
            aiPerfTv.text = if (avgMs > 0) "${String.format("%.1fs", avgMs / 1000.0)} ($reqs reqs)" else "0 reqs"
          } else {
            aiStatusTv.text = "OFFLINE"
            aiModelTv.text = "—"
            aiProfileTv.text = "—"
            aiPerfTv.text = "—"
          }
        }
      }
    }

    scroll.addView(col)
    return scroll to refreshFn
  }

  private fun fetchJson(urlStr: String, key: String): JSONObject? = runCatching {
    val c = (URL(urlStr).openConnection() as HttpURLConnection).apply {
      connectTimeout = 2000; readTimeout = 2500
      if (key.isNotEmpty()) {
        setRequestProperty("X-Server-Token", key)
        setRequestProperty("Authorization", "Bearer $key")
      }
    }
    if (c.responseCode in 200..299) JSONObject(c.inputStream.bufferedReader().readText()) else null
  }.getOrNull()
}
