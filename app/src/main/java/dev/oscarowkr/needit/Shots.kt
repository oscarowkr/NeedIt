package dev.oscarowkr.needit

import android.Manifest
import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings

data class Shot(val uri: Uri, val name: String, val size: Long)

object Shots {
    private val COLLECTION: Uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI

    /** screenshots added since [sinceSec] (unix seconds), newest first */
    fun recent(c: Context, sinceSec: Long): List<Shot> {
        val proj = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.RELATIVE_PATH,
            MediaStore.Images.Media.SIZE,
        )
        val out = mutableListOf<Shot>()
        try {
            c.contentResolver.query(
                COLLECTION, proj,
                "${MediaStore.Images.Media.DATE_ADDED} >= ?", arrayOf(sinceSec.toString()),
                "${MediaStore.Images.Media.DATE_ADDED} DESC",
            )?.use { cur ->
                while (cur.moveToNext()) {
                    val name = cur.getString(1).orEmpty()
                    val path = cur.getString(2).orEmpty()
                    if (path.contains("screenshot", true) || name.startsWith("screenshot", true)) {
                        out += Shot(ContentUris.withAppendedId(COLLECTION, cur.getLong(0)), name, cur.getLong(3))
                    }
                }
            }
        } catch (_: SecurityException) {
        }
        return out
    }

    fun deleteRequest(c: Context, uri: Uri, trash: Boolean): PendingIntent =
        if (trash) MediaStore.createTrashRequest(c.contentResolver, listOf(uri), true)
        else MediaStore.createDeleteRequest(c.contentResolver, listOf(uri))

    val mediaPermission: String
        get() = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES
        else Manifest.permission.READ_EXTERNAL_STORAGE

    fun hasMedia(c: Context) = c.checkSelfPermission(mediaPermission) == PackageManager.PERMISSION_GRANTED
    fun hasNotifs(c: Context) = Build.VERSION.SDK_INT < 33 ||
        c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    fun hasOverlay(c: Context) = Settings.canDrawOverlays(c)
    fun hasManageMedia(c: Context) = MediaStore.canManageMedia(c)
}
