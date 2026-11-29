package com.santhu.phonebox

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.KeyEvent
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.santhu.phonebox.server.ServerService
import com.santhu.phonebox.system.AppLog
import com.santhu.phonebox.system.DeviceTelemetry
import com.santhu.phonebox.system.ShareReceiverHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.UUID

class MainActivity : ComponentActivity() {

    private lateinit var webView: WebView
    private var serverPort: Int = 8765
    private var fileChooserCallback: ValueCallback<Array<Uri>>? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var pendingVoiceAfterPerm = false
    private var pendingCameraAfterPerm = false
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var briefingRingtone: Ringtone? = null

    private val requestPerms = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (pendingVoiceAfterPerm) {
            pendingVoiceAfterPerm = false
            val granted = grants[Manifest.permission.RECORD_AUDIO] == true ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (granted) startSpeechListening() else evalVoiceJs("error", "Microphone permission denied")
        }
        if (pendingCameraAfterPerm) {
            pendingCameraAfterPerm = false
            val granted = grants[Manifest.permission.CAMERA] == true ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            webView.evaluateJavascript("window.fridayOnCameraPerm && window.fridayOnCameraPerm($granted);", null)
        }
    }

    private val pickFileLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        fileChooserCallback?.onReceiveValue(if (uris.isNullOrEmpty()) null else uris.toTypedArray())
        fileChooserCallback = null
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        serverPort = PhoneBoxApp.instance.db.getSetting("port", "8765").toIntOrNull() ?: 8765
        ServerService.start(this)
        ServerService.onSettingsUpdated = {
            runOnUiThread { applyScreenSettings() }
        }
        ServerService.onCameraPermissionRequired = {
            runOnUiThread { requestCameraPermission() }
        }
        if (savedInstanceState == null) {
            ShareReceiverHelper.handle(this, intent, lifecycleScope) { msg ->
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            }
        }

        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.ACTIVITY_RECOGNITION)
        }
        val hasTermux = runCatching { packageManager.getPackageInfo("com.termux", 0) }.isSuccess
        if (hasTermux &&
            ContextCompat.checkSelfPermission(this, "com.termux.permission.RUN_COMMAND") != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add("com.termux.permission.RUN_COMMAND")
        }
        if (needed.isNotEmpty()) {
            requestPerms.launch(needed.toTypedArray())
        }

        enableImmersiveFullscreen()
        applyScreenSettings()

        webView = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#090B10"))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.setSupportZoom(false)
            settings.mediaPlaybackRequiresUserGesture = false
            overScrollMode = WebView.OVER_SCROLL_NEVER

            addJavascriptInterface(NativeBridge(), "PhoneBoxNative")

            webChromeClient = object : WebChromeClient() {
                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    fileChooserCallback?.onReceiveValue(null)
                    fileChooserCallback = filePathCallback
                    return runCatching {
                        pickFileLauncher.launch(arrayOf("*/*"))
                        true
                    }.getOrElse {
                        fileChooserCallback = null
                        false
                    }
                }
            }
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    dispatchPendingBriefingCall()
                }
                override fun onReceivedError(
                    view: WebView,
                    request: WebResourceRequest,
                    error: WebResourceError
                ) {
                    if (request.isForMainFrame) {
                        lifecycleScope.launch {
                            delay(500)
                            loadPanelWhenReady()
                        }
                    }
                }
            }
        }
        setContentView(webView)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                webView.evaluateJavascript("window.pbHandleBack ? window.pbHandleBack() : false") { result ->
                    if (result != "true") {
                        moveTaskToBack(true)
                    }
                }
            }
        })

        loadPanelWhenReady()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ShareReceiverHelper.handle(this, intent, lifecycleScope) { msg ->
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }
        dispatchPendingBriefingCall()
    }

    private fun dispatchPendingBriefingCall() {
        val raw = intent?.getStringExtra("briefing_call")
            ?: ServerService.pendingBriefingCall?.toString()
            ?: return
        intent?.removeExtra("briefing_call")
        runOnUiThread {
            webView.evaluateJavascript("window.fridayIncomingCall && window.fridayIncomingCall($raw);", null)
        }
    }

    override fun onResume() {
        super.onResume()
        enableImmersiveFullscreen()
        applyScreenSettings()
    }

    override fun onDestroy() {
        ServerService.onSettingsUpdated = null
        ServerService.onCameraPermissionRequired = null
        runCatching { briefingRingtone?.stop() }
        runCatching { tts?.stop(); tts?.shutdown() }
        tts = null
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        webView.destroy()
        super.onDestroy()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> {
                webView.evaluateJavascript("window.pbStepPage && window.pbStepPage(-1);", null)
                true
            }
            KeyEvent.KEYCODE_VOLUME_DOWN -> {
                webView.evaluateJavascript("window.pbStepPage && window.pbStepPage(1);", null)
                true
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    private fun applyScreenSettings() {
        val keepOn = PhoneBoxApp.instance.db.getSetting("keep_screen_on", "1") == "1"
        if (keepOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun enableImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun evalVoiceJs(type: String, text: String) {
        runOnUiThread {
            webView.evaluateJavascript(
                "window.fridayOnVoiceTranscript && window.fridayOnVoiceTranscript(${org.json.JSONObject.quote(type)}, ${org.json.JSONObject.quote(text)});", null)
        }
    }

    private fun requestCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            webView.evaluateJavascript("window.fridayOnCameraPerm && window.fridayOnCameraPerm(true);", null)
        } else {
            pendingCameraAfterPerm = true
            requestPerms.launch(arrayOf(Manifest.permission.CAMERA))
        }
    }

    private fun localeForLang(lang: String?): Locale {
        return when (lang?.lowercase(Locale.ROOT)) {
            "tamil", "ta" -> Locale("ta", "IN")
            "tanglish", "en-in" -> Locale("en", "IN")
            else -> Locale("en", "IN")
        }
    }

    private fun startSpeechListening(lang: String? = null) {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            evalVoiceJs("error", "Speech recognition not available on this device")
            return
        }
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: android.os.Bundle?) {
                val matches = results?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull() ?: ""
                if (text.isNotBlank()) evalVoiceJs("result", text)
            }
            override fun onError(error: Int) { evalVoiceJs("error", "Speech error $error") }
            override fun onReadyForSpeech(params: android.os.Bundle?) { evalVoiceJs("ready", "") }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partial: android.os.Bundle?) {
                val text = partial?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: ""
                if (text.isNotBlank()) evalVoiceJs("partial", text)
            }
            override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
        })
        val recLocale = localeForLang(lang)
        val langTag = if (lang?.lowercase(Locale.ROOT) == "tamil") "ta-IN" else "en-IN"
        val intent = android.content.Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, langTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        speechRecognizer?.startListening(intent)
    }

    private fun loadPanelWhenReady() {
        lifecycleScope.launch {
            val url = "http://127.0.0.1:$serverPort/api/health"
            withContext(Dispatchers.IO) {
                repeat(25) {
                    val ok = runCatching {
                        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                            connectTimeout = 400
                            readTimeout = 400
                        }
                        conn.responseCode == 200
                    }.getOrDefault(false)
                    if (ok) return@withContext
                    delay(150)
                }
            }
            webView.loadUrl("http://127.0.0.1:$serverPort/panel/")
        }
    }

    inner class NativeBridge {
        @JavascriptInterface
        fun vibrate(ms: Long) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vm = getSystemService(VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    vm?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(ms.coerceIn(10, 500), VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    val v = getSystemService(VIBRATOR_SERVICE) as? Vibrator
                    v?.vibrate(VibrationEffect.createOneShot(ms.coerceIn(10, 500), VibrationEffect.DEFAULT_AMPLITUDE))
                }
            }
        }

        @JavascriptInterface
        fun setKeepScreenOn(enabled: Boolean) {
            PhoneBoxApp.instance.db.putSettings(org.json.JSONObject().put("keep_screen_on", if (enabled) "1" else "0"))
            runOnUiThread { applyScreenSettings() }
        }

        @JavascriptInterface
        fun getAdminUrl(): String {
            return DeviceTelemetry.collect(this@MainActivity, serverPort, System.currentTimeMillis())
                .optString("adminUrl", "http://127.0.0.1:$serverPort/admin/")
        }

        @JavascriptInterface
        fun toast(message: String) {
            runOnUiThread { Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show() }
        }

        @JavascriptInterface
        fun startVoiceCommand() {
            startVoiceCommandLang("english")
        }

        @JavascriptInterface
        fun startVoiceCommandLang(lang: String) {
            val hasPerm = ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (!hasPerm) {
                pendingVoiceAfterPerm = true
                requestPerms.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
            } else {
                runOnUiThread { startSpeechListening(lang) }
            }
        }

        @JavascriptInterface
        fun stopVoiceCommand() {
            runCatching { speechRecognizer?.stopListening() }
        }

        @JavascriptInterface
        fun requestCameraPermission() {
            this@MainActivity.requestCameraPermission()
        }

        @JavascriptInterface
        fun startBriefingRing() {
            runOnUiThread {
                requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                runCatching {
                    briefingRingtone?.stop()
                    val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    briefingRingtone = RingtoneManager.getRingtone(this@MainActivity, uri)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        briefingRingtone?.isLooping = true
                    }
                    briefingRingtone?.play()
                }
                vibrate(400)
            }
        }

        @JavascriptInterface
        fun stopBriefingRing() {
            runOnUiThread {
                runCatching { briefingRingtone?.stop() }
                ServerService.cancelBriefingNotification(this@MainActivity)
            }
        }

        @JavascriptInterface
        fun speakBriefing(text: String) {
            speakBriefingLang(text, "english")
        }

        @JavascriptInterface
        fun speakBriefingLang(text: String, lang: String) {
            stopBriefingRing()
            val clean = text.trim()
            if (clean.isEmpty()) return
            val targetLocale = localeForLang(lang)
            runOnUiThread {
                val speakNow = {
                    tts?.language = targetLocale
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {
                            runOnUiThread {
                                webView.evaluateJavascript("window.fridayOnTtsDone && window.fridayOnTtsDone();", null)
                            }
                        }
                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {}
                    })
                    tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "friday_briefing")
                }
                if (tts == null) {
                    tts = TextToSpeech(this@MainActivity) { status ->
                        ttsReady = (status == TextToSpeech.SUCCESS)
                        if (ttsReady) {
                            tts?.language = targetLocale
                            speakNow()
                        }
                    }
                } else if (ttsReady) {
                    speakNow()
                }
            }
        }

        @JavascriptInterface
        fun stopBriefingSpeak() {
            runOnUiThread {
                runCatching { tts?.stop() }
            }
        }

        @JavascriptInterface
        fun setCallPortraitLock(locked: Boolean) {
            runOnUiThread {
                requestedOrientation = if (locked) {
                    android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                } else {
                    android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            }
        }
    }
}
