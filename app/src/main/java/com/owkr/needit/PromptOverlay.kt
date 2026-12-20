package com.owkr.needit

import android.content.ComponentCallbacks
import android.content.Context
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/** The prompt: a small floating card drawn as a system overlay. Touches outside it pass through to the app below. */
class PromptOverlay(
    private val ctx: Context,
    private val onGone: () -> Unit,
) : LifecycleOwner, SavedStateRegistryOwner {

    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

    private val wm = ctx.getSystemService(WindowManager::class.java)
    private var view: ComposeView? = null

    private var shot by mutableStateOf<Shot?>(null)
    private var token by mutableIntStateOf(0)

    private var params: WindowManager.LayoutParams? = null

    /** Full width in portrait; capped (and centred) in landscape so the card isn't stretched. */
    private fun windowWidth(): Int {
        val screen = wm.currentWindowMetrics.bounds.width()
        val cap = (624 * ctx.resources.displayMetrics.density).toInt()
        return minOf(screen, cap)
    }

    // Resize when the phone rotates while the card is showing
    private val rotation = object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) {
            val v = view ?: return
            val lp = params ?: return
            lp.width = windowWidth()
            runCatching { wm.updateViewLayout(v, lp) }
        }

        @Deprecated("Deprecated in Java")
        override fun onLowMemory() {}
    }

    fun show(newShot: Shot?) {
        shot = newShot
        token++
        if (view != null) return // already up: sheet just bounces to the new screenshot

        saved.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED

        val v = ComposeView(ctx).apply {
            setViewTreeLifecycleOwner(this@PromptOverlay)
            setViewTreeSavedStateRegistryOwner(this@PromptOverlay)
            setContent {
                NeedItTheme {
                    PromptCard(
                        shot = shot,
                        token = token,
                        doubleCheck = Prefs.doubleCheck(ctx),
                        trash = Prefs.useTrash(ctx),
                        autoHide = Prefs.autoHide(ctx),
                        onDelete = ::delete,
                        onKeep = { shot?.let { Prefs.addKept(ctx) } },
                        onClosed = ::remove,
                    )
                }
            }
        }
        val lp = WindowManager.LayoutParams(
            windowWidth(), // explicit: Android squeezes WRAP_CONTENT overlays to a narrow "dialog" width
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            fitInsetsTypes = 0
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        wm.addView(v, lp)
        view = v
        params = lp
        ctx.registerComponentCallbacks(rotation)
    }

    private fun delete() {
        val s = shot
        if (s == null) {
            Toast.makeText(ctx, "Preview only. Nothing was deleted.", Toast.LENGTH_SHORT).show()
            return
        }
        // launched while the overlay is still visible, which is what lets android start it from the background
        ctx.startActivity(DeleteActivity.intent(ctx, s))
    }

    fun remove() {
        val v = view ?: return
        view = null
        runCatching { ctx.unregisterComponentCallbacks(rotation) }
        v.disposeComposition()
        runCatching { wm.removeView(v) }
        registry.currentState = Lifecycle.State.DESTROYED
        onGone()
    }
}
