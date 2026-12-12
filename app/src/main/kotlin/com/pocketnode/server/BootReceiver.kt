package com.pocketnode.server

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.pocketnode.server.server.ServerService

class BootReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val action = intent?.action ?: return
    if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_LOCKED_BOOT_COMPLETED) {
      val app = context.applicationContext as? PocketNodeApp ?: return
      if (app.db.getBoolean("autoStartOnBoot", true)) {
        app.db.log("boot", "Auto-starting server after boot")
        val svcIntent = Intent(context, ServerService::class.java)
        ContextCompat.startForegroundService(context, svcIntent)
      }
    }
  }
}
