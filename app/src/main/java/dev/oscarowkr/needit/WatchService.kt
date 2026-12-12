package dev.oscarowkr.needit

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.MediaStore
import android.util.Size
import kotlin.concurrent.thread

class WatchService : Service() {
    companion object {
        const val ACTION_PREVIEW = "preview"
        private const val CH_WATCH = "watch"
        private const val CH_ASK = "ask"
        private const val FG_ID = 1

        fun start(c: Context, action: String? = null) {
            c.startForegroundService(Intent(c, WatchService::class.java).setAction(action))
        }

        fun stop(c: Context) {
            c.stopService(Intent(c, WatchService::class.java))
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val seen = HashSet<Uri>()
    private var startedAt = 0L
    private var overlay: PromptOverlay? = null
    private var watching = false

    private val scan = Runnable { scanNow() }
    private val observer = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            // media store fires a burst of changes per screenshot, so debounce
            handler.removeCallbacks(scan)
            handler.postDelayed(scan, 350)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_WATCH, "Background service", NotificationManager.IMPORTANCE_MIN))
        nm.createNotificationChannel(NotificationChannel(CH_ASK, "Screenshot prompts", NotificationManager.IMPORTANCE_HIGH))

        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val n = Notification.Builder(this, CH_WATCH)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("Checking new screenshots")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(FG_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(FG_ID, n)

        startedAt = System.currentTimeMillis() / 1000 - 2
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Prefs.enabled(this) && !watching) {
            contentResolver.registerContentObserver(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, observer)
            watching = true
        }
        if (intent?.action == ACTION_PREVIEW) showOverlay(null)
        else if (!Prefs.enabled(this) && overlay == null) stopSelf()
        return START_STICKY
    }

    private fun scanNow() {
        val now = System.currentTimeMillis() / 1000
        val fresh = Shots.recent(this, maxOf(startedAt, now - 20)).filter { seen.add(it.uri) }
        val newest = fresh.firstOrNull() ?: return
        if (Shots.hasOverlay(this)) showOverlay(newest) else notifyAsk(newest)
    }

    private fun showOverlay(shot: Shot?) {
        val o = overlay ?: PromptOverlay(this) {
            overlay = null
            if (!Prefs.enabled(this)) stopSelf()
        }.also { overlay = it }
        o.show(shot)
    }

    /** fallback when "display over other apps" isn't allowed */
    private fun notifyAsk(shot: Shot) {
        val id = 1000 + (shot.uri.hashCode() and 0xFFFF)
        thread {
            val thumb = runCatching { contentResolver.loadThumbnail(shot.uri, Size(720, 720), null) }.getOrNull()
            val delete = PendingIntent.getActivity(
                this, id, DeleteActivity.intent(this, shot, id),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val keep = PendingIntent.getBroadcast(
                this, id,
                Intent(this, ActionReceiver::class.java).setAction("keep").putExtra("notif", id),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val b = Notification.Builder(this, CH_ASK)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("Keep this screenshot?")
                .setContentText("Delete it if you don't need it.")
                .setAutoCancel(true)
                .addAction(Notification.Action.Builder(null, "Delete", delete).build())
                .addAction(Notification.Action.Builder(null, "Keep", keep).build())
            if (thumb != null) b.setLargeIcon(thumb).setStyle(Notification.BigPictureStyle().bigPicture(thumb))
            getSystemService(NotificationManager::class.java).notify(id, b.build())
        }
    }

    override fun onDestroy() {
        if (watching) contentResolver.unregisterContentObserver(observer)
        handler.removeCallbacks(scan)
        overlay?.remove()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
