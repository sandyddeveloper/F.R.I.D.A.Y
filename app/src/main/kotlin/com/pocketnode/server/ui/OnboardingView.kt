package com.pocketnode.server.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.pocketnode.server.PocketNodeApp
import java.io.File

object OnboardingView {
  fun build(ctx: Context, onComplete: () -> Unit): ScrollView {
    val app = PocketNodeApp.instance
    val db = app.db
    val scroll = ScrollView(ctx).apply {
      setBackgroundColor(Color.parseColor("#06070A"))
      isFillViewport = true
    }
    val wrap = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      gravity = Gravity.CENTER_VERTICAL
      setPadding(UiTheme.dp(ctx, 24), UiTheme.dp(ctx, 32), UiTheme.dp(ctx, 24), UiTheme.dp(ctx, 32))
    }

    wrap.addView(TextView(ctx).apply {
      text = "GRAVITYPRO"
      setTextColor(Color.parseColor("#10B981"))
      textSize = 12f
      typeface = Typeface.DEFAULT_BOLD
      letterSpacing = 0.18f
    })
    wrap.addView(TextView(ctx).apply {
      text = "Pure Server Setup"
      setTextColor(Color.WHITE)
      textSize = 24f
      typeface = Typeface.DEFAULT_BOLD
      setPadding(0, UiTheme.dp(ctx, 4), 0, UiTheme.dp(ctx, 6))
    })
    wrap.addView(TextView(ctx).apply {
      text = "Configure your root credentials and workspace path. Use these credentials to connect and control this server from GravityPro Desktop."
      setTextColor(Color.parseColor("#8A919E"))
      textSize = 13f
      setPadding(0, 0, 0, UiTheme.dp(ctx, 22))
    })

    val card = LinearLayout(ctx).apply {
      orientation = LinearLayout.VERTICAL
      background = UiTheme.cardBg(ctx, "#0C0E14", "#1F2430", 16)
      setPadding(UiTheme.dp(ctx, 18), UiTheme.dp(ctx, 18), UiTheme.dp(ctx, 18), UiTheme.dp(ctx, 18))
    }

    card.addView(UiTheme.label(ctx, "ROOT USERNAME"))
    val etUser = UiTheme.input(ctx, db.getSetting("rootUsername", "root"), "root")
    card.addView(etUser)

    card.addView(UiTheme.label(ctx, "ROOT PASSWORD"))
    val etPass = UiTheme.input(ctx, "", "Min 4 characters", isPassword = true)
    card.addView(etPass)

    card.addView(UiTheme.label(ctx, "WORKSPACE FOLDER PATH"))
    val defaultWs = db.getSetting("workspacePath", app.workspaceDir.absolutePath).ifBlank { app.workspaceDir.absolutePath }
    val etWs = UiTheme.input(ctx, defaultWs, "/data/.../workspace")
    card.addView(etWs)

    val presetRow = LinearLayout(ctx).apply {
      orientation = LinearLayout.HORIZONTAL
      setPadding(0, UiTheme.dp(ctx, 8), 0, UiTheme.dp(ctx, 4))
    }
    val btnDefaultWs = Button(ctx).apply {
      text = "App Workspace"
      isAllCaps = false
      textSize = 11f
      setTextColor(Color.parseColor("#A5B4FC"))
      background = UiTheme.cardBg(ctx, "#12151F", "#2A3040", 8)
      setOnClickListener { etWs.setText(app.workspaceDir.absolutePath) }
    }
    val btnProjectsWs = Button(ctx).apply {
      text = "Projects Root"
      isAllCaps = false
      textSize = 11f
      setTextColor(Color.parseColor("#A5B4FC"))
      background = UiTheme.cardBg(ctx, "#12151F", "#2A3040", 8)
      setOnClickListener { etWs.setText(File(app.homeDir, "projects").absolutePath) }
    }
    presetRow.addView(btnDefaultWs, LinearLayout.LayoutParams(0, UiTheme.dp(ctx, 34), 1f).apply {
      marginEnd = UiTheme.dp(ctx, 8)
    })
    presetRow.addView(btnProjectsWs, LinearLayout.LayoutParams(0, UiTheme.dp(ctx, 34), 1f))
    card.addView(presetRow)

    val errTv = TextView(ctx).apply {
      setTextColor(Color.parseColor("#FCA5A5"))
      textSize = 12f
      visibility = View.GONE
      setPadding(0, UiTheme.dp(ctx, 10), 0, 0)
    }
    card.addView(errTv)

    val btnStart = Button(ctx).apply {
      text = "Initialize Pure Server"
      isAllCaps = false
      textSize = 14f
      typeface = Typeface.DEFAULT_BOLD
      setTextColor(Color.parseColor("#06070A"))
      background = UiTheme.cardBg(ctx, "#10B981", "#10B981", 12)
      setOnClickListener {
        val u = etUser.text.toString().trim()
        val p = etPass.text.toString()
        val w = etWs.text.toString().trim()
        if (u.isEmpty()) {
          errTv.text = "Root username is required."
          errTv.visibility = View.VISIBLE
          return@setOnClickListener
        }
        if (p.length < 4) {
          errTv.text = "Password must be at least 4 characters."
          errTv.visibility = View.VISIBLE
          return@setOnClickListener
        }
        val wsFile = File(w)
        val okDir = (wsFile.exists() || wsFile.mkdirs()) && wsFile.isDirectory && wsFile.canWrite()
        if (!okDir) {
          errTv.text = "Workspace path is not writable. Use App Workspace or a writable path."
          errTv.visibility = View.VISIBLE
          return@setOnClickListener
        }
        errTv.visibility = View.GONE
        db.setRootCredentials(u, p)
        db.setSetting("workspacePath", wsFile.absolutePath)
        db.setSetting("onboardingDone", "true")
        app.syncShellRc()
        onComplete()
      }
    }
    card.addView(btnStart, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, UiTheme.dp(ctx, 46)).apply {
      topMargin = UiTheme.dp(ctx, 16)
    })

    wrap.addView(card)
    scroll.addView(wrap)
    return scroll
  }
}
