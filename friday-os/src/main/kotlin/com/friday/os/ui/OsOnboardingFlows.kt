package com.friday.os.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.text.InputFilter
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.util.concurrent.Executors
import kotlin.concurrent.thread

/**
 * Stitch #6 Splash + #8 Onboarding & Server Pairing in Dark Emerald-Noir Frosted Glassmorphism.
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
      background = FridayOsTheme.emeraldNoirBg()
      isVerticalScrollBarEnabled = false
    }
    val col = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(ctx, 20), dp(ctx, 20), dp(ctx, 20), dp(ctx, 28))
    }

    val topRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    topRow.addView(TextView(ctx).apply {
      text = "F.R.I.D.A.Y."; setTextColor(Color.parseColor(FridayOsTheme.EMERALD_ACCENT))
      textSize = 14f; typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.08f
    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    topRow.addView(TextView(ctx).apply {
      text = "STEP 1"; setTextColor(Color.parseColor(FridayOsTheme.ON_EMERALD))
      textSize = 10f; typeface = Typeface.MONOSPACE
      background = FridayOsTheme.emeraldPill(ctx, 99)
      setPadding(dp(ctx, 10), dp(ctx, 5), dp(ctx, 10), dp(ctx, 5))
    })
    col.addView(topRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 18)
    })

    val full = "Let's set up your profile"
    val span = SpannableString(full).apply {
      val idx = full.indexOf("profile")
      setSpan(ForegroundColorSpan(Color.parseColor(FridayOsTheme.EMERALD_ACCENT)), idx, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    col.addView(TextView(ctx).apply {
      text = span; setTextColor(Color.parseColor(FridayOsTheme.TEXT_PRIMARY))
      textSize = 28f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    })
    col.addView(TextView(ctx).apply {
      text = "Tell us a bit about yourself to get started with F.R.I.D.A.Y."
      setTextColor(Color.parseColor(FridayOsTheme.TEXT_SECONDARY)); textSize = 13f
      setPadding(0, dp(ctx, 6), 0, dp(ctx, 18))
    })

    // Profile Image Picker
    val avatarRow = FridayOsMotion.pressable(LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
      background = FridayOsTheme.glassCard(ctx, 16)
      setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 14))
      setOnClickListener { onPickImage() }
    })
    val avatarCircle = FrameLayout(ctx).apply {
      background = FridayOsTheme.circle(ctx, FridayOsTheme.SURFACE_CONTAINER, FridayOsTheme.EMERALD)
      clipToOutline = true
    }
    val avatarFallback = TextView(ctx).apply {
      text = "+"; setTextColor(Color.parseColor(FridayOsTheme.EMERALD_ACCENT))
      textSize = 24f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
    }
    val avatarImg = ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP; visibility = View.GONE }
    avatarCircle.addView(avatarFallback, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    avatarCircle.addView(avatarImg, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    avatarRow.addView(avatarCircle, LinearLayout.LayoutParams(dp(ctx, 56), dp(ctx, 56)).apply { marginEnd = dp(ctx, 14) })

    val avTxt = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    avTxt.addView(TextView(ctx).apply {
      text = "Profile Image"; setTextColor(Color.parseColor(FridayOsTheme.TEXT_PRIMARY))
      textSize = 15f; typeface = Typeface.DEFAULT_BOLD
    })
    val avSub = TextView(ctx).apply {
      text = "Choose a photo from gallery"; setTextColor(Color.parseColor(FridayOsTheme.MUTED)); textSize = 12f
    }
    avTxt.addView(avSub)
    avatarRow.addView(avTxt, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    avatarRow.addView(OsIconView(ctx, OsIcon.ARROW_RIGHT, FridayOsTheme.MUTED), LinearLayout.LayoutParams(dp(ctx, 16), dp(ctx, 16)))
    col.addView(avatarRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 16)
    })

    fun addField(label: String, hint: String, type: Int): EditText {
      col.addView(TextView(ctx).apply {
        text = label; setTextColor(Color.parseColor(FridayOsTheme.TEXT_SECONDARY))
        textSize = 12f; typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(ctx, 4), 0, 0, dp(ctx, 6))
      })
      val et = EditText(ctx).apply {
        this.hint = hint; inputType = type
        setHintTextColor(Color.parseColor(FridayOsTheme.MUTED))
        setTextColor(Color.parseColor(FridayOsTheme.TEXT_PRIMARY))
        textSize = 15f
        background = FridayOsTheme.glassCard(ctx, 16)
        setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 14))
        isSingleLine = true
      }
      col.addView(et, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
        bottomMargin = dp(ctx, 14)
      })
      return et
    }

    val etName = addField("Full Name", "Santhosh Raj", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PERSON_NAME)
    val etPhone = addField("Phone Number", "+91 98765 43210", InputType.TYPE_CLASS_PHONE)
    val etEmail = addField("Email Address", "you@example.com", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)

    val btnNext = FridayOsMotion.pressable(Button(ctx).apply {
      text = "Continue"; isAllCaps = false; textSize = 15f; typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.parseColor(FridayOsTheme.ON_EMERALD))
      background = FridayOsTheme.emeraldPill(ctx, 99)
      setOnClickListener {
        val name = etName.text.toString().trim()
        if (name.isEmpty()) {
          Toast.makeText(ctx, "Please enter your name", Toast.LENGTH_SHORT).show()
          return@setOnClickListener
        }
        onContinue(name, etPhone.text.toString().trim(), etEmail.text.toString().trim())
      }
    })
    col.addView(btnNext, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 50)).apply {
      topMargin = dp(ctx, 8)
    })

    col.addView(TextView(ctx).apply {
      text = "Your data is secure and private"
      setTextColor(Color.parseColor(FridayOsTheme.MUTED)); textSize = 12f; gravity = Gravity.CENTER
      setPadding(0, dp(ctx, 16), 0, 0)
    })

    scroll.addView(col)
    val onImagePicked: (Uri?) -> Unit = { uri ->
      if (uri != null) {
        runCatching {
          ctx.contentResolver.openInputStream(uri)?.use { inp ->
            val bmp: Bitmap? = BitmapFactory.decodeStream(inp)
            if (bmp != null) {
              avatarImg.setImageBitmap(bmp); avatarImg.visibility = View.VISIBLE
              avatarFallback.visibility = View.GONE; avSub.text = "Photo selected"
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
      prefs.getString("avatar_uri", null)?.let { u -> runCatching { onImagePicked(Uri.parse(u)) } }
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
      background = FridayOsTheme.emeraldNoirBg()
      isVerticalScrollBarEnabled = false
    }
    val col = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(ctx, 20), dp(ctx, 20), dp(ctx, 20), dp(ctx, 28))
    }

    val topRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    topRow.addView(TextView(ctx).apply {
      text = "F.R.I.D.A.Y."; setTextColor(Color.parseColor(FridayOsTheme.EMERALD_ACCENT))
      textSize = 14f; typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.08f
    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    topRow.addView(FridayOsMotion.pressable(TextView(ctx).apply {
      text = "Skip"; setTextColor(Color.parseColor(FridayOsTheme.TEXT_SECONDARY))
      textSize = 12f; typeface = Typeface.DEFAULT_BOLD
      background = FridayOsTheme.glassPill(ctx, 99)
      setPadding(dp(ctx, 14), dp(ctx, 7), dp(ctx, 14), dp(ctx, 7))
      setOnClickListener { onSkip() }
    }))
    col.addView(topRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 18)
    })

    val full = "Pair with your laptop"
    val span = SpannableString(full).apply {
      val idx = full.indexOf("laptop")
      setSpan(ForegroundColorSpan(Color.parseColor(FridayOsTheme.EMERALD_ACCENT)), idx, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    col.addView(TextView(ctx).apply {
      text = span; setTextColor(Color.parseColor(FridayOsTheme.TEXT_PRIMARY))
      textSize = 28f; typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    })
    col.addView(TextView(ctx).apply {
      text = "Run 'friday' on your laptop and enter the 6-digit code shown in terminal."
      setTextColor(Color.parseColor(FridayOsTheme.TEXT_SECONDARY)); textSize = 13f
      setPadding(0, dp(ctx, 6), 0, dp(ctx, 18))
    })

    val infoCard = LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
      background = FridayOsTheme.glassCard(ctx, 16)
      setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 14))
    }
    infoCard.addView(OsIconView(ctx, OsIcon.TERMINAL, FridayOsTheme.EMERALD_ACCENT), LinearLayout.LayoutParams(dp(ctx, 24), dp(ctx, 24)).apply {
      marginEnd = dp(ctx, 12)
    })
    val infoTxt = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    infoTxt.addView(TextView(ctx).apply {
      text = "friday-lap"; setTextColor(Color.parseColor(FridayOsTheme.TEXT_PRIMARY))
      textSize = 15f; typeface = Typeface.DEFAULT_BOLD
    })
    infoTxt.addView(TextView(ctx).apply {
      text = "AUTO-DISCOVERED · UDP 9877"; setTextColor(Color.parseColor(FridayOsTheme.MUTED))
      textSize = 10f; typeface = Typeface.MONOSPACE
    })
    infoCard.addView(infoTxt, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    infoCard.addView(TextView(ctx).apply {
      text = "30D"; setTextColor(Color.parseColor(FridayOsTheme.ON_EMERALD))
      textSize = 10f; typeface = Typeface.MONOSPACE
      background = FridayOsTheme.emeraldPill(ctx, 99)
      setPadding(dp(ctx, 9), dp(ctx, 4), dp(ctx, 9), dp(ctx, 4))
    })
    col.addView(infoCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 18)
    })

    col.addView(TextView(ctx).apply {
      text = "6-Digit Pairing Key"; setTextColor(Color.parseColor(FridayOsTheme.TEXT_SECONDARY))
      textSize = 12f; typeface = Typeface.DEFAULT_BOLD; setPadding(dp(ctx, 4), 0, 0, dp(ctx, 6))
    })
    val etCode = EditText(ctx).apply {
      hint = "• • • • • •"; inputType = InputType.TYPE_CLASS_NUMBER
      filters = arrayOf(InputFilter.LengthFilter(6))
      setHintTextColor(Color.parseColor(FridayOsTheme.MUTED))
      setTextColor(Color.parseColor(FridayOsTheme.EMERALD_ACCENT))
      textSize = 26f; typeface = Typeface.MONOSPACE; gravity = Gravity.CENTER
      letterSpacing = 0.25f
      background = FridayOsTheme.glassCard(ctx, 16)
      setPadding(dp(ctx, 16), dp(ctx, 16), dp(ctx, 16), dp(ctx, 16))
    }
    col.addView(etCode, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
      bottomMargin = dp(ctx, 10)
    })

    val statusTv = TextView(ctx).apply {
      text = ""; setTextColor(Color.parseColor(FridayOsTheme.TEXT_SECONDARY))
      textSize = 12f; gravity = Gravity.CENTER; setPadding(0, dp(ctx, 4), 0, dp(ctx, 14))
    }
    col.addView(statusTv)

    val btnPair = FridayOsMotion.pressable(Button(ctx).apply {
      text = "Pair & Open Hub"; isAllCaps = false; textSize = 15f; typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.parseColor(FridayOsTheme.ON_EMERALD))
      background = FridayOsTheme.emeraldPill(ctx, 99)
    })
    btnPair.setOnClickListener {
      val code = etCode.text.toString().trim()
      if (code.length != 6) {
        Toast.makeText(ctx, "Enter the 6-digit key from your laptop", Toast.LENGTH_SHORT).show()
        return@setOnClickListener
      }
      btnPair.isEnabled = false
      statusTv.text = "Searching LAN for your laptop..."
      thread {
        val result = discoverAndPairLaptop(ctx, code)
        scroll.post {
          btnPair.isEnabled = true
          if (result != null) {
            val (host, tok, hostname) = result
            statusTv.text = "Connected to $hostname"
            onPaired(host, tok, hostname)
          } else {
            statusTv.text = "Laptop not found. Ensure 'friday' is running on same Wi-Fi."
          }
        }
      }
    }
    col.addView(btnPair, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 50)))
    scroll.addView(col)
    return scroll
  }

  private fun discoverAndPairLaptop(ctx: Context, code: String): Triple<String, String, String>? {
    val candidates = linkedSetOf<String>()
    runCatching {
      val sock = DatagramSocket().apply { broadcast = true; soTimeout = 1100 }
      val msg = "FRIDAY_LAP_DISCOVER".toByteArray()
      sock.send(DatagramPacket(msg, msg.size, InetAddress.getByName("255.255.255.255"), 9877))
      val buf = ByteArray(512)
      val start = System.currentTimeMillis()
      while (System.currentTimeMillis() - start < 1200) {
        val pkt = DatagramPacket(buf, buf.size)
        try {
          sock.receive(pkt)
          val j = JSONObject(String(pkt.data, 0, pkt.length))
          if (j.optString("service") == "friday-lap") {
            candidates.add("${pkt.address.hostAddress}:${j.optInt("port", 9876)}")
          }
        } catch (_: Exception) {
          break
        }
      }
      sock.close()
    }

    if (candidates.isEmpty()) {
      val myIp = localWifiIp()
      val prefix = myIp.substringBeforeLast('.', "")
      if (prefix.isNotEmpty()) {
        val pool = Executors.newFixedThreadPool(24)
        val found = java.util.Collections.synchronizedList(mutableListOf<String>())
        for (i in 1..254) {
          pool.submit {
            val h = "$prefix.$i:9876"
            runCatching {
              val s = java.net.Socket()
              s.connect(java.net.InetSocketAddress("$prefix.$i", 9876), 220)
              s.close(); found.add(h)
            }
          }
        }
        pool.shutdown()
        pool.awaitTermination(2500, java.util.concurrent.TimeUnit.MILLISECONDS)
        candidates.addAll(found)
      }
    }

    val devName = ctx.getSharedPreferences("friday_os_prefs", Context.MODE_PRIVATE)
      .getString("user_name", "Friday OS")?.trim().orEmpty().ifEmpty { "Friday OS" }

    for (host in candidates) {
      val res = FridayV1Client.requestJson(
        method = "POST",
        urlStr = "http://$host/api/pair",
        body = JSONObject().put("code", code).put("deviceName", devName),
        connectTimeoutMs = 1200,
        readTimeoutMs = 2000
      )
      if (res != null && res.optBoolean("ok", false)) {
        return Triple(host, res.optString("token"), res.optString("hostname", "Laptop"))
      }
    }
    return null
  }

  private fun localWifiIp(): String = runCatching {
    NetworkInterface.getNetworkInterfaces().toList().flatMap { it.inetAddresses.toList() }
      .firstOrNull { it is Inet4Address && !it.isLoopbackAddress && it.isSiteLocalAddress }?.hostAddress ?: ""
  }.getOrDefault("")
}
