package com.friday.os.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

enum class OsIcon {
  TERMINAL, API, VAULT, DEPLOY, AI, CHART, HOME, GRID, BACK, REFRESH, BELL, MENU, ARROW_RIGHT, LOCK, CHECK, CLOSE
}

/**
 * Crisp Canvas vector icon renderer (zero emojis).
 */
class OsIconView(
  ctx: Context,
  private val icon: OsIcon,
  colorHex: String = "#111111"
) : View(ctx) {
  private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
    strokeWidth = FridayOsTheme.dp(ctx, 2).toFloat()
    color = Color.parseColor(colorHex)
  }
  private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
    color = Color.parseColor(colorHex)
  }
  private val rect = RectF()
  private val path = Path()

  fun setTint(hex: String) {
    val c = Color.parseColor(hex)
    paint.color = c
    fill.color = c
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val s = minOf(width, height).toFloat()
    if (s <= 0f) return
    paint.strokeWidth = maxOf(FridayOsTheme.dp(context, 2).toFloat(), s * 0.082f)
    val p = s * 0.14f
    val l = (width - s) / 2f + p
    val t = (height - s) / 2f + p
    val r = (width + s) / 2f - p
    val b = (height + s) / 2f - p
    val w = r - l
    val h = b - t
    val cx = width / 2f
    val cy = height / 2f

    when (icon) {
      OsIcon.TERMINAL -> {
        val oldSw = paint.strokeWidth
        paint.strokeWidth = oldSw * 0.8f
        // Laptop base
        rect.set(l, b - h * 0.18f, r, b)
        canvas.drawRoundRect(rect, w * 0.06f, w * 0.06f, paint)
        // Laptop screen U-frame (open at top for gear)
        path.reset()
        path.moveTo(l + w * 0.18f, t + h * 0.22f)
        path.lineTo(l + w * 0.08f, t + h * 0.22f)
        path.lineTo(l + w * 0.08f, b - h * 0.18f)
        path.lineTo(r - w * 0.08f, b - h * 0.18f)
        path.lineTo(r - w * 0.08f, t + h * 0.22f)
        path.lineTo(r - w * 0.18f, t + h * 0.22f)
        canvas.drawPath(path, paint)
        // Top-center gear + 8 teeth + inner microchip
        val gy = t + h * 0.28f
        val gr = w * 0.22f
        canvas.drawCircle(cx, gy, gr, paint)
        for (i in 0 until 8) {
          val rad = Math.toRadians(i * 45.0)
          val sx = cx + (gr * kotlin.math.cos(rad)).toFloat()
          val sy = gy + (gr * kotlin.math.sin(rad)).toFloat()
          val ex = cx + ((gr + w * 0.07f) * kotlin.math.cos(rad)).toFloat()
          val ey = gy + ((gr + w * 0.07f) * kotlin.math.sin(rad)).toFloat()
          canvas.drawLine(sx, sy, ex, ey, paint)
        }
        rect.set(cx - gr * 0.38f, gy - gr * 0.38f, cx + gr * 0.38f, gy + gr * 0.38f)
        canvas.drawRoundRect(rect, gr * 0.14f, gr * 0.14f, paint)
        // Two circuit traces below gear
        path.reset()
        path.moveTo(cx - w * 0.13f, gy + gr + h * 0.08f)
        path.lineTo(cx - w * 0.2f, cy + h * 0.16f)
        path.lineTo(l + w * 0.24f, cy + h * 0.16f)
        path.moveTo(cx + w * 0.13f, gy + gr + h * 0.08f)
        path.lineTo(cx + w * 0.2f, cy + h * 0.16f)
        path.lineTo(r - w * 0.24f, cy + h * 0.16f)
        canvas.drawPath(path, paint)
        canvas.drawCircle(l + w * 0.21f, cy + h * 0.16f, w * 0.045f, fill)
        canvas.drawCircle(r - w * 0.21f, cy + h * 0.16f, w * 0.045f, fill)
        paint.strokeWidth = oldSw
      }
      OsIcon.API -> {
        canvas.drawCircle(cx, cy, w * 0.16f, paint)
        canvas.drawCircle(l + w * 0.15f, t + h * 0.2f, w * 0.1f, fill)
        canvas.drawCircle(r - w * 0.15f, t + h * 0.2f, w * 0.1f, fill)
        canvas.drawCircle(l + w * 0.15f, b - h * 0.2f, w * 0.1f, fill)
        canvas.drawCircle(r - w * 0.15f, b - h * 0.2f, w * 0.1f, fill)
      }
      OsIcon.VAULT -> {
        path.reset()
        path.moveTo(l, t + h * 0.18f)
        path.lineTo(l + w * 0.4f, t + h * 0.18f)
        path.lineTo(l + w * 0.52f, t + h * 0.32f)
        path.lineTo(r, t + h * 0.32f)
        path.lineTo(r, b - h * 0.12f)
        path.lineTo(l, b - h * 0.12f)
        path.close()
        canvas.drawPath(path, paint)
      }
      OsIcon.DEPLOY -> {
        rect.set(l, t + h * 0.1f, r, t + h * 0.44f)
        canvas.drawRoundRect(rect, w * 0.14f, w * 0.14f, paint)
        rect.set(l, t + h * 0.56f, r, t + h * 0.9f)
        canvas.drawRoundRect(rect, w * 0.14f, w * 0.14f, paint)
      }
      OsIcon.AI -> {
        path.reset()
        path.moveTo(cx, t)
        path.lineTo(cx + w * 0.14f, cy - h * 0.14f)
        path.lineTo(r, cy)
        path.lineTo(cx + w * 0.14f, cy + h * 0.14f)
        path.lineTo(cx, b)
        path.lineTo(cx - w * 0.14f, cy + h * 0.14f)
        path.lineTo(l, cy)
        path.lineTo(cx - w * 0.14f, cy - h * 0.14f)
        path.close()
        canvas.drawPath(path, paint)
      }
      OsIcon.CHART -> {
        canvas.drawCircle(cx, cy, w * 0.42f, paint)
        canvas.drawLine(cx, cy, cx, t + h * 0.1f, paint)
        canvas.drawLine(cx, cy, r - w * 0.14f, cy + h * 0.2f, paint)
      }
      OsIcon.HOME -> {
        path.reset()
        path.moveTo(l, cy)
        path.lineTo(cx, t + h * 0.08f)
        path.lineTo(r, cy)
        canvas.drawPath(path, paint)
        rect.set(l + w * 0.18f, cy, r - w * 0.18f, b - h * 0.08f)
        canvas.drawRect(rect, paint)
      }
      OsIcon.GRID -> {
        val gap = w * 0.14f
        val cw = (w - gap) / 2f
        val ch = (h - gap) / 2f
        for (row in 0..1) {
          for (col in 0..1) {
            val x = l + col * (cw + gap)
            val y = t + row * (ch + gap)
            rect.set(x, y, x + cw, y + ch)
            canvas.drawRoundRect(rect, cw * 0.25f, cw * 0.25f, paint)
          }
        }
      }
      OsIcon.BACK -> {
        val oldSw = paint.strokeWidth
        paint.strokeWidth = oldSw * 1.25f
        path.reset()
        path.moveTo(cx + w * 0.14f, t + h * 0.16f)
        path.lineTo(cx - w * 0.18f, cy)
        path.lineTo(cx + w * 0.14f, b - h * 0.16f)
        canvas.drawPath(path, paint)
        paint.strokeWidth = oldSw
      }
      OsIcon.REFRESH -> {
        val rad = minOf(w, h) * 0.40f
        rect.set(cx - rad, cy - rad, cx + rad, cy + rad)
        val aLen = rad * 0.38f
        val aWing = rad * 0.30f

        fun drawArrowArc(startDeg: Float, sweepDeg: Float) {
          canvas.drawArc(rect, startDeg, sweepDeg, false, paint)
          val endRad = Math.toRadians((startDeg + sweepDeg).toDouble())
          val rx = kotlin.math.cos(endRad).toFloat()
          val ry = kotlin.math.sin(endRad).toFloat()
          val tx = -ry
          val ty = rx
          val tipX = cx + rad * rx
          val tipY = cy + rad * ry
          path.reset()
          path.moveTo(tipX - tx * aLen + rx * aWing, tipY - ty * aLen + ry * aWing)
          path.lineTo(tipX, tipY)
          path.lineTo(tipX - tx * aLen - rx * aWing, tipY - ty * aLen - ry * aWing)
          canvas.drawPath(path, paint)
        }

        drawArrowArc(-105f, 130f)
        drawArrowArc(75f, 130f)
      }
      OsIcon.BELL -> {
        path.reset()
        path.moveTo(l + w * 0.15f, b - h * 0.25f)
        path.lineTo(r - w * 0.15f, b - h * 0.25f)
        canvas.drawPath(path, paint)
        rect.set(l + w * 0.22f, t + h * 0.12f, r - w * 0.22f, b - h * 0.25f)
        canvas.drawRoundRect(rect, w * 0.28f, w * 0.28f, paint)
      }
      OsIcon.MENU -> {
        canvas.drawLine(l + w * 0.08f, cy - h * 0.22f, r - w * 0.08f, cy - h * 0.22f, paint)
        canvas.drawLine(l + w * 0.08f, cy, r - w * 0.08f, cy, paint)
        canvas.drawLine(l + w * 0.08f, cy + h * 0.22f, r - w * 0.24f, cy + h * 0.22f, paint)
      }
      OsIcon.ARROW_RIGHT -> {
        canvas.drawLine(l, cy, r, cy, paint)
        path.reset()
        path.moveTo(cx + w * 0.12f, t + h * 0.22f)
        path.lineTo(r, cy)
        path.lineTo(cx + w * 0.12f, b - h * 0.22f)
        canvas.drawPath(path, paint)
      }
      OsIcon.LOCK -> {
        rect.set(l + w * 0.12f, cy - h * 0.04f, r - w * 0.12f, b - h * 0.06f)
        canvas.drawRoundRect(rect, w * 0.14f, w * 0.14f, paint)
        rect.set(l + w * 0.26f, t + h * 0.08f, r - w * 0.26f, cy + h * 0.18f)
        canvas.drawArc(rect, 180f, 180f, false, paint)
      }
      OsIcon.CHECK -> {
        path.reset()
        path.moveTo(l + w * 0.14f, cy + h * 0.02f)
        path.lineTo(cx - w * 0.06f, b - h * 0.22f)
        path.lineTo(r - w * 0.12f, t + h * 0.22f)
        canvas.drawPath(path, paint)
      }
      OsIcon.CLOSE -> {
        canvas.drawLine(l + w * 0.18f, t + h * 0.18f, r - w * 0.18f, b - h * 0.18f, paint)
        canvas.drawLine(r - w * 0.18f, t + h * 0.18f, l + w * 0.18f, b - h * 0.18f, paint)
      }
    }
  }
}
