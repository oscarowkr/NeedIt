package dev.oscarowkr.needit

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale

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
        // keep the service alive if it got killed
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
    val insets = WindowInsets.systemBars.asPaddingValues()

    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
        contentPadding = PaddingValues(
            start = 18.dp, end = 18.dp,
            top = insets.calculateTopPadding() + 28.dp,
            bottom = insets.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(Modifier.padding(horizontal = 6.dp, vertical = 8.dp)) {
                Text("need it?", style = MaterialTheme.typography.displayMediumEmphasized, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    "the screenshot guilt-trip machine 📸",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // hero toggle
        item {
            val bg by animateColorAsState(
                if (enabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                label = "hero",
            )
            Surface(shape = RoundedCornerShape(36.dp), color = bg, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(22.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                        if (enabled) LoadingIndicator(Modifier.size(56.dp), color = MaterialTheme.colorScheme.primary)
                        else Box(Modifier.size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant))
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                        Text(
                            if (enabled) "on" else "off",
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            when {
                                !ready -> "grant the perms below first"
                                enabled -> "watching every screenshot 👀"
                                else -> "screenshots roam free rn"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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

        // stats
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat("yeeted", deleted.toString(), MaterialTheme.colorScheme.errorContainer, Modifier.weight(1f))
                Stat("kept", kept.toString(), MaterialTheme.colorScheme.secondaryContainer, Modifier.weight(1f))
                Stat("freed", formatBytes(freed), MaterialTheme.colorScheme.tertiaryContainer, Modifier.weight(1f))
            }
        }

        item { Header("permissions") }
        item {
            Group {
                PermRow("photos", "so it can spot new screenshots", media, true) { requestRuntime() }
                PermRow("display over apps", "so the popup can show anywhere", overlay, true) {
                    openSettings(ctx, Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                }
                PermRow("media management", "one-tap delete, no extra android popup", manage, false) {
                    openSettings(ctx, Settings.ACTION_REQUEST_MANAGE_MEDIA)
                }
                PermRow("notifications", "backup if the popup can't show", notifs, false) { requestRuntime() }
            }
        }

        item { Header("vibes") }
        item {
            Group {
                ToggleRow("double-check when i keep", "asks \"fr? u sure?\" before keeping", doubleCheck) {
                    doubleCheck = it; Prefs.setDoubleCheck(ctx, it)
                }
                ToggleRow("send to trash instead", "recoverable for 30 days in photos", trash) {
                    trash = it; Prefs.setUseTrash(ctx, it)
                }
            }
        }

        item {
            Button(
                onClick = {
                    if (!overlay) Toast.makeText(ctx, "allow \"display over apps\" first", Toast.LENGTH_SHORT).show()
                    else WatchService.start(ctx, WatchService.ACTION_PREVIEW)
                },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(64.dp),
            ) { Text("test the popup", style = MaterialTheme.typography.titleMedium) }
        }
    }
}

@Composable
private fun Header(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 10.dp),
    )
}

@Composable
private fun Group(content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) { content() }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Stat(label: String, value: String, color: Color, modifier: Modifier) {
    Surface(shape = RoundedCornerShape(28.dp), color = color, modifier = modifier) {
        Column(Modifier.padding(vertical = 18.dp, horizontal = 14.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMediumEmphasized, color = MaterialTheme.colorScheme.onSurface)
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PermRow(title: String, sub: String, granted: Boolean, required: Boolean, onGrant: () -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    title + if (required) "" else "  · optional",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.size(12.dp))
            if (granted) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) { Text("✓", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.titleMedium) }
            } else {
                FilledTonalButton(onClick = onGrant, shapes = ButtonDefaults.shapes()) { Text("grant") }
            }
        }
    }
}

@Composable
private fun ToggleRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.size(12.dp))
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }
}

private fun formatBytes(b: Long): String = when {
    b >= 1_000_000_000 -> String.format(Locale.US, "%.1fGB", b / 1e9)
    b >= 1_000_000 -> String.format(Locale.US, "%.1fMB", b / 1e6)
    b >= 1_000 -> "${b / 1000}KB"
    else -> "0MB"
}
