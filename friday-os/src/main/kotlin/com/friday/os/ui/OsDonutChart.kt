package com.friday.os.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.view.View

/**
 * Multi-segment thick donut ring matching the right-side System & Tool Usage screen.
 */
class OsDonutChart(ctx: Context) : View(ctx) {
  data class Slice(val pct: Float, val colorHex: String)

  private var slices = listOf(
    Slice(37f, FridayOsTheme.LIME),
    Slice(24f, FridayOsTheme.PINK),
    Slice(18f, FridayOsTheme.VIOLET),
    Slice(13f, FridayOsTheme.ORANGE),
    Slice(8f, FridayOsTheme.BLUE)
  )

  private val oval = RectF()
  private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeWidth = FridayOsTheme.dp(ctx, 34).toFloat()
    strokeCap = Paint.Cap.BUTT
  }

  fun setSlices(next: List<Slice>) {
    slices = next
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val pad = FridayOsTheme.dp(context, 18).toFloat()
    val size = minOf(width, height).toFloat() - pad * 2f
    if (size <= 0f) return
    val l = (width - size) / 2f
    val t = (height - size) / 2f
    oval.set(l, t, l + size, t + size)

    var start = -90f
    val total = slices.sumOf { it.pct.toDouble() }.toFloat().coerceAtLeast(1f)
    for (s in slices) {
      val sweep = (s.pct / total) * 360f
      arcPaint.color = Color.parseColor(s.colorHex)
      canvas.drawArc(oval, start, sweep, false, arcPaint)
      start += sweep
    }
  }
}

/**
 * Neo-brutalist live dual-series / sparkline chart for Server Widgets.
 */
class OsLiveChartView(
  ctx: Context,
  colorAHex: String,
  colorBHex: String? = null,
  private val showGrid: Boolean = true
) : View(ctx) {
  private val maxSamples = 30
  private val seriesA = ArrayDeque<Float>()
  private val seriesB = ArrayDeque<Float>()

  private val colorA = Color.parseColor(colorAHex)
  private val colorB = colorBHex?.let { Color.parseColor(it) }

  private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.argb(30, 255, 255, 255); strokeWidth = 1.5f; style = Paint.Style.STROKE
  }
  private val lineA = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = colorA; strokeWidth = FridayOsTheme.dp(ctx, 3).toFloat(); style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
  }
  private val lineB = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = colorB ?: colorA; strokeWidth = FridayOsTheme.dp(ctx, 2).toFloat(); style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
  }
  private val fillA = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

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
    val w = width.toFloat(); val h = height.toFloat()
    if (w <= 0f || h <= 0f) return
    if (showGrid) {
      for (f in listOf(0.25f, 0.5f, 0.75f)) canvas.drawLine(0f, h * f, w, h * f, gridPaint)
    }
    drawSeries(canvas, seriesA, lineA, fillA, colorA, w, h, withFill = true)
    if (colorB != null && seriesB.isNotEmpty()) {
      drawSeries(canvas, seriesB, lineB, null, colorB, w, h, withFill = false)
    }
  }

  private fun drawSeries(
    canvas: Canvas, data: ArrayDeque<Float>, linePaint: Paint, fillPaint: Paint?,
    baseColor: Int, w: Float, h: Float, withFill: Boolean
  ) {
    if (data.isEmpty()) return
    val pad = FridayOsTheme.dp(context, 4).toFloat()
    val usable = (h - pad * 2f).coerceAtLeast(4f)
    val list = data.toList()
    val count = list.size
    val stepX = if (count <= 1) w else w / (maxSamples - 1).toFloat()
    val startX = if (count <= 1) 0f else w - (count - 1) * stepX
    val lp = Path(); val fp = Path()
    list.forEachIndexed { i, v ->
      val x = if (count == 1) w else startX + i * stepX
      val y = pad + usable * (1f - v / 100f)
      if (i == 0) { lp.moveTo(x, y); fp.moveTo(x, h); fp.lineTo(x, y) }
      else { lp.lineTo(x, y); fp.lineTo(x, y) }
    }
    if (withFill && fillPaint != null && count > 1) {
      fp.lineTo(w, h); fp.close()
      fillPaint.shader = LinearGradient(
        0f, 0f, 0f, h,
        Color.argb(85, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor)),
        Color.argb(6, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor)),
        Shader.TileMode.CLAMP
      )
      canvas.drawPath(fp, fillPaint)
    }
    canvas.drawPath(lp, linePaint)
  }
}

/**
 * Bold Neo-Brutalist progress bar for Memory, Storage, and Battery widgets.
 */
class OsBarView(ctx: Context, trackHex: String, fillHex: String) : View(ctx) {
  private var percent = 0f
  private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(trackHex) }
  private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(fillHex) }
  private val rect = RectF()

  fun setPercent(p: Float) {
    percent = p.coerceIn(0f, 100f)
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val w = width.toFloat(); val h = height.toFloat()
    if (w <= 0f || h <= 0f) return
    val r = h / 2f
    rect.set(0f, 0f, w, h)
    canvas.drawRoundRect(rect, r, r, trackPaint)
    val fw = (w * (percent / 100f)).coerceAtLeast(if (percent > 0f) h else 0f)
    if (fw > 0f) {
      rect.set(0f, 0f, fw, h)
      canvas.drawRoundRect(rect, r, r, fillPaint)
    }
  }
}
