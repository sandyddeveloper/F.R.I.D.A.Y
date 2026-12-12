package com.pocketnode.server.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.pocketnode.server.PocketNodeApp

object UiTheme {
  fun dp(ctx: Context, v: Int): Int =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics).toInt()

  fun cardBg(
    ctx: Context,
    fillHex: String = "#0A120D",
    strokeHex: String = "#1D3225",
    radiusDp: Int = 26
  ): GradientDrawable = GradientDrawable(
    GradientDrawable.Orientation.TOP_BOTTOM,
    intArrayOf(Color.parseColor(fillHex), Color.parseColor("#060A08"))
  ).apply {
    setStroke(dp(ctx, 1), Color.parseColor(strokeHex))
    cornerRadius = dp(ctx, radiusDp).toFloat()
  }

  fun flatCardBg(
    ctx: Context,
    fillHex: String = "#0C1510",
    strokeHex: String = "#1F3629",
    radiusDp: Int = 20
  ): GradientDrawable = GradientDrawable().apply {
    setColor(Color.parseColor(fillHex))
    setStroke(dp(ctx, 1), Color.parseColor(strokeHex))
    cornerRadius = dp(ctx, radiusDp).toFloat()
  }

  fun addSegmentedBar(ctx: Context, parent: LinearLayout, activeCount: Int = 3, total: Int = 5) {
    val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
    for (i in 0 until total) {
      val seg = android.view.View(ctx).apply {
        background = flatCardBg(
          ctx,
          if (i < activeCount) "#25E27C" else "#1A2820",
          if (i < activeCount) "#25E27C" else "#1A2820",
          99
        )
      }
      row.addView(seg, LinearLayout.LayoutParams(dp(ctx, 26), dp(ctx, 3)).apply {
        marginStart = dp(ctx, 3); marginEnd = dp(ctx, 3)
      })
    }
    parent.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(ctx, 12)
    })
  }

  fun circleBg(
    ctx: Context,
    fillHex: String = "#111A15",
    strokeHex: String = "#22382B"
  ): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(Color.parseColor(fillHex))
    setStroke(dp(ctx, 1), Color.parseColor(strokeHex))
  }

  fun label(ctx: Context, txt: String): TextView = TextView(ctx).apply {
    text = txt
    setTextColor(Color.parseColor("#9CA3AF"))
    textSize = 11f
    typeface = Typeface.DEFAULT_BOLD
    letterSpacing = 0.08f
    setPadding(0, dp(ctx, 10), 0, dp(ctx, 6))
  }

  fun input(ctx: Context, init: String, hintTxt: String, isPassword: Boolean = false): EditText = EditText(ctx).apply {
    setText(init)
    hint = hintTxt
    setHintTextColor(Color.parseColor("#52525B"))
    setTextColor(Color.WHITE)
    textSize = 14f
    typeface = Typeface.MONOSPACE
    background = flatCardBg(ctx, "#080E0B", "#1E3327", 20)
    setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
    isSingleLine = true
    if (isPassword) {
      inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
    }
  }

  fun addMetaCol(ctx: Context, parent: LinearLayout, label: String, initVal: String): TextView {
    val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    col.addView(TextView(ctx).apply {
      text = label
      setTextColor(Color.parseColor("#8A919E"))
      textSize = 10f
      letterSpacing = 0.08f
    })
    val v = TextView(ctx).apply {
      text = initVal
      setTextColor(Color.parseColor("#F4F4F5"))
      textSize = 13f
      typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    col.addView(v)
    parent.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    return v
  }

  fun addMetricCard(
    ctx: Context,
    parent: LinearLayout,
    label: String,
    initVal: String,
    accentHex: String,
    marginRight: Boolean
  ): Pair<TextView, HistoryChartView> {
    val card = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      background = cardBg(ctx)
      setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 12))
    }
    card.addView(TextView(ctx).apply {
      text = label
      setTextColor(Color.parseColor("#8FA396"))
      textSize = 10f
      letterSpacing = 0.08f
    })
    val valTv = TextView(ctx).apply {
      text = initVal
      setTextColor(Color.parseColor(accentHex))
      textSize = 17f
      typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
      setPadding(0, dp(ctx, 3), 0, dp(ctx, 6))
    }
    card.addView(valTv)
    val chart = HistoryChartView(ctx, accentHex, null, showGrid = false)
    card.addView(chart, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 36)))
    parent.addView(card, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
      if (marginRight) marginEnd = dp(ctx, 10)
    })
    return valTv to chart
  }

  fun addRingCard(
    ctx: Context,
    parent: LinearLayout,
    label: String,
    initSub: String,
    accentHex: String,
    marginRight: Boolean
  ): Pair<TextView, RingGaugeView> {
    val card = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      gravity = Gravity.CENTER_HORIZONTAL
      background = cardBg(ctx)
      setPadding(dp(ctx, 14), dp(ctx, 16), dp(ctx, 14), dp(ctx, 14))
    }
    card.addView(TextView(ctx).apply {
      text = label
      setTextColor(Color.parseColor("#8FA396"))
      textSize = 10f
      typeface = Typeface.DEFAULT_BOLD
      letterSpacing = 0.08f
      gravity = Gravity.CENTER
    })
    val ring = RingGaugeView(ctx, accentHex)
    card.addView(ring, LinearLayout.LayoutParams(dp(ctx, 84), dp(ctx, 84)).apply {
      topMargin = dp(ctx, 10)
      bottomMargin = dp(ctx, 8)
    })
    val subTv = TextView(ctx).apply {
      text = initSub
      setTextColor(Color.parseColor("#C2D1C8"))
      textSize = 11f
      typeface = Typeface.MONOSPACE
      gravity = Gravity.CENTER
    }
    card.addView(subTv)
    parent.addView(card, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
      if (marginRight) marginEnd = dp(ctx, 10)
    })
    return subTv to ring
  }

  fun addToggleRow(
    ctx: Context,
    parent: LinearLayout,
    title: String,
    desc: String,
    isSyncing: () -> Boolean,
    onChange: (Boolean) -> Unit
  ): Switch {
    val row = LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER_VERTICAL
      setPadding(0, dp(ctx, 10), 0, dp(ctx, 10))
    }
    val textCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    textCol.addView(TextView(ctx).apply {
      text = title
      setTextColor(Color.WHITE)
      textSize = 14f
      typeface = Typeface.DEFAULT_BOLD
    })
    textCol.addView(TextView(ctx).apply {
      text = desc
      setTextColor(Color.parseColor("#8A919E"))
      textSize = 11f
    })
    row.addView(textCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
      marginEnd = dp(ctx, 12)
    })
    val sw = Switch(ctx).apply {
      setOnCheckedChangeListener { _, isChecked ->
        if (!isSyncing()) onChange(isChecked)
      }
    }
    row.addView(sw)
    parent.addView(row)
    return sw
  }

  fun addServerKeyCard(ctx: Context, parent: LinearLayout) {
    val db = PocketNodeApp.instance.db
    fun maskKey(k: String): String =
      if (k.length > 12) "${k.take(8)}••••${k.takeLast(4)}" else k

    val card = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      background = cardBg(ctx)
      setPadding(dp(ctx, 18), dp(ctx, 14), dp(ctx, 18), dp(ctx, 14))
    }
    card.addView(TextView(ctx).apply {
      text = "SERVER KEY  ·  FOR FRIDAY OS"
      setTextColor(Color.parseColor("#8FA396"))
      textSize = 10f
      typeface = Typeface.DEFAULT_BOLD
      letterSpacing = 0.08f
    })
    val keyTv = TextView(ctx).apply {
      text = maskKey(db.getOrCreateServerKey())
      setTextColor(Color.parseColor("#6EE7B7"))
      textSize = 14f
      typeface = Typeface.MONOSPACE
      setPadding(0, dp(ctx, 6), 0, dp(ctx, 10))
    }
    card.addView(keyTv)

    val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    val btnCopy = Button(ctx).apply {
      text = "Copy Server Key"
      isAllCaps = false
      textSize = 12f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.parseColor("#04120A"))
      background = emeraldPillDrawable(ctx, 99)
      setOnClickListener {
        val k = db.getOrCreateServerKey()
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("F.R.I.D.A.Y Server Key", k))
        Toast.makeText(ctx, "Server Key copied", Toast.LENGTH_SHORT).show()
      }
    }
    val btnRotate = Button(ctx).apply {
      text = "Rotate"
      isAllCaps = false
      textSize = 12f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.parseColor("#C2D1C8"))
      background = flatCardBg(ctx, "#111A15", "#243D2E", 99)
      setOnClickListener {
        keyTv.text = maskKey(db.rotateServerKey())
        Toast.makeText(ctx, "New Server Key generated", Toast.LENGTH_SHORT).show()
      }
    }
    row.addView(btnCopy, LinearLayout.LayoutParams(0, dp(ctx, 38), 1f).apply { marginEnd = dp(ctx, 8) })
    row.addView(btnRotate, LinearLayout.LayoutParams(dp(ctx, 88), dp(ctx, 38)))
    card.addView(row)
    parent.addView(card, LinearLayout.LayoutParams(
      LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = dp(ctx, 12) })
  }

  fun formatUptime(sec: Long): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return when {
      h > 0 -> "${h}h ${m}m"
      m > 0 -> "${m}m ${s}s"
      else -> "${s}s"
    }
  }
}
