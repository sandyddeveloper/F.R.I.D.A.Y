package com.friday.os.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.sin

/**
 * Procedural Canvas renderers for the Chibi Superhero companions
 * (Spider-Man with upside-down web hang & web-shooting, Iron Man, Batman, Hulk, Thor).
 */
object HeroPetRenderer {
  fun drawOtherHero(
    canvas: Canvas,
    style: String,
    cx: Float,
    cy: Float,
    r: Float,
    dp: Float,
    phase: Float,
    facingRight: Boolean,
    walking: Boolean,
    eyesClosed: Boolean,
    fillP: Paint,
    strokeP: Paint,
    path: Path,
    rect: RectF
  ) {
    canvas.save()
    if (!facingRight) canvas.scale(-1f, 1f, cx, cy)
    val capeWave = sin(phase * 1.5f) * 5f * dp
    val stepA = if (walking) sin(phase * 1.8f) * 3.5f * dp else 0f

    if (style == "batman" || style == "thor") {
      fillP.color = Color.parseColor(if (style == "thor") "#DC2626" else "#18181B")
      path.reset()
      path.moveTo(cx - r * 0.4f, cy + r * 0.1f)
      path.lineTo(cx - r * 1.25f, cy + r * 0.95f + capeWave)
      path.lineTo(cx - r * 0.25f, cy + r * 0.85f)
      path.close()
      canvas.drawPath(path, fillP); canvas.drawPath(path, strokeP)
    }

    fillP.color = Color.parseColor(when (style) {
      "batman" -> "#27272A"; "hulk" -> "#22C55E"; "thor" -> "#334155"; else -> "#DC2626"
    })
    rect.set(cx - r * 0.58f, cy + r * 0.38f, cx + r * 0.58f, cy + r * 0.92f)
    canvas.drawRoundRect(rect, 7f * dp, 7f * dp, fillP); canvas.drawRoundRect(rect, 7f * dp, 7f * dp, strokeP)

    when (style) {
      "ironman" -> { fillP.color = Color.parseColor("#67E8F9"); canvas.drawCircle(cx, cy + r * 0.62f, 4.2f * dp, fillP) }
      "batman" -> { fillP.color = Color.parseColor("#FACC15"); rect.set(cx - r * 0.55f, cy + r * 0.68f, cx + r * 0.55f, cy + r * 0.84f); canvas.drawRect(rect, fillP) }
      "hulk" -> { fillP.color = Color.parseColor("#9333EA"); rect.set(cx - r * 0.56f, cy + r * 0.68f, cx + r * 0.56f, cy + r * 0.9f); canvas.drawRect(rect, fillP) }
      "thor" -> {
        fillP.color = Color.parseColor("#CBD5E1")
        rect.set(cx + r * 0.6f, cy + r * 0.12f, cx + r * 1.05f, cy + r * 0.45f)
        canvas.drawRoundRect(rect, 3f * dp, 3f * dp, fillP); canvas.drawRoundRect(rect, 3f * dp, 3f * dp, strokeP)
        canvas.drawLine(cx + r * 0.82f, cy + r * 0.45f, cx + r * 0.82f, cy + r * 0.72f, strokeP)
      }
    }

    fillP.color = Color.parseColor(when (style) {
      "ironman" -> "#FACC15"; "hulk" -> "#16A34A"; else -> "#111111"
    })
    canvas.drawCircle(cx - r * 0.32f, cy + r * 0.98f + stepA, 4f * dp, fillP)
    canvas.drawCircle(cx + r * 0.32f, cy + r * 0.98f - stepA, 4f * dp, fillP)

    fillP.color = Color.parseColor(when (style) {
      "ironman" -> "#DC2626"; "batman" -> "#18181B"; "hulk" -> "#22C55E"; else -> "#FDE68A"
    })
    rect.set(cx - r * 0.82f, cy - r * 0.82f, cx + r * 0.82f, cy + r * 0.48f)
    canvas.drawRoundRect(rect, r * 0.62f, r * 0.62f, fillP); canvas.drawRoundRect(rect, r * 0.62f, r * 0.62f, strokeP)

    when (style) {
      "ironman" -> {
        fillP.color = Color.parseColor("#FACC15")
        rect.set(cx - r * 0.56f, cy - r * 0.56f, cx + r * 0.56f, cy + r * 0.32f)
        canvas.drawRoundRect(rect, r * 0.35f, r * 0.35f, fillP); canvas.drawRoundRect(rect, r * 0.35f, r * 0.35f, strokeP)
      }
      "batman" -> {
        fillP.color = Color.parseColor("#18181B")
        path.reset(); path.moveTo(cx - r * 0.65f, cy - r * 0.55f); path.lineTo(cx - r * 0.72f, cy - r * 1.18f); path.lineTo(cx - r * 0.3f, cy - r * 0.78f); path.close()
        canvas.drawPath(path, fillP); canvas.drawPath(path, strokeP)
        path.reset(); path.moveTo(cx + r * 0.65f, cy - r * 0.55f); path.lineTo(cx + r * 0.72f, cy - r * 1.18f); path.lineTo(cx + r * 0.3f, cy - r * 0.78f); path.close()
        canvas.drawPath(path, fillP); canvas.drawPath(path, strokeP)
        fillP.color = Color.parseColor("#FDE68A")
        rect.set(cx - r * 0.48f, cy + r * 0.08f, cx + r * 0.48f, cy + r * 0.42f); canvas.drawRoundRect(rect, 6f * dp, 6f * dp, fillP)
      }
      "hulk" -> {
        fillP.color = Color.parseColor("#18181B")
        rect.set(cx - r * 0.78f, cy - r * 0.88f, cx + r * 0.78f, cy - r * 0.46f); canvas.drawRoundRect(rect, 6f * dp, 6f * dp, fillP)
      }
      "thor" -> {
        fillP.color = Color.parseColor("#CBD5E1")
        rect.set(cx - r * 0.84f, cy - r * 0.86f, cx + r * 0.84f, cy - r * 0.38f); canvas.drawRoundRect(rect, 8f * dp, 8f * dp, fillP); canvas.drawRoundRect(rect, 8f * dp, 8f * dp, strokeP)
        fillP.color = Color.WHITE
        path.reset(); path.moveTo(cx - r * 0.82f, cy - r * 0.55f); path.lineTo(cx - r * 1.18f, cy - r * 0.95f); path.lineTo(cx - r * 0.76f, cy - r * 0.82f); path.close(); canvas.drawPath(path, fillP)
        path.reset(); path.moveTo(cx + r * 0.82f, cy - r * 0.55f); path.lineTo(cx + r * 1.18f, cy - r * 0.95f); path.lineTo(cx + r * 0.76f, cy - r * 0.82f); path.close(); canvas.drawPath(path, fillP)
      }
    }

    if (eyesClosed) {
      canvas.drawLine(cx - r * 0.46f, cy - r * 0.14f, cx - r * 0.16f, cy - r * 0.14f, strokeP)
      canvas.drawLine(cx + r * 0.16f, cy - r * 0.14f, cx + r * 0.46f, cy - r * 0.14f, strokeP)
    } else {
      fillP.color = Color.parseColor(when (style) {
        "ironman" -> "#67E8F9"; "batman" -> "#FFFFFF"; else -> "#111111"
      })
      rect.set(cx - r * 0.5f, cy - r * 0.28f, cx - r * 0.14f, cy - r * 0.04f); canvas.drawRoundRect(rect, 4f * dp, 4f * dp, fillP)
      rect.set(cx + r * 0.14f, cy - r * 0.28f, cx + r * 0.5f, cy - r * 0.04f); canvas.drawRoundRect(rect, 4f * dp, 4f * dp, fillP)
    }
    canvas.restore()
  }

