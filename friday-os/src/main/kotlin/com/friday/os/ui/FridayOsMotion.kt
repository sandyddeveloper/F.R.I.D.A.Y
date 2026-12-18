package com.friday.os.ui

import android.annotation.SuppressLint
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator

/**
 * Google Material-style motion primitives for Friday OS:
 * Emphasized easing, spring tactile press with haptics, smooth overlay transitions, and staggered entrances.
 */
object FridayOsMotion {
  val EMPHASIZED = PathInterpolator(0.2f, 0f, 0f, 1f)
  val DECEL = DecelerateInterpolator(1.8f)
  val SPRING_BACK = OvershootInterpolator(1.35f)

  fun openOverlay(v: View) {
    v.animate().cancel()
    val shift = v.resources.displayMetrics.density * 28f
    v.visibility = View.VISIBLE
    v.alpha = 0f
    v.translationX = shift
    v.scaleX = 0.985f
    v.scaleY = 0.985f
    v.bringToFront()
    v.animate()
      .alpha(1f)
      .translationX(0f)
      .scaleX(1f)
      .scaleY(1f)
      .setDuration(240L)
      .setInterpolator(EMPHASIZED)
      .start()
  }

  fun closeOverlay(v: View, onDone: (() -> Unit)? = null) {
    if (v.visibility != View.VISIBLE) return
    v.animate().cancel()
    val shift = v.resources.displayMetrics.density * 36f
    v.animate()
      .alpha(0f)
      .translationX(shift)
      .scaleX(0.99f)
      .scaleY(0.99f)
      .setDuration(190L)
      .setInterpolator(DECEL)
      .withEndAction {
        v.visibility = View.GONE
        v.alpha = 1f
        v.translationX = 0f
        v.scaleX = 1f
        v.scaleY = 1f
        onDone?.invoke()
      }
      .start()
  }

  @SuppressLint("ClickableViewAccessibility")
  fun <T : View> pressable(v: T, scaleDown: Float = 0.96f, haptic: Boolean = true): T {
    v.isHapticFeedbackEnabled = haptic
    v.setOnTouchListener { view, event ->
      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          if (haptic) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
          view.animate().cancel()
          view.animate()
            .scaleX(scaleDown)
            .scaleY(scaleDown)
            .setDuration(85L)
            .setInterpolator(DECEL)
            .start()
        }
        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
          view.animate().cancel()
          view.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(170L)
            .setInterpolator(SPRING_BACK)
            .start()
        }
      }
      false
    }
    return v
  }

  fun staggerIn(container: ViewGroup, stepMs: Long = 30L) {
    val dy = container.resources.displayMetrics.density * 10f
    val count = minOf(container.childCount, 8)
    for (i in 0 until count) {
      val child = container.getChildAt(i)
      child.animate().cancel()
      child.alpha = 0f
      child.translationY = dy
      child.animate()
        .alpha(1f)
        .translationY(0f)
        .setStartDelay(i * stepMs)
        .setDuration(220L)
        .setInterpolator(EMPHASIZED)
        .start()
    }
  }
}
