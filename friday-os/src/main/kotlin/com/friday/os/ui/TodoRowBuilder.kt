package com.friday.os.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.friday.os.TodoAlertReceiver
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date

internal object TodoRowBuilder {

  private fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

  fun buildCard(
    ctx: Context,
    t: JSONObject,
    fmt: SimpleDateFormat,
    onToggleDone: (String, Boolean) -> Unit,
    onEdit: (String, String, String, String, String) -> Unit,
    onDelete: (String) -> Unit
  ): FrameLayout {
    val id = t.optString("id")
    val isDone = t.optBoolean("done", false)
    val pri = t.optString("priority", "medium")
    val notes = t.optString("notes", "").trim()
    val bgHex = when {
      isDone -> "#1B1B22"
      pri == "high" -> FridayOsTheme.VIOLET
      pri == "medium" -> FridayOsTheme.LIME
      else -> FridayOsTheme.WHITE
    }
    val inkHex = if (isDone) "#A1A1AA" else FridayOsTheme.BLACK
    val subInk = if (isDone) "#71717A" else "#27272A"
    val stampBg = when {
      isDone -> "#2E2E38"
      pri == "high" -> FridayOsTheme.LIME
      pri == "medium" -> FridayOsTheme.VIOLET
      else -> FridayOsTheme.LIME
    }

    val wrap = FrameLayout(ctx).apply { clipChildren = false }
    val row = LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
      background = FridayOsTheme.pill(ctx, bgHex, 32, if (isDone) "#2E2E38" else null)
      setPadding(dp(ctx, 16), dp(ctx, 16), dp(ctx, 14), dp(ctx, 16))
    }

    val checkCircle = FrameLayout(ctx).apply {
      background = FridayOsTheme.circle(ctx, FridayOsTheme.BLACK, if (isDone) FridayOsTheme.LIME else null)
      setOnClickListener { onToggleDone(id, !isDone) }
      if (isDone) {
        addView(OsIconView(ctx, OsIcon.CHECK, FridayOsTheme.LIME), FrameLayout.LayoutParams(dp(ctx, 22), dp(ctx, 22), Gravity.CENTER))
      } else {
        addView(View(ctx).apply {
          background = FridayOsTheme.circle(ctx, "#00000000", FridayOsTheme.WHITE)
        }, FrameLayout.LayoutParams(dp(ctx, 16), dp(ctx, 16), Gravity.CENTER))
      }
    }
    row.addView(checkCircle, LinearLayout.LayoutParams(dp(ctx, 44), dp(ctx, 44)).apply { marginEnd = dp(ctx, 14) })

