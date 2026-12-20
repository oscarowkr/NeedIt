package com.owkr.needit

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { NeedItTheme { Home(resumeTick) } }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
        if (Prefs.enabled(this) && Shots.hasMedia(this)) runCatching { WatchService.start(this) }
    }
}

private fun openSettings(c: Context, action: String) {
    runCatching {
        c.startActivity(Intent(action, Uri.parse("package:${c.packageName}")))
    }.onFailure {
        c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${c.packageName}")))
    }
}

/** Expressive segmented list: big outer corners, tight inner corners */
private fun segment(index: Int, count: Int): Shape {
    val big = 24.dp
    val small = 6.dp
    return RoundedCornerShape(
        topStart = if (index == 0) big else small,
        topEnd = if (index == 0) big else small,
        bottomEnd = if (index == count - 1) big else small,
        bottomStart = if (index == count - 1) big else small,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Home(resumeTick: Int) {
    val ctx = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    val key = resumeTick + refresh

    val media = remember(key) { Shots.hasMedia(ctx) }
    val notifs = remember(key) { Shots.hasNotifs(ctx) }
    val overlay = remember(key) { Shots.hasOverlay(ctx) }
    val manage = remember(key) { Shots.hasManageMedia(ctx) }
    var enabled by remember(key) { mutableStateOf(Prefs.enabled(ctx) && media) }
    var doubleCheck by remember { mutableStateOf(Prefs.doubleCheck(ctx)) }
    var trash by remember { mutableStateOf(Prefs.useTrash(ctx)) }
    var autoHide by remember { mutableStateOf(Prefs.autoHide(ctx)) }
    val kept = remember(key) { Prefs.kept(ctx) }
    val deleted = remember(key) { Prefs.deleted(ctx) }
    val freed = remember(key) { Prefs.freedBytes(ctx) }

    val askPerms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }
    fun requestRuntime() {
        val list = mutableListOf(Shots.mediaPermission)
        if (Build.VERSION.SDK_INT >= 33) list += Manifest.permission.POST_NOTIFICATIONS
        askPerms.launch(list.toTypedArray())
    }

    val ready = media && overlay

    val s1: @Composable () -> Unit = {
        Column(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 12.dp)) {
            Text(
                "NeedIt",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                "Decide on every screenshot the moment you take it.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }

    // Status
    val s2: @Composable () -> Unit = {
        val bg by animateColorAsState(
            if (enabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
            label = "status",
        )
        Surface(
            onClick = {
                if (ready) {
                    enabled = !enabled
                    Prefs.setEnabled(ctx, enabled)
                    if (enabled) WatchService.start(ctx) else WatchService.stop(ctx)
                }
            },
            shape = RoundedCornerShape(32.dp),
            color = bg,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                    if (enabled) {
                        LoadingIndicator(Modifier.size(52.dp), color = MaterialTheme.colorScheme.primary)
                    } else {
                        Box(
                            Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(AppIcons.Photo, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                    Text(
                        when {
                            !ready -> "Setup required"
                            enabled -> "Active"
                            else -> "Paused"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Medium,
                        color = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        when {
                            !ready -> "Allow the required permissions below to get started."
                            enabled -> "You'll be asked about each new screenshot."
                            else -> "Turn on to review screenshots as you take them."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = enabled,
                    enabled = ready,
                    onCheckedChange = { on ->
                        enabled = on
                        Prefs.setEnabled(ctx, on)
                        if (on) WatchService.start(ctx) else WatchService.stop(ctx)
                    },
                )
            }
        }
    }

    // Stats
    val s3: @Composable () -> Unit = {
        Surface(shape = RoundedCornerShape(32.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(vertical = 20.dp)) {
                Stat(deleted.toString(), "Deleted", Modifier.weight(1f))
                Stat(kept.toString(), "Kept", Modifier.weight(1f))
                Stat(formatBytes(freed), "Space saved", Modifier.weight(1f))
            }
        }
    }

    val s4: @Composable () -> Unit = { SectionHeader("Permissions") }
    val s5: @Composable () -> Unit = {
        val rows = listOf(
            PermSpec(AppIcons.Photo, "Photos", "Required to detect new screenshots", media, true) { requestRuntime() },
            PermSpec(AppIcons.Layers, "Display over other apps", "Required to show the prompt", overlay, true) {
                openSettings(ctx, Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
            },
            PermSpec(AppIcons.Folder, "Media management", "Delete in one tap, without a system dialog", manage, false) {
                openSettings(ctx, Settings.ACTION_REQUEST_MANAGE_MEDIA)
            },
            PermSpec(AppIcons.Bell, "Notifications", "Used when the prompt can't be shown", notifs, false) { requestRuntime() },
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            rows.forEachIndexed { i, p -> PermRow(p, segment(i, rows.size)) }
        }
    }

    val s6: @Composable () -> Unit = { SectionHeader("Preferences") }
    val s7: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            ToggleRow(AppIcons.Shield, "Confirm before keeping", "Ask a second time before keeping a screenshot", doubleCheck, segment(0, 3)) {
                doubleCheck = it; Prefs.setDoubleCheck(ctx, it)
            }
            ToggleRow(AppIcons.Restore, "Move to bin instead", "Deleted screenshots can be restored for 30 days", trash, segment(1, 3)) {
                trash = it; Prefs.setUseTrash(ctx, it)
            }
        }
    }

    val s8: @Composable () -> Unit = {
        Button(
            onClick = {
                if (!overlay) Toast.makeText(ctx, "Allow \"Display over other apps\" first", Toast.LENGTH_SHORT).show()
                else WatchService.start(ctx, WatchService.ACTION_PREVIEW)
            },
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(56.dp),
        ) {
            Icon(AppIcons.Play, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Preview prompt", style = MaterialTheme.typography.titleSmall)
        }
    }

    val s9: @Composable () -> Unit = {
        Text(
            "NeedIt 1.2.1 by OWKR · Your screenshots never leave this device.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }

    // s1 header, s2 status, s3 stats, s4/s5 permissions, s6/s7 preferences, s8 preview, s9 footer
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        if (maxWidth >= 700.dp) {
            // Landscape / tablet: two columns
            Row(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) { s1(); s2(); s3(); s8(); s9() }
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) { s4(); s5(); s6(); s7() }
            }
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) { s1(); s2(); s3(); s4(); s5(); s6(); s7(); s8(); s9() }
        }
    }
}

private class PermSpec(
    val icon: ImageVector,
    val title: String,
    val sub: String,
    val granted: Boolean,
    val required: Boolean,
    val onGrant: () -> Unit,
)

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 2.dp),
    )
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LeadingIcon(icon: ImageVector) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PermRow(p: PermSpec, shape: Shape) {
    Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            LeadingIcon(p.icon)
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text(p.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    if (p.required) p.sub else "Optional · ${p.sub}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (p.granted) {
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) { Icon(AppIcons.Check, "Allowed", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimary) }
            } else {
                FilledTonalButton(onClick = p.onGrant, shapes = ButtonDefaults.shapes()) { Text("Allow") }
            }
        }
    }
}

@Composable
private fun ToggleRow(icon: ImageVector, title: String, sub: String, checked: Boolean, shape: Shape, onChange: (Boolean) -> Unit) {
    Surface(
        onClick = { onChange(!checked) },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            LeadingIcon(icon)
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }
}
