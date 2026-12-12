package com.pocketnode.server.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

enum class IconKind {
  SERVER, SLIDERS, KEYBOARD, MOON, PLAY, STOP, BOLT, REFRESH, BACK
}

/**
 * Crisp Material-style 1.75dp stroke vector icon drawn on Canvas (zero emojis).
 */
class VectorIconView(
  ctx: Context,
  private val kind: IconKind,
  colorHex: String = "#9CAEA3"
) : View(ctx) {
  private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
    strokeWidth = UiTheme.dp(ctx, 2).toFloat() * 0.9f
    color = Color.parseColor(colorHex)
  }
  private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
    color = Color.parseColor(colorHex)
  }
  private val rect = RectF()
  private val path = Path()

  fun setTint(hex: String) {
    val c = Color.parseColor(hex)
    paint.color = c
    fillPaint.color = c
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val s = minOf(width, height).toFloat()
    if (s <= 0f) return
    val p = s * 0.22f
    val l = (width - s) / 2f + p
    val t = (height - s) / 2f + p
    val r = (width + s) / 2f - p
    val b = (height + s) / 2f - p
    val w = r - l
    val h = b - t
    val cx = width / 2f
    val cy = height / 2f

    when (kind) {
      IconKind.SERVER -> {
        rect.set(l, t + h * 0.08f, r, t + h * 0.44f)
        canvas.drawRoundRect(rect, w * 0.14f, w * 0.14f, paint)
        rect.set(l, t + h * 0.56f, r, t + h * 0.92f)
        canvas.drawRoundRect(rect, w * 0.14f, w * 0.14f, paint)
        canvas.drawCircle(l + w * 0.2f, t + h * 0.26f, w * 0.045f, fillPaint)
        canvas.drawCircle(l + w * 0.2f, t + h * 0.74f, w * 0.045f, fillPaint)
      }
      IconKind.SLIDERS -> {
        val y1 = t + h * 0.25f
        val y2 = cy
        val y3 = t + h * 0.75f
        canvas.drawLine(l, y1, r, y1, paint)
        canvas.drawLine(l, y2, r, y2, paint)
        canvas.drawLine(l, y3, r, y3, paint)
        canvas.drawCircle(l + w * 0.3f, y1, w * 0.11f, fillPaint)
        canvas.drawCircle(l + w * 0.7f, y2, w * 0.11f, fillPaint)
        canvas.drawCircle(l + w * 0.4f, y3, w * 0.11f, fillPaint)
      }
      IconKind.KEYBOARD -> {
        rect.set(l, t + h * 0.18f, r, b - h * 0.18f)
        canvas.drawRoundRect(rect, w * 0.14f, w * 0.14f, paint)
        val dotR = w * 0.04f
        for (i in 0..3) {
          val dx = l + w * (0.22f + i * 0.185f)
          canvas.drawCircle(dx, t + h * 0.40f, dotR, fillPaint)
        }
        canvas.drawLine(l + w * 0.26f, t + h * 0.62f, r - w * 0.26f, t + h * 0.62f, paint)
      }
      IconKind.MOON -> {
        path.reset()
        path.addArc(l, t, r, b, -60f, 240f)
        canvas.drawPath(path, paint)
        canvas.drawCircle(cx + w * 0.08f, cy - h * 0.08f, w * 0.28f, Paint(paint).apply { alpha = 0 })
      }
      IconKind.PLAY -> {
        path.reset()
        path.moveTo(l + w * 0.25f, t + h * 0.14f)
        path.lineTo(r - w * 0.12f, cy)
        path.lineTo(l + w * 0.25f, b - h * 0.14f)
        path.close()
        canvas.drawPath(path, fillPaint)
      }
      IconKind.STOP -> {
        rect.set(l + w * 0.2f, t + h * 0.2f, r - w * 0.2f, b - h * 0.2f)
        canvas.drawRoundRect(rect, w * 0.12f, w * 0.12f, fillPaint)
      }
      IconKind.BOLT -> {
        path.reset()
        path.moveTo(cx + w * 0.08f, t + h * 0.05f)
        path.lineTo(l + w * 0.14f, cy + h * 0.04f)
        path.lineTo(cx, cy + h * 0.04f)
        path.lineTo(cx - w * 0.08f, b - h * 0.05f)
        path.lineTo(r - w * 0.14f, cy - h * 0.04f)
        path.lineTo(cx, cy - h * 0.04f)
        path.close()
        canvas.drawPath(path, paint)
      }
      IconKind.REFRESH -> {
        rect.set(l + w * 0.06f, t + h * 0.06f, r - w * 0.06f, b - h * 0.06f)
        canvas.drawArc(rect, -40f, 285f, false, paint)
        canvas.drawLine(r - w * 0.08f, t + h * 0.1f, r - w * 0.08f, t + h * 0.34f, paint)
        canvas.drawLine(r - w * 0.30f, t + h * 0.34f, r - w * 0.08f, t + h * 0.34f, paint)
      }
      IconKind.BACK -> {
        path.reset()
        path.moveTo(cx + w * 0.16f, t + h * 0.15f)
        path.lineTo(l + w * 0.22f, cy)
        path.lineTo(cx + w * 0.16f, b - h * 0.15f)
        canvas.drawPath(path, paint)
      }
    }
  }
}
