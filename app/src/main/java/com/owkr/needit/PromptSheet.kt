package com.owkr.needit

import android.util.Size
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Springy: overshoots slightly, then settles
private fun <T> bouncy(stiffness: Float = 340f) = spring<T>(dampingRatio = 0.62f, stiffness = stiffness)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PromptSheet(
    shot: Shot?,
    token: Int,
    doubleCheck: Boolean,
    trash: Boolean,
    onDelete: () -> Unit,
    onKeep: () -> Unit,
    onClosed: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(1.25f) } // 0 = shown, 1+ = below the screen
    val scrim = remember { Animatable(0f) }
    var sheetH by remember { mutableFloatStateOf(0f) }
    var step by remember(token) { mutableIntStateOf(0) }
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(token) {
        closing = false
        launch { scrim.animateTo(1f, tween(220)) }
        if (offset.value > 0.5f) {
            offset.animateTo(0f, bouncy())
        } else { // A newer screenshot arrived while open
            offset.animateTo(-0.06f, bouncy(1400f))
            offset.animateTo(0f, bouncy())
        }
    }

    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            launch { scrim.animateTo(0f, tween(340)) }
            offset.animateTo(-0.05f, bouncy(1500f))
            offset.animateTo(1.25f, spring(dampingRatio = 0.7f, stiffness = 420f))
            onClosed()
        }
    }

    var thumb by remember(shot) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(shot) {
        thumb = shot?.let { s ->
            withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.loadThumbnail(s.uri, Size(900, 900), null).asImageBitmap() }.getOrNull()
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = scrim.value }
                .background(Color.Black.copy(alpha = 0.5f))
                .pointerInput(Unit) { detectTapGestures { close() } },
        )

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(12.dp)
                .onSizeChanged { sheetH = it.height.toFloat() }
                .graphicsLayer { translationY = offset.value * (if (sheetH > 0f) sheetH + 120f else 4000f) }
                .pointerInput(Unit) { detectTapGestures { } },
            shape = RoundedCornerShape(40.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shadowElevation = 12.dp,
        ) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 12.dp)) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(32.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.outlineVariant),
                )
                Spacer(Modifier.height(14.dp))

                // Header row: label + file size
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (shot == null) "Preview" else "New screenshot",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    if (shot != null && shot.size > 0) {
                        Text(
                            formatBytes(shot.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))

                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    val t = thumb
                    when {
                        t != null -> Image(
                            t, "Screenshot preview",
                            Modifier.fillMaxSize().padding(12.dp).clip(RoundedCornerShape(18.dp)),
                            contentScale = ContentScale.Fit,
                        )
                        shot == null -> Icon(AppIcons.Photo, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        else -> LoadingIndicator(Modifier.size(64.dp))
                    }
                }
                Spacer(Modifier.height(18.dp))

                AnimatedContent(
                    targetState = step,
                    transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.9f, animationSpec = bouncy())) togetherWith fadeOut() },
                    label = "step",
                    modifier = Modifier.fillMaxWidth(),
                ) { s ->
                    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Text(
                            if (s == 0) "Keep this screenshot?" else "Are you sure?",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            when {
                                shot == null -> "This is a preview. Nothing will be deleted."
                                s == 1 -> "This screenshot will stay in your gallery."
                                trash -> "If you don't need it, it'll be moved to the bin and can be restored for 30 days."
                                else -> "If you don't need it, delete it now to keep your gallery tidy."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Start,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = {
                            if (!closing) {
                                onDelete()
                                close()
                            }
                        },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).height(56.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                    ) { ButtonLabel(AppIcons.Delete, if (trash) "Bin it" else "Delete") }

                    Button(
                        onClick = {
                            if (closing) return@Button
                            if (doubleCheck && step == 0) step = 1
                            else {
                                onKeep()
                                close()
                            }
                        },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).height(56.dp),
                    ) { ButtonLabel(AppIcons.Check, if (step == 0) "Keep" else "Yes, keep") }
                }

                TextButton(
                    onClick = { close() },
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp),
                ) { Text("Decide later") }
            }
        }
    }
}

@Composable
private fun ButtonLabel(icon: ImageVector, text: String) {
    Icon(icon, null, Modifier.size(20.dp))
    Spacer(Modifier.width(8.dp))
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
    )
}

fun formatBytes(b: Long): String = when {
    b >= 1_000_000_000 -> String.format(java.util.Locale.UK, "%.1f GB", b / 1e9)
    b >= 1_000_000 -> String.format(java.util.Locale.UK, "%.1f MB", b / 1e6)
    b >= 1_000 -> "${b / 1000} KB"
    else -> "0 MB"
}
