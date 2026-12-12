package com.friday.os.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * Single-theme Pitch-Black + Acid-Lime + Electric-Violet particle splash
 * coalescing smoothly into F.R.I.D.A.Y and holding 1.5s after completion.
 */
class ParticleSplashView(ctx: Context) : View(ctx) {
  private data class Particle(
    val letterIdx: Int,
    val startDx: Float,
    val startDy: Float,
    val radius: Float,
    val color: Int
  )

  private val letters = listOf("F", ".", "R", ".", "I", ".", "D", ".", "A", ".", "Y")
  private val particles: List<Particle>
  private var progress = 0f

  private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
  private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
  private val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor(FridayOsTheme.LIME) }
  private val pPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.WHITE
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
  }
  private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.parseColor(FridayOsTheme.LIME)
    textAlign = Paint.Align.CENTER
    letterSpacing = 0.25f
    typeface = Typeface.DEFAULT_BOLD
  }
  private val markPath = Path()

  init {
    val palette = intArrayOf(
      Color.parseColor(FridayOsTheme.LIME),
      Color.parseColor(FridayOsTheme.VIOLET),
      Color.WHITE
    )
    val rng = Random(42)
    val list = ArrayList<Particle>(132)
    for (li in letters.indices) {
      repeat(12) {
        val angle = rng.nextFloat() * (Math.PI * 2.0).toFloat()
        val dist = 85f + rng.nextFloat() * 175f
        list.add(
          Particle(
            letterIdx = li,
            startDx = cos(angle) * dist,
            startDy = sin(angle) * dist,
            radius = 2.0f + rng.nextFloat() * 3.0f,
            color = palette[rng.nextInt(palette.size)]
          )
        )
      }
    }
    particles = list
  }

  fun startAnimation(onFinished: () -> Unit) {
    val animDuration = 2400L
    val holdAfterDone = 1500L
    ValueAnimator.ofFloat(0f, 1f).apply {
      duration = animDuration
      interpolator = LinearInterpolator()
      addUpdateListener {
        progress = it.animatedValue as Float
        invalidate()
      }
      start()
    }
    postDelayed({ onFinished() }, animDuration + holdAfterDone)
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val w = width.toFloat()
    val h = height.toFloat()
    if (w <= 0f || h <= 0f) return
    val span = max(w, h)

    // Unified Hub/Tools theme: Pitch-Black (#111111) + Electric-Violet & Acid-Lime dithered ambient aura
    canvas.drawColor(Color.parseColor(FridayOsTheme.BLACK))
    val topGlow = RadialGradient(
      w * 0.88f, h * 0.12f, span * 0.82f,
      intArrayOf(
        Color.argb(72, 179, 102, 255),
        Color.argb(42, 130, 70, 210),
        Color.argb(18, 60, 32, 110),
        Color.argb(5, 25, 20, 42),
        Color.TRANSPARENT
      ),
      floatArrayOf(0f, 0.28f, 0.55f, 0.8f, 1f),
      Shader.TileMode.CLAMP
    )
    bgPaint.shader = topGlow
    canvas.drawRect(0f, 0f, w, h, bgPaint)

    val botGlow = RadialGradient(
      w * 0.14f, h * 0.90f, span * 0.65f,
      intArrayOf(
        Color.argb(46, 212, 255, 51),
        Color.argb(18, 120, 150, 30),
        Color.argb(4, 30, 36, 20),
        Color.TRANSPARENT
      ),
      floatArrayOf(0f, 0.42f, 0.76f, 1f),
      Shader.TileMode.CLAMP
    )
    glowPaint.shader = botGlow
    canvas.drawRect(0f, 0f, w, h, glowPaint)

    val cx = w / 2f
    val cy = h * 0.50f
    val dp = resources.displayMetrics.density

    // Geometric Acid-Lime mark above wordmark
    val mNorm = (progress / 0.38f).coerceIn(0f, 1f)
    val mEase = mNorm * mNorm * (3f - 2f * mNorm)
    markPaint.alpha = (mEase * 255).toInt()
    val markScale = 0.86f + 0.14f * mEase
    canvas.save()
    canvas.translate(cx, cy - 64f * dp)
    canvas.scale(markScale, markScale)
    markPath.reset()
    val pw = 18f * dp
    val ph = 32f * dp
    markPath.moveTo(-16f * dp, -ph * 0.5f)
    markPath.lineTo(-16f * dp + pw * 0.45f, -ph * 0.5f)
    markPath.quadTo(-16f * dp + pw, -ph * 0.5f, -16f * dp + pw, 0f)
    markPath.lineTo(-16f * dp + pw, ph * 0.5f)
    markPath.quadTo(-16f * dp, ph * 0.5f, -16f * dp, 0f)
    markPath.close()
    canvas.drawPath(markPath, markPaint)
    val sx = 12f * dp
    val sy = -8f * dp
    for (k in 0 until 6) {
      val a = Math.toRadians(k * 60.0)
      canvas.drawCircle(sx + (5.2f * dp * cos(a)).toFloat(), sy + (5.2f * dp * sin(a)).toFloat(), 4.8f * dp, markPaint)
    }
    canvas.drawCircle(sx, sy, 5f * dp, markPaint)
    canvas.restore()

    // Smooth one-by-one particle coalescence into F . R . I . D . A . Y
    val step = 20f * dp
    val startX = cx - step * 5f
    textPaint.textSize = 32f * dp

    for (i in letters.indices) {
      val lx = startX + i * step
      val tStart = i * 0.058f
      val local = ((progress - tStart) / 0.34f).coerceIn(0f, 1f)
      val eased = 1f - (1f - local) * (1f - local) * (1f - local)

      if (local > 0f && local < 0.99f) {
        val bell = sin(local * Math.PI).toFloat()
        val pAlpha = (bell * 230).toInt().coerceIn(0, 255)
        for (p in particles) {
          if (p.letterIdx != i) continue
          val px = lx + p.startDx * dp * 0.34f * (1f - eased)
          val py = cy + p.startDy * dp * 0.34f * (1f - eased)
          pPaint.color = p.color
          pPaint.alpha = pAlpha
          canvas.drawCircle(px, py, p.radius * dp * 0.62f, pPaint)
        }
      }

      val lNorm = ((local - 0.32f) / 0.58f).coerceIn(0f, 1f)
      val lEase = lNorm * lNorm * (3f - 2f * lNorm)
      val textAlpha = (lEase * 255).toInt()
      if (textAlpha > 0) {
        textPaint.alpha = textAlpha
        val scale = 0.88f + 0.12f * lEase
        canvas.save()
        canvas.translate(lx, cy)
        canvas.scale(scale, scale)
        canvas.drawText(letters[i], 0f, 12f * dp, textPaint)
        canvas.restore()
      }
    }

    val sNorm = ((progress - 0.72f) / 0.25f).coerceIn(0f, 1f)
    val sEase = sNorm * sNorm * (3f - 2f * sNorm)
    val subAlpha = (sEase * 220).toInt()
    if (subAlpha > 0) {
      subPaint.textSize = 11f * dp
      subPaint.alpha = subAlpha
      canvas.drawText("PRO", cx, cy + 44f * dp, subPaint)
    }
  }
}
