package com.friday.os.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.View

/**
 * Jagged postage-stamp / torn-paper sticker background matching the reference zine collage.
 */
class TornStickerDrawable(
  private val fillHex: String,
  private val toothPx: Float = 10f
) : Drawable() {
  private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
    color = Color.parseColor(fillHex)
  }
  private val path = Path()

  override fun draw(canvas: Canvas) {
    val b = bounds
    val w = b.width().toFloat()
    val h = b.height().toFloat()
    if (w <= 0f || h <= 0f) return
    path.reset()
    val step = toothPx.coerceAtLeast(6f)
    path.moveTo(0f, step * 0.5f)
    var x = 0f
    var up = true
    while (x < w) {
      x = (x + step).coerceAtMost(w)
      path.lineTo(x, if (up) 0f else step * 0.45f)
      up = !up
    }
    var y = 0f
    while (y < h) {
      y = (y + step).coerceAtMost(h)
      path.lineTo(if (up) w else w - step * 0.45f, y)
      up = !up
    }
    x = w
    while (x > 0f) {
      x = (x - step).coerceAtLeast(0f)
      path.lineTo(x, if (up) h else h - step * 0.45f)
      up = !up
    }
    y = h
    while (y > 0f) {
      y = (y - step).coerceAtLeast(0f)
      path.lineTo(if (up) 0f else step * 0.45f, y)
      up = !up
    }
    path.close()
    canvas.drawPath(path, paint)
  }

  override fun setAlpha(alpha: Int) { paint.alpha = alpha }
  override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
  @Deprecated("Deprecated in Java")
  override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/**
 * Metallic card chip + subtle card sheen for the tilted Acid-Lime hero card.
 */
class CardChipView(ctx: Context) : View(ctx) {
  private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E4E4E7") }
  private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.parseColor("#71717A"); style = Paint.Style.STROKE; strokeWidth = 2f
  }
  private val rect = RectF()

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val w = width.toFloat(); val h = height.toFloat()
    rect.set(2f, 2f, w - 2f, h - 2f)
    canvas.drawRoundRect(rect, 8f, 8f, fill)
    canvas.drawRoundRect(rect, 8f, 8f, line)
    canvas.drawLine(w * 0.35f, 2f, w * 0.35f, h - 2f, line)
    canvas.drawLine(w * 0.65f, 2f, w * 0.65f, h - 2f, line)
    canvas.drawLine(2f, h * 0.5f, w - 2f, h * 0.5f, line)
  }
}

/**
 * Circular white smiley sticker doodle on the top-right of the Hero card.
 */
class SmileyStickerView(ctx: Context) : View(ctx) {
  private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
  private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.parseColor("#111111")
    style = Paint.Style.STROKE
    strokeWidth = FridayOsTheme.dp(ctx, 3).toFloat()
    strokeCap = Paint.Cap.ROUND
  }
  private val smileRect = RectF()

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val cx = width / 2f; val cy = height / 2f; val r = minOf(width, height) * 0.46f
    canvas.drawCircle(cx, cy, r, bg)
    // Two bold vertical eyes
    canvas.drawLine(cx - r * 0.22f, cy - r * 0.36f, cx - r * 0.18f, cy - r * 0.08f, ink)
    canvas.drawLine(cx + r * 0.18f, cy - r * 0.36f, cx + r * 0.22f, cy - r * 0.08f, ink)
    // Bold smile arc + two zine cheek ticks at both ends
    smileRect.set(cx - r * 0.48f, cy - r * 0.16f, cx + r * 0.48f, cy + r * 0.46f)
    canvas.drawArc(smileRect, 18f, 144f, false, ink)
    canvas.drawLine(cx - r * 0.54f, cy + r * 0.12f, cx - r * 0.36f, cy + r * 0.24f, ink)
    canvas.drawLine(cx + r * 0.54f, cy + r * 0.12f, cx + r * 0.36f, cy + r * 0.24f, ink)
  }
}

/**
 * High-contrast zine cutout mascot (cool shades + lime crown) for the bottom violet banner.
 */