    val txtCol = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      setOnClickListener { onEdit(id, t.optString("title"), notes, pri, t.optString("category", "work")) }
    }
    txtCol.addView(TextView(ctx).apply {
      text = t.optString("title")
      setTextColor(Color.parseColor(inkHex)); textSize = 17f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
      if (isDone) paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
    })
    if (notes.isNotEmpty()) {
      txtCol.addView(TextView(ctx).apply {
        text = notes; setTextColor(Color.parseColor(subInk)); textSize = 12f; maxLines = 1
      })
    }
    val rem = t.optLong("remindAt", 0L)
    val remStr = if (rem > 0L) " · ${fmt.format(Date(rem))}" else ""
    txtCol.addView(TextView(ctx).apply {
      text = "${t.optString("category", "work").uppercase()}$remStr"
      setTextColor(Color.parseColor(subInk)); textSize = 11f; typeface = Typeface.DEFAULT_BOLD
      setPadding(0, dp(ctx, 3), 0, 0)
    })
    row.addView(txtCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
      marginEnd = dp(ctx, 8)
    })

    val rightCol = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    rightCol.addView(TextView(ctx).apply {
      text = if (isDone) "DONE" else pri.uppercase()
      setTextColor(Color.parseColor(if (isDone) "#A1A1AA" else FridayOsTheme.BLACK))
      textSize = 9f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
      background = TornStickerDrawable(stampBg, 6f)
      setPadding(dp(ctx, 9), dp(ctx, 4), dp(ctx, 9), dp(ctx, 4)); rotation = -6f
    }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      marginEnd = dp(ctx, 8)
    })

    val delBtn = FrameLayout(ctx).apply {
      background = FridayOsTheme.circle(ctx, FridayOsTheme.BLACK)
      setOnClickListener { onDelete(id) }
      addView(OsIconView(ctx, OsIcon.CLOSE, FridayOsTheme.WHITE), FrameLayout.LayoutParams(dp(ctx, 16), dp(ctx, 16), Gravity.CENTER))
    }
    rightCol.addView(delBtn, LinearLayout.LayoutParams(dp(ctx, 32), dp(ctx, 32)))
    row.addView(rightCol)
    wrap.addView(row)
    return wrap
  }

  fun buildAlertBanner(
    ctx: Context,
    onDone: () -> Unit,
    onSnooze: () -> Unit
  ): Triple<LinearLayout, TextView, TextView> {
    val card = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 22)
      setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 14))
      visibility = View.GONE
    }
    val aTop = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    aTop.addView(TextView(ctx).apply {
      text = "DUE NOW"; setTextColor(Color.parseColor(FridayOsTheme.BLACK)); textSize = 10f; typeface = Typeface.DEFAULT_BOLD
      background = TornStickerDrawable(FridayOsTheme.VIOLET, 7f); setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 10), dp(ctx, 4))
    })
    val titleTv = TextView(ctx).apply {
      text = "Task reminder"; setTextColor(Color.parseColor(FridayOsTheme.BLACK)); textSize = 15f; typeface = Typeface.DEFAULT_BOLD
      setPadding(dp(ctx, 10), 0, 0, 0)
    }
    aTop.addView(titleTv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    card.addView(aTop)
    val subTv = TextView(ctx).apply {
      text = "Tap Done or Snooze 10m"; setTextColor(Color.parseColor("#27272A")); textSize = 12f
      setPadding(0, dp(ctx, 4), 0, dp(ctx, 8))
    }
    card.addView(subTv)
    val aBtns = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    val btnDone = TextView(ctx).apply {
      text = "Mark Done"; setTextColor(Color.WHITE); textSize = 12f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
      background = FridayOsTheme.pill(ctx, FridayOsTheme.BLACK, 99); setPadding(dp(ctx, 14), dp(ctx, 7), dp(ctx, 14), dp(ctx, 7))
      setOnClickListener { onDone() }
    }
    val btnSnooze = TextView(ctx).apply {
      text = "Snooze 10m"; setTextColor(Color.parseColor(FridayOsTheme.BLACK)); textSize = 12f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
      background = FridayOsTheme.pill(ctx, FridayOsTheme.WHITE, 99); setPadding(dp(ctx, 14), dp(ctx, 7), dp(ctx, 14), dp(ctx, 7))
      setOnClickListener { onSnooze() }
    }
    aBtns.addView(btnDone, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(ctx, 8) })
    aBtns.addView(btnSnooze, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    card.addView(aBtns)
    return Triple(card, titleTv, subTv)
  }

  fun syncDueAlerts(
    ctx: Context,
    cachedTodos: JSONArray,
    notifiedIds: MutableSet<String>,
    alertCard: LinearLayout,
    alertTitleTv: TextView,
    alertSubTv: TextView
  ): String {
    val now = System.currentTimeMillis()
    var firstDue: JSONObject? = null
    for (i in 0 until cachedTodos.length()) {
      val t = cachedTodos.getJSONObject(i)
      val id = t.optString("id")
      val title = t.optString("title")
      val pri = t.optString("priority", "high")
      val isDone = t.optBoolean("done", false)
      val rem = t.optLong("remindAt", 0L)
      if (isDone) {
        TodoAlertReceiver.cancelAlert(ctx, id)
      } else if (rem > now) {
        TodoAlertReceiver.scheduleAlert(ctx, id, title, pri, rem)
      } else if (rem in 1..now) {
        if (firstDue == null) firstDue = t
        if (notifiedIds.add(id)) TodoAlertReceiver.showNotification(ctx, id, title, pri)
      }
    }
    return if (firstDue != null) {
      alertTitleTv.text = firstDue.optString("title")
      alertSubTv.text = "${firstDue.optString("category", "work").uppercase()} · Reminder reached"
      alertCard.visibility = View.VISIBLE
      firstDue.optString("id")
    } else {
      alertCard.visibility = View.GONE
      ""
    }
  }

  fun requestJson(method: String, urlStr: String, key: String, body: JSONObject?): JSONObject? = runCatching {
    val c = (URL(urlStr).openConnection() as HttpURLConnection).apply {
      requestMethod = method; connectTimeout = 2500; readTimeout = 4000
      if (key.isNotEmpty()) {
        setRequestProperty("X-Server-Token", key)
        setRequestProperty("Authorization", "Bearer $key")
      }
      if (body != null) {
        doOutput = true; setRequestProperty("Content-Type", "application/json")
      }
    }
    if (body != null) OutputStreamWriter(c.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
    if (c.responseCode in 200..299) JSONObject(c.inputStream.bufferedReader().readText()) else null
  }.getOrNull()
}