  fun drawSpidey(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    r: Float,
    dp: Float,
    phase: Float,
    facingRight: Boolean,
    walking: Boolean,
    hanging: Boolean,
    eyesClosed: Boolean,
    webTicks: Int,
    webTargetX: Float,
    webTargetY: Float,
    fillP: Paint,
    strokeP: Paint,
    path: Path,
    rect: RectF
  ) {
    val stride = if (walking) sin(phase * 1.9f) * r * 0.34f else 0f
    val armSwing = if (walking) sin(phase * 1.9f) * r * 0.28f else 0f

    if (hanging) {
      val swayX = sin(phase * 0.7f) * 4f * dp
      strokeP.color = Color.WHITE; strokeP.strokeWidth = 2.2f * dp
      canvas.drawLine(cx, 0f, cx + swayX, cy - r * 0.9f, strokeP)
      strokeP.color = Color.parseColor(FridayOsTheme.BLACK); strokeP.strokeWidth = 2f * dp
    }

    if (webTicks > 0) {
      val t = (1f - (webTicks / 26f)).coerceIn(0f, 1f)
      val handX = cx + (if (facingRight) r * 0.65f else -r * 0.65f)
      val handY = cy + r * 0.55f
      val wx = handX + (webTargetX - handX) * minOf(1f, t * 2.2f)
      val wy = handY + (webTargetY - handY) * minOf(1f, t * 2.2f)
      strokeP.color = Color.WHITE; strokeP.strokeWidth = 2.4f * dp
      canvas.drawLine(handX, handY, wx, wy, strokeP)
      if (t > 0.45f) {
        for (k in 0 until 6) {
          val a = Math.toRadians(k * 60.0)
          canvas.drawLine(wx, wy, wx + (9f * dp * cos(a)).toFloat(), wy + (9f * dp * sin(a)).toFloat(), strokeP)
        }
      }
      strokeP.color = Color.parseColor(FridayOsTheme.BLACK); strokeP.strokeWidth = 2f * dp
    }

    canvas.save()
    if (hanging) {
      canvas.rotate(180f + sin(phase * 0.7f) * 6.5f, cx, cy)
    } else {
      if (!facingRight) canvas.scale(-1f, 1f, cx, cy)
      if (walking) canvas.rotate(sin(phase * 1.9f) * 4f, cx, cy)
    }

    val red = Color.parseColor("#E11D48")
    val darkRed = Color.parseColor("#9F1239")
    val blue = Color.parseColor("#1D4ED8")
    val cuff = Color.parseColor("#3F3F46")

    val legY1 = cy + r * 0.62f; val legY2 = cy + r * 1.04f
    fillP.color = blue
    rect.set(cx - r * 0.48f - stride, legY1, cx - r * 0.12f - stride, legY2); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, fillP); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, strokeP)
    rect.set(cx + r * 0.12f + stride, legY1, cx + r * 0.48f + stride, legY2); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, fillP); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, strokeP)
    fillP.color = red
    rect.set(cx - r * 0.52f - stride, legY2 - r * 0.22f, cx - r * 0.08f - stride, legY2 + r * 0.08f); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, fillP); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, strokeP)
    rect.set(cx + r * 0.08f + stride, legY2 - r * 0.22f, cx + r * 0.56f + stride, legY2 + r * 0.08f); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, fillP); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, strokeP)

    fillP.color = blue; rect.set(cx - r * 0.56f, cy + r * 0.34f, cx + r * 0.56f, cy + r * 0.84f); canvas.drawRoundRect(rect, 8f * dp, 8f * dp, fillP); canvas.drawRoundRect(rect, 8f * dp, 8f * dp, strokeP)
    fillP.color = red; rect.set(cx - r * 0.36f, cy + r * 0.34f, cx + r * 0.36f, cy + r * 0.82f); canvas.drawRoundRect(rect, 6f * dp, 6f * dp, fillP)
    rect.set(cx - r * 0.54f, cy + r * 0.68f, cx + r * 0.54f, cy + r * 0.78f); canvas.drawRect(rect, fillP)
    fillP.color = Color.parseColor(FridayOsTheme.BLACK); canvas.drawCircle(cx, cy + r * 0.52f, 3.2f * dp, fillP)
    strokeP.strokeWidth = 1.2f * dp
    for (s in listOf(-1f, 1f)) {
      canvas.drawLine(cx, cy + r * 0.52f, cx + s * 6.5f * dp, cy + r * 0.45f, strokeP)
      canvas.drawLine(cx, cy + r * 0.52f, cx + s * 6.5f * dp, cy + r * 0.60f, strokeP)
    }
    strokeP.strokeWidth = 2f * dp

    val shootExt = if (webTicks > 0) r * 0.26f else 0f
    fillP.color = red
    rect.set(cx - r * 0.78f, cy + r * 0.38f + armSwing, cx - r * 0.48f, cy + r * 0.78f + armSwing); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, fillP); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, strokeP)
    rect.set(cx + r * 0.42f + shootExt, cy + r * 0.38f - armSwing, cx + r * 0.76f + shootExt, cy + r * 0.78f - armSwing); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, fillP); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, strokeP)
    fillP.color = cuff
    rect.set(cx + r * 0.42f + shootExt, cy + r * 0.62f - armSwing, cx + r * 0.76f + shootExt, cy + r * 0.72f - armSwing); canvas.drawRect(rect, fillP)

    fillP.color = red
    rect.set(cx - r * 0.88f, cy - r * 0.90f, cx + r * 0.88f, cy + r * 0.44f); canvas.drawRoundRect(rect, r * 0.72f, r * 0.64f, fillP); canvas.drawRoundRect(rect, r * 0.72f, r * 0.64f, strokeP)
    fillP.color = darkRed
    rect.set(cx - r * 0.72f, cy + r * 0.28f, cx + r * 0.72f, cy + r * 0.42f); canvas.drawRoundRect(rect, 6f * dp, 6f * dp, fillP)

    strokeP.strokeWidth = 1f * dp
    val noseY = cy - r * 0.14f
    for (deg in listOf(-90, -50, -15, 25, 155, 195, 230)) {
      val rad = Math.toRadians(deg.toDouble())
      canvas.drawLine(cx, noseY, cx + (r * 0.82f * cos(rad)).toFloat(), noseY + (r * 0.72f * sin(rad)).toFloat(), strokeP)
    }
    for (ring in listOf(0.32f, 0.56f)) {
      rect.set(cx - r * ring, noseY - r * ring * 0.9f, cx + r * ring, noseY + r * ring * 0.9f)
      canvas.drawArc(rect, 195f, 150f, false, strokeP)
    }
    strokeP.strokeWidth = 2f * dp

    if (eyesClosed) {
      canvas.drawLine(cx - r * 0.54f, cy - r * 0.14f, cx - r * 0.14f, cy - r * 0.14f, strokeP)
      canvas.drawLine(cx + r * 0.14f, cy - r * 0.14f, cx + r * 0.54f, cy - r * 0.14f, strokeP)
    } else {
      fillP.color = Color.parseColor(FridayOsTheme.BLACK)
      path.reset(); path.moveTo(cx - r * 0.68f, cy - r * 0.45f); path.lineTo(cx - r * 0.12f, cy - r * 0.14f); path.lineTo(cx - r * 0.48f, cy + r * 0.10f); path.close(); canvas.drawPath(path, fillP)
      path.reset(); path.moveTo(cx + r * 0.68f, cy - r * 0.45f); path.lineTo(cx + r * 0.12f, cy - r * 0.14f); path.lineTo(cx + r * 0.48f, cy + r * 0.10f); path.close(); canvas.drawPath(path, fillP)
      fillP.color = Color.WHITE
      path.reset(); path.moveTo(cx - r * 0.56f, cy - r * 0.35f); path.lineTo(cx - r * 0.21f, cy - r * 0.14f); path.lineTo(cx - r * 0.46f, cy + r * 0.02f); path.close(); canvas.drawPath(path, fillP)
      path.reset(); path.moveTo(cx + r * 0.56f, cy - r * 0.35f); path.lineTo(cx + r * 0.21f, cy - r * 0.14f); path.lineTo(cx + r * 0.46f, cy + r * 0.02f); path.close(); canvas.drawPath(path, fillP)
    }
    canvas.restore()
  }
}