class BannerMascotView(ctx: Context) : View(ctx) {
  private val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#27272A") }
  private val light = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E4E4E7") }
  private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
  private val lime = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(FridayOsTheme.LIME) }
  private val path = Path()
  private val rect = RectF()

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val w = width.toFloat(); val h = height.toFloat()
    if (w <= 0f || h <= 0f) return
    // Crown
    path.reset()
    path.moveTo(w * 0.34f, h * 0.30f)
    path.lineTo(w * 0.32f, h * 0.06f)
    path.lineTo(w * 0.48f, h * 0.18f)
    path.lineTo(w * 0.62f, h * 0.03f)
    path.lineTo(w * 0.72f, h * 0.18f)
    path.lineTo(w * 0.86f, h * 0.08f)
    path.lineTo(w * 0.80f, h * 0.32f)
    path.close()
    canvas.drawPath(path, lime)

    // Stylized cat head silhouette
    path.reset()
    path.moveTo(w * 0.22f, h)
    path.lineTo(w * 0.26f, h * 0.36f)
    path.lineTo(w * 0.36f, h * 0.22f)
    path.lineTo(w * 0.46f, h * 0.36f)
    path.lineTo(w * 0.68f, h * 0.36f)
    path.lineTo(w * 0.80f, h * 0.22f)
    path.lineTo(w * 0.88f, h * 0.40f)
    path.lineTo(w * 0.92f, h)
    path.close()
    canvas.drawPath(path, light)

    // Sunglasses with thick white frame
    rect.set(w * 0.26f, h * 0.46f, w * 0.56f, h * 0.68f)
    canvas.drawRoundRect(rect, 10f, 10f, white)
    rect.set(w * 0.30f, h * 0.50f, w * 0.52f, h * 0.64f)
    canvas.drawRoundRect(rect, 6f, 6f, dark)

    rect.set(w * 0.60f, h * 0.46f, w * 0.90f, h * 0.68f)
    canvas.drawRoundRect(rect, 10f, 10f, white)
    rect.set(w * 0.64f, h * 0.50f, w * 0.86f, h * 0.64f)
    canvas.drawRoundRect(rect, 6f, 6f, dark)
    canvas.drawRect(w * 0.54f, h * 0.53f, w * 0.62f, h * 0.58f, white)
  }
}

/**
 * Zine cutout artwork on the right side of the 4 Launcher pill cards.
 */
class PillZineArtView(ctx: Context, private val kind: Int) : View(ctx) {
  private val black = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#111111") }
  private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
  private val lime = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(FridayOsTheme.LIME) }
  private val violet = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(FridayOsTheme.VIOLET) }
  private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.parseColor("#111111"); style = Paint.Style.STROKE; strokeWidth = 3f; strokeCap = Paint.Cap.ROUND
  }
  private val rect = RectF()

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val w = width.toFloat(); val h = height.toFloat()
    when (kind) {
      0 -> {
        canvas.save(); canvas.rotate(-12f, w * 0.55f, h * 0.5f)
        rect.set(w * 0.16f, h * 0.14f, w * 0.88f, h * 0.72f)
        canvas.drawRoundRect(rect, 10f, 10f, black)
        canvas.drawLine(w * 0.28f, h * 0.34f, w * 0.44f, h * 0.44f, Paint(stroke).apply { color = Color.parseColor(FridayOsTheme.LIME) })
        canvas.drawLine(w * 0.44f, h * 0.44f, w * 0.28f, h * 0.54f, Paint(stroke).apply { color = Color.parseColor(FridayOsTheme.LIME) })
        canvas.restore()
      }
      1 -> {
        canvas.drawCircle(w * 0.55f, h * 0.48f, h * 0.28f, black)
        canvas.drawCircle(w * 0.42f, h * 0.56f, h * 0.26f, Paint(white).apply { style = Paint.Style.STROKE; strokeWidth = 4f })
        canvas.drawCircle(w * 0.72f, h * 0.36f, h * 0.20f, lime)
      }
      else -> {
        canvas.save(); canvas.rotate(-8f, w * 0.5f, h * 0.5f)
        rect.set(w * 0.12f, h * 0.18f, w * 0.68f, h * 0.64f)
        canvas.drawRoundRect(rect, 12f, 12f, white)
        canvas.restore()
        canvas.save(); canvas.rotate(10f, w * 0.65f, h * 0.58f)
        rect.set(w * 0.36f, h * 0.34f, w * 0.90f, h * 0.80f)
        canvas.drawRoundRect(rect, 12f, 12f, lime)
        canvas.restore()
      }
    }
  }
}
