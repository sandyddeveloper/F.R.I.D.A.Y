package com.friday.os.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import kotlin.concurrent.thread

/**
 * Plays real human neural speech via F.R.I.D.A.Y. Server (/api/v1/tts -> edge-tts en-IN-PrabhatNeural)
 * with local MP3 disk caching and high-quality Android Voice fallback when offline.
 */
object FridayVoicePlayer {
  private var player: MediaPlayer? = null
  private var fallbackTts: TextToSpeech? = null
  private var ttsReady = false

  fun initFallback(ctx: Context) {
    if (fallbackTts != null) return
    val appCtx = ctx.applicationContext
    fallbackTts = TextToSpeech(appCtx) { status ->
      if (status == TextToSpeech.SUCCESS) {
        selectBestHumanVoice(fallbackTts!!)
        ttsReady = true
      }
    }
  }

  private fun selectBestHumanVoice(tts: TextToSpeech) {
    val target = Locale("en", "IN")
    val voices = tts.voices
    if (!voices.isNullOrEmpty()) {
      val best = voices.filter { v -> v.locale.language == "en" }
        .sortedWith(
          compareByDescending<Voice> { v -> if (v.locale.country.equals("IN", true)) 2 else 0 }
            .thenByDescending { v ->
              val n = v.name.lowercase()
              when {
                n.contains("neural") || n.contains("hd") || n.contains("wavenet") -> 4
                v.isNetworkConnectionRequired -> 3
                v.quality >= Voice.QUALITY_HIGH -> 2
                else -> 1
              }
            }
            .thenByDescending { it.quality }
        ).firstOrNull()
      if (best != null) {
        tts.voice = best
        tts.language = best.locale
        return
      }
    }
    val res = tts.setLanguage(target)
    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
      tts.language = Locale.getDefault()
    }
  }

  fun speak(ctx: Context, text: String, voice: String = "en-IN-PrabhatNeural", pitch: String = "+2Hz") {
    val clean = text.trim()
    if (clean.isEmpty()) return
    initFallback(ctx)

    thread(isDaemon = true) {
      val cacheFile = File(ctx.cacheDir, "tts_${sha1("$voice|$pitch|$clean")}.mp3")
      if (cacheFile.exists() && cacheFile.length() > 512) {
        if (playMp3(cacheFile)) return@thread
      }

      val (base, key) = FridayV1Client.serverBase(ctx)
      val fetched = runCatching {
        val conn = (URL("$base/api/v1/tts").openConnection() as HttpURLConnection).apply {
          requestMethod = "POST"
          connectTimeout = 3500
          readTimeout = 10000
          setRequestProperty("Content-Type", "application/json")
          if (key.isNotEmpty()) {
            setRequestProperty("X-Server-Token", key)
            setRequestProperty("Authorization", "Bearer $key")
          }
          doOutput = true
          val body = JSONObject().put("text", clean).put("voice", voice).put("pitch", pitch).toString()
          outputStream.use { it.write(body.toByteArray()) }
        }
        if (conn.responseCode in 200..299 && (conn.contentType ?: "").contains("audio")) {
          val bytes = conn.inputStream.readBytes()
          conn.disconnect()
          if (bytes.size > 512) {
            cacheFile.writeBytes(bytes)
            true
          } else false
        } else {
          conn.disconnect()
          false
        }
      }.getOrDefault(false)

      if (fetched && playMp3(cacheFile)) return@thread

      if (ttsReady) {
        fallbackTts?.setPitch(1.06f)
        fallbackTts?.setSpeechRate(1.0f)
        fallbackTts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "friday_fallback")
      }
    }
  }

  @Synchronized
  private fun playMp3(file: File): Boolean = runCatching {
    player?.stop()
    player?.release()
    player = MediaPlayer().apply {
      setAudioAttributes(
        AudioAttributes.Builder()
          .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
          .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
          .build()
      )
      setDataSource(file.absolutePath)
      prepare()
      start()
    }
    true
  }.getOrDefault(false)

  private fun sha1(s: String): String =
    MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }.take(16)
}
