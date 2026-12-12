package com.friday.os.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Living OS Pet companion with Walk/Sit/Nap/Peek/Chase states, drag + gravity landing,
 * long-press Care Pill (Feed / Pet / Play laser chase), and 4 pet styles (cat, pup, dragon, owl).
 */
class OsPetOverlayView(ctx: Context) : View(ctx) {
  private enum class State { WALK, SIT, NAP, PEEK, CHASE, DRAG, HANG }

  private val prefs = ctx.getSharedPreferences("friday_os_prefs", Context.MODE_PRIVATE)
  private val dp = resources.displayMetrics.density
  private val petSize = 62f * dp
  private val validHeroes = setOf("spidey", "ironman", "batman", "hulk", "thor")
  private var webTicks = 0
  private var webTargetX = 0f
  private var webTargetY = 0f
  private fun currentHero(): String {
    val raw = prefs.getString("pet_style", "spidey") ?: "spidey"
    return if (raw in validHeroes) raw else "spidey"
  }

  private var px = 220f * dp
  private var py = 96f * dp
  private var vx = 0f
  private var vy = 0f
  private var tx = 240f * dp
  private var ty = 520f * dp

  private var state = State.HANG
  private var stateTimer = 140
  private var phase = 0f
  private var bounce = 0f
  private var facingRight = true
  private var blinkTimer = 90

  private var happiness = prefs.getInt("pet_happy", 85)
  private var energy = prefs.getInt("pet_energy", 80)
  private var pendingAlerts = 0

  private var laserX = -1f
  private var laserY = -1f
  private var laserTicks = 0

  private var bubbleText = ""
  private var bubbleUntil = 0L
  private var heartAlpha = 0f
  private var heartDy = 0f

  private var showCareMenu = false
  private var downX = 0f
  private var downY = 0f
  private var downTime = 0L
  private var movedFar = false

  private val handler = Handler(Looper.getMainLooper())
  private val rng = Random(System.currentTimeMillis())

