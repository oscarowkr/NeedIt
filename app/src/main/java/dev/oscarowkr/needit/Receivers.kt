package dev.oscarowkr.needit

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == "keep") Prefs.addKept(c)
        c.getSystemService(NotificationManager::class.java).cancel(i.getIntExtra("notif", 0))
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (Prefs.enabled(c) && Shots.hasMedia(c)) runCatching { WatchService.start(c) }
    }
}
