package com.friday.os.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue

/**
 * Stitch F.R.I.D.A.Y. OS Design System:
 * Dark emerald-noir frosted glassmorphism over #050806 obsidian canvas with top-right emerald aura,
 * Neon Emerald (#10E858 / #86FF90), Warm Sand (#FFBA93 / #FFDFCF), and #DBE5DB typography.
 */
object FridayOsTheme {
  const val OBSIDIAN = "#050806"
  const val SURFACE = "#0C1510"
  const val SURFACE_CONTAINER = "#19221B"
  const val EMERALD = "#10E858"
  const val EMERALD_ACCENT = "#86FF90"
  const val ON_EMERALD = "#00390F"
  const val SAND = "#FFDFCF"
  const val SAND_CONTAINER = "#FFBA93"
  const val ON_SAND = "#4F2509"
  const val TEXT_PRIMARY = "#DBE5DB"
  const val TEXT_SECONDARY = "#BACBB6"
  const val MUTED = "#859581"

  // Compatibility aliases mapped to Stitch Emerald-Noir tokens
  const val BLACK = OBSIDIAN
  const val OFF_WHITE = OBSIDIAN
  const val WHITE = TEXT_PRIMARY
  const val LIME = EMERALD
  const val VIOLET = SAND_CONTAINER
  const val PINK = "#FFB4AB"
  const val ORANGE = SAND_CONTAINER
  const val BLUE = EMERALD_ACCENT
  const val MUTED_DARK = MUTED
  const val MUTED_LIGHT = TEXT_SECONDARY

  fun dp(ctx: Context, v: Int): Int =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics).toInt()

  fun pill(ctx: Context, fillHex: String, radiusDp: Int = 28, strokeHex: String? = null): GradientDrawable =
    GradientDrawable().apply {
      setColor(Color.parseColor(fillHex))
      cornerRadius = dp(ctx, radiusDp).toFloat()
      if (strokeHex != null) setStroke(dp(ctx, 1), Color.parseColor(strokeHex))
    }

  fun circle(ctx: Context, fillHex: String, strokeHex: String? = null): GradientDrawable =
    GradientDrawable().apply {
      shape = GradientDrawable.OVAL
      setColor(Color.parseColor(fillHex))
      if (strokeHex != null) setStroke(dp(ctx, 1), Color.parseColor(strokeHex))
    }

  fun glass(
    ctx: Context,
    fillArgb: String = "#85121A15",
    strokeArgb: String = "#17FFFFFF",
    radiusDp: Int = 16
  ): GradientDrawable =
    GradientDrawable().apply {
      setColor(Color.parseColor(fillArgb))
      cornerRadius = dp(ctx, radiusDp).toFloat()
      setStroke(dp(ctx, 1), Color.parseColor(strokeArgb))
    }

  fun glassCard(ctx: Context, radiusDp: Int = 16): GradientDrawable =
    glass(ctx, "#85121A15", "#17FFFFFF", radiusDp)

  fun glassPill(ctx: Context, radiusDp: Int = 99): GradientDrawable =
    glass(ctx, "#94141C17", "#1AFFFFFF", radiusDp)

  fun emeraldPill(ctx: Context, radiusDp: Int = 99): GradientDrawable =
    pill(ctx, EMERALD, radiusDp, "#3386FF90")

  fun sandPill(ctx: Context, radiusDp: Int = 99): GradientDrawable =
    pill(ctx, SAND_CONTAINER, radiusDp)

  fun emeraldNoirBg(): Drawable = object : Drawable() {
    private val bgPaint = Paint().apply { color = Color.parseColor(OBSIDIAN) }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(canvas: Canvas) {
      val b = bounds
      val w = b.width().toFloat()
      val h = b.height().toFloat()
      canvas.drawRect(b, bgPaint)
      if (w <= 0f || h <= 0f) return
      val cx = w * 0.86f
      val cy = h * 0.08f
      val r = maxOf(w, h) * 0.62f
      glowPaint.shader = RadialGradient(
        cx, cy, r,
        intArrayOf(
          Color.argb(102, 16, 185, 80),
          Color.argb(46, 10, 88, 40),
          Color.TRANSPARENT
        ),
        floatArrayOf(0f, 0.46f, 0.82f),
        Shader.TileMode.CLAMP
      )
      canvas.drawRect(b, glowPaint)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = android.graphics.PixelFormat.OPAQUE
  }
}
