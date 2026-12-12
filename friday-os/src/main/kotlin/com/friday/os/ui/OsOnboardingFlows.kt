package com.friday.os.ui

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.text.InputFilter
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.URL
import java.util.concurrent.Executors
import kotlin.concurrent.thread

/**
 * Splash (animated), Onboarding (Name, Phone, Email, Profile Image), and Laptop Pairing screens
 * in the exact Neo-Brutalist Acid-Lime + Electric-Violet + Pitch-Black/Off-White zine style.
 */
object OsOnboardingFlows {
  private fun dp(ctx: Context, v: Int): Int = FridayOsTheme.dp(ctx, v)

  fun buildSplashView(ctx: Context, onFinished: () -> Unit): View {
    val splash = ParticleSplashView(ctx)
    splash.post { splash.startAnimation(onFinished) }
    return splash
  }

  fun buildOnboardingView(
    ctx: Context,
    onPickImage: () -> Unit,
    onContinue: (name: String, phone: String, email: String) -> Unit
  ): Triple<View, (Uri?) -> Unit, () -> Unit> {
    val scroll = ScrollView(ctx).apply {
      setBackgroundColor(Color.parseColor(FridayOsTheme.OFF_WHITE))
      isVerticalScrollBarEnabled = false
    }
    val col = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      clipChildren = false
      setPadding(dp(ctx, 22), dp(ctx, 20), dp(ctx, 22), dp(ctx, 28))
    }

