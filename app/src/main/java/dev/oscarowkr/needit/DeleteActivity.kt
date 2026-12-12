package dev.oscarowkr.needit

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts

/** invisible activity: fires the system delete/trash request (no popup if "media management" is allowed) */
class DeleteActivity : ComponentActivity() {
    companion object {
        fun intent(c: Context, shot: Shot, notifId: Int = 0) =
            Intent(c, DeleteActivity::class.java)
                .setData(shot.uri)
                .putExtra("size", shot.size)
                .putExtra("notif", notifId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
    }

    private var size = 0L
    private var trash = false

    private val launcher = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        if (res.resultCode == RESULT_OK) {
            Prefs.addDeleted(this, size)
            Toast.makeText(this, if (trash) "Screenshot moved to bin" else "Screenshot deleted", Toast.LENGTH_SHORT).show()
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent.data ?: return finish()
        size = intent.getLongExtra("size", 0L)
        trash = Prefs.useTrash(this)
        val notif = intent.getIntExtra("notif", 0)
        if (notif != 0) getSystemService(NotificationManager::class.java).cancel(notif)
        if (savedInstanceState != null) return
        try {
            val pi = Shots.deleteRequest(this, uri, trash)
            launcher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
        } catch (e: Exception) {
            Toast.makeText(this, "Couldn't delete this screenshot", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
