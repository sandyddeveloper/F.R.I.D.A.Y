package com.friday.os.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue

/**
 * Neo-brutalist zine-collage color system for Friday OS:
 * Acid Lime (#D4FF33), Electric Violet (#B366FF), Pitch Black (#111111), Crisp Off-White (#F5F5F7).
 */
object FridayOsTheme {
  const val BLACK = "#111111"
  const val OFF_WHITE = "#F5F5F7"
  const val WHITE = "#FFFFFF"
  const val LIME = "#D4FF33"
  const val VIOLET = "#B366FF"
  const val PINK = "#FF5CA8"
  const val ORANGE = "#FB923C"
  const val BLUE = "#60A5FA"
  const val MUTED_DARK = "#71717A"
  const val MUTED_LIGHT = "#A1A1AA"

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
    fillArgb: String = "#261E202B",
    strokeArgb: String = "#3DFFFFFF",
    radiusDp: Int = 24
  ): GradientDrawable =
    GradientDrawable().apply {
      setColor(Color.parseColor(fillArgb))
      cornerRadius = dp(ctx, radiusDp).toFloat()
      setStroke(dp(ctx, 1), Color.parseColor(strokeArgb))
    }
}