    val headRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val full = "Create your\nprofile."
    val span = SpannableString(full).apply {
      val idx = full.indexOf("profile.")
      setSpan(ForegroundColorSpan(Color.parseColor(FridayOsTheme.VIOLET)), idx, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      setSpan(StyleSpan(Typeface.ITALIC), idx, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    headRow.addView(TextView(ctx).apply {
      text = span
      setTextColor(Color.parseColor(FridayOsTheme.BLACK))
      textSize = 32f
      typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
      setLineSpacing(0f, 0.98f)
    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    headRow.addView(TextView(ctx).apply {
      text = "STEP 1"
      setTextColor(Color.parseColor(FridayOsTheme.BLACK))
      textSize = 10f
      typeface = Typeface.DEFAULT_BOLD
      background = TornStickerDrawable(FridayOsTheme.LIME, 7f)
      setPadding(dp(ctx, 12), dp(ctx, 6), dp(ctx, 12), dp(ctx, 6))
      rotation = 6f
    })
    col.addView(headRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 20)
    })

    // Profile Image Picker
    val avatarRow = LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER_VERTICAL
      background = FridayOsTheme.pill(ctx, FridayOsTheme.WHITE, 24)
      setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 14))
      setOnClickListener { onPickImage() }
    }
    val avatarCircle = FrameLayout(ctx).apply {
      background = FridayOsTheme.circle(ctx, FridayOsTheme.BLACK, FridayOsTheme.LIME)
      clipToOutline = true
    }
    val avatarFallback = TextView(ctx).apply {
      text = "+"
      setTextColor(Color.parseColor(FridayOsTheme.LIME))
      textSize = 26f
      typeface = Typeface.DEFAULT_BOLD
      gravity = Gravity.CENTER
    }
    val avatarImg = ImageView(ctx).apply {
      scaleType = ImageView.ScaleType.CENTER_CROP
      visibility = View.GONE
    }
    avatarCircle.addView(avatarFallback, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    avatarCircle.addView(avatarImg, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    avatarRow.addView(avatarCircle, LinearLayout.LayoutParams(dp(ctx, 62), dp(ctx, 62)).apply { marginEnd = dp(ctx, 14) })

    val avTxt = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    avTxt.addView(TextView(ctx).apply {
      text = "Profile Image"
      setTextColor(Color.parseColor(FridayOsTheme.BLACK))
      textSize = 16f
      typeface = Typeface.DEFAULT_BOLD
    })
    val avSub = TextView(ctx).apply {
      text = "Tap to choose from gallery"
      setTextColor(Color.parseColor("#71717A"))
      textSize = 12f
    }
    avTxt.addView(avSub)
    avatarRow.addView(avTxt, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    col.addView(avatarRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 16)
    })

    fun addField(label: String, hint: String, type: Int): EditText {
      col.addView(TextView(ctx).apply {
        text = label
        setTextColor(Color.parseColor("#52525B"))
        textSize = 11f
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(ctx, 6), 0, 0, dp(ctx, 6))
      })
      val et = EditText(ctx).apply {
        this.hint = hint
        inputType = type
        setHintTextColor(Color.parseColor("#A1A1AA"))
        setTextColor(Color.parseColor(FridayOsTheme.BLACK))
        textSize = 15f
        background = FridayOsTheme.pill(ctx, FridayOsTheme.WHITE, 20, "#E4E4E7")
        setPadding(dp(ctx, 18), dp(ctx, 14), dp(ctx, 18), dp(ctx, 14))
        isSingleLine = true
      }
      col.addView(et, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
        bottomMargin = dp(ctx, 14)
      })
      return et
    }

    val etName = addField("FULL NAME", "Santhosh Raj", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PERSON_NAME)
    val etPhone = addField("PHONE NUMBER", "+91 98765 43210", InputType.TYPE_CLASS_PHONE)
    val etEmail = addField("EMAIL ADDRESS", "you@example.com", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)

    val btnNext = Button(ctx).apply {
      text = "Continue"
      isAllCaps = false
      textSize = 16f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.parseColor(FridayOsTheme.BLACK))
      background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 28)
      setOnClickListener {
        val name = etName.text.toString().trim()
        if (name.isEmpty()) {
          Toast.makeText(ctx, "Please enter your name", Toast.LENGTH_SHORT).show()
          return@setOnClickListener
        }
        onContinue(name, etPhone.text.toString().trim(), etEmail.text.toString().trim())
      }
    }
    col.addView(btnNext, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 54)).apply {
      topMargin = dp(ctx, 10)
    })

    scroll.addView(col)
    val onImagePicked: (Uri?) -> Unit = { uri ->
      if (uri != null) {
        runCatching {
          ctx.contentResolver.openInputStream(uri)?.use { inp ->
            val bmp: Bitmap? = BitmapFactory.decodeStream(inp)
            if (bmp != null) {
              avatarImg.setImageBitmap(bmp)
              avatarImg.visibility = View.VISIBLE
              avatarFallback.visibility = View.GONE
              avSub.text = "Photo selected"
            }
          }
        }
      }
    }
    val prefill: () -> Unit = {
      val prefs = ctx.getSharedPreferences("friday_os_prefs", Context.MODE_PRIVATE)
      etName.setText(prefs.getString("user_name", "") ?: "")
      etPhone.setText(prefs.getString("user_phone", "") ?: "")
      etEmail.setText(prefs.getString("user_email", "") ?: "")
      prefs.getString("avatar_uri", null)?.let { u ->
        runCatching { onImagePicked(Uri.parse(u)) }
      }
    }
    prefill()
    return Triple(scroll, onImagePicked, prefill)
  }

  fun buildPairingView(
    ctx: Context,
    onPaired: (host: String, token: String, hostname: String) -> Unit,
    onSkip: () -> Unit
  ): View {
    val scroll = ScrollView(ctx).apply {
      setBackgroundColor(Color.parseColor(FridayOsTheme.BLACK))
      isVerticalScrollBarEnabled = false
    }
    val col = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      clipChildren = false
      setPadding(dp(ctx, 22), dp(ctx, 22), dp(ctx, 22), dp(ctx, 28))
    }

    val full = "Pair with your\nlaptop?"
    val span = SpannableString(full).apply {
      val idx = full.indexOf("laptop?")
      setSpan(ForegroundColorSpan(Color.parseColor(FridayOsTheme.VIOLET)), idx, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      setSpan(StyleSpan(Typeface.ITALIC), idx, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    col.addView(TextView(ctx).apply {
      text = span
      setTextColor(Color.WHITE)
      textSize = 32f
      typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
      setLineSpacing(0f, 0.98f)
      setPadding(0, 0, 0, dp(ctx, 18))
    })

    val cardWrap = FrameLayout(ctx).apply { clipChildren = false }
    val limeCard = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      background = FridayOsTheme.pill(ctx, FridayOsTheme.LIME, 26)
      setPadding(dp(ctx, 22), dp(ctx, 28), dp(ctx, 22), dp(ctx, 22))
      rotation = -2f
    }
    limeCard.addView(TextView(ctx).apply {
      text = "NPM FRIDAY  ·  6-DIGIT KEY"
      setTextColor(Color.parseColor("#27272A"))
      textSize = 10f
      typeface = Typeface.DEFAULT_BOLD
    })
    limeCard.addView(TextView(ctx).apply {
      text = "Run 'friday' on laptop"
      setTextColor(Color.parseColor(FridayOsTheme.BLACK))
      textSize = 22f
      typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
      setPadding(0, dp(ctx, 6), 0, dp(ctx, 8))
    })
    limeCard.addView(TextView(ctx).apply {
      text = "No IP needed. Enter the 6-digit code shown in your laptop terminal."
      setTextColor(Color.parseColor("#18181B"))
      textSize = 12f
    })
    cardWrap.addView(limeCard, FrameLayout.LayoutParams(
      FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(ctx, 14) })

    cardWrap.addView(TextView(ctx).apply {
      text = "LAPTOP LINK"
      setTextColor(Color.parseColor(FridayOsTheme.BLACK))
      textSize = 10f
      typeface = Typeface.DEFAULT_BOLD
      background = TornStickerDrawable(FridayOsTheme.VIOLET, 8f)
      setPadding(dp(ctx, 12), dp(ctx, 6), dp(ctx, 12), dp(ctx, 6))
      rotation = -8f
    }, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START))
    col.addView(cardWrap, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 22)
    })

    col.addView(TextView(ctx).apply {
      text = "ENTER 6-DIGIT KEY"
      setTextColor(Color.parseColor("#A1A1AA"))
      textSize = 11f
      typeface = Typeface.DEFAULT_BOLD
      gravity = Gravity.CENTER
      setPadding(0, 0, 0, dp(ctx, 8))
    })

    val etCode = EditText(ctx).apply {
      hint = "000000"
      inputType = InputType.TYPE_CLASS_NUMBER
      filters = arrayOf(InputFilter.LengthFilter(6))
      gravity = Gravity.CENTER
      letterSpacing = 0.35f
      setHintTextColor(Color.parseColor("#3F3F46"))
      setTextColor(Color.parseColor(FridayOsTheme.LIME))
      textSize = 30f
      typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
      background = FridayOsTheme.pill(ctx, "#1B1B1F", 24, "#32323C")
      setPadding(dp(ctx, 18), dp(ctx, 16), dp(ctx, 18), dp(ctx, 16))
      isSingleLine = true
    }
    col.addView(etCode, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 18)
    })

    val btnPair = Button(ctx).apply {
      text = "Connect Laptop"
      isAllCaps = false
      textSize = 16f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.parseColor(FridayOsTheme.BLACK))
      background = FridayOsTheme.pill(ctx, FridayOsTheme.VIOLET, 28)
    }
    btnPair.setOnClickListener {
      val code = etCode.text.toString().trim()
      if (code.length != 6) {
        Toast.makeText(ctx, "Enter the 6-digit key", Toast.LENGTH_SHORT).show()
        return@setOnClickListener
      }
      btnPair.text = "Searching laptop..."
      btnPair.isEnabled = false
      thread {
        val result = discoverAndPairLaptop(ctx, code)
        scroll.post {
          btnPair.text = "Connect Laptop"
          btnPair.isEnabled = true
          if (result != null) {
            onPaired(result.first, result.second, result.third)
          } else {
            Toast.makeText(ctx, "No laptop matched key $code on Wi-Fi", Toast.LENGTH_LONG).show()
          }
        }
      }
    }
    col.addView(btnPair, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 52)).apply {
      bottomMargin = dp(ctx, 14)
    })

    col.addView(TextView(ctx).apply {
      text = "Skip for now"
      setTextColor(Color.parseColor("#D4D4D8"))
      textSize = 15f
      typeface = Typeface.DEFAULT_BOLD
      gravity = Gravity.CENTER
      paintFlags = paintFlags or Paint.UNDERLINE_TEXT_FLAG
      setPadding(0, dp(ctx, 12), 0, dp(ctx, 12))
      setOnClickListener { onSkip() }
    })

    scroll.addView(col)
    return scroll
  }

  private fun discoverAndPairLaptop(ctx: Context, code: String): Triple<String, String, String>? {
    val candidates = linkedSetOf<String>()
    // 1. Fast UDP broadcast discovery on port 9877
    runCatching {
      DatagramSocket().use { sock ->
        sock.broadcast = true
        sock.soTimeout = 700
        val msg = "FRIDAY_LAP_DISCOVER".toByteArray()
        sock.send(DatagramPacket(msg, msg.size, InetAddress.getByName("255.255.255.255"), 9877))
        val buf = ByteArray(512)
        val pkt = DatagramPacket(buf, buf.size)
        sock.receive(pkt)
        val j = JSONObject(String(pkt.data, 0, pkt.length))
        val port = j.optInt("port", 9876)
        pkt.address?.hostAddress?.let { candidates.add("$it:$port") }
      }
    }

    // 2. Fallback fast parallel /24 subnet probe on port 9876 if UDP blocked by router
    if (candidates.isEmpty()) {
      val myIp = localWifiIp()
      val prefix = myIp.substringBeforeLast('.', "")
      if (prefix.isNotEmpty() && prefix != "127.0.0") {
        val pool = Executors.newFixedThreadPool(32)
        val found = java.util.Collections.synchronizedList(mutableListOf<String>())
        for (i in 1..254) {
          val ip = "$prefix.$i"
          pool.submit {
            runCatching {
              val c = (URL("http://$ip:9876/api/ping").openConnection() as HttpURLConnection).apply {
                connectTimeout = 250; readTimeout = 300
              }
              if (c.responseCode == 200) found.add("$ip:9876")
            }
          }
        }
        pool.shutdown()
        runCatching { pool.awaitTermination(2500, java.util.concurrent.TimeUnit.MILLISECONDS) }
        candidates.addAll(found)
      }
    }

    val devName = ctx.getSharedPreferences("friday_os_prefs", Context.MODE_PRIVATE)
      .getString("user_name", "Friday OS")?.trim().orEmpty().ifEmpty { "Friday OS" }

    for (host in candidates) {
      val res = runCatching {
        val c = (URL("http://$host/api/pair").openConnection() as HttpURLConnection).apply {
          requestMethod = "POST"; connectTimeout = 1200; readTimeout = 2000; doOutput = true
          setRequestProperty("Content-Type", "application/json")
        }
        OutputStreamWriter(c.outputStream, Charsets.UTF_8).use {
          it.write(JSONObject().put("code", code).put("deviceName", devName).toString())
        }
        if (c.responseCode == 200) JSONObject(c.inputStream.bufferedReader().readText()) else null
      }.getOrNull()
      if (res != null && res.optBoolean("ok", false)) {
        return Triple(host, res.optString("token"), res.optString("hostname", "Laptop"))
      }
    }
    return null
  }

  private fun localWifiIp(): String = runCatching {
    NetworkInterface.getNetworkInterfaces().toList().flatMap { it.inetAddresses.toList() }
      .firstOrNull { !it.isLoopbackAddress && it is Inet4Address }?.hostAddress ?: "127.0.0.1"
  }.getOrDefault("127.0.0.1")
}
