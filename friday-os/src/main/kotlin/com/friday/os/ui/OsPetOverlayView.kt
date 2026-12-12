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

    val walking = state == State.WALK || state == State.CHASE
    val eyesClosed = state == State.NAP || blinkTimer < 0
    if (style == "spidey") {
      HeroPetRenderer.drawSpidey(
        canvas, cx, cy, r, dp, phase, facingRight, walking, state == State.HANG,
        eyesClosed, webTicks, webTargetX, webTargetY, fillP, strokeP, path, rect
      )
    } else {
      HeroPetRenderer.drawOtherHero(
        canvas, style, cx, cy, r, dp, phase, facingRight, walking, eyesClosed, fillP, strokeP, path, rect
      )
    }
  }
}
