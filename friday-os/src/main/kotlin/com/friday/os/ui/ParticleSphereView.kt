package com.friday.os.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Stitch Home Hub 3D Emerald Particle Sphere with flowing neural wave rings and tap-to-pulse energy.
 */
class ParticleSphereView(ctx: Context) : View(ctx) {
  private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeWidth = FridayOsTheme.dp(ctx, 1).toFloat()
  }
  private val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private var phase = 0f
  private var pulseBoost = 0f

  private data class SpherePt(val theta: Float, val phi: Float, val size: Float)
  private val points = List(140) { i ->
    val golden = (PI * (3.0 - kotlin.math.sqrt(5.0))).toFloat()
    val y = 1f - (i / 139f) * 2f
    val theta = kotlin.math.acos(y.coerceIn(-1f, 1f))
    val phi = (golden * i)
    SpherePt(theta, phi, 1.5f + (i % 3) * 0.85f)
  }

  private val loopAnim = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
    duration = 7000L
    repeatCount = ValueAnimator.INFINITE
    interpolator = LinearInterpolator()
    addUpdateListener {
      phase = it.animatedValue as Float
      if (pulseBoost > 0.005f) pulseBoost *= 0.94f else pulseBoost = 0f
      invalidate()
    }
  }

  fun pulse() {
    pulseBoost = 1f
    invalidate()
  }

  override fun onAttachedToWindow() {
    super.onAttachedToWindow()
    if (!loopAnim.isStarted) loopAnim.start()
  }

  override fun onDetachedFromWindow() {
    loopAnim.cancel()
    super.onDetachedFromWindow()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val cx = width / 2f
    val cy = height / 2f
    val baseR = minOf(width, height) * 0.34f
    if (baseR <= 0f) return

    auraPaint.shader = RadialGradient(
      cx, cy, baseR * (1.45f + pulseBoost * 0.2f),
      intArrayOf(
        Color.argb((75 + (pulseBoost * 50).toInt()).coerceAtMost(140), 16, 232, 88),
        Color.argb(26, 16, 185, 80),
        Color.TRANSPARENT
      ),
      floatArrayOf(0f, 0.55f, 1f),
      Shader.TileMode.CLAMP
    )
    canvas.drawCircle(cx, cy, baseR * 1.5f, auraPaint)

    // Flowing neural wave rings
    for (r in 0..2) {
      val wave = sin(phase * 2f + r * 1.4f) * 0.08f + pulseBoost * 0.12f
      ringPaint.color = Color.argb(38 + r * 14, 134, 255, 144)
      canvas.drawCircle(cx, cy, baseR * (0.98f + r * 0.16f + wave), ringPaint)
    }

    // 3D rotated Fibonacci sphere points
    val rSphere = baseR * (0.86f + pulseBoost * 0.08f)
    for (pt in points) {
      val phiRot = pt.phi + phase
      val sinT = sin(pt.theta)
      val x3 = sinT * cos(phiRot)
      val y3 = cos(pt.theta)
      val z3 = sinT * sin(phiRot)

      val depth = ((z3 + 1f) * 0.5f).coerceIn(0.15f, 1f)
      val px = cx + x3 * rSphere
      val py = cy + (y3 * 0.92f + z3 * 0.18f) * rSphere
      val alpha = (50 + depth * 205).toInt().coerceIn(40, 255)
      particlePaint.color = if (depth > 0.68f) {
        Color.argb(alpha, 134, 255, 144)
      } else {
        Color.argb(alpha, 16, 232, 88)
      }
      canvas.drawCircle(px, py, pt.size * (0.65f + depth * 0.65f), particlePaint)
    }
  }
}