  private val strokeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f * dp; strokeCap = Paint.Cap.ROUND; color = Color.parseColor(FridayOsTheme.BLACK) }
  private val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val glassP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#E6161820") }
  private val glassBorderP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f * dp; color = Color.parseColor("#55FFFFFF") }
  private val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 11.5f * dp; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
  private val darkTxtP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(FridayOsTheme.BLACK); textSize = 11f * dp; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
  private val path = Path()
  private val rect = RectF()
  private val feedRect = RectF()
  private val petRect = RectF()
  private val playRect = RectF()

  fun setPendingAlerts(count: Int) {
    pendingAlerts = count
  }

  private val ticker = object : Runnable {
    override fun run() {
      if (visibility == VISIBLE && width > 0 && height > 0) {
        stepSimulation()
        invalidate()
      }
      handler.postDelayed(this, 33L)
    }
  }

  private fun stepSimulation() {
    phase += if (state == State.CHASE) 0.34f else 0.14f
    if (bounce > 0f) bounce = (bounce - 0.1f).coerceAtLeast(0f)
    if (webTicks > 0) webTicks--
    if (heartAlpha > 0f) { heartAlpha = (heartAlpha - 0.03f).coerceAtLeast(0f); heartDy += 0.9f * dp }
    blinkTimer--
    if (blinkTimer < -6) blinkTimer = 70 + rng.nextInt(90)

    val minX = 12f * dp
    val maxX = (width - petSize - 12f * dp).coerceAtLeast(minX + 20f)
    val floorY = (height - petSize - 26f * dp).coerceAtLeast(160f * dp)

    when (state) {
      State.DRAG -> Unit
      State.CHASE -> {
        laserTicks--
        if (laserTicks <= 0) {
          state = State.SIT; stateTimer = 70; say("Caught it!")
        } else {
          val dx = laserX - (px + petSize / 2f)
          val dy = laserY - (py + petSize / 2f)
          val d = hypot(dx, dy)
          if (d < 16f * dp) {
            laserX = minX + rng.nextFloat() * (maxX - minX)
            laserY = 140f * dp + rng.nextFloat() * (floorY - 140f * dp)
            bounce = 0.8f
            if (currentHero() == "spidey") shootWeb(laserX, laserY)
          } else {
            val sp = 5.2f * dp
            px += (dx / d) * sp; py += (dy / d) * sp
            facingRight = dx > 0f
          }
        }
      }
      State.WALK -> {
        // Gentle gravity toward target or floor
        val dx = tx - px
        val dy = ty - py
        val d = hypot(dx, dy)
        if (d < 10f * dp) {
          stateTimer--
          if (stateTimer <= 0) {
            val roll = rng.nextInt(10)
            when {
              roll < 2 -> { state = State.SIT; stateTimer = 70 + rng.nextInt(50) }
              roll < 4 -> {
                state = State.HANG
                px = (width * (0.2f + rng.nextFloat() * 0.6f)).coerceIn(minX, maxX)
                py = 88f * dp + rng.nextFloat() * 55f * dp
                stateTimer = 150 + rng.nextInt(80)
                if (currentHero() == "spidey") say("Unga Spidey ready!")
              }
              roll == 4 -> { state = State.NAP; stateTimer = 120 + rng.nextInt(70) }
              roll == 5 -> { state = State.PEEK; tx = if (rng.nextBoolean()) -petSize * 0.25f else width - petSize * 0.75f; ty = floorY * (0.4f + rng.nextFloat() * 0.4f); stateTimer = 90 }
              else -> {
                tx = minX + rng.nextFloat() * (maxX - minX)
                ty = if (rng.nextBoolean()) floorY else 140f * dp + rng.nextFloat() * (floorY - 140f * dp)
                stateTimer = 40
              }
            }
          }
        } else {
          val sp = 1.85f * dp
          px += (dx / d) * sp; py += (dy / d) * sp
          if (abs(dx) > 1f) facingRight = dx > 0f
        }
      }
      State.HANG -> {
        stateTimer--
        if (stateTimer <= 0) {
          state = State.SIT; vy = 0f; stateTimer = 60
        }
      }
      State.SIT, State.NAP, State.PEEK -> {
        if (py < floorY && state != State.PEEK) {
          vy += 0.9f * dp; py = (py + vy).coerceAtMost(floorY)
          if (py >= floorY) { vy = 0f; bounce = 0.5f }
        }
        stateTimer--
        if (stateTimer <= 0) {
          state = State.WALK
          tx = minX + rng.nextFloat() * (maxX - minX)
          ty = floorY
          stateTimer = 30
        }
      }
    }
  }

  private fun say(msg: String, speak: Boolean = false) {
    bubbleText = msg
    bubbleUntil = System.currentTimeMillis() + 2000L
    if (speak) {
      FridayVoicePlayer.speak(context, msg, voice = "en-IN-PrabhatNeural", pitch = "+4Hz")
    }
  }

  private fun spawnHeart() {
    heartAlpha = 1f; heartDy = 0f
  }

  private fun shootWeb(tx: Float, ty: Float) {
    webTargetX = tx; webTargetY = ty; webTicks = 26
  }

  private fun startLaserPlay() {
    showCareMenu = false
    state = State.CHASE
    laserTicks = 170
    laserX = (width * 0.75f)
    laserY = (height * 0.35f)
    happiness = (happiness + 12).coerceAtMost(100)
    prefs.edit().putInt("pet_happy", happiness).apply()
    say("Chase!")
  }

  override fun onAttachedToWindow() {
    super.onAttachedToWindow()
    FridayVoicePlayer.initFallback(context)
    handler.post(ticker)
  }

  override fun onDetachedFromWindow() {
    handler.removeCallbacks(ticker)
    super.onDetachedFromWindow()
  }

  override fun onTouchEvent(event: MotionEvent): Boolean {
    if (visibility != VISIBLE) return false

    // Handle Care Menu pill taps first
    if (showCareMenu && event.action == MotionEvent.ACTION_UP) {
      when {
        feedRect.contains(event.x, event.y) -> {
          energy = (energy + 18).coerceAtMost(100)
          happiness = (happiness + 8).coerceAtMost(100)
          prefs.edit().putInt("pet_energy", energy).putInt("pet_happy", happiness).apply()
          showCareMenu = false; bounce = 1f; spawnHeart(); say("Yum!")
          return true
        }
        petRect.contains(event.x, event.y) -> {
          happiness = (happiness + 15).coerceAtMost(100)
          prefs.edit().putInt("pet_happy", happiness).apply()
          showCareMenu = false; bounce = 0.9f; spawnHeart(); say("Purr <3")
          return true
        }
        playRect.contains(event.x, event.y) -> {
          startLaserPlay()
          return true
        }
      }
    }

    val hit = event.x in (px - 12f * dp)..(px + petSize + 12f * dp) &&
      event.y in (py - 12f * dp)..(py + petSize + 12f * dp)

    if (event.action == MotionEvent.ACTION_DOWN) {
      if (!hit) {
        if (showCareMenu) { showCareMenu = false; invalidate() }
        return false
      }
      downX = event.x; downY = event.y; downTime = System.currentTimeMillis(); movedFar = false
      state = State.DRAG; vy = 0f
      return true
    }

    if (state == State.DRAG && event.action == MotionEvent.ACTION_MOVE) {
      if (hypot(event.x - downX, event.y - downY) > 10f * dp) movedFar = true
      px = (event.x - petSize / 2f).coerceIn(0f, width - petSize)
      py = (event.y - petSize / 2f).coerceIn(40f * dp, height - petSize - 20f * dp)
      invalidate()
      return true
    }

    if (state == State.DRAG && (event.action == MotionEvent.ACTION_UP || event.action == MotionEvent.ACTION_CANCEL)) {
      val heldMs = System.currentTimeMillis() - downTime
      val style = currentHero()
      if (!movedFar && heldMs >= 380L) {
        state = State.SIT; stateTimer = 95
        showCareMenu = !showCareMenu
      } else if (!movedFar) {
        showCareMenu = false; bounce = 1f; spawnHeart()
        if (style == "spidey") {
          val tanglish = listOf(
            "Enna thala, all set ah?",
            "Mass panrom bro!",
            "Web podava thala?",
            "Vera level OS!",
            "Vanga Boss, ready!",
            "Chumma semma!",
            "Thalaivan mode ON!",
            "Konjam feed pannu pa!"
          )
          say(tanglish[rng.nextInt(tanglish.size)], speak = true)
          if (state != State.HANG && rng.nextInt(3) == 0) {
            state = State.HANG; py = 96f * dp; stateTimer = 170
          } else {
            state = State.SIT; stateTimer = 95
            shootWeb(px + (if (facingRight) 140f else -140f) * dp, (py - 90f * dp).coerceAtLeast(40f * dp))
          }
        } else {
          state = State.SIT; stateTimer = 95
          say(when (style) {
            "batman" -> "Gotham!"
            "hulk" -> "SMASH!"
            "thor" -> "Thunder!"
            else -> "Jarvis!"
          }, speak = true)
        }
        happiness = (happiness + 5).coerceAtMost(100)
        prefs.edit().putInt("pet_happy", happiness).apply()
      } else {
        state = if (py < 145f * dp && style == "spidey") State.HANG else State.SIT
        stateTimer = 130
      }
      invalidate()
      return true
    }
    return false
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val style = currentHero()
    val bob = if (state == State.NAP) sin(phase * 0.4f) * 1.5f * dp else sin(phase) * 2.5f * dp - sin(bounce * Math.PI).toFloat() * 16f * dp
    val cx = px + petSize / 2f
    val cy = py + petSize / 2f + bob
    val r = petSize * 0.39f

    // Laser dot during Play chase
    if (state == State.CHASE && laserX > 0f) {
      fillP.color = Color.parseColor(FridayOsTheme.LIME)
      canvas.drawCircle(laserX, laserY, 7f * dp, fillP)
    }

    // Floating heart on pet/feed
    if (heartAlpha > 0f) {
      txtP.alpha = (heartAlpha * 255).toInt()
      txtP.color = Color.parseColor(FridayOsTheme.PINK)
      canvas.drawText("<3", cx, cy - r - 14f * dp - heartDy, txtP)
      txtP.alpha = 255; txtP.color = Color.WHITE
    }

    // Zzz when napping
    if (state == State.NAP) {
      txtP.color = Color.parseColor(FridayOsTheme.VIOLET)
      canvas.drawText("Zzz", cx + r * 0.7f, cy - r - 8f * dp - (sin(phase * 0.5f) * 4f * dp), txtP)
      txtP.color = Color.WHITE
    }

    // Auto-sized speech bubble for Tanglish & hero lines
    if (System.currentTimeMillis() < bubbleUntil && bubbleText.isNotEmpty()) {
      val bw = (darkTxtP.measureText(bubbleText) + 22f * dp).coerceAtLeast(66f * dp)
      val bx = cx.coerceIn(bw / 2f + 8f * dp, width - bw / 2f - 8f * dp)
      val byBottom = if (state == State.HANG) cy + r + 42f * dp else cy - r - 12f * dp
      rect.set(bx - bw / 2f, byBottom - 26f * dp, bx + bw / 2f, byBottom)
      fillP.color = Color.parseColor(FridayOsTheme.LIME)
      canvas.drawRoundRect(rect, 13f * dp, 13f * dp, fillP)
      canvas.drawRoundRect(rect, 13f * dp, 13f * dp, strokeP)
      canvas.drawText(bubbleText, bx, rect.centerY() + 4f * dp, darkTxtP)
    }

    // Long-press Care Menu (Feed / Pet / Play)
    if (showCareMenu) {
      val mw = 174f * dp; val mh = 54f * dp
      val mx = cx.coerceIn(mw / 2f + 8f * dp, width - mw / 2f - 8f * dp)
      val my = (cy - r - 66f * dp).coerceAtLeast(60f * dp)
      rect.set(mx - mw / 2f, my, mx + mw / 2f, my + mh)
      canvas.drawRoundRect(rect, 18f * dp, 18f * dp, glassP)
      canvas.drawRoundRect(rect, 18f * dp, 18f * dp, glassBorderP)
      txtP.textSize = 9.5f * dp
      canvas.drawText("Happy $happiness%  •  Energy $energy%", mx, my + 14f * dp, txtP)
      val bw = 50f * dp; val by1 = my + 21f * dp; val by2 = my + 47f * dp
      feedRect.set(mx - bw * 1.55f, by1, mx - bw * 0.55f, by2)
      petRect.set(mx - bw * 0.45f, by1, mx + bw * 0.45f, by2)
      playRect.set(mx + bw * 0.55f, by1, mx + bw * 1.55f, by2)
      fillP.color = Color.parseColor(FridayOsTheme.LIME); canvas.drawRoundRect(feedRect, 11f * dp, 11f * dp, fillP)
      fillP.color = Color.parseColor(FridayOsTheme.VIOLET); canvas.drawRoundRect(petRect, 11f * dp, 11f * dp, fillP)
      fillP.color = Color.WHITE; canvas.drawRoundRect(playRect, 11f * dp, 11f * dp, fillP)
      canvas.drawText("Feed", feedRect.centerX(), feedRect.centerY() + 4f * dp, darkTxtP)
      canvas.drawText("Pet", petRect.centerX(), petRect.centerY() + 4f * dp, darkTxtP)
      canvas.drawText("Play", playRect.centerX(), playRect.centerY() + 4f * dp, darkTxtP)
    }

    // Procedural Chibi Spider-Man Model (walking, crouching & web-shooting, zero images)
    if (style == "spidey") {
      drawSpideyModel(canvas, cx, cy, r)
      return
    }

    canvas.save()
    if (!facingRight) canvas.scale(-1f, 1f, cx, cy)
    val capeWave = sin(phase * 1.5f) * 5f * dp
    val stepA = if (state == State.WALK || state == State.CHASE) sin(phase * 1.8f) * 3.5f * dp else 0f

    // Flowing Cape for Batman / Thor
    if (style == "batman" || style == "thor") {
      fillP.color = Color.parseColor(if (style == "thor") "#DC2626" else "#18181B")
      path.reset()
      path.moveTo(cx - r * 0.4f, cy + r * 0.1f)
      path.lineTo(cx - r * 1.25f, cy + r * 0.95f + capeWave)
      path.lineTo(cx - r * 0.25f, cy + r * 0.85f)
      path.close()
      canvas.drawPath(path, fillP); canvas.drawPath(path, strokeP)
    }

    // Chibi Torso
    fillP.color = Color.parseColor(when (style) {
      "spidey" -> "#EF4444"; "batman" -> "#27272A"; "hulk" -> "#22C55E"; "thor" -> "#334155"; else -> "#DC2626"
    })
    rect.set(cx - r * 0.58f, cy + r * 0.38f, cx + r * 0.58f, cy + r * 0.92f)
    canvas.drawRoundRect(rect, 7f * dp, 7f * dp, fillP); canvas.drawRoundRect(rect, 7f * dp, 7f * dp, strokeP)

    // Suit details (Arc reactor / Belt / Purple shorts)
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

    // Animated Boots / Feet
    fillP.color = Color.parseColor(when (style) {
      "spidey" -> "#2563EB"; "ironman" -> "#FACC15"; "hulk" -> "#16A34A"; else -> "#111111"
    })
    canvas.drawCircle(cx - r * 0.32f, cy + r * 0.98f + stepA, 4f * dp, fillP)
    canvas.drawCircle(cx + r * 0.32f, cy + r * 0.98f - stepA, 4f * dp, fillP)

    // Head Base
    fillP.color = Color.parseColor(when (style) {
      "spidey" -> "#EF4444"; "ironman" -> "#DC2626"; "batman" -> "#18181B"; "hulk" -> "#22C55E"; else -> "#FDE68A"
    })
    rect.set(cx - r * 0.82f, cy - r * 0.82f, cx + r * 0.82f, cy + r * 0.48f)
    canvas.drawRoundRect(rect, r * 0.62f, r * 0.62f, fillP); canvas.drawRoundRect(rect, r * 0.62f, r * 0.62f, strokeP)

    // Head overlays (Iron Man gold faceplate, Batman bat-ears, Hulk hair, Thor winged helm, Spidey web lines)
    when (style) {
      "ironman" -> {
        fillP.color = Color.parseColor("#FACC15")
        rect.set(cx - r * 0.56f, cy - r * 0.56f, cx + r * 0.56f, cy + r * 0.32f)
        canvas.drawRoundRect(rect, r * 0.35f, r * 0.35f, fillP); canvas.drawRoundRect(rect, r * 0.35f, r * 0.35f, strokeP)
      }
      "batman" -> {
        fillP.color = Color.parseColor("#18181B")
        path.reset()
        path.moveTo(cx - r * 0.65f, cy - r * 0.55f); path.lineTo(cx - r * 0.72f, cy - r * 1.18f); path.lineTo(cx - r * 0.3f, cy - r * 0.78f); path.close()
        canvas.drawPath(path, fillP); canvas.drawPath(path, strokeP)
        path.reset()
        path.moveTo(cx + r * 0.65f, cy - r * 0.55f); path.lineTo(cx + r * 0.72f, cy - r * 1.18f); path.lineTo(cx + r * 0.3f, cy - r * 0.78f); path.close()
        canvas.drawPath(path, fillP); canvas.drawPath(path, strokeP)
        fillP.color = Color.parseColor("#FDE68A")
        rect.set(cx - r * 0.48f, cy + r * 0.08f, cx + r * 0.48f, cy + r * 0.42f)
        canvas.drawRoundRect(rect, 6f * dp, 6f * dp, fillP)
      }
      "hulk" -> {
        fillP.color = Color.parseColor("#18181B")
        rect.set(cx - r * 0.78f, cy - r * 0.88f, cx + r * 0.78f, cy - r * 0.46f)
        canvas.drawRoundRect(rect, 6f * dp, 6f * dp, fillP)
      }
      "thor" -> {
        fillP.color = Color.parseColor("#CBD5E1")
        rect.set(cx - r * 0.84f, cy - r * 0.86f, cx + r * 0.84f, cy - r * 0.38f)
        canvas.drawRoundRect(rect, 8f * dp, 8f * dp, fillP); canvas.drawRoundRect(rect, 8f * dp, 8f * dp, strokeP)
        fillP.color = Color.WHITE
        path.reset(); path.moveTo(cx - r * 0.82f, cy - r * 0.55f); path.lineTo(cx - r * 1.18f, cy - r * 0.95f); path.lineTo(cx - r * 0.76f, cy - r * 0.82f); path.close(); canvas.drawPath(path, fillP)
        path.reset(); path.moveTo(cx + r * 0.82f, cy - r * 0.55f); path.lineTo(cx + r * 1.18f, cy - r * 0.95f); path.lineTo(cx + r * 0.76f, cy - r * 0.82f); path.close(); canvas.drawPath(path, fillP)
      }
      "spidey" -> {
        strokeP.strokeWidth = 1f * dp
        canvas.drawLine(cx, cy - r * 0.8f, cx, cy + r * 0.45f, strokeP)
        canvas.drawLine(cx - r * 0.75f, cy - r * 0.2f, cx + r * 0.75f, cy - r * 0.2f, strokeP)
        strokeP.strokeWidth = 2f * dp
      }
    }

    // Hero Eyes
    if (state == State.NAP || blinkTimer < 0) {
      canvas.drawLine(cx - r * 0.46f, cy - r * 0.14f, cx - r * 0.16f, cy - r * 0.14f, strokeP)
      canvas.drawLine(cx + r * 0.16f, cy - r * 0.14f, cx + r * 0.46f, cy - r * 0.14f, strokeP)
    } else {
      fillP.color = Color.parseColor(when (style) {
        "ironman" -> "#67E8F9"; "spidey" -> "#FFFFFF"; "batman" -> "#FFFFFF"; else -> "#111111"
      })
      rect.set(cx - r * 0.5f, cy - r * 0.28f, cx - r * 0.14f, cy - r * 0.04f)
      canvas.drawRoundRect(rect, 4f * dp, 4f * dp, fillP)
      rect.set(cx + r * 0.14f, cy - r * 0.28f, cx + r * 0.5f, cy - r * 0.04f)
      canvas.drawRoundRect(rect, 4f * dp, 4f * dp, fillP)
    }

    canvas.restore()
  }

  private fun drawSpideyModel(canvas: Canvas, cx: Float, cy: Float, r: Float) {
    val walking = state == State.WALK || state == State.CHASE
    val hanging = state == State.HANG
    val stride = if (walking) sin(phase * 1.9f) * r * 0.34f else 0f
    val armSwing = if (walking) sin(phase * 1.9f) * r * 0.28f else 0f

    // Upside-down web anchor line from top of screen
    if (hanging) {
      val swayX = sin(phase * 0.7f) * 4f * dp
      strokeP.color = Color.WHITE; strokeP.strokeWidth = 2.2f * dp
      canvas.drawLine(cx, 0f, cx + swayX, cy - r * 0.9f, strokeP)
      strokeP.color = Color.parseColor(FridayOsTheme.BLACK); strokeP.strokeWidth = 2f * dp
    }

    // Web-shooting silk line + radial web splat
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

    // Legs (walking stride or crouched/hanging)
    val legY1 = cy + r * 0.62f
    val legY2 = cy + r * 1.04f
    fillP.color = blue
    rect.set(cx - r * 0.48f - stride, legY1, cx - r * 0.12f - stride, legY2); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, fillP); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, strokeP)
    rect.set(cx + r * 0.12f + stride, legY1, cx + r * 0.48f + stride, legY2); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, fillP); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, strokeP)
    fillP.color = red
    rect.set(cx - r * 0.52f - stride, legY2 - r * 0.22f, cx - r * 0.08f - stride, legY2 + r * 0.08f); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, fillP); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, strokeP)
    rect.set(cx + r * 0.08f + stride, legY2 - r * 0.22f, cx + r * 0.56f + stride, legY2 + r * 0.08f); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, fillP); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, strokeP)

    // Red & Blue Suit Torso + Belt + 8-legged Spider Emblem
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

    // Arms + Web-shooter cuffs
    val shootExt = if (webTicks > 0) r * 0.26f else 0f
    fillP.color = red
    rect.set(cx - r * 0.78f, cy + r * 0.38f + armSwing, cx - r * 0.48f, cy + r * 0.78f + armSwing); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, fillP); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, strokeP)
    rect.set(cx + r * 0.42f + shootExt, cy + r * 0.38f - armSwing, cx + r * 0.76f + shootExt, cy + r * 0.78f - armSwing); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, fillP); canvas.drawRoundRect(rect, 5f * dp, 5f * dp, strokeP)
    fillP.color = cuff
    rect.set(cx + r * 0.42f + shootExt, cy + r * 0.62f - armSwing, cx + r * 0.76f + shootExt, cy + r * 0.72f - armSwing); canvas.drawRect(rect, fillP)

    // Handcrafted Chibi Spider-Man Head + Concentric Curved Webs + Sculpted Mask Eyes
    fillP.color = red
    rect.set(cx - r * 0.88f, cy - r * 0.90f, cx + r * 0.88f, cy + r * 0.44f)
    canvas.drawRoundRect(rect, r * 0.72f, r * 0.64f, fillP); canvas.drawRoundRect(rect, r * 0.72f, r * 0.64f, strokeP)
    fillP.color = darkRed
    rect.set(cx - r * 0.72f, cy + r * 0.28f, cx + r * 0.72f, cy + r * 0.42f)
    canvas.drawRoundRect(rect, 6f * dp, 6f * dp, fillP)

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

    if (state == State.NAP || blinkTimer < 0) {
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
