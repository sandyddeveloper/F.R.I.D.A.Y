package com.friday.os.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import android.view.animation.PathInterpolator

/**
 * Stitch #6 Particle Splash:
 * #050806 obsidian canvas, sweeping top-left & bottom-right emerald glass arcs,
 * stylized emerald F ribbon emblem + 4-point sparkle, F.R.I.D.A.Y. wordmark, and progress bar.
 */
class ParticleSplashView(ctx: Context) : View(ctx) {
  private val dp = { v: Int -> FridayOsTheme.dp(ctx, v).toFloat() }
  private var progress = 0.08f
  private var contentAlpha = 0f

  private val bgPaint = Paint().apply { color = Color.parseColor(FridayOsTheme.OBSIDIAN) }
  private val arcFill = Paint(Paint.ANTI_ALIAS_FLAG)
  private val arcStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
  private val ribbonPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(FridayOsTheme.EMERALD_ACCENT) }
  private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.parseColor(FridayOsTheme.TEXT_PRIMARY)
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    letterSpacing = 0.14f
  }
  private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.parseColor(FridayOsTheme.TEXT_SECONDARY)
    textAlign = Paint.Align.CENTER
  }
  private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(45, 134, 255, 144) }
  private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(FridayOsTheme.EMERALD) }
  private val path = Path()
  private val rect = RectF()

  fun startAnimation(onFinished: () -> Unit) {
    ValueAnimator.ofFloat(0f, 1f).apply {
      duration = 450L
      interpolator = PathInterpolator(0.2f, 0f, 0f, 1f)
      addUpdateListener { contentAlpha = it.animatedValue as Float; invalidate() }
    }.start()

    ValueAnimator.ofFloat(0.12f, 1f).apply {
      duration = 2100L
      interpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)
      addUpdateListener { progress = it.animatedValue as Float; invalidate() }
      addListener(object : android.animation.AnimatorListenerAdapter() {
        override fun onAnimationEnd(animation: android.animation.Animator) {
          postDelayed(onFinished, 250L)
        }
      })
    }.start()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val w = width.toFloat()
    val h = height.toFloat()
    if (w <= 0f || h <= 0f) return
    canvas.drawRect(0f, 0f, w, h, bgPaint)

    // Top-left sweeping emerald arcs
    drawGlowCircle(canvas, -w * 0.08f, h * 0.02f, w * 0.70f, Color.argb(36, 134, 255, 144), 1f)
    drawGlowCircle(canvas, -w * 0.14f, -h * 0.01f, w * 0.56f, Color.argb(115, 16, 232, 88), 1.3f)

    // Bottom-right sweeping emerald arcs
    drawGlowCircle(canvas, w * 1.11f, h * 1.02f, w * 0.73f, Color.argb(122, 16, 232, 88), 1.3f)
    drawGlowCircle(canvas, w * 1.18f, h * 1.05f, w * 0.55f, Color.argb(36, 134, 255, 144), 1f)

    val a = (contentAlpha * 255).toInt().coerceIn(0, 255)
    val cx = w / 2f
    val cy = h * 0.44f

    // Stylized emerald F ribbon emblem + 4-point sparkle
    val s = dp(48)
    ribbonPaint.alpha = a
    ribbonPaint.shader = LinearGradient(
      cx - s, cy - s * 0.6f, cx + s * 0.6f, cy + s * 0.5f,
      intArrayOf(Color.parseColor("#10E858"), Color.parseColor("#2AF598"), Color.parseColor("#0C8C47")),
      null, Shader.TileMode.CLAMP
    )
    path.reset()
    path.moveTo(cx - s * 0.65f, cy - s * 0.10f)
    path.quadTo(cx - s * 0.55f, cy - s * 0.55f, cx - s * 0.10f, cy - s * 0.55f)
    path.lineTo(cx + s * 0.50f, cy - s * 0.55f)
    path.quadTo(cx + s * 0.45f, cy - s * 0.30f, cx + s * 0.10f, cy - s * 0.30f)
    path.lineTo(cx - s * 0.25f, cy - s * 0.30f)
    path.quadTo(cx - s * 0.50f, cy - s * 0.30f, cx - s * 0.65f, cy - s * 0.10f)
    path.close()
    canvas.drawPath(path, ribbonPaint)

    path.reset()
    path.moveTo(cx - s * 0.65f, cy + s * 0.28f)
    path.quadTo(cx - s * 0.52f, cy - s * 0.08f, cx - s * 0.12f, cy - s * 0.08f)
    path.lineTo(cx + s * 0.26f, cy - s * 0.08f)
    path.quadTo(cx + s * 0.22f, cy + s * 0.14f, cx - s * 0.08f, cy + s * 0.14f)
    path.lineTo(cx - s * 0.34f, cy + s * 0.14f)
    path.quadTo(cx - s * 0.52f, cy + s * 0.14f, cx - s * 0.65f, cy + s * 0.28f)
    path.close()
    canvas.drawPath(path, ribbonPaint)

    // 4-point sparkle
    sparklePaint.alpha = a
    val sx = cx + s * 0.52f
    val sy = cy - s * 0.24f
    val sr = dp(10)
    path.reset()
    path.moveTo(sx, sy - sr)
    path.lineTo(sx + sr * 0.28f, sy - sr * 0.28f)
    path.lineTo(sx + sr, sy)
    path.lineTo(sx + sr * 0.28f, sy + sr * 0.28f)
    path.lineTo(sx, sy + sr)
    path.lineTo(sx - sr * 0.28f, sy + sr * 0.28f)
    path.lineTo(sx - sr, sy)
    path.lineTo(sx - sr * 0.28f, sy - sr * 0.28f)
    path.close()
    canvas.drawPath(path, sparklePaint)

    titlePaint.alpha = a
    titlePaint.textSize = dp(30)
    canvas.drawText("F.R.I.D.A.Y.", cx, cy + dp(68), titlePaint)

    subPaint.alpha = a
    subPaint.textSize = dp(14)
    canvas.drawText("Your Personal AI Companion", cx, cy + dp(96), subPaint)

    // Bottom progress bar
    val barW = w * 0.52f
    val barH = dp(4)
    val bx = cx - barW / 2f
    val by = h - dp(64)
    rect.set(bx, by, bx + barW, by + barH)
    canvas.drawRoundRect(rect, barH / 2f, barH / 2f, trackPaint)
    rect.set(bx, by, bx + barW * progress, by + barH)
    canvas.drawRoundRect(rect, barH / 2f, barH / 2f, fillPaint)
  }

  private fun drawGlowCircle(canvas: Canvas, cx: Float, cy: Float, r: Float, strokeCol: Int, swDp: Float) {
    arcFill.shader = RadialGradient(
      cx, cy, r,
      intArrayOf(Color.argb(122, 20, 184, 102), Color.argb(56, 11, 94, 52), Color.argb(10, 5, 8, 6)),
      floatArrayOf(0f, 0.65f, 1f),
      Shader.TileMode.CLAMP
    )
    canvas.drawCircle(cx, cy, r, arcFill)
    arcStroke.color = strokeCol
    arcStroke.strokeWidth = dp(1) * swDp
    canvas.drawCircle(cx, cy, r, arcStroke)
  }
}
