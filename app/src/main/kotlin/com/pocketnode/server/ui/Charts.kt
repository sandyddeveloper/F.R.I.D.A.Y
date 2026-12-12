package com.pocketnode.server.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View

class HistoryChartView(
  ctx: Context,
  colorAHex: String,
  colorBHex: String?,
  private val showGrid: Boolean
) : View(ctx) {
  private val maxSamples = 40
  private val seriesA = ArrayDeque<Float>()
  private val seriesB = ArrayDeque<Float>()

  private val colorA = Color.parseColor(colorAHex)
  private val colorB = colorBHex?.let { Color.parseColor(it) }

  private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.argb(24, 255, 255, 255)
    strokeWidth = 1.5f
    style = Paint.Style.STROKE
  }
  private val linePaintA = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = colorA
    strokeWidth = UiTheme.dp(ctx, 2).toFloat()
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
  }
  private val fillPaintA = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
  }
  private val linePaintB = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = colorB ?: colorA
    strokeWidth = UiTheme.dp(ctx, 2).toFloat()
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
  }

  fun pushSample(a: Float, b: Float? = null) {
    if (seriesA.size >= maxSamples) seriesA.removeFirst()
    seriesA.addLast(a.coerceIn(0f, 100f))
    if (b != null) {
      if (seriesB.size >= maxSamples) seriesB.removeFirst()
      seriesB.addLast(b.coerceIn(0f, 100f))
    }
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val w = width.toFloat()
    val h = height.toFloat()
    if (w <= 0f || h <= 0f) return

    if (showGrid) {
      for (pct in listOf(0.25f, 0.5f, 0.75f)) {
        val y = h * pct
        canvas.drawLine(0f, y, w, y, gridPaint)
      }
    }

    drawSeries(canvas, seriesA, linePaintA, fillPaintA, colorA, w, h, withFill = true)
    if (colorB != null && seriesB.isNotEmpty()) {
      drawSeries(canvas, seriesB, linePaintB, null, colorB, w, h, withFill = false)
    }
  }

  private fun drawSeries(
    canvas: Canvas,
    data: ArrayDeque<Float>,
    linePaint: Paint,
    fillPaint: Paint?,
    baseColor: Int,
    w: Float,
    h: Float,
    withFill: Boolean
  ) {
    if (data.isEmpty()) return
    val padTop = UiTheme.dp(context, 2).toFloat()
    val padBottom = UiTheme.dp(context, 2).toFloat()
    val usableH = (h - padTop - padBottom).coerceAtLeast(4f)
    val list = data.toList()
    val count = list.size
    val stepX = if (count <= 1) w else w / (maxSamples - 1).toFloat()
    val startX = if (count <= 1) 0f else w - (count - 1) * stepX

    val linePath = Path()
    val fillPath = Path()
    list.forEachIndexed { idx, v ->
      val x = if (count == 1) w else startX + idx * stepX
      val y = padTop + usableH * (1f - v / 100f)
      if (idx == 0) {
        linePath.moveTo(x, y)
        fillPath.moveTo(x, h)
        fillPath.lineTo(x, y)
      } else {
        linePath.lineTo(x, y)
        fillPath.lineTo(x, y)
      }
    }
    if (withFill && fillPaint != null && count > 1) {
      fillPath.lineTo(w, h)
      fillPath.close()
      fillPaint.shader = LinearGradient(
        0f, 0f, 0f, h,
        Color.argb(72, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor)),
        Color.argb(4, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor)),
        Shader.TileMode.CLAMP
      )
      canvas.drawPath(fillPath, fillPaint)
    }
    canvas.drawPath(linePath, linePaint)
  }
}

class RingGaugeView(
  ctx: Context,
  accentHex: String
) : View(ctx) {
  private var percent = 0f
  private val accentColor = Color.parseColor(accentHex)
  private val oval = RectF()

  private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.parseColor("#13231A")
    strokeWidth = UiTheme.dp(ctx, 6).toFloat()
    style = Paint.Style.STROKE
  }
  private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = accentColor
    strokeWidth = UiTheme.dp(ctx, 6).toFloat()
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
  }
  private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.WHITE
    textSize = UiTheme.dp(ctx, 17).toFloat()
    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    textAlign = Paint.Align.CENTER
  }

  fun setPercent(p: Float) {
    percent = p.coerceIn(0f, 100f)
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val pad = UiTheme.dp(context, 6).toFloat()
    val size = minOf(width, height).toFloat() - pad * 2f
    if (size <= 0f) return
    val left = (width - size) / 2f
    val top = (height - size) / 2f
    oval.set(left, top, left + size, top + size)

    canvas.drawArc(oval, 0f, 360f, false, trackPaint)
    val sweep = (percent / 100f) * 360f
    if (sweep > 0.5f) {
      canvas.drawArc(oval, -90f, sweep, false, arcPaint)
    }

    val fm = textPaint.fontMetrics
    val centerY = height / 2f - (fm.ascent + fm.descent) / 2f
    canvas.drawText("${percent.toInt()}%", width / 2f, centerY, textPaint)
  }
}
