package com.pocketnode.server.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Animated multi-ring glowing emerald orbital vortex inspired by the F.R.I.D.A.Y AI centerpiece.
 */
class EmeraldOrbView(context: Context) : View(context) {
  private var phase = 0f
  private var thinking = false
  private val rect = RectF()

  private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
  }

  private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
  }

  private val blurPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    maskFilter = BlurMaskFilter(18f, BlurMaskFilter.Blur.NORMAL)
  }

  private val animator = ValueAnimator.ofFloat(0f, 360f).apply {
    duration = 9000L
    repeatCount = ValueAnimator.INFINITE
    interpolator = LinearInterpolator()
    addUpdateListener {
      phase = it.animatedValue as Float
      invalidate()
    }
  }

  init {
    setLayerType(LAYER_TYPE_SOFTWARE, null)
  }

  fun setThinking(active: Boolean) {
    if (thinking == active) return
    thinking = active
    animator.duration = if (active) 2400L else 9000L
  }

  override fun onAttachedToWindow() {
    super.onAttachedToWindow()
    if (!animator.isStarted) animator.start()
  }

  override fun onDetachedFromWindow() {
    animator.cancel()
    super.onDetachedFromWindow()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val w = width.toFloat()
    val h = height.toFloat()
    if (w <= 0f || h <= 0f) return
    val cx = w / 2f
    val cy = h / 2f
    val baseR = min(w, h) * 0.34f

    // Soft ambient emerald halo behind the rings
    glowPaint.shader = RadialGradient(
      cx, cy, baseR * 1.45f,
      intArrayOf(
        Color.argb(if (thinking) 130 else 85, 22, 224, 122),
        Color.argb(38, 16, 185, 129),
        Color.TRANSPARENT
      ),
      floatArrayOf(0.15f, 0.58f, 1f),
      Shader.TileMode.CLAMP
    )
    canvas.drawCircle(cx, cy, baseR * 1.45f, glowPaint)

    // Draw 5 overlapping elliptical luminous rings
    val ringConfigs = arrayOf(
      floatArrayOf(0f, 1.00f, 0.84f, 6.5f, 220f),
      floatArrayOf(38f, 0.96f, 0.80f, 4.5f, 185f),
      floatArrayOf(76f, 1.04f, 0.86f, 3.5f, 165f),
      floatArrayOf(118f, 0.92f, 0.88f, 5.0f, 200f),
      floatArrayOf(154f, 1.02f, 0.78f, 3.0f, 150f)
    )

    val pulse = 1f + 0.03f * sin(Math.toRadians(phase.toDouble() * 2.0)).toFloat()
    for (i in ringConfigs.indices) {
      val cfg = ringConfigs[i]
      val dir = if (i % 2 == 0) 1f else -0.75f
      val angle = cfg[0] + phase * dir
      val rx = baseR * cfg[1] * pulse
      val ry = baseR * cfg[2] * pulse
      val offsetX = cos(Math.toRadians((angle * 1.3).toDouble())).toFloat() * (baseR * 0.055f)
      val offsetY = sin(Math.toRadians((angle * 1.1).toDouble())).toFloat() * (baseR * 0.055f)

      canvas.save()
      canvas.rotate(angle, cx, cy)
      rect.set(cx - rx + offsetX, cy - ry + offsetY, cx + rx + offsetX, cy + ry + offsetY)

      val sweep = SweepGradient(
        cx, cy,
        intArrayOf(
          Color.argb(35, 16, 185, 129),
          Color.argb(cfg[4].toInt(), 52, 211, 153),
          Color.argb(245, 167, 243, 208),
          Color.argb(cfg[4].toInt(), 16, 185, 129),
          Color.argb(35, 16, 185, 129)
        ),
        floatArrayOf(0f, 0.25f, 0.5f, 0.78f, 1f)
      )

      blurPaint.shader = sweep
      blurPaint.strokeWidth = cfg[3] * 2.2f
      canvas.drawOval(rect, blurPaint)

      ringPaint.shader = sweep
      ringPaint.strokeWidth = cfg[3]
      canvas.drawOval(rect, ringPaint)
      canvas.restore()
    }
  }
}

/**
 * Obsidian-black canvas with soft top/bottom emerald ambient aura matching the reference UI.
 */
class EmeraldAuraBackground(context: Context) : View(context) {
  private val topPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val botPaint = Paint(Paint.ANTI_ALIAS_FLAG)

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val w = width.toFloat()
    val h = height.toFloat()
    canvas.drawColor(Color.parseColor("#040705"))
    if (w <= 0f || h <= 0f) return

    topPaint.shader = RadialGradient(
      w * 0.5f, -h * 0.04f, w * 0.95f,
      intArrayOf(Color.argb(95, 20, 110, 62), Color.argb(32, 16, 185, 129), Color.TRANSPARENT),
      floatArrayOf(0f, 0.45f, 1f),
      Shader.TileMode.CLAMP
    )
    canvas.drawRect(0f, 0f, w, h * 0.55f, topPaint)

    botPaint.shader = RadialGradient(
      w * 0.5f, h * 1.04f, w * 0.85f,
      intArrayOf(Color.argb(65, 16, 120, 70), Color.TRANSPARENT),
      floatArrayOf(0f, 1f),
      Shader.TileMode.CLAMP
    )
    canvas.drawRect(0f, h * 0.55f, w, h, botPaint)
  }
}

fun emeraldPillDrawable(ctx: Context, radiusDp: Int = 28): GradientDrawable =
  GradientDrawable(
    GradientDrawable.Orientation.LEFT_RIGHT,
    intArrayOf(Color.parseColor("#25E27C"), Color.parseColor("#10B981"))
  ).apply {
    cornerRadius = UiTheme.dp(ctx, radiusDp).toFloat()
  }
